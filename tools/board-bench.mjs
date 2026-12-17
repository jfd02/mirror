#!/usr/bin/env node
// Headless browser measurements for a built WASM board. Requires MIRROR_CHROME.
import { createServer } from 'node:http';
import { execFileSync, spawn } from 'node:child_process';
import { createReadStream } from 'node:fs';
import { mkdtemp, readFile, stat, rm } from 'node:fs/promises';
import { join, extname, resolve } from 'node:path';
import { tmpdir } from 'node:os';
import { setTimeout as delay } from 'node:timers/promises';

const [app, focus = "", ...edge] = process.argv.slice(2);
if (!app || (edge.length && (!focus || edge.length !== 4))) {
  throw new Error("Usage: node tools/board-bench.mjs <app> [preview-id [edge-x edge-y edge-width edge-height]]");
}
const dir = resolve((process.env.MIRROR_BOARD_BENCH_DIR || process.env.CANVAS_BOARD_BENCH_DIR) || join('out', app, 'board'));
const startupOnly = (process.env.MIRROR_BOARD_STARTUP_ONLY || process.env.CANVAS_BOARD_STARTUP_ONLY) === '1';
// Keep the original software baseline. On macOS opt into ANGLE's hardware backend.
const metal = (process.env.MIRROR_BOARD_ANGLE || process.env.CANVAS_BOARD_ANGLE) === 'metal';
const network = (process.env.MIRROR_BOARD_NETWORK || process.env.CANVAS_BOARD_NETWORK) === '50mbps';
const hosted = (process.env.MIRROR_BOARD_URL || process.env.CANVAS_BOARD_URL)?.replace(/\/+$/, '');
const manifest = hosted ? (edge.length ? await (await fetch(hosted + '/manifest.json')).json() : null)
  : JSON.parse(await readFile(join(dir, 'manifest.json'), 'utf8'));
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript',
  '.wasm': 'application/wasm', '.png': 'image/png', '.json': 'application/json', '.css': 'text/css',
  '.ttf': 'font/ttf', '.otf': 'font/otf', '.xml': 'text/xml' };

const server = createServer(async (req, res) => {
  try {
    let path = join(dir, decodeURIComponent(new URL(req.url, 'http://localhost').pathname));
    if ((await stat(path)).isDirectory()) path = join(path, 'index.html');
    const original = await stat(path);
    let info = original, selected = path, encoding;
    for (const [name, suffix] of [['br', '.br'], ['gzip', '.gz']]) {
      if (!(req.headers['accept-encoding'] || '').split(/[, ]+/).includes(name)) continue;
      const compressed = await stat(path + suffix).catch(() => null);
      if (compressed?.mtimeMs >= original.mtimeMs) {
        info = compressed;
        selected += suffix;
        encoding = name;
        break;
      }
    }
    const immutable = /(?:^|[-/])[0-9a-f]{20,64}\.(?:wasm|mjs|js|skp|bin)$/.test(path);
    res.writeHead(200, { 'content-type': types[extname(path)] || 'application/octet-stream',
      'content-length': info.size, 'cache-control': manifest.replayRuntime ? (immutable ? 'public, max-age=31536000, immutable' : 'no-cache') : 'max-age=60',
      vary: 'Accept-Encoding', ...(encoding ? { 'content-encoding': encoding } : {}) });
    const stream = createReadStream(selected);
    stream.on('error', () => res.destroy());
    res.on('close', () => stream.destroy());
    stream.pipe(res);
  } catch {
    res.writeHead(404).end();
  }
});
if (!hosted) await new Promise((done) => server.listen(0, '127.0.0.1', done));
const base = hosted || 'http://127.0.0.1:' + server.address().port;
const profile = await mkdtemp(join(tmpdir(), 'canvas-board-'));
const chrome = spawn((process.env.MIRROR_CHROME || process.env.CANVAS_CHROME), ['--headless=new', '--use-mock-keychain', '--password-store=basic', '--remote-debugging-port=0',
  '--user-data-dir=' + profile, '--hide-scrollbars', '--force-device-scale-factor=1', '--window-size=1440,900',
  ...(metal ? ['--use-angle=metal', '--enable-gpu', '--ignore-gpu-blocklist'] : ['--use-angle=swiftshader', '--enable-unsafe-swiftshader']),
  '--font-render-hinting=none', 'about:blank'],
  { stdio: ['ignore', 'ignore', 'ignore'] });
