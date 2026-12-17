// BASE points to a multi-board server with Element X. Its page layout and
// count of runnable declarations can vary with the renderer build.
const {chromium} = require('playwright');
const assert = require('node:assert/strict');
const {catalog, largestPage, pageManifest} = require('./pages.cjs');

async function test(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900},colorScheme:'dark'});
  await page.addInitScript(() => {
    const proto = CanvasRenderingContext2D.prototype, draw = proto.fillText;
    window.captions = [];
    proto.fillText = function(text,x,...rest) {
      if (this.canvas.id === 'overlay' && this.font.startsWith('600 12px') &&
          (this.fillStyle === '#d5d9e0' || this.fillStyle === '#3b414a')) {
        captions.push({text,x,right:x+this.measureText(text).width,width:this.canvas.clientWidth});
      }
      return draw.call(this,text,x,...rest);
    };
  });
  const base = process.env.BASE + '/element-x/';
  async function visit(feature,id='') {
    await page.goto(base+'?theme=light&mode=design#/'+feature+(id?'/'+encodeURIComponent(id):''));
    await page.waitForFunction(feature => {
      const d = document.getElementById('stage').dataset;
      return d.feature===feature && d.camera && d.ready===d.available && d.references===d.referenceReady;
    },feature,{timeout:60000});
  }
  const largest = await largestPage(page.request, base);
  await visit(largest.slug);
  await page.keyboard.press('Shift+Digit1');
  // The page fits at a larger scale than the old whole-app view. Zoom out
  // until its section names are drawn as the same compact captions.
  await page.evaluate(() => {
    captions.length = 0;
    for (let step = 0; step < 5; step++) {
      document.body.dispatchEvent(new KeyboardEvent('keydown', {key:'-', bubbles:true}));
    }
  });
  await page.waitForFunction(()=>captions.length);
  const labels = await page.evaluate(()=>captions);
  for (const {text,x,right,width} of labels) {
    assert(x>=6 && right<=width-6,JSON.stringify({text,x,right,width}));
  }
  console.log('PASS',largest.slug,largest.count,'previews;',labels.length,'captions fit with padding');

  const preferred = 'LoginWithClassicViewPreview';
  const pages = (await catalog(page.request, base)).sort((a,b) =>
    Number(b.search.some(([id]) => id.includes(preferred))) - Number(a.search.some(([id]) => id.includes(preferred))));
  let fallback;
  for (const {slug} of pages) {
    const m = await pageManifest(page.request, base, slug);
    const live = new Set(m.live);
    const candidates = m.tiles.map(t => t.variants.light).filter(id =>
      id && !live.has(id) && m.previews[id].hash && m.liveNotes[id]?.includes(' ← '));
    const id = candidates.find(id => id.includes(preferred)) || candidates[0];
    if (id) {
      fallback = {id,slug,reason:m.liveNotes[id].split(' ← ').at(-1)};
      break;
    }
  }
  assert(fallback?.slug,'Expected a static frame with a compiler diagnostic');
  await visit(fallback.slug,fallback.id);
  const point=await page.evaluate(id=>{
    const stage=document.getElementById('stage');
    const [cx,cy,z]=stage.dataset.camera.split(',').map(Number);
    const t=boardManifest.tiles.find(t=>t.key===id);
    const r=stage.getBoundingClientRect();
    return [r.x+(t.x+t.w/2-cx)*z,r.y+(t.y+t.h/2-cy)*z];
  },fallback.id);
  await page.mouse.click(...point);
  const notice=page.locator('#notice');
  await notice.waitFor();
  const text=await notice.innerText();
  assert(text.includes('Static preview') && text.includes(fallback.reason),text);
  assert.equal(await page.locator('.running:visible').count(),0);
  console.log('PASS',text);
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu']:['--enable-unsafe-swiftshader']});
  try { await test(browser); } finally { await browser.close(); }
})().catch(error=>{ console.error(error); process.exitCode=1; });
