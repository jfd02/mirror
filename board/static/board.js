// The WASM renderer owns the tiles. This layer handles navigation, inspection and collaboration.

import { shortcuts } from './shortcuts.js';
import { inspect } from './inspect.js';
import { alignDialog, detail as recordedDetail, pick, relative } from './inspect-model.js';
import { liveInspection } from './inspect-live.js';
import { drawDistances, measureKey } from './inspect-measure.js';
import { versionMenu } from './versions.js';
import { relativePoint } from './collab/coordinates.js';
import { settings, devicePage, anchor, configureTiles, configurePreviews } from './settings.js';
import { freeze, recentRenderer } from './switch.js';
import { directDraws, placeholder } from './board-stills.mjs';
import { coversZoom } from './board-zoom.mjs';
import { design } from './design.js';
import { layers, variantTags } from './layers.js';
import { sidebar } from './features.js';
import { $, editingText, clamp, esc, notice, readable } from './ui.js';

const enc = encodeURIComponent;

const catalog = await fetch('features.json').then(r => r.json()).catch(error => {
  notice('Couldn’t load the page list', error.message);
  return [];
});
const slugs = new Set(catalog.map(group => group.slug));
const tileByPreview = new Map();
let M, tiles, previews, liveIds, groups;
const sectionOf = new Map();
const unavailableThemes = new Set();
const synthesized = new Set();
const controls = settings(value => { presence?.stop(); switchSettings(value); });
for (const menu of [$('settings'), $('mode')]) {
  const prefetch = () => { if (M?.onDemandPictures && !navigator.connection?.saveData) renderer()?.prefetch?.(); };
  menu.addEventListener('pointerenter', prefetch);
  menu.addEventListener('focusin', prefetch);
}
let pageDevice, resolveDevice, transition, pointerPosition;
// The section already names the component, so a frame shows only what sets it
// apart from its siblings, in words: "FooSaveEnabledPreview" under Foo reads "Save enabled",
// and a lone "FooPreview" gets no label. Inspect and Layers keep the full name.
function frameTitle(section, method) {
  const base = method.replace(/^Preview(?=[A-Z])|Preview$/, '');
  if (base === section) return '';
  if (!base.startsWith(section)) return readable(base);
  return readable(base.slice(section.length));
}
function applyTheme() {
  synthesized.clear();
  for (const [section, frames] of groups) {
    for (const t of frames) {
      t.key = variantOf(t);
      t.themeOnly = '';
      if (!t.variants.light || !t.variants.dark) {
        if (!canRun(t.key) || unavailableThemes.has(t.key)) t.themeOnly = t.variants.light ? 'light only' : 'dark only';
        else if (!t.variants[mode]) synthesized.add(t.key);
      }
    }
    const tags = variantTags(frames.map(t => previews[t.key]));
    frames.forEach((t, i) => {
      t.name = [t.method, ...tags[i]].join(' · ');
      t.label = [frameTitle(section.name, t.method), ...tags[i]].filter(Boolean).join(' · ');
    });
  }
  configureTiles(tiles,resolveDevice,synthesized);
  stage.dataset.theme = mode;
  panel.install(groups, previews);
}
// The app's Gradle application modules (phone, watch, TV) are separate boards. Show a switch when there are several.
// A page of one target needn't exist in another, so switching keeps the settings but opens the target's first page.
function installSchemes() {
  const schemes = M.schemes || [];
  const box = $('schemes');
  box.hidden = schemes.length < 2;
  box.replaceChildren(...schemes.map(s => {
    const button = document.createElement('button');
    button.textContent = s.label;
    button.title = s.module;
    button.setAttribute('aria-pressed', String(s.module === M.scheme));
    button.onclick = () => { if (s.module !== M.scheme) location.assign(s.path + location.search); };
    return button;
  }));
}
function install(data) {
  M = window.boardManifest = data;
  tiles = M.tiles;
  previews = M.previews;
  liveIds = new Set(M.live || []);
  partialIds = new Set(M.partial || []);
  tileByPreview.clear();
  references.clear();
  stills.page(data,catalog);
  releasePrevious();
  groups = new Map(M.sections.map(s => [s, []]));
  const files = new Map(M.sections.map(s => [s.file || s.title, s]));
  sectionOf.clear();
  for (const t of tiles) {
    groups.get(files.get(t.file || t.class)).push(t);
    sectionOf.set(t, files.get(t.file || t.class));
    for (const id of Object.values(t.variants)) tileByPreview.set(id, t);
  }
  for (const s of groups.keys()) {
    s.name = s.title.split('/').pop().replace(/\.kt$/, '');
    s.label = readable(s.name);
  }
  unavailableThemes.clear();
  applyTheme();
  document.title = M.title + ' · Mirror';
  $('app-name').textContent = $('app-title').textContent = $('app-menu').title = M.title + (M.ref ? ' · ' + M.ref : '');
  installSchemes();
}

function linkedTheme() {
  const theme = new URLSearchParams(location.search).get('theme');
  return ['light','dark'].includes(theme) ? theme : null;
}
let mode = linkedTheme() || localStorage.getItem('dc.mode') || 'light';
const parity = new URLSearchParams(location.search).get('dev') === 'parity';
document.querySelector('.tile-views').hidden = !parity;
let tileView = 'live';
const variantOf = (t) => t.variants[mode] || t.variants.light || t.variants.dark;

// ---------------------------------------------------------------- camera

const stage = $('stage');
let surface = $('board-surface');
const overlay = $('overlay');
const ctx = overlay.getContext('2d');
const stills = directDraws(changed);
const cam = { x: 0, y: 0, z: 0.2 };
let viewW = 0, viewH = 0, dpr = 1;
const toScreen = (wx, wy) => [(wx - cam.x) * cam.z, (wy - cam.y) * cam.z];
const toWorld = (sx, sy) => [sx / cam.z + cam.x, sy / cam.z + cam.y];

// Zooming out stops at a quarter of the page's fit, so the frames can't
// shrink to a dot. A camera already beyond it, from a link or a peer, keeps
// its scale until the next zoom in.
function zoomBounds(z) {
  const b = pageBounds();
  const fit = b ? Math.min((viewW - 120) / b[2], (viewH - 120) / b[3]) : 0;
  return [Math.min(z, clamp(fit / 4, 0.001, .1)), 12];
}

function zoomAt(sx, sy, factor) {
  const [wx, wy] = toWorld(sx, sy);
  cam.z = clamp(cam.z * factor, ...zoomBounds(cam.z));
  cam.x = wx - sx / cam.z;
  cam.y = wy - sy / cam.z;
  changed();
}

// The width the floating Comments card covers at the canvas's right edge. In
// Inspect, Comments and the inspector dock beside the canvas and cover nothing.
const floatingPanel = () => workspace === 'dev' || $('threads').hidden ? 0 : $('threads').offsetWidth + 16;

// The middle of the canvas that an open Comments card leaves visible.
function canvasCenter() {
  return [Math.max(viewW - floatingPanel(), viewW / 2) / 2, viewH / 2];
}

// The heights at the top and bottom of the canvas that the floating controls cover.
function covered() {
  const top = stage.getBoundingClientRect().top;
  const bar = $('view-bar').getBoundingClientRect();
  const tools = $('tools').getBoundingClientRect();
  const above = bar.height ? bar.bottom - top : 0;
  const below = tools.height ? top + viewH - tools.top : 0;
  return [clamp(above, 0, viewH / 4), clamp(below, 0, viewH / 4)];
}

// Fits fill the canvas between the floating controls, so nothing fits under them.
function fitRect(x, y, w, h, pad = 60, maxZ = 2) {
  const [above, below] = covered();
  const height = viewH - above - below;
  cam.z = clamp(Math.min((viewW - pad * 2) / w, (height - pad * 2) / h), 0.001, maxZ);
  cam.x = x - (viewW / cam.z - w) / 2;
  cam.y = y + h / 2 - (above + height / 2) / cam.z;
  changed();
}

function pageBounds() {
  let x0 = Infinity, y0 = Infinity, x1 = -Infinity, y1 = -Infinity;
  for (const s of M?.sections || []) {
    x0 = Math.min(x0, s.x);
    y0 = Math.min(y0, s.y);
    x1 = Math.max(x1, s.x+s.w);
    y1 = Math.max(y1, s.y+s.h);
  }
  return x0 < Infinity ? [x0, y0, x1 - x0, y1 - y0] : null;
}

function fitAll() {
  const b = pageBounds();
  if (b) fitRect(...b);
}

function resize(recentre = true) {
  dpr = window.devicePixelRatio || 1;
  stage.style.setProperty('--frame-dpr', dpr);
  if (recentre && viewW && viewH) {
    cam.x += (viewW - stage.clientWidth) / (2 * cam.z);
    cam.y += (viewH - stage.clientHeight) / (2 * cam.z);
  }
  viewW = stage.clientWidth;
  viewH = stage.clientHeight;
  overlay.width = Math.round(viewW * dpr);
  overlay.height = Math.round(viewH * dpr);
  changed();
}

let frameRequested = false;
function changed() {
  if (!frameRequested) { frameRequested = true; requestAnimationFrame(frame); }
}

