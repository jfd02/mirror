package rpc

import (
	"context"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"fmt"
	"log/slog"
	"math"
	"strings"
	"sync"
	"time"
	"unicode"
	"unicode/utf8"

	"connectrpc.com/connect"
	v1 "designcanvas/server/gen/designcanvas/v1"
	"designcanvas/server/internal/room"
	"designcanvas/server/internal/storage"
)

type Service struct {
	store storage.Store
	mu    sync.RWMutex
	rooms map[string]*room.Room
	links map[string]string
	limit int
}

func New(store storage.Store, links map[string]string, limit int) *Service {
	s := &Service{store: store, limit: limit, rooms: map[string]*room.Room{}}
	s.SetBoards(links)
	return s
}

// A publication can add a board while existing sessions are active.
func (s *Service) SetBoards(links map[string]string) {
	s.mu.Lock()
	defer s.mu.Unlock()
	for board := range links {
		if s.rooms[board] == nil {
			s.rooms[board] = room.New(s.limit)
		}
	}
	s.links = links
}

func (s *Service) Reap(ctx context.Context) {
	ticker := time.NewTicker(time.Second)
	defer ticker.Stop()
	for {
		select {
		case <-ctx.Done():
			return
		case now := <-ticker.C:
			s.mu.RLock()
			for _, r := range s.rooms {
				r.Expire(now)
			}
			s.mu.RUnlock()
		}
	}
}

func invalid(msg string) error { return connect.NewError(connect.CodeInvalidArgument, errors.New(msg)) }

func failure(err error) error {
	switch err {
	case room.ErrSession:
		return connect.NewError(connect.CodeUnauthenticated, err)
	case room.ErrFull, room.ErrRate, storage.ErrFull:
		return connect.NewError(connect.CodeResourceExhausted, err)
	case room.ErrWatching:
		return connect.NewError(connect.CodeAlreadyExists, err)
	case context.Canceled, context.DeadlineExceeded:
		return err
	default:
		slog.Error("comment storage", "err", err)
		return connect.NewError(connect.CodeInternal, errors.New("comment storage unavailable"))
	}
}

func (s *Service) lookup(session string) (*room.Room, string, error) {
	board, _, _ := strings.Cut(session, "/")
	s.mu.RLock()
	r := s.rooms[board]
	s.mu.RUnlock()
	if r == nil {
		return nil, "", failure(room.ErrSession)
	}
	return r, board, nil
}

// Keep the colour stable across rooms and restarts. Darken the bright
// yellow/green/cyan sector so white initials stay legible.
func colorFor(hash [32]byte) string {
	hue := int(hash[0]) * 360 / 256
	lightness := 40
	if hue >= 30 && hue < 190 {
		lightness = 28
	}
	return fmt.Sprintf("hsl(%d 68%% %d%%)", hue, lightness)
}

func validName(name string) bool {
	return name != "" && utf8.RuneCountInString(name) <= 40 && strings.IndexFunc(name, unicode.IsControl) < 0
}

func (s *Service) Join(_ context.Context, req *connect.Request[v1.JoinRequest]) (*connect.Response[v1.JoinResponse], error) {
	m := req.Msg
	s.mu.RLock()
	r := s.rooms[m.Board]
	_, hosted := s.links[m.Board]
	s.mu.RUnlock()
	name := strings.TrimSpace(m.Name)
	if !hosted || r == nil || !validName(name) {
		return nil, invalid("expected a hosted board and a name of 1–40 characters")
	}
	key := m.IdentityKey
	if key == "" {
		key = room.ID()
	}
	raw, err := hex.DecodeString(key)
	if err != nil || len(raw) != 16 {
		return nil, invalid("invalid identity key")
	}
	hash := sha256.Sum256(raw)
	u := &v1.User{Id: hex.EncodeToString(hash[:16]), Name: name, Color: colorFor(hash)}
	id, err := r.Join(m.Board, u)
	if err != nil {
		return nil, failure(err)
	}
	return connect.NewResponse(&v1.JoinResponse{User: u, Session: id}), nil
}

