// Network-dependent smoke test. Run after building mirror-server and the named board.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { setTimeout as delay } from 'node:timers/promises';

const [app, method] = process.argv.slice(2);
assert(method, 'node board/test/images.mjs feeder ReaderPreview');
const dir = 'out/' + app + '/board';
const manifest = JSON.parse(await readFile(dir + '/manifest.json'));
const id = manifest.live.find(name => name.endsWith('.' + method));
assert(id, 'missing live preview ' + method);
const temp = await mkdtemp(join(tmpdir(), 'board-images-'));
const server = spawn('board/server/bin/mirror-server', ['-dir', dir, '-addr', '127.0.0.1:0', '-db', join(temp, 'test.db')]);
let log = '';
server.stderr.on('data', chunk => { log += chunk; });
// The direct verification pass uses GL even if the sheet used raster replay.
// Headless Linux needs an explicit software WebGL backend.
const graphics = process.platform === 'linux' ? ['--use-angle=swiftshader','--enable-unsafe-swiftshader'] : [];
const chrome = spawn((process.env.MIRROR_CHROME || process.env.CANVAS_CHROME) || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
  [...graphics, '--headless=new', '--no-first-run', '--use-mock-keychain', '--password-store=basic', '--remote-debugging-pipe', '--user-data-dir=' + join(temp, 'chrome')],
  { stdio: ['ignore', 'ignore', 'ignore', 'pipe', 'pipe'] });
