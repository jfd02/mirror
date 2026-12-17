// Run from repo root after building Jetsnack and board/server/bin/mirror-server.
import assert from 'node:assert/strict';
import { execFileSync, spawn } from 'node:child_process';
import { once } from 'node:events';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';
import { unary, watch } from '../static/collab/connect.js';

const dir = 'out/jetsnack/board';
const pages = JSON.parse(await readFile(dir + '/features.json'));
const manifest = JSON.parse(await readFile(`${dir}/features/${pages[0].slug}.json`));
assert(manifest.liveBuild, 'Build the WASM board first');
const tile = manifest.tiles.find(t => t.w > 250 && t.h > 400 && manifest.live.includes(t.variants.light));
assert(tile, 'Expected a tall runnable frame on the opening page');
const temp = await mkdtemp(join(tmpdir(), 'mirror-m1-'));
const chromePath = (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME) || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
// Match board-bench on headless Linux where the live renderer has no hardware WebGL.
const graphics = process.platform === 'linux' ? ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] : [];
const chrome = spawn(chromePath, [...graphics, '--headless=new', '--use-mock-keychain', '--password-store=basic', '--remote-debugging-port=0', '--user-data-dir=' + join(temp, 'chrome'),
  '--disable-background-timer-throttling', '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows',
  '--no-first-run', 'about:blank'], { stdio: 'ignore' });
const errors = [];
let ws, server, base, seq = 0;
const pending = new Map();
async function waitFor(fn, what, timeout = 15000) {
  const end = Date.now() + timeout;
  do {
    if (errors.length) throw new Error(errors.join('\n'));
    const result = await fn();
    if (result) return result;
    await delay(50);
  } while (Date.now() < end);
  throw new Error('Timeout waiting for ' + what);
}

async function start(addr = '127.0.0.1:0') {
  server = spawn('board/server/bin/mirror-server', ['-dir', dir, '-addr', addr, '-db', join(temp, 'comments.db')]);
  let log = '';
  server.stderr.on('data', chunk => { log += chunk; });
  base = await waitFor(() => {
    if (server.exitCode !== null) throw new Error(log);
    return /url=(http:\/\/[^/]+)/.exec(log)?.[1];
  }, 'server');
}

async function stop(child) {
  if (!child || child.exitCode !== null || child.signalCode) return;
  const closed = once(child, 'exit');
  child.kill('SIGTERM');
  await closed;
}

function call(method, params, sessionId) {
  return new Promise((resolve, reject) => {
    const id = ++seq;
    pending.set(id, { resolve, reject });
    ws.send(JSON.stringify({ id, method, params, sessionId }));
  });
}

async function open(name, context, blank = false) {
  const browserContextId = context || (await call('Target.createBrowserContext', {})).browserContextId;
  const { targetId } = await call('Target.createTarget', { browserContextId, url: 'about:blank', newWindow: true });
  const { sessionId } = await call('Target.attachToTarget', { targetId, flatten: true });
  const send = (method, params = {}) => call(method, params, sessionId);
  const js = async expression => {
    const { result, exceptionDetails } = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
    if (exceptionDetails) throw new Error(exceptionDetails.exception?.description || exceptionDetails.text);
    return result.value;
  };
  const wait = (expr, timeout) => waitFor(() => js(expr), name + ': ' + expr, timeout);
  const mouse = async (type, x, y) => {
    const [left, top] = await js(`(() => {
      const box = document.querySelector('#overlay').getBoundingClientRect();
      return [box.left, box.top];
    })()`);
    return send('Input.dispatchMouseEvent', { type, x:x + left, y:y + top, button: 'left', clickCount: 1 });
  };
  const click = async (x, y) => { await mouse('mousePressed', x, y); await mouse('mouseReleased', x, y); };
  await send('Runtime.enable');
  await send('Page.enable');
  // The coordinate probes below use the whole 1280px viewport.
  await send('Page.addScriptToEvaluateOnNewDocument', { source: "if (window === top) localStorage.setItem('dc.features', 'false')" });
  await send('Emulation.setDeviceMetricsOverride', { width: 1280, height: 848, deviceScaleFactor: 1, mobile: false });
  if (blank) {
    await send('Page.navigate', { url: base + '/healthz' });
    await wait("document.body?.innerText.trim() === 'ok'");
    return { js, send };
  }
  await send('Page.navigate', { url: base + '/#tile=' + encodeURIComponent(tile.variants.light) });
  await wait(`document.querySelector('#stage')?.dataset.feature === ${JSON.stringify(manifest.feature)}`);
  await wait('document.querySelector("#avatars button") !== null', 30000);
  if (name) {
    await js(`document.querySelector('#avatars button').click(); document.querySelector('#my-name').value = '${name}';
      document.querySelector('#rename').requestSubmit()`);
    await wait(`document.querySelector('#avatars button')?.textContent.trim() === '${name[0]}'`);
  }
  return { js, wait, send, mouse, click, browserContextId, close: () => call('Target.closeTarget', { targetId }) };
}

