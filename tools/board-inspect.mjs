// Read committed blobs, never the working copy. Only short excerpts for calls
// present on the board and their declarations are published to the browser.
import {execFileSync} from 'node:child_process';
import {mkdirSync, readFileSync, writeFileSync, rmSync, existsSync} from 'node:fs';
import {join} from 'node:path';
import {bucket,callKey} from '../board/static/inspect-key.mjs';
import {componentOrigin} from '../board/static/inspect-origin.mjs';

const [board,root,rev] = process.argv.slice(2);
const directory = join(board,'inspect');
const read = name => JSON.parse(readFileSync(join(board,name)));
const git = (args,input) => execFileSync('git',args,{cwd:root,input,maxBuffer:128*1024*1024});
const files = new Map(), declarations = new Map(), calls = new Map(), uses = new Map();
const catalog = read('features.json');
rmSync(directory,{recursive:true,force:true});
mkdirSync(directory);
let entries, modules;
try {
  const pin = git(['rev-parse','--verify','--end-of-options',rev+'^{commit}']).toString().trim();
  const paths = git(['ls-tree','-rz',pin,'--','.']).toString().split('\0');
  modules = new Set(paths.map(e=>e.split('\t')[1]).filter(p=>/^(.*\/)?build\.gradle(?:\.kts)?$/.test(p || ''))
    .map(p=>p.slice(0,p.lastIndexOf('/')+1)));
  entries = paths
    .filter(e => e.endsWith('.kt') && !/\/(?:androidTest|test|commonTest|build)\//.test(e));
} catch {
  console.warn('Inspect: pinned source unavailable. Skipping code excerpts.');
  process.exit(0);
}
function moduleOf(file) {
  for (let at=file.lastIndexOf('/'); at>=0; at=file.lastIndexOf('/',at-1)) {
    const directory = file.slice(0,at+1);
    if (modules.has(directory)) return directory;
    if (!at) break;
  }
  return '';
}
const sources = Object.create(null);
function scan(file,source) {
  const pkg = source.match(/^package\s+([\w.]+)/m)?.[1];
  if (!pkg) return;
  const imports = new Map(), stars = [];
  for (const [,name,alias] of source.matchAll(/^import[ \t]+([\w.*]+)(?:[ \t]+as[ \t]+(\w+))?/gm)) {
    if (name.endsWith('.*')) stars.push(name.slice(0,-2));
    else imports.set(alias || name.split('.').at(-1), name);
  }
  const lines = source.split(/\r?\n/);
  const module = moduleOf(file);
  files.set(file,{lines,pkg,module,imports,stars});
  let hash = 0;
  for (let i=0;i<pkg.length;i++) hash = (Math.imul(hash,31)+pkg.charCodeAt(i)) | 0;
  const sourceKey = file.split('/').at(-1)+'#'+Math.abs(hash).toString(36);
  const functions = Object.create(null);
  sources[sourceKey] = Object.hasOwn(sources,sourceKey) ? null : {file,pkg,module,functions};
  const mask = source.replace(/\/\*[\s\S]*?\*\/|\/\/[^\n]*|"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"/g,
    match=>match.replace(/[^\n]/g,' '));
  for (const [i,line] of mask.split('\n').entries()) {
    const name = line.match(/\bfun\s+(?:<[^>]+>\s*)?(?:[\w.<>?]+\.)?(\w+)\s*\(/)?.[1];
    if (!name) continue;
    if (/^[A-Z]/.test(name)) (functions[name] ??= []).push(i+1);
    const key = pkg+'.'+name;
    if (!declarations.has(key)) declarations.set(key,[]);
    declarations.get(key).push({file,line:i+1,local:/\bprivate\b/.test(line)});
  }
}
for (let start=0;start<entries.length;start+=250) {
  const batch = entries.slice(start,start+250);
  const blobs = git(['cat-file','--batch'],batch.map(e=>e.split('\t')[0].split(' ')[2]+'\n').join(''));
  let pos = 0;
  for (const entry of batch) {
    const end = blobs.indexOf(10,pos);
    const bytes = Number(blobs.toString('ascii',pos,end).split(' ')[2]);
    pos = end+2+bytes;
    scan(entry.split('\t')[1],blobs.toString('utf8',end+1,pos-1));
  }
}

function excerpt({file,line}) {
  const lines = files.get(file)?.lines;
  if (!lines || !lines[line-1]) return;
  return lines.slice(line-1,line+4).join('\n');
}
function resolve(call) {
  const {file,line,name} = call, src = files.get(file);
  if (!src) return;
  const code = excerpt(call);
  if (!code) return;
  const invoked = src.lines[line-1].match(/([\w.]+)\s*\(/)?.[1];
  const imported = src.imports.get(name) || (src.imports.get(invoked)?.endsWith("."+name) ? src.imports.get(invoked) : null);
  const local = src.pkg+'.'+name;
  const stars = src.stars.map(s=>s+'.'+name).filter(s=>declarations.has(s));
  const key = invoked?.endsWith('.'+name) && invoked.split('.').length>2 ? invoked :
    imported || (declarations.has(local) ? local : stars.length===1 ? stars[0] : null);
  const found = (declarations.get(key)||[]).filter(d=>!d.local || d.file===file);
  const def = found.length===1 ? found[0] : null;
  // An overload can have an unambiguous origin even when its definition
  // and usage list cannot be resolved from the call text.
  const origins = new Set(found.map(d=>componentOrigin(key,{...files.get(d.file),file:d.file},src)));
  const origin = origins.size === 1 ? origins.values().next().value : componentOrigin(key);
  // Never combine private declarations in different files, ambiguous
  // overloads or unresolved calls simply because their names coincide.
  const identity = def ? def.file+':'+def.line : !found.length && imported ? key : null;
  let usage;
  if (identity) {
    if (!uses.has(identity)) uses.set(identity,{id:uses.size,groups:new Map()});
    usage = uses.get(identity);
  }
  return {code,origin,key,definition:def ? {file:def.file,line:def.line,code:excerpt(def)} : undefined,usage};
}

catalog.forEach(({search},page)=>search.forEach(([id],preview)=>{
  const path = 'trees/'+id+'.json';
  if (!existsSync(join(board,path))) return;
  for (const call of read(path).composables||[]) {
    const key = callKey(call);
    if (!calls.has(key)) calls.set(key,resolve(call));
    const groups = calls.get(key)?.usage?.groups;
    if (groups) {
      if (!groups.has(page)) groups.set(page,new Set());
      groups.get(page).add(preview);
    }
  }
}));
const publish = (id,value) => writeFileSync(join(directory,id+'.json'),JSON.stringify(value));
publish('sources',sources);
for (const usage of uses.values()) {
  const groups = [...usage.groups].map(([page,ids])=>[page,...ids]);
  usage.count = groups.reduce((sum,g)=>sum+g.length-1,0);
  usage.pages = groups.length;
  delete usage.groups;
  publish('u'+usage.id,groups);
}
const buckets = new Map();
for (const [key,data] of calls) {
  if (!data) continue;
  const id = bucket(key.split(':')[0]);
  if (!buckets.has(id)) buckets.set(id,{});
  buckets.get(id)[key] = data;
}
for (const [id,data] of buckets) publish(id,data);
console.log('Inspect:',buckets.size,'files,',uses.size,'components');