const recordings = new Map();
let errors = new Map();
const renderer = () => surface.contentWindow?.boardRenderer;
let lastViewport, rendered, settleZoom;
const linkMode = () => {
  const value = new URLSearchParams(location.search).get('mode');
  if (value === 'inspect' || value === 'dev') return 'dev';
  if (value === 'interact' || value === 'design') return 'design';
};
const modeLink = () => workspace === 'dev' ? 'inspect' : 'interact';
// A board opens in Interact. Only a link that asks for Inspect opens there.
let workspace = linkMode() === 'dev' ? 'dev' : 'design';
const designing = () => workspace === 'design' && tileView === 'live';
function setWorkspace(value) {
  const switched = workspace !== value;
  if (switched) welcome.hidden = true;
  workspace = value;
  document.body.dataset.workspace = value;
  for (const b of $('workspace').children) b.setAttribute('aria-pressed', b.dataset.workspace === value);
  const url = new URL(location.href);
  url.searchParams.set('mode', modeLink());
  history.replaceState(null,'',url);
  if (!M) return;
  hover = pointed = null;
  overlay.style.cursor = '';
  if (designing()) overlay.focus();
  if (switched && sessions.hasChanges) {
    sessions.inspect(!designing());
    panel.install(groups,previews);
    if (selected) select(selected.tile);
  }
  renderInspector();
  changed();
}
for (const b of $('workspace').children) b.onclick = () => setWorkspace(b.dataset.workspace);
const toggleWorkspace = () => setWorkspace(workspace === 'dev' ? 'design' : 'dev');
window.boardNotice = (id, state, value) => {
  if (state === 'ready') {
    lastViewport = null;
    // Actual pending input takes priority. Links wait for the first paint
    // like the rest of the board so the text tables never compete with it.
    if (designing() && sessions.pending && !window.hasDesignOwner?.()) renderer()?.warm?.();
  }
  if (state === 'refresh-live') {
    if (!transition) rememberSurface();
    loadRenderer();
  }
  if (state === 'replay-ended') recordings.clear();
  if (state === 'recorded') {
    const [w, h, count, bytes, total] = value.split(',').map(Number);
    // Coalesce the opening batch and cut out the preview plates at the
    // measured sizes in the same turn as the replay's first draw.
    if (!recordings.size && !frameRequested) {
      frameRequested = true;
      queueMicrotask(frame);
    }
    recordings.set(id, [w, h]);
    Object.assign(stage.dataset, { recordings: count, pictureBytes: bytes < 0 ? bytes >>> 0 : bytes, totalRecordings: total });
  }
  if (state === 'evicted') recordings.delete(id);
  if (state === 'unported') {
    notice(value);
    markUnported(id);
  }
  if (state === 'error' && id) {
    if (synthesized.has(id)) {
      // A runtime-only alternate can fail even when the declared variant works.
      unavailableThemes.add(id);
      applyTheme();
      loadRenderer();
      if (selected) select(selected.tile);
      changed();
      return;
    }
    errors.set(id, value);
    if (selected?.id === id) renderInspector();
  }
  changed();
};
const canRun = id => liveIds.has(id) && !errors.has(id);
// Frames that work on Android but not fully here get a yellow chip, so nobody mistakes the canvas's gaps for
// app bugs: placeholders for unported libraries, parts that reported an unported API while in use, and static
// fallbacks of working JVM renders. A failed JVM render is the app's own error and keeps its red tile.
let partialIds = new Set();
const unportedIds = new Set();
const needsLibrary = id => !!M.liveBuild && !previews[id]?.error &&
  (partialIds.has(id) || unportedIds.has(id) || !canRun(id) && !!(previews[id]?.hash || thumbnail(id)));
function markUnported(id) {
  if (!id || unportedIds.has(id)) return;
  unportedIds.add(id);
  changed();
}
const libraryMessages = ['Needs a library Mirror doesn\u2019t support yet', 'Needs a library'];
// The longest message that fits the frame. An empty string keeps only the icon, and false draws nothing.
function libraryWarning(width) {
  for (const text of libraryMessages) if (ctx.measureText(text).width + 26 <= width) return text;
  return width >= 22 ? '' : false;
}
let overview = false;
let gestureTimer, hoverTimer;
function cameraGesture() {
  clearTimeout(hoverTimer);
  clearTimeout(gestureTimer);
  gestureTimer = setTimeout(() => { gestureTimer = null; changed(); },140);
}
const thumbnail = id => tileByPreview.get(id)?.picture?.atlas || declaredThumbnail(id);
const declaredThumbnail = id => synthesized.has(id) ? M.alternateAtlas?.[id] : M.displayAtlas?.[id] || previews[id].atlas;
const fallbackAtlas = id => !tileByPreview.get(id)?.picture && M.recordingFallbacks?.[id] && thumbnail(id);
const usesReference = id => !liveIds.has(id) || errors.has(id) ||
  (overview === 'all' && thumbnail(id)) || (overview === 'fallback' && fallbackAtlas(id));
function prepareManifest(target = selected?.tile) {
  // An extreme zoom-out can exceed the Wasm heap if every visible picture
  // is pinned at once. Use the existing micro atlases at that scale and
  // retain the live renderer for IDs without a reference.
  // The verifier uses the unmodified declared IDs. For the application
  // renderer, resolve local drawables and the current theme under those IDs.
  const meta = { ...previews };
  const pictures = { ...M.pictures, ...M.displayPictures };
  const direct = { ...M.displayStills };
  for (const id of synthesized) {
    meta[id] = { ...previews[id], night: mode === 'dark' };
    pictures[id] = M.alternatePictures?.[id];
    direct[id] = M.alternateStills?.[id];
  }
  for (const [id,p] of Object.entries(pictures)) {
    // For a linked frame, replay the vector text even before the app
    // arrives. The still supplies the clipped remote photos separately.
    if (p?.remote && direct[id] && target?.key === id) continue;
    if (!p || p.remote || (p.localModel && !synthesized.has(id) && !M.displayPictures?.[id])) delete pictures[id];
  }
  configurePreviews(tiles,meta,pictures,controls.current);
  // The app renderer needs only the active layout. Its Wasm bridge
  // serializes this object whenever the board falls back to composition.
  const {devices,liveLayouts,...active} = M;
  const recordingErrors = { ...M.recordingErrors };
  for (const t of tiles) {
    if (t.picture) delete recordingErrors[t.key];
    // A declared still cannot represent a different viewport or live text.
    if (t.picture || t.dynamic) delete direct[t.key];
  }
  errors = new Map(Object.entries(recordingErrors));
  window.boardManifest = { ...active, recordingErrors, previews: meta, pictures, direct,
    tiles: overview ? tiles.filter(t => !usesReference(t.key)) : tiles };
}
// An editing phone fits above the floating tools, which cover the bottom of the canvas.
function uncovered() {
  const tools = $('tools').getBoundingClientRect();
  const top = tools.height ? tools.top - stage.getBoundingClientRect().top - 8 : viewH;
  return [viewW, clamp(top, viewH / 2, viewH)];
}
const sessions = design({ camera:cam, screen:toScreen, viewport:() => [viewW,viewH], uncovered, size:sizeOf,
  density:id => M.pictures?.[id]?.density || 1, canRun, runtime:() => surface.contentWindow,
  theme:() => mode, settings:() => controls.current, enabled:designing, stills, focused:() => selected?.tile, unported:markUnported, changed });
shortcuts();
const rightEdge = $('right-edge');
rightEdge.onpointerdown = e => {
  e.preventDefault();
  rightEdge.setPointerCapture(e.pointerId);
};
rightEdge.onpointermove = e => {
  if (rightEdge.hasPointerCapture(e.pointerId)) {
    const width = clamp(innerWidth-e.clientX, 300, 540);
    document.body.style.setProperty('--details', 'min(' + width + 'px, 95vw)');
  }
};

const welcome = $('welcome');
function dismissHint() {
  localStorage.setItem('dc.hintDismissed','true');
  welcome.hidden = true;
}
$('dismiss').onclick = dismissHint;
// Using a frame also completes the introduction.
overlay.addEventListener('pointerdown', dismissHint, {once:true});

const recent = recentRenderer();
function loadRenderer({ outgoing, target, reuse = !!outgoing } = {}) {
  prepareManifest(target);
  // A new renderer discards both Skia recordings and Coil's in-memory cache.
  recordings.clear();
  stage.dataset.ready = '0';
  lastViewport = null;
  const restored = reuse && recent.take({...controls.current, theme:mode});
  const fresh = restored?.view || surface.cloneNode(false);
  if (!restored) {
    fresh.removeAttribute('src');
    fresh.classList.remove('switch-view','retained-view','session-owner');
    fresh.style.transform = '';
  }
  const keep = sessions.keep(surface, !(outgoing && surface.classList.contains('switch-view')));
  if (surface.classList.contains('switch-view')) {
    const saved = outgoing && recent.save(surface,outgoing.settings,outgoing.records);
    if (!keep && !saved) {
      if (transition?.cover?.retainsView && surface.contentWindow) surface.contentWindow.cachedNotice = () => {};
      else renderer()?.retire?.();
    }
    surface.removeAttribute('id');
    if (!restored) surface.before(fresh);
  } else if (surface === previousFrame?.view) {
    if (!keep) renderer()?.retire?.();
    surface.removeAttribute('id');
    surface.classList.add('retained-view');
    surface.before(fresh);
  } else if (keep) surface.after(fresh);
  else surface.replaceWith(fresh);
  surface = fresh;
  if (restored) {
    surface.id = 'board-surface';
    for (const [id,size] of restored.records) recordings.set(id,size);
    return;
  }
  if (!M.liveBuild) return;
  if (target && designing() && canRun(target.key) && !window.hasDesignOwner()) {
    window.boardManifest.initialFrame = target.key;
  }
  surface.src = "live/index.html?board=1&images=proxy" + (M.replayRuntime ? "&replay=1" : "");
}

// ---------------------------------------------------------------- state

let hover = null;      // { tile, id, lx, ly, element }
let pointed = null;    // the frame under the pointer in Interact
let usageFrames;
function point(t) {
  if (pointed === t) return;
  pointed = t;
  changed();
}
let selected = null;   // { tile, id, element }

const measuring = measureKey(changed);
const trees = new Map(), treeLoads = new Map();
const snapshots = new WeakMap();
let inspectSources, inspectSourcesBuild, inspectSourcesLoad;

