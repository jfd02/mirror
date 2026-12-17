// Based on frameworks/base/libs/hwui/SkiaCanvas.cpp (android-17.0.0_r2).
// Android's SkiaCanvas state and Paint adaptation, for operations without Skiko bindings.
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2014 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
#include "hwui/Paint.h"
#include "hwui/BlurDrawLooper.h"

#include <SkBitmap.h>
#include <SkCanvas.h>
#include <SkCanvasPriv.h>
#include <SkClipOp.h>
#include <SkGraphics.h>
#include <SkImage.h>
#include <SkM44.h>
#include <SkPath.h>
#include <SkShader.h>
#include <emscripten/emscripten.h>
#include <minikin/Layout.h>
#include <optional>
#include <unordered_map>
#include <variant>
#include <vector>

namespace {

constexpr int kMatrix = 1;
constexpr int kClip = 2;

struct Clip {
    SkMatrix matrix;
    SkClipOp op;
    std::variant<SkRect, SkPath, sk_sp<SkShader>> shape;

    void apply(SkCanvas* canvas) const {
        canvas->setMatrix(matrix);
        if (auto* rect = std::get_if<SkRect>(&shape)) canvas->clipRect(*rect, op);
        else if (auto* path = std::get_if<SkPath>(&shape)) canvas->clipPath(*path, op, true);
        else canvas->clipShader(std::get<sk_sp<SkShader>>(shape), op);
    }
};

struct DrawFlags {
    uint16_t clear;
    uint16_t set;
};

struct CanvasState {
    struct Save {
        int count;
        int flags;
        size_t clipIndex;
    };
    std::vector<Save> saves;
    std::vector<Clip> clips;
    DrawFlags filter = {};

    const Save* current(const SkCanvas* canvas) const {
        return !saves.empty() && saves.back().count == canvas->getSaveCount() ? &saves.back() : nullptr;
    }
};

std::unordered_map<const SkCanvas*, CanvasState> states;

template <typename Shape>
void recordClip(SkCanvas* canvas, SkClipOp op, const Shape& shape) {
    auto it = states.find(canvas);
    if (it == states.end()) return;
    const auto* rec = it->second.current(canvas);
    if (rec && !(rec->flags & kClip)) {
        it->second.clips.push_back({canvas->getTotalMatrix(), op, shape});
    }
}

void restore(SkCanvas* canvas) {
    auto it = states.find(canvas);
    auto* current = it == states.end() ? nullptr : it->second.current(canvas);
    if (!current) {
        canvas->restore();
        return;
    }
    auto rec = *current;
    auto& state = it->second;
    auto matrix = canvas->getTotalMatrix();
    canvas->restore();
    state.saves.pop_back();
    if (!(rec.flags & kMatrix)) canvas->setMatrix(matrix);
    if (!(rec.flags & kClip)) {
        matrix = canvas->getTotalMatrix();
        for (size_t i = rec.clipIndex; i < state.clips.size(); ++i) state.clips[i].apply(canvas);
        canvas->setMatrix(matrix);
        const auto* parent = state.current(canvas);
        if (!parent || (parent->flags & kClip)) state.clips.resize(rec.clipIndex);
    }
    if (state.saves.empty() && !state.filter.clear && !state.filter.set) states.erase(it);
}

void filterPaint(const SkCanvas* canvas, android::Paint& paint) {
    auto it = states.find(canvas);
    if (it != states.end()) {
        auto flags = it->second.filter;
        paint.setJavaFlags((paint.getJavaFlags() & ~flags.clear) | flags.set);
    }
}

struct DrawPass {
    SkPaint paint;
    SkPoint offset;
    bool linear;
};

struct DrawPasses {
    DrawPass passes[2];
};

}  // namespace

