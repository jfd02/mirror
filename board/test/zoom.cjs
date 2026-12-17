// BASE points at the multi-board server. Run on the Mac GPU at 60 Hz.
// Drive the wheel once per animation frame so Playwright's own input
// pacing cannot mask skipped frames. Q2's matrix covers native wheel input.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { largestPage } = require('./pages.cjs');

async function measure(browser, app) {
  const page = await browser.newPage({viewport:{width:1920,height:1080},colorScheme:'dark'});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  try {
    const base = process.env.BASE+'/'+app+'/';
    const {slug, count} = await largestPage(page.request, base);
    await page.goto(base+'?theme=dark#/'+slug,{waitUntil:'domcontentloaded'});
    await page.waitForFunction(()=>{
      const d = document.querySelector('#stage')?.dataset;
      return d?.camera && +d.ready + +d.references > 0 && d.ready===d.available && d.references===d.referenceReady;
    });
    // Large boards initially frame just the first few sections. Fit the
    // whole sheet so zooming out cannot uncover a previously clipped tile.
    await page.keyboard.press('Shift+Digit1');
    await page.waitForTimeout(1400);
    const result = await page.evaluate(async () => {
      const stage = document.querySelector('#stage');
      const overlay = document.querySelector('#overlay');
      const surface = document.querySelector('#board-surface');
      const view = surface.contentWindow.boardRenderer;
      const updates = [];
      const update = view.update;
      view.update = function(...args) {
        updates.push(args[2]);
        return update.apply(this,args);
      };
      const scale = () => Number(stage.dataset.camera.split(',')[2]);
      const start = scale();
      const next = () => new Promise(requestAnimationFrame);
      const r = overlay.getBoundingClientRect();
      const frameTimes = [await next()];
      let transformed = 0;
      // Zoom out past the fit bounds, then reverse direction without
      // returning to the original scale. The extra area is empty margin.
      for (let i=0;i<24;i++) {
        overlay.dispatchEvent(new WheelEvent('wheel',{metaKey:true,deltaY:i<13?16:-16,
          clientX:r.x+r.width/2,clientY:r.y+r.height/2,cancelable:true}));
        frameTimes.push(await next());
        if (surface.style.transform) transformed++;
      }
      const during = updates.length;
      await new Promise(resolve=>setTimeout(resolve,400));
      return {start, end:scale(), during, updates, transformed, settled:!surface.style.transform,
        mean:(frameTimes.at(-1)-frameTimes[0])/24,
        max:Math.max(...frameTimes.slice(1).map((time,i)=>time-frameTimes[i]))};
    });
    console.log(app,slug,count,'previews',JSON.stringify(result));
    assert.deepEqual(errors,[]);
    assert.equal(result.during,0,'Replayed a covered view during zoom');
    assert.equal(result.transformed,24);
    assert(result.settled && result.end < result.start);
    assert.deepEqual(result.updates,[result.end],'Expected one sharp replay at the final scale');
    // At 60 Hz Chromium reports individual intervals of 16.6–16.8 ms.
    assert(result.max < 17 && result.mean < 16.75,'Missed a refresh during zoom');
  } finally { await page.close(); }
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']});
  try {
    for (const app of ['jetchat','bitwarden','nowinandroid','element-x']) await measure(browser,app);
  } finally { await browser.close(); }
})().catch(error=>{console.error(error);process.exitCode=1;});
