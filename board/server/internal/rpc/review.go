package rpc

import (
	"context"
	"errors"
	"slices"
	"strings"
	"time"
	"unicode/utf8"

	"connectrpc.com/connect"
	v1 "designcanvas/server/gen/designcanvas/v1"
)

func fraction(x, y float64) bool { return x >= 0 && x <= 1 && y >= 0 && y <= 1 }

// Preserve an existing mention through a rename. New ones must refer to a
// public identity on this board and use its actual display name.
func (s *Service) checkMentions(ctx context.Context, board, body string, mentions, previous []*v1.Mention) error {
	if len(mentions) == 0 {
		return nil
	}
	if len(mentions) > 16 {
		return invalid("mention up to 16 people")
	}
	users, err := s.store.Reviewers(ctx, board)
	if err != nil {
		return failure(err)
	}
	for _, m := range mentions {
		known := slices.ContainsFunc(users, func(u *v1.User) bool { return u.Id == m.GetUserId() && u.Name == m.GetName() })
		existing := slices.ContainsFunc(previous, func(old *v1.Mention) bool { return old.UserId == m.GetUserId() && old.Name == m.GetName() })
		if (!known && !existing) || !strings.Contains(body, "@"+m.GetName()) {
			return invalid("unknown mention")
		}
	}
	return nil
}

func (s *Service) updateReview(ctx context.Context, session, id string, change func(*v1.User, *v1.Comment) error) (*v1.Comment, error) {
	r, board, err := s.lookup(session)
	if err != nil {
		return nil, err
	}
	r.Comments.Lock()
	defer r.Comments.Unlock()
	u, err := r.User(session)
	if err != nil {
		return nil, failure(err)
	}
	c, err := s.find(ctx, board, id)
	if err != nil {
		return nil, err
	}
	if c.Review == nil {
		c.Review = &v1.Review{}
	}
	if err = change(u, c); err != nil {
		return nil, err
	}
	if err = s.store.SaveReview(ctx, c); err != nil {
		return nil, failure(err)
	}
	r.Publish(&v1.Event{Kind: &v1.Event_Comment{Comment: c}})
	return c, nil
}

func (s *Service) EditComment(ctx context.Context, req *connect.Request[v1.EditCommentRequest]) (*connect.Response[v1.EditCommentResponse], error) {
	m := req.Msg
	c, err := s.updateReview(ctx, m.Session, m.Id, func(u *v1.User, c *v1.Comment) error {
		if c.AuthorId != u.Id {
			return connect.NewError(connect.CodePermissionDenied, errors.New("only the author can edit a comment"))
		}
		body := strings.TrimSpace(m.Body)
		if body == "" || utf8.RuneCountInString(m.Body) > 2000 {
			return invalid("expected a comment of 1–2000 characters")
		}
		if err := s.checkMentions(ctx, c.Board, body, m.Mentions, c.Review.Mentions); err != nil {
			return err
		}
		c.Body = body
		c.Review.Mentions = m.Mentions
		c.Review.EditedMs = time.Now().UnixMilli()
		return nil
	})
	if err != nil {
		return nil, err
	}
	return connect.NewResponse(&v1.EditCommentResponse{Comment: c}), nil
}

func (s *Service) React(ctx context.Context, req *connect.Request[v1.ReactRequest]) (*connect.Response[v1.ReactResponse], error) {
	m := req.Msg
	c, err := s.updateReview(ctx, m.Session, m.Id, func(u *v1.User, c *v1.Comment) error {
		switch m.Emoji {
		case "👍", "❤️", "🎉", "👀", "✅", "😄":
		default:
			return invalid("unknown reaction")
		}
		reactions := c.Review.Reactions
		index := slices.IndexFunc(reactions, func(r *v1.Reaction) bool { return r.UserId == u.Id && r.Emoji == m.Emoji })
		if index >= 0 && !m.Active {
			c.Review.Reactions = slices.Delete(reactions, index, index+1)
		}
		if index < 0 && m.Active {
			if len(reactions) >= 128 {
				return connect.NewError(connect.CodeResourceExhausted, errors.New("reaction limit reached"))
			}
			c.Review.Reactions = append(reactions, &v1.Reaction{UserId: u.Id, Emoji: m.Emoji})
		}
		return nil
	})
	if err != nil {
		return nil, err
	}
	return connect.NewResponse(&v1.ReactResponse{Comment: c}), nil
}

func (s *Service) ReadThread(ctx context.Context, req *connect.Request[v1.ReadThreadRequest]) (*connect.Response[v1.ReadThreadResponse], error) {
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
	read := req.Msg.Read
	if read.GetThroughMs() <= 0 || read.ThroughMs > time.Now().UnixMilli() {
		return nil, invalid("invalid read time")
	}
	c, err := s.find(ctx, board, read.Id)
	if err != nil {
		return nil, err
	}
	if c.ParentId != "" {
		return nil, invalid("read the thread root")
	}
	if err = s.store.Read(ctx, u.Id, read); err != nil {
		return nil, failure(err)
	}
	r.PublishRead(u.Id, read)
	return connect.NewResponse(&v1.ReadThreadResponse{}), nil
}