let ws;
try {
  let endpoint;
  for (let i = 0; i < 200 && !endpoint; i++) {
    endpoint = await readFile(join(profile, 'DevToolsActivePort'), 'utf8').catch(() => null);
    if (!endpoint) await delay(50);
  }
  const [port, path] = endpoint.trim().split('\n');
  ws = new WebSocket('ws://127.0.0.1:' + port + path);
  await new Promise((ok, fail) => { ws.onopen = ok; ws.onerror = fail; });
  const pending = new Map();
  ws.onclose = () => {
    // Chrome can close its DevTools socket before acknowledging Browser.close.
    for (const { method, resolve, reject } of pending.values()) {
      if (method === 'Browser.close') resolve();
      else reject(new Error('Chrome disconnected during ' + method));
    }
    pending.clear();
  };
  let seq = 0, session;
  const errors = [];
  const consoleLines = [];
  ws.onmessage = ({ data }) => {
    const msg = JSON.parse(data);
    if (msg.id) {
      const p = pending.get(msg.id);
      if (!p) return;
      pending.delete(msg.id);
      if (msg.error) p.reject(new Error(msg.error.message));
      else p.resolve(msg.result);
    }
    if (msg.method === 'Runtime.exceptionThrown') errors.push(msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text);
    if (msg.method === 'Runtime.consoleAPICalled') consoleLines.push(msg.params.args.map((arg) => arg.value || arg.description).join(' '));
  };
  const call = (method, params = {}, attach = true) => new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { method, resolve, reject });
    ws.send(JSON.stringify({ id, method, params, sessionId: attach ? session : undefined }));
  });
  const target = await call('Target.createTarget', { url: 'about:blank' }, false);
  session = (await call('Target.attachToTarget', { targetId: target.targetId, flatten: true }, false)).sessionId;
  const evaluate = async (expression) => {
    const { result, exceptionDetails } = await call('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
    if (exceptionDetails) throw new Error(exceptionDetails.exception?.description || exceptionDetails.text);
    return result.value;
  };
  const waited = async (predicate, ms = 15000) => {
    const end = Date.now() + ms;
    do {
      const result = await evaluate(predicate);
      if (result) return result;
      await delay(125);
    } while (Date.now() < end);
    throw new Error('Timed out: ' + predicate + '\n' + JSON.stringify({
      errors, consoleLines: consoleLines.slice(-10), state: await evaluate('document.getElementById("stage")?.outerHTML'),
    }));
  };
  await call('Page.enable');
  await call('Runtime.enable');
  await call('Network.enable');
  if (network) await call('Network.emulateNetworkConditions', {
    offline: false, latency: 40, downloadThroughput: 50_000_000 / 8, uploadThroughput: 50_000_000 / 8,
    connectionType: 'ethernet',
  });
  await call('Emulation.setDeviceMetricsOverride', { width: 1440, height: 900, deviceScaleFactor: 1, mobile: false });
  await call("Page.addScriptToEvaluateOnNewDocument", { source: `
    performance.setResourceTimingBufferSize(4000);
    if (window === top && /^https?:$/.test(location.protocol)) {
      localStorage.setItem("dc.tileView", "live");
      localStorage.setItem("dc.mode", "light");
      if (${(process.env.MIRROR_BOARD_IMAGES || process.env.CANVAS_BOARD_IMAGES) === 'off'}) localStorage.setItem("dc.realImages", "off");
      localStorage.setItem("dc.name", "Board benchmark");
      window.boardBench = { first: null, complete: null };
      new MutationObserver(() => {
        const { ready, available, referenceReady = 0, references = 0 } = document.getElementById("stage")?.dataset || {};
        const tiles = +ready + +referenceReady;
        if (tiles > 0) boardBench.first ??= performance.now();
        if (tiles > 0 && +ready === +available && +referenceReady === +references) {
          boardBench.complete ??= { ms: performance.now(), tiles, live: +ready, jvm: +referenceReady };
        }
      }).observe(document, { attributes: true, subtree: true, attributeFilter: ["data-ready", "data-available", "data-reference-ready"] });
    }` });
  const processInfo = async () => (await call("SystemInfo.getProcessInfo", {}, false)).processInfo;
  const memory = async () => {
    const totals = {};
    const children = await processInfo();
    if (process.platform === 'darwin') {
      const types = new Map(children.map(child => [child.id, child.type]));
      const rows = execFileSync('ps', ['-o', 'pid=,rss=', '-p', [...types.keys()].join(',')], { encoding: 'utf8' });
      for (const row of rows.trim().split('\n')) {
        const [pid, kb] = row.trim().split(/\s+/).map(Number);
        const type = types.get(pid);
        if (type && Number.isFinite(kb)) totals[type] = (totals[type] || 0) + kb * 1024;
      }
      return totals;
    }
    for (const child of children) {
      const status = await readFile("/proc/" + child.id + "/status", "utf8").catch(() => "");
      const kb = Number(/^VmRSS:\s+(\d+) kB/m.exec(status)?.[1]);
      if (Number.isFinite(kb)) totals[child.type] = (totals[child.type] || 0) + kb * 1024;
    }
    return totals;
  };
  const stats = () => evaluate("({...document.getElementById('stage').dataset})");
  async function startup() {
    const feature = (process.env.MIRROR_BOARD_FEATURE || process.env.CANVAS_BOARD_FEATURE);
    await call('Page.navigate', { url: base + '/' + (feature ? '#/' + encodeURIComponent(feature) : '') });
    const initial = await waited('window.boardBench?.complete', 180000);
    const first = await evaluate('boardBench.first');
    const transfers = await evaluate(`(() => {
      const iframe = document.getElementById('board-surface')?.contentWindow;
      const entries = [window, iframe].filter(Boolean).flatMap(frame => {
        const perf = frame.performance;
        const offset = perf.timeOrigin - performance.timeOrigin;
        return perf.getEntriesByType('navigation').concat(perf.getEntriesByType('resource'))
          .filter(entry => entry.responseEnd > 0 && offset + entry.responseEnd <= boardBench.complete.ms)
          .map(entry => ({ name: entry.name, transferSize: entry.transferSize, encodedBodySize: entry.encodedBodySize,
            start: Math.round(offset + entry.startTime), end: Math.round(offset + entry.responseEnd) }));
      });
      return { entries: ${(process.env.MIRROR_BOARD_TRACE || process.env.CANVAS_BOARD_TRACE) === '1'} ? entries : undefined,
        bytes: entries.reduce((total, entry) => total + entry.transferSize, 0),
        requested: entries.filter(entry => entry.transferSize).length,
        wasm: entries.filter(entry => entry.name.endsWith('.wasm')).map(entry => ({ path: new URL(entry.name).pathname,
          bytes: entry.transferSize, compressedBody: entry.encodedBodySize })) };
    })()`);
    return { first, initial, transfers, memory: await memory(), stats: await stats() };
  }
  const cold = await startup();
  await call('Page.navigate', { url: 'about:blank' });
  await waited('location.href === "about:blank"');
  const warm = await startup();
  const renderer = (await call('SystemInfo.getInfo', {}, false)).gpu.auxAttributes?.glRenderer;
  if (metal && (!/metal/i.test(renderer) || /swiftshader/i.test(renderer))) {
    throw new Error('Metal requested but Chrome reported ' + renderer);
  }
  const { first, initial, memory: before, stats: initialStats } = cold;
  if (startupOnly) {
    console.log(JSON.stringify({ app, network, renderer, cold, warm, errors }, null, 2));
    await call('Browser.close', {}, false);
  } else {
  if (focus) {
    await call("Page.navigate", { url: base + "/?bench=focus#tile=" + encodeURIComponent(focus) });
    await waited("window.boardBench?.complete", 120000);
  }
  const samples = [];
  for (const zoom of [0.25, 1, 4]) {
    await evaluate(`
      (() => {
        const canvas = document.getElementById("overlay");
        const box = canvas.getBoundingClientRect();
        const center = { clientX: box.left + box.width / 2, clientY: box.top + box.height / 2 };
        document.body.dispatchEvent(new KeyboardEvent("keydown", { key: "1", bubbles: true }));
        canvas.dispatchEvent(new WheelEvent("wheel", { ...center, ctrlKey: true, deltaY: -Math.log(${zoom}) / 0.01 }));
      })()`);
    await waited(`document.getElementById("stage").dataset.zoom === "${zoom * 100}%"`);
    await waited(`
      (() => {
        const { available, ready } = document.getElementById("stage").dataset;
        return +available > 0 && +ready === +available;
      })()`, 60000);
    const start = await stats();
    const { times, startsAt, endsAt } = await evaluate(`
      new Promise((resolve) => {
        const canvas = document.getElementById("overlay");
        const box = canvas.getBoundingClientRect();
        const samples = [];
        let last, startsAt;
        const frame = (time) => {
          if (last !== undefined) samples.push(time - last);
          else startsAt = time;
          last = time;
          if (samples.length === 120) { resolve({ times: samples, startsAt, endsAt: time }); return; }
          const deltaX = samples.length % 40 < 20 ? 3 : -3;
          canvas.dispatchEvent(new WheelEvent("wheel", { clientX: box.left + box.width / 2,
            clientY: box.top + box.height / 2, deltaX }));
          requestAnimationFrame(frame);
        };
        requestAnimationFrame(frame);
      })`);
    times.sort((a, b) => a - b);
    const done = await stats();
    samples.push({ zoom, startsAt, endsAt, visible: +start.available, p50: times[59], p95: times[113], max: times[119],
      fps: 1000 * times.length / times.reduce((a, b) => a + b, 0),
      newRecordings: +done.totalRecordings - +start.totalRecordings });
  }
  const finalStats = await stats();
  const memoryAfter = await memory();
  const heap = await call("Runtime.getHeapUsage");
  const longFrames = await evaluate(`
    [window, document.getElementById('board-surface').contentWindow].flatMap(frame =>
      frame.performance.getEntriesByType('long-animation-frame').filter(entry => entry.duration > 80).map(entry => ({
        at: Math.round(frame.performance.timeOrigin - performance.timeOrigin + entry.startTime),
        ms: Math.round(entry.duration), scripts: entry.scripts.map(script => ({
          path: script.sourceURL, ms: Math.round(script.duration), function: script.sourceFunctionName,
        })).sort((a, b) => b.ms - a.ms).slice(0, 3),
      })))`);
  const edges = [];
  if (edge.length) {
    const tile = manifest.tiles.find((tile) => Object.values(tile.variants).includes(focus));
    if (!tile) throw new Error("Preview is missing from the board");
    const [x, y, w, h] = edge.map(Number);
    const dark = !!manifest.previews[focus].night;
    await call("Page.navigate", { url: base + "/live/index.html?board=1" + (manifest.replayRuntime ? '&replay=1' : '') });
    await waited("!!window.boardRenderer");
    // Frame one glyph edge on the real board surface at the same origin at each zoom.
    await evaluate("window.captured = new Set(); window.boardNotice = (id, state) => { if (state === 'recorded') window.captured.add(id); }; true");
    for (const zoom of [1, 2, 4]) {
      await evaluate(`window.boardRenderer.update(${tile.x - 16 / zoom}, ${tile.y - 16 / zoom}, ${zoom}, 1440, 900, ${dark}, "live")`);
      await waited(`window.captured.has(${JSON.stringify(focus)})`);
      await delay(200);
      const width = w * zoom, height = h * zoom;
      const { data } = await call("Page.captureScreenshot", { format: "png", clip: {
        x: 16 + x * zoom, y: 16 + y * zoom, width, height, scale: 1,
      } });
      const widths = await evaluate(`
        (async () => {
          const image = new Image();
          image.src = "data:image/png;base64,${data}";
          await image.decode();
          const canvas = document.createElement("canvas");
          canvas.width = ${width};
          canvas.height = ${height};
          const ctx = canvas.getContext("2d");
          ctx.drawImage(image, 0, 0);
          const pixels = ctx.getImageData(0, 0, canvas.width, canvas.height).data;
          return Array.from({ length: canvas.height }, (_, row) => {
            const values = Array.from({ length: canvas.width }, (_, col) => {
              const index = (row * canvas.width + col) * 4;
              return pixels[index] * 0.2126 + pixels[index + 1] * 0.7152 + pixels[index + 2] * 0.0722;
            });
            const low = values[0], high = Math.max(...values);
            if (high - low < 60) return null;
            const crossing = (fraction) => {
              const target = low + (high - low) * fraction;
              const index = values.findIndex((value) => value >= target);
              return index - 1 + (target - values[index - 1]) / (values[index] - values[index - 1]);
            };
            return crossing(0.9) - crossing(0.1);
          }).filter(Number.isFinite);
        })()`);
      edges.push({ zoom, rows: widths.length, meanPixels: widths.reduce((a, b) => a + b, 0) / widths.length });
    }
  }
  const result = { app, focus, renderer, viewport: [1440, 900], devicePixelRatio: 1, first, initial, initialStats,
    cold, warm, network, samples, edges, finalStats, memoryBefore: before, memoryAfter,
    heap, errors, longFrames };
  console.log(JSON.stringify(result, null, 2));
  await call("Browser.close", {}, false);
  }
} finally {
  ws?.close();
  if (!hosted) server.close();
  if (chrome.exitCode === null) {
    chrome.kill();
    await Promise.race([new Promise((done) => chrome.once("exit", done)), delay(2000)]);
  }
  await rm(profile, { recursive: true, force: true, maxRetries: 4 });
}
