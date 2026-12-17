# Mirror

Mirror is a shared, zoomable board of every Jetpack Compose `@Preview` in an Android app, with a live, interactive copy of each
preview running in the browser. It works on any app's source without editing it.

Mirror’s own code is licensed under the [GNU General Public License, version 3 only](LICENSE)
(`GPL-3.0-only`) and comes without warranty. See the [project notice](NOTICE) and
[third-party inventory](THIRD_PARTY.md) for attribution and release instructions.

- **Render**: every preview is rendered on the JVM (Robolectric native graphics), deterministically: frozen clock
  advanced exactly 1 s, `en-rUS`, xhdpi (2×), a 411×891 dp phone unless the preview names a `device`, one preview per
  composition. Output is a PNG at 2× plus a semantics/composable/theme-token tree per preview.
- **Board**: a WebGL2 canvas with feature pages, source sections, variant frames and a searchable preview index
  (element → composable call chain with source links, text styles, theme tokens). It's multiplayer: live cursors,
  pinned comment threads (SQLite), and private share links. Served by a small Go connect-go server.
- **Live**: the app's real composables compiled to Kotlin/Wasm with Compose Multiplatform, one page per preview.
  Android APIs use browser shims. The compiler records its reason when it stubs a body or prunes source.
  Choose a screen beside **Light | Dark** to reflow the board. Device, font scale and language apply across pages
  in Design and Dev. Share includes those settings.
- **Verify**: headless Chrome renders each preview at its reference density. The CLI compares the displayed
  Skia frame with the JVM render.
- **Diff**: snapshot a render as a baseline, change code, re-render, and see exactly which previews changed.

```
./mirror fetch jetsnack            # clone the pinned demo app (Jetsnack, from android/compose-samples)
./mirror render jetsnack           # JVM renders → out/jetsnack/render
./mirror render jetsnack --text    # also record the JVM's text layouts
./mirror serve jetsnack            # keep Android loaded; re-render what each saved change touches
./mirror update jetsnack           # rebuild affected previews and publish the board
./mirror live jetsnack             # Kotlin/Wasm build → out/jetsnack/live/dist
./mirror live jetsnack --why       # JVM coverage and pruning causes → out/jetsnack/live/coverage.json
./mirror text jetsnack             # replay text layouts against the live build
./mirror verify jetsnack           # live vs JVM pixels → out/jetsnack/verify/verify.md
./mirror board jetsnack --serve    # http://localhost:8737, loopback by default
```

`./mirror snapshot jetsnack main` saves the current render as a baseline. After changing code and rendering again,
`./mirror diff jetsnack main` lists added, removed and changed previews and writes highlighted diff images.
`./mirror verify <app> --no-images` runs the same comparisons and saves only the JSON and Markdown reports.
Standalone verification uses four Chrome workers by default. Set `--workers 1` to run serially.
Workers reuse a loaded live build for the default raster capture. Older live builds and runs with `--query`
use a fresh page for each preview. Use `--fresh-page` to request that path on a current build.
Batch renders capture each preview twice in fresh activities. When the JVM pixels or dimensions change, `mirror verify`
reports the preview as `nondeterministic` and includes the comparison against the first capture for inspection.
Use `--repeat-reference` with an independent `mirror render --output` of the same source and settings to check values
initialized once per JVM, including randomly generated preview parameters.
Use `./mirror render <app> --output out/<app>/render-next` to stage a new reference. Pass
`--reference out/<app>/render-next` to both `mirror live` and `mirror verify` so the browser registry and
the pixel comparison use the same preview variants.

## Requirements

- JDK 21. `JAVA_HOME` is used if set, then `/usr/libexec/java_home -v 21`, then Gradle's toolchain cache.
- The Android SDK (`ANDROID_HOME`, or `~/Library/Android/sdk`) with the app's compile SDK platform installed.
- Go 1.26+ for the board server. See [board/README.md](board/README.md) for multi-board hosting, tests and protocol generation.
- Chrome or Chromium for `verify`. Set `MIRROR_CHROME` to point at it if it isn't in a standard place.
- Node.js for building the replay runtime, packing recordings, and precompressing the static site.

`./mirror` runs the Kotlin/JVM CLI in `cli/`. The launcher builds its distribution with `cli/gradlew installDist`
on first use and after CLI sources or build files change. Subsequent invocations launch the installed CLI directly.
Rendering uses the app's Gradle wrapper and live builds use `live/gradlew`. Set `MIRROR_GRADLE_PREFIX=buildq`
or the name of another wrapper script to route Gradle runs through it.

