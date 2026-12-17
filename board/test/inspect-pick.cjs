// Run against the multi-app board server, including pinned source indexes.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const base = process.env.BASE || 'http://127.0.0.1:8737';
const shots = 'status/C1-shots/';
const detail = 'com.example.jetsnack.ui.snackdetail.SnackDetailKt.SnackDetailPreview.1';

async function run(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900},colorScheme:'light',
    permissions:['clipboard-read','clipboard-write']});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  await page.addInitScript(()=>{
    if (top!==window) return;
    const proto = CanvasRenderingContext2D.prototype;
    const fill = proto.fillText, stroke = proto.strokeRect;
    proto.fillText = function(text,...args) {
      if (this.canvas.id==='overlay' && text.includes('.kt:')) window.lastTag = text;
      return fill.call(this,text,...args);
    };
    proto.strokeRect = function(...args) {
      if (this.canvas.id==='overlay' && this.strokeStyle==='#9863fa') window.marked = true;
      return stroke.apply(this,args);
    };
  });
  const open = async (app,slug,id,mode='inspect')=>{
    await page.goto(`${base}/${app}/?mode=${mode}&theme=light#/${slug}/${id}`);
    await page.waitForFunction(id=>{
      const d = document.querySelector('#stage')?.dataset;
      return d?.camera && d.ready && d.ready===d.available && d.references===d.referenceReady &&
        window.boardManifest?.tiles.some(t=>t.key===id) && document.querySelector('#ins-body p');
    },id,{timeout:90000});
    assert.equal(new URL(page.url()).searchParams.get('mode'),'inspect');
    return async (a,b)=>page.evaluate(({a,b,id})=>{
      const stage = document.querySelector('#stage');
      const t = boardManifest.tiles.find(t=>t.key===id);
      const [x,y,z] = stage.dataset.camera.split(',').map(Number);
      const rect = stage.getBoundingClientRect();
      window.lastTag = '';
      return [rect.x+(t.x+a-x)*z,rect.y+(t.y+b-y)*z];
    },{a,b,id});
  };
  const panel = page.locator('#inspector');
  const title = page.locator('#ins-title');
  async function select(point,expected) {
    await page.mouse.move(...point);
    await page.waitForFunction(()=>window.lastTag);
    assert.match(await page.evaluate(()=>lastTag),expected);
    await page.mouse.click(...point);
    await panel.locator('.ins-excerpts pre').first().waitFor();
    assert.match(await title.innerText()+' · '+await panel.locator('.ins-src.current .location').textContent(),expected);
  }
  async function icon(point,expected,description) {
    await select(point,expected);
    assert.equal(await panel.locator('.ins-badge').innerText(),'Material 3');
    const rows = await panel.locator('.attribute').allInnerTexts();
    assert(rows.some(s=>s.startsWith('Description') && s.endsWith(description)));
    assert(!rows.some(s=>s.startsWith('Text')));
    assert.doesNotMatch(await panel.innerText(),/Customers also bought|Config|Hash|\bId\b|Cupcake/);
    assert.match(await panel.locator('pre').first().innerText(),/contentDescription =/);
    await panel.locator('.ins-code .ins-copy').first().click();
    const clipboard = await page.evaluate(()=>navigator.clipboard.readText());
    assert(clipboard.trimStart().startsWith('Icon('));
    await page.locator('#copy-link').click();
    assert.match(await page.evaluate(()=>navigator.clipboard.readText()),/mode=inspect#.*\?sem=/);
    await page.locator('#overlay').focus();
  }
  const at = await open('jetsnack','snack-detail',detail,'dev');
  await icon(await at(34,28),/Icon · SnackDetail.kt:272/,'Back');
  assert.doesNotMatch(await panel.innerText(),/Qty|ADD TO CART/);
  await page.locator('#notice').waitFor({state:'hidden'});
  await page.screenshot({path:shots+'back-light.png'});
  await page.keyboard.press('Escape');
  assert.equal(await title.innerText(),'IconButton');
  await page.keyboard.press('Enter');
  assert.equal(await title.innerText(),'Icon');
  await page.keyboard.press('Shift+Enter');
  assert.equal(await title.innerText(),'IconButton');
  await page.keyboard.press('Shift+D');
  assert.equal(new URL(page.url()).searchParams.get('mode'),'interact');
  await page.keyboard.press('i');
  assert.equal(new URL(page.url()).searchParams.get('mode'),'inspect');
  await select(await at(140,828),/Text · Snacks.kt:107/);
  assert.equal(await panel.locator('.dimensions span').nth(1).innerText(),'H 8');
  await select(await at(140,837),/Row · SnackDetail.kt:572/);
  await select(await at(153,860),/Row · SnackDetail.kt:572/);
  await select(await at(210,860),/Text · SnackDetail.kt:589/);
  assert.doesNotMatch(await panel.innerText(),/Customers also bought|Snacks.kt:101/);
  await page.screenshot({path:shots+'cart-bar.png'});
  const cart = await open('jetsnack','home','com.example.jetsnack.ui.home.HomeKt.JetsnackBottomNavPreview');
  await page.emulateMedia({colorScheme:'dark'});
  await icon(await cart(287,28),/Icon · Home.kt:208/,'MY CART');
  if (process.env.C1_VISIBLE) {
    assert.deepEqual(await panel.locator('.dimensions span').allTextContents(),['W 24','H 24','X 275','Y 16']);
    assert.doesNotMatch(await panel.innerText(),/Touch target/);
    await select(await cart(284,20),/Icon · Home.kt:208/);
  }
  const count = await page.evaluate(async ()=>{
    const groups = await (await fetch('features.json')).json();
    let previews = 0, pages = 0;
    for (const group of groups) {
      const results = await Promise.all(group.search.map(async ([id])=>{
        const r = await fetch('trees/'+id+'.json');
        return r.ok && (await r.json()).composables?.some(c=>c.name==='Icon');
      }));
      if (results.some(Boolean)) pages++;
      previews += results.filter(Boolean).length;
    }
    return {previews,pages};
  });
  const usages = panel.locator('.ins-usage');
  assert.equal(await usages.locator('summary').first().innerText(),`Used in ${count.previews} previews on ${count.pages} pages`);
  await usages.locator('summary').first().click();
  await page.waitForFunction(()=>window.marked);
  await usages.locator('button').first().waitFor();
  await page.locator('#notice').waitFor({state:'hidden'});
  await page.screenshot({path:shots+'cart-dark.png'});
  await usages.locator('details summary').filter({hasText:'Snack Detail'}).click();
  await usages.locator('details').filter({hasText:'Snack Detail'}).locator('button').first().click();
  await page.waitForFunction(()=>boardManifest.feature==='snack-detail');
  console.log('PASS back, cart, keyboard, bottom bar, usage navigation and highlights',count);

  const iconAt = await open('element-x','appicon-element','io.element.android.appicon.element.IconPreviewKt.MonochromeIconPreview');
  await select(await iconAt(54,54),/Image · IconPreview.kt:62/);
  assert.doesNotMatch(await panel.innerText(),/#FF2F3133/);
  await page.keyboard.press('Escape');
  await panel.getByText(/Hardcoded #FF2F3133 · No theme color match/).waitFor();
  await page.mouse.move(10,10);
  await page.screenshot({path:shots+'off-theme.png'});

  // Exercise the clipped side of a scrolled child independently of the bar.
  // Only the response to this browser is replaced. The app and render stay intact.
  await page.route('**/trees/*SnackDetailPreview.1.json*',async route=>{
    const response = await route.fetch();
    const tree = await response.json();
    const file = 'List.kt';
    tree.composables = [
      {name:'Box',bounds:[0,0,...tree.size],file,line:1,order:0},
      {name:'LazyColumn',bounds:[0,80,300,240],parent:0,file,line:2,order:1},
      {name:'Text',bounds:[20,60,200,50],clip:[20,80,200,30],parent:1,file,line:3,order:2},
    ];
    tree.semantics = [{text:'Scrolled item',owner:2,bounds:[20,80,200,30]}];
    await route.fulfill({response,json:tree});
  });
  const clipped = await open('jetsnack','snack-detail',detail);
  for (const [y,name] of [[90,'Text'],[70,'Box']]) {
    const point = await clipped(60,y);
    await page.mouse.move(...point);
    await page.waitForFunction(()=>window.lastTag);
    assert((await page.evaluate(()=>lastTag)).startsWith(name+' ·'));
    await page.mouse.click(...point);
    assert.equal(await title.innerText(),name);
    if (name==='Text') assert.equal(await panel.locator('.dimensions span').nth(1).innerText(),'H 30');
  }
  assert.deepEqual(errors,[]);
  console.log('PASS Element X hardcoded fill, scrolled item clipped at viewport');
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try { await run(browser); } finally { await browser.close(); }
})().catch(e=>{console.error(e);process.exitCode=1;});
