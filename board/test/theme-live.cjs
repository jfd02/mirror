// BASE points at a board server with Now in Android and the image proxy.
// A retained layer must cover the live renderer handoff, then leave the DOM.
const { chromium } = require('playwright');
const { PNG } = require('pngjs');
const assert = require('node:assert/strict');

async function test(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const id = 'com.google.samples.apps.nowinandroid.feature.foryou.impl.ForYouScreenKt.ForYouScreenPopulatedFeed.2';
  await page.goto(process.env.BASE+'/nowinandroid/?theme=light#/for-you/'+id);
  async function settled(theme) {
    await page.waitForFunction(theme => {
      const d = document.getElementById('stage').dataset;
      return d.theme === theme && +d.ready && d.ready === d.available && !document.querySelector('.retained-view');
    },theme,{timeout:60000});
  }
  await settled('light');
  const [x,y] = await page.evaluate(id => {
    const stage = document.getElementById('stage');
    const [cx,cy,z] = stage.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t=>t.key===id);
    const r = stage.getBoundingClientRect();
    return [Math.round(r.x+(t.x-cx)*z),Math.round(r.y+(t.y-cy)*z)];
  },id);
  const cdp = await page.context().newCDPSession(page);
  const frames = [];
  cdp.on('Page.screencastFrame',f => {
    cdp.send('Page.screencastFrameAck',{sessionId:f.sessionId}).catch(()=>{});
    frames.push(Buffer.from(f.data,'base64'));
  });
  for (const theme of ['dark','light']) {
    frames.length = 0;
    await cdp.send('Page.startScreencast',{format:'png',everyNthFrame:1});
    await page.waitForTimeout(200);
    await page.click('#mode [data-theme='+theme+']');
    await settled(theme);
    await cdp.send('Page.stopScreencast');
    frames.push(await page.screenshot());
    assert(frames.length>1);
    const luminance = frames.map((frame,i) => {
      const {data,width} = PNG.sync.read(frame);
      let blue = 0;
      for (let v=43;v<88;v++) for (let u=193;u<228;u++) {
        const p = 4*((y+v)*width+x+u);
        blue += data[p+2]-data[p];
      }
      assert(blue>30*35*45,theme+' lost hero at sample '+i);
      return data[4*((y+250)*width+x+50)];
    });
    assert(Math.abs(luminance.at(-1)-luminance[0])>90,'theme did not change');
    console.log('PASS',theme,frames.length,'samples, background',luminance[0],luminance.at(-1));
  }
}
(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu']:['--enable-unsafe-swiftshader']});
  try { await test(browser); } finally { await browser.close(); }
})().catch(error=>{ console.error(error); process.exitCode=1; });
