const checkWording = require('./wording.cjs');
// Run with BASE set to a multi-board Go server URL.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { largestPage } = require('./pages.cjs');

const shots = 'status/N1-shots/';
const early = [
  ['jetsnack', 'components', 'SnackCardPreview'],
  ['nowinandroid', 'design-system', 'NiaButtonPreview'],
];
const large = [
  ['element-x', 'home'],
  ['element-x', 'design-system-components'],
  ['element-x', 'largest'],
  ['thunderbird', 'mail-message-list-component'],
];

async function settled(page) {
  await page.waitForFunction(() => {
    const stage = document.querySelector('#stage').dataset;
    return stage.ready && stage.ready === stage.available && stage.references === stage.referenceReady;
  }, null, { timeout: 120000 });
  await page.waitForTimeout(350);
  console.log(await page.evaluate(() => ({ ...document.querySelector('#stage').dataset, z: document.querySelector('#stage').dataset.zoom })));
}

async function capture(browser, [app, slug, method]) {
  const wide = slug === 'largest';
  const viewport = wide ? { width: 2880, height: 1800 } : { width: 1440, height: 900 };
  const page = await browser.newPage({ viewport });
  if (wide) slug = (await largestPage(page.request, `${process.env.BASE}/${app}/`)).slug;
  const errors = [];
  page.on('pageerror', error => { errors.push(error.message); console.log(error.message); });
  page.on('console', msg => { if (msg.type() === 'error') console.log(msg.text().slice(0,180)); });
  await page.addInitScript(() => {
    if (window !== top) return;
    window.frameLabels = [];
    const proto = CanvasRenderingContext2D.prototype;
    const draw = proto.fillText;
    proto.fillText = function(text, ...rest) {
      if (this.canvas.id === 'overlay' && this.textBaseline === 'middle' && this.font.startsWith('11px ') &&
          // Error messages inside frames can be clipped at fit zoom. Only check frame names.
          !['#ffb9bf', '#993f45'].includes(this.fillStyle) && !text.endsWith(' only')) window.frameLabels.push(text);
      return draw.call(this, text, ...rest);
    };
    localStorage.setItem('dc.name', 'Alex');
    localStorage.setItem('dc.tileView', 'jvm');
  });
  console.log(app, slug);
  const packs = new Set();
  page.on('request', request => {
    const path = new URL(request.url()).pathname;
    if (path.endsWith('.skp')) packs.add(path.split('/').pop());
  });
  await page.goto(process.env.BASE + '/' + app + '/?mode=inspect#/' + slug, { waitUntil: 'domcontentloaded' });
  await page.waitForFunction(s => document.querySelector('#stage').dataset.feature === s, slug);
  await page.keyboard.press('Shift+Digit1');
  await settled(page);
  assert(+await page.locator('#stage').getAttribute('data-title-size') >= 12);
  const coverage = await page.evaluate(() => {
    const {sections} = window.boardManifest;
    const w = Math.max(...sections.map(s => s.x+s.w));
    const h = Math.max(...sections.map(s => s.y+s.h));
    const stage = document.querySelector('#stage');
    const view = stage.getBoundingClientRect();
    const bar = document.getElementById('view-bar').getBoundingClientRect();
    const tools = document.getElementById('tools').getBoundingClientRect();
    const above = bar.height ? Math.max(0, Math.min(view.height / 4, bar.bottom - view.top)) : 0;
    const below = tools.height ? Math.max(0, Math.min(view.height / 4, view.bottom - tools.top)) : 0;
    const height = stage.clientHeight - above - below;
    const z = Math.min((stage.clientWidth-120)/w, (height-120)/h, 2);
    const percent = parseInt(document.querySelector('#stage').dataset.zoom, 10);
    const pages = document.querySelector('#pages').offsetHeight;
    return { count:sections.length, pages, percent, fit:Math.round(z*100),
      fill:[w*z/stage.clientWidth,h*z/height].sort((a,b) => a-b) };
  });
  console.log('fit coverage', coverage);
  assert.equal(coverage.percent, coverage.fit, 'camera should be at fit');
  assert(coverage.pages <= viewport.height * .4);
  if (coverage.count >= 3) assert(coverage.fill[0] >= .5 && coverage.fill[1] >= .8);
  const layout = () => page.evaluate(() => boardManifest.tiles.map(t => [t.x,t.y,t.w,t.h]));
  const initialLayout = await layout();
  if (method) {
    assert.deepEqual(await page.evaluate(() => {
      const seen = new Set(), failures = [];
      for (const t of boardManifest.tiles) {
        const p = boardManifest.previews[t.key];
        const key = [p.class,p.method,p.fontScale,p.device,p.locale,p.widthDp,p.heightDp,p.previewIndex,p.group].join('|');
        if (seen.has(key)) failures.push(key);
        seen.add(key);
        for (const id of Object.values(t.variants)) {
          const [w,h] = boardManifest.previews[id].size;
          if (t.w < w || t.h < h) failures.push(id);
        }
      }
      return failures;
    }), []);
    const first = await page.evaluate(() => [...new Set(Object.entries(boardManifest.pictures)
      .filter(([id]) => !boardManifest.previews[id].night).map(([,p]) => p.pack))]);
    assert.deepEqual([...packs], first, 'load only the initial theme pack');
  }
  const take = async (zoom) => {
    for (const colorScheme of method ? ['light','dark'] : ['dark']) {
      if (method && await page.locator('#stage').getAttribute('data-theme') !== colorScheme) {
        await page.locator('#mode [data-theme=' + colorScheme + ']').click();
        await page.mouse.move(2, 2);
        await settled(page);
        assert.deepEqual(await layout(), initialLayout);
        assert.equal(new URL(page.url()).searchParams.get('theme'), colorScheme);
        if (!await page.evaluate(() => !!boardManifest.onDemandPictures)) assert.equal(packs.size, 2);
        else await page.evaluate(() => {
          const alternate = boardManifest.tiles.filter(t => t.dynamic);
          if (!alternate.length || alternate.some(t => boardManifest.pictures[t.key])) {
            throw Error('The synthesized theme must compose without a declared recording');
          }
        });
      }
      await page.emulateMedia({ colorScheme });
      await page.waitForTimeout(150);
      await checkWording(page);
      assert.deepEqual(await page.evaluate(() => {
        const failures = [];
        const names = new Set();
        for (const row of document.querySelectorAll('.layer')) {
          if (row.classList.contains('section-layer')) names.clear();
          if (!row.classList.contains('frame')) continue;
          const signature = row.innerText;
          if (names.has(signature)) failures.push('Duplicate row ' + signature);
          names.add(signature);
        }
        for (const row of document.querySelectorAll('.layer.frame')) {
          const name = row.querySelector('.node-name');
          const tags = [...row.querySelectorAll('.pills span')];
          if (tags.some(t => /^(light|dark)$/i.test(t.textContent))) failures.push(row.title);
          if (tags.length > 2 || (tags.length && name.scrollWidth > name.clientWidth)) failures.push(row.title);
          for (const tag of tags) {
            if (tag.scrollWidth > tag.clientWidth || tag.getBoundingClientRect().right > row.getBoundingClientRect().right-8)
              failures.push(tag.textContent);
          }
        }
        const methods = new Set(Object.values(boardManifest.previews).map(p => p.method));
        for (const label of new Set(window.frameLabels)) {
          if (label.replace(/…$/, '').length < 10 && ![...methods].some(method => label.startsWith(method))) failures.push(label);
        }
        return failures;
      }), []);
      await page.screenshot({ path: shots + [app,slug,zoom,colorScheme].join('-') + '.png' });
    }
  };
  if (app === 'nowinandroid') {
    const dynamic = page.locator('.frame[title^="GradientBackgroundDynamic"]');
    assert.equal(await dynamic.count(), 1);
    assert.deepEqual(await dynamic.locator('.pills span').allTextContents(), []);
  }
  await take('fit');
  if (app === 'thunderbird') {
    const only = await page.evaluate(() => boardManifest.tiles.find(t => t.only && t.variants.light));
    assert(only);
    await page.evaluate(() => document.body.style.setProperty('--panel', '420px'));
    await page.locator('.frame .pills span:text-is("light only")').first().waitFor();
  }
  if (slug === 'home') {
    await page.locator('.frame').first().click();
    await page.locator('.frame .disclose').first().click();
    const comp = page.locator('.component').first();
    await comp.click();
    await page.mouse.move(260, 68);
    await page.locator('.component[aria-selected=true]').waitFor();
    await settled(page);
    await take('layer');
  }
  if (method) {
    // Place a section with its first row in view at actual size.
    await page.evaluate(name => {
      const m = window.boardManifest;
      const t = m.tiles.find(t => t.method === name) || m.tiles[0];
      const section = m.sections.find(s => s.file === t.file);
      const minX = Math.min(...m.sections.map(s => s.x));
      const minY = Math.min(...m.sections.map(s => s.y));
      const maxX = Math.max(...m.sections.map(s => s.x+s.w));
      const maxY = Math.max(...m.sections.map(s => s.y+s.h));
      const stage = document.querySelector('#overlay');
      document.body.dispatchEvent(new KeyboardEvent('keydown', { key:'1', bubbles:true }));
      stage.dispatchEvent(new WheelEvent('wheel', {
        deltaX:section.x+Math.min(section.w/2,stage.clientWidth/2-50)-(minX+maxX)/2,
        deltaY:section.y+Math.min(360,stage.clientHeight/2-50)-(minY+maxY)/2,
      }));
    }, method);
    await page.waitForFunction(() => document.querySelector('#stage').dataset.zoom === '100%');
    await settled(page);
    await take('100');
  }
  assert.deepEqual(errors, []);
  await page.close();
}

async function main() {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  try {
    for (const item of process.argv[2] === 'early' ? early : large.filter(([app, slug]) => !process.argv[2] || process.argv[2] === app || process.argv[2] === slug)) await capture(browser, item);
  } finally { await browser.close(); }
}
main().catch(e => { console.error(e); process.exitCode = 1; });
