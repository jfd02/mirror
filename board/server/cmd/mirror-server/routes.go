package main

import (
	"encoding/json"
	"fmt"
	"net/http"
	"path/filepath"
	"reflect"
	"sort"
	"strings"
	"sync"
	"time"

	"connectrpc.com/connect"
	"designcanvas/server/gen/designcanvas/v1/canvasv1connect"
	"designcanvas/server/internal/imageproxy"
	"designcanvas/server/internal/rpc"
	"designcanvas/server/internal/storage"
)

// Watch can last for hours. Bound each blocked write instead of the stream.
type watchWriter struct{ http.ResponseWriter }

func (w watchWriter) Write(p []byte) (int, error) {
	http.NewResponseController(w.ResponseWriter).SetWriteDeadline(time.Now().Add(5 * time.Second))
	return w.ResponseWriter.Write(p)
}
func (w watchWriter) Flush() { http.NewResponseController(w.ResponseWriter).Flush() }

type catalogEntry struct {
	Name    string   `json:"name"`
	Title   string   `json:"title"`
	Path    string   `json:"path"`
	App     string   `json:"app"`
	Ref     string   `json:"ref"`
	Commit  string   `json:"commit"`
	Scheme  *string  `json:"scheme"`
	Schemes []scheme `json:"schemes"`
}

func boardRoutes(boards map[string]board, base string) (*http.ServeMux, []catalogEntry, map[string]string) {
	mux := http.NewServeMux()
	links := map[string]string{}
	catalog := make([]catalogEntry, 0, len(boards))
	for name, b := range boards {
		entry := catalogEntry{Name: name, Title: b.title, Path: b.path, App: b.app, Ref: b.ref, Commit: b.commit,
			Schemes: append([]scheme{}, b.schemes...)}
		if b.module != "" {
			entry.Scheme = &b.module
		}
		catalog = append(catalog, entry)
		links[name] = base + b.path
		mux.Handle("GET "+b.path, b.files(name))
	}
	sort.Slice(catalog, func(i, j int) bool { return catalog[i].Name < catalog[j].Name })
	return mux, catalog, links
}

func routes(boards map[string]board, policy originPolicy, store storage.Store, limit int, dataDir string, discover ...func() (map[string]board, error)) (http.Handler, *rpc.Service) {
	mux := http.NewServeMux()
	mux.Handle("GET /img", imageproxy.New(filepath.Join(dataDir, "images")))
	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, r *http.Request) { fmt.Fprintln(w, "ok") })
	files, catalog, links := boardRoutes(boards, policy.base)
	svc := rpc.New(store, links, limit)
	var mu sync.Mutex
	var next time.Time
	current := func(force bool) (*http.ServeMux, []catalogEntry) {
		mu.Lock()
		defer mu.Unlock()
		if len(discover) != 0 && (force || time.Now().After(next)) {
			next = time.Now().Add(time.Second)
			if fresh, err := discover[0](); err == nil && !reflect.DeepEqual(boards, fresh) {
				boards = fresh
				files, catalog, links = boardRoutes(boards, policy.base)
				svc.SetBoards(links)
			}
		}
		return files, catalog
	}
	mux.HandleFunc("GET /", func(w http.ResponseWriter, r *http.Request) {
		files, _ := current(false)
		_, match := files.Handler(r)
		remaining := strings.TrimPrefix(r.URL.EscapedPath(), strings.TrimPrefix(match, "GET "))
		// The primary board's prefix also matches paths to a scheme or ref just published.
		if match == "" || strings.HasPrefix(remaining, "~") || strings.HasPrefix(remaining, "@") {
			files, _ = current(true)
		}
		files.ServeHTTP(w, r)
	})
	mux.HandleFunc("GET /boards.json", func(w http.ResponseWriter, r *http.Request) {
		_, catalog := current(true)
		w.Header().Set("Content-Type", "application/json")
		w.Header().Set("Cache-Control", "no-cache")
		json.NewEncoder(w).Encode(catalog)
	})
	path, h := canvasv1connect.NewCanvasServiceHandler(svc, connect.WithReadMaxBytes(16<<10), connect.WithRequireConnectProtocolHeader())
	mux.Handle("POST "+path, http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		r.Body = http.MaxBytesReader(w, r.Body, 32<<10)
		if r.URL.Path == canvasv1connect.CanvasServiceWatchProcedure {
			w.Header().Set("X-Accel-Buffering", "no")
			w = watchWriter{w}
		}
		h.ServeHTTP(w, r)
	}))
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if !policy.allows(r) {
			http.Error(w, "untrusted origin", http.StatusForbidden)
			return
		}
		w.Header().Set("X-Content-Type-Options", "nosniff")
		w.Header().Set("X-Frame-Options", "SAMEORIGIN")
		mux.ServeHTTP(w, r)
	}), svc
}
