package main

import (
	"context"
	"encoding/json"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"

	"connectrpc.com/connect"
	v1 "designcanvas/server/gen/designcanvas/v1"
	api "designcanvas/server/gen/designcanvas/v1/canvasv1connect"
	"designcanvas/server/internal/storage"
)

func TestBoardVersions(t *testing.T) {
	out := t.TempDir()
	app := filepath.Join(out, "shop")
	commit := strings.Repeat("a", 40)
	write := func(name, value string) {
		t.Helper()
		path := filepath.Join(app, name)
		if err := os.MkdirAll(filepath.Dir(path), 0700); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(path, []byte(value), 0600); err != nil {
			t.Fatal(err)
		}
	}
	write("board/manifest.json", `{"app":"shop"}`)
	write("versions/one/current", commit)
	write("versions/one/"+commit+"/board/manifest.json", `{"app":"shop","ref":"topic/a#b","commit":"`+commit+`"}`)
	write("schemes/watch/versions/one/current", commit)
	write("schemes/watch/versions/one/"+commit+"/board/manifest.json", `{"app":"shop","ref":"topic/a#b","commit":"`+commit+`"}`)
	write("versions/pending/build.lock", "")
	write("../logs/board", "build complete")
	write("../logs/versions", "log")
	boards, err := discover("", out)
	if err != nil || len(boards) != 3 {
		t.Fatal(boards, err)
	}
	const room = "shop@topic%2Fa%23b"
	const path = "/shop/@topic%2Fa%23b/"
	store, err := storage.Open(filepath.Join(out, "test.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer store.Close()
	srv := httptest.NewUnstartedServer(nil)
	policy := newOriginPolicy(srv.Listener.Addr().String(), nil)
	h, _ := routes(boards, policy, store, 5, out)
	srv.Config.Handler = redirectRoot(h, path, policy)
	srv.Start()
	defer srv.Close()
	root, err := srv.Client().Get(srv.URL + "/?theme=dark")
	if err != nil {
		t.Fatal(err)
	}
	root.Body.Close()
	if root.Request.URL.RequestURI() != path+"?theme=dark" {
		t.Fatal(root.Request.URL)
	}
	res, err := srv.Client().Get(srv.URL + path + "manifest.json")
	if err != nil {
		t.Fatal(err)
	}
	defer res.Body.Close()
	var meta struct{ Ref string }
	if json.NewDecoder(res.Body).Decode(&meta) != nil || meta.Ref != "topic/a#b" || res.Header.Get("X-Canvas-Board") != room {
		t.Fatal(res.Status, meta)
	}
	watch, err := srv.Client().Get(srv.URL + path + "~watch/manifest.json")
	if err != nil {
		t.Fatal(err)
	}
	watch.Body.Close()
	if watch.StatusCode != 200 || watch.Header.Get("X-Canvas-Board") != "shop~watch@topic%2Fa%23b" {
		t.Fatal(watch.Status, watch.Header)
	}
	res, err = srv.Client().Get(srv.URL + "/shop/@missing/manifest.json")
	if err != nil {
		t.Fatal(err)
	}
	res.Body.Close()
	if res.StatusCode != 404 {
		t.Fatal(res.Status)
	}
	client := api.NewCanvasServiceClient(srv.Client(), srv.URL)
	ctx, cancel := context.WithTimeout(t.Context(), 5*time.Second)
	defer cancel()
	a := join(t, ctx, client, "shop", "Alice")
	b := join(t, ctx, client, room, "Ben")
	if len(a.snap.Users) != 1 || len(b.snap.Users) != 1 {
		t.Fatal("versions shared a room")
	}
	links, err := client.GetShareLinks(ctx, connect.NewRequest(&v1.GetShareLinksRequest{Board: room}))
	if err != nil || links.Msg.Urls[0] != srv.URL+path {
		t.Fatal(links, err)
	}
	write("versions/one/current", "../other")
	if _, err := discover("", out); err == nil {
		t.Fatal("unsafe build pointer accepted")
	}
}

func TestDiscoverPublishedSchemesWithoutRestart(t *testing.T) {
	parent := t.TempDir()
	out := filepath.Join(parent, "out")
	discoverBoards := func() (map[string]board, error) { return discover("", out) }
	store, err := storage.Open(filepath.Join(parent, "test.db"))
	if err != nil {
		t.Fatal(err)
	}
	defer store.Close()
	srv := httptest.NewUnstartedServer(nil)
	policy := newOriginPolicy(srv.Listener.Addr().String(), nil)
	boards, err := discoverBoards()
	if err != nil || len(boards) != 0 {
		t.Fatal(boards, err)
	}
	srv.Config.Handler, _ = routes(boards, policy, store, 5, out, discoverBoards)
	srv.Start()
	defer srv.Close()

	publish := func(dir, module string) {
		t.Helper()
		dir = filepath.Join(out, dir)
		if err := os.MkdirAll(dir, 0700); err != nil {
			t.Fatal(err)
		}
		manifest := `{"app":"shop","scheme":"` + module + `","schemes":[` +
			`{"module":":phone","label":"Phone","path":"/shop/"},` +
			`{"module":":wear","label":"Watch","path":"/shop/~wear/"}]}`
		tmp := filepath.Join(dir, "manifest.tmp")
		if err := os.WriteFile(tmp, []byte(manifest), 0600); err != nil {
			t.Fatal(err)
		}
		if err := os.Rename(tmp, filepath.Join(dir, "manifest.json")); err != nil {
			t.Fatal(err)
		}
	}
	get := func(path, want string) {
		t.Helper()
		res, err := srv.Client().Get(srv.URL + path + "manifest.json")
		if err != nil {
			t.Fatal(err)
		}
		defer res.Body.Close()
		if res.StatusCode != 200 || res.Header.Get("X-Canvas-Board") != want {
			t.Fatal(path, res.Status, res.Header)
		}
	}
	publish("shop/board", ":phone")
	get("/shop/", "shop")
	client := api.NewCanvasServiceClient(srv.Client(), srv.URL)
	ctx, cancel := context.WithTimeout(t.Context(), 5*time.Second)
	defer cancel()
	a := join(t, ctx, client, "shop", "Alice")

	publish("shop/schemes/wear/board", ":wear")
	get("/shop/~wear/", "shop~wear")
	standalone, err := discover(filepath.Join(out, "shop/schemes/wear/board"), "")
	if err != nil || standalone["shop~wear"].path != "/" {
		t.Fatal(standalone, err)
	}
	res, err := srv.Client().Get(srv.URL + "/boards.json")
	if err != nil {
		t.Fatal(err)
	}
	defer res.Body.Close()
	var catalog []catalogEntry
	if err := json.NewDecoder(res.Body).Decode(&catalog); err != nil {
		t.Fatal(err)
	}
	if len(catalog) != 2 || catalog[1].Scheme == nil || *catalog[1].Scheme != ":wear" ||
		len(catalog[1].Schemes) != 2 || catalog[1].Schemes[1].Path != "/shop/~wear/" {
		t.Fatalf("unexpected catalog: %+v", catalog)
	}
	b := join(t, ctx, client, "shop~wear", "Ben")
	c := join(t, ctx, client, "shop", "Chris")
	if len(a.snap.Users) != 1 || len(b.snap.Users) != 1 || len(c.snap.Users) != 2 {
		t.Fatal("rediscovery reset the existing room or mixed the schemes")
	}
}
