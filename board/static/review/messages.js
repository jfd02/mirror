import { esc } from '../ui.js';
import { avatar, format } from './editor.js';

const icons = {
  copy: 'M7 11l4-4M8 5l1.6-1.6a3.5 3.5 0 0 1 5 5L13 10M10 13l-1.6 1.6a3.5 3.5 0 0 1-5-5L5 8',
  close: 'M4 4l10 10M14 4L4 14',
  resolve: 'M16 9a7 7 0 1 1-14 0 7 7 0 1 1 14 0ZM6 9l2 2 4-4',
  reopen: 'M3 4v5h5M3 9a6 6 0 1 1 2 5',
  edit: 'M3 15l1-4L13 2l3 3-9 9zM11 4l3 3',
  delete: 'M3 5h12M7 5V3h4v2M5 6l1 9h6l1-9M8 8v4M10 8v4',
  react: 'M15 9a6.5 6.5 0 1 1-6-6.5M6 8h.1M10 8h.1M6 11q2 2 4 0M14 2v5M11.5 4.5h5',
};

export function tool(key, label, id = '') {
  return `<button ${id ? 'id="' + id + '"' : ''} class="review-tool" data-tool="${key}" title="${label}" aria-label="${label}">
    <svg aria-hidden="true" width="17" height="17" viewBox="0 0 18 18"><path d="${icons[key]}"/></svg></button>`;
}

const clock = new Intl.DateTimeFormat(undefined, {hour:'numeric', minute:'2-digit'});
const date = new Intl.DateTimeFormat(undefined, {day:'numeric', month:'short'});
// Native text fonts on several board hosts do not cover emoji.
const reactionsByEmoji = {
  '👍':['Like','#ffb444','M6 8l4-6q2 0 1 4l-.4 1H15q2 0 1.5 2l-1.6 6q-.4 1-2 1H6zM2 8h2v8H2z'],
  '❤️':['Love','#f26076','M9 16C6 13 1 10 1 6a4.4 4.4 0 0 1 8-2 4.4 4.4 0 0 1 8 2c0 4-5 7-8 10'],
  '🎉':['Celebrate','#ba76e9','M2 16L6 5l7 7zM9 4l1-3m3 4 2-2m-1 5 3-1'],
  '👀':['Looking','#8799ad','M7 9a3 6 0 1 1-6 0 3 6 0 1 1 6 0M17 9a3 6 0 1 1-6 0 3 6 0 1 1 6 0'],
  '✅':['Done','#20ac73','M16 9a7 7 0 1 1-14 0 7 7 0 1 1 14 0'],
  '😄':['Happy','#ffc232','M16 9a7 7 0 1 1-14 0 7 7 0 1 1 14 0'],
};

function reactionIcon(emoji) {
  const [,color,path] = reactionsByEmoji[emoji];
  const detail = {
    '✅':'<path d="M5 9l3 3 5-6" stroke="white" stroke-width="2"/>',
    '👀':'<path d="M3 8v3M13 8v3" stroke="#202535" stroke-width="2"/>',
    '😄':'<path d="M6 7h.2M12 7h.2M6 10q3 5 6 0" stroke="#5b3b18"/>',
  };
  return `<svg width="15" height="15" viewBox="0 0 18 18" aria-hidden="true"><path d="${path}" fill="${color}" stroke="${color}"/>${detail[emoji] || ''}</svg>`;
}

function reactions(c, state, picker) {
  const html = Object.keys(reactionsByEmoji).map(emoji => {
    const users = (c.review?.reactions || []).filter(r => r.emoji === emoji).map(r => r.userId);
    if (!users.length && !picker) return '';
    const names = users.map(id => state.reviewers.get(id)?.name || 'Guest');
    return `<button class="reaction" aria-pressed="${users.includes(state.me.id)}" data-emoji="${emoji}"
      aria-label="${reactionsByEmoji[emoji][0]}" title="${esc(names.join(', ') || reactionsByEmoji[emoji][0])}">${reactionIcon(emoji)}${users.length ? ' ' + users.length : ''}</button>`;
  }).join('');
  return html && `<div class="reactions">${html}</div>`;
}

export function message(c, state, theme, summary = false, picker = false) {
  const user = state.reviewers.get(c.authorId) || {name:c.authorName, color:c.authorColor};
  const created = new Date(+c.createdMs);
  const when = (created.toDateString() === new Date().toDateString() ? clock : date).format(created);
  const mine = c.authorId === state.me.id;
  const actions = summary ? '' : tool('react', 'Add reaction') + (mine ?
    tool('edit','Edit comment') + tool('delete', c.parentId ? 'Delete reply' : 'Delete thread', c.parentId ? '' : 't-delete') : '');
  const body = summary ? c.body.slice(0,200) : c.body;
  return `<div class="comment" data-id="${esc(c.id)}">
    ${avatar(user)}
    <div class="message-body">
      <div class="byline"><b class="who">${esc(user.name)}</b><span class="when" title="${esc(created.toLocaleString())}">${when}${c.theme && c.theme !== theme ? ' · ' + esc(c.theme) : ''}${c.review?.editedMs ? ' · edited' : ''}</span>${actions}</div>
      <p dir="auto">${format(body, c.review?.mentions)}</p>
      ${summary ? '' : reactions(c,state,picker)}
    </div></div>`;
}
