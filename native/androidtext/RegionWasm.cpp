// Based on frameworks/base/libs/hwui/jni/Region.cpp (android-17.0.0_r2).
// SkRegion operations without Skiko bindings, from frameworks/base/libs/hwui/jni/Region.cpp.
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2011 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include <SkRegion.h>
#include <cmath>
#include <emscripten/emscripten.h>

extern "C" {

EMSCRIPTEN_KEEPALIVE bool at_region_equals(const SkRegion* a, const SkRegion* b) {
    return *a == *b;
}

EMSCRIPTEN_KEEPALIVE void at_region_scale(const SkRegion* source, SkRegion* target, float scale) {
    SkRegion result;
    for (SkRegion::Iterator it(*source); !it.done(); it.next()) {
        const auto& r = it.rect();
        result.op({
            static_cast<int>(std::round(r.fLeft * scale)),
            static_cast<int>(std::round(r.fTop * scale)),
            static_cast<int>(std::round(r.fRight * scale)),
            static_cast<int>(std::round(r.fBottom * scale)),
        }, SkRegion::kUnion_Op);
    }
    target->swap(result);
}

EMSCRIPTEN_KEEPALIVE void at_region_rects(const SkRegion* region, SkIRect* out) {
    for (SkRegion::Iterator it(*region); !it.done(); it.next()) *out++ = it.rect();
}

}  // extern "C"
