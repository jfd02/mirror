// BASE=http://127.0.0.1:8737 node board/test/window-stack.cjs [app ...]
// Compare visible board pixels, including the region outside the original tile.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {chromium} = require('playwright');
const {PNG} = require('pngjs');
const shots = process.env.SHOTS || 'out/window-shots';
const args = process.argv.slice(2);
if (args.includes("fixture")) assert(process.env.WINDOW_FIXTURE, "Set WINDOW_FIXTURE to the test registry distribution");

function changed(a,b,x=0,y=0,w=a.width,h=a.height,threshold=32) {
  let count = 0;
  for (let j=y;j<y+h;j++) for (let i=x;i<x+w;i++) {
    const offset = 4*(j*a.width+i);
    if (Math.abs(a.data[offset]-b.data[offset])>threshold) count++;
  }
  return count;
}

async function visit(browser,theme,app,feature,method,exercise) {
  if (args.length && !args.includes(app)) return;
  const page = await browser.newPage({viewport:{width:1440,height:1680}});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('console',m=>{if (/Preview failed|Design WebGL failed/.test(m.text())) errors.push(m.text());});
  try {
    const base = process.env.BASE+'/'+app+'/';
    const manifest = await (await page.request.get(base+'features/'+feature+'.json')).json();
    const tile = manifest.tiles.find(t=>t.method===method);
    const id = tile.variants[theme] || tile.variants.light;
    assert(manifest.live.includes(id),id);
    await page.goto(base+'?theme='+theme+'&mode=design#/'+feature+'/'+id);
    await page.waitForFunction(feature=>{
      const d=document.querySelector('#stage').dataset;
      return d.feature===feature && d.camera && +d.ready && d.ready===d.available;
    },feature,{timeout:90000});
    await page.keyboard.press('1');
    await page.waitForFunction(()=> +document.querySelector('#stage').dataset.camera.split(',')[2]===1);
    const [x,y] = await page.evaluate(id=>{
      const stage=document.querySelector('#stage'), [cx,cy]=stage.dataset.camera.split(',').map(Number);
      const t=boardManifest.tiles.find(t=>t.key===id), r=stage.getBoundingClientRect();
      return [Math.round(r.x+t.x-cx),Math.round(r.y+t.y-cy)];
    },id);
    const frame = page.locator('.running:visible');
    const pause = (ms=550)=>page.waitForTimeout(ms);
    const tap = async (u,v) => {
      await page.mouse.click(x+u,y+v);
      await frame.waitFor({timeout:30000});
      await pause();
    };
    const shot = async (name,w=411,h=891) => PNG.sync.read(await page.screenshot({
      path:name ? shots+'/'+name+'-'+theme+'.png' : undefined,
      clip:{x:Math.round(x+(tile.w-w)/2),y,width:w,height:h}
    }));
    const back = async () => {await page.keyboard.press('Escape'); await pause();};
    await pause();
    await exercise({page,frame,tap,shot,back,pause,x,y});
    assert.deepEqual(errors,[]);
    console.log('PASS',theme,method);
  } finally {
    await page.close();
  }
}

