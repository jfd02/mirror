import {test} from 'node:test';
import assert from 'node:assert/strict';
import {relativePoint,localPoint} from '../static/collab/coordinates.js';
import {anchor,devicePage} from '../static/settings.js';

const a = {key:'a',x:10,y:10,w:30,h:50};
const b = {key:'b',x:110,y:120,w:10,h:10};
const size = t=>[t.w,t.h];
test('Selection, pointer, centre in order',()=>{
  assert.equal(anchor([a,b],a,[115,124],[115,125]),a);
  assert.equal(anchor([a,b],null,[30,15],[115,125]),a);
  assert.equal(anchor([a,b],null,[0,0],[115,125]),b);
});
test('Live-only fallback and pin offsets use the original shelf dimensions',async()=>{
  const tile = {...a,variants:{light:'a'}};
  const load = devicePage({tiles:[tile],sections:[],previews:{a:{}},live:['a'],
    devices:{tablet:{screen:[1280,800],tiles:[[0,0,1280,800]],sections:[]}}});
  const settings = {device:'tablet',fontScale:'1.0',locale:'declared'};
  const tablet = await load(settings);
  tablet.apply();
  assert.equal(tablet.resolve('a').badge,'30 × 50');
  const live = await load({...settings,fontScale:'1.3'});
  assert.deepEqual(live.resolve('a').declaredSize,[30,50]);
});
test('Resolve a cursor in the receiving layout, including negative offsets in gutters',()=>{
  const board = {tile:id=>id==='a'?b:null,frameSize:size,sections:()=>[b]};
  const frame = relativePoint(25,20,a,[a],size);
  assert.equal(frame.previewId,'a');
  assert.deepEqual(localPoint(frame,board),{time:undefined,x:115,y:122});
  const outside = relativePoint(7,60,null,[a],size);
  assert.equal(outside.section,1);
  assert.deepEqual(localPoint(outside,board),{time:undefined,x:109,y:130});
  assert.deepEqual(localPoint({x:3,y:4},board),{x:3,y:4});
});
test('Apply an alternate shelf atomically and restore the same tile objects',async()=>{
  const tile = {...a}, section = {...a,color:2};
  const page = {live:['a'],previews:{a:{size:[30,50]}}, tiles:[tile],sections:[section],
    devices:{tablet:{screen:[1280,800],tiles:[[20,44,30,50]],sections:[[10,5,90,100,5]]}}};
  const load = devicePage(page);
  const full = {device:'tablet',fontScale:'1.0',locale:'declared'};
  const tablet = await load(full);
  assert.deepEqual(tile,a);
  tablet.apply();
  assert.equal(tile.y,44);
  assert.equal(section.color,5);
  assert.equal(tablet.resolve('a').badge,'30 × 50');
  assert.deepEqual(tablet.resolve('a').screen,[0,0]);
  const dynamic = await load({...full,locale:'ar-XB'});
  assert.deepEqual(dynamic.resolve('a').screen,[1280,800]);
  (await load({...full,device:'declared'})).apply();
  assert.deepEqual(tile,a);
  assert.deepEqual(section,{...a,color:2});
});
test('Recordings are only used at their declared device and theme',async()=>{
  const previews = {a:{size:[30,50]},b:{size:[10,10]}};
  const tiles = [{...a,variants:{light:'a'}},{...b,variants:{light:'b'}}];
  const tablet = {screen:[1280,800],tiles:[[0,0,1280,800],[1290,0,10,10]],sections:[]};
  const load = devicePage({onDemandPictures:true,tiles,previews,sections:[],live:['a'],devices:{tablet}});
  const settings = {device:'tablet',fontScale:'1.0',locale:'declared'};
  const device = await load(settings);
  assert.deepEqual(device.resolve('a'),{screen:[1280,800],badge:'',dynamic:true,declaredSize:[30,50]});
  assert.equal(device.resolve('b').badge,'10 × 10');
  const declared = await load({...settings,device:'declared'});
  assert(!declared.resolve('a').dynamic);
  assert.deepEqual(declared.resolve('a',true),{screen:[0,0],badge:'',dynamic:true,declaredSize:[30,50]});
});
