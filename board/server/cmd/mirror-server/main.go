// Command mirror-server hosts built design boards on a private network.
package main

import (
	"context"
	"errors"
	"flag"
	"fmt"
	"log/slog"
	"net"
	"net/http"
	"net/netip"
	"os"
	"os/signal"
	"path/filepath"
	"syscall"
	"time"

	"designcanvas/server/internal/storage"
)

func main() {
	if err := run(); err != nil {
		slog.Error("Mirror server", "err", err)
		os.Exit(1)
	}
}

func listen(addr string) (net.Listener, error) {
	host, port, err := net.SplitHostPort(addr)
	if err != nil {
		return nil, err
	}
	if host == "localhost" {
		host = "127.0.0.1"
	}
	ip, err := netip.ParseAddr(host)
	if err != nil || !(ip.IsLoopback() || ip.IsPrivate() || netip.MustParsePrefix("100.64.0.0/10").Contains(ip)) {
		return nil, errors.New("use a loopback, private or tailnet IP for -addr")
	}
	return net.Listen("tcp", net.JoinHostPort(host, port))
}

// Use an existing database in place, including its SQLite journal and private links.
func defaultDatabase(home string) string {
	current := filepath.Join(home, ".mirror", "comments.db")
	legacy := filepath.Join(home, ".design-canvas", "comments.db")
	if _, err := os.Stat(current); errors.Is(err, os.ErrNotExist) {
		if _, err := os.Stat(legacy); err == nil {
			return legacy
		}
	}
	return current
}

func run() error {
	home, err := os.UserHomeDir()
	if err != nil {
		return err
	}
	addr := flag.String("addr", "127.0.0.1:8737", "private IP:port")
	dir := flag.String("dir", "", "single board directory")
	versions := flag.String("versions", "", "with -dir, host the other versions from this app directory")
	out := flag.String("out", "", "host each <app>/board in this directory")
	db := flag.String("db", defaultDatabase(home), "SQLite file")
	var trusted origins
	flag.Func("origin", "trusted HTTP or HTTPS origin (repeatable, first sets share links)", trusted.add)
	limit := flag.Int("max-sessions", 64, "maximum open or joining tabs per board")
	flag.Parse()
	if *limit < 1 {
		return errors.New("max-sessions must be positive")
	}
	loadBoards := func() (map[string]board, error) { return discover(*dir, *out) }
	if *versions != "" {
		loadBoards = func() (map[string]board, error) {
			boards := map[string]board{}
			return boards, discoverApp(boards, *versions)
		}
	}
	boards, err := loadBoards()
	if err != nil {
		return err
	}
	var landing string
	if *versions != "" {
		for _, b := range boards {
			if filepath.Clean(b.dir) == filepath.Clean(*dir) {
				landing = b.path
			}
		}
		if landing == "" {
			return errors.New("-dir must be a published board under -versions")
		}
	}
	ln, err := listen(*addr)
	if err != nil {
		return err
	}
	defer ln.Close()
	policy := newOriginPolicy(ln.Addr().String(), trusted)
	dbStore, err := storage.Open(*db)
	if err != nil {
		return err
	}
	defer dbStore.Close()

	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	handler, svc := routes(boards, policy, dbStore, *limit, filepath.Dir(*db), loadBoards)
	if landing != "" {
		handler = redirectRoot(handler, landing, policy)
	}
	go svc.Reap(ctx)
	srv := &http.Server{
		Handler:           handler,
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       10 * time.Second,
		IdleTimeout:       60 * time.Second,
		WriteTimeout:      60 * time.Second,
		BaseContext:       func(net.Listener) context.Context { return ctx },
		Protocols:         new(http.Protocols),
	}
	srv.Protocols.SetHTTP1(true)
	srv.Protocols.SetUnencryptedHTTP2(true)
	done := make(chan error, 1)
	go func() { done <- srv.Serve(ln) }()
	for name, b := range boards {
		slog.Info("board ready", "app", name, "url", policy.base+b.path)
	}
	select {
	case err := <-done:
		return fmt.Errorf("serve: %w", err)
	case <-ctx.Done():
		shutdown, cancel := context.WithTimeout(context.Background(), 5*time.Second)
		defer cancel()
		if err := srv.Shutdown(shutdown); err != nil {
			srv.Close()
			return err
		}
		return nil
	}
}
