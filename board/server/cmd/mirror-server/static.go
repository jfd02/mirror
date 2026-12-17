package main

import (
	"fmt"
	"mime"
	"net/http"
	"net/url"
	"os"
	"path"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
)

var hashedAsset = regexp.MustCompile(`(^|[-.])[0-9a-fA-F]{20,64}\.(wasm|m?js|skp|bin)$`)
var generationID = regexp.MustCompile(`^[a-f0-9-]{36}$`)

func generationLink(root http.Dir) string {
	link, err := os.Readlink(filepath.Join(string(root), ".current"))
	if err != nil || filepath.Dir(link) != "_builds" || !generationID.MatchString(filepath.Base(link)) {
		return ""
	}
	return link
}

func boardGeneration(root http.Dir, name string) (http.Dir, string) {
	if strings.HasPrefix(name, "/_builds/") {
		return root, name
	}
	link := generationLink(root)
	if link == "" {
		return root, name
	}
	selected := filepath.Join(string(root), link)
	if name == "/index.html" {
		if _, err := os.Stat(filepath.Join(selected, "entry.html")); err == nil {
			return http.Dir(selected), "/entry.html"
		}
	}
	// Legacy pages opened before their first snapshot have unpinned hashed URLs.
	if hashedAsset.MatchString(path.Base(name)) || strings.HasPrefix(name, "/pictures/") {
		if _, err := os.Stat(filepath.Join(selected, name)); os.IsNotExist(err) {
			if previous, err := os.ReadFile(filepath.Join(selected, ".previous")); err == nil && generationID.Match(previous) {
				return http.Dir(filepath.Join(string(root), "_builds", string(previous))), name
			}
		}
	}
	return http.Dir(selected), name
}

// Prefer Brotli on ties. An implicit identity is the fallback when none of
// the client's requested encodings is available, unless explicitly excluded.
func encodings(header http.Header) []string {
	q := make(map[string]float64)
	for _, line := range header.Values("Accept-Encoding") {
		for item := range strings.SplitSeq(strings.ToLower(line), ",") {
			name, params, err := mime.ParseMediaType(item)
			if err != nil {
				continue
			}
			weight := 1.0
			if value, ok := params["q"]; ok {
				weight, err = strconv.ParseFloat(value, 64)
				if err != nil || !(weight >= 0 && weight <= 1) {
					weight = 0
				}
			}
			q[name] = weight
		}
	}
	for _, name := range []string{"br", "gzip"} {
		if _, ok := q[name]; !ok {
			q[name] = q["*"]
		}
	}
	identity, explicit := q["identity"]
	var result []string
	first, second := "br", "gzip"
	if q[second] > q[first] {
		first, second = second, first
	}
	for _, name := range []string{first, second} {
		if q[name] > 0 && q[name] >= identity {
			result = append(result, name)
		}
	}
	star, wildcard := q["*"]
	if identity > 0 || !explicit && (!wildcard || star > 0) {
		result = append(result, "identity")
	}
	return result
}

func boardFiles(root http.Dir) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		name := path.Clean("/" + r.URL.Path)
		if r.URL.Path == "" || strings.HasSuffix(r.URL.Path, "/") {
			name = path.Join(name, "index.html")
		}
		if name == "/publication.json" {
			link := generationLink(root)
			if link == "" {
				http.NotFound(w, r)
				return
			}
			tag := strconv.Quote(filepath.Base(link))
			w.Header().Set("ETag", tag)
			w.Header().Set("Cache-Control", "no-cache")
			if r.Header.Get("If-None-Match") == tag {
				w.WriteHeader(http.StatusNotModified)
				return
			}
			w.Header().Set("Content-Type", "application/json")
			fmt.Fprintf(w, `{"generation":%s}`, tag)
			return
		}
		if ext := path.Ext(name); ext == ".br" || ext == ".gz" || ext == ".skip" {
			http.NotFound(w, r)
			return
		}
		// Resolve the selector once so a swap cannot mix an original with another build's sidecar.
		dir, name := boardGeneration(root, name)
		source, err := dir.Open(name)
		if err != nil {
			http.NotFound(w, r)
			return
		}
		defer source.Close()
		info, err := source.Stat()
		if err != nil || !info.Mode().IsRegular() {
			if err == nil && info.IsDir() && !strings.HasSuffix(r.URL.Path, "/") {
				target := "./" + url.PathEscape(path.Base(name)) + "/"
				if r.URL.RawQuery != "" {
					target += "?" + r.URL.RawQuery
				}
				w.Header().Set("Location", target)
				w.WriteHeader(http.StatusMovedPermanently)
			} else {
				http.NotFound(w, r)
			}
			return
		}
		h := w.Header()
		h.Set("Vary", "Accept-Encoding")
		for _, encoding := range encodings(r.Header) {
			file, meta := source, info
			if encoding != "identity" {
				suffix := ".br"
				if encoding == "gzip" {
					suffix = ".gz"
				}
				file, err = dir.Open(name + suffix)
				if err != nil {
					continue
				}
				defer file.Close()
				meta, err = file.Stat()
				if err != nil || !meta.Mode().IsRegular() || meta.ModTime().Before(info.ModTime()) {
					continue
				}
				h.Set("Content-Encoding", encoding)
				// ServeContent omits length when it sees Content-Encoding.
				h.Set("Content-Length", strconv.FormatInt(meta.Size(), 10))
			}
			asset := name
			if strings.HasPrefix(asset, "/_builds/") {
				_, rest, _ := strings.Cut(strings.TrimPrefix(asset, "/_builds/"), "/")
				asset = "/" + rest
			}
			if asset == "/manifest.json" || (strings.HasPrefix(asset, "/features/") && path.Ext(asset) == ".json") {
				h.Set("X-Design-Canvas", "v1")
				h.Set("X-Canvas-Images", "proxy")
			}
			if hashedAsset.MatchString(path.Base(name)) {
				h.Set("Cache-Control", "public, max-age=31536000, immutable")
			} else {
				h.Set("Cache-Control", "no-cache")
				h.Set("ETag", fmt.Sprintf(`"%x-%x-%s"`, meta.ModTime().UnixNano(), meta.Size(), encoding))
			}
			switch path.Ext(name) {
			case ".wasm":
				h.Set("Content-Type", "application/wasm")
			case ".mjs", ".js":
				h.Set("Content-Type", "text/javascript; charset=utf-8")
			case ".skp", ".bin":
				h.Set("Content-Type", "application/octet-stream")
			}
			http.ServeContent(w, r, name, meta.ModTime(), file)
			return
		}
		http.Error(w, "no acceptable encoding", http.StatusNotAcceptable)
	})
}
