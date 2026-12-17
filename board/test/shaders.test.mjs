import { test } from 'node:test';
import assert from 'node:assert/strict';
import { parallelShaders } from '../static/design-shaders.js';

// Emscripten reuses the upload ranges as soon as GL returns. Overwrite
// them before the next rAF to catch a dangling view into the Wasm heap.
for (const khr of [false,true]) for (const success of [true,false]) {
  test((khr ? 'KHR' : 'fence') + (success ? ' defers uploads' : ' rejects a failed link'), t => {
    const queue = [], calls = [];
    globalThis.requestAnimationFrame = callback => queue.push(callback);
    t.after(() => { delete globalThis.requestAnimationFrame; });
    let done = false;
    const gl = {
      COMPILE_STATUS:1, LINK_STATUS:2, UNPACK_ALIGNMENT:3, UNPACK_ROW_LENGTH:4, RGBA:5, TIMEOUT_EXPIRED:7,
      pixelStorei(...args) { calls.push(args); },
      linkProgram() { calls.push('link'); },
      getShaderParameter() { throw Error('blocking compile check'); },
      getProgramParameter(p,key) {
        if (key === 8) return done;
        assert(done);
        return success;
      },
      getUniformLocation() { assert(done); return 'resolved'; },
      getProgramInfoLog() { return 'failed link'; },
      uniform1fv(loc,data,start,n) { calls.push([loc,...data,start,n]); },
      bufferSubData(target,i,data,start,n) { calls.push([...data,start,n]); },
      bufferData(target,data,usage,start,n) { calls.push([...data,start,n]); },
      texSubImage2D(...args) { calls.push(args[8].length); },
      isContextLost() { return false; },
      flush() {}, fenceSync() { return {}; }, clientWaitSync() { return done ? 0 : 7; }, deleteSync() {},
    };
    const shaders = parallelShaders(gl,khr && {COMPLETION_STATUS_KHR:8});
    const p = {uniformIdCounter:1};
    gl.linkProgram(p);
    assert(gl.getProgramParameter(p,gl.LINK_STATUS));
    assert(gl.getShaderParameter({},gl.COMPILE_STATUS));
    const id = gl.designUniform(p,'color');
    const data = Uint8Array.from({length:96},(_,i)=>i);
    gl.uniform1fv(p.uniformLocsById[id],data,4,3);
    gl.bufferSubData(0,10,data,11,3);
    gl.bufferData(0,data,1,9,1);
    gl.pixelStorei(gl.UNPACK_ROW_LENGTH,7);
    gl.texSubImage2D(0,0,0,0,5,2,gl.RGBA,0,data,3);
    data.fill(1);
    shaders.submit(()=>calls.push('presented'),error=>calls.push(error.message));
    queue.shift()();
    assert(shaders.pending);
    assert.deepEqual(calls,['link']);
    done = true;
    queue.shift()();
    assert(!shaders.pending);
    assert.deepEqual(calls,success ? [
      'link',['resolved',4,5,6,0,3],[11,12,13,0,3],[9,0,1],[4,7],56,'presented',
    ] : ['link','failed link']);
  });
}
