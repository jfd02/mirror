// BASE points to a multi-board server. Time the first real change to the
// warmed Compose surface, including pointer dispatch.
const {PNG} = require('pngjs');
const {chromium} = require('playwright');
const assert = require('node:assert/strict');
const root = 'status/N1-shots/';
const shots = (page,name) => page.screenshot({path:root+name+'.png'});

async function ready(page) {
  await page.waitForFunction(() => {
    const d = document.querySelector('#stage').dataset;
    return d.ready && d.ready === d.available && d.references === d.referenceReady;
  },null,{timeout:90000});
}

async function at(page, method, dx, dy) {
  return page.evaluate(({method,dx,dy}) => {
    const stage = document.querySelector('#stage');
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t => t.method === method);
    const origin = stage.getBoundingClientRect();
    return [origin.x+(t.x+(dx ?? t.w/2)-x)*z,origin.y+(t.y+(dy ?? t.h/2)-y)*z];
  }, {method,dx,dy});
}

async function toggle(browser, app) {
  const jets = app === 'jetsnack';
  const method = jets ? 'FilterDisabledPreview' : 'SwitchPreview';
  const path = jets ? '/jetsnack/#/components' :
    '/element-x/#/design-system-theme/io.element.android.libraries.designsystem.theme.components.SwitchKt.SwitchPreview';
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  page.on('pageerror', e => console.error(e.message));
  page.on('console', m => { if (m.type() === 'warning') console.log(m.text().slice(0,160)); });
  await page.goto(process.env.BASE+path);
  await ready(page);
  assert.equal(await page.locator('#workspace button[aria-pressed=true]').getAttribute('aria-label'),'Interact');
  assert.equal(await page.locator('#interact,#zoom,#live,#open-live').count(),0);
  assert(!/\bOpen\b/.test(await page.locator('body').innerText()));
  if (jets) await shots(page,'jetsnack-design');
  if (jets) {
    const id = await page.evaluate(method=>boardManifest.tiles.find(t=>t.method===method).key,method);
    await page.evaluate(id => { location.hash = '#/components/'+id; },id);
    await page.keyboard.press('Shift+Digit2');
    await page.waitForFunction(() => document.querySelector('#stage').dataset.zoom === '200%');
    await ready(page);
  }
  const point = await at(page,method,...(jets ? [] : [36,34]));
  await page.mouse.move(...point);
  const running = page.locator('.running[data-id*="'+method+'"]').first();
  await page.waitForFunction(() => !!document.querySelector('#board-surface').contentWindow.boardFrames,null,{timeout:90000});
  await page.waitForFunction(() => !!document.querySelector('.running[data-ready=true]'));
  const id = await running.getAttribute('data-id');
  await page.waitForTimeout(350);
  assert(!await running.isVisible());
  const stage = page.locator('#stage');
  if (jets) await shots(page,'jetsnack-before-tap');
  // Compare exactly the touched frame. Other previews on the page may
  // animate independently or enter the viewport when panning.
  const [x,y] = await at(page,method,0,0);
  const [cx,cy] = await at(page,method);
  const clip = {x,y,width:(cx-x)*2,height:(cy-y)*2};
  const capture = label => page.screenshot({clip, path:'out/logs/'+app+'-'+label+'.png'});
  const before = await capture('initial');
  await running.evaluate(el => {
    const canvas = el.querySelector('canvas');
    const ctx = document.createElement('canvas').getContext('2d',{willReadFrequently:true});
    ctx.canvas.width = canvas.width;
    ctx.canvas.height = canvas.height;
    const pixels = image => {
      ctx.drawImage(image,0,0);
      return new Uint32Array(ctx.getImageData(0,0,canvas.width,canvas.height).data.buffer);
    };
    const original = pixels(canvas);
    if (new Set(original).size < 2) throw Error('Empty prewarmed scene');
    // Reading the original GPU bitmap again can block the first Compose
    // frame on a full compositor readback. Only sample new submissions.
    const renderer = canvas.getContext('bitmaprenderer');
    let submitted = false;
    const transfer = renderer?.transferFromImageBitmap;
    if (renderer) renderer.transferFromImageBitmap = function(image) {
      transfer.call(this,image);
      submitted = true;
    };
    // Timestamp each new bitmap at the same paint opportunity as before,
    // but defer readback until after the timing window. A synchronous read
    // can stall subsequent Compose frames for an entire GPU queue flush.
    const frames = [];
    window.tap = new Promise(resolve => document.addEventListener('pointerdown', () => {
      const start = performance.now();
      function sample() {
        const ms = performance.now()-start;
        if (!renderer || submitted) {
          submitted = false;
          frames.push({ms,visible:!el.hidden,image:createImageBitmap(canvas)});
        }
        if (ms >= 300) resolve();
        else requestAnimationFrame(sample);
      }
      requestAnimationFrame(sample);
    }, {once:true,capture:true})).then(async () => {
      if (renderer) renderer.transferFromImageBitmap = transfer;
      let changed;
      for (const {ms,visible,image} of frames) {
        const bitmap = await image;
        const current = pixels(bitmap);
        bitmap.close();
        if (current.every(value => value === current[0])) changed = 'blank';
        if (visible && current.some((v,i) => v !== original[i])) changed ??= Math.round(ms);
      }
      return changed ?? 'unchanged';
    });
  });
  await page.mouse.click(...point);
  const ms = await page.evaluate(() => window.tap);
  console.log(app,id,'first tap',ms);
  assert.equal(typeof ms,'number');
  await page.waitForTimeout(450);
  await page.mouse.move(8,8);
  if (jets) await shots(page,'jetsnack-after-tap');
  const toggled = await running.screenshot();
  assert(!before.equals(await capture('toggled')));
  assert.equal(await page.locator('.running:visible').count(),1);
  const camera = await stage.getAttribute('data-camera');
  await page.mouse.move(...point);
  await page.mouse.wheel(0,90);
  await page.waitForFunction(c => document.querySelector('#stage').dataset.camera !== c,camera);
  await page.mouse.wheel(0,-90);
  await page.waitForFunction(c => document.querySelector('#stage').dataset.camera === c,camera);
  await page.locator('.restore:visible').click();
  assert.equal(await page.locator('.running:visible').count(),0);
  await ready(page);
  await page.waitForTimeout(300);
  assert(before.equals(await capture('reset')),'reset must restore the recorded pixels');
  if (jets) {
    // No hover. Submit both edges of a gesture before the scene is ready.
    await page.evaluate(([x,y]) => {
      for (const type of ['pointerdown','pointerup']) document.querySelector('#overlay').dispatchEvent(
        new PointerEvent(type,{clientX:x,clientY:y,pointerId:1,bubbles:true}));
    },point);
    await running.waitFor();
    await page.waitForTimeout(500);
    assert(toggled.equals(await running.screenshot()),'queued tap must produce the same state');
    // The surrounding shadow changes with the simulated window. Compare
    // the selected fill inside the chip and the entire image on return.
    const chip = bytes => {
      const {data,width,height} = PNG.sync.read(bytes);
      return data.readUInt32BE((Math.floor(height/2)*width+Math.floor(width/5))*4);
    };
    assert.notEqual(chip(toggled),chip(before));
    for (const device of ['tablet','declared']) {
      await page.click('#device');
      await page.click('[data-value='+device+']');
      await page.waitForFunction(d=>document.querySelector('#stage').dataset.device===d,device);
      await ready(page);
      const resized = await running.screenshot();
      assert.equal(chip(resized),chip(toggled),'touched filter state changed on '+device);
      if (device==='declared') assert(toggled.equals(resized),'filter pixels after returning');
    }
    await page.locator('.restore:visible').click();
    await page.mouse.click(...point,{button:'right'});
    assert.equal(await page.locator('#frame-menu,[data-size]').count(),0);
    await page.keyboard.press('Shift+D');
    await page.mouse.click(...point);
    await page.locator('#inspector .chain .current .ins-call').waitFor();
    assert.equal(await page.locator('.running:visible').count(),0);
    assert.equal(new URL(page.url()).searchParams.get('mode'),'inspect');
    await shots(page,'jetsnack-dev');
    await page.reload();
    await page.locator('[data-workspace=dev][aria-pressed=true]').waitFor();
  }
  await page.close();
  assert(ms < 150,'first effect in '+ms+'ms');
}

