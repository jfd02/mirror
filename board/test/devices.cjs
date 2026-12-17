// Run against production boards on the Go server. The cold measurement
// starts after declared pictures have loaded, at 50 Mbps and 40 ms RTT.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { PNG } = require('pngjs');
const pages = [
  ['jetsnack','components','SnackCardPreview'],
  ['jetsnack','app','JetsnackApp'],
  ['nowinandroid','for-you','ForYouScreenPopulatedFeed'],
  ['element-x','home','HomeViewPreview'],
];
const ready = page => page.waitForFunction(() => {
  const s = stage.dataset;
  return s.device && s.ready !== undefined && s.ready === s.available &&
    s.references === s.referenceReady && !document.querySelector('.switch-cover,[aria-busy=true]');
},null,{timeout:90000});

async function geometry(page,id) {
  return page.evaluate(id => {
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const m = window.boardManifest, tiles = m.tiles, rect = stage.getBoundingClientRect();
    const overlaps = (a,b) => a.x < b.x+b.w && b.x < a.x+a.w && a.y < b.y+b.h && b.y < a.y+a.h;
    for (const group of [tiles,m.sections]) group.forEach((a,i) => {
      if (group.slice(i+1).some(b => overlaps(a,b))) throw Error('Overlapping rectangles at '+i);
    });
    for (const t of tiles) {
      const s = m.sections.find(s => (s.file||s.title)===(t.file||t.class));
      if (t.x<s.x || t.y<s.y+s.header || t.x+t.w>s.x+s.w || t.y+t.h>s.y+s.h)
        throw Error('Frame outside sheet '+t.key);
      const p = m.pictures[t.key];
      if (p && (p.w>t.w || p.h>t.h)) throw Error('Picture overflow '+t.key);
    }
    const t = tiles.find(t => Object.values(t.variants).includes(id));
    return { layout:[...m.sections,...tiles].map(t=>[t.x,t.y,t.w,t.h]),
      pin:[rect.left+(t.x-x)*z,rect.top+(t.y-y)*z,z], size:[t.w,t.h] };
  },id);
}

async function pixels(page, frame) {
  const [x,y,z] = frame.pin;
  const clip = {x:Math.ceil(x+1),y:Math.ceil(y+1),
    width:Math.floor(Math.min(frame.size[0]*z,1440-x)-3),
    height:Math.floor(Math.min(frame.size[1]*z,900-y)-3)};
  const image = PNG.sync.read(await page.screenshot({clip}));
  const colors = new Set(new Uint32Array(image.data.buffer,image.data.byteOffset,image.width*image.height));
  assert(colors.size>3,'blank preview at '+JSON.stringify(clip));
}

// At fit, the three populated cards leave white gutters between columns.
// Count broad bands of card content inside the selected frame, ignoring
// its selection outline and the neighboring preview.
function feedColumns(bytes,frame) {
  const {data,width} = PNG.sync.read(bytes);
  const [x,y,z] = frame.pin;
  let runs = 0, run = 0;
  for (let i = Math.ceil(x+3); i < x + frame.size[0]*z-3; i++) {
    let ink = 0;
    for (let j = Math.ceil(y+30*z); j < y+180*z; j++)
      if (data[(j*width+i)*4] < 253) ink++;
    if (ink > 2) {
      if (++run === 60) runs++;
    } else run = 0;
  }
  return runs;
}

