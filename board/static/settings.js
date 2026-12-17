import { $ } from './ui.js';

const devices = [
  ['declared','As declared',''], ['small','Small','360 × 800'], ['phone','Phone','411 × 891'],
  ['foldable','Foldable','673 × 841'], ['tablet','Tablet','1280 × 800'],
];
const fonts = ['1.0','1.3','1.5','2.0'].map(n => [n, n + '×', '']);
const icons = {
  device: '<rect x="4" y="1" width="10" height="16" rx="2"/><path d="M8 14.5h2"/>',
  fontScale: '<path d="M1 14 5.5 3 10 14M3 10h5M12 8q4-2 4 1v5m0-4q-5 0-5 2.5t5 0"/>',
  locale: '<circle cx="9" cy="9" r="7"/><ellipse cx="9" cy="9" rx="3" ry="7"/><path d="M2 9h14"/>',
};
const labels = {device:'Preview device', fontScale:'Font scale', locale:'Language and direction'};
const keys = Object.keys(labels);
const languages = new Intl.DisplayNames(['en'], {type:'language'});
function locales(list) {
  const choices = list.map(tag => {
    try { return [tag,languages.of(tag),tag]; } catch { return [tag,tag,'']; }
  }).sort((a,b) => a[1].localeCompare(b[1]));
  return [['declared','As declared',''],['en-XA','Long text','en-XA'],['ar-XB','Right to left','ar-XB'],...choices];
}

export function settings(change) {
  const host = $('settings'), menu = $('setting-menu');
  const choices = {device:devices, fontScale:fonts, locale:locales([])};
  let current = {}, active;
  const buttons = {};
  function close(focus = false) {
    if (!active) return;
    menu.hidden = true;
    buttons[active].setAttribute('aria-expanded',false);
    if (focus) buttons[active].focus();
    active = null;
  }
  function open(key) {
    close();
    active = key;
    const button = buttons[key];
    button.setAttribute('aria-expanded',true);
    menu.setAttribute('aria-label',labels[key]);
    menu.replaceChildren(...choices[key].map(([value,name,note]) => {
      const item = document.createElement('button');
      item.type = 'button';
      item.role = 'menuitemradio';
      item.tabIndex = -1;
      item.dataset.value = value;
      item.setAttribute('aria-checked',value === current[key]);
      const detail = document.createElement('small');
      detail.textContent = note;
      item.append(name,detail);
      item.onclick = () => {
        close(true);
        change({...current, [key]:value});
      };
      return item;
    }));
    menu.hidden = false;
    const rect = button.getBoundingClientRect();
    menu.style.left = Math.max(4, Math.min(innerWidth-menu.offsetWidth-6, rect.left)) + 'px';
    menu.style.top = rect.bottom + 6 + 'px';
    menu.querySelector('[aria-checked=true]').focus();
  }
  for (const key of keys) {
    const b = buttons[key] = document.createElement('button');
    b.id = key;
    b.title = labels[key];
    b.setAttribute('aria-expanded',false);
    b.setAttribute('aria-haspopup','menu');
    b.setAttribute('aria-controls',menu.id);
    b.innerHTML = '<svg width="18" height="18" viewBox="0 0 18 18">' + icons[key] +
      '</svg><span></span><small></small><svg width="12" height="12" viewBox="0 0 12 12"><path d="m3 5 3 3 3-3"/></svg>';
    b.onclick = () => active === key ? close() : open(key);
    b.onkeydown = e => {
      if (['ArrowUp','ArrowDown'].includes(e.key)) { e.preventDefault(); open(key); }
    };
    host.append(b);
  }
  menu.onkeydown = e => {
    if (e.key === 'Escape') { close(true); e.preventDefault(); return; }
    if (e.key === 'Tab') { close(true); return; }
    const items = [...menu.children], i = items.indexOf(document.activeElement);
    const j = {ArrowDown:i+1, ArrowUp:i-1, Home:0, End:items.length-1}[e.key];
    if (j != null) { items[(j+items.length)%items.length].focus(); e.preventDefault(); }
    else if (e.key.length === 1 && e.key !== ' ') {
      [...items.slice(i+1),...items].find(b => b.textContent.toLowerCase().startsWith(e.key.toLowerCase()))?.focus();
      e.preventDefault();
    }
  };
  document.addEventListener('pointerdown',e => {
    if (!menu.contains(e.target) && !host.contains(e.target)) close();
  });
  const valid = input => Object.fromEntries(keys.map(key => {
    const value = input[key];
    return [key,choices[key].some(c => c[0] === value) ? value : choices[key][0][0]];
  }));
  return {
    read(list) {
      choices.locale = locales(list || []);
      const query = new URLSearchParams(location.search);
      return valid(Object.fromEntries(keys.map(k => [k,query.get(k) || localStorage.getItem('dc.'+k)])));
    },
    valid,
    get current() { return current; },
    commit(value) {
      current = value;
      const url = new URL(location.href);
      for (const k of keys) {
        const b = buttons[k];
        const [id,name,detail] = choices[k].find(c => c[0] === value[k]);
        b.querySelector('span').textContent = k === 'locale' && detail ? id : name;
        b.querySelector('small').textContent = k === 'device' ? detail : '';
        b.setAttribute('aria-label',[labels[k],name,detail].join(' ').trim());
        localStorage.setItem('dc.'+k,id);
        url.searchParams.set(k,id);
      }
      if (url.href !== location.href) history.replaceState(null,'',url);
    },
    busy(key) {
      for (const k of keys) {
        buttons[k].disabled = !!key;
        buttons[k].setAttribute('aria-busy',key === k);
      }
    },
  };
}

