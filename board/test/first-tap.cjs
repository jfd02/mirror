// BASE points at the multi-board server. Use fresh profiles, Q2's network
// conditions and the same Cupcake tap. Time feedback separately from Compose.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');

async function measure(browser, slow, immediate) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  try {
    if (process.env.PROFILE_TAP) await page.addInitScript(require("./tap-profile.cjs").install);
    if (slow) {
      const cdp = await page.context().newCDPSession(page);
      await cdp.send('Network.enable');
      await cdp.send('Network.emulateNetworkConditions',{offline:false,latency:40,
        downloadThroughput:50e6/8,uploadThroughput:50e6/8});
    }
    // Measure the first paint opportunity with feedback under the pointer.
    // Avoid screenshot readbacks or CDP screencasts during that interval.
    await page.addInitScript(() => {
      if (self !== top) return;
      window.timing = {};
      window.addEventListener('pointerdown',event=>{
        const start = performance.now();
        const visible = el => {
          if (!el?.offsetWidth || el.hidden) return false;
          const r = el.getBoundingClientRect();
          return r.left <= event.clientX && r.right >= event.clientX &&
            r.top <= event.clientY && r.bottom >= event.clientY;
        };
        const t = window.timing;
        t.tap = Math.round(start);
        t.prefetched = !!document.querySelector('#board-surface').contentWindow.boardFrames;
        requestAnimationFrame(function tick() {
          const mark = Math.round(performance.now()-start);
          const press = document.querySelector('.frame-press');
          if (visible(press) && getComputedStyle(press,'::before').content!=='none') t.press ??= mark;
          const surface = document.querySelector('.running[data-ready=true]:not([hidden]) canvas');
          if (visible(surface) && +getComputedStyle(surface.closest('.running')).opacity>0) t.live ??= mark;
          if (t.live == null && !document.querySelector('#board-surface')?.offsetWidth) t.blank = true;
          if (t.live == null || t.press == null && mark < 400) requestAnimationFrame(tick);
          else t.done = true;
        });
      },{once:true,capture:true});
    });
    const path = immediate ? 'app/com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp' : 'app';
    await page.goto(process.env.BASE+'/jetsnack/?theme=light#/'+path,{waitUntil:'domcontentloaded'});
    await page.waitForFunction(()=>{
      const d = document.getElementById('stage')?.dataset;
      return +d?.ready && d.ready===d.available && d.references===d.referenceReady;
    });
    const {x,y,titleY,ready}=await page.evaluate(()=>{
      const stage=document.getElementById('stage'), r=stage.getBoundingClientRect();
      const [cx,cy,z]=stage.dataset.camera.split(',').map(Number);
      const tile=boardManifest.tiles.find(t=>t.method==='JetsnackApp');
      return {x:r.left+(tile.x+100-cx)*z,y:r.top+(tile.y+280-cy)*z,
        titleY:r.top+(tile.y+400-cy)*z,ready:Math.round(performance.now())};
    });
    if (!immediate) await page.waitForTimeout(Math.max(0,3000-ready));
    await page.mouse.click(x,y);
    await page.waitForFunction(()=>timing.done,null,{timeout:30000});
    const t=await page.evaluate(()=>timing);
    console.log(JSON.stringify({network:slow?'50 Mbps':'local',immediate,ready,...t}));
    if (process.env.PROFILE_TAP) console.log(JSON.stringify(await page.evaluate(require("./tap-profile.cjs").read)));
    assert(!t.blank);
    assert(t.press<=100,'No press within 100 ms');
    if (!immediate) assert(t.prefetched,'Compose did not start in the three-second window');
    if (t.prefetched) assert(t.live<=300,'Prefetched frame took over 300 ms');
    await page.waitForFunction(()=>!document.querySelector('.frame-press'));
    await page.waitForTimeout(1000);
    await page.keyboard.press('Shift+d');
    await page.waitForFunction(()=>document.querySelector('[data-workspace=dev]')?.getAttribute('aria-pressed')==='true');
    // Inspect reports only the selected element. The detail title is below the tapped image.
    await page.mouse.click(x,titleY);
    await page.waitForFunction(()=>/Cupcake/i.test(document.getElementById('ins-body')?.textContent));
    assert.deepEqual(errors,[]);
  } finally { await page.close(); }
}

(async()=>{
  const browser=await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--enable-unsafe-swiftshader']});
  try {
    for (const slow of [false,true]) for (const immediate of [false,true]) await measure(browser,slow,immediate);
  } finally { await browser.close(); }
})().catch(error=>{console.error(error);process.exitCode=1;});