function currentTree(id) {
  const recorded = trees.get(id);
  const live = sessions.inspection(id);
  if (!live) return recorded;
  const sources = inspectSourcesBuild === M.built ? inspectSources : undefined;
  const cached = snapshots.get(live);
  if (cached && cached.recorded === recorded && cached.sources === sources) return cached.tree;
  const compare = !synthesized.has(id);
  const p = previews[id];
  const night = compare ? p.night : mode === 'dark';
  const tokens = {...M.tokens?.[night ? 'dark' : 'light'], ...(compare ? recorded?.tokens : null)};
  const tree = liveInspection(live, recorded, sources || {}, tokens, compare);
  snapshots.set(live,{recorded,sources,tree});
  return tree;
}

function inspectTreeLoaded(id) {
  const t = currentTree(id);
  panel.loaded(id, t);
  if (hover?.id === id && hover.lx != null) hover.element = elementAt(id,hover.lx,hover.ly);
  if (selected?.id === id) {
    if (selected.point) {
      const {tile,point} = selected;
      select(tile, elementAt(id, ...point), point);
    } else if (selected.part) restoreElement(selected.tile, selected.part);
    else if (t?.live && selected.element) {
      const {tile,element} = selected;
      const [x,y,w,h] = element.bounds;
      select(tile, elementAt(id,x+w/2,y+h/2));
    } else renderInspector();
  }
  changed();
}

function loadInspectSources() {
  if (inspectSourcesBuild === M.built && inspectSourcesLoad) return;
  const build = inspectSourcesBuild = M.built;
  inspectSources = undefined;
  inspectSourcesLoad = fetch('inspect/sources.json?b='+enc(build))
    .then(r => r.ok ? r.json() : {}).catch(() => ({})).then(sources => {
      if (inspectSourcesBuild !== build) return;
      inspectSources = sources;
      for (const id of trees.keys()) if (sessions.inspection(id)) inspectTreeLoaded(id);
    });
}

function tree(id) {
  if (sessions.inspection(id)) loadInspectSources();
  if (!trees.has(id)) {
    trees.set(id, null);
    const page = M;
    const hash = previews[id]?.hash;
    const result = hash ? fetch(`trees/${enc(id)}.json?h=${hash.slice(0,10)}`).then(r => r.json()) : Promise.resolve({});
    const loaded = result.then(alignDialog).catch(() => ({}));
    treeLoads.set(id, loaded);
    loaded.then(t => {
      if (M !== page) return;
      trees.set(id, t);
      inspectTreeLoaded(id);
    });
  }
  return currentTree(id);
}

function visible(t, margin = 0) {
  const [sx, sy] = toScreen(t.x, t.y);
  return sx < viewW + margin && sy < viewH + margin && sx + t.w * cam.z > -margin && sy + t.h * cam.z > -margin;
}

function sizeOf(id, t) {
  if (t?.dynamic && tileView !== 'jvm') return recordings.get(id) || [t.w,t.h];
  if (tileView !== 'jvm' && t?.picture) return [t.picture.w,t.picture.h];
  return (tileView !== 'jvm' && recordings.get(id)) || previews[id]?.size || [t.w, t.h];
}

function setTileView(view) {
  tileView = view;
  renderInspector();

  for (const option of ['live', 'jvm', 'diff']) $('view-' + option).setAttribute('aria-pressed', option === view);
  changed();
}
for (const view of ['live', 'jvm', 'diff']) $('view-' + view).addEventListener('click', () => setTileView(view));

// ---------------------------------------------------------------- frame

function frame() {
  frameRequested = false;
  if (!M) return;
  const shown = tiles.filter((tile) => visible(tile));
  // At fit, a single failed serialization should not switch every other
  // picture to Compose. Its verified direct thumbnail covers up to 2x.
  let compact = false;
  if (!tiles.some(t => t.dynamic) && tileView === 'live' && cam.z <= .25) {
    if (cam.z < .14 && shown.length > 24 && shown.filter(t => liveIds.has(t.key)).length > 24) compact = 'all';
    else if (tiles.some(t => fallbackAtlas(t.key))) compact = 'fallback';
  }
  // Keep the current renderer through a wheel/pinch burst. A brief crossing
  // of the overview threshold must not tear down and restart the app.
  if (compact !== overview && !gestureTimer) {
    overview = compact;
    loadRenderer();
  }
  const viewport = [cam.x, cam.y, cam.z, viewW, viewH, mode, tileView, dpr].join();
  if (viewport !== lastViewport && renderer()) {
    clearTimeout(settleZoom);
    const ratio = cam.z / rendered?.z;
    const dx = (rendered?.x - cam.x)*cam.z, dy = (rendered?.y - cam.y)*cam.z;
    // Scale the last sharp texture in either direction during a gesture.
    // The overlay stays at device resolution. Refresh uncovered content
    // immediately and rasterize once at the final scale after the burst.
    if (lastViewport && rendered.view === [viewW,viewH,mode,tileView,dpr].join() &&
        (ratio > 1 || (gestureTimer && ratio !== 1)) &&
        coversZoom(dx, dy, ratio, viewW, viewH, cam, shown, usesReference)) {
      surface.style.transform = `translate(${dx}px,${dy}px) scale(${ratio})`;
      settleZoom = setTimeout(() => { lastViewport = null; changed(); }, gestureTimer ? 140 : 80);
    } else {
      surface.style.transform = '';
      renderer().update(cam.x, cam.y, cam.z, viewW, viewH, mode === 'dark', tileView);
      rendered = { ...cam, view: [viewW,viewH,mode,tileView,dpr].join() };
    }
    lastViewport = viewport;
  }
  panel.highlight(hover);
  const liveStills = drawOverlay(shown);
  stills.trim();
  stage.dataset.zoom = Math.round(cam.z * 100) + '%';
  stage.dataset.camera = [cam.x,cam.y,cam.z].join();
  $('recenter').hidden = !M.sections.length || M.sections.some(s => visible(s));
  const available = shown.filter(t => !usesReference(t.key));
  const ready = liveStills + available.filter((tile) => recordings.has(variantOf(tile))).length;
  const jvm = shown.filter(t => (previews[t.key].hash || thumbnail(t.key)) && usesReference(t.key));
  const missing = shown.length - available.length - jvm.length;
  const referenceReady = jvm.filter(t => references.get(referencePath(t.key))?.ready).length;
  const complete = ready === available.length && referenceReady === jvm.length;
  if (complete && !$('loading').hidden) {
    $('loading').hidden = true;
    welcome.hidden = !!localStorage.getItem('dc.hintDismissed') || !designing();
  }
  if (complete && !pending) {
    stage.removeAttribute('aria-busy');
    stills.prepared();
  }
  sessions.layout(shown, recordings, complete);
  if (previousFrame?.view) {
    const old = previousFrame;
    const [dx,dy] = toScreen(old.x,old.y);
    old.view.style.transform = 'translate(' + dx + 'px,' + dy + 'px) scale(' + cam.z/old.z + ')';
  }
  if (previousFrame && complete) {
    const old = previousFrame;
    // Compose can report its recording just before scheduling the GL paint.
    // Keep the outgoing compositor layer through that paint as well.
    if (!old.view) releasePrevious();
    else if (!old.pending) {
      old.pending = true;
      const next = surface;
      requestAnimationFrame(() => requestAnimationFrame(() => {
        old.pending = false;
        if (old === previousFrame && surface === next && stage.dataset.ready === stage.dataset.available) releasePrevious();
      }));
    }
  }
  if (transition?.cover && !sessions.configuring && !transition.revealing && ready === available.length && referenceReady === jvm.length) {
    const current = transition;
    current.revealing = true;
    // A live renderer reports its recording one paint before presentation.
    const show = () => {
      if (current !== transition) return;
      current.cover.reveal().then(() => {
        if (current !== transition) return;
        transition = null;
        controls.busy(null);
        stage.dataset.device = controls.current.device;
        presence?.refresh();
      });
    };
    if (renderer()?.usingLive) requestAnimationFrame(() => requestAnimationFrame(show));
    else show();
  }
  Object.assign(stage.dataset, { ready, available: available.length, missing, referenceReady, references: jvm.length });
}

const appearance = matchMedia('(prefers-color-scheme: dark)');
appearance.onchange = changed;
const blue = '#0d99ff';
const swatches = [
  ['#cfdbe7','#394958'], ['#dbd6eb','#494359'], ['#cbe2dc','#304d4b'], ['#ead9cc','#48464b'],
  ['#d8e2ca','#374960'], ['#ebd4dc','#54414e'], ['#cce0e7','#324b55'], ['#e7e1c9','#41465b'],
];
const captions = new Map();
// Screen rectangles of the frame labels drawn last, so a click on one selects its frame.
const frameLabels = new Map();
// Sections drawn larger than their layout, around a session that outgrew its frame.
const grown = new Map();
const box = s => grown.get(s) || s;
const references = new Map();
let previousFrame;
function releasePrevious() {
  const view = previousFrame?.view;
  previousFrame = null;
  if (!view) return;
  if (view.classList.contains('session-owner')) {
    view.classList.remove('retained-view');
    view.style.transform = '';
  } else view.remove();
}
// A camera-relative copy survives iframe replacement, asynchronous replay
// and live composition. A transparent overlay alone would expose the clear.
function rememberSurface() {
  // A presented SkiaLayer has a discardable WebGL backbuffer. Keep its
  // compositor layer in place instead of reading transparent pixels from it.
  if (previousFrame?.view) return;
  if (renderer()?.usingLive) {
    previousFrame = {view:surface,...cam};
    return;
  }
  const canvas = document.createElement('canvas');
  canvas.width = overlay.width;
  canvas.height = overlay.height;
  const copy = canvas.getContext('2d');
  const stageRect = stage.getBoundingClientRect();
  const rect = surface.getBoundingClientRect();
  for (const source of surface.contentDocument?.querySelectorAll('canvas') || []) {
    const r = source.getBoundingClientRect();
    if (!r.width || !r.height || !source.width || !source.height) continue;
    const scale = rect.width / surface.clientWidth;
    copy.drawImage(source, (rect.x-stageRect.x+r.x*scale)*dpr, (rect.y-stageRect.y+r.y*scale)*dpr,
      r.width*scale*dpr, r.height*scale*dpr);
  }
  copy.drawImage(overlay, 0, 0);
  previousFrame = { canvas, ...cam, dpr };
}

