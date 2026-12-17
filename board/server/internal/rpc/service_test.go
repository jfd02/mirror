package rpc

import (
	"context"
	"strings"
	"testing"
	"time"

	"connectrpc.com/connect"
	v1 "designcanvas/server/gen/designcanvas/v1"
	"designcanvas/server/internal/storage"
)

// Pause Watch after the database read, right where an unguarded mutation
// could be lost between List and Subscribe.
type pausedStore struct {
	storage.Store
	read   chan struct{}
	resume chan struct{}
}

func (p *pausedStore) List(ctx context.Context, board string) ([]*v1.Comment, error) {
	comments, err := p.Store.List(ctx, board)
	close(p.read)
	<-p.resume
	return comments, err
}

func TestSnapshotAndSubscribe(t *testing.T) {
	db, err := storage.Open(t.TempDir() + "/room.db")
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	p := &pausedStore{db, make(chan struct{}), make(chan struct{})}
	service := New(p, map[string]string{"app": "/"}, 4)
	r := service.rooms["app"]
	a, _ := r.Join("app", &v1.User{Id: "a"})
	if _, _, err := r.Subscribe(a, nil); err != nil {
		t.Fatal(err)
	}
	b, _ := r.Join("app", &v1.User{Id: "b"})
	result := make(chan error, 1)
	go func() {
		w, snap, err := service.subscribe(t.Context(), r, "app", b)
		if err == nil {
			if len(snap.Comments) != 0 {
				t.Error("unexpected comment in earlier snapshot")
			}
			select {
			case ev := <-w.Events:
				if ev.GetComment().GetBody() != "during watch" {
					t.Errorf("unexpected event %v", ev)
				}
			case <-time.After(3 * time.Second):
				err = context.DeadlineExceeded
			}
		}
		result <- err
	}()
	<-p.read
	if r.Comments.TryLock() {
		r.Comments.Unlock()
		t.Error("snapshot lock released before subscription")
	}
	if err := r.Move(a, &v1.Cursor{X: 1}); err != nil {
		t.Error(err)
	}
	close(p.resume)
	_, err = service.AddComment(t.Context(), connect.NewRequest(&v1.AddCommentRequest{Session: a, Comment: &v1.Comment{Body: "during watch"}}))
	if err != nil {
		t.Fatal(err)
	}
	if err := <-result; err != nil {
		t.Fatal(err)
	}
}

func TestIdentity(t *testing.T) {
	s := New(nil, map[string]string{"app": "/"}, 4)
	join := func(key, id string) *v1.User {
		result, err := s.Join(t.Context(), connect.NewRequest(&v1.JoinRequest{
			Board: "app", Name: "用户", IdentityKey: key, UserId: id,
		}))
		if err != nil {
			t.Fatal(err)
		}
		return result.Msg.User
	}
	key := strings.Repeat("ab", 16)
	a := join(key, "")
	b := join(key, "")
	if a.Id == key || a.Id != b.Id || a.Color != b.Color {
		t.Fatal("unstable or exposed key")
	}
	if join("", a.Id).Id == a.Id || join(a.Id, "").Id == a.Id {
		t.Fatal("public id can impersonate author")
	}
}

func TestFeatureComment(t *testing.T) {
	db, err := storage.Open(t.TempDir() + "/room.db")
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	service := New(db, map[string]string{"app": "/"}, 4)
	r := service.rooms["app"]
	session, _ := r.Join("app", &v1.User{Id: "a"})
	if _, _, err := r.Subscribe(session, nil); err != nil {
		t.Fatal(err)
	}
	add := func(parent, feature string) string {
		c, err := service.AddComment(t.Context(), connect.NewRequest(&v1.AddCommentRequest{
			Session: session, Comment: &v1.Comment{Body: "background", ParentId: parent, Feature: feature, Theme: "dark"},
		}))
		if err != nil {
			t.Fatal(err)
		}
		return c.Msg.Comment.Id
	}
	root := add("", "settings")
	reply := add(root, "different")
	for _, id := range []string{root, reply} {
		c, err := db.Get(t.Context(), id)
		if err != nil || c.GetFeature() != "settings" || c.GetTheme() != "dark" {
			t.Fatalf("lost thread feature: %v %v", c, err)
		}
	}
}
