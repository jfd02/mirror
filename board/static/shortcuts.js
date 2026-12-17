import { $, editingText } from './ui.js';

const modifier = /Mac|iPhone|iPad/.test(navigator.platform) ? '⌘' : 'Ctrl';
const groups = {
  Board: [
    ['Switch modes', 'Shift + D'], ['Switch theme', 'D'], ['Find a page or frame', '/'],
    ['Show or hide pages', modifier + ' + \\'], ['Choose a page or version', '↑ ↓', 'Enter'],
    ['Move through layers', '↑ ↓'], ['Expand or collapse a layer', '→ ←'], ['Zoom to layer', 'Enter'],
  ],
  Navigation: [
    ['Pan', 'Space + drag', 'Scroll'], ['Pan sideways', 'Shift + scroll'], ['Zoom', modifier + ' + scroll', 'Pinch'],
    ['Zoom in or out', '+ / =', '−'], ['Actual size', '1'], ['Fit all frames', '0', 'Shift + 1'],
    ['Fit selection', 'Shift + 2'], ['Fit selection or all', 'F'], ['Zoom to a section', 'Double-click title'],
    ['Stop following or clear selection', 'Esc'],
  ],
  'Interact and Inspect': [
    ['Use a frame', 'Click'], ['Inspect an element', 'I'],
    ['Measure distances', 'Alt + hover'], ['Zoom to inspected frame', 'Double-click'],
    ['Select a child', 'Enter'], ['Select parent', 'Shift + Enter', 'Esc'],
  ],
  Comments: [
    ['Start or stop commenting', 'C'], ['Place a pin', 'Click', 'Enter'],
    ['Mention someone', '@'], ['Choose a mention', '↑ ↓', 'Enter / Tab'],
    ['Send a comment', modifier + ' + Enter'], ['Cancel or dismiss', 'Esc'],
  ],
  'Compare versions': [
    ['Previous change', '[', 'K'], ['Next change', ']', 'J'], ['Move through frames', '↑ ↓'],
    ['First or last frame', 'Home', 'End'], ['Return to board', 'Esc'],
  ],
  'Preview settings': [
    ['Open or move', '↑ ↓'], ['First or last option', 'Home', 'End'],
    ['Find an option', 'Type'], ['Choose', 'Enter'], ['Dismiss', 'Esc', 'Tab'],
  ],
  Help: [['Show or hide shortcuts', '?']],
};

export function shortcuts() {
  const dialog = document.createElement('dialog');
  dialog.id = 'shortcut-sheet';
  dialog.setAttribute('aria-labelledby','shortcut-title');
  dialog.innerHTML = `<div class="panel-head"><strong id="shortcut-title">Keyboard shortcuts</strong>
    <button class="close" aria-label="Close shortcuts"><svg width="16" height="16" viewBox="0 0 18 18"><path d="M4 4l10 10M14 4L4 14"/></svg></button></div>
    <div class="bindings">${Object.entries(groups).map(([title, rows]) =>
      `<section><h3>${title}</h3>${rows.map(([action,...keys]) =>
        `<div><span>${action}</span>${keys.map(k=>`<kbd>${k}</kbd>`).join('')}</div>`).join('')}</section>`
    ).join('')}</div>`;
  document.body.append(dialog);
  const toggle = () => dialog.open ? dialog.close() : dialog.showModal();
  $('shortcuts').onclick = dialog.querySelector('button').onclick = toggle;
  dialog.onclick = e => {
    const r = dialog.getBoundingClientRect();
    if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom) dialog.close();
  };
  window.addEventListener('keydown', e => {
    if (dialog.open) {
      e.stopImmediatePropagation();
      if (e.key === 'Escape') {
        e.preventDefault();
        dialog.close();
      }
    }
    if (e.key !== '?' || e.ctrlKey || e.altKey || e.metaKey || editingText(e.target) ||
        document.querySelector('dialog[open]:not(#shortcut-sheet)')) return;
    e.preventDefault();
    e.stopImmediatePropagation();
    if (!e.repeat) toggle();
  }, true);
}
