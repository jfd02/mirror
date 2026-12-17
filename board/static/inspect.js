import { bucket, callKey } from './inspect-key.mjs';
import { checks, findings } from './inspect-audit.js';
import { $, esc, notice } from './ui.js';
import { appearance, colorsFor, componentDetails, detail, surroundings, tokenName } from './inspect-model.js';

const copyIcon = '<svg width="15" height="15" viewBox="0 0 16 16"><rect x="5" y="5" width="9" height="9" rx="2"/><path d="M10 3Q10 2 8 2H4Q2 2 2 4V8Q2 10 3 10"/></svg>';
const round = value => +value.toFixed(1);
const property = (key, value) => value == null || value === '' ? '' :
  `<div class="attribute"><span>${esc(key)}</span><span>${esc(value)}</span></div>`;
const section = (name, body, action = '') => body ?
  `<section><h3>${esc(name)}${action}</h3>${body}</section>` : '';
const copy = (label,value) => `<button class="ins-copy" title="${esc(label)}" aria-label="${esc(label)}" data-copy="${esc(value)}">${copyIcon}</button>`;

function source(repo, call) {
  if (!call.file || !call.line) return '';
  const short = '<span>' + esc(call.file.split('/').pop()) + '</span>:' + esc(call.line);
  const path = [repo?.path,call.file].filter(Boolean).join('/');
  const location = path + ':' + call.line;
  const url = repo && 'https://github.com/' + repo.repo + '/blob/' + encodeURIComponent(repo.revision) + '/' +
    path.split('/').map(encodeURIComponent).join('/') + '#L' + call.line;
  return (url ? `<a class="location" target="_blank" rel="noopener noreferrer" href="${esc(url)}" title="${esc(location)} · GitHub">${short}</a>` :
    `<span class="location" title="${esc(location)}">${short}</span>`) + copy('Copy ' + location,location);
}

function chain(repo, el) {
  const calls = el.chain.filter(c=>c.name && c.name !== 'Layout').reverse();
  if (!calls.length) return '';
  const row = c => `<li data-index="${c.index}" class="${el.index === c.index ? 'current' : ''}">
    <button class="ins-call" title="${esc(c.name)}">${esc(c.name)}</button>${source(repo,c)}</li>`;
  const extra = calls.length-3;
  return section('Call chain', `<div class="ins-calls">
    ${extra > 0 ? `<details><summary>${extra} earlier calls</summary><ol class="chain">${calls.slice(0,extra).map(row).join('')}</ol></details>` : ''}
    <ol class="chain">${calls.slice(-3).map(row).join('')}</ol>
  </div>`);
}

function edges(name, values) {
  if (!values?.some(Number.isFinite)) return '';
  return `<div class="sides"><span>${name}</span>${values.map((n,i) => {
    const side = ['Top','Right','Bottom','Left'][i];
    return `<span title="${side}"><small>${side[0]}</small> ${Number.isFinite(n) ? round(n) : '–'}</span>`;
  }).join('')}</div>`;
}

function geometry(tree, el, paint) {
  const [x,y,w,h] = el.bounds;
  const {insets,gaps} = surroundings(tree,el);
  const dims = [['W',w],['H',h],['X',x],['Y',y]].map(([k,n]) => `<span><small>${k}</small> ${round(n)}</span>`).join('');
  return section('Layout', `<div class="dimensions">${dims}</div>` +
    edges('Padding',paint.padding) + edges('To parent',insets) + edges('Gaps',gaps),
    '<small>dp &nbsp; · &nbsp; Hold Alt to measure</small>');
}

const dotted = value => esc(value).replaceAll('.', '.<wbr>');

function colorAliases(aliases) {
  return aliases.length > 1 ?
    `<details><summary>${dotted(aliases[0])} <span>+${aliases.length-1}</span></summary>${aliases.slice(1).map(n=>`<div>${dotted(n)}</div>`).join('')}</details>` :
    dotted(aliases[0]);
}

