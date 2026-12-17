import { shortcuts } from './shortcuts.js';
import { $, esc, clamp } from './ui.js';
import { label } from './versions.js';
import { viewer } from './compare-view.js';
import { pills } from './layers.js';

shortcuts();
const query = new URLSearchParams(location.search);
const [, slug, preview] = location.hash.split('/');
let theme = query.get('theme') === 'dark' ? 'dark' : 'light';
let view = ['diff', 'overlay'].includes(query.get('view')) ? query.get('view') : 'side';
let page = slug || 'all', wanted = preview && decodeURIComponent(preview);
let refresh, versions, from, to, worker, current, rows = [], filtered = [], changes = [];
const captures = viewer(data => worker.postMessage(data));
const panel = $('sidebar'), list = $('layers'), only = $('only');
const narrow = matchMedia('(max-width:740px)');
const rowHeight = 34;
const changed = row => ['added', 'removed', 'changed'].includes(row.state);
const key = row => (row.tile.shots.light || row.tile.shots.dark).id;
const text = row => [row.tile.method, ...pills(row.tile)].join(' · ');
const states = { changed: 'Changed', added: 'Added', removed: 'Removed', same: 'Unchanged', unavailable: 'Unavailable', pending: 'Comparing…' };
function percentage(ratio) {
  if (ratio > 0 && ratio < .0001) return '<0.01%';
  if (ratio < 1 && ratio > .9999) return '>99.99%';
  return +(ratio * 100).toFixed(2) + '%';
}
function saveLink() {
  const args = new URLSearchParams({ from: from.name, to: to.name, theme, view });
  if (only.checked) args.set('only', '1');
  const hash = '#/' + page + (current ? '/' + encodeURIComponent(key(current)) : '');
  history.replaceState(null, '', '?' + args + hash);
  $('back').href = './?theme=' + theme + '#/' + page;
}
function show() {
  saveLink();
  captures.show(current, from, to, theme, view);
}
function select(row, refreshOnly = false) {
  const preserve = refreshOnly && current === row;
  current = row;
  $('section').textContent = row ? row.tile.pageName + ' / ' + row.tile.file : '';
  $('name').title = row ? key(row) : '';
  $('name').textContent = row ? text(row) : $('feature-list').querySelector('[aria-current] .feature-name')?.textContent || '';
  $('steps').hidden = !changes.length;
  $('tools').hidden = !row;
  $('percent').className = row?.state || '';
  $('percent').textContent = row ? row.ratio == null ? states[row.state] : percentage(row.ratio) + ' changed' : '';
  $('percent').title = row?.total ? row.changed.toLocaleString() + ' of ' + row.total.toLocaleString() + ' pixels' : '';
  $('prev').disabled = $('next').disabled = !changes.length;
  const position = changes.indexOf(row);
  $('position').textContent = position < 0 ? changes.length + (changes.length === 1 ? ' change' : ' changes') : (position + 1) + ' / ' + changes.length;
  const y = filtered.indexOf(row) * rowHeight;
  if (!preserve && (y < list.scrollTop || y + rowHeight > list.scrollTop + list.clientHeight)) {
    list.scrollTop = Math.max(0, y - list.clientHeight / 2);
  }
  mount();
  if (!preserve) show();
  if (!row) {
    const unavailable = rows.some(r => (page === 'all' || r.tile.page === page) && r.state === 'unavailable');
    const message = !rows.length ? 'No frames to compare' : unavailable ? 'No changes in available frames' : 'No changes on this page';
    $('sheet').innerHTML = `<div class="empty-comparison">
      <svg width="32" height="32" viewBox="0 0 32 32"><circle cx="16" cy="16" r="13"/><path d="m10 16 4 4 8-8"/></svg>
      <strong>${message}</strong>
      ${only.checked && rows.length ? '<button>Show all frames</button>' : ''}
    </div>`;
    const reset = $('sheet').querySelector('button');
    if (reset) reset.onclick = () => { only.checked = false; filter(); };
  }
}
function mount() {
  const start = Math.max(0, Math.floor(list.scrollTop / rowHeight) - 4);
  const visible = filtered.slice(start, start + Math.ceil(list.clientHeight / rowHeight) + 8);
  $('rows').innerHTML = visible.map((r, i) => {
    const title = states[r.state] + ' · ' + key(r);
    const ordinal = r.ordinal ? `<small class="ordinal">#${r.ordinal}</small>` : '';
    const badge = r.state === 'same' ? '' : `<span class="badge ${r.state}">${esc(r.state === 'changed' ? percentage(r.ratio) : states[r.state])}</span>`;
    return `<div role="option" aria-selected="${r === current}" aria-label="${esc(text(r) + ' ' + states[r.state])}"
      title="${esc(title)}" id="row-${r.id}" data-index="${r.id}" class="layer" style="top:${(start + i) * rowHeight}px">
      <svg width="15" height="15" viewBox="0 0 16 16"><path d="M5 1v14M11 1v14M1 5h14M1 11h14"/></svg>
      <span class="node-name">${ordinal}${esc(text(r))}</span>${badge}</div>`;
  }).join('');
  if (current && $('row-' + current.id)) list.setAttribute('aria-activedescendant', 'row-' + current.id);
  else list.removeAttribute('aria-activedescendant');
}
list.onscroll = mount;
new ResizeObserver(mount).observe(list);
list.onclick = event => {
  const row = event.target.closest('[data-index]');
  if (row) { select(rows[row.dataset.index]); if (narrow.matches) expand(false); }
};
list.onkeydown = e => {
  const i = filtered.indexOf(current);
  const index = { ArrowDown: i + 1, ArrowUp: i - 1, Home: 0, End: filtered.length - 1 }[e.key];
  if (index == null || !filtered.length) return;
  e.preventDefault();
  select(filtered[clamp(index, 0, filtered.length - 1)]);
};
function filter(id, refreshOnly = false) {
  const local = rows.filter(r => page === 'all' || r.tile.page === page);
  changes = local.filter(changed);
  filtered = only.checked ? local.filter(r => changed(r) || r.state === 'pending') : local;
  $('rows').style.height = filtered.length * rowHeight + 'px';
  $('summary').innerHTML = ['changed', 'added', 'removed', 'unavailable', 'pending'].map(state => {
    const count = local.filter(r => r.state === state).length;
    return ['unavailable', 'pending'].includes(state) && !count ? '' : `<span class="${state}"><b>${count}</b> ${state}</span>`;
  }).join('');
  if (local.length && local.every(row => row.state === 'same')) $('summary').textContent = local.length + ' unchanged';
  for (const b of $('feature-list').children) {
    if (b.dataset.page === page) b.setAttribute('aria-current', 'page');
    else b.removeAttribute('aria-current');
  }
  const linked = id && (filtered.find(r => key(r) === id) ||
    filtered.find(r => r.tile.shots.dark?.id === id) || filtered.find(r => r.left?.id === id));
  select(linked || filtered.find(r => changed(r) || r.state === 'pending') || filtered[0], refreshOnly);
}
function pages(update = false) {
  const groups = new Map([['all', { name: 'All' }]]);
  for (const r of rows) {
    if (!groups.has(r.tile.page)) groups.set(r.tile.page, { name: r.tile.pageName });
    for (const item of [groups.get('all'), groups.get(r.tile.page)]) item[r.state] = (item[r.state] || 0) + 1;
  }
  if (!groups.has(page)) page = 'all';
  const rank = key => key === 'all' ? 0 : key === 'design-system' ? 1 : 2;
  const ordered = [...groups].sort(([a, x], [b, y]) => rank(a) - rank(b) || x.name.localeCompare(y.name));
  const list = $('feature-list');
  if (!update) {
    list.innerHTML = ordered.map(([slug, group]) =>
      `<button data-page="${esc(slug)}"><span class="feature-row"><span class="feature-name">${esc(group.name)}</span><span class="counts"></span></span></button>`
    ).join('');
  }
  for (const button of list.children) {
    const group = groups.get(button.dataset.page);
    const badges = ['changed', 'added', 'removed'].filter(s => group[s]).map((state) => {
      const n = group[state], title = n + ' ' + state;
      return `<span class="badge ${state}" aria-label="${title}" title="${title}">${state === 'added' ? '+' : state === 'removed' ? '−' : 'Δ '}${n}</span>`;
    }).join('');
    const counts = button.querySelector('.counts');
    if (counts.innerHTML !== badges) counts.innerHTML = badges;
  }
  filter(current ? key(current) : wanted, update);
  if (!update) list.querySelector('[aria-current]')?.scrollIntoView({ block: 'nearest' });
}
$('feature-list').onclick = e => {
  const button = e.target.closest('button');
  if (!button) return;
  page = button.dataset.page;
  filter();
  if (narrow.matches) expand(false);
};
only.onchange = () => filter(current && key(current));
function jump(direction) {
  if (!changes.length) return;
  const next = direction > 0 ? changes.find(r => r.id > current.id) || changes[0]
    : changes.findLast(r => r.id < current.id) || changes.at(-1);
  select(next);
}
$('prev').onclick = () => jump(-1);
$('next').onclick = () => jump(1);
function error(message) {
  $('stage').setAttribute('aria-busy', 'false');
  $('summary').textContent = 'Comparison unavailable';
  $('sheet').innerHTML = '<details class="problem"><summary>Couldn’t compare versions · Details</summary><pre></pre></details>';
  $('sheet').querySelector('pre').textContent = message;
}
function load() {
  worker?.terminate();
  clearTimeout(refresh);
  refresh = null;
  wanted = current ? key(current) : wanted;
  current = undefined;
  rows = filtered = changes = [];
  $('feature-list').replaceChildren();
  $('rows').style.height = '0';
  mount();
  captures.show(null, from, to, theme, view);
  $('name').textContent = $('section').textContent = $('percent').textContent = $('position').textContent = '';
  $('summary').textContent = 'Comparing…';
  $('sheet').textContent = 'Comparing previews…';
  $('steps').hidden = $('tools').hidden = true;
  $('stage').setAttribute('aria-busy', 'true');
  only.disabled = true;
  for (const [id, b] of [['from', from], ['to', to]]) {
    $(id).value = b.name;
    $(id).title = label(b) + ' · ' + b.commit;
  }
  document.querySelectorAll('button[data-theme]').forEach(b => b.setAttribute('aria-pressed', b.dataset.theme === theme));
  worker = new Worker('compare-worker.js', { type: 'module' });
  worker.onerror = () => error('Unable to load the comparison worker.');
  worker.onmessage = ({ data }) => {
    if (data.error) return error(data.error);
    if (data.request) return captures.showDiff(data);
    if (data.rows) {
      rows = data.rows;
      // Lead long sibling names with an ordinal so clipping never hides
      // the only distinction between two variants.
      const siblings = new Map();
      rows.forEach((r, id) => {
        r.id = id;
        const method = r.tile.method;
        if (!siblings.has(method)) siblings.set(method, []);
        siblings.get(method).push(r);
      });
      for (const group of siblings.values()) {
        if (group.length > 1 && group.some(r => text(r).length > 24)) {
          group.forEach((r, i) => r.ordinal = i + 1);
        }
      }
      // Show the selected capture immediately while the worker scans the rest.
      pages();
      only.disabled = false;
    } else if (data.result) {
      const result = data.result;
      Object.assign(rows[data.id], result, { state: result.state || (result.changed ? 'changed' : 'same') });
      refresh ??= setTimeout(() => { refresh = null; pages(true); }, 150);
    } else if (data.done) {
      clearTimeout(refresh);
      pages(true);
      $('stage').setAttribute('aria-busy', 'false');
      wanted = null;
    }
  };
  worker.postMessage({ from: from.path, to: to.path, theme, page });
}
function swap() { [from, to] = [to, from]; load(); }
$('swap').onclick = swap;
$('from').onchange = e => {
  const next = versions.find(b => b.name === e.target.value);
  if (next === to) return swap();
  from = next; load();
};
$('to').onchange = e => {
  const next = versions.find(b => b.name === e.target.value);
  if (next === from) return swap();
  to = next; load();
};
document.querySelectorAll('button[data-theme]').forEach(button => button.onclick = () => {
  if (theme === button.dataset.theme) return;
  theme = button.dataset.theme;
  load();
});
document.querySelectorAll('[data-view]').forEach(button => button.onclick = () => {
  view = button.dataset.view;
  show();
});
function expand(open) {
  panel.classList.toggle('collapsed', !open);
  $('features-toggle').setAttribute('aria-expanded', open);
}
$('features-toggle').onclick = () => expand(panel.classList.contains('collapsed'));
for (const id of ['panel-edge', 'split']) {
  const handle = $(id);
  handle.onpointerdown = e => { e.preventDefault(); handle.setPointerCapture(e.pointerId); };
  handle.onpointermove = e => {
    if (!handle.hasPointerCapture(e.pointerId)) return;
    if (id === 'panel-edge') document.body.style.setProperty('--panel', clamp(e.clientX, 200, 420) + 'px');
    else document.body.style.setProperty('--page-height', clamp(e.clientY - 48, 96, innerHeight - 160) + 'px');
  };
}
window.addEventListener('keydown', e => {
  if ((e.ctrlKey || e.metaKey) && e.key === '\\') { e.preventDefault(); $('features-toggle').click(); return; }
  if (e.metaKey || e.altKey || e.ctrlKey) return;
  if (e.target.matches('select') && !['[',']'].includes(e.key)) return;
  if (e.key === 'Escape') $('back').click();
  if (e.key === 'd') document.querySelector(theme === 'dark' ? '[data-theme=light]' : '[data-theme=dark]').click();
  if (e.key === '[' || e.key === 'k') jump(-1);
  if (e.key === ']' || e.key === 'j') jump(1);
});
try {
  const boards = await fetch('/boards.json').then(r => r.json());
  const path = new URL('.', location.href).pathname;
  const here = boards.find(b => decodeURIComponent(b.path) === decodeURIComponent(path));
  if (!here) throw Error('This version is no longer hosted.');
  versions = boards.filter(b => b.app === here.app);
  if (versions.length < 2) throw Error('Build a second version and restart the board server.');
  $('app-title').textContent = here.title;
  document.title = here.title + ' · Compare versions · Mirror';
  for (const b of versions) {
    for (const id of ['from', 'to']) $(id).add(new Option(label(b), b.name));
  }
  from = versions.find(b => b.name === query.get('from')) || (here.ref ? versions.find(b => b !== here) : here);
  to = versions.find(b => b !== from && b.name === query.get('to')) || (here !== from ? here : versions.find(b => b !== from));
  only.checked = query.get('only') === '1';
  expand(!narrow.matches);
  load();
} catch (e) { error(e.message); }
