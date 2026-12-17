// Run with BASE pointing at a fresh multi-board server.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

async function measure(browser, app, slug, inspect) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [], packs = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('request', request => {
    if (/\.skp$|\/atlas-\d+\.png$/.test(request.url())) packs.push(request.url());
  });
  // Synchronous pixel readbacks stall the compositor. Exercise them in a
  // separate cold session, holding up the next pack to expose gaps.
  let switching = false;
  if (inspect) await page.route(/\.(skp|png)$/, async route => {
    if (switching) await new Promise(resolve => setTimeout(resolve, 125));
    await route.continue();
  });
  await page.goto(process.env.BASE + '/' + app + '/?theme=light#/' + slug);
  await page.waitForFunction(() => !!window.boardManifest);
  await page.keyboard.press('Shift+1');
  await page.evaluate(async () => {
    const { sections } = window.boardManifest;
    const stage = document.querySelector('#stage');
    const overlay = document.querySelector('#overlay');
    const w = Math.max(...sections.map(s => s.x+s.w)), h = Math.max(...sections.map(s => s.y+s.h));
    const z = Math.min((overlay.width-120)/w, (overlay.height-120)/h);
    const ctx = document.createElement('canvas').getContext('2d', { willReadFrequently:true });
    ctx.canvas.width = overlay.width;
    ctx.canvas.height = overlay.height;
    const original = await fetch('features/' + boardManifest.feature + '.json').then(r => r.json());
    window.onDemand = !!original.onDemandPictures;
    window.complete = mode => {
      const d = stage.dataset;
      return d.theme === mode && d.available === d.ready && d.references === d.referenceReady &&
        !document.querySelector('.switch-cover,.retained-view') &&
        +d.ready + +d.references + +d.missing === framesAtFit.length;
    };
    // Read the composited preview interior on every animation frame. A
    // divider is intentionally a solid line. Failed previews have no image.
    window.sample = async screenshot => {
      ctx.clearRect(0,0,overlay.width,overlay.height);
      if (screenshot) {
        const image = new Image();
        image.src = 'data:image/png;base64,' + screenshot;
        await image.decode();
        ctx.drawImage(image,0,0,overlay.width,overlay.height);
      } else {
        const renderer = document.querySelector('.switch-view,.retained-view') || document.querySelector('#board-surface');
        for (const source of renderer.contentDocument.querySelectorAll('canvas')) {
          if (source.width && source.height) ctx.drawImage(source,0,0);
        }
        ctx.drawImage(overlay,0,0);
      }
      const pixels = new Uint32Array(ctx.getImageData(0,0,overlay.width,overlay.height).data.buffer);
      const blank = [];
      for (const t of window.framesAtFit) {
        if (t.method === 'DividerPreview' || !boardManifest.previews[t.key]?.hash) continue;
        const x = Math.ceil((overlay.width-w*z)/2+t.x*z);
        const y = Math.ceil((overlay.height-h*z)/2+t.y*z);
        const base = y*overlay.width+x;
        let colors = false;
        for (let j=0; j<Math.floor(t.h*z)-1 && !colors; j++) {
          for (let i=0; i<Math.floor(t.w*z)-1; i++) {
            if (pixels[base+j*overlay.width+i] !== pixels[base]) { colors = true; break; }
          }
        }
        // The empty RoomList search state is deliberately a uniform
        // surface in both source renders. Check its exact RGBA instead.
        if (!colors && t.method === 'RoomListSearchContentPreview' && boardManifest.previews[t.key].previewIndex === 0) {
          if ([0xffffffff, 0xff171310].includes(pixels[base])) continue;
        }
        if (!colors) blank.push(t.key);
      }
      return blank;
    };
    window.framesAtFit = boardManifest.tiles.length === original.tiles.length ? boardManifest.tiles : original.tiles;
    for (const t of framesAtFit) t.key ??= t.variants.light || t.variants.dark;
  });
  await page.waitForFunction(() => window.complete('light'), null, {timeout:60000});
  const geometry = () => page.evaluate(() => framesAtFit.map(({x,y,w,h}) => [x,y,w,h]));
  const layout = await geometry();
  assert.equal(layout.length, app === 'jetsnack' ? 17 : 116);
  if (inspect) assert.deepEqual(await page.evaluate(() => sample()), []);
  switching = true;
  if (inspect && app === 'jetsnack') {
    const assets = await page.evaluate(async () => {
      const m = boardManifest;
      const ids = Object.keys(m.previews).filter(id => m.previews[id].method === 'SnackCardPreview');
      const records = [...ids.map(id => m.displayPictures[id]), ...ids.map(id => m.alternatePictures[id]).filter(Boolean)];
      const files = new Set(records.flatMap(p => p.parts.map(part => part[2])));
      const images = new Set();
      for (const name of files) {
        const asset = await fetch('pictures/' + m.pictureBuild + '/' + name);
        const data = new Uint8Array(await asset.arrayBuffer(), 0, 6);
        if (new TextDecoder().decode(data) === 'pearPX' || data[0] === 137) images.add(name);
      }
      return records.map(p => p.parts.map(part => part[2]).find(name => images.has(name)));
    });
    if (await page.evaluate(() => window.onDemand)) assert(assets.length >= 2);
    else assert.equal(assets.length, 4);
    assert(assets.every(name => name && name === assets[0]), 'SnackCard must share its image at both scales and themes');
  }
  const initial = packs.length;
  const onDemand = await page.evaluate(() => window.onDemand);
  let cached, previousDark;
  for (const mode of ['dark','light','dark','light']) {
    let finished = false;
    const presenting = page.evaluate(({mode, inspect}) => new Promise(resolve => {
      let samples = 0;
      const deadline = window.onDemand ? 15000 : 5000;
      const blank = new Set();
      const start = performance.now();
      document.body.dispatchEvent(new KeyboardEvent('keydown', { key:'d', bubbles:true }));
      async function observe() {
        samples++;
        if (inspect) for (const id of await sample()) blank.add(id);
        const ms = Math.round(performance.now() - start);
        if (complete(mode) || ms > deadline) resolve({ms,blank:[...blank],samples,ready:complete(mode)});
        else requestAnimationFrame(observe);
      }
      requestAnimationFrame(observe);
    }), {mode, inspect:inspect && !onDemand}).finally(() => { finished = true; });
    const compositedBlank = new Set();
    if (inspect && onDemand) do {
      const screenshot = await page.locator('#stage').screenshot();
      const blank = await page.evaluate(frame => sample(frame), screenshot.toString('base64'));
      blank.forEach(id => compositedBlank.add(id));
    } while (!finished);
    const {ms, blank, samples, ready} = await presenting;
    console.log({app,mode,inspect,ms,samples,requests:packs.length});
    assert.deepEqual(blank, []);
    assert.deepEqual([...compositedBlank], []);
    if (!inspect && !onDemand) assert(ms < 300, app + ' theme switch took ' + ms + 'ms');
    assert(ready, 'timed out waiting for presentation');
    if (!onDemand) {
      assert(packs.length > initial, 'other theme should first load on demand');
      cached ??= packs.length;
      assert.equal(packs.length, cached, 'retain both themes after first switch');
    } else if (mode === 'dark') {
      assert(await page.evaluate(() => boardManifest.tiles.some(t => t.dynamic)));
      const renderer = await page.evaluate(() => {
        const view = document.querySelector('#board-surface').contentWindow;
        return view.boardRenderer.usingLive && (view.themeProbe ||= Math.random());
      });
      assert(renderer, 'the alternate theme uses the live renderer');
      if (previousDark) assert.equal(renderer, previousDark, 'the alternate theme retains its drawn frames');
      previousDark = renderer;
    }
    assert.deepEqual(await geometry(), layout);
  }
  assert.deepEqual(errors, []);
  await page.close();
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    const pages = [['jetsnack','components']];
    if (!process.argv[2]) pages.push(['element-x','home']);
    const errors = [];
    for (const inspect of [false,true]) for (const [app,slug] of pages) {
      try {
        await measure(browser, app, slug, inspect);
      } catch (error) {
        console.error(app, {inspect}, error);
        errors.push(error);
        await Promise.all(browser.contexts().map(context => context.close()));
      }
    }
    assert.equal(errors.length, 0);
  } finally { await browser.close(); }
})().catch(error => {console.error(error); process.exitCode = 1;});
