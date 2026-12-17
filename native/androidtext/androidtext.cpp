// Based on frameworks/base/libs/hwui/jni/Typeface.cpp (android-17.0.0_r2).
// Based on frameworks/base/libs/hwui/jni/text/TextShaper.cpp (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// Copyright (C) 2020 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include "androidtext.h"

#include <SkData.h>
#include <SkCanvas.h>
#include <SkFont.h>
#include <SkFontArguments.h>
#include <SkFontMgr.h>
#include <SkFontMetrics.h>
#include <SkFontTypes.h>
#include <SkPaint.h>
#include <SkPathMeasure.h>
#include <SkRSXform.h>
#include <SkTextBlob.h>
#include <SkTypeface.h>
#include <emscripten/emscripten.h>
#include <include/ports/SkFontMgr_empty.h>
#ifdef ANDROIDTEXT_ANDROID_HINTING
#include <ft2build.h>
#include FT_FREETYPE_H
#endif

#include <algorithm>
#include <cmath>
#include <cstdlib>
#include <memory>
#include <numeric>
#include <span>
#include <unordered_map>
#include <unordered_set>
#include <vector>

#include "BidiUtils.h"
#include "Hinting.h"
#include "SkNoDestructor.h"
#include "SkScalerContext.h"
#include "hwui/BlurDrawLooper.h"
#include "hwui/MinikinSkia.h"
#include "hwui/MinikinUtils.h"
#include "hwui/Paint.h"
#include "minikin/AndroidLineBreakerHelper.h"
#include "minikin/FontFileParser.h"
#include "minikin/GraphemeBreak.h"
#include "minikin/Hyphenator.h"
#include "minikin/LineBreaker.h"
#include "minikin/LocaleList.h"
#include "minikin/Measurement.h"
#include "minikin/MinikinFontFactory.h"
#include "minikin/SystemFonts.h"

#ifdef ANDROIDTEXT_ANDROID_HINTING
thread_local bool androidtext::useAndroidHinting = false;
#endif

// The browser file reader is installed by SystemFiles. Only a selected Minikin font
// reaches these calls. Keeping the copy synchronous preserves Android's text APIs.
EM_JS(int, readSystemFont, (const char* path), {
    Module.androidFontBytes = globalThis.__canvasReadSystemFont?.(UTF8ToString(path)) ?? null;
    return Module.androidFontBytes?.length ?? 0;
});

EM_JS(void, copySystemFont, (uint8_t* out), {
    const bytes = Module.androidFontBytes;
    for (let i = 0; i < bytes.length; ++i) HEAPU8[out + i] = bytes.charCodeAt(i);
    Module.androidFontBytes = null;
});

namespace {
using namespace minikin;
using ::android::MinikinFontSkia;
using androidtext::AndroidHintingScope;

// Blobs retain their typefaces when Compose records a picture and replays it
// outside the Android draw call. Track IDs for as long as each typeface lives.
std::unordered_set<SkTypefaceID>& androidGlyphTypefaces() {
    static SkNoDestructor<std::unordered_set<SkTypefaceID>> typefaces;
    return *typefaces;
}

// Java owns these handles. Families, layouts and Minikin caches retain the
// underlying Font independently through shared_ptr.
std::unordered_map<uint32_t, std::shared_ptr<Font>> fonts;
std::unordered_map<uint32_t, std::shared_ptr<FontFamily>> families;
uint32_t nextFontHandle = 1;
uint32_t nextFontSource = 1;
uint32_t nextFamilyHandle = 1;
std::vector<std::shared_ptr<FontCollection>> collections(1);

struct HyphenationPatterns {
    std::vector<uint8_t> bytes;
    std::unique_ptr<Hyphenator> hyphenator;
};

std::unordered_map<std::string, HyphenationPatterns> hyphenators;

FontStyle fontStyle(uint32_t weight, bool italic) {
    return FontStyle(static_cast<uint16_t>(weight),
                     italic ? FontStyle::Slant::ITALIC : FontStyle::Slant::UPRIGHT);
}

VariationSettings variationSettings(const uint32_t* tags, const float* values, uint32_t count) {
    std::vector<FontVariation> axes;
    axes.reserve(count);
    for (uint32_t i = 0; i < count; ++i) axes.emplace_back(tags[i], values[i]);
    return VariationSettings(axes);
}

std::shared_ptr<Font> makeFont(sk_sp<SkData> data, uint32_t index, uint32_t weight, bool italic,
                      const char* locales, const char* path, const VariationSettings& axes) {
    static const auto fontManager = SkFontMgr_New_Custom_Empty();
    auto face = fontManager->makeFromData(data, index);
    if (!face) return nullptr;
    if (axes.size()) {
        std::vector<SkFontArguments::VariationPosition::Coordinate> coordinates;
        for (const auto& axis : axes) coordinates.push_back({axis.axisTag, axis.value});
        face = face->makeClone(SkFontArguments().setCollectionIndex(index).setVariationDesignPosition(
                {coordinates.data(), static_cast<int>(coordinates.size())}));
        if (!face) return nullptr;
    }
    auto typeface = std::make_shared<MinikinFontSkia>(std::move(face), nextFontSource++, data->data(), data->size(),
                                                     path ? path : "", index, axes, data);
    Font::Builder builder(typeface);
    if (weight) builder.setStyle(fontStyle(weight, italic));
    builder.setLocaleListId(registerLocaleList(locales ? locales : ""));
    return builder.build();
}

uint32_t retainFont(std::shared_ptr<Font> font) {
    if (!font) return 0;
    uint32_t id = nextFontHandle++;
    fonts.emplace(id, std::move(font));
    return id;
}

const Font* fontAt(uint32_t id) {
    auto it = fonts.find(id);
    return it == fonts.end() ? nullptr : it->second.get();
}

std::shared_ptr<FontFamily> familyAt(uint32_t id) {
    auto it = families.find(id);
    return it == families.end() ? nullptr : it->second;
}

const MinikinFontSkia* skiaFontAt(uint32_t id) {
    const auto* font = fontAt(id);
    return font ? static_cast<const MinikinFontSkia*>(font->baseTypeface().get()) : nullptr;
}

// The reader and writer follow frameworks/base/libs/hwui/jni/Typeface.cpp.
class BrowserFontFactory final : public MinikinFontFactory {
public:
    BrowserFontFactory() { MinikinFontFactory::setInstance(this); }

    void skip(BufferReader* reader) const override {
        const auto path = reader->readString();
        reader->skip<int>();
        reader->skipArray<FontVariation>();
        if (reader->read<int8_t>()) {
            reader->skip<uint32_t>();
            reader->skipString();
        }
        if (path.empty()) reader->skipArray<uint8_t>();
    }

