package main

import (
	"context"
	"encoding/json"
	"fmt"
	"net/http"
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

func setup(t *testing.T, trusted ...string) (api.CanvasServiceClient, string, string) {
	t.Helper()
	var configured origins
	for _, raw := range trusted {
		if err := configured.add(raw); err != nil {
			t.Fatal(err)
		}
	}
	out := t.TempDir()
	for _, name := range []string{"a", "b"} {
		dir := filepath.Join(out, name, "board")
		if err := os.MkdirAll(dir, 0700); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(filepath.Join(dir, "manifest.json"), []byte(fmt.Sprintf(`{"app":%q}`, name)), 0600); err != nil {
			t.Fatal(err)
		}
	}
	boards, err := discover("", out)
	if err != nil {
		t.Fatal(err)
	}
	db := filepath.Join(out, "comments #1.db")
	store, err := storage.Open(db)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { store.Close() })
	srv := httptest.NewUnstartedServer(nil)
	addr := srv.Listener.Addr().String()
	h, _ := routes(boards, newOriginPolicy(addr, configured), store, 5, out)
	srv.Config.Handler = h
	srv.Start()
	t.Cleanup(srv.Close)
	return api.NewCanvasServiceClient(srv.Client(), srv.URL), srv.URL, db
}

func TestTailnetHosting(t *testing.T) {
	const external = "http://studio.example.ts.net:8737"
	client, base, _ := setup(t, external, "https://studio")
	req := connect.NewRequest(&v1.GetShareLinksRequest{Board: "a"})
	// A proxy forwarding to the listener rewrites Host and preserves Origin.
	req.Header().Set("Origin", external)
	res, err := client.GetShareLinks(t.Context(), req)
	if err != nil {
		t.Fatal(err)
	}
	if len(res.Msg.Urls) != 1 || res.Msg.Urls[0] != external+"/a/" {
		t.Fatalf("unexpected share links %v", res.Msg.Urls)
	}
	for _, tc := range []struct {
		host, origin string
		status       int
	}{
		{"studio.example.ts.net:8737", external, 200},
		{"studio", "https://studio", 200},
		{"studio", external, 403},
		{"other.example.ts.net:8737", external, 403},
	} {
		r, _ := http.NewRequest("GET", base+"/a/manifest.json", nil)
		r.Host = tc.host
		r.Header.Set("Origin", tc.origin)
		resp, err := http.DefaultClient.Do(r)
		if err != nil {
			t.Fatal(err)
		}
		resp.Body.Close()
		if resp.StatusCode != tc.status {
			t.Errorf("%s %s: got %d, want %d", tc.host, tc.origin, resp.StatusCode, tc.status)
		}
	}
}

func TestHosting(t *testing.T) {
	_, base, _ := setup(t)
	for _, tc := range []struct {
		path, origin string
		status       int
	}{
		{"/img", "", 400}, {"/img", "https://other.invalid", 403},
		{"/healthz", "", 200}, {"/a/manifest.json", base, 200}, {"/b/manifest.json", "", 200}, {"/c/manifest.json", "", 404}, {"/a/manifest.json", "https://other.invalid", 403},
	} {
		req, _ := http.NewRequest("GET", base+tc.path, nil)
		if tc.origin != "" {
			req.Header.Set("Origin", tc.origin)
		}
		res, err := http.DefaultClient.Do(req)
		if err != nil {
			t.Fatal(err)
		}
		res.Body.Close()
		if res.StatusCode != tc.status {
			t.Errorf("%s: %d", tc.path, res.StatusCode)
		}
		if tc.status == 200 && strings.HasSuffix(tc.path, "json") &&
			(res.Header.Get("X-Design-Canvas") != "v1" || res.Header.Get("X-Canvas-Images") != "proxy") {
			t.Error("discovery header missing")
		}
	}
	for _, addr := range []string{":8737", "0.0.0.0:0", "[::]:0", "203.0.113.2:0"} {
		if ln, err := listen(addr); err == nil {
			ln.Close()
			t.Fatalf("accepted %s", addr)
		}
	}
}

type tab struct {
	id    string
	watch *connect.ServerStreamForClient[v1.Event]
	snap  *v1.Snapshot
}

func (a tab) next(t *testing.T) *v1.Event {
	t.Helper()
	for a.watch.Receive() {
		if ev := a.watch.Msg(); ev.Kind != nil {
			return ev
		}
	}
	t.Fatalf("watch: %v", a.watch.Err())
	return nil
}
func join(t *testing.T, ctx context.Context, c api.CanvasServiceClient, board, name string) tab {
	t.Helper()
	j, err := c.Join(ctx, connect.NewRequest(&v1.JoinRequest{Board: board, Name: name}))
	if err != nil {
		t.Fatal(err)
	}
	w, err := c.Watch(ctx, connect.NewRequest(&v1.WatchRequest{Session: j.Msg.Session}))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { w.Close() })
	a := tab{id: j.Msg.Session, watch: w}
	a.snap = a.next(t).GetSnapshot()
	if a.snap == nil {
		t.Fatal("missing snapshot")
	}
	return a
}

