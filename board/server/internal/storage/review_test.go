package storage

import (
	v1 "designcanvas/server/gen/designcanvas/v1"
	"testing"
)

func TestReviewMigration(t *testing.T) {
	ctx := t.Context()
	path := t.TempDir() + "/room.db"
	db, err := Open(path)
	if err != nil {
		t.Fatal(err)
	}
	if err = db.Insert(ctx, &v1.Comment{Id: "old", Board: "app", Body: "before", Px: 11, Theme: "dark"}); err != nil {
		t.Fatal(err)
	}
	if _, err = db.db.Exec("ALTER TABLE comments DROP COLUMN review; DROP TABLE reviewers; DROP TABLE thread_reads; DROP TRIGGER clear_thread_reads"); err != nil {
		t.Fatal(err)
	}
	db.Close()
	db, err = Open(path)
	if err != nil {
		t.Fatal(err)
	}
	defer db.Close()
	c, err := db.Get(ctx, "old")
	if err != nil || c.Review != nil || c.Px != 11 || c.Theme != "dark" || c.Body != "before" {
		t.Fatal(c, err)
	}
	c.Review = &v1.Review{EditedMs: 12}
	if err = db.SaveReview(ctx, c); err != nil {
		t.Fatal(err)
	}
	if err = db.Read(ctx, "a", &v1.ThreadRead{Id: c.Id, ThroughMs: 12}); err != nil {
		t.Fatal(err)
	}
	if _, err = db.DeleteThread(ctx, "app", c.Id); err != nil {
		t.Fatal(err)
	}
	var count int
	if err = db.db.QueryRow("SELECT COUNT(*) FROM thread_reads").Scan(&count); err != nil || count != 0 {
		t.Fatal(count, err)
	}
}
