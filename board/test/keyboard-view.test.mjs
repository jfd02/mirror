import assert from 'node:assert/strict';
import test from 'node:test';
import { keyboardView } from '../static/keyboard-view.js';

const phone = {tile:{x:100,y:300},left:-45,top:-231,width:411,height:891};

test('editing fits the phone inside the canvas and restores the tile camera', () => {
  const camera = {x:-35,y:262,z:1.71};
  const original = {...camera};
  const view = keyboardView(camera, () => [1160,852], () => {});
  view.open(phone);
  assert(camera.z < original.z);
  assert((phone.tile.y + phone.top - camera.y)*camera.z >= 0);
  assert((phone.tile.y + phone.top + phone.height - camera.y)*camera.z <= 852);
  const editing = {...camera};
  view.close({});
  assert.deepEqual(camera,editing);
  view.close(phone);
  assert.deepEqual(camera,original);
});

test('an already visible screen stays put and a manual pan wins on dismissal', () => {
  const camera = {x:0,y:0,z:1};
  const view = keyboardView(camera, () => [1160,1032], () => {});
  view.open(phone);
  assert.deepEqual(camera,{x:0,y:0,z:1});
  view.close(phone);
  camera.x = 100;
  view.open(phone);
  assert(camera.x < 55);
  assert.equal(camera.z,1);
  camera.y += 10;
  const manual = {...camera};
  view.close(phone);
  assert.deepEqual(camera,manual);
});
