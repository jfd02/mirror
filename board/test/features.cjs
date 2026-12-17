// Run against the Go server with a fresh comments database and a verified Jetsnack board.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { catalog } = require('./pages.cjs');

async function run(base) {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  const errors = [];
  const waitFor = (page, slug) => page.waitForFunction(s => document.querySelector('#stage').dataset.feature === s &&
    window.boardManifest?.feature === s, slug);
  const row = (page, slug) => page.locator('button[data-feature="' + slug + '"]');
  try {
    const a = await browser.newPage(), b = await browser.newPage();
    const groups = await catalog(a.request, base);
    const first = groups[0].slug;
    for (const [page, user] of [[a, 'Ada'], [b, 'Ben']]) {
      page.on('pageerror', e => errors.push(e.message));
      await page.addInitScript(name => localStorage.setItem('dc.name', name), user);
    }
    const requests = [];
    for (const page of [a, b]) page.on('request', request => requests.push(new URL(request.url()).pathname));
    await a.goto(base + '?mode=dev#/components');
    await waitFor(a, 'components');
    await a.waitForFunction(() => +document.querySelector('#stage').dataset.ready > 0);
    const packs = await a.evaluate(() => {
      const m = boardManifest;
      if (!Object.keys(m.previews).every(id => id.includes('.components.'))) throw Error('foreign preview');
      if (m.tiles.length >= 38 || m.sections.length >= 19) throw Error('full board layout');
      return [...new Set(Object.entries(m.pictures).filter(([id]) => !m.previews[id].night).map(([,p]) => p.pack))];
    });
    assert.equal(packs.length, 1);
    assert.deepEqual(requests.filter(url => url.endsWith('.skp')).map(url => url.split('/').pop()), packs);
    assert(!requests.some(url => url.endsWith('/manifest.json')));
    assert.equal(await a.locator('.feature-count, .grade').count(), 0);
    await a.locator('#features-toggle').click();
    assert.equal(await a.locator('#features-toggle').getAttribute('aria-expanded'), 'false');
    await a.keyboard.press('/');
    const search = a.locator('#search');
    await search.fill('ProfilePreview');
    assert(await row(a, 'components').count() === 0);
    assert(await row(a, 'home').count() === 1);
    await search.press('ArrowDown');
    await search.press('ArrowUp');
    await search.press('Enter');
    await waitFor(a, 'home');
    assert.match(await a.locator('#ins-title').innerText(), /ProfilePreview/);
    await a.goBack();
    await waitFor(a, 'components');
    await a.goForward();
    await waitFor(a, 'home');
    await a.reload();
    if (await a.locator('#features-toggle').getAttribute('aria-expanded') === 'false') await a.locator('#features-toggle').click();
    await waitFor(a, 'home');
    assert.match(await a.locator('#ins-title').innerText(), /ProfilePreview/);
    for (const route of ['?mode=dev', '?mode=dev&legacy=1#/all']) {
      await b.goto(base + route);
      await waitFor(b, first);
      assert.equal(new URL(b.url()).hash, '#/' + first);
      assert.deepEqual(await b.locator('#feature-list [data-feature]').evaluateAll(rows => rows.map(row => row.dataset.feature)),
        groups.map(group => group.slug));
    }
    await row(b, 'home').locator('[title="Ada"]').waitFor();
    await row(a, first).locator('[title="Ben"]').waitFor();
    await b.locator('#count').click();
    await b.locator('[data-follow]').click();
    await waitFor(b, 'home');
    await b.locator('#ins-title:has-text("ProfilePreview")').waitFor();
    await b.locator('.frame[aria-selected=true]').waitFor();
    await row(a, 'components').click();
    await waitFor(b, 'components');
    await row(b, 'components').locator('[title="Ada"]').waitFor();
    assert.equal(new URL(b.url()).hash, '#/components');
    for (const theme of ['light','dark']) {
      if (await a.locator('#stage').getAttribute('data-theme') !== theme) await a.keyboard.press('d');
      await b.waitForFunction(t => document.querySelector('#stage').dataset.theme === t, theme);
    }
    await b.keyboard.press('Escape');
    await b.keyboard.press('d');
    await a.locator('#find').click();
    await a.locator('#search').fill('ButtonPreview');
    await a.locator('#search').press('Enter');
    await a.locator('#inspector').waitFor();
    const overlay = a.locator('#overlay');
    const box = await overlay.boundingBox();
    await a.locator('#comment-mode').click();
    const inspector = await a.locator('#inspector').boundingBox();
    await overlay.click({ position: { x: (box.width - inspector.width - 16) / 2, y: box.height / 2 } });
    await a.locator('#draft').fill('Component thread');
    await a.locator('#draft-send').click();
    await b.locator('#comments-toggle').click();
    await b.getByText('Component thread').waitFor();
    await b.locator('.thread .when').filter({hasText:'dark'}).waitFor();
    await row(b, 'home').click();
    await waitFor(b, 'home');
    assert.equal(await b.locator('.thread').count(), 0);
    await row(b, 'components').click();
    await waitFor(b, 'components');
    await b.locator('.thread').click();
    await b.locator('#messages').getByText('Component thread').waitFor();
    await a.locator('#comments-toggle').click();
    await a.locator('.thread').click();
    await a.locator('#t-delete').click();
    await b.locator('#messages').waitFor({ state: 'detached' });
    if (await b.locator('#comments-toggle').getAttribute('aria-expanded') === 'false') {
      await b.locator('#comments-toggle').click();
    }
    await b.locator('.thread').waitFor({ state: 'detached' });
    // Search pushes a history entry. A subsequent Layers click in Inspect
    // must replace its target, including in a newly shared URL.
    await a.goto(base + '?mode=inspect#/components');
    await waitFor(a,'components');
    await a.keyboard.press('/');
    await search.fill('SnackCard');
    assert.equal(await a.innerText('#search-count'),'3 results');
    for (const label of await a.locator('.result small').allTextContents()) {
      assert.doesNotMatch(label,/dark.*dark|light.*light/i);
    }
    await search.press('Enter');
    await a.waitForURL(/SnackCardPreview/);
    await a.locator('#layers').evaluate(el => el.scrollTop = 0);
    await a.locator('.layer.frame[title^=ButtonPreview]').first().click();
    // Copy link in the inspector gives the network address of the selection.
    await a.context().grantPermissions(['clipboard-read','clipboard-write']);
    await a.click('#copy-link');
    const href = await a.evaluate(() => navigator.clipboard.readText());
    assert.match(href,/ButtonPreview/);
    await b.goto(href);
    await b.locator('.layer.frame[aria-selected=true][title^=ButtonPreview]').first().waitFor();
    await a.goto(base + '?mode=design#/home');
    await waitFor(a,'home');
    assert.deepEqual(await a.evaluate(() => Object.keys(boardManifest.recordingErrors)),[]);
    assert(!requests.some(url => url.endsWith('/manifest.json')));
    assert.deepEqual(errors, []);
    console.log('PASS: isolated pack and layout, search, history, two peers, follow and scoped threads');
  } finally { await browser.close(); }
}
run(process.argv[2] || 'http://127.0.0.1:8737/jetsnack/').catch(err => { console.error(err); process.exitCode = 1; });
