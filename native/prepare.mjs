import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, readdirSync, unlinkSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { breakDataSource } from "./icu-data.mjs";
import { hyphenationSource } from "./hyphenation-data.mjs";

const here = fileURLToPath(new URL(".", import.meta.url));
const skiko = join(here, ".skiko");
const stage = join(here, ".cache/androidtext");
const configPath = "skiko/buildSrc/src/main/kotlin/org/jetbrains/skiko/build/configuration/WasmTasksConfiguration.kt";
const [aosp, ...flags] = process.argv.slice(2);

function write(path, content) {
    mkdirSync(dirname(path), { recursive: true });
    if (!existsSync(path) || !readFileSync(path).equals(Buffer.from(content))) {
        writeFileSync(path, content);
    }
}

function files(directory) {
    return readdirSync(directory, { recursive: true, withFileTypes: true })
        .filter(entry => entry.isFile())
        .map(entry => join(entry.parentPath, entry.name).slice(directory.length + 1)).sort();
}

function replaceOnce(source, marker, replacement) {
    assert.equal(source.split(marker).length, 2, `Expected one copy of ${marker}`);
    return source.replace(marker, () => replacement);
}

function stageSources() {
    const inputs = new Map();
    const copy = (from, to) => inputs.set(to, readFileSync(from));
    const sourceGroups = JSON.parse(readFileSync(join(here, "aosp-sources.json"), "utf8"));
    for (const { repo, from, to, files: names } of sourceGroups) {
        for (const name of names) copy(join(aosp, repo.split("/").at(-1), from, name), `${to}/${name}`);
    }
    // Font metadata keeps a view of the serialized map after the JavaScript buffer has gone.
    const buffer = "include/minikin/Buffer.h";
    let bufferSource = inputs.get(buffer).toString();
    bufferSource = replaceOnce(bufferSource, "#define MINIKIN_BUFFER_H", "#define MINIKIN_BUFFER_H\n\n#include <memory>");
    bufferSource = replaceOnce(bufferSource, "    // align() adds padding", `    BufferReader(std::shared_ptr<const void> owner, uint32_t pos)
            : BufferReader(owner.get(), pos) { mOwner = std::move(owner); }

    // align() adds padding`);
    bufferSource = replaceOnce(bufferSource, "    const uint8_t* mCurrent;", "    const uint8_t* mCurrent;\n    std::shared_ptr<const void> mOwner;");
    inputs.set(buffer, bufferSource);
    // MinikinFontSkia borrows the Android mmap. A browser font owns its downloaded bytes.
    const fontHeader = "include/hwui/MinikinSkia.h";
    let fontHeaderSource = inputs.get(fontHeader).toString();
    fontHeaderSource = replaceOnce(fontHeaderSource, "#include <SkRefCnt.h>", "#include <SkRefCnt.h>\n#include <SkData.h>");
    fontHeaderSource = replaceOnce(fontHeaderSource, "const minikin::VariationSettings& axes);",
        "const minikin::VariationSettings& axes, sk_sp<SkData> dataOwner);");
    fontHeaderSource = replaceOnce(fontHeaderSource, "    size_t mFontSize;", "    size_t mFontSize;\n    sk_sp<SkData> mDataOwner;");
    inputs.set(fontHeader, fontHeaderSource);
    const fontImpl = "src/hwui/MinikinSkia.cpp";
    let fontImplSource = inputs.get(fontImpl).toString();
    fontImplSource = replaceOnce(fontImplSource, "const minikin::VariationSettings& axes)",
        "const minikin::VariationSettings& axes, sk_sp<SkData> dataOwner)");
    fontImplSource = replaceOnce(fontImplSource, "        , mFontSize(fontSize)",
        "        , mFontSize(fontSize)\n        , mDataOwner(std::move(dataOwner))");
    fontImplSource = replaceOnce(fontImplSource, "mFilePath, mTtcIndex, variations);",
        "mFilePath, mTtcIndex, variations, mDataOwner);");
    inputs.set(fontImpl, fontImplSource);
    const typeface = inputs.get("src/hwui/Typeface.cpp").toString();
    const test = typeface.indexOf("void Typeface::setRobotoTypefaceForTest()");
    assert(test > 0);
    inputs.set("src/hwui/Typeface.cpp", typeface.slice(0, test) + "}  // namespace android\n");

    const hyphenator = "src/Hyphenator.cpp";
    const source = inputs.get(hyphenator).toString();
    const rust = source.indexOf("class HyphenatorRust");
    const dispatch = source.indexOf("// static\nHyphenator* Hyphenator::loadBinary(", rust);
    const rustLoad = source.indexOf("Hyphenator* Hyphenator::loadBinaryForRust", dispatch);
    const cxxLoad = source.indexOf("// static\nHyphenator* HyphenatorCXX::loadBinary", rustLoad);
    const branch = source.indexOf("    if (features::rust_hyphenator())", dispatch);
    const cxxReturn = source.indexOf("    return HyphenatorCXX::", branch);
    assert(rust > 0 && rust < dispatch && dispatch < branch && branch < cxxReturn &&
        cxxReturn < rustLoad && rustLoad < cxxLoad);
    inputs.set(hyphenator, (source.slice(0, rust) + source.slice(dispatch, branch) +
        source.slice(cxxReturn, rustLoad) + source.slice(cxxLoad))
        .replace('#include "minikin_cxx_bridge.rs.h"\n', ""));

    // Keep the AOSP ports separate from local shims while preserving the native include paths.
    for (const tree of ["androidtext", "wasm-shims"]) {
        const local = join(here, tree);
        for (const path of files(local)) {
            const target = path.includes("/") ? path : `src/${path}`;
            assert(!inputs.has(target), `Duplicate native source: ${target}`);
            copy(join(local, path), target);
        }
    }
    inputs.set("src/AndroidIcuData.cpp", breakDataSource(join(here, ".cache/icudt78l.dat")));
    inputs.set("src/AndroidHyphenationData.cpp", hyphenationSource(join(aosp, "base"), join(here, ".cache")));
    for (const [path, content] of inputs) write(join(stage, path), content);
    for (const path of files(stage)) {
        if (!inputs.has(path)) unlinkSync(join(stage, path));
    }
}

