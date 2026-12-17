@file:OptIn(ExperimentalWasmJsInterop::class)
@file:JsModule("./skiko.mjs")

package android.graphics.natives.wasm

// CanvasWasm.cpp
internal external fun at_canvas_purge_text_cache()
internal external fun at_canvas_width(canvas: Int): Int
internal external fun at_canvas_height(canvas: Int): Int
internal external fun at_canvas_save(canvas: Int, flags: Int): Int
internal external fun at_canvas_save_count(canvas: Int): Int
internal external fun at_canvas_restore(canvas: Int): Int
internal external fun at_canvas_restore_to_count(canvas: Int, count: Int)
internal external fun at_canvas_translate(canvas: Int, x: Float, y: Float)
internal external fun at_canvas_scale(canvas: Int, x: Float, y: Float)
internal external fun at_canvas_rotate(canvas: Int, degrees: Float)
internal external fun at_canvas_skew(canvas: Int, x: Float, y: Float)
internal external fun at_canvas_clip_rect(canvas: Int, l: Float, t: Float, r: Float, b: Float, op: Int): Int
internal external fun at_canvas_clip_path(canvas: Int, path: Int, op: Int): Int
internal external fun at_canvas_clip_bounds(canvas: Int, out: Int): Int

// PaintWasm.cpp
internal external fun at_paint_new(copy: Int): Int
internal external fun at_paint_free(paint: Int)
internal external fun at_paint_reset(p: Int)
internal external fun at_paint_assign(p: Int, source: Int)
internal external fun at_paint_skia(p: Int): Int
internal external fun at_paint_typeface(p: Int, face: Int)
internal external fun at_paint_locales(p: Int, locales: Int): Int
internal external fun at_paint_set_locale_id(p: Int, id: Int)
internal external fun at_paint_features(p: Int, features: Int)
internal external fun at_paint_variations(p: Int, axes: Int, count: Int)
internal external fun at_paint_equal(first: Int, second: Int): Int
internal external fun at_paint_flags(p: Int): Int
internal external fun at_paint_set_flags(p: Int, flags: Int)
internal external fun at_paint_hinting(p: Int): Int
internal external fun at_paint_set_hinting(p: Int, mode: Int)
internal external fun at_paint_set_antialias(p: Int, value: Int)
internal external fun at_paint_set_linear(p: Int, value: Int)
internal external fun at_paint_set_subpixel(p: Int, value: Int)
internal external fun at_paint_set_bold(p: Int, value: Int)
internal external fun at_paint_set_underline(p: Int, value: Int)
internal external fun at_paint_set_strike(p: Int, value: Int)
internal external fun at_paint_set_dither(p: Int, value: Int)
internal external fun at_paint_set_filter(p: Int, value: Int)
internal external fun at_paint_set_color(p: Int, value: Int)
internal external fun at_paint_set_alpha(p: Int, value: Int)
internal external fun at_paint_style(p: Int): Int
internal external fun at_paint_set_style(p: Int, value: Int)
internal external fun at_paint_cap(p: Int): Int
internal external fun at_paint_set_cap(p: Int, value: Int)
internal external fun at_paint_join(p: Int): Int
internal external fun at_paint_set_join(p: Int, value: Int)
internal external fun at_paint_stroke(p: Int): Float
internal external fun at_paint_set_stroke(p: Int, value: Float)
internal external fun at_paint_miter(p: Int): Float
internal external fun at_paint_set_miter(p: Int, value: Float)
internal external fun at_paint_align(p: Int): Int
internal external fun at_paint_set_align(p: Int, value: Int)
internal external fun at_paint_letter_spacing(p: Int): Float
internal external fun at_paint_set_letter_spacing(p: Int, value: Float)
internal external fun at_paint_word_spacing(p: Int): Float
internal external fun at_paint_set_word_spacing(p: Int, value: Float)
internal external fun at_paint_start_hyphen(p: Int): Int
internal external fun at_paint_set_start_hyphen(p: Int, value: Int)
internal external fun at_paint_end_hyphen(p: Int): Int
internal external fun at_paint_set_end_hyphen(p: Int, value: Int)
internal external fun at_paint_variant(p: Int): Int
internal external fun at_paint_set_variant(p: Int, value: Int)
internal external fun at_paint_size(p: Int): Float
internal external fun at_paint_set_size(p: Int, value: Float)
internal external fun at_paint_scale(p: Int): Float
internal external fun at_paint_set_scale(p: Int, value: Float)
internal external fun at_paint_skew(p: Int): Float
internal external fun at_paint_set_skew(p: Int, value: Float)
internal external fun at_paint_metrics(p: Int, locale: Int, out: Int): Float
internal external fun at_paint_text_metrics(
    p: Int,
    text: Int,
    length: Int,
    start: Int,
    count: Int,
    rtl: Int,
    out: Int,
)
internal external fun at_paint_advances(
    p: Int,
    text: Int,
    length: Int,
    start: Int,
    count: Int,
    bidi: Int,
    advances: Int,
): Float
internal external fun at_paint_break_text(
    p: Int,
    text: Int,
    length: Int,
    maxWidth: Float,
    bidi: Int,
    forward: Int,
    out: Int,
): Int
internal external fun at_paint_ascent(p: Int): Float
internal external fun at_paint_descent(p: Int): Float
internal external fun at_paint_underline_position(p: Int): Float
internal external fun at_paint_underline_thickness(p: Int): Float
internal external fun at_paint_strike_position(p: Int): Float
internal external fun at_paint_strike_thickness(p: Int): Float
internal external fun at_paint_run_advance(
    p: Int,
    text: Int,
    length: Int,
    start: Int,
    count: Int,
    rtl: Int,
    offset: Int,
    out: Int,
    bounds: Int,
    clusters: Int,
): Float
internal external fun at_paint_offset_for_advance(
    p: Int,
    text: Int,
    length: Int,
    start: Int,
    count: Int,
    rtl: Int,
    advance: Float,
): Int
internal external fun at_paint_bounds(p: Int, text: Int, length: Int, bidi: Int, out: Int)
internal external fun at_paint_cursor(text: Int, start: Int, count: Int, offset: Int, option: Int): Int
internal external fun at_paint_has_glyph(p: Int, text: Int, length: Int, bidi: Int): Int
internal external fun at_paint_text_path(p: Int, text: Int, length: Int, bidi: Int, x: Float, y: Float, out: Int)
internal external fun at_paint_fill_path(p: Int, source: Int, target: Int): Int
internal external fun at_paint_set_shadow(p: Int, radius: Float, dx: Float, dy: Float, color: Int)
internal external fun at_paint_has_shadow(p: Int): Int
internal external fun at_paint_blend(p: Int, mode: Int)
internal external fun at_paint_blender(p: Int, value: Int)
internal external fun at_paint_shader(p: Int, value: Int)
internal external fun at_paint_color_filter(p: Int, value: Int)
internal external fun at_paint_mask_filter(p: Int, value: Int)
internal external fun at_paint_path_effect(p: Int, value: Int)

