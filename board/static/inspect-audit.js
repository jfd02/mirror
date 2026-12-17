import {colorsFor, tokenName} from './inspect-model.js';

export function literalColors(code) {
  // Stop at the end of the argument list. A following content lambda
  // paints children and doesn't describe the selected call.
  const values = new Set();
  const source = code?.replace(/\/\/.*|"(?:\\.|[^"\\])*"/g,'') || '';
  let depth = 0;
  for (const match of source.matchAll(/\bColor\(\s*0x([\da-f_]+)\s*\)|[()]/gi)) {
    if (match[1]) {
      const hex = match[1].replaceAll('_','').toUpperCase();
      if (hex.length===8) values.add('#'+hex);
    } else if (match[0]==='(') depth++;
    else if (--depth<=0) break;
  }
  return [...values];
}

export function checks(el,{sem,text,paint}) {
  const checks = [];
  // The touch target belongs to the clickable itself. Text or an icon inside a button reports nothing here,
  // so the button's size is checked once, when the button is selected.
  const target = sem?.click ? sem : null;
  if (target) {
    const [,,w,h] = target.touch || target.bounds;
    const small = w<48 || h<48;
    checks.push([small,'Touch target · '+w+' × '+h+' dp'+(small ? ' · Below 48 dp' : '')]);
  }
  if ((sem?.role==='Image' || /(?:Icon|Image)$/.test(el.name)) && !sem?.desc?.trim() &&
      (target || el.chain.some(c=>/IconButton$/.test(c.name)))) {
    checks.push([true,'Clickable image without a content description']);
  }
  if (text && paint.content) {
    const background = [];
    for (const {paint:p} of [{paint},...el.chain.slice(1)]) {
      if (p?.fillBrush) break;
      if (!/^#[0-9a-f]{8}$/i.test(p?.fill)) continue;
      background.unshift(p.fill);
      if (p.fill.startsWith('#FF')) {
        const ratio = contrast(paint.content,background);
        const min = parseFloat(text.size)>=(text.weight>=700 ? 14 : 18) ? 3 : 4.5;
        checks.push([ratio<min,'Contrast · '+ratio.toFixed(2)+':1'+(ratio<min ? ' · Below '+min+':1' : ' · Meets '+min+':1')]);
        break;
      }
    }
  }
  return checks;
}

export function contrast(color,background) {
  function over(rgb,hex) {
    const [alpha,...src] = hex.slice(1).match(/../g).map(v=>parseInt(v,16)/255);
    return src.map((v,i)=>v*alpha+rgb[i]*(1-alpha));
  }
  function luminance(rgb) {
    const [r,g,b] = rgb.map(c=>c<=.04045 ? c/12.92 : ((c+.055)/1.055)**2.4);
    return .2126*r+.7152*g+.0722*b;
  }
  const bg = background.reduce(over,[0,0,0]);
  const a = luminance(bg), b = luminance(over(bg,color));
  return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);
}

export function findings({paint,sem},tokens,code) {
  const entries = Object.entries(tokens).flatMap(([set,values])=>
    Object.entries(values).map(([k,v])=>[tokenName(set+'.'+k),v]));
  const result = [];
  const literals = literalColors(code);
  const colors = new Set([...literals,paint.content,paint.fill,paint.border,...(paint.fillStops||[]),...(paint.borderStops||[])]);
  const namedStops = new Set([
    ...(colorsFor(paint.fillStops,tokens,'Fill').length ? paint.fillStops : []),
    ...(colorsFor(paint.borderStops,tokens,'Border').length ? paint.borderStops : []),
  ]);
  for (const c of colors) {
    if (!/^#[a-f0-9]{8}$/i.test(c) || c.startsWith('#00')) continue;
    const hardcoded = literals.includes(c);
    const known = namedStops.has(c) || colorsFor(c,tokens,'Fill').length;
    if (hardcoded || (!known && entries.some(([,v])=>typeof v==='string' && v.startsWith('#')))) {
      result.push([true,(hardcoded ? 'Hardcoded ' : '')+c+(known ? ' · Matches a theme color' : ' · No theme color match')]);
    }
  }
  if (sem?.style && !sem.token && entries.some(([,v])=>v?.size)) result.push([true,'No type scale match']);
  if (paint.radius) {
    const radii = entries.filter(([,v])=>Array.isArray(v) && v.length===4 && v.every(Number.isFinite));
    const shape = radii.find(([,r])=>r.every((v,i)=>v===paint.radius[i]));
    if (shape) result.push([false,shape[0]]);
    else if (radii.length) result.push([true,'No corner radius token match']);
  }
  const spacing = entries.filter(([,v])=>typeof v==='string' && v.endsWith('dp'));
  if (spacing.length) for (const n of new Set(paint.padding)) {
    if (!n) continue;
    const key = spacing.find(([,v])=>v===n+'dp');
    const grid = spacing.find(([k])=>/\.(grid|gridSize|gridStep)$/i.test(k));
    const off = grid && n%parseFloat(grid[1])>0;
    result.push([!!off || !key,n+' dp · '+(off ? 'Off '+grid[1]+' grid' : key?.[0] || 'No spacing token match')]);
  }
  return result;
}
