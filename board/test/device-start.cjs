// Q2's first keyboard device change while the opening sheet is prefetching.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

async function check(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900}});
  const cdp = await page.context().newCDPSession(page);
  await cdp.send('Network.enable');
  await cdp.send('Network.emulateNetworkConditions',{offline:false,latency:40,
    downloadThroughput:50e6/8,uploadThroughput:50e6/8});
  await page.goto(process.env.BASE+'/jetsnack/?theme=light&mode=interact#/components');
  const ready = device => page.waitForFunction(device => {
    const d = document.querySelector('#stage').dataset;
    return d.device === device && +d.available && d.ready === d.available &&
      d.references === d.referenceReady && !document.querySelector('.switch-cover,[aria-busy=true]');
  },device);
  await ready('declared');
  const onDemand = await page.evaluate(() => !!boardManifest.onDemandPictures);
  await page.evaluate(() => {
    window.stalls = [];
    new PerformanceObserver(list => {
      for (const task of list.getEntries()) if (task.duration >= 50) stalls.push(task.duration);
    }).observe({type:'longtask'});
  });
  await page.click('#device');
  await page.keyboard.press('Home');
  for (let i=0; i<4; i++) await page.keyboard.press('ArrowDown');
  const start = Date.now();
  await page.keyboard.press('Enter');
  if (onDemand) {
    await page.waitForFunction(() => document.querySelector('.switch-cover') || stage.dataset.device === 'tablet');
  }
  await ready('tablet');
  const elapsed = Date.now()-start;
  await page.waitForTimeout(300);
  const tasks = await page.evaluate(() => stalls);
  console.log('First Tablet switch',elapsed,'ms, long tasks',tasks);
  if (onDemand) {
    assert(await page.evaluate(() => boardManifest.tiles.some(t => t.dynamic && t.screen[0] === 1280)));
    assert(await page.evaluate(() => document.querySelector('#board-surface').contentWindow.boardRenderer.usingLive));
  } else assert.deepEqual(tasks,[]);
  await page.close();
}

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform === 'darwin' ? ['--use-angle=metal','--enable-gpu'] : ['--enable-unsafe-swiftshader']});
  try {
    for (let i=0;i<3;i++) await check(browser);
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