function retain(t, x, y, w, h) {
  const old = previousFrame;
  if (!old) return false;
  if (old.view) {
    ctx.clearRect(x,y,w,h);
    return true;
  }
  const z = old.dpr * old.z;
  const sx = (t.x-old.x)*z, sy = (t.y-old.y)*z;
  if (sx >= old.canvas.width || sy >= old.canvas.height || sx+t.w*z <= 0 || sy+t.h*z <= 0) return false;
  ctx.drawImage(old.canvas, sx,sy,w*z/cam.z,h*z/cam.z,x,y,w,h);
  return true;
}
function referencePath(id) {
  const p = previews[id];
  const atlas = thumbnail(id);
  // A failed serialization must not leave a 1/8 dp thumbnail enlarged
  // indefinitely. Use the matching full-density reference when available.
  if (overview === 'fallback' && fallbackAtlas(id) && !synthesized.has(id) &&
      !M.displayAtlas?.[id] && p.hash && cam.z * dpr > .125)
    return 'shots/' + enc(id) + '.png?h=' + p.hash.slice(0,10);
  // While waiting for saved pictures, let the 1/8-scale atlas stretch up
  // to 2x. This avoids competing JVM downloads at small overview scales.
  const pendingReplay = cam.z <= .25 && tileView === 'live' && !usesReference(id) && window.boardManifest.pictures?.[id];
  return atlas && (tileByPreview.get(id)?.picture || pendingReplay || overview || cam.z < .12 || synthesized.has(id) || M.displayAtlas?.[id])
    ? 'atlas-' + atlas.i + '.png' : 'shots/' + enc(id) + '.png?h=' + p.hash.slice(0,10);
}

function drawReference(id, used, x, y, w, h) {
  const path = referencePath(id);
  used.add(path);
  let entry = references.get(path);
  if (!entry) {
    const img = new Image();
    entry = { img, ready: false };
    references.set(path, entry);
    img.decoding = 'async';
    img.src = path;
    // naturalWidth is available at the PNG header. Waiting for decode
    // keeps the first drawImage of a large atlas out of the Fit task.
    img.decode().then(() => {
      entry.ready = true;
      changed();
    }).catch(error => console.warn('Could not decode ' + path, error));
  }
  if (!entry.ready) return false;
  const { img } = entry;
  ctx.fillStyle = mode === 'dark' ? '#18181b' : '#ededf0';
  ctx.fillRect(x,y,w,h);
  const a = thumbnail(id);
  if (a && path.startsWith('atlas-')) ctx.drawImage(img, a.x,a.y,a.w,a.h, x,y,w,h);
  else {
    ctx.save();
    if (overview === 'fallback') ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(img, x,y,w,h);
    ctx.restore();
  }
  return true;
}

function failureText(id) {
  const reason = (errors.get(id) || previews[id].error || M.liveNotes?.[id] || '').split('\n')[0]
    // Pruning notes lead with the preview and end at the missing dependency.
    .split(' ← ').at(-1)
    .replace(/^(?:[\w$]+\.)+(?=\w+(?:Exception|Error)\b)/, '');
  if (/dagger\.hilt\./i.test(reason)) return 'Requires Hilt';
  if (/no content bounds|width and height must be > 0/i.test(reason)) return 'No visible content';
  if (/excluded by the app/i.test(reason)) return 'Excluded by the app build settings';
  if (!reason && previews[id].hash) return 'No interactive build for this preview';
  if (!reason || /\b(?:live|jvm)\b/i.test(reason)) return 'Preview unavailable';
  return /^(?:\w+Exception|\w+Error)\b/.test(reason) ? 'This preview throws ' + reason : reason;
}

function drawOverlay(shown) {
  const live = renderer()?.usingLive;
  let liveStills = 0;
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  const dark = appearance.matches;
  ctx.fillStyle = dark ? '#1e1e1e' : '#ececed';
  ctx.fillRect(0, 0, viewW, viewH);
  const z = cam.z;
  const size = clamp(35 * z, 12, 30);
  stage.dataset.titleSize = size;
  captions.clear();
  frameLabels.clear();
  grown.clear();
  // Keep a section's margin and title clear of a session that outgrew its frame,
  // such as a dialog that grows to the device size with the keyboard.
  for (const [t, px, py, pw, ph] of sessions.painted()) {
    const s = sectionOf.get(t);
    if (!s) continue;
    const g = grown.get(s) || { x0: s.x, y0: s.y, x1: s.x + s.w, y1: s.y + s.h };
    g.x0 = Math.min(g.x0, px - 56);
    g.y0 = Math.min(g.y0, py - 56 - s.header);
    g.x1 = Math.max(g.x1, px + pw + 56);
    g.y1 = Math.max(g.y1, py + ph + 56);
    grown.set(s, g);
  }
  for (const [s, g] of grown) {
    if (g.x0 < s.x || g.y0 < s.y || g.x1 > s.x + s.w || g.y1 > s.y + s.h)
      grown.set(s, { x: g.x0, y: g.y0, w: g.x1 - g.x0, h: g.y1 - g.y0, header: s.header });
    else grown.delete(s);
  }
  const dense = [];
  ctx.textBaseline = 'middle';
  for (const s of M.sections) {
    const b = box(s);
    if (!visible(b)) continue;
    const [x, y] = toScreen(b.x, b.y);
    const w = b.w*z, h = b.h*z;
    const head = Math.max(w < 28 ? 1 : Math.min(19, (s.header+140)*z), s.header*z);
    const top = y + s.header*z - head;
    const r = Math.min(12, 21*z, w/4);
    const pad = Math.min(w/8, clamp(40*z, 5, 36));
    ctx.beginPath();
    ctx.roundRect(x, top, w, h+y-top, r);
    ctx.fillStyle = swatches[s.color][dark ? 1 : 0];
    ctx.fill();
    const focus = selectedSection === s || hover?.section === s;
    ctx.strokeStyle = focus ? blue : dark ? '#ffffff24' : '#00000024';
    ctx.lineWidth = 1;
    ctx.stroke();
    if (selectedSection === s) handles(x, top, w, h+y-top);
    // The title is plain text on the section's own tint, not a dark bar.
    if (head < 14) {
      dense.push({section:s, x, y:top, w, h:h+y-top});
      continue;
    }
    // Only the component's name, in words: no package or frame count.
    ctx.fillStyle = focus ? blue : dark ? '#eef0f3' : '#1f2329';
    ctx.font = '600 ' + size + 'px Inter, sans-serif';
    ctx.fillText(fit(s.label, w - 2*pad), x+pad, top+head*.5);
  }
  ctx.font = '11px Inter, sans-serif';
  const used = new Set();
  let named = false;
  for (const t of shown) {
    const [x,y] = toScreen(t.x, t.y);
    const id = t.key, p = previews[id];
    const [tw,th] = sizeOf(id,t);
    const w = tw*z, h = th*z;
    const fallback = tileView !== 'jvm' && usesReference(id);
    const error = !p.hash && ((!thumbnail(id) && fallback) || tileView === 'jvm');
    if (sessions.inspection(id)) {
      const [width,height] = sessions.extent(t);
      ctx.clearRect(x,y,width*z,height*z);
    } else if (error) {
      ctx.fillStyle = dark ? '#4c353c' : '#f9e8e8';
      ctx.fillRect(x,y,w,h);
      ctx.fillStyle = dark ? '#ffb9bf' : '#993f45';
      const label = fit(failureText(id), w-10);
      if (h > 14 && label) ctx.fillText(label, x+5,y+h/2);
    } else if ((fallback || !M.liveBuild) && (p.hash || thumbnail(id))) {
      if (!drawReference(id, used, x,y,w,h) && !retain(t,x,y,w,h)) placeholder(ctx,x,y,w,h,dark);
    } else if (tileView === 'live' && window.boardManifest.direct?.[id] && (!live || !recordings.has(id))) {
      const direct = window.boardManifest.direct;
      const replay = window.boardManifest.pictures[id] && (renderer()?.pictureState?.(id) ?? 'pending');
      const state = stills.draw(ctx,M.pictureBuild,direct[id],x,y,w,h,dpr,mode === 'dark',z,replay);
      if (state === 'ready') {
        // Compose takes over the surface before it has drawn every tile.
        // Keep each still visible until its own recording arrives.
        if (live) liveStills++;
        else recordings.set(id,[tw,th]);
      } else {
        recordings.delete(id);
        if (state === 'failed') {
          // Let normal live fallback handle a missing file on the next update.
          delete direct[id];
          lastViewport = null;
          changed();
        }
        if (state !== 'loading' && !retain(t,x,y,w,h)) placeholder(ctx,x,y,w,h,dark);
      }
    } else if (tileView === 'live' && !recordings.has(id)) {
      // The outgoing layout already covers pending recordings. Avoid a
      // full-density PNG download and upload just to paint underneath it.
      if (!transition?.cover && !retain(t,x,y,w,h) && !((p.hash || thumbnail(id)) && drawReference(id,used,x,y,w,h)))
        placeholder(ctx,x,y,w,h,dark);
    } else {
      // Leave the renderer's plate under transparent preview pixels.
      ctx.clearRect(x,y,w,h);
    }
    if (usageFrames?.has(id)) {
      ctx.strokeStyle = '#9863fa';
      ctx.lineWidth = 3;
      ctx.strokeRect(x-3,y-3,w+6,h+6);
    }
    if (z < .245) continue;
    let inset = 0;
    const warning = needsLibrary(id) && libraryWarning(w);
    if (warning !== false) {
      // A small warning triangle, then as much of the message as the frame's width allows.
      const width = (warning ? ctx.measureText(warning).width + 4 : 0) + 22;
      ctx.fillStyle = dark ? '#5a4710' : '#fdefb2';
      ctx.beginPath();
      ctx.roundRect(x, y-18, width, 16, 6);
      ctx.fill();
      ctx.fillStyle = dark ? '#f5c84c' : '#a26d00';
      ctx.beginPath();
      ctx.moveTo(x+11, y-15); ctx.lineTo(x+16.5, y-5); ctx.lineTo(x+5.5, y-5);
      ctx.closePath();
      ctx.fill();
      ctx.fillStyle = dark ? '#5a4710' : '#fdefb2';
      ctx.fillRect(x+10.4, y-12, 1.2, 3.6);
      ctx.fillRect(x+10.4, y-7.4, 1.2, 1.2);
      ctx.fillStyle = dark ? '#ffe7a3' : '#6e4b00';
      if (warning) ctx.fillText(warning, x+20, y-10);
      inset = width + 5;
      if (w < inset + 10) continue;
    }
    if (t.only) {
      const width = ctx.measureText(t.only).width + 10;
      ctx.fillStyle = dark ? '#535b6c' : '#dfe4ee';
      ctx.beginPath();
      ctx.roundRect(x+inset, y-18, width, 16, 6);
      ctx.fill();
      ctx.fillStyle = dark ? '#fff' : '#303948';
      ctx.fillText(t.only, x+inset+5, y-10);
      inset += width + 5;
      if (w < inset + 5) continue;
    }
    if (!t.label) continue;
    const label = fit(t.label, w-inset);
    if (label.endsWith('…') && label.length < 10) continue;
    ctx.fillStyle = selected?.tile === t || hover?.tile === t || pointed === t ? blue : dark ? '#e0e5ed' : '#414956';
    ctx.fillText(label, x+inset, y-10);
    frameLabels.set(t, [x+inset, y-18, ctx.measureText(label).width, 16]);
    if (t === pointed && label === t.label) named = true;
  }
  // Keep both small theme atlases decoded. Full-size images follow the viewport.
  for (const id of references.keys()) if (!used.has(id) && !id.startsWith('atlas-')) references.delete(id);
  ctx.textBaseline = 'alphabetic';
  for (const target of [hover, selected]) {
    if (!target?.tile || target.element?.hidden) continue;
    const { tile: t, element } = target;
    const [x,y] = toScreen(t.x,t.y);
    const [a,b,w,h] = element?.bounds || [0,0,...sessions.extent(t)];
    ctx.strokeStyle = blue;
    ctx.lineWidth = 1;
    ctx.strokeRect(x+a*z, y+b*z, w*z, h*z);
    if (target === selected) handles(x+a*z, y+b*z, w*z, h*z);
    if (element && target === hover && !measuring()) elementTag(element, x+a*z, y+b*z);
  }
  if (designing() && pointed) {
    const [x,y] = toScreen(pointed.x,pointed.y);
    const [w,h] = sessions.extent(pointed);
    // Stroke outside the frame, where a running preview can't cover it.
    ctx.strokeStyle = blue;
    ctx.lineWidth = 1;
    ctx.strokeRect(x-1.5, y-1.5, w*z+3, h*z+3);
    // Frame names stay hidden until they're readable. Name the frame under
    // the pointer so a whole page can be read without zooming in.
    // A lone frame has no label: its section already names it.
    if (!named && pointed.label) frameTag(pointed.label, x, y);
  }
  if (measuring() && !designing()) drawDistances(ctx,hover,selected,currentTree(hover?.id),toScreen,z);
  // At whole-app scale the text can be wider than a sheet. Float a
  // collision-free set of captions above the shelves, widest sheets first.
  if (dense.length) {
    ctx.font = '600 12px Inter, sans-serif';
    const occupied = dense.map(s => [s.x,s.y,s.w,s.h]);
    for (const {section, x:left, y} of dense.sort((a,b) => b.w-a.w)) {
      const x = Math.max(4,left);
      const top = y-21;
      // Most labels collide on a fitted app. Skip the font measurement
      // if even the caption's left padding is already occupied.
      const overlaps = width => occupied.some(r =>
        r[0] < x+width+3 && r[0]+r[2]+3 > x && r[1] < y-1 && r[1]+r[3] > top);
      if (overlaps(12)) continue;
      const name = fit(section.name, Math.min(124,viewW-x-12));
      if (!name) continue;
      const w = ctx.measureText(name).width+12;
      if (overlaps(w)) continue;
      occupied.push([x,top,w,19]);
      captions.set(section, [x,top,w,19]);
      // Names float above small sections as plain text on the canvas.
      ctx.fillStyle = selectedSection === section || hover?.section === section ? blue : dark ? '#d5d9e0' : '#3b414a';
      ctx.fillText(name, x+2,top+14);
    }
  }
  const focused = hover?.section || selectedSection;
  if (focused && box(focused).w * z < 180) {
    const [x,y] = toScreen(box(focused).x, box(focused).y);
    ctx.font = '600 12px Inter, sans-serif';
    const label = fit(focused.name,viewW-16);
    const width = ctx.measureText(label).width + 16;
    const left = clamp(x,0,viewW-width);
    ctx.fillStyle = '#056db6';
    ctx.fillRect(left, y-23, width, 22);
    ctx.fillStyle = 'white';
    ctx.fillText(label, left+8,y-8);
  }
  presence?.frame(ctx);
  return liveStills;
}

