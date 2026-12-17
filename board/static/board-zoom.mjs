// The overlay draws labels, references and section backgrounds separately.
// A zoomed-out replay can expose empty margins without exposing any new
// picture pixels. A partially covered tile still needs a fresh render.
export function coversZoom(dx, dy, scale, width, height, camera, shown, usesReference) {
  const right = dx + width * scale, bottom = dy + height * scale;
  if (dx <= 0 && dy <= 0 && right >= width && bottom >= height) return true;
  for (const tile of shown) {
    if (usesReference(tile.key)) continue;
    const x = (tile.x - camera.x) * camera.z;
    const y = (tile.y - camera.y) * camera.z;
    if (Math.max(x, 0) < dx || Math.max(y, 0) < dy ||
        Math.min(x + tile.w * camera.z, width) > right ||
        Math.min(y + tile.h * camera.z, height) > bottom) return false;
  }
  return true;
}
