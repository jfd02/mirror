// Package imageproxy fetches public images for the same-origin board.
package imageproxy

import (
	"context"
	"crypto/sha256"
	"errors"
	"fmt"
	"io"
	"mime"
	"net"
	"net/http"
	"net/netip"
	"net/url"
	"strconv"
	"strings"
	"time"
)

const (
	maxBytes = 10 << 20
	maxAge   = 3600
)

// IsGlobalUnicast also includes private, documentation, benchmarking and other
// special-purpose space. Admit only ordinary public v4 and allocated v6 unicast.
var unicast6 = netip.MustParsePrefix("2000::/3")
var reserved = []netip.Prefix{
	netip.MustParsePrefix("0.0.0.0/8"),
	netip.MustParsePrefix("100.64.0.0/10"),
	netip.MustParsePrefix("192.0.0.0/24"),
	netip.MustParsePrefix("192.0.2.0/24"),
	netip.MustParsePrefix("192.88.99.0/24"),
	netip.MustParsePrefix("198.18.0.0/15"),
	netip.MustParsePrefix("198.51.100.0/24"),
	netip.MustParsePrefix("203.0.113.0/24"),
	netip.MustParsePrefix("240.0.0.0/4"),
	netip.MustParsePrefix("2001::/23"),
	netip.MustParsePrefix("2001:db8::/32"),
	netip.MustParsePrefix("2002::/16"),
	netip.MustParsePrefix("3fff::/20"),
}

func public(ip netip.Addr) bool {
	if ip.Zone() != "" {
		return false
	}
	ip = ip.Unmap()
	if !ip.IsGlobalUnicast() || ip.IsPrivate() || (ip.Is6() && !unicast6.Contains(ip)) {
		return false
	}
	for _, prefix := range reserved {
		if prefix.Contains(ip) {
			return false
		}
	}
	return true
}

type lookupFunc func(context.Context, string, string) ([]netip.Addr, error)
type dialFunc func(context.Context, string, string) (net.Conn, error)

func publicDial(lookup lookupFunc, dial dialFunc) dialFunc {
	return func(ctx context.Context, network, address string) (net.Conn, error) {
		host, port, err := net.SplitHostPort(address)
		if err != nil {
			return nil, err
		}
		ips, err := lookup(ctx, "ip", host)
		if err != nil {
			return nil, err
		}
		for _, ip := range ips {
			if !public(ip) {
				return nil, errors.New("non-public address")
			}
		}
		// Pin the connection to a checked IP. The original URL still supplies Host and TLS SNI.
		var first, other []netip.Addr
		for _, ip := range ips {
			if ip.Unmap().Is4() == ips[0].Unmap().Is4() {
				first = append(first, ip)
			} else {
				other = append(other, ip)
			}
		}
		connect := func(ctx context.Context, family []netip.Addr) (net.Conn, error) {
			for _, ip := range family {
				conn, err := dial(ctx, network, net.JoinHostPort(ip.Unmap().String(), port))
				if err == nil {
					return conn, nil
				}
				if ctx.Err() != nil {
					return nil, ctx.Err()
				}
			}
			return nil, errors.New("no reachable address")
		}
		if len(other) == 0 {
			return connect(ctx, first)
		}
		// Dialing literals bypasses net.Dialer's dual-stack fallback. A stalled
		// route must not consume the whole proxy timeout before trying IPv4.
		ctx, cancel := context.WithCancel(ctx)
		defer cancel()
		done := make(chan net.Conn)
		attempt := func(family []netip.Addr) {
			conn, _ := connect(ctx, family)
			select {
			case done <- conn:
			case <-ctx.Done():
				if conn != nil {
					conn.Close()
				}
			}
		}
		go attempt(first)
		timer := time.NewTimer(200 * time.Millisecond)
		defer timer.Stop()
		select {
		case conn := <-done:
			if conn != nil {
				return conn, nil
			}
			return connect(ctx, other)
		case <-timer.C:
		case <-ctx.Done():
			return nil, ctx.Err()
		}
		go attempt(other)
		for range 2 {
			select {
			case conn := <-done:
				if conn != nil {
					return conn, nil
				}
			case <-ctx.Done():
				return nil, ctx.Err()
			}
		}
		return nil, errors.New("no reachable address")
	}
}

func valid(u *url.URL) bool {
	return u != nil && (u.Scheme == "http" || u.Scheme == "https") &&
		u.Hostname() != "" && u.User == nil && !strings.Contains(u.Hostname(), "%")
}

type proxy struct {
	client *http.Client
	cache  diskCache
	slots  chan struct{}
}

