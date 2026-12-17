// Pass a feature URL with both direct captures and live-only tiles.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:process.platform === 'darwin' ? ['--use-angle=metal','--enable-gpu'] : ['--enable-unsafe-swiftshader']});
  try {
    const page = await browser.newPage({viewport:{width:1440,height:900}});
    const errors = [];
    page.on('pageerror', e => errors.push(e.message));
    await page.goto(process.argv[2], {waitUntil:'domcontentloaded'});
    const result = await page.waitForFunction(() => {
      const d = document.querySelector('#stage')?.dataset;
      if (!d?.available) return false;
      const live = !!document.querySelector('#board-surface')?.contentWindow?.boardRenderer?.usingLive;
      const samples = window.handoffSamples ??= [];
      const last = samples.at(-1);
      if (last?.ready !== +d.ready || last.live !== live) samples.push({ready:+d.ready, live});
      return live && d.ready === d.available && +d.recordings === +d.available && samples;
    }, null, {timeout:30000});
    const samples = await result.jsonValue();
    assert.deepEqual(errors, []);
    const firstLive = samples.findIndex(sample => sample.live);
    assert(firstLive > 0 && samples[firstLive-1].ready > 0, 'Expected previews to paint before Compose');
    for (let i=firstLive; i<samples.length; i++) {
      assert(samples[i].ready >= samples[i-1].ready, 'Lost painted previews during handoff: ' + JSON.stringify(samples));
    }
    console.log(samples);
  } finally { await browser.close(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