func (s *Service) subscribe(ctx context.Context, r *room.Room, board, id string) (*room.Watch, *v1.Snapshot, error) {
	r.Comments.Lock()
	defer r.Comments.Unlock()
	if err := r.CheckWatch(id); err != nil {
		return nil, nil, err
	}
	comments, err := s.store.List(ctx, board)
	if err != nil {
		return nil, nil, err
	}
	watch, snap, err := r.Subscribe(id, comments)
	if err != nil {
		return nil, nil, err
	}
	if err = s.store.Remember(ctx, board, snap.Self); err == nil {
		snap.Reviewers, err = s.store.Reviewers(ctx, board)
	}
	if err == nil {
		snap.Reads, err = s.store.Reads(ctx, board, snap.Self.Id)
	}
	if err != nil {
		r.Leave(id)
		return nil, nil, err
	}
	return watch, snap, nil
}

func (s *Service) Watch(ctx context.Context, req *connect.Request[v1.WatchRequest], stream *connect.ServerStream[v1.Event]) error {
	id := req.Msg.Session
	r, board, err := s.lookup(id)
	if err != nil {
		return err
	}
	watch, snap, err := s.subscribe(ctx, r, board, id)
	if err != nil {
		return failure(err)
	}
	defer r.Leave(id)
	if err := stream.Send(&v1.Event{Kind: &v1.Event_Snapshot{Snapshot: snap}}); err != nil {
		return err
	}
	heartbeat := time.NewTicker(2 * time.Second)
	defer heartbeat.Stop()
	for {
		var ev *v1.Event
		select {
		case <-ctx.Done():
			return nil
		case <-watch.Done:
			return connect.NewError(connect.CodeUnavailable, errors.New("watch expired; resync"))
		case ev = <-watch.Events:
		case <-heartbeat.C:
			ev = &v1.Event{}
		}
		if err := stream.Send(ev); err != nil {
			return err
		}
	}
}

func (s *Service) Ping(_ context.Context, req *connect.Request[v1.PingRequest]) (*connect.Response[v1.PingResponse], error) {
	r, _, err := s.lookup(req.Msg.Session)
	if err != nil {
		return nil, err
	}
	if _, err = r.User(req.Msg.Session); err != nil {
		return nil, failure(err)
	}
	return connect.NewResponse(&v1.PingResponse{}), nil
}

func (s *Service) Rename(ctx context.Context, req *connect.Request[v1.RenameRequest]) (*connect.Response[v1.RenameResponse], error) {
	r, board, err := s.lookup(req.Msg.Session)
	if err != nil {
		return nil, err
	}
	name := strings.TrimSpace(req.Msg.Name)
	if !validName(name) {
		return nil, invalid("invalid name")
	}
	r.Comments.Lock()
	defer r.Comments.Unlock()
	u, err := r.User(req.Msg.Session)
	if err != nil {
		return nil, failure(err)
	}
	if err = s.store.Remember(ctx, board, &v1.User{Id: u.Id, Name: name, Color: u.Color}); err != nil {
		return nil, failure(err)
	}
	if err = r.Rename(req.Msg.Session, name); err != nil {
		return nil, failure(err)
	}
	return connect.NewResponse(&v1.RenameResponse{}), nil
}

func point(x, y float64) bool { return math.Abs(x) <= 1e8 && math.Abs(y) <= 1e8 }

func (s *Service) MoveCursor(_ context.Context, req *connect.Request[v1.MoveCursorRequest]) (*connect.Response[v1.MoveCursorResponse], error) {
	r, _, err := s.lookup(req.Msg.Session)
	if err != nil {
		return nil, err
	}
	c := req.Msg.Cursor
	if c == nil || !point(c.X, c.Y) || !point(c.Px, c.Py) || len(c.PreviewId) > 512 || len(c.Selection) > 512 {
		return nil, invalid("invalid cursor")
	}
	if v := c.Viewport; v != nil && !(validSettings(v) && len(v.Feature) <= 100 && (v.Theme == "" || v.Theme == "light" || v.Theme == "dark") && point(v.X, v.Y) && v.Zoom >= 0.001 && v.Zoom <= 12) {
		return nil, invalid("invalid viewport")
	}
	if err = r.Move(req.Msg.Session, c); err != nil {
		return nil, failure(err)
	}
	return connect.NewResponse(&v1.MoveCursorResponse{}), nil
}

func (s *Service) GetShareLinks(_ context.Context, req *connect.Request[v1.GetShareLinksRequest]) (*connect.Response[v1.GetShareLinksResponse], error) {
	s.mu.RLock()
	link, ok := s.links[req.Msg.Board]
	s.mu.RUnlock()
	if !ok {
		return nil, invalid("unknown board")
	}
	return connect.NewResponse(&v1.GetShareLinksResponse{Urls: []string{link}}), nil
}
