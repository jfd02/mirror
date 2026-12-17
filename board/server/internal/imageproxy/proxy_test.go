package imageproxy

import (
	"bytes"
	"context"
	"image"
	"image/png"
	"net"
	"net/http"
	"net/http/httptest"
	"net/netip"
	"net/url"
	"os"
	"path/filepath"
	"strconv"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

func TestPublic(t *testing.T) {
	for _, ip := range []string{
		"0.0.0.0", "0.1.2.3", "10.1.2.3", "127.0.0.1", "127.99.0.3", "100.100.100.100",
		"172.16.0.1", "172.31.255.255", "192.168.0.1", "169.254.169.254", "192.0.0.8",
		"192.0.2.1", "198.18.0.1", "198.51.100.9", "203.0.113.99", "224.0.0.1", "240.0.0.1", "255.255.255.255",
		"::", "::1", "fe80::1", "fc00::1", "fdff::1", "ff02::1", "::ffff:127.0.0.1", "::ffff:192.168.1.1",
		"::ffff:a00:1", "::127.0.0.1", "64:ff9b::7f00:1", "2001:db8::1", "2002:7f00:1::", "2001:0::1",
	} {
		if public(netip.MustParseAddr(ip)) {
			t.Errorf("accepted %s", ip)
		}
	}
	for _, ip := range []string{"8.8.8.8", "172.15.1.2", "172.32.0.1", "::ffff:8.8.8.8", "2606:4700:4700::1111"} {
		if !public(netip.MustParseAddr(ip)) {
			t.Errorf("rejected %s", ip)
		}
	}
}

func get(p http.Handler, raw string) *httptest.ResponseRecorder {
	r := httptest.NewRequest("GET", "/img?u="+url.QueryEscape(raw), nil)
	r.Header.Set("Cookie", "secret=1")
	r.Header.Set("Authorization", "Bearer secret")
	w := httptest.NewRecorder()
	p.ServeHTTP(w, r)
	return w
}

func TestBadURL(t *testing.T) {
	p := New(t.TempDir())
	for _, raw := range []string{"file:///etc/hosts", "data:image/png,x", "ftp://host/image", "//host/p", "http:foo", "https://user:pass@host/x", "http://[fe80::1%25en0]/"} {
		if w := get(p, raw); w.Code != 400 {
			t.Errorf("%s: %d", raw, w.Code)
		}
	}
	for _, raw := range []string{"http://localhost/", "http://127.0.0.1/", "http://[::ffff:169.254.169.254]/"} {
		if w := get(p, raw); w.Code != 502 {
			t.Errorf("%s: %d", raw, w.Code)
		}
	}
}

func upstream(t *testing.T, serve http.HandlerFunc, lookup lookupFunc) *proxy {
	t.Helper()
	server := httptest.NewServer(serve)
	t.Cleanup(server.Close)
	if lookup == nil {
		lookup = func(context.Context, string, string) ([]netip.Addr, error) {
			return []netip.Addr{netip.MustParseAddr("8.8.8.8")}, nil
		}
	}
	return newProxy(t.TempDir(), publicDial(lookup, func(ctx context.Context, network, addr string) (net.Conn, error) {
		if addr != "8.8.8.8:80" {
			t.Errorf("dial not pinned: %s", addr)
		}
		return (&net.Dialer{}).DialContext(ctx, network, server.Listener.Addr().String())
	}))
}

func TestRebinding(t *testing.T) {
	for _, location := range []string{"/second", "http://private.test/second", "http://127.0.0.1/second"} {
		var resolves, requests atomic.Int32
		p := upstream(t, func(w http.ResponseWriter, r *http.Request) {
			requests.Add(1)
			http.Redirect(w, r, location, http.StatusFound)
		}, func(context.Context, string, string) ([]netip.Addr, error) {
			result := []netip.Addr{netip.MustParseAddr("8.8.8.8")}
			if resolves.Add(1) > 1 {
				result = append(result, netip.MustParseAddr("::ffff:10.1.2.3"))
			}
			return result, nil
		})
		if w := get(p, "http://public.test/start"); w.Code != 502 || resolves.Load() != 2 || requests.Load() != 1 {
			t.Errorf("%s: %d, %d resolutions, %d requests", location, w.Code, resolves.Load(), requests.Load())
		}
	}
}

func tinyPNG(t *testing.T) []byte {
	var buf bytes.Buffer
	if err := png.Encode(&buf, image.NewRGBA(image.Rect(0, 0, 2, 2))); err != nil {
		t.Fatal(err)
	}
	return buf.Bytes()
}

func TestFetchAndCache(t *testing.T) {
	body := tinyPNG(t)
	var calls atomic.Int32
	p := upstream(t, func(w http.ResponseWriter, r *http.Request) {
		calls.Add(1)
		for _, key := range []string{"Authorization", "Cookie", "Referer"} {
			if r.Header.Get(key) != "" {
				t.Errorf("forwarded %s", key)
			}
		}
		w.Header().Set("Set-Cookie", "secret=1")
		if r.URL.Path == "/start" {
			http.Redirect(w, r, "/image", 302)
			return
		}
		w.Header().Set("Content-Type", "image/png; charset=binary")
		w.Header().Set("Cache-Control", "public, max-age=120")
		w.Write(body)
	}, nil)
	check := func() {
		w := get(p, "http://public.test/start")
		if w.Code != 200 || !bytes.Equal(body, w.Body.Bytes()) || w.Header().Get("Content-Type") != "image/png" ||
			w.Header().Get("Set-Cookie") != "" || w.Header().Get("Cache-Control") == "no-store" {
			t.Errorf("unexpected response %d %v", w.Code, w.Header())
		}
	}
	check()
	p.cache.limit = int64(len(body))
	var wg sync.WaitGroup
	for range 12 {
		wg.Go(check)
	}
	wg.Wait()
	if calls.Load() != 2 {
		t.Fatalf("got %d fetches", calls.Load())
	}
	if w := get(New(p.cache.dir), "http://public.test/start"); w.Code != 200 {
		t.Fatal("missing disk cache entry")
	}
	get(p, "http://public.test/other")
	files, _ := os.ReadDir(p.cache.dir)
	if len(files) != 1 {
		t.Fatalf("cache size %d", len(files))
	}
	file := filepath.Join(p.cache.dir, files[0].Name())
	if err := os.Chtimes(file, time.Now(), time.Now()); err != nil {
		t.Fatal(err)
	}
	get(p, "http://public.test/other")
	if calls.Load() != 4 {
		t.Fatalf("expected eviction and expiry, got %d fetches", calls.Load())
	}
}

func TestRejectedResponses(t *testing.T) {
	body := tinyPNG(t)
	p := upstream(t, func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "image/png")
		switch r.URL.Path {
		case "/missing":
			w.WriteHeader(404)
		case "/html":
			w.Write([]byte("<html>"))
		case "/svg":
			w.Header().Set("Content-Type", "image/svg+xml")
			w.Write([]byte("<svg/>"))
		case "/mismatch":
			w.Header().Set("Content-Type", "image/jpeg")
			w.Write(body)
		case "/wrong":
			w.Header().Set("Content-Type", "text/plain")
			w.Write(body)
		case "/big":
			w.Header().Set("Content-Length", strconv.Itoa(maxBytes+1))
			w.WriteHeader(200)
		case "/stream":
			w.(http.Flusher).Flush()
			w.Write(body)
			w.Write(make([]byte, maxBytes))
		case "/loop":
			http.Redirect(w, r, "/loop", 302)
		case "/scheme":
			http.Redirect(w, r, "file:///etc/hosts", 302)
		case "/auth":
			http.Redirect(w, r, "http://user:pass@public.test/next", 302)
		case "/slow":
			<-r.Context().Done()
		case "/private":
			w.Header().Set("Cache-Control", "private")
			w.Write(body)
		}
	}, nil)
	for path, code := range map[string]int{"missing": 502, "html": 415, "svg": 415, "wrong": 415, "mismatch": 415, "big": 413, "stream": 413, "loop": 502, "scheme": 502, "auth": 502, "private": 200} {
		if w := get(p, "http://public.test/"+path); w.Code != code || w.Header().Get("Cache-Control") != "no-store" {
			t.Errorf("%s: %d %v", path, w.Code, w.Header())
		}
	}
	p.client.Timeout = 100 * time.Millisecond
	if w := get(p, "http://public.test/slow"); w.Code != 502 {
		t.Errorf("timeout: %d", w.Code)
	}
	if files, _ := os.ReadDir(p.cache.dir); len(files) != 0 {
		t.Error("cached private or invalid response")
	}
}

