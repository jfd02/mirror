// Compare the worker's actual framebuffer with replay on the UI thread.
// BASE points at a multi-board server with a production Jetsnack board.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

async function capture(browser, main) {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
  const errors = [], requests = [], workers = [];
  page.on('worker', w => workers.push(w.url()));
  page.on('pageerror', e => errors.push(e.message));
  page.on('request', r => requests.push(new URL(r.url()).pathname));
  await page.addInitScript(main => {
    if (main) window.Worker = undefined;
  }, main);
  // Home ties for the most declarations and has the most tiles after theme pairing.
  await page.goto(process.env.BASE + '/jetsnack/#/home');
  await page.waitForFunction(() => {
    const s = document.querySelector('#stage')?.dataset;
    return s?.feature === 'home' && +s.ready + +s.referenceReady === 18 &&
      s.ready === s.available && s.references === s.referenceReady;
  });

  const opening = requests.slice();
  const frame = await page.evaluate(async () => {
    const win = document.querySelector('#board-surface').contentWindow;
    const image = win.document.querySelector('canvas').__canvasRasterFrame;
    const hash = await crypto.subtle.digest('SHA-256', image.data);
    return {
      hash: Array.from(new Uint8Array(hash)), runtime: boardManifest.replayRuntime,
    };
  });
  // The idle runtime may be loading by the time the hash is computed.
  assert.equal(workers.some(url => url.endsWith('/board-worker.mjs')), !main);
  assert(!opening.some(url => url.endsWith(frame.runtime.text) || /\/live\/live-.*\.js$/.test(url)));
  assert(!opening.some(url => url.endsWith('.wasm') && !url.endsWith(frame.runtime.wasm)));
  const point = await page.evaluate(() => {
    const stage = document.querySelector('#stage');
    const [x, y, z] = stage.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t => t.method === 'FilterScreenPreview');
    const rect = stage.getBoundingClientRect();
    return [rect.left + (t.x + t.w / 2 - x) * z, rect.top + (t.y + t.h / 2 - y) * z];
  });
  // An unlinked page prepares Compose when the pointer approaches a frame.
  await page.mouse.move(...point);
  await page.waitForFunction(() => document.getElementById('board-surface').contentWindow.boardFrames);
  assert(requests.some(url => url.endsWith(frame.runtime.text)));
  const full = await page.evaluate(async () => (await (await fetch('live/replay-runtime.json')).json()).wasm);
  assert(!requests.some(url => url.endsWith(full)), 'Compose downloaded a second Skiko runtime');
  assert.deepEqual(errors, []);
  if (!main) {
    await page.screenshot({ path: 'status/V5-shots/jetsnack.png' });
    await page.mouse.click(...point);
    await page.locator('.running[data-ready=true]:visible canvas').first().waitFor({ timeout: 60000 });
    assert(requests.some(url => url.endsWith(frame.runtime.text)));
    assert.deepEqual(errors, []);
  }
  await page.close();
  return frame.hash;
}

(async () => {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME) });
  try {
    assert.deepEqual(await capture(browser, false), await capture(browser, true));
    console.log('PASS identical raster pixels, hover preparation and first click');
  } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
