// Fit only for the lifetime of an on-screen keyboard. The phone and its
// recording share one camera so input, other tiles and annotations stay aligned.
export function keyboardView(camera, viewport, changed) {
  let active;
  function close(item) {
    if (active?.item !== item) return;
    const { before, fitted } = active;
    active = null;
    // A manual pan, zoom or navigation while editing wins on dismissal.
    if (camera.x === fitted.x && camera.y === fitted.y && camera.z === fitted.z) {
      Object.assign(camera, before);
      changed();
    }
  }

  function open(item) {
    if (active) close(active.item);
    const [width, bottom] = viewport();
    const x = item.tile.x + item.left, y = item.tile.y + item.top;
    const w = item.width, h = item.height;
    const {z} = camera;
    if (x >= camera.x && y >= camera.y && (x+w-camera.x)*z <= width &&
        (y+h-camera.y)*z <= bottom) return;

    const before = {...camera};
    const pad = Math.min(16, width/8, bottom/8);
    camera.z = Math.min(z, (width-2*pad)/w, (bottom-2*pad)/h);
    // Minimum pan at the original scale, center on the phone if zooming out.
    const fit = (start, length, size, previous) => camera.z < z
      ? start + (length - size/camera.z)/2
      : Math.min(start-pad/z, Math.max(previous, start+length-(size-pad)/z));
    camera.x = fit(x, w, width, camera.x);
    camera.y = fit(y, h, bottom, camera.y);
    active = {item, before, fitted:{...camera}};
    changed();
  }
  return {open, close};
}
