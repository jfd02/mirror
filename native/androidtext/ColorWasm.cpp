// Based on frameworks/base/libs/hwui/jni/android_graphics_Color.cpp (android-17.0.0_r2).
// Based on frameworks/base/libs/hwui/jni/android_graphics_ColorSpace.cpp (android-17.0.0_r2).
// Skia operations without Skiko bindings used by Android's Color and ColorSpace JNI.
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2024 The Android Open Source Project
// Copyright (C) 2019 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include <SkColor.h>
#include <SkColorSpace.h>
#include <SkImageFilter.h>
#include <SkImageFilters.h>
#include <SkRefCnt.h>
#include <SkRuntimeEffect.h>
#include <emscripten/emscripten.h>

extern "C" {

EMSCRIPTEN_KEEPALIVE void at_color_rgb_to_hsv(int red, int green, int blue, float* hsv) {
    SkRGBToHSV(red, green, blue, hsv);
}

EMSCRIPTEN_KEEPALIVE SkColor at_color_hsv_to_color(int alpha, const float* hsv) {
    return SkHSVToColor(alpha, hsv);
}

EMSCRIPTEN_KEEPALIVE SkColorSpace* at_colorspace_new(float a, float b, float c, float d,
        float e, float f, float g, const float* xyz) {
    skcms_TransferFunction transfer{g, a, b, c, d, e, f};
    skcms_Matrix3x3 matrix = {{{xyz[0], xyz[3], xyz[6]},
                              {xyz[1], xyz[4], xyz[7]},
                              {xyz[2], xyz[5], xyz[8]}}};
    return SkColorSpace::MakeRGB(transfer, matrix).release();
}

EMSCRIPTEN_KEEPALIVE void at_graphics_ref(const SkRefCnt* value) { SkSafeRef(value); }
EMSCRIPTEN_KEEPALIVE void at_graphics_unref(const SkRefCnt* value) { SkSafeUnref(value); }

EMSCRIPTEN_KEEPALIVE SkImageFilter* at_runtime_shader_effect(SkRuntimeShaderBuilder* builder,
        const char* input) {
    if (!builder || builder->child(input).fChild == nullptr) return nullptr;
    return SkImageFilters::RuntimeShader(*builder, input, nullptr).release();
}

}  // extern "C"

extern "C" EMSCRIPTEN_KEEPALIVE void at_colorspace_free(SkColorSpace* space) {
    SkSafeUnref(space);
}
