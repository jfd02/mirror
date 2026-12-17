import test from 'node:test';
import assert from 'node:assert/strict';
import { compare, pairs } from '../static/compare-model.mjs';

const image = (width, height, ...pixels) => ({
  width, height, data: new Uint8ClampedArray(new Uint32Array(pixels).buffer),
});
test('pixel share includes alpha and size, omitting space outside both frames', () => {
  const a = image(2, 2, 0, 0, 0, 0);
  const b = image(1, 3, 0, 0xff000000, 0);
  const out = new Uint8ClampedArray(24);
  assert.deepEqual(compare(a, b, out), { total: 5, changed: 4, ratio: .8 });
  assert.equal(out[3], 0);
  assert.equal(out[7], 255);
  assert.equal(out[23], 0);
  assert.equal(compare(a, a).ratio, 0);
});

const tile = (id, hash = 'h') => ({ page: 'page', method: 'Example', shots: { light: { id, hash } } });
test('pair on declaration IDs across reordering and a new theme, never on display name', () => {
  const left = [tile('a'), tile('b'), tile('old')];
  const right = [tile('b'), tile('a', 'other'), tile('new')];
  right[0].shots.dark = { id: 'dark', hash: 'd' };
  left[1].alternate = 'd.png';
  const result = pairs(left, right, '/a/', '/b/', 'light');
  assert.deepEqual(result.map(row => row.state), ['same', 'pending', 'added', 'removed']);
  const [first, second] = pairs(left, right, '/a/', '/b/', 'dark');
  assert.equal(first.left.src, '/a/captures/d.png');
  assert.equal(first.right.src, '/b/shots/dark.png');
  assert.equal(second.left.only, 'Light only');
});
test('no capture is different from a missing declaration', () => {
  const failed = tile('a', '');
  failed.shots.light.reason = 'Invalid constraints';
  failed.shots.dark = { id: 'b', hash: 'ok' };
  const [r] = pairs([failed], [tile('a')], '/a/', '/b/', 'light');
  assert.equal(r.left.reason, 'Invalid constraints');
  assert.equal(r.right.reason, undefined);
  const [swapped] = pairs([tile('a')], [failed], '/b/', '/a/', 'light');
  assert.equal(swapped.right.reason, r.left.reason);
  const [dark] = pairs([failed], [failed], '/a/', '/b/', 'dark');
  assert.equal(dark.left.reason, undefined);
  assert.equal(dark.state, 'same');
  assert.equal(r.state, 'unavailable');
  assert.equal(r.ratio, null);
});
test('keep the same theme and drawable policy if only one build has alternate captures', () => {
  const a = tile('x'), b = tile('x');
  a.alternate = 'dark.png';
  a.shots.light.capture = 'photo.png';
  const [row] = pairs([a], [b], '/a/', '/b/', 'dark');
  assert.equal(row.state, 'same');
  assert.equal(row.left.only, 'Light only');
  assert.equal(row.left.src, '/a/shots/x.png');
});
test('match a validator draw to the other inspection image when only one side resolves photos', () => {
  const a = tile('x', ''), b = tile('x');
  a.shots.light.inspection = 'preview.png';
  a.shots.light.capture = 'photo.png';
  const [row] = pairs([a], [b], '/a/', '/b/', 'light');
  assert.equal(row.left.src, '/a/captures/preview.png');
  assert.equal(row.right.src, '/b/shots/x.png');
  b.shots.light.capture = 'photo.png';
  const [both] = pairs([a], [b], '/a/', '/b/', 'light');
  assert.equal(both.left.src, '/a/captures/photo.png');
  assert.equal(both.state, 'same');
});
test('split theme declarations pair the same way after swapping versions', () => {
  const old = tile('b');
  old.shots.dark = { id: 'a', hash: 'h' };
  const split = [tile('a'), tile('b')];
  const forward = pairs([old], split, '/', '/', 'light');
  const reverse = pairs(split, [old], '/', '/', 'light');
  assert.equal(forward.find(r => r.state === 'added').right.id, 'a');
  assert.equal(reverse.find(r => r.state === 'removed').left.id, 'a');
});
