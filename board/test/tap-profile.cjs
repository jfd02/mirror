// Optional instrumentation for first-tap.cjs. Use the top-level clock in
// both realms and keep the ordinary pass free of Wasm instrumentation.
function install() {
  if (self === top) window.tapMarks = {};
  const mark = key => { top.tapMarks[key] ??= Math.round(top.performance.now()); };
  if (self !== top) {
    // Separate the streaming compiler from instantiation, preserving the
    // Kotlin compiler's builtins and imported string constants.
    WebAssembly.instantiateStreaming = async (source, imports, options) => {
      mark('compileStart');
      const module = await WebAssembly.compileStreaming(source, options);
      mark('compiled');
      const instance = await WebAssembly.instantiate(module, imports);
      mark('instantiated');
      return {module, instance};
    };
    return;
  }
  function wrap(object, name) {
    const fn = object[name];
    if (!fn) return;
    object[name] = function (...args) {
      mark(name + 'Start');
      const result = fn.apply(this, args);
      mark(name + 'End');
      return result;
    };
  }
  let available;
  Object.defineProperty(window, 'framesAvailable', {
    configurable: true,
    get: () => available,
    set(fn) {
      available = view => {
        mark('framesAvailable');
        wrap(view.boardFrames, 'prepare');
        wrap(view.boardFrames, 'pointer');
        const result = fn(view);
        if (view.designGpu) wrap(view.designGpu, 'draw');
        return result;
      };
    },
  });
}

function read() {
  const view = document.querySelector('#board-surface').contentWindow;
  const offset = view.performance.timeOrigin - performance.timeOrigin;
  const downloads = view.performance.getEntriesByType('resource')
    .filter(e => /\.(wasm|bin)$/.test(e.name) && e.encodedBodySize > 100000)
    .map(e => [e.name.split('/').pop().slice(0, 8), Math.round(offset + e.startTime),
      Math.round(offset + e.responseEnd), e.encodedBodySize]);
  return {downloads, ...window.tapMarks};
}

module.exports = {install, read};
