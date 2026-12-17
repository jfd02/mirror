package storage

import (
	"context"
	"database/sql"
	"errors"
	"net/url"
	"os"
	"path/filepath"

	canvasv1 "designcanvas/server/gen/designcanvas/v1"

	"google.golang.org/protobuf/proto"
	_ "modernc.org/sqlite"
)

// Store implementations return immutable comments. The room serializes
// writes and snapshots for a board within this server process.
type Store interface {
	ReviewStore
	List(context.Context, string) ([]*canvasv1.Comment, error)
	Get(context.Context, string) (*canvasv1.Comment, error)
	Insert(context.Context, *canvasv1.Comment) error
	Resolve(context.Context, string, bool, string, int64) error
	DeleteThread(context.Context, string, string) ([]string, error)
}

const MaxComments = 1000

var ErrFull = errors.New("comment limit reached")

type SQLite struct{ db *sql.DB }

func Open(path string) (*SQLite, error) {
	if err := os.MkdirAll(filepath.Dir(path), 0700); err != nil {
		return nil, err
	}
	absolute, err := filepath.Abs(path)
	if err != nil {
		return nil, err
	}
	uri := url.URL{Scheme: "file", Path: absolute, RawQuery: "_pragma=busy_timeout(5000)&_pragma=journal_mode(WAL)"}
	db, err := sql.Open("sqlite", uri.String())
	if err != nil {
		return nil, err
	}
	db.SetMaxOpenConns(1)
	_, err = db.Exec(`
CREATE TABLE IF NOT EXISTS comments (
  id TEXT PRIMARY KEY,
  board TEXT NOT NULL,
  author_id TEXT NOT NULL,
  author_name TEXT NOT NULL,
  author_color TEXT NOT NULL,
  preview_id TEXT NOT NULL DEFAULT '',
  px REAL NOT NULL DEFAULT 0,
  py REAL NOT NULL DEFAULT 0,
  x REAL NOT NULL DEFAULT 0,
  y REAL NOT NULL DEFAULT 0,
  body TEXT NOT NULL,
  resolved INTEGER NOT NULL DEFAULT 0,
  resolved_by TEXT NOT NULL DEFAULT '',
  created_ms INTEGER NOT NULL,
  resolved_ms INTEGER NOT NULL DEFAULT 0,
  parent_id TEXT NOT NULL DEFAULT '',
  preview_hash TEXT NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS reviewers (
  board TEXT NOT NULL, id TEXT NOT NULL, name TEXT NOT NULL, color TEXT NOT NULL,
  PRIMARY KEY(board,id)
);
CREATE TABLE IF NOT EXISTS thread_reads (
  thread TEXT NOT NULL, reader TEXT NOT NULL, through_ms INTEGER NOT NULL,
  PRIMARY KEY(thread,reader)
);
CREATE TRIGGER IF NOT EXISTS clear_thread_reads AFTER DELETE ON comments
BEGIN DELETE FROM thread_reads WHERE thread = old.id; END;
CREATE INDEX IF NOT EXISTS comments_board ON comments(board, created_ms);
`)
	// Idempotent upgrades for pre-feature, pre-theme and pre-review boards.
	for column, decl := range map[string]string{
		"feature": "TEXT NOT NULL DEFAULT ''", "theme": "TEXT NOT NULL DEFAULT ''", "review": "BLOB",
	} {
		if err != nil {
			break
		}
		var exists bool
		err = db.QueryRow("SELECT EXISTS (SELECT 1 FROM pragma_table_info('comments') WHERE name=?)", column).Scan(&exists)
		if err == nil && !exists {
			_, err = db.Exec("ALTER TABLE comments ADD COLUMN " + column + " " + decl)
		}
	}
	if err != nil {
		db.Close()
		return nil, err
	}
	return &SQLite{db: db}, nil
}

func (s *SQLite) Close() error { return s.db.Close() }

const commentColumns = `id, board, author_id, author_name, author_color, preview_id, px, py, x, y, body, resolved, resolved_by, created_ms, resolved_ms, parent_id, preview_hash, feature, theme, review`

func scanComment(row interface{ Scan(...any) error }) (*canvasv1.Comment, error) {
	c := &canvasv1.Comment{}
	var resolved int
	var review []byte
	err := row.Scan(&c.Id, &c.Board, &c.AuthorId, &c.AuthorName, &c.AuthorColor, &c.PreviewId, &c.Px, &c.Py, &c.X, &c.Y,
		&c.Body, &resolved, &c.ResolvedBy, &c.CreatedMs, &c.ResolvedMs, &c.ParentId, &c.PreviewHash, &c.Feature, &c.Theme, &review)
	if err == nil && len(review) > 0 {
		c.Review = &canvasv1.Review{}
		err = proto.Unmarshal(review, c.Review)
	}
	c.Resolved = resolved != 0
	return c, err
}

func (s *SQLite) List(ctx context.Context, board string) ([]*canvasv1.Comment, error) {
	rows, err := s.db.QueryContext(ctx, `SELECT `+commentColumns+` FROM comments WHERE board = ? ORDER BY created_ms`, board)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []*canvasv1.Comment
	for rows.Next() {
		c, err := scanComment(rows)
		if err != nil {
			return nil, err
		}
		out = append(out, c)
	}
	return out, rows.Err()
}

func (s *SQLite) Get(ctx context.Context, id string) (*canvasv1.Comment, error) {
	c, err := scanComment(s.db.QueryRowContext(ctx, `SELECT `+commentColumns+` FROM comments WHERE id = ?`, id))
	if err == sql.ErrNoRows {
		return nil, nil
	}
	return c, err
}

func (s *SQLite) Insert(ctx context.Context, c *canvasv1.Comment) error {
	review, err := proto.Marshal(c.Review)
	if err != nil {
		return err
	}
	result, err := s.db.ExecContext(ctx, `INSERT INTO comments(`+commentColumns+`) SELECT ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ? WHERE (SELECT count(*) FROM comments WHERE board=?) < ?`,
		c.Id, c.Board, c.AuthorId, c.AuthorName, c.AuthorColor, c.PreviewId, c.Px, c.Py, c.X, c.Y, c.Body,
		boolInt(c.Resolved), c.ResolvedBy, c.CreatedMs, c.ResolvedMs, c.ParentId, c.PreviewHash, c.Feature, c.Theme, review, c.Board, MaxComments)
	if err != nil {
		return err
	}
	if n, e := result.RowsAffected(); e != nil {
		return e
	} else if n == 0 {
		return ErrFull
	}
	return nil
}

func (s *SQLite) Resolve(ctx context.Context, id string, resolved bool, by string, at int64) error {
	if !resolved {
		by, at = "", 0
	}
	_, err := s.db.ExecContext(ctx, `UPDATE comments SET resolved = ?, resolved_by = ?, resolved_ms = ? WHERE id = ?`, boolInt(resolved), by, at, id)
	return err
}

// DeleteThread returns exactly the rows removed by one atomic statement.
func (s *SQLite) DeleteThread(ctx context.Context, board, id string) ([]string, error) {
	rows, err := s.db.QueryContext(ctx, `DELETE FROM comments WHERE board=? AND (id=? OR parent_id=?) RETURNING id`, board, id, id)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var ids []string
	for rows.Next() {
		var removed string
		if err := rows.Scan(&removed); err != nil {
			return nil, err
		}
		ids = append(ids, removed)
	}
	return ids, rows.Err()
}

func boolInt(b bool) int {
	if b {
		return 1
	}
	return 0
}