### Upgrading to Mirror

The old `./canvas` command still launches Mirror. Use `~/.config/mirror/env` for machine settings.
Existing `CANVAS_*` settings remain available as fallbacks for their `MIRROR_*` equivalents. Existing installations
continue using `~/.design-canvas/comments.db` until a database exists at `~/.mirror/comments.db`.
Rebuild live previews and boards to pick up the new name.

## Adding an app

Create `apps/<name>.json`:

```json
{
  "name": "jetnews", "title": "JetNews",
  "root": "demo/compose-samples/JetNews",
  "fetch": {"git": "https://github.com/android/compose-samples.git", "commit": "…", "sparse": ["JetNews"], "into": "demo/compose-samples"},
  "modules": [":app"],
  "packages": ["com.example.jetnews"],
  "live": {
    "include": ["com/example/jetnews/**"],
    "exclude": ["**/MainActivity.kt", "**/glance/**"]
  }
}
```

- `root` is a checkout of the app; `fetch` is optional and only used by `mirror fetch`.
- Omit `modules` to discover Android application modules as schemes. Set it to select explicit
  application modules in board order. Library entries retain an explicit preview selection and are
  assigned to their dependent schemes when the project has several selected apps. A selection that
  consists entirely of libraries still builds one board.
- `mirror schemes <app>` lists the schemes. `render`, `live`, `update`, `board` and `verify` process
  all selected schemes by default. `--scheme :module` selects one Gradle application module.
  Long-running render workers and commands with a single staging path default to the first scheme.
- `render.variants` can select a specific variant per module, such as `{":app": "FdroidDebug"}`.
- Set `render.useDefaultApplication` when Android's base application should host previews without running app startup.
- `render.excludeReceivers` accepts fully qualified manifest receiver names that should stay inactive in previews.
- `moduleDirectories` maps Gradle project paths to checkout-relative directories when the build overrides `projectDir`.
- `renderVariant` selects the variant for reference rendering and serving. It defaults to `Debug`.
- `previewTheme` sets an Android resource style on the preview host when composables read app theme attributes.
- `renderTestSourceExcludes` lists test-source globs to omit from the preview build when unrelated tests cannot compile.
- `packages` limits the preview scan.
- `render.testDependencies` adds Maven coordinates to the selected modules' preview test classpaths. This can
  supply resources from a dependency that the application would normally add when assembling a library module.
- `render.testCompileVersions` pins dependency coordinates on the preview test compile classpath for older compilers.
- `render.previewScanner` selects a scanner version compatible with the app's Compose runtime.
- `render.gradleProperties` passes app-specific Gradle project properties to the app wrapper during `render` and
  `serve`. For example, `"render": {"gradleProperties": {"kotlin.incremental": false}}` passes
  `-Pkotlin.incremental=false`. `render.maxWorkers` sets the wrapper's `--max-workers` limit.
- `localMavenRepositories` lists local Maven repository paths relative to `MIRROR_DATA` and their exact
  `group:artifact:version` coordinates. The renderer and both live Gradle builds resolve those versions
  exclusively from the listed repository through Gradle's settings-level dependency repositories.
- `render.gradleArgs` passes options such as `--max-workers=2` to the app's JVM render Gradle invocations.
- `render.applications` maps Gradle project paths to fully qualified Android application classes for Robolectric to
  use in preview tests.
- `variants` maps module paths to Gradle task variant names such as `DemoDebug`.
  `render.variants` takes precedence for the same module. The default is `Debug`.
- `isolatedApplication` lists modules whose JVM previews use the default Android application with the test APK's resources. Use this for previews that render independently of the app's startup code.
- `live.include` and `live.exclude` filter the Kotlin files copied from each Gradle source directory. The browser
  build follows the preview modules' compile dependencies and uses their Gradle namespaces and Android resource
  sets. Set `render.variants` to a map from Gradle module paths to variant names such as
  `{":app": "FullDebug"}`. Modules default to `Debug`. Use `render.sourceSets` to add source paths for
  JVM source links, for example `{":app": ["full"]}`. Live uses the recorded render variant and accepts
  `live.variants` as an override for older renders.
  `mirror live --fresh` refreshes the cached module graph and starts pruning from scratch.
