import assert from 'node:assert/strict';
import test from 'node:test';
import { alignDialog, appearance, colorsFor, detail, pick, relative, surroundings, visibility } from '../static/inspect-model.js';
import {checks, contrast, findings, literalColors} from "../static/inspect-audit.js";
import { distances } from '../static/inspect-measure.js';

const container = [0,0,150,150];
const title = [12,10,80.5,20];
const label = {text:'Price "now" $5\n', bounds:title, style:{color:'#FF333333'}, token:'Typography.titleMedium'};
const tree = {
  size:[150,150],
  composables:[
    {name:'Card',bounds:container},
    {name:'Surface',bounds:container,parent:0,paint:{radius:[12,12,12,12],fill:'#FFFFFFFF',elevation:'2dp'}},
    {name:'Title',bounds:title,parent:1},
    {name:'Text',bounds:title,parent:2,paint:{padding:[0,12,0,12]}},
    {name:'Text',bounds:[14,34,56,20],parent:1},
    {name:'Image',bounds:[100,10,40,40],parent:1},
  ],
  semantics:[{bounds:container,click:true},label],
};

test('point, semantic permalink and Layers agree on the deepest owner of a text leaf', () => {
  const element = pick(tree,24,16);
  assert.equal(element.semantics,label);
  assert.deepEqual(element,detail(tree,undefined,label));
  assert.deepEqual(element.chain.map(c=>c.index),[3,2,1,0]);
  assert.equal(pick(tree,200,200),null);
  assert.equal(appearance(tree,detail(tree,3)).sem,label);
  assert.equal(appearance(tree,detail(tree,5)).paint.fill,undefined);
  assert.equal(appearance(tree,detail(tree,0)).paint.fill,'#FFFFFFFF');
});

test('nearest projected neighbours exclude diagonal and parent distances', () => {
  const {gaps,insets} = surroundings(tree,detail(tree,3));
  assert.deepEqual(gaps,[Infinity,7.5,4,Infinity]);
  assert.deepEqual(insets,[10,57.5,120,12]);
  assert.deepEqual(distances(title,tree.composables[4].bounds),[[42,30,42,34]]);
  assert.deepEqual(distances(title,container),[[0,20,12,20],[92.5,20,150,20],[52.25,0,52.25,10],[52.25,30,52.25,150]]);
  assert.equal(distances([0,0,10,10],[13,14,10,10]).length,2);
});

test('keep exact color aliases and prefer the role in the app theme', () => {
  const theme = {ColorScheme:{onSurface:'#FF333333'},Palette:{icon:'#FF333333',textSecondary:'#FF333333'}};
  assert.deepEqual(colorsFor('#FF333333',theme,'Content'),[
    'Palette.textSecondary','MaterialTheme.colorScheme.onSurface','Palette.icon']);
  assert.deepEqual(colorsFor('#80333333',theme,'Content'),[]);
});


test('only a consistent standalone window offset can translate the recorded calls', () => {
  const dialog = {
    dialog:true, windows:[{}],
    composables:[{bounds:[64,24,83,28],name:'Text'}, {bounds:[64,84,56,21],name:'Text'}],
    semantics:[{bounds:[24,24,83,28],style:{}},{bounds:[24,84,56,21],style:{}}],
  };
  const aligned = alignDialog(dialog);
  assert.deepEqual(aligned.composables.map(c=>c.bounds),dialog.semantics.map(s=>s.bounds));
  assert.equal(pick(aligned,30,30).index,0);
  const windows = {...dialog,windows:[{},{}]};
  assert.equal(alignDialog(windows),windows);
  dialog.semantics[0].bounds[0] = 30;
  assert.equal(alignDialog(dialog),dialog);
});
test('topmost placed layout wins over smaller, clipped and invisible calls',()=>{
  const t = {size:[150,150],composables:[
    {name:'Column',bounds:container,order:0},
    {name:'BottomBar',bounds:[0,80,150,70],parent:0,order:8},
    {name:'Row',bounds:[0,50,150,60],parent:0,order:1},
    {name:'Text',bounds:[10,65,80,36],parent:2,order:2},
    {name:'Text',bounds:container,alpha:0,order:12},
    {name:'Text',bounds:container,placed:false,order:13},
    {name:'Text',bounds:container,clip:[0,0,0,0],order:14},
    {name:'Box',bounds:container,hidden:true,order:15},
    {name:'Icon',bounds:title,parent:7,order:16},
  ],semantics:[{owner:3,bounds:[10,65,80,36],text:'Covered'}]};
  assert.equal(pick(t,28,24).index,0);
  assert.equal(pick(t,28,80).index,1);
  assert.deepEqual(pick(t,28,79).bounds,[10,65,80,15]);
  assert.equal(visibility(t,3),'clipped');
  assert.equal(visibility(t,8),'hidden');
  assert.equal(detail(t,8).hidden,true);
  assert.equal(pick(t,150,100),null);
});