extern "C" {

EMSCRIPTEN_KEEPALIVE void at_canvas_purge_text_cache() { minikin::Layout::purgeCaches(); }
EMSCRIPTEN_KEEPALIVE void at_canvas_purge_font_cache() { SkGraphics::PurgeFontCache(); }
EMSCRIPTEN_KEEPALIVE int at_canvas_width(const SkCanvas* canvas) { return canvas->imageInfo().width(); }
EMSCRIPTEN_KEEPALIVE int at_canvas_height(const SkCanvas* canvas) { return canvas->imageInfo().height(); }
EMSCRIPTEN_KEEPALIVE bool at_canvas_opaque(const SkCanvas* canvas) { return canvas->imageInfo().isOpaque(); }

EMSCRIPTEN_KEEPALIVE SkCanvas* at_canvas_new(const SkBitmap* bitmap) {
    return new SkCanvas(bitmap ? *bitmap : SkBitmap());
}

EMSCRIPTEN_KEEPALIVE void at_canvas_clear_state(SkCanvas* canvas) { states.erase(canvas); }

EMSCRIPTEN_KEEPALIVE void at_canvas_free(SkCanvas* canvas) {
    states.erase(canvas);
    delete canvas;
}

EMSCRIPTEN_KEEPALIVE int at_canvas_save(SkCanvas* canvas, int flags) {
    int count = canvas->save();
    if ((flags & (kMatrix | kClip)) != (kMatrix | kClip)) {
        auto& state = states[canvas];
        state.saves.push_back({count + 1, flags, state.clips.size()});
    }
    return count;
}

EMSCRIPTEN_KEEPALIVE int at_canvas_save_count(const SkCanvas* canvas) { return canvas->getSaveCount(); }

EMSCRIPTEN_KEEPALIVE bool at_canvas_restore(SkCanvas* canvas) {
    if (canvas->getSaveCount() <= 1) return false;
    restore(canvas);
    return true;
}

EMSCRIPTEN_KEEPALIVE void at_canvas_restore_to_count(SkCanvas* canvas, int count) {
    while (canvas->getSaveCount() > std::max(1, count)) restore(canvas);
}

EMSCRIPTEN_KEEPALIVE int at_canvas_save_layer(SkCanvas* canvas, float l, float t, float r, float b,
        const android::Paint* paint) {
    const auto bounds = SkRect::MakeLTRB(l, t, r, b);
    return canvas->saveLayer(&bounds, paint ? &paint->toSkPaint() : nullptr);
}

EMSCRIPTEN_KEEPALIVE int at_canvas_save_layer_alpha(SkCanvas* canvas, float l, float t, float r,
        float b, unsigned alpha) {
    const auto bounds = SkRect::MakeLTRB(l, t, r, b);
    SkPaint paint;
    if (alpha < 255) {
        paint.setAlpha(alpha);
        return canvas->saveLayer(&bounds, &paint);
    }
    return canvas->saveLayer(&bounds, nullptr);
}

EMSCRIPTEN_KEEPALIVE int at_canvas_save_behind(SkCanvas* canvas, int l, int t, int r, int b) {
    const auto bounds = SkRect::MakeLTRB(l, t, r, b);
    return SkCanvasPriv::SaveBehind(canvas, &bounds);
}

EMSCRIPTEN_KEEPALIVE void at_canvas_restore_behind(SkCanvas* canvas, int count,
        const android::Paint* paint) {
    if (count < 1) return;
    while (canvas->getSaveCount() - 1 > count) restore(canvas);
    if (canvas->getSaveCount() - 1 == count) {
        android::Paint filtered(*paint);
        filterPaint(canvas, filtered);
        SkCanvasPriv::DrawBehind(canvas, filtered.toSkPaint());
        restore(canvas);
    }
}

EMSCRIPTEN_KEEPALIVE void at_canvas_translate(SkCanvas* canvas, float x, float y) { canvas->translate(x, y); }
EMSCRIPTEN_KEEPALIVE void at_canvas_scale(SkCanvas* canvas, float x, float y) { canvas->scale(x, y); }
EMSCRIPTEN_KEEPALIVE void at_canvas_rotate(SkCanvas* canvas, float degrees) { canvas->rotate(degrees); }
EMSCRIPTEN_KEEPALIVE void at_canvas_skew(SkCanvas* canvas, float x, float y) { canvas->skew(x, y); }
EMSCRIPTEN_KEEPALIVE void at_canvas_concat(SkCanvas* canvas, const SkMatrix* matrix) { canvas->concat(*matrix); }
EMSCRIPTEN_KEEPALIVE void at_canvas_concat44(SkCanvas* canvas, const float* matrix) {
    canvas->concat(SkM44::RowMajor(matrix));
}
EMSCRIPTEN_KEEPALIVE void at_canvas_set_matrix(SkCanvas* canvas, const SkMatrix* matrix) {
    canvas->setMatrix(matrix ? *matrix : SkMatrix::I());
}
EMSCRIPTEN_KEEPALIVE void at_canvas_get_matrix(const SkCanvas* canvas, SkMatrix* matrix) {
    *matrix = canvas->getTotalMatrix();
}

EMSCRIPTEN_KEEPALIVE bool at_canvas_clip_bounds(const SkCanvas* canvas, SkIRect* out) {
    SkIRect deviceBounds;
    SkMatrix inverse;
    if (!canvas->getDeviceClipBounds(&deviceBounds) || !canvas->getTotalMatrix().invert(&inverse)) {
        out->setEmpty();
        return false;
    }
    const auto local = inverse.mapRect(SkRect::Make(deviceBounds));
    *out = local.round();
    return true;
}

EMSCRIPTEN_KEEPALIVE bool at_canvas_clip_rect(SkCanvas* canvas, float l, float t, float r, float b, int op) {
    if (op == 0 || op == 1) {
        const auto rect = SkRect::MakeLTRB(l, t, r, b);
        auto clipOp = static_cast<SkClipOp>(op);
        recordClip(canvas, clipOp, rect);
        canvas->clipRect(rect, clipOp);
        return !canvas->isClipEmpty();
    }
    SkIRect bounds;
    return at_canvas_clip_bounds(canvas, &bounds);
}

EMSCRIPTEN_KEEPALIVE bool at_canvas_clip_path(SkCanvas* canvas, const SkPath* path, int op) {
    if (op == 0 || op == 1) {
        auto clipOp = static_cast<SkClipOp>(op);
        recordClip(canvas, clipOp, *path);
        canvas->clipPath(*path, clipOp, true);
        return !canvas->isClipEmpty();
    }
    SkIRect bounds;
    return at_canvas_clip_bounds(canvas, &bounds);
}

EMSCRIPTEN_KEEPALIVE void at_canvas_clip_shader(SkCanvas* canvas, SkShader* shader, int op) {
    if (!shader || (op != 0 && op != 1)) return;
    auto clipOp = static_cast<SkClipOp>(op);
    auto ref = sk_ref_sp(shader);
    recordClip(canvas, clipOp, ref);
    canvas->clipShader(ref, clipOp);
}

EMSCRIPTEN_KEEPALIVE bool at_canvas_reject_rect(const SkCanvas* canvas, float l, float t, float r, float b) {
    return canvas->quickReject(SkRect::MakeLTRB(l, t, r, b));
}
EMSCRIPTEN_KEEPALIVE bool at_canvas_reject_path(const SkCanvas* canvas, const SkPath* path) {
    return canvas->quickReject(*path);
}

EMSCRIPTEN_KEEPALIVE DrawFlags* at_draw_filter_new(int clear, int set) {
    if (!(clear | set)) return nullptr;
    return new DrawFlags{static_cast<uint16_t>(clear), static_cast<uint16_t>(set)};
}

EMSCRIPTEN_KEEPALIVE void at_draw_filter_free(DrawFlags* filter) { delete filter; }

EMSCRIPTEN_KEEPALIVE void at_canvas_set_draw_filter(SkCanvas* canvas, const DrawFlags* filter) {
    if (filter) {
        states[canvas].filter = *filter;
    } else if (auto it = states.find(canvas); it != states.end()) {
        it->second.filter = {};
        if (it->second.saves.empty()) states.erase(it);
    }
}

EMSCRIPTEN_KEEPALIVE DrawPasses* at_canvas_draw_passes(const SkCanvas* canvas,
        const android::Paint* paint, bool useLooper, bool forceLinear, int* count) {
    android::Paint filtered = paint ? *paint : android::Paint();
    if (forceLinear) filtered.setFilterBitmap(true);
    filterPaint(canvas, filtered);
    auto passes = new DrawPasses();
    *count = 0;
    auto addPass = [&](SkPoint offset, const android::Paint& withShadow) {
        auto& pass = passes->passes[(*count)++];
        pass = {withShadow.toSkPaint(), offset, withShadow.filterMode() == SkFilterMode::kLinear};
    };
    if (useLooper && paint && paint->getLooper()) paint->getLooper()->apply(filtered, addPass);
    else addPass({0, 0}, filtered);
    return passes;
}

EMSCRIPTEN_KEEPALIVE const SkPaint* at_canvas_pass_paint(const DrawPasses* draws, int pass) {
    return &draws->passes[pass].paint;
}

EMSCRIPTEN_KEEPALIVE bool at_canvas_pass_linear(const DrawPasses* draws, int pass) {
    return draws->passes[pass].linear;
}

EMSCRIPTEN_KEEPALIVE bool at_canvas_pass_translate(SkCanvas* canvas, const DrawPasses* draws, int pass) {
    auto offset = draws->passes[pass].offset;
    if (offset.fX == 0 && offset.fY == 0) return false;
    canvas->save();
    canvas->translate(offset.fX, offset.fY);
    return true;
}

EMSCRIPTEN_KEEPALIVE void at_canvas_draw_passes_free(DrawPasses* draws) { delete draws; }

}  // extern "C"