const position = `(() => {
  const cursor = [...document.querySelectorAll('.cursor')].find(c => !c.hidden && c.textContent === 'Ada');
  if (!cursor) return null;
  const rect = cursor.getBoundingClientRect(), box = document.querySelector('#overlay').getBoundingClientRect();
  return [rect.x - box.x, rect.y - box.y];
})()`;
const cameraState = tab => tab.js("document.querySelector('#stage').dataset.camera.split(',').map(Number)");
async function expectCursor(sender, viewer, x, y) {
  const [senderX, senderY, senderZoom] = await cameraState(sender);
  const [viewerX, viewerY, viewerZoom] = await cameraState(viewer);
  const expectedX = (senderX + x / senderZoom - viewerX) * viewerZoom;
  const expectedY = (senderY + y / senderZoom - viewerY) * viewerZoom;
  await viewer.wait(`(() => {
    const p = ${position};
    return p && Math.abs(p[0] - ${expectedX}) < .1 && Math.abs(p[1] - ${expectedY}) < .1;
  })()`);
}
function camera(tab, zoom, dx, dy) {
  return tab.js(`(() => {
    const overlay = document.querySelector('#overlay');
    overlay.focus();
    document.body.dispatchEvent(new KeyboardEvent('keydown', { bubbles:true, key:'1' }));
    const box = overlay.getBoundingClientRect();
    const center = {clientX:box.left+box.width/2,clientY:box.top+box.height/2};
    for (let step = 0; step < 2; step++) {
      overlay.dispatchEvent(new WheelEvent('wheel', {...center, ctrlKey:true,deltaY:-Math.log(${zoom})/.02}));
    }
    overlay.dispatchEvent(new WheelEvent('wheel', {...center,deltaX:${dx},deltaY:${dy}}));
    return new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
  })()`);
}

