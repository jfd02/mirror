import { esc, initials } from '../ui.js';

export function avatar(user) {
  return `<span class="avatar" aria-hidden="true" style="background:${esc(user.color)}">${esc(initials(user.name))}</span>`;
}

// Only emit our own tags. Neither Markdown nor display names can inject HTML,
// URLs or attributes. Code spans are literal, including @ signs.
export function format(body, mentions = []) {
  const names = mentions.map(m => '@' + m.name).sort((a,b) => b.length - a.length);
  let html = '', plain = '';
  const flush = () => { html += esc(plain); plain = ''; };
  for (let i = 0; i < body.length;) {
    const name = body[i] === '@' && names.find(n => body.startsWith(n,i));
    if (name) {
      flush();
      html += '<mark>' + esc(name) + '</mark>';
      i += name.length;
      continue;
    }
    const token = body.startsWith('**', i) ? '**' : body[i];
    const tag = token === '**' ? 'strong' : token === '`' ? 'code' : token === '*' || token === '_' ? 'em' : '';
    if (tag) {
      const end = body.indexOf(token, i + token.length);
      if (end > i + token.length) {
        flush();
        html += '<' + tag + '>' + esc(body.slice(i + token.length, end)) + '</' + tag + '>';
        i = end + token.length;
        continue;
      }
    }
    plain += body[i++];
  }
  flush();
  return html;
}

export function composer(state, id, action, submit, original) {
  const form = document.createElement('form');
  form.className = 'composer';
  const label = original ? 'Edit comment' : id === 'draft' ? 'Add a comment' : 'Reply';
  form.innerHTML = `<textarea id="${id}" maxlength="2000" rows="2" placeholder="${label}…" aria-label="${label}" aria-autocomplete="list" aria-controls="suggestions"></textarea>
    <div class="compose-actions">
      <button type="button" aria-label="Mention someone" title="Mention someone">@</button>
      <span class="muted" title="**bold**, *italic* and inline code">Markdown</span>
      <button type="button" id="draft-cancel">Cancel</button>
      <button type="submit" id="${id === 'draft' ? 'draft-send' : 't-reply'}" class="on" title="Send (Ctrl or ⌘ + Enter)">${action}</button>
    </div><div id="suggestions" role="listbox" aria-label="People" hidden></div>`;
  const input = form.querySelector('textarea'), list = form.lastElementChild;
  const [mention, cancel, send] = form.querySelectorAll('button');
  const selected = new Map((original?.review?.mentions || []).map(m => [m.name,m]));
  input.value = original?.body || '';
  let start, index, options;
  function hide() {
    list.hidden = true;
    input.removeAttribute('aria-activedescendant');
  }
  function choose(i) {
    const u = options[i];
    selected.set(u.name, { name: u.name, userId: u.id });
    input.setRangeText('@' + u.name + ' ', start, input.selectionStart, 'end');
    hide();
    input.focus();
  }
  function highlight() {
    [...list.children].forEach((el,i) => el.setAttribute('aria-selected', i === index));
    input.setAttribute('aria-activedescendant', list.children[index].id);
    list.children[index].scrollIntoView({ block: 'nearest' });
  }
  function suggest() {
    const match = /(?:^|\s)@([^@\n]{0,40})$/.exec(input.value.slice(0,input.selectionStart));
    if (!match || input.selectionStart !== input.selectionEnd) return hide();
    start = input.selectionStart - match[1].length - 1;
    const query = match[1].toLowerCase();
    const people = new Map([...state.users, ...state.reviewers]);
    options = [...people.values()].filter(u => u.id !== state.me.id && u.name.toLowerCase().includes(query)).slice(0,8);
    if (!options.length) return hide();
    index = 0;
    list.innerHTML = options.map((u,i) => `<div id="person-${i}" role="option" data-index="${i}">
      ${avatar(u)}<span>${esc(u.name)}</span><small>${state.users.has(u.id) ? 'Online' : ''}</small></div>`).join('');
    list.hidden = false;
    list.classList.toggle('below',form.getBoundingClientRect().top < 210);
    highlight();
  }
  list.onmousedown = e => e.preventDefault();
  list.onclick = e => {
    const item = e.target.closest('[role=option]');
    if (item) choose(+item.dataset.index);
  };
  input.onblur = hide;
  input.oninput = suggest;
  input.onclick = suggest;
  input.onkeydown = e => {
    if (e.isComposing) return;
    if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) {
      e.preventDefault();
      send.click();
    } else if (!list.hidden && ['ArrowUp','ArrowDown','Enter','Tab','Escape'].includes(e.key)) {
      e.preventDefault();
      if (e.key === 'Escape') return hide();
      if (['Tab','Enter'].includes(e.key)) return choose(index);
      index = (index + (e.key === 'ArrowUp' ? -1 : 1) + options.length) % options.length;
      highlight();
    }
  };
  mention.onclick = () => {
    input.focus();
    const space = /\S$/.test(input.value.slice(0,input.selectionStart));
    input.setRangeText(space ? ' @' : '@', input.selectionStart, input.selectionEnd, 'end');
    suggest();
  };
  cancel.hidden = id === 'reply' && !original;
  cancel.onclick = () => submit(null);
  form.onsubmit = async e => {
    e.preventDefault();
    const body = input.value.trim();
    if (send.disabled || !body) return input.focus();
    const mentions = [...selected.values()].filter(m => body.includes('@' + m.name));
    send.disabled = true;
    try {
      if (await submit(body,mentions) && input.value.trim() === body) {
        input.value = '';
        selected.clear();
        input.focus();
      }
    } finally { send.disabled = false; }
  };
  return form;
}
