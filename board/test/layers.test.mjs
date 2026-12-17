import assert from 'node:assert/strict';
import test from 'node:test';
import { frameVariants, pills, populate, variantTags } from '../static/layers.js';

test('equal-bounds chains stop at branching calls and unequal child bounds', () => {
  const bounds = [0, 0, 80, 80];
  const calls = [
    { name: 'Theme', bounds },
    { name: 'Provider', bounds, parent: 0 },
    { name: 'Card', bounds, parent: 1 },
    { name: 'Image', bounds, parent: 2 },
    { name: 'Row', bounds, parent: 2 },
    { name: 'Title', bounds: [0, 0, 70, 30], parent: 4 },
  ];
  const semantics = [
    { text: 'A title', bounds: [3, 2, 60, 25] },
    { role: 'Image', bounds: [0, 0, 80, 80] },
    { desc: 'Outside', bounds: [0, 90, 4, 3] },
  ];
  const frame = { children: [] };
  populate(frame, { composables: calls, semantics });
  const card = frame.calls[0];
  assert.equal(card.name, 'Card');
  assert.deepEqual(card.outer, ['Theme','Provider']);
  assert.equal(card, frame.calls[2]);
  assert.deepEqual(card.children.map(n => n.name), ['Image','Row']);
  assert.equal(frame.calls[4].children[0].name, 'Title');
  assert.equal(frame.leaves.get(semantics[0]).parent, frame.calls[5]);
  assert.equal(frame.leaves.get(semantics[1]).parent, frame.calls[3]);
  assert.equal(frame.leaves.get(semantics[2]).parent, frame);
});

test('variant pills omit default scale and preserve distinct annotations', () => {
  assert.deepEqual(pills({ name: '', fontScale: 1 }), []);
  assert.deepEqual(pills({ night: true, fontScale: 1.5, locale: 'fr', group: 'Wide', device: 'tablet', name: 'Feed' }),
    ['1.5×', 'tablet', 'fr', 'Wide', 'Feed']);
});

test('frame pills omit shared properties and redundant theme and scale labels', () => {
  const base = { group: 'Controls', locale: 'fr', fontScale: 1 };
  assert.deepEqual(variantTags([
    { ...base, name: 'default' },
    { ...base, night: true, name: 'Dark theme' },
    { ...base, fontScale: 2, name: 'large font' },
    { ...base, name: 'Light theme' },
  ]), [[], [], ['2×'], []]);
  assert.deepEqual(variantTags([base]), [[]]);
});

test('frame variants distinguish parameters, wallpaper and identical annotations', () => {
  const variants = [
    { method: 'Sample', previewIndex: 0 }, { method: 'Sample', previewIndex: 1 },
    { method: 'Paper', wallpaper: 2 }, { method: 'Paper', wallpaper: 5 },
    { method: 'Duplicate' }, { method: 'Duplicate' },
  ];
  const tags = frameVariants(variants).map(v => v.visibleTags);
  assert.deepEqual(tags.slice(0,2), [['#1'],['#2']]);
  for (let i = 0; i < tags.length; i += 2) assert.notDeepEqual(tags[i], tags[i+1]);
});
