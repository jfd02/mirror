// Measure real wheel input and first expansion on the opening viewport.
const assert = require('node:assert/strict');
const { chromium, request } = require('playwright');
const { largestPage } = require('./pages.cjs');

async function measure(browser, feature) {
  const page = await browser.newPage({ viewport: {width: 1440, height: 900} });
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  await page.goto(process.env.BASE + '/element-x/#/' + feature, { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(() => {
    const { available, ready } = document.querySelector('#stage').dataset;
    return +available > 0 && ready === available;
  }, null, { timeout: 120000 });
  const rows = await page.locator('.layer').count();
  assert(rows < 40);
  const expandMs = await page.evaluate(async () => {
    const start = performance.now();
    document.querySelector('.frame .disclose').click();
    while (!document.querySelector('.component')) {
      if (performance.now() - start > 3000) throw Error('Empty layer tree');
      await new Promise(requestAnimationFrame);
    }
    return performance.now()-start;
  });
  await page.evaluate(() => document.getElementById('board-surface').contentWindow.boardRenderer.warm());
  await page.waitForFunction(() => document.getElementById('board-surface').contentWindow?.boardRenderer?.liveReady,
    null, { timeout: 90000 });
  await page.waitForTimeout(500);
  const fps = {};
  for (const gesture of ['pan','zoom']) {
    fps[gesture] = await page.evaluate(async gesture => {
      const canvas = document.querySelector('#overlay');
      const box = canvas.getBoundingClientRect();
      const center = { clientX: box.left + box.width/2, clientY: box.top + box.height/2 };
      const next = () => new Promise(requestAnimationFrame);
      const first = await next();
      let last;
      for (let i = 0; i < 120; i++) {
        const step = i % 40 < 20 ? 1 : -1;
        const options = gesture === 'pan' ? { deltaX: 3*step } : { ctrlKey: true, deltaY: -step };
        canvas.dispatchEvent(new WheelEvent('wheel', { ...center, ...options }));
        last = await next();
      }
      return +(120000/(last-first)).toFixed(2);
    }, gesture);
  }
  console.log({ feature, rows, expandMs, fps, state: await page.evaluate(() => ({ ...document.querySelector('#stage').dataset })) });
  assert.deepEqual(errors, []);
  await page.close();
  return expandMs < 100 && Math.min(fps.pan, fps.zoom) >= 55;
}

(async () => {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: (process.env.MIRROR_BOARD_ANGLE || process.env.CANVAS_BOARD_ANGLE) === 'metal'
      ? ['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']
      : ['--use-angle=swiftshader','--enable-unsafe-swiftshader'] });
  const api = await request.newContext();
  try {
    const largest = await largestPage(api, process.env.BASE + '/element-x/');
    console.log('Largest Element X page', largest.slug, largest.count, 'previews');
    for (const feature of new Set(['home', largest.slug])) if (!await measure(browser, feature)) process.exitCode = 1;
  } finally { await api.dispose(); await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