test('same rectangle stays with its own semantic owner and merges only across an explicit boundary',()=>{
  const t = {size:[150,150],composables:[
    {name:'Card',bounds:container},
    {name:'IconButton',bounds:title,parent:0},
    {name:'Icon',bounds:title,parent:1},
  ],semantics:[
    {bounds:container,click:true,owner:0,merge:true,depth:1},
    {bounds:title,click:true,owner:1,merge:true,depth:2,touch:[12,10,82,48]},
    {bounds:title,role:'Image',desc:'Back',owner:2,depth:3},
    {bounds:[10,55,30,20],text:'Other',owner:0,depth:2},
  ]};
  const icon = pick(t,15,15);
  assert.equal(icon.name,'Icon');
  assert.equal(icon.click,undefined);
  assert.deepEqual(icon.merged.labels,['Back']);
  const button = relative(t,icon,true);
  assert.equal(button.desc,undefined);
  assert.equal(relative(t,button,false).desc,'Back');
  // The icon inside a button reports no touch target; the button does when it is selected.
  assert(!checks(icon,appearance(t,icon)).some(([,text])=>/target/i.test(text)));
  assert(checks({...icon,semantics:{}},{sem:{role:'Image'}}).some(([warn])=>warn));
});

test('contrast blends alpha and requires a known solid background',()=>{
  assert.equal(contrast('#FF000000',['#FFFFFFFF']),21);
  assert.equal(contrast('#00000000',['#FFFFFFFF']),1);
  assert(Math.abs(contrast('#80000000',['#FFFFFFFF'])-4)<.05);
  const t = {text:{size:'16sp'},paint:{content:'#FF888888'}};
  assert.deepEqual(checks({chain:[]},t),[]);
  assert(checks({chain:[{},{paint:{fill:'#FFFFFFFF'}}]},t)[0][0]);
});

test('theme findings distinguish a literal in this call from child content',()=>{
  assert.deepEqual(literalColors('Box(Modifier.background(Color(0xFF11_2233))) { Text(color=Color(0xFF000000)) }'),['#FF112233']);
  const results = findings({paint:{padding:[0,8,3,0],radius:[8,8,8,8]}},
    {Shapes:{small:[8,8,8,8]},Spacing:{grid:'4dp',medium:'8dp'}},'Text(color=Color(0xFF112233))');
  assert.deepEqual(results.map(r=>r[0]),[true,false,false,true]);
  assert.match(results[3][1],/Off 4dp grid/);
});

test('unordered wrappers cannot jump above children from a separate composition table',()=>{
  const t = {size:[150,150],composables:[
    {name:'Text',bounds:title,order:1},
    {name:'Provider',bounds:container},
    {name:'Theme',bounds:container,parent:1},
    {name:'LazyRow',bounds:container,parent:2,order:0},
  ]};
  assert.equal(pick(t,15,15).name,'Text');
});

test('paused layouts retain offset children outside an unclipped parent', () => {
  const live = {
    layouts:true, size:[150,150],
    composables:[
      {name:'Layout',bounds:[0,0,150,8],order:0},
      {name:'Layout',bounds:[0,10,120,20],parent:0,order:1},
    ],
    semantics:[{...label,owner:1}],
  };
  assert.equal(pick(live,24,16).text,label.text);
  assert.equal(pick(live,24,151),null);
  assert.equal(pick({...live,layouts:false},24,16),null);
});

