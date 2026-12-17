import { execFileSync } from "node:child_process";
import { existsSync, readdirSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

export function referenceJar() {
    if (process.env.ANDROID_FONT_JAR) return process.env.ANDROID_FONT_JAR;
    const gradle = process.env.GRADLE_USER_HOME ?? join(homedir(), ".gradle");
    const cache = join(gradle, "caches/modules-2/files-2.1/org.robolectric/nativeruntime-dist-compat/1.0.20");
    for (const hash of existsSync(cache) ? readdirSync(cache).sort() : []) {
        const jar = join(cache, hash, "nativeruntime-dist-compat-1.0.20.jar");
        if (existsSync(jar)) return jar;
    }
    throw new Error("Set ANDROID_FONT_JAR to Robolectric's nativeruntime-dist-compat-1.0.20.jar");
}

function attributes(tag) {
    return Object.fromEntries(Array.from(tag.matchAll(/([\w-]+)="([^"]*)"/g), ([, name, value]) => [name, value]));
}

export function systemFonts(directory) {
    const xml = execFileSync("unzip", ["-p", referenceJar(), "fonts/fonts.xml"], { encoding: "utf8" })
        .replace(/<!--[\s\S]*?-->/g, "");
    const families = [];
    for (const [, tag, contents] of xml.matchAll(/<family\b([^>]*)>([\s\S]*?)<\/family>/g)) {
        const family = attributes(tag);
        if (family.name && family.name !== "sans-serif") continue;
        const fonts = [];
        for (const [, fontTag, contentsOfFont] of contents.matchAll(/<font\b([^>]*)>([\s\S]*?)<\/font>/g)) {
            const font = attributes(fontTag);
            const name = contentsOfFont.split("<", 1)[0].trim();
            if (!name || !existsSync(join(directory, name))) continue;
            fonts.push({ name, ttc: Number(font.index ?? 0), weight: Number(font.weight ?? 400),
                italic: font.style === "italic" });
        }
        if (fonts.length) families.push({ locales: family.lang ?? "",
            variant: { compact: 1, elegant: 2 }[family.variant] ?? 0, fonts });
    }
    return families;
}
