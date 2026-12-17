// Use a fresh comments database. Check the tip and the open dialog, including
// a thread link opened in another browser with no layout or tree cache.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

const id = 'com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp';
const ready = p => p.waitForFunction(() => stage.dataset.ready === '1' &&
  !document.querySelector('.switch-cover,[aria-busy=true]') && document.querySelector('.avatar'));

async function check(page, rtl) {
  await page.waitForFunction(({id,rtl}) => {
    const pin = document.querySelector('.review-pin:not([data-id=draft])')?.getBoundingClientRect();
    if (!pin) return false;
    const [x,y,z] = stage.dataset.camera.split(',').map(Number);
    const r = stage.getBoundingClientRect(), tile = boardManifest.tiles.find(t => t.key === id);
    const [l,t,w,h] = window.titleBounds;
    const cx = r.left + (tile.x + (rtl ? tile.w-l-w/2 : l+w/2) - x)*z;
    const cy = r.top + (tile.y+t+h/2-y)*z;
    return Math.hypot(pin.x-cx,pin.bottom-cy) < 2;
  }, {id,rtl});
  const pin = await page.locator('.review-pin:not([data-id=draft])').boundingBox();
  const dialog = await page.locator('#popover').boundingBox();
  assert(dialog && Math.abs(dialog.y+36-pin.y-32)<2,'open thread lost its vertical anchor');
  assert(Math.min(Math.abs(dialog.x-pin.x),Math.abs(dialog.x+dialog.width-pin.x))<150,
    'open thread lost its horizontal anchor');
}

(async () => {
  const browser = await chromium.launch({ executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform === 'darwin' ? ['--use-angle=metal','--enable-gpu'] : ['--enable-unsafe-swiftshader'] });
  try {
    const p = await browser.newPage({viewport:{width:1440,height:900},permissions:['clipboard-read','clipboard-write']});
    await p.goto(process.env.BASE+'/jetsnack/?theme=light&mode=interact#/app/'+id);
    await ready(p);
    const bounds = await p.evaluate(async id => {
      const tree = await (await fetch('trees/'+id+'.json')).json();
      return window.titleBounds = tree.semantics.find(s => s.text === 'Cupcake').bounds;
    },id);
    const point = await p.evaluate(([l,t,w,h]) => {
      const [x,y,z] = stage.dataset.camera.split(',').map(Number);
      const r = stage.getBoundingClientRect(), tile = boardManifest.tiles[0];
      return [r.left+(tile.x+l+w/2-x)*z,r.top+(tile.y+t+h/2-y)*z];
    },bounds);
    await p.keyboard.press('c');
    await p.mouse.click(...point);
    await p.fill('#draft','Cupcake title spacing');
    await p.keyboard.press('Control+Enter');
    await p.click('.review-pin:not([data-id=draft])');
    await check(p,false);
    for (const locale of ['ar-XB','declared']) {
      await p.click('#locale');
      await p.click('[data-value="'+locale+'"]');
      await ready(p);
      await check(p,locale === 'ar-XB');
      if (locale === 'ar-XB') {
        await p.click('#t-copy');
        await p.locator('#notice:text-is("Link copied")').waitFor();
        const link = await p.evaluate(() => navigator.clipboard.readText());
        assert.equal(new URL(link).searchParams.get('locale'),locale);
        const peer = await browser.newPage({viewport:{width:1920,height:1080}});
        await peer.goto(link);
        await ready(peer);
        await peer.locator('#messages').getByText('Cupcake title spacing').waitFor();
        await peer.evaluate(bounds => window.titleBounds = bounds,bounds);
        await check(peer,true);
        await peer.close();
      }
    }
    console.log('PASS title pin, open thread, RTL recipient and return to declared');
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
