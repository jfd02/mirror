// Verify the generated loader against the original Android ICU and Minikin
// region. Exercise the real Wasm memory and the production HTTP transport.
const {chromium} = require('playwright');
const assert = require('node:assert/strict');

(async () => {
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist']});
  try {
    const page = await browser.newPage();
    await page.goto(process.env.BASE+'/jetsnack/#/app');
    await page.waitForFunction(()=>document.querySelector('#board-surface')?.contentWindow.boardFrames);
    const result = await page.evaluate(async () => {
      const view = document.querySelector('#board-surface').contentWindow;
      const api = await view.__canvasReplaySkiko;
      const text = '中文 ไทย မြန်မာ ລາວ ខ្មែរ';
      const address = api.at_alloc(2*text.length);
      try {
        // A null builder exercises the lookup without constructing a paragraph.
        const check = (sample,hyphenate) => {
          const input = new Uint16Array(view.__canvasSkikoMemory(),address,sample.length);
          for (let i=0;i<sample.length;i++) input[i] = sample.charCodeAt(i);
          api.at_measured_build(0,0,address,sample.length,hyphenate,0,0,0);
        };
        const requests = () => view.performance.getEntriesByType('resource')
          .filter(e=>e.initiatorType==='xmlhttprequest' && e.name.endsWith('.bin')).length;
        check('Cupcake 🧁',0);
        const before = requests();
        check(text,1);
        const tables = new Uint8Array(view.__canvasSkikoMemory(),127040+1024,6140524);
        const digest = await crypto.subtle.digest('SHA-256',tables);
        return {before,after:requests(),hash:Array.from(new Uint8Array(digest),n=>n.toString(16).padStart(2,'0')).join('')};
      } finally { api.at_free(address); }
    });
    assert.equal(result.before,0);
    assert.equal(result.after,6);
    assert.equal(result.hash,'a2c3ad74646e4d7afb7158ff45fec7586f7d6085519aa091445f24c81718f41f');
    console.log('PASS complete Android text tables');
  } finally { await browser.close(); }
})().catch(error=>{ console.error(error); process.exitCode = 1; });
