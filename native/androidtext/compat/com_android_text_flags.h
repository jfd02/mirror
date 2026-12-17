// Based on frameworks/base/core/java/android/text/flags/flags.aconfig (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
#pragma once

// This runtime uses Minikin's C++ pattern hyphenator.
inline bool com_android_text_flags_rust_hyphenator() { return false; }
inline bool com_android_text_flags_language_specific_extent() { return true; }
inline bool com_android_text_flags_use_region_for_font_fallback() { return true; }
inline bool com_android_text_flags_emoji_presentation_font_fallback() { return true; }
inline bool com_android_text_flags_letter_spacing_justification() { return true; }
inline bool com_android_text_flags_use_fontation_by_default() { return false; }
