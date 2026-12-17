// Build the Jetsnack history in board/README.md and set BASE to the Go server.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const fs = require('node:fs');

async function test(browser) {
  const base = process.env.BASE || 'http://127.0.0.1:8737';
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
  page.setDefaultTimeout(15000);
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  await page.addInitScript(() => {
    if (!location.pathname.endsWith('/compare.html')) return;
    window.tasks = [];
    new PerformanceObserver(list => window.tasks.push(...list.getEntries().map(t => t.duration)))
      .observe({ entryTypes: ['longtask'] });
  });
  const capture = async name => {
    if (process.env.SHOTS) {
      fs.mkdirSync(process.env.SHOTS, { recursive: true });
      await page.screenshot({ path: process.env.SHOTS + '/' + name + '.png' });
    }
  };
  const ready = () => page.waitForSelector('#stage[aria-busy=false]');
  const images = count => page.waitForFunction(n => {
    const imgs = [...document.querySelectorAll('#sheet img')];
    return imgs.length === n && imgs.every(i => i.complete && i.naturalWidth);
  }, count);
  // The destination bar requires both navigation locals. Exercise the default
  // and large-font variants separately so a working sibling cannot hide a gap.
  async function destinations(revision) {
    await page.click('[data-page=home]');
    await page.uncheck('#only');
    for (const method of ['CartPreview', 'HomePreview']) {
      const rows = page.locator('.layer').filter({ hasText: method });
      assert.equal(await rows.count(), 2);
      for (const row of await rows.all()) {
        await row.click();
        await images(2);
        assert.match(await page.innerText('#percent'), /% changed$/);
        assert.equal(await page.isEnabled('[data-view=diff]'), true);
        if ((await row.innerText()).includes('2×')) await capture(revision + '-' + method);
      }
    }
  }
  const summary = () => page.locator('#summary span').allTextContents();
  const name = () => page.locator('#name').innerText();
  await page.goto(base + '/jetsnack/#/home');
  await page.click('#app-menu');
  assert.equal(await page.locator('#boards [href="/jetsnack/@0682504e/"]').count(), 1);
  await page.keyboard.press('ArrowDown');
  assert.equal(await page.evaluate(() => document.activeElement.id), 'compare-link');
  await page.keyboard.press('Enter');
  await ready();
  assert.equal(await page.locator('[aria-current=page]').getAttribute('data-page'), 'home');
  await page.selectOption('#to', 'jetsnack@0682504e');
  await ready();
  await page.click('#swap');
  await ready();
  await page.click('[data-page=all]');
  const january = await summary();
  console.log('January to pinned, light', january);
  await destinations('january');
  await page.click('[data-page=all]');
  await page.check('#only');
  // Some reference builds also differ by less than 0.01% on two rows.
  // Require every substantive change and check the summary against all rows.
  const changed = await page.locator('.layer').allTextContents();
  assert.deepEqual(january, [changed.length + ' changed', '0 added', '0 removed']);
  const tiny = changed.filter(text => text.includes('<0.01%'));
  for (const row of tiny) assert.match(row, /FilterScreenPreview|SearchResultPreview/);
  assert.deepEqual(changed.filter(text => !tiny.includes(text)).map(text => text.trim().replace(/[.\d]+%$/, '')),
    ['CartPreview', 'CartPreview · 2×', '#1PreviewDestinationBar', '#2PreviewDestinationBar · 2×',
      'SearchResultPreview · 2×', 'JetsnackApp']);
  const first = await name();
  await page.keyboard.press(']');
  assert.notEqual(await name(), first);
  await page.keyboard.press('[');
  assert.equal(await name(), first);
  await page.locator('.layer').filter({ hasText: 'SearchResultPreview · 2×' }).click();
  await images(2);
  assert.equal(await page.innerText('#percent'), '26.88% changed');
  const sizes = await page.locator('img').evaluateAll(images => images.map(img => img.naturalHeight));
  assert.deepEqual(sizes, [264, 281]);
  await capture('search-light');
  await page.click('[data-view=overlay]');
  await images(2);
  await page.locator('#alpha').focus();
  await page.keyboard.press('Home');
  assert.equal(await page.locator('.stack img').last().evaluate(i => getComputedStyle(i).opacity), '0');
  await page.keyboard.press('End');
  assert.equal(await page.locator('.stack img').last().evaluate(i => getComputedStyle(i).opacity), '1');
  await page.keyboard.press('PageDown');
  await page.keyboard.press('PageDown');
  await page.keyboard.press('PageDown');
  await capture('overlay');
  await page.click('[data-view=diff]');
  await images(1);
  const tinted = await page.locator('#sheet img').evaluate(img => {
    const canvas = document.createElement('canvas');
    canvas.width = img.naturalWidth;
    canvas.height = img.naturalHeight;
    const ctx = canvas.getContext('2d');
    ctx.drawImage(img, 0, 0);
    const pixels = ctx.getImageData(0, 0, canvas.width, canvas.height).data;
    let count = 0;
    for (let i = 0; i < pixels.length; i += 4) if (pixels[i] > pixels[i + 1] + 70) count++;
    return (count * 100 / (pixels.length / 4)).toFixed(2);
  });
  assert.equal(tinted, '26.88');
  await page.emulateMedia({ colorScheme: 'dark' });
  await capture('diff-dark');
  await page.keyboard.press('d');
  await ready();
  await images(1);
  console.log('January to pinned, dark', await summary());
  await page.click('[data-view=side]');
  await images(2);
  await page.click('[data-page=components]');
  assert.equal(await page.locator('.layer').count(), 0);
  await page.uncheck('#only');
  await images(2);
  await page.focus('#layers');
  await page.keyboard.press('ArrowDown');
  const selected = await name();
  console.log('January comparison long tasks (ms)', await page.evaluate(() => window.tasks));
  await page.reload();
  await ready();
  assert.equal(await name(), selected);
  assert.equal(await page.getAttribute('button[data-theme=dark]', 'aria-pressed'), 'true');
  // March renamed SnackCardPreview and introduced desktop and interaction states.
  await page.selectOption('#from', 'jetsnack');
  await ready();
  await page.selectOption('#to', 'jetsnack@cae3dc28');
  await ready();
  await page.click('[data-page=all]');
  const march = await summary();
  console.log('Pinned to March, dark', march);
  assert.deepEqual(march, ['33 changed', '26 added', '3 removed', '2 unavailable']);
  await destinations('march');
  const broken = page.locator('.layer').filter({ hasText: 'SearchResultPreview' });
  assert.equal(await broken.count(), 2);
  for (const row of await broken.all()) {
    await row.click();
    await images(1);
    assert.equal(await page.innerText('#percent'), 'Unavailable');
    assert.match(await page.innerText('figure:last-child .empty'), /maxWidth.*minWidth/);
    assert.equal(await page.isDisabled('[data-view=diff]'), true);
  }
  await capture('constraints-dark');
  await page.click('[data-page=components]');
  assert.ok(await page.locator('[aria-current] .added').count());
  assert.ok(await page.locator('[aria-current] .removed').count());
  await page.check('#only');
  await page.click('.layer:has(.added)');
  await images(1);
  assert.equal(await page.innerText('#percent'), 'Added');
  assert.equal(await page.locator('[data-view=diff]').isDisabled(), true);
  assert.equal(await page.locator('figure:first-child .empty').count(), 1);
  await page.focus('#layers');
  await page.keyboard.press('End');
  await images(1);
  assert.match(await name(), /SnackCardPreview/);
  assert.equal(await page.innerText('#percent'), 'Removed');
  assert.equal(await page.locator('figure:last-child .empty').count(), 1);
  await page.keyboard.press('Home');
  await images(2);
  await page.mouse.move(1, 1);
  await capture('components-dark');
  await page.click('[data-page=snack-detail]');
  await images(2);
  await page.mouse.move(1, 1);
  await capture('detail-dark');
  await page.click('[data-page=all]');
  await page.click('#swap');
  await ready();
  const flipped = await summary();
  assert.equal(parseInt(flipped[1]), parseInt(march[2]));
  assert.equal(parseInt(flipped[2]), parseInt(march[1]));
  await page.click('button[data-theme=light]');
  await ready();
  console.log('March to pinned, light', await summary());
  console.log('March comparison long tasks (ms)', await page.evaluate(() => window.tasks));
  await page.click('figure:first-child a');
  await page.waitForSelector('#app-menu:enabled');
  await page.waitForFunction(() => {
    const { ready, referenceReady } = document.querySelector('#stage').dataset;
    return +ready > 0 || +referenceReady > 0;
  }, null, {timeout:30000});
  assert.ok(new URL(page.url()).pathname.endsWith('/@cae3dc28/'));
  await page.click('#app-menu');
  await page.waitForSelector('#boards [aria-current]');
  assert.match(await page.innerText('#boards [aria-current]'), /cae3dc28/);
  await page.click('#compare-link');
  await ready();
  assert.equal(await page.inputValue('#to'), 'jetsnack@cae3dc28');
  assert.deepEqual(errors, []);
  console.log('PASS compare controls, links, themes, filters, pixel counts, tint and navigation');
}

(async () => {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  try { await test(browser); } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
