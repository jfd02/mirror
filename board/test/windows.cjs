// Run against the Home Assistant board. Exercise the actual clipped DOM
// and Android-style dialog controls, including their position on screen.
const {chromium} = require('playwright');
const {PNG} = require('pngjs');
const assert = require('node:assert/strict');
const prefix = 'io.homeassistant.companion.android.';

async function visit(page, feature, id) {
  await page.goto(process.env.BASE+'/home-assistant/?mode=design&theme=light#/'+feature+'/'+prefix+id);
  await page.waitForFunction(feature => {
    const d = document.getElementById('stage').dataset;
    return d.feature===feature && +d.ready && d.ready===d.available;
  },feature,{timeout:60000});
  return page.evaluate(id => {
    const stage = document.getElementById('stage');
    const [cx,cy,z] = stage.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t=>t.key===id);
    const r = stage.getBoundingClientRect();
    return {x:r.x+(t.x-cx)*z,y:r.y+(t.y-cy)*z,z,h:t.h*z};
  },prefix+id);
}

async function test(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  let origin = await visit(page,'common','common.compose.composable.HADropdownMenuKt.HADropdownMenuCollapsedPreview');
  const tap = (u,v) => page.mouse.click(origin.x+u*origin.z,origin.y+v*origin.z);
  await tap(383,36);
  await page.waitForFunction(h => {
    const frame = document.querySelector('.running:not([hidden])');
    if (!frame) return false;
    const content = frame.querySelector('canvas').getBoundingClientRect().height;
    return content>h+10 && frame.getBoundingClientRect().height>=content-1;
  },origin.h);
  await tap(87,90);
  await page.waitForFunction(h => document.querySelector('.running:not([hidden])')?.getBoundingClientRect().height <= h+1,origin.h);
  console.log('PASS popup expands, receives a tap below the original crop and collapses');

  origin = await visit(page,'frontend','frontend.dialog.HttpAuthDialogKt.PreviewHttpAuthDialog');
  await tap(125,68);
  await page.locator('.running:visible').waitFor();
  await page.waitForTimeout(650);
  const sample = async (u,v,w,h) => PNG.sync.read(await page.screenshot({clip:{
    x:Math.round(origin.x+u*origin.z),y:Math.round(origin.y+v*origin.z),
    width:Math.round(w*origin.z),height:Math.round(h*origin.z)
  }}));
  function changes(a,b) {
    let count = 0;
    for (let i=0;i<a.data.length;i+=4) if (Math.abs(a.data[i]-b.data[i])>32) count++;
    return count / (a.width*a.height);
  }
  // Sample the glyphs away from the floating label, caret and focus ring.
  const field = () => sample(43,163,25,24);
  const check = () => sample(35,295,26,26);
  await tap(90,175);
  await page.waitForTimeout(650);
  // The camera can fit the virtual phone when its keyboard opens.
  // The dialog is centered in the area above the keyboard.
  const phone = await page.locator('.running:visible').boundingBox();
  const z = phone.width / 411;
  origin = {x:phone.x+(phone.width-320*z)/2, y:phone.y+(phone.height-(293+428)*z)/2, z};
  const empty = await field();
  await page.keyboard.type('Alex');
  await page.waitForTimeout(900);
  assert(changes(empty,await field())>.04,'Username did not repaint');
  const off = await check();
  await tap(48,308);
  await page.waitForTimeout(650);
  assert(changes(off,await check())>.1,'Remember did not repaint');
  assert.deepEqual(errors,[]);
  console.log('PASS dialog typing and checkbox');
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--enable-unsafe-swiftshader']});
  try { await test(browser); } finally { await browser.close(); }
})().catch(error=>{ console.error(error); process.exitCode=1; });