    std::shared_ptr<MinikinFont> create(BufferReader reader) const override {
        const auto path = reader.readString();
        const auto index = reader.read<int>();
        const auto [axes, count] = reader.readArray<FontVariation>();
        const bool verity = reader.read<int8_t>();
        if (verity) {
            reader.skip<uint32_t>();
            reader.skipString();
        }
        sk_sp<SkData> data;
        std::string resource;
        if (path.empty()) {
            const auto [bytes, size] = reader.readArray<uint8_t>();
            data = SkData::MakeWithCopy(bytes, size);
        } else {
            resource = "/system/fonts/" + std::string(path.substr(path.find_last_of('/') + 1));
            auto& cached = mFiles[resource];
            if (!cached) {
                const int size = readSystemFont(resource.c_str());
                if (size <= 0) return nullptr;
                cached = SkData::MakeUninitialized(size);
                copySystemFont(static_cast<uint8_t*>(cached->writable_data()));
            }
            data = cached;
        }
        auto font = makeFont(std::move(data), index, 0, false, nullptr, resource.c_str(),
                             VariationSettings(std::vector<FontVariation>(axes, axes + count)));
        return font ? font->baseTypeface() : nullptr;
    }

    void write(BufferWriter* writer, const MinikinFont* font) const override {
        auto* skia = static_cast<const MinikinFontSkia*>(font);
        const auto& path = font->GetFontPath();
        const bool system = path.starts_with("/system/fonts/");
        writer->writeString(system ? std::string_view(path) : std::string_view());
        writer->write<int>(skia->GetFontIndex());
        const auto& axes = skia->GetAxes();
        writer->writeArray<FontVariation>(axes.data(), axes.size());
        writer->write<int8_t>(0);
        // The browser has no fs-verity or stable file path for user-supplied buffers.
        if (!system) {
            writer->writeArray<uint8_t>(static_cast<const uint8_t*>(skia->GetFontData()), skia->GetFontSize());
        }
    }

private:
    mutable std::unordered_map<std::string, sk_sp<SkData>> mFiles;
};

void initializeFontFactory() {
    static BrowserFontFactory factory;
}

uint32_t writeTypefaces(void* buffer, uint32_t position,
        const ::android::Typeface* const* faces, uint32_t count) {
    BufferWriter writer(buffer, position);
    std::vector<std::shared_ptr<FontCollection>> collections;
    std::unordered_map<std::shared_ptr<FontCollection>, uint32_t> indexes;
    for (const auto* face : std::span(faces, count)) {
        if (indexes.emplace(face->getFontCollection(), collections.size()).second) {
            collections.push_back(face->getFontCollection());
        }
    }
    FontCollection::writeVector(&writer, collections);
    writer.write<uint32_t>(count);
    for (const auto* face : std::span(faces, count)) {
        writer.write<uint32_t>(indexes.at(face->getFontCollection()));
        face->getFontStyle().writeTo(&writer);
        writer.write<::android::Typeface::Style>(face->getAPIStyle());
        writer.write<int>(face->getBaseWeight());
    }
    return writer.size();
}

struct PositionedRun {
    std::shared_ptr<FontCollection> collection;
    Layout layout;
    MinikinExtent extent{};
    std::vector<std::shared_ptr<Font>> fonts;
    std::vector<uint32_t> fontIndices;
};

MinikinPaint makePaint(uint32_t collection, const AndroidTextPaint& args) {
    ::android::Typeface face(collections[collection], fontStyle(args.weight, args.italic),
                            ::android::Typeface::kNormal, args.weight, false);
    ::android::Paint paint;
    paint.setJavaFlags(args.flags);
    auto& font = paint.getSkFont();
    font.setSize(args.size);
    font.setScaleX(args.scale_x);
    font.setSkewX(args.skew_x);
    font.setHinting(args.hinting ? SkFontHinting::kNormal : SkFontHinting::kNone);
    paint.setLetterSpacing(args.letter_spacing);
    paint.setWordSpacing(args.word_spacing);
    paint.setMinikinLocaleListId(registerLocaleList(args.locales ? args.locales : ""));
    paint.setFontFeatureSettings(args.features ? args.features : "");
    paint.resetFamilyVariant();
    return ::android::MinikinUtils::prepareMinikinPaint(&paint, &face);
}

bool validPaint(uint32_t collection, const AndroidTextPaint* args) {
    return collection > 0 && collection < collections.size() && args &&
           std::isfinite(args->size) && args->size >= 0 &&
           std::isfinite(args->scale_x) && std::isfinite(args->skew_x) &&
           std::isfinite(args->letter_spacing) && std::isfinite(args->word_spacing) &&
           args->weight >= 1 && args->weight <= 1000 && args->hinting <= 1;
}

bool validRange(const uint16_t* text, uint32_t length, uint32_t start, uint32_t end) {
    return text && length <= INT32_MAX && start <= end && end <= length;
}

class ConstantLineWidth : public LineWidth {
public:
    explicit ConstantLineWidth(float width) : width_(width) {}
    float getAt(size_t) const override { return width_; }
    float getMin() const override { return width_; }
private:
    float width_;
};
}  // namespace

#ifdef ANDROIDTEXT_ANDROID_HINTING
// The glyph cache looks up metrics and pixels separately. Picture playback
// can reach both calls without an Android Canvas draw on the stack.
#define SKIA_MAKE_GLYPH "_ZN15SkScalerContext9makeGlyphE15SkPackedGlyphIDP12SkArenaAlloc"
SkGlyph skiaMakeGlyph(SkScalerContext*, SkPackedGlyphID, SkArenaAlloc*) asm("__real_" SKIA_MAKE_GLYPH);
SkGlyph androidMakeGlyph(SkScalerContext*, SkPackedGlyphID, SkArenaAlloc*) asm("__wrap_" SKIA_MAKE_GLYPH);
#undef SKIA_MAKE_GLYPH

SkGlyph androidMakeGlyph(SkScalerContext* scaler, SkPackedGlyphID glyph, SkArenaAlloc* storage) {
    const AndroidHintingScope hinting(androidGlyphTypefaces().contains(scaler->getTypeface()->uniqueID()));
    return skiaMakeGlyph(scaler, glyph, storage);
}

#define SKIA_GLYPH_IMAGE "_ZN15SkScalerContext8getImageERK7SkGlyph"
void skiaGlyphImage(SkScalerContext*, const SkGlyph&) asm("__real_" SKIA_GLYPH_IMAGE);
void androidGlyphImage(SkScalerContext*, const SkGlyph&) asm("__wrap_" SKIA_GLYPH_IMAGE);
#undef SKIA_GLYPH_IMAGE

void androidGlyphImage(SkScalerContext* scaler, const SkGlyph& glyph) {
    const AndroidHintingScope hinting(androidGlyphTypefaces().contains(scaler->getTypeface()->uniqueID()));
    skiaGlyphImage(scaler, glyph);
}
#endif

