import { pictureReader } from './board-pictures.mjs';
import { makeSurface } from './board-surface.mjs';
import { workerSurface } from './board-raster.mjs';

// A live preview can use only bundled fonts until its first navigation.
// Prime the browser's number formatter and Android's default typeface
// after Compose attaches, away from both replay and that first gesture.
function prepareLiveText() {
  window.requestIdleCallback?.(() => new Intl.NumberFormat().format(0));
  const read = window.__canvasReadSystemFont;
  if (!read) return;
  const path = '/system/fonts/Roboto-Regular.ttf';
  const request = new XMLHttpRequest();
  request.open('GET', path.slice(1));
  // Use the same byte-preserving representation as SystemFiles.kt.
  request.overrideMimeType('text/plain; charset=x-user-defined');
  request.onload = () => {
    if (request.status !== 200 || window.__canvasReadSystemFont !== read) return;
    const bytes = request.responseText;
    window.__canvasReadSystemFont = name => name === path ? bytes : read(name);
  };
  request.send();
}

export function startReplay(root, manifest, loadApp) {
  const layer = document.createElement('div');
  // Before Compose attaches, the root has no in-flow children. Anchor the
  // replay surface to the iframe so the zero-height body cannot clip it.
  layer.style.cssText = 'position:fixed;inset:0;z-index:1;transform-origin:0 0';
  root.prepend(layer);
  const { replayRuntime, initialFrame } = manifest;
  let pictures = manifest.pictures, direct = manifest.direct;
  const cache = { ...pictures };
  const readPicture = pictureReader({ ...manifest, pictures: cache });
  window.readBoardPicture = pictureReader(manifest);
  let errors = manifest.recordingErrors ?? {};
  const liveIds = new Set(manifest.live);
  let generation = 0, appGeneration, restarting;
  const alternates = new Map();
  const loaded = new Map(), pending = new Set(), ready = new Map(), unavailable = new Set();
  const handoff = new Map();
  const notice = (...args) => (window.cachedNotice || window.parent.boardNotice)?.(...args);
  let viewport, visible = [], nearby = [], surface, frame, live, liveWanted, stopped, requested = '', failure;
  let total = 0, bytes = 0, app, opening = true;
  const cacheBytes = () => bytes + (surface?.overhead ?? 0);
  let idleDraw, pan, panning, drawing, redraw, presented;
  let lastMove = -Infinity;
  const moving = () => performance.now() - lastMove < 120;

  function preload(path) {
    const link = document.createElement('link');
    link.rel = 'preload';
    link.as = path.endsWith('.js') ? 'script' : 'fetch';
    if (link.as === 'fetch') link.crossOrigin = 'anonymous';
    link.href = path;
    document.head.append(link);
    return link;
  }

  let prefetched = false;
  function prefetch() {
    if (prefetched) return;
    prefetched = true;
    // Fetch the text tables alongside the app. The main-thread Skiko
    // instance can reuse the response when its memory is ready.
    if (replayRuntime.text) preload(replayRuntime.text);
    if (initialFrame) preload('system/fonts/Roboto-Regular.ttf');
    for (const path of replayRuntime.interactive ?? []) {
      const link = preload(path);
      if (initialFrame && path.endsWith('.wasm')) {
        // Let the app use the connection first. During instantiation and
        // layout fetch only the local images observed in this recording.
        link.onload = () => {
          if (stopped) return;
          for (const file of pictures[initialFrame]?.drawables ?? []) preload('res/' + file);
        };
      }
    }
  }

  function prepareApp() {
    appGeneration ??= generation;
    if (app) return;
    prefetch();
    app = skiko().then(async api => {
      await api.awaitSkiko;
      // Recorded glyphs are positioned already. Warm their programs
      // while Android text tables download, before Compose takes over.
      const text = api.prepareAndroidText?.();
      if (!stopped && replayRuntime.sharedSkiko) window.parent.designSkiaAvailable?.(window);
      await text;
    }).catch(error => {
      delete globalThis.__canvasReplaySkiko;
      console.warn('Using the full live runtime', error);
    }).then(loadApp);
  }

  function switchToLive() {
    // A background Compose runtime captures its manifest at startup. If
    // panning after a swap reveals a proxy-only tile, it must compose on
    // the new screen. The session pool can keep the old app for input.
    if (appGeneration != null && appGeneration !== generation) {
      if (!restarting) {
        restarting = true;
        queueMicrotask(() => { if (!stopped) notice('', 'refresh-live', ''); });
      }
      return;
    }
    liveWanted = true;
    prepareApp();
    if (live && viewport) {
      live.update(...viewport);
      if (requested) live.interact(requested);
    }
  }

  function closeReplay() {
    for (const record of loaded.values()) surface?.release(record.picture);
    for (const record of alternates.values()) surface?.release(record.picture);
    alternates.clear();
    loaded.clear();
    ready.clear();
    surface?.close();
    layer.remove();
  }

  window.attachLiveBoard = renderer => {
    live = renderer;
    prepareLiveText();
    if (liveWanted) switchToLive();
  };
  window.forwardLiveBoardNotice = (id, state, value) => {
    if (!liveWanted) return;
    if (state === 'presented' && !stopped) {
      stopped = true;
      // The Compose renderer flushes its GL context after its draw callback returns.
      queueMicrotask(closeReplay);
      notice('', 'replay-ended', '');
      for (const [id, value] of handoff) notice(id, 'recorded', value);
      handoff.clear();
    }
    if (!stopped && state === 'recorded') { handoff.set(id, value); return; }
    if (!stopped && state === 'evicted') { handoff.delete(id); return; }
    if (state !== 'ready' && state !== 'presented') notice(id, state, value);
  };

  function fetchNearby() {
    if (stopped) return;
    const visiblePending = visible.some(({ id }) => pictures[id] && !loaded.has(id) && !unavailable.has(id));
    // Give small recordings the first use of the connection. Do not
    // serialize a page consisting entirely of photographic previews.
    const deferPhotos = opening && !surface && visible.some(t => pictures[t.id] && !pictures[t.id].localModel);
    for (const tile of visiblePending ? visible : nearby) {
      const { id } = tile;
      if (pending.size + ready.size >= 48) break;
      if (!pictures[id] || loaded.has(id) || ready.has(id) || pending.has(id) || unavailable.has(id)) continue;
      pending.add(id);
      const epoch = generation;
      const data = readPicture.parts(id, deferPhotos && pictures[id].localModel && runtime);
      // A linked Interact frame can receive input on the first paint.
      // Reserve bandwidth for its recording and the shared Skiko download.
      // Overlap app downloads with worker decode, leaving the main thread
      // free to present the recording before initializing Compose.
      if (initialFrame === id && !epoch && compiled) {
        Promise.all([compiled, data]).then(() => {
          if (!stopped && epoch === generation) prefetch();
        }, () => {}); // The normal replay path handles download failures.
      }
      Promise.all([runtime, data]).then(([, parts]) => {
        if (epoch !== generation || stopped || !nearby.some(tile => tile.id === id)) return;
        ready.set(id, parts);
        schedule();
      }).catch(error => {
        if (epoch !== generation) return;
        unavailable.add(id);
        if (direct?.[id]) notice(id,'unavailable');
        console.warn('Could not replay ' + id, error);
        schedule();
      }).finally(() => {
        if (epoch !== generation) return;
        pending.delete(id);
        fetchNearby();
      });
    }
  }

  function schedule() {
    if (frame || stopped || !surface || !viewport) return;
    if (drawing) { redraw = true; return; }
    // Paint the first batch as soon as Skia and its pictures are ready.
    // Waiting for another animation frame can stall behind initial UI paint.
    // Keep subsequent decode batches and gestures on the frame budget.
    // For a small theme swap, the old surface can remain untouched
    // until all visible entries in the requested pack have arrived.
    const swapping = opening && generation && !moving() && visible.length <= 24;
    if (swapping && visible.some(({id}) => pictures[id] && !loaded.has(id) &&
        !ready.has(id) && !unavailable.has(id))) return;
    if (swapping || (opening && !total && !moving())) {
      frame = true;
      queueMicrotask(draw);
    } else frame = requestAnimationFrame(draw);
  }

  function fallbackNeeded() {
    return visible.some(({ id }) => liveIds.has(id) && !errors[id] && !direct?.[id] && (!pictures[id] || unavailable.has(id)));
  }

  function decodeReady() {
    // A single large SKP can contain many nested pictures. Leave it on the queue
    // during a gesture, and bound batches of small pictures to a frame budget.
    const inMotion = moving();
    // Paint the first batch promptly. Until the first viewport is complete,
    // group more decodes per redraw to avoid repainting dozens of tiles for
    // every few pictures. A camera gesture always takes priority.
    const batch = surface.remote ? 8 : opening && total > 0 ? 16 : 8;
    const deadline = performance.now() + (inMotion ? 4 : batch);
    let deferred = false;
    for (const { id } of nearby) {
      const parts = ready.get(id);
      if (!parts) continue;
      if (inMotion && parts.size > 256 * 1024) { deferred = true; continue; }
      if (performance.now() >= deadline) { schedule(); break; }
      ready.delete(id);
      try {
        const record = { ...pictures[id], ...surface.decode(parts, pictures[id].fonts) };
        loaded.set(id, record);
        bytes += record.bytes;
        total++;
      } catch (error) {
        unavailable.add(id);
        if (direct?.[id]) notice(id,'unavailable');
        console.warn('Could not decode ' + id, error);
      }
    }
    fetchNearby();
    if (deferred || (inMotion && fallbackNeeded())) {
      clearTimeout(idleDraw);
      idleDraw = setTimeout(schedule, 120);
    }
  }

  async function draw() {
    frame = 0;
    if (stopped || failure) return;
    if (drawing) { redraw = true; return; }
    const current = viewport, epoch = generation;
    const [x, y, zoom, w, h, dark, view] = current;
    if (view === 'jvm') return;
    decodeReady();
    if (!moving() && fallbackNeeded()) switchToLive();
    if (!loaded.size) return;
    try {
      // During a pan, translate a slightly larger replay of the pictures
      // we already prefetch. Refresh on an exposed edge or a new picture.
      // A fitted sheet already contains every tile. Translate that exact
      // render while panning instead of redrawing every picture or resizing GL.
      const fit = nearby.length === manifest.tiles.length && nearby.every(t =>
        t.x>=x && t.y>=y && (t.x+t.w-x)*zoom <= w && (t.y+t.h-y)*zoom <= h);
      const whole = pan?.whole && pan.zoom === zoom && pan.w === w && pan.h === h && pan.dark === dark;
      const padding = !whole && !fit && !opening && panning && moving() && nearby.length <= 12 ? 80 : 0;
      const dx = (pan?.x - x) * zoom, dy = (pan?.y - y) * zoom;
      if ((whole || (padding && pan?.zoom === zoom && pan.w === w && pan.h === h && pan.dark === dark &&
          Math.abs(dx) <= padding && Math.abs(dy) <= padding)) &&
          visible.every(t => pan.pictures.get(t.id) === loaded.get(t.id))) {
        layer.style.transform = 'translate(' + dx + 'px,' + dy + 'px)';
      } else {
        pan = padding || fit ? { x, y, zoom, w, h, dark, whole:fit, pictures: new Map(nearby.map(t => [t.id, loaded.get(t.id)])) } : null;
        drawing = true;
        const present = await surface.draw(padding ? nearby : visible, loaded, {
          x: x-padding/zoom, y: y-padding/zoom, zoom, w: w+2*padding, h: h+2*padding, dark, dpr: devicePixelRatio,
        });
        if (stopped || epoch !== generation || current !== viewport || !visible.length) {
          present?.(false);
          pan = null;
          return;
        }
        layer.style.transform = '';
        layer.style.inset = -padding + 'px';
        present?.(true);
        presented = { x, y, zoom, padding, dark };
      }
      if (padding) {
        clearTimeout(idleDraw);
        idleDraw = setTimeout(schedule, 125);
      }
      for (const { id } of visible) {
        const record = loaded.get(id);
        if (!record || record.presented) continue;
        record.presented = true;
        notice(id, 'recorded', [record.w, record.h, loaded.size, cacheBytes(), total].join(','));
        if (id === initialFrame && !epoch && !app) prepareApp();
      }
    } catch (error) {
      failure = error;
      console.warn('Board replay could not paint', error);
      switchToLive();
      return;
    } finally {
      drawing = false;
      if (redraw) { redraw = false; schedule(); }
    }
    if (visible.every(({ id }) => !pictures[id] || loaded.has(id))) {
      opening = false;
      document.getElementById('status')?.remove();
    }
  }

  function update(x, y, zoom, w, h, dark, view) {
    if (w <= 0 || h <= 0 || zoom <= 0) return;
    if (viewport && (x !== viewport[0] || y !== viewport[1] || zoom !== viewport[2])) lastMove = performance.now();
    panning = viewport && zoom === viewport[2] && (x !== viewport[0] || y !== viewport[1]);
    viewport = [x, y, zoom, w, h, dark, view];
    if (liveWanted || failure || view !== 'live') { switchToLive(); return; }
    // Keep the last painted pixels under their frame borders while the
    // worker finishes. A slow draw can span several camera updates.
    if (surface?.remote && presented?.dark === dark && moving()) {
      const scale = zoom / presented.zoom;
      const inset = presented.padding * (1 - scale);
      const dx = (presented.x - x) * zoom + inset;
      const dy = (presented.y - y) * zoom + inset;
      layer.style.transform = `translate(${dx}px,${dy}px) scale(${scale})`;
    }
    const variant = dark ? 'dark' : 'light';
    const sees = (tile, margin) => {
      const dx = (tile.x - x) * zoom, dy = (tile.y - y) * zoom;
      return dx < w + margin && dy < h + margin && dx + tile.w * zoom > -margin && dy + tile.h * zoom > -margin;
    };
    visible = [];
    const marginTiles = [];
    for (const tile of manifest.tiles) {
      if (!sees(tile, 160)) continue;
      const id = tile.variants[variant] || tile.variants.light || tile.variants.dark;
      const entry = { ...tile, id };
      (sees(tile, 0) ? visible : marginTiles).push(entry);
    }
    const distance = tile => ((tile.x + tile.w / 2 - x) * zoom - w / 2) ** 2 +
      ((tile.y + tile.h / 2 - y) * zoom - h / 2) ** 2;
    visible.sort((a, b) => distance(a) - distance(b));
    nearby = [...visible, ...marginTiles];
    const keep = new Set(nearby.map(tile => tile.id));
    for (const id of ready.keys()) if (!keep.has(id)) ready.delete(id);
    if (cacheBytes() > 64 * 1024 * 1024) {
      for (const [key, record] of alternates) {
        surface.release(record.picture);
        alternates.delete(key);
        bytes -= record.bytes;
        if (cacheBytes() <= 64 * 1024 * 1024) break;
      }
    }
    if (cacheBytes() > 64 * 1024 * 1024) {
      for (const [id, record] of loaded) {
        if (keep.has(id)) continue;
        surface.release(record.picture);
        loaded.delete(id);
        bytes -= record.bytes;
        notice(id, 'evicted', '');
        if (cacheBytes() <= 64 * 1024 * 1024) break;
      }
    }
    if (!moving() && fallbackNeeded()) switchToLive();
    fetchNearby();
    schedule();
  }

  const loader = new URL('./live/' + replayRuntime.loader, import.meta.url).href;
  const compiled = window.parent.boardWasm?.name === replayRuntime.wasm ? window.parent.boardWasm.module : null;
  // Emscripten checks instanceof WebAssembly.Module. Clone the handle
  // into this iframe's realm, just as postMessage does for the worker.
  globalThis.__canvasCompiledSkiko = compiled?.then(module => structuredClone(module));
  const skiko = () => globalThis.__canvasReplaySkiko ??= import(loader);
  const runtime = (async () => {
    if (typeof Worker === 'function' && typeof OffscreenCanvas === 'function') {
      try {
        surface = await workerSurface(layer, loader, compiled);
      } catch (error) {
        console.warn('Using main thread replay', error);
      }
    }
    if (!surface) {
      const api = await skiko();
      await api.awaitSkiko;
      surface = makeSurface(layer, api);
    }
    if (stopped) surface.close();
    else schedule();
  })();
  runtime.catch(error => {
    failure = error;
    delete globalThis.__canvasReplaySkiko;
    console.warn('Board replay could not start', error);
    switchToLive();
  });
  window.boardRenderer = {
    update,
    swap(next) {
      if (liveWanted || stopped || failure || manifest.tiles.length !== next.tiles.length) return false;
      // Singletons keep their registry ID. Key the inactive decode by
      // stream identity and evict it first under memory pressure.
      generation++;
      pending.clear();
      ready.clear();
      unavailable.clear();
      for (const [id,record] of loaded) {
        if (pictures[id] !== next.pictures[id]) {
          alternates.set(pictures[id], record);
          loaded.delete(id);
        } else record.presented = false;
      }
      manifest = next;
      errors = next.recordingErrors ?? {};
      pictures = next.pictures;
      direct = next.direct;
      for (const [id,picture] of Object.entries(pictures)) {
        const record = alternates.get(picture);
        if (!record) continue;
        alternates.delete(picture);
        record.presented = false;
        loaded.set(id, record);
      }
      Object.assign(cache, pictures);
      window.readBoardPicture = pictureReader(next);
      opening = true;
      visible = nearby = [];
      pan = null;
      return true;
    },
    retire() {
      if (!stopped) closeReplay();
      stopped = true;
      liveWanted = false;
    },
    picture(id,heap) {
      if (stopped || !heap || heap !== surface?.heap()) return;
      return loaded.get(id)?.picture;
    },
    pictureState(id) {
      if (stopped || unavailable.has(id)) return 'failed';
      return loaded.get(id)?.presented ? 'ready' : 'pending';
    },
    prefetch,
    warm: prepareApp,
    get fetchingPictures() { return pending.size > 0; },
    get usingLive() { return stopped && liveWanted; },
    get liveReady() { return !!live; },
    interact(id) {
      requested = id;
      if (id) switchToLive();
      else if (liveWanted) live?.interact('');
    },
    pointer(...args) { return liveWanted && live?.pointer(...args); },
    key(event) { return liveWanted && live?.key(event); },
  };
  notice('', 'ready', '');
}