const pending = new Map();
let buffer = '', seq = 0, sessionId;
const requests = [], direct = [], received = new Set();
chrome.stdio[4].setEncoding('utf8').on('data', chunk => {
  const packets = (buffer + chunk).split('\0');
  buffer = packets.pop();
  for (const packet of packets) {
    const msg = JSON.parse(packet);
    if (msg.id) {
      pending.get(msg.id)(msg);
      pending.delete(msg.id);
    }
    if (msg.method === 'Runtime.exceptionThrown') console.error(msg.params.exceptionDetails.exception?.description);
    if (msg.method === 'Network.responseReceived') {
      const {url, status, mimeType} = msg.params.response;
      if (status === 200 && mimeType.startsWith('image/') && url.includes('/img?u='))
        received.add(new URL(url).searchParams.get('u'));
    }
    if (msg.method === 'Network.requestWillBeSent') {
      const url = msg.params.request.url;
      if (url.includes('/img?u=')) requests.push(url);
      else if (/^https?:/.test(url) && new URL(url).hostname !== '127.0.0.1') direct.push(url);
    }
  }
});
async function call(method, params = {}) {
  const id = ++seq;
  const reply = new Promise(resolve => pending.set(id, resolve));
  chrome.stdio[3].write(JSON.stringify({ id, method, params, sessionId }) + '\0');
  const msg = await reply;
  if (msg.error) throw Error(msg.error.message);
  return msg.result;
}
async function js(expression) {
  const { result, exceptionDetails } = await call('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
  if (exceptionDetails) throw Error(exceptionDetails.exception?.description || exceptionDetails.text);
  return result.value;
}
async function until(fn, label, timeout = 30000) {
  const end = Date.now() + timeout;
  do {
    const value = await fn();
    if (value) return value;
    await delay(100);
  } while (Date.now() < end);
  throw Error('Timed out waiting for ' + label);
}
const wait = (expr, timeout) => until(() => js(expr), expr, timeout);
const key = key => call('Input.dispatchKeyEvent', { type: 'keyDown', key });
async function capture(mode) {
  await delay(400);
  const { data } = await call('Page.captureScreenshot');
  await writeFile('out/' + app + '-' + mode + '.png', Buffer.from(data, 'base64'));
}
async function stop(child) {
  if (child.exitCode !== null || child.signalCode) return;
  const closed = once(child, 'exit');
  child.kill();
  await closed;
}

try {
  const base = await until(() => /url=(http:\/\/[^/]+)/.exec(log)?.[1], 'server');
  const { targetId } = await call('Target.createTarget', { url: 'about:blank' });
  sessionId = (await call('Target.attachToTarget', { targetId, flatten: true })).sessionId;
  await call('Runtime.enable');
  await call('Page.enable');
  await call('Network.enable');
  await call('Emulation.setDeviceMetricsOverride', { width: 1340, height: 880, deviceScaleFactor: 1, mobile: false });
  await call('Page.addScriptToEvaluateOnNewDocument', { source: `
    if (window === top) {
      let notify;
      window.results = {};
      Object.defineProperty(window, "boardNotice", {
        set(fn) { notify = fn },
        get() { return (id, state, value) => {
          if (state.startsWith("verified")) window.verified = id;
          if (state === "ready") window.results = {};
          if (state === "recorded") results[id] = value.split(",").map(Number).slice(5);
          if (state === "error" || state === "interaction-error") results[id] = { error: value };
          notify?.(id, state, value);
        } }
      });
    }` });
  const focused = 'window.results?.[' + JSON.stringify(id) + ']';
  await call('Page.navigate', { url: base + '/#tile=' + encodeURIComponent(id) });
  async function checkImage() {
    // Direct stills draw on the overlay without emitting a Skia recording.
    // Wait for the visible viewport and check this preview's own proxy response.
    const photos = manifest.displayStills?.[id]?.photos;
    if (photos?.length) {
      await wait(`(() => {
        const d = document.querySelector('#stage')?.dataset;
        return window.boardManifest?.direct?.[${JSON.stringify(id)}] && +d?.ready && d.ready === d.available;
      })()`, 60000);
      assert(photos.some(({url}) => received.has(url)), 'no successful image response for ' + id);
    } else {
      const loaded = await wait(focused, 60000);
      assert(loaded[0] > 0, 'no successful image request for ' + id);
    }
  }
  await checkImage();
  if (manifest.pictures?.[id]) {
    assert(manifest.imageDependent.includes(id), 'missing image dependency in recording');
    const picture = await js('window.boardManifest.pictures?.[' + JSON.stringify(id) + ']');
    if (picture) {
      assert(picture.remote && manifest.displayStills?.[id]?.photos?.length,
        'a remote picture was replayed without its photo overlay');
    }
  }
  console.log(id, requests.length, 'requests');
  assert(requests.length > 0, 'expected successful image request');
  assert.equal(await js('!!document.getElementById("real-images")'), false);
  assert.match(await js('document.getElementById("board-surface").src'), /[?&]images=proxy/);
  await capture('on');
  await js(`(() => {
    const canvas = document.getElementById('overlay');
    const {left,top,width,height} = canvas.getBoundingClientRect();
    for (const type of ['pointerdown','pointerup']) canvas.dispatchEvent(new PointerEvent(type,
      {clientX:left+width/2,clientY:top+height/2,bubbles:true,pointerId:1}));
  })()`);
  await wait('document.querySelector(".running:not([hidden])") != null', 60000);
  await delay(1200);
  await capture('design');
  await js('window.results = undefined');
  received.clear();
  await call('Page.reload');
  await checkImage();
  assert.equal(direct.length, 0);
  console.log('PASS proxy on canvas, Design and reload');
  if (process.env.SCAN) {
    // Fitting a large All page can put every tile in the thumbnail overview.
    // Visit each feature and retain both themes across renderer resets.
    const results = {};
    const features = JSON.parse(await readFile(dir + '/features.json'));
    for (const { slug } of features) {
      await call('Page.navigate', { url: base + '/?theme=light#/' + encodeURIComponent(slug) });
      await wait('document.getElementById("stage")?.dataset.feature === ' + JSON.stringify(slug));
      if (!await js('window.boardManifest.live.length')) continue;
      await js('document.getElementById("overlay").focus()');
      await key('0');
      for (const mode of ['light', 'dark']) {
        if (mode === 'dark') await key('d');
        await wait(`(() => {
          const d = document.getElementById('stage').dataset;
          return d.theme === '${mode}' && +d.available > 0 && d.ready === d.available;
        })()`, 180000);
        for (const [id, value] of Object.entries(await js('window.results'))) {
          if (!results[id]?.[0]) results[id] = value;
        }
      }
    }
    await writeFile('out/' + app + '-images.json', JSON.stringify(results, null, 2));
    const counts = Object.values(results);
    console.log({ ids: manifest.live.length, recorded: counts.filter(Array.isArray).length,
      withImages: counts.filter(v => v[0]).length, packaged: counts.filter(v => v[2]).length,
      withErrors: counts.filter(v => v[1]).length,
      sceneErrors: counts.filter(v => v.error).length });
  }
  const baseline = requests.length;
  await call('Page.navigate', { url: base + '/live/index.html?board=1&check=1&images=proxy' });
  await wait('!!window.boardRenderer?.check');
  await js('window.boardRenderer.check(' + JSON.stringify(id) + ')');
  await until(async () => {
    const result = await js('({verified:window.verified, error:window.results?.[' + JSON.stringify(id) + ']?.error})');
    if (result.error) throw Error(id + ': ' + result.error);
    return result.verified === id;
  }, 'verification of ' + id);
  await call('Page.navigate', { url: base + '/live/index.html?clock=1000&images=proxy&id=' + encodeURIComponent(id) });
  await wait('document.body?.dataset.ready');
  assert.equal(requests.length, baseline);
  assert.equal(direct.length, 0);
  console.log('PASS both verification modes suppress remote images');
} finally {
  await Promise.all([stop(chrome), stop(server)]);
  await rm(temp, { recursive: true, force: true, maxRetries: 3 });
}
