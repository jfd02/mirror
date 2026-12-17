// Run after ./mirror live jetsnack. Like replay.cjs, this needs Playwright and MIRROR_CHROME.
const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const { existsSync } = require('node:fs');
const { resolve, sep } = require('node:path');
const { setTimeout: delay } = require('node:timers/promises');
const { chromium } = require('playwright');

const dist = resolve(process.argv[2] || 'out/jetsnack/live/dist');
const { ids } = require(resolve(dist, 'registry.json'));
const preview = name => {
  const id = ids.find(id => id.endsWith('.' + name));
  assert(id, 'Missing ' + name);
  return id;
};

async function capture(page, id, mode) {
  if (mode === 'reuse') {
    assert.equal(await page.evaluate(id => window.__canvasVerifyPreview(id), id), 'started');
  } else {
    const query = mode === 'worker' ? '&__canvasVerify=1' : '';
    await page.goto('http://verify.test/index.html?id=' + encodeURIComponent(id) + '&clock=1000' + query);
  }
  await page.waitForFunction(() => document.body.dataset.ready ||
    document.querySelector('#status')?.textContent.startsWith('Live preview failed:'));
  const frame = await page.evaluate(() => {
    const image = document.querySelector('#root > img');
    if (!image) throw new Error(document.body.innerText);
    return { bounds: document.body.dataset.bounds, src: image.src };
  });
  return { bounds: frame.bounds, hash: createHash('sha256').update(frame.src).digest('hex') };
}

async function main() {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME) });
  try {
    const context = await browser.newContext({ viewport: { width: 411, height: 891 }, deviceScaleFactor: 2 });
    const worker = await context.newPage();
    const fresh = await context.newPage();
    const delayed = new Set();
    await context.route('http://verify.test/**', async route => {
      const path = new URL(route.request().url()).pathname;
      const file = resolve(dist, '.' + path);
      if (!file.startsWith(dist + sep) || !existsSync(file)) return route.fulfill({ status: 404 });
      // Make the two cold vector loads outlast the board's one-second resource budget.
      if (route.request().frame().page() === worker && /\/ic_(add|remove)\.xml$/.test(path)) {
        delayed.add(path);
        await delay(1600);
      }
      await route.fulfill({ path: file });
    });

    const normal = preview('QuantitySelectorPreview.1');
    const expected = await capture(fresh, normal, 'standalone');
    assert.deepEqual(expected.bounds.split(',').map(Number), [0, 0, 119.5, 24]);
    await capture(worker, preview('ButtonPreview.2'), 'worker'); // large font
    const afterLarge = await capture(worker, normal, 'reuse');
    assert.equal(delayed.size, 2);
    assert.deepEqual(afterLarge, expected);
    await capture(worker, preview('QuantitySelectorPreviewRtl'), 'reuse');
    assert.deepEqual(await capture(worker, normal, 'reuse'), expected);
    console.log('Large font → normal and RTL → LTR matched standalone bounds and PNG');
  } finally {
    await browser.close();
  }
}

main().catch(error => { console.error(error); process.exitCode = 1; });
