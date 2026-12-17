import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";

const sourceHash = "41773c64bbdb518d4f84de8abbc80194623b590dd4c034629b0edf09757c4845";
const alignment = 16;
const align = size => Math.ceil(size / alignment) * alignment;
const localeMetadata = new Set(["langInfo.res", "supplementalData.res", "keyTypeData.res", "metadata.res"]);

export function byteLiteralContents(bytes) {
    const lines = [];
    for (let start = 0; start < bytes.length; start += 96) {
        const hex = bytes.subarray(start, start + 96).toString("hex");
        lines.push('"' + hex.replace(/(..)/g, "\\x$1") + '"');
    }
    return lines.join("\n");
}

// ICU's common data format uses a sorted table of offsets relative to the header end.
// Preserve the original header, names and payloads, and include the complete break
// iterator package and the locale metadata used to maximize Minikin's language tags.
export function breakDataSource(path) {
    const source = readFileSync(path);
    assert.equal(createHash("sha256").update(source).digest("hex"), sourceHash, "Unexpected Android ICU data");
    const headerLength = source.readUInt16LE(0);
    assert.equal(source.toString("ascii", 12, 16), "CmnD");
    assert.equal(source.readUInt8(8), 0, "ICU data needs to be little endian");
    const data = source.subarray(headerLength);
    const count = data.readUInt32LE(0);
    const entries = [];
    for (let index = 0; index < count; index++) {
        const entry = 4 + index * 8;
        const nameStart = data.readUInt32LE(entry);
        const nameEnd = data.indexOf(0, nameStart);
        const name = data.subarray(nameStart, nameEnd + 1);
        const item = name.subarray("icudt78l/".length, -1).toString("ascii");
        if (!item.startsWith("brkitr/") && !localeMetadata.has(item)) continue;
        const start = data.readUInt32LE(entry + 4);
        const end = index + 1 === count ? data.length : data.readUInt32LE(entry + 12);
        entries.push({ name, contents: data.subarray(start, end) });
    }
    assert(entries.length > 0);
    const tableLength = 4 + entries.length * 8;
    let nameOffset = tableLength;
    let dataOffset = align(tableLength + entries.reduce((size, entry) => size + entry.name.length, 0));
    const outputSize = dataOffset + entries.reduce((size, entry) => size + align(entry.contents.length), 0);
    const output = Buffer.alloc(outputSize, 0xaa);
    output.writeUInt32LE(entries.length, 0);
    for (const [index, entry] of entries.entries()) {
        output.writeUInt32LE(nameOffset, 4 + index * 8);
        output.writeUInt32LE(dataOffset, 8 + index * 8);
        entry.name.copy(output, nameOffset);
        entry.contents.copy(output, dataOffset);
        nameOffset += entry.name.length;
        dataOffset += align(entry.contents.length);
    }
    const bytes = Buffer.concat([source.subarray(0, headerLength), output]);
    return `#include <emscripten/emscripten.h>
#include <unicode/udata.h>

void installAndroidHyphenation();

// Android 17's ICU 78.3 breaking and locale resources, generated from icudt78l.dat.
alignas(16) static const char data[] =
${byteLiteralContents(bytes)};

extern "C" EMSCRIPTEN_KEEPALIVE int at_install_icu_data() {
    UErrorCode status = U_ZERO_ERROR;
    udata_setCommonData(data, &status);
    if (U_FAILURE(status)) return status;
    // Minikin caches the result of locale lookup even for non-hyphenated line breaking.
    installAndroidHyphenation();
    return 0;
}
`;
}
