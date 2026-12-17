// Based on frameworks/base/libs/hwui/jni/android_graphics_Matrix.cpp (android-17.0.0_r2).
// SkMatrix operations exposed by frameworks/base/libs/hwui/jni/android_graphics_Matrix.cpp.
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2006, The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include <SkMatrix.h>
#include <SkPoint.h>
#include <SkRect.h>
#include <emscripten/emscripten.h>

extern "C" {

EMSCRIPTEN_KEEPALIVE SkMatrix* at_matrix_new(const SkMatrix* source) {
    return new SkMatrix(source ? *source : SkMatrix::I());
}

EMSCRIPTEN_KEEPALIVE void at_matrix_free(SkMatrix* matrix) { delete matrix; }

EMSCRIPTEN_KEEPALIVE bool at_matrix_rect_to_rect(SkMatrix* matrix, const SkRect* src,
        const SkRect* dst, int mode) {
    return matrix->setRectToRect(*src, *dst, static_cast<SkMatrix::ScaleToFit>(mode));
}

EMSCRIPTEN_KEEPALIVE bool at_matrix_poly_to_poly(SkMatrix* matrix, const SkPoint* src,
        const SkPoint* dst, size_t count) {
    return matrix->setPolyToPoly({src, count}, {dst, count});
}

EMSCRIPTEN_KEEPALIVE void at_matrix_map_points(const SkMatrix* matrix, SkPoint* dst,
        const SkPoint* src, size_t count, bool points) {
    if (points) matrix->mapPoints({dst, count}, {src, count});
    else matrix->mapVectors({dst, count}, {src, count});
}

EMSCRIPTEN_KEEPALIVE bool at_matrix_map_rect(const SkMatrix* matrix, SkRect* dst,
        const SkRect* src) {
    return matrix->mapRect(dst, *src);
}

EMSCRIPTEN_KEEPALIVE void at_matrix_get(const SkMatrix* matrix, float* values) {
    matrix->get9(values);
}

EMSCRIPTEN_KEEPALIVE void at_matrix_put(SkMatrix* matrix, const float* values) {
    for (int i = 0; i < 9; ++i) matrix->set(i, values[i]);
}

EMSCRIPTEN_KEEPALIVE bool at_matrix_is_identity(const SkMatrix* matrix) { return matrix->isIdentity(); }
EMSCRIPTEN_KEEPALIVE bool at_matrix_is_affine(const SkMatrix* matrix) { return matrix->asAffine(nullptr); }
EMSCRIPTEN_KEEPALIVE bool at_matrix_rect_stays_rect(const SkMatrix* matrix) { return matrix->rectStaysRect(); }
EMSCRIPTEN_KEEPALIVE void at_matrix_reset(SkMatrix* matrix) { matrix->reset(); }
EMSCRIPTEN_KEEPALIVE void at_matrix_set(SkMatrix* matrix, const SkMatrix* other) { *matrix = *other; }
EMSCRIPTEN_KEEPALIVE bool at_matrix_invert(const SkMatrix* matrix, SkMatrix* inverse) { return matrix->invert(inverse); }
EMSCRIPTEN_KEEPALIVE float at_matrix_map_radius(const SkMatrix* matrix, float radius) { return matrix->mapRadius(radius); }
EMSCRIPTEN_KEEPALIVE bool at_matrix_equals(const SkMatrix* a, const SkMatrix* b) { return *a == *b; }

EMSCRIPTEN_KEEPALIVE void at_matrix_set_sin_cos(SkMatrix* matrix, float sin, float cos,
        float x, float y, bool pivot) {
    if (pivot) matrix->setSinCos(sin, cos, x, y);
    else matrix->setSinCos(sin, cos);
}

EMSCRIPTEN_KEEPALIVE void at_matrix_set_concat(SkMatrix* matrix, const SkMatrix* a,
        const SkMatrix* b) {
    matrix->setConcat(*a, *b);
}

enum class Order { Set, Pre, Post };

EMSCRIPTEN_KEEPALIVE void at_matrix_translate(SkMatrix* matrix, Order order, float x, float y) {
    switch (order) {
        case Order::Set: matrix->setTranslate(x, y); break;
        case Order::Pre: matrix->preTranslate(x, y); break;
        case Order::Post: matrix->postTranslate(x, y); break;
    }
}

EMSCRIPTEN_KEEPALIVE void at_matrix_scale(SkMatrix* matrix, Order order, float sx, float sy,
        float x, float y, bool pivot) {
    switch (order) {
        case Order::Set: if (pivot) matrix->setScale(sx, sy, x, y); else matrix->setScale(sx, sy); break;
        case Order::Pre: if (pivot) matrix->preScale(sx, sy, x, y); else matrix->preScale(sx, sy); break;
        case Order::Post: if (pivot) matrix->postScale(sx, sy, x, y); else matrix->postScale(sx, sy); break;
    }
}

EMSCRIPTEN_KEEPALIVE void at_matrix_rotate(SkMatrix* matrix, Order order, float degrees,
        float x, float y, bool pivot) {
    switch (order) {
        case Order::Set: if (pivot) matrix->setRotate(degrees, x, y); else matrix->setRotate(degrees); break;
        case Order::Pre: if (pivot) matrix->preRotate(degrees, x, y); else matrix->preRotate(degrees); break;
        case Order::Post: if (pivot) matrix->postRotate(degrees, x, y); else matrix->postRotate(degrees); break;
    }
}

EMSCRIPTEN_KEEPALIVE void at_matrix_skew(SkMatrix* matrix, Order order, float kx, float ky,
        float x, float y, bool pivot) {
    switch (order) {
        case Order::Set: if (pivot) matrix->setSkew(kx, ky, x, y); else matrix->setSkew(kx, ky); break;
        case Order::Pre: if (pivot) matrix->preSkew(kx, ky, x, y); else matrix->preSkew(kx, ky); break;
        case Order::Post: if (pivot) matrix->postSkew(kx, ky, x, y); else matrix->postSkew(kx, ky); break;
    }
}

EMSCRIPTEN_KEEPALIVE void at_matrix_concat(SkMatrix* matrix, const SkMatrix* other, bool pre) {
    if (pre) matrix->preConcat(*other);
    else matrix->postConcat(*other);
}

}  // extern "C"
