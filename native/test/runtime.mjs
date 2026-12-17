import assert from "node:assert/strict";
import { readFile, realpath } from "node:fs/promises";
import { pathToFileURL } from "node:url";
import { join } from "node:path";

export async function loadRuntime(directory) {
    // Skiko disables emcc's Node I/O path for webpack. Run its browser file
    // loader unchanged and supply the XMLHttpRequest used for a file:// URL.
    const runtimeDirectory = await realpath(directory);
    const wasm = pathToFileURL(join(runtimeDirectory, "skiko.wasm")).href;
    const { window, XMLHttpRequest } = globalThis;
    globalThis.window = {};
    globalThis.XMLHttpRequest = class {
        open(method, url) {
            assert.equal(method, "GET");
            assert.equal(url, wasm);
        }

        async send() {
            try {
                const bytes = await readFile(new URL(wasm));
                this.status = 200;
                this.response = bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength);
                this.onload();
            } catch (error) {
                this.onerror(error);
            }
        }
    };

    try {
        const { awaitSkiko, loadedWasm } = await import(pathToFileURL(join(runtimeDirectory, "skiko.mjs")));
        const module = await awaitSkiko;
        return new AndroidText(module, loadedWasm._);
    } finally {
        if (window === undefined) delete globalThis.window;
        else globalThis.window = window;
        if (XMLHttpRequest === undefined) delete globalThis.XMLHttpRequest;
        else globalThis.XMLHttpRequest = XMLHttpRequest;
    }
}

class AndroidText {
    constructor(module, api) {
        this.module = module;
        this.api = api;
        assert.equal(typeof api.at_shape, "function", "The runtime needs the Android text exports");
    }

    get view() {
        return new DataView(this.module.HEAPU8.buffer);
    }

    withMemory(callback) {
        const pointers = [];
        const alloc = (size) => {
            const pointer = this.api.at_alloc(Math.max(size, 1));
            assert(pointer, `WASM allocation failed for ${size} bytes`);
            pointers.push(pointer);
            return pointer;
        };
        const copy = (bytes) => {
            const pointer = alloc(bytes.length);
            this.module.HEAPU8.set(bytes, pointer);
            return pointer;
        };
        const string = (text) => copy(Buffer.from(`${text ?? ""}\0`, "utf8"));
        const ids = (values) => {
            const pointer = alloc(4 * values.length);
            const view = this.view;
            values.forEach((id, index) => view.setUint32(pointer + 4 * index, id, true));
            return pointer;
        };
        const utf16 = (text) => copy(Buffer.from(text, "utf16le"));
        const paint = (args) => {
            const pointer = alloc(44);
            const locales = string(args.locales);
            const features = string(args.fontFeatureSettings);
            const view = this.view;
            [args.textSize, args.textScaleX, args.textSkewX, args.letterSpacing, args.wordSpacing]
                .forEach((value, i) => view.setFloat32(pointer + i * 4, value, true));
            [args.typeface.weight, args.typeface.italic, args.flags, args.hinting, locales, features]
                .forEach((value, i) => view.setUint32(pointer + 20 + i * 4, value, true));
            return pointer;
        };
        try {
            return callback({ alloc, copy, ids, string, utf16, paint });
        } finally {
            for (const pointer of pointers) this.api.at_free(pointer);
        }
    }

    font(data, { ttc = 0, weight, italic, locales }) {
        return this.withMemory(({ copy, string }) =>
            this.api.at_font(copy(data), data.length, ttc, weight, italic, string(locales)));
    }

    family(fonts, { locales = "", variant = 0, custom = false, fallback = false } = {}) {
        return this.withMemory(({ ids, string }) =>
            this.api.at_family(ids(fonts), fonts.length, string(locales), variant, custom, fallback));
    }

    collection(families) {
        return this.withMemory(({ ids }) => this.api.at_collection(ids(families), families.length));
    }

    shape(collection, args, text, start = 0, end = text.length, bidi = 4) {
        return this.withMemory(({ paint, utf16 }) => {
            const result = this.api.at_shape(collection, paint(args), utf16(text), text.length,
                start, end, bidi);
            assert(result, "Android text rejected the shape request");
            try {
                const view = this.view;
                const count = view.getUint32(result, true);
                const advance = view.getFloat32(result + 4, true);
                const glyphs = view.getUint32(result + 8, true);
                return {
                    advance,
                    glyphs: Array.from({ length: count }, (_, i) => {
                        const g = glyphs + i * 16;
                        return [
                            view.getUint32(g, true), view.getFloat32(g + 8, true),
                            view.getFloat32(g + 12, true), view.getUint32(g + 4, true),
                        ];
                    }),
                };
            } finally {
                this.api.at_shape_free(result);
            }
        });
    }

    breakLines(collection, args, text, width,
        { strategy = -1, style = 0, wordStyle = 0, bidi = 2, frequency = 0, fast = false } = {}) {
        return this.withMemory(({ paint, utf16 }) => {
            const parameters = [collection, paint(args), utf16(text), text.length, width,
                strategy, style, wordStyle, bidi];
            const result = frequency
                ? this.api.at_break_hyphenated(...parameters, frequency, fast)
                : this.api.at_break(...parameters);
            assert(result, "Android text rejected the line break request");
            try {
                const view = this.view;
                const count = view.getUint32(result, true);
                const lines = view.getUint32(result + 4, true);
                const flags = frequency ? view.getUint32(result + 8, true) : 0;
                return Array.from({ length: count }, (_, i) => [
                    view.getUint32(lines + i * 8, true), view.getFloat32(lines + i * 8 + 4, true),
                    ...(flags ? [view.getInt32(flags + i * 4, true)] : []),
                ]);
            } finally {
                this.api.at_break_free(result);
            }
        });
    }
}
