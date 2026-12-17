// Freeze the complete viewport (including reference pictures and Design
// surfaces) while a new set of pictures is decoded. A live GL surface can
// discard its pixels after presentation, so retain that iframe in place.
export function freeze(stage, overlay, view, tiles, cam, size, retainView = false) {
  const layer = document.createElement('div');
  layer.className = 'switch-cover';
  const canvas = document.createElement('canvas');
  canvas.width = overlay.width;
  canvas.height = overlay.height;
  const ctx = canvas.getContext('2d');
  const ratio = devicePixelRatio;
  const rect = stage.getBoundingClientRect();
  const live = retainView || view.contentWindow?.boardRenderer?.usingLive;
  function copy(source, x=0, y=0, scale=1) {
    const r = source.getBoundingClientRect();
    if (source.width && source.height && r.width && r.height)
      ctx.drawImage(source,(x+r.left*scale)*ratio,(y+r.top*scale)*ratio,r.width*scale*ratio,r.height*scale*ratio);
  }
  if (live) view.classList.add('switch-view');
  else {
    const r = view.getBoundingClientRect();
    for (const c of view.contentDocument?.querySelectorAll('canvas') || [])
      copy(c,r.left-rect.left,r.top-rect.top,r.width/view.clientWidth);
  }
  ctx.drawImage(overlay,0,0);
  for (const c of stage.querySelectorAll('.running:not([hidden]) canvas')) copy(c,-rect.left,-rect.top);
  layer.append(canvas);
  stage.append(layer);
  const frames = tiles.map(t => {
    const [w,h] = size(t.key,t);
    return { t, x:(t.x-cam.x)*cam.z, y:(t.y-cam.y)*cam.z, w:w*cam.z, h:h*cam.z };
  });
  let done;
  function close() {
    view.classList.remove('switch-view');
    if (view.matches('.session-owner:not(.cached-view)') && !view.id) view.contentWindow?.boardRenderer?.retire?.();
    if (live && !view.id && !view.matches('.session-owner,.cached-view')) view.remove();
    layer.remove();
    done?.();
  }
  return {
    close, retainsView: live,
    // Translate the old pixels without ever scaling them to a different
    // aspect ratio. Only moving, visible frames need compositor layers.
    async reveal() {
      if (!live && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
        const pieces = [];
        for (const {t,x,y,w,h} of frames) {
          const dx = (t.x-cam.x)*cam.z-x, dy = (t.y-cam.y)*cam.z-y;
          if (Math.abs(dx)+Math.abs(dy)<1) continue;
          const left = Math.max(0,x), top = Math.max(0,y);
          const width = Math.min(rect.width,x+w)-left, height = Math.min(rect.height,y+h)-top;
          if (width <= 0 || height <= 0) continue;
          const piece = document.createElement('canvas');
          piece.width = Math.ceil(width*ratio);
          piece.height = Math.ceil(height*ratio);
          piece.style.cssText = 'left:'+left+'px;top:'+top+'px;width:'+width+'px;height:'+height+'px';
          piece.getContext('2d').drawImage(canvas,-left*ratio,-top*ratio);
          ctx.clearRect(left*ratio,top*ratio,piece.width,piece.height);
          layer.append(piece);
          pieces.push([piece,dx,dy]);
        }
        if (pieces.length) {
          const options = {duration:130,easing:'ease-out',fill:'forwards'};
          canvas.animate([{opacity:1},{opacity:0}],options);
          for (const [piece,dx,dy] of pieces)
            piece.animate([{transform:'translate(0,0)'},{transform:'translate('+dx+'px,'+dy+'px)',opacity:0}],options);
          await new Promise(resolve => { done = resolve; setTimeout(resolve,130); });
        }
      }
      close();
    },
  };
}

// Remote model previews must finish composing against the image proxy. Keep
// one recently used renderer on this page so a return trip can present those
// recordings immediately. A touched scene always belongs to the session pool.
export function recentRenderer() {
  let prior, expiry;
  function clear() {
    clearTimeout(expiry);
    if (prior?.view.classList.contains('session-owner')) prior.view.classList.remove('cached-view');
    else prior?.view.remove();
    prior = null;
  }
  function has(settings) {
    return prior && Object.keys(settings).every(k => prior.settings[k] === settings[k]);
  }
  function take(settings) {
    if (!has(settings)) return;
    const entry = prior;
    clearTimeout(expiry);
    prior = null;
    entry.view.classList.remove('cached-view');
    entry.view.contentWindow.cachedNotice = null;
    return entry;
  }
  function save(view,settings,records) {
    clear();
    const source = view.contentWindow;
    if (!source.boardRenderer || !source.forwardLiveBoardNotice ||
        source.__canvasSkikoMemory?.()?.byteLength > 512*1024*1024) return false;
    view.classList.add('cached-view');
    prior = {view,settings,records};
    source.cachedNotice = (id,state,value) => {
      if (state === 'evicted') records.delete(id);
      if (state === 'recorded') records.set(id,value.split(',').slice(0,2).map(Number));
    };
    expiry = setTimeout(clear,90000);
    return true;
  }
  return {take,save,clear};
}