async function check(browser,app,slug,method) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [], requests = [];
  page.on('pageerror',e => errors.push(e.message));
  page.on('request',r => { if (/\/devices\//.test(r.url())) requests.push(r.url()); });
  // Readbacks perturb timings. For pixel runs hold up cold command streams
  // so that the outgoing layout is sampled while the new one is loading.
  if (process.env.PIXELS) await page.route(/\.(skp|png)$/,async route=>{
    if (requests.length) await new Promise(resolve=>setTimeout(resolve,180));
    await route.continue();
  });
  const origin = process.env.BASE+'/'+app+'/';
  const mode = process.env.MODE ? '&mode='+process.env.MODE : '';
  const m = await (await page.request.get(origin+'features/'+slug+'.json')).json();
  const ids = Object.keys(m.previews).filter(id => m.previews[id].method === method && !m.previews[id].night);
  const id = ids.find(id => m.pictures[id] && m.previews[id].size?.[0]===411) || ids.find(id => m.pictures[id]) || ids[0];
  await page.goto(origin+'?device=declared&theme=light'+mode+'#/'+slug+'/'+encodeURIComponent(id));
  await ready(page);
  assert.deepEqual(requests,[]);
  if (process.env.MODE) assert.equal(new URL(page.url()).searchParams.get('mode'),process.env.MODE);
  if (app==='element-x') {
    await page.click('#locale');
    assert(m.locales.includes('fr') && m.locales.includes('ar'));
    assert.equal(await page.locator('#setting-menu button').count(),m.locales.length+3);
    await page.keyboard.press('Escape');
  }
  if (process.env.PROFILE) await page.evaluate(()=>{ window.profileFrom = performance.now(); });
  assert.equal(await page.locator('#frame-menu,[data-size]').count(),0);
  const initial = await geometry(page,id);
  const cdp = await page.context().newCDPSession(page);
  await cdp.send('Network.enable');
  await cdp.send('Network.emulateNetworkConditions',{offline:false,latency:40,
    downloadThroughput:6250000,uploadThroughput:6250000});
  const times = [];
  for (const device of ['tablet','phone','tablet','small','foldable','declared']) {
    const before = await geometry(page,id);
    await page.locator('#device').focus();
    await page.keyboard.press('Enter');
    await page.keyboard.press('Home');
    for (let i=0;i<['declared','small','phone','foldable','tablet'].indexOf(device);i++)
      await page.keyboard.press('ArrowDown');
    assert.equal(await page.evaluate(()=>document.activeElement.dataset.value),device);
    const start = await page.evaluate(()=>performance.now());
    await page.keyboard.press('Enter');
    if (process.env.PIXELS) {
      await page.waitForFunction(d=>document.querySelector('.switch-cover') || stage.dataset.device===d,device);
      await pixels(page,before);
    }
    await page.waitForFunction(d=>stage.dataset.device===d,device,{timeout:90000});
    await ready(page);
    const ms = Math.round(await page.evaluate(()=>performance.now())-start);
    const after = await geometry(page,id);
    assert(after.pin.every((x,i) => Math.abs(x-initial.pin[i])<.01),'anchor drift');
    assert.equal(new URL(page.url()).searchParams.get('device'),device);
    assert(page.url().includes(encodeURIComponent(id)),'lost frame link');
    if (device==='declared') assert.deepEqual(after.layout,initial.layout);
    if (process.env.PIXELS) await pixels(page,after);
    if (process.env.SHOTS && ['phone','tablet'].includes(device)) {
      await page.keyboard.press('Shift+Digit2');
      await ready(page);
      await page.waitForTimeout(500);
      const bytes = await page.screenshot({path:'status/C4-shots/'+app+'-'+slug+'-'+device+'.png'});
      if (app==='nowinandroid') {
        const columns = feedColumns(bytes,await geometry(page,id));
        assert.equal(columns,device==='tablet'?3:1,'adaptive For You columns on '+device);
        console.log(device,columns,'feed columns');
      }
      await page.goto(origin+'?device=declared&theme=light'+mode+'#/'+slug+'/'+encodeURIComponent(id));
      await ready(page);
      if (device==='phone') break;
    }
    times.push([device,ms,...after.size]);
  }
  console.log(app,slug,JSON.stringify(times));
  if (process.env.PROFILE) {
    const slow = await page.evaluate(()=>performance.getEntriesByType('long-animation-frame')
      .filter(frame=>frame.startTime >= window.profileFrom).flatMap(frame=>frame.scripts)
      .filter(script=>script.duration>50 && /\/(settings|switch|board)\.js$/.test(script.sourceURL))
      .map(s=>({file:s.sourceURL.split('/').pop(),offset:s.sourceCharPosition,
        name:s.sourceFunctionName || s.invoker,ms:s.duration,layout:s.forcedStyleAndLayoutDuration})));
    console.log('Settings or board scripts over 50 ms',slow);
  }
  // Q1 found that fitting a resized App still used the declared phone.
  // Force a clipped viewport before each shortcut so a no-op cannot pass.
  if (slug === 'app' && !process.env.SHOTS) {
    await page.click('#device');
    await page.click('[data-value=tablet]');
    await page.waitForFunction(()=>stage.dataset.device==='tablet');
    await ready(page);
    for (const shortcut of ['Shift+Digit1','Shift+Digit2']) {
      await page.keyboard.press('1');
      await page.waitForFunction(()=>Math.abs(Number(stage.dataset.camera.split(',')[2])-1)<1e-6);
      await page.keyboard.press(shortcut);
      await page.waitForFunction(()=>Number(stage.dataset.camera.split(',')[2])<.99);
      const {pin:[x,y,z],size:[w,h]} = await geometry(page,id);
      assert.deepEqual([w,h],[1280,800]);
      const rect = await page.locator('#stage').boundingBox();
      assert(x>=rect.x && x+w*z<=rect.x+rect.width && y>=rect.y && y+h*z<=rect.y+rect.height,
        shortcut+' clipped Tablet');
      await page.mouse.move(x+w*z-1,y+h*z/2);
      assert.doesNotMatch(await page.evaluate(point=>getComputedStyle(
        document.elementFromPoint(...point)).cursor,[x+w*z-1,y+h*z/2]),/resize/);
    }
  }
  assert.deepEqual(errors,[]);
  await page.close();
}
(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--enable-unsafe-swiftshader']});
  try {
    for (const row of pages) if (!process.argv[2] || process.argv.slice(2).includes(row[0])) await check(browser,...row);
  } finally { await browser.close(); }
})().catch(e => {console.error(e);process.exitCode=1;});
