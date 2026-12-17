@file:OptIn(ExperimentalWasmJsInterop::class)
@file:JsModule("./skiko.mjs")

package android.graphics.natives.wasm

internal external fun at_region_equals(a: Int, b: Int): Int
internal external fun at_region_scale(source: Int, target: Int, scale: Float)
internal external fun at_region_rects(region: Int, out: Int)
internal external fun at_path_approximate(path: Int, error: Float, size: Int): Int
internal external fun at_character_directionality(codePoint: Int): Int
internal external fun at_character_east_asian_width(codePoint: Int): Int
internal external fun at_character_mirror(codePoint: Int): Int

internal external fun at_canvas_purge_font_cache()
internal external fun at_canvas_opaque(canvas: Int): Int
internal external fun at_canvas_new(bitmap: Int): Int
internal external fun at_canvas_clear_state(canvas: Int)
internal external fun at_canvas_free(canvas: Int)
internal external fun at_canvas_save_layer(canvas: Int, l: Float, t: Float, r: Float, b: Float, paint: Int): Int
internal external fun at_canvas_save_layer_alpha(canvas: Int, l: Float, t: Float, r: Float, b: Float, alpha: Int): Int
internal external fun at_canvas_save_behind(canvas: Int, l: Int, t: Int, r: Int, b: Int): Int
internal external fun at_canvas_restore_behind(canvas: Int, count: Int, paint: Int)
internal external fun at_canvas_concat(canvas: Int, matrix: Int)
internal external fun at_canvas_concat44(canvas: Int, matrix: Int)
internal external fun at_canvas_set_matrix(canvas: Int, matrix: Int)
internal external fun at_canvas_get_matrix(canvas: Int, matrix: Int)
internal external fun at_canvas_clip_shader(canvas: Int, shader: Int, op: Int)
internal external fun at_canvas_reject_rect(canvas: Int, l: Float, t: Float, r: Float, b: Float): Int
internal external fun at_canvas_reject_path(canvas: Int, path: Int): Int
internal external fun at_draw_filter_new(clear: Int, set: Int): Int
internal external fun at_draw_filter_free(filter: Int)
internal external fun at_canvas_set_draw_filter(canvas: Int, filter: Int)
internal external fun at_canvas_draw_passes(canvas: Int, paint: Int, useLooper: Int, forceLinear: Int, count: Int): Int
internal external fun at_canvas_pass_paint(draws: Int, pass: Int): Int
internal external fun at_canvas_pass_linear(draws: Int, pass: Int): Int
internal external fun at_canvas_pass_translate(canvas: Int, draws: Int, pass: Int): Int
internal external fun at_canvas_draw_passes_free(draws: Int)
internal external fun at_bitmap_image(bitmap: Int): Int
internal external fun at_canvas_draw_mesh(canvas: Int, mesh: Int, mode: Int, paint: Int)
internal external fun at_canvas_draw_nine_patch(
    canvas: Int, image: Int, chunk: Int, l: Float, t: Float, r: Float, b: Float, paint: Int, linear: Int,
)

internal external fun at_color_rgb_to_hsv(red: Int, green: Int, blue: Int, hsv: Int)
internal external fun at_color_hsv_to_color(alpha: Int, hsv: Int): Int
internal external fun at_colorspace_new(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float, g: Float, xyz: Int): Int
internal external fun at_graphics_ref(value: Int)
internal external fun at_graphics_unref(value: Int)
internal external fun at_runtime_shader_effect(shader: Int, input: Int): Int

internal external fun at_typeface_write(buffer: Int, size: Int, position: Int, faces: Int, count: Int): Int
internal external fun at_typeface_read(buffer: Int, size: Int, position: Int, count: Int): Int
internal external fun at_font_release(font: Int)
internal external fun at_family_release(family: Int)
internal external fun at_colorspace_free(space: Int)
internal external fun at_font_clone_handle(font: Int): Int
internal external fun at_font_identity(font: Int): Int

// Skiko's MaskFilter factory returns an owned native reference.
internal external fun org_jetbrains_skia_MaskFilter__1nMakeBlur(style: Int, sigma: Float, respectCtm: Boolean): Int

// SkPaint retains the filter on set and returns an owned reference on get.
internal external fun org_jetbrains_skia_Paint__1nGetMaskFilter(paint: Int): Int
internal external fun org_jetbrains_skia_Paint__1nSetMaskFilter(paint: Int, filter: Int)