extern "C" EMSCRIPTEN_KEEPALIVE SkImage* at_bitmap_image(const SkBitmap* bitmap) {
    return SkImages::RasterFromBitmap(*bitmap).release();
}

#include <SkBlender.h>
#include <SkMesh.h>

namespace {

// Res_png_9patch in its native in-memory layout, with relative offsets.
struct NinePatch {
    int8_t deserialized;
    uint8_t xCount, yCount, colorCount;
    uint32_t xOffset, yOffset;
    int32_t padding[4];
    uint32_t colorOffset;

    template <typename T>
    const T* array(uint32_t offset) const {
        return reinterpret_cast<const T*>(reinterpret_cast<const uint8_t*>(this) + offset);
    }
};

}  // namespace

extern "C" {

EMSCRIPTEN_KEEPALIVE void at_canvas_draw_mesh(SkCanvas* canvas, const SkMesh* mesh,
        int mode, const android::Paint* paint) {
    canvas->drawMesh(*mesh, SkBlender::Mode(static_cast<SkBlendMode>(mode)), paint->toSkPaint());
}

EMSCRIPTEN_KEEPALIVE void at_canvas_draw_nine_patch(SkCanvas* canvas, const SkImage* image,
        const NinePatch* chunk, float l, float t, float r, float b, const SkPaint* paint, bool linear) {
    SkCanvas::Lattice lattice{};
    lattice.fXDivs = chunk->array<int>(chunk->xOffset);
    lattice.fYDivs = chunk->array<int>(chunk->yOffset);
    lattice.fXCount = chunk->xCount;
    lattice.fYCount = chunk->yCount;
    if (lattice.fXCount && lattice.fXDivs[lattice.fXCount - 1] == image->width()) --lattice.fXCount;
    if (lattice.fYCount && lattice.fYDivs[lattice.fYCount - 1] == image->height()) --lattice.fYCount;

    const int columns = lattice.fXCount + 1;
    const int rows = lattice.fYCount + 1;
    const bool padColumn = lattice.fXCount && lattice.fXDivs[0] == 0;
    const bool padRow = lattice.fYCount && lattice.fYDivs[0] == 0;
    std::vector<SkCanvas::Lattice::RectType> flags;
    std::vector<SkColor> colors;
    if (chunk->colorCount && chunk->colorCount == (columns - padColumn) * (rows - padRow)) {
        flags.resize(columns * rows);
        colors.resize(columns * rows);
        const auto* src = chunk->array<SkColor>(chunk->colorOffset);
        bool hasFlags = false;
        for (int y = padRow; y < rows; ++y) {
            for (int x = padColumn; x < columns; ++x) {
                SkColor color = *src++;
                if (color == 0) {
                    flags[y * columns + x] = SkCanvas::Lattice::kTransparent;
                    hasFlags = true;
                } else if (color != 1) {
                    flags[y * columns + x] = SkCanvas::Lattice::kFixedColor;
                    colors[y * columns + x] = color;
                    hasFlags = true;
                }
            }
        }
        if (hasFlags) {
            lattice.fRectTypes = flags.data();
            lattice.fColors = colors.data();
        }
    }
    canvas->drawImageLattice(image, lattice, SkRect::MakeLTRB(l, t, r, b),
                             linear ? SkFilterMode::kLinear : SkFilterMode::kNearest, paint);
}

}  // extern "C"