async function navigate(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  await page.goto(process.env.BASE+'/jetsnack/#/app/com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp');
  await ready(page);
  const point = (x,y) => at(page,'JetsnackApp',x,y);
  const cdp = await page.context().newCDPSession(page);
  const [x,y] = await point(200,400);
  const scale = () => page.locator('#stage').evaluate(el => +el.dataset.camera.split(',')[2]);
  const original = await scale();
  for (const d of [30,45,60,75,90,0]) {
    await cdp.send('Input.dispatchTouchEvent',{type:d === 30 ? 'touchStart' : d ? 'touchMove' : 'touchEnd',
      touchPoints:d ? [{x:x-d,y,id:0},{x:x+d,y,id:1}] : []});
  }
  await cdp.detach();
  await page.waitForFunction(z => +document.querySelector('#stage').dataset.camera.split(',')[2] > z*2,original);
  assert.equal(await page.locator('.running:visible').count(),0);
  await page.keyboard.press('Shift+Digit2');
  await page.waitForFunction(z => +document.querySelector('#stage').dataset.camera.split(',')[2] === z,original);
  await ready(page);
  const frame = page.locator('.running').first();
  await page.mouse.move(...await point(100,280));
  await page.waitForFunction(() => !!document.querySelector('.running[data-ready=true]'),null,{timeout:60000});
  await page.waitForTimeout(900);
  await page.mouse.click(...await point(100,280));
  await frame.waitFor();
  await page.waitForTimeout(1100);
  const detail = await frame.screenshot({path:'out/logs/snack-detail.png'});
  await page.click('[data-workspace=dev]');
  assert(await frame.isVisible());
  await page.mouse.click(...await point(100,280));
  const inspector = await page.innerText('#ins-body');
  assert.equal(await page.getAttribute('#ins-body','data-source'),'live');
  assert.doesNotMatch(inspector,/ADD TO CART/i);
  assert.match(inspector,/Paused live screen/);
  assert(!(await page.locator('#ins-body .ins-call').allTextContents()).includes('Layout'));
  assert(!page.url().includes('?sem='),'do not share session-local nodes');
  await page.click('[data-workspace=design]');
  await frame.waitFor();
  await page.mouse.click(...await point(205,679));
  await page.waitForTimeout(550);
  assert(!detail.equals(await frame.screenshot({path:'out/logs/snack-more.png'})),'See more');
  await page.mouse.click(...await point(34,38));
  await page.waitForTimeout(1100);
  const feed = await frame.screenshot({path:'out/logs/snack-feed.png'});
  assert(!detail.equals(feed),'Back did not return to the feed');
  const camera = await page.locator('#stage').getAttribute('data-camera');
  await page.mouse.move(...await point(150,620));
  await page.mouse.down();
  await page.mouse.move(...await point(150,160),{steps:18});
  await page.mouse.up();
  await page.waitForTimeout(500);
  assert(!feed.equals(await frame.screenshot({path:'out/logs/snack-scroll.png'})));
  assert.equal(await page.locator('#stage').getAttribute('data-camera'),camera);
  await page.mouse.move(...await point(410,450));
  await page.mouse.down();
  await page.mouse.move(...await point(320,450),{steps:5});
  await page.mouse.up();
  assert.equal(await frame.getAttribute('data-width'),'411');
  assert(!/resize/.test(await page.locator('#overlay').evaluate(e=>getComputedStyle(e).cursor)));
  await page.keyboard.down('Space');
  await page.mouse.move(...await point(150,450));
  await page.mouse.down();
  await page.mouse.move(...await point(150,420),{steps:3});
  await page.mouse.up();
  await page.keyboard.up('Space');
  await page.waitForFunction(c => document.querySelector('#stage').dataset.camera !== c,camera);
  const zoom = await page.locator('#stage').getAttribute('data-zoom');
  await page.keyboard.down('Control');
  await page.mouse.wheel(0,-20);
  await page.keyboard.up('Control');
  await page.waitForFunction(z => document.querySelector('#stage').dataset.zoom !== z,zoom);
  console.log('PASS navigation, See more, Back, touch scroll, fixed edges, Space drag, Ctrl wheel');
  await page.close();
}