// androidtext.cpp
internal external fun at_alloc(size: Int): Int
internal external fun at_free(memory: Int)
internal external fun at_font(bytes: Int, size: Int, ttcIndex: Int, weight: Int, italic: Int, locales: Int): Int
internal external fun at_font_build(
    bytes: Int,
    size: Int,
    index: Int,
    weight: Int,
    italic: Int,
    locales: Int,
    path: Int,
    tags: Int,
    values: Int,
    count: Int,
): Int
internal external fun at_font_data(id: Int): Int
internal external fun at_font_size(id: Int): Int
internal external fun at_font_path(id: Int): Int
internal external fun at_font_source(id: Int): Int
internal external fun at_font_locales(id: Int): Int
internal external fun at_font_index(id: Int): Int
internal external fun at_font_packed_style(id: Int): Int
internal external fun at_font_axis_count(id: Int): Int
internal external fun at_font_axis_tag(id: Int, index: Int): Int
internal external fun at_font_axis_value(id: Int, index: Int): Float
internal external fun at_font_glyph_bounds(id: Int, glyph: Int, paint: Int, out: Int): Float
internal external fun at_font_metrics(id: Int, paint: Int, out: Int): Float
internal external fun at_font_file_revision(bytes: Int, size: Int, index: Int, out: Int): Int
internal external fun at_font_file_postscript(bytes: Int, size: Int, index: Int): Int
internal external fun at_font_file_type1(bytes: Int, size: Int, index: Int): Int
internal external fun at_family_extended(
    ids: Int,
    count: Int,
    locales: Int,
    variant: Int,
    custom: Int,
    fallback: Int,
    variable: Int,
): Int
internal external fun at_family(ids: Int, count: Int, locales: Int, variant: Int, custom: Int, fallback: Int): Int
internal external fun at_family_count(family: Int): Int
internal external fun at_family_variant(family: Int): Int
internal external fun at_family_locales(family: Int): Int
internal external fun at_family_font(family: Int, index: Int): Int
internal external fun at_collection(ids: Int, count: Int): Int
internal external fun at_typeface_families(ids: Int, count: Int, fallback: Int, weight: Int, italic: Int): Int
internal external fun at_typeface_relative(face: Int, style: Int): Int
internal external fun at_typeface_absolute(face: Int, weight: Int, italic: Int): Int
internal external fun at_typeface_alias(face: Int, weight: Int): Int
internal external fun at_typeface_variation(face: Int, tags: Int, values: Int, count: Int): Int
internal external fun at_typeface_default(face: Int)
internal external fun at_typeface_register(name: Int, face: Int)
internal external fun at_typeface_add_fonts(face: Int)
internal external fun at_font_available(out: Int, capacity: Int): Int
internal external fun at_register_locale(locales: Int)
internal external fun at_typeface_free(face: Int)
internal external fun at_typeface_style(face: Int): Int
internal external fun at_typeface_weight(face: Int): Int
internal external fun at_typeface_axis_count(face: Int): Int
internal external fun at_typeface_axis(face: Int, index: Int): Int
internal external fun at_positioned_shape(paint: Int, text: Int, length: Int, start: Int, end: Int, rtl: Int): Int
internal external fun at_positioned_free(run: Int)
internal external fun at_positioned_count(run: Int): Int
internal external fun at_positioned_advance(run: Int): Float
internal external fun at_positioned_ascent(run: Int): Float
internal external fun at_positioned_descent(run: Int): Float
internal external fun at_positioned_glyph(run: Int, i: Int): Int
internal external fun at_positioned_x(run: Int, i: Int): Float
internal external fun at_positioned_y(run: Int, i: Int): Float
internal external fun at_positioned_bold(run: Int, i: Int): Int
internal external fun at_positioned_italic(run: Int, i: Int): Int
internal external fun at_positioned_axis(run: Int, i: Int, tag: Int): Float
internal external fun at_positioned_font_count(run: Int): Int
internal external fun at_positioned_font_ref(run: Int, i: Int): Int
internal external fun at_positioned_font_index(run: Int, i: Int): Int
internal external fun at_hyphenator(locale: Int, bytes: Int, size: Int, minPrefix: Int, minSuffix: Int): Int
internal external fun at_hyphenator_alias(locale: Int, target: Int)
internal external fun at_shape(
    collection: Int,
    args: Int,
    text: Int,
    length: Int,
    start: Int,
    end: Int,
    bidi: Int,
): Int
internal external fun at_shape_free(result: Int)
internal external fun at_break(
    collection: Int,
    args: Int,
    text: Int,
    length: Int,
    width: Float,
    strategy: Int,
    style: Int,
    wordStyle: Int,
    bidi: Int,
): Int
internal external fun at_break_hyphenated(
    collection: Int,
    args: Int,
    text: Int,
    length: Int,
    width: Float,
    strategy: Int,
    style: Int,
    wordStyle: Int,
    bidi: Int,
    frequency: Int,
    fast: Int,
): Int
internal external fun at_break_free(result: Int)
internal external fun at_measured_builder_new(): Int
internal external fun at_measured_builder_free(builder: Int)
internal external fun at_measured_add_style(
    builder: Int,
    collection: Int,
    args: Int,
    style: Int,
    wordStyle: Int,
    hyphenation: Int,
    start: Int,
    end: Int,
    rtl: Int,
)
internal external fun at_measured_add_paint(
    builder: Int,
    paint: Int,
    style: Int,
    wordStyle: Int,
    hyphenation: Int,
    start: Int,
    end: Int,
    rtl: Int,
)
internal external fun at_measured_add_replacement(builder: Int, locales: Int, start: Int, end: Int, width: Float)
internal external fun at_measured_add_replacement_paint(
    builder: Int,
    paint: Int,
    start: Int,
    end: Int,
    width: Float,
)
internal external fun at_measured_build(
    builder: Int,
    hint: Int,
    text: Int,
    length: Int,
    hyphenation: Int,
    layout: Int,
    bounds: Int,
    fast: Int,
): Int
internal external fun at_measured_free(measured: Int)
internal external fun at_measured_width(measured: Int, start: Int, end: Int): Float
internal external fun at_measured_char_width(measured: Int, offset: Int): Float
internal external fun at_measured_memory(measured: Int): Int
internal external fun at_measured_bounds(measured: Int, text: Int, length: Int, start: Int, end: Int, out: Int)
internal external fun at_measured_extent(measured: Int, text: Int, length: Int, start: Int, end: Int, out: Int)
internal external fun at_line_breaker_new(
    strategy: Int,
    frequency: Int,
    justified: Int,
    indents: Int,
    count: Int,
    useBounds: Int,
): Int
internal external fun at_line_breaker_free(breaker: Int)
internal external fun at_line_breaker_compute(
    breaker: Int,
    measured: Int,
    text: Int,
    length: Int,
    firstWidth: Float,
    firstLines: Int,
    restWidth: Float,
    stops: Int,
    stopCount: Int,
    tabWidth: Float,
    indentsOffset: Int,
): Int
internal external fun at_line_result_free(result: Int)
internal external fun at_line_count(result: Int): Int
internal external fun at_line_offset(result: Int, i: Int): Int
internal external fun at_line_width(result: Int, i: Int): Float
internal external fun at_line_ascent(result: Int, i: Int): Float
internal external fun at_line_descent(result: Int, i: Int): Float
internal external fun at_line_flag(result: Int, i: Int): Int
internal external fun at_grapheme_breaks(advances: Int, text: Int, start: Int, end: Int, out: Int)
internal external fun at_draw_text(
    canvas: Int,
    drawingPaint: Int,
    text: Int,
    length: Int,
    start: Int,
    end: Int,
    contextStart: Int,
    contextEnd: Int,
    bidi: Int,
    x: Float,
    y: Float,
    path: Int,
    measured: Int,
    wholeLine: Int,
)
internal external fun at_draw_glyphs(
    canvas: Int,
    drawingPaint: Int,
    fontId: Int,
    glyphIds: Int,
    positions: Int,
    count: Int,
)

// Skiko memory accessors. Addresses index the same heap as the Android text exports.
internal external fun skia_memSetByte(pointer: Int, value: Int)
internal external fun skia_memSetChar(pointer: Int, value: Int)
internal external fun skia_memSetInt(pointer: Int, value: Int)
internal external fun skia_memSetFloat(pointer: Int, value: Float)
internal external fun skia_memGetByte(pointer: Int): Int
internal external fun skia_memGetInt(pointer: Int): Int
internal external fun skia_memGetFloat(pointer: Int): Float
