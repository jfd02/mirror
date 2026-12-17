// Package room owns the short-lived state of one board. Published messages
// are immutable. No network or disk I/O runs under the presence mutex.
package room

import (
	"crypto/rand"
	"encoding/hex"
	"errors"
	"sync"
	"time"

	v1 "designcanvas/server/gen/designcanvas/v1"
)

var (
	ErrFull     = errors.New("board is full")
	ErrSession  = errors.New("session expired")
	ErrWatching = errors.New("session already watching")
	ErrRate     = errors.New("too many updates")
)

const (
	Lease    = 5 * time.Second
	maxBurst = 6
)

type Room struct {
	// Serializes a store mutation and its broadcast with snapshot + subscribe.
	Comments sync.Mutex
	mu       sync.Mutex
	limit    int
	tabs     map[string]*tab
}

type tab struct {
	user     *v1.User
	lastSeen time.Time
	watch    *Watch
	cursor   *v1.Cursor
	budget   float64
	updated  time.Time
}

type Watch struct {
	Events chan *v1.Event
	Done   chan struct{}
}

func New(limit int) *Room {
	return &Room{limit: limit, tabs: make(map[string]*tab)}
}

func ID() string {
	var b [16]byte
	rand.Read(b[:])
	return hex.EncodeToString(b[:])
}

func (r *Room) Join(board string, u *v1.User) (string, error) {
	r.mu.Lock()
	defer r.mu.Unlock()
	if len(r.tabs) >= r.limit {
		return "", ErrFull
	}
	id := board + "/" + ID()
	now := time.Now()
	r.tabs[id] = &tab{user: u, lastSeen: now, updated: now, budget: maxBurst}
	return id, nil
}

func (r *Room) User(id string) (*v1.User, error) {
	r.mu.Lock()
	defer r.mu.Unlock()
	t := r.tabs[id]
	if t == nil || t.watch == nil {
		return nil, ErrSession
	}
	t.lastSeen = time.Now()
	return t.user, nil
}

// Reject invalid or duplicate streams before loading a snapshot. Subscribe
// checks again under the lock because an expiry can race the disk read.
func (r *Room) CheckWatch(id string) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	t := r.tabs[id]
	if t == nil {
		return ErrSession
	}
	if t.watch != nil {
		return ErrWatching
	}
	return nil
}

func (r *Room) Subscribe(id string, comments []*v1.Comment) (*Watch, *v1.Snapshot, error) {
	r.mu.Lock()
	defer r.mu.Unlock()
	t := r.tabs[id]
	if t == nil {
		return nil, nil, ErrSession
	}
	if t.watch != nil {
		return nil, nil, ErrWatching
	}
	t.watch = &Watch{Events: make(chan *v1.Event, 128), Done: make(chan struct{})}
	t.lastSeen = time.Now()
	r.publishUser(t, t)
	snap := &v1.Snapshot{Self: t.user, Comments: comments, ServerMs: t.lastSeen.UnixMilli()}
	seen := map[string]bool{}
	for _, other := range r.tabs {
		if other.watch == nil {
			continue
		}
		if !seen[other.user.Id] {
			snap.Users = append(snap.Users, other.user)
			seen[other.user.Id] = true
		}
		if other.cursor != nil {
			snap.Cursors = append(snap.Cursors, other.cursor)
		}
	}
	return t.watch, snap, nil
}

func (r *Room) publishUser(t, except *tab) {
	for _, other := range r.tabs {
		if other.user.Id == t.user.Id {
			other.user = t.user
		}
	}
	r.broadcast(&v1.Event{Kind: &v1.Event_Joined{Joined: t.user}}, except)
}

func (r *Room) Rename(id, name string) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	t := r.tabs[id]
	if t == nil || t.watch == nil {
		return ErrSession
	}
	t.user = &v1.User{Id: t.user.Id, Name: name, Color: t.user.Color}
	r.publishUser(t, nil)
	return nil
}

func (r *Room) Move(id string, c *v1.Cursor) error {
	r.mu.Lock()
	defer r.mu.Unlock()
	t := r.tabs[id]
	if t == nil || t.watch == nil {
		return ErrSession
	}
	now := time.Now()
	t.budget = min(maxBurst, t.budget+now.Sub(t.updated).Seconds()*30)
	t.updated = now
	if t.budget < 1 {
		return ErrRate
	}
	t.budget--
	t.lastSeen = now
	// The most recently active tab owns this user's pointer.
	for _, other := range r.tabs {
		if other.user.Id == t.user.Id {
			other.cursor = nil
		}
	}
	c.UserId = t.user.Id
	c.AtMs = now.UnixMilli()
	t.cursor = c
	r.broadcast(&v1.Event{Kind: &v1.Event_Cursor{Cursor: c}}, t)
	return nil
}

func (r *Room) Publish(ev *v1.Event) {
	r.mu.Lock()
	defer r.mu.Unlock()
	r.broadcast(ev, nil)
}

// Reading a thread only updates other sessions of the same identity.
func (r *Room) PublishRead(reader string, read *v1.ThreadRead) {
	r.mu.Lock()
	defer r.mu.Unlock()
	ev := &v1.Event{Kind: &v1.Event_Read{Read: read}}
	for _, t := range r.tabs {
		if t.user.Id == reader && t.watch != nil {
			t.watch.send(ev)
		}
	}
}

// On overflow force a fresh snapshot. Even a last cursor or selection
// may never be superseded. Don't block other viewers behind a slow reader.
func (r *Room) broadcast(ev *v1.Event, except *tab) {
	for _, t := range r.tabs {
		if t == except || t.watch == nil {
			continue
		}
		t.watch.send(ev)
	}
}

func (w *Watch) send(ev *v1.Event) {
	select {
	case <-w.Done:
	case w.Events <- ev:
	default:
		close(w.Done)
	}
}

func (r *Room) Leave(id string) {
	r.mu.Lock()
	defer r.mu.Unlock()
	r.remove(id)
}

func (r *Room) remove(id string) {
	t := r.tabs[id]
	delete(r.tabs, id)
	if t == nil || t.watch == nil {
		return
	}
	select {
	case <-t.watch.Done:
	default:
		close(t.watch.Done)
	}
	for _, other := range r.tabs {
		if other.watch != nil && other.user.Id == t.user.Id {
			if t.cursor != nil {
				r.broadcast(&v1.Event{Kind: &v1.Event_Cursor{Cursor: &v1.Cursor{UserId: t.user.Id, Hidden: true}}}, nil)
			}
			return
		}
	}
	r.broadcast(&v1.Event{Kind: &v1.Event_LeftUserId{LeftUserId: t.user.Id}}, nil)
}

func (r *Room) Expire(now time.Time) {
	r.mu.Lock()
	defer r.mu.Unlock()
	for id, t := range r.tabs {
		if now.Sub(t.lastSeen) >= Lease {
			r.remove(id)
		}
	}
}
