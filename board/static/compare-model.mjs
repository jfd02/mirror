// A theme pair is one board frame. Match by shared declaration ID, including
// when a second theme was added and the first declaration changed order.
function shot(tile, base, theme, useReference) {
  const declared = tile.shots[theme] || tile.shots.light || tile.shots.dark;
  const { id, hash, capture } = declared;
  const alternate = !tile.shots[theme] && tile.alternate;
  const image = alternate || (useReference ? declared.inspection : capture);
  return {
    id, page: tile.page, reason: declared.reason,
    only: tile.shots[theme] || alternate ? '' : tile.shots.light ? 'Light only' : 'Dark only',
    src: image ? base + 'captures/' + image : hash ? base + 'shots/' + encodeURIComponent(id) + '.png' : '',
    hash: image || hash,
  };
}

export function pairs(before, after, from, to, theme) {
  const byId = new Map(), used = new Set(), matches = new Map(), rows = [];
  for (const tile of before) for (const { id } of Object.values(tile.shots)) byId.set(id, tile);
  function add(a, b) {
    const tile = b || a;
    // Don't report a placeholder vs resolved drawable as a design change
    // when just one version could run the display pass.
    const other = theme === 'light' ? 'dark' : 'light';
    const missing = t => t && !t.shots[theme] && !t.alternate;
    const fallback = (missing(a) || missing(b)) && a?.shots[other] && b?.shots[other];
    const mode = fallback ? other : theme;
    const x = a?.shots[mode], y = b?.shots[mode];
    const useReference = (x?.hash || x?.inspection) && (y?.hash || y?.inspection) && !(x.capture && y.capture);
    const left = a && shot(a, from, mode, useReference);
    const right = b && shot(b, to, mode, useReference);
    if (fallback) left.only = right.only = other === 'light' ? 'Light only' : 'Dark only';
    let state = 'pending';
    if (!a) state = 'added';
    else if (!b) state = 'removed';
    else if (!left.src || !right.src || left.only !== right.only) state = 'unavailable';
    else if (left.hash === right.hash) state = 'same';
    rows.push({ tile, left, right, state, ratio: state === 'same' ? 0 : null });
  }
  // A pair may split into two frames after annotation changes. Resolve
  // competing claims in the same order in both directions, independent
  // of page order and the theme currently selected by the reviewer.
  const shared = [];
  for (const b of after) {
    for (const [mode, { id }] of Object.entries(b.shots)) {
      const a = byId.get(id);
      if (a) shared.push({ id, a, b, sameTheme: a.shots[mode]?.id === id });
    }
  }
  shared.sort((x, y) => y.sameTheme - x.sameTheme || (x.id < y.id ? -1 : 1));
  for (const { a, b } of shared) {
    if (used.has(a) || matches.has(b)) continue;
    matches.set(b, a);
    used.add(a);
  }
  for (const b of after) add(matches.get(b), b);
  for (const a of before) if (!used.has(a)) add(a, null);
  return rows;
}

// Compare aligned, unscaled captures. Count a pixel belonging to only one
// rectangle even if transparent. Space outside both is never in the denominator.
export function compare(a, b, output) {
  const w = Math.max(a.width, b.width), h = Math.max(a.height, b.height);
  let total = 0, changed = 0;
  const old = new Uint32Array(a.data.buffer), next = new Uint32Array(b.data.buffer);
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const inA = x < a.width && y < a.height, inB = x < b.width && y < b.height;
      if (!inA && !inB) continue;
      total++;
      const i = y * a.width + x, j = y * b.width + x;
      const differs = !inA || !inB || old[i] !== next[j];
      if (differs) changed++;
      if (!output) continue;
      const src = inB ? b.data : a.data, s = 4 * (inB ? j : i), p = 4 * (y * w + x);
      if (differs) {
        output[p] = 175 + .3 * src[s];
        output[p + 1] = 14 + .3 * src[s + 1];
        output[p + 2] = 93 + .3 * src[s + 2];
        output[p + 3] = 255;
      } else {
        const gray = .3 * src[s] + .6 * src[s + 1] + .1 * src[s + 2];
        output[p] = output[p + 1] = output[p + 2] = gray;
        output[p + 3] = .58 * src[s + 3];
      }
    }
  }
  return { changed, total, ratio: changed / total };
}
