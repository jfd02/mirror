package main

import (
	"os"
	"path/filepath"
	"testing"
)

func TestDefaultDatabase(t *testing.T) {
	home := t.TempDir()
	current := filepath.Join(home, ".mirror", "comments.db")
	legacy := filepath.Join(home, ".design-canvas", "comments.db")
	if got := defaultDatabase(home); got != current {
		t.Fatalf("new install uses %s", got)
	}
	for _, path := range []string{legacy, current} {
		if err := os.MkdirAll(filepath.Dir(path), 0700); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(path, nil, 0600); err != nil {
			t.Fatal(err)
		}
		if got := defaultDatabase(home); got != path {
			t.Fatalf("got %s, want %s", got, path)
		}
	}
}
