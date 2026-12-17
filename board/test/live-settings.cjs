// Exercise settings that do not have prebuilt pictures. Use the actual
// presented pixels and measured bounds, including the retained Design scene.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {PNG} = require('pngjs');

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--enable-unsafe-swiftshader']});
  try {
    const page = await browser.newPage({viewport:{width:1440,height:900},colorScheme:'dark'});
    const errors = [];
    page.on('pageerror',e=>errors.push(e.message));
    await page.goto(process.env.BASE+'/jetsnack/?device=phone&theme=light#/app');
    const settled = () => page.waitForFunction(()=>{
      const d = stage.dataset;
      return d.ready==='1' && !document.querySelector('.switch-cover,[aria-busy=true]');
    },null,{timeout:90000});
    await settled();
    const choose = async (key,value) => {
      await page.click('#'+key);
      const start = Date.now();
      await page.click('[data-value="'+value+'"]');
      await settled();
      console.log(key,value,Date.now()-start,'ms');
      assert.equal(new URL(page.url()).searchParams.get(key),value);
    };
    const sample = async () => {
      const clip = await page.evaluate(()=>{
        const rect = stage.getBoundingClientRect();
        const [x,y,z] = stage.dataset.camera.split(',').map(Number);
        const t = boardManifest.tiles[0];
        return {x:rect.left+(t.x-x)*z,y:rect.top+(t.y-y)*z,width:t.w*z,height:t.h*z};
      });
      const image = PNG.sync.read(await page.screenshot({clip}));
      const words = new Uint32Array(image.data.buffer,image.data.byteOffset,image.width*image.height);
      assert(new Set(words).size>50,'empty app');
      return words;
    };
    const differs = (a,b) => a.filter((v,i)=>v!==b[i]).length/a.length;
    const initial = await sample();
    for (const font of ['1.3','1.5','2.0']) {
      await choose('fontScale',font);
      assert(differs(initial,await sample())>.02,'font scale had no effect');
    }
    await choose('fontScale','1.0');
    await choose('locale','en-XA');
    const expanded = await sample();
    await choose('locale','ar-XB');
    const rtl = await sample();
    assert(differs(expanded,rtl)>.05,'RTL did not mirror layout');
    if (process.env.SHOTS) await page.screenshot({path:'status/C4-shots/rtl.png'});
    await page.goto(process.env.BASE+'/jetsnack/#/app');
    await settled();
    assert.equal(new URL(page.url()).searchParams.get('locale'),'ar-XB');
    await choose('locale','declared');
    assert.deepEqual(errors,[]);
  } finally {await browser.close();}
})().catch(e=>{ console.error(e);process.exitCode=1; });
