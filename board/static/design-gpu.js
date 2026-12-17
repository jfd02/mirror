import { parallelShaders } from './design-shaders.js';

// One Ganesh program cache for the lifetime of the board. A scene owns just
// the last presented bitmap. Moving it to a display canvas leaves the shared
// drawing buffer free for the next scene, with no readback into Wasm.
export function createDesignGpu(owner, drawn) {
  const api = owner.__canvasDesignSkia;
  if (!api || !owner.OffscreenCanvas || !document.createElement('canvas').getContext('bitmaprenderer')) return;
  const buffer = new owner.OffscreenCanvas(1,1);
  const handle = api.GL.createContext(buffer, {majorVersion:2, alpha:1, antialias:0, stencil:8, depth:1,
    premultipliedAlpha:1, preserveDrawingBuffer:0, enableExtensionsByDefault:1});
  if (!handle) return;
  const current = () => api.GL.makeContextCurrent(handle);
  current();
  const gl = api.GL.currentContext.GLctx;
  gl.getExtension('WEBGL_debug_renderer_info');
  const extension = gl.getExtension('KHR_parallel_shader_compile');
  const context = api.makeContext();
  if (!context) {
    api.GL.deleteContext(handle);
    return;
  }
  const shaders = parallelShaders(gl,extension);
  const skia = api.loadedWasm._;
  const sk = name => skia['org_jetbrains_skia_' + name];
  function release(ptr, type) {
    if (!ptr) return;
    const finalizer = sk(type ? type+'__1nGetFinalizer' : 'impl_RefCnt__getFinalizer')();
    sk('impl_Managed__invokeFinalizer')(finalizer, ptr);
  }
  let surface, target, canvas;
  function resize(w,h) {
    if (surface && buffer.width === w && buffer.height === h) return;
    release(surface);
    release(target,'BackendRenderTarget');
    buffer.width = w;
    buffer.height = h;
    target = sk('BackendRenderTarget__1nMakeGL')(w,h,1,8,0,gl.RGBA8);
    const color = sk('ColorSpace__1nMakeSRGB')();
    try {
      surface = sk('Surface__1nMakeFromBackendRenderTarget')(context,target,1,4,color,0);
      if (!surface) throw new Error('Cannot create Interact WebGL surface');
      canvas = sk('Surface__1nGetCanvas')(surface);
    } finally {
      release(color,'ColorSpace');
    }
  }
  function draw(id,display,w,h,paint,stale) {
    const fail = error => queueMicrotask(() => window.designFailed(owner,id,error));
    try {
      current();
      resize(w,h);
      sk('Canvas__1nResetMatrix')(canvas);
      paint(canvas);
      // Only a live draw follows a Compose layout. Shader warmups share
      // this context but have no display and must not release input.
      if (display) drawn(owner,id);
      sk('DirectContext__1nFlushAndSubmit')(context,surface,0);
      if (display) display.awaiting = shaders.pending;
      shaders.submit(() => {
        if (!display) return;
        display.awaiting = false;
        // Always present the first image, a resize and the final state.
        if (display.presented && !display.onPresented && display.width === w && display.height === h && stale?.()) return;
        const resized = display.width !== w || display.height !== h;
        display.presented = true;
        if (display.width !== w) display.width = w;
        if (display.height !== h) display.height = h;
        display.getContext('bitmaprenderer').transferFromImageBitmap(buffer.transferToImageBitmap());
        if (resized) display.onBufferResize?.();
        if (display.onPresented) queueMicrotask(display.onPresented);
        display.onPresented = null;
      },fail);
    } catch (error) {
      fail(error);
    }
  }

  // Borrow an existing picture only if it belongs to the same Wasm heap.
  // Across feature pages decode from the replay reader's cached parts.
  function warm(id,record,scale,picture,parts) {
    const w = Math.min(4096,Math.max(1,Math.round(record.w * scale)));
    const h = Math.min(4096,Math.max(1,Math.round(record.h * scale)));
    if (!picture && parts) {
      const data = sk('Data__1nMakeUninitialized')(parts.size);
      if (!data) return;
      try {
        const ptr = sk('Data__1nWritableData')(data);
        parts.copyInto(new Uint8Array(skia.memory.buffer,ptr >>> 0,parts.size));
        picture = api.readPicture(data,record.fonts);
      } finally {
        release(data,'Data');
      }
    }
    if (!picture) return;
    try {
      draw(id,null,w,h,canvas => {
        sk('Canvas__1nClear')(canvas,0);
        const save = sk('Canvas__1nSave')(canvas);
        const factor = scale / record.density;
        sk('Canvas__1nScale')(canvas,factor,factor);
        sk('Canvas__1nDrawPicture')(canvas,picture,0,0);
        sk('Canvas__1nRestoreToCount')(canvas,save);
      });
    } finally {
      if (parts) release(picture);
    }
  }
  return {gl,draw,warm,get pending() { return shaders.pending; }};
}