async function exercise() {
  const a = await open('Ada'), b = await open('Ben');
  const count = n => `document.querySelector('#count').textContent === '${n}'`;
  await a.wait(count(2));
  for (const tab of [a, b]) await tab.wait("+document.querySelector('#stage').dataset.ready > 0", 120000);
  await camera(a, 1.25, 25, -25);
  await camera(b, 0.75, -15, 15);
  await a.mouse('mouseMoved', 690, 475);
  await expectCursor(a, b, 690, 475);
  await b.wait("document.querySelector('.peer-selection:not([hidden])') !== null");
  await b.js("document.querySelector('[aria-label=\"Jump to Ada\"]').click()");
  await b.wait("document.querySelector('#stage').dataset.zoom === '125%'");
  await b.js("document.querySelector('#following').click()");
  await camera(a, 0.8, 10, 10);
  await b.wait("document.querySelector('#stage').dataset.zoom === '80%'");
  await expectCursor(a, b, 690, 475);
  await b.send('Input.dispatchKeyEvent', { type: 'keyDown', key: 'Escape' });
  await b.wait("document.querySelector('#following').hidden");
  await a.js("document.querySelector('#comment-mode').click()");
  await a.click(670, 450);
  await a.js("document.querySelector('#draft').value='Live <test>'; document.querySelector('#draft-send').click()");
  await b.wait("document.querySelector('#open-count').textContent === '1'");
  await b.js("document.querySelector('#comments-toggle').click(); document.querySelector('.thread').click()");
  await b.wait("document.querySelector('#messages p')?.textContent === 'Live <test>'");
  await b.js("document.querySelector('#reply').value = 'draft'");
  await a.mouse('mouseMoved', 652, 477);
  await delay(200);
  assert.equal(await b.js("document.querySelector('#reply').value"), 'draft');
  const tab = await open(null, a.browserContextId);
  await tab.wait(count(2));
  await tab.close();
  // Saved tiles can appear while the application is still downloading.
  // Finish loading both clients before interrupting their Watch streams.
  if (manifest.replayRuntime) {
    for (const viewer of [a, b]) {
      await viewer.wait("document.querySelector('#board-surface').contentWindow.boardRenderer?.liveReady", 120000);
    }
  }
  await stop(server);
  assert.equal(server.exitCode, 0);
  await b.wait("document.querySelector('#connection').textContent.length > 0");
  await start(new URL(base).host);
  await b.wait(count(2));
  await b.wait("document.querySelector('#open-count').textContent === '1'");
  assert.equal(await b.js("document.querySelector('#reply').value"), 'draft');
  await b.js("document.querySelector('#t-reply').click()");
  await a.js("document.querySelector('#comments-toggle').click()");
  await a.wait("document.querySelector('.thread')?.textContent.includes('1 reply')");
  console.log('PASS: world coordinates, selection, avatars, jump/follow/Esc, live comments, tabs, restart + resync');
  await b.js("document.querySelector('#comments-toggle').click(); document.querySelector('#overlay').focus(); document.body.dispatchEvent(new KeyboardEvent('keydown',{bubbles:true,key:'Escape'}))");
  await a.js("document.querySelector('#comments-toggle').click()");
  // The thread list re-centred Ben. Re-focus the same tile on both tabs
  // before comparing CSS positions on a common time axis.
  for (const tab of [a,b]) {
    await tab.js(`(() => {
      const input = document.querySelector('#search');
      input.value = ${JSON.stringify(tile.method)};
      input.dispatchEvent(new Event('input'));
      input.dispatchEvent(new KeyboardEvent('keydown',{key:'Enter'}));
      input.value = '';
      input.dispatchEvent(new Event('input'));
    })()`);
    await camera(tab, 0.75, 0, 0);
  }
  await a.mouse('mouseMoved', 400, 400);
  await expectCursor(a, b, 400, 400);
  await b.wait("document.querySelector('#stage').dataset.zoom === '75%'");
  await delay(1500);
  await measure(a, b);
  await a.close();
  await b.wait(count(1), 6500);
  await b.wait("document.querySelectorAll('.cursor').length === 0");
  assert.deepEqual(errors, []);
  console.log('PASS: departure removed cursor and avatar');

  // Re-open the same page with a plain static feature response.
  await b.send('Page.addScriptToEvaluateOnNewDocument', { source: `
    if (window === top) {
      const get = window.fetch;
      window.attempts = 0;
      window.fetch = async (path, init) => {
        if (String(path).includes('CanvasService')) ++attempts;
        const response = await get(path, init);
        return path === ${JSON.stringify(`features/${manifest.feature}.json`)} ? new Response(response.body) : response;
      };
    }` });
  await b.send('Page.navigate', { url: base + '/?static' });
  await b.wait("window.attempts !== undefined && !!document.querySelector('#stage')?.dataset.zoom");
  await delay(500);
  assert(await b.js("attempts === 0 && [...document.querySelectorAll('[data-online]')].every(el => el.hidden)"));
  assert.deepEqual(errors, []);
  console.log('PASS: static feature manifest hides collaboration without RPC probes');
}

const percentile = (a, p) => a.toSorted((a,b) => a-b)[Math.ceil(a.length*p)-1];
const cpuTime = () => execFileSync('ps', ['-p', String(server.pid), '-o', 'time='], {encoding:'utf8'})
  .trim().split(':').reduce((n,v) => n*60+Number(v), 0);

