// Recorded coordinates are already frame-local dp. Keep call indices and
// semantic object identities intact for Layers and element permalinks.
export const sameBox = (a,b) => a.every((v,i) => v === b[i]);
const area = ([,,w,h]) => w*h;
const contains = ([x,y,w,h], [a,b,c,d]) => a>=x && b>=y && a+c<=x+w && b+d<=y+h;

// A cropped, standalone dialog can record calls in window coordinates and
// semantics in screenshot coordinates. Translate only if multiple uniquely
// sized text rectangles agree on one offset. Never move a multi-window tree.
export function alignDialog(tree) {
  if (tree.windows?.length !== 1 || !tree.dialog) return tree;
  const calls = tree.composables || [];
  let offset, anchors = 0;
  for (const s of tree.semantics || []) {
    const [x,y,w,h] = s.bounds;
    if (!s.style || !w || !h) continue;
    const candidates = calls.filter(c => c.bounds[2] === w && c.bounds[3] === h);
    const box = candidates[0]?.bounds;
    if (!box || candidates.some(c => !sameBox(c.bounds,box))) continue;
    const delta = [x-box[0],y-box[1]];
    if (offset && !sameBox(offset,delta)) return tree;
    offset = delta;
    anchors++;
  }
  if (anchors < 2 || !offset.some(Boolean)) return tree;
  return {...tree, composables: calls.map(c => {
    const [x,y,w,h] = c.bounds;
    const clip = c.clip && [c.clip[0]+offset[0],c.clip[1]+offset[1],...c.clip.slice(2)];
    return {...c, clip, bounds:[x+offset[0],y+offset[1],w,h]};
  })};
}

export function owner(calls, depth, bounds) {
  let index, smallest = Infinity;
  calls.forEach((c,i) => {
    const size = area(c.bounds);
    if (size > smallest || (size === smallest && depth[i] <= depth[index]) || !contains(c.bounds,bounds)) return;
    index = i;
    smallest = size;
  });
  return index;
}

function intersection(a,b) {
  if (!a || !b) return null;
  const x = Math.max(a[0],b[0]), y = Math.max(a[1],b[1]);
  const w = Math.min(a[0]+a[2],b[0]+b[2])-x, h = Math.min(a[1]+a[3],b[1]+b[3])-y;
  return w>0 && h>0 ? [x,y,w,h] : null;
}

function covers([a,b,w,h],x,y) {
  return a<=x && x<a+w && b<=y && y<b+h;
}

// Remove a foreground rectangle from the exposed parts of a layer.
function subtract(box,front) {
  const cut = intersection(box,front);
  if (!cut) return [box];
  const [x,y,w,h] = box, [a,b,u,v] = cut;
  return [[x,y,w,b-y],[x,b+v,w,y+h-b-v],[x,b,a-x,v],[a+u,b,x+w-a-u,v]].filter(r=>area(r)>0);
}

function edgeBar(c,scaffold) {
  const [x,y,w,h] = scaffold.bounds, [a,b,u,v] = c.bounds;
  return /Bar$/.test(c.name) && a===x && w===u && (b===y || b+v===y+h) && v<h;
}

// Lazy lists compose their items in separate tables. In old recordings the
// tables are interleaved arbitrarily, including a row before/after its cards.
// Reconnect only detached roots to the tightest matching viewport. Items may
// extend past either end on the scroll axis. Preserve every original index.
function connectSubcompositions(calls) {
  const lists = [], scaffolds = [];
  const parents = new Set(calls.map(c=>c.parent));
  calls.forEach((c,i)=>{
    if (c.name==='Scaffold' && !parents.has(i)) scaffolds.push(i);
    if (/^Lazy(?:Column|Row|Vertical|Horizontal)/.test(c.name)) lists.push(i);
  });
  // Multiple detached scaffolds would make the slot owner ambiguous.
  const host = scaffolds.length===1 ? scaffolds[0] : null;
  if (!lists.length && host==null) return calls;
  lists.sort((a,b)=>area(calls[a].bounds)-area(calls[b].bounds) || b-a);
  const result = calls.slice();
  function attach(i,parent) {
    // A viewport may itself belong to a detached item. Never link an
    // ancestor back to its own subtree, even through an inferred parent.
    let root = parent;
    while (result[root].parent != null) root = result[root].parent;
    if (root===i) return false;
    result[i] = {...calls[i],parent};
    return true;
  }
  calls.forEach((c,i)=>{
    if (c.parent != null || !area(c.bounds)) return;
    // Scaffold subcomposes the body and bars too. A full-width bar at
    // the edge belongs above the body, even if a row extends behind it.
    if (host!=null && edgeBar(c,calls[host]) && attach(i,host)) return;
    for (const j of lists) {
      const list = calls[j], b = list.bounds;
      const cross = /^Lazy(Row|Horizontal)/.test(list.name) ? 1 : 0;
      if (c.bounds[cross]<b[cross] || c.bounds[cross]+c.bounds[cross+2]>b[cross]+b[cross+2] ||
          contains(c.bounds,b) || !intersection(c.bounds,b)) continue;
      if (attach(i,j)) return;
    }
    // A padded body can be smaller than Scaffold, or scroll beyond it.
    if (host!=null && intersection(c.bounds,calls[host].bounds)) attach(i,host);
  });
  return result;
}

