import assert from "node:assert/strict";
import { existsSync, readdirSync, readFileSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { parseArgs } from "node:util";

import { loadRuntime } from "./runtime.mjs";
import { systemFonts } from "./system-fonts.mjs";

const apps = { jetsnack: "Jetsnack", jetnews: "JetNews" };
const root = fileURLToPath(new URL("../../", import.meta.url));
const { values: options, positionals } = parseArgs({
    allowPositionals: true,
    options: {
        runtime: { type: "string", default: join(root, "native/build/androidtext") },
        out: { type: "string", default: join(root, "out") },
        demo: { type: "string", default: join(root, "demo") },
        json: { type: "string" },
        only: { type: "string" },
        "recorded-spacing": { type: "boolean", default: false },
    },
});
const selected = positionals.length ? positionals : Object.keys(apps);
for (const app of selected) assert(Object.hasOwn(apps, app), `Unknown app ${app}`);

const filter = options.only ? new RegExp(options.only) : null;
const epsilon = 0.002;
const metricSpans = new Set(["TypefaceSpan", "AbsoluteSizeSpan", "LetterSpacingSpanPx"]);
const runtime = await loadRuntime(resolve(options.runtime));
const fontNames = new Map();
const fontIds = new Map();
const collections = new Map();

function registerFont(file, font) {
    const { name, ttc = 0, weight, italic, locales = "" } = font;
    const key = JSON.stringify([file, ttc, weight, italic, locales]);
    if (!fontIds.has(key)) {
        const id = runtime.font(readFileSync(file), { ttc, weight, italic, locales });
        assert(id, `Skia could not load ${file}#${ttc}`);
        fontNames.set(id, `${name}#${ttc} ${weight}${italic ? "i" : ""}`);
        fontIds.set(key, id);
    }
    return fontIds.get(key);
}

const systemFontDir = join(options.out, "_fonts");
const systemConfig = systemFonts(systemFontDir);
assert(systemConfig.some(family => family.fonts.some(font => font.name === "Roboto-Regular.ttf")),
    "System font fixtures must include Roboto-Regular.ttf");
const fallbackFamilies = systemConfig.map(({ locales, variant, fonts }) => runtime.family(
    fonts.map(font => registerFont(join(systemFontDir, font.name), { ...font, locales })),
    { locales, variant, fallback: true },
));

function collection(app, sample) {
    const family = sample.style?.fontFamily;
    if (!Array.isArray(family) || family.some(font => !font.res)) return null;
    const key = JSON.stringify([app, family]);
    if (!collections.has(key)) {
        const fontDir = join(options.demo, "compose-samples", apps[app], "app/src/main/res/font");
        const files = family.map(font => {
            const prefix = join(fontDir, font.res);
            return [".ttf", ".otf", ".ttc"].map(ext => prefix + ext).find(existsSync);
        });
        if (files.some(file => !file)) return null;
        const fonts = family.map((font, i) => registerFont(files[i], {
            name: "buffer", weight: font.weight, italic: font.style === "Italic",
        }));
        const primary = runtime.family(fonts, { custom: true });
        assert(primary, "Minikin rejected the resource font family");
        const result = runtime.collection([primary, ...fallbackFamilies]);
        assert(result, "Minikin rejected the ordered font collection");
        collections.set(key, result);
    }
    return collections.get(key);
}

function paintFor(sample, para) {
    const paint = { ...para.paint };
    // TextRecord serializes to three decimal places. Recover Compose's original
    // tracking from the style where it rounds back to the recorded paint value.
    const tracking = /^(-?[\d.]+)(sp|em)$/.exec(sample.style?.letterSpacing);
    if (!options["recorded-spacing"] && tracking && paint.textSize > 0) {
        const original = tracking[2] === "em" ? Number(tracking[1]) :
            Number(tracking[1]) * sample.density * sample.fontScale / paint.textSize;
        if (Math.abs(original - paint.letterSpacing) <= 0.00050 + Number.EPSILON) {
            paint.letterSpacing = original;
        }
    }
    return paint;
}

function ellipsizedText(text, para) {
    for (const line of para.lines) {
        const start = line[0] + line[12];
        const count = line[13];
        if (count > 0) {
            text = text.slice(0, start) + "…" + "\uFEFF".repeat(count - 1) + text.slice(start + count);
        }
    }
    return text;
}

function staticLayoutOffsets(lines, text, sample, para) {
    const offsets = lines.map(line => line[0]);
    const limit = para.params?.maxLines;
    if (!limit || sample.overflow !== "Ellipsis" || offsets.length <= limit) return offsets;
    // StaticLayout folds the remaining breaks in the current newline-delimited
    // paragraph into the final visible line when end ellipsis is enabled.
    const start = offsets[limit - 2] ?? 0;
    const newline = text.indexOf("\n", start);
    return [...offsets.slice(0, limit - 1), newline < 0 ? text.length : newline + 1];
}

function compareGlyphs(ref, actual) {
    const ids = ref.glyphs.length === actual.glyphs.length &&
        ref.glyphs.every((g, i) => g[0] === actual.glyphs[i][0]);
    if (!ids) return { ids, first: ref.glyphs.findIndex((g, i) => g[0] !== actual.glyphs[i]?.[0]) };
    let maxX = 0;
    let maxY = 0;
    let fonts = true;
    for (const [i, glyph] of actual.glyphs.entries()) {
        const want = ref.glyphs[i];
        maxX = Math.max(maxX, Math.abs(glyph[1] - want[1]));
        maxY = Math.max(maxY, Math.abs(glyph[2] - want[2]));
        fonts &&= fontNames.get(glyph[3]) === ref.fonts[want[3]];
    }
    const advance = Math.abs(ref.advance - actual.advance);
    return { ids, maxX, maxY, fonts, advance, exact: maxX <= epsilon };
}

function gradeApp(app) {
    const samplesDir = join(options.out, app, "text/samples");
    const samples = readdirSync(samplesDir).filter(file => file.endsWith(".json")).sort()
        .flatMap(file => JSON.parse(readFileSync(join(samplesDir, file), "utf8")).samples)
        .filter(sample => !filter || filter.test(sample.id));
    assert(samples.length, `No Android text samples for ${app}`);

    const glyphs = { recorded: 0, compared: 0, exact: 0, ids: 0, allFields: 0, unrecorded: 0, skipped: 0 };
    const breaks = { compared: 0, exact: 0, uncapped: 0, uncappedExact: 0, metricSpans: 0, skipped: 0 };
    const glyphMismatches = [];
    const breakMismatches = [];
    for (const sample of samples) {
        for (const para of sample.android ?? []) {
            const paint = paintFor(sample, para);
            const text = sample.text.slice(para.start, para.end);
            const visible = ellipsizedText(text, para);
            const fonts = collection(app, sample);
            for (const ref of para.glyphs ?? []) {
                if (!ref) {
                    glyphs.unrecorded++;
                    continue;
                }
                glyphs.recorded++;
                if (!fonts) {
                    glyphs.skipped++;
                    continue;
                }
                // The recorder uses the same visible line as shaping context and forces LTR.
                const run = visible.slice(ref.start, ref.end);
                const actual = runtime.shape(fonts, paint, run);
                const result = compareGlyphs(ref, actual);
                glyphs.compared++;
                glyphs.ids += Number(result.ids);
                glyphs.exact += Number(Boolean(result.exact));
                const allFields = result.exact && result.fonts &&
                    result.maxY <= epsilon && result.advance <= epsilon;
                if (allFields) glyphs.allFields++;
                else glyphMismatches.push({ id: sample.id, run, paint, result, ref, actual });
            }
            if (para.spans?.some(span => metricSpans.has(span.class.split(".").at(-1)))) {
                breaks.metricSpans++;
                continue;
            }
            if (!fonts || para.params?.hyphenationFrequency || para.params?.useBoundsForWidth ||
                para.params?.justificationMode || para.params?.leftIndents?.length ||
                para.params?.rightIndents?.length) {
                breaks.skipped++;
                continue;
            }
            const [style, wordStyle] = para.params?.lineBreakConfig ?? [0, 0];
            let actual;
            try {
                actual = runtime.breakLines(fonts, paint, text, para.width, {
                    strategy: para.params?.breakStrategy, style, wordStyle,
                    bidi: para.lines[0]?.[11] === -1 ? 1 : 0,
                });
            } catch (error) {
                throw new Error(`Line breaking failed for ${sample.id}`, { cause: error });
            }
            const wanted = para.lines.map(line => line[1]);
            const offsets = staticLayoutOffsets(actual, text, sample, para);
            const exact = wanted.length === offsets.length && wanted.every((end, i) => end === offsets[i]);
            const capped = para.lines.some(line => line[13] > 0) || wanted.at(-1) !== text.length;
            breaks.compared++;
            breaks.exact += Number(exact);
            if (!capped) {
                breaks.uncapped++;
                breaks.uncappedExact += Number(exact);
            }
            if (!exact) breakMismatches.push({ id: sample.id, text, width: para.width,
                strategy: para.params?.breakStrategy, capped, wanted, actual });
        }
    }
    console.log(`${app} (${samples.length} samples) glyphs ${glyphs.exact}/${glyphs.compared} IDs+x, ` +
        `${glyphs.ids}/${glyphs.compared} IDs, ${glyphs.allFields}/${glyphs.compared} all fields, ` +
        `${glyphs.recorded} recorded, ${glyphs.unrecorded} unrecorded`);
    console.log(`${app} breaks ${breaks.exact}/${breaks.compared} offsets overall, ` +
        `${breaks.uncappedExact}/${breaks.uncapped} without clipping or ellipsis, ` +
        `${breaks.metricSpans} excluded for metric spans, ${breaks.skipped} other exclusions`);
    return { glyphs, breaks, glyphMismatches, breakMismatches };
}

const report = Object.fromEntries(selected.map(app => [app, gradeApp(app)]));
if (options.json) writeFileSync(options.json, JSON.stringify(report, null, 2) + "\n");
