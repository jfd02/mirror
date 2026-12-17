// BASE points at a multi-app board server with recorded trees and source indexes.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const base = process.env.BASE || 'http://127.0.0.1:8737';
const screens = [
  {
    app:'jetsnack', feature:'app', id:'com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp',
    labels:['Cupcake','Donut'], source:'Snacks.kt#L388', lists:['LazyColumn','LazyRow'],
  },
  {
    app:'nowinandroid', feature:'for-you',
    id:'com.google.samples.apps.nowinandroid.feature.foryou.impl.ForYouScreenKt.ForYouScreenTopicSelection.1',
    labels:['Testing','Headlines'],
    source:'ForYouScreen.kt#L399', lists:['LazyVerticalStaggeredGrid','LazyHorizontalGrid'],
  },
  {
    app:'home-assistant', feature:'settings', scheme:'dark',
    id:'io.homeassistant.companion.android.settings.gestures.views.GesturesListViewKt.PreviewGesturesListView',
    labels:['Using one finger from the edge','Using two fingers'],
    source:'SettingsRow.kt#L98', lists:['LazyColumn'],
  },
];

async function check(browser,{app,feature,id,labels,source,lists,scheme='light'}) {
  const page = await browser.newPage({viewport:{width:1920,height:1080},colorScheme:scheme});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  const url = base+'/'+app+'/trees/'+id+'.json';
  const tree = await (await page.request.get(url)).json();
  // Exercise the fallback even when the server has been refreshed with draw order.
  for (const c of tree.composables) delete c.order;
  await page.route('**/trees/'+id+'.json*',route=>route.fulfill({json:tree}));
  await page.goto(base+'/'+app+'/?theme=light&mode=inspect#/'+feature+'/'+id);
  await page.waitForFunction(()=>{
    const d = document.querySelector('#stage').dataset;
    return d.camera && d.ready && d.ready===d.available && d.references===d.referenceReady &&
      document.querySelector('#ins-body p');
  },null,{timeout:90000});
  await page.keyboard.press('Shift+Digit2');
  const bounds = labels.map(text=>tree.semantics.find(s=>s.text===text).bounds);
  const points = await page.evaluate(async ({bounds,id})=>{
    await new Promise(requestAnimationFrame);
    const stage = document.querySelector('#stage');
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t=>t.key===id);
    const r = stage.getBoundingClientRect();
    return bounds.map(([a,b,w,h])=>[r.left+(t.x+a+w/2-x)*z,r.top+(t.y+b+h/2-y)*z]);
  },{bounds,id});
  await page.mouse.move(...points[0]);
  await page.mouse.click(...points[0]);
  await page.locator('#ins-body pre').first().waitFor();
  assert.equal(await page.locator('#ins-title').innerText(),'Text');
  const active = page.locator('#layers .text[aria-selected=true]');
  assert((await active.innerText()).includes(labels[0]));
  const href = await page.locator('#inspector .ins-src.current .location').getAttribute('href');
  assert(href.endsWith('/'+source),href);
  const chain = await page.locator('.ins-calls .ins-call').allTextContents();
  assert.deepEqual(chain.filter(name=>name.startsWith('Lazy')),lists);
  if (app==='jetsnack') {
    assert.equal(await page.locator('.ins-token').innerText(),'MaterialTheme.typography.titleLarge');
  }
  await page.screenshot({path:'status/C1-shots/'+app+'-lazy.png'});
  // Alternate targets so the sample includes updating both panels and layout.
  const samples = await page.evaluate(async points=>{
    const overlay = document.querySelector('#overlay');
    const timings = [];
    for (let i=0; i<16; i++) {
      await new Promise(requestAnimationFrame);
      const [clientX,clientY] = points[i%2];
      const start = performance.now();
      for (const type of ['pointermove','pointerdown','pointerup']) {
        overlay.dispatchEvent(new PointerEvent(type,{clientX,clientY,bubbles:true,pointerId:1}));
      }
      document.querySelector('#ins-body').getBoundingClientRect();
      timings.push(performance.now()-start);
    }
    return timings.sort((a,b)=>a-b);
  },points);
  assert((await active.innerText()).includes(labels[1]));
  console.log(app,source,'selection with layout (ms)',{median:samples[8],max:samples.at(-1)});
  assert(samples[8]<16 && samples.at(-1)<50);
  assert.deepEqual(errors,[]);
  await page.close();
}

(async ()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    for (const screen of screens) await check(browser,screen);
  } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1;});
