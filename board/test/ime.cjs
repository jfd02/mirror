// Run against a multi-board server with Jetchat and JetNews, e.g.
// BASE=http://127.0.0.1:8737 node board/test/ime.cjs
const assert = require('node:assert/strict');
const {mkdirSync} = require('node:fs');
const {chromium} = require('playwright');

const shots = process.env.SHOTS || 'out/ime';
const cases = [
  ['jetchat', 'conversation', 'com.example.compose.jetchat.conversation.ConversationKt.ConversationPreview', 'light', 780, 'send'],
  ['jetnews', 'home', 'com.example.jetnews.ui.home.HomeScreensKt.PreviewHomeListDrawerScreen.1', 'dark', 28, 'search'],
];

// Measure pixels in the visible frame independently of Compose and the hidden editor.
async function measure(page, frame, name, theme, height) {
  const png = await frame.screenshot({path: shots + '/' + name + '.png', style:'#workspace {visibility:hidden}'});
  return page.evaluate(async ({data, theme, height}) => {
    const bytes = Uint8Array.from(atob(data), c => c.charCodeAt(0));
    const image = await createImageBitmap(new Blob([bytes], {type: 'image/png'}));
    const ctx = new OffscreenCanvas(411, height).getContext('2d');
    ctx.drawImage(image, 0, 0, 411, height);
    const pixels = ctx.getImageData(0, 0, 411, height).data;
    const matches = (x,y,rgb) => rgb.every((v,i) => Math.abs(pixels[(411*y+x)*4+i]-v) <= 3);
    // The first full-width row of the shaded punctuation strip.
    const strip = theme === 'dark' ? [46,57,63] : [229,233,235];
    let top = height;
    for (let y=400; y<height; y++) {
      let count = 0;
      for (let x=3; x<408; x++) if (matches(x,y,strip)) count++;
      if (count > 385) { top = y; break; }
    }
    // Locate the bottom of the smiley icon at the left end of Jetchat's composer toolbar.
    // Scan the entire content area so an occluded or stationary toolbar fails the check.
    let toolbar = null, rows = 0;
    for (let y=top-1; y>=0; y--) {
      let blue = 0;
      for (let x=37; x<60; x++) {
        const i = (411*y+x)*4;
        if (pixels[i]<176 && pixels[i+2]-pixels[i]>25) blue++;
      }
      // A wide blue focus outline and shadow can cross the entire sample.
      // The smiley occupies only part of the 23-pixel strip.
      rows = blue > 0 && blue < 20 ? rows+1 : 0;
      if (rows===6) { toolbar = y+5; break; }
    }
    return theme==='light' ? {keyboard:height-top,toolbar} : {keyboard:height-top};
  }, {data:png.toString('base64'), theme, height});
}

