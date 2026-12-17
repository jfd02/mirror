import { $, esc, clamp, readable } from './ui.js';
import { hierarchy, ownerOf, visibility } from './inspect-model.js';
import { chevron } from './features.js';

const paths = {
  'section-layer': 'M2 6V3Q2 2 3 2H6 M10 2H13Q14 2 14 3V6 M14 10V13Q14 14 13 14H10 M6 14H3Q2 14 2 13V10 M5 5H11V11H5Z',
  frame: 'M5 1v14M11 1v14M1 5h14M1 11h14',
  component: 'M8 1l3 3-3 3-3-3z M4 5l3 3-3 3-3-3z M12 5l3 3-3 3-3-3z M8 9l3 3-3 3-3-3z',
  text: 'M3 5V3H13V5 M8 3V13 M6 13H10',
  image: 'M2 2H14V14H2Z M2 12L6 8L9 11L11 9L14 12 M11 6h.1',
};

export function pills(p) {
  return [...new Set([p.fontScale && p.fontScale !== 1 ? p.fontScale + '×' : '',
    p.device, p.locale, p.wallpaper ? 'wallpaper ' + p.wallpaper : '', p.previewIndex != null ? '#' + (p.previewIndex + 1) : '', p.group, p.name]
    .filter(tag => tag && !/^(day|night|default|(?:light|dark)(?: theme| mode)?|large font(?: scale)?)$/i.test(tag.trim().replace(/[-_]/g, ' '))))];
}

// Description stays complete in the tooltip. Visible tags only encode differences.
export function variantTags(variants) {
  const all = variants.map(pills);
  const common = new Set(all[0].filter(tag => all.every(tags => tags.includes(tag))));
  return all.map(tags => tags.filter(tag => !common.has(tag)));
}

// Prefer a short distinguishing prefix. Use stable row numbers when two
// configurations have the same metadata or need more than two properties.
export function frameVariants(variants) {
  const labels = variantTags(variants);
  const siblings = new Map();
  variants.forEach(({ method }, i) => {
    if (!siblings.has(method)) siblings.set(method, []);
    siblings.get(method).push(i);
  });
  return labels.map((tags, i) => {
    const group = siblings.get(variants[i].method);
    if (group.length === 1) return { visibleTags: tags.slice(0, 2) };
    const ordinal = '#' + (group.indexOf(i) + 1);
    const others = group.filter(j => j !== i).map(j => labels[j]);
    tags = tags.filter(tag => !others.every(other => other.includes(tag)));
    if (!tags.length && others.every(other => other.some(tag => !labels[i].includes(tag)))) {
      return { visibleTags: [], ordinal };
    }
    const first = tags[0];
    if (first && others.every(other => other[0] !== first)) return { visibleTags: [first], ordinal };
    const pair = tags.slice(0, 2);
    if (first && others.every(other => other[0] !== first || other[1] !== pair[1])) {
      return { visibleTags: pair, ordinal };
    }
    return { visibleTags: [ordinal], ordinal };
  });
}


// Build only a requested frame. Keep original call indices even inside a folded chain.
export function populate(frame, tree) {
  const {calls,children} = hierarchy(tree);
  frame.inspectionTree = tree;
  frame.calls = [];
  frame.leaves = new Map();
  frame.children = [];
  function add(parent, i) {
    const node = { parent, kind: 'component', tile: frame.tile, children: [], outer: [] };
    parent.children.push(node);
    frame.calls[i] = node;
    while (children.get(i)?.length === 1) {
      const child = children.get(i)[0];
      if (!calls[i].bounds.every((v,j) => v === calls[child].bounds[j])) break;
      if (calls[i].name && calls[i].name !== 'Layout') node.outer.push(calls[i].name);
      i = child;
      frame.calls[i] = node;
    }
    node.index = i;
    node.tree = tree;
    node.name = (calls[i].name !== 'Layout' && calls[i].name) || node.outer.at(-1) || 'Element';
    for (const child of children.get(i) || []) add(node, child);
  }
  for (const i of children.get(-1) || []) add(frame, i);
  for (const sem of tree.semantics || []) {
    if (!sem.text && !sem.desc && sem.role?.toLowerCase() !== 'image') continue;
    const index = ownerOf(tree,sem);
    const parent = frame.calls[index] || frame;
    const leaf = { parent, tile: frame.tile, tree, kind: sem.text ? 'text' : 'image', sem,
      name: sem.text || sem.desc || 'Image', index, children: [] };
    parent.children.push(leaf);
    frame.leaves.set(sem, leaf);
  }
}

