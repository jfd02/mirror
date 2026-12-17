@file:OptIn(ExperimentalWasmJsInterop::class)
@file:JsModule("./skiko.mjs")

package android.graphics.natives.wasm

internal external fun at_matrix_new(source: Int): Int
internal external fun at_matrix_free(matrix: Int)
internal external fun at_matrix_rect_to_rect(matrix: Int, src: Int, dst: Int, mode: Int): Int
internal external fun at_matrix_poly_to_poly(matrix: Int, src: Int, dst: Int, count: Int): Int
internal external fun at_matrix_map_points(matrix: Int, dst: Int, src: Int, count: Int, points: Int)
internal external fun at_matrix_map_rect(matrix: Int, dst: Int, src: Int): Int
internal external fun at_matrix_get(matrix: Int, values: Int)
internal external fun at_matrix_put(matrix: Int, values: Int)
internal external fun at_matrix_is_identity(matrix: Int): Int
internal external fun at_matrix_is_affine(matrix: Int): Int
internal external fun at_matrix_rect_stays_rect(matrix: Int): Int
internal external fun at_matrix_reset(matrix: Int)
internal external fun at_matrix_set(matrix: Int, other: Int)
internal external fun at_matrix_invert(matrix: Int, inverse: Int): Int
internal external fun at_matrix_map_radius(matrix: Int, radius: Float): Float
internal external fun at_matrix_equals(a: Int, b: Int): Int
internal external fun at_matrix_set_sin_cos(matrix: Int, sin: Float, cos: Float, x: Float, y: Float, pivot: Int)
internal external fun at_matrix_set_concat(matrix: Int, a: Int, b: Int)
internal external fun at_matrix_translate(matrix: Int, order: Int, x: Float, y: Float)
internal external fun at_matrix_scale(matrix: Int, order: Int, sx: Float, sy: Float, x: Float, y: Float, pivot: Int)
internal external fun at_matrix_rotate(matrix: Int, order: Int, degrees: Float, x: Float, y: Float, pivot: Int)
internal external fun at_matrix_skew(matrix: Int, order: Int, kx: Float, ky: Float, x: Float, y: Float, pivot: Int)
internal external fun at_matrix_concat(matrix: Int, other: Int, pre: Int)