function headerAt(wx, wy) {
  const [px,py] = toScreen(wx,wy);
  for (const [s, rect] of captions) if (inside(rect,px,py)) return s;
  return M.sections.find(s => {
    const b = box(s);
    return wx >= b.x && wx <= b.x+b.w && wy >= b.y+Math.min(0,b.header-19/cam.z) && wy <= b.y+b.header;
  });
}


/** Truncates with an ellipsis to fit the current font into width px. */
function fit(text, width) {
  if (ctx.measureText(text).width <= width) return text;
  let lo = 0, hi = text.length;
  while (lo < hi) {
    const mid = (lo + hi + 1) >> 1;
    if (ctx.measureText(text.slice(0, mid) + '…').width <= width) lo = mid; else hi = mid - 1;
  }
  return lo > 0 ? text.slice(0, lo) + '…' : '';
}

// Small white squares on the corners of a selection, as in Figma and Kite.
function handles(x, y, w, h) {
  if (w < 12 || h < 12) return;
  ctx.fillStyle = '#fff';
  ctx.strokeStyle = blue;
  ctx.lineWidth = 1;
  for (const [cx, cy] of [[x,y],[x+w,y],[x,y+h],[x+w,y+h]]) {
    ctx.fillRect(Math.round(cx)-3, Math.round(cy)-3, 6, 6);
    ctx.strokeRect(Math.round(cx)-2.5, Math.round(cy)-2.5, 5, 5);
  }
}

function frameTag(name, x, y) {
  ctx.font = '500 11px Inter, sans-serif';
  const label = fit(name, viewW-20);
  const w = ctx.measureText(label).width + 12;
  const left = clamp(x, 4, viewW-w-4);
  const top = y < 26 ? y+4 : y-24;
  ctx.fillStyle = '#056db6';
  ctx.beginPath();
  ctx.roundRect(left, top, w, 20, 4);
  ctx.fill();
  ctx.fillStyle = '#fff';
  ctx.fillText(label, left+6, top+14);
}

function elementTag(el, x, y) {
  const parts = [el.name || el.role || (el.text ? 'Text' : 'Element')];
  if (el.file) parts.push(`${el.file.split('/').pop()}:${el.line}`);
  if (el.token) parts.push(el.token.split('.').pop());
  const label = parts.join(' · ');
  ctx.font = '11px -apple-system, Inter, sans-serif';
  const w = ctx.measureText(label).width + 10;
  const ty = y - 20 < 0 ? y + 2 : y - 20;
  ctx.fillStyle = '#2563eb';
  ctx.fillRect(x, ty, w, 18);
  ctx.fillStyle = '#fff';
  ctx.fillText(label, x + 5, ty + 13);
}

// ---------------------------------------------------------------- picking & inspection

function tileAt(wx, wy) {
  const touched = sessions.hit(wx,wy);
  if (touched) return touched;
  if (!tiles) return null;
  for (let i = tiles.length - 1; i >= 0; i--) {
    const t = tiles[i];
    if (wx < t.x || wy < t.y || wx > t.x+t.w || wy > t.y+t.h) continue;
    const [w,h] = sessions.extent(t);
    if (wx <= t.x+w && wy <= t.y+h) return t;
  }
  return null;
}

const inside = (b, x, y) => x >= b[0] && y >= b[1] && x <= b[0] + b[2] && y <= b[1] + b[3];

const elementAt = (id,x,y) => pick(currentTree(id),x,y);

function renderInspector() {
  usageFrames = null;
  // Inspect keeps its panel docked beside the canvas, empty until something is selected.
  if (designing() || (workspace !== 'dev' && !selected)) { $('inspector').hidden = true; return; }
  if (!selected) return inspect({ selection: null });
  const {tile,id} = selected;
  const unavailable = !previews[id].hash && (tileView === 'jvm' || (!thumbnail(id) && usesReference(id)));
  const tree = currentTree(id);
  inspect({
    catalog,
    mark(ids) { usageFrames = ids; changed(); },
    visit(slug,tile) { presence?.stop(); show({slug,tile},'pushState'); },
    selection: selected, manifest: M, tree,
    placeholders: tree?.live ? tree.placeholders : tileView === 'live' ? M.placeholders?.[id] : null,
    failure: unavailable && !sessions.inspection(id) ? failureText(id) : '',
    alternate: synthesized.has(id), touched: sessions.touched(id),
    // A device change preserves the selection. Read settings when copying.
    link: () => (presence?.shareBase() || location.origin + location.pathname) + '?' +
      new URLSearchParams({theme:mode,...controls.current,mode:'inspect'}) + selectedHash(),
    choose: element => select(tile,element),
    highlight(element) {
      hover = element ? {tile,id,element} : null;
      changed();
    }
  });
}

