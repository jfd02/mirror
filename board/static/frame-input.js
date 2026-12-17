// DOM selection and Compose both count UTF-16 units. Keep surrogate pairs
// intact when a replacement shares only half of an emoji with the old text.
export function replacement(value,next) {
  let start = 0, end = value.length, tail = next.length;
  while (start < end && start < tail && value[start] === next[start]) start++;
  if (start && /[\uD800-\uDBFF]/.test(value[start-1])) start--;
  while (end > start && tail > start && value[end-1] === next[tail-1]) { end--; tail--; }
  if (end < value.length && /[\uDC00-\uDFFF]/.test(value[end])) { end++; tail++; }
  return [next.slice(start,tail),start,end];
}

// Browser text edits are already ordered, including native replacement ranges,
// IME, undo, paste and repeat. Send each *result* in its input event. Mixing
// beforeinput ranges with a later rAF's Compose selection loses this ordering.
export function frameInput(current, lookup) {
  let pending;
  const leave = () => document.getElementById('overlay').focus({preventScroll:true});
  const actions = new Set(['Escape','BrowserBack','Enter','Tab']);

  // Virtual keyboards may send a line-break intent without a hardware key.
  function imeEnter(e,send) {
    if (e.isComposing || !['insertParagraph','insertLineBreak'].includes(e.inputType)) return;
    e.preventDefault();
    for (const type of ['keydown','keyup']) send(new KeyboardEvent(type,{key:'Enter',code:'Enter'}));
  }

  // The textarea owns native text entry (including paste and IME). Split
  // the stream at commands whose meaning depends on the focused editor.
  function flush(tap) {
    const {field} = tap;
    if (!field.value) return;
    tap.queue.push({text:field.value, start:field.selectionStart, end:field.selectionEnd});
    field.value = '';
  }

  function enqueue(tap,event) {
    flush(tap);
    tap.queue.push({event});
  }

  // DesignFrame skips both recomposition and layout while the GPU links
  // shaders. A browser animation frame alone cannot acknowledge a key.
  function drawn(source,id) {
    if (!pending?.resume || pending.item !== lookup(source,id)) return;
    const resume = pending.resume;
    pending.resume = null;
    queueMicrotask(resume);
  }

  function replay(tap) {
    if (pending !== tap || tap.composing || !tap.settled) return;
    const {item} = tap;
    if (!item.editor || !current(item)) return cancel(item);
    flush(tap);
    tap.waiting = true;
    while (tap.queue.length) {
      const editor = item.editor;
      if (!editor) return cancel(item);
      const entry = tap.queue.shift();
      editor.apply(entry);
      // Compose may recompose a callback with the new value, move focus,
      // or close the session. Keep capturing keys until that frame runs.
      if (entry.event?.type === 'keydown' || (entry.text && tap.queue.length)) {
        editor.afterLayout(tap,() => {
          tap.waiting = false;
          replay(tap);
        });
        return;
      }
    }
    cancel(item);
    if (!tap.left) item.editor?.focus();
  }

  function cancel(item) {
    if (!pending || item !== pending.item) return;
    const {field} = pending;
    pending = null;
    field.remove();
  }

  function begin(item) {
    if (pending) cancel(pending.item);
    if (item.editor) {
      item.editor.focus();
      return;
    }
    // Hold the browser focus from release until this tap reaches Compose.
    // This is a native editor so even a paste or a composition can start
    // while the interactive module is still downloading.
    const field = document.createElement('textarea');
    field.tabIndex = -1;
    field.setAttribute('aria-label','Preview input');
    field.style.cssText = 'position:fixed;opacity:0;pointer-events:none;left:0;top:0;width:1px;height:1px';
    document.body.append(field);
    const tap = pending = {field,item,queue:[]};
    for (const type of ['keydown','keyup']) field.addEventListener(type, e => {
      e.stopPropagation();
      if (tap.composing || e.isComposing) return;
      if (!actions.has(e.key) && !e.key.startsWith('Arrow') &&
          e.key !== 'Backspace' && e.key !== 'Delete') return;
      e.preventDefault();
      enqueue(tap,e);
      if (e.type === 'keydown' && e.key === 'Escape') {
        // Return keyboard control immediately. The queued edits and Escape
        // still belong to this preview, even if it hasn't opened yet.
        tap.left = true;
        field.onblur = null;
        field.remove();
        leave();
      }
    });
    field.onbeforeinput = e => {
      if (!tap.composing) imeEnter(e,event=>enqueue(tap,event));
    };
    field.oncompositionstart = () => { tap.composing = true; };
    field.oncompositionend = () => {
      tap.composing = false;
      queueMicrotask(() => { if (pending === tap) item.editor?.focus(); });
    };
    field.onblur = () => cancel(item);
    field.focus({preventScroll:true});
  }

  window.frameInputSettled = (source,id) => {
    const item = lookup(source,id);
    if (!item) return;
    if (!item.editor) cancel(item);
    else if (pending?.item === item) {
      pending.settled = true;
      item.editor.focus();
    }
  };

  window.openFrameEditor = (source,id,root,type,action,single,edit,key) => {
    const item = lookup(source,id);
    const doc = root.ownerDocument;
    const field = doc.createElement(single ? 'span' : 'div');
    field.className = 'compose-backing-field';
    field.contentEditable = 'plaintext-only';
    field.tabIndex = -1;
    field.spellcheck = false;
    field.style.pointerEvents = 'none';
    field.setAttribute('autocomplete','off');
    field.setAttribute('autocapitalize','off');
    field.setAttribute('inputmode',({
      Number:'numeric',NumberPassword:'numeric',Decimal:'decimal',Phone:'tel',Uri:'url',Email:'email'
    })[type] || 'text');
    field.setAttribute('enterkeyhint', /^(Done|Go|Next|Previous|Search|Send)$/.test(action) ? action.toLowerCase() : 'enter');
    root.append(field);
    let value = '', anchor = 0, caret = 0, composing = false, ready = false;
    const active = () => doc.activeElement === field && doc.hasFocus();

    function selection() {
      const sel = doc.getSelection();
      if (!sel || !field.contains(sel.anchorNode) || !field.contains(sel.focusNode)) return;
      // Offsets are relative to individual text nodes. Composition and
      // replace-selection edits can leave more than one node.
      function offset(node,index) {
        if (node === field.firstChild && node.nodeType === 3) return index;
        const r = doc.createRange();
        r.setStart(field,0);
        r.setEnd(node,index);
        return r.toString().length;
      }
      return [offset(sel.anchorNode,sel.anchorOffset),offset(sel.focusNode,sel.focusOffset)];
    }

    function mirror() {
      if (composing || !active()) return;
      const range = selection();
      if (field.textContent === value && range?.[0] === anchor && range[1] === caret) return;
      field.textContent = value;
      // Chromium places the next character before a terminal newline
      // unless the empty line has a layout box. A br adds no text offset.
      if (value.endsWith('\n')) field.append(doc.createElement('br'));
      const node = field.firstChild || field;
      doc.getSelection().setBaseAndExtent(node,anchor,node,caret);
    }

    function change(text, start, end, a, b, marked = '') {
      value = value.slice(0,start) + text + value.slice(end);
      anchor = a;
      caret = b;
      edit(start,end,text,a,b,Math.max(0,b-marked.length),b);
    }

    const normalize = text => single ? text.replace(/[\r\n]/g,' ') : text;
    function read(e) {
      const next = normalize(field.textContent);
      const [a,b] = selection() || [next.length,next.length];
      change(...replacement(value,next),a,b,composing ? e.data || '' : '');
      if (field.textContent !== next) mirror();
    }
    field.oninput = read;
    field.oncompositionstart = () => { composing = true; };
    field.oncompositionend = e => {
      composing = false;
      // Some IMEs finish without another input. Finish the marked range
      // without inserting the compositionend payload a second time.
      read(e);
    };
    field.onkeydown = e => {
      if (composing || e.isComposing || e.key === 'Dead') return;
      // Even an unhandled Enter must not generate a second virtual Enter
      // through beforeinput in a single-line field.
      if (actions.has(e.key) && (key(e) || (single && e.key === 'Enter'))) e.preventDefault();
      // BrowserBack hides the IME but retains hardware focus.
      if (e.key === 'Escape') {
        e.preventDefault();
        leave();
      }
    };
    field.onkeyup = e => {
      if (!composing && !e.isComposing && actions.has(e.key)) key(e);
    };
    field.onbeforeinput = e => {
      if (!composing && single) imeEnter(e,key);
    };
    function selected() {
      if (!active() || composing || field.textContent !== value) return;
      const range = selection();
      if (range && (range[0] !== anchor || range[1] !== caret)) change('',0,0,...range);
    }
    doc.addEventListener('selectionchange',selected);

    const editor = {
      afterLayout(tap,callback) {
        if (source.designGpu) tap.resume = callback;
        else source.requestAnimationFrame(callback);
      },
      apply({text,start,end,event}) {
        if (event) {
          key(event);
          return;
        }
        const at = Math.min(anchor,caret);
        change(normalize(text),at,Math.max(anchor,caret),at+start,at+end);
      },
      focus() {
        if (!ready || (item && !current(item))) return;
        const tap = pending?.item === item ? pending : null;
        // Focus may arrive on press, before Compose handles release and
        // places the caret. Apply early input only after that selection.
        if (tap) {
          if (!tap.waiting) replay(tap);
          return;
        }
        field.focus({preventScroll:true});
        mirror();
      },
      update(text,a,b) {
        if (composing) return;
        value = text;
        anchor = a;
        caret = b;
        if (!ready) {
          ready = true;
          editor.focus();
        } else mirror();
      },
      position(x,y,w,h) {
        field.style.left = x+'px';
        field.style.top = y+'px';
        field.style.width = Math.max(w,1)+'px';
        field.style.height = h+'px';
      },
      close() {
        if (item?.editor === editor) item.editor = null;
        doc.removeEventListener('selectionchange',selected);
        field.remove();
      }
    };
    if (item) item.editor = editor;
    return editor;
  };
  return {begin,cancel,drawn};
}
