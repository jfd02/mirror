// Run with a built board on the Go server and an app name for the CLI builds.
const { chromium } = require('playwright');
const { spawn } = require('node:child_process');
const assert = require('node:assert/strict');
const { setTimeout: delay } = require('node:timers/promises');

const [address, app] = process.argv.slice(2);
const slot = process.env.MIRROR_BUILD_SLOT || process.env.CANVAS_BUILD_SLOT || './tools/slot';

function build(...args) {
  return new Promise((resolve, reject) => {
    const child = spawn(slot, ['./mirror', ...args], { stdio: 'inherit' });
    child.once('error', reject);
    child.once('close', code => code === 0 ? resolve() : reject(new Error(`${args.join(' ')} exited ${code}`)));
  });
}

async function run() {
  const browser = await chromium.launch({ executablePath: (process.env.MIRROR_CHROME || process.env.CANVAS_CHROME),
    args: ['--use-angle=swiftshader', '--enable-unsafe-swiftshader'] });
  try {
    const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
    const errors = [];
    const requests = [];
    page.on('request', request => requests.push(new URL(request.url()).pathname));
    page.on('response', response => { if (response.status() === 404) errors.push(response.url()); });
    page.on('pageerror', error => errors.push(error.message));
    const ready = async () => {
      await page.waitForFunction(() => +stage.dataset.ready > 0 && stage.dataset.ready === stage.dataset.available &&
        !document.querySelector('.switch-cover'));
      await page.evaluate(() => document.querySelector('#board-surface').contentWindow.boardRenderer.warm());
      await page.waitForFunction(() => document.querySelector('#board-surface').contentWindow.boardRenderer.liveReady,
        null, { timeout: 60_000 });
    };
    await page.goto(address);
    await ready();
    const route = await page.evaluate(() => {
      const tile = boardManifest.tiles.find(t => boardManifest.live.includes(t.key));
      return '#/' + boardManifest.feature + '/' + encodeURIComponent(tile.key);
    });
    await page.evaluate(route => { location.hash = route; }, route);
    await page.waitForFunction(route => location.hash === route && document.querySelector('.frame[aria-selected=true]'), route);
    await ready();
    // Selection writes its camera on the next board frame.
    await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))));
    const original = await page.evaluate(() => ({ base: document.baseURI, runtime: boardManifest.replayRuntime,
      built: boardManifest.built, slug: boardManifest.feature, camera: stage.dataset.camera }));
    const featureAsset = slug => `features/${slug}.json`;
    const canonical = new URL(address).pathname;
    assert.match(new URL(original.base).pathname, /\/_builds\/[a-f0-9-]+\/$/);
    await page.evaluate(() => window.publicationProbe = true);
    let samples = 0;
    const assertOriginal = async () => {
      await ready();
      assert.equal(await page.evaluate(() => boardManifest.built), original.built);
      assert.equal(await page.evaluate(() => document.baseURI), original.base);
      for (const file of [original.runtime.wasm, original.runtime.loader, ...original.runtime.interactive]) {
        const response = await page.request.head(new URL('live/' + file, original.base).href);
        assert.equal(response.status(), 200, response.url());
        await response.dispose();
      }
      samples++;
    };
    const during = async (...args) => {
      let finished = false;
      const running = build(...args).finally(() => { finished = true; });
      // Attach a rejection handler while the browser observes the running command.
      running.catch(() => {});
      try {
        while (!finished) {
          await Promise.race([delay(1500), running]);
          if (!finished && args[0] === 'live') await assertOriginal();
        }
      } finally {
        await running;
      }
    };
    await during('live', app, ...(process.env.CANVAS_SWAP_RELEASE ? ['--release'] : []));
    await assertOriginal();
    const manifest = await page.request.get(new URL(featureAsset(original.slug), address).href);
    assert.equal((await manifest.json()).built, original.built);
    await manifest.dispose();
    await during('board', app, '--development');
    await page.waitForFunction(base => document.baseURI !== base, original.base, {timeout: 60_000});
    const next = await page.evaluate(() => document.baseURI);
    await ready();
    assert.equal(await page.evaluate(() => stage.dataset.camera), original.camera);
    assert.equal(await page.evaluate(() => window.publicationProbe), true);
    assert.equal(new URL(page.url()).hash, route);
    assert.notEqual(await page.evaluate(() => boardManifest.built), original.built);
    const prior = await page.request.head(new URL('live/' + original.runtime.wasm, original.base).href);
    assert.equal(prior.status(), 200);
    await prior.dispose();

    // Feature navigation uses the updated generation in the same tab.
    const row = page.locator('button[data-feature]:not([aria-current=page])').first();
    const slug = await row.getAttribute('data-feature');
    await row.click();
    await page.waitForFunction(value => boardManifest.feature === value, slug);
    await ready();
    assert.equal(await page.evaluate(() => document.baseURI), next);
    assert.equal(new URL(page.url()).pathname, canonical);
    await page.reload();
    await ready();
    assert.equal(await page.evaluate(() => document.baseURI), next);
    assert.notEqual(await page.evaluate(() => boardManifest.built), original.built);
    if (process.env.CANVAS_SWAP_RELEASE) {
      const scripts = runtime => runtime.interactive.filter(path => path.startsWith('live-'));
      assert.notDeepEqual(scripts(await page.evaluate(() => boardManifest.replayRuntime)), scripts(original.runtime));
    }
    assert.equal(new URL(page.url()).pathname, canonical);
    assert.deepEqual(errors, []);
    console.log(`PASS: ${samples} checks during live build, open tab updated without reload or camera movement, zero 404s`);

    // Simulate a publication whose catalog no longer offers the open page.
    let fallback;
    await page.route('**/_builds/*/features.json', async route => {
      if (route.request().url() === new URL('features.json', next).href) return route.continue();
      const response = await route.fetch();
      const groups = (await response.json()).filter(group => group.slug !== slug);
      fallback = groups[0].slug;
      await route.fulfill({ response, json: groups });
    });
    await build('board', app, '--development');
    const expired = await page.request.head(new URL('live/' + original.runtime.wasm, original.base).href);
    const retained = await page.request.head(new URL(featureAsset(slug), next).href);
    assert.equal(expired.status(), 404);
    assert.equal(retained.status(), 200);
    await page.waitForFunction(base => document.baseURI !== base, next, {timeout: 60_000});
    assert(fallback);
    await page.waitForFunction(slug => boardManifest.feature === slug && location.hash === '#/' + slug, fallback);
    await ready();
    assert(!requests.some(url => url.endsWith('/manifest.json')));
    assert.deepEqual(errors, []);
    console.log('PASS: the next publication retained its immediate predecessor and retired the older generation');
  } finally {
    await browser.close();
  }
}

run().catch(error => { console.error(error); process.exitCode = 1; });