function selectedHash() {
  if (!selected) return featureHash(M.feature);
  const {id,element} = selected;
  // A navigation state belongs only to this client.
  if (sessions.inspection(id)) return featureHash(M.feature) + '/' + enc(id);
  const node = element?.index;
  const sem = element?.semantics && currentTree(id)?.semantics?.indexOf(element.semantics);
  const suffix = sem >= 0 && sem != null ? '?sem=' + sem : node != null ? '?node=' + node : '';
  return featureHash(M.feature) + '/' + enc(id) + suffix;
}

function restoreElement(tile, part) {
  if (sessions.inspection(tile.key)) return;
  const tr = tree(tile.key);
  if (!tr) { selected.part = part; return; }
  const sem = tr.semantics?.[part.sem];
  // The opposite theme may have different content or a different call tree.
  if (part.previous) {
    const c = tr.composables?.[part.node], old = part.previous;
    if (c?.file !== old.file || c?.line !== old.line || c?.name !== old.name ||
        sem?.text !== old.semantics?.text || sem?.desc !== old.semantics?.desc ||
        sem?.role !== old.semantics?.role) return renderInspector();
  }
  if (sem) select(tile, detail({tile,sem}));
  else if (tr.composables?.[part.node]) select(tile, detail({tile,index:part.node}));
}

function select(t, element = null, point) {
  selectedSection = null;
  selected = t ? { tile: t, id: variantOf(t), element, point } : null;
  panel.select(selected);
  if (t) tree(selected.id);
  if (M && !pending && (t || route().tile)) {
    const url = new URL(location.href);
    url.hash = selectedHash();
    history.replaceState(null, '', url);
  }
  renderInspector();
  changed();
}

let selectedSection;
const panel = layers({
  request: tree,
  choose(node, zoom) {
    presence?.stop();
    if (node?.section) selectSection(node.section);
    else select(node?.tile, node && detail(node));
    if (zoom) zoomSelection();
  },
  hover(node) {
    hover = node?.section ? { section: node.section } :
      node ? { tile: node.tile, id: node.tile.key, element: detail(node) } : null;
    changed();
  },
});

function detail({ tile, index, sem }) {
  return recordedDetail(currentTree(tile.key),index,sem);
}

function selectSection(section) {
  select(null);
  selectedSection = section;
  panel.select({ section });
}

function zoomSelection() {
  if (selectedSection) {
    const { x,y,w,h } = selectedSection;
    fitRect(x,y,w,h,48);
  } else if (selected) {
    const t = selected.tile;
    const [w,h] = sessions.extent(t);
    const inset = Math.min(viewW * .45, floatingPanel());
    const [above, below] = covered();
    const height = viewH - above - below;
    const pad = Math.min(60, height/6, viewW/8);
    cam.z = clamp(Math.min((viewW-inset-2*pad)/w, (height-2*pad)/h), .01, 2);
    cam.x = t.x + w/2 - (viewW-inset)/(2*cam.z);
    cam.y = t.y + h/2 - (above + height/2)/cam.z;
    changed();
  }
}

function flyTo(t) {
  select(t);
  zoomSelection();
}

function menu(button, popover) {
  const toggle = open => {
    $(button).setAttribute('aria-expanded', open);
    $(popover).hidden = !open;
  };
  $(button).onclick = () => toggle($(popover).hidden);
  document.addEventListener('click', e => {
    if (!$(button).contains(e.target)) toggle(false);
  });
  document.addEventListener('keydown', e => {
    if (e.key === 'Escape' && !$(popover).hidden) { toggle(false); e.preventDefault(); }
  });
}
menu('app-menu', 'boards');

// Moving the camera by hand stops following, as a drag or scroll does.
const byHand = action => (...args) => { presence?.stop(); action(...args); };
$('recenter').onclick = byHand(() => { fitAll(); overlay.focus(); });

// ---------------------------------------------------------------- input

let pointer = null;
let spaceDown = false;
const fingers = new Map();
let pinch = null;
const pinchState = () => {
  const [a, b] = fingers.values();
  return { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2, distance: Math.max(1, Math.hypot(a.x - b.x, a.y - b.y)) };
};
function sendPointer(e) {
  const [wx,wy] = toWorld(e.offsetX,e.offsetY);
  return sessions.pointer(e,wx,wy,tileAt(wx,wy));
}
overlay.addEventListener('pointermove', e => { pointerPosition = [e.offsetX,e.offsetY]; });
overlay.addEventListener('pointerdown', (e) => {
  clearTimeout(hoverTimer);
  if (e.button === 2) return;
  if (e.isTrusted) overlay.setPointerCapture(e.pointerId);
  if (e.pointerType === 'touch') {
    fingers.set(e.pointerId, { x: e.offsetX, y: e.offsetY });
    if (fingers.size >= 2) {
      sessions.cancelTouch();
      pinch = pinchState();
      pointer = null;
      return;
    }
  }
  if (!spaceDown && e.button === 0 && !stage.classList.contains('comment-mode') && sendPointer(e)) return;
  pointer = { x: e.offsetX, y: e.offsetY, camX: cam.x, camY: cam.y, moved: false, pan: e.button === 1 || spaceDown };
});
overlay.addEventListener('pointermove', (e) => {
  if (sessions.down && sendPointer(e)) return;
  if (fingers.has(e.pointerId)) fingers.set(e.pointerId, { x: e.offsetX, y: e.offsetY });
  if (pinch && fingers.size >= 2) {
    cameraGesture();
    const next = pinchState();
    const [wx, wy] = toWorld(pinch.x, pinch.y);
    cam.z = clamp(cam.z * next.distance / pinch.distance, ...zoomBounds(cam.z));
    cam.x = wx - next.x / cam.z;
    cam.y = wy - next.y / cam.z;
    pinch = next;
    changed();
    return;
  }
  const [wx, wy] = toWorld(e.offsetX, e.offsetY);
  if (pointer) {
    const dx = e.offsetX - pointer.x, dy = e.offsetY - pointer.y;
    if (!pointer.moved && Math.hypot(dx, dy) > 4) { pointer.moved = true; stage.classList.add('panning'); }
    if (pointer.moved) {
      cam.x = pointer.camX - dx / cam.z;
      cam.y = pointer.camY - dy / cam.z;
      if (designing()) point(tileAt(wx, wy));
      changed();
    }
    return;
  }
  updateHover(wx, wy);
});
overlay.addEventListener('pointerup', (e) => {
  fingers.delete(e.pointerId);
  if (sessions.down && sendPointer(e)) return;
  if (pinch) {
    pinch = fingers.size >= 2 ? pinchState() : null;
    stage.classList.remove('panning');
    return;
  }
  stage.classList.remove('panning');
  const p = pointer;
  pointer = null;
  if (!p || p.moved || p.pan) return;
  const [wx, wy] = toWorld(e.offsetX, e.offsetY);
  const t = tileAt(wx, wy);
  if (presence?.click(e.offsetX, e.offsetY, wx, wy, t)) return;
  if (!t) {
    if (sessions.outside(wx,wy)) return;
    // A label selects its frame or section and opens every layer under it.
    const labelled = [...frameLabels].find(([, rect]) => inside(rect, e.offsetX, e.offsetY))?.[0];
    if (labelled) {
      select(labelled);
      panel.expandAll(selected);
      return;
    }
    const s = headerAt(wx,wy);
    if (!s) return select(null);
    selectSection(s);
    panel.expandAll({ section: s });
    return;
  }
  const id = variantOf(t);
  // Wait for a completed tap so panning, pinching and comment pins stay quiet.
  if (designing() && !canRun(id)) {
    const reason = failureText(id);
    const details = errors.get(id) || previews[id].error || M.liveNotes?.[id];
    const label = previews[id].hash || thumbnail(id) ? 'Static preview' : 'Preview failed';
    const short = reason.length > 72 || /Exception|Error\b/.test(reason) ? '' : reason;
    notice(label + (short ? ' · ' + short : ''), details !== short && details);
    return;
  }
  tree(id);
  const local = [wx-t.x,wy-t.y];
  select(t, elementAt(id, ...local), local);
});
overlay.addEventListener('pointercancel', (e) => {
  fingers.delete(e.pointerId);
  if (sessions.down && sendPointer(e)) return;
  pinch = fingers.size >= 2 ? pinchState() : null;
  pointer = null;
  stage.classList.remove('panning');
});
overlay.addEventListener('pointerleave', (e) => {
  clearTimeout(hoverTimer);
  overlay.style.cursor = "";
  hover = pointed = null;
  changed();
});
overlay.addEventListener('dblclick', (e) => {
  if (stage.classList.contains('comment-mode')) return;
  const [wx, wy] = toWorld(e.offsetX, e.offsetY);
  const t = tileAt(wx, wy);
  // A section's title zooms to the section in either mode.
  const section = !t && headerAt(wx, wy);
  if (section) {
    selectSection(section);
    zoomSelection();
  } else if (t && !designing()) flyTo(t);
});
// Trackpad pinches arrive as many small Ctrl+wheel deltas. A notched mouse
// wheel sends about 100 per notch, which would zoom 2.7× at once.
const wheelStep = Math.log(1.25);
overlay.addEventListener('wheel', (e) => {
  e.preventDefault();
  cameraGesture();
  if (e.ctrlKey || e.metaKey) {
    const step = -e.deltaY * (e.deltaMode ? 0.05 : 0.0025) * (e.ctrlKey && !e.metaKey ? 4 : 1);
    zoomAt(e.offsetX, e.offsetY, Math.exp(clamp(step, -wheelStep, wheelStep)));
  }
  else {
    // Some wheels count lines or pages, not pixels. Move as far as a page would scroll.
    const unit = e.deltaMode === 1 ? 40 : e.deltaMode === 2 ? viewH : 1;
    let dx = e.deltaX * unit, dy = e.deltaY * unit;
    // Shift turns a plain mouse wheel sideways, as in Figma. Trackpads and
    // tilting wheels already report sideways movement as deltaX.
    if (e.shiftKey && !dx) [dx, dy] = [dy, 0];
    cam.x += dx / cam.z;
    cam.y += dy / cam.z;
    changed();
  }
  const [wx, wy] = toWorld(e.offsetX, e.offsetY);
  if (!designing()) updateHover(wx, wy);
  else point(tileAt(wx, wy));
}, { passive: false });

