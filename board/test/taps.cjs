// Probe each clickable semantic node once on the default board theme.
// Each tap starts from a new composition, including multiple targets on a frame.
const {chromium} = require('playwright');
const fs = require('node:fs');
const app = process.argv[2];
const dir = 'out/' + app + '/board/';
const pages = JSON.parse(fs.readFileSync(dir+'features.json'));
const frames = [];
let total = 0, clickable = 0;
for (const {slug} of pages) {
  const manifest = JSON.parse(fs.readFileSync(`${dir}features/${slug}.json`));
  const live = new Set(manifest.live);
  total += manifest.tiles.length;
  for (const tile of manifest.tiles) {
    const id = tile.variants.light || tile.variants.dark;
    const path = dir+'trees/'+id+'.json';
    if (!fs.existsSync(path)) continue;
    const nodes = (JSON.parse(fs.readFileSync(path)).semantics || []).filter(s => s.click).map(s => s.bounds);
    if (!nodes.length) continue;
    clickable++;
    if (live.has(id) && !manifest.recordingErrors[id]) frames.push({id,nodes});
  }
}

async function probe(batch) {
  const results = [], {boardFrames:api} = window;
  const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
  const roots = new Map(), errors = new Map();
  window.framePainted = (_,id,root) => roots.set(id,root);
  window.frameError = (_,id,reason) => errors.set(id,reason);
  function pixels(id) {
    const canvas = roots.get(id)?.querySelector('canvas');
    if (!canvas?.width || !canvas.height) return;
    const ctx = document.createElement('canvas').getContext('2d',{willReadFrequently:true});
    ctx.canvas.width = canvas.width;
    ctx.canvas.height = canvas.height;
    ctx.drawImage(canvas,0,0);
    return new Uint32Array(ctx.getImageData(0,0,canvas.width,canvas.height).data.buffer);
  }
  const queue = [...batch];
  const workers = Array.from({length:6}, async () => {
    for (let frame; (frame = queue.shift()); ) {
      const {id,nodes} = frame;
      const row = {id, nodes:nodes.length, taps:0, changed:0, errors:0};
      for (const [x,y,w,h] of nodes) {
        try {
          roots.delete(id);
          errors.delete(id);
          api.prepare(id,false,0,0,0.5);
          const start = performance.now();
          while (!roots.has(id) && !errors.has(id) && performance.now()-start < 4000) await delay(16);
          await delay(100);
          const early = pixels(id);
          if (!early) throw Error(errors.get(id) || 'no draw');
          await delay(90);
          const before = pixels(id);
          for (const event of ['pointerdown','pointerup']) api.pointer(id,event,x+w/2,y+h/2);
          row.taps++;
          await delay(420);
          let after = pixels(id);
          await delay(90);
          let last = pixels(id);
          // An expensive composition can take several frames to settle.
          for (let n=0; n<3 && last && after?.some((color,i) => last[i] !== color); n++) {
            after = last;
            await delay(130);
            last = pixels(id);
          }
          if (errors.has(id) || !last) throw Error(errors.get(id) || 'no result');
          // Only count changes that persist and were stable before the tap.
          if ((early.length === before.length && after.length === last.length && before.length !== last.length) ||
              before.some((color,i) => color === early[i] && color !== after[i] && after[i] === last[i])) row.changed++;
        } catch (error) {
          row.errors++;
          row.reason = String(error).slice(0,160);
        } finally { api.drop(id); }
      }
      results.push(row);
    }
  });
  await Promise.all(workers);
  return results;
}

(async () => {
  const path = 'out/logs/tap-results-'+app+'.json';
  fs.mkdirSync('out/logs',{recursive:true});
  const rows = process.env.PROBE_RESUME && fs.existsSync(path) ? JSON.parse(fs.readFileSync(path)) : [];
  const seen = new Set(rows.map(row => row.id));
  const remaining = frames.filter(frame => !seen.has(frame.id));
  const browser = await chromium.launch({executablePath:(process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args:['--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    // Recreate the app periodically to bound native caches across a large scan.
    remaining.sort((a,b) => b.nodes.length - a.nodes.length);
    for (let i=0; i<remaining.length; i+=48) {
      const page = await browser.newPage();
      await page.goto(process.env.BASE+'/'+app+'/live/index.html?board=1&images=proxy');
      await page.waitForFunction(() => !!window.boardFrames,null,{timeout:90000});
      rows.push(...await page.evaluate(probe,remaining.slice(i,i+48)));
      fs.writeFileSync(path,JSON.stringify(rows));
      console.log(app,rows.length,'of',frames.length,'frames');
      await page.close();
    }
    const sum = field => rows.reduce((n,row) => n + row[field],0);
    console.log(JSON.stringify({app,total,clickable,eligible:frames.length,
      nodes:sum('nodes'),taps:sum('taps'),errors:sum('errors'),changed:rows.filter(r=>r.changed).length}));
  } finally {await browser.close();}
})().catch(e=>{ console.error(e); process.exitCode = 1; });
