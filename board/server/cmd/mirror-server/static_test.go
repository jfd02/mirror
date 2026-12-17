package main

import (
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strconv"
	"strings"
	"testing"
	"time"
)

func TestPublishedBoardKeepsPreviousAssets(t *testing.T) {
	site := t.TempDir()
	const first = "12345678-1234-1234-1234-123456789abc"
	const second = "22345678-1234-1234-1234-123456789abc"
	const wasm = "live/0123456789abcdef0123.wasm"
	write := func(id, name, value string) {
		t.Helper()
		file := filepath.Join(site, "_builds", id, name)
		if err := os.MkdirAll(filepath.Dir(file), 0700); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(file, []byte(value), 0600); err != nil {
			t.Fatal(err)
		}
	}
	switchTo := func(id string) {
		t.Helper()
		link := filepath.Join(site, ".next")
		if err := os.Symlink(filepath.Join("_builds", id), link); err != nil {
			t.Fatal(err)
		}
		if err := os.Rename(link, filepath.Join(site, ".current")); err != nil {
			t.Fatal(err)
		}
	}
	write(first, "entry.html", "first")
	write(first, wasm, "old wasm")
	write(first, "features/sample.json", "old layout")
	write(second, "entry.html", "second")
	write(second, ".previous", first)
	switchTo(first)
	h := boardFiles(http.Dir(site))
	get := func(path, body string) *httptest.ResponseRecorder {
		t.Helper()
		w := httptest.NewRecorder()
		h.ServeHTTP(w, httptest.NewRequest("GET", path, nil))
		if w.Code != http.StatusOK || w.Body.String() != body {
			t.Fatalf("%s: got %d %q, want %q", path, w.Code, w.Body.String(), body)
		}
		return w
	}
	get("/", "first")
	selector := get("/publication.json", `{"generation":"`+first+`"}`)
	conditional := func(tag string) *httptest.ResponseRecorder {
		w := httptest.NewRecorder()
		r := httptest.NewRequest("GET", "/publication.json", nil)
		r.Header.Set("If-None-Match", tag)
		h.ServeHTTP(w, r)
		return w
	}
	if got := conditional(selector.Header().Get("ETag")); got.Code != http.StatusNotModified || got.Body.Len() != 0 {
		t.Fatalf("unchanged selector: %d %q", got.Code, got.Body.String())
	}
	switchTo(second)
	get("/", "second")
	if got := conditional(selector.Header().Get("ETag")); got.Code != http.StatusOK || got.Body.String() != `{"generation":"`+second+`"}` {
		t.Fatalf("updated selector: %d %q", got.Code, got.Body.String())
	}
	get("/"+wasm, "old wasm")
	get("/_builds/"+first+"/"+wasm, "old wasm")
	if get("/_builds/"+first+"/features/sample.json", "old layout").Header().Get("X-Design-Canvas") != "v1" {
		t.Fatal("pinned feature manifests must advertise collaboration")
	}
}

func TestBoardFiles(t *testing.T) {
	site := t.TempDir()
	dist := t.TempDir()
	if err := os.Symlink(dist, filepath.Join(site, "live")); err != nil {
		t.Fatal(err)
	}
	const hash = "0123456789abcdef0123"
	const wasm = "live/" + hash + ".wasm"
	const immutable = "public, max-age=31536000, immutable"
	write := func(name, body string) {
		t.Helper()
		if err := os.WriteFile(filepath.Join(site, name), []byte(body), 0600); err != nil {
			t.Fatal(err)
		}
	}
	for _, name := range []string{"index.html", "manifest.json", "live/index.html", "live.js", wasm,
		"live/replay-" + hash + ".mjs", "live/live-" + hash + ".js", hash + ".bin", hash + ".skp"} {
		write(name, "original")
		write(name+".br", "br")
		write(name+".gz", "gzip")
	}
	h := http.StripPrefix("/app/", boardFiles(http.Dir(site)))
	get := func(method, file, accept, match string) *httptest.ResponseRecorder {
		r := httptest.NewRequest(method, "/app/"+file, nil)
		r.Header.Set("Accept-Encoding", accept)
		if match != "" {
			r.Header.Set("If-None-Match", match)
		}
		w := httptest.NewRecorder()
		h.ServeHTTP(w, r)
		return w
	}
	for _, tc := range []struct{ accept, want string }{
		{"", ""}, {"gzip, br", "br"}, {"BR; q=0.2, GZip;Q=0.7", "gzip"},
		{"br;q=0, *;q=0.4", "gzip"}, {"br;q=0, gzip;q=0", ""},
		{"br;q=0.5, identity;q=0.9", ""}, {"*;q=0, identity", ""},
		{"br;q=bogus, gzip", "gzip"}, {"gzip;q=0.2", "gzip"},
	} {
		for _, method := range []string{"GET", "HEAD"} {
			w := get(method, wasm, tc.accept, "")
			body := tc.want
			if body == "" {
				body = "original"
			}
			header := w.Header().Get
			if w.Code != 200 || header("Content-Encoding") != tc.want || header("Content-Length") != strconv.Itoa(len(body)) ||
				header("Vary") != "Accept-Encoding" || header("Content-Type") != "application/wasm" || header("Cache-Control") != immutable {
				t.Errorf("%s %q: %d %v", method, tc.accept, w.Code, w.Header())
			}
			if method == "HEAD" {
				body = ""
			}
			if w.Body.String() != body {
				t.Errorf("%s %q: body %q", method, tc.accept, w.Body)
			}
		}
	}
	for _, tc := range []struct{ file, media, cache string }{
		{"", "text/html", "no-cache"}, {"live/index.html", "text/html", "no-cache"},
		{"manifest.json", "application/json", "no-cache"}, {"live.js", "text/javascript", "no-cache"},
		{"live/replay-" + hash + ".mjs", "text/javascript", immutable}, {"live/live-" + hash + ".js", "text/javascript", immutable},
		{hash + ".skp", "application/octet-stream", immutable}, {hash + ".bin", "application/octet-stream", immutable},
	} {
		w := get("GET", tc.file, "br", "")
		if w.Code != 200 || !strings.HasPrefix(w.Header().Get("Content-Type"), tc.media) ||
			w.Header().Get("Cache-Control") != tc.cache || w.Body.String() != "br" {
			t.Errorf("%s: %d %v", tc.file, w.Code, w.Header())
		}
	}
	tag := get("GET", "manifest.json", "br", "").Header().Get("ETag")
	w := get("GET", "manifest.json", "br", tag)
	if w.Code != 304 || w.Header().Get("X-Design-Canvas") != "v1" || w.Header().Get("X-Canvas-Images") != "proxy" || w.Header().Get("Vary") != "Accept-Encoding" {
		t.Errorf("manifest revalidation: %d %v", w.Code, w.Header())
	}
	if get("GET", "manifest.json", "gzip", tag).Code != 200 {
		t.Error("validator shared across encodings")
	}
	past := time.Unix(1, 0)
	if err := os.Chtimes(filepath.Join(site, wasm+".br"), past, past); err != nil {
		t.Fatal(err)
	}
	if get("GET", wasm, "br, gzip", "").Body.String() != "gzip" {
		t.Error("stale Brotli file selected")
	}
	if get("GET", wasm, "br, identity;q=0", "").Code != 406 || get("GET", wasm, "*;q=0", "").Code != 406 {
		t.Error("no acceptable representation")
	}
	if get("GET", wasm+".gz", "", "").Code != 404 {
		t.Error("served a sidecar directly")
	}
}