- Set `render.lenientDependencyLocks` when a preview module's Gradle locks reject dependencies
  added by the JVM harness. This selects Gradle's lenient lock mode for that module during a render.
- `render.testRuntimeVersions` can pin exact `group:artifact:version` coordinates on the JVM
  unit-test runtime classpaths used by the renderer to resolve a harness compatibility issue.
- `render.googleServicesJson` maps Gradle module paths to Google Services fixtures in the app checkout.
  The renderer passes those files to the Google Services plugin. Include the fixture in any sparse checkout.

The app's own build is never modified: the renderer is injected with a Gradle init
script (`render/init.gradle`) that adds Robolectric, ComposablePreviewScanner and the harness to unit tests of the
listed modules, at versions aligned to the app's own Compose.

### Bitwarden SDK

Bitwarden's pinned Android SDK is hosted on GitHub Packages. The benchmark uses a local Maven copy
under `$MIRROR_DATA/deps/bitwarden-sdk/maven`. To build it, set `MIRROR_DATA`, `JAVA_HOME` (JDK 21),
and `ANDROID_HOME` (API 37), and install Rust using rustup and authenticate `gh`.

```sh
tools/rebuild-bitwarden-sdk
./mirror fetch bitwarden
tools/slot ./mirror render bitwarden --text --shards 2
tools/slot ./mirror live bitwarden
```

