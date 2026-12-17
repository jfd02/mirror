// Run against a fresh multi-board server with the pin and @0682504e.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const base = process.env.BASE || 'http://127.0.0.1:8737';
const card = 'com.example.jetsnack.ui.components.SnacksKt.SnackCardPreview.1';
const revision = '0682504e8f3c070e471b1c5571945f3cce09c5a2';
const pin = '924e1b5587f54f1a8b48c39aee0f30c2f503f97d';

async function run(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900},
    permissions:['clipboard-read','clipboard-write']});
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  await page.addInitScript(() => localStorage.setItem('dc.name','Maya Chen'));
  const key = k => page.keyboard.press(k);
  const ready = async commit => {
    await page.waitForSelector('#comment-mode:visible');
    await page.waitForFunction(() => {
      const d = document.querySelector('#stage').dataset;
      return d.camera && +d.ready && d.ready === d.available;
    },null,{timeout:60000});
    assert.equal(await page.evaluate(() => boardManifest.commit),commit);
  };
  const point = (x,y) => page.evaluate(([id,x,y]) => {
    const t = boardManifest.tiles.find(t => Object.values(t.variants).includes(id));
    const stage = document.querySelector('#stage'), box = stage.getBoundingClientRect();
    const [cx,cy,z] = stage.dataset.camera.split(',').map(Number);
    return [box.x+(t.x+x-cx)*z,box.y+(t.y+y-cy)*z];
  },[card,x,y]);
  const inspect = async commit => {
    await key('i');
    await page.mouse.click(...await point(60,180));
    const link = page.locator('#inspector .ins-src.current a.location');
    await link.waitFor();
    const href = await link.getAttribute('href');
    assert.ok(href.includes('/blob/'+commit+'/Jetsnack/app/'),href);
    assert.match(href,/Snacks\.kt#L\d+$/);
    await page.locator('#inspector .ins-excerpts pre').first().waitFor();
    assert.equal(new URL(page.url()).searchParams.get('mode'),'inspect');
    assert.match(page.url(),/\?sem=\d+$/);
  };
  const toolbar = async () => {
    const items = await page.locator('#bar button:visible').evaluateAll(buttons =>
      buttons.map(b => {
        const r = b.getBoundingClientRect();
        return [b.id || b.innerText,r.left,r.right,r.top,r.bottom,b.scrollWidth-b.clientWidth];
      }));
    for (const id of ['Light','Dark','comments-toggle','count'])
      assert(items.some(([name]) => name === id),id);
    let edge = 0;
    for (const [id,left,right,top,bottom,overflow] of items) {
      assert(left >= edge && right <= 1440 && top >= 0 && bottom <= 48 && overflow <= 1,id);
      edge = right;
    }
  };
  const live = async () => {
    await key('Shift+D');
    await page.mouse.click(...await point(60,180));
    await page.locator('.running[data-ready=true]:visible').waitFor({timeout:60000});
    await key('Shift+D');
    await page.locator('#inspector:visible').waitFor();
    const supportsInspection = await page.evaluate(() =>
      !!document.querySelector('#board-surface').contentWindow.inspectDesignFrame);
    if (supportsInspection) {
      await page.locator('#ins-body[data-source=live]').waitFor();
      await page.locator('.running:visible').waitFor();
    } else {
      await page.locator('.running').waitFor({state:'hidden'});
      await page.locator('#ins-body').getByText(/[Rr]ecorded .*preview/).waitFor();
    }
  };
  await page.goto(base+'/jetsnack/?theme=light&mode=dev#/components/'+card);
  await ready(pin);
  await inspect(pin);
  for (const device of ['tablet','declared']) {
    await page.click('#device');
    await page.click('[data-value='+device+']');
    await page.waitForSelector('#stage[data-device='+device+']');
    await page.click('#copy-link');
    const link = new URL(await page.evaluate(()=>navigator.clipboard.readText()));
    assert.equal(link.searchParams.get('device'),device);
    assert.equal(link.searchParams.get('mode'),'inspect');
    assert.match(link.hash,/\?sem=\d+$/);
  }
  await page.click('#app-menu');
  await page.click('#compare-link');
  await page.waitForSelector('#stage[aria-busy=false]');
  assert.equal(await page.getAttribute('#name','title'),card);
  await page.selectOption('#to','jetsnack@0682504e');
  await page.waitForSelector('#stage[aria-busy=false]');
  await page.click('figure a[title="Open 0682504e"]');
  await ready(revision);
  assert.equal(new URL(page.url()).pathname,'/jetsnack/@0682504e/');
  await inspect(revision);

  await key('Control+c');
  assert(!await page.locator('#stage.comment-mode').count());
  await key('c');
  await page.mouse.click(...await point(130,134));
  const draft = page.locator('#draft');
  const shortcutText = 'C D / F 0 1 + - I ?';
  await draft.pressSequentially(shortcutText);
  await key('Control+\\');
  assert.equal(await draft.inputValue(),shortcutText);
  assert(!await page.locator('#sidebar.collapsed').count());
  assert.equal(await page.getAttribute('#stage','data-theme'),'light');
  await draft.fill('Keep this spacing when the card changes size?');
  const post = page.waitForRequest('**/AddComment');
  await key('Control+Enter');
  assert.equal((await post).postDataJSON().comment.previewId,card);
  const marker = page.locator('.review-pin:not([data-id=draft])');
  await marker.waitFor();
  await toolbar();
  for (const scheme of ['light','dark']) {
    if (scheme === 'dark') await key('d');
    await page.emulateMedia({colorScheme:scheme});
    await page.waitForSelector('#stage[data-theme='+scheme+']');
    await ready(revision);
    await inspect(revision);
    await marker.waitFor();
    await page.keyboard.down('Alt');
    await page.mouse.move(...await point(55,206));
    await page.waitForFunction(() => document.querySelector('#layers .text[aria-selected=true]')?.innerText.includes('Cupcake'));
    if (process.env.SHOTS) await page.screenshot({path:process.env.SHOTS+'/inspect-'+scheme+'.png'});
    await page.keyboard.up('Alt');
  }
  await key('d');
  await ready(revision);
  await live();
  await marker.click();
  await page.click('#t-copy');
  await page.waitForFunction(async () => (await navigator.clipboard.readText()).includes('?thread='));
  const link = await page.evaluate(() => navigator.clipboard.readText());
  assert.equal(new URL(link).pathname,'/jetsnack/@0682504e/');
  await key('Escape');
  await page.click('#app-menu');
  await page.click('#boards a[href="/jetsnack/"]');
  await ready(pin);
  await page.click('[data-feature=components]');
  await page.waitForSelector('#stage[data-feature=components]');
  await ready(pin);
  assert.equal(await page.textContent('#open-count'),'');
  assert.equal(await marker.count(),0);
  await key('/');
  await page.fill('#search','SnackCard');
  await key('ArrowDown');
  await key('ArrowUp');
  await key('Escape');
  await page.evaluate(id => { location.hash = '#/components/'+id; },card);
  await page.waitForFunction(id => location.hash.includes(id),card);
  await key('0');
  await page.waitForFunction(() => parseInt(document.querySelector('#stage').dataset.zoom)<100);
  await key('1');
  await page.waitForSelector('#stage[data-zoom="100%"]');
  await key('f');
  await page.waitForSelector('#stage[data-zoom="200%"]');
  await inspect(pin);
  await live();
  // Session-local semantics have no portable call path in the recorded tree.
  await page.locator('#ins-body[data-source=live]').waitFor();
  await page.mouse.click(...await point(60,180));
  await page.locator('#ins-body .dimensions').waitFor();
  const liveSource = page.locator('#ins-body .ins-src.current a.location');
  await liveSource.waitFor();
  assert.match(await liveSource.getAttribute('href'),new RegExp('/blob/'+pin+'/'));
  assert.doesNotMatch(page.url(),/\?(sem|node)=/);
  const localPin = async () => {
    const localPost = page.waitForRequest('**/AddComment');
    await key('c');
    await page.mouse.click(...await point(60,180));
    await draft.fill('Check this after tapping');
    await key('Control+Enter');
    const local = (await localPost).postDataJSON().comment;
    assert.equal(local.previewId,card);
    assert(!local.review.anchor.path);
    await marker.click();
    await page.click('#t-delete');
    await marker.waitFor({state:'detached'});
  };
  await localPin();
  await key('Shift+D');
  await page.locator('.running:visible').waitFor();
  await localPin();
  await page.goto(link);
  await ready(revision);
  await page.getByText('Keep this spacing when the card changes size?').first().waitFor();
  await page.click('#t-delete');
  await marker.waitFor({state:'detached'});
  assert.deepEqual(errors,[]);
  console.log('PASS inspected frame in Compare, per-version source links, pins, thread link, live frames, toolbar and shortcuts');
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try { await run(browser); } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
