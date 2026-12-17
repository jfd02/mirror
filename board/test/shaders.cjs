// Exercise both the asynchronous success and failure paths, including on
// CI's SwiftShader when KHR_parallel_shader_compile is unavailable.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');

async function test(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [];
  page.on('pageerror',e => errors.push(e.message));
  const app = 'com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp';
  await page.addInitScript(() => {
    if (window === parent) return;
    const proto = WebGL2RenderingContext.prototype;
    const ext = proto.getExtension, parameter = proto.getProgramParameter;
    const polled = new WeakSet();
    window.polls = 0;
    proto.getExtension = function(name) {
      if (this.canvas instanceof OffscreenCanvas && name === 'KHR_parallel_shader_compile') {
        return {COMPLETION_STATUS_KHR:0x91b1};
      }
      return ext.apply(this,arguments);
    };
    proto.getProgramParameter = function(p,key) {
      if (this.canvas instanceof OffscreenCanvas) {
        if (key === 0x91b1) {
          window.polls++;
          if (!polled.has(p)) {
            polled.add(p);
            if (window.polls === 1) return false;
          }
          return true;
        }
        if (key === this.LINK_STATUS) {
          if (!polled.has(p)) throw Error('link checked without completion');
          if (sessionStorage.getItem('failLink')) return false;
        }
      }
      return parameter.apply(this,arguments);
    };
  });
  await page.goto(process.env.BASE+'/jetsnack/?mode=design#/app/'+app);
  // No pointer events. Idle replay alone must create and warm the context.
  await page.waitForFunction(() => {
    const frame = document.querySelector('#board-surface')?.contentWindow;
    if (!frame?.designGpu || !frame.polls || frame.designGpu.pending) return false;
    window.firstOwner = frame;
    window.firstGpu = frame.designGpu;
    return true;
  },null,{timeout:90000});
  const change = async (slug, id) => {
    await page.evaluate(path => { location.hash = path; },'/'+slug+'/'+id);
    await page.waitForFunction(slug => {
      const stage = document.querySelector('#stage').dataset;
      return boardManifest.feature===slug && +stage.ready>0 && stage.ready===stage.available;
    },slug,{timeout:60000});
  };
  const filter = await page.evaluate(async () => {
    const m = await (await fetch('features/components.json')).json();
    return m.live.find(id=>id.endsWith('.FilterDisabledPreview'));
  });
  assert(filter);
  await change('components',filter);
  const tap = async (id,u,v) => {
    const [x,y] = await page.evaluate(({id,u,v}) => {
      const tile = boardManifest.tiles.find(t=>t.key===id || Object.values(t.variants).includes(id));
      const stage = document.querySelector('#stage');
      const [x,y,z] = stage.dataset.camera.split(',').map(Number);
      const rect = stage.getBoundingClientRect();
      return [rect.x+(tile.x-x+(u??tile.w/2))*z,rect.y+(tile.y-y+(v??tile.h/2))*z];
    },{id,u,v});
    await page.mouse.click(x,y);
    await page.locator('.running:visible canvas').first().waitFor();
  };
  await tap(filter);
  assert(await page.evaluate(() => firstOwner.designGpu===firstGpu &&
    document.querySelector('.session-owner').contentWindow===firstOwner &&
    !document.querySelector('#board-surface').contentWindow.designGpu));
  console.log('PASS idle KHR polling and one shared context across pages');
  // Use a fresh context so this test never depends on a particular
  // transition or cache eviction to trigger another program link.
  await page.evaluate(() => sessionStorage.setItem('failLink','1'));
  await Promise.all([
    page.waitForEvent('console',m => m.type()==='error' && m.text().includes('Interact WebGL failed')),
    page.reload(),
  ]);
  await page.waitForFunction(() => {
    const frame = document.querySelector('#board-surface').contentWindow;
    return frame.polls && frame.designGpu===null && +document.querySelector('#stage').dataset.ready>0;
  });
  assert.equal(await page.locator('.running:visible').count(),0);
  assert.deepEqual(errors,[]);
  console.log('PASS failed link logged and recording restored');
  await page.close();
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--enable-unsafe-swiftshader']});
  try { await test(browser); } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1});
