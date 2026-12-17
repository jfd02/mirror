// Pass board URLs to test the composited frame on both static and collaborative hosts.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { catalog, largestPage, pageManifest } = require('./pages.cjs');

async function checkPixels(page, label) {
  await page.waitForFunction(() => {
    const { ready, available } = document.querySelector('#stage')?.dataset || {};
    return +ready > 0 && ready === available;
  }, null, { timeout: 60000 });
  // Exclude the UI and error badges. A successful decode or an overlay full
  // of labels does not establish that the browser presented any pictures.
  const shot = await page.locator('#board-surface').screenshot({
    style: '#stage > :not(#board-surface), aside, #status { visibility: hidden !important; }',
  });
  const { colors, varied } = await page.evaluate(async png => {
    const image = new Image();
    image.src = 'data:image/png;base64,' + png;
    await image.decode();
    const canvas = document.createElement('canvas');
    canvas.width = image.width;
    canvas.height = image.height;
    const ctx = canvas.getContext('2d');
    ctx.drawImage(image, 0, 0);
    const pixels = new Uint32Array(ctx.getImageData(0, 0, image.width, image.height).data.buffer);
    const counts = new Map();
    let largest = 0;
    for (const pixel of pixels) {
      const count = (counts.get(pixel) || 0) + 1;
      counts.set(pixel, count);
      largest = Math.max(largest, count);
    }
    return { colors: counts.size, varied: pixels.length - largest };
  }, shot.toString('base64'));
  assert(colors > 32 && varied > 1000, label + ' is blank: ' + colors + ' colors, ' + varied + ' non-background pixels');
  console.log(label, colors, 'colors,', varied, 'non-background pixels');
}

async function main(urls) {
  assert(urls.length, 'Pass one or more Jetsnack or Element X board URLs');
  const browser = await chromium.launch({
    executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: (process.env.MIRROR_DISABLE_WEBGL || process.env.CANVAS_DISABLE_WEBGL) === '1' ? ['--disable-webgl'] : [],
  });
  try {
    for (const url of urls) {
      const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
      if ((process.env.MIRROR_BOARD_IMAGES || process.env.CANVAS_BOARD_IMAGES) === 'off') {
        await page.addInitScript(() => localStorage.setItem('dc.realImages', 'off'));
      }
      const errors = [];
      page.on('pageerror', error => errors.push(error.message));
      const shots = [];
      page.on('request', request => {
        if (new URL(request.url()).pathname.includes('/shots/')) shots.push(request.url());
      });
      const base = new URL(url);
      const largest = await largestPage(page.request, base);
      const fitUrl = new URL('#/' + largest.slug, base);
      await page.goto(fitUrl.href, { waitUntil: 'domcontentloaded' });
      await checkPixels(page, url + ' initial');
      // On Jetsnack's largest page, the Cart thumbnails and local Coil
      // pictures must open in the raster renderer without individual JVM PNGs.
      const fit = await page.evaluate(() => {
        if (window.boardManifest.app !== 'jetsnack') return null;
        const { ready, referenceReady } = document.querySelector('#stage').dataset;
        const view = document.querySelector('#board-surface').contentWindow;
        return {
          ready: +ready, atlas: +referenceReady,
          raster: [...view.document.querySelectorAll('canvas')].some(canvas => !!canvas.__canvasRasterFrame),
          live: !!view.boardRenderer.usingLive,
          local: Object.keys(boardManifest.displayPictures).filter(id => boardManifest.pictures[id]).length,
        };
      });
      if (fit) {
        assert.equal(fit.ready + fit.atlas, 18);
        assert(fit.raster && !fit.live && fit.atlas >= 2 && fit.local >= 9, JSON.stringify(fit));
        assert.deepEqual(shots, []);
      }
      const picture = /(?:\.ProfilePreview\.1|\.element\.IconPreviewKt\.IconPreview)$/;
      const group = (await catalog(page.request, base)).find(group => group.search.some(([id]) => picture.test(id)));
      assert(group, 'Missing page for test picture');
      const manifest = await pageManifest(page.request, base, group.slug);
      const id = Object.keys(manifest.pictures).find(id => picture.test(id));
      assert(id, 'Missing test picture');
      await page.goto(new URL('?test=zoom#tile=' + encodeURIComponent(id), base).href, { waitUntil: 'domcontentloaded' });
      // Zoom after the background app has installed its own Skia bindings.
      await page.waitForFunction(() => document.querySelector('#board-surface')?.contentWindow.boardRenderer?.liveReady,
        null, { timeout: 60000 });
      await page.keyboard.press('1');
      await page.waitForFunction(() => document.querySelector('#stage').dataset.zoom === '100%');
      await checkPixels(page, url + ' 1x');
      await page.keyboard.press('=');
      await page.waitForFunction(() => document.querySelector('#stage').dataset.zoom === '125%');
      await checkPixels(page, url + ' 1.25x');
      assert.deepEqual(errors, []);
      await page.close();
    }
  } finally {
    await browser.close();
  }
}

main(process.argv.slice(2)).catch(error => { console.error(error); process.exitCode = 1; });