async function exercise(browser, [app,slug,id,theme,fieldY,action]) {
  const page = await browser.newPage({viewport:{width:1520,height:1059}});
  const errors = [];
  let searched = false;
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', m => {
    if (m.text().includes('Search is not yet implemented')) searched = true;
    if (m.text().includes('Preview failed')) errors.push(m.text());
  });
  await page.goto(process.env.BASE + '/' + app + '/?mode=design&theme=' + theme + '#/' + slug + '/' + id);
  await page.waitForFunction(() => {
    const d = document.querySelector('#stage').dataset;
    return d.camera && d.ready && d.ready === d.available;
  }, null, {timeout:90000});
  const [left,top,z] = await page.evaluate(id => {
    const stage = document.querySelector('#stage');
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const tile = boardManifest.tiles.find(t => t.key === id);
    const rect = stage.getBoundingClientRect();
    return [rect.left+(tile.x-x)*z, rect.top+(tile.y-y)*z, z];
  },id);
  const tap = (x,y) => page.mouse.click(left+x*z,top+y*z);
  await tap(14,152);
  const frame = page.locator('.running:visible canvas').first();
  await frame.waitFor({timeout:90000});
  const editor = page.frameLocator('iframe.session-owner, body:not(:has(iframe.session-owner)) #board-surface')
    .locator('.compose-backing-field');
  let height = 891;
  const snapshot = async stage => {
    await page.waitForTimeout(550);
    return measure(page, frame, app+'-'+theme+'-'+stage, theme, height);
  };
  // Verify cold focus independently of animation sampling. First use can
  // take longer than the transition on software rendering backends.
  await tap(110,fieldY);
  await editor.waitFor({state:'attached'});
  const first = await snapshot('first');
  assert.ok(Math.abs(first.keyboard-294) <= 2);
  await page.keyboard.press('Escape');
  // A live frame can present before asynchronous resource painters have drawn the toolbar.
  let before = await snapshot('before');
  for (let i=0; action==='send' && !(before.toolbar>850) && i<10; i++) {
    before = await snapshot('before');
  }
  assert.equal(before.keyboard, 0);
  // Sample a vertical line clear of all strip legends on successive presentation frames.
  await frame.evaluate((canvas,theme) => {
    const strip = theme === 'dark' ? [46,57,63] : [229,233,235];
    const ctx = new OffscreenCanvas(1,891).getContext('2d',{willReadFrequently:true});
    window.heights = [];
    window.sampling = true;
    function sample() {
      if (!window.sampling) return;
      ctx.drawImage(canvas, 3,0,1,canvas.height, 0,0,1,891);
      const pixels = ctx.getImageData(0,0,1,891).data;
      let run = 0;
      for (let y=500; y<891; y++) {
        run = strip.every((v,i) => Math.abs(pixels[y*4+i]-v)<=3) ? run+1 : 0;
        if (run === 8) { window.heights.push(891-y+7); break; }
      }
      requestAnimationFrame(sample);
    }
    requestAnimationFrame(sample);
  },theme);
  await tap(110,fieldY);
  await editor.waitFor({state:'attached'});
  assert.equal(await editor.getAttribute('enterkeyhint'), action);
  const focused = await snapshot('focused');
  const heights = await page.evaluate(() => {
    window.sampling = false;
    return [...new Set(window.heights)];
  });
  console.log(app, before, focused, heights);
  assert.ok(heights.some(h => h>0 && h<focused.keyboard-2), 'keyboard had an intermediate frame');
  assert.ok(Math.abs(focused.keyboard-294) <= 2);
  if (action === 'send') {
    assert.ok(before.toolbar > 850);
    assert.ok(Math.abs(before.toolbar-focused.toolbar-focused.keyboard) <= 2);
  }
  await tap(20,667); // Q
  await page.waitForFunction(() => document.querySelector('#board-surface').contentDocument
    .querySelector('.compose-backing-field')?.textContent === 'q');
  assert.equal(await editor.evaluate(el => getComputedStyle(el).whiteSpace), 'pre');
  await page.keyboard.type('uick fox', {delay:110});
  await snapshot('typed');
  assert.equal(await editor.textContent(), 'quick fox');
  await page.keyboard.press('Escape');
  const hidden = await snapshot('hidden');
  assert.equal(hidden.keyboard,0);
  if (action === 'send') assert.equal(hidden.toolbar,before.toolbar);
  await tap(110,fieldY);
  await page.waitForTimeout(600);
  await tap(375,859);
  const acted = await snapshot('action');
  assert.equal(await editor.count() ? await editor.textContent() : '', '');
  if (action === 'search') {
    assert.ok(searched);
    assert.equal(acted.keyboard,0);
  } else {
    assert.equal(acted.keyboard,focused.keyboard);
    await page.click('#device');
    await page.click('[data-value=small]');
    await page.waitForFunction(()=>document.getElementById('stage').dataset.device==='small');
    height = 800;
    const delta = 891-height;
    const resized = await snapshot('resized');
    console.log(app, 'resized', resized);
    assert.ok(Math.abs((await frame.boundingBox()).width/z-360)<=1);
    assert.ok(Math.abs(resized.keyboard-262)<=2);
    assert.ok(Math.abs(before.toolbar-delta-resized.toolbar-resized.keyboard)<=2);
    await page.locator('[data-workspace=dev]').click();
    const paused = await snapshot('dev');
    console.log(app, 'Dev', paused);
    assert.equal(paused.keyboard,0);
    assert.ok(Math.abs(paused.toolbar+delta-before.toolbar)<=2);
    await page.locator('[data-workspace=design]').click();
    await frame.waitFor({state:'visible'});
    await tap(110,fieldY-delta);
    assert.equal((await snapshot('resumed')).keyboard,resized.keyboard);
    // Check the resized hit targets, a manual shift, the symbol layer and deletion.
    for (const [x,y] of [[25,808],[18,697],[25,862],[18,697]]) {
      await tap(x,y-delta);
      await page.waitForTimeout(120);
    }
    assert.equal(await editor.textContent(),'Q1');
    await tap(334,808-delta);
    await page.waitForTimeout(120);
    assert.equal(await editor.textContent(),'Q');
    // Android Back hides the IME while retaining hardware focus. Escape
    // additionally returns keyboard control to the board (first-input.cjs).
    for (const type of ['keydown','keyup']) {
      await editor.dispatchEvent(type,{key:'BrowserBack',code:'BrowserBack'});
    }
    await page.keyboard.type('werty',{delay:100});
    assert.equal((await snapshot('hardware')).keyboard,0);
    assert.equal(await editor.textContent(),'Qwerty');
  }
  await page.locator('.restore:visible').click();
  await frame.waitFor({state:'detached'});
  assert.equal(await editor.count(),0);
  assert.deepEqual(errors,[]);
  await page.close();
}

(async () => {
  mkdirSync(shots, {recursive:true});
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--enable-unsafe-swiftshader']});
  try {
    for (const config of cases) await exercise(browser,config);
  } finally { await browser.close(); }
})().catch(e => {console.error(e); process.exitCode=1;});