extern "C" {

// Wrap SkScalerContext::CreateDescriptorAndEffectsUsingPaint, the entry point
// used by SkStrikeSpec on the CPU and GPU in the pinned Skia archive.
#define SKIA_STRIKE_DESCRIPTOR \
    "_ZN15SkScalerContext36CreateDescriptorAndEffectsUsingPaintERK6SkFontRK7SkPaintRK14SkSurfaceProps20SkScalerContextFlagsRK8SkMatrixP16SkAutoDescriptorP22SkScalerContextEffects"
SkDescriptor* skiaGlyphDescriptor(const SkFont&, const SkPaint&, const SkSurfaceProps&,
        SkScalerContextFlags, const SkMatrix&, SkAutoDescriptor*, SkScalerContextEffects*)
        asm("__real_" SKIA_STRIKE_DESCRIPTOR);
SkDescriptor* androidGlyphDescriptor(const SkFont& font, const SkPaint& paint,
        const SkSurfaceProps& props, SkScalerContextFlags flags, const SkMatrix& matrix,
        SkAutoDescriptor* descriptor, SkScalerContextEffects* effects)
        asm("__wrap_" SKIA_STRIKE_DESCRIPTOR);
#undef SKIA_STRIKE_DESCRIPTOR

SkDescriptor* androidGlyphDescriptor(const SkFont& font, const SkPaint& paint,
        const SkSurfaceProps& props, SkScalerContextFlags flags, const SkMatrix& matrix,
        SkAutoDescriptor* descriptor, SkScalerContextEffects* effects) {
    if (!androidGlyphTypefaces().contains(font.getTypeface()->uniqueID())) {
        return skiaGlyphDescriptor(font, paint, props, flags, matrix, descriptor, effects);
    }
    // Both Skia builds preblend A8 masks. Use Android host Skia's contrast and
    // gamma in the descriptor so the strike and atlas retain the correct mask.
    const SkSurfaceProps androidProps(props.flags(), props.pixelGeometry(), 0.0f, 1.4f);
    return skiaGlyphDescriptor(font, paint, androidProps, flags, matrix, descriptor, effects);
}

// The Wasm C++ ABI returns this from the base-object destructor.
SkTypeface* __real__ZN10SkTypefaceD2Ev(SkTypeface* face);

SkTypeface* __wrap__ZN10SkTypefaceD2Ev(SkTypeface* face) {
    androidGlyphTypefaces().erase(face->uniqueID());
    return __real__ZN10SkTypefaceD2Ev(face);
}

#ifdef ANDROIDTEXT_ANDROID_HINTING
FT_Error __real_FT_Load_Glyph(FT_Face face, FT_UInt glyph, FT_Int32 flags);

FT_Error __wrap_FT_Load_Glyph(FT_Face face, FT_UInt glyph, FT_Int32 flags) {
    // SkFontHost_FreeType.cpp applies this flag in Android framework builds.
    if (androidtext::useAndroidHinting && !(flags & FT_LOAD_FORCE_AUTOHINT)) flags |= FT_LOAD_NO_AUTOHINT;
    return __real_FT_Load_Glyph(face, glyph, flags);
}
#endif

EMSCRIPTEN_KEEPALIVE void* at_alloc(uint32_t size) {
    return std::malloc(size);
}

EMSCRIPTEN_KEEPALIVE void at_free(void* memory) {
    std::free(memory);
}

EMSCRIPTEN_KEEPALIVE uint32_t at_font(const void* bytes, uint32_t size, uint32_t ttcIndex,
                                    uint32_t weight, uint32_t italic, const char* locales) {
    if (!bytes || !size || weight > 1000 || ttcIndex > INT32_MAX) return 0;
    return retainFont(makeFont(SkData::MakeWithCopy(bytes, size), ttcIndex, weight, italic, locales, nullptr, {}));
}

EMSCRIPTEN_KEEPALIVE uint32_t at_font_build(const void* bytes, uint32_t size, uint32_t index,
        uint32_t weight, bool italic, const char* locales, const char* path,
        const uint32_t* tags, const float* values, uint32_t count) {
    if (!bytes || !size || weight > 1000 || index > INT32_MAX || (!tags && count) || (!values && count)) return 0;
    return retainFont(makeFont(SkData::MakeWithCopy(bytes, size), index, weight, italic, locales, path,
                               variationSettings(tags, values, count)));
}

EMSCRIPTEN_KEEPALIVE void at_font_release(uint32_t id) { fonts.erase(id); }

EMSCRIPTEN_KEEPALIVE uint32_t at_font_clone_handle(uint32_t id) {
    auto it = fonts.find(id);
    return it == fonts.end() ? 0 : retainFont(it->second);
}

EMSCRIPTEN_KEEPALIVE const Font* at_font_identity(uint32_t id) { return fontAt(id); }

EMSCRIPTEN_KEEPALIVE const void* at_font_data(uint32_t id) {
    const auto* font = skiaFontAt(id);
    return font ? font->GetFontData() : nullptr;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_font_size(uint32_t id) {
    const auto* font = skiaFontAt(id);
    return font ? font->GetFontSize() : 0;
}

EMSCRIPTEN_KEEPALIVE const char* at_font_path(uint32_t id) {
    const auto* font = skiaFontAt(id);
    return font && !font->GetFontPath().empty() ? font->GetFontPath().c_str() : nullptr;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_font_source(uint32_t id) {
    const auto* font = skiaFontAt(id);
    return font ? font->GetSourceId() : 0;
}

EMSCRIPTEN_KEEPALIVE const char* at_font_locales(uint32_t id) {
    const auto* font = fontAt(id);
    static thread_local std::string locales;
    locales = font ? getLocaleString(font->getLocaleListId()) : "";
    return locales.c_str();
}

EMSCRIPTEN_KEEPALIVE int at_font_index(uint32_t id) {
    const auto* font = skiaFontAt(id);
    return font ? font->GetFontIndex() : 0;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_font_packed_style(uint32_t id) {
    const auto* font = fontAt(id);
    if (!font) return 0;
    const auto style = font->style();
    return style.weight() | (static_cast<uint32_t>(style.slant()) << 16);
}

EMSCRIPTEN_KEEPALIVE int at_font_axis_count(uint32_t id) {
    const auto* font = skiaFontAt(id);
    return font ? font->GetAxes().size() : 0;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_font_axis_tag(uint32_t id, uint32_t index) {
    const auto* font = skiaFontAt(id);
    return font && index < font->GetAxes().size() ? font->GetAxes()[index].axisTag : 0;
}

EMSCRIPTEN_KEEPALIVE float at_font_axis_value(uint32_t id, uint32_t index) {
    const auto* font = skiaFontAt(id);
    return font && index < font->GetAxes().size() ? font->GetAxes()[index].value : 0;
}

EMSCRIPTEN_KEEPALIVE float at_font_glyph_bounds(uint32_t id, uint16_t glyph,
        const ::android::Paint* paint, float* out) {
    const auto* face = skiaFontAt(id);
    if (!face || !paint) return 0;
    [[maybe_unused]] const AndroidHintingScope hinting;
    auto font = paint->getSkFont();
    font.setTypeface(face->RefSkTypeface());
    SkRect bounds;
    float width;
    font.getWidthsBounds({&glyph, 1}, {&width, 1}, {&bounds, 1}, nullptr);
    if (out) {
        out[0] = bounds.fLeft;
        out[1] = bounds.fTop;
        out[2] = bounds.fRight;
        out[3] = bounds.fBottom;
    }
    return width;
}

EMSCRIPTEN_KEEPALIVE float at_font_metrics(uint32_t id, const ::android::Paint* paint, float* out) {
    const auto* face = skiaFontAt(id);
    if (!face || !paint) return 0;
    [[maybe_unused]] const AndroidHintingScope hinting;
    auto font = paint->getSkFont();
    font.setTypeface(face->RefSkTypeface());
    SkFontMetrics metrics;
    const float spacing = font.getMetrics(&metrics);
    if (out) {
        out[0] = metrics.fTop;
        out[1] = metrics.fAscent;
        out[2] = metrics.fDescent;
        out[3] = metrics.fBottom;
        out[4] = metrics.fLeading;
    }
    return spacing;
}

EMSCRIPTEN_KEEPALIVE int at_font_file_revision(const void* bytes, uint32_t size, int index, uint32_t* out) {
    const auto revision = FontFileParser(bytes, size, index).getFontRevision();
    if (!revision) return 0;
    *out = *revision;
    return 1;
}

EMSCRIPTEN_KEEPALIVE const char* at_font_file_postscript(const void* bytes, uint32_t size, int index) {
    static thread_local std::string postscript;
    const auto name = FontFileParser(bytes, size, index).getPostScriptName();
    if (!name) return nullptr;
    postscript = *name;
    return postscript.c_str();
}

EMSCRIPTEN_KEEPALIVE int at_font_file_type1(const void* bytes, uint32_t size, int index) {
    const auto type = FontFileParser(bytes, size, index).isPostScriptType1Font();
    return type.has_value() ? static_cast<int>(*type) : -1;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_family_extended(const uint32_t* ids, uint32_t count, const char* locales,
                                      uint32_t variant, uint32_t custom, uint32_t fallback, uint32_t variable) {
    if (!ids || !count || variant > 2 || variable > 3) return 0;
    std::vector<std::shared_ptr<Font>> members;
    members.reserve(count);
    for (uint32_t id : std::span(ids, count)) {
        auto it = fonts.find(id);
        if (it == fonts.end()) return 0;
        members.push_back(it->second);
    }
    auto family = FontFamily::create(registerLocaleList(locales ? locales : ""),
                                     static_cast<FamilyVariant>(variant), std::move(members),
                                     custom, fallback, static_cast<VariationFamilyType>(variable));
    if (!family) return 0;
    uint32_t handle = nextFamilyHandle++;
    families.emplace(handle, std::move(family));
    return handle;
}

EMSCRIPTEN_KEEPALIVE uint32_t at_family(const uint32_t* ids, uint32_t count, const char* locales,
                                      uint32_t variant, uint32_t custom, uint32_t fallback) {
    return at_family_extended(ids, count, locales, variant, custom, fallback, 0);
}

EMSCRIPTEN_KEEPALIVE void at_family_release(uint32_t id) { families.erase(id); }

EMSCRIPTEN_KEEPALIVE uint32_t at_family_count(uint32_t family) {
    auto value = familyAt(family);
    return value ? value->getNumFonts() : 0;
}

EMSCRIPTEN_KEEPALIVE int at_family_variant(uint32_t family) {
    auto value = familyAt(family);
    return value ? static_cast<int>(value->variant()) : 0;
}

EMSCRIPTEN_KEEPALIVE const char* at_family_locales(uint32_t family) {
    static thread_local std::string locales;
    auto value = familyAt(family);
    locales = value ? getLocaleString(value->localeListId()) : "";
    return locales.c_str();
}

EMSCRIPTEN_KEEPALIVE uint32_t at_family_font(uint32_t family, uint32_t index) {
    auto value = familyAt(family);
    if (!value || index >= value->getNumFonts()) return 0;
    return retainFont(value->getFontRef(index));
}

EMSCRIPTEN_KEEPALIVE uint32_t at_collection(const uint32_t* ids, uint32_t count) {
    if (!ids || !count || count > MAX_FAMILY_COUNT) return 0;
    std::vector<std::shared_ptr<FontFamily>> ordered;
    ordered.reserve(count);
    for (uint32_t id : std::span(ids, count)) {
        auto family = familyAt(id);
        if (!family) return 0;
        ordered.push_back(std::move(family));
    }
    collections.push_back(FontCollection::create(ordered));
    return collections.size() - 1;
}

EMSCRIPTEN_KEEPALIVE ::android::Typeface* at_typeface_families(const uint32_t* ids, uint32_t count,
        const ::android::Typeface* fallback, int weight, int italic) {
    if ((!count && !fallback) || count > MAX_FAMILY_COUNT || (!ids && count)) return nullptr;
    std::vector<std::shared_ptr<FontFamily>> requested;
    requested.reserve(count);
    for (uint32_t id : std::span(ids, count)) {
        auto family = familyAt(id);
        if (!family) return nullptr;
        requested.push_back(std::move(family));
    }
    return ::android::Typeface::createFromFamilies(std::move(requested), weight, italic, fallback);
}

EMSCRIPTEN_KEEPALIVE ::android::Typeface* at_typeface_relative(::android::Typeface* face, int style) {
    return ::android::Typeface::createRelative(face, static_cast<::android::Typeface::Style>(style));
}

EMSCRIPTEN_KEEPALIVE ::android::Typeface* at_typeface_absolute(::android::Typeface* face, int weight, bool italic) {
    return ::android::Typeface::createAbsolute(face, weight, italic);
}

EMSCRIPTEN_KEEPALIVE ::android::Typeface* at_typeface_alias(::android::Typeface* face, int weight) {
    return ::android::Typeface::createWithDifferentBaseWeight(face, weight);
}

EMSCRIPTEN_KEEPALIVE ::android::Typeface* at_typeface_variation(::android::Typeface* face, const uint32_t* tags,
        const float* values, uint32_t count) {
    return ::android::Typeface::createFromTypefaceWithVariation(face, variationSettings(tags, values, count));
}

EMSCRIPTEN_KEEPALIVE void at_typeface_default(const ::android::Typeface* face) {
    static std::unique_ptr<::android::Typeface> defaultFace;
    auto copy = std::make_unique<::android::Typeface>(face->getFontCollection(), face->getFontStyle(),
            face->getAPIStyle(), face->getBaseWeight(), face->isVariationInstance());
    ::android::Typeface::setDefault(copy.get());
    SystemFonts::registerDefault(copy->getFontCollection());
    defaultFace = std::move(copy);
}
EMSCRIPTEN_KEEPALIVE void at_typeface_register(const char* name, const ::android::Typeface* face) {
    SystemFonts::registerFallback(name, face->getFontCollection());
}
EMSCRIPTEN_KEEPALIVE void at_typeface_add_fonts(const ::android::Typeface* face) {
    SystemFonts::addFontMap(std::shared_ptr(face->getFontCollection()));
}
EMSCRIPTEN_KEEPALIVE int at_font_available(uint32_t* out, uint32_t capacity) {
    size_t count = 0;
    SystemFonts::getFontSet([&](const auto& systemFonts) {
        count = systemFonts.size();
        if (out && capacity >= count) {
            for (size_t i = 0; i < count; ++i) out[i] = retainFont(systemFonts[i]);
        }
    });
    return count;
}
EMSCRIPTEN_KEEPALIVE void at_register_locale(const char* locales) { registerLocaleList(locales ? locales : ""); }
EMSCRIPTEN_KEEPALIVE uint32_t at_typeface_write(void* buffer, uint32_t capacity, uint32_t position,
        const ::android::Typeface* const* faces, uint32_t count) {
    initializeFontFactory();
    const auto size = writeTypefaces(nullptr, position, faces, count);
    if (!buffer) return size;
    if (position > capacity || size > capacity) return 0;
    return writeTypefaces(buffer, position, faces, count);
}

EMSCRIPTEN_KEEPALIVE ::android::Typeface** at_typeface_read(const void* buffer, uint32_t size,
        uint32_t position, int* outCount) {
    if (!buffer || position >= size) return nullptr;
    initializeFontFactory();
    // The mapped coverage tables and typeface metadata share this storage.
    auto data = std::shared_ptr<void>(std::malloc(size), std::free);
    if (!data) return nullptr;
    std::memcpy(data.get(), buffer, size);
    BufferReader reader(data, position);
    auto collections = FontCollection::readVector(&reader);
    const auto count = reader.read<uint32_t>();
    auto** faces = static_cast<::android::Typeface**>(std::malloc(std::max(1u, count) * sizeof(void*)));
    if (!faces) return nullptr;
    for (uint32_t i = 0; i < count; ++i) {
        const auto collection = reader.read<uint32_t>();
        const FontStyle style(&reader);
        const auto apiStyle = reader.read<::android::Typeface::Style>();
        const auto baseWeight = reader.read<int>();
        faces[i] = new ::android::Typeface(collections.at(collection), style, apiStyle, baseWeight, false);
    }
    *outCount = count;
    return faces;
}

EMSCRIPTEN_KEEPALIVE void at_typeface_free(::android::Typeface* face) { delete face; }
EMSCRIPTEN_KEEPALIVE int at_typeface_style(const ::android::Typeface* face) { return face->getAPIStyle(); }
EMSCRIPTEN_KEEPALIVE int at_typeface_weight(const ::android::Typeface* face) { return face->getFontStyle().weight(); }
EMSCRIPTEN_KEEPALIVE uint32_t at_typeface_axis_count(const ::android::Typeface* face) {
    return face->getFontCollection()->getSupportedAxesCount();
}
EMSCRIPTEN_KEEPALIVE uint32_t at_typeface_axis(const ::android::Typeface* face, uint32_t index) {
    return face->getFontCollection()->getSupportedAxisAt(index);
}

// Shape against the complete context, and keep the resolved fonts and fakery for
// PositionedGlyphs. Mirrors TextShaper.cpp's LayoutWrapper and result getters.
EMSCRIPTEN_KEEPALIVE PositionedRun* at_positioned_shape(const ::android::Paint* paint,
        const uint16_t* text, uint32_t length, uint32_t start, uint32_t end, bool rtl) {
    if (!paint || !validRange(text, length, start, end)) return nullptr;
    [[maybe_unused]] const AndroidHintingScope hinting;
    const auto* face = ::android::Typeface::resolveDefault(paint->getAndroidTypeface());
    auto minikinPaint = ::android::MinikinUtils::prepareMinikinPaint(paint, face);
    auto run = std::make_unique<PositionedRun>(PositionedRun{face->getFontCollection(),
            ::android::MinikinUtils::doLayout(paint, rtl ? Bidi::FORCE_RTL : Bidi::FORCE_LTR, face, text, length, start, end - start,
            0, length, nullptr), {}, {}, {}});
    std::vector<FakedFont> seen;
    auto& layout = run->layout;
    run->fontIndices.resize(layout.nGlyphs());
    for (uint32_t i = 0; i < layout.getFontRunCount(); ++i) {
        const auto& faked = layout.getFontRunFont(i);
        const auto match = std::find(seen.begin(), seen.end(), faked);
        const uint32_t index = match - seen.begin();
        if (match == seen.end()) {
            seen.push_back(faked);
            const auto font = faked.typeface();
            MinikinExtent extent{};
            font->GetFontExtent(&extent, minikinPaint, faked.fakery);
            run->extent.ascent = std::min(run->extent.ascent, extent.ascent);
            run->extent.descent = std::max(run->extent.descent, extent.descent);
            const auto& axes = faked.fakery.variationSettings();
            run->fonts.push_back(!face->isVariationInstance() && axes.size()
                    ? std::make_shared<Font>(faked.font, axes) : faked.font);
        }
        std::fill(run->fontIndices.begin() + layout.getFontRunStart(i),
                  run->fontIndices.begin() + layout.getFontRunEnd(i), index);
    }
    return run.release();
}

EMSCRIPTEN_KEEPALIVE void at_positioned_free(PositionedRun* run) { delete run; }
EMSCRIPTEN_KEEPALIVE int at_positioned_count(const PositionedRun* run) { return run->layout.nGlyphs(); }
EMSCRIPTEN_KEEPALIVE float at_positioned_advance(const PositionedRun* run) { return run->layout.getAdvance(); }
EMSCRIPTEN_KEEPALIVE float at_positioned_ascent(const PositionedRun* run) { return run->extent.ascent; }
EMSCRIPTEN_KEEPALIVE float at_positioned_descent(const PositionedRun* run) { return run->extent.descent; }
EMSCRIPTEN_KEEPALIVE int at_positioned_glyph(const PositionedRun* run, int i) { return run->layout.getGlyphId(i); }
EMSCRIPTEN_KEEPALIVE float at_positioned_x(const PositionedRun* run, int i) { return run->layout.getX(i); }
EMSCRIPTEN_KEEPALIVE float at_positioned_y(const PositionedRun* run, int i) { return run->layout.getY(i); }
EMSCRIPTEN_KEEPALIVE bool at_positioned_bold(const PositionedRun* run, int i) { return run->layout.getFakery(i).isFakeBold(); }
EMSCRIPTEN_KEEPALIVE bool at_positioned_italic(const PositionedRun* run, int i) { return run->layout.getFakery(i).isFakeItalic(); }
EMSCRIPTEN_KEEPALIVE float at_positioned_axis(const PositionedRun* run, int i, uint32_t tag) {
    const auto font = run->layout.typeface(i);
    for (const auto& axis : static_cast<const MinikinFontSkia*>(font.get())->GetAxes()) {
        if (axis.axisTag == tag) return axis.value;
    }
    return -1;
}
EMSCRIPTEN_KEEPALIVE uint32_t at_positioned_font_count(const PositionedRun* run) { return run->fonts.size(); }
EMSCRIPTEN_KEEPALIVE uint32_t at_positioned_font_ref(const PositionedRun* run, int i) { return retainFont(run->fonts[i]); }
EMSCRIPTEN_KEEPALIVE uint32_t at_positioned_font_index(const PositionedRun* run, int i) { return run->fontIndices[i]; }

// The map stores non-owning pointers. Keep the immutable pattern bytes with their Hyphenator.
EMSCRIPTEN_KEEPALIVE int at_hyphenator(const char* locale, const uint8_t* bytes, uint32_t size,
                                     uint32_t minPrefix, uint32_t minSuffix) {
    if (!locale || !*locale || !bytes || size < 24) return 0;
    if (hyphenators.contains(locale)) return 1;
    HyphenationPatterns patterns{std::vector(bytes, bytes + size), nullptr};
    patterns.hyphenator.reset(Hyphenator::loadBinary(patterns.bytes.data(), size, minPrefix,
                                                    minSuffix, locale));
    if (!patterns.hyphenator) return 0;
    auto stored = hyphenators.emplace(locale, std::move(patterns)).first;
    addHyphenator(locale, stored->second.hyphenator.get());
    return 1;
}

EMSCRIPTEN_KEEPALIVE void at_hyphenator_alias(const char* locale, const char* target) {
    if (locale && target && hyphenators.contains(target)) addHyphenatorAlias(locale, target);
}

EMSCRIPTEN_KEEPALIVE AndroidTextShape* at_shape(uint32_t collection, const AndroidTextPaint* args,
                                              const uint16_t* text, uint32_t length,
                                              uint32_t start, uint32_t end, uint32_t bidi) {
    if (!validPaint(collection, args) || !text || start > end || end > length ||
        length > INT32_MAX || bidi > 5) return nullptr;

#ifdef ANDROIDTEXT_ANDROID_HINTING
    const AndroidHintingScope androidHinting;
#endif
    const Layout layout(U16StringPiece(text, length), Range(start, end), static_cast<Bidi>(bidi),
                        makePaint(collection, *args), StartHyphenEdit::NO_EDIT,
                        EndHyphenEdit::NO_EDIT);
    auto glyphs = std::make_unique<AndroidTextGlyph[]>(layout.nGlyphs());
    for (size_t i = 0; i < layout.nGlyphs(); ++i) {
        const auto& face = layout.getFont(i)->baseTypeface();
        glyphs[i] = {layout.getGlyphId(i), static_cast<uint32_t>(face->GetSourceId()),
                     layout.getX(i), layout.getY(i)};
    }
    return new AndroidTextShape{static_cast<uint32_t>(layout.nGlyphs()), layout.getAdvance(),
                                glyphs.release()};
}

EMSCRIPTEN_KEEPALIVE void at_shape_free(AndroidTextShape* result) {
    if (!result) return;
    delete[] result->glyphs;
    delete result;
}

EMSCRIPTEN_KEEPALIVE AndroidTextBreaks* at_break(uint32_t collection, const AndroidTextPaint* args,
                                               const uint16_t* text, uint32_t length, float width,
                                               int32_t strategy, int32_t style,
                                               int32_t wordStyle, uint32_t bidi) {
    return at_break_hyphenated(collection, args, text, length, width, strategy, style, wordStyle,
                               bidi, 0, 0);
}

EMSCRIPTEN_KEEPALIVE AndroidTextBreaks* at_break_hyphenated(
        uint32_t collection, const AndroidTextPaint* args, const uint16_t* text, uint32_t length,
        float width, int32_t strategy, int32_t style, int32_t wordStyle, uint32_t bidi,
        uint32_t frequency, int32_t fast) {
    if (!validPaint(collection, args) || !text || length > INT32_MAX ||
        !std::isfinite(width) || width < 0 || strategy < -1 || strategy > 2 ||
        style < 0 || style > 5 || wordStyle < 0 || wordStyle > 2 || bidi > 5 || frequency > 2) {
        return nullptr;
    }

#ifdef ANDROIDTEXT_ANDROID_HINTING
    const AndroidHintingScope androidHinting;
#endif
    const auto paint = makePaint(collection, *args);
    const ConstantLineWidth lineWidth(width);
    const TabStops tabs(nullptr, 0, 20.0f);  // Layout.TAB_INCREMENT
    const auto mode = strategy == -1 ? BreakStrategy::HighQuality
                                     : static_cast<BreakStrategy>(strategy);
    const auto hyphenation = static_cast<HyphenationFrequency>(frequency);
    std::vector<AndroidTextLine> lines;
    std::vector<int32_t> flags;
    for (uint32_t start = 0; start < length;) {
        const auto* newline = std::find(text + start, text + length, '\n');
        const uint32_t end = newline - text + (newline != text + length);
        const U16StringPiece paragraph(text + start, end - start);
        const Range range(0, paragraph.size());
        std::vector<BidiText::RunInfo> runs;
        for (auto run : BidiText(paragraph, range, static_cast<Bidi>(bidi))) {
            runs.push_back(run);
        }
        std::sort(runs.begin(), runs.end(), [](auto a, auto b) {
            return a.range.getStart() < b.range.getStart();
        });

        MeasuredTextBuilder builder;
        for (const auto& run : runs) {
            builder.addStyleRun(run.range.getStart(), run.range.getEnd(), MinikinPaint(paint),
                                style, wordStyle, frequency != 0, run.isRtl);
        }
        auto measured = builder.build(paragraph, frequency != 0, false, fast != 0, nullptr);
        auto breaks = breakIntoLines(paragraph, mode, hyphenation, false, *measured,
                                     lineWidth, tabs, false);
        for (size_t i = 0; i < breaks.breakPoints.size(); ++i) {
            lines.push_back({start + breaks.breakPoints[i], breaks.widths[i]});
            flags.push_back(breaks.flags[i]);
        }
        start = end;
    }
    if (!length || text[length - 1] == '\n') {
        lines.push_back({length, 0});
        flags.push_back(0);
    }
    auto result = std::make_unique<AndroidTextLine[]>(lines.size());
    auto edits = std::make_unique<int32_t[]>(flags.size());
    std::copy(lines.begin(), lines.end(), result.get());
    std::copy(flags.begin(), flags.end(), edits.get());
    return new AndroidTextBreaks{static_cast<uint32_t>(lines.size()), result.release(), edits.release()};
}

EMSCRIPTEN_KEEPALIVE void at_break_free(AndroidTextBreaks* result) {
    if (!result) return;
    delete[] result->lines;
    delete[] result->flags;
    delete result;
}

// Port of the measured-text and line-breaker JNI adapters. Minikin owns the runs,
// measured widths, hyphen edits and optional layout pieces exactly as on Android.
EMSCRIPTEN_KEEPALIVE MeasuredTextBuilder* at_measured_builder_new() {
    return new MeasuredTextBuilder;
}

EMSCRIPTEN_KEEPALIVE void at_measured_builder_free(MeasuredTextBuilder* builder) {
    delete builder;
}

EMSCRIPTEN_KEEPALIVE void at_measured_add_style(MeasuredTextBuilder* builder, uint32_t collection,
        const AndroidTextPaint* args, int style, int wordStyle, bool hyphenation, int start,
        int end, bool rtl) {
    if (!builder || !validPaint(collection, args) || start < 0 || end < start) return;
    builder->addStyleRun(start, end, makePaint(collection, *args), style, wordStyle, hyphenation, rtl);
}

EMSCRIPTEN_KEEPALIVE void at_measured_add_paint(MeasuredTextBuilder* builder, const ::android::Paint* paint,
        int style, int wordStyle, bool hyphenation, int start, int end, bool rtl) {
    if (!builder || !paint || start < 0 || end < start) return;
    builder->addStyleRun(start, end,
            ::android::MinikinUtils::prepareMinikinPaint(paint, paint->getAndroidTypeface()),
            style, wordStyle, hyphenation, rtl);
}

EMSCRIPTEN_KEEPALIVE void at_measured_add_replacement(MeasuredTextBuilder* builder,
        const char* locales, int start, int end, float width) {
    if (!builder || start < 0 || end < start) return;
    builder->addReplacementRun(start, end, width, registerLocaleList(locales ? locales : ""));
}

EMSCRIPTEN_KEEPALIVE void at_measured_add_replacement_paint(MeasuredTextBuilder* builder,
        const ::android::Paint* paint, int start, int end, float width) {
    if (!builder || !paint || start < 0 || end < start) return;
    builder->addReplacementRun(start, end, width, paint->getMinikinLocaleListId());
}

EMSCRIPTEN_KEEPALIVE MeasuredText* at_measured_build(MeasuredTextBuilder* builder,
        MeasuredText* hint, const uint16_t* text, uint32_t length, bool hyphenation,
        bool layout, bool bounds, bool fast) {
    if (!builder || !validRange(text, length, 0, length)) return nullptr;
    [[maybe_unused]] const AndroidHintingScope hinting;
    return builder->build(U16StringPiece(text, length), hyphenation, layout, bounds, fast, hint).release();
}

EMSCRIPTEN_KEEPALIVE void at_measured_free(MeasuredText* measured) { delete measured; }

EMSCRIPTEN_KEEPALIVE float at_measured_width(const MeasuredText* measured, uint32_t start, uint32_t end) {
    if (!measured || start > end || end > measured->widths.size()) return 0;
    return std::accumulate(measured->widths.begin() + start, measured->widths.begin() + end, 0.0f);
}

EMSCRIPTEN_KEEPALIVE float at_measured_char_width(const MeasuredText* measured, uint32_t offset) {
    return at_measured_width(measured, offset, offset + 1);
}

EMSCRIPTEN_KEEPALIVE int at_measured_memory(const MeasuredText* measured) {
    return measured ? measured->getMemoryUsage() : 0;
}

EMSCRIPTEN_KEEPALIVE void at_measured_bounds(const MeasuredText* measured, const uint16_t* text,
        uint32_t length, uint32_t start, uint32_t end, int32_t* out) {
    if (!measured || !out || !validRange(text, length, start, end)) return;
    [[maybe_unused]] const AndroidHintingScope hinting;
    const auto bounds = measured->getBounds(U16StringPiece(text, length), Range(start, end));
    const auto rounded = SkRect::MakeLTRB(bounds.mLeft, bounds.mTop, bounds.mRight, bounds.mBottom).roundOut();
    out[0] = rounded.fLeft;
    out[1] = rounded.fTop;
    out[2] = rounded.fRight;
    out[3] = rounded.fBottom;
}

EMSCRIPTEN_KEEPALIVE void at_measured_extent(const MeasuredText* measured, const uint16_t* text,
        uint32_t length, uint32_t start, uint32_t end, int32_t* out) {
    if (!measured || !out || !validRange(text, length, start, end)) return;
    [[maybe_unused]] const AndroidHintingScope hinting;
    const auto extent = measured->getExtent(U16StringPiece(text, length), Range(start, end));
    out[0] = SkScalarRoundToInt(extent.ascent);
    out[1] = SkScalarRoundToInt(extent.descent);
}

EMSCRIPTEN_KEEPALIVE minikin::android::StaticLayoutNative* at_line_breaker_new(int strategy, int frequency,
        bool justified, const int* indents, uint32_t count, bool useBounds) {
    if (strategy < 0 || strategy > 2 || frequency < 0 || frequency > 2 || (!indents && count)) return nullptr;
    std::vector<float> widths;
    if (count) widths.assign(indents, indents + count);
    return new minikin::android::StaticLayoutNative(static_cast<BreakStrategy>(strategy),
            static_cast<HyphenationFrequency>(frequency), justified, std::move(widths), useBounds);
}

EMSCRIPTEN_KEEPALIVE void at_line_breaker_free(minikin::android::StaticLayoutNative* breaker) { delete breaker; }

EMSCRIPTEN_KEEPALIVE LineBreakResult* at_line_breaker_compute(const minikin::android::StaticLayoutNative* breaker,
        const MeasuredText* measured, const uint16_t* text, uint32_t length, float firstWidth,
        int firstLines, float restWidth, const float* stops, int stopCount, float tabWidth, int indentsOffset) {
    if (!breaker || !measured || !validRange(text, length, 0, length) ||
        measured->widths.size() != length || firstLines < 0 || stopCount < 0 ||
        (!stops && stopCount) || indentsOffset < 0) return nullptr;
    [[maybe_unused]] const AndroidHintingScope hinting;
    if (!length) return new LineBreakResult;
    return new LineBreakResult(breaker->computeBreaks(U16StringPiece(text, length), *measured,
            firstWidth, firstLines, restWidth, indentsOffset, stops, stopCount, tabWidth));
}

EMSCRIPTEN_KEEPALIVE void at_line_result_free(LineBreakResult* result) { delete result; }
EMSCRIPTEN_KEEPALIVE int at_line_count(const LineBreakResult* result) { return result->breakPoints.size(); }
EMSCRIPTEN_KEEPALIVE int at_line_offset(const LineBreakResult* result, int i) { return result->breakPoints[i]; }
EMSCRIPTEN_KEEPALIVE float at_line_width(const LineBreakResult* result, int i) { return result->widths[i]; }
EMSCRIPTEN_KEEPALIVE float at_line_ascent(const LineBreakResult* result, int i) { return result->ascents[i]; }
EMSCRIPTEN_KEEPALIVE float at_line_descent(const LineBreakResult* result, int i) { return result->descents[i]; }
EMSCRIPTEN_KEEPALIVE int at_line_flag(const LineBreakResult* result, int i) { return result->flags[i]; }

EMSCRIPTEN_KEEPALIVE void at_grapheme_breaks(const float* advances, const uint16_t* text,
        uint32_t start, uint32_t end, uint8_t* out) {
    if (!advances || !text || !out || start >= end) return;
    for (uint32_t i = start; i < end; ++i) {
        out[i - start] = GraphemeBreak::isGraphemeBreak(advances, text, start, end, i);
    }
}

// The Canvas argument comes from skiko's Kotlin Canvas and is the same SkCanvas
// used for the rest of Compose's drawing. Group shaped glyphs by the resolved font.
EMSCRIPTEN_KEEPALIVE void at_draw_text(SkCanvas* canvas, const ::android::Paint* drawingPaint,
        const uint16_t* text, uint32_t length, uint32_t start, uint32_t end, uint32_t contextStart,
        uint32_t contextEnd, uint32_t bidi, float x, float y, const SkPath* path, MeasuredText* measured,
        bool wholeLine) {
    if (!canvas || !drawingPaint || drawingPaint->nothingToDraw() ||
        !validRange(text, length, contextStart, contextEnd) || contextStart > start ||
        start >= end || end > contextEnd || bidi > 5) return;
    [[maybe_unused]] const AndroidHintingScope hinting;
    auto paint = *drawingPaint;
    if (wholeLine) paint.setRunFlag(RunFlag::WHOLE_LINE);
    const Layout layout = ::android::MinikinUtils::doLayout(&paint, static_cast<Bidi>(bidi),
            paint.getAndroidTypeface(), text, length, start, end - start, contextStart,
            contextEnd - contextStart, measured);
    SkTextBlobBuilder builder;
    x += path ? ::android::MinikinUtils::hOffsetForTextAlign(&paint, layout, *path) :
                ::android::MinikinUtils::xOffsetForTextAlign(&paint, layout);
    const SkPath emptyPath;
    SkPathMeasure measure(path ? *path : emptyPath, false);
    float underlinePosition = 0;
    float underlineThickness = 0;
    for (uint32_t r = 0; r < layout.getFontRunCount(); ++r) {
        const auto from = layout.getFontRunStart(r);
        const auto to = layout.getFontRunEnd(r);
        const auto& fakedFont = layout.getFontRunFont(r);
        auto font = drawingPaint->getSkFont();
        MinikinFontSkia::populateSkFont(&font, fakedFont.typeface().get(), fakedFont.fakery);
        androidGlyphTypefaces().insert(font.getTypeface()->uniqueID());
        if (drawingPaint->isUnderline()) {
            SkFontMetrics metrics;
            font.getMetrics(&metrics);
            float position;
            if (!metrics.hasUnderlinePosition(&position)) position = font.getSize() * ::android::Paint::kStdUnderline_Top;
            float thickness;
            if (!metrics.hasUnderlineThickness(&thickness)) thickness = font.getSize() * ::android::Paint::kStdUnderline_Thickness;
            underlinePosition = std::max(underlinePosition, position);
            underlineThickness = std::max(underlineThickness, thickness);
        }
        const auto& buffer = path ? builder.allocRunRSXform(font, to - from) : builder.allocRunPos(font, to - from);
        for (uint32_t i = from; i < to; ++i) {
            const auto index = i - from;
            buffer.glyphs[index] = layout.getGlyphId(i);
            if (!path) {
                buffer.points()[index].set(layout.getX(i), layout.getY(i));
                continue;
            }
            const float halfWidth = layout.getCharAdvance(i) / 2;
            const float py = y + layout.getY(i);
            const float px = x + layout.getX(i) + halfWidth;
            SkPoint pos;
            SkVector tangent;
            if (!measure.getPosTan(px, &pos, &tangent)) {
                pos.set(px, py);
                tangent.set(1, 0);
            }
            reinterpret_cast<SkRSXform*>(buffer.pos)[index].set(tangent.x(), tangent.y(),
                    pos.x() - tangent.y() * py - halfWidth * tangent.x(),
                    pos.y() + tangent.x() * py - halfWidth * tangent.y());
        }
    }
    if (const auto blob = builder.make()) {
        const auto draw = [&](SkPoint offset, const ::android::Paint& renderPaint) {
            canvas->drawTextBlob(blob, offset.x() + (path ? 0 : x), offset.y() + (path ? 0 : y), renderPaint.toSkPaint());
        };
        if (const auto* looper = drawingPaint->getLooper()) looper->apply(*drawingPaint, draw);
        else draw({0, 0}, *drawingPaint);
    }
    if (path) return;
    if (drawingPaint->isUnderline()) {
        const float top = y + underlinePosition;
        canvas->drawRect(SkRect::MakeXYWH(x, top, layout.getAdvance(), underlineThickness), drawingPaint->toSkPaint());
    }
    if (drawingPaint->isStrikeThru()) {
        const float size = drawingPaint->getSkFont().getSize();
        const float top = y + size * ::android::Paint::kStdStrikeThru_Top;
        canvas->drawRect(SkRect::MakeXYWH(x, top, layout.getAdvance(), size * ::android::Paint::kStdStrikeThru_Thickness),
                         drawingPaint->toSkPaint());
    }
}

EMSCRIPTEN_KEEPALIVE void at_draw_glyphs(SkCanvas* canvas, const ::android::Paint* drawingPaint, uint32_t fontId,
        const int32_t* glyphIds, const float* positions, uint32_t count) {
    if (!canvas || !drawingPaint || drawingPaint->nothingToDraw() || !fontAt(fontId) ||
        !glyphIds || !positions || !count || count > INT32_MAX) return;
    [[maybe_unused]] const AndroidHintingScope hinting;
    auto font = drawingPaint->getSkFont();
    MinikinFontSkia::populateSkFont(&font, fontAt(fontId)->baseTypeface().get(), FontFakery());
    androidGlyphTypefaces().insert(font.getTypeface()->uniqueID());
    SkTextBlobBuilder builder;
    const auto& buffer = builder.allocRunPos(font, count);
    for (uint32_t i = 0; i < count; ++i) {
        buffer.glyphs[i] = glyphIds[i];
        buffer.points()[i].set(positions[2 * i], positions[2 * i + 1]);
    }
    const auto blob = builder.make();
    const auto draw = [&](SkPoint offset, const ::android::Paint& renderPaint) {
        canvas->drawTextBlob(blob, offset.x(), offset.y(), renderPaint.toSkPaint());
    };
    if (const auto* looper = drawingPaint->getLooper()) looper->apply(*drawingPaint, draw);
    else draw({0, 0}, *drawingPaint);
}

}  // extern "C"
