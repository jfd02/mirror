package imageproxy

import (
	"encoding/hex"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"sync"
	"time"
)

// Files contain only the response body. Store expiry in mtime so the cache
// survives restarts without retaining URLs or requiring a separate index.
type diskCache struct {
	mu    sync.Mutex
	dir   string
	limit int64
}

func (c *diskCache) get(key string) ([]byte, int) {
	c.mu.Lock()
	defer c.mu.Unlock()
	path := filepath.Join(c.dir, key+".img")
	info, err := os.Lstat(path)
	if err != nil || !info.Mode().IsRegular() || info.Size() > maxBytes {
		return nil, 0
	}
	ttl := int(time.Until(info.ModTime()).Seconds())
	if ttl > 0 {
		if data, err := os.ReadFile(path); err == nil {
			return data, min(ttl, maxAge)
		}
	}
	os.Remove(path)
	return nil, 0
}

func (c *diskCache) put(key string, body []byte, ttl int) {
	c.mu.Lock()
	defer c.mu.Unlock()
	if os.MkdirAll(c.dir, 0700) != nil {
		return
	}
	entries, err := os.ReadDir(c.dir)
	if err != nil {
		return
	}
	var files []os.FileInfo
	total := int64(len(body))
	for _, entry := range entries {
		if strings.HasPrefix(entry.Name(), ".canvas-download-") {
			os.Remove(filepath.Join(c.dir, entry.Name()))
			continue
		}
		key, match := strings.CutSuffix(entry.Name(), ".img")
		if !match || len(key) != 64 {
			continue
		}
		if _, err := hex.DecodeString(key); err != nil {
			continue
		}
		info, err := entry.Info()
		if err != nil {
			return
		}
		files = append(files, info)
		total += info.Size()
	}
	sort.Slice(files, func(i, j int) bool { return files[i].ModTime().Before(files[j].ModTime()) })
	now := time.Now()
	for _, info := range files {
		if total <= c.limit && info.ModTime().After(now) {
			break
		}
		if os.Remove(filepath.Join(c.dir, info.Name())) != nil {
			return
		}
		total -= info.Size()
	}
	if total > c.limit {
		return
	}
	tmp, err := os.CreateTemp(c.dir, ".canvas-download-*")
	if err != nil {
		return
	}
	defer os.Remove(tmp.Name())
	_, err = tmp.Write(body)
	if tmp.Close() != nil || err != nil {
		return
	}
	if os.Chtimes(tmp.Name(), now, now.Add(time.Duration(ttl)*time.Second)) == nil {
		os.Rename(tmp.Name(), filepath.Join(c.dir, key+".img"))
	}
}