async function run(browser,theme) {
  const check = visit.bind(null,browser,theme);
  await check('home-assistant','common','HADropdownMenuCollapsedPreview',async ({frame,tap,shot,back})=>{
    const before = await shot('server-before',411,231);
    await tap(383,36);
    const open = await shot('server-open',411,231);
    assert((await frame.boundingBox()).height >= 225);
    for (const y of [80,128,176]) assert(changed(before,open,8,y,180,44)>100,'Missing menu row');
    await back();
    const collapsed = async () => assert((await frame.boundingBox()).height < 70,'Menu stayed open');
    await collapsed();
    await tap(383,36);
    await tap(-15,28);
    await collapsed();
    await tap(383,36);
    await tap(90,196);
    await collapsed();
  });
  await check('home-assistant','frontend','PreviewHttpAuthDialog',async ({page,frame,tap,shot,back,pause})=>{
    await tap(125,68);
    const before = await shot('auth-before',320,428);
    await tap(90,175);
    await page.keyboard.type('Alex');
    await pause();
    const rect = await frame.boundingBox();
    assert(rect.height>700 && rect.width===411,'Keyboard did not extend the dialog');
    await frame.screenshot({path:shots+'/auth-keyboard-'+theme+'.png'});
    await page.mouse.click(rect.x+20,rect.y+rect.height-222);
    await pause();
    const editor = page.frameLocator('#board-surface').locator('.compose-backing-field');
    assert.equal(await editor.textContent(),'Alexq');
    await page.keyboard.press('Backspace');
    await back();
    assert((await frame.boundingBox()).height<=429,'Back should hide only the IME');
    await tap(48,308);
    const after = await shot('auth-checked',320,428);
    assert(changed(before,after,43,163,25,24)>24,'Typed text is invisible');
    assert(changed(before,after,35,295,26,26)>68,'Remember did not toggle');
  });
  await check('jetsnack','app','JetsnackApp',async ({page,frame,tap,shot,pause,x,y})=>{
    await tap(10,125);
    await pause(1400);
    const feed=await shot('jetsnack-feed');
    await tap(36,84);
    // The live dialog can still be animating on a software GPU. Wait for its pixels.
    let filters = await shot('jetsnack-filters');
    for (let i=0; i<8 && changed(feed,filters,0,80,411,600)<=60000; i++) {
      await pause(150);
      filters = await shot('jetsnack-filters');
    }
    assert(changed(feed,filters,0,80,411,600)>60000,'Filter dialog did not open');
    await tap(8,113);
    await tap(286,865);
    // The cart deliberately fails every fifth request. Locate the first
    // increase button by its live accessibility description.
    const increase=await frame.evaluate(el=>{
      const id=el.dataset.id;
      for (const iframe of document.querySelectorAll('iframe')) {
        const owner=iframe.contentWindow, json=owner.inspectDesignFrame?.(id,true);
        if (!json) continue;
        owner.inspectDesignFrame(id,false);
        return JSON.parse(json).semantics.find(s=>s.desc==='Increase')?.bounds;
      }
    });
    assert(increase,'Missing cart quantity control');
    const [u,v,w,h]=increase;
    await pause();
    const cart=await shot('jetsnack-cart');
    for (let i=0;i<5;i++) {
      await page.mouse.click(x+u+w/2,y+v+h/2);
      await pause(150);
    }
    await pause();
    const snackbar=await shot('jetsnack-snackbar');
    assert(changed(cart,snackbar,30,725,350,100)>3000,'Snackbar did not appear');
  });
  await check('jetchat','conversation','ConversationPreview',async ({tap,shot,back})=>{
    await tap(48,855);
    const menu=await shot('jetchat-emoji');
    await tap(300,674);
    const dialog=await shot('jetchat-stickers');
    // The entire phone behind the dialog should dim, including both ends.
    for (const y of [75,680]) assert(changed(menu,dialog,10,y,390,120,6)>30000,'Missing scrim');
    await back();
    assert(changed(menu,await shot(),0,660,411,220)<500,'Back did not return to emoji selector');
    await tap(300,674);
    await tap(130,270);
    assert(changed(menu,await shot(),0,660,411,220)<500,'Outside tap did not dismiss the alert');
    await back();
    assert(changed(menu,await shot(),0,660,411,220)>5000,'Second Back did not close the selector');
  });
  await check('nowinandroid','settings','PreviewSettingsDialog',async ({page,tap,shot,pause,x,y})=>{
    await tap(24,45);
    const before=await shot('settings-before',331,740);
    await page.mouse.move(x+55,y+185);
    await page.mouse.down();
    await pause(220);
    const held=await shot('settings-pressed',331,740);
    await page.mouse.up();
    assert(changed(before,held,10,162,310,46,8)>100,'No pressed state in settings');
  });
  await check('element-x','home','MultiAccountAnnouncementBottomSheetPreview',async ({page,x,y,tap,shot,pause})=>{
    await tap(180,682);
    const before=await shot('sheet-open');
    await page.mouse.move(x+204,y+577);
    await page.mouse.down();
    await page.mouse.move(x+204,y+680,{steps:10});
    await pause(150);
    const dragged=await shot('sheet-drag');
    await page.mouse.move(x+204,y+577,{steps:10});
    await page.mouse.up();
    await pause();
    await tap(190,30);
    await pause();
    const after=await shot('sheet-dismissed');
    assert(changed(before,dragged,0,550,411,180)>3000,'Sheet did not follow the drag');
    assert(changed(before,after,0,520,411,360)>5000,'Bottom sheet did not dismiss');
  });
  await check('element-x','design-system-components','TextFieldDialogPreview',async ({page,frame,tap,shot,pause,back})=>{
    const before=await shot('element-before',320,207);
    await tap(75,109);
    await page.keyboard.type('Alex');
    await pause();
    const rect=await frame.boundingBox();
    assert(rect.height>600,'No keyboard above the dialog');
    await frame.screenshot({path:shots+'/element-keyboard-'+theme+'.png'});
    await back();
    await page.waitForFunction(()=>document.querySelector('.running:not([hidden])')?.clientHeight===207);
    const after=await shot('element-typed',320,207);
    assert(changed(before,after,20,75,160,60)>90,'No change in dialog field');
  });
}

