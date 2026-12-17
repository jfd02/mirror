import { unary, watch } from './connect.js';

// One session per tab. Every new Watch replaces all replicated state before
// accepting deltas. Durable writes are never automatically replayed.
export function connect(board, notify) {
  const users = new Map(), cursors = new Map(), comments = new Map();
  const reviewers = new Map(), reads = new Map();
  const state = { users, cursors, comments, reviewers, reads, me: null, online: false, update, call, rename };
  let key = localStorage.getItem('dc.identity');
  if (!/^[0-9a-f]{32}$/.test(key)) {
    key = Array.from(crypto.getRandomValues(new Uint8Array(16)), n => n.toString(16).padStart(2, '0')).join('');
    localStorage.setItem('dc.identity', key);
  }
  const guest = 'Guest ' + key.slice(0, 4).toUpperCase();
  let session, controller, retry, failures = 0, stopped = false;
  let current, sent, timer, lastSend = 0, sending = false;

  async function call(method, fields = {}) {
    if (!state.online) throw new Error('Reconnecting. Please try again in a moment.');
    return unary(method, { session, ...fields }, controller.signal);
  }

  async function rename(name) {
    await call('Rename', { name });
    localStorage.setItem('dc.name', name);
  }

  // Keep only the latest pending sample, even on a slow connection.
  function update(cursor) {
    current = JSON.stringify(cursor);
    schedule();
  }
  function schedule() {
    if (!state.online || !current || current === sent || sending || timer) return;
    timer = setTimeout(async () => {
      timer = null;
      if (current === sent || !state.online) return;
      sending = true;
      lastSend = performance.now();
      sent = current;
      const connection = controller;
      try {
        await call('MoveCursor', { cursor: JSON.parse(current) });
      } catch (e) {
        sent = null;
        if (e.code !== 'resource_exhausted') connection.abort();
      } finally {
        sending = false;
        schedule();
      }
    }, Math.max(0, 40 - (performance.now() - lastSend)));
  }

  function cursor(c, age = 0) {
    if (c.userId === state.me.id) return;
    const previous = cursors.get(c.userId);
    const now = performance.now();
    // Proto JSON omits zero coordinates.
    const next = { x: 0, y: 0, ...c, seen: now - age };
    const sample = { x:next.x, y:next.y, time:now, previewId:c.previewId, section:c.section,
      relative:c.relative, px:c.px, py:c.py };
    if (previous && !c.hidden && !previous.hidden && previous.viewport?.feature === c.viewport?.feature) {
      const samples = previous.samples;
      samples.push(sample);
      if (samples.length > 6) samples.shift();
      next.samples = samples;
    } else next.samples = [sample];
    cursors.set(c.userId, next);
  }

  function receive(ev) {
    if (ev.snapshot) {
      const snap = ev.snapshot;
      users.clear(); cursors.clear(); comments.clear();
      reviewers.clear(); reads.clear();
      for (const u of snap.reviewers || []) reviewers.set(u.id, u);
      for (const r of snap.reads || []) reads.set(r.id, Number(r.throughMs));
      state.me = snap.self;
      for (const u of snap.users || []) users.set(u.id, u);
      for (const c of snap.cursors || []) cursor(c, Math.max(0, snap.serverMs - c.atMs));
      for (const c of snap.comments || []) comments.set(c.id, c);
      state.online = true;
      failures = 0;
      notify('snapshot');
      schedule();
    } else if (ev.joined) {
      users.set(ev.joined.id, ev.joined);
      reviewers.set(ev.joined.id, ev.joined);
      if (ev.joined.id === state.me.id) state.me = ev.joined;
      notify('people');
    } else if (ev.leftUserId) {
      users.delete(ev.leftUserId);
      cursors.delete(ev.leftUserId);
      notify('people');
    } else if (ev.cursor) {
      cursor(ev.cursor);
      notify('cursor', ev.cursor.userId);
    } else if (ev.read) {
      reads.set(ev.read.id, Math.max(reads.get(ev.read.id) || 0, Number(ev.read.throughMs)));
      notify('reads');
    } else if (ev.comment || ev.deletedCommentId) {
      if (ev.comment) comments.set(ev.comment.id, ev.comment);
      else comments.delete(ev.deletedCommentId);
      notify('comments');
    }
  }

  async function run() {
    const connection = controller = new AbortController();
    let ping, lastEvent = performance.now();
    try {
      const stored = localStorage.getItem('dc.name')?.trim();
      const name = stored && !/\p{Cc}/u.test(stored) && Array.from(stored).length <= 40 ? stored : guest;
      const joined = await unary('Join', { board, name, identityKey: key }, connection.signal);
      session = joined.session;
      ping = setInterval(() => {
        if (performance.now() - lastEvent > 6000) connection.abort();
        else if (state.online) call('Ping').catch(() => connection.abort());
      }, 1800);
      for await (const ev of watch(session, connection.signal)) {
        if (controller !== connection) return;
        lastEvent = performance.now();
        receive(ev);
      }
    } catch (e) {
      if (!stopped) state.error = e.message;
    } finally {
      connection.abort();
      clearInterval(ping);
      if (controller !== connection) return;
      clearTimeout(timer);
      timer = sent = null;
      state.online = false;
      cursors.clear();
      users.clear();
      notify('offline');
      if (!stopped) {
        const delay = Math.min(10000, 300 * 2 ** failures++);
        retry = setTimeout(run, delay * (0.8 + Math.random() * 0.4));
      }
    }
  }
  window.addEventListener('pagehide', () => {
    stopped = true;
    clearTimeout(retry);
    controller.abort();
  });
  window.addEventListener('pageshow', e => {
    if (e.persisted) { stopped = false; run(); }
  });
  run();
  return state;
}

// Sample slightly behind real time to absorb network and send jitter.
// Limit the initial segment after an idle gap to avoid replaying dead time.
export function interpolate(samples, now, reduced) {
  const time = now - 44;
  if (reduced || time >= samples.at(-1).time) return samples.at(-1);
  for (let i = 1; i < samples.length; i++) {
    const a = samples[i - 1], b = samples[i];
    if (b.time < time) continue;
    const duration = Math.min(44, b.time - a.time);
    const t = duration ? Math.max(0, 1 - (b.time - time) / duration) : 1;
    return { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t };
  }
  return samples[0];
}
