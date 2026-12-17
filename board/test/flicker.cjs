// node board/test/flicker.cjs http://localhost:8737/jetsnack/ [output directory]
// Five fresh launches sample different frame alignments. ANALYZE=1 reads one saved run.
// STEP=1 collects display buffers on a controlled 16 ms Compose clock.
const {chromium} = require('playwright');
const {PNG} = require('pngjs');
const fs = require('node:fs');
const assert = require('node:assert/strict');
const [url,root='out/logs/flicker',reference] = process.argv.slice(2);
let output = root;
const step = !!process.env.STEP;
const app = 'com.example.jetsnack.ui.JetsnackAppKt.JetsnackApp';
const file = i => output+'/f'+String(i).padStart(3,'0')+'.png';

async function capture(browser) {
  const page = await browser.newPage({viewport:{width:1440,height:900},deviceScaleFactor:step ? 2 : 1});
  const errors = [];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('console',m=>{if (/failed|error/i.test(m.text())) console.log(m.text().slice(0,160));});
  const board = new URL(url);
  board.searchParams.set('mode','design');
  board.searchParams.set('theme','light');
  board.hash = step ? '/app/'+app : '/app';
  await page.goto(board.href);
  // This probe measures navigation in a warm runtime without pre-hovering.
  await page.waitForFunction(() => +document.querySelector('#stage')?.dataset.ready);
  await page.evaluate(() => document.querySelector('#board-surface').contentWindow.boardRenderer.warm());
  await page.waitForFunction(() => {
    const s = document.querySelector('#stage').dataset;
    return +s.ready && s.ready===s.available && document.querySelector('#board-surface').contentWindow.boardFrames;
  },null,{timeout:60000});
  if (step) await page.keyboard.press('1');
  await page.waitForTimeout(1000);
  const bounds = await page.evaluate(() => {
    const s = document.querySelector('#stage');
    const [cx,cy,z] = s.dataset.camera.split(',').map(Number);
    const t = boardManifest.tiles.find(t=>t.method==='JetsnackApp');
    const r = s.getBoundingClientRect();
    return {x:r.x+(t.x-cx)*z,y:r.y+(t.y-cy)*z,z};
  });
  console.log('App',bounds);
  const x = bounds.x+100*bounds.z, y = bounds.y+280*bounds.z;
  const times = [];
  if (step || process.env.HOVER) {
    await page.mouse.move(x,y);
    await page.waitForSelector('.running[data-ready=true] canvas',{state:'attached'});
    await page.waitForTimeout(700);
  }
  if (step) {
    await page.evaluate(() => {
      const win = document.querySelector('#board-surface').contentWindow;
      const canvas = document.querySelector('.running canvas');
      const bitmap = canvas.getContext('bitmaprenderer');
      const transfer = bitmap.transferFromImageBitmap.bind(bitmap);
      const raf = win.requestAnimationFrame.bind(win);
      const start = win.performance.now();
      const frames = window.framesCaptured = [];
      win.requestAnimationFrame = callback => raf(() => callback(start+16*(frames.length+1)));
      bitmap.transferFromImageBitmap = image => {
        transfer(image);
        if (frames.length>=80) return;
        const copy = document.createElement('canvas');
        copy.width = canvas.width;
        copy.height = Math.round(280*canvas.width/411);
        copy.getContext('2d').drawImage(canvas,0,0);
        frames.push(copy.toDataURL().split(',')[1]);
      };
    });
    await page.mouse.click(x,y);
    await page.waitForFunction(()=>framesCaptured.length===80,null,{timeout:90000});
    for (let i=0;i<80;i++) {
      fs.writeFileSync(file(i),Buffer.from(await page.evaluate(i=>framesCaptured[i],i),'base64'));
      times.push(16*(i+1));
    }
  } else {
    const cdp = await page.context().newCDPSession(page);
    const frames = [];
    cdp.on('Page.screencastFrame',f=>{
      cdp.send('Page.screencastFrameAck',{sessionId:f.sessionId}).catch(()=>{});
      frames.push(f.data);
      times.push(f.metadata.timestamp*1000);
    });
    await cdp.send('Page.startScreencast',{format:'png',everyNthFrame:1});
    await page.waitForTimeout(300);
    const start = await page.evaluate(()=>Date.now());
    await page.mouse.click(x,y);
    await page.waitForTimeout(3800);
    await cdp.send('Page.stopScreencast');
    cdp.removeAllListeners('Page.screencastFrame');
    frames.forEach((data,i)=>{
      fs.writeFileSync(file(i),Buffer.from(data,'base64'));
      times[i] = Math.round(times[i]-start);
    });
  }
  assert.deepEqual(errors,[]);
  await page.close();
  fs.writeFileSync(output+'/frames.json',JSON.stringify({times,bounds,step}));
}

