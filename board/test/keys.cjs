// Run against the Jetsnack production board on BASE.
const {chromium} = require('playwright');
const assert = require('node:assert/strict');

const keys = ['Enter','Escape','ArrowLeft','ArrowRight','ArrowUp','ArrowDown','Backspace','a','7','Tab'];
const expected = keys.flatMap(key => ['keydown '+key,'keyup '+key]);

async function check(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await page.goto(process.env.BASE+'/jetsnack/?mode=design#/app/com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp');
  await page.waitForFunction(() => {
    const d = document.querySelector('#stage').dataset;
    return d.camera && d.ready === d.available && d.ready !== '0';
  },null,{timeout:90000});

  // Observe the actual browser events, including both sides of Enter.
  await page.evaluate(() => {
    window.events = [];
    window.forwarded = [];
    for (const type of ['keydown','keyup']) {
      window.addEventListener(type,e=>window.events.push(type+' '+e.key),true);
    }
  });
  async function exercise(context, live) {
    await page.locator('#overlay').focus();
    await page.evaluate(() => { window.events.length = window.forwarded.length = 0; });
    for (const key of keys) await page.keyboard.press(key);
    const result = await page.evaluate(() => ({events:window.events,forwarded:window.forwarded}));
    assert.deepEqual(result.events,expected,context+' browser events');
    assert.deepEqual(result.forwarded,live ? expected : [],context+' preview input');
    assert.deepEqual(errors,[],context+' page errors');
    console.log('PASS',context,keys.length,'keys');
  }

  await exercise('untouched board',false);
  assert.equal(await page.locator('.running:visible').count(),0);
  const cupcake = await page.evaluate(() => {
    const stage = document.querySelector('#stage');
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t => t.method === 'JetsnackApp');
    const rect = stage.getBoundingClientRect();
    return [rect.left+(t.x+100-x)*z,rect.top+(t.y+280-y)*z];
  });
  await page.mouse.move(...cupcake);
  await page.waitForFunction(() => document.querySelector('.running[data-ready=true] canvas') != null,
    null,{timeout:90000});
  await page.evaluate(() => {
    const api = document.querySelector('#board-surface').contentWindow.boardFrames;
    const send = api.key;
    api.key = (id,event) => {
      window.forwarded.push(event.type+' '+event.key);
      return send(id,event);
    };
  });
  await page.mouse.click(...cupcake);
  await page.locator('.restore:visible').waitFor();
  await page.waitForTimeout(1500);
  await exercise('Design after Cupcake tap',true);

  // Retain the touched scene so an accidental Dev dispatch is observable.
  await page.locator('[data-workspace=dev]').click();
  await page.locator('[data-workspace=dev][aria-pressed=true]').waitFor();
  await page.mouse.move(...cupcake);
  await exercise('Dev canvas',false);
  await page.close();
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--enable-unsafe-swiftshader']});
  try { await check(browser); } finally { await browser.close(); }
})().catch(e=>{ console.error(e); process.exitCode=1; });
