import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { resolve } from "node:path";
import { fileURLToPath } from "node:url";
import { loadRuntime } from "./runtime.mjs";
import { referenceJar } from "./system-fonts.mjs";

const defaultRuntime = fileURLToPath(new URL("../build/androidtext", import.meta.url));
const runtime = await loadRuntime(resolve(process.argv[2] ?? defaultRuntime));
const jar = referenceJar();
const roboto = runtime.font(execFileSync("unzip", ["-p", jar, "fonts/Roboto-Regular.ttf"]), { weight: 400 });
const collection = runtime.collection([runtime.family([roboto], { fallback: true })]);
const text = "Internationalization facilitates interoperability between unprecedented implementations.";
const paint = { textSize: 20, textScaleX: 1, textSkewX: 0, letterSpacing: 0, wordSpacing: 0,
    flags: 1153, hinting: 1, locales: "en-US", typeface: { weight: 400, italic: false } };
const plain = runtime.breakLines(collection, paint, text, 123, { strategy: 1 });
const auto = runtime.breakLines(collection, paint, text, 123, { strategy: 1, frequency: 2, fast: true });

// Android 17, Robolectric NATIVE. Compose's Hyphens.Auto selects FULL_FAST on API 33+.
assert.deepEqual(plain.map(([end]) => end), [10, 21, 35, 50, 59, 72, 84, 88]);
assert.deepEqual(auto.map(([end]) => end), [11, 23, 35, 50, 60, 72, 82, 88]);
assert.deepEqual(auto.map(([, , flags]) => flags & 0xff), [2, 2, 2, 0, 2, 0, 2, 0]);
console.log(`Hyphens.Auto: ${auto.length}/${auto.length} break offsets and hyphen edits match Android 17`);
