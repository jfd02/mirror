import { test } from 'node:test';
import assert from 'node:assert/strict';
import { coversZoom } from '../static/board-zoom.mjs';

const camera = {x: 80, y: 40, z: 0.5};
const tile = {key: 'frame', x: 120, y: 60, w: 120, h: 60};
const covered = (frame, reference = false) =>
  coversZoom(20, 10, .6, 100, 50, camera, [frame], () => reference);

test('zooming out reuses the replay when only margins or overlay references are exposed', () => {
  assert(covered(tile));
  assert(covered({...tile, x: 100}, true));
});

test('zooming out refreshes even one newly exposed edge of a recording', () => {
  for (const delta of [{x:119}, {y:59}, {w:121}, {h:61}]) {
    assert(!covered({...tile, ...delta}));
  }
});

test('only the visible part of a clipped frame needs coverage', () => {
  const clipped = {...tile, x: 0};
  assert(coversZoom(0, 0, .9, 100, 50, camera, [clipped], () => false));
  assert(!coversZoom(1, 0, .9, 100, 50, camera, [clipped], () => false));
});
