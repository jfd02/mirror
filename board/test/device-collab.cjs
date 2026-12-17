// BASE points to a multi-board Go server with a scratch database.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--enable-unsafe-swiftshader']});
  try {
    const errors = [];
    async function open(device,theme) {
      const page = await browser.newPage({viewport:{width:1440,height:900}});
      page.on('pageerror',e => errors.push(e.message));
      await page.goto(process.env.BASE+'/jetsnack/?device='+device+'&theme='+theme+'#/app');
      await page.waitForFunction(() => stage.dataset.ready === '1' && document.querySelector('.avatar'));
      return page;
    }
    const a = await open('tablet','dark'), b = await open('phone','light');
    await b.waitForFunction(() => document.querySelectorAll('.avatar').length >= 2);
    const point = page => page.evaluate(() => {
      const t = boardManifest.tiles[0], [x,y,z] = stage.dataset.camera.split(',').map(Number);
      return [(t.x-x+t.w*.29)*z,(t.y-y+t.h*.35)*z];
    });
    const [x,y] = await point(a), [bx,by] = await point(b);
    const bounds = await a.locator('#overlay').boundingBox();
    await a.mouse.move(x+bounds.x,y+bounds.y);
    await b.waitForFunction(([x,y]) => {
      const el = document.querySelector('.cursor:not([hidden])');
      if (!el) return false;
      const m = new DOMMatrix(getComputedStyle(el).transform);
      return Math.hypot(m.e-x,m.f-y)<2;
    },[bx,by]);
    // Write a frame pin in one layout. Hit-test its tip in the other.
    await a.click('#comment-mode');
    await a.mouse.click(x+bounds.x,y+bounds.y);
    await a.fill('#draft','Check breakpoint');
    await a.click('#draft-send');
    await b.waitForFunction(()=>document.getElementById('open-count').textContent !== '');
    await b.click('#comment-mode');
    await b.mouse.click(bx+bounds.x+12,by+bounds.y-12);
    await b.getByText('Check breakpoint',{exact:true}).first().waitFor();
    await b.keyboard.press('Escape');
    await b.click('#count');
    await b.locator('[data-follow]').first().click();
    await b.waitForFunction(() => stage.dataset.theme === 'dark' && stage.dataset.device === 'tablet');
    await a.click('#device');
    await a.click('[data-value=foldable]');
    await b.waitForFunction(() => stage.dataset.device === 'foldable' && stage.dataset.ready === '1');
    const [fx,fy] = await point(a);
    await a.click('#comment-mode');
    await a.mouse.click(fx+bounds.x+12,fy+bounds.y-12);
    await a.click('#t-delete');
    for (const [key,value] of [['fontScale','1.3'],['locale','ar-XB']]) {
      await a.click('#'+key);
      await a.click('[data-value="'+value+'"]');
      for (const peer of [a,b]) await peer.waitForFunction(([key,value])=>{
        const params = new URLSearchParams(location.search);
        return params.get(key)===value && stage.dataset.ready==='1' &&
          !document.querySelector('[aria-busy=true],.switch-cover');
      },[key,value],{timeout:60000});
    }
    await b.keyboard.press('Escape');
    await b.goto(process.env.BASE+'/jetsnack/#/app');
    await b.waitForFunction(() => stage.dataset.device === 'foldable');
    assert.equal(new URL(b.url()).searchParams.get('locale'),'ar-XB');
    assert.equal(new URL(b.url()).searchParams.get('fontScale'),'1.3');
    assert.deepEqual(errors,[]);
    console.log('PASS relative cursor and pin, tablet dark link, follow, device change and reload');
  } finally { await browser.close(); }
})().catch(e => { console.error(e); process.exitCode=1; });
