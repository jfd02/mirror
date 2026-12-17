import test from 'node:test';
import assert from 'node:assert/strict';
import { anchorAt, relocate, anchors } from '../static/review/anchors.js';
import { format } from '../static/review/editor.js';

const tree = {
  size: [200,100],
  composables: [
    { name:'Card', bounds:[0,0,200,100] },
    { name:'Label', parent:0, bounds:[20,10,160,30] },
    { name:'Label', parent:0, bounds:[20,60,160,30] },
  ],
  semantics:[{ text:'Title', bounds:[20,10,100,20] }, { text:'Description', bounds:[20,60,80,20] }],
};

test('pin follows its semantic leaf through layout and copy changes', () => {
  const a = anchorAt(tree,.2,.7);
  assert.equal(a.path,'/c-Card:0/c-Label:1/s-text:0');
  assert.deepEqual(relocate(a,tree), [.2,.7]);
  const next = structuredClone(tree);
  next.size = [400,200];
  next.composables.splice(1,0,{ name:'Icon', parent:0, bounds:[10,10,10,10] });
  next.composables.at(-1).bounds = [200,100,160,40];
  next.semantics[1] = { text:'Changed', bounds:[220,100,120,40] };
  assert.deepEqual(relocate(a,next), [.625,.6]);
  const removed = structuredClone(next);
  removed.semantics.pop();
  assert.deepEqual(relocate(a,removed), [.2,.7]);
  assert.deepEqual(anchorAt({},0,1), { x:0,y:1 });
});

test('frame fractions and old absolute offsets across a device change', async () => {
  const tile = { key:'a', x:100, y:200, w:200, h:100 };
  const { draft, world } = anchors({tile:()=>tile, hash:()=> 'a', theme:()=> 'dark',
    frameSize:t=>[t.w,t.h], readTree:async()=>tree});
  const c = await draft(140,270,tile);
  assert.deepEqual(world(c), [140,270]);
  Object.assign(tile,{ x:300, y:20, w:400, h:300 });
  assert.deepEqual(world(c), [380,230]);
  assert.deepEqual(world({...c,review:null}), [340,90]);
});

test('markdown escapes comments, code and mention names', () => {
  assert.equal(format('**<b>** *a* `@<X>` @<X>', [{name:'<X>'}]),
    '<strong>&lt;b&gt;</strong> <em>a</em> <code>@&lt;X&gt;</code> <mark>@&lt;X&gt;</mark>');
});

test('unchanged preview hashes use current layout bounds for both authors and recipients', async () => {
  const tile = {key:'a',x:0,y:0,w:200,h:100};
  let settings = {}, live, reads = 0;
  const board = {tile:()=>tile, hash:()=> 'unchanged', theme:()=> 'dark',
    frameSize:t=>[t.w,t.h], settings:()=>settings, readTree:async()=>tree,
    reviewLayout:()=>{ reads++; return live; }};
  const {draft,world} = anchors(board);
  const original = await draft(40,70,tile);
  const paint = async c => {
    world(c);
    await new Promise(resolve=>setImmediate(resolve));
    return world(c);
  };
  const other = (settings, bounds) => ({size:[tile.w,tile.h],semantics:[
    {text:'Title',bounds:[10,10,80,20]}, {text:settings.locale ? 'Translated' : 'Description',bounds}
  ]});
  settings = {locale:'ar-XB'};
  live = other(settings,[120,50,80,20]);
  assert.deepEqual(await paint(original),[140,60]);
  const rtl = await draft(140,60,tile);
  assert.equal(rtl.review.anchor.path,original.review.anchor.path);
  assert.equal(reads,2);
  assert.deepEqual(await paint(rtl),[140,60]);
  let finish;
  settings = {fontScale:'1.5'};
  live = new Promise(resolve=>finish=resolve);
  world(original);
  settings = {device:'tablet'};
  tile.w = 400;
  live = other(settings,[200,60,100,30]);
  assert.deepEqual(await paint(original),[225,75]);
  finish(other({},[10,30,90,40]));
  assert.deepEqual(await paint(original),[225,75]);
  settings = {};
  live = null;
  tile.w = 200;
  assert.deepEqual(await paint(rtl),[40,70]);
});

test('anonymous live containers cannot steal a frame pin from a different layout', async () => {
  const tile = {key:'a',x:0,y:0,w:400,h:200};
  const {draft} = anchors({
    hash:()=> 'same', theme:()=> 'light', frameSize:()=>[400,200],
    readTree:async()=>({...tree,semantics:[{bounds:[100,50,100,50],click:true}]}),
    reviewLayout:async()=>({size:[400,200],semantics:[
      {bounds:[0,0,400,200]}, {bounds:[100,50,100,100],click:true},
    ]}),
  });
  assert.deepEqual((await draft(120,70,tile)).review.anchor,{x:.3,y:.35});
});
