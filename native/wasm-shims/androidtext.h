#pragma once

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct {
    float size, scale_x, skew_x, letter_spacing, word_spacing;
    uint32_t weight, italic, flags, hinting;  // Android Paint flags and hinting mode
    const char* locales;
    const char* features;
} AndroidTextPaint;

typedef struct {
    uint32_t id, font;
    float x, y;
} AndroidTextGlyph;

typedef struct {
    uint32_t count;
    float advance;
    const AndroidTextGlyph* glyphs;
} AndroidTextShape;

typedef struct {
    uint32_t offset;
    float width;
} AndroidTextLine;

typedef struct {
    uint32_t count;
    const AndroidTextLine* lines;
    const int32_t* flags;
} AndroidTextBreaks;

void* at_alloc(uint32_t size);
void at_free(void* memory);

// Handles start at 1. A zero handle or null result signals invalid input. Font bytes are copied.
// Registered fonts and families are retained for the lifetime of the runtime.
uint32_t at_font(const void* bytes, uint32_t size, uint32_t ttc_index, uint32_t weight,
                 uint32_t italic, const char* locales);
uint32_t at_family(const uint32_t* fonts, uint32_t count, const char* locales,
                   uint32_t variant, uint32_t custom_fallback, uint32_t default_fallback);
uint32_t at_collection(const uint32_t* ordered_families, uint32_t count);

// Offsets and lengths use UTF-16 code units. Bidi flags have Android Paint's values.
AndroidTextShape* at_shape(uint32_t collection, const AndroidTextPaint* paint,
                           const uint16_t* text, uint32_t length, uint32_t start, uint32_t end,
                           uint32_t bidi);
void at_shape_free(AndroidTextShape* result);

// Android break strategies 0, 1, 2. Pass -1 for HIGH_QUALITY. Hyphenation is NONE.
AndroidTextBreaks* at_break(uint32_t collection, const AndroidTextPaint* paint,
                            const uint16_t* text, uint32_t length, float width, int32_t strategy,
                            int32_t line_break_style, int32_t line_break_word_style, uint32_t bidi);
AndroidTextBreaks* at_break_hyphenated(uint32_t collection, const AndroidTextPaint* paint,
                                      const uint16_t* text, uint32_t length, float width,
                                      int32_t strategy, int32_t line_break_style,
                                      int32_t line_break_word_style, uint32_t bidi, uint32_t frequency,
                                      int32_t fast);
void at_break_free(AndroidTextBreaks* result);

#ifdef __cplusplus
}
#endif