const rect = ({x,y,w,h,color}) => [x,y,w,h,color];
export function devicePage(page, base) {
  const original = {tiles:page.tiles.map(rect), sections:page.sections.map(rect), screen:[0,0]};
  // A live-only preview can have no JVM measurement. Keep its original
  // shelf bounds for fallback labels and the declared-dp pin format.
  const unmeasured = new Map();
  for (const tile of page.tiles) for (const id of Object.values(tile.variants || {})) {
    if (!page.previews[id].size) unmeasured.set(id,[tile.w,tile.h]);
  }
  const live = new Set(page.live);
  const sources = new Map();
  return async ({device:key,fontScale,locale}) => {
    const dynamic = fontScale !== '1.0' || locale !== 'declared';
    const preset = page.devices?.[key] || original;
    const layout = dynamic ? {...preset,...page.liveLayouts?.[key],index:null} : preset;
    if (layout.index && !sources.has(key)) {
      const response = await fetch(base ? new URL(layout.index, base) : layout.index);
      if (!response.ok) throw Error('Could not load device pictures');
      sources.set(key,await response.json());
    }
    const apply = (items,rows) => items.forEach((item,i) => {
      [item.x,item.y,item.w,item.h] = rows[i];
      if (rows[i][4] != null) item.color = rows[i][4];
    });

    const entries = sources.get(key) || {};
    const resolve = (id,other) => {
      const picture = entries[(other ? '~' : '')+id];
      const [w,h] = layout.screen;
      const p = page.previews[id];
      const declaredSize = p.size || unmeasured.get(id);
      const match = /-w(\d+)dp-h(\d+)dp-/.exec(p.qualifiers);
      const same = w === +(match?.[1] || 411) && h === +(match?.[2] || 891);
      if (page.onDemandPictures && live.has(id) && !page.recordingErrors?.[id] &&
          (dynamic || other || (key !== 'declared' && !same))) {
        return {screen:same || key === 'declared' ? [0,0] : layout.screen,
          badge:'',dynamic:true,declaredSize};
      }
      if (dynamic && live.has(id) && !page.recordingErrors?.[id])
        return {screen:layout.screen, badge:'',dynamic:true,declaredSize};
      const failed = key !== 'declared' && (!live.has(id) || (!picture && !same));
      return {picture, screen:failed ? [0,0] : layout.screen,declaredSize,
        badge:failed ? declaredSize.join(' × ') : ''};
    };
    return {resolve,apply() {
      apply(page.tiles,layout.tiles);
      apply(page.sections,layout.sections);
    }};
  };
}

export function anchor(tiles,selected,point,centre) {
  if (selected) return selected;
  let best, distance = Infinity;
  for (const t of tiles) {
    if (point && point[0]>=t.x && point[1]>=t.y && point[0]<=t.x+t.w && point[1]<=t.y+t.h) return t;
    const d = (t.x+t.w/2-centre[0])**2 + (t.y+t.h/2-centre[1])**2;
    if (d < distance) { best = t; distance = d; }
  }
  return best;
}

export function configureTiles(tiles,resolve,other) {
  for (const t of tiles) {
    const {picture,screen,badge,dynamic,declaredSize} = resolve(t.key,other.has(t.key));
    t.declaredSize = declaredSize;
    t.picture = picture;
    t.screen = screen;
    t.dynamic = dynamic;
    t.only = [t.themeOnly,badge].filter(Boolean).join(' · ');
  }
}

export function configurePreviews(tiles,meta,pictures,settings) {
  for (const t of tiles) {
    const id = t.key;
    const [w,h] = t.screen;
    if (w) meta[id] = {...meta[id], qualifiers:'board-w'+w+'dp-h'+h+'dp-'};
    if (t.dynamic) {
      meta[id] = {...meta[id],boardLocale:settings.locale,boardFontScale:+settings.fontScale};
      delete pictures[id];
    } else if (t.picture) {
      if (t.picture.remote) delete pictures[id];
      else pictures[id] = t.picture;
    }
  }
}
