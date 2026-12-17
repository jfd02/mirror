package main

import (
	"net/http/httptest"
	"strings"
	"testing"
)

func TestTrustedOrigins(t *testing.T) {
	const name = "studio.example.ts.net:8737"
	const site = "http://" + name
	var trusted origins
	for _, raw := range []string{site, "https://Studio:443", "http://studio.example.ts.net:80", "http://[fd00::1]:8080"} {
		if err := trusted.add(raw); err != nil {
			t.Fatal(raw, err)
		}
	}
	for _, addr := range []string{"100.100.1.2:8737", "127.0.0.1:9080", "127.0.0.1:80"} {
		p := newOriginPolicy(addr, trusted)
		if p.base != site {
			t.Errorf("share origin = %s", p.base)
		}
		for _, tc := range []struct {
			host, origin string
			want         bool
		}{
			{name, "", true}, {name, site, true}, {addr, site, true},
			{addr, "http://" + strings.TrimSuffix(addr, ":80"), true}, {addr, "https://studio", true},
			{"Studio", "https://studio", true}, {"studio.example.ts.net", "http://studio.example.ts.net", true},
			{"[fd00::1]:8080", "http://[fd00::1]:8080", true},
			{"studio", "http://studio", false}, {name, "https://studio", false},
			{name, "https://" + name, false}, {name, "null", false},
			{name, "http://studio.example.ts.net:8738", false},
			{"studio.example.ts.net:8738", site, false}, {"other.example.ts.net:8737", "", false},
			{addr, "http://evil.example", false}, {"evil.example", site, false},
		} {
			req := httptest.NewRequest("GET", "/", nil)
			req.Host = tc.host
			req.Header.Set("X-Forwarded-Host", name)
			if tc.origin != "" {
				req.Header.Set("Origin", tc.origin)
			}
			if p.allows(req) != tc.want {
				t.Errorf("addr %s Host %s Origin %q: want %t", addr, tc.host, tc.origin, tc.want)
			}
		}
	}
	req := httptest.NewRequest("POST", site+"/", nil)
	req.Header.Set("Origin", site)
	const addr = "127.0.0.1:8737"
	if newOriginPolicy(addr, nil).allows(req) {
		t.Fatal("external host accepted by default")
	}
	p := newOriginPolicy(addr, trusted)
	req.Header.Add("Origin", "http://other")
	if p.allows(req) {
		t.Fatal("multiple origins accepted")
	}
	req.Header.Set("Origin", site)
	req.Header.Set("Sec-Fetch-Site", "cross-site")
	if p.allows(req) {
		t.Fatal("cross-site request accepted")
	}
}

func TestInvalidOrigins(t *testing.T) {
	for _, raw := range []string{
		"", "http://", "studio", "file://studio", "https://*.ts.net", "http://*",
		"http://0.0.0.0", "http://[::]:80", "http://:8737", "http://user@studio",
		"http://studio/path", "http://studio?x", "http://studio#", "http://studio:",
		"http://studio:65536", "https://studio:0", "http://studio:foo", "http://a..b",
		"http://studio,other", "http://[studio]", "http://-studio", "http://studio/",
	} {
		var trusted origins
		if trusted.add(raw) == nil {
			t.Errorf("accepted origin %q", raw)
		}
	}
}
