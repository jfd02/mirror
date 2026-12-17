import { editingText } from './ui.js';
import { sameBox, parentBounds } from './inspect-model.js';

// Return axis-aligned dimensions in frame-local dp, including both axes
// for diagonally separated boxes and all four insets for nested boxes.
export function distances(first, second) {
  const [x,y,w,h] = first, [a,b,u,v] = second;
  const lines = [];
  function axis(p,q,r,s,lo,hi,vertical) {
    const at = (lo+hi)/2;
    function line(from,to) {
      if (to > from) lines.push(vertical ? [at,from,at,to] : [from,at,to,at]);
    }
    if (q <= r) line(q,r);
    else if (s <= p) line(s,p);
    else {
      line(Math.min(p,r), Math.max(p,r));
      line(Math.min(q,s), Math.max(q,s));
    }
  }
  const left = Math.max(x,a), right = Math.min(x+w,a+u);
  const top = Math.max(y,b), bottom = Math.min(y+h,b+v);
  if (left >= right || top < bottom) axis(x,x+w,a,a+u,top,bottom,false);
  if (top >= bottom || left < right) axis(y,y+h,b,b+v,left,right,true);
  return lines;
}

export function measureKey(changed) {
  let active = false;
  function update(value) {
    if (active === value) return;
    active = value;
    changed();
  }
  window.addEventListener('keydown', e => { if (e.key === 'Alt' && !editingText(e.target)) update(true); });
  window.addEventListener('keyup', e => { if (!e.altKey) update(false); });
  window.addEventListener('blur', () => update(false));
  return () => active;
}

export function drawDistances(ctx, hover, selected, tree, screen, z) {
  if (!hover?.element || hover.element.hidden || !tree?.size) return;
  const [x,y] = screen(hover.tile.x,hover.tile.y);
  const a = hover.element.bounds;
  const b = selected?.id === hover.id && !selected.element?.hidden && selected.element?.bounds;
  const outer = b && !sameBox(a,b) ? b : parentBounds(tree,hover.element);
  ctx.save();
  ctx.translate(x,y);
  ctx.fillStyle = ctx.strokeStyle = '#e3243d';
  ctx.font = '600 11px Inter, sans-serif';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.lineWidth = 1;
  for (let [x1,y1,x2,y2] of distances(a,outer)) {
    const label = +((x2-x1)+(y2-y1)).toFixed(1) + ' dp';
    const vertical = x1 === x2;
    const width = Math.ceil(ctx.measureText(label).width) + 10;
    x1 *= z; x2 *= z; y1 *= z; y2 *= z;
    const dx = vertical ? 4 : 0, dy = vertical ? 0 : 4;
    ctx.beginPath();
    ctx.moveTo(x1,y1); ctx.lineTo(x2,y2);
    ctx.moveTo(x1-dx,y1-dy); ctx.lineTo(x1+dx,y1+dy);
    ctx.moveTo(x2-dx,y2-dy); ctx.lineTo(x2+dx,y2+dy);
    ctx.stroke();
    const cx = (x1+x2)/2 + (vertical ? width/2+6 : 0);
    const cy = (y1+y2)/2 - (vertical ? 0 : 14);
    ctx.beginPath();
    ctx.roundRect(cx-width/2,cy-9,width,18,4);
    ctx.fill();
    ctx.fillStyle = '#fff';
    ctx.fillText(label,cx,cy+.5);
    ctx.fillStyle = ctx.strokeStyle;
  }
  ctx.restore();
}
