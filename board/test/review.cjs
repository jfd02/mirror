// From the repository root with a built Jetsnack board and mirror-server.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const { mkdtempSync, mkdirSync } = require('node:fs');
const { tmpdir } = require('node:os');
const { join } = require('node:path');
const { once } = require('node:events');

const temp = mkdtempSync(join(tmpdir(),'review-'));
const shots = process.env.SHOTS || temp;
mkdirSync(shots,{recursive:true});
const errors = [];
const frame = 'com.example.jetsnack.ui.components.SnacksKt.SnackCardPreview.1';
let server, base, browser;

async function launch() {
  server = spawn(process.env.SERVER || 'board/server/bin/mirror-server',
    ['-out','out','-addr',base ? new URL(base).host : '127.0.0.1:0','-db',join(temp,'review.db')]);
  for await (const chunk of server.stderr.iterator({destroyOnReturn:false})) {
    const match = /url=(http:\/\/\S+\/jetsnack\/)/.exec(String(chunk));
    if (match) { base = match[1]; return; }
  }
  throw Error('Unable to start Jetsnack');
}

async function stop() {
  if (server?.exitCode === null) {
    const exit = once(server,'exit');
    server.kill();
    await exit;
  }
}

async function viewer(name, identity, scheme, url) {
  const page = await browser.newPage({ viewport:{width:1440,height:900}, colorScheme:scheme,
    permissions:['clipboard-read','clipboard-write'] });
  page.setDefaultTimeout(12000);
  page.on('pageerror',e => { console.error(e); errors.push(e.message); });
  await page.addInitScript(({name, identity}) => {
    localStorage.setItem('dc.name',name);
    localStorage.setItem('dc.identity',identity.repeat(32));
  },{name,identity});
  await page.goto(url);
  await page.locator('#comment-mode').waitFor();
  return page;
}
async function ready(p) {
  await p.waitForFunction(() => +document.querySelector('#stage').dataset.ready > 0,null,{timeout:60000});
}
async function shot(p, name) {
  await ready(p);
  await p.mouse.move(30,30);
  await p.screenshot({path:join(shots,name+'.png')});
}
async function run() {
  await launch();
  browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  const url = base + '?theme=light&mode=design&device=declared#/components/';
  const a = await viewer('Maya Chen','1','light',url+frame);
  const b = await viewer('Noah Kim','2','dark',base+'?theme=dark#/components');
  await a.locator('#count:text-is("2")').waitFor();
  await Promise.all([ready(a),ready(b)]);
  const point = await a.evaluate(id => {
    const stage = document.querySelector('#stage'), box = stage.getBoundingClientRect();
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const tile = boardManifest.tiles.find(t => t.key === id);
    return [box.x+(tile.x+66-x)*z,box.y+(tile.y+180-y)*z];
  },frame);
  const comment = a.waitForRequest('**/AddComment');
  await a.keyboard.press('c');
  await a.mouse.click(...point);
  await a.locator('#draft').fill('@No');
  await a.locator('#suggestions [role=option]').waitFor();
  await a.keyboard.press('ArrowDown');
  await a.keyboard.press('Enter');
  await a.keyboard.insertText('Can we give the **title** a little more space above the caption?');
  await a.keyboard.press('Control+Enter');
  const { previewId,review } = (await comment).postDataJSON().comment;
  assert.equal(previewId,frame);
  assert.match(review.anchor.path,/s-text/);
  assert.equal(review.mentions[0].name,'Noah Kim');
  await a.locator('.review-pin:not([data-id=draft])').waitFor();
  await a.locator('.review-pin:not([data-id=draft])').click();
  await a.locator('#messages mark').waitFor();
  assert.equal(await a.locator('.running:visible').count(),0);
  await a.locator('[data-workspace=dev]').click();
  // Inspect docks its panel and narrows the canvas, which can move the
  // popover to the pin's other side. Measure once that has settled.
  await a.locator('#inspector').waitFor();
  await a.evaluate(() => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r))));
  const popover = a.locator('#popover');
  const before = await popover.boundingBox();
  await a.mouse.move(360,300);
  await a.mouse.wheel(100,0);
  await a.waitForFunction(x => Math.abs(document.querySelector('#popover').getBoundingClientRect().x-x)<2,before.x-100);
  await a.locator('#t-copy').click();
  await a.locator('#notice:text-is("Link copied")').waitFor();
  const dev = new URL(await a.evaluate(() => navigator.clipboard.readText()));
  assert.equal(dev.searchParams.get('mode'),'inspect');
  await a.mouse.wheel(-100,0);
  await a.locator('[data-workspace=design]').click();
  await b.locator('#unread-count:text-is("1")').waitFor();
  await b.locator('#comments-toggle').click();
  await b.locator('.thread-meta b:text-is("Mentioned you")').waitFor();
  await b.locator('.thread').press('Enter');
  await b.locator('#unread-count:empty').waitFor({state:'attached'});
  assert.equal(await b.locator('#t-delete').count(),0);
  await b.locator('#reply').fill('I’ll try an extra \`4 dp\` here.');
  await b.locator('#t-reply').click();
  await a.locator('#messages code').waitFor();
  await a.locator('#messages .comment').last().locator('[data-tool=react]').click();
  await a.locator('[data-emoji="👍"]').click();
  await b.locator('[data-emoji="👍"]').waitFor();
  await b.locator('#reply').fill('Another thought');
  await b.locator('#messages [data-tool=edit]').click();
  await b.locator('#edit').fill('I added \`4 dp\` here. How does that look?');
  await b.locator('#t-reply').click();
  await a.locator('#messages .when:text-matches("edited")').waitFor();
  assert.equal(await b.locator('#reply').inputValue(),'Another thought');
  await b.locator('#reply').fill('');
  await shot(b,'dark-thread');
  await a.locator('#t-copy').click();
  await a.waitForFunction(async () => (await navigator.clipboard.readText()).includes('mode=interact'));
  const link = await a.evaluate(() => navigator.clipboard.readText());
  const parsed = new URL(link);
  assert.equal(parsed.searchParams.get('theme'),'light');
  assert.equal(parsed.searchParams.get('device'),'declared');
  assert.match(parsed.hash,/^#\/components\?thread=\w+&zoom=/);
  console.log('PASS two viewers, element, mention, read, reply, edit, reaction, link');
  const c = await viewer('Ari Reed','3','light',link);
  await c.locator('#messages code').waitFor();
  await ready(c);
  assert.equal(await c.locator('#stage').getAttribute('data-theme'),'light');
  const zoom = p => p.locator('#stage').evaluate(el=>+el.dataset.camera.split(',')[2]);
  assert.equal(await zoom(c),await zoom(a));
  await c.locator('#comments-toggle').click();
  await c.locator('#review-filters button:text-is("Mine")').click();
  assert.equal(await c.locator('.thread').count(),0);
  await c.locator('#review-filters button:text-is("Open")').click();
  await c.locator('.thread').click();
  await c.locator('#reply').fill('@Ma');
  await c.locator('#suggestions [role=option]').waitFor();
  await shot(c,'light-mention');
  await c.keyboard.press('Escape');
  await c.locator('#reply').fill('Draft survives a restart');
  // An idle review tab only replays recordings. Request the live runtime
  // explicitly so restarting the server interrupts only the Watch streams.
  await Promise.all([a,b,c].map(async p => {
    await p.evaluate(() => document.querySelector('#board-surface').contentWindow.boardRenderer?.warm?.());
    await p.waitForFunction(() => !window.boardManifest.replayRuntime ||
      document.querySelector('#board-surface').contentWindow.boardRenderer?.liveReady, null,{timeout:90000});
  }));
  await stop();
  await c.locator('#connection:text-matches("Reconnecting")').waitFor();
  await launch();
  await c.locator('#count:text-is("3")').waitFor();
  assert.equal(await c.locator('#reply').inputValue(),'Draft survives a restart');
  await c.locator('#t-resolve').click();
  await b.locator('.thread').waitFor({state:'detached'});
  await b.locator('#review-filters button:text-is("Resolved")').click();
  await b.locator('.thread').click();
  await b.locator('#t-resolve[title=Reopen]').click();
  await a.locator('#t-resolve[title=Resolve]').waitFor();
  await c.reload();
  await c.locator('#messages code').waitFor();
  await c.locator('#messages [data-emoji="👍"]').waitFor();
  await c.locator('#unread-count:empty').waitFor({state:'attached'});
  await b.locator('#messages [data-tool=delete]').click();
  await c.locator('#messages code').waitFor({state:'detached'});
  await a.locator('#t-delete').click();
  await c.locator('#messages').waitFor({state:'detached'});
  // A keyboard-only draft on the selected frame remains centred on a
  // different live device, and the receiving browser gets the same size.
  await a.goto(base+'?mode=design#/app/com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp');
  await a.locator('#comment-mode').waitFor();
  await ready(a);
  await a.locator('#comment-mode').click();
  await a.keyboard.press('Enter');
  await a.locator('#draft').fill('Check the tablet layout');
  await a.locator('#draft-send').click();
  const pin = a.locator('.review-pin:not([data-id=draft])');
  await pin.waitFor();
  await a.click('#device');
  await a.click('[data-value=tablet]');
  async function centred(page) {
    await page.waitForFunction(() => {
      const stage = document.querySelector('#stage');
      const p = document.querySelector('.review-pin')?.getBoundingClientRect();
      const [x,y,z] = stage.dataset.camera.split(',').map(Number);
      const t = boardManifest.tiles[0], r = stage.getBoundingClientRect();
      return p && stage.dataset.device==='tablet' && t.w===1280 &&
        Math.abs(p.left-r.left-(t.x-x+t.w/2)*z)<1 &&
        Math.abs(p.bottom-r.top-(t.y-y+t.h/2)*z)<1;
    });
  }
  await centred(a);
  await pin.click();
  await a.locator('#t-copy').click();
  await a.locator('#notice:text-is("Link copied")').waitFor();
  const deviceLink = await a.evaluate(() => navigator.clipboard.readText());
  assert.equal(new URL(deviceLink).searchParams.get('device'),'tablet');
  await c.goto(deviceLink);
  await c.locator('#messages p:text-is("Check the tablet layout")').waitFor();
  await centred(c);
  assert.deepEqual(await c.evaluate(()=>[boardManifest.tiles[0].w,boardManifest.tiles[0].h]),[1280,800]);
  console.log('PASS keyboard, live device, copied tablet link and pin position');
  await b.close();
  await c.locator('#count:text-is("2")').waitFor();
  await c.reload();
  await c.locator('#reply').fill('@No');
  await c.locator('#suggestions [role=option]:has-text("Noah Kim")').waitFor();
  assert.equal(await c.locator('#suggestions small').textContent(),'');
  assert.deepEqual(errors,[]);
  console.log('PASS three viewers, jump, filters, restart, resolve/reopen, reload, delete', shots);
}
run().catch(e=>{console.error(e);process.exitCode=1;}).finally(async()=>{
  await browser?.close();
  await stop();
});
