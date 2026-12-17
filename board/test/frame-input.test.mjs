import assert from 'node:assert/strict';
import test from 'node:test';
import {replacement} from '../static/frame-input.js';

test('native editor replacements consume UTF-16 offsets without splitting emoji',()=>{
  assert.deepEqual(replacement('a🙂z','a🙃z'),['🙃',1,3]);
  assert.deepEqual(replacement('🙂x','🙂é'),['é',2,3]);
  assert.deepEqual(replacement('👩‍💻','👩'),['',2,5]);
});

test('replay every replacement exactly once through repeated text and composition',()=>{
  let text = '';
  for (const next of ['ab','abab','ababab','abab','aba´b','abaéb','a🙂b','a🙂b','a b','a ','']) {
    const [insert,start,end] = replacement(text,next);
    text = text.slice(0,start)+insert+text.slice(end);
    assert.equal(text,next);
  }
});
