// Time the first visible reference separately from full replay readiness.
// BASE points to the Go server with the four V5 benchmark viewports.
const assert = require('node:assert/strict');
const { chromium, request } = require('playwright');
const { largestPage } = require('./pages.cjs');

async function measure(browser, route) {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
  try {
    const client = await page.context().newCDPSession(page);
    await client.send('Network.enable');
    await client.send('Network.emulateNetworkConditions', {
      offline: false, latency: 40, downloadThroughput: 50e6 / 8, uploadThroughput: 50e6 / 8,
    });
    await page.addInitScript(() => {
      if (window !== top) return;
      localStorage.setItem('dc.name', 'Preview timing');
      const proto = CanvasRenderingContext2D.prototype;
      const draw = proto.drawImage;
      proto.drawImage = function(image, ...args) {
        const result = draw.call(this, image, ...args);
        if (this.canvas.id !== 'overlay' || !(image instanceof Image) || !image.naturalWidth ||
            !/atlas-|shots\//.test(image.src)) return result;
        const [x, y, w, h] = args.slice(-4);
        if (x < this.canvas.width && y < this.canvas.height && x + w > 0 && y + h > 0) {
          proto.drawImage = draw;
          requestAnimationFrame(() => { window.firstReference = performance.now(); });
        }
        return result;
      };
    });
    await page.goto(process.env.BASE + '/' + route, { waitUntil: 'domcontentloaded' });
    await page.waitForFunction(() => {
      const s = document.querySelector('#stage')?.dataset;
      return +s?.ready > 0 && s.ready === s.available && s.referenceReady === s.references;
    });
    return await page.evaluate(() => window.firstReference);
  } finally {
    await page.close();
  }
}

(async () => {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: process.platform === 'darwin' ? ['--use-angle=metal', '--enable-gpu', '--ignore-gpu-blocklist'] : ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const api = await request.newContext();
  try {
    const routes = [];
    for (const app of ['jetsnack', 'nowinandroid', 'element-x']) {
      const {slug, count} = await largestPage(api, `${process.env.BASE}/${app}/`);
      routes.push(`${app}/#/${slug}`);
      console.log(app, slug, count, 'previews');
    }
    const timings = new Map([...routes, 'element-x/#/home'].map(r => [r, []]));
    for (let i = 0; i < 5; i++) {
      for (const [route, values] of timings) values.push(await measure(browser, route));
    }
    for (const [route, values] of timings) {
      console.log(route, values.map(Math.round));
      assert(values.every(ms => ms > 0 && ms < 1000), route + ' first visible reference');
    }
  } finally {
    await api.dispose();
    await browser.close();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
