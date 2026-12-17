// Based on frameworks/base/libs/hwui/jni/Paint.cpp (android-17.0.0_r2).
// Thin linear-memory adapters for frameworks/base/libs/hwui/jni/Paint.cpp.
// Modified for Mirror’s WebAssembly runtime.
// Copyright 2006, The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include "Hinting.h"
#include "hwui/BlurDrawLooper.h"
#include "hwui/MinikinUtils.h"
#include "hwui/Paint.h"

#include <SkFontMetrics.h>
#include <SkFontTypes.h>
#include <SkPath.h>
#include <SkPathBuilder.h>
#include <SkPathUtils.h>
#include <emscripten/emscripten.h>
#include <minikin/GraphemeBreak.h>
#include <minikin/LocaleList.h>
#include <minikin/Measurement.h>
#include <minikin/MinikinPaint.h>
#include <unicode/utf16.h>

#include <algorithm>
#include <cmath>
#include <numeric>
#include <vector>

namespace {
using android::MinikinUtils;
using android::Paint;
using android::Typeface;
using androidtext::AndroidHintingScope;
using minikin::Bidi;

Bidi direction(bool rtl) { return rtl ? Bidi::FORCE_RTL : Bidi::FORCE_LTR; }

float metricsFor(const Paint& paint, SkFontMetrics* metrics, bool useLocale) {
    const auto* face = Typeface::resolveDefault(paint.getAndroidTypeface());
    auto font = paint.getSkFont();
    const auto base = face->getFontCollection()->baseFontFaked(face->getFontStyle());
    android::MinikinFontSkia::populateSkFont(&font, base.typeface().get(), base.fakery);
    const auto spacing = font.getMetrics(metrics);
    if (useLocale) {
        const auto minikinPaint = MinikinUtils::prepareMinikinPaint(&paint, face);
        const auto extent = face->getFontCollection()->getReferenceExtentForLocale(minikinPaint);
        metrics->fAscent = std::min(extent.ascent, metrics->fAscent);
        metrics->fDescent = std::max(extent.descent, metrics->fDescent);
        metrics->fTop = std::min(metrics->fAscent, metrics->fTop);
        metrics->fBottom = std::max(metrics->fDescent, metrics->fBottom);
    }
    return spacing;
}

void writeMetrics(const SkFontMetrics& m, float* out) {
    if (!out) return;
    out[0] = m.fTop;
    out[1] = m.fAscent;
    out[2] = m.fDescent;
    out[3] = m.fBottom;
    out[4] = m.fLeading;
    out[5] = m.fUnderlinePosition;
    out[6] = m.fUnderlineThickness;
    out[7] = m.fStrikeoutPosition;
    out[8] = m.fStrikeoutThickness;
}
}  // namespace

