let canvasPictureModule;
let canvasPictureProcs;
let canvasFontWriter, canvasFontReader, canvasFontScratch;
let canvasWrittenFonts = '', canvasReadingFonts = '', canvasFontIndex = 0;

globalThis.__canvasWrittenPictureFonts = () => canvasWrittenFonts;
globalThis.__canvasWithPictureFonts = (fonts, callback) => {
    const previous = canvasReadingFonts;
    canvasReadingFonts = fonts;
    try {
        callback();
    } finally {
        canvasReadingFonts = previous;
    }
};

// Pinned r3's libc++ unordered_set<SkTypefaceID>, as used by at_draw_glyphs.
// The native destructor removes these IDs when the corresponding typeface dies.
const canvasAndroidTypefaces = 7999696 + 1024;
function canvasSetupFontCodec() {
    if (canvasFontWriter) return;
    const skia = loadedWasm._;
    canvasFontScratch = skia.malloc(12);
    if (!canvasFontScratch) throw new Error('Cannot allocate Skia typeface codec');
    canvasFontWriter = canvasPictureModule.canvasAddFunction(typeface => {
        const id = skia.org_jetbrains_skia_Typeface__1nGetUniqueId(typeface) >>> 0;
        const heap = new DataView(skia.memory.buffer);
        let found = false;
        for (let entry = heap.getUint32(canvasAndroidTypefaces + 8, true); entry; entry = heap.getUint32(entry, true)) {
            if (heap.getUint32(entry + 8, true) === id) { found = true; break; }
        }
        canvasWrittenFonts += found ? '1' : '0';
    }, 'vi');
    canvasFontReader = canvasPictureModule.canvasAddFunction(typeface => {
        if (canvasReadingFonts[canvasFontIndex++] !== '1') return;
        const heap = new DataView(skia.memory.buffer);
        if (!heap.getUint8(canvasAndroidTypefaces + 20)) {
            heap.setFloat32(canvasAndroidTypefaces + 16, 1, true);
            heap.setUint8(canvasAndroidTypefaces + 20, 1);
        }
        const id = canvasFontScratch + 8;
        heap.setUint32(id, skia.org_jetbrains_skia_Typeface__1nGetUniqueId(typeface), true);
        skia.canvasMarkTypefaceID(canvasFontScratch, canvasAndroidTypefaces, id, id);
    }, 'vi');
}

function canvasWritePicture(picture) {
    canvasSetupFontCodec();
    canvasWrittenFonts = '';
    const hook = canvasPictureModule.canvasPictureGlobals.canvasWritingTypeface;
    hook.value = canvasFontWriter;
    try {
        return loadedWasm._.org_jetbrains_skia_Picture__1nSerializeToData(picture);
    } finally {
        hook.value = 0;
    }
}

// The pinned native wrapper exposes its optional SkDeserialProcs argument to this loader.
// Supply SkDeserialImageProc so Skia can recreate the image sources stored in an SKP.
function canvasReadPicture(data, fonts = canvasReadingFonts) {
    const skia = loadedWasm._;
    const { canvasPictureProcs: argument, canvasReadingTypeface: hook } = canvasPictureModule.canvasPictureGlobals;
    canvasSetupFontCodec();
    if (!canvasPictureProcs) {
        const image = canvasPictureModule.canvasAddFunction((result, bytes, length) => {
            const ptr = canvasDecodeImage(skia, bytes, length);
            new DataView(skia.memory.buffer).setInt32(result >>> 0, ptr, true);
        }, 'viiiii'); // sret, data, length, optional alpha type, context
        canvasPictureProcs = skia.malloc(48);
        if (!canvasPictureProcs) throw new Error('Cannot allocate Skia picture decoder');
        const procs = new Uint8Array(skia.memory.buffer, canvasPictureProcs >>> 0, 48);
        procs.fill(0);
        new DataView(procs.buffer, procs.byteOffset, procs.length).setUint32(8, image, true);
        procs[36] = 1; // SkDeserialProcs::fAllowSkSL, the Skia default.
    }
    const previous = canvasReadingFonts;
    canvasReadingFonts = fonts;
    canvasFontIndex = 0;
    argument.value = canvasPictureProcs;
    hook.value = canvasFontReader;
    try {
        return skia.org_jetbrains_skia_Picture__1nMakeFromData(data);
    } finally {
        hook.value = 0;
        argument.value = 0;
        canvasReadingFonts = previous;
    }
}

