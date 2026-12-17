package main

import (
	"errors"
	"net"
	"net/http"
	"net/netip"
	"net/url"
	"regexp"
	"strconv"
	"strings"
)

type origins []url.URL

var dnsLabel = regexp.MustCompile(`^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$`)

func (o *origins) add(raw string) error {
	invalid := errors.New("expected an exact -origin http[s]://host[:port]")
	u, err := url.Parse(raw)
	if err != nil || (u.Scheme != "http" && u.Scheme != "https") ||
		raw != u.Scheme+"://"+u.Host || strings.HasSuffix(u.Host, ":") {
		return invalid
	}
	u.Host = strings.ToLower(u.Host)
	host := u.Hostname()
	if ip, err := netip.ParseAddr(host); err == nil {
		if ip.IsUnspecified() || ip.Zone() != "" || ip.Is6() != strings.HasPrefix(u.Host, "[") {
			return invalid
		}
	} else {
		if len(host) > 253 || strings.HasPrefix(u.Host, "[") {
			return invalid
		}
		for _, label := range strings.Split(host, ".") {
			if !dnsLabel.MatchString(label) {
				return invalid
			}
		}
	}
	if port := u.Port(); port != "" {
		n, err := strconv.ParseUint(port, 10, 16)
		if err != nil || n == 0 || port[0] == '0' {
			return invalid
		}
		// Browsers omit default ports in Host and Origin.
		if u.Scheme == "http" && port == "80" || u.Scheme == "https" && port == "443" {
			u.Host = strings.TrimSuffix(u.Host, ":"+port)
		}
	}
	*o = append(*o, *u)
	return nil
}

type originPolicy struct {
	base    string
	allowed map[string]map[string]bool
}

func newOriginPolicy(addr string, trusted origins) originPolicy {
	host, port, _ := net.SplitHostPort(addr)
	listener := strings.TrimSuffix(addr, ":80")
	p := originPolicy{base: "http://" + listener, allowed: make(map[string]map[string]bool)}
	allow := func(host, origin string) {
		if p.allowed[host] == nil {
			p.allowed[host] = make(map[string]bool)
		}
		p.allowed[host][origin] = true
	}
	allow(listener, p.base)
	if net.ParseIP(host).IsLoopback() {
		local := strings.TrimSuffix("localhost:"+port, ":80")
		allow(local, "http://"+local)
	}
	if len(trusted) > 0 {
		p.base = trusted[0].String()
	}
	// A proxy can preserve the external Host or rewrite it to the listener.
	// Never infer trust from Forwarded or X-Forwarded-*.
	for _, u := range trusted {
		allow(u.Host, u.String())
		allow(listener, u.String())
	}
	// A proxy rewriting Host may retain the explicit port even on port 80.
	p.allowed[addr] = p.allowed[listener]
	return p
}

func (p originPolicy) allows(r *http.Request) bool {
	allowed := p.allowed[strings.ToLower(r.Host)]
	if allowed == nil || r.Header.Get("Sec-Fetch-Site") == "cross-site" {
		return false
	}
	values := r.Header.Values("Origin")
	return len(values) == 0 || len(values) == 1 && allowed[values[0]]
}
