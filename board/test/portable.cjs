// Exercise a symlink-free board export from a plain HTTP server.
const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const { createServer } = require('node:http');
const { createReadStream, statSync } = require('node:fs');
const { extname, resolve, sep } = require('node:path');

async function main(directory) {
  const root = resolve(directory);
  const failures = [], requested = new Set();
  const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript',
    '.json': 'application/json', '.css': 'text/css', '.wasm': 'application/wasm', '.png': 'image/png' };
  const server = createServer((req, res) => {
    const pathname = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
    const path = resolve(root, '.' + (pathname === '/' ? '/index.html' : pathname));
    if (!path.startsWith(root + sep) || !statSync(path, { throwIfNoEntry:false })?.isFile()) {
      failures.push(pathname);
      return res.writeHead(404).end();
    }
    requested.add(pathname);
    res.setHeader('content-type', types[extname(path)] || 'application/octet-stream');
    createReadStream(path).pipe(res);
  });
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader','--enable-unsafe-swiftshader'] });
  try {
    await new Promise(ok => server.listen(0, '127.0.0.1', ok));
    const page = await browser.newPage();
    page.on('pageerror', e => failures.push(e.message));
    await page.goto('http://127.0.0.1:' + server.address().port + '/#/components');
    await page.waitForFunction(() => document.querySelector('#stage')?.dataset.ready === '17');
    await page.evaluate(() => document.querySelector('#board-surface').contentWindow.boardRenderer.warm());
    await page.waitForFunction(() => document.querySelector('#stage')?.dataset.ready === '17' &&
      document.querySelector('#board-surface').contentWindow.boardRenderer?.liveReady, null, {timeout:60000});
    const assets = await page.evaluate(() => {
      const {loader, wasm, text, interactive} = boardManifest.replayRuntime;
      return [loader, wasm, text, ...interactive];
    });
    for (const file of assets) assert(requested.has('/live/' + file), 'runtime asset was not requested: ' + file);
    assert.deepEqual(failures, []);
    console.log('PASS: copied board rendered 17 frames, fetched the replay runtime and started Compose');
  } finally { await browser.close(); server.close(); }
}
main(process.argv[2]).catch(e => { console.error(e); process.exitCode = 1; });
