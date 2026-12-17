import assert from "node:assert/strict";
import { spawnSync, execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { existsSync, readFileSync, renameSync } from "node:fs";
import { join } from "node:path";
import { byteLiteralContents } from "./icu-data.mjs";
import { referenceJar } from "./test/system-fonts.mjs";

const artifact = "nativeruntime-dist-compat-1.0.20.jar";
const checksum = "f25c88ce3a02c5f88cf2fb474c2e9c220ec5fa7ba3ac3deeef3d6d26d7861385";
const url = `https://repo.maven.apache.org/maven2/org/robolectric/nativeruntime-dist-compat/1.0.20/${artifact}`;

function archive(cache) {
    let jar;
    try {
        jar = referenceJar();
    } catch (error) {
        if (process.env.ANDROID_FONT_JAR) throw error;
        jar = join(cache, artifact);
        if (!existsSync(jar)) {
            execFileSync("curl", ["--fail", "--location", "--retry", "3", "--output", `${jar}.tmp`, url],
                { stdio: "inherit" });
            checkArchive(`${jar}.tmp`);
            renameSync(`${jar}.tmp`, jar);
        }
    }
    checkArchive(jar);
    return jar;
}

function checkArchive(jar) {
    assert.equal(createHash("sha256").update(readFileSync(jar)).digest("hex"), checksum,
        "Unexpected Robolectric native runtime archive");
}

export function hyphenationSource(base, cache) {
    const jar = archive(cache);
    const initialization = execFileSync("git", ["-C", base, "show", "HEAD:core/jni/android_text_Hyphenator.cpp"],
        { encoding: "utf8" }).split("static void init() {", 2)[1].split("#ifdef __ANDROID__", 1)[0];
    const patterns = [...initialization.matchAll(/^\s+addHyphenator\("([\w-]+)", (\w+), (\w+)\);/gm)];
    const aliases = [...initialization.matchAll(/^\s+addHyphenatorAlias\("([\w-]+)", "([\w-]+)"\);/gm)];
    assert(patterns.length > 0 && aliases.length > 0);
    const number = value => {
        if (value === "INDIC_MIN_PREFIX" || value === "INDIC_MIN_SUFFIX") return 2;
        assert(/^\d+$/.test(value));
        return Number(value);
    };
    const arrays = [];
    const install = [];
    for (const [, locale, prefix, suffix] of patterns) {
        const entry = `hyphen-data/hyph-${locale.toLowerCase()}.hyb`;
        const unpack = spawnSync("unzip", ["-p", jar, entry]);
        // Android skips locales with no file in the installed pattern set.
        if (unpack.status === 11) continue;
        assert.equal(unpack.status, 0, `Could not extract ${entry}`);
        const array = `hyph_${locale.replaceAll("-", "_")}`;
        arrays.push(`alignas(4) const char ${array}[] =\n${byteLiteralContents(unpack.stdout)};`);
        install.push(`    add("${locale}", ${array}, sizeof(${array}) - 1, ${number(prefix)}, ${number(suffix)});`);
    }
    for (const [, locale, prefix, suffix] of initialization.matchAll(/addHyphenatorWithoutPatternFile\("([\w-]+)", (\w+), (\w+)\);/g)) {
        install.push(`    add("${locale}", nullptr, 0, ${number(prefix)}, ${number(suffix)});`);
    }
    for (const [, from, to] of aliases) install.push(`    minikin::addHyphenatorAlias("${from}", "${to}");`);
    return `#include <minikin/Hyphenator.h>

namespace {
${arrays.join("\n\n")}

void add(const char* locale, const char* data, size_t length, size_t prefix, size_t suffix) {
    minikin::addHyphenator(locale, minikin::Hyphenator::loadBinary(
            reinterpret_cast<const uint8_t*>(data), length, prefix, suffix, locale));
}
}  // namespace

void installAndroidHyphenation() {
    static const bool installed = [] {
${install.map(line => "    " + line).join("\n")}
        return true;
    }();
    (void)installed;
}
`;
}