The rebuild uses the four Android binaries from [Bitwarden's SDK CI run](https://github.com/bitwarden/sdk-internal/actions/runs/48261659536)
and regenerates the UniFFI Kotlin bindings from that run's source commit. The script checks each binary's
SHA-256 before publishing to the local repository. It also accepts a Maven directory for a separate rebuild.

## How it fits together

```
app source ──► render/init.gradle + harness ──► out/<app>/render/{shots,thumbs,micro,trees}, index.json, tokens.json
         │                                                                │
         └──► cli/ (live) ──────► live/ (Kotlin/Wasm + CMP) ──► out/<app>/live/dist ──┐
                                                                         │              │
                                                        cli/ (verify) ◄┘              │
                                                        cli/ (board) ─► out/<app>/board ◄┘ ─► board/server (Go)
```

### Render (`render/`)

- Preview ids are `<file class>.<function>`, plus `.N` for repeated configs. They're stable, so the board, comments,
  live pages and diffs all key off them.
- Each preview's tree records:
  - the unmerged semantics nodes, with text style and the theme token the style or color came from;
  - the composable call sites that belong to the app, with source file and line;
  - every theme token object found in the composition (any object with three or more `Color` or `TextStyle`
    getters, so custom design systems like `JetsnackColors` are picked up, not just Material).
- A preview that throws is recorded with the root cause instead of an image.

### Serve (`render/serve/.../Serve.kt`, `cli/`)

`mirror serve` can keep a Robolectric worker for each render module. Gradle writes each worker's test JVM setup
with `mirrorServeSpec`, and the worker runs separately so Gradle can recompile. For a body edit within a preview
module, the service reloads that module's code and rerenders affected previews. Changes to resources, preview
discovery, or code shared across modules can require a fresh sandbox.

`mirror update <app>` hashes the app inputs and stages the JVM output for affected previews before it builds live
Wasm and publishes the board. It follows source references and recorded Compose calls. Edits that may change the
preview catalog or resources it cannot trace cause a full JVM render. `--watch` repeats this process while keeping
eligible render workers warm. `--check` builds an independent reference and compares preview IDs, live IDs, PNG
bytes and trees, excluding each tree's elapsed render time. Development Wasm is the default. Use `--release` for
the smaller optimized build when the extra linking and optimization time is acceptable. `--prepare` leaves a
successful JVM and live build ready for publication by the next `mirror update`.

Served renders are byte-identical to batch renders. Measured on an M1 Max:

| Change | Previews re-rendered | Save to pixels |
|---|---|---|
| Jetsnack `Button.kt` | 12 | 2.0–3.1 s |
| Jetsnack `Theme.kt` | 50 | 4.3 s |
| JetNews `PostCardYourNetwork.kt` | 6 | 3.7 s |
| JetNews `Theme.kt` | 49 | 6.0–8.5 s |

Startup took 5–9 s with an existing render in those measurements. `mirror serve` can build a missing JVM catalog
and refresh it during a session. Use `mirror update --watch` to publish new board generations as edits arrive.
Reloading an open board selects the latest published generation.

### Live (`live/`, `cli/`)

`mirror live` copies the included sources to `out/<app>/live/src` and compiles them against Compose Multiplatform
1.13 for Wasm, with:

- **Shims** (`live/src/wasmJsMain/kotlin/shims`) for the Android APIs that preview code commonly touches:
  - `R` and `stringResource`/`pluralStringResource`/`painterResource`/`colorResource`/`dimensionResource`, backed by
    the app's real `res/`, exported with night and locale variants;
  - `Font(R.font.x)`;
  - `Configuration`, `Context` (its `startActivity` only logs), `Intent`, `Uri`, `Log`, `Toast`, `LocalContext`,
    `LocalConfiguration`;
  - the `@Preview` family;
  - the Android-only `androidx.annotation` members;
  - `ConfigurationCompat`, `BackHandler`;
  - Coil's `AsyncImage`;
  - `runBlocking`, which runs undispatched and fails loudly if the block really suspends;
  - small `java.*` pieces (`Locale`, `NumberFormat`, `UUID`, `BigDecimal`).
- **Compat** (`mirror.compat`): JVM-only idioms on multiplatform types (`String.format`, `uppercase(Locale)`,
  `Dispatchers.IO`, `PlatformTextStyle(includeFontPadding)`, `Bundle`-style getters on `SavedState`). It's
  star-imported into every copied file on the `package` line, so line numbers never move and the app's own
  declarations always win.
- **Same-line rewrites** for the few idioms whose multiplatform spelling differs: a hand-written
  `ViewModelProvider.Factory.create(Class<T>)` becomes `create(KClass<T>, CreationExtras)`, Compose's
  `Locale.platformLocale` becomes a `java.util.Locale`, and Java statics on shimmed classes become companion members.
- **Android graphics.** `dynamicLightColorScheme` and `dynamicDarkColorScheme` use the Android 17 system colors
  from the reference runtime. The block-based `Modifier.blur` runs Compose Android's progressive blur shaders
  through Skia image filters.
- **Generated pieces.** Dependencies (Material, icons, navigation, navigation3,
  Material 3 adaptive, window, lifecycle, kotlinx collections and datetime) are added when the copied imports need them.
- **Automatic source recovery.** The build maps compiler errors back to the source and retries with the following changes.
  - an unresolved annotation is stripped;
  - an unresolved import is dropped;
  - a failing body with a known signature can be replaced by a stub. A Unit-returning composable draws a labeled
    placeholder and honors the caller's `modifier`. Other stubs throw with the original compiler diagnostic;
  - a failing class or object member is dropped when its containing declaration can stand on its own.
    Other errors drop the enclosing top-level declaration. Overloads are tracked separately.

  Source rewrites preserve line numbers, so errors and stack traces still point at the original files. Every
  decision and its compiler message lands in `out/<app>/live/prune.json`, and the board shows the root cause chain
  for any preview that isn't live.
  `mirror live <app> --why` reports how many previews with JVM images are registered live and groups dropped
  declarations, stubbed bodies and missing previews by package or library. The JSON report breaks down each group's root
  symbols and includes diagnostic chains for stubs and missing previews when the source and compiler messages identify them.
  When a build contains composable stubs, Chrome checks which declared frames actually display placeholders.
  `coverage.json` lists their IDs under `partial`. The board's inspector reports the reason and bounds for each placeholder.
  Use `--fresh --why` to rerun pruning before reporting.
- **Preview registry.** Preview annotations, multipreview annotation classes included, are read from source, and
  their arguments are evaluated (including `Configuration.UI_MODE_NIGHT_YES or …`). Each is matched to the JVM
  render's id and configuration, so a board tile opens its exact live twin. Generated callers stay in the preview's
  source file and use private functions and parameter providers with their original visibility.
- **Android fidelity in the host.**
  - The frame and screen size mirror the JVM render's, tablets and `spec:` devices included, and the canvas is
    cleared to transparent, since skiko clears to white.
  - Text uses Android's rasterization defaults instead of the browser host's. Android 14's non-linear font scaling,
    including its line-height rule, is applied inside the text backend. Without these, large-font previews differed
    by up to 44%.
  - `LineBreak.Heading` and `LineBreak.Paragraph` get Android's line breaks. Skia Paragraph only breaks greedily, so
    the text backend runs Minikin's optimal breaker (balanced or high quality) and turns the chosen spaces into
    newlines. That's the same length, so offsets and spans don't move. A paragraph whose optimum breaks beside a dash
    keeps Skia's breaks.
  - Fallback fonts are Android's Roboto, plus Noto Color Emoji when the app's sources or strings contain emoji, all
    taken from Robolectric's runtime so both sides use the same files.

The live page is `index.html?id=<preview id>`, with optional `theme=light|dark`, `w=`/`h=` (screen in dp; a host
can send a `{type: "screen", w, h}` message to resize without reloading), `inspection=0` (behave like the running
app), `images=direct|proxy|off` (use CORS, the board proxy or Studio behaviour), and `clock=<ms>`
(see below). Without an id it lists every live preview.

**Deterministic animation time.** The verifier opens pages with `clock=1000`. The JVM, standalone browser capture
and board all lay out the preview at 0 ms so effects created during layout can receive the first Compose frame at
16 ms. They advance in 16 ms steps through the first frame at or after the requested time. At 1,008 ms, an
animation that started on the first frame has run for 992 ms. The browser schedules coroutine delays on the same
virtual clock and can process several Compose frames per browser repaint.

**Deterministic preview randomness.** Each JVM and browser capture starts a fresh Kotlin `Random(0)`
(XorWow) stream for the app's `kotlin.random.Random.Default` calls. The JVM agent scopes the delegate to the
packages in the app manifest. The browser's live build redirects Kotlin default random references to that stream
when the capture clock is enabled. Interact mode uses Kotlin's ordinary random source. Explicitly seeded generators
keep their own seed.

### Board (`board/`, `cli/`)

- Build the browser previews with `mirror live <app>`, then build or serve the board with `mirror board <app>`.
  Choose a page and inspect its frames in [Pages and Layers](board/README.md#navigating-the-board).
- `mirror board` builds the production WASM and records settled previews in headless Chrome. `--development`
  uses the distribution from `mirror live` for debugging. Run builds through `tools/slot` on a shared machine.
  A fresh browser checks each packed picture against an independent settled draw. A size or pixel difference
  routes that preview to live composition. The manifest lists the reasons in `recordingFallbacks` and keeps
  preview errors in `recordingErrors`.
- The canvas fetches visible Skia pictures first. A worker decodes and paints them while the UI handles input.
  Picture packs share font and image data and are cached by build in IndexedDB. Compose and the Android line-break and hyphenation
  dictionaries load on demand for an interactive frame or a required live fallback. At 1× the board uses the verifier’s raster backend
  for matching edge coverage. Zoomed-out views open on raster unless a picture requires the GPU.
  Failed previews show their error in the tile.
- Interact and Inspect load remote Coil models through the [board proxy](board/README.md#real-images).
  Static hosts need a route for `/img`. Both verification paths keep network images off.
- To show Live, JVM and Diff, open [developer parity mode](board/README.md#developer-parity-checks)
  with `?dev=parity` before the page hash.
- **Interact** sends input to the app. **Inspect** selects the visible element under the pointer.
  Press **Shift+D** to switch modes or **I** to inspect. The [inspector](board/README.md#interact-and-inspect)
  shows pinned source excerpts, design tokens, accessibility checks and usage across previews.
- Run `mirror verify <app> --board --threshold 0.5` to check the current publication's saved pictures and stills
  against the corresponding JVM renders. The threshold is a percentage of pixels that differ by more than 8/255
  in any channel. The JSON and Markdown reports are in `out/<app>/verify-board`.
- Run `mirror verify <app> --fresh-board` to build or refresh the board and compare fresh raster and GPU replay
  with the direct settled draw. Add `--development` to use the development build.
- Serve `.wasm` as `application/wasm` for streaming compilation. Negotiate `.br` and `.gz` sidecars using
  `Accept-Encoding` and set `Vary: Accept-Encoding`. Keep the original MIME type on encoded responses and set
  `Content-Encoding` and the encoded byte length. Cache content-hashed paths for a year with `immutable`, and
  revalidate the manifest, HTML and other mutable paths. Serve picture packs and their shared data as binary files.
- The server speaks Connect from plain JS (unary JSON plus the enveloped server stream) and stores comments in
  `~/.mirror/comments.db`.
- Comments are pinned to a preview and a point within it. A comment made on an older render of that preview is
  flagged when the preview has changed since.
- Use `Shift+1` to fit the page and `Shift+2` to fit the selection. Other keys include `F` fit, `0` reset, `D` light/dark, `C` comment, `/` search, `1` 100%, `+`/`-` zoom, `Space`-drag pan.
- Choose **As declared**, **Small**, **Phone**, **Foldable** or **Tablet** in the top bar.
  Frame edges send gestures to the app. Use **Design** to interact with a preview.
  In the full `JetsnackApp`, tapping a snack opens its detail screen.

## Results on the demo apps

Both apps are from android/compose-samples @ `924e1b5`.

**Jetsnack**
- **Render:** 56 previews.
  - 6 fail on the JVM: the `HomePreview` and `CartPreview` variants. `DestinationBar` throws
    `IllegalStateException: No shared element scope` when `LocalSharedTransitionScope` is absent, and only the
    app's `SharedTransitionLayout` provides it. So these previews fail wherever they're rendered in isolation.
  - Re-rendering unchanged code reproduces every image byte for byte (`mirror diff` against a baseline: 0 of 56
    differ).
- **Live:** all 56 run in the browser, with nothing pruned. That includes the whole `JetsnackApp`, which can be
  navigated in App mode.
- **Verify** (50 previews with a JVM image): 7 match (≤ 0.5% of pixels differ), 19 are close (≤ 3%) and 24 differ.
  The mean is 3.1%, and 39 of 50 come out the same size to the pixel. The remaining differences, as seen in the
  diff images:
  - **Glyph rasterization.** Text antialiasing differs between Android's Skia/Minikin and the web's Skia
    Paragraph. On text-heavy previews this is most of the difference, and it can widen a run of text by 1 dp.
  - **Line pitch.** Lines with an explicit `lineHeight` come out 1 px taller per line in the browser. Skia
    Paragraph's `applyRoundingHack` is on, and CMP doesn't expose it. Long text blocks drift accordingly.
  - **Gradients and thin strokes.** Antialiased 1–2 px vector strokes (the gradient-tinted icon buttons) and
    gradient banding land on different pixels.

  Nothing in those categories changes layout beyond the 1 dp text width and the line pitch noted above.

**JetNews** (Material 3 with dynamic color, navigation3, adaptive layouts, tablet and custom-size previews)
- **Render:** 49 previews, none failing.
- **Live:** all 49 run in the browser. 13 declarations (and the imports only they used) were pruned, all app-shell plumbing with no preview
  depending on them:
  - deep-link parsing built on `java.io.Serializable`;
  - back-stack persistence through navigation3's `NavKeySerializer`;
  - an `Activity` intent hook;
  - `JetnewsApp`, which uses that back stack.
- **Verify:** 20 match, 18 are close and 11 differ. The mean is 1.8%, and all 49 are the same size to the pixel,
  tablets included. The largest differences (about 9%) are the home drawer screens:
  - one title whose Android break falls before an em dash;
  - a search field about 1.5 dp taller live, which shifts everything below it.

Getting here from the first JetNews build (0 live) took only platform-level fixes, none JetNews-specific: dynamic
color, `Dispatchers.IO`, `Intent`/`Uri`/`Log`/`Toast`, the `ViewModelProvider.Factory` rewrite, the navigation3 /
adaptive / window dependencies, device screen sizes, optimal line breaking and the emoji font.

## Limits

- Stateless previews show fixed state. Code that needs unsupported Android APIs can fail during composition or
  interaction. The compiler diagnostic identifies the missing dependency.
- Network images are limited to 10 MiB. Unreachable, unsupported or blocked images follow Coil's error path.
  Preview code that supplies only a local placeholder has no URL for Coil to load.
- Fonts: app fonts are loaded from `res/font`. Anything else falls back to Android's Roboto (and Noto Color Emoji),
  taken from Robolectric's runtime so both sides use the same files. The emoji font is 9 MB, so it's only added for
  apps that use emoji.
- Renders are at xhdpi and API 37. A preview's `widthDp`/`heightDp`/`device` are honored; resources are chosen for
  the default 411×891 dp phone (`land`, `large`, `sw600dp`… are filtered out), and the board settings affect only the browser.
  JVM references and verification use each declaration.
- Line breaks that Android would place inside dashed words can't be forced in the browser, so those paragraphs keep
  Skia's greedy breaks.
- Glance widget previews (`androidx.glance.preview.Preview`) aren't Compose UI and are skipped.