const models = new WeakMap();
function model(tree) {
  if (models.has(tree)) return models.get(tree);
  const raw = tree.composables || [], semantics = tree.semantics || [];
  const ordered = raw.some(c=>c.order!=null);
  const calls = tree.layouts ? raw : connectSubcompositions(raw);
  const screen = tree.size ? [0,0,...tree.size] : [-1e6,-1e6,2e6,2e6];
  const depth = [], nodes = [], owners = new Map(), merged = new Map(), stack = [];
  const children = new Map();
  calls.forEach((c,i)=>{
    const parent = c.parent ?? -1;
    if (!children.has(parent)) children.set(parent,[]);
    children.get(parent).push(i);
  });

  if (!ordered) {
    for (const [parent,items] of children) {
      if (calls[parent]?.name==='Scaffold' && items.every(i=>raw[i].parent==null)) {
        const bar = i=>edgeBar(calls[i],calls[parent]);
        items.sort((a,b)=>bar(a)-bar(b));
      }
    }
  }

  // Walk each sibling subtree to completion before the next. On reversal a
  // later sibling beats an earlier one's descendants at any nesting depth.
  let sequence = 0;
  function visit(index,parent) {
    const c = calls[index];
    const start = sequence++;
    const order = ordered ? c.order ?? parent?.order ?? -1 : start;
    depth[index] = parent ? depth[parent.index]+1 : 0;
    // Paused layouts come from boundsInWindow(), which already accounts for
    // clipping. An offset child can paint beyond a parent that does not clip.
    const viewport = tree.layouts || !parent ? screen : parent.clip;
    const clip = c.hidden || c.alpha===0 || c.placed===false ? null :
      intersection(c.clip || c.bounds,viewport);
    const node = nodes[index] = {index,clip,order,start,branch:children.has(index),leaves:[]};
    for (const child of children.get(index) || []) visit(child,node);
    node.end = sequence;
  }
  for (const root of children.get(-1) || []) visit(root);
  const top = nodes.filter(n=>n.clip).sort((a,b)=>b.order-a.order || b.start-a.start);
  for (const s of semantics) {
    const i = s.owner ?? owner(calls,depth,s.bounds);
    owners.set(s,i);
    nodes[i]?.leaves.push(s);
    const level = s.depth ?? 0;
    while (stack.length && (stack.at(-1).depth>=level || !contains(stack.at(-1).sem.bounds,s.bounds))) stack.pop();
    if (stack.length && !(s.merge ?? s.click)) {
      const parent = stack.at(-1);
      merged.set(s,parent);
      if (s.text || s.desc) parent.labels.push(s.desc || s.text);
    }
    if (s.merge ?? s.click) stack.push({sem:s,index:i,depth:level,labels:[]});
  }
  const data = {calls,children,nodes,top,owners,merged,screen};
  models.set(tree,data);
  return data;
}

export function hierarchy(tree) {
  const {calls,children} = model(tree);
  return {calls,children};
}
export const ownerOf = (tree,sem) => model(tree).owners.get(sem);