test('nested lazy viewports reconnect detached items regardless of table order',()=>{
  const tables = [
    [{name:'Card',bounds:[-10,20,110,64]}, {name:'Text',bounds:[4,30,80,30],parent:0}],
    [{name:'Section',bounds:[0,10,150,80]}, {name:'LazyRow',bounds:[10,20,140,64],parent:0}],
    [{name:'Box',bounds:container}, {name:'LazyColumn',bounds:[0,0,150,70],parent:0},
      {name:'TopBar',bounds:[0,0,150,40],parent:0}],
  ];
  for (const order of [[0,1,2],[0,2,1],[1,0,2],[1,2,0],[2,0,1],[2,1,0]]) {
    const composables = [];
    for (const i of order) {
      const parent = composables.length;
      composables.push(...tables[i].map(c=>Object.freeze(c.parent==null ? c : {...c,parent})));
    }
    const sem = {text:'Title',bounds:[4,30,80,30]};
    const t = {size:[150,150],composables,semantics:[sem]};
    const el = pick(t,20,45);
    assert.equal(el.semantics,sem);
    assert.deepEqual(el.chain.map(c=>c.name),['Text','Card','LazyRow','Section','LazyColumn','Box']);
    assert.deepEqual(el,detail(t,undefined,sem));
    assert.equal(relative(t,relative(t,el,true),true).name,'LazyRow');
    assert.deepEqual(el.bounds,[10,40,74,20]);
    assert.equal(pick(t,20,39).name,'TopBar');
    assert.equal(pick(t,9,45).name,'Section');
    assert.equal(pick(t,20,70).name,'Box');
  }
});

test('later sibling subtrees cover earlier descendants, subject to clipping and visibility',()=>{
  const t = {size:[150,150],composables:[
    {name:'Box',bounds:container},
    {name:'Column',bounds:container,parent:0},
    {name:'Card',bounds:container,parent:1},
    {name:'Text',bounds:title,parent:2},
    {name:'Surface',bounds:container,parent:0,clip:[0,0,50,50]},
    {name:'Icon',bounds:[20,10,10,10],parent:4},
    {name:'Card',bounds:container,parent:0,alpha:0},
    {name:'Text',bounds:title,parent:6},
  ]};
  assert.equal(pick(t,25,15).name,'Icon');
  assert.equal(pick(t,45,15).name,'Surface');
  assert.equal(pick(t,55,15).index,3);
  assert.equal(visibility(t,3),'clipped');
  assert.equal(visibility(t,7),'hidden');
});

test('detached Scaffold bars stay above the body when a lazy row extends behind them',()=>{
  const t = {size:[150,150],composables:[
    {name:'BottomBar',bounds:[0,120,150,30]},
    {name:'Icon',bounds:[10,125,20,20],parent:0},
    {name:'Body',bounds:container},
    {name:'LazyColumn',bounds:[0,0,150,120],parent:2},
    {name:'LazyRow',bounds:[0,80,150,100]},
    {name:'Card',bounds:[10,80,80,90]},
    {name:'Text',bounds:[10,105,80,30],parent:5},
    {name:'Theme',bounds:container},
    {name:'Scaffold',bounds:container,parent:7},
  ]};
  assert.deepEqual(pick(t,15,110).bounds,[10,105,80,15]);
  assert.equal(pick(t,15,127).name,'Icon');
  assert.equal(pick(t,65,123).name,'BottomBar');
});

test('a detached scrolling body can have horizontal insets inside Scaffold',()=>{
  const t = {size:[150,150],composables:[
    {name:'Column',bounds:[10,0,130,200]},
    {name:'Text',bounds:title,parent:0},
    {name:'Scaffold',bounds:container},
  ],semantics:[label]};
  assert.equal(pick(t,15,15).semantics,label);
  assert.equal(pick(t,5,15).name,'Scaffold');
  assert.deepEqual(detail(t,0).bounds,[10,0,130,150]);
});

test('small layers over an image leave holes and keep its whole box',()=>{
  const t = {size:[411,300],composables:[
    {name:'Box',bounds:[0,0,411,190.5],order:0},
    {name:'Image',bounds:[0,0,411,190.5],parent:0,order:1},
    {name:'IconButton',bounds:[357,18,40,40],parent:0,order:2},
    {name:'Row',bounds:[15,157.5,83,24],parent:0,order:3},
    {name:'Image',bounds:[15,157.5,24,24],parent:3,order:4},
    {name:'Image',bounds:[39,162,59,15],parent:3,order:5},
    {name:'Bar',bounds:[0,150,411,150],order:6},
  ]};
  t.composables[6].bounds = [0,180,411,120];
  // Between the two logo images, where the uncovered strip is 4.5dp tall.
  assert.equal(pick(t,200,160).index,1);
  assert.deepEqual(pick(t,200,160).bounds,[0,0,411,180]);
  assert.equal(visibility(t,1),'clipped');
  t.composables.pop();
  const open = {...t,composables:[...t.composables]};
  assert.deepEqual(pick(open,200,160).bounds,[0,0,411,190.5]);
  assert.equal(visibility(open,1),'');
});
