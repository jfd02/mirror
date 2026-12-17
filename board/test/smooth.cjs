// BASE is a server hosting the production boards. Use the browser's own
// GPU selection. The slow SwiftShader path is diagnostic only.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const cases = {
  jetsnack: ['app', 'com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp'],
  nowinandroid: ['for-you', 'com.google.samples.apps.nowinandroid.feature.foryou.impl.ForYouScreenKt.ForYouScreenPopulatedFeed.2'],
};

async function measure(browser, app) {
  const [slug, id] = cases[app];
  const page = await browser.newPage({viewport:{width:1440,height:900},
    deviceScaleFactor:Number(process.env.DPR || 1)});
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', m => {
    if (m.text().startsWith('Preview failed')) errors.push(m.text().slice(0,250));
  });
  // Coil's Wasm worker receives already resolved physical pixel sizes.
  await page.addInitScript(() => {
    window.decodedSizes = [];
    // Observe the browser, underneath the Design-only GL adapter. Every
    // link must eventually be checked, never during the linking task.
    const stats = window.shaderStats = {links:0,checks:0,immediate:0,compiles:0,polls:0,uniformScans:0};
    const fresh = new WeakSet();
    const proto = WebGL2RenderingContext.prototype;
    for (const name of ['linkProgram','getProgramParameter','getShaderParameter']) {
      const call = proto[name];
      proto[name] = function(p,key) {
        if (this.canvas instanceof OffscreenCanvas) {
          if (name === 'linkProgram') {
            stats.links++;
            fresh.add(p);
            queueMicrotask(() => fresh.delete(p));
          } else if (key === this.COMPILE_STATUS) stats.compiles++;
          else if (key === this.LINK_STATUS) {
            stats.checks++;
            if (fresh.has(p)) stats.immediate++;
          } else if (key === this.ACTIVE_UNIFORMS) stats.uniformScans++;
          else if (key === 0x91b1) stats.polls++;
        }
        return call.apply(this,arguments);
      };
    }
    const post = Worker.prototype.postMessage;
    Worker.prototype.postMessage = function(message,...args) {
      if (message?.kind === 'decode') window.decodedSizes.push([message.w,message.h]);
      return post.call(this,message,...args);
    };
  });
  await page.goto(process.env.BASE+'/'+app+'/?mode=design#/'+slug+'/'+id);
  await page.waitForFunction(() => {
    const d = document.querySelector('#stage').dataset;
    return d.camera && d.ready === d.available && d.referenceReady === d.references;
  },null,{timeout:90000});
  const [x,y,z] = await page.evaluate(id => {
    const stage = document.querySelector('#stage');
    const [cx,cy,z] = stage.dataset.camera.split(',').map(Number);
    const tile = boardManifest.tiles.find(t => t.key === id);
    const rect = stage.getBoundingClientRect();
    return [rect.x+(tile.x-cx)*z,rect.y+(tile.y-cy)*z,z];
  },id);
  const point = (u,v) => [x+u*z,y+v*z];
  const first = app === 'jetsnack' ? point(100,280) : point(67,724);
  if (!process.env.BASELINE) {
    await page.waitForFunction(() => !!document.querySelector('#board-surface').contentWindow.boardFrames,
      null,{timeout:90000});
    await page.waitForTimeout(500);
    console.log('before hover',await page.evaluate(() => document.querySelector('#board-surface').contentWindow.shaderStats));
  }
  await page.mouse.move(...first);
  await page.waitForFunction(() => document.querySelector('.running[data-ready=true] canvas') !== null,
    null,{timeout:90000});
  await page.waitForTimeout(700);
  const info = await page.evaluate(() => {
    const canvas = document.querySelector('.running[data-ready=true] canvas');
    const gl = document.querySelector('#board-surface').contentWindow.designGpu?.gl || canvas.getContext('webgl2');
    // Query a fresh context. Skiko filters debug extensions on its own GL context.
    const probe = document.createElement('canvas').getContext('webgl2');
    const ext = probe?.getExtension('WEBGL_debug_renderer_info');
    const renderer = ext ? probe.getParameter(ext.UNMASKED_RENDERER_WEBGL) : '';
    probe?.getExtension('WEBGL_lose_context')?.loseContext();
    const dpr = devicePixelRatio;
    // Count submissions from this frame alone. No pixel readbacks or
    // screenshots during a timed interval.
    let draws = 0, copies = 0;
    window.work = () => draws+copies;
    const ctx = gl || canvas.getContext('2d');
    const calls = ['drawArrays','drawElements','drawArraysInstanced','drawElementsInstanced','readPixels'];
    for (const key of gl ? calls : ['putImageData']) {
      const original = ctx[key];
      ctx[key] = function(...args) {
        if (key.startsWith('draw')) draws++; else copies++;
        return original.apply(this,args);
      };
    }
    const tasks = [];
    const observer = new PerformanceObserver(list => {
      for (const t of list.getEntries()) tasks.push([t.startTime,t.duration]);
    });
    observer.observe({type:'longtask'});
    window.arm = (event = "pointerdown") => {
      const intervals = [], submissions = [];
      const startDraws = draws, startCopies = copies;
      window.result = new Promise(resolve => {
        document.addEventListener(event, () => {
          const start = performance.now();
          let last = start, work = startDraws+startCopies;
          function frame() {
            const now = performance.now();
            intervals.push(now-last);
            submissions.push(draws+copies-work);
            work = draws+copies;
            last = now;
            if (now-start < 1500) return requestAnimationFrame(frame);
            setTimeout(() => resolve({
              intervals, submissions,
              tasks:tasks.filter(([t,d])=>t+d>start && t<last).map(([t,d])=>[t-start,d]),
              draws:draws-startDraws, copies:copies-startCopies,
            }),80);
          }
          requestAnimationFrame(frame);
        },{capture:true,once:true});
      });
    };
    return {renderer,gpu:!!gl,dpr,width:canvas.width,height:canvas.height};
  });
  console.log(app,info);
  const decodes = () => page.evaluate(() =>
    document.querySelector('#board-surface').contentWindow.decodedSizes.splice(0));
  const initial = await decodes();
  console.log('prewarmed image sizes',initial);
  assert(Math.abs(info.width - 411*z*info.dpr) <= 1 && Math.abs(info.height - 891*z*info.dpr) <= 1,
    'expected a screen-sized backing buffer');
  const hardware = info.renderer && !/swiftshader|llvmpipe|software|lavapipe/i.test(info.renderer);
  const baseline = !!process.env.BASELINE;
  if (!baseline && app==='jetsnack') {
    assert(initial.some(([w,h])=>Math.abs(Math.min(w,h)-240)<=1),'missing 120 dp thumbnail at 2×');
    assert(initial.every(([w,h])=>Math.max(w,h)<=411*2),'oversized image in feed');
  }
  if (info.renderer && !baseline) assert(info.gpu,'WebGL2 available but live frame used CPU raster');
  const frame = page.locator('.running:visible').first();
  const violations = [];
  async function action(name, gesture) {
    await page.evaluate(event => window.arm(event),name==='zoom' ? 'wheel' : 'pointerdown');
    await gesture();
    const r = await page.evaluate(() => window.result);
    r.decodes = await decodes();
    fs.writeFileSync('out/logs/'+app+'-'+name+(baseline?'-baseline':'')+'.json',JSON.stringify(r));
    const sorted = r.intervals.slice(1).sort((a,b)=>a-b);
    const median = sorted[Math.floor(sorted.length/2)] || Infinity;
    const slowest = Math.max(...sorted);
    const fps = 1000 * r.intervals.length / r.intervals.reduce((n,d)=>n+d,0);
    console.log(name,JSON.stringify({fps:+fps.toFixed(1),frames:r.intervals.length,first:r.intervals[0],
      median,slowest,longTasks:r.tasks,activeFrames:r.submissions.filter(Boolean).length,
      drawCalls:r.draws,rasterCopies:r.copies,decodes:r.decodes}));
    if (name==='back' || name==='return') assert.deepEqual(r.decodes,[],'feed decoded again');
    if (info.gpu) {
      assert.equal(r.copies,0,'GL readback during '+name);
      if (name!=='topic') assert(r.draws>0, 'no GL draw during '+name);
    }
    if (hardware && !baseline && (r.intervals[0] > 50 || median > 17 || slowest > 50 ||
        r.tasks.some(([,duration])=>duration>50) || (name==='scroll' && fps<59))) violations.push(name);
    assert.deepEqual(errors,[]);
    return frame.screenshot({path:'out/logs/'+app+'-'+name+'.png'});
  }
  // A downward drag at the top exercises the first press and list effects
  // without losing the original tap coordinates.
  await action('first-drag', async () => {
    await page.mouse.move(...point(170,510));
    await page.mouse.down();
    await page.mouse.move(...point(170,630),{steps:10});
    await page.mouse.up();
  });
  if (app === 'jetsnack') {
    const detail = await action('cupcake',()=>page.mouse.click(...first));
    const feed = await action('back',()=>page.mouse.click(...point(34,38)));
    assert(!detail.equals(feed),'Back left the same screen');
    const next = await action('donut',()=>page.mouse.click(...point(286,280)));
    assert(!next.equals(feed),'second item did not navigate');
    await action('return',()=>page.mouse.click(...point(34,38)));
  } else {
    // The For You sample supplies an empty onTopicClick. Exercise the
    // actual chip and feed without substituting navigation for that callback.
    await action('topic',()=>page.mouse.click(...first));
  }
  const before = await frame.screenshot();
  const after = await action('scroll', async () => {
    await page.mouse.move(...point(170,650));
    await page.mouse.down();
    await page.mouse.move(...point(170,140),{steps:24});
    await page.mouse.up();
  });
  assert(!before.equals(after),'feed did not scroll');
  if (!baseline) {
    const initialWidth = await page.evaluate(() => {
      const canvas = document.querySelector('.running:not([hidden]) canvas');
      const sizes = [canvas.width];
      new MutationObserver(() => sizes.push(canvas.width)).observe(canvas,{attributes:true,attributeFilter:['width']});
      window.sizes = sizes;
      return canvas.width;
    });
    await action('zoom',() => page.evaluate(async () => {
      const overlay = document.querySelector('#overlay');
      for (let i=0;i<12;i++) {
        overlay.dispatchEvent(new WheelEvent('wheel',{metaKey:true,deltaY:-16,
          clientX:innerWidth/2,clientY:innerHeight/2,cancelable:true}));
        await new Promise(requestAnimationFrame);
      }
    }));
    const sizes = await page.evaluate(() => window.sizes);
    console.log('zoom widths',sizes);
    assert(sizes.at(-1)>initialWidth && sizes.length===2,'live buffer should resize only after wheel settles');
    for (const scale of [1,.44]) {
      await page.evaluate(target => {
        const overlay = document.querySelector('#overlay');
        const z = Number(document.querySelector('#stage').dataset.camera.split(',')[2]);
        overlay.dispatchEvent(new WheelEvent('wheel',{ctrlKey:true,deltaY:100*Math.log(z/target),
          clientX:innerWidth/2,clientY:innerHeight/2,cancelable:true}));
      },scale);
      await page.waitForFunction(target => {
        const c = document.querySelector('.running:not([hidden]) canvas');
        return c && Math.abs(c.width-411*target*devicePixelRatio)<=1 &&
          Math.abs(c.height-891*target*devicePixelRatio)<=1;
      },scale,{timeout:5000});
    }
    await page.waitForTimeout(500);
    const idle = await page.evaluate(() => window.work());
    await page.waitForTimeout(350);
    const extra = await page.evaluate(() => window.work());
    console.log('idle draws',extra-idle);
    if (app==='jetsnack') assert.equal(extra,idle,'static screen kept drawing');
    if (info.gpu) {
      const stats = await page.evaluate(() => document.querySelector('#board-surface').contentWindow.shaderStats);
      console.log('shader checks',stats);
      assert(stats.links>0 && stats.links===stats.checks);
      assert.equal(stats.compiles+stats.immediate+stats.uniformScans,0);
    }
  }
  assert.deepEqual(violations,[],'animation budget exceeded');
  assert.deepEqual(errors,[]);
  await page.close();
}

(async()=>{
  fs.mkdirSync('out/logs',{recursive:true});
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--enable-unsafe-swiftshader']});
  try {
    for (const app of process.argv[2] ? [process.argv[2]] : Object.keys(cases)) await measure(browser,app);
  } finally {await browser.close();}
})().catch(error=>{console.error(error);process.exitCode=1});
