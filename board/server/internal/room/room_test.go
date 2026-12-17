package room

import (
	"sync"
	"testing"
	"time"

	v1 "designcanvas/server/gen/designcanvas/v1"
)

func watch(t *testing.T, r *Room, user string) (string, *Watch, *v1.Snapshot) {
	t.Helper()
	id, err := r.Join("a", &v1.User{Id: user, Name: user})
	if err != nil {
		t.Fatal(err)
	}
	w, snap, err := r.Subscribe(id, nil)
	if err != nil {
		t.Fatal(err)
	}
	return id, w, snap
}

func TestTabsAndExpiry(t *testing.T) {
	r := New(3)
	_, viewer, _ := watch(t, r, "viewer")
	a, _, _ := watch(t, r, "author")
	<-viewer.Events
	b, _, snap := watch(t, r, "author")
	<-viewer.Events
	if len(snap.Users) != 2 {
		t.Fatal(snap)
	}
	if _, err := r.Join("a", nil); err != ErrFull {
		t.Fatal(err)
	}
	if _, _, err := r.Subscribe(a, nil); err != ErrWatching {
		t.Fatal(err)
	}
	if err := r.Move(a, &v1.Cursor{X: 2}); err != nil {
		t.Fatal(err)
	}
	if ev := <-viewer.Events; ev.GetCursor().GetX() != 2 {
		t.Fatal(ev)
	}
	r.Leave(a)
	if ev := <-viewer.Events; !ev.GetCursor().GetHidden() {
		t.Fatal(ev)
	}
	r.Leave(b)
	if ev := <-viewer.Events; ev.GetLeftUserId() != "author" {
		t.Fatal(ev)
	}
	r.Join("a", &v1.User{Id: "abandoned"})
	r.Expire(time.Now().Add(Lease))
	select {
	case <-viewer.Done:
	default:
		t.Fatal("watch leaked")
	}
	if len(r.tabs) != 0 {
		t.Fatal("expired sessions retained")
	}
}

func TestRateAndOverflow(t *testing.T) {
	r := New(3)
	a, w, _ := watch(t, r, "a")
	for range maxBurst {
		if err := r.Move(a, &v1.Cursor{}); err != nil {
			t.Fatal(err)
		}
	}
	if err := r.Move(a, &v1.Cursor{}); err != ErrRate {
		t.Fatal(err)
	}
	for range cap(w.Events) + 1 {
		r.Publish(&v1.Event{})
	}
	select {
	case <-w.Done:
	default:
		t.Fatal("slow client didn't disconnect")
	}
	r.Leave(a)
	if err := r.Move(a, &v1.Cursor{}); err != ErrSession {
		t.Fatal(err)
	}
}

func TestConcurrentPresence(t *testing.T) {
	r := New(24)
	var wg sync.WaitGroup
	for range 20 {
		id, _, _ := watch(t, r, ID())
		wg.Go(func() {
			for range 100 {
				r.Rename(id, "guest")
				r.Move(id, &v1.Cursor{})
				r.User(id)
			}
			r.Leave(id)
		})
	}
	wg.Wait()
	if len(r.tabs) != 0 {
		t.Fatal("leaked sessions")
	}
}
