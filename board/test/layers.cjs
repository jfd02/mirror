const checkWording = require('./wording.cjs');
// Run with BASE set to the URL of a Go server hosting Jetsnack.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

async function test(browser) {
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
  const errors = [], trees = [];
  page.on('pageerror', e => { console.error(e); errors.push(e.message); });
  page.on('request', r => { if (r.url().includes('/trees/')) trees.push(r.url()); });
  await page.addInitScript(() => {
    if (window !== top) return;
    const proto = CanvasRenderingContext2D.prototype;
    const stroke = proto.strokeRect, fill = proto.fillText;
    window.titles = [];
    proto.fillText = function(text, ...args) {
      if (this.canvas.id === 'overlay' && this.fillStyle === '#ffffff') titles.push([text, this.font]);
      return fill.call(this, text, ...args);
    };
    proto.strokeRect = function(...rect) {
      if (this.canvas.id === 'overlay' && this.strokeStyle === '#0d99ff') {
        if (this.lineWidth === 1) window.outline = rect;
        else window.selection = rect;
      }
      return stroke.apply(this, rect);
    };
  });
  await page.goto(process.env.BASE + '/jetsnack/?mode=dev#/components');
  await page.waitForFunction(() => +document.querySelector('#stage')?.dataset.ready > 0);
  assert.equal(trees.length, 0);
  await checkWording(page);
  await page.waitForFunction(() => {
    const {ready, available} = document.querySelector('#stage').dataset;
    return +ready === 17 && +available === 17;
  });
  // Inspect composited frame interiors. A ready counter can still accompany an
  // opaque overlay or a blank WebGL surface. Divider previews are solid lines.
  const png = await page.locator('#stage').screenshot();
  const checked = await page.evaluate(async bytes => {
    const img = new Image();
    img.src = 'data:image/png;base64,' + bytes;
    await img.decode();
    const ctx = document.createElement('canvas').getContext('2d');
    ctx.canvas.width = img.width;
    ctx.canvas.height = img.height;
    ctx.drawImage(img, 0, 0);
    const { sections, tiles } = boardManifest;
    const w = Math.max(...sections.map(s => s.x+s.w));
    const h = Math.max(...sections.map(s => s.y+s.h));
    const z = Math.min((img.width-120)/w, (img.height-120)/h);
    return tiles.filter(t => t.method !== 'DividerPreview').map(t => {
      const x = (img.width-w*z)/2 + t.x*z, y = (img.height-h*z)/2 + t.y*z;
      const pixels = ctx.getImageData(Math.ceil(x),Math.ceil(y),Math.floor(t.w*z)-1,Math.floor(t.h*z)-1);
      return [t.method, new Set(new Uint32Array(pixels.data.buffer)).size];
    });
  }, png.toString('base64'));
  assert.equal(checked.length, 16);
  assert.deepEqual(checked.filter(([,colors]) => colors < 2), []);
  assert(await page.evaluate(() => titles.length && titles.every(([,font]) => parseFloat(font.match(/[.\d]+px/)[0]) >= 12)));
  const capturePair = async () => {
    const box = await page.locator('#stage').boundingBox();
    const area = await page.evaluate(() => {
      const { sections, tiles } = boardManifest;
      const t = tiles.find(t => t.method === 'FilterDisabledPreview' && t.variants.dark);
      const w = Math.max(...sections.map(s => s.x+s.w)), h = Math.max(...sections.map(s => s.y+s.h));
      const {clientWidth:width, clientHeight:height} = document.querySelector('#stage');
      const z = Math.min((width-120)/w,(height-120)/h);
      return {x:(width-w*z)/2+t.x*z,y:(height-h*z)/2+t.y*z,width:t.w*z,height:t.h*z};
    });
    return page.screenshot({clip:{...area,x:box.x+area.x,y:box.y+area.y}});
  };
  const light = await capturePair();
  for (const mode of ['dark','light']) {
    await page.keyboard.press('d');
    await page.waitForFunction(m => {
      const state = document.querySelector('#stage').dataset;
      return state.theme === m && state.ready === '17' && state.missing === '0';
    }, mode, {timeout:60000});
    assert.equal(await page.evaluate(() => localStorage.getItem('dc.mode')), mode);
    assert.equal((await capturePair()).equals(light), mode === 'light');
  }
  const first = page.locator('.frame').first();
  await first.hover();
  await page.waitForFunction(() => window.outline);
  const offset = await page.locator('#overlay').boundingBox();
  const [x,y,w,h] = await page.evaluate(() => outline);
  const center = [offset.x+x+w/2,offset.y+y+h/2];
  assert(w > 0 && h > 0);
  await page.mouse.move(...center);
  await first.and(page.locator('.hover')).waitFor();
  await page.mouse.click(...center);
  await page.locator('.layer[aria-selected=true]').waitFor();
  await page.locator('.component[aria-selected=true], .image[aria-selected=true], .text[aria-selected=true]').waitFor();
  assert.equal(trees.length, 1);
  await page.locator('.component').first().click();
  await page.waitForFunction(() => window.selection?.[2] > 0);
  assert(await page.locator('#ins-body .chain li').count());
  await page.keyboard.press('ArrowUp');
  await page.keyboard.press('Enter');
  await page.locator('.frame[aria-selected=true]').waitFor();
  await page.keyboard.press('ArrowLeft');
  assert.equal(await first.getAttribute('aria-expanded'), 'false');
  await page.keyboard.press('ArrowRight');
  assert.equal(await first.getAttribute('aria-expanded'), 'true');
  await page.keyboard.press('Escape');
  await page.locator('.section-layer[aria-selected=true]').waitFor();
  await page.keyboard.press('Escape');
  assert.equal(await page.locator('.layer[aria-selected=true]').count(), 0);
  await page.keyboard.press('Shift+1');
  await page.mouse.dblclick(...center);
  await page.waitForFunction(() => parseInt(document.querySelector('#stage').dataset.zoom) > 100);
  await page.getByRole('button', { name: 'Copy link' }).waitFor();
  await checkWording(page);
  const link = await page.evaluate(() => '#/components/' + encodeURIComponent(window.boardManifest.tiles[0].key));
  await page.goto(process.env.BASE + '/jetsnack/' + link);
  await page.reload();
  await page.locator('.frame[aria-selected=true]').waitFor();
  assert.equal(await page.locator('#ins-title').innerText(), await page.evaluate(() => boardManifest.tiles[0].method));
  await page.locator('#app-menu').click();
  await page.locator('#boards a[href="/jetsnack/"]').waitFor();
  await page.keyboard.press('Escape');
  await page.keyboard.press('Control+Backslash');
  assert.equal((await page.locator('#overlay').boundingBox()).x, 0);
  await page.keyboard.press('Control+Backslash');
  assert.equal((await page.locator('#overlay').boundingBox()).x, 280);
  const split = await page.locator('#split').boundingBox();
  const lastPage = await page.locator('#feature-list button').last().boundingBox();
  assert(split.y >= lastPage.y + lastPage.height && split.y - lastPage.y - lastPage.height <= 10);
  await page.mouse.move(140, split.y);
  await page.mouse.down();
  await page.mouse.move(140, split.y + 80);
  await page.mouse.up();
  assert.equal((await page.locator('#split').boundingBox()).y, split.y + 80);
  for (const width of [200, 420, 280]) {
    const edge = await page.locator('#panel-edge').boundingBox();
    await page.mouse.move(edge.x + edge.width / 2, 400);
    await page.mouse.down();
    await page.mouse.move(width, 400);
    await page.mouse.up();
    await page.waitForFunction(w => document.querySelector('#overlay').getBoundingClientRect().x === w, width);
    await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve()))));
    const clipped = await page.evaluate(() => [...document.querySelectorAll('.frame')].some(row => {
      const name = row.querySelector('.node-name'), pills = [...row.querySelectorAll('.pills span')];
      return (pills.length && name.scrollWidth > name.clientWidth) || pills.some(pill =>
        pill.scrollWidth > pill.clientWidth || pill.getBoundingClientRect().right > row.getBoundingClientRect().right - 8);
    }));
    assert.equal(clipped, false, 'clipped name or pill at width ' + width);
  }
  await page.keyboard.press('1');
  await page.waitForFunction(() => document.querySelector('#stage').dataset.zoom === '100%');
  await page.locator('[data-feature=home]').click();
  await page.waitForFunction(() => boardManifest.feature === 'home');
  assert.deepEqual(errors, []);
  console.log('PASS: lazy trees, two-way hover and selection, keyboard, frame links, board menu, panel and title sizes');
}
(async () => {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader','--enable-unsafe-swiftshader'] });
  try { await test(browser); } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
