// Store fractions on the wire, resolve against the current layout at paint.
// A one-based section number is stable across all device shelves on a page.
export function relativePoint(x,y,tile,sections,size) {
  if (tile) {
    const [w,h] = size(tile);
    return {relative:true,previewId:tile.key,px:(x-tile.x)/w,py:(y-tile.y)/h};
  }
  let best, nearest = Infinity;
  for (const [i,s] of sections.entries()) {
    const dx = Math.max(0,s.x-x,x-s.x-s.w), dy = Math.max(0,s.y-y,y-s.y-s.h);
    const d = dx*dx + dy*dy;
    if (d >= nearest) continue;
    nearest = d;
    best = {relative:true,section:i+1,px:(x-s.x)/s.w,py:(y-s.y)/s.h};
    if (!d) break;
  }
  return best;
}

export function localPoint(sample,board) {
  if (!sample.relative) return sample;
  const tile = sample.previewId && board.tile(sample.previewId);
  const rect = tile || board.sections()[sample.section-1];
  if (!rect) return sample;
  const [w,h] = tile ? board.frameSize(tile) : [rect.w,rect.h];
  return {time:sample.time,x:rect.x+w*(sample.px||0),y:rect.y+h*(sample.py||0)};
}