func TestSVG(t *testing.T) {
	p := upstream(t, func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", svg)
		w.Write([]byte(`<?xml version="1.0"?><!-- icon --><svg xmlns="http://www.w3.org/2000/svg"><path/></svg>`))
	}, nil)
	w := get(p, "http://public.test/icon.svg")
	if w.Code != 200 || w.Header().Get("Content-Type") != svg || w.Header().Get("Content-Disposition") != "attachment" ||
		w.Header().Get("Content-Security-Policy") == "" {
		t.Fatalf("%d %v", w.Code, w.Header())
	}
	for _, bad := range []string{`<html><svg/></html>`, `<svg xmlns="http://www.w3.org/2000/svg">`, `<!DOCTYPE svg><svg xmlns="http://www.w3.org/2000/svg"/>`} {
		if sniff([]byte(bad)) != "" {
			t.Errorf("accepted %s", bad)
		}
	}
}

func TestDualStackFallback(t *testing.T) {
	ctx, cancel := context.WithTimeout(context.Background(), 3*time.Second)
	defer cancel()
	stopped := make(chan struct{})
	dial := publicDial(func(context.Context, string, string) ([]netip.Addr, error) {
		return []netip.Addr{netip.MustParseAddr("2606:4700:4700::1111"), netip.MustParseAddr("8.8.8.8")}, nil
	}, func(ctx context.Context, network, addr string) (net.Conn, error) {
		switch addr {
		case "[2606:4700:4700::1111]:443":
			<-ctx.Done()
			close(stopped)
			return nil, ctx.Err()
		case "8.8.8.8:443":
			conn, peer := net.Pipe()
			peer.Close()
			return conn, nil
		default:
			t.Errorf("unexpected address %s", addr)
			return nil, net.ErrClosed
		}
	})
	conn, err := dial(ctx, "tcp", "public.test:443")
	if err != nil {
		t.Fatal(err)
	}
	conn.Close()
	select {
	case <-stopped:
	case <-ctx.Done():
		t.Fatal("losing dial was not cancelled")
	}
}