// The layers in front of a node that paint over part of it.
function occluders({top,calls},node) {
  const fronts = [];
  for (const front of top) {
    if (front===node) break;
    if (!intersection(node.clip,front.clip)) continue;
    if ((front.start>=node.start && front.start<node.end) || front.order===node.order) continue;
    // A plain wrapper doesn't obscure its siblings. A painted surface,
    // leaf or interactive layer does.
    const c = calls[front.index];
    if (front.branch && !c.paint?.fill?.match(/^#FF/i) && !c.paint?.fillBrush && !front.leaves.length &&
        !/^(?:Image|Icon|Text|Surface|Card|Button|.*Bar)$/.test(c.name)) continue;
    fronts.push(front.clip);
  }
  return fronts;
}

function exposed(data,node) {
  if (!node?.clip) return [];
  if (node.parts) return node.parts;
  let parts = [node.clip];
  for (const front of occluders(data,node)) {
    parts = parts.flatMap(rect=>subtract(rect,front));
    if (!parts.length) break;
  }
  return node.parts = parts.sort((a,b)=>area(b)-area(a));
}

const near = (a,b) => Math.abs(a-b) < 0.01;

// The node's box less the layers that cover a whole edge band, such as a bar
// over scrolled content. A smaller layer in front, such as a button or logo
// over a photo, leaves a hole and keeps the box: it is not split into strips.
function trimmed(data,node) {
  if (!node?.clip) return null;
  if (node.box!==undefined) return node.box;
  let box = node.clip;
  for (const front of occluders(data,node)) {
    const cut = intersection(box,front);
    if (!cut) continue;
    const [x,y,w,h] = box, [a,b,u,v] = cut;
    const wide = near(a,x) && near(u,w), tall = near(b,y) && near(v,h);
    if (wide && tall) box = null;
    else if (wide && near(b,y)) box = [x,b+v,w,h-v];
    else if (wide && near(b+v,y+h)) box = [x,y,w,h-v];
    else if (tall && near(a,x)) box = [a+u,y,w-u,h];
    else if (tall && near(a+u,x+w)) box = [x,y,w-u,h];
    if (!box) break;
  }
  return node.box = box;
}

export function visibility(tree,index) {
  const data = model(tree), node = data.nodes[index];
  if (!node) return '';
  const box = exposed(data,node).length ? trimmed(data,node) : null;
  return !box ? 'hidden' : !sameBox(box,data.calls[index].bounds) ? 'clipped' : '';
}

export function detail(tree, index, sem, point) {
  if (!tree) return null;
  const data = model(tree), {calls,nodes,owners,merged} = data;
  index ??= owners.get(sem);
  if (!calls[index] && !sem) return null;
  const node = nodes[index];
  // Only an exact owner may supply semantics. Multiple labels inside a
  // library component are separate targets, never a concatenated panel.
  if (!sem && node) {
    const leaves = node.leaves.filter(s=>sameBox(s.bounds,calls[index].bounds));
    sem = leaves.find(s=>s.desc || s.text) || leaves[0];
  }
  const chain = [];
  for (let i = index; calls[i]; i = calls[i].parent) chain.push({...calls[i],index:i});
  const raw = sem?.bounds || calls[index].bounds;
  const parts = node ? exposed(data,node) : [data.screen];
  const rects = sem ? parts.map(r=>intersection(r,raw)).filter(Boolean) : parts;
  const visible = point ? rects.find(r=>covers(r,...point)) : rects[0];
  // A visible element reports its whole box, not the uncovered piece the point is in.
  const box = node ? trimmed(data,node) : data.screen;
  const shown = visible && box && (sem ? intersection(box,raw) : box);
  const group = merged.get(sem);
  return {...chain[0], ...sem, bounds:shown || visible || raw, hidden:!visible, semantics:sem, chain,
    merged:group && group.index!==index ? group : null};
}

export function pick(tree,x,y) {
  if (!tree) return null;
  const {top,screen,owners} = model(tree);
  if (!covers(screen,x,y)) return null;
  for (const node of top) {
    if (!covers(node.clip,x,y)) continue;
    const sem = node.leaves.findLast(s=>covers(s.bounds,x,y));
    const el = detail(tree,node.index,sem,[x,y]);
    if (!el.hidden) return el;
  }
  const orphan = tree.semantics?.findLast(s=>owners.get(s)==null && covers(s.bounds,x,y));
  return orphan ? detail(tree,undefined,orphan) : null;
}

export function relative(tree,el,up) {
  const {calls,nodes} = model(tree);
  if (up) return detail(tree,el?.parent);
  const child = nodes.find(n=>calls[n.index].parent===el?.index && exposed(model(tree),n).length);
  return child ? detail(tree,child.index) : el;
}

export function parentBounds(tree, el) {
  const data = model(tree);
  for (const c of el.chain.slice(1)) {
    const r = data.nodes[c.index].clip;
    if (r && !sameBox(r,el.bounds) && contains(r,el.bounds)) return r;
  }
  return data.screen;
}

export function surroundings(tree, el) {
  const b = el.bounds;
  const [x,y,w,h] = b;
  const outer = parentBounds(tree,el);
  const [l,t,width,height] = outer;
  const insets = [y-t,l+width-x-w,t+height-y-h,x-l];
  const gaps = [Infinity,Infinity,Infinity,Infinity];
  const data = model(tree);
  for (const node of data.top) {
    if (!intersection(outer,node.clip)) continue;
    const rect = exposed(data,node)[0];
    if (!rect || !contains(outer,rect)) continue;
    const [a,d,u,v] = rect;
    if (a < x+w && a+u > x) {
      if (d+v <= y) gaps[0] = Math.min(gaps[0], y-d-v);
      if (d >= y+h) gaps[2] = Math.min(gaps[2], d-y-h);
    }
    if (d < y+h && d+v > y) {
      if (a >= x+w) gaps[1] = Math.min(gaps[1], a-x-w);
      if (a+u <= x) gaps[3] = Math.min(gaps[3], x-a-u);
    }
  }
  return { outer, insets, gaps };
}

export function tokenName(name) {
  return name?.replace(/^(Typography|ColorScheme|Colors|Shapes)\./, (_,set) =>
    'MaterialTheme.' + set[0].toLowerCase() + set.slice(1) + '.');
}

export function colorsFor(color, tokens, kind) {
  if (!color) return [];
  const names = [];
  for (const [set, values] of Object.entries(tokens)) {
    for (const [key,value] of Object.entries(values)) {
      const equal = Array.isArray(color) ? Array.isArray(value) && color.length === value.length &&
        color.every((stop,i)=>stop===value[i]) : value === color;
      if (equal) names.push(set + '.' + key);
    }
  }
  // Equal ARGB does not identify the expression used. Prefer the appropriate
  // design-system role but keep aliases available in the panel.
  const role = {Content:/^(text|on)/i, Fill:/^(bg|background|surface|uiBackground|interactive)/i,
    Border:/border|outline/i, Tint:/icon/i}[kind];
  const score = name => (role.test(name.split('.')[1]) ? 2 : 0) + Number(!/^(ColorScheme|Colors)\./.test(name));
  return names.sort((a,b) => score(b)-score(a)).map(tokenName);
}

export function appearance(tree, el) {
  const {calls,children} = model(tree);
  const sem = el.semantics;
  // Modifiers attach to the layout node inside a wrapper. Walk only the
  // identical-bounds path and stop at a branch, never borrow a sibling's paint.
  let index = el.index;
  let paint = el.paint;
  const box = calls[index]?.bounds || el.bounds;
  while (index != null && !paint) {
    const matches = children.get(index)?.filter(i=>sameBox(calls[i].bounds,box));
    if (matches?.length !== 1) break;
    index = matches[0];
    paint = calls[index].paint;
  }
  // A clickable layout inside a surface often has exactly the same box.
  // Keep the surface's visual properties, but not its external padding.
  if (!paint?.fill || paint.fill.startsWith('#00')) {
    for (const call of el.chain.slice(1)) {
      if (!sameBox(call.bounds,box)) break;
      if (!call.paint?.fill && !call.paint?.fillBrush) continue;
      const {padding, ...surface} = call.paint;
      paint = {...surface, ...paint, fill: surface.fill};
      break;
    }
  }
  const p = el.params || {};
  const text = sem?.style;
  const content = text?.color || paint?.content || p.contentColor || (text && p.color);
  const fill = paint?.fill || p.containerColor || p.backgroundColor || (text ? undefined : p.color);
  return {sem, text, paint: {...paint, content, fill, border: paint?.border || p.borderColor,
    elevation: paint?.elevation ?? p.elevation, shape: paint?.shape ?? p.shape}};
}

export function componentDetails(tree, el) {
  const named = el.chain.filter(c=>c.name && c.name !== 'Layout');
  const button = named.filter(c=>/Button$/.test(c.name) &&
    (el.text || el.click || /Button$/.test(el.name) || (!el.desc && sameBox(c.bounds,el.bounds)))).at(-1);
  const component = button || named[0];
  const selected = appearance(tree,el);
  if (!button) return {component,...selected};
  const {nodes,owners} = model(tree);
  const root = nodes[button.index];
  const labels = (tree.semantics || []).filter(sem=>{
    const node = nodes[owners.get(sem)];
    return sem.style && node && node.start>=root.start && node.start<root.end;
  });
  const label = selected.text ? selected.sem : labels.length === 1 ? labels[0] : null;
  const surface = appearance(tree,detail(tree,button.index));
  const paint = {...surface.paint,content:label?.style?.color || surface.paint.content || selected.paint.content};
  return {component,sem:label || selected.sem,text:label?.style || selected.text,paint};
}
