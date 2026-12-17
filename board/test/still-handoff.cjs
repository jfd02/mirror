// Sample the same For You text as Q2 before pressing Testing, after the
// ripple settles and after reset. Read physical pixels at each density.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {PNG} = require('pngjs');
const id = 'com.google.samples.apps.nowinandroid.feature.foryou.impl.ForYouScreenKt.ForYouScreenPopulatedFeed.2';

function energy({data,width,height}) {
  const luma = i => .2126*data[i] + .7152*data[i+1] + .0722*data[i+2];
  let total = 0;
  for (let y=1;y<height;y++) for (let x=1;x<width;x++) {
    const i = 4*(y*width+x);
    total += (luma(i)-luma(i-4))**2 + (luma(i)-luma(i-4*width))**2;
  }
  return total/(width*height);
}

async function measure(browser,width,theme,dpr,{zoomIn,early}={}) {
  const page = await browser.newPage({viewport:{width,height:width===1440?900:1080},
    deviceScaleFactor:dpr,colorScheme:theme});
  let release;
  try {
    if (early) {
      // Exercise the vector recording with a tap queued before app startup.
      const pressed = new Promise(resolve => { release = resolve; });
      await page.route('**/live-*.js', async route => { await pressed; await route.continue(); });
    }
    await page.goto(process.env.BASE+'/nowinandroid/?theme='+theme+'&mode=design#/for-you/'+id,
      {waitUntil:'domcontentloaded'});
    await page.waitForFunction(early => {
      const d = document.getElementById('stage').dataset;
      return +d.ready && d.ready===d.available && (early || document.querySelector('.running[data-ready=true] canvas'));
    },!!early);
    if (zoomIn) await page.keyboard.press('=');
    if (!early) await page.waitForTimeout(500);
    const {x,y,z,w,h} = await page.evaluate(id => {
      const stage = document.getElementById('stage');
      const [cx,cy,z] = stage.dataset.camera.split(',').map(Number);
      const t = boardManifest.tiles.find(t=>t.key===id);
      const r = stage.getBoundingClientRect();
      return {x:r.left+(t.x-cx)*z,y:r.top+(t.y-cy)*z,z,w:t.w,h:t.h};
    },id);
    const sample = async () => energy(PNG.sync.read(await page.screenshot({
      clip:{x:x+34*z,y:y+328*z,width:320*z,height:355*z},scale:'device'
    })));
    const before = await sample();
    await page.mouse.click(x+67*z,y+724*z);
    release?.();
    const canvas = page.locator('.running:visible canvas');
    await canvas.waitFor();
    await page.waitForTimeout(1800);
    assert.deepEqual(await canvas.evaluate(el => [el.width,el.height]),
      [Math.round(w*z*dpr),Math.round(h*z*dpr)]);
    const live = await sample();
    await page.click('.restore:visible');
    await page.waitForTimeout(500);
    const reset = await sample();
    console.log({width,theme,dpr,z,early,energy:[before,live,reset].map(Math.round)});
    const strongest = Math.max(before,live,reset);
    assert(strongest > 0 && Math.min(before,live,reset) >= .99*strongest, 'text sharpness changed');
  } finally { release?.(); await page.close(); }
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:
      ['--disable-gpu','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    for (const width of [1440,1920]) for (const theme of ['light','dark'])
      for (const dpr of [1,2]) await measure(browser,width,theme,dpr);
    await measure(browser,1440,'light',2,{zoomIn:true});
    await measure(browser,1920,'light',1,{early:true});
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
