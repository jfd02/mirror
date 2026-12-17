// Open Home Assistant's largest page at 1440px. The app should preload
// without composing a frame until the user clicks it.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {largestPage} = require('./pages.cjs');

async function check(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  await page.addInitScript(() => {
    if (self !== top) return;
    window.longTasks = [];
    new PerformanceObserver(list => {
      for (const t of list.getEntries()) longTasks.push(t.duration);
    }).observe({type:'longtask',buffered:true});
  });
  const base = process.env.BASE+'/home-assistant/';
  const {slug, count} = await largestPage(page.request, base);
  const url = base+'?theme=light#/'+slug;
  console.log('home-assistant',slug,count,'previews');
  for (const phase of ['cold','warm']) {
    await page.goto(url,{waitUntil:'domcontentloaded'});
    await page.waitForFunction(slug => {
      const d = document.getElementById('stage').dataset;
      return d.feature===slug && +d.ready && d.ready===d.available && d.references===d.referenceReady;
    },slug);
    await page.waitForTimeout(750);
    const stats = await page.evaluate(() => {
      const view = document.getElementById('board-surface').contentWindow;
      const scripts = view.document.querySelectorAll('link[rel=preload][as=script]');
      return {longTasks,preloads:scripts.length,started:!!view.boardFrames};
    });
    console.log(phase,stats);
    assert(stats.preloads && !stats.started,'expected a preloaded app awaiting interaction');
    assert(stats.longTasks.every(ms=>ms<=50),'opening task exceeded 50 ms');
  }
  const point = await page.evaluate(() => {
    const stage = document.getElementById('stage');
    const [cx,cy,z] = stage.dataset.camera.split(',').map(Number);
    const r = stage.getBoundingClientRect();
    const live = new Set(boardManifest.live);
    for (const t of boardManifest.tiles) {
      const x = (t.x+t.w/2-cx)*z, y = (t.y+t.h/2-cy)*z;
      if (x>0 && y>0 && x<r.width && y<r.height && live.has(t.key) && !boardManifest.recordingErrors?.[t.key]) {
        return [r.x+x,r.y+y];
      }
    }
  });
  assert(point,'Expected a runnable frame in the opening viewport');
  await page.mouse.click(...point);
  await page.locator('.running[data-ready=true]:visible canvas').waitFor();
  await page.close();
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:
      ['--disable-gpu','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try { await check(browser); } finally { await browser.close(); }
})().catch(error=>{ console.error(error); process.exitCode=1; });
