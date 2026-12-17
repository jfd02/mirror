package rpc

import (
	"context"
	"errors"
	"strings"
	"time"
	"unicode/utf8"

	"connectrpc.com/connect"
	v1 "designcanvas/server/gen/designcanvas/v1"
	"designcanvas/server/internal/room"
)

func (s *Service) find(ctx context.Context, board, id string) (*v1.Comment, error) {
	c, err := s.store.Get(ctx, id)
	if err != nil {
		return nil, failure(err)
	}
	if c == nil || c.Board != board {
		return nil, connect.NewError(connect.CodeNotFound, errors.New("comment not found"))
	}
	return c, nil
}

func (s *Service) AddComment(ctx context.Context, req *connect.Request[v1.AddCommentRequest]) (*connect.Response[v1.AddCommentResponse], error) {
	r, board, err := s.lookup(req.Msg.Session)
	if err != nil {
		return nil, err
	}
	in := req.Msg.Comment
	if in == nil || strings.TrimSpace(in.Body) == "" || utf8.RuneCountInString(in.Body) > 2000 || len(in.PreviewId) > 512 || len(in.Feature) > 100 || (in.Theme != "" && in.Theme != "light" && in.Theme != "dark") || len(in.PreviewHash) > 128 || !point(in.X, in.Y) || !point(in.Px, in.Py) {
		return nil, invalid("expected valid coordinates and a comment of 1–2000 characters")
	}
	r.Comments.Lock()
	defer r.Comments.Unlock()
	u, err := r.User(req.Msg.Session)
	if err != nil {
		return nil, failure(err)
	}
	c := &v1.Comment{
		Id: room.ID(), Board: board, AuthorId: u.Id, AuthorName: u.Name, AuthorColor: u.Color,
		PreviewId: in.PreviewId, Feature: in.Feature, Theme: in.Theme, PreviewHash: in.PreviewHash, Px: in.Px, Py: in.Py, X: in.X, Y: in.Y,
		Body: strings.TrimSpace(in.Body), CreatedMs: time.Now().UnixMilli(), ParentId: in.ParentId,
	}
	if c.ParentId != "" {
		parent, err := s.find(ctx, board, c.ParentId)
		if err != nil {
			return nil, err
		}
		if parent.ParentId != "" {
			return nil, invalid("reply to the thread root")
		}
		c.Feature = parent.Feature
		c.PreviewId, c.PreviewHash, c.Px, c.Py, c.X, c.Y = parent.PreviewId, parent.PreviewHash, parent.Px, parent.Py, parent.X, parent.Y
	}
	if review := in.Review; review != nil {
		if err := s.checkMentions(ctx, board, c.Body, review.Mentions, nil); err != nil {
			return nil, err
		}
		c.Review = &v1.Review{Mentions: review.Mentions}
		if a := review.Anchor; a != nil && c.ParentId == "" {
			if c.PreviewId == "" || len(a.Path) > 2048 || !fraction(a.X, a.Y) || !fraction(a.ElementX, a.ElementY) {
				return nil, invalid("invalid element anchor")
			}
			c.Review.Anchor = a
		}
	}
	if err := s.store.Insert(ctx, c); err != nil {
		return nil, failure(err)
	}
	r.Publish(&v1.Event{Kind: &v1.Event_Comment{Comment: c}})
	return connect.NewResponse(&v1.AddCommentResponse{Comment: c}), nil
}

func (s *Service) ResolveComment(ctx context.Context, req *connect.Request[v1.ResolveCommentRequest]) (*connect.Response[v1.ResolveCommentResponse], error) {
	r, board, err := s.lookup(req.Msg.Session)
	if err != nil {
		return nil, err
	}
	r.Comments.Lock()
	defer r.Comments.Unlock()
	u, err := r.User(req.Msg.Session)
	if err != nil {
		return nil, failure(err)
	}
	c, err := s.find(ctx, board, req.Msg.Id)
	if err != nil {
		return nil, err
	}
	if c.ParentId != "" {
		return nil, invalid("resolve the thread root")
	}
	c.Resolved = req.Msg.Resolved
	c.ResolvedBy, c.ResolvedMs = "", 0
	if c.Resolved {
		c.ResolvedBy, c.ResolvedMs = u.Name, time.Now().UnixMilli()
	}
	if err := s.store.Resolve(ctx, c.Id, c.Resolved, c.ResolvedBy, c.ResolvedMs); err != nil {
		return nil, failure(err)
	}
	r.Publish(&v1.Event{Kind: &v1.Event_Comment{Comment: c}})
	return connect.NewResponse(&v1.ResolveCommentResponse{Comment: c}), nil
}

func (s *Service) DeleteComment(ctx context.Context, req *connect.Request[v1.DeleteCommentRequest]) (*connect.Response[v1.DeleteCommentResponse], error) {
	r, board, err := s.lookup(req.Msg.Session)
	if err != nil {
		return nil, err
	}
	r.Comments.Lock()
	defer r.Comments.Unlock()
	u, err := r.User(req.Msg.Session)
	if err != nil {
		return nil, failure(err)
	}
	c, err := s.find(ctx, board, req.Msg.Id)
	if err != nil {
		return nil, err
	}
	if c.AuthorId != u.Id {
		return nil, connect.NewError(connect.CodePermissionDenied, errors.New("only the author can delete a comment"))
	}
	ids, err := s.store.DeleteThread(ctx, board, c.Id)
	if err != nil {
		return nil, failure(err)
	}
	for _, id := range ids {
		r.Publish(&v1.Event{Kind: &v1.Event_DeletedCommentId{DeletedCommentId: id}})
	}
	return connect.NewResponse(&v1.DeleteCommentResponse{}), nil
}