async function measure(a, b) {
  // Each simulated tab sends up to 30 Hz and drains every broadcast on Watch.
  const original = global.fetch;
  global.fetch = (path, init) => original(new URL(path, base), init);
  const controller = new AbortController();
  const { signal } = controller;
  const clients = await Promise.all(Array.from({ length:20 }, async (_, i) => {
    const { session } = await unary('Join', { board: 'jetsnack', name: 'Peer ' + i });
    const events = watch(session, signal);
    assert((await events.next()).value.snapshot);
    const drain = (async () => {
      try { for await (const _ of events) { /* consume */ } }
      catch (err) { if (!signal.aborted) errors.push(err.message); }
    })();
    return { session, drain };
  }));
  let sent = 0, received = 0, running = true, stats;
  const start = performance.now();
  const period = 1000 / 30;
  const workers = clients.map(async ({ session }, i) => {
    let deadline = start;
    while (running) {
      const sentAt = performance.now();
      // Drop missed ticks after a stall so the client cannot burst above the server's budget.
      deadline = (sentAt - deadline >= period ? sentAt : deadline) + period;
      const t = (sentAt - start) / 1000 + i;
      const cursor = { x:tile.x + tile.w/2 + 350*Math.cos(t), y:tile.y + tile.h/2 + 310*Math.sin(t),
        viewport:{feature:manifest.feature, zoom:1} };
      sent++;
      try {
        await unary('MoveCursor', { session, cursor }, signal);
        received++;
      } catch (e) { if (!signal.aborted) errors.push(e.message); }
      await delay(Math.max(0, Math.ceil(deadline - performance.now())));
    }
  });
  try {
    await b.wait("document.querySelectorAll('.cursor:not([hidden])').length >= 20");
    await delay(1000);
    // The sender moves linearly at 0.08 CSS px/ms. Recover the time of
    // each displayed position on the observer's next animation frame.
    const cpu = cpuTime(), from = performance.now(), before = received;
    const epoch = Date.now()+300;
    await a.js(`(() => {
      function move() {
        const elapsed = Date.now() - ${epoch};
        if (elapsed >= 0) {
          const overlay = document.querySelector('#overlay');
          const rect = overlay.getBoundingClientRect();
          overlay.dispatchEvent(new PointerEvent('pointermove', {
            clientX:rect.left + 400 + elapsed*.08, clientY:rect.top + 400, pointerType:'mouse'
          }));
        }
        if (elapsed < 6000) requestAnimationFrame(move);
      }
      move();
    })()`);
    const samples = await b.js(`new Promise(resolve => {
      const times = [], latencies = [];
      function frame(now) {
        const elapsed = Date.now() - ${epoch};
        const p = ${position};
        if (elapsed > 500 && elapsed < 5900 && p) {
          times.push(now);
          latencies.push(elapsed - (p[0]-400)/.08);
        }
        if (elapsed < 6000) requestAnimationFrame(frame);
        else resolve({ times, latencies });
      }
      requestAnimationFrame(frame);
    })`);
    const seconds = (performance.now()-from)/1000;
    const cpuPercent = 100*(cpuTime()-cpu)/seconds;
    const { times, latencies } = samples;
    assert(times.length > 100, 'insufficient animation samples');
    const fps = 1000*(times.length-1)/(times.at(-1)-times[0]);
    stats = { clients:20, hzPerClient:(received-before)/20/seconds, fps, cpuPercent,
      frames:times.length, latencyP50:percentile(latencies,.5), latencyP95:percentile(latencies,.95) };
    assert(percentile(latencies, .5) > 0);
  } finally {
    running = false;
    await Promise.all(workers);
    controller.abort();
    await Promise.all(clients.map(c => c.drain));
    global.fetch = original;
  }
  // Include requests still in flight when the measurement window closed.
  console.log(JSON.stringify({ ...stats, sent, received }));
  assert.equal(received, sent);
}

try {
  await start();
  const endpoint = await waitFor(() => readFile(join(temp, 'chrome/DevToolsActivePort'), 'utf8').catch(() => ''), 'Chrome');
  const [port, path] = endpoint.trim().split('\n');
  ws = new WebSocket('ws://127.0.0.1:' + port + path);
  await once(ws, 'open');
  ws.onmessage = ({ data }) => {
    const msg = JSON.parse(data);
    if (msg.method === 'Runtime.exceptionThrown') errors.push(msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text);
    if (!msg.id) return;
    const { resolve, reject } = pending.get(msg.id);
    pending.delete(msg.id);
    if (msg.error) reject(new Error(msg.error.message));
    else resolve(msg.result);
  };
  if (process.argv[2] === '--compare') {
    const { compare, score } = await import('./cursors.mjs');
    const tab = await open('Comparison', null, true);
    const esm = (await readFile(process.argv[3])).toString('base64');
    const traces = await tab.js(`(${compare})('data:text/javascript;base64,${esm}')`);
    const { data } = await tab.send('Page.captureScreenshot');
    await writeFile('out/cursors.png', Buffer.from(data, 'base64'));
    await writeFile('out/cursors.json', JSON.stringify(traces));
    for (const trace of traces) {
      console.log(trace.name, trace.input.length, trace.samples.length, trace.frames.length);
      console.table({ board: score(trace, 'board'), spline: score(trace, 'spline') });
    }
    assert.deepEqual(errors, []);
  } else await exercise();
} finally {
  ws?.close();
  await Promise.all([stop(chrome), stop(server)]);
  await rm(temp, { recursive:true, force:true, maxRetries:5 });
}