async function editing(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  await page.goto(process.env.BASE+'/jetsnack/#/home/com.example.jetsnack.ui.home.search.SearchKt.SearchBarPreview.1');
  await ready(page);
  const point = await at(page,'SearchBarPreview');
  await page.mouse.move(...point);
  await page.waitForFunction(() => !!document.querySelector('.running[data-ready=true]'),null,{timeout:60000});
  await page.mouse.click(...point);
  const frame = page.locator('.running:visible').first();
  await frame.waitFor();
  await page.waitForTimeout(300);
  const before = await frame.screenshot();
  assert(await page.evaluate(() => document.activeElement === document.querySelector('#board-surface')));
  await page.keyboard.type('iced tea',{delay:60});
  await page.waitForTimeout(200);
  assert.equal(await page.locator('#stage').getAttribute('data-theme'),'light');
  assert(!before.equals(await frame.screenshot({path:'out/logs/snack-edit.png'})));
  console.log('PASS text input');
  await page.goto(process.env.BASE+'/jetsnack/#/components');
  await page.waitForFunction(() => window.boardManifest?.tiles.some(t => t.method === 'ButtonPreview'));
  await ready(page);
  const [x,y] = await at(page,'SnackCardPreview');
  const neighbor = () => page.screenshot({clip:{x:x-24,y:y-24,width:48,height:48}});
  const untouched = await neighbor();
  for (const name of ['ButtonPreview','CardPreview','FilterDisabledPreview','RectangleButtonPreview']) {
    await page.mouse.click(...await at(page,name));
    await page.locator('.running[data-id*=".'+name+'"]:visible').first().waitFor();
  }
  assert(untouched.equals(await neighbor()), 'touching another frame affected its neighbor');
  assert.equal(await page.locator('.running:visible').count(),3);
  assert.equal(await page.locator('.running[data-id*=".ButtonPreview"]').count(),0);
  console.log('PASS three-frame pool, least recently touched eviction');
  await page.close();
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    const app = process.argv[2] || 'jetsnack';
    if (app === 'edit') return await editing(browser);
    if (app !== 'nav') await toggle(browser,app);
    if (app !== 'element-x') await navigate(browser);
    if (app === 'jetsnack') await editing(browser);
  } finally {await browser.close();}
})().catch(e=>{ console.error(e); process.exitCode = 1; });
