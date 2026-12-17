import { componentOrigin } from './inspect-origin.mjs';

const aligned = (a,b) => a?.length === b?.length && a?.every((value,i)=>Math.abs(value-b[i])<=0.5);

function anchors(tree) {
  // Ignore empty semantic wrappers. Sort by position, retaining traversal order
  // for coincident controls and repeated labels at the same bounds.
  return (tree.semantics || []).filter(s=>s.bounds[2]>0 && s.bounds[3]>0 && (s.text || s.desc || s.click || s.role))
    .slice().sort((a,b)=>a.bounds[1]-b.bounds[1] || a.bounds[0]-b.bounds[0]);
}

function sameScreen(live, recorded) {
  if (!recorded?.composables?.length || !aligned(live.size,recorded.size)) return false;
  const actual = anchors(live), reference = anchors(recorded);
  return actual.length > 0 && actual.length === reference.length && actual.every((a,i)=>{
    const b = reference[i];
    return aligned(a.bounds,b.bounds) && ['text','desc','role','click','state'].every(key=>a[key]===b[key]);
  });
}

function source(ref, sources) {
  return ref && sources[ref[0]+'#'+ref[1]];
}

function liveCall(call, sources) {
  const caller = source(call.site,sources), declaration = source(call.declaration,sources);
  const definitions = declaration?.functions?.[call.name];
  const definition = definitions?.filter(line=>line<=call.declaration[2]).at(-1) ?? definitions?.[0];
  const file = caller?.file ?? declaration?.file;
  const line = caller ? call.site[2] : definition;
  const qualified = declaration && declaration.pkg+'.'+call.name;
  return {...call,file,line,origin:componentOrigin(qualified,declaration,caller),qualified};
}

export function liveInspection(live, recorded, sources, tokens, compareReference) {
  if (compareReference && sameScreen(live,recorded)) {
    return {...recorded, live: true, matched: true, placeholders:live.placeholders};
  }
  return {...live,live:true,tokens,
    composables:live.composables.map(call=>liveCall(call,sources)),
    semantics:live.semantics?.map(sem=>sem.style ? {...sem,token:styleToken(sem.style,tokens)} : sem)};
}

function styleToken(style, tokens) {
  const keys = ['family','size','weight','lineHeight','letterSpacing'];
  for (const [set,values] of Object.entries(tokens)) {
    for (const [name,value] of Object.entries(values)) {
      if (value?.size && keys.every(key=>style[key]===value[key])) return set+'.'+name;
    }
  }
}
