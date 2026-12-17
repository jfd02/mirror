// BASE points at the multi-board server. Requires Playwright and Chrome.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const base = process.env.BASE || 'http://127.0.0.1:8737';
const examples = [
  ['jetsnack','components','com.example.jetsnack.ui.components.SnacksKt.SnackCardPreview.1','Cupcake','light'],
  ['jetsnack','components','com.example.jetsnack.ui.components.SnacksKt.SnackCardPreview','Cupcake','dark'],
  ['nowinandroid','for-you','com.google.samples.apps.nowinandroid.feature.foryou.impl.ForYouScreenKt.ForYouScreenPopulatedFeed.1','Android Basics with Compose','light'],
  ['nowinandroid','settings','com.google.samples.apps.nowinandroid.feature.settings.impl.SettingsDialogKt.PreviewSettingsDialog','Settings','dark'],
  ['element-x','design-system-theme','io.element.android.libraries.designsystem.theme.components.AlertDialogContentKt.DialogWithDestructiveButtonPreview','A dialog with a destructive action','dark'],
];

async function check(browser,[app,feature,id,text,scheme]) {
  const theme = id.endsWith('SnackCardPreview') ? 'dark' : 'light';
  const page = await browser.newPage({viewport:{width:1440,height:960}, colorScheme:scheme,
    permissions:['clipboard-read','clipboard-write']});
  const errors = [];
  page.on('pageerror',e => { errors.push(e.message); console.error(e); });
  await page.addInitScript(() => {
    if (window !== top) return;
    const proto = CanvasRenderingContext2D.prototype;
    const draw = proto.fillText;
    window.labels = [];
    proto.fillText = function(text,...args) {
      if (this.canvas.id === 'overlay' && text.endsWith(' dp')) labels.push(text);
      return draw.call(this,text,...args);
    };
  });
  const url = `${base}/${app}/?theme=${theme}&mode=dev#/${feature}/${id}`;
  await page.goto(url);
  await page.waitForFunction(() => {
    const d = document.querySelector('#stage').dataset;
    return d.ready && d.ready === d.available && d.references === d.referenceReady && d.camera;
  },null,{timeout:90000});
  const at = label => page.evaluate(async ({id,label}) => {
    const stage = document.querySelector('#stage');
    const t = boardManifest.tiles.find(t=>t.key===id);
    const tr = await (await fetch('trees/'+id+'.json')).json();
    const [a,b,w,h] = tr.semantics.find(s=>s.text===label).bounds;
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const rect = stage.getBoundingClientRect();
    return [rect.x+(t.x+a+w/2-x)*z,rect.y+(t.y+b+h/2-y)*z];
  },{id,label});
  const point = await at(text);
  await page.mouse.move(...point);
  await page.locator('.frame.hover').waitFor();
  const active = page.locator('#layers .text[aria-selected=true]');
  await page.locator('#ins-body p').first().waitFor();
  const start = await page.evaluate(()=>performance.now());
  await page.mouse.click(...point);
  await active.waitFor();
  const ms = await page.evaluate(start=>performance.now()-start,start);
  assert((await active.innerText()).includes(text));
  const inspector = page.locator('#inspector');
  const title = await inspector.locator('.ins-src.current .location').getAttribute('href');
  assert.match(title,/^https:\/\/github\.com\/[^/]+\/[^/]+\/blob\/[0-9a-f]{40}\/.*\.kt#L\d+$/);
  assert.match(await inspector.innerText(),/MaterialTheme\.typography\./);
  if (feature === 'settings') assert(title.endsWith('/SettingsDialog.kt#L111'));
  const clipboard = () => page.evaluate(()=>navigator.clipboard.readText());
  if (app === 'jetsnack') {
    assert(title.endsWith('/Jetsnack/app/src/main/java/com/example/jetsnack/ui/components/Snacks.kt#L388'));
    assert.equal(await inspector.locator('.current .ins-call').innerText(),'Text');
    assert.equal(await inspector.locator('.ins-token').innerText(),'MaterialTheme.typography.titleLarge');
    assert.match(await inspector.innerText(),/JetsnackColors\.textSecondary/);
    assert.deepEqual(await inspector.locator('.dimensions span').allTextContents(),['W 89.5','H 24.5','X 16','Y 168']);
    if (process.env.C1_RECORDED) assert.match(await inspector.innerText(),/Padding/);
    assert.match(await inspector.locator('.ins-merged').innerText(),/clickable JetsnackCard/);
    await page.keyboard.down('Alt');
    await page.mouse.move(...await at('A tag line'));
    await page.waitForFunction(()=>labels.includes('4 dp'));
  } else await page.mouse.move(12,16);
  await page.screenshot({path:`status/C1-shots/${app}-${scheme}.png`});
  await page.keyboard.up('Alt');
  await inspector.locator('.ins-src.current .ins-copy').click();
  assert((await clipboard()).endsWith(title.split(/\/blob\/[a-f0-9]+\//)[1].replace('#L',':')));
  await page.locator('.ins-code .ins-copy').first().press('Enter');
  assert((await clipboard()).includes((await inspector.locator('pre span').first().textContent()).trim()));
  await page.locator('#copy-link').click();
  const permalink = await clipboard();
  assert.match(permalink,/\?sem=\d+$/);
  if (app === 'jetsnack') {
    await inspector.locator('.ins-merged').click();
    assert.equal(await page.locator('#ins-title').innerText(),'JetsnackCard');
    await inspector.locator('.ins-excerpts summary').click();
    assert.match(await inspector.locator('.ins-excerpts details pre').innerText(),/fun JetsnackCard/);
    assert.match(await inspector.locator('.ins-excerpts details .location').getAttribute('href'),/Card.kt#L34$/);
    await page.goto(permalink);
    await active.waitFor();
    await inspector.locator('.ins-calls summary').press('Enter');
    await inspector.getByRole('button',{name:'JetsnackCard',exact:true}).press('Enter');
    assert.match(page.url(),/\?node=\d+$/);
    assert.equal(await inspector.locator('.current .ins-call').innerText(),'JetsnackCard');
    assert((await page.locator('.component[aria-selected=true]').innerText()).startsWith('JetsnackCard'));
    if (process.env.C1_RECORDED) {
      assert.match(await inspector.innerText(),/20 dp/);
      assert.match(await inspector.innerText(),/JetsnackColors\.uiBorder/);
      assert.match(await inspector.innerText(),/JetsnackColors\.uiBackground/);
      if (scheme === 'light') {
        await page.locator('#notice').waitFor({state:'hidden'});
        await page.screenshot({path:'status/C1-shots/jetsnack-card.png'});
      }
    }
    await page.goto(permalink);
    await active.waitFor();
    assert.equal(await inspector.locator('.ins-src.current .location').getAttribute('href'),title);
    await page.keyboard.press('d');
    await inspector.locator('.ins-color').getByText(theme === 'dark' ? '#DE000000' : '#FFFFFFFF').waitFor();
    await active.waitFor();
    await page.keyboard.press('d');
    await inspector.locator('.ins-color').getByText(theme === 'dark' ? '#FFFFFFFF' : '#DE000000').waitFor();
    // Let the theme transition finish before sending input to the live frame.
    if (scheme === 'light') {
      await page.waitForFunction(()=>{
        const stage = document.querySelector('#stage');
        return stage.getAttribute('aria-busy') !== 'true' && stage.dataset.ready === stage.dataset.available;
      });
      await page.keyboard.press('Shift+D');
      const livePoint = await at(text);
      await page.mouse.move(...livePoint);
      await page.mouse.click(...livePoint);
      await page.locator('.running[data-ready=true]:visible').waitFor({timeout:60000});
      await page.keyboard.press('Shift+D');
      await page.mouse.click(...await at(text));
      await page.locator('#ins-body[data-source=live], #ins-body[data-source=recorded]').waitFor();
    }
  }
  const samples = await page.evaluate(async ([clientX,clientY]) => {
    const overlay = document.querySelector('#overlay');
    const timings = [];
    for (let i=0; i<16; i++) {
      await new Promise(requestAnimationFrame);
      const start = performance.now();
      for (const type of ['pointermove','pointerdown','pointerup']) {
        overlay.dispatchEvent(new PointerEvent(type,{clientX,clientY,bubbles:true,pointerId:1}));
      }
      document.querySelector('#ins-body').getBoundingClientRect();
      timings.push(performance.now()-start);
    }
    return timings.sort((a,b)=>a-b);
  },point);
  console.log('Selection with layout (ms)',{median:samples[8],max:samples.at(-1)});
  assert(samples.at(-1)<50);
  if (process.env.C1_RECORDED && app === 'jetsnack' && scheme === 'light') {
    const filter = 'com.example.jetsnack.ui.components.FiltersKt.FilterDisabledPreview.1';
    await page.goto(base+'/jetsnack/?theme=light&mode=dev#/components/'+filter+'?sem=0');
    await inspector.getByText('Off',{exact:true}).waitFor();
    await inspector.getByText(/LinearGradient/).waitFor();
    assert.match(await inspector.innerText(),/JetsnackColors\.brandSecondary/);
    const surface = inspector.getByRole('button',{name:'JetsnackSurface',exact:true});
    if (!await surface.isVisible()) await inspector.locator('.ins-calls summary').click();
    await surface.press('Enter');
    assert.match(await inspector.innerText(),/2dp/);
  }
  assert.deepEqual(errors,[]);
  console.log(app,scheme,title,Math.round(ms)+'ms to selected layer');
  await page.close();
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    for (const example of examples) if (!process.argv[2] || process.argv[2] === example[0]) await check(browser,example);
  } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode = 1; });
