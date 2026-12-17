// Based on frameworks/base/core/jni/android_text_AndroidCharacter.cpp (android-17.0.0_r2).
// ICU lookups from frameworks/base/core/jni/android_text_AndroidCharacter.cpp.
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2006, The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include <emscripten/emscripten.h>
#include <unicode/uchar.h>

extern "C" {

EMSCRIPTEN_KEEPALIVE int at_character_directionality(int codePoint) {
    constexpr int directionality[] = {0, 1, 3, 4, 5, 6, 7, 10, 11, 12, 13, 14, 15,
                                      2, 16, 17, 18, 8, 9};
    int direction = u_charDirection(codePoint);
    if (direction < 0 || direction > 18 || u_charType(codePoint) == U_UNASSIGNED) return -1;
    return directionality[direction];
}

EMSCRIPTEN_KEEPALIVE int at_character_east_asian_width(int codePoint) {
    int width = u_getIntPropertyValue(codePoint, UCHAR_EAST_ASIAN_WIDTH);
    return width < 0 || width > u_getIntPropertyMaxValue(UCHAR_EAST_ASIAN_WIDTH) ? -1 : width;
}

EMSCRIPTEN_KEEPALIVE int at_character_mirror(int codePoint) { return u_charMirror(codePoint); }

}  // extern "C"
