// Display-only Compose captures. Loading a remote photo or a preview which
// failed the SKP round trip must not switch the entire sheet to live mode.
export function directDraws(changed) {
  const images = new Map();
  let gallery, next, pristine;
  async function decode(img,path,priority) {
    if (!path.startsWith('/img?')) {
      img.src = path;
      return img.decode();
    }
    // Keep the same proxy boundary as Coil, including for SVGs. The
    // response is an attachment. Decode it only as a detached image.
    const response = await fetch(path, {priority,credentials:'omit',referrerPolicy:'no-referrer',
      signal:AbortSignal.timeout(12000)});
    if (!response.ok || !response.headers.get('Content-Type')?.startsWith('image/'))
      throw Error('Image unavailable');
    const object = URL.createObjectURL(await response.blob());
    try {
      img.src = object;
      await img.decode();
      // A sheet may paint the same illustration dozens of times. Rasterize
      // its vector paths once instead of replaying them at every zoom.
      if (response.headers.get('Content-Type').startsWith('image/svg+xml') && img.width && img.height) {
        const bitmap = document.createElement('canvas');
        const scale = 1024 / Math.max(img.width,img.height);
        bitmap.width = Math.max(1, Math.round(img.width*scale));
        bitmap.height = Math.max(1, Math.round(img.height*scale));
        bitmap.getContext('2d').drawImage(img,0,0,bitmap.width,bitmap.height);
        return bitmap;
      }
    } finally {
      URL.revokeObjectURL(object);
    }
  }
  function load(path,priority = 'auto',cachedOnly = false) {
    const url = new URL(path, document.baseURI).href;
    let entry = images.get(url);
    if (cachedOnly && !entry?.ready) return;
    if (!entry) {
      const img = new Image();
      entry = { img };
      img.decoding = 'async';
      decode(img,path,priority).then(bitmap => { entry.img = bitmap || img; entry.ready = true; }, () => { entry.failed = true; })
        .then(() => { if (images.get(url) === entry) changed(); });
    }
    entry.used = true;
    images.delete(url);
    images.set(url, entry);
    return entry;
  }

  function photo(ctx, img, clip) {
    const path = new Path2D();
    let left = Infinity, top = Infinity, right = 0, bottom = 0;
    for (const [x,y,w,h] of clip) {
      path.rect(x,y,w,h);
      left = Math.min(left,x);
      top = Math.min(top,y);
      right = Math.max(right,x+w);
      bottom = Math.max(bottom,y+h);
    }
    // Center-crop in source coordinates and respect the Compose shape.
    const scale = Math.max((right-left)/img.width,(bottom-top)/img.height);
    const w = img.width*scale, h = img.height*scale;
    ctx.save();
    ctx.clip(path);
    ctx.drawImage(img, (left+right-w)/2, (top+bottom-h)/2, w,h);
    ctx.restore();
  }

  return {
    // The hover slot has drawn the real scene at the current physical
    // scale. Freeze one untouched buffer before any queued input reaches it.
    // The still object identifies both the preview and the selected theme.
    capture(still,source,scale) {
      const {width,height} = source;
      if (!width || !height) return;
      const canvas = document.createElement('canvas');
      canvas.width = width;
      canvas.height = height;
      canvas.getContext('2d').drawImage(source,0,0);
      pristine = {still,canvas,scale};
      changed();
    },
    // The All manifest already tells us which photos recur on nearby
    // sheets. Limit speculation to two sheets and six distinct images.
    page(manifest,catalog) {
      pristine = next = null;
      if (!manifest.feature) gallery = manifest.displayStills;
      else if (gallery && !navigator.connection?.saveData) {
        const index = catalog.findIndex(f => f.slug === manifest.feature);
        next = catalog.slice(index+1,index+3).flatMap(f => f.search);
      }
    },
    prepared() {
      if (!next) return;
      const urls = new Set();
      for (const [id] of next) {
        for (const {url} of gallery[id]?.photos || []) {
          urls.add(url);
          if (urls.size === 6) break;
        }
        if (urls.size === 6) break;
      }
      next = null;
      for (const url of urls) load('/img?u=' + encodeURIComponent(url),'low');
    },
    trim() {
      // Retain both themes of the visible tiles, discarding older decodes.
      let bytes = 0;
      for (const [key,entry] of [...images].reverse()) {
        const {img} = entry;
        bytes += img.width * img.height * 4;
        if (!entry.used && (bytes > 96*1024*1024 || images.size > 128 || entry.failed)) images.delete(key);
        entry.used = false;
      }
    },
    draw(ctx, build, still, x,y,w,h, dpr, dark, zoom, replay) {
      let complete = true;
      const photos = (still.photos || []).map(({url,clip}) =>
        ({entry:load('/img?u=' + encodeURIComponent(url)), clip}));
      const native = pristine?.canvas;
      if (pristine?.still === still && pristine.scale === zoom*dpr &&
          native.width === Math.round(w*dpr) && native.height === Math.round(h*dpr)) {
        // Match design.position exactly. Only photos need scaling while
        // Coil finishes its own requests in the interactive scene.
        ctx.save();
        ctx.setTransform(1,0,0,1,Math.round(x*dpr),Math.round(y*dpr));
        ctx.drawImage(native,0,0);
        ctx.scale(native.width/still.width,native.height/still.height);
      } else {
        if (replay === 'pending') return 'pending';
        let base;
        if (replay !== 'ready') {
          const small = w*dpr <= still.width/4;
          const path = 'pictures/' + build + '/';
          base = load(path + (small ? still.small : still.full));
          if (base.failed) return 'failed';
          if (!base.ready) {
            // Keep the previous resolution on screen while zooming across
            // the threshold. Only request the resolution we actually need.
            base = load(path + (small ? still.full : still.small), 'auto', true);
            if (!base) return 'pending';
            complete = false;
          }
        }
        ctx.save();
        ctx.translate(x,y);
        ctx.scale(w/still.width,h/still.height);
        if (base) {
          ctx.fillStyle = dark ? '#18181b' : '#ededf0';
          ctx.fillRect(0,0,still.width,still.height);
          ctx.drawImage(base.img, 0,0,still.width,still.height);
        } else ctx.clearRect(0,0,still.width,still.height);
      }
      for (const {entry,clip} of photos) {
        if (entry.ready) photo(ctx,entry.img,clip);
        else if (!entry.failed) complete = false;
      }
      ctx.restore();
      return complete ? 'ready' : 'loading';
    }
  };
}

// Draw only while the atlas or first picture is in flight. Keep these
// static so a large page costs no extra animation frames during startup.
export function placeholder(ctx,x,y,w,h,dark) {
  ctx.fillStyle = dark ? '#323740' : '#fafbfd';
  const compact = h < 22 || w < 24;
  ctx.beginPath();
  ctx.roundRect(x,y,w,h, Math.min(compact ? h/2 : 6, w/4));
  ctx.fill();
  ctx.fillStyle = dark ? '#515969' : '#dee4ed';
  if (compact) {
    if (h > 5) ctx.fillRect(x+w*.22,y+h*.4,w*.56,h*.2);
    return;
  }
  const unit = Math.min(12,w/10,h/6);
  ctx.fillRect(x+unit,y+unit,w*.45,unit*.75);
  ctx.fillRect(x+unit,y+unit*2.5,w-2*unit,unit*.5);
  ctx.fillRect(x+unit,y+unit*3.6,w*.58,unit*.5);
  if (h > unit*8) ctx.fillRect(x+unit,y+unit*5,w-2*unit,h-unit*6);
}