let hoverDelay;
function updateHover(wx, wy) {
  clearTimeout(hoverDelay);
  const t = tileAt(wx, wy);
  if (designing()) {
    point(t);
    // A pointer moving across the board to start a pan should not launch
    // Compose. Preserve immediate hover on a just-zoomed or warm frame.
    clearTimeout(hoverTimer);
    if (overview !== 'all') {
      if (gestureTimer || !t || renderer()?.liveReady || window.hasDesignOwner?.()) sessions.hover(t,wx,wy);
      else hoverTimer = setTimeout(() => sessions.hover(t,wx,wy), 60);
    }
    return;
  }
  if (!t) {
    const section = headerAt(wx,wy);
    hover = section ? { section } : null;
    changed();
    return;
  }
  const id = variantOf(t);
  // Avoid fetching a run of thumbnail trees when crossing the overview.
  if (Math.max(t.w,t.h) * cam.z > 140 || measuring() || selected?.id === id) tree(id);
  else if (!trees.has(id)) hoverDelay = setTimeout(() => {
    if (hover?.tile === t && !designing()) tree(id);
  }, 100);
  const element = elementAt(id, wx - t.x, wy - t.y);
  hover = { tile: t, id, element, lx: wx-t.x, ly: wy-t.y };
  changed();
}

window.addEventListener('keydown', (e) => {
  if (!M || e.defaultPrevented || (e.target.closest?.('button, a, summary') && [' ', 'Enter'].includes(e.key))) return;
  if (e.target.closest?.('#roster')) return;
  if (editingText(e.target)) {
    if (e.key === 'Escape') e.target.blur();
    return;
  }
  if (e.shiftKey && e.key.toLowerCase() === 'd') toggleWorkspace();
  else if (e.key === 'i' && !e.ctrlKey && !e.metaKey && !e.altKey && !e.repeat) setWorkspace('dev');
  else if (selected && !designing() && currentTree(selected.id) &&
      ((selected.element && e.key === 'Escape') || (e.key === 'Enter' && (selected.element || !e.shiftKey)))) {
    hover = null;
    select(selected.tile,relative(currentTree(selected.id),selected.element,e.shiftKey || e.key === 'Escape'));
    e.preventDefault();
  }
  else if (e.shiftKey && e.code === 'Digit1') fitAll();
  else if (e.shiftKey && e.code === 'Digit2') zoomSelection();
  else if (e.key === ' ') { spaceDown = true; e.preventDefault(); }
  else if (e.key === 'f' || e.key === 'F') selected || selectedSection ? zoomSelection() : fitAll();
  else if (e.key === '0') fitAll();
  else if (e.key === 'd' || e.key === 'D') setMode(mode === 'light' ? 'dark' : 'light');
  else if (!e.ctrlKey && !e.metaKey && !e.altKey && !e.repeat && (e.key === 'c' || e.key === 'C')) presence?.toggle();
  else if (e.key === '/') { e.preventDefault(); features.focus(); }
  else if (e.key === '1') zoomAt(...canvasCenter(), 1 / cam.z);
  else if (e.key === '+' || e.key === '=') zoomAt(...canvasCenter(), 1.25);
  else if (e.key === '-') zoomAt(...canvasCenter(), 0.8);
  else if (e.key === 'Escape') {
    presence?.close();
    if (sessions.key(e)) e.preventDefault();
    else if (selected) panel.up(selected);
    else select(null);
  } else if (sessions.key(e)) e.preventDefault();
});
window.addEventListener('keyup', (e) => {
  if (!editingText(e.target) && sessions.key(e)) e.preventDefault();
  if (e.key === ' ') spaceDown = false;
});
window.addEventListener('resize', () => resize());
// The canvas narrows when Inspect docks its panel beside it, and while the panel
// is resized. Frames stay where they are rather than sliding to a new centre.
// A window resize runs first and recentres, so this then sees no change.
new ResizeObserver(() => {
  if (stage.clientWidth !== viewW || stage.clientHeight !== viewH) resize(false);
}).observe(stage);

function cancelSwitch() {
  transition?.cover?.close();
  transition = null;
  controls.busy(null);
}
async function switchSettings(value,follow) {
  const key = Object.keys(value).find(k => value[k] !== controls.current[k]);
  if (!key || !M) return;
  cancelSwitch();
  const request = transition = {target:value,follow};
  controls.busy(key);
  try {
    const next = await pageDevice(value);
    if (transition !== request) return;
    const pin = anchor(tiles,selected?.tile,pointerPosition && toWorld(...pointerPosition),toWorld(viewW/2,viewH/2));
    const x = pin?.x, y = pin?.y;
    const outgoing = (M.onDemandPictures || renderer()?.usingLive) && !overview && !request.follow
      ? {settings:{...controls.current,theme:mode},records:new Map(recordings)} : null;
    request.cover = freeze(stage,overlay,surface,tiles.filter(t => visible(t)),cam,sizeOf,!!M.onDemandPictures);
    next.apply();
    resolveDevice = next.resolve;
    controls.commit(value);
    if (request.follow?.theme && request.follow.theme !== mode) {
      updateMode(request.follow.theme);
      sessions.clear(true);
      applyTheme();
    } else configureTiles(tiles,resolveDevice,synthesized);
    panel.refreshBadges();
    if (pin) { cam.x += pin.x-x; cam.y += pin.y-y; }
    if (request.follow) navigate(request.follow);
    hover = null;
    recordings.clear();
    stage.dataset.ready = '0';
    lastViewport = null;
    sessions.configure();
    if (M.liveBuild) {
      prepareManifest();
      if (M.onDemandPictures || tiles.some(t => t.dynamic || (visible(t) && canRun(t.key) && !window.boardManifest.pictures[t.key] && !window.boardManifest.direct[t.key])) ||
          !renderer()?.swap?.(window.boardManifest)) loadRenderer({outgoing,reuse:!!M.onDemandPictures || !!outgoing});
    }
    changed();
  } catch (e) {
    if (transition === request) cancelSwitch();
    console.error(e);
    notice('Couldn’t change preview settings. Try again.', e.message);
  }
}

function updateMode(m) {
  mode = m;
  localStorage.setItem('dc.mode', m);
  for (const button of $('mode').children) button.setAttribute('aria-pressed', button.dataset.theme === m);
  const url = new URL(location.href);
  url.searchParams.set('theme', m);
  if (url.href !== location.href) history.replaceState(null, '', url);
}

function setMode(m) {
  clearTimeout(hoverTimer);
  const previous = mode;
  const localSelection = selected && sessions.inspection(selected.id);
  updateMode(m);
  if (!M || previous === m) return;
  hover = null;
  stage.setAttribute('aria-busy','true');
  sessions.clear(true);
  const outgoing = M.onDemandPictures && renderer() && !overview
    ? {settings:{...controls.current,theme:previous},records:new Map(recordings)} : null;
  if (M.onDemandPictures && !overview) {
    cancelSwitch();
    releasePrevious();
    transition = {cover:freeze(stage,overlay,surface,tiles.filter(t => visible(t)),cam,sizeOf,true)};
  } else rememberSurface();
  recordings.clear();
  stage.dataset.ready = '0';
  applyTheme();
  if (M.liveBuild) {
    prepareManifest();
    if (M.onDemandPictures || !renderer()?.swap?.(window.boardManifest)) {
      loadRenderer({outgoing,reuse:!!M.onDemandPictures});
    }
  }
  if (selected) {
    const {tile,id,element} = selected;
    const sem = element?.semantics && trees.get(id)?.semantics?.indexOf(element.semantics);
    select(tile);
    if (element && !localSelection && !designing()) restoreElement(tile,{node:element.index,sem,previous:element});
  }
  else if (selectedSection) panel.select({ section: selectedSection });

  presence?.refresh();
  // Start the cold pack fetch in the key event turn, before the next paint.
  if (!frameRequested) {
    frameRequested = true;
    queueMicrotask(frame);
  }
}
for (const button of $('mode').children) button.onclick = () => setMode(button.dataset.theme);

// ---------------------------------------------------------------- start

let presence = null;
let pending;
const featureHash = slug => '#/' + (slug || 'all');
const pageForTile = (groups, tile) => tile && groups.find(group => group.search?.some(([id]) => id === tile))?.slug;
function route() {
  const [path, params] = location.hash.slice(2).split('?');
  const [slug, target] = path.split('/');
  // Keep pre-sidebar #tile links working: they open the page that holds the frame.
  let id;
  try { if (target) id = decodeURIComponent(target); } catch {}
  const tile = id || new URLSearchParams(location.hash.startsWith('#/') ? params : location.hash.slice(1)).get('tile');
  const part = params && Object.fromEntries(new URLSearchParams(params));
  // There is no page with every frame: it would load the whole app at once. Without a page, open the one that
  // holds the linked frame, or else the first page. An app without pages still opens its root manifest.
  return { slug: slugs.has(slug) ? slug : pageForTile(catalog, tile) || catalog[0]?.slug || '',
    tile, part, theme: linkedTheme() };
}

function initialCamera() {
  fitAll();
  const s = M.sections[0];
  if (s && cam.z < .11) {
    fitRect(s.x, s.y, Math.min(s.w, (viewW-96)*8), Math.min(s.h, (viewH-96)*8), 48, .85);
  }
}

function navigate(viewport) {
  const { x = 0, y = 0, zoom = cam.z, selection, theme } = viewport;
  const value = controls.valid({...controls.current,...viewport});
  if (Object.keys(value).some(k => value[k] !== controls.current[k])) {
    if (transition?.target && Object.keys(value).every(k => transition.target[k] === value[k])) {
      transition.follow = viewport;
      return;
    }
    switchSettings(value,viewport);
    return;
  }
  if (theme && theme !== mode) setMode(theme);
  if ((selected?.id || '') !== selection) select(tileByPreview.get(selection));
  cam.z = zoom;
  cam.x = x - viewW / (2 * zoom);
  cam.y = y - viewH / (2 * zoom);
  changed();
}

