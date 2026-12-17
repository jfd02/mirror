// Run from the repository root with mirror-server and the Jetsnack version
// boards from board/README.md. Each run uses a private comments database.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const fs = require('node:fs');
const { join } = require('node:path');
const { tmpdir } = require('node:os');
const { once } = require('node:events');

const shots = process.env.SHOTS || 'status/N1-polish-shots';
const card = 'com.example.jetsnack.ui.components.SnacksKt.SnackCardPreview.1';

async function check(browser, base, width, theme) {
  const page = await browser.newPage({viewport:{width,height:900},colorScheme:theme});
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  page.setDefaultTimeout(15000);
  const click = selector => page.locator(selector).click();
  const key = name => page.keyboard.press(name);
  const wait = selector => page.locator(selector).first().waitFor();
  const ready = async () => {
    await page.waitForFunction(() => {
      const d = document.querySelector('#stage').dataset;
      return d.camera && d.ready === d.available && d.references === d.referenceReady;
    }, null, {timeout:60000});
    await wait('#comments-toggle');
  };
  async function shot(name) {
    await page.mouse.move(4,4);
    await page.waitForTimeout(170);
    const problems = await page.evaluate(() => {
      const errors = [];
      const visible = s => Array.from(document.querySelectorAll(s)).filter(b=>b.getClientRects().length && getComputedStyle(b).visibility !== 'hidden');
      const bar = document.getElementById('bar');
      if (bar.scrollWidth > bar.clientWidth) errors.push('Toolbar scrolls horizontally');
      const controls = visible('#file-head > *, #bar button, #bar select, #summary');
      let right = 0;
      for (const el of controls) {
        const r = el.getBoundingClientRect();
        if (r.left < right-.5 || r.right > innerWidth || r.top < 0 || r.bottom > 48 ||
            el.scrollWidth > el.clientWidth+1 || el.scrollHeight > el.clientHeight+1) {
          errors.push([el.id || el.textContent, r.toJSON(), right]);
        }
        right = r.right;
      }
      const labels = [document.title,document.body.innerText,...visible('button, [title], [aria-label], [placeholder]')
        .flatMap(b=>[b.title,b.getAttribute('aria-label'),b.placeholder])];
      for (const label of labels) {
        // A source package or a frame can legitimately be named Design System.
        if (/\b(?:Design(?! [Ss]ystem)|Dev)\b/.test(label)) errors.push(label);
      }
      return errors;
    });
    assert.deepEqual(problems,[],name);
    assert.deepEqual(errors,[],name);
    await page.screenshot({path:join(shots,`${width}-${theme}-${name}.png`)});
  }
  const url = base+'/jetsnack/?theme='+theme+'&mode=interact#/';
  await page.addInitScript(() => localStorage.setItem('dc.name','Maya Chen'));
  let release;
  const gate = new Promise(resolve => { release = resolve; });
  const hold = async route => { await gate; await route.continue(); };
  const resources = /\.(?:wasm|png|pack)(?:\?|$)/;
  await page.route(resources,hold);
  await page.goto(url+'components',{waitUntil:'domcontentloaded'});
  await wait('#stage[data-camera]');
  await wait('#comments-toggle');
  await wait('#loading');
  await shot('loading');
  release();
  await ready();
  await wait('#welcome');
  await shot('welcome');
  await click('#dismiss');
  await page.reload();
  await ready();
  assert(!await page.isVisible('#welcome'));
  await shot('interact');
  assert.equal(await page.locator('#frame-menu,[data-size]').count(),0);
  for (const id of ['device','fontScale','locale']) {
    await click('#'+id);
    await wait('#setting-menu [aria-checked=true]');
    await shot(id);
    await key('End');
    assert(await page.locator('#setting-menu button:last-child').evaluate(b=>b===document.activeElement));
    await key('Escape');
    assert(!await page.isVisible('#setting-menu'));
    assert(await page.locator('#'+id).evaluate(b=>b===document.activeElement));
  }
  // Stress the largest supported Pages width and a full avatar stack.
  // The isolated server only has this one viewer.
  const fits = await page.evaluate(() => {
    const side = document.getElementById('sidebar');
    const bar = document.getElementById('bar');
    const people = document.getElementById('avatars');
    const extra = [1,2,3].map(() => people.firstElementChild.cloneNode(true));
    const alerts = document.getElementById('unread-count');
    const text = alerts.textContent;
    document.body.style.setProperty('--panel','420px');
    people.append(...extra);
    alerts.textContent = '99';
    const fits = bar.scrollWidth <= bar.clientWidth && side.clientWidth >= 419;
    extra.forEach(el=>el.remove());
    alerts.textContent = text;
    document.body.style.removeProperty('--panel');
    return fits;
  });
  assert(fits,'Toolbar overflows when Pages is wide');

  await key('?');
  await wait('#shortcut-sheet');
  await shot('shortcuts');
  await key('Escape');
  await click('#app-menu');
  await wait('#compare-link');
  await shot('versions');
  await key('Escape');
  await key('/');
  await page.fill('#search','SnackCard');
  await key('?');
  assert(!await page.isVisible('#shortcut-sheet'));
  await shot('search-empty');
  await page.fill('#search','SnackCard');
  await shot('search');
  await key('Escape');
  await click('#count');
  await shot('people');
  await click('#count');
  await click('#comments-toggle');
  await wait('.empty-threads');
  await shot('comments-empty');
  const edge = await page.locator('#right-edge').boundingBox();
  await page.mouse.move(edge.x+3,200);
  await page.mouse.down();
  await page.mouse.move(width-396,200);
  await page.mouse.up();
  assert.equal((await page.locator('#threads').boundingBox()).width,396);
  await click('#threads .close');
  await key('Control+\\');
  await shot('collapsed');
  await click('#features-toggle');
  await wait('#app-menu');
  await click('[data-feature=app]');
  await wait('#stage[data-feature=app]');
  await ready();
  await shot('page');
  await key('d');
  await ready();
  await shot('theme');
  await page.goto(url+'components/'+card);
  await ready();
  const point = await page.evaluate(id => {
    const t = boardManifest.tiles.find(t=>Object.values(t.variants).includes(id));
    const stage = document.querySelector('#stage'), r = stage.getBoundingClientRect();
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    return [r.left+(t.x+60-x)*z,r.top+(t.y+180-y)*z];
  },card);
  await key('i');
  await page.mouse.click(...point);
  await wait('#inspector .ins-src.current');
  await shot('inspect');
  await key('Shift+d');
  await key('c');
  await page.mouse.click(...point);
  await page.fill('#draft','Could we give the title a little more room?');
  await shot('comment-draft');
  await key('Control+Enter');
  await wait('.review-pin:not([data-id=draft])');
  await click('#comments-toggle');
  await wait('.thread');
  await shot('comments');
  await click('.thread');
  await wait('#messages');
  await shot('thread');
  await page.goto(base+'/jetsnack/compare.html?theme='+theme+'&to=jetsnack@0682504e#/all');
  await wait('#stage[aria-busy=false]');
  await wait('#sheet img');
  await shot('compare');
  for (const view of ['overlay','diff']) {
    await click('[data-view='+view+']');
    await wait('#sheet img');
    await shot(view);
  }
  await click('#only');
  await click('#feature-list button:not(:has(.badge)) >> nth=0');
  await wait('.empty-comparison');
  await shot('no-changes');
  await click('.empty-comparison button');
  await wait('#sheet img');
  await key('?');
  await wait('#shortcut-sheet');
  await key('Escape');
  // Isolate a failed load and a static-only recording without changing the
  // real app or publishing intentionally broken boards on the server.
  await page.route('**/features/components.json',async route=>{
    const response = await route.fetch();
    const data = await response.json();
    data.live = [];
    delete data.displayAtlas;
    data.liveNotes = Object.fromEntries(Object.keys(data.previews).map(id=>[id,'Requires Hilt']));
    await route.fulfill({response,json:data});
  });
  await page.goto(url+'components/'+card);
  await ready();
  await click('#overlay');
  await wait('#notice');
  assert.match(await page.innerText('#notice'),/Static preview/);
  await shot('static');
  await page.route('**/features/home.json', route=>route.fulfill({status:503}));
  await click('[data-feature=home]');
  await wait('#notice summary');
  await shot('error');
  await click('#notice summary');
  await shot('details');
  await page.close();
  console.log('PASS',width,theme);
}

async function run(width,theme) {
  const temp = fs.mkdtempSync(join(tmpdir(),'board-polish-'));
  const server = spawn(process.env.SERVER || 'board/server/bin/mirror-server',
    ['-addr','127.0.0.1:0','-out','out','-db',join(temp,'comments.db')]);
  let browser;
  try {
    let base;
    for await (const chunk of server.stderr.iterator({destroyOnReturn:false})) {
      const url = /url=(http:\/\/[^/]+)/.exec(String(chunk));
      if (url) { base = url[1]; break; }
    }
    assert(base,'Could not start the multi-board server');
    server.stderr.resume();
    browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
      args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--enable-unsafe-swiftshader']});
    await check(browser,base,width,theme);
  } finally {
    await browser?.close();
    if (server.kill()) await once(server,'exit');
    fs.rmSync(temp,{recursive:true,force:true});
  }
}
(async () => {
  for (const width of [1280,1440]) for (const theme of ['light','dark']) await run(width,theme);
})().catch(e=>{console.error(e);process.exitCode=1;});
