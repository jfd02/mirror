package rpc

import (
	"math"
	"testing"

	"connectrpc.com/connect"
	v1 "designcanvas/server/gen/designcanvas/v1"
	"designcanvas/server/internal/storage"
)

func TestReview(t *testing.T) {
	ctx := t.Context()
	path := t.TempDir() + "/room.db"
	db, err := storage.Open(path)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	s := New(db, map[string]string{"app": "/", "other": "/b/"}, 5)
	join := func(board, name string) string {
		r := s.rooms[board]
		id, err := r.Join(board, &v1.User{Id: name, Name: name})
		if err != nil {
			t.Fatal(err)
		}
		if _, _, err := s.subscribe(ctx, r, board, id); err != nil {
			t.Fatal(err)
		}
		return id
	}
	a, b, other := join("app", "Ada"), join("app", "Ben"), join("other", "Ada")
	add := func(anchor *v1.PinAnchor, person string) (*connect.Response[v1.AddCommentResponse], error) {
		return s.AddComment(ctx, connect.NewRequest(&v1.AddCommentRequest{Session: a, Comment: &v1.Comment{
			Body: "Hi @Ben", PreviewId: "button", Review: &v1.Review{Anchor: anchor, EditedMs: 123, Reactions: []*v1.Reaction{{UserId: "Ben", Emoji: "👀"}}, Mentions: []*v1.Mention{{Name: "Ben", UserId: person}}},
		}}))
	}
	for _, anchor := range []*v1.PinAnchor{{X: 1.1}, {Y: math.NaN()}, {ElementX: -1}} {
		if _, err := add(anchor, "Ben"); connect.CodeOf(err) != connect.CodeInvalidArgument {
			t.Fatal(err)
		}
	}
	if _, err := add(nil, "unknown"); connect.CodeOf(err) != connect.CodeInvalidArgument {
		t.Fatal(err)
	}
	result, err := add(&v1.PinAnchor{X: .2, Y: .5, Path: "/c-Text:0"}, "Ben")
	if err != nil {
		t.Fatal(err)
	}
	root := result.Msg.Comment
	if root.Review.EditedMs != 0 || len(root.Review.Reactions) != 0 {
		t.Fatal("trusted client metadata")
	}
	edit := func(session, body string) error {
		_, err := s.EditComment(ctx, connect.NewRequest(&v1.EditCommentRequest{Session: session, Id: root.Id, Body: body}))
		return err
	}
	if err := edit(other, "a"); connect.CodeOf(err) != connect.CodeNotFound {
		t.Fatal(err)
	}
	if err := edit(b, "b"); connect.CodeOf(err) != connect.CodePermissionDenied {
		t.Fatal(err)
	}
	if err := edit(a, " "); connect.CodeOf(err) != connect.CodeInvalidArgument {
		t.Fatal(err)
	}
	if err := edit(a, "fixed"); err != nil {
		t.Fatal(err)
	}
	for _, active := range []bool{true, false, true, true} {
		if _, err := s.React(ctx, connect.NewRequest(&v1.ReactRequest{Session: b, Id: root.Id, Emoji: "👍", Active: active})); err != nil {
			t.Fatal(err)
		}
	}
	if _, err := s.ReadThread(ctx, connect.NewRequest(&v1.ReadThreadRequest{Session: b, Read: &v1.ThreadRead{Id: root.Id, ThroughMs: root.CreatedMs}})); err != nil {
		t.Fatal(err)
	}
	reopened, err := storage.Open(path)
	if err != nil {
		t.Fatal(err)
	}
	defer reopened.Close()
	saved, err := reopened.Get(ctx, root.Id)
	if err != nil || saved.Body != "fixed" || saved.Review.Anchor.X != .2 || saved.Review.EditedMs == 0 || len(saved.Review.Reactions) != 1 || saved.Review.Reactions[0].UserId != "Ben" || len(saved.Review.Mentions) > 0 {
		t.Fatal(saved, err)
	}
	for name, count := range map[string]int{"Ada": 0, "Ben": 1} {
		reads, err := reopened.Reads(ctx, "app", name)
		if err != nil || len(reads) != count {
			t.Fatal(reads, err)
		}
	}
	if people, err := reopened.Reviewers(ctx, "other"); err != nil || len(people) != 1 {
		t.Fatal(people, err)
	}
}
