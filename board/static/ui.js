export const $ = (id) => document.getElementById(id);
export const editingText = target => target?.isContentEditable || target?.matches?.('input:not([type=checkbox],[type=range]), textarea');
export const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
export const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);

export const initials = name => name.trim().split(/\s+/).slice(0, 2)
  .map(word => Array.from(word)[0]).join('').toUpperCase();

let hide;
export function notice(message, details) {
  const box = $('notice');
  clearTimeout(hide);
  box.hidden = false;
  box.textContent = message;
  if (!details) {
    hide = setTimeout(() => { box.hidden = true; }, 5000);
    return;
  }
  const detail = document.createElement('details');
  detail.innerHTML = '<summary>Details</summary><pre></pre>';
  detail.querySelector('pre').textContent = details;
  const dismiss = document.createElement('button');
  dismiss.className = 'close';
  dismiss.setAttribute('aria-label','Dismiss message');
  dismiss.innerHTML = '<svg width="16" height="16" viewBox="0 0 18 18"><path d="M4 4l10 10M14 4L4 14"/></svg>';
  dismiss.onclick = () => { box.hidden = true; };
  box.append(detail,dismiss);
}
// A component name as words in sentence case, like the page names: CoachClientsUpgradeSection → Coach clients
// upgrade section. Acronyms keep their capitals (POPaywall → PO paywall) and a version stays joined (AchievementsV2 →
// Achievements v2).
export function readable(name) {
  const words = String(name ?? '').match(/[A-Z]+(?![a-z])|[A-Z]?[a-z]+|\d+/g);
  if (!words) return String(name ?? '');
  return words.map((word, i) => i === 0 || /^[A-Z]{2,}$/.test(word) ? word : word.toLowerCase()).join(' ')
    .replace(/\b([a-zA-Z]) (\d+)\b/g, '$1$2').replace(/^./, c => c.toUpperCase());
}