// Q2 #4. Leave the board at the opening zoom and include its actual chrome.
async function editing(browser, theme, width, example) {
  const app = example ? 'fixture' : 'home-assistant';
  if (args.length && !args.includes(app)) return;
  const height = width === 1440 ? 900 : 1080;
  const page = await browser.newPage({viewport:{width,height},colorScheme:theme});
  const name = [example || 'auth',width,theme].join('-');
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('console',m=>{if (/Preview failed|Design WebGL failed/.test(m.text())) errors.push(m.text());});
  const base = process.env.BASE+'/home-assistant/';
  const stage = page.locator('#stage');
  const frame = page.locator('.running:visible');
  const editor = page.frameLocator('#board-surface').locator('.compose-backing-field');
  const pause = () => page.waitForTimeout(600);
  try {
    const tile = example ? await require('./window-fixture.cjs').fixture(page,base,example,theme) :
      (await (await page.request.get(base+'features/frontend.json')).json()).tiles.find(t=>t.method==='PreviewHttpAuthDialog');
    const id = tile.variants[theme] || tile.variants.light;
    await page.goto(base+'?theme='+theme+'&mode=design#/frontend/'+id);
    await page.waitForFunction(()=>{
      const d=document.querySelector('#stage').dataset;
      return d.feature==='frontend' && d.camera && +d.ready && d.ready===d.available;
    },null,{timeout:30000});
    await pause();
    const before = await stage.getAttribute('data-camera');
    const [cx,cy,z] = before.split(',').map(Number);
    const view = await stage.boundingBox();
    const tap = (u,v) => page.mouse.click(view.x+(tile.x+u-cx)*z,view.y+(tile.y+v-cy)*z);
    if (example) await tap(tile.w/2,tile.h/2);
    else {
      await tap(125,68);
      await frame.waitFor();
      await pause();
      await tap(110,175);
    }
    await editor.waitFor({state:'attached',timeout:12000});
    // A modal sheet animates into place while the IME opens. On software
    // rendering the first keyboard frame can precede the end of the spring.
    if (example?.startsWith('sheet-')) await page.waitForTimeout(1000);
    else await pause();
    const phone = await frame.boundingBox();
    const bottom = phone.y + phone.height;
    const toolbar = await page.locator('#workspace').boundingBox();
    assert(toolbar.y+toolbar.height <= view.y, 'Mode toolbar overlaps the canvas');
    assert(phone.y>=view.y && bottom<=view.y+view.height+1 &&
      phone.x>=view.x && phone.x+phone.width<=view.x+view.width+1,
      'Phone extends outside usable board '+JSON.stringify(phone));
    const scale = phone.width/411;
    assert(Math.abs(phone.height-891*scale)<2,'Incomplete virtual phone');
    const focused = PNG.sync.read(await page.screenshot());
    const keys = bottom-293*scale;
    if (example) {
      // Every fixture editor has an 8 by 56 dp magenta left edge.
      let rows = 0;
      for (let y=phone.y;y<keys;y++) for (let x=phone.x;x<phone.x+phone.width;x++) {
        const i = 4*(width*y+x);
        if (focused.data[i]>240 && focused.data[i+1]<16 && focused.data[i+2]>240) { rows++; break; }
      }
      assert(rows>=53*scale,'Field behind keyboard or clipped, visible rows '+rows);
      // A tall platform dialog keeps its cyan top corner in resize mode.
      // Pan retains the height, moving the top out of the visible area.
      if (/^(pan|resize)-/.test(example)) {
        let cyan = 0;
        for (let y=phone.y;y<phone.y+30;y++) for (let x=phone.x;x<phone.x+phone.width;x++) {
          const i = 4*(width*y+x);
          if (focused.data[i]<16 && focused.data[i+1]>240 && focused.data[i+2]>240) cyan++;
        }
        assert.equal(cyan>40,example.startsWith('resize'),'Incorrect soft input adjustment');
      }
    }
    await page.mouse.click(phone.x+20*scale, bottom-222*scale);
    await pause();
    assert.match(await editor.textContent(),/^q$/i,'Painted Q must accept input without panning');
    await page.keyboard.type('uick fox',{delay:90});
    await pause();
    const typed = PNG.sync.read(await page.screenshot({path:shots+'/'+name+'.png'}));
    assert(changed(focused,typed,phone.x,phone.y,phone.width,Math.floor(keys-phone.y))>55,'Typed text hidden');
    await page.keyboard.press('Escape');
    await pause();
    assert.match(await editor.textContent(),/^quick fox$/i);
    assert.equal(await stage.getAttribute('data-camera'),before,'Previous zoom and pan were lost');
    assert.deepEqual(errors,[]);
    console.log('PASS',name,phone);
  } catch (e) {
    await page.screenshot({path:shots+'/'+name+'-failure.png'});
    console.error(name,errors);
    throw e;
  } finally { await page.close(); }
}

(async()=>{
  fs.mkdirSync(shots,{recursive:true});
  const browser=await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    const probe=await browser.newPage();
    const renderer=await probe.evaluate(()=>{
      const gl=document.createElement('canvas').getContext('webgl2');
      return gl.getParameter(gl.getExtension('WEBGL_debug_renderer_info').UNMASKED_RENDERER_WEBGL);
    });
    console.log(renderer);
    if (process.platform==='darwin') assert.match(renderer,/Metal/);
    await probe.close();
    for (const theme of ['light','dark']) {
      for (const width of [1440,1920]) {
        await editing(browser,theme,width);
        if (process.env.WINDOW_FIXTURE) {
          for (const kind of ['menu','pan','resize','dialog','sheet','anchor']) for (const size of ['small','full']) {
            await editing(browser,theme,width,kind+'-'+size);
          }
        }
      }
      await run(browser,theme);
    }
  } finally { await browser.close(); }
})().catch(error=>{ console.error(error); process.exitCode=1; });
