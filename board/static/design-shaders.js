// In the pinned Ganesh builder, even fSkipGLErrorChecks=kYes leaves
// COMPILE_STATUS and LINK_STATUS synchronous. On this private GL context
// only, submit all the shaders in a flush together. Withhold presentation
// until link status (which also covers compile errors) has been checked.
export function parallelShaders(gl,extension) {
  const shader = gl.getShaderParameter.bind(gl);
  const program = gl.getProgramParameter.bind(gl);
  const link = gl.linkProgram.bind(gl);
  const linking = [], commands = [], locations = [];
  const originals = new Map();
  let rowLength = 0, alignment = 4;
  const pixelStore = gl.pixelStorei.bind(gl);
  function unpack(key,value) {
    if (key === gl.UNPACK_ROW_LENGTH) rowLength = value;
    if (key === gl.UNPACK_ALIGNMENT) alignment = value;
  }
  gl.pixelStorei = (key,value) => {
    unpack(key,value);
    pixelStore(key,value);
  };

  // The Emscripten views point into reusable Wasm scratch memory. Snapshot
  // just the upload range when deferring a command on a cache miss.
  function saveUpload(key,args) {
    const i = args.findIndex(ArrayBuffer.isView);
    if (i < 0) return;
    const data = args[i];
    const offset = key === 'bufferData' ? 3 : i+1;
    const start = args[offset] || 0;
    let length = args[offset+1];
    if (key === 'texImage2D' || key === 'texSubImage2D') {
      const width = args[key === 'texImage2D' ? 3 : 4];
      const height = args[key === 'texImage2D' ? 4 : 5];
      const format = args[6], type = args[7];
      const channels = format === gl.RGBA ? 4 : format === gl.RGB ? 3 : format === gl.RG ? 2 : 1;
      const packed = type === gl.UNSIGNED_SHORT_5_6_5 || type === gl.UNSIGNED_SHORT_4_4_4_4 ||
        type === gl.UNSIGNED_SHORT_5_5_5_1 || type === gl.UNSIGNED_INT_2_10_10_10_REV;
      const row = (rowLength || width) * (packed ? 1 : channels) * data.BYTES_PER_ELEMENT;
      length = height * Math.ceil(row/alignment) * alignment / data.BYTES_PER_ELEMENT;
    }
    if (length == null && args.length > offset) {
      throw Error('Missing upload length for '+key);
    }
    args[i] = data.slice(start,length == null ? undefined : start+length);
    if (args.length > offset) args[offset] = 0;
  }

  // Keep program creation/linking eager. Delay useProgram, uniform access
  // and subsequent state changes in submission order. Remove the wrappers
  // immediately after the flush so hot frames have no command queue.
  function defer() {
    for (const key in gl) {
      if (!/^[a-z]/.test(key) ||
          /^(get|is|create|check|clientWait|fence|design|compile|link|shader|attach|detach|bindAttrib|deleteShader)/.test(key) ||
          typeof gl[key] !== 'function') continue;
      const call = gl[key];
      originals.set(key, call);
      gl[key] = (...args) => {
        if (key === 'pixelStorei') unpack(...args);
        if (/^(uniform|buffer|tex|compressed)/.test(key)) saveUpload(key,args);
        commands.push(() => {
          const loc = args[0];
          if (loc?.designLocation) args[0] = loc.value;
          call.apply(gl,args);
        });
      };
    }
  }

  gl.linkProgram = p => {
    link(p);
    if (!linking.length) defer();
    linking.push(p);
  };
  gl.getShaderParameter = (s,key) => key === gl.COMPILE_STATUS || shader(s,key);
  gl.getProgramParameter = (p,key) => key === gl.LINK_STATUS && linking.includes(p) || program(p,key);
  gl.designUniform = (p,name) => {
    const id = p.uniformIdCounter++;
    p.uniformLocsById ||= {};
    if (!linking.includes(p)) {
      p.uniformLocsById[id] = gl.getUniformLocation(p,name);
      return id;
    }
    const loc = {designLocation:true};
    p.uniformLocsById[id] = loc;
    locations.push(() => { p.uniformLocsById[id] = loc.value = gl.getUniformLocation(p,name); });
    return id;
  };

  function submit(present,failed) {
    if (!linking.length) return present();
    for (const [key,call] of originals) gl[key] = call;
    originals.clear();
    // Without KHR, wait for the preceding GL work before asking for status.
    let checked = 0;
    let fence = !extension && gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE,0);
    gl.flush();
    function poll() {
      try {
        if (gl.isContextLost()) throw Error('Interact WebGL context lost');
        if (fence) {
          if (gl.clientWaitSync(fence,0,0) === gl.TIMEOUT_EXPIRED) return requestAnimationFrame(poll);
          gl.deleteSync(fence);
          fence = null;
        }
        const start = performance.now();
        while (checked < linking.length) {
          const p = linking[checked];
          if ((extension && !program(p,extension.COMPLETION_STATUS_KHR)) || performance.now()-start > 6) {
            return requestAnimationFrame(poll);
          }
          checked++;
          if (!program(p,gl.LINK_STATUS)) throw Error(gl.getProgramInfoLog(p) || 'Interact shader link failed');
        }
        for (const resolve of locations) resolve();
        for (const command of commands) command();
        present();
      } catch (error) {
        failed(error);
      }
      locations.length = commands.length = linking.length = 0;
    }
    requestAnimationFrame(poll);
  }
  return {submit, get pending() { return linking.length !== 0; }};
}
