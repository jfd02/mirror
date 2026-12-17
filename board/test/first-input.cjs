// Type during a cold activation, before Compose has a browser editor.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {pageManifest} = require('./pages.cjs');

async function exercise(browser, app, slug, id, y, earlyEscape = false) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  const client = await page.context().newCDPSession(page);
  await client.send('Network.enable');
  await client.send('Network.emulateNetworkConditions',{offline:false,latency:40,
    downloadThroughput:50e6/8,uploadThroughput:50e6/8});
  const base = process.env.BASE+'/'+app+'/';
  const manifest = await pageManifest(page.request, base, slug);
  const wasm = manifest.replayRuntime.interactive.find(file => file.endsWith('.wasm'));
  assert(wasm, 'Expected a separately downloadable interactive Wasm module');
  let release;
  // Keep cold activation reproducible even when the recording preloads the app quickly.
  const gate = new Promise(resolve => { release = resolve; });
  await page.route('**/'+wasm, async route => { await gate; await route.continue(); });
  await page.goto(base+'?theme=light&mode=design#/'+slug+'/'+id,{waitUntil:'domcontentloaded'});
  await page.waitForFunction(() => {
    const d = document.querySelector('#stage')?.dataset;
    return +d?.ready && d.ready===d.available && d.referenceReady===d.references;
  });
  const [x,top,z] = await page.evaluate(id => {
    const stage=document.getElementById('stage'), r=stage.getBoundingClientRect();
    const [cx,cy,z]=stage.dataset.camera.split(',').map(Number);
    const t=boardManifest.tiles.find(t=>t.key===id);
    return [r.left+(t.x-cx)*z,r.top+(t.y-cy)*z,z];
  },id);
  const state = () => page.evaluate(()=>({
    camera:document.querySelector('#stage').dataset.camera,
    comment:document.querySelector('#stage').classList.contains('comment-mode'),
    mode:document.querySelector('[data-workspace][aria-pressed=true]').dataset.workspace,
    searching:document.activeElement?.tagName==='INPUT',
    url:location.href,
  }));
  const before = await state();
  const editor = page.frameLocator('#board-surface').locator('.compose-backing-field');
  const prefix = 'quick fox ';
  try {
    await page.mouse.click(x+110*z,top+y*z);
    await page.waitForTimeout(300);
    assert.equal(await editor.count(),0,'exercise the cold input path');
    await page.keyboard.type(prefix,{delay:55});
    if (earlyEscape) {
      assert.equal(await editor.count(),0);
      await page.keyboard.press('Escape');
      assert.equal(await page.locator('#overlay:focus').count(),1);
    }
  } finally { release(); }
  await editor.waitFor({state:'attached',timeout:30000});
  await page.waitForTimeout(650);
  if (earlyEscape) {
    assert.equal(await page.locator('#overlay:focus').count(),1,'startup stole focus after Escape');
    assert.deepEqual(await state(),before);
    // Reopen to the right of the saved prefix so typing appends to it.
    await page.mouse.click(x+210*z,top+y*z);
    await page.waitForTimeout(650);
  }
  assert.equal(await editor.textContent(),prefix);
  // Opening the keyboard may fit the phone inside the canvas. Typing must
  // preserve this camera, and dismissal must restore the original framing.
  const editing = await state();
  assert.deepEqual(editing,{...before,camera:editing.camera});
  const suffix = 'can i find 0/1 + - = ?';
  await page.keyboard.type(suffix,{delay:50});
  await page.keyboard.press('Shift+D');
  for (const key of ['ArrowLeft','ArrowRight','ArrowUp','ArrowDown']) await page.keyboard.press(key);
  await page.waitForTimeout(350);
  assert.equal(await editor.textContent(),prefix+suffix+'D');
  assert.deepEqual(await state(),editing);
  await page.keyboard.press('Escape');
  await page.waitForTimeout(400);
  assert.deepEqual(await state(),before);
  await page.keyboard.press('c');
  assert.equal((await state()).comment,true,'Escape returned focus to the board');
  assert.equal(await editor.textContent(),prefix+suffix+'D');
  assert.deepEqual(errors,[]);
  console.log('PASS',app,'cold input, focused shortcuts, arrows and Escape',earlyEscape ? 'with early dismissal' : '');
  await page.close();
}

(async()=>{
  const browser=await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),args:['--enable-unsafe-swiftshader']});
  try {
    for (const early of [false,true]) await exercise(browser,'jetchat','conversation',
      'com.example.compose.jetchat.conversation.ConversationKt.ConversationPreview',780,early);
    await exercise(browser,'jetnews','home','com.example.jetnews.ui.home.HomeScreensKt.PreviewHomeListDrawerScreen.2',28);
  } finally { await browser.close(); }
})().catch(e=>{ console.error(e); process.exitCode=1; });
