package main

import (
	"encoding/json"
	"errors"
	"fmt"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"regexp"
	"strings"
	"syscall"
)

type scheme struct {
	Module string `json:"module"`
	Label  string `json:"label"`
	Path   string `json:"path"`
}

type board struct {
	dir, path, title, app, ref, commit string
	module, schemeID                   string
	schemes                            []scheme
}

var appName = regexp.MustCompile(`^[A-Za-z0-9_-][A-Za-z0-9._-]{0,127}$`)
var commitID = regexp.MustCompile(`^([a-f0-9]{40}|[a-f0-9]{64})$`)
var schemeID = regexp.MustCompile(`^[A-Za-z0-9_-]{1,128}$`)

// Sessions use '/' as a delimiter. Keep each ref in one escaped segment.
func (b board) room() string {
	name := b.app
	if b.schemeID != "" {
		name += "~" + b.schemeID
	}
	if b.ref == "" {
		return name
	}
	return name + "@" + url.PathEscape(b.ref)
}

func (b board) files(room string) http.Handler {
	// ServeMux matches each escaped segment separately. Strip the decoded
	// prefix only after routing, even for a branch like @feature%2Fbuttons.
	prefix, _ := url.PathUnescape(b.path)
	files := http.StripPrefix(prefix, boardFiles(http.Dir(b.dir)))
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		r.URL.RawPath = ""
		w.Header().Set("X-Canvas-Board", room)
		files.ServeHTTP(w, r)
	})
}

func readBoard(dir string) (board, error) {
	file, err := os.Open(filepath.Join(dir, "manifest.json"))
	if err != nil {
		return board{}, err
	}
	defer file.Close()
	var meta struct {
		App, Title, Ref, Commit, Scheme string
		Schemes                         []scheme
	}
	if err = json.NewDecoder(file).Decode(&meta); err != nil {
		return board{}, err
	}
	if !appName.MatchString(meta.App) || meta.Ref == "." || meta.Ref == ".." {
		return board{}, fmt.Errorf("invalid board in %s", dir)
	}
	if meta.Title == "" {
		meta.Title = meta.App
	}
	var id string
	for _, target := range meta.Schemes {
		if target.Module != meta.Scheme {
			continue
		}
		segment := filepath.Base(target.Path)
		if strings.HasPrefix(segment, "~") && schemeID.MatchString(segment[1:]) {
			id = segment[1:]
		}
	}
	return board{dir: dir, path: "/" + meta.App + "/", title: meta.Title, app: meta.App,
		ref: meta.Ref, commit: meta.Commit, module: meta.Scheme, schemeID: id, schemes: meta.Schemes}, nil
}

func discover(dir, out string) (map[string]board, error) {
	if (dir == "") == (out == "") {
		return nil, errors.New("specify one of -dir or -out")
	}
	boards := map[string]board{}
	if dir != "" {
		b, err := readBoard(dir)
		if err != nil {
			return nil, err
		}
		// Preserve single-board hosting at /, including standalone exports.
		b.path = "/"
		boards[b.room()] = b
		return boards, nil
	}
	entries, err := os.ReadDir(out)
	if os.IsNotExist(err) {
		return boards, nil
	}
	if err != nil {
		return nil, err
	}
	for _, entry := range entries {
		if entry.IsDir() {
			if err := discoverApp(boards, filepath.Join(out, entry.Name())); err != nil {
				return nil, err
			}
		}
	}
	return boards, nil
}

func discoverApp(boards map[string]board, dir string) error {
	name := filepath.Base(dir)
	if err := discoverTarget(boards, dir, name, ""); err != nil {
		return err
	}
	root := filepath.Join(dir, "schemes")
	entries, err := os.ReadDir(root)
	if os.IsNotExist(err) || errors.Is(err, syscall.ENOTDIR) {
		return nil
	}
	if err != nil {
		return err
	}
	for _, entry := range entries {
		if entry.IsDir() && schemeID.MatchString(entry.Name()) {
			if err := discoverTarget(boards, filepath.Join(root, entry.Name()), name, entry.Name()); err != nil {
				return err
			}
		}
	}
	return nil
}

func discoverTarget(boards map[string]board, dir, name, id string) error {
	register := func(b board) {
		b.schemeID = id
		if b.ref != "" {
			b.path += "@" + url.PathEscape(b.ref) + "/"
		}
		if id != "" {
			b.path += "~" + id + "/"
		}
		boards[b.room()] = b
	}
	b, err := readBoard(filepath.Join(dir, "board"))
	if err == nil {
		if b.app != name || b.ref != "" {
			return fmt.Errorf("invalid app in %s", dir)
		}
		register(b)
	} else if !os.IsNotExist(err) && !errors.Is(err, syscall.ENOTDIR) {
		return err
	}

	root := filepath.Join(dir, "versions")
	entries, err := os.ReadDir(root)
	if os.IsNotExist(err) || errors.Is(err, syscall.ENOTDIR) {
		return nil
	}
	if err != nil {
		return err
	}
	for _, entry := range entries {
		if !entry.IsDir() {
			continue
		}
		folder := filepath.Join(root, entry.Name())
		current, err := os.ReadFile(filepath.Join(folder, "current"))
		if os.IsNotExist(err) {
			continue // first build still in progress
		}
		if err != nil {
			return err
		}
		commit := strings.TrimSpace(string(current))
		if !commitID.MatchString(commit) {
			return fmt.Errorf("invalid commit in %s", folder)
		}
		version, err := readBoard(filepath.Join(folder, commit, "board"))
		if err != nil {
			return err
		}
		if version.app != name || version.commit != commit || version.ref == "" {
			return fmt.Errorf("invalid version in %s", folder)
		}
		version.schemeID = id
		if _, exists := boards[version.room()]; exists {
			return fmt.Errorf("duplicate version in %s", folder)
		}
		register(version)
	}
	return nil
}

// The CLI serves only this app. Keep the selected version one click away at /.
func redirectRoot(next http.Handler, landing string, policy originPolicy) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Method == "GET" && r.URL.Path == "/" && policy.allows(r) {
			target := landing
			if r.URL.RawQuery != "" {
				target += "?" + r.URL.RawQuery
			}
			http.Redirect(w, r, target, http.StatusTemporaryRedirect)
			return
		}
		next.ServeHTTP(w, r)
	})
}
