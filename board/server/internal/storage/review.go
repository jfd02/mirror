package storage

import (
	"context"
	v1 "designcanvas/server/gen/designcanvas/v1"
	"google.golang.org/protobuf/proto"
)

type ReviewStore interface {
	SaveReview(context.Context, *v1.Comment) error
	Remember(context.Context, string, *v1.User) error
	Reviewers(context.Context, string) ([]*v1.User, error)
	Read(context.Context, string, *v1.ThreadRead) error
	Reads(context.Context, string, string) ([]*v1.ThreadRead, error)
}

// The room lock serializes read-modify-write. One statement commits the body
// and the corresponding mentions, edit time, anchor and reaction set together.
func (s *SQLite) SaveReview(ctx context.Context, c *v1.Comment) error {
	data, err := proto.Marshal(c.Review)
	if err != nil {
		return err
	}
	_, err = s.db.ExecContext(ctx, "UPDATE comments SET body=?, review=? WHERE id=? AND board=?", c.Body, data, c.Id, c.Board)
	return err
}

func (s *SQLite) Remember(ctx context.Context, board string, u *v1.User) error {
	_, err := s.db.ExecContext(ctx, "INSERT OR REPLACE INTO reviewers(board,id,name,color) VALUES (?,?,?,?)", board, u.Id, u.Name, u.Color)
	return err
}

func (s *SQLite) Reviewers(ctx context.Context, board string) ([]*v1.User, error) {
	rows, err := s.db.QueryContext(ctx, "SELECT id,name,color FROM reviewers WHERE board=? ORDER BY rowid DESC LIMIT 1000", board)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []*v1.User
	for rows.Next() {
		u := &v1.User{}
		if err := rows.Scan(&u.Id, &u.Name, &u.Color); err != nil {
			return nil, err
		}
		out = append(out, u)
	}
	return out, rows.Err()
}

func (s *SQLite) Read(ctx context.Context, reader string, read *v1.ThreadRead) error {
	_, err := s.db.ExecContext(ctx, `INSERT INTO thread_reads(thread,reader,through_ms) VALUES(?,?,?)
 ON CONFLICT(thread,reader) DO UPDATE SET through_ms=max(through_ms,excluded.through_ms)`, read.Id, reader, read.ThroughMs)
	return err
}

func (s *SQLite) Reads(ctx context.Context, board, reader string) ([]*v1.ThreadRead, error) {
	rows, err := s.db.QueryContext(ctx, `SELECT thread,through_ms FROM thread_reads JOIN comments ON id=thread
 WHERE board=? AND reader=?`, board, reader)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []*v1.ThreadRead
	for rows.Next() {
		read := &v1.ThreadRead{}
		if err := rows.Scan(&read.Id, &read.ThroughMs); err != nil {
			return nil, err
		}
		out = append(out, read)
	}
	return out, rows.Err()
}