func New(dir string) http.Handler {
	dialer := &net.Dialer{Timeout: 4 * time.Second}
	return newProxy(dir, publicDial(net.DefaultResolver.LookupNetIP, dialer.DialContext))
}

func newProxy(dir string, dial dialFunc) *proxy {
	return &proxy{
		slots: make(chan struct{}, 8),
		cache: diskCache{dir: dir, limit: 256 << 20},
		client: &http.Client{
			Timeout: 10 * time.Second,
			Transport: &http.Transport{
				DialContext: dial,
				// Force a fresh resolution and address check even on same-host redirects.
				DisableKeepAlives:      true,
				MaxResponseHeaderBytes: 64 << 10,
			},
			CheckRedirect: func(req *http.Request, via []*http.Request) error {
				if len(via) > 4 || !valid(req.URL) {
					return errors.New("refused redirect")
				}
				req.Header.Del("Referer")
				return nil
			},
		},
	}
}

func (p *proxy) ServeHTTP(w http.ResponseWriter, r *http.Request) {
	w.Header().Set("Cache-Control", "no-store")
	w.Header().Set("X-Content-Type-Options", "nosniff")
	w.Header().Set("Content-Security-Policy", "default-src 'none'; sandbox")
	w.Header().Set("Cross-Origin-Resource-Policy", "same-origin")
	raw := r.URL.Query().Get("u")
	u, err := url.Parse(raw)
	if err != nil || len(raw) > 8192 || !valid(u) {
		http.Error(w, "invalid image URL", http.StatusBadRequest)
		return
	}
	select {
	case p.slots <- struct{}{}:
		defer func() { <-p.slots }()
	case <-r.Context().Done():
		return
	}
	key := fmt.Sprintf("%x", sha256.Sum256([]byte(raw)))
	data, ttl := p.cache.get(key)
	kind := sniff(data)
	if kind == "" {
		// Build a new GET without any viewer headers, credentials or cookie jar.
		req, err := http.NewRequestWithContext(r.Context(), http.MethodGet, raw, nil)
		if err != nil {
			http.Error(w, "invalid image URL", http.StatusBadRequest)
			return
		}
		req.Header.Set("Accept", "image/webp,image/png,image/jpeg,image/gif,image/bmp,image/svg+xml")
		resp, err := p.client.Do(req)
		if err != nil {
			http.Error(w, "image unavailable", http.StatusBadGateway)
			return
		}
		defer resp.Body.Close()
		if resp.StatusCode != http.StatusOK {
			http.Error(w, "image unavailable", http.StatusBadGateway)
			return
		}
		declared, _, err := mime.ParseMediaType(resp.Header.Get("Content-Type"))
		if declared == "image/jpg" || declared == "image/pjpeg" {
			declared = "image/jpeg"
		}
		if err != nil || !strings.HasPrefix(declared, "image/") {
			http.Error(w, "expected image", http.StatusUnsupportedMediaType)
			return
		}
		if resp.ContentLength <= maxBytes {
			data, err = io.ReadAll(io.LimitReader(resp.Body, maxBytes+1))
		}
		if resp.ContentLength > maxBytes || len(data) > maxBytes {
			http.Error(w, "image too large", http.StatusRequestEntityTooLarge)
			return
		}
		kind = sniff(data)
		if err != nil || kind == "" || kind != declared {
			http.Error(w, "invalid image", http.StatusUnsupportedMediaType)
			return
		}
		ttl = lifetime(resp.Header)
		if ttl > 0 {
			p.cache.put(key, data, ttl)
		}
	}
	if ttl > 0 {
		w.Header().Set("Cache-Control", fmt.Sprintf("private, max-age=%d", ttl))
	}
	if kind == svg {
		// SVG is an image input only. Never serve it as an active same-origin document.
		w.Header().Set("Content-Disposition", "attachment")
	}
	w.Header().Set("Content-Type", kind)
	w.Header().Set("Content-Length", strconv.Itoa(len(data)))
	w.Write(data)
}

func lifetime(header http.Header) int {
	ttl := maxAge
	for _, directive := range strings.Split(strings.ToLower(strings.Join(header.Values("Cache-Control"), ",")), ",") {
		key, value, _ := strings.Cut(strings.TrimSpace(directive), "=")
		switch strings.TrimSpace(key) {
		case "no-store", "no-cache", "private":
			return 0
		case "max-age":
			age, err := strconv.Atoi(strings.Trim(strings.TrimSpace(value), `"`))
			if err != nil || age <= 0 {
				return 0
			}
			ttl = min(ttl, age)
		}
	}
	age, _ := strconv.Atoi(header.Get("Age"))
	return max(0, ttl-max(0, age))
}