extern "C" {

EMSCRIPTEN_KEEPALIVE Paint* at_paint_new(const Paint* copy) {
    return copy ? new Paint(*copy) : new Paint;
}

EMSCRIPTEN_KEEPALIVE void at_paint_free(Paint* paint) { delete paint; }
EMSCRIPTEN_KEEPALIVE void at_paint_reset(Paint* p) { p->reset(); }
EMSCRIPTEN_KEEPALIVE void at_paint_assign(Paint* p, const Paint* source) { *p = *source; }
EMSCRIPTEN_KEEPALIVE SkPaint* at_paint_skia(Paint* p) { return &p->toSkPaint(); }
EMSCRIPTEN_KEEPALIVE void at_paint_typeface(Paint* p, Typeface* face) { p->setAndroidTypeface(face); }
EMSCRIPTEN_KEEPALIVE uint32_t at_paint_locales(Paint* p, const char* locales) {
    const auto id = minikin::registerLocaleList(locales ? locales : "");
    p->setMinikinLocaleListId(id);
    return id;
}
EMSCRIPTEN_KEEPALIVE void at_paint_set_locale_id(Paint* p, uint32_t id) { p->setMinikinLocaleListId(id); }
EMSCRIPTEN_KEEPALIVE void at_paint_features(Paint* p, const char* features) {
    if (features) p->setFontFeatureSettings(features);
    else p->resetFontFeatures();
}
EMSCRIPTEN_KEEPALIVE void at_paint_variations(Paint* p, const minikin::FontVariation* axes, uint32_t count) {
    p->setVariationOverride(minikin::VariationSettings(axes, count));
}
EMSCRIPTEN_KEEPALIVE bool at_paint_equal(const Paint* first, const Paint* second) {
    const auto a = MinikinUtils::prepareMinikinPaint(first, first->getAndroidTypeface());
    const auto b = MinikinUtils::prepareMinikinPaint(second, second->getAndroidTypeface());
    return a == b;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_paint_flags(const Paint* p) { return p->getJavaFlags(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_flags(Paint* p, uint32_t flags) { p->setJavaFlags(flags); }
EMSCRIPTEN_KEEPALIVE int at_paint_hinting(const Paint* p) { return p->getSkFont().getHinting() != SkFontHinting::kNone; }
EMSCRIPTEN_KEEPALIVE void at_paint_set_hinting(Paint* p, int mode) {
    p->getSkFont().setHinting(mode ? SkFontHinting::kNormal : SkFontHinting::kNone);
}
EMSCRIPTEN_KEEPALIVE void at_paint_set_antialias(Paint* p, bool value) { p->setAntiAlias(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_linear(Paint* p, bool value) { p->getSkFont().setLinearMetrics(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_subpixel(Paint* p, bool value) { p->getSkFont().setSubpixel(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_bold(Paint* p, bool value) { p->getSkFont().setEmbolden(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_underline(Paint* p, bool value) { p->setUnderline(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_strike(Paint* p, bool value) { p->setStrikeThru(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_dither(Paint* p, bool value) { p->setDither(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_filter(Paint* p, bool value) { p->setFilterBitmap(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_color(Paint* p, uint32_t value) { p->setColor(value); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_alpha(Paint* p, int value) { p->setAlpha(value); }
EMSCRIPTEN_KEEPALIVE int at_paint_style(const Paint* p) { return p->getStyle(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_style(Paint* p, int value) { p->setStyle(static_cast<SkPaint::Style>(value)); }
EMSCRIPTEN_KEEPALIVE int at_paint_cap(const Paint* p) { return p->getStrokeCap(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_cap(Paint* p, int value) { p->setStrokeCap(static_cast<SkPaint::Cap>(value)); }
EMSCRIPTEN_KEEPALIVE int at_paint_join(const Paint* p) { return p->getStrokeJoin(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_join(Paint* p, int value) { p->setStrokeJoin(static_cast<SkPaint::Join>(value)); }
EMSCRIPTEN_KEEPALIVE float at_paint_stroke(const Paint* p) { return p->getStrokeWidth(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_stroke(Paint* p, float value) { p->setStrokeWidth(value); }
EMSCRIPTEN_KEEPALIVE float at_paint_miter(const Paint* p) { return p->getStrokeMiter(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_miter(Paint* p, float value) { p->setStrokeMiter(value); }
EMSCRIPTEN_KEEPALIVE int at_paint_align(const Paint* p) { return p->getTextAlign(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_align(Paint* p, int value) { p->setTextAlign(static_cast<Paint::Align>(value)); }
EMSCRIPTEN_KEEPALIVE float at_paint_letter_spacing(const Paint* p) { return p->getLetterSpacing(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_letter_spacing(Paint* p, float value) { p->setLetterSpacing(value); }
EMSCRIPTEN_KEEPALIVE float at_paint_word_spacing(const Paint* p) { return p->getWordSpacing(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_word_spacing(Paint* p, float value) { p->setWordSpacing(value); }
EMSCRIPTEN_KEEPALIVE int at_paint_start_hyphen(const Paint* p) { return static_cast<int>(p->getStartHyphenEdit()); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_start_hyphen(Paint* p, int value) { p->setStartHyphenEdit(value); }
EMSCRIPTEN_KEEPALIVE int at_paint_end_hyphen(const Paint* p) { return static_cast<int>(p->getEndHyphenEdit()); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_end_hyphen(Paint* p, int value) { p->setEndHyphenEdit(value); }
EMSCRIPTEN_KEEPALIVE int at_paint_variant(const Paint* p) {
    const auto variant = p->getFamilyVariant();
    if (!variant) return -1;
    return *variant == minikin::FamilyVariant::ELEGANT ? 0 : 1;
}
EMSCRIPTEN_KEEPALIVE void at_paint_set_variant(Paint* p, int value) {
    if (value == 0) p->setFamilyVariant(minikin::FamilyVariant::ELEGANT);
    else if (value == 1) p->setFamilyVariant(minikin::FamilyVariant::DEFAULT);
    else p->resetFamilyVariant();
}
EMSCRIPTEN_KEEPALIVE float at_paint_size(const Paint* p) { return p->getSkFont().getSize(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_size(Paint* p, float value) { p->getSkFont().setSize(value); }
EMSCRIPTEN_KEEPALIVE float at_paint_scale(const Paint* p) { return p->getSkFont().getScaleX(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_scale(Paint* p, float value) { p->getSkFont().setScaleX(value); }
EMSCRIPTEN_KEEPALIVE float at_paint_skew(const Paint* p) { return p->getSkFont().getSkewX(); }
EMSCRIPTEN_KEEPALIVE void at_paint_set_skew(Paint* p, float value) { p->getSkFont().setSkewX(value); }

EMSCRIPTEN_KEEPALIVE float at_paint_metrics(const Paint* p, bool locale, float* out) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    SkFontMetrics metrics;
    float spacing = metricsFor(*p, &metrics, locale);
    writeMetrics(metrics, out);
    return spacing;
}

EMSCRIPTEN_KEEPALIVE void at_paint_text_metrics(const Paint* p, const uint16_t* text, int length,
        int start, int count, bool rtl, float* out) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    SkFontMetrics metrics;
    metricsFor(*p, &metrics, false);
    const auto extent = MinikinUtils::getFontExtent(p, direction(rtl), p->getAndroidTypeface(),
                                                    text, start, count, length);
    metrics.fAscent = extent.ascent;
    metrics.fDescent = extent.descent;
    metrics.fTop = std::min(metrics.fAscent, metrics.fTop);
    metrics.fBottom = std::max(metrics.fDescent, metrics.fBottom);
    writeMetrics(metrics, out);
}

EMSCRIPTEN_KEEPALIVE float at_paint_advances(const Paint* p, const uint16_t* text, int length,
        int start, int count, int bidi, float* advances) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    return MinikinUtils::measureText(p, static_cast<Bidi>(bidi), p->getAndroidTypeface(),
                                    text, start, count, length, advances, nullptr, nullptr);
}

EMSCRIPTEN_KEEPALIVE int at_paint_break_text(const Paint* p, const uint16_t* text, int length,
        float maxWidth, int bidi, bool forward, float* out) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    std::vector<float> advances(length);
    MinikinUtils::measureText(p, static_cast<Bidi>(bidi), p->getAndroidTypeface(), text, 0,
                              length, length, advances.data(), nullptr, nullptr);
    float width = 0;
    int count = 0;
    for (int i = 0; i < length; ++i) {
        const float next = advances[forward ? i : length - i - 1];
        if (width + next > maxWidth) break;
        if (forward || next != 0) count = i + 1;
        width += next;
    }
    if (out) *out = width;
    return count;
}

EMSCRIPTEN_KEEPALIVE float at_paint_ascent(const Paint* p) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    SkFontMetrics metrics;
    metricsFor(*p, &metrics, false);
    return metrics.fAscent;
}

EMSCRIPTEN_KEEPALIVE float at_paint_descent(const Paint* p) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    SkFontMetrics metrics;
    metricsFor(*p, &metrics, false);
    return metrics.fDescent;
}

EMSCRIPTEN_KEEPALIVE float at_paint_underline_position(const Paint* p) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    SkFontMetrics metrics;
    metricsFor(*p, &metrics, false);
    float value;
    return metrics.hasUnderlinePosition(&value) ? value : Paint::kStdUnderline_Top * p->getSkFont().getSize();
}

EMSCRIPTEN_KEEPALIVE float at_paint_underline_thickness(const Paint* p) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    SkFontMetrics metrics;
    metricsFor(*p, &metrics, false);
    float value;
    return metrics.hasUnderlineThickness(&value) ? value : Paint::kStdUnderline_Thickness * p->getSkFont().getSize();
}

EMSCRIPTEN_KEEPALIVE float at_paint_strike_position(const Paint* p) {
    return Paint::kStdStrikeThru_Top * p->getSkFont().getSize();
}

EMSCRIPTEN_KEEPALIVE float at_paint_strike_thickness(const Paint* p) {
    return Paint::kStdStrikeThru_Thickness * p->getSkFont().getSize();
}

EMSCRIPTEN_KEEPALIVE float at_paint_run_advance(const Paint* p, const uint16_t* text, int length,
        int start, int count, bool rtl, int offset, float* out, float* bounds, uint32_t* clusters) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    minikin::MinikinRect rect;
    std::vector<float> advances(count);
    MinikinUtils::measureText(p, direction(rtl), p->getAndroidTypeface(), text, start, count,
                              length, advances.data(), bounds ? &rect : nullptr, clusters);
    if (bounds) {
        bounds[0] = rect.mLeft;
        bounds[1] = rect.mTop;
        bounds[2] = rect.mRight;
        bounds[3] = rect.mBottom;
    }
    const auto advance = minikin::getRunAdvance(advances.data(), text, start, count, offset);
    if (out) {
        minikin::distributeAdvances(advances.data(), text, start, count);
        std::copy(advances.begin(), advances.end(), out);
    }
    return advance;
}

EMSCRIPTEN_KEEPALIVE int at_paint_offset_for_advance(const Paint* p, const uint16_t* text, int length,
        int start, int count, bool rtl, float advance) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    std::vector<float> measured(count);
    MinikinUtils::measureText(p, direction(rtl), p->getAndroidTypeface(), text, start, count,
                              length, measured.data(), nullptr, nullptr);
    return minikin::getOffsetForAdvance(measured.data(), text, start, count, advance);
}

EMSCRIPTEN_KEEPALIVE void at_paint_bounds(const Paint* p, const uint16_t* text, int length, int bidi, int* out) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    minikin::MinikinRect bounds;
    MinikinUtils::getBounds(p, static_cast<Bidi>(bidi), p->getAndroidTypeface(), text, length, &bounds);
    const auto r = SkRect::MakeLTRB(bounds.mLeft, bounds.mTop, bounds.mRight, bounds.mBottom).roundOut();
    out[0] = r.fLeft;
    out[1] = r.fTop;
    out[2] = r.fRight;
    out[3] = r.fBottom;
}

EMSCRIPTEN_KEEPALIVE int at_paint_cursor(const uint16_t* text, int start, int count, int offset, int option) {
    return minikin::GraphemeBreak::getTextRunCursor(nullptr, text, start, count, offset,
            static_cast<minikin::GraphemeBreak::MoveOpt>(option));
}

EMSCRIPTEN_KEEPALIVE bool at_paint_has_glyph(const Paint* p, const uint16_t* text, int length, int bidi) {
    if (!length) return false;
    [[maybe_unused]] const AndroidHintingScope hinting;
    const auto* face = p->getAndroidTypeface();
    int chars = 0;
    UChar32 previous = -1;
    for (int i = 0; i < length;) {
        UChar32 codePoint;
        U16_NEXT(text, i, length, codePoint);
        if (U_IS_SURROGATE(codePoint)) return false;
        const bool variation = (codePoint >= 0xFE00 && codePoint <= 0xFE0F) ||
                (codePoint >= 0xE0100 && codePoint <= 0xE01EF);
        if (variation && previous >= 0) {
            if (!MinikinUtils::hasVariationSelector(face, previous, codePoint)) return false;
            if (chars == 1 && i == length) return true;
        }
        ++chars;
        previous = codePoint;
    }
    const auto layout = MinikinUtils::doLayout(p, static_cast<Bidi>(bidi), face, text, length,
                                                0, length, 0, length, nullptr);
    size_t glyphs = 0;
    for (size_t i = 0; i < layout.nGlyphs(); ++i) {
        if (!layout.getGlyphId(i)) return false;
        if (layout.getGlyphId(i) != 3 || layout.getCharAdvance(i) != 0) ++glyphs;
    }
    if (!glyphs || (glyphs != 1 && chars > 1)) return false;
    if (chars == 2 && length == 4 && text[0] == 0xd83c && text[2] == 0xd83c &&
        text[1] >= 0xdde6 && text[1] <= 0xddff && text[3] >= 0xdde6 && text[3] <= 0xddff) {
        const uint16_t zz[] = {0xd83c, 0xddff, 0xd83c, 0xddff};
        const auto unknown = MinikinUtils::doLayout(p, static_cast<Bidi>(bidi), face,
                                                     zz, 4, 0, 4, 0, 4, nullptr);
        if (unknown.nGlyphs() == 1 && unknown.getGlyphId(0) == layout.getGlyphId(0)) return false;
    }
    return true;
}

EMSCRIPTEN_KEEPALIVE void at_paint_text_path(const Paint* p, const uint16_t* text, int length,
        int bidi, float x, float y, SkPath* out) {
    [[maybe_unused]] const AndroidHintingScope hinting;
    auto paint = *p;
    const auto layout = MinikinUtils::doLayout(p, static_cast<Bidi>(bidi), p->getAndroidTypeface(),
                                                text, length, 0, length, 0, length, nullptr);
    x += MinikinUtils::xOffsetForTextAlign(&paint, layout);
    SkPathBuilder path;
    for (uint32_t run = 0; run < layout.getFontRunCount(); ++run) {
        auto font = p->getSkFont();
        const auto& face = layout.getFontRunFont(run);
        android::MinikinFontSkia::populateSkFont(&font, face.typeface().get(), face.fakery);
        for (uint32_t i = layout.getFontRunStart(run); i < layout.getFontRunEnd(run); ++i) {
            if (const auto glyph = font.getPath(layout.getGlyphId(i))) {
                path.addPath(*glyph, x + layout.getX(i), y + layout.getY(i));
            }
        }
    }
    *out = path.detach();
}

EMSCRIPTEN_KEEPALIVE bool at_paint_fill_path(const Paint* p, const SkPath* source, SkPath* target) {
    bool fill;
    *target = skpathutils::FillPathWithPaint(*source, p->toSkPaint(), &fill);
    return fill;
}

EMSCRIPTEN_KEEPALIVE void at_paint_set_shadow(Paint* p, float radius, float dx, float dy, uint32_t color) {
    if (radius <= 0) {
        p->setLooper(nullptr);
        return;
    }
    const float sigma = radius * 0.57735f + 0.5f;
    p->setLooper(android::BlurDrawLooper::Make(SkColor4f::FromColor(color), nullptr, sigma, {dx, dy}));
}

EMSCRIPTEN_KEEPALIVE bool at_paint_has_shadow(const Paint* p) { return p->getLooper() != nullptr; }

EMSCRIPTEN_KEEPALIVE void at_paint_blend(Paint* p, int mode) { p->setBlendMode(static_cast<SkBlendMode>(mode)); }
EMSCRIPTEN_KEEPALIVE void at_paint_blender(Paint* p, SkBlender* value) { p->setBlender(sk_ref_sp(value)); }
EMSCRIPTEN_KEEPALIVE void at_paint_shader(Paint* p, SkShader* value) { p->setShader(sk_ref_sp(value)); }
EMSCRIPTEN_KEEPALIVE void at_paint_color_filter(Paint* p, SkColorFilter* value) { p->setColorFilter(sk_ref_sp(value)); }
EMSCRIPTEN_KEEPALIVE void at_paint_mask_filter(Paint* p, SkMaskFilter* value) { p->setMaskFilter(sk_ref_sp(value)); }
EMSCRIPTEN_KEEPALIVE void at_paint_path_effect(Paint* p, SkPathEffect* value) { p->setPathEffect(sk_ref_sp(value)); }

}  // extern "C"
