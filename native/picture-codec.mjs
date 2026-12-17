// Adapter for the pinned Skiko r3 WASM. Supply Picture's optional image
// decoder and report the typefaces in SKP order so their Android rasterization
// flags survive the round trip. The pinned exports keep their existing ABI.
import { readFileSync, writeFileSync } from 'node:fs';

const [, , path] = process.argv;
const wasm = readFileSync(path);
const module = new WebAssembly.Module(wasm);
const imports = WebAssembly.Module.imports(module);
const picture = 'org_jetbrains_skia_Picture__1nMakeFromData';

function integer(bytes, offset) {
    let value = 0;
    for (let shift = 0; shift < 35; shift += 7) {
        const byte = bytes.readUInt8(offset++);
        value += (byte & 127) * 2 ** shift;
        if (!(byte & 128)) return [value, offset];
    }
    throw new Error('Invalid WASM integer');
}

function unsigned(value) {
    const bytes = [];
    while (value >= 128) {
        bytes.push((value & 127) | 128);
        value >>>= 7;
    }
    bytes.push(value);
    return Buffer.from(bytes);
}

function exportEntry(name, type, index) {
    const bytes = Buffer.from(name);
    return Buffer.concat([unsigned(bytes.length), bytes, Buffer.of(type), unsigned(index)]);
}

// Keep the original constructor for replay and verification. The Design
// constructor has its own GrContextOptions and shares the same function type.
const imported = imports.filter(entry => entry.kind === 'function').length;
const makeGL = 5911;
let designIndex, designCode, glIndex;
let functionIndex;
let procsGlobal;
const output = [wasm.subarray(0, 8)];
for (let start = 8; start < wasm.length;) {
    const id = wasm.readUInt8(start);
    const [length, payload] = integer(wasm, start + 1);
    const end = payload + length;
    if (id === 3) {
        const [count, entries] = integer(wasm, payload);
        let offset = entries, type;
        for (let i = imported; i <= makeGL; i++) [type, offset] = integer(wasm, offset);
        designIndex = imported + count;
        write(id, [unsigned(count + 1), wasm.subarray(entries, end), unsigned(type)]);
    } else if (id === 6) {
        const [count, entries] = integer(wasm, payload);
        procsGlobal = imports.filter(entry => entry.kind === 'global').length + count;
        // The optional deserialization procs and the two typeface callbacks.
        const global = Buffer.of(0x7f, 1, 0x41, 0, 0x0b); // (global (mut i32) (i32.const 0))
        write(id, [unsigned(count + 4), wasm.subarray(entries, end), global, global, global, global]);
    } else if (id === 7) {
        const [count, entries] = integer(wasm, payload);
        let offset = entries;
        for (let index = 0; index < count; index++) {
            const [size, name] = integer(wasm, offset);
            const kind = wasm.readUInt8(name + size);
            const [target, next] = integer(wasm, name + size + 1);
            if (kind === 0 && wasm.toString('utf8', name, name + size) === picture) functionIndex = target;
            if (kind === 0 && wasm.toString('utf8', name, name + size) === 'org_jetbrains_skia_DirectContext__1nMakeGL') glIndex = target;
            offset = next;
        }
        write(id, [unsigned(count + 6), wasm.subarray(entries, end), exportEntry('canvasPictureProcs', 3, procsGlobal),
            exportEntry('canvasWritingTypeface', 3, procsGlobal + 1), exportEntry('canvasReadingTypeface', 3, procsGlobal + 2),
            exportEntry('canvasPictureSerialProcs', 3, procsGlobal + 3),
            exportEntry('canvasMakeDesignGL', 0, designIndex),
            exportEntry('canvasMarkTypefaceID', 0, 2434)]); // androidGlyphTypefaces().insert from at_draw_glyphs
    } else if (id === 10) {
        if (glIndex !== makeGL) throw new Error('Skiko GL constructor changed');
        if (functionIndex !== 13160) throw new Error('Skiko picture decoder changed');
        const [count, first] = integer(wasm, payload);
        const chunks = [unsigned(count + 1)];
        let offset = first;
        let previous = first;
        for (let i = 0; i < count; i++) {
            const [size, body] = integer(wasm, offset);
            const index = i + imported;
            const code = wasm.subarray(body, body + size);
            let patched;
            if (index === makeGL) {
                // r3 packs the glyph cache size and fSkipGLErrorChecks into
                // one i64 store at +32 (options start at +8). Preserve 8 MiB
                // and change the high word from Enable::kDefault to kYes.
                designCode = replace(code, '2000428080808420370320', 7, 1, Buffer.of(0x10));
            } else if (index === functionIndex) {
                // tee stream; const null (procs); const null (typefaces); const 100; call MakeFromStreamPriv.
                patched = replace(code, '22004100410041e400109e32', 2, 2, Buffer.concat([Buffer.of(0x23), unsigned(procsGlobal)]));
            } else if (index === 12952) {
                // SkPicture::serialize's optional SkSerialProcs immediately follows the stream.
                patched = replace(code, '20002001410041004100109e1f', 4, 2, Buffer.concat([Buffer.of(0x23), unsigned(procsGlobal + 3)]));
            } else if (index === 3998) {
                // In WriteTypefaces, after loading the SkTypeface into local 5.
                patched = replace(code, '200f20104102746a280200210502400240200d280210', 13, 0, hook(procsGlobal + 1));
            } else if (index === 6430) {
                // In the typeface tag reader, after default decoding and before retaining local 5.
                patched = replace(code, '21050b20072802900120144102746a2203280200210220032005360200', 3, 0, hook(procsGlobal + 2));
            }
            if (patched) {
                chunks.push(wasm.subarray(previous, offset), unsigned(patched.length), patched);
                previous = body + size;
            }
            offset = body + size;
        }
        chunks.push(wasm.subarray(previous, end), unsigned(designCode.length), designCode);
        write(id, chunks);
    } else {
        output.push(wasm.subarray(start, end));
    }
    start = end;
}

function hook(index) {
    const callback = Buffer.concat([Buffer.of(0x23), unsigned(index)]); // global.get callback
    // if callback: local.get typeface; global.get callback; call_indirect (i32) -> void.
    return Buffer.concat([callback, Buffer.of(0x04, 0x40, 0x20, 0x05), callback, Buffer.of(0x11, 0x00, 0x00, 0x0b)]);
}

function replace(code, bytes, offset, length, replacement) {
    const match = Buffer.from(bytes, 'hex');
    const start = code.indexOf(match);
    if (start < 0 || code.indexOf(match, start + 1) !== -1) throw new Error('Skiko picture codec changed');
    const at = start + offset;
    return Buffer.concat([code.subarray(0, at), replacement, code.subarray(at + length)]);
}

function write(id, chunks) {
    const length = chunks.reduce((size, chunk) => size + chunk.length, 0);
    output.push(Buffer.of(id), unsigned(length), ...chunks);
}

const patched = Buffer.concat(output);
if (!WebAssembly.validate(patched)) throw new Error('Invalid Skiko picture codec');
writeFileSync(path, patched);
