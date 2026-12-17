// BASE points to production boards on the Go server. Exercise ordinary
// Interact mode with its background Compose preparation left enabled.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const { largestPage } = require('./pages.cjs');

async function exercise(browser, app, pages) {
  const page = await browser.newPage({viewport:{width:1920,height:1080}, colorScheme:'light'});
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  const cdp = await page.context().newCDPSession(page);
  await cdp.send('Network.enable');
  await cdp.send('Network.emulateNetworkConditions', {offline:false,latency:40,
    downloadThroughput:50e6/8,uploadThroughput:50e6/8});
  const base = process.env.BASE+'/'+app+'/';
  const start = await largestPage(page.request, base);
  await page.goto(base+'?theme=light#/'+start.slug, {waitUntil:'domcontentloaded'});
  async function settled(slug) {
    await page.waitForFunction(slug => {
      const stage = document.querySelector('#stage'), d = stage.dataset;
      return d.feature === slug && +d.available + +d.references > 0 &&
        d.ready === d.available && d.referenceReady === d.references && !stage.hasAttribute('aria-busy');
    },slug,{timeout:30000});
  }
  await settled(start.slug);
  console.log(app, 'start', start.slug, start.count, 'previews');
  if (pages[0] === start.slug) {
    await page.goto(base+'?theme=light#/'+pages.at(-1));
    await settled(pages.at(-1));
  }
  await page.evaluate(() => {
    const stage = document.querySelector('#stage');
    window.addEventListener('click', e => {
      if (!e.target.closest('[data-feature]')) return;
      const start = performance.now();
      requestAnimationFrame(() => {
        window.feedback = stage.getAttribute('aria-busy');
        const follow = () => {
          if (stage.hasAttribute('aria-busy')) requestAnimationFrame(follow);
          else window.duration = performance.now()-start;
        };
        follow();
      });
    },true);
  });
  for (const slug of pages) {
    await page.evaluate(() => { window.feedback = window.duration = null; });
    await page.locator('#feature-list [data-feature="'+slug+'"]').click();
    await settled(slug);
    await page.waitForFunction(() => window.duration != null);
    const result = await page.evaluate(() => ({
      feedback:window.feedback, elapsed:Math.round(window.duration),
      fallback:document.querySelector('#board-surface').contentWindow.boardRenderer?.usingLive,
      count:+document.querySelector('#stage').dataset.ready,
      direct:Object.keys(window.boardManifest.direct).length,
    }));
    console.log(app,slug,result);
    assert.equal(result.feedback,'true');
    assert(!result.fallback);
    if (['bookmarks','for-you','home'].includes(slug)) assert(result.direct > 0);
    if (slug === 'home') assert.equal(result.count,18);
    assert(result.elapsed < 1000,slug+' took '+result.elapsed+'ms');
    await page.waitForTimeout(450);
  }
  if (app === 'nowinandroid') {
    // Zoom to the phone, then revisit each theme with its image decoded.
    const id = await page.evaluate(() => Object.keys(boardManifest.direct)
      .find(id => id.endsWith('ForYouScreenPopulatedFeed.2')));
    assert(id);
    await page.goto(base+'?theme=light#/for-you/'+id);
    await page.waitForFunction(() => +(document.querySelector("#stage").dataset.zoom || "0%").slice(0,-1) > 50);
    await settled('for-you');
    for (const [i,theme] of ['dark','light','dark'].entries()) {
      const elapsed = await page.evaluate(async theme => {
        const stage = document.querySelector('#stage');
        const start = performance.now();
        document.querySelector('#mode [data-theme='+theme+']').click();
        if (!stage.hasAttribute('aria-busy')) throw Error('No theme feedback');
        do { await new Promise(requestAnimationFrame); }
        while (stage.dataset.theme !== theme || stage.hasAttribute('aria-busy'));
        return Math.round(performance.now()-start);
      },theme);
      console.log('Phone theme',theme,elapsed);
      if (i) assert(elapsed < 300,'Warm switch took '+elapsed+'ms');
    }
  }
  assert.deepEqual(errors,[]);
  await page.close();
}

(async()=>{
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform==='darwin'?['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']:['--disable-gpu','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    await exercise(browser,'nowinandroid',['design-system','bookmarks','for-you']);
    await exercise(browser,'jetsnack',['app','components','home']);
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
