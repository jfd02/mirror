import { $, editingText, esc, initials, clamp } from './ui.js';

export const chevron = '<span class="disclose"><svg width="10" height="10" viewBox="0 0 10 10"><path d="m3 2 3 3-3 3"/></svg></span>';

export function sidebar(groups, navigate, resize) {
  const narrow = matchMedia('(max-width: 740px)');
  const list = $('feature-list'), search = $('search'), panel = $('sidebar');
  let selected = '', peers = new Map(), active;
  const folded = new Set();
  function avatars() {
    for (const row of list.querySelectorAll('[data-feature]')) {
      const users = peers.get(row.dataset.feature) || [];
      row.querySelector('.feature-peers').innerHTML = users.map(u =>
        `<span class="avatar" title="${esc(u.name)}" style="background:${esc(u.color)}">${esc(initials(u.name))}</span>`
      ).join('');
    }
  }
  function highlight(row) {
    active?.classList.remove('keyboard');
    active = row;
    active?.classList.add('keyboard');
    active?.scrollIntoView({ block: 'nearest' });
  }
  function render() {
    const focusedRow = list.contains(document.activeElement);
    const q = search.value.trim().toLowerCase();
    let count = 0;
    const rows = [], seen = new Set();
    for (const group of groups) {
      const results = q ? group.search.filter(([, method, label]) => (method + ' ' + label).toLowerCase().includes(q)) : [];
      if (!group.name.toLowerCase().includes(q) && !results.length) continue;
      const parts = group.name.split(' · ');
      let indent = 8, hidden = false;
      if (!q) for (let i = 1; i < parts.length; i++) {
        const prefix = parts.slice(0, i).join(' · ');
        if (!seen.has(prefix)) {
          seen.add(prefix);
          rows.push(`<button class="folder" style="padding-left:${indent}px" data-prefix="${esc(prefix)}" aria-expanded="${!folded.has(prefix)}">${chevron}${esc(parts[i-1])}</button>`);
        }
        if (folded.has(prefix)) { hidden = true; break; }
        indent += 18;
      }
      if (hidden) continue;
      rows.push(`<button data-feature="${group.slug}" title="${esc(group.name)}"
        style="padding-left:${indent}px" ${selected === group.slug ? 'aria-current="page"' : ''}>
        <span class="feature-row"><span class="feature-name">${esc(q ? group.name : parts.at(-1))}</span><span class="feature-peers"></span>
        </span></button>`);
      count += results.length || 1;
      for (const [id, method, name, night] of results) {
        const label = name.replace(/\b(?:day|night|default|dark|light)(?:[ _-]*(?:theme|mode))?\b/ig,'')
          .replace(/\(\s*\)|\[\s*\]/g,'').trim();
        rows.push(`<button class="result" data-group="${group.slug}" data-preview="${esc(id)}" title="${esc(id)}">
          ${esc(method)}<small>${esc(label)}${label ? ' · ' : ''}${night ? 'Dark' : 'Light'}</small></button>`);
      }
    }
    list.innerHTML = rows.join('') || '<p class="muted section">No results</p>';
    $('search-count').textContent = q ? count + (count === 1 ? ' result' : ' results') : '';
    avatars();
    const named = q && [...list.querySelectorAll('.feature-name')].find(el => el.textContent.toLowerCase().includes(q));
    highlight(q ? (named?.closest('button') || list.querySelector('.result')) : null);
    if (focusedRow) list.querySelector('[aria-current]')?.focus();
  }
  function expand(open) {
    panel.classList.toggle('collapsed', !open);
    $('features-toggle').setAttribute('aria-expanded', open);
    resize();
  }
  $('features-toggle').onclick = () => {
    expand(panel.classList.contains('collapsed'));
    localStorage.setItem('dc.features', String(!panel.classList.contains('collapsed')));
  };
  function filter(open) {
    search.hidden = !open;
    $('find').setAttribute('aria-expanded', open);
    if (open) { expand(true); search.select(); }
    else { search.value = ''; render(); }
  }
  $('find').onclick = () => filter(search.hidden);
  search.oninput = render;
  search.onfocus = () => { if (!search.value) highlight(list.querySelector('[aria-current]')); };
  search.onblur = () => highlight(null);
  function keys(e) {
    if (e.key === 'Escape') { filter(false); $('overlay').focus(); }
    else if (e.key === '/' && e.target !== search) filter(true);
    else if (e.key === 'Enter' && e.target === search) (active || list.querySelector('button'))?.click();
    else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      const down = e.key === 'ArrowDown';
      const row = e.target === search ? active : e.target;
      const next = (down ? row?.nextElementSibling : row?.previousElementSibling) ||
        (down ? list.firstElementChild : list.lastElementChild);
      if (next?.matches('button')) {
        highlight(next);
        if (e.target !== search) next.focus();
      }
    } else return;
    e.preventDefault();
  }
  search.onkeydown = list.onkeydown = keys;
  list.onclick = e => {
    const row = e.target.closest('button');
    if (!row) return;
    const { feature, group, preview, prefix } = row.dataset;
    if (prefix) {
      folded.has(prefix) ? folded.delete(prefix) : folded.add(prefix);
      render();
      [...list.querySelectorAll('.folder')].find(el => el.dataset.prefix === prefix)?.focus();
      return;
    }
    if (!search.hidden) filter(false);
    if (narrow.matches) expand(false);
    navigate(feature ?? group, preview);
  };
  window.addEventListener('keydown', e => {
    if (!editingText(e.target) && (e.metaKey || e.ctrlKey) && e.key === '\\') { e.preventDefault(); $('features-toggle').click(); }
  });
  for (const id of ['panel-edge', 'split']) {
    const bar = $(id);
    bar.onpointerdown = e => { bar.setPointerCapture(e.pointerId); e.preventDefault(); };
    bar.onpointermove = e => {
      if (!bar.hasPointerCapture(e.pointerId)) return;
      if (id === 'panel-edge') {
        document.body.style.setProperty('--panel', clamp(e.clientX, 200, 420) + 'px');
        resize();
      } else document.body.style.setProperty('--page-height', clamp(e.clientY - 48, 96, innerHeight - 160) + 'px');
    };
  }
  expand(!narrow.matches && localStorage.getItem('dc.features') !== 'false');
  return {
    focus() { filter(true); },
    select(slug) {
      selected = slug;
      const name = groups.find(g => g.slug === slug)?.name;
      for (const prefix of folded) if (name?.startsWith(prefix + ' · ')) folded.delete(prefix);
      render();
      list.querySelector('[aria-current]')?.scrollIntoView({ block: 'nearest' });
    },
    people(byFeature) { peers = byFeature; avatars(); },
  };
}
