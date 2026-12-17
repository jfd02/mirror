import { compare, pairs } from './compare-model.mjs';

async function pixels(src) {
  const response = await fetch(src);
  if (!response.ok) throw Error('Missing capture');
  const bitmap = await createImageBitmap(await response.blob());
  const { width, height } = bitmap;
  const ctx = new OffscreenCanvas(width, height).getContext('2d', { willReadFrequently: true });
  ctx.drawImage(bitmap, 0, 0);
  bitmap.close();
  return ctx.getImageData(0, 0, width, height);
}

async function measure(row, highlight) {
  const [a, b] = await Promise.all([pixels(row.left.src), pixels(row.right.src)]);
  if (!highlight) return compare(a, b);
  const canvas = new OffscreenCanvas(Math.max(a.width, b.width), Math.max(a.height, b.height));
  const ctx = canvas.getContext('2d'), image = ctx.createImageData(canvas.width, canvas.height);
  compare(a, b, image.data);
  ctx.putImageData(image, 0, 0);
  return canvas.convertToBlob();
}

let rows;
async function load({ from, to, theme, page }) {
  const [a, b] = await Promise.all([from, to].map(async base => {
    const r = await fetch(base + 'compare.json');
    if (!r.ok) throw Error('Rebuild both boards to compare their captures.');
    return r.json();
  }));
  rows = pairs(a, b, from, to, theme);
  postMessage({ rows });
  // Prioritize the current feature, bounding decoded memory to one pair.
  const ids = rows.flatMap((row, i) => row.state === 'pending' ? [i] : []);
  ids.sort((i, j) => Number(rows[j].tile.page === page) - Number(rows[i].tile.page === page));
  for (const id of ids) {
    try { postMessage({ id, result: await measure(rows[id], false) }); }
    catch { postMessage({ id, result: { state: 'unavailable' } }); }
  }
  postMessage({ done: true });
}

onmessage = async ({ data }) => {
  if (data.from) {
    try { await load(data); } catch (e) { postMessage({ error: e.message }); }
  } else {
    try { postMessage({ request: data.request, blob: await measure(rows[data.id], true) }); }
    catch { postMessage({ request: data.request, blob: null }); }
  }
};
