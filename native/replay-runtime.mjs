// Move the pinned runtime's Android ICU breaking dictionary off the replay
// path. Positioned glyphs are already in the SKP. Install the common data
// before Compose starts and restore dictionary payloads at first use.
import { createHash } from 'node:crypto';
import { existsSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { splitText } from './replay-text.mjs';

const [, , directory] = process.argv;
const full = JSON.parse(readFileSync(join(directory, 'replay-runtime.json')));
const bytes = readFileSync(join(directory, full.wasm));
const loader = readFileSync(join(directory, full.loader), 'utf8');
const hash = data => createHash('sha256').update(data).digest('hex');
function writeAsset(name, data) {
    const file = join(directory, name);
    if (statSync(file, { throwIfNoEntry: false })?.size !== Buffer.byteLength(data)) writeFileSync(file, data);
}
const start = 127040, hyphens = 4490136, patternsEnd = 6267564;
// The pinned build places 52 aligned Minikin .hyb files immediately after
// ICU. at_install_icu_data registers their addresses. Require the region digest
// before moving them, since the next bytes belong to Skia itself.
const patternsHash = '9392eb1201f6294b699920b078a74f5c5b96954e4d2095dd4266395c9191757f';
const init = '    const icuError = module.wasmExports.at_install_icu_data();\n' +
    '    if (icuError) throw new Error(`Android ICU break data failed to load: ${icuError}`);';

function u32(offset) {
    let value = 0;
    for (let shift = 0; shift <= 28; shift += 7) {
        const byte = bytes.readUInt8(offset++);
        value += (byte & 127) * 2 ** shift;
        if (!(byte & 128)) return [value, offset];
    }
    throw new Error('Invalid WASM integer');
}

function staticData() {
    for (let offset = 8; offset < bytes.length;) {
        const id = bytes.readUInt8(offset++);
        const [size, payload] = u32(offset);
        offset = payload + size;
        if (id !== 11) continue;
        const [segments, segment] = u32(payload);
        // A single active segment with offset global.get __memory_base.
        if (segments !== 1 || bytes.readUInt32BE(segment) !== 0x0023000b) return;
        const [length, content] = u32(segment + 4);
        if (length >= hyphens + 4) return content;
    }
}

let replay = full;
const data = staticData();
if (data && loader.includes(init) && bytes.toString('ascii', data + start + 12, data + start + 16) === 'CmnD' &&
    bytes.readUInt32LE(data + hyphens) === 0x62ad7968) {
    const end = hash(bytes.subarray(data + hyphens, data + patternsEnd)) === patternsHash ? patternsEnd : hyphens;
    const tables = bytes.subarray(data + start, data + end);
    const replayLoader = splitText(loader, tables, start + 1024, hyphens - start, hash, writeAsset);
    const text = hash(tables) + '.bin';
    writeAsset(text, tables);
    // Leave memory offsets unchanged. Brotli/gzip make the zero-filled range negligible.
    bytes.fill(0, data + start, data + end);
    const wasm = hash(bytes) + '.wasm';
    writeAsset(wasm, bytes);
    // Share compiled code between replay workers and Compose, never a heap.
    // Older exports and standalone pages retain the loader's normal fetch.
    const instantiate = 'async function instantiateAsync(binary,binaryFile,imports){';
    const script = replayLoader.replace(init, '').replaceAll(full.wasm, wasm).replace(instantiate, instantiate + `
        const compiled = await globalThis.__canvasCompiledSkiko;
        if (compiled) return { module: compiled, instance: await WebAssembly.instantiate(compiled, imports) };
    `) + `
let androidTextReady;
export const prepareAndroidText = () => androidTextReady ??= awaitSkiko.then(async module => {
    const response = await fetch(new URL("${text}", import.meta.url));
    if (!response.ok) throw new Error('Could not load Android text data');
    const tables = new Uint8Array(await response.arrayBuffer());
    if (tables.length !== ${end - start}) throw new Error('Incomplete Android text data');
    new Uint8Array(module.wasmExports.memory.buffer, ${start + 1024}, tables.length).set(tables);
    const error = module.wasmExports.at_install_icu_data();
    if (error) throw new Error('Could not install Android text data: ' + error);
});
`;
    const name = 'replay-' + hash(script) + '.mjs';
    writeAsset(name, script);
    replay = { loader: name, wasm, text };
}
// Only hint assets already required by AppResources.load and SystemFiles.
// These travel alongside the text tables as replay finishes.
const resources = join(directory, 'res/values.json');
if (existsSync(resources)) {
    const {font} = JSON.parse(readFileSync(resources));
    const fonts = new Set(Object.values(font ?? {}));
    // Older live bundles instantiate a second Skiko heap. They must create
    // the GPU context only after the live module has installed its bindings.
    const scripts = readdirSync(directory).filter(name => /^live-[a-f0-9]+\.js$/.test(name));
    replay.sharedSkiko = scripts.length > 0 && scripts.every(name =>
        readFileSync(join(directory, name), 'utf8').includes('__canvasReplaySkiko'));
    replay.interactive = [
        ...readdirSync(directory).filter(name => scripts.includes(name) ||
            (/^[a-f0-9]{20}\.wasm$/.test(name) && name !== full.wasm)),
        'res/values.json', 'system/font-files.txt', 'system/font-map.bin',
        // The Compose resource reader consults both indexes at startup,
        // even for apps with no Compose strings or fonts.
        ...['res/compose-values.json', 'compose-fonts.json'].filter(path => existsSync(join(directory, path))),
        ...Array.from(fonts, name => 'res/' + name),
    ];
}
writeFileSync(join(directory, 'board-replay-runtime.json'), JSON.stringify(replay));
