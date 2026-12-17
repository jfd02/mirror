import { $, clamp, esc, initials, notice } from './ui.js';
import { anchors } from './review/anchors.js';
import { composer } from './review/editor.js';
import { message, tool } from './review/messages.js';

const updated = c => +(c.review?.editedMs || c.createdMs);

export function initComments(board, state, app, stopFollowing) {
  const stage = $('stage'), panel = $('threads'), list = $('thread-list'), dialog = $('popover');
  const { comments, reads } = state;
  const { draft, world, pending } = anchors(board);
  const pins = new Map(), replies = new Map(), reading = new Map();
  const children = c => replies.get(c.id) || [];
  const frame = c => c.previewId && board.tile(c.previewId);
  const title = c => frame(c)?.name || (c.previewId ? 'Missing frame' : 'Board');
  const onPage = c => c.previewId ? (!board.feature() || frame(c)) : (c.feature || '') === board.feature();
  let active, editing, picker, pendingLink = board.initialThread;
  const pageSize = 24;
  let threads = [], filter = 'Open', commentMode = false, page = 0;

  function mode(on) {
    commentMode = on && state.online;
    if (commentMode) stopFollowing();
    stage.classList.toggle('comment-mode', commentMode);
    $('comment-mode').classList.toggle('on', commentMode);
    $('comment-mode').setAttribute('aria-pressed', commentMode);
  }

  function close() {
    if (dialog.contains(document.activeElement)) board.overlay.focus();
    if (active?.linked && location.hash.includes('?thread=' + active.id)) {
      const url = new URL(location.href);
      url.hash = location.hash.split('?')[0];
      history.replaceState(null, '', url);
    }
    list.querySelector('[aria-current=true]')?.setAttribute('aria-current',false);
    dialog.hidden = true;
    dialog.replaceChildren();
    active = editing = picker = null;
    mode(false);
    board.changed();
  }

  function toggle() {
    const next = !commentMode;
    close();
    mode(next);
    if (commentMode) board.overlay.focus();
  }

  function unread(c) {
    const last = reads.get(c.id) || 0;
    let badge = '';
    for (const item of [c,...children(c)]) {
      if (item.authorId === state.me.id || updated(item) <= last) continue;
      if (item.review?.mentions?.some(m => m.userId === state.me.id)) return 'Mentioned you';
      badge = 'Unread';
    }
    return badge;
  }

  function markRead(c) {
    if (!state.online || document.hidden || !unread(c)) return;
    const throughMs = Math.max(updated(c), ...children(c).map(updated));
    if (reading.get(c.id) >= throughMs) return;
    reading.set(c.id, throughMs);
    state.call('ReadThread', { read: { id: c.id, throughMs } })
      .catch(() => reading.delete(c.id));
  }

  function index() {
    replies.clear();
    threads = [];
    for (const c of comments.values()) {
      if (c.parentId) {
        if (!replies.has(c.parentId)) replies.set(c.parentId, []);
        replies.get(c.parentId).push(c);
      } else if (onPage(c)) threads.push(c);
    }
    const latest = new Map(threads.map(c => [c, Math.max(updated(c), ...children(c).map(updated))]));
    threads.sort((a,b) => latest.get(b) - latest.get(a));
  }

  function matches(c) {
    if (filter === 'Mine') return [c,...children(c)].some(m =>
      m.authorId === state.me.id || m.review?.mentions?.some(u => u.userId === state.me.id));
    return !!c.resolved === (filter === 'Resolved');
  }

  // Bound DOM and layout work for both 1,000 separate pins and a single
  // 1,000-message conversation. Keep the root visible on every reply page.
  function pager(offset,total) {
    if (total <= pageSize) return '';
    return `<div class="review-pages">
      <button data-step="-1" ${offset ? '' : 'disabled'}>Newer</button>
      <span>${offset+1}–${Math.min(offset+pageSize,total)} of ${total}</span>
      <button data-step="1" ${offset+pageSize < total ? '' : 'disabled'}>Older</button></div>`;
  }

  function renderList() {
    const open = threads.filter(c => !c.resolved).length;
    const unseen = threads.filter(unread).length;
    $('open-count').textContent = open || '';
    $('unread-count').textContent = unseen || '';
    $('unread-count').title = unseen + ' unread';
    if (panel.hidden) return;
    const rows = threads.filter(matches);
    const focus = list.contains(document.activeElement) && document.activeElement.dataset.id;
    if (page >= rows.length) page = 0;
    list.innerHTML = rows.slice(page,page+pageSize).map(c => {
      const count = children(c).length, badge = unread(c);
      return `<div role="button" tabindex="0" class="thread" data-id="${esc(c.id)}" aria-current="${c.id === active?.id}">
        <div class="thread-meta"><span>${esc(title(c))}</span>${badge ? '<b>' + badge + '</b>' : ''}</div>
        ${message(c,state,board.theme(),true)}
        <div class="thread-foot">${count ? count + (count === 1 ? ' reply' : ' replies') : ''}
          ${c.resolved ? '✓ Resolved by ' + esc(c.resolvedBy) : ''}</div>
      </div>`;
    }).join('') || `<div class="empty-threads">
      <svg width="32" height="32" viewBox="0 0 32 32"><path d="M7 5h18q3 0 3 3v13q0 3-3 3H14l-7 5v-5q-3 0-3-3V8q0-3 3-3ZM10 12h12m-12 5h7"/></svg>
      <strong>No ${filter === 'Mine' ? 'comments for you' : filter.toLowerCase() + ' comments'}</strong>
      <div>${filter === 'Resolved' ? 'Resolved threads will appear here.' : 'Press <kbd>C</kbd> and click a frame to comment.'}</div></div>`;
    list.insertAdjacentHTML('beforeend',pager(page,rows.length));
    if (focus) list.querySelector('[data-id="' + CSS.escape(focus) + '"]')?.focus({preventScroll:true});
  }

  function sidebar(show) {
    panel.hidden = !show;
    $('comments-toggle').setAttribute('aria-expanded',show);
    if (show) renderList();
    board.changed();
  }

  function chooseFilter(value) {
    filter = value;
    for (const b of $('review-filters').children) b.setAttribute('aria-pressed', b.textContent === value);
    list.scrollTop = 0;
    page = 0;
    renderList();
    board.changed();
  }

  $('comment-mode').onclick = toggle;
  $('comments-toggle').onclick = () => sidebar(panel.hidden);
  panel.querySelector('.close').onclick = () => { sidebar(false); $('comments-toggle').focus(); };
  for (const b of $('review-filters').children) b.onclick = () => chooseFilter(b.textContent);
  list.onclick = e => {
    if (e.target.matches('[data-step]')) {
      page += pageSize * Number(e.target.dataset.step);
      list.scrollTop = 0;
      renderList();
      list.firstElementChild.focus();
      return;
    }
    const row = e.target.closest('.thread');
    if (row) jump(comments.get(row.dataset.id));
  };
  list.onkeydown = e => {
    if (e.target.matches('.thread') && ['Enter',' '].includes(e.key)) {
      e.preventDefault();
      e.target.click();
    }
  };

  // Keep pins above interactive surfaces and off the app's input path.
  // Mount only visible pins. No comment markup is rebuilt during pan/zoom.
  function pin(c, x, y, selected, isDraft) {
    const key = c.id || 'draft';
    let el = pins.get(key);
    if (!el) {
      el = document.createElement('button');
      el.className = 'review-pin';
      el.dataset.id = key;
      el.onclick = () => isDraft ? $('draft')?.focus() : open(comments.get(key));
      $('pins').append(el);
      pins.set(key,el);
    }
    if (el.record !== c || el.version !== version) {
      const u = isDraft ? state.me : state.reviewers.get(c.authorId) || { name: c.authorName, color: c.authorColor };
      el.title = isDraft ? 'New comment' : u.name + ' · ' + c.body.slice(0,120);
      el.setAttribute('aria-label', el.title);
      el.style.backgroundColor = u.color;
      const label = initials(u.name);
      if (el.textContent !== label) el.textContent = label;
      el.classList.toggle('unread', !isDraft && !!unread(c));
      el.classList.toggle('resolved', !!c.resolved);
      el.record = c;
      el.version = version;
    }
    el.classList.toggle('active',selected);
    el.style.transform = `translate(${x}px,${y-32}px)`;
  }

  let version = 0;
  function drawPins() {
    if (!threads.length && !active && !pins.size) return;
    const width = stage.clientWidth, height = stage.clientHeight;
    const visible = new Set();
    // An overview can expose the whole room at once. Bound new button
    // creation per paint, prioritizing the selected pin and existing nodes.
    let point, added = 0, deferred = false;
    for (const c of threads) {
      const selected = active?.id === c.id;
      if (!selected && (panel.hidden ? c.resolved : !matches(c))) continue;
      // Only visible frames can require a replacement tree after a theme switch.
      const tile = frame(c);
      if (tile && !selected) {
        const [left,top] = board.toScreen(tile.x,tile.y);
        const [w,h] = board.frameSize(tile);
        const [right,bottom] = board.toScreen(tile.x+w,tile.y+h);
        if (left > width || top > height+36 || right < -36 || bottom < 0) continue;
      }
      const [x,y] = board.toScreen(...world(c));
      if (selected) point = [x,y];
      if (x < -36 || x > width || y < 0 || y > height+36) continue;
      if (!selected && !pins.has(c.id) && added++ >= 128) {
        deferred = true;
        continue;
      }
      visible.add(c.id);
      pin(c,x,y,selected,false);
    }
    if (active?.draft) {
      point = board.toScreen(...world(active.draft));
      visible.add('draft');
      pin(active.draft,...point,true,true);
    }
    for (const [key,el] of pins) if (!visible.has(key)) { el.remove(); pins.delete(key); }
    if (point) place(...point);
    if (deferred) board.changed();
  }

  function place(x,y) {
    const rect = stage.getBoundingClientRect();
    // Stay clear of the Comments card where it floats over the canvas. In
    // Inspect it docks beside the canvas and covers none of it.
    const right = Math.min(rect.right, panel.hidden ? Infinity : panel.getBoundingClientRect().left + 8) - 12;
    const w = dialog.offsetWidth, h = dialog.offsetHeight;
    const px = rect.left+x;
    // For compact components keep the whole subject in view if there is
    // room beside it. Stay next to the pin on large or zoomed-in frames.
    let left = px + 44 + w <= right ? px + 44 : px - w - 12;
    const tile = frame(active.draft || comments.get(active.id));
    if (tile) {
      const [width] = board.frameSize(tile);
      const end = rect.left + board.toScreen(tile.x+width,tile.y)[0] + 14;
      if (end > left && end-px < 280 && end+w <= right) left = Math.max(end,px+44);
    }
    dialog.style.left = clamp(left,8,Math.max(8,right-w)) + 'px';
    dialog.style.top = clamp(rect.top+y-36,rect.top+8,innerHeight-h-12) + 'px';
  }
  const reposition = new ResizeObserver(board.changed);
  reposition.observe(dialog);
  reposition.observe(panel);

  async function request(method, fields) {
    try { await state.call(method,fields); return true; }
    catch (e) { notice('Couldn’t save the comment', e.message); return false; }
  }

  function start(wx,wy,tile) {
    const pending = draft(wx,wy,tile);
    const current = active = { draft: { x:wx,y:wy } };
    dialog.innerHTML = `<div class="thread-head"><strong>${esc(tile?.name || 'Board')}</strong>${tool('close','Close')}</div>`;
    pending.then(data => { current.draft = data; board.changed(); });
    const form = composer(state,'draft','Comment',async (body,mentions) => {
      if (!body) return close();
      const data = await pending;
      if (active !== current) return;
      const ok = await request('AddComment',{comment: { ...data, body, review: {...data.review, mentions} }});
      if (ok && active === current) close();
    });
    dialog.append(form);
    dialog.hidden = false;
    $('draft').focus();
    board.changed();
  }

  function compose(c, original) {
    editing = original;
    const current = active;
    // Suspend the reply form (including its selection and mentions) during edits.
    const form = !original && current.reply || composer(state,original ? 'edit' : 'reply',original ? 'Save' : 'Reply',async (body,mentions) => {
      if (!body) return compose(c);
      const ok = original ? await request('EditComment',{ id:original.id, body, mentions }) :
        await request('AddComment',{comment:{ parentId:c.id, body, theme:board.theme(), review:{mentions} }});
      if (ok && active === current && original) compose(c);
      return ok;
    }, original);
    dialog.querySelector('form')?.remove();
    dialog.append(form);
    if (!original) current.reply = form;
    form.querySelector('textarea').focus({preventScroll:true});
  }

  function renderThread(c) {
    const tile = frame(c);
    const changed = tile && c.previewHash && !Object.values(tile.variants).some(id => board.hash(id) === c.previewHash);
    const messages = $('messages');
    const focused = dialog.contains(document.activeElement) && document.activeElement;
    const id = focused && focused.closest('.comment')?.dataset.id;
    const bottom = messages.scrollHeight - messages.scrollTop - messages.clientHeight < 16;
    dialog.querySelector('.thread-head').innerHTML = `<strong>${esc(title(c))}</strong>
      ${tool('copy','Copy link','t-copy')}
      ${c.resolved ? tool('reopen','Reopen','t-resolve') : tool('resolve','Resolve','t-resolve')}
      ${tool('close','Close')}`;
    const items = children(c);
    if (active.offset >= items.length) active.offset = 0;
    const end = items.length - active.offset;
    const row = m => message(m,state,board.theme(),false,m.id === picker);
    messages.innerHTML = (changed ? '<div class="stale">This frame has changed since the comment.</div>' : '') +
      row(c) + pager(active.offset,items.length) + items.slice(Math.max(0,end-pageSize),end).map(row).join('') +
      (c.resolved ? `<div class="resolved-note">✓ Resolved by ${esc(c.resolvedBy)}</div>` : '');
    if (bottom) messages.scrollTop = messages.scrollHeight;
    if (focused && !focused.isConnected) {
      const target = id ? buttonFor(id, focused.dataset.emoji ? '[data-tool=react]' :
        '[data-tool="' + focused.dataset.tool + '"]') : $(focused.id);
      (target || dialog.querySelector('textarea')).focus({ preventScroll:true });
    }
    if (editing && !comments.has(editing.id)) compose(c);
    if (!active.offset) markRead(c);
  }

  function open(c) {
    stopFollowing();
    if (active?.id === c.id) {
      dialog.querySelector('textarea').focus({preventScroll:true});
      return;
    }
    close();
    active = {id:c.id,offset:0};
    dialog.innerHTML = '<div class="thread-head"></div><div id="messages"></div>';
    dialog.hidden = false;
    compose(c);
    renderThread(c);
    renderList();
    board.changed();
  }

  function jump(c,zoom) {
    if (!c) return notice('This comment is no longer available.');
    stopFollowing();
    const tile = frame(c);
    if (stage.clientWidth - panel.offsetWidth < 480) sidebar(false);
    const width = stage.clientWidth - panel.offsetWidth;
    const [w,h] = tile ? board.frameSize(tile) : [400,400];
    const z = zoom >= .001 && zoom <= 12 ? +zoom :
      clamp(Math.min((width-80)/w,(stage.clientHeight-140)/h),.1,2);
    const centre = ([x,y]) => board.navigate({
      x:x+(panel.offsetWidth/2+Math.min(width*.22,195))/z, y, zoom:z, feature:board.feature(),
    });
    centre(world(c));
    open(c);
    // A linked frame may need the new layout before its pin is known.
    // Keep the thread beside that pin, without undoing a later pan or zoom.
    const thread = active, view = board.viewport();
    pending(c)?.then(() => {
      const now = board.viewport();
      if (thread === active && view.x === now.x && view.y === now.y && view.zoom === now.zoom)
        centre(world(c));
    });
  }

  async function copy(c) {
    try {
      const view = board.viewport();
      const params = new URLSearchParams({thread:c.id, zoom:view.zoom});
      const query = new URLSearchParams({theme:board.theme(),mode:board.workspace(),...board.settings()});
      const { urls } = await state.call('GetShareLinks',{board:app});
      const url = new URL(urls[0],location.href);
      url.search = query;
      url.hash = '/' + (view.feature || 'all') + '?' + params;
      try { await navigator.clipboard.writeText(url.href); notice('Link copied'); }
      catch { window.prompt('Copy thread link',url.href); }
    } catch (e) { notice('Couldn’t copy the thread link', e.message); }
  }

  dialog.onclick = e => {
    const button = e.target.closest('button');
    if (!button) return;
    const action = button.dataset.tool;
    if (action === 'close') return close();
    const c = comments.get(active?.id);
    if (!c) return;
    if (button.dataset.step) {
      active.offset += pageSize * Number(button.dataset.step);
      renderThread(c);
      const messages = $('messages');
      messages.scrollTop = 0;
      messages.querySelector('[data-step]:enabled')?.focus();
      return;
    }
    const item = comments.get(button.closest('.comment')?.dataset.id);
    if (action === 'copy') copy(c);
    if (action === 'resolve' || action === 'reopen') request('ResolveComment',{id:c.id,resolved:!c.resolved});
    if (action === 'edit') compose(c,item);
    if (action === 'delete') {
      if (item.parentId || !children(c).length || confirm('Delete this thread and all replies?')) request('DeleteComment',{id:item.id});
    }
    if (action === 'react') {
      picker = picker === item.id ? null : item.id;
      renderThread(c);
      buttonFor(item.id,picker ? '.reaction' : '[data-tool=react]')?.focus();
    }
    if (button.dataset.emoji) {
      picker = null;
      request('React',{id:item.id,emoji:button.dataset.emoji,active:button.getAttribute('aria-pressed') !== 'true'});
    }
  };
  function buttonFor(id,selector) {
    return $('messages').querySelector('[data-id="' + CSS.escape(id) + '"] ' + selector);
  }

  function route(part) {
    pendingLink = part;
    if (!state.online || !part?.thread) return;
    pendingLink = null;
    const c = comments.get(part.thread);
    if (!c || !onPage(c)) return notice('This comment is no longer available.');
    jump(c,part.zoom);
    active.linked = true;
  }
  document.addEventListener('visibilitychange', () => {
    if (active?.id && !active.offset && comments.has(active.id)) markRead(comments.get(active.id));
  });
  document.addEventListener('keydown', e => {
    if (e.defaultPrevented) return;
    if (commentMode && e.key === 'Enter' && e.target === board.overlay) {
      const tile = board.tile(board.selection());
      if (tile) {
        const [w,h] = board.frameSize(tile);
        start(tile.x+w/2,tile.y+h/2,tile);
      } else {
        const [x,y] = board.toWorld(stage.clientWidth/2,stage.clientHeight/2);
        start(x,y,board.tileAt(x,y));
      }
      e.preventDefault();
      return;
    }
    if (e.key !== 'Escape') return;
    if (editing) compose(comments.get(active.id));
    else if (active || commentMode) close();
    else if (!panel.hidden) panel.querySelector('.close').click();
    else return;
    e.preventDefault();
  });
  board.overlay.addEventListener('pointerdown', () => {
    if (active && !commentMode) close();
  });
  return {
    drawPins, toggle, close, route,
    click(sx,sy,wx,wy,tile) {
      if (!commentMode) return false;
      start(wx,wy,tile);
      return true;
    },
    refresh(type) {
      if (!state.online) mode(false);
      if (type === 'snapshot') reading.clear();
      version++;
      index();
      renderList();
      if (active?.id) {
        const c = comments.get(active.id);
        if (!c || !onPage(c)) close();
        else if (type !== 'reads') renderThread(c);
      }
      if (pendingLink && state.online) route(pendingLink);
      board.changed();
    },
  };
}
