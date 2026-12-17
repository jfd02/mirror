// BASE=http://127.0.0.1:8737 node board/test/fast-input.cjs [app ...]
// Build board/test/search-input/build.sh after ./mirror live nowinandroid.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {fixture} = require('./window-fixture.cjs');
const apps = [
  ['home-assistant','frontend','PreviewHttpAuthDialog',100,175],
  ['jetsnack','home','SearchBarPreview',120,28],
  ['jetchat','conversation','ConversationPreview',110,780],
  ['nowinandroid','search','SearchInput',130,45],
];
const sentence = 'the quick brown fox jumped over lazy dogs today. '.repeat(4)+'done';
assert.equal(sentence.length,200);

async function test(browser,[app,feature,method,x,y],cold) {
  const page = await browser.newPage({viewport:{width:1440,height:900},permissions:['clipboard-read','clipboard-write']});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('console',m=>{if (/Preview failed|(Design|Interact) WebGL failed/.test(m.text())) errors.push(m.text());});
  const base = process.env.BASE+'/'+app+'/';
  const label = app+' '+(cold?'cold':'warm');
  const keys = page.keyboard;
  const editor = page.frameLocator('#board-surface').locator('.compose-backing-field:focus');
  const frame = page.locator('.running:visible');
  const cdp = await page.context().newCDPSession(page);
  let release;
  try {
    let id;
    if (app==='nowinandroid') {
      id = method;
      await fixture(page,base,id,'light','out/search-input/build/dist/wasmJs/developmentExecutable',feature);
    } else {
      const manifest = await (await page.request.get(base+'features/'+feature+'.json')).json();
      id = manifest.tiles.find(t=>t.method===method && manifest.live.includes(t.variants.light)).variants.light;
      const wasm = manifest.replayRuntime?.interactive?.[0];
      if (cold && wasm) {
        // Hold the interactive download until the first keystrokes. The
        // recording and camera must already be available for the first tap.
        const gate = new Promise(resolve=>{release=resolve;});
        await page.route('**/'+wasm,async route=>{await gate; await route.continue();});
      }
    }
    await page.goto(base+'?theme=light&mode=design#/'+feature+'/'+id,{waitUntil:'domcontentloaded'});
    await page.waitForFunction(feature=>{
      const d = document.querySelector('#stage')?.dataset;
      return d?.feature===feature && d.camera && +d.ready && d.ready===d.available;
    },feature,{timeout:60000});
    const [u,v] = await page.evaluate(([id,x,y])=>{
      const s = document.querySelector('#stage'), r = s.getBoundingClientRect();
      const [cx,cy,z] = s.dataset.camera.split(',').map(Number);
      const t = boardManifest.tiles.find(t=>t.key===id);
      return [r.left+(t.x-cx+x)*z,r.top+(t.y-cy+y)*z];
    },[id,x,y]);
    const tap = ()=>page.mouse.click(u,v);
    const focus = ()=>editor.waitFor({state:'attached',timeout:15000});
    // Observe the real Compose snapshot independently of the native DOM edit.
    await page.evaluate(()=>{
      const open = window.openFrameEditor;
      window.openFrameEditor = (...args)=>{
        const editor = open(...args);
        const update = editor.update;
        editor.update = (text,...range)=>{
          window.latestSnapshot = text;
          update(text,...range);
        };
        return editor;
      };
    });
    async function check(name,expected) {
      await focus();
      // Check after Compose can paint and echo selection changes back to the DOM.
      await page.waitForTimeout(300);
      assert.equal(await editor.textContent(),expected,label+' '+name);
      assert.equal(await page.evaluate(()=>window.latestSnapshot),expected,label+' Compose '+name);
      assert.deepEqual(errors,[]);
      console.log('PASS',label,name);
    }
    async function restart() {
      if (cold) {
        await page.locator('.restore:visible').evaluate(button=>button.click());
        await frame.waitFor({state:'hidden'});
        await tap();
      } else {
        await editor.evaluate(el=>el.ownerDocument.getSelection().selectAllChildren(el));
        await keys.press('Backspace');
      }
    }
    await tap();
    if (!cold) {
      await focus();
      await page.waitForTimeout(500);
    }
    for (const delay of [0,10,30]) {
      if (delay) await restart();
      await keys.type(sentence.slice(0,12),{delay});
      release?.();
      await keys.type(sentence.slice(12),{delay});
      await check(delay+'ms',sentence);
    }
    const paste = 'cut, paste / café 0123 👋';
    await page.evaluate(text=>navigator.clipboard.writeText(text),paste);
    await restart();
    await keys.press('ControlOrMeta+v');
    await check('paste',paste);
    await restart();
    for (let i=0;i<25;i++) await keys.down('x');
    await keys.up('x');
    await check('repeat','x'.repeat(25));
    await restart();
    await keys.insertText('keep'+'x'.repeat(20));
    for (let i=0;i<20;i++) await keys.press('Backspace');
    await check('Backspace','keep');
    await restart();
    await keys.type('caf');
    await cdp.send('Input.dispatchKeyEvent',{type:'rawKeyDown',key:'Dead',code:'Quote'});
    await cdp.send('Input.imeSetComposition',{text:'´',selectionStart:1,selectionEnd:1});
    await cdp.send('Input.dispatchKeyEvent',{type:'keyUp',key:'Dead',code:'Quote'});
    await cdp.send('Input.insertText',{text:'é'});
    await keys.insertText(' 🙂');
    await keys.type(' ok');
    await check('dead key + emoji','café 🙂 ok');
    const rect = await frame.boundingBox();
    const scale = rect.width/411;
    // Inline search components have no software keyboard. The full phone
    // and dialog should expose it on every run.
    if (app==='home-assistant' || app==='jetchat') {
      assert.ok(rect.height>600*scale,label+' keyboard phone bounds');
      await page.mouse.click(rect.x+20*scale,rect.y+rect.height-222*scale);
      await keys.type('werty');
      await check('on-screen + hardware','café 🙂 okqwerty');
    }
    if (process.env.SHOTS && cold) await frame.screenshot({path:process.env.SHOTS+'/'+app+'.png'});
  } catch (e) {
    await page.screenshot({path:'out/input-'+app+'.png'}).catch(()=>{});
    console.error('FAIL',label,errors,e);
    process.exitCode = 1;
  } finally {
    release?.();
    await page.close();
  }
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    const page = await browser.newPage();
    const gpu = await page.evaluate(()=>{
      const gl = document.createElement('canvas').getContext('webgl2');
      return gl?.getParameter(gl.getExtension('WEBGL_debug_renderer_info').UNMASKED_RENDERER_WEBGL);
    });
    console.log(browser.version(),gpu);
    if (process.platform==='darwin') assert.match(gpu,/Metal/);
    await page.close();
    for (const app of apps) if (process.argv.length===2 || process.argv.slice(2).includes(app[0])) {
      for (const cold of [true,false]) await test(browser,app,cold);
    }
  } finally { await browser.close(); }
})();
