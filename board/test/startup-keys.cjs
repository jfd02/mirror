// After bash board/test/window-fixture/build.sh, run against the multi-board server.
// Hold just the signal that the first tap has reached Compose. Browser input
// stays real and unthrottled, even on a machine that already has the Wasm.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {fixture} = require('./window-fixture.cjs');

const dist = process.env.WINDOW_FIXTURE || 'out/window-fixture/build/dist/wasmJs/developmentExecutable';
const cases = [
  ...['Search','Go','Send','Done'].map(action=>[action,['test','Enter'],action+'(test)']),
  ['Next',['test','Enter','more'],'more'],
  ['Done',['test','Tab','more'],'more'],
  ['Done',['test','Escape'],'test'],
  ['None',['first','Enter','second'],'first\nsecond'],
  ['Done',['ab','ArrowLeft','x','Backspace','ArrowRight','y'],'aby'],
  ['Done',['ab','ArrowLeft','Delete','x'],'ax'],
  ['None',['ab','Enter','cd','ArrowUp','ArrowDown','Backspace'],'ab\nc'],
  ['Search',['test','IME'],'Search(test)'],
];

async function run(browser,[action,sequence,expected],cold,stall=false) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('console',m=>{if (/Preview failed|WebGL failed/.test(m.text())) errors.push(m.text());});
  try {
    const base = process.env.BASE+'/home-assistant/', id = 'input-'+action;
    await fixture(page,base,id,'light',dist);
    await page.goto(base+'?theme=light&mode=interact#/frontend/'+id);
    await page.waitForFunction(()=>{
      const d = document.querySelector('#stage').dataset;
      return d.camera && d.feature==='frontend' && +d.ready && d.ready===d.available;
    });
    const point = await page.evaluate(({cold,stall})=>{
      const s = document.querySelector('#stage'), r = s.getBoundingClientRect();
      const [x,y,z] = s.dataset.camera.split(',').map(Number);
      const t = boardManifest.tiles[0];
      const open = window.openFrameEditor;
      const painted = window.framePainted;
      window.keyboardShown = false;
      window.framePainted = (...args)=>{
        window.keyboardShown = args[8];
        painted(...args);
      };
      window.fields = [];
      window.openFrameEditor = (...args)=>{
        // Reproduce a cold shader link immediately after Enter. Compose
        // skips layout on these frames, even though browser rAF still runs.
        if (stall) {
          const gpu = args[0].designGpu;
          const pending = Object.getOwnPropertyDescriptor(gpu,'pending').get;
          const key = args[7];
          args[7] = event=>{
            const handled = key(event);
            if (event.key==='Enter' && event.type==='keydown') {
              window.skipped = 0;
              Object.defineProperty(gpu,'pending',{get(){
                if (window.skipped<2) { window.skipped++; return true; }
                return pending.call(gpu);
              }});
            }
            return handled;
          };
        }
        const editor = open(...args);
        const state = {action:args[4]};
        fields.push(state);
        const update = editor.update;
        editor.update = (text,a,b)=>{
          Object.assign(state,{text,a,b});
          update(text,a,b);
        };
        return editor;
      };
      if (cold) {
        const settled = window.frameInputSettled;
        window.frameInputSettled = (...args)=>{ window.resume = ()=>settled(...args); };
      }
      return [r.left+(t.x+90-x)*z,r.top+(t.y+28-y)*z];
    },{cold,stall});
    const buffer = page.locator('textarea[aria-label="Preview input"]:focus');
    const editor = page.frameLocator('#board-surface').locator('.compose-backing-field:focus');
    await page.mouse.click(...point);
    if (!cold) await editor.waitFor({state:'attached',timeout:10000});
    for (const key of sequence) {
      if (cold) assert.equal(await buffer.count(),1,'expected buffered '+key);
      if (key==='IME') {
        await (cold?buffer:editor).evaluate(el=>el.dispatchEvent(new InputEvent('beforeinput',{
          inputType:'insertLineBreak',bubbles:true,cancelable:true
        })));
      } else if (/^[a-z]+$/.test(key)) await page.keyboard.type(key);
      else await page.keyboard.press(key);
      if (!cold) await page.waitForTimeout(100);
    }
    if (cold) {
      await page.waitForFunction(()=>window.resume!==undefined,null,{timeout:10000});
      await page.evaluate(()=>window.resume());
      await buffer.waitFor({state:'detached',timeout:5000});
    }
    await page.waitForTimeout(550);
    const state = await page.evaluate(()=>{
      const doc = document.querySelector('#board-surface').contentDocument;
      const active = doc.querySelector('.compose-backing-field:focus');
      return {fields,text:active?.textContent,keyboardShown};
    });
    console.log(stall?'stalled':cold?'cold':'live',action,sequence.join(' '),JSON.stringify(state));
    if (stall) assert.equal(await page.evaluate(()=>window.skipped),2);
    assert.deepEqual(errors,[]);
    assert.equal(state.fields.at(-1)?.text,expected);
    if (sequence.includes('Escape')) {
      assert.equal(state.keyboardShown,false);
      assert.equal(state.text,undefined);
      assert.equal(await page.locator('#overlay:focus').count(),1);
    } else assert.equal(state.text,expected);
    return state;
  } finally { await page.close(); }
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']});
  try {
    for (const test of cases) {
      try {
        const live = await run(browser,test,false);
        const cold = await run(browser,test,true);
        assert.deepEqual(cold,live);
        if (test[0]==='None' && process.platform==='darwin') {
          assert.deepEqual(await run(browser,test,true,true),live);
        }
      } catch (e) {console.error('FAIL',test,e);process.exitCode=1;}
    }
  } finally { await browser.close(); }
})();