let config = execFileSync("git", ["-C", skiko, "show", `HEAD:${configPath}`], { encoding: "utf8" });
if (!flags.includes("--baseline")) {
    stageSources();
    config = replaceOnce(config, "        sourceRoots.set(srcDirs)", `        val androidText = project.rootProject.layout.projectDirectory.dir("../../.cache/androidtext")
        val androidTextIncludes = androidText.dir("include").asFile
        val androidTextCompat = androidText.dir("compat").asFile
        sourceRoots.set(if (isSideModule) srcDirs else srcDirs + androidText.dir("src"))
        if (!isSideModule) {
            includeHeadersNonRecursive(listOf(
                androidTextIncludes,
                androidTextCompat,
                skiaWasmDir.get().resolve("src/core"),
            ))
            inputs.dir(androidTextIncludes)
            inputs.dir(androidTextCompat)
        }`);
    const pic = '                add("-fPIC")';
    const renaming = `                if (!isSideModule) addAll(listOf(
                    "-DU_USING_ICU_NAMESPACE=0", "-iquote" + androidTextIncludes.resolve("hwui").absolutePath,
                ))`;
    config = replaceOnce(config, pic, `${pic}\n${renaming}`);
    const link = "            addAll(resolvedBinaryInputs.linkFlags)";
    const strikeDescriptor = "_ZN15SkScalerContext36CreateDescriptorAndEffectsUsingPaintERK6SkFontRK7SkPaintRK14SkSurfaceProps20SkScalerContextFlagsRK8SkMatrixP16SkAutoDescriptorP22SkScalerContextEffects";
    config = replaceOnce(config, link, `${link}
            if (!isSideModule) addAll(listOf(
                "-Wl,--wrap=${strikeDescriptor}",
                "-Wl,--wrap=_ZN10SkTypefaceD2Ev",
            ))`);
    if (!flags.includes("--stock-hinting")) {
        config = replaceOnce(config, renaming, `${renaming}
                if (!isSideModule) addAll(listOf(
                    "-DANDROIDTEXT_ANDROID_HINTING",
                    "-I" + skiaWasmDir.get().resolve("third_party/externals/freetype/include").absolutePath,
                ))`);
        config = replaceOnce(config, link, `${link}
            if (!isSideModule) addAll(listOf(
                "-Wl,--wrap=FT_Load_Glyph",
                "-Wl,--wrap=_ZN15SkScalerContext9makeGlyphE15SkPackedGlyphIDP12SkArenaAlloc",
                "-Wl,--wrap=_ZN15SkScalerContext8getImageERK7SkGlyph",
            ))`);
    }
}
write(join(skiko, configPath), config);

const loaderPath = "skiko/src/webMain/resources/pre-setup.mjs";
const upstreamLoader = execFileSync("git", ["-C", skiko, "show", `HEAD:${loaderPath}`], { encoding: "utf8" });
const exportAssignment = "    loadedWasm._ = module.wasmExports;";
const loader = flags.includes("--baseline") ? upstreamLoader : replaceOnce(upstreamLoader, exportAssignment,
    `    const icuError = module.wasmExports.at_install_icu_data();
    if (icuError) throw new Error(\`Android ICU break data failed to load: \${icuError}\`);
${exportAssignment}`);
write(join(skiko, loaderPath), loader);
