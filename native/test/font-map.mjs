import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { loadRuntime } from "./runtime.mjs";
import { referenceJar } from "./system-fonts.mjs";

const runtimePath = fileURLToPath(new URL("../build/androidtext", import.meta.url));
const mapPath = new URL("../../live/src/wasmJsMain/resources/system/font-map.bin", import.meta.url);
const runtime = await loadRuntime(resolve(process.argv[2] ?? runtimePath));
const { api } = runtime;
const bytes = readFileSync(mapPath);
const jar = referenceJar();
const fetched = [];

globalThis.__canvasReadSystemFont = (path) => {
    assert.match(path, /^\/system\/fonts\/[^/]+$/);
    fetched.push(path);
    return execFileSync("unzip", ["-p", jar, "fonts/" + path.split("/").at(-1)]).toString("latin1");
};

runtime.withMemory(({ alloc, copy, utf16 }) => {
    const count = alloc(4);
    const input = copy(bytes);
    const faces = api.at_typeface_read(input, bytes.length, 4, count);
    assert(faces);
    const total = runtime.view.getUint32(count, true);
    assert.equal(total, 33);
    let position = 4 + bytes.readUint32BE(0);
    let sans;
    for (let i = 0; i < total; ++i) {
        const length = bytes.readUint32BE(position);
        position += 4;
        const name = bytes.toString("utf8", position, position + length);
        position += length;
        if (name === "sans-serif") sans = runtime.view.getUint32(faces + i * 4, true);
    }
    assert(sans);
    assert.equal(fetched.length, 0, "Loading the map must not fetch font bytes");
    const paint = api.at_paint_new(0);
    try {
        api.at_typeface_default(sans);
        api.at_paint_typeface(paint, sans);
        // The native copy must outlive the serialized Kotlin buffer.
        runtime.module.HEAPU8.fill(0, input, input + bytes.length);
        const text = "Jetsnack";
        for (let i = 0; i < 2; ++i) {
            const run = api.at_positioned_shape(paint, utf16(text), text.length, 0, text.length, 0);
            try {
                assert.equal(api.at_positioned_count(run), text.length);
                assert(api.at_positioned_advance(run) > 0);
            } finally {
                api.at_positioned_free(run);
            }
        }
        assert.deepEqual(fetched, ["/system/fonts/Roboto-Regular.ttf"]);
    } finally {
        api.at_paint_free(paint);
        for (let i = 0; i < total; ++i) api.at_typeface_free(runtime.view.getUint32(faces + i * 4, true));
        api.at_free(faces);
    }
});
console.log("Loaded 33 system families without fetching fonts and fetched Roboto Regular once when shaping");
