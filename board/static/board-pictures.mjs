// Keep the compressed picture's constituent files shared in the HTTP cache and IndexedDB.
// IndexedDB failures (private browsing, a full quota) leave HTTP caching in place.
export function pictureReader(manifest) {
  const base = new URL('./pictures/' + manifest.pictureBuild + '/', import.meta.url);
  const pending = new Map();
  const recent = new Map();
  let recentBytes = 0;
  const database = new Promise(resolve => {
    const request = indexedDB.open('mirror-board-pictures', 1);
    request.onupgradeneeded = () => request.result.createObjectStore('files');
    request.onsuccess = () => resolve(request.result);
    request.onerror = request.onblocked = () => resolve(null);
  }).catch(() => null);

  async function fromCache(url) {
    const db = await database;
    if (!db) return null;
    return new Promise(resolve => {
      const request = db.transaction('files').objectStore('files').get(url);
      request.onsuccess = () => resolve(request.result ?? null);
      request.onerror = () => resolve(null);
    }).catch(() => null);
  }

  async function readFile(name, after) {
    const url = new URL(name, base).href;
    // Pack and asset names hash their complete bytes. Keep the same cache
    // entry when an atomic publication gives those files a new URL.
    const key = /^[a-f0-9]{64}\.(bin|skp)$/.test(name) ? base.origin + '/' + name : url;
    let bytes = await fromCache(key);
    if (!bytes) {
      // Cached and shared files never wait behind the cold photo queue.
      if (after) await after;
      const response = await fetch(url);
      if (!response.ok) throw new Error('Picture download failed: ' + response.status);
      bytes = await response.arrayBuffer();
      try {
        const db = await database;
        db?.transaction('files', 'readwrite').objectStore('files').put(bytes, key);
      } catch { /* HTTP cache still applies. */ }
    }
    return new Uint8Array(bytes);
  }

  function file(name, after) {
    const saved = recent.get(name);
    if (saved) {
      recent.delete(name);
      recent.set(name, saved);
      return Promise.resolve(saved);
    }
    if (!pending.has(name)) {
      pending.set(name, readFile(name, after).then(bytes => {
        recent.set(name, bytes);
        recentBytes += bytes.length;
        for (const [old, data] of recent) {
          if (recentBytes <= 16 * 1024 * 1024 || recent.size === 1) break;
          recent.delete(old);
          recentBytes -= data.length;
        }
        return bytes;
      }).finally(() => pending.delete(name)));
    }
    return pending.get(name);
  }

  async function readParts(id, after) {
    const picture = manifest.pictures[id];
    if (!picture) return null;
    const [body, ...assets] = await Promise.all([file(picture.pack), ...picture.parts.map(part => file(part[2], part[1] > 256 * 1024 && after))]);
    return assemble(picture, body, assets);
  }

  const read = async id => {
    const parts = await readParts(id);
    if (!parts) return null;
    const result = new Uint8Array(parts.size);
    parts.copyInto(result);
    return result.buffer;
  };
  read.parts = readParts;
  return read;
}

// Retain shared buffers across a batch sent to the raster worker. Structured
// cloning copies a repeated font or photograph just once per message.
export function assemble(picture, body, assets) {
  const { offset, length, parts } = picture;
  if (offset + length > body.length) throw new Error('Incomplete picture data');
  const size = length + assets.reduce((sum, asset) => sum + asset.length, 0);
  return { size, sources: [picture, body, assets], copyInto(target) {
    let source = offset, position = 0;
    for (const [i, [start, bytes]] of parts.entries()) {
      const count = start - position;
      if (count < 0 || bytes !== assets[i].length || source + count > offset + length) throw new Error('Invalid picture data');
      target.set(body.subarray(source, source + count), position);
      target.set(assets[i], start);
      source += count;
      position = start + bytes;
    }
    target.set(body.subarray(source, offset + length), position);
  } };
}
