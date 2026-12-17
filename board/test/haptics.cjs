// Build the platform probe board with mirror board <fixture config> --development.
const assert = require('node:assert/strict');
const {chromium} = require('playwright');
const {createServer} = require('node:http');
const {once} = require('node:events');
const {createReadStream, readFileSync, statSync} = require('node:fs');
const {extname, resolve, sep} = require('node:path');

const root = resolve(process.argv[2] || 'out/platform-contract-probes/board');
const types = {'.html':'text/html', '.js':'text/javascript', '.mjs':'text/javascript',
  '.json':'application/json', '.css':'text/css', '.wasm':'application/wasm', '.png':'image/png'};

function fixturePage() {
  const catalog = JSON.parse(readFileSync(resolve(root, 'features.json'), 'utf8'));
  for (const {slug} of catalog) {
    const manifest = JSON.parse(readFileSync(resolve(root, 'features', slug + '.json'), 'utf8'));
    const tile = manifest.tiles.find(tile => tile.method === 'HapticEvents');
    if (tile) return {slug, id:tile.variants.light || Object.values(tile.variants)[0]};
  }
  throw Error('HapticEvents fixture is missing from the board');
}

async function main() {
  const {slug,id} = fixturePage();
  const server = createServer((req,res) => {
    const pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
    const path = resolve(root, '.' + (pathname.endsWith('/') ? pathname + 'index.html' : pathname));
    if (!path.startsWith(root + sep) || !statSync(path, {throwIfNoEntry:false})?.isFile()) {
      return res.writeHead(404).end();
    }
    res.setHeader('content-type', types[extname(path)] || 'application/octet-stream');
    createReadStream(path).pipe(res);
  });
  const browser = await chromium.launch({
    executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME) || (process.platform === 'darwin'
      ? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
      : undefined),
    args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'],
  });
  try {
    server.listen(0, '127.0.0.1');
    await once(server, 'listening');
    const base = 'http://127.0.0.1:' + server.address().port;
    const page = await browser.newPage({viewport:{width:1280,height:848}, reducedMotion:'reduce'});
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    await page.addInitScript(() => {
      window.hapticLabels = [];
      new MutationObserver(() => {
        for (const pill of document.querySelectorAll('.frame-haptic')) {
          window.hapticLabels.push(pill.textContent);
        }
      }).observe(document, {childList:true, subtree:true});
    });
    await page.goto(base + '/?theme=light&mode=interact#/' + slug + '/' + encodeURIComponent(id));
    await page.waitForFunction(id => {
      const stage = document.querySelector('#stage');
      return stage?.dataset.camera && +stage.dataset.ready && stage.dataset.ready === stage.dataset.available &&
        window.boardManifest?.tiles.some(tile => tile.key === id);
    }, id, {timeout:90000});
    const click = async fraction => {
      const point = await page.evaluate(({id,fraction}) => {
        const stage = document.querySelector('#stage');
        const [x,y,zoom] = stage.dataset.camera.split(',').map(Number);
        const {left,top} = stage.getBoundingClientRect();
        const tile = boardManifest.tiles.find(tile => tile.key === id);
        return [left+(tile.x+tile.w*fraction-x)*zoom, top+(tile.y+tile.h/2-y)*zoom];
      },{id,fraction});
      await page.mouse.click(...point);
    };
    const pills = page.locator('.frame-haptic');
    assert.equal(await pills.count(), 0);
    await click(.25);
    await page.getByText('Haptic · Long press', {exact:true}).waitFor({timeout:90000});
    assert(!await page.evaluate(() => hapticLabels.some(text => text.includes('Reject'))));
    assert.equal(await pills.evaluate(pill => pill.getAnimations().length), 0);
    await pills.waitFor({state:'detached'});

    await page.emulateMedia({reducedMotion:'no-preference'});
    await click(.75);
    await page.getByText('Haptic · Segment frequent tick ×12', {exact:true}).waitFor();
    assert.equal(await pills.count(), 1);
    assert.equal(await pills.evaluate(pill => pill.getAnimations().length), 1);
    await pills.waitFor({state:'detached'});

    const capture = await browser.newPage();
    await capture.addInitScript(() => {
      window.captureHapticCount = 0;
      window.frameHaptic = () => window.captureHapticCount++;
    });
    await capture.goto(base + '/live/?clock=1000&id=' + encodeURIComponent(id));
    await capture.locator('body[data-ready=true]').waitFor({timeout:90000});
    assert.equal(await capture.evaluate(() => captureHapticCount), 0);
    await capture.close();
    assert.deepEqual(errors, []);
    console.log('PASS: Compose and AndroidX View haptic pills, repeat count, fade, and reduced motion');
  } finally {
    await browser.close();
    server.close();
  }
}
main().catch(error => { console.error(error); process.exitCode = 1; });
