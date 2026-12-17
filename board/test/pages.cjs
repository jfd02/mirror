const assert = require('node:assert/strict');

async function readPageData(request, base, file) {
  const url = new URL(file, base).href;
  const response = await request.get(url);
  assert(response.ok(), `${response.status()} ${url}`);
  try { return await response.json(); } finally { await response.dispose(); }
}

const catalog = (request, base) => readPageData(request, base, 'features.json');
const pageManifest = (request, base, slug) => readPageData(request, base, `features/${slug}.json`);

async function largestPage(request, base) {
  const pages = await catalog(request, base);
  assert(pages.length, `No pages at ${base}`);
  const max = Math.max(...pages.map(page => page.count));
  const candidates = pages.filter(page => page.count === max);
  if (candidates.length === 1) return candidates[0];
  const sheets = await Promise.all(candidates.map(page => pageManifest(request, base, page.slug)));
  const largest = sheets.reduce((a, b) => b.tiles.length > a.tiles.length ? b : a);
  return candidates.find(page => page.slug === largest.feature);
}

module.exports = { catalog, pageManifest, largestPage };
