import { localPoint } from './collab/coordinates.js';
import { connect, interpolate } from './collab/session.js';
import { initComments } from './comments.js';
import { $, editingText, esc, initials, notice } from './ui.js';

export function initPresence(app, board) {
  const state = connect(app, onEvent);
  const comments = initComments(board, state, app, stop);
  const reduced = matchMedia('(prefers-reduced-motion: reduce)');
  const views = new Map();
  const locations = new Map();
  let pointer, following, offer, dismiss, animation, fade;
  // The board's address on the network, which Copy link uses so the link
  // opens on other computers. Localhost links work only on this one.
  let shareBase, loadingShare = false;
  function loadShareBase() {
    if (shareBase || loadingShare || !state.online) return;
    loadingShare = true;
    state.call('GetShareLinks', { board: app })
      .then(({ urls }) => { shareBase = urls?.[0] || null; })
      .catch(() => {})
      .finally(() => { loadingShare = false; });
  }

  function featurePeople() {
    const groups = new Map();
    locations.clear();
    for (const [id, c] of state.cursors) {
      if (!c.viewport || !state.users.has(id)) continue;
      const slug = c.viewport.feature || '';
      locations.set(id, slug);
      if (!groups.has(slug)) groups.set(slug, []);
      groups.get(slug).push(state.users.get(id));
    }
    board.people(groups);
  }

  function onEvent(type, id) {
    if (type === 'cursor') {
      const viewport = state.cursors.get(id)?.viewport;
      if (locations.get(id) !== (viewport && (viewport.feature || ''))) featurePeople();
      if (following === id) jump(id, true);
      animate();
      return;
    }
    if (type !== 'comments' && type !== 'reads') {
      if (!state.users.has(following || offer)) stop();
      if (following) $('following').textContent = 'Following ' + state.users.get(following).name + ' · Stop (Esc)';
      for (const el of document.querySelectorAll('[data-online]')) el.hidden = !state.online;
      loadShareBase();
      $('connection').textContent = state.online ? '' : 'Reconnecting…';
      $('connection').title = state.online ? '' : state.error || '';
      if (!state.online) closeRoster();
      renderPeople();
      featurePeople();
      animate();
    }
    comments.refresh(type);
  }

  function publish() {
    const [x, y] = pointer ? board.toWorld(...pointer) : [0, 0];
    state.update({ x, y, ...pointer && board.relative(x,y), hidden: !pointer, viewport: board.viewport(), selection: board.selection() });
  }
  for (const event of ['pointerdown', 'pointermove']) {
    board.overlay.addEventListener(event, e => {
      pointer = [e.offsetX, e.offsetY];
      publish();
    });
  }
  board.overlay.addEventListener('pointerleave', () => { pointer = null; publish(); });
  for (const event of ['wheel', 'pointerdown']) board.overlay.addEventListener(event, stop);

  function animate() {
    if (!animation) animation = requestAnimationFrame(paint);
  }

  function createView(user) {
    const cursor = document.createElement('div');
    cursor.className = 'cursor';
    cursor.innerHTML = '<svg width="22" height="25" viewBox="-2 -2 22 25"><path d="M0 0 L5 19 L9 11 L18 9 Z" stroke="white" stroke-width="1.6" stroke-linejoin="round" fill="currentColor"/></svg><span></span>';
    cursor.style.color = user.color;
    const outline = document.createElement('div');
    outline.className = 'peer-selection';
    outline.style.borderColor = user.color;
    $('pointers').append(outline, cursor);
    const view = { cursor, label: cursor.lastChild, outline };
    views.set(user.id, view);
    return view;
  }

  // Cursor motion only updates compositor transforms. Tile overlays and the
  // comment list don't need a repaint for every incoming sample.
  function paint() {
    animation = null;
    clearTimeout(fade);
    const now = performance.now();
    let wake = Infinity;
    for (const [id, view] of views) {
      if (!state.cursors.has(id)) {
        view.cursor.remove();
        view.outline.remove();
        views.delete(id);
      }
    }
    for (const [id, c] of state.cursors) {
      const u = state.users.get(id);
      if (!u) continue;
      const { cursor, label, outline } = views.get(id) || createView(u);
      if ((c.viewport?.feature || '') !== board.feature()) {
        cursor.hidden = outline.hidden = true;
        continue;
      }
      const tile = c.selection && board.tile(c.selection);
      outline.hidden = !tile;
      if (tile) {
        const [x, y, w, h] = board.bounds(tile);
        outline.style.transform = 'translate(' + x + 'px,' + y + 'px)';
        outline.style.width = w + 'px';
        outline.style.height = h + 'px';
      }
      const age = now - c.seen;
      cursor.hidden = Boolean(c.hidden || age >= 9000);
      if (cursor.hidden) continue;
      if (label.textContent !== u.name) {
        label.textContent = u.name;
        label.style.backgroundColor = u.color;
      }
      const p = interpolate(c.samples.map(s => localPoint(s,board)), now, reduced.matches);
      const [x, y] = board.toScreen(p.x, p.y);
      cursor.style.transform = 'translate3d(' + x + 'px,' + y + 'px,0)';
      cursor.classList.toggle('idle', age >= 5000);
      if (age < 44 && !reduced.matches) animate();
      wake = Math.min(wake, (age < 5000 ? 5000 : 9000) - age);
    }
    if (!animation && wake < Infinity) fade = setTimeout(animate, wake + 1);
  }

  function stop() {
    clearTimeout(dismiss);
    following = offer = null;
    $('following').hidden = true;
    $('stage').classList.remove('following');
  }

  function jump(id, live) {
    const u = state.users.get(id);
    const viewport = state.cursors.get(id)?.viewport;
    if (!u || !viewport) {
      stop();
      notice('Waiting for a shared viewport.');
      return;
    }
    const current = board.viewport();
    const selection = state.cursors.get(id)?.selection || "";
    const settingsChanged = ['device','locale','fontScale'].some(k => viewport[k] && viewport[k] !== current[k]);
    if (settingsChanged || board.selection() !== selection || viewport.theme && viewport.theme !== current.theme || current.feature !== (viewport.feature || '') || current.zoom !== viewport.zoom || current.x !== (viewport.x ?? 0) || current.y !== (viewport.y ?? 0)) {
      board.navigate({ ...viewport, selection });
    }
    if (following === id && live) return;
    closeRoster();
    stop();
    if (live) following = id;
    else {
      offer = id;
      dismiss = setTimeout(stop, 6000);
    }
    $('following').hidden = false;
    $('following').textContent = live ? 'Following ' + u.name + ' · Stop (Esc)' : 'Follow ' + u.name;
    $('stage').classList.toggle('following', live);
    $('stage').style.setProperty('--peer', u.color);
  }
  $('following').onclick = () => following ? stop() : jump(offer, true);

  function renderPeople() {
    const peers = [...state.users.values()].filter(u => u.id !== state.me?.id);
    const stack = state.online ? [state.me, ...peers.slice(0, 3)] : [];
    $('avatars').innerHTML = stack.map(u => {
      const action = u === state.me ? 'Edit your name' : 'Jump to ' + u.name;
      return `<button class="avatar" data-id="${esc(u.id)}" title="${esc(action)}" aria-label="${esc(action)}"
        style="background:${esc(u.color)}">${esc(initials(u.name))}</button>`;
    }).join('');
    $('count').textContent = String(state.users.size);
    $('count').setAttribute('aria-label', 'People on board: ' + state.users.size);
    $('members').innerHTML = peers.map(u => `<div class="member" data-id="${esc(u.id)}">
      <span class="avatar" style="background:${esc(u.color)}">${esc(initials(u.name))}</span>
      <span>${esc(u.name)}</span><button>Jump</button><button data-follow>Follow</button></div>`).join('');
  }

  function closeRoster() {
    $('roster').hidden = true;
    $('count').setAttribute('aria-expanded', 'false');
  }
  function toggleRoster() {
    if (!$('roster').hidden) return closeRoster();
    $('roster').hidden = false;
    $('count').setAttribute('aria-expanded', 'true');
    $('my-name').value = state.me.name;
    $('my-name').select();
  }
  $('count').onclick = toggleRoster;
  $('avatars').onclick = e => {
    const id = e.target.closest('button')?.dataset.id;
    if (id === state.me.id) toggleRoster();
    else if (id) jump(id, false);
  };
  $('members').onclick = e => {
    if (e.target.matches('button')) jump(e.target.closest('.member').dataset.id, e.target.hasAttribute('data-follow'));
  };
  $('rename').onsubmit = async e => {
    e.preventDefault();
    const name = $('my-name').value.trim();
    if (!name) return notice('Enter a name first.');
    try {
      await state.rename(name);
      closeRoster();
      $('count').focus();
    } catch (e) { notice('Couldn’t save your name', e.message); }
  };
  window.addEventListener('pointerdown', e => {
    if (!e.target.closest('#people, #roster')) closeRoster();
  });
  window.addEventListener('keydown', e => {
    if (e.key !== 'Escape' || editingText(e.target)) return;
    if (!$('roster').hidden) { closeRoster(); $('count').focus(); }
    else if (following || offer) stop();
    else return;
    e.preventDefault();
    e.stopImmediatePropagation();
  }, true);
  return {
    ...comments,
    stop,
    shareBase: () => shareBase || null,
    frame(ctx) {
      comments.drawPins(ctx);
      publish();
      if (views.size || state.cursors.size) {
        // Pan and zoom must affect the overlay in this same board frame.
        cancelAnimationFrame(animation);
        paint();
      }
    },
  };
}
