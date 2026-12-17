import { makeSurface } from './board-surface.mjs';
import { assemble } from './board-pictures.mjs';

let surface, resolveModule;
const pictures = new Map();
const sizes = [];
self.onmessage = async ({ data }) => {
  try {
    if ('module' in data) return resolveModule(data.module);
    if (data.loader) {
      if (data.compiling) self.__canvasCompiledSkiko = new Promise(resolve => { resolveModule = resolve; });
      const api = await import(data.loader);
      await api.awaitSkiko;
      surface = makeSurface(null, api, (pixels, width, height) =>
        postMessage({ pixels, width, height, sizes }, [pixels.buffer ?? pixels]));
      postMessage({});
      return;
    }
    for (const { picture, sources, fonts } of data.additions) {
      const parts = assemble(...sources);
      const record = surface.decode(parts, fonts);
      pictures.set(picture, record.picture);
      sizes.push([picture, record.bytes - parts.size]);
    }
    for (const handle of data.removals) {
      surface.release(pictures.get(handle));
      pictures.delete(handle);
    }
    const loaded = new Map(data.visible.map(tile =>
      [tile.id, { ...tile, picture: pictures.get(tile.picture) }]));
    surface.draw(data.visible, loaded, data.view);
    sizes.length = 0;
  } catch (error) {
    postMessage({ error: String(error) });
  }
};
