// The UI owns the viewport, HTTP cache and eviction policy. Handles here
// identify worker pictures, never pointers into the interactive WASM heap.
export async function workerSurface(root, loader, compiled) {
  const worker = new Worker(new URL('./board-worker.mjs', import.meta.url), { type: 'module' });
  const canvas = document.createElement('canvas');
  canvas.style.cssText = 'display:block;width:100%;height:100%';
  const ctx = canvas.getContext('2d', { alpha: false });
  let next = 0, waiting, failure;
  // Serialized bytes are known immediately. Account for the extra Skia
  // allocations once the worker has finished deserializing each picture.
  const sizes = new Map();
  let extra = 0;
  const additions = [], removals = [];
  worker.onerror = event => {
    failure = new Error(event.message || 'Replay worker stopped');
    waiting?.reject(failure);
  };
  worker.onmessage = ({ data }) => {
    if (data.error) waiting.reject(new Error(data.error));
    else waiting.resolve(data);
  };
  function request(message) {
    if (failure) throw failure;
    return new Promise((resolve, reject) => {
      waiting = { resolve, reject };
      worker.postMessage(message);
    });
  }
  try {
    const ready = request({ loader, compiling: !!compiled });
    if (compiled) compiled.then(module => worker.postMessage({ module }))
      .catch(error => waiting.reject(error));
    await ready;
  } catch (error) {
    worker.terminate();
    throw error;
  }
  return {
    remote: true,
    get overhead() { return extra; },
    heap: () => null,
    decode(parts, fonts) {
      const picture = ++next;
      sizes.set(picture, 0);
      additions.push({ picture, sources: parts.sources, fonts });
      return { picture, bytes: parts.size };
    },
    release(picture) {
      extra -= sizes.get(picture) ?? 0;
      sizes.delete(picture);
      removals.push(picture);
    },
    async draw(tiles, loaded, view) {
      const visible = [];
      for (const { id, x, y } of tiles) {
        const record = loaded.get(id);
        if (record) {
          const { w, h, density, gpu, picture } = record;
          visible.push({ id, x, y, w, h, density, gpu, picture });
        }
      }
      const { pixels, width, height, sizes: decoded } = await request({
        view, visible, additions: additions.splice(0), removals: removals.splice(0),
      });
      if (!pixels) return;
      for (const [picture, bytes] of decoded) {
        if (!sizes.has(picture)) continue;
        sizes.set(picture, bytes);
        extra += bytes;
      }
      return show => {
        if (show) {
          if (!canvas.parentNode) root.prepend(canvas);
          if (canvas.width !== width) canvas.width = width;
          if (canvas.height !== height) canvas.height = height;
          if (pixels instanceof ImageBitmap) {
            canvas.__canvasRasterFrame = null;
            ctx.drawImage(pixels, 0, 0);
          } else {
            canvas.__canvasRasterFrame = new ImageData(pixels, width, height);
            ctx.putImageData(canvas.__canvasRasterFrame, 0, 0);
          }
        }
        pixels.close?.();
      };
    },
    close() {
      waiting?.resolve({});
      worker.terminate();
      canvas.remove();
    },
  };
}
