import { frameInput } from './frame-input.js';
import { keyboardView } from './keyboard-view.js';
import { createDesignGpu } from './design-gpu.js';
import { $, notice } from './ui.js';

// The recordings stay in the viewport. Each touched frame gets a surface
// above its own recording, sharing the feature's Compose runtime.
export function design({ camera, screen, viewport, uncovered = viewport, size, density, canRun, runtime, theme, settings, enabled, focused, stills, unported, changed }) {
  const keyboard = keyboardView(camera, uncovered, changed);
  const pool = new Map();
  const layer = $('sessions');
  const reducedMotion = matchMedia('(prefers-reduced-motion: reduce)');
  let focus, gesture, candidate, owner, retained, scaleTimer;
  const input = frameInput(item => enabled() && item === focus,
    (source,id) => source === owner ? pool.get(id) : null);
  const warmed = new WeakSet();
  const pending = new Map();
  let warming, motionTimer, cameraKey, moving;
  const idle = () => new Promise(resolve => {
    if (window.requestIdleCallback) requestIdleCallback(resolve);
    else setTimeout(resolve,16);
  });
  async function warmNext() {
    warming = true;
    while (pending.size && enabled() && owner?.designGpu) {
      await idle();
      if (gesture || moving || owner?.designGpu?.pending) {
        await new Promise(resolve => setTimeout(resolve,80));
        continue;
      }
      const source = runtime(), gpu = owner?.designGpu;
      if (!pending.size || !gpu || !enabled()) break;
      const [key,{id,record}] = pending.entries().next().value;
      try {
        const picture = (source === owner && scene()?.picture?.(id)) ||
          source.boardRenderer?.picture?.(id,owner.__canvasSkikoMemory());
        if (picture) gpu.warm(id,record,camera.z * devicePixelRatio,picture);
        else if (source.readBoardPicture && window.boardManifest.pictures[id]) {
          const parts = await source.readBoardPicture.parts(id);
          if (!pending.has(key)) continue;
          if (!parts) throw Error('Missing recording');
          await idle();
          if (gesture || gpu.pending || moving || !enabled()) continue;
          if (source !== runtime() || !pending.has(key) || gpu !== owner?.designGpu) continue;
          gpu.warm(id,record,camera.z * devicePixelRatio,null,parts);
        }
      } catch (error) {
        console.warn('Could not prewarm recording',id,error);
      }
      pending.delete(key);
      warmed.add(key);
    }
    warming = false;
  }
  function prewarm(shown,recordings) {
    if (!owner?.designGpu || moving) return;
    const {pictures,tiles,initialFrame} = window.boardManifest;
    for (const tile of shown) {
      const id = tile.key;
      // Decoding and drawing a whole recording to prime shaders can
      // outlast an idle callback by several frames. Only do it for a
      // specific interaction or the frame opened directly.
      if (tiles.length !== 1 && id !== initialFrame && !pool.has(id)) continue;
      const key = pictures[id] || tile;
      if (!canRun(id) || !recordings.has(id) || warmed.has(key) || pending.has(key)) continue;
      const [w,h] = size(id,tile);
      const record = pictures[id] || {w,h,density:density(id)};
      pending.set(key,{id,record});
    }
    if (pending.size && !warming) warmNext();
  }
  // Start downloading the interactive module only after the visible
  // recordings and references have painted. Hover and taps bypass idle.
  // On a single large frame also warm the existing hidden hover slot.
  let idleView, browsing = false, adjusting = false;
  document.addEventListener('visibilitychange', changed);
  async function prepareViewport(shown) {
    const view = runtime();
    if (!view?.boardRenderer || idleView === view || moving || gesture || document.hidden) return;
    const target = focused();
    // Selecting a layer, fitting a sheet or zooming to one of its frames
    // should not start a hidden Compose scene behind the viewer.
    const {initialFrame,tiles} = window.boardManifest;
    const browsingSheet = !initialFrame && tiles.length !== 1;
    const incidental = !target && shown.length === 1 && tiles.length > 1;
    const tile = shown.length === 1 ? shown[0] : shown.includes(target) ? target : null;
    if (!shown.some(t => canRun(t.key))) return;
    idleView = view;
    // Let the compositor publish the opening paint before issuing preloads.
    await new Promise(resolve => requestAnimationFrame(resolve));
    // A sheet or a page reached via navigation may be transient. Allow
    // browsing to settle before starting the background app download.
    // Opening a single frame and all explicit input still start immediately.
    if (!tile || (browsing && !target)) await new Promise(resolve => setTimeout(resolve,750));
    while (idleView === view && view === runtime() && view.boardRenderer?.fetchingPictures && !pool.size) {
      await new Promise(resolve => setTimeout(resolve,50));
    }
    await idle();
    if (view !== runtime() || idleView !== view || document.hidden || !enabled() || moving || gesture ||
        $('stage').hasAttribute('aria-busy')) {
      if (idleView === view) idleView = null;
      return;
    }
    // A device swap can reuse the iframe while a previous sheet's idle
    // callback is pending, and on a larger sheet one tile may happen to fill
    // the viewport. Keep the download, but avoid instantiating the app and
    // GPU while browsing or comparing settings. Hover and input still start it.
    if (browsingSheet || incidental || (!target && (adjusting || !$('setting-menu').hidden))) {
      if (!owner && !pool.size) view.boardRenderer.prefetch?.();
      return;
    }
    if (!pool.size && tile && tile.w * camera.z >= 180) obtain(tile,false);
    else if (!owner) view.boardRenderer.warm?.();
  }
  window.hasDesignOwner = () => !!retained;
  const scene = () => owner?.boardFrames;
  const reset = item => {
    if (!item) return;
    item.measured?.();
    input.cancel(item);
    keyboard.close(item);
    pool.delete(item.id);
    scene()?.drop(item.id);
    item.element.remove();
    item.button.remove();
    item.press?.remove();
    clearHaptic(item);
    if (gesture?.item === item) gesture = null;
    if (focus === item) focus = null;
    if (candidate === item) candidate = null;
    changed();
  };
  function clear(themeChange = false) {
    // A theme swap keeps the existing app. Avoid composing the hidden
    // hover frame again in the middle of presenting the new recordings.
    if (!themeChange) {
      idleView = null;
      browsing = !!window.boardManifest;
      adjusting = false;
    }
    clearTimeout(scaleTimer);
    for (const item of pool.values()) reset(item);
    pending.clear();
  }

  // A Compose popup can extend outside its anchor's original recording.
  // Use the painted crop for both clipping and hit testing until it closes.
  function extent(tile) {
    const item = pool.get(tile.key);
    const [w,h] = size(tile.key,tile);
    return item?.touched && item.ready ? [Math.max(w,item.width),Math.max(h,item.height)] : [w,h];
  }

  function clearHaptic(item) {
    const pill = item.haptic;
    if (!pill) return;
    clearTimeout(pill.timeout);
    pill.element.remove();
    item.haptic = null;
  }
  function positionHaptic(item) {
    const pill = item.haptic;
    if (!pill) return;
    const [x,y] = screen(item.tile.x, item.tile.y);
    const [w] = size(item.id,item.tile);
    const [width,height] = viewport();
    const right = x+w*camera.z;
    pill.element.hidden = !enabled() || !item.ready || right < 0 || x > width || y < 0 || y > height;
    pill.element.style.left = Math.min(width-4, right) + 'px';
    pill.element.style.top = Math.max(4, y-4-pill.element.offsetHeight) + 'px';
  }

  function position(item) {
    const { tile, element, button } = item;
    // A centered odd-width device can land on a half pixel even at
    // 100%. Align its backing buffer so the compositor doesn't blur text.
    const [x,y] = screen(tile.x + item.left, tile.y + item.top).map(v => Math.round(v * devicePixelRatio) / devicePixelRatio);
    const [w,h] = extent(tile);
    element.style.transform = 'translate(' + x + 'px,' + y + 'px)';
    // Match the physical pixel grid without a second CSS resampling pass.
    const pixels = value => Math.round(value * camera.z * devicePixelRatio) / devicePixelRatio + 'px';
    element.style.width = pixels(w);
    element.style.height = pixels(h);
    element.dataset.width = String(w);
    if (item.press) {
      const {style} = item.press;
      style.transform = element.style.transform;
      style.width = element.style.width;
      style.height = element.style.height;
      style.setProperty('--x',pixels(item.pressX-item.left));
      style.setProperty('--y',pixels(item.pressY-item.top));
    }
    const root = element.firstElementChild;
    if (root) {
      root.style.width = pixels(item.width);
      root.style.height = pixels(item.height);
    }
    element.hidden = !item.touched || !item.ready || (!enabled() && !item.inspection);
    const [width,height] = viewport();
    const right = x+w*camera.z;
    button.hidden = !enabled() || !item.touched || right < 0 || y+h*camera.z < 0 ||
      x > width || y > height;
    button.style.transform = 'translate(' + Math.min(right+2,width-24) +
      'px,' + Math.max(2,y-24) + 'px)';
    positionHaptic(item);
  }
  function ensureGpu() {
    if (!owner || 'designGpu' in owner || !enabled()) return;
    try { owner.designGpu = createDesignGpu(owner,input.drawn); }
    catch (error) {
      owner.designGpu = null;
      console.warn('Using software Interact frames',error);
    }
  }
  function prepare(item) {
    if (!owner && runtime()?.boardFrames) owner = runtime();
    if (!scene()) {
      (owner ?? runtime())?.boardRenderer?.warm?.();
      return;
    }
    ensureGpu();
    item.scale = camera.z * devicePixelRatio;
    const [w,h] = item.tile.screen || [0,0];
    const key = [w,h,settings().fontScale,settings().locale].join();
    if (scene().settings && item.touched && item.config !== key) item.configuring = true;
    if (item.config !== key) item.measuredConfig = null;
    item.config = key;
    scene().prepare(item.id, theme() === 'dark', w, h, camera.z, +settings().fontScale, settings().locale);
  }
  // Never allocate multiple live buffers in one frame after a zoom.
  function settleScale() {
    if (!enabled()) return;
    const scale = camera.z * devicePixelRatio;
    const item = [...pool.values()].reverse().find(item => item.scale && item.scale !== scale);
    if (!item) return;
    prepare(item);
    scaleTimer = setTimeout(settleScale,16);
  }
  window.designSkiaAvailable = source => {
    if (source !== runtime() || retained || !enabled()) return;
    owner = source;
    ensureGpu();
    changed();
  };
  window.framesAvailable = source => {
    if (retained ? source !== owner : source !== runtime()) return;
    owner = source;
    ensureGpu();
    changed();
    for (const item of pool.values()) prepare(item);
  };
  window.designFailed = (source,id,error) => {
    if (source !== owner) return;
    console.error('Interact WebGL failed',id,error);
    source.designGpu = null;
    window.frameError(source,id,String(error));
    pending.clear();
  };
  window.frameError = (source, id, message) => {
    if (source !== owner) return;
    const item = pool.get(id);
    if (item?.touched) notice('This preview stopped responding.', message);
    console.warn('Preview failed', id, message);
    reset(item);
  };
  window.frameUnported = (source, id, message) => {
    if (source !== owner || !pool.has(id)) return;
    notice(message);
    unported?.(id);
  };
  window.frameHaptic = (source, id, name) => {
    const item = pool.get(id);
    if (source !== owner || !enabled() || !item?.touched || !item.ready) return;
    if (item.haptic?.name !== name) {
      clearHaptic(item);
      const element = document.createElement('div');
      element.className = 'frame-haptic';
      layer.append(element);
      item.haptic = {element, name, count:0};
    }
    const pill = item.haptic;
    pill.count++;
    pill.element.textContent = 'Haptic · ' + name + (pill.count > 1 ? ' ×' + pill.count : '');
    clearTimeout(pill.timeout);
    pill.animation?.cancel();
    if (!reducedMotion.matches) {
      pill.animation = pill.element.animate(
        [{opacity:1}, {opacity:1, offset:.74}, {opacity:0}], {duration:1000, fill:'forwards'});
    }
    pill.timeout = setTimeout(() => clearHaptic(item), 1000);
    positionHaptic(item);
  };
  window.framePainted = (source, id, root, width, height, left = 0, top = 0, overlay = false, editing = false) => {
    const item = pool.get(id);
    if (!item || source !== owner) return;
    const canvas = root.querySelector('canvas');
    if (canvas?.awaiting) {
      canvas.onPresented = () => {
        if (pool.get(id) === item) window.framePainted(source,id,root,width,height,left,top,overlay,editing);
      };
      return;
    }
    const still = window.boardManifest.direct?.[id];
    // Even on a cold tap the first presentation precedes queued input.
    // Later draws are safe to reuse only while the frame is untouched.
    if (canvas && still && !item.ready && !overlay && !left && !top) {
      stills.capture(still,canvas,item.scale);
      canvas.onBufferResize = () => {
        if (!item.touched && pool.get(id) === item) stills.capture(still,canvas,item.scale);
      };
    }
    canvas?.removeAttribute('id');
    if (root.parentNode !== item.element) item.element.replaceChildren(root);
    item.width = width;
    item.height = height;
    item.measuredConfig = item.config;
    item.measured?.();
    if (item.configuring) {
      item.configuring = false;
      if (item.inspection && !enabled()) {
        const snapshot = owner.inspectDesignFrame(id,true);
        if (snapshot) item.inspection = JSON.parse(snapshot);
      }
      changed();
    }
    item.left = left;
    item.top = top;
    item.overlay = overlay;
    if (editing && !item.editing && item === focus && enabled()) keyboard.open(item);
    if (!editing && item.editing) keyboard.close(item);
    item.editing = editing;
    position(item);
    if (item.ready) return;
    item.ready = true;
    releasePress(item);
    changed();
    item.element.dataset.ready = 'true';
    if (item.events.length) {
      position(item);
      for (const event of item.events.splice(0)) deliver(item, ...event);
    }
  };
  function obtain(tile, touch) {
    if (!tile || !canRun(tile.key)) return;
    const id = tile.key;
    if (candidate && candidate.id !== id) reset(candidate);
    let item = pool.get(id);
    if (!item) {
      const element = document.createElement('div'), button = document.createElement('button');
      element.className = 'running';
      element.dataset.id = id;
      button.className = 'restore';
      button.title = 'Reset ' + tile.method;
      button.setAttribute('aria-label', button.title);
      button.textContent = '↺';
      element.hidden = button.hidden = true;
      layer.append(element,button);
      item = {tile,id,element,button,events:[],left:0,top:0};
      button.onclick = () => reset(item);
      pool.set(id,item);
      candidate = item;
      // Give the browser one paint for the press before an uncached
      // composition can occupy the UI thread.
      if (scene()) requestAnimationFrame(() => setTimeout(() => {
        if (pool.get(id) === item && !item.scale) prepare(item);
      },0));
      else prepare(item);
    }
    if (touch) {
      candidate = null;
      focus = item;
      item.touched = true;
      // Keep the three most recently touched frames, plus one hover candidate.
      pool.delete(id);
      pool.set(id,item);
      if (pool.size > 3) reset(pool.values().next().value);
      item.element.style.zIndex = String(++order);
      position(item);
    }
    return item;
  }
  // A device pack has pixels but no Compose semantics. Borrow the hidden
  // hover slot only for visible, anchored comments. Serialize requests so
  // two commented frames cannot evict one another while measuring.
  let measurements = Promise.resolve();
  async function measure(tile, config) {
    if (settings() !== config || !window.boardManifest.tiles.includes(tile)) return;
    const item = obtain(tile,false);
    if (!item) return;
    if (!item.ready || item.measuredConfig !== item.config) {
      await new Promise(resolve => {
        const timeout = setTimeout(resolve,10000);
        item.measured = () => { clearTimeout(timeout); resolve(); };
      });
      item.measured = null;
    }
    if (settings() !== config || pool.get(item.id) !== item || !item.ready || item.editing) return;
    if (item.inspection) return item.inspection;
    if (!owner?.inspectDesignFrame) return;
    try {
      const snapshot = owner.inspectDesignFrame(item.id,true);
      if (snapshot) return {...JSON.parse(snapshot),size:[item.width,item.height]};
    } finally {
      owner?.inspectDesignFrame?.(item.id,false);
    }
  }

  let order = 0;
  function deliver(item, kind, x, y) {
    scene().pointer(item.id,kind,x-item.left,y-item.top);
  }
  // A touch may arrive seconds before the app on a slow connection.
  // Keep feedback clipped to the recording and follow the camera until
  // the real surface is presented. Never synthesize a control state.
  function showPress(item,x,y) {
    const press = item.press = document.createElement('div');
    press.className = 'frame-press';
    press.style.zIndex = item.element.style.zIndex;
    item.pressX = x;
    item.pressY = y;
    layer.append(press);
    position(item);
    if (item.ready) releasePress(item);
  }
  function releasePress(item) {
    const press = item.press;
    if (!press) return;
    press.classList.add('released');
    setTimeout(() => {
      press.remove();
      if (item.press === press) item.press = null;
    },150);
  }
  function pointer(event, wx, wy, tile) {
    if (!enabled()) return false;
    if (event.type === 'pointerdown') {
      // A tap beyond a cropped window is still an outside tap. Let the
      // board own empty-space drags and send only completed taps there.
      if (focus?.overlay && tile !== focus.tile) {
        if (!tile) return false;
        outside(wx,wy);
        return true;
      }
      focus = null;
      const fresh = !pool.get(tile?.key)?.touched;
      const item = obtain(tile,true);
      if (!item) return false;
      gesture = {item, fresh, pointerId:event.pointerId, x:event.clientX, y:event.clientY};
      if (fresh) showPress(item,wx-tile.x,wy-tile.y);
    }
    if (!gesture || gesture.pointerId !== event.pointerId) return false;
    const { item } = gesture;
    // A drag can end just before Space-pan starts. Only buffer text for taps.
    if (Math.hypot(event.clientX-gesture.x,event.clientY-gesture.y) > 4) gesture.dragged = true;
    if (event.type === 'pointerup' && !gesture.dragged) input.begin(item);
    const args = [event.type,wx-item.tile.x,wy-item.tile.y];
    if (item.ready) deliver(item,...args);
    else item.events.push(args);
    if (event.type === 'pointerup' || event.type === 'pointercancel') gesture = null;
    return true;
  }

  function outside(wx,wy) {
    if (!enabled() || !focus?.overlay) return false;
    const item = focus;
    focus = null;
    for (const kind of ['pointerdown','pointerup']) {
      deliver(item,kind,wx-item.tile.x,wy-item.tile.y);
    }
    return true;
  }

  return {
    clear, pointer, outside,
    reviewLayout(tile) {
      const config = settings();
      measurements = measurements.then(() => measure(tile,config)).catch(error => {
        console.warn('Could not measure the comment target',error);
      });
      return measurements;
    },
    touched: id => !!pool.get(id)?.touched,
    get hasChanges() { return [...pool.values()].some(item => item.touched); },
    get configuring() { return [...pool.values()].some(item => item.configuring); },
    configure() {
      adjusting = true;
      pending.clear();
      for (const item of pool.values()) prepare(item);
    },
    get pending() { return [...pool.values()].some(item => !item.ready); },
    inspection(id) { return pool.get(id)?.inspection; },
    inspect(active) {
      for (const item of pool.values()) {
        if (!item.ready || !item.touched) continue;
        item.inspection = null;
        try {
          const snapshot = owner?.inspectDesignFrame?.(item.id,active);
          if (snapshot) {
            const tree = JSON.parse(snapshot);
            tree.size = extent(item.tile);
            tree.composables ??= tree.layouts.map(bounds=>({bounds,name:'Layout'}));
            item.inspection = tree;
          }
        } catch (error) {
          console.warn('Could not inspect the live layout',error);
        }
        if (active && !item.inspection) notice('Showing the initial preview. Switch back to resume your screen.');
      }
    },
    // World rectangles of the sessions on screen. A dialog that grows with the
    // keyboard can extend past its tile, so its section grows around it.
    painted() {
      const rects = [];
      for (const item of pool.values()) {
        if (!item.touched || !item.ready || (!enabled() && !item.inspection)) continue;
        const [w,h] = extent(item.tile);
        rects.push([item.tile, item.tile.x + (item.left || 0), item.tile.y + (item.top || 0), w, h]);
      }
      return rects;
    },
    extent(tile) {
      const item = pool.get(tile.key);
      // Keep the tile outline on the recording underneath the virtual phone.
      if (item?.editing) return size(tile.key,tile);
      return enabled() || item?.inspection ? extent(tile) : size(tile.key,tile);
    },
    cancelTouch() {
      if (!gesture) return;
      const {item,fresh} = gesture;
      gesture = null;
      if (fresh) reset(item);
      else scene()?.pointer(item.id,'pointercancel',0,0);
    },
    get down() { return !!gesture; },
    key(event) {
      return enabled() && focus && scene()?.key(focus.id, event);
    },
    hover(tile) {
      if (enabled()) obtain(tile,false);
    },
    hit(wx,wy) {
      for (const {tile,touched,inspection,left,top} of [...pool.values()].reverse()) {
        if (!touched || (!enabled() && !inspection)) continue;
        const [w,h] = extent(tile);
        const x = tile.x+left, y = tile.y+top;
        if (wx>=x && wy>=y && wx<=x+w && wy<=y+h) return tile;
      }
    },
    layout(shown,recordings,complete) {
      const inspecting = !enabled() && [...pool.values()].some(item => item.inspection);
      layer.hidden = !enabled() && !inspecting;
      $('overlay').style.zIndex = inspecting ? '2' : '';
      if (!enabled()) {
        for (const item of pool.values()) clearHaptic(item);
        if (inspecting) for (const item of pool.values()) position(item);
        return;
      }
      const key = [camera.x,camera.y,camera.z,devicePixelRatio].join();
      if (key !== cameraKey) {
        cameraKey = key;
        pending.clear();
        moving = true;
        clearTimeout(motionTimer);
        motionTimer = setTimeout(() => { moving = false; changed(); },150);
        clearTimeout(scaleTimer);
        scaleTimer = setTimeout(settleScale,100);
      }
      ensureGpu();
      if (complete) prepareViewport(shown);
      prewarm(shown,recordings);
      for (const item of pool.values()) position(item);
    },
    resetRuntime(current) {
      clear();
      if (retained === current) retained.classList.remove('session-owner');
      else retained?.remove();
      owner = retained = null;
    },
    // Keep the shared app and its compiled programs across feature and atlas changes.
    keep(frame, retire = true) {
      if ((!owner?.designGpu && !pool.size) || owner !== frame.contentWindow) {
        if (!retained) owner = null;
        return false;
      }
      retained = frame;
      if (retire) owner.boardRenderer?.retire?.();
      frame.removeAttribute('id');
      frame.classList.add('session-owner');
      return true;
    },
  };
}
