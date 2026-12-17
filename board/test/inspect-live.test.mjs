import test from 'node:test';
import assert from 'node:assert/strict';
import {liveInspection} from '../static/inspect-live.js';
import {colorsFor, componentDetails, pick} from '../static/inspect-model.js';
import {findings} from '../static/inspect-audit.js';
import {componentOrigin} from '../static/inspect-origin.mjs';

const button = [0,0,80,40], label = [15,12,50,16];
const style = {size:'14sp',weight:600,lineHeight:'16sp',letterSpacing:'1sp',family:'sans-serif'};
const paint = {fill:'#FF102030',radius:[20,20,20,20]};
const tokens = {Typography:{labelLarge:style},Palette:{surface:paint.fill}};
const layout = {
  layouts:true, size:[80,38],
  composables:[
    {name:'ConfirmButton',bounds:button,site:['Dialog.kt','caller',21],declaration:['Button.kt','kit',64],order:0},
    {bounds:button,parent:0,order:0,paint},
    {bounds:label,parent:1,order:1},
  ],
  semantics:[
    {bounds:button,owner:1,role:'Button',depth:1,click:true,merge:true},
    {bounds:label,owner:2,text:'Confirm',depth:2,style:{...style,color:'#FFFAFAFA'}},
  ],
};
const recording = {
  size: layout.size,
  composables: [{name:'ConfirmButton',bounds:button,file:'ui/Dialog.kt',line:21,paint},{name:'Text',bounds:label,parent:0}],
  semantics: layout.semantics.map((sem,i)=>({...sem,owner:i})),
};
const sources = {
  'Dialog.kt#caller':{file:'ui/Dialog.kt',pkg:'project.ui',module:'feature/'},
  'Button.kt#kit':{file:'shared/Button.kt',pkg:'project.shared',module:'shared/',functions:{ConfirmButton:[60]}},
};

test('matching paused geometry and semantics keep the recorded call hierarchy', () => {
  const tree = liveInspection(layout,recording,sources,tokens,true);
  assert.equal(tree.matched,true);
  assert.equal(tree.live,true);
  assert.equal(pick(tree,32,22).name,'Text');
  assert.equal(componentDetails(tree,pick(tree,32,22)).component.name,'ConfirmButton');
});

test('a changed screen keeps live paint and typography and resolves its own call', () => {
  const later = {...layout,semantics:layout.semantics.map(s=>s.text ? {...s,text:'Continue'} : s)};
  const tree = liveInspection(later,recording,sources,tokens,true);
  assert.equal(tree.matched,undefined);
  const picked = pick(tree,32,22);
  const data = componentDetails(tree,picked);
  assert.equal(picked.text,'Continue');
  assert.equal(data.component.name,'ConfirmButton');
  assert.equal(data.component.file,'ui/Dialog.kt');
  assert.equal(data.component.origin,'App design system');
  assert.equal(data.sem.token,'Typography.labelLarge');
  assert.deepEqual(data.paint,{...paint,content:'#FFFAFAFA',border:undefined,elevation:undefined,shape:undefined});
});

test('design-system origin follows module or package and keeps Compose library badges', () => {
  const caller = {module:'feature/'};
  assert.equal(componentOrigin('example.Button',{file:'feature/Button.kt',pkg:'example.ui_kit',module:'feature/'},caller),'App design system');
  assert.equal(componentOrigin('example.Button',{file:'feature/Button.kt',pkg:'example.feature',module:'feature/'},caller),'App');
  for (const [name,origin] of [['material3','Material 3'],['material','Material'],['foundation','Foundation'],['ui','Compose']]) {
    assert.equal(componentOrigin('androidx.compose.'+name+'.Component'),origin);
  }
});

test('gradient fills match the whole ordered theme token', () => {
  const stops = ['#FF000001','#FF000002','#FF000003','#FF000004'];
  const palette = {Palette:{interactivePrimary:stops,accent:'#FF000005'}};
  assert.deepEqual(colorsFor([...stops],palette,'Fill'),['Palette.interactivePrimary']);
  assert.deepEqual(colorsFor(stops.slice().reverse(),palette,'Fill'),[]);
  assert.deepEqual(findings({paint:{fillStops:stops,radius:[4,4,4,4]}},palette),[]);
});