func TestMultiplayer(t *testing.T) {
	client, _, db := setup(t)
	ctx, cancel := context.WithTimeout(t.Context(), 10*time.Second)
	defer cancel()
	a := join(t, ctx, client, "a", "Ada")
	bctx, disconnect := context.WithCancel(ctx)
	defer disconnect()
	b := join(t, bctx, client, "a", "Ben")
	other := join(t, ctx, client, "b", "C")
	if len(other.snap.Users) != 1 || len(b.snap.Users) != 2 || a.next(t).GetJoined().GetName() != "Ben" {
		t.Fatal("incorrect users")
	}
	_, err := client.MoveCursor(ctx, connect.NewRequest(&v1.MoveCursorRequest{Session: b.id, Cursor: &v1.Cursor{X: 101, UserId: "spoof"}}))
	if err != nil {
		t.Fatal(err)
	}
	if c := a.next(t).GetCursor(); c.GetX() != 101 || c.UserId != b.snap.Self.Id {
		t.Fatal(c)
	}
	add, err := client.AddComment(ctx, connect.NewRequest(&v1.AddCommentRequest{Session: a.id, Comment: &v1.Comment{Body: " Hi "}}))
	if err != nil {
		t.Fatal(err)
	}
	id := add.Msg.Comment.Id
	if a.next(t).GetComment().GetBody() != "Hi" || b.next(t).GetComment().GetId() != id {
		t.Fatal("missing comment")
	}
	_, err = client.ResolveComment(ctx, connect.NewRequest(&v1.ResolveCommentRequest{Session: other.id, Id: id}))
	if connect.CodeOf(err) != connect.CodeNotFound {
		t.Fatal(err)
	}
	_, err = client.DeleteComment(ctx, connect.NewRequest(&v1.DeleteCommentRequest{Session: b.id, Id: id}))
	if connect.CodeOf(err) != connect.CodePermissionDenied {
		t.Fatal(err)
	}
	_, err = client.AddComment(ctx, connect.NewRequest(&v1.AddCommentRequest{Session: b.id, Comment: &v1.Comment{Body: "reply", ParentId: id}}))
	if err != nil {
		t.Fatal(err)
	}
	if a.next(t).GetComment().GetParentId() != id {
		t.Fatal("missing reply")
	}
	_, err = client.ResolveComment(ctx, connect.NewRequest(&v1.ResolveCommentRequest{Session: b.id, Id: id, Resolved: true}))
	if err != nil || a.next(t).GetComment().GetResolvedBy() != "Ben" {
		t.Fatal("resolution", err)
	}
	reopened, err := storage.Open(db)
	if err != nil {
		t.Fatal(err)
	}
	defer reopened.Close()
	rows, err := reopened.List(ctx, "a")
	if err != nil || len(rows) != 2 || !rows[0].Resolved {
		t.Fatal(rows, err)
	}
	if _, err = client.DeleteComment(ctx, connect.NewRequest(&v1.DeleteCommentRequest{Session: a.id, Id: id})); err != nil {
		t.Fatal(err)
	}
	for range 2 {
		if a.next(t).GetDeletedCommentId() == "" {
			t.Fatal("missing deletion")
		}
	}
	disconnect()
	if a.next(t).GetLeftUserId() != b.snap.Self.Id {
		t.Fatal("cursor leaked")
	}
	if rows, err = reopened.List(ctx, "a"); err != nil || len(rows) != 0 {
		t.Fatal(rows, err)
	}
}

func TestValidation(t *testing.T) {
	c, _, _ := setup(t)
	ctx, cancel := context.WithTimeout(t.Context(), 5*time.Second)
	defer cancel()
	for _, m := range []*v1.JoinRequest{{Board: "x", Name: "bad"}, {Board: "a", Name: " "}, {Board: "a", Name: strings.Repeat("界", 41)}} {
		if _, err := c.Join(ctx, connect.NewRequest(m)); connect.CodeOf(err) != connect.CodeInvalidArgument {
			t.Fatal(err)
		}
	}
	a := join(t, ctx, c, "a", strings.Repeat("界", 40))
	for _, body := range []string{" ", strings.Repeat("x", 2001)} {
		_, err := c.AddComment(ctx, connect.NewRequest(&v1.AddCommentRequest{Session: a.id, Comment: &v1.Comment{Body: body}}))
		if connect.CodeOf(err) != connect.CodeInvalidArgument {
			t.Fatal(err)
		}
	}
	for _, cursor := range []*v1.Cursor{nil, {X: 1e12}, {Viewport: &v1.Viewport{Zoom: -1}}} {
		_, err := c.MoveCursor(ctx, connect.NewRequest(&v1.MoveCursorRequest{Session: a.id, Cursor: cursor}))
		if connect.CodeOf(err) != connect.CodeInvalidArgument {
			t.Fatal(err)
		}
	}
}

func TestBoardMenu(t *testing.T) {
	_, base, _ := setup(t)
	response, err := http.Get(base + "/boards.json")
	if err != nil {
		t.Fatal(err)
	}
	defer response.Body.Close()
	var items []catalogEntry
	if err := json.NewDecoder(response.Body).Decode(&items); err != nil {
		t.Fatal(err)
	}
	if len(items) != 2 || items[0].Title != "a" || items[0].Path != "/a/" || items[1].Path != "/b/" {
		t.Fatalf("unexpected menu %v", items)
	}
}
