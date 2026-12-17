import { $, clamp, esc } from './ui.js';
import { label } from './versions.js';

// Size both images in the same pixel grid, including when one capture grew.
export function viewer(requestDiff) {
  const viewer = $('viewer'), sheet = $('sheet');
  let zoom, fitted, width, height, serial = 0, blobURL;
  function layout() {
    if (!width) return;
    const narrow = innerWidth <= 740;
    const available = viewer.clientWidth - (narrow ? 20 : 60);
    const columns = sheet.childElementCount;
    const maxWidth = (available - (columns - 1) * (narrow ? 12 : 40)) / columns;
    fitted = Math.min(1.5, maxWidth / width, (viewer.clientHeight - (narrow ? 56 : 76)) / height);
    const scale = zoom || Math.max(.01, fitted);
    for (const figure of sheet.children) {
      figure.style.width = Math.max(Math.min(260, maxWidth), width * scale) + 'px';
      const plate = figure.lastElementChild;
      const side = columns === 2 && plate.querySelector('img');
      plate.style.width = (side ? side.naturalWidth : width) * scale + 'px';
      if (plate.querySelector('strong')) plate.style.minHeight = Math.max(160, height * scale) + 'px';
      else plate.style.height = (side ? side.naturalHeight : height) * scale + 'px';
      for (const img of plate.querySelectorAll('img')) {
        img.style.width = img.naturalWidth * scale + 'px';
        img.style.height = img.naturalHeight * scale + 'px';
      }
    }
    $('fit').textContent = zoom ? Math.round(scale * 100) + '%' : 'Fit';
  }
  new ResizeObserver(layout).observe(viewer);
  function magnify(factor) {
    zoom = factor ? clamp((zoom || fitted) * factor, .05, 5) : null;
    layout();
  }
  $('minus').onclick = () => magnify(.8);
  $('plus').onclick = () => magnify(1.25);
  $('fit').onclick = () => magnify(0);
  $('alpha').oninput = () => {
    $('opacity').querySelector('output').value = $('alpha').value + '%';
    sheet.style.setProperty('--alpha', $('alpha').value / 100);
  };
  function showDiff({ request, blob }) {
    if (request !== serial) return;
    if (!blob) { sheet.textContent = 'Highlight unavailable'; return; }
    blobURL = URL.createObjectURL(blob);
    const image = new Image();
    image.alt = 'Changed pixels highlighted in pink';
    image.onload = () => { if (request === serial) { sheet.querySelector('.plate').replaceChildren(image); layout(); } };
    image.src = blobURL;
  }
  async function show(row, from, to, theme, view) {
    const request = ++serial;
    if (blobURL) URL.revokeObjectURL(blobURL);
    width = height = 0;
    zoom = null;
    $('fit').textContent = 'Fit';
    const only = row?.left?.only || row?.right?.only;
    viewer.dataset.mode = only ? only.split(' ')[0].toLowerCase() : theme;
    viewer.scrollTo(0, 0);
    sheet.replaceChildren();
    const paired = row?.state !== 'unavailable' && row?.left?.src && row.right?.src;
    $('opacity').hidden = view !== 'overlay' || !paired;
    for (const button of document.querySelectorAll('[data-view]')) {
      button.disabled = !paired && button.dataset.view !== 'side';
      button.setAttribute('aria-pressed', button.dataset.view === (paired ? view : 'side'));
    }
    if (!row) return;
    const { left, right, tile } = row;
    const photos = await Promise.all([left, right].map(async shot => {
      if (!shot?.src) return;
      const img = new Image();
      img.alt = tile.method;
      img.src = shot.src;
      try { await img.decode(); return img; } catch { return null; }
    }));
    if (request !== serial) return;
    width = Math.max(...photos.map(img => img?.naturalWidth || 0)) || 420;
    height = Math.max(...photos.map(img => img?.naturalHeight || 0)) || 300;
    function panel(caption, hint) {
      const figure = document.createElement('figure');
      figure.innerHTML = `<figcaption><span>${caption}</span><small>${esc(hint)}</small></figcaption><div class="plate"></div>`;
      sheet.append(figure);
      return figure.lastElementChild;
    }
    function link(version, shot) {
      const href = version.path + '?theme=' + theme + '#/' + (shot?.page || tile.page) + (shot ? '/' + encodeURIComponent(shot.id) : '');
      return `<a title="Open ${esc(label(version))}" href="${esc(href)}">${esc(label(version))}</a>`;
    }
    if (!paired || view === 'side' || !photos.every(Boolean)) {
      [from, to].forEach((version, i) => {
        const shot = i ? right : left, img = photos[i];
        const hint = [shot?.only, img && img.naturalWidth + ' × ' + img.naturalHeight].filter(Boolean).join(' · ');
        const plate = panel((i ? 'After' : 'Before') + ' · ' + link(version, shot), hint);
        if (img) plate.append(img);
        else {
          plate.classList.add('empty');
          if (!shot) plate.textContent = i ? 'Removed' : 'Added in next version';
          else {
            const detail = document.createElement('div');
            const title = document.createElement('strong');
            title.textContent = 'Capture unavailable';
            const reason = shot.src ? 'The image could not be loaded.' :
              shot.reason || 'This version has no saved image for the preview.';
            detail.append(title, document.createTextNode(reason));
            plate.append(detail);
          }
        }
      });
    } else {
      const plate = panel(link(from, left) + ' → ' + link(to, right), [left.only, view === 'diff' ? 'Changes in pink' : 'Overlay'].filter(Boolean).join(' · '));
      if (view === 'overlay') {
        const stack = document.createElement('div');
        stack.className = 'stack';
        stack.append(...photos);
        plate.append(stack);
      } else {
        plate.textContent = 'Highlighting…';
        requestDiff({ id: row.id, request });
      }
    }
    layout();
  }
  return { show, showDiff };
}