function analyze() {
  const {times,bounds,step} = JSON.parse(fs.readFileSync(output+'/frames.json'));
  const samples = times.map((time,i)=>{
    const png = PNG.sync.read(fs.readFileSync(file(i)));
    const {x,y,z} = step ? {x:0,y:0,z:png.width/411} : bounds;
    function mean(u,v,channel) {
      let sum=0;
      for (let dy=-2;dy<=2;dy++) for (let dx=-2;dx<=2;dx++) {
        sum+=png.data[4*((Math.round(y+v*z)+dy)*png.width+Math.round(x+u*z)+dx)+channel];
      }
      return Math.round(sum/25);
    }
    const row = [65,100,160,220,300,360].map(u=>mean(u,30,0));
    const col = [65,85,110,140,180,220].map(v=>mean(15,v,1));
    // At fit zoom the shared layer crosses this 5 px strip in a
    // fraction of a frame. A partially covered top row can move the
    // average by 12 levels while every interior pixel stays steady.
    // Check for the blue header immediately above the sampling strip.
    const guard = 4*((Math.round(y+30*z)-3)*png.width+Math.round(x+100*z));
    const covered = png.data[guard+2]-png.data[guard]>64;
    // The outgoing destination becomes transparent on Android. Report a
    // prolonged hold on the clear color separately from the gradient test.
    let clear = 0;
    if (!step && time >= 0) {
      for (let v=5;v<891;v+=10) for (let u=5;u<411;u+=10) {
        const k = 4*((Math.round(y+v*z))*png.width+Math.round(x+u*z));
        if (png.data[k]===237 && png.data[k+1]===237 && png.data[k+2]===240) clear++;
      }
    }
    return {time,row,col,covered,clear:clear/(89*41)};
  });
  fs.writeFileSync(output+'/samples.json',JSON.stringify(samples));
  for (const [i,r] of samples.entries()) console.log(i,r.time,r.row.join(','),r.col.join(','));
  // Only compare the exposed gradient. Until the expanding header covers
  // the row, the sample points belong to the outgoing feed or controls.
  // Start each measurement independently so the leading edge of the
  // row never hides a jump in the column. Once covered, check every frame.
  function check(key,first) {
    assert(first>=0 && samples.length-first>=4,'detail gradient never appeared');
    let worst = 0;
    for (let i=first+1;i<samples.length;i++) {
      const prev=samples[i-1], next=samples[i];
      const delta = Math.max(...next[key].map((v,j)=>Math.abs(v-prev[key][j])));
      // The app deliberately moves the gradient at 20 dp/s. Allow the drift
      // when the compositor drops frames, as well as verify's channel tolerance.
      const limit = 8 + Math.ceil((next.time-prev.time)*0.02);
      assert(delta<=limit,'gradient '+key+' jumped '+delta+' at frame '+i+' ('+next.time+' ms)');
      worst=Math.max(worst,delta);
    }
    console.log(key,'first covered frame',first,'max change',worst);
  }
  const header = samples.findIndex(s=>s.row.every(v=>v>=100 && v<=160) && s.col[0]<190);
  check('col',header);
  check('row',samples.findIndex((s,i)=>i>=header && s.covered));
  if (!step) {
    const gaps = samples.slice(0,-1).map((s,i) => s.clear > .7 ? times[i+1]-s.time : 0);
    console.log('Longest mostly empty compositor sample (ms)', Math.max(...gaps));
  }
  if (step && reference) compare(times);
}

function compare(times) {
  // The reference renderer shows placeholder photos. The two exposed bands
  // stay clear of the photo, the back button and the rounded card corners.
  for (const [i,time] of times.entries()) {
    const ref = reference+'/transition/'+app+'/frame-'+String(time).padStart(4,'0')+'.png';
    const android = PNG.sync.read(fs.readFileSync(ref));
    const live = PNG.sync.read(fs.readFileSync(file(i)));
    assert.equal(live.width,android.width);
    let pixels=0, different=0;
    for (let y=120;y<365;y++) for (const left of [10,738]) for (let x=left;x<left+74;x++) {
      const p = (y*live.width+x)*4;
      // The outgoing feed fades over a transparent Android window. The
      // browser composites it over the board. Compare the opaque incoming
      // header wherever it is present, including the moving leading edge.
      if (time<=32 || android.data[p+3]!==255) continue;
      pixels++;
      for (let c=0;c<4;c++) if (Math.abs(live.data[p+c]-android.data[p+c])>8) {
        different++;
        break;
      }
    }
    const ratio=pixels ? different/pixels : 0;
    console.log('JVM',time,different,pixels,ratio.toFixed(5));
    if (time>=256) assert.equal(pixels,36260,'expected both bands to be covered');
    assert(ratio<=0.005,'gradient differs from Android at '+time+'ms');
  }
}

(async()=>{
  if (process.env.ANALYZE) return analyze();
  // Hit different alignments with the display clock. A new page gives
  // each tap its own Compose scene and cold WebGL program cache.
  const runs = step ? 1 : 5;
  const failures = [];
  for (let i=1;i<=runs;i++) {
    output = i===1 ? root : root+'/run-'+i;
    fs.mkdirSync(output,{recursive:true});
    const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
      args:process.platform==='darwin' ? ['--use-angle=metal','--enable-gpu','--ignore-gpu-blocklist'] :
        ['--enable-unsafe-swiftshader']});
    try {
      await capture(browser);
      analyze();
      console.log('PASS',output);
    } catch (e) {
      console.error(output,e);
      failures.push(output);
    } finally { await browser.close(); }
  }
  assert.deepEqual(failures,[],'failed flicker captures: '+failures.join(', '));
})().catch(e=>{console.error(e);process.exitCode=1});
