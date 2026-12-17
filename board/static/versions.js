import { $, esc } from './ui.js';

export const label = version => version.ref || 'Pinned';

// Each app has its own URL, so the menu lists only this app's versions.
// It returns false when there is nothing to choose between.
export function versionMenu(boards, current, theme) {
  // Versions share the app and its scheme. Another scheme (a watch app) is a target, switched in #schemes.
  const same = boards.filter(b => (b.app || b.name) === current.app && (b.scheme || null) === (current.scheme || null));
  if (same.length < 2) return false;
  function link(b) {
    const active = (b.ref || '') === (current.ref || '');
    const name = label(b);
    return `<a href="${esc(b.path)}" title="${esc(name)}" ${active ? 'aria-current="page"' : ''}>
      <span>${esc(name)}</span><small>${esc(b.commit?.slice(0, 8))}${active ? ' ✓' : ''}</small></a>`;
  }
  const menu = $('boards');
  menu.innerHTML = `
    <a id="compare-link" href="compare.html">Compare versions
      <svg width="16" height="16" viewBox="0 0 16 16"><path d="M2 5h12l-3-3M14 11H2l3 3"/></svg>
    </a>
    <strong>Versions</strong>${same.map(link).join('')}`;
  const button = $('app-menu');
  function move(e) {
    if (e.key === 'Escape') { button.focus(); return; }
    if (!['ArrowDown', 'ArrowUp'].includes(e.key)) return;
    e.preventDefault();
    if (menu.hidden) button.click();
    const links = [...menu.querySelectorAll('a')];
    const i = links.indexOf(e.target);
    const offset = e.key === 'ArrowDown' ? 1 : -1;
    links[i < 0 ? offset > 0 ? 0 : links.length - 1 : (i + offset + links.length) % links.length]?.focus();
  }
  button.onkeydown = menu.onkeydown = move;
  const update = () => {
    // Inspector selections and thread parameters are local to this board.
    $('compare-link').href = new URL('compare.html?theme=' + theme() + location.hash.split('?')[0], location.href);
  };
  update();
  button.addEventListener('click', update);
  return true;
}
