import assert from 'node:assert/strict';
import test from 'node:test';
import { events } from '../static/collab/connect.js';
import { interpolate } from '../static/collab/session.js';
import { score } from './cursors.mjs';

const frame = (flags, value) => {
  const data = Buffer.from(JSON.stringify(value));
  const header = Buffer.alloc(5);
  header[0] = flags;
  header.writeUInt32BE(data.length, 1);
  return Buffer.concat([header, data]);
};
async function read(chunks) {
  return Array.fromAsync(events(chunks));
}

test('Watch frames split inside headers, JSON and UTF-8 characters', async () => {
  const values = [{ snapshot: {} }, { comment: { body: '🌴' } }];
  const stream = Buffer.concat([...values.map(v => frame(0, v)), frame(2, {})]);
  for (let i = 0; i <= stream.length; i++) {
    assert.deepEqual(await read([stream.subarray(0, i), stream.subarray(i)]), values);
  }
});

test('Watch errors propagate and invalid frames fail before allocation', async () => {
  await assert.rejects(read([frame(2, { error: { code: 'unauthenticated' } })]), { code: 'unauthenticated' });
  await assert.rejects(read([frame(0, {}).subarray(0, 6)]), /unexpectedly/);
  await assert.rejects(read([Buffer.from([0, 255, 255, 255, 255])]), /Invalid/);
  await assert.rejects(read([frame(1, {})]), /Invalid/);
});

test('interpolation stays bounded and respects reduced motion and idle gaps', () => {
  const samples = [{ x: 0, y: 8, time: 100 }, { x: 40, y: 0, time: 140 }];
  assert.deepEqual(interpolate(samples, 164, false), { x: 20, y: 4 });
  assert.equal(interpolate(samples, 160, true).x, 40);
  assert.equal(interpolate(samples, 9000, false).x, 40);
  samples.push({ x: 84, y: 0, time: 10000 });
  assert.equal(interpolate(samples, 10000, false).x, 40);
  assert.equal(interpolate(samples, 10022, false).x, 62);
});

test('cursor replay separates a constant delay from path error', () => {
  const input = [{ time: 0, x: 0, y: 0 }, { time: 100, x: 60, y: 80 }];
  const frames = [0, 25, 50, 75, 100].map(t => ({ time: t+50, board: { x: t*.6, y: t*.8 } }));
  assert.deepEqual(score({ input, frames }, 'board'), {
    lag: 50, p95: 50, alignedP95: 0, stepChangeP95: 0, maxStep: 25, overshoot: 0, finalError: 0,
  });
});

test('coalesces cursor writes in flight, rejoins and replaces stale snapshot data', async t => {
  const { connect } = await import('../static/collab/session.js');
  const storage = new Map();
  const previous = global.fetch;
  const window = global.window = new EventTarget();
  global.localStorage = { getItem: k => storage.get(k), setItem: (k,v) => storage.set(k,v) };
  t.after(() => {
    window.dispatchEvent(new Event('pagehide'));
    global.fetch = previous;
    delete global.window;
    delete global.localStorage;
  });
  let stream, release, joins = 0;
  const writes = [];
  const self = { id: 'self', name: 'Ada', color: '#000000' };
  global.fetch = async (path, { body, signal }) => {
    if (path.endsWith('/Join')) {
      const { identityKey } = JSON.parse(body);
      assert.equal(identityKey, storage.get('dc.identity'));
      return Response.json({ session: 's' + ++joins });
    }
    if (path.endsWith('/Watch')) {
      return new Response(new ReadableStream({
        start(controller) {
          stream = controller;
          const snapshot = { self, users: [self], comments: [{ id: 'thread' + joins }] };
          stream.enqueue(frame(0, { snapshot }));
          signal.addEventListener('abort', () => controller.error(signal.reason));
        },
      }));
    }
    if (path.endsWith('/MoveCursor')) {
      writes.push(JSON.parse(body));
      if (writes.length === 1) await new Promise(resolve => { release = resolve; });
    }
    return Response.json({});
  };
  const until = async predicate => {
    for (let n=0; n<200; n++) {
      if (predicate()) return;
      await new Promise(resolve => setTimeout(resolve, 10));
    }
    assert.fail('session did not converge');
  };
  const state = connect('board', () => {});
  state.update({ x: 1 });
  await until(() => release);
  for (let x=2; x<=100; x++) state.update({ x });
  release();
  await until(() => writes.length === 2);
  assert.deepEqual(writes.map(w => w.cursor.x), [1, 100]);
  state.update({ x: 100 });
  stream.enqueue(frame(2, { error: { code: 'unauthenticated' } }));
  await until(() => joins === 2 && state.online && writes.length >= 3);
  assert.deepEqual([...state.comments.keys()], ['thread2']);
  assert.equal(writes.length, 3);
  assert.equal(writes.at(-1).session, 's2');
});
