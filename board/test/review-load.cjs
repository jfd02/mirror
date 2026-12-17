// Exercise the review UI at the server's board limit without Wasm startup,
// network jitter or other components' tasks in the performance measurement.
const assert = require('node:assert/strict');
const { chromium } = require('playwright');
const { readFileSync } = require('node:fs');

async function main() {
  const browser = await chromium.launch({ executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME) });
  try {
    const page = await browser.newPage({viewport:{width:1440,height:900}});
    await page.route('http://localhost/**', route => {
      const path = new URL(route.request().url()).pathname;
      const html = path === '/';
      const body = html ? readFileSync('board/static/index.html','utf8')
        .replace(/<link rel="(?:module)?preload"[^>]*>/g,'').replace(/<script[^]*?<\/script>/g,'') :
        readFileSync('board/static' + path);
      return route.fulfill({body,contentType:html ? 'text/html' : path.endsWith('css') ? 'text/css' : 'application/javascript'});
    });
    await page.goto('http://localhost/');
    const result = await page.evaluate(async () => {
      const { initComments } = await import('./comments.js');
      const state = {online:true, me:{id:'me',name:'Reviewer'}, reviewers:new Map(), reads:new Map(), comments:new Map()};
      const api = initComments({
        overlay:document.querySelector('#overlay'), toScreen:(x,y)=>[x,y],
        feature:()=>'', theme:()=>'light', changed(){}, navigate(){},
      },state,'example',()=>{});
      const wait = () => new Promise(done => requestAnimationFrame(()=>requestAnimationFrame(done)));
      const times = {}, long = [];
      await wait();
      const observer = new PerformanceObserver(list=>long.push(...list.getEntries().map(e=>e.duration)));
      observer.observe({type:'longtask'});
      async function measure(label,action) {
        const start = performance.now();
        action();
        document.body.getBoundingClientRect();
        times[label] = +(performance.now()-start).toFixed(1);
        await wait();
      }
      const count = 1000;
      for (let i=0;i<count;i++) state.comments.set(String(i), {
        id:String(i), authorName:'Reviewer', authorId:'me', createdMs:Date.now()+i,
        body:'Can we adjust the **heading** on the tablet?', x:(i%40)*28, y:40+Math.floor(i/40)*32,
      });
      await measure('snapshot',()=>{api.refresh('snapshot');api.drawPins();});
      for (let i=1; i<10 && document.querySelectorAll('.review-pin').length<count; i++) {
        await measure('pins'+i,()=>api.drawPins());
      }
      const mounted = document.querySelectorAll('.review-pin').length;
      await measure('sidebar',()=>document.querySelector('#comments-toggle').click());
      await measure('redraw',()=>api.drawPins());
      for (const c of state.comments.values()) if(c.id!=='0') c.parentId='0';
      await measure('replies',()=>{api.refresh('snapshot');api.drawPins();});
      await measure('open',()=>document.querySelector('.thread').click());
      await measure('update',()=>api.refresh('comments'));
      await wait();
      observer.disconnect();
      return {count,mounted,times,long};
    });
    console.log(result);
    assert.equal(result.mounted,result.count);
    assert.deepEqual(result.long,[]);
    assert(Math.max(...Object.values(result.times)) < 50);
  } finally { await browser.close(); }
}
main().catch(error=>{ console.error(error);process.exitCode=1; });