async function show({ slug, tile, part, viewport, theme }, historyMode) {
  if (slug && !slugs.has(slug)) return;
  if (pending?.slug === slug && viewport) {
    pending.viewport = viewport;
    return;
  }
  clearTimeout(hoverTimer);
  pending?.controller.abort();
  const request = pending = { slug, viewport, controller: new AbortController() };
  let response;
  if (!M || (M.feature || '') !== slug) {
    if (M) stage.setAttribute('aria-busy','true');
    try {
      response = await fetch(slug ? 'features/' + slug + '.json' : 'manifest.json',
        { cache: 'no-cache', priority: 'high', signal: request.controller.signal });
      if (!response.ok) throw new Error('HTTP ' + response.status + ' ' + response.statusText);
      const data = await response.json();
      if (pending !== request) return;
      const load = devicePage(data);
      const value = controls.valid({...controls.read(data.locales), ...request.viewport});
      const next = await load(value);
      if (pending !== request) return;
      cancelSwitch();
      pageDevice = load;
      next.apply();
      resolveDevice = next.resolve;
      controls.commit(value);
      stage.dataset.device = value.device;
      sessions.clear();
      recent.clear();
      presence?.close();
      hover = pointed = null;
      select(null);
      recordings.clear();
      trees.clear();
      treeLoads.clear();
      errors = new Map(Object.entries(data.recordingErrors || {}));
      for (const key of ['ready','available','missing','recordings','pictureBytes','totalRecordings']) delete stage.dataset[key];
      // Discard the previous Skia heap and in-flight scenes without adding iframe history entries.
      overview = false;
      lastViewport = null;
      const switching = !!M;
      install(data);
      if (switching && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
        stage.animate([{opacity:.88},{opacity:1}], {duration:120,easing:'ease-out'});
      }
      stage.dataset.feature = slug || 'all';
      if (M.liveBuild) loadRenderer({ target:tileByPreview.get(tile) });
      presence?.refresh();
    } catch (e) {
      if (pending !== request) return;
      pending = null;
      stage.removeAttribute('aria-busy');
      $('loading').hidden = true;
      notice('Couldn’t load this page. Try reloading.', e.message);
      console.error(e);
      return;
    }
  }
  pending = null;
  if (theme && mode !== theme) setMode(theme);
  if (historyMode) {
    const hash = featureHash(slug) + (tile ? '/' + enc(tile) : '');
    if (location.hash !== hash) {
      const url = new URL(location.href);
      url.hash = hash;
      history[historyMode](null, '', url);
    }
  }
  features.select(slug);
  const linked = tile && tileByPreview.get(tile);
  if (request.viewport) navigate(request.viewport);
  else if (linked) {
    if (!theme && !viewport && variantOf(linked) !== tile) setMode(previews[tile].night ? 'dark' : 'light');
    flyTo(linked);
    if (part && !designing()) restoreElement(linked,part);
    overlay.focus();
  } else {
    select(null);
    initialCamera();
  }
  presence?.route(part);
  return response;
}

const features = sidebar(catalog, (slug, tile) => {
  presence?.stop();
  // Search within All preserves the full canvas and its coordinate system.
  if (tile && M && !M.feature) slug = '';
  show({ slug, tile }, 'pushState');
}, resize);
// Query changes (including a different theme) can fire popstate without
// hashchange. Handle Back, Forward and direct fragment edits once each.
window.addEventListener('popstate', () => {
  presence?.stop();
  if (linkMode() && linkMode() !== workspace) setWorkspace(linkMode());
  const destination = route();
  if (M && destination.slug === (M.feature || '')) {
    const value = controls.read(M.locales);
    if (Object.keys(value).some(k => value[k] !== controls.current[k])) {
      switchSettings(value).then(() => show(destination));
      return;
    }
  }
  show(destination);
});
const initial = route();
setWorkspace(workspace);
setMode(mode);
setTileView('live');
// Name the page in the address when the link didn't, so it can be shared and reloaded.
const linked = location.hash.slice(2).split(/[/?]/)[0] === initial.slug;
const manifest = await show(initial, linked ? undefined : 'replaceState');
const baseElement = document.querySelector('base[href^="_builds/"]');
if (baseElement && manifest?.headers.get('X-Design-Canvas') === 'v1') {
  const selector = new URL('publication.json', location.href);
  let updating = false;
  async function refreshPublication() {
    if (updating || pending || transition || document.hidden) return;
    updating = true;
    try {
      const current = baseElement.getAttribute('href');
      const response = await fetch(selector, {headers:{'If-None-Match':JSON.stringify(current.split('/')[1])}});
      if (!response.ok || pending || transition) return;
      const {generation} = await response.json();
      if (!/^[a-f0-9-]{36}$/.test(generation)) return;
      const href = `_builds/${generation}/`;
      if (href === current) return;
      const base = new URL(href, selector);
      const oldPage = M;
      const oldSettings = controls.current;
      const nextCatalog = await fetch(new URL('features.json', base)).then(result => {
        if (!result.ok) throw Error('Publication catalog unavailable');
        return result.json();
      });
      const oldSlug = oldPage.feature || '';
      const slug = nextCatalog.some(group => group.slug === oldSlug) ? oldSlug :
        pageForTile(nextCatalog, selected?.id) || nextCatalog[0]?.slug || '';
      const data = await fetch(new URL(slug ? `features/${slug}.json` : 'manifest.json', base)).then(result => {
        if (!result.ok) throw Error('Publication page unavailable');
        return result.json();
      });
      const load = devicePage(data, base);
      if (pending || transition || M !== oldPage || controls.current !== oldSettings) return;
      const value = controls.read(data.locales);
      const next = await load(value);
      if (pending || transition || M !== oldPage || controls.current !== oldSettings) return;

      const previous = selected;
      const part = route().part;
      const section = selectedSection?.file || selectedSection?.title;
      releasePrevious();
      transition = {cover:freeze(stage,overlay,surface,tiles.filter(t => visible(t)),cam,sizeOf,true)};
      recent.clear();
      sessions.resetRuntime(surface);
      hover = pointed = null;
      selected = null;
      selectedSection = null;
      recordings.clear();
      trees.clear();
      treeLoads.clear();
      errors = new Map(Object.entries(data.recordingErrors || {}));
      overview = false;
      lastViewport = null;
      baseElement.setAttribute('href', href);
      catalog.splice(0, catalog.length, ...nextCatalog);
      slugs.clear();
      nextCatalog.forEach(group => slugs.add(group.slug));
      next.apply();
      pageDevice = load;
      resolveDevice = next.resolve;
      controls.commit(value);
      install(data);
      stage.dataset.feature = slug || 'all';
      features.select(slug);
      const tile = previous && tileByPreview.get(previous.id);
      select(tile || null);
      if (slug !== oldSlug) {
        if (tile) zoomSelection();
        else {
          initialCamera();
          const url = new URL(location.href);
          url.hash = featureHash(slug);
          history.replaceState(null, '', url);
        }
      }
      if (tile && part && !designing()) restoreElement(tile, {...part, previous:previous.element});
      if (section && !tile) {
        const match = data.sections.find(item => (item.file || item.title) === section);
        if (match) selectSection(match);
      }
      loadRenderer();
      presence?.refresh();
      changed();
    } catch (error) {
      // A generation can retire while its replacement is being fetched.
      // The next poll starts again at the atomic selector.
      console.debug('Board publication refresh:', error);
    } finally {
      updating = false;
    }
  }
  setInterval(refreshPublication, 5000);
}
// Start the first viewport without waiting for the collaboration modules.
if (manifest?.headers.get('X-Design-Canvas') === 'v1') {
  // Without the list the title stays plain text, as it is for an app with one version.
  fetch('/boards.json').then(r => r.json()).then(boards => {
    const versions = versionMenu(boards, M, () => mode);
    $('app-name').hidden = versions;
    $('app-menu').hidden = !versions;
  }).catch(error => console.warn('Could not load the version list', error));
  const { initPresence } = await import('./presence.js');
  presence = initPresence(manifest.headers.get('X-Canvas-Board') || M.app, {
    overlay, toScreen, toWorld, changed, tileAt, fitRect, variantOf,
    reviewLayout: tile => tile.dynamic || tile.picture ? sessions.reviewLayout(tile) : null,
    readTree(id) {
      // Running or paused sessions can show different content from the recorded tree.
      if (sessions.inspection(id) || (designing() && sessions.touched(id))) return Promise.resolve({});
      tree(id);
      return treeLoads.get(id);
    },
    initialThread: initial.part,
    tile: id => tileByPreview.get(id),
    hash: id => previews[id]?.hash,
    feature: () => M.feature || '',
    theme: () => mode,
    workspace: modeLink,
    people: features.people,
    frameSize: tile => sizeOf(tile.key,tile),
    sections: () => M.sections,
    settings: () => controls.current,
    relative: (x,y) => relativePoint(x,y,tileAt(x,y),M.sections,t => sizeOf(t.key,t)),
    viewport: () => ({ ...controls.current, theme: mode, feature: M.feature || '', x: cam.x + viewW / (2 * cam.z), y: cam.y + viewH / (2 * cam.z), zoom: cam.z }),
    selection: () => selected?.tile.key || '',
    navigate(viewport) {
      const slug = viewport.feature || '';
      if (slug === (M.feature || '') && !pending) navigate(viewport);
      else show({ slug, viewport }, 'replaceState');
    },
    bounds(tile) {
      const [w, h] = sizeOf(variantOf(tile), tile);
      return [...toScreen(tile.x, tile.y), w * cam.z, h * cam.z];
    },
  });
}
