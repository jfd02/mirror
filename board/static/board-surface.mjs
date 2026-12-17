// This renderer uses the same Skiko runtime, Skia picture, raster target and GL target
// as the Compose board. Workers share compiled code with Compose but own their Skia memory.
export function makeSurface(root, api, sendPixels) {
  const skia = api.loadedWasm._;
  // The background app can install a presenter backed by another WASM heap.
  const presentRaster = globalThis.__canvasPresentRaster;
  const sk = name => skia['org_jetbrains_skia_' + name];
  const release = (ptr, finalizer = sk('impl_RefCnt__getFinalizer')()) => {
    if (ptr) sk('impl_Managed__invokeFinalizer')(finalizer, ptr);
  };
  const heap = () => skia.memory.buffer;
  const makeCanvas = () => {
    if (sendPixels) return new OffscreenCanvas(1, 1);
    const canvas = document.createElement('canvas');
    canvas.style.cssText = 'display:block;width:100%;height:100%';
    return canvas;
  };
  const raster = makeCanvas(), gpu = makeCanvas();
  let element, surface, canvas, gl, context, target, pixels, width, height;
  const releaseSurface = () => {
    release(surface);
    if (target) release(target, sk('BackendRenderTarget__1nGetFinalizer')());
    surface = target = 0;
  };

  function resize(w, h, software) {
    // Headless browsers and machines with GPU acceleration disabled can
    // decline WebGL2. Keep replaying at the requested scale on Skia's raster
    // surface instead of handing the same unavailable GL target to Compose.
    if (!software && gl === undefined) {
      gl = api.GL.createContext(gpu, { majorVersion: 2, alpha: 1, antialias: 0, stencil: 8, depth: 1,
        premultipliedAlpha: 1, preserveDrawingBuffer: 1, enableExtensionsByDefault: 1 });
      if (gl) {
        api.GL.makeContextCurrent(gl);
        context = sk('DirectContext__1nMakeGL')();
      }
    }
    software ||= !context;
    const next = software ? raster : gpu;
    if (!software && gl) api.GL.makeContextCurrent(gl);
    if (next === element && w === width && h === height) return;
    if (element === gpu) api.GL.makeContextCurrent(gl);
    releaseSurface();
    if (next !== element) {
      element?.remove?.();
      if (element) element.width = element.height = 1;
      root?.prepend(next);
      element = next;
    }
    element.width = width = w;
    element.height = height = h;
    if (software) {
      surface = sk('Surface__1nMakeRasterN32Premul')(w, h);
      const pixmap = sk('Pixmap__1nMakeNull')();
      try {
        if (!surface || !sk('Surface__1nPeekPixels')(surface, pixmap)) throw new Error('Cannot create raster surface');
        pixels = sk('Pixmap__1nGetAddr')(pixmap);
      } finally {
        release(pixmap, sk('Pixmap__1nGetFinalizer')());
      }
    } else {
      const webgl = api.GL.currentContext.GLctx;
      target = sk('BackendRenderTarget__1nMakeGL')(w, h, Math.max(1, webgl.getParameter(webgl.SAMPLES)), 8, 0, webgl.RGBA8);
      const color = sk('ColorSpace__1nMakeSRGB')();
      try {
        // Bottom-left origin, RGBA_8888, sRGB, default surface props.
        surface = sk('Surface__1nMakeFromBackendRenderTarget')(context, target, 1, 4, color, 0);
        if (!surface) throw new Error('Cannot create Skia WebGL surface');
      } finally {
        release(color, sk('ColorSpace__1nGetFinalizer')());
      }
    }
    canvas = sk('Surface__1nGetCanvas')(surface);
  }

  function decode(parts, fonts) {
    const data = sk('Data__1nMakeUninitialized')(parts.size);
    if (!data) throw new Error('Cannot allocate picture data');
    try {
      const ptr = sk('Data__1nWritableData')(data);
      parts.copyInto(new Uint8Array(heap(), ptr >>> 0, parts.size));
      const picture = api.org_jetbrains_skia_Picture__1nMakeFromData(data, fonts);
      if (!picture) throw new Error('Cannot deserialize Skia picture');
      return { picture, bytes: parts.size + sk('Picture__1nGetApproximateBytesUsed')(picture) };
    } finally {
      release(data, sk('Data__1nGetFinalizer')());
    }
  }

  function draw(visible, loaded, view) {
    const { x, y, zoom, w, h, dark } = view;
    const { dpr } = view;
    const scale = dpr * zoom;
    resize(Math.round(w * dpr), Math.round(h * dpr),
      // Avoid creating a GL context just to show a few small previews at page entry, and
      // stay on raster when zoomed out: uploading a whole board of pictures to a cold GL
      // context can stall first paint. Switch to GL at 1x or when a shader needs it.
      (zoom === 1 || ((zoom < 1 || visible.length <= 24) && !gl)) && !visible.some(tile => loaded.get(tile.id)?.gpu));
    sk('Canvas__1nResetMatrix')(canvas);
    sk('Canvas__1nClear')(canvas, dark ? 0xff18181b : 0xffededf0);
    sk('Canvas__1nScale')(canvas, scale, scale);
    sk('Canvas__1nTranslate')(canvas, -x, -y);
    for (const tile of visible) {
      const record = loaded.get(tile.id);
      if (!record) continue;
      const save = sk('Canvas__1nSave')(canvas);
      sk('Canvas__1nTranslate')(canvas, tile.x, tile.y);
      sk('Canvas__1nClipRect')(canvas, 0, 0, record.w, record.h, 1, 0);
      sk('Canvas__1nScale')(canvas, 1 / record.density, 1 / record.density);
      sk('Canvas__1nDrawPicture')(canvas, record.picture, 0, 0);
      sk('Canvas__1nRestoreToCount')(canvas, save);
    }
    if (sendPixels && element === raster) {
      sendPixels(new Uint8ClampedArray(heap(), pixels >>> 0, width * height * 4).slice(), width, height);
    } else if (element === raster) presentRaster(raster, pixels, width, height);
    else {
      sk('DirectContext__1nFlushAndSubmit')(context, surface, 0);
      if (sendPixels) sendPixels(gpu.transferToImageBitmap(), width, height);
    }
  }

  function close() {
    if (gl) api.GL.makeContextCurrent(gl);
    releaseSurface();
    release(context);
    if (gl) api.GL.deleteContext(gl);
    element?.remove?.();
  }

  return { decode, draw, release, close, heap };
}
