// Run with BASE set to a Go server hosting verified Jetsnack and Now in Android.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const checkWording = require('./wording.cjs');

async function run(browser) {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
  const errors = [], requests = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('request', request => requests.push(request.url()));
  await page.addInitScript(() => {
    localStorage.setItem('dc.realImages', 'off');
    localStorage.setItem('dc.tileView', 'diff');
  });
  const app = process.env.BASE + '/jetsnack/';
  await page.goto(app + '#/components');
  await page.locator('[data-workspace=design][aria-pressed=true]').waitFor();
  await checkWording(page);
  await page.keyboard.press('Shift+D');
  await page.locator('[data-workspace=dev][aria-pressed=true]').waitFor();
  // Current boards supply the shared transition scope in the app runtime.
  // The missing JVM render is still inspectable in the parity view.
  const cart = '#/home/com.example.jetsnack.ui.home.cart.CartKt.CartPreview';
  await page.goto(app + '?mode=inspect' + cart);
  await page.locator('#ins-title:has-text("CartPreview")').waitFor();
  await checkWording(page);
  await page.goto(app + '?dev=parity&mode=inspect' + cart);
  await page.locator('#ins-title:has-text("CartPreview")').waitFor();
  await page.locator('#view-jvm').click();
  const failure = page.locator('#ins-body details').filter({has:page.locator('.error')});
  await failure.locator('summary').waitFor();
  assert.equal(await failure.locator('.error').isVisible(),false);
  await failure.getByText('Details',{exact:true}).click();
  await page.locator('#ins-body .error').waitFor();
  assert.match(await page.locator('#ins-body .error').innerText(), /No shared element scope/);
  assert.equal(await page.locator('#open-live').count(), 0);
  await page.goto(app + '?dev=parity#/components');
  for (const mode of ['jvm','diff','live']) {
    await page.locator('#view-' + mode).click();
    assert.equal(await page.locator('#view-' + mode).getAttribute('aria-pressed'), 'true');
  }
  const now = process.env.BASE + '/nowinandroid/';
  const remote = 'com.google.samples.apps.nowinandroid.core.ui.NewsResourceCardKt.ExpandedNewsResourcePreview';
  await page.goto(now + '?mode=inspect&theme=light#tile=' + encodeURIComponent(remote));
  await page.waitForURL(url => /^#\/[^/]+\//.test(url.hash) && url.hash.endsWith(remote));
  await page.locator('.frame[aria-selected=true]').waitFor();
  await page.waitForFunction(id => window.boardManifest?.direct?.[id] && window.boardManifest?.pictures?.[id]?.remote, remote);
  // A linked frame keeps its text as a vector picture. Its remote photo
  // must have a matching overlay and still go through the image proxy.
  const photo = await page.evaluate(id => {
    const {pictures,direct} = boardManifest;
    return pictures[id]?.remote && direct?.[id]?.photos?.[0]?.url;
  }, remote);
  assert(photo, 'missing remote photo overlay for linked frame');
  await page.waitForFunction(url => performance.getEntriesByType('resource')
    .some(r => new URL(r.name).pathname === '/img' && new URL(r.name).searchParams.get('u') === url),photo,
    {timeout:60000});
  assert(!requests.some(url => /^https?:/.test(url) && !url.startsWith(process.env.BASE + '/')));
  assert.deepEqual(errors, []);
  console.log('PASS default Interact, unavailable frame, parity controls, stale preferences ignored, proxy requests only');
}

(async () => {
  const browser = await chromium.launch({executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader']});
  try { await run(browser); } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
