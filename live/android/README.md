# Android, translated

Kotlin translations of Android's own sources, which the live build runs in place of hand-written stand-ins. The
text stack is Android's, layer for layer: Compose's Android paragraph on `android.text` (StaticLayout, Layout,
TextLine, MeasuredParagraph) on `android.graphics` (Paint, Typeface, Canvas, `text.LineBreaker`/`MeasuredText`) on
minikin (line breaking, measurement, font itemization, shaping). HarfBuzz, ICU and FreeType come from skiko's Skia,
as they come from the platform's on a device.

The [third-party inventory](../../THIRD_PARTY.md) links the applicable licenses and notices.
The Kotlin trees here contain upstream ports. Local Wasm stand-ins live in
[`shims/`](../src/wasmJsMain/kotlin/shims/) and [`native/wasm-shims/`](../../native/wasm-shims/).

## Pinned sources

| Tree | Source | Revision |
|---|---|---|
| `minikin/` | `platform/frameworks/minikin` (C++) | `android-17.0.0_r2` |
| `framework/` | `platform/frameworks/base` (Java, and the JNI/hwui C++ behind its `native` methods) | `android-17.0.0_r2` |
| `compose/` | `androidx.compose.ui:ui-text-android` sources jar | `1.13.1` |

Feature flags (`com.android.text.flags`) have the values compiled into the reference runtime, Robolectric's
`android-all-instrumented:17-robolectric-16653203-i7`: see `framework/com/android/text/flags/Flags.kt`.

## Updating upstream sources

Run `./mirror upstream status` to review the source headers and dependency pins. The same table is saved in
`out/upstream/status.json`. Run `./mirror upstream diff <new-tag>` to compare each AOSP input with the new tag.
Read `out/upstream/<new-tag>/summary.md` and give each `.diff` to an agent with the local file at the corresponding
path. Review deletions and moves before translating. The tool identifies exact moves and checks Git rename
similarity for a unique new path with the same basename. It keeps shallow tag trees and fetches changed source
blobs into `~/.cache/mirror/upstream`. Changes to the binary ICU data are reported from Git metadata. Run
`./mirror upstream diff` without a tag for stable Skiko, Skia and Compose releases and their changelogs.

After carrying over the changes, update the source paths and tags in the headers. For native inputs, update the
tag and commit pins in `native/build.sh`, the copied files in `native/aosp-sources.json`, and the CI checkout tag.
Adapt the staging patches in `native/prepare.mjs` as needed and regenerate the staged sources with the native build.
Refresh the JVM recordings with `./mirror render <app> --text` and rebuild with `./mirror live <app>` for Jetsnack
and JetNews. Run `./mirror text <app> --level glyphs`, then repeat with `--level layout` and `--level compose`.
Run `./mirror verify <app>` and open `index.html?textcheck=graphics` from each served live distribution to check
the Robolectric graphics fixtures.

## Layout

- `minikin/`: package `minikin`. One Kotlin file per `.cpp`/`.h` pair, named after the C++ class.
- `framework/`: Java classes keep their packages (`android.text`, `android.graphics`, `android.net`, …). A class's
  `native` methods are translated from its JNI file and the C++ that calls into; hwui's C++ classes that have no
  Java twin (`MinikinFontSkia`, `MinikinUtils`, native `Paint`/`Typeface`) live in `android.graphics.hwui`.
- `compose/`: Compose's Android text backend (`AndroidParagraph`, `TextLayout`, its spans), adapted to Compose
  Multiplatform's `PlatformText`/`PlatformParagraph` and registered as the web text backend.

## Translation rules

1. One Kotlin file per source file, same name, same package. The first line names the source:
   `// Translated from frameworks/base/core/java/android/text/StaticLayout.java (android-17.0.0_r2).`
   Keep the source lines together at the top, followed by the modification notice, upstream
   copyright and `// SPDX-License-Identifier: Apache-2.0` for Apache-licensed sources.
2. Keep the structure, names, member order and logic line for line, including odd rounding, magic constants and
   the comments that explain behaviour. Drop javadoc that only restates a signature, and `@hide`/
   `@UnsupportedAppUsage`-style annotations.
3. API shape follows J2K, so Kotlin callers such as Compose compile unchanged:
   - a no-arg `getX()`/`isX()` becomes property `x`/`isX`, a `var` when a one-arg `setX` of the same type exists;
     a setter that returns something (`Shader setShader(Shader)`) also stays as that function, and other overloads
     stay functions (`setColor(Long)` next to `var color: Int`, `getFontMetrics(FontMetrics)` next to
     `val fontMetrics`);
   - static members go in a `companion object`, constants become `const val`, static nested classes stay nested;
   - `char[]`/`int[]`/`float[]` become `CharArray`/`IntArray`/`FloatArray`; `CharSequence` stays `CharSequence`.
4. `native` methods are implemented by translating their JNI function and what it calls. Native handles (`long`)
   become object references.
5. Only API 37 runs: `Build.VERSION.SDK_INT` branches for older releases are dropped. Behaviour gated on the
   *app's* target SDK goes through `android.app.compat.CompatChanges.isChangeEnabled(id, enabledSince)`, with
   the SDK from the change's `@EnabledSince`/`@EnabledAfter` annotation.
6. What cannot run in a browser (Binder and IPC, `Parcel`, system services, threads, `StrictMode`, `Trace`, files)
   is cut where it happens, marked `// Not ported: <reason>`. Any other change in behaviour is marked
   `// Divergence: <what and why>`. Nothing changes silently.
7. Platform floor: Kotlin/Wasm. No `java.*` (beyond the few shims in `live/src`), no reflection, no threads
   (`synchronized` keeps only its body), no weak references. Native libraries come from skiko
   (`org.jetbrains.skia`): `shaper.Shaper` (HarfBuzz), `BreakIterator` and `icu.Unicode` (ICU), `Font`,
   `Typeface`, `FontMgr`, `TextBlobBuilder`.

## Platform stand-ins

- `android.os.VirtualFiles` stores preloaded bytes at normalized paths. It copies arrays at the read and write
  boundaries. Directory listings return sorted immediate child names.
- `java.io.File` provides Unix-style path, name and parent operations. Font and hyphenation reads go through
  `VirtualFiles`. `IOException` carries errors from those reads through the translated font-loading APIs.
- `java.nio.ByteBuffer` and `ByteOrder` implement byte-array views, position and limit, primitive reads and writes,
  and byte order. A direct buffer uses the same Wasm storage with the direct-buffer API flag.
- `java.lang.Character` supplies UTF-16 surrogate and code-point helpers. Unicode properties and bidi runs use
  skiko's ICU APIs where needed.
- Spans use `KClass` and Kotlin reference arrays in place of Java class tokens and reflective array allocation.
  Pool and cache operations use Kotlin collections on the browser thread. Font maps use `MutableMap`.
- The existing `java.util.Locale`, `android.util.Log`, `Resources`, `Context` and `Build` shims supply the
  corresponding platform names.
- JNI object handles use typed references to minikin, hwui, or skiko objects. Font and family wrappers that held a
  single shared pointer use the corresponding minikin object directly. Allocation finalizers and JNI registration
  belong to the Android runtime.
- The font configuration readers take preloaded XML bytes and expose the pull operations used by the Android
  sources. Hyphenation data uses those same virtual files in place of memory mapping. Both C++ and Rust
  hyphenation paths have declarations. The pinned `Flags.rustHyphenator()` value selects the Rust path.
- The copied Compose spans use Kotlin preconditions where the upstream helpers are internal to the Compose
  module. The `Layout.isLineEllipsized` extension is copied from the same Compose source version.
