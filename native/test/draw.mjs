import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { loadRuntime } from "./runtime.mjs";
import { referenceJar } from "./system-fonts.mjs";

const defaultRuntime = fileURLToPath(new URL("../build/androidtext", import.meta.url));
const runtime = await loadRuntime(resolve(process.argv[2] ?? defaultRuntime));
const font = runtime.font(execFileSync("unzip", ["-p", referenceJar(), "fonts/Roboto-Regular.ttf"]), { weight: 400 });
const family = runtime.family([font], { fallback: true });
const api = runtime.api;
// Premultiplied RGBA from an API 37 Robolectric NATIVE bitmap Canvas. The
// reference draws Roboto Regular at 20 px in black, white, purple and gray.
const referencePixels = [
    [0, "c95b0cce1b5e5943bc10d3042610f08a6f3501601f718a363107f78a29dcc7e0"],
    [128 /* SUBPIXEL_TEXT_FLAG */, "f5a024a80d6e78e4a99492b6acf972ae8d4f10fba247af563956a8da8fbcfdfd"],
];

runtime.withMemory(({ alloc, ids, utf16, string }) => {
    const width = 128;
    const height = 128;
    const pixels = alloc(width * height * 4);
    const surface = api.org_jetbrains_skia_Surface__1nMakeRasterDirect(width, height,
        4 /* RGBA_8888 */, 2 /* PREMUL */, 0, pixels, width * 4, 0);
    assert(surface);
    const canvas = api.org_jetbrains_skia_Surface__1nGetCanvas(surface);
    const recorder = api.org_jetbrains_skia_PictureRecorder__1nMake();
    const finalize = api.org_jetbrains_skia_impl_Managed__invokeFinalizer;
    const unref = api.org_jetbrains_skia_impl_RefCnt__getFinalizer();
    const face = api.at_typeface_families(ids([family]), 1, 0, 400, 0);
    const paint = api.at_paint_new(0);
    try {
        api.at_paint_typeface(paint, face);
        api.at_paint_set_size(paint, 20);
        api.at_paint_set_flags(paint, 1);
        assert(api.at_paint_locales(paint, string("en-US")), "ICU should resolve en-US");
        const text = "Hello!";
        const input = utf16(text);
        const positioned = api.at_positioned_shape(paint, input, text.length, 0, text.length, 0);
        try {
            assert.equal(api.at_positioned_count(positioned), text.length);
            assert.equal(api.at_positioned_font_count(positioned), 1);
            assert(api.at_positioned_advance(positioned) > 0);
        } finally {
            api.at_positioned_free(positioned);
        }
        function drawRows(target) {
            for (const [row, color] of [0xff000000, 0xffffffff, 0xff4b30ed, 0xff888888].entries()) {
                api.at_paint_set_color(paint, color);
                api.at_draw_text(target, paint, input, text.length, 0, text.length, 0, text.length,
                    2 /* default left to right */, 4.25, 24.25 + row * 32, 0, 0, 1);
            }
        }
        const rasterHash = () => createHash("sha256")
            .update(runtime.module.HEAPU8.subarray(pixels, pixels + width * height * 4)).digest("hex");
        function clearAtZoom(zoom) {
            runtime.module.HEAPU8.fill(0, pixels, pixels + width * height * 4);
            api.org_jetbrains_skia_Canvas__1nResetMatrix(canvas);
            api.org_jetbrains_skia_Canvas__1nScale(canvas, zoom, zoom);
        }
        for (const [subpixel, digest] of referencePixels) {
            api.at_paint_set_flags(paint, 1 /* ANTI_ALIAS_FLAG */ | 1024 /* EMBEDDED_BITMAP_TEXT_FLAG */ | subpixel);
            drawRows(api.org_jetbrains_skia_PictureRecorder__1nBeginRecording(recorder, 0, 0, width, height, 0));
            const picture = api.org_jetbrains_skia_PictureRecorder__1nFinishRecordingAsPicture(recorder);
            try {
                for (const zoom of [1, 2, 4]) {
                    clearAtZoom(zoom);
                    api.org_jetbrains_skia_Canvas__1nDrawPicture(canvas, picture, 0, 0);
                    const recorded = rasterHash();
                    clearAtZoom(zoom);
                    drawRows(canvas);
                    const direct = rasterHash();
                    assert.equal(recorded, direct, `picture playback at ${zoom}×, subpixel flag ${subpixel}`);
                    if (zoom === 1) assert.equal(direct, digest, `direct draw, subpixel flag ${subpixel}`);
                }
            } finally {
                finalize(unref, picture);
            }
        }
    } finally {
        api.at_paint_free(paint);
        api.at_typeface_free(face);
        finalize(api.org_jetbrains_skia_PictureRecorder__1nGetFinalizer(), recorder);
        finalize(unref, surface);
    }
});
console.log("Android text matches both API 37 raster fixtures and replays exactly at 1×, 2× and 4×");