function colorRow(kind,hex,tokens) {
  if (!/^#[a-f\d]{8}$/i.test(hex)) return '';
  const css = '#' + hex.slice(3) + hex.slice(1,3);
  const names = colorAliases(colorsFor(hex,tokens,kind));
  return `<div class="ins-color"><i style="background:${css}"></i><div><div>${kind} <code>${hex}</code></div>${names}</div>${copy('Copy '+kind.toLowerCase()+' color',hex)}</div>`;
}

function paints(p,tokens,text) {
  const brush = (kind,type,stops) => {
    if (!type) return '';
    const names = colorAliases(colorsFor(stops,tokens,kind));
    return property(kind,type) + (names ? `<div class="ins-brush-token">${names}</div>` : '') +
      (stops || []).map(c => colorRow(kind,c,tokens)).join('');
  };
  return section('Colours',
    colorRow('Fill',p.fillBrush && p.fill?.startsWith('#00') ? undefined : p.fill,tokens) +
    brush('Fill',p.fillBrush,p.fillStops) +
    colorRow(text ? 'Content' : 'Tint',p.content,tokens) + colorRow('Border',p.border,tokens) +
    brush('Border',p.borderBrush,p.borderStops));
}

function shape(p) {
  const radii = p.radius && [...new Set(p.radius)].length === 1 ? p.radius.slice(0,1) : p.radius;
  return section('Shape',property('Shape',p.shape) + property('Corner radius',radii && radii.join(' · ')+' dp') +
    property('Border',p.borderWidth) + property('Elevation',p.elevation));
}

function typography(sem) {
  const style = sem?.style;
  if (!style) return '';
  const fonts = style.family?.split(',') || [];
  const family = [...new Set(fonts.map(f => f.replace(/_(?:light|medium|regular|semibold|bold|italic)$/i,'')))];
  const token = tokenName(sem.token);
  return section('Typography', (token ? `<div class="ins-token">${dotted(token)}</div>` : '') +
    `<div title="${esc(style.family)}">${property('Font',family.join(', ') || 'Default')}</div>
    <div class="ins-type">${property('Size',style.size)}${property('Weight',style.weight ?? 'Normal')}
      ${property('Line height',style.lineHeight || 'Normal')}${property('Letter spacing',style.letterSpacing || 'Normal')}</div>`);
}

function accessibility(sem = {}, audit) {
  return section('Accessibility',notes(audit) + property('Role',sem.role) + property('Description',sem.desc) +
    property('Text',sem.text) + property('State',sem.state) + property('Action',sem.click && 'Click' || '') + property('Test tag',sem.tag));
}

const files = new Map();
function metadata(call,build) {
  const path = 'inspect/'+bucket(call.file)+'.json?b='+encodeURIComponent(build);
  if (!files.has(path)) files.set(path,fetch(path).then(r=>r.ok ? r.json() : {}).catch(()=>({})));
  return files.get(path).then(data=>data[callKey(call)]);
}

function excerpt(site) {
  if (!site.code) return '';
  const lines = site.code.trimEnd().split('\n');
  const inset = Math.min(...lines.filter(l=>l.trim()).map(l=>l.search(/\S/)));
  const highlighted = lines.map((line,i)=>{
    const parts = line.slice(inset).split(/(\/\/.*|"(?:\\.|[^"\\])*"|\b(?:fun|private|val|var|if|else|true|false|null|return)\b|\b[A-Z]\w*|\b\d[\w.]*)/g);
    const code = parts.map((part,j)=>j%2 ? `<b class="${/^["/]/.test(part)?'string':'symbol'}">${esc(part)}</b>` : esc(part)).join('');
    return `<span data-number="${site.line+i}">${code}</span>`;
  }).join('');
  return `<div class="ins-code"><pre tabindex="0">${highlighted}</pre>${copy('Copy code',site.code)}</div>`;
}

function preview(p) {
  const settings = [p.night && 'Dark',p.fontScale && p.fontScale!==1 && 'Font ×'+p.fontScale,p.locale,
    p.widthDp>0 && p.widthDp+' dp wide',p.heightDp>0 && p.heightDp+' dp high',p.device,p.dialog && 'Dialog'].filter(Boolean);
  return settings.length ? `<div class="ins-settings">${esc(settings.join(' · '))}</div>` : '';
}

function notes(list) {
  return list.map(([warn,label])=>`<div class="${warn?'ins-warning':'ins-match'}">${esc(label)}</div>`).join('');
}

function merged(tree,el) {
  const group = el.merged;
  if (!group) return '';
  const parent = tree.composables?.[group.index];
  const target = el.chain.find(c=>/(?:Card|Button|NavigationItem)$/.test(c.name) &&
    c.bounds.every((n,i)=>n===group.sem.bounds[i]));
  const name = target?.name || (parent?.name !== 'Layout' && parent?.name) || group.sem.role || 'group';
  const labels = [...new Set([group.sem.desc,group.sem.text,...group.labels].filter(Boolean))];
  const text = 'Part of a '+(group.sem.click?'clickable ':'')+name+(labels.length?', read as “'+labels.join(', ')+'”':'');
  return `<button class="ins-merged" title="${esc(text)}" ${target ? 'data-index="'+target.index+'"' : ''} data-sem="${tree.semantics.indexOf(group.sem)}">${esc(text)}</button>`;
}

function usageList(host,usage,{catalog,visit,mark,manifest}) {
  const plural = (n,label)=>n+' '+label+(n===1?'':'s');
  host.innerHTML = `<details class="ins-usage"><summary>Used in ${plural(usage.count,'preview')} on ${plural(usage.pages,'page')}</summary><div></div></details>`;
  const details = host.firstChild, list = details.lastElementChild;
  let ids;
  details.ontoggle = async ()=>{
    if (!details.open) return mark(null);
    if (!ids) {
      let groups;
      try { groups = await fetch('inspect/u'+usage.id+'.json?b='+encodeURIComponent(manifest.built)).then(r=>r.json()); }
      catch { list.textContent = 'Usage list unavailable'; return; }
      if (!details.isConnected) return;
      ids = new Set();
      for (const [page,...indices] of groups) {
        const group = catalog[page];
        const row = document.createElement('details');
        row.innerHTML = `<summary>${esc(group.name)} · ${indices.length}</summary>`;
        for (const i of indices) ids.add(group.search[i][0]);
        row.addEventListener('toggle',()=>{
          if (!row.open || row.childElementCount>1) return;
          row.insertAdjacentHTML('beforeend',indices.map(i=>{
            const [id,method,name,dark] = group.search[i];
            return `<button data-preview="${i}" title="${esc(id)}">${esc([method,name,dark?'Dark':'Light'].filter(Boolean).join(' · '))}</button>`;
          }).join(''));
        });
        row.onclick = e=>{
          const i = e.target.closest('button')?.dataset.preview;
          if (i!=null) visit(group.slug,group.search[i][0]);
        };
        list.append(row);
        row.open = group.slug===manifest.feature || groups.length===1;
      }
    }
    if (details.open) mark(ids);
  };
}

export function inspect(options) {
  const {selection, manifest, tree, failure, placeholders, touched, alternate, link, choose, highlight} = options;
  const panel = $('inspector'), body = $('ins-body');
  panel.hidden = false;
  // The link is to a selection, so there is nothing to copy until there is one.
  $('copy-link').hidden = !selection;
  if (!selection) {
    $('ins-title').textContent = $('ins-title').title = 'Inspect';
    body.innerHTML = '';
    return;
  }
  const {tile,id,element:el} = selection;
  const p = manifest.previews[id], repo = manifest.source;
  const tokens = tree?.tokens || manifest.tokens?.[p.night ? 'dark' : 'light'] || {};
  const data = el && componentDetails(tree,el);
  const component = data?.component;
  const selectedCall = el?.file ? el : component;
  const name = el?.name && el.name !== 'Layout' ? el.name : el?.text ? 'Text' : el?.role || component?.name;
  $('ins-title').textContent = $('ins-title').title = name || (el ? 'Element' : tile.method);
  let html = '';
  if (placeholders?.length) html += section('Partial preview', placeholders.map(({label,reason}) =>
    `<details><summary>${esc(label)}</summary><pre>${esc(reason)}</pre></details>`).join(''));
  if (failure) html += section('Preview failed',`<details><summary>Details</summary><pre class="error">${esc(failure)}</pre></details>`);
  else if (!tree) html += '<p>Reading element details…</p>';
  else if (!tree.size) html += '<p>No element data was recorded for this frame.</p>';
  else html += `<p class="ins-state">${tree.live ?
    (tree.matched ? 'Paused live screen · details from the matching recording' : 'Paused live screen') :
    (touched || alternate ? `Recorded ${p.night ? 'dark' : 'light'} preview` : 'Recorded preview')}</p>`;
  if (el) {
    const origin = component?.origin || '';
    const separate = component && component.index !== selectedCall?.index;
    const selectedData = appearance(tree,el);
    html += section('Component', `<div class="ins-component">${esc(component?.name || name || 'Element')}</div>
      <div class="ins-src ${separate ? '' : 'current'}"><span class="ins-badge" ${origin ? '' : 'hidden'}>${esc(origin)}</span>
      ${source(repo,component || selectedCall || {})}</div>${merged(tree,el)}`) +
      paints(data.paint,tokens,data.text) + typography(data.sem) + shape(data.paint) +
      geometry(tree,el,selectedData.paint) + chain(repo,el) + accessibility(selectedData.sem,checks(el,selectedData)) +
      `<div class="ins-findings">${notes(findings(data,tokens))}</div><div class="ins-usages"></div>` +
      (selectedCall?.file ? `<section class="ins-source">${separate ? `<div class="ins-src current">${source(repo,selectedCall)}</div>` : ''}
       <div class="ins-excerpts"></div></section>` : '');
  } else if (!failure) {
    html += `<section><div class="ins-src">${source(repo,tile)}</div>${property('Size',p.size && p.size.join(' × ')+' dp')}</section>`;
    if (tree?.size) html += '<p>Click an element to inspect it. Enter selects its first child. Esc or Shift+Enter selects its parent.</p>';
  }
  body.innerHTML = html + preview(p);
  body.dataset.source = tree?.live ? 'live' : tree ? 'recorded' : '';
  if (component?.file && component.index !== selectedCall?.index) {
    const badge = body.querySelector('.ins-badge');
    metadata(component,manifest.built).then(info=>{
      if (!badge.isConnected || !info?.origin) return;
      badge.textContent = info.origin;
      badge.hidden = false;
      badge.title = info.key || '';
    });
  }
  if (selectedCall?.file) {
    const box = body.querySelector('.ins-excerpts');
    metadata(selectedCall,manifest.built).then(info=>{
      if (!box.isConnected || !info) return;
      const badge = body.querySelector('.ins-badge');
      if (component?.index === selectedCall.index && info.origin) {
        badge.textContent = info.origin;
        badge.hidden = false;
        badge.title = info.key || '';
      }
      const def = info.definition;
      box.innerHTML = excerpt({...selectedCall,code:info.code}) + (def ?
        `<details><summary>Definition · ${esc(selectedCall.name)}</summary><div class="ins-src">${source(repo,def)}</div>${excerpt(def)}</details>` :
        info.key ? `<small class="ins-package">${dotted(info.key)}</small>` : '');
      body.querySelector('.ins-findings').innerHTML = notes(findings(data,tokens,info.code));
      if (info.usage) usageList(body.querySelector('.ins-usages'),info.usage,options);
    });
  }
  panel.scrollTop = 0;
  const target = row => detail(tree,row.dataset.index == null ? undefined : +row.dataset.index,tree.semantics?.[row.dataset.sem]);
  panel.onclick = async e => {
    const button = e.target.closest('button');
    if (!button) return;
    if (button.matches('.ins-call,.ins-merged')) {
      highlight(null);
      const row = button.closest('li') || button;
      choose(button.matches('.ins-merged[data-index]') ? detail(tree,+button.dataset.index) : target(row));
      $('overlay').focus({preventScroll:true});
      return;
    }
    const value = button.dataset.copy ?? (button.id==='copy-link' ? link() : null);
    if (!value) return;
    try { await navigator.clipboard.writeText(value); notice('Copied to clipboard'); }
    catch {
      // Plain HTTP on a private network may not have the Clipboard API.
      const field = document.createElement('textarea');
      field.className = 'ins-clipboard';
      field.readOnly = true;
      field.value = value;
      field.setAttribute('aria-label','Copy with Ctrl+C or ⌘C');
      button.after(field);
      field.focus();
      field.select();
      field.onblur = () => field.remove();
      notice('Press Ctrl+C or ⌘C to copy');
    }
  };
  body.onpointerover = e => {
    const row = e.target.closest('li');
    if (row && !row.contains(e.relatedTarget)) highlight(target(row));
  };
  body.onpointerout = e => {
    const row = e.target.closest('li');
    if (row && !row.contains(e.relatedTarget)) highlight(null);
  };
}
