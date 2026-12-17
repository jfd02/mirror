import { clamp } from '../ui.js';

// A call's position among same-named siblings survives unrelated insertions.
// Semantic leaves use their kind and occurrence under the smallest enclosing
// call, so an edit to the copy does not move a pin to the frame background.
const indexes = new WeakMap();
function elements(tree) {
  if (indexes.has(tree)) return indexes.get(tree);
  const calls = tree.composables || [], paths = [], seen = new Map(), nodes = [];
  function append(parent, kind, name, bounds) {
    const key = parent + '/' + kind + encodeURIComponent(name);
    const ordinal = seen.get(key) || 0;
    seen.set(key, ordinal + 1);
    const path = key + ':' + ordinal;
    nodes.push({ path, bounds, area: bounds[2] * bounds[3] });
    return path;
  }
  for (const c of calls) paths.push(append(paths[c.parent] || '', 'c-', c.name, c.bounds));
  for (const s of tree.semantics || []) {
    const [x,y,w,h] = s.bounds;
    let parent = '', area = Infinity;
    calls.forEach(({bounds: [a,b,c,d]}, i) => {
      if (c*d <= area && x >= a && y >= b && x+w <= a+c && y+h <= b+d) {
        area = c*d;
        parent = paths[i];
      }
    });
    append(parent, 's-', s.text ? 'text' : s.desc ? 'image' : s.role || 'node', s.bounds);
  }
  indexes.set(tree,nodes);
  return nodes;
}

// Compose's live tree has layout nodes instead of Kotlin call sites.
// Keep the recorded path as the shared identity, but use the matching
// semantic leaf's actual bounds in the current viewport.
function adapt(tree, layout) {
  if (!layout?.size || !tree.size) return tree;
  // The live tree includes extra anonymous layout containers. Their
  // global ordinal cannot identify a call in the recording.
  const kind = s => s.text ? 'text' : s.desc ? 'image' : s.role;
  const label = s => (s.text || s.desc || '').replace(/[\u200e\u200f\u202a-\u202e\u2066-\u2069]/g,'');
  const groups = new Map(), counts = new Map();
  for (const node of layout.semantics || []) {
    const key = kind(node);
    if (!key) continue;
    for (const group of [key, key+':'+label(node)]) {
      if (!groups.has(group)) groups.set(group,[]);
      groups.get(group).push(node);
    }
  }
  function next(group) {
    const index = counts.get(group) || 0;
    counts.set(group,index+1);
    return groups.get(group)?.[index];
  }
  const projected = { size:layout.size }, nodes = [];
  const recorded = elements(tree);
  let i = tree.composables?.length || 0;
  for (const s of tree.semantics || []) {
    const {path} = recorded[i++], key = kind(s);
    if (!key) continue;
    // Use the occurrence of this label when available. Translated text
    // may need to be matched by its position among leaves of the same kind.
    const ordered = next(key);
    const match = next(key+':'+label(s)) || ordered;
    if (match) {
      const {bounds} = match;
      nodes.push({path,bounds,area:bounds[2]*bounds[3]});
    }
  }
  indexes.set(projected,nodes);
  return projected;
}

export function anchorAt(tree, x, y) {
  const anchor = { x: clamp(x,0,1), y: clamp(y,0,1) };
  if (!tree.size) return anchor;
  const lx = anchor.x * tree.size[0], ly = anchor.y * tree.size[1];
  let area = Infinity;
  for (const { path, bounds: [a,b,w,h], area: size } of elements(tree)) {
    if (!size || size > area || lx < a || ly < b || lx > a+w || ly > b+h) continue;
    area = size;
    if (path.length <= 2048) Object.assign(anchor, { path, elementX: (lx-a)/w, elementY: (ly-b)/h });
  }
  return anchor;
}

export function relocate(anchor, tree) {
  const fallback = [anchor.x || 0, anchor.y || 0];
  if (!anchor.path || !tree.size) return fallback;
  const node = elements(tree).find(n => n.path === anchor.path);
  if (!node?.area) return fallback;
  const [x,y,w,h] = node.bounds;
  const point = [(x + w*(anchor.elementX || 0))/tree.size[0], (y + h*(anchor.elementY || 0))/tree.size[1]];
  return point.every(v => v >= 0 && v <= 1) ? point : fallback;
}

export function anchors(board) {
  const positions = new WeakMap(), layouts = new WeakMap();
  function layout(tile) {
    const id = tile.key, settings = board.settings?.(), hash = board.hash(id), theme = board.theme();
    const last = layouts.get(tile);
    if (last && last.id === id && last.hash === hash && last.settings === settings && last.theme === theme) return last;
    const entry = {id,hash,settings,theme};
    entry.tree = Promise.all([board.readTree(id),board.reviewLayout?.(tile)]).then(([tree,live]) => adapt(tree,live));
    layouts.set(tile,entry);
    return entry;
  }
  function draft(wx, wy, tile) {
    const base = { x: wx, y: wy, theme: board.theme() };
    if (!tile) return Promise.resolve({ ...base, feature: board.feature() });
    const previewId = tile.key, previewHash = board.hash(previewId);
    const px = wx-tile.x, py = wy-tile.y, [w,h] = board.frameSize(tile);
    return layout(tile).tree.then(tree => ({
      ...base, previewId, previewHash, px, py, review: { anchor: anchorAt(tree, px/w, py/h) },
    }));
  }

  function world(c) {
    const tile = c.previewId && board.tile(c.previewId);
    if (!tile) return [c.x || 0, c.y || 0];
    const a = c.review?.anchor;
    if (!a) return [tile.x + (c.px || 0), tile.y + (c.py || 0)];
    const [w,h] = board.frameSize(tile);
    // Settings can reflow an unchanged preview hash. Share each layout
    // across its pins, and ignore late results from a previous switch.
    const current = a.path && layout(tile);
    let record = positions.get(c);
    if (current && current !== record?.layout) {
      record = { layout:current };
      positions.set(c,record);
      record.ready = current.tree.then(tree => {
        if (positions.get(c) !== record) return;
        record.point = relocate(a,tree);
        board.changed?.();
      });
    }
    const [x,y] = record?.point || [a.x || 0, a.y || 0];
    return [tile.x + w*x, tile.y + h*y];
  }
  return { draft, world, pending: c => positions.get(c)?.ready };
}