export function layers({ request, choose, hover }) {
  const list = $('layers'), pane = list.firstElementChild;
  const frames = new Map(), sections = new Map();
  let rows = [], active, selected, selectedCall, hovered, start = -1;
  const height = 32;
  function render(force = false) {
    const first = Math.max(0, Math.floor(list.scrollTop / height) - 5);
    if (!force && first === start) return;
    start = first;
    const count = Math.ceil(list.clientHeight / height) + 11;
    pane.innerHTML = rows.slice(first, first + count).map((n, offset) => {
      const i = first + offset;
      const expandable = n.children.length || (n.kind === 'frame' && !n.calls);
      // A source jump can target an outer call in a folded row.
      const name = n === selected && n.kind === 'component' && selectedCall ? selectedCall : n.name;
      const state = n.tree && visibility(n.tree,n.index);
      const details = [...(n.outer || []),n.name].filter(call => call !== name).join(' › ');
      const badge = n.kind === 'frame' && n.tile.only;
      const visible = badge ? [badge,...n.visibleTags].slice(0,2) : n.visibleTags;
      const tags = visible?.map(tag => '<span>' + esc(tag) + '</span>').join('') || '';
      return `<div role="treeitem" aria-level="${n.level}" aria-selected="${n === selected}" data-row="${i}"
        ${expandable ? 'aria-expanded="' + !!n.open + '"' : ''} class="layer ${n.kind}${n.kind === 'frame' && n.name.length > 22 ? ' compact-name' : ''}${n === active ? ' focus' : ''}${n === hovered ? ' hover' : ''}"
        title="${esc([...(n.outer || []), n.name, ...(n.tags || []), badge].filter(Boolean).join(' · '))}"
        style="top:${i*height}px;padding-left:${9+Math.min(n.level-1,7)*13}px">
        ${expandable ? chevron : '<span class="disclose"></span>'}
        <svg width="15" height="15" viewBox="0 0 16 16"><path d="${paths[n.kind]}"/></svg>
        <span class="node-name">${esc(name)}${state ? ' <span class="muted">· ' + state + '</span>' : ''}${details ? ' <span class="muted">' + esc(details) + '</span>' : ''}</span>
        ${tags ? '<span class="pills">' + tags + '</span>' : ''}</div>`;
    }).join('');
    // The name has already consumed its natural width. Read all widths
    // together before removing pills to avoid layout work per row.
    const updates = [];
    for (const box of pane.querySelectorAll('.pills')) {
      const node = rows[box.parentElement.dataset.row];
      const room = box.getBoundingClientRect().width - 6;
      const tags = [...box.children];
      const width = tags.reduce((sum, pill) => sum + pill.getBoundingClientRect().width + 3, -3);
      if (width <= room) continue;
      if (node.ordinal) {
        // With no room for the distinguishing pills, include the ordinal in
        // the name itself. Keep it visible even if the name needs an ellipsis.
        updates.push(() => {
          box.previousElementSibling.prepend(node.ordinal + ' ');
          box.remove();
        });
      } else {
        let left = room;
        for (const pill of tags) {
          const w = pill.getBoundingClientRect().width;
          if (w > left) updates.push(() => pill.remove());
          else left -= w + 3;
        }
      }
    }
    for (const update of updates) update();
  }
  function layout(reveal) {
    rows = [];
    function append(n, level) {
      n.level = level;
      rows.push(n);
      if (n.open) n.children.forEach(child => append(child, level+1));
    }
    sections.forEach(n => append(n, 1));
    pane.style.height = rows.length * height + 'px';
    if (reveal) {
      const top = rows.indexOf(reveal) * height;
      list.scrollTop = clamp(list.scrollTop, top + height - list.clientHeight, top);
    }
    render(true);
  }
  function expand(n, open) {
    n.open = open;
    if (open && n.kind === 'frame' && !n.calls) {
      const cached = request(n.tile.key);
      if (cached) populate(n, cached);
    }
    layout(n);
  }
  function openAll(n) {
    if (n.kind === 'frame' && !n.calls) {
      const cached = request(n.tile.key);
      if (cached) populate(n, cached);
      else n.openAll = true;
    }
    if (n.children.length || n.kind === 'frame') n.open = true;
    n.children.forEach(openAll);
  }
  function find(target) {
    if (target?.section) return sections.get(target.section);
    const frame = frames.get(target?.id);
    const el = target?.element;
    return frame?.leaves?.get(el?.semantics) || frame?.calls?.[el?.index] || frame;
  }
  list.onscroll = () => render();
  new ResizeObserver(() => render(true)).observe(list);
  list.onclick = e => {
    const row = e.target.closest('.layer');
    if (!row) return;
    active = rows[row.dataset.row];
    list.focus({ preventScroll: true });
    if (e.target.closest('.disclose') && row.hasAttribute('aria-expanded')) expand(active, !active.open);
    else choose(active, true);
  };
  list.onpointermove = e => {
    const n = rows[e.target.closest('.layer')?.dataset.row];
    if (n !== hovered) hover(n);
  };
  list.onpointerleave = () => hover(null);
  list.onkeydown = e => {
    if (!rows.length) return;
    const index = rows.indexOf(active);
    let next;
    switch (e.key) {
      case 'ArrowDown': next = rows[Math.min(index+1, rows.length-1)]; break;
      case 'ArrowUp': next = rows[Math.max(index-1, 0)]; break;
      case 'ArrowRight':
        if (active && !active.open) expand(active, true);
        else next = active?.children[0];
        break;
      case 'ArrowLeft':
        if (active?.open) expand(active, false);
        else next = active?.parent;
        break;
      case 'Enter': if (active) choose(active, true); break;
      default: return;
    }
    e.preventDefault();
    if (next) choose(next, false);
  };
  return {
    install(groups, previews) {
      const samePage = sections.has(groups.keys().next().value);
      const closed = new Set([...sections.values()].filter(s => !s.open).map(s => s.section));
      const expanded = new Set([...frames.values()].filter(f => f.open).map(f => f.tile));
      frames.clear();
      sections.clear();
      active = selected = hovered = null;
      for (const [section, tiles] of groups) {
        const parent = { section, name: readable(section.name), kind: 'section-layer', children: [], open: !closed.has(section) };
        sections.set(section, parent);
        const labels = frameVariants(tiles.map(tile => previews[tile.key]));
        for (const [i,tile] of tiles.entries()) {
          const n = { tile, parent, name: tile.method, kind: 'frame', children: [],
            tags: pills(previews[tile.key]), ...labels[i] };
          if (expanded.has(tile)) {
            n.open = true;
            const cached = request(tile.key);
            if (cached) populate(n, cached);
          }
          frames.set(tile.key, n);
          parent.children.push(n);
        }
      }
      if (!samePage) list.scrollTop = 0;
      layout();
    },
    refreshBadges() { render(true); },
    loaded(id, tree) {
      const frame = frames.get(id);
      if (!frame || frame.inspectionTree === tree) return;
      populate(frame, tree);
      if (frame.openAll) {
        delete frame.openAll;
        openAll(frame);
      }
      if (frame.open) layout();
    },
    // Opens the target and every layer under it, loading frames' trees as needed.
    expandAll(target) {
      const root = find(target);
      if (!root) return;
      openAll(root);
      for (let p = root.parent; p; p = p.parent) p.open = true;
      selected = active = root;
      layout(root);
    },
    highlight(target) {
      let n = find(target);
      for (let p = n?.parent; p; p = p.parent) if (!p.open) n = p;
      if (n === hovered) return;
      hovered = n;
      for (const row of pane.children) row.classList.toggle('hover', rows[row.dataset.row] === n);
    },
    select(target) {
      selected = active = find(target);
      selectedCall = target?.element?.name;
      for (let n = selected?.parent; n; n = n.parent) n.open = true;
      layout(selected);
    },
    up(target) { choose(find(target)?.parent, false); },
  };
}