// A raster snapshot, including an alpha-only vector cache, may have no encoded source.
// Keep its exact storage and SkImageInfo in a custom image payload for those pictures.
const canvasPixelsTag = new TextEncoder().encode('pearPX01');
const canvasPixelsHeader = 32;
let canvasImageProcs;
globalThis.__canvasWithRawPictureImages = draw => {
    const skia = loadedWasm._;
    if (!canvasImageProcs) {
        const callback = canvasPictureModule.canvasAddFunction((result, image) => {
            const data = canvasEncodeImage(skia, image);
            new DataView(skia.memory.buffer).setInt32(result >>> 0, data, true);
        }, 'viii');
        canvasImageProcs = skia.malloc(24);
        if (!canvasImageProcs) throw new Error('Cannot allocate Skia picture encoder');
        const bytes = new Uint8Array(skia.memory.buffer, canvasImageProcs >>> 0, 24);
        bytes.fill(0);
        new DataView(bytes.buffer, bytes.byteOffset, 24).setUint32(8, callback, true);
    }
    const procs = canvasPictureModule.canvasPictureGlobals.canvasPictureSerialProcs;
    procs.value = canvasImageProcs;
    try {
        draw();
    } finally {
        procs.value = 0;
    }
};

function canvasEncodeImage(skia, image) {
    const pixmap = skia.org_jetbrains_skia_Pixmap__1nMakeNull();
    const release = skia.org_jetbrains_skia_impl_Managed__invokeFinalizer;
    let info = 0;
    try {
        if (!skia.org_jetbrains_skia_Image__1nPeekPixelsToPixmap(image, pixmap)) return 0;
        info = skia.malloc(20);
        if (!info) return 0;
        skia.org_jetbrains_skia_Pixmap__1nGetInfo(pixmap, info, info + 16);
        const [width, height, color, alpha, space] = new Int32Array(skia.memory.buffer, info >>> 0, 5);
        let spaceKind = 0;
        if (space) {
            try {
                if (skia.org_jetbrains_skia_ColorSpace__1nIsSRGB(space)) spaceKind = 1;
                else return skia.org_jetbrains_skia_Image__1nEncodeToData(image, 4, 100, 3); // Preserve an embedded profile.
            } finally {
                release(skia.org_jetbrains_skia_ColorSpace__1nGetFinalizer(), space);
            }
        }
        const stride = skia.org_jetbrains_skia_Pixmap__1nGetRowBytes(pixmap);
        const packedStride = skia.org_jetbrains_skia_Pixmap__1nComputeByteSize(pixmap) - stride * (height - 1);
        if (packedStride <= 0 || packedStride > stride) return 0;
        const length = packedStride * height;
        const data = length > 0 && skia.org_jetbrains_skia_Data__1nMakeUninitialized(canvasPixelsHeader + length);
        if (!data) return 0;
        const out = skia.org_jetbrains_skia_Data__1nWritableData(data) >>> 0;
        const pixels = skia.org_jetbrains_skia_Pixmap__1nGetAddr(pixmap) >>> 0;
        const buffer = skia.memory.buffer;
        new Uint8Array(buffer, out, 8).set(canvasPixelsTag);
        new Int32Array(buffer, out + 8, 6).set([width, height, color, alpha, packedStride, spaceKind]);
        const target = new Uint8Array(buffer, out + canvasPixelsHeader, length);
        if (stride === packedStride) target.set(new Uint8Array(buffer, pixels, length));
        else for (let row = 0; row < height; row++) {
            target.set(new Uint8Array(buffer, pixels + row * stride, packedStride), row * packedStride);
        }
        return data;
    } finally {
        if (info) skia.free(info);
        release(skia.org_jetbrains_skia_Pixmap__1nGetFinalizer(), pixmap);
    }
}

function canvasDecodeImage(skia, bytes, length) {
    const buffer = skia.memory.buffer;
    const address = bytes >>> 0;
    const tag = length >= canvasPixelsHeader && new Uint8Array(buffer, address, 8);
    if (!tag || !canvasPixelsTag.every((byte, i) => tag[i] === byte)) {
        return skia.org_jetbrains_skia_Image__1nMakeFromEncoded(bytes, length);
    }
    const info = new DataView(buffer, address + 8, 24);
    const [width, height, color, alpha, stride, spaceKind] = [0, 4, 8, 12, 16, 20].map(offset => info.getInt32(offset, true));
    const data = skia.org_jetbrains_skia_Data__1nMakeFromBytes(address + canvasPixelsHeader, 0, length - canvasPixelsHeader);
    if (!data) return 0;
    const space = spaceKind === 1 ? skia.org_jetbrains_skia_ColorSpace__1nMakeSRGB() : 0;
    const release = skia.org_jetbrains_skia_impl_Managed__invokeFinalizer;
    try {
        return skia.org_jetbrains_skia_Image__1nMakeRasterData(width, height, color, alpha, space, data, stride);
    } finally {
        release(skia.org_jetbrains_skia_Data__1nGetFinalizer(), data);
        if (space) release(skia.org_jetbrains_skia_ColorSpace__1nGetFinalizer(), space);
    }
}

// Canvas pointers passed to Compose must belong to its own Skiko instance.
globalThis.__canvasDesignSkia = { GL, loadedWasm, readPicture: canvasReadPicture,
    makeContext: () => canvasPictureModule.canvasPictureGlobals.canvasMakeDesignGL() };
