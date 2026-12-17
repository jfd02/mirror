# Mirror multiplayer board

Build with `./mirror live jetsnack`, then `./mirror board jetsnack --serve`. Open
[the board](http://127.0.0.1:8737/). Choose your initials to rename yourself, a
peer's initials to jump, or the people count to see everyone and follow someone.
Esc or a local drag or scroll stops following. Press C and click to add a comment.

Use a full JVM render from the same checkout as the live build. The registry
reads parameterized preview variants from the render index. A partial or
outdated index can omit variants even when the source compiles. When the
count looks low, check the method and its `previewIndex` entries in
`out/<app>/render/index.json` alongside `out/<app>/live/prune.json`.
The `unindexedProviders` list in `out/<app>/live/coverage.json` identifies
source configurations limited to the first provider value.
Refresh the render before building live and packaging the board. To test a
fresh index separately, use `./mirror render <app> --output <directory>`
and `./mirror live <app> --reference <directory>`.

## Features

Open `/<app>/` for **All**, or choose a feature on the left. For example,
`/nowinandroid/#/for-you` opens For You. The top-left button hides the sidebar.
Press **/** to search by feature, preview name or function, **↑/↓** to move and
**Enter** to open the highlighted result. Preview results on All keep the full
canvas. Back, Forward and Copy link retain the selected page.

The tools at the bottom centre switch between Interact, Inspect and Comment,
with each tool's name and shortcut shown on hover. Zoom with the wheel, a
pinch or the keys in the shortcut sheet. There is no on-screen zoom control.
Scroll pans in any direction, and Shift with a mouse wheel pans sideways.
Double-click a section's title to zoom to it. Each notch of a mouse
wheel with Ctrl or ⌘ zooms by at most 25%. Zooming out stops at a quarter of
the page's fit. When no frame is in view, **Back to frames** fits the page.
In Interact, the frame under the pointer gets an outline. Its name appears
above it while frame names are too small to show.

The canvas fills the window up to the sidebar, which shares its grey. Two
groups float along the top: preview settings on the left, and Comments,
people and help on the right. Comments opens as a card below them. In
Inspect, the inspector is docked at the right edge for as long as Inspect
is on, and the canvas ends at its left edge. Until you select something it
says what selecting shows. A section shows only its component's name, as
plain text on its tint. A frame's label shows only what sets it apart from
the others in its section: `CartSaveEnabledPreview` under Cart reads
"Save enabled", and a section's only frame has no label. Inspect and Layers
keep the full names. Click a section name or a frame label to select it and
open every layer under it in Layers. A selection gets a thin outline with
corner handles. When a running frame outgrows its tile, such as a dialog
that fills the device once the keyboard opens, its section grows around it
until the frame is restored. Fits leave room for the floating controls.
While you follow someone, a pill above the tools shows their colour and
name. Click it or press **Esc** to stop.

Light and dark variants share one frame and one Layers row.
Peer initials show each person's page. Follow tracks their page, frame, settings and camera. Tile
threads appear in their feature and All. Background pins stay on the page
where they were created because each page has its own coordinates. A thread
pinned to either ID of a pair stays on the same frame. Comments and replies
record the active theme and show it when it differs from the current one.

### Review on a shared board

Press **C** or click the speech bubble, then click a frame. For a keyboard
placement, select a frame in Layers and press **C**, **Enter** to pin its
centre. Without a selection, Enter uses the centre of the viewport. Press
**Ctrl/⌘ + Enter** to send. **Esc** dismisses suggestions, an edit or the
thread. Use **@** and a name to find people who have joined this board.
Choose a suggestion with the arrow keys and Enter or Tab. Messages support
**bold**, *italic* and inline code with double stars, single stars and backticks.

Open **Comments** to see threads on this page. The blue count shows unread
threads. Opening a thread clears its badge for your identity. **Mine** includes
threads you started, replied to or were mentioned in. Choose a row to zoom
to its pin. Anyone on the board can reply, react, resolve or reopen. Authors
can edit and delete their own messages. Deleting the first message removes
the thread and its replies. Use **Copy link** in the thread header to share
its page, preview theme, Interact or Inspect mode, device, font scale, language
and zoom. These links also use the server’s configured share origin.

Pins store a point in the smallest recorded element under the click.
The path follows composable names and occurrence among like-named siblings,
then the semantic kind and occurrence within its containing call. If a newer
recording has that path, the pin moves with its bounds. Device, language and
font changes can move the target even when the recording is unchanged. The
viewer measures the new layout for visible pins and matches labeled elements
by kind, label and occurrence, using placement order for translated text.
The open thread follows its pin. Missing targets and anonymous containers
use the fractional position on the frame. Taps and scrolling inside the
app remain local. Older pins without an anchor keep their original dp offsets.

SQLite upgrades existing databases on open. A board keeps the public IDs,
display names and colours of past visitors for mentions, including offline
people. Only the same identity receives its read positions. Deploy the
updated server and board together.

### Interact and Inspect

Use the tools at the bottom of the canvas or **Shift+D**. Interact is the default.
**I** opens Inspect. Drag the left edge of Inspect or Comments to resize
the panel. Press **?** or use the help button for all shortcuts, including
those in Compare. Use a frame or dismiss the first-use hint to hide it
permanently in this browser.
The browser remembers the choice. A link such as
`/jetsnack/?mode=inspect#/components` takes precedence. Collaborators share
cursors and selection. Each viewer's taps and running previews stay local.

**Interact** sends presses, touch drags and typing to the preview. Hover
prepares the composition while the recording stays visible. If the first
gesture arrives early, the frame queues it until the composition draws.
Only the preview's own callbacks run. A button with an empty callback
may show just its pressed state. Dragging inside a preview, including at its edges, sends touch input. **↺** restores the original state.

Tap an editable field in a live phone or tablet to show the on-screen
keyboard. Keys and hardware typing share the field's Compose input session.
Escape dismisses the keyboard and returns focus to the board. Android Back
hides the keyboard while keeping the field ready for hardware typing.
Tap the field again to reopen the keyboard.
The standalone live page uses the same keyboard. Inspect, recordings and
verification never display it.

The keyboard stays inside the frame. A system-UI or device preview, a frame
filling its screen, or a frame at least 320 × 480 dp in either orientation
counts as a window. Both sides must be at least 240 dp. Smaller components
keep hardware typing and zero IME insets so the keyboard cannot cover a
whole input row or overlap another tile. Resizing re-evaluates this rule.

Each page keeps the three most recently touched frames in one shared app
runtime, plus one speculative hover scene. A fourth touch on a different
frame disposes the least recently touched scene. Its recording remains
underneath. Switching pages or themes clears the pool.

**Inspect** highlights the visible element under the pointer. Click to select
it. Press **Esc** or **Shift+Enter** for the parent and **Enter** for the first
visible child. With focus in Layers, Enter still zooms. Hold **Alt** to see
distances to the selected element or its enclosing layout. The inspector
shows only the selected element's text and semantics. The line underneath
its source opens the clickable group that reads it aloud.

The source links open GitHub at the board revision. Copy a path and line
or the highlighted Kotlin. Expand **Definition** for a resolved app declaration.
The **Used in** count covers distinct preview declarations on all pages.
Expand it to outline the matching frames on this page and jump to any use.
The inspector also shows theme matches, hardcoded colors, typography,
available spacing and shape tokens, touch size, missing image descriptions
and text contrast when a solid background is known.

New URLs use `mode=inspect` or `mode=interact`. Older board links still work.
A touched frame pauses on its current screen. For that local state, Inspect reads the
measured layout bounds and semantics directly from Compose. Return to
Interact to resume or use **↺** there to restore the original call tree.
Copy link includes the page, selected frame and recorded element when
available. A link to a local session opens the initial frame.

### Device, font scale and language

The controls beside **Light | Dark** apply to every page in both modes.
Use Tab to focus a menu, Enter to open, arrows or Home and End to move,
Enter to choose and Esc to dismiss. **D** still switches theme.
The browser remembers each choice. Opening a link takes precedence.
For example, `/jetsnack/?device=tablet&theme=dark&fontScale=1.5&locale=ar-XB#/app`
opens the App page on a dark tablet with larger text and right-to-left layout.

| Device | Screen in dp |
| --- | --- |
| As declared | Each preview's original configuration |
| Small | 360 × 800 |
| Phone | 411 × 891 |
| Foldable | 673 × 841 |
| Tablet | 1280 × 800 |

A preset changes the screen, orientation and available window size.
Each explicit width or height still constrains that axis. Wrapping components
measure within the new screen. A preview that cannot run or whose picture
failed validation keeps the original size and shows a size badge.
The board keeps the selected frame's top left in place at the same zoom.
Without a selection it uses the pointer's frame, then the nearest centre.
A progress ring indicates that the old viewport is still on screen while
the replacement is prepared. Touched scenes keep their composition.

At 1.0× and the declared locale, the build uses the annotated font scales and
locales. It checks device pictures against fresh draws, reuses matching screens
and shares assets across feature, theme and device packs. Each page's manifest
contains its shelf layouts. Picture indexes in `devices/` load on demand.
Network images still require the proxy. Verification uses the declared settings.

For an older board, rebuild its live distribution with `./mirror live <app>`
before `./mirror board <app>` so the runtime understands text overrides.
Choose 1.3×, 1.5× or 2.0× to override font scale. The language menu includes
translations found in the app's resource tables and two pseudo-locales.
**en-XA** accents and lengthens resource strings. **ar-XB** uses right-to-left
layout and bidirectional marks. Hard-coded text stays as written.
These combinations compose visible previews and a small nearby margin on demand.
Their shelves reserve the maximum constraints of wrapping components, so
translated text can grow without moving neighbours. For large boards start
on a feature or zoom in before switching.

### Live rendering and timing

All live Interact frames share one WebGL 2 context and one Skia DirectContext
across pages. Each scene presents its last bitmap while the shared offscreen
canvas draws another scene. On a recorded board, the browser compiles Skiko during download.
A module worker decodes and draws the visible pictures in its own heap.
Browsers without worker support use the same renderer on the main thread.
After the first viewport paints and picture downloads finish, the board
loads Compose and its text data during idle time. A hover, tap or required
fallback can request it sooner. A single large frame uses the hover slot
to prepare its composition. Loading keeps the recording on screen, with a
press indicator at the touch point until the live frame paints. Idle
callbacks warm the GPU program cache from visible recordings.

With the multi-board server running, use
`BASE=http://127.0.0.1:8737 node board/test/first-tap.cjs` to check the
first response, live surface and destination on a cold local connection
and at 50 Mbps with 40 ms latency. The test taps immediately after replay
and three seconds from navigation in separate browser contexts.

On a shader cache miss, the Interact renderer batches linking, then polls
`KHR_parallel_shader_compile` once per animation frame where available.
Otherwise it waits for a GL fence. It checks the real link status before
drawing or publishing, logs failures and returns the affected frame to its
recording. Other scenes keep their state and can resume on the raster path.

The backing buffer
follows the on-screen size times the device pixel ratio, up to 4096 pixels
per side. During zoom the browser scales the previous frame. The scene
redraws at the settled scale after 100 ms. Browsers without WebGL 2, OffscreenCanvas or
bitmap presentation use a raster surface. Recording and verification keep their capture density
and deterministic clock.

Coil resolves the layout size in physical pixels before decoding a bitmap
resource or proxy response. Its worker resizes the encoded image once.
The memory cache keeps the thumbnail and detail sizes separate.

Run `BASE=http://localhost:8737 node board/test/smooth.cjs jetsnack`
against the multi-board server with Playwright installed. Omit the app
name to include Now in Android. The check logs animation intervals, long
tasks, decoded sizes and draw counts under `out/logs`. Timing thresholds
apply on hardware GPUs. Software renderers still run the functional checks.
Run `node board/test/shaders.cjs` with the same BASE to test idle warmup,
context reuse across pages and recovery from a shader failure.

### Navigating the board

Each app has its own URL, such as `/jetsnack/`. The title in the top-left
corner opens a menu only when the app has more than one version, with
**Compare versions** and the list of versions. Drag the panel edge
to resize it from its 280 px default between 200 and 420 px. Pages grows
with its rows up to 40% of the panel. Drag the divider to change that split.
Layer names take priority. Up to two whole pills show differences within
a section. The shortest distinguishing prefix of the variant tags wins.
A stable number breaks ties in otherwise identical metadata. If an essential
tag cannot fit, the number leads the frame name so it survives truncation.
Hover the row for the full variant description.
**⌘\\** or **Ctrl+\\** toggles the panel. The board and panel follow the OS.
The **Light/Dark** switch and **D** set the theme for the whole canvas.
The browser remembers the last choice. An explicit theme in a link such
as `/jetsnack/?theme=dark#/components` takes precedence. Copy link
includes it. Switching preserves the camera and frame positions.

* Within a function, pair light and dark declarations with the same sample
  index, font scale, device, locale, size settings, background, system UI,
  wallpaper, API, non-night UI mode and non-theme name and group. Strip
  day, night, light, dark and default wording when comparing annotation
  labels. Repeated declarations pair in deterministic ID order.
* Layout reserves the maximum width and height of both declarations. Both
  IDs remain in the manifest for independent verification. Layers and the
  inspector use the selected declaration's tree.
* For a single declaration, the build records the opposite theme with the
  same registry entry and the requested night flag. A failed replay check
  falls back to composition in the browser. If the entry is
  unavailable, has a recording error or fails in the alternate theme, the
  original remains visible with a **light only** or **dark only** badge.
  A preview with no usable image or scene keeps its error tile.

Open `/<app>/#/<feature>/<url-encoded preview id>` to select and fit a frame.
**Copy link** in the inspector gives the full address, on the server's
configured share origin so it opens on other computers. A page opens at fit,
or on its first section if the whole page would need less than 11% zoom.
In Inspect, double-click a frame to zoom. Click a header to select its section and press
**Esc** to step out. **Shift+1** fits everything and **Shift+2** fits the
selection. **1** restores 100% and **+** / **−** zoom. Pan using the wheel,
a trackpad, a drag on empty canvas or **Space** plus drag anywhere.
Pinch or use **⌘/Ctrl** plus scroll to zoom about the pointer.

Layers follows the current page. Hover to outline, click to inspect, use **↑/↓**
to select, **→/←** to open or close branches and **Enter** to zoom. Clicking
a preview in Inspect reveals its selected element. Only visible rows and a small margin
are mounted. Expansion, inspection or a close-up hover fetches one frame's
recorded tree. A live-only preview may have no JVM tree.

* A section contains one source file, falling back to a class when the file
  is unknown. Functions have separate rows. Within a parameter sample, sort
  by locale, device, size and font scale, then by the first declared theme and ID.
  A provider can generate dozens of different inputs. Continue its row between
  samples after as many whole variant sets as fit in 12 frames. A single
  invocation always stays together, even if it has more than 12 variants.
* The CLI tries 32 shelf widths in source order. Each is the square root of
  the total padded area times a multiplier ranging from 1.25 to 9 in steps of
  0.25. Choose the first width giving the best fit in a 16:10 viewport. The layout uses the same 144 dp gutters
  and top-aligned shelves at every window size.
  Eight paired light/dark tints cycle by `(3 × shelf + column) modulo 8`,
  counting from zero. Transparent pixels show the preview plate.
* Live shows a JVM reference for an unavailable live scene when possible.
  Fitting a very large board can pin more pictures than the Wasm heap can
  hold. Below 12% zoom with over 80 live frames in view, the overview uses
  JVM thumbnails for frames with reference atlases and preserves live rendering
  for the rest. Zoom in for
  live pictures and interaction. Each fetched picture pack belongs to a page.
* The frame's call tree keeps recorded parent links and sibling order. A call
  and its only child share a row if their four bounds are identical. Repeat to
  the innermost call and mute the outer names. The inspector keeps the full chain.
* A semantic leaf belongs to its recorded layout owner. Older trees use
  the deepest enclosing call of smallest area. Hidden and clipped layers
  stay in the list. The canvas uses the visible portions in draw order.
  Run a fresh render to capture clipping, placement and z-index.
* Board builds read Kotlin blobs from the configured Git revision. The static
  board includes short source excerpts in `inspect/`. Share it only with
  readers who can see those lines of code. The browser loads a source file's
  index on selection and a component's usage list on expansion.

### How the CLI assigns previews

1. The first matching entry in the optional top-level `features` object of
   `apps/<app>.json` sets the final name. Keys match the entire Gradle path or
   Kotlin package, case sensitively, with `*` for any sequence and `?` for one
   character, including separators. Overrides leave all other assignments alone.
2. Otherwise combine meaningful module segments, ignoring infrastructure words
   such as `feature`, `impl`, `api`, `core`, `common` and `ui`. Theme, theming and
   design-system modules share **Design system**. The CLI uses the module field
   or the path before `/src/`. Without either, it uses the sole configured module
   or the deepest configured module path present in the package after dropping
   generic suffixes, then falls back to `:app`.
3. For a sole non-design module or `:app`, take the first distinct package segment
   below the common root. Strip the longest configured package prefix and ignore
   generic segments first. Other generic modules split at three branches. A preview
   at the root keeps the module label, e.g. **App** for the whole-app preview.
4. Above 300 previews, subdivide by the same package rule with the parent label
   until no deeper split exists. Named modules with the same label count together.
   Explicit groups and indivisible packages can exceed 300.
5. Class-name prefixes restore word boundaries, so `foryou` with `ForYouScreenKt`
   becomes **For You**. Features sort alphabetically with Design system first,
   then sections sort by source path or class. Name-based URL slugs get a short
   digest for collisions and reserved names.

For example, a team can commit this configuration. The narrower rule goes first.

```json
{
  "features": {
    "com.example.checkout.payment.*": "Payments",
    ":feature:checkout:*": "Checkout"
  }
}
```

The build publishes a compact `features.json` search index and a manifest in
`features/` per page. Each page feeds only its own tiles to replay and Compose.
The build checks recordings once for the app, then copies their command bytes
into one content-addressed pack per feature and theme, including any extra
recordings for single declarations. All reuses those packs. The viewer
fetches only the selected theme. A switch keeps each visible picture until
its replacement has drawn. At overview scale, compact theme atlases use
fresh captures for alternate themes and local image models.
IndexedDB and HTTP caches retain both sets after the first switch. The Wasm app, replay runtime, font and image assets remain shared and
cacheable. Switching pages replaces the renderer iframe while the room stays open.

### Comparing versions

Build the pinned board as usual, then run `./mirror board <app> --ref <ref>`.
The CLI fetches a branch, tag, or pull request from the checkout's origin.
Use `pr/42` or `refs/pull/42/head` for a GitHub pull request. A local commit
ID can be abbreviated. As with a normal app build, use trusted revisions
because the app's Gradle wrapper and build scripts run locally.

Each ref gets a detached worktree and its own render, live distribution
and board under the scheme's `versions/<ref digest>/<commit>/` directory. Rebuilding
a moving branch publishes its new commit after a successful build.
Rebuilding the same ref retries previously excluded declarations against
the current platform libraries. Older commits stay on disk. The original
checkout and pinned board stay in place. The server discovers new versions as
they are published. Use `-out out` for all apps or append
`--serve` to the board command to host this app and its versions.

The primary pin stays at `/<app>/` and the primary version gets `/<app>/@<ref>/`,
with slashes in a ref encoded as `%2F`. Secondary scheme paths append `~<id>/`.
Each has a separate collaboration
room. Open the file menu to switch versions or choose **Compare versions**.
Choose before and after, or use the arrows between them to swap.
Pages and Layers show changed, added and removed frames. The summary
counts the selected page. **Changed only** includes additions and removals.
Use **[** and **]** or **K** and **J** to step through changes. Arrow keys
move within Layers. **D** switches theme. Use the version names above
the captures to open those frames on their boards. **Esc** returns to
the original board.

Comparison pairs frames by shared preview ID, treating a light/dark
pair as one frame. A moved frame appears on its destination page.
The comparison uses captures at rest at the declared size. It uses
resolved drawable images when available on both sides, and a common
declared theme if an alternate is missing. If a preview fails, turn off
**Changed only** and select its **Unavailable** row to read the capture
error beside the other version. **Overlay** blends the two aligned images
at the chosen opacity. **Diff** tints changed pixels pink. The percentage counts
unequal RGBA pixels in the union of the two top-left-aligned rectangles,
including pixels present on just one side. Matching hashes need no
pixel scan. A worker decodes and compares other pairs at native size.

To reproduce the Jetsnack history check from a fetched checkout, run
the following commands and start the multi-board server as described below.

```sh
./mirror live jetsnack
./mirror board jetsnack --development
./mirror board jetsnack --ref 0682504e --development
./mirror board jetsnack --ref cae3dc28 --development
# With the server running
BASE=http://127.0.0.1:8737 node board/test/compare.cjs
```

The pinned board also needs its usual `mirror render jetsnack` output.
Set `SHOTS` to a directory to save the comparison screenshots.

### Copying a static board

Run `./mirror board jetsnack` after building the app. The CLI prepares the
replay loader, Wasm and optional Android text data in the board's own snapshot
and checks them before publishing it. Rebuild after updating render or live
output. The conventional paths under `board/` link to the current snapshot.
Resolve that snapshot once and dereference its links when transferring it.

```sh
mkdir -p export
cp -RL out/jetsnack/board/.current/ export/jetsnack
```

Copy the resulting `export/jetsnack` directory and serve it over HTTP with
`application/wasm` for Wasm and JavaScript MIME types for JS and MJS. Preserve
the relative paths. The board already contains the selected live distribution.
Substituting a different `live/dist` can break the hashed asset URLs.

## Private hosting

The server requires Go 1.26. From the repo root, run the following to host all built boards.

```sh
(cd board/server && go build -o bin/mirror-server ./cmd/mirror-server)
board/server/bin/mirror-server -out out
```

Each `out/<app>/board/manifest.json` registers `/<app>/` for the primary scheme.
Other schemes publish independently to `out/<app>/schemes/<id>/board` and use
`/<app>/~<id>/`. Each route has its own collaboration room. A version adds
`@<escaped-ref>/` after the app segment and before any `~<id>/` segment.
The server discovers newly published apps, schemes and versions while it is running.
Reload to see a new publication. Open tabs continue to use their original snapshot
through the next publication, which keeps the current and previous builds.
Use `-dir out/jetsnack/board` to mount a standalone board at `/`.
GET `/healthz` checks liveness. SIGINT and SIGTERM cancel streams
and drain requests. The default database is `~/.mirror/comments.db` (`-db`). When that file is
absent the server reuses an existing `~/.design-canvas/comments.db` in place.
Keep one writer process per board.

The server selects fresh Brotli or gzip sidecars by `Accept-Encoding` quality,
preferring Brotli on ties. Keep the original files and their sidecars together.
The original media type allows streaming WASM compilation. Content-hashed
scripts, WASM, picture packs and shared assets are immutable for one year.
Browsers revalidate HTML, the board manifest and other mutable files.

### Scheme fields

The root and feature manifests expose `scheme`, the current Gradle application module
path, and `schemes`, the ordered list for the project. `/boards.json` returns one
entry per published board and includes the same two fields alongside `app`, `name`,
`path`, `title`, `ref`, and `commit`. `app` groups all targets in the project and
`name` identifies the board's collaboration room.

| Field | Meaning |
| --- | --- |
| `scheme` | Gradle module path for the current board. Library-only boards use `null`. |
| `schemes[].module` | Gradle module path, such as `:wear`. Compare it with `scheme` to identify the current board. |
| `schemes[].label` | Device label from the merged manifest. Duplicate labels use the module name. |
| `schemes[].path` | Absolute site path to the target board, including the version segment when applicable. |

Show a scheme switch only when `schemes.length > 1`. Library-only boards have an
empty scheme list. Clients can treat absent fields on older exports as an empty list.

### Tailnet access

The default listener is loopback. The server rejects wildcard and public binds.
Keep access restricted to trusted peers through tailnet policy. Anyone who can
reach the service can read the boards and post comments. There is no login.

Use one `-origin` per trusted browser address. Include the scheme and any
non-default port. Omit paths, trailing slashes and wildcards. The first entry
sets the address Copy link uses. The listener IP still works. For a single board the CLI
accepts `./mirror board jetsnack --serve --addr IP:8737 --origin URL`.

For a direct bind, substitute the Mac's tailnet IPv4 address for the example
IP and its MagicDNS name for the example hostname.

```sh
board/server/bin/mirror-server -out out -addr 100.100.1.2:8737 \
  -origin http://studio.example.ts.net:8737 -origin http://studio:8737
```

For [Tailscale Serve](https://tailscale.com/docs/reference/tailscale-cli/serve),
keep the backend on loopback. Start the server and configure the private HTTP
proxy in a separate terminal. Use the browser-facing port in `-origin`.

```sh
board/server/bin/mirror-server -out out -addr 127.0.0.1:9080 \
  -origin http://studio.example.ts.net:8737
tailscale serve --http=8737 http://127.0.0.1:9080
```

Open `http://studio.example.ts.net:8737/jetsnack/` with the configured name.
For a private HTTPS proxy, use `-origin https://studio.example.ts.net`.
Forward the whole site including `/designcanvas.v1.CanvasService/` without
buffering Watch responses. Preserve the external Host or rewrite it to the
listener address. The server checks Origin when present and ignores forwarded
host headers. Keep the service private and leave Funnel disabled.

## Developer parity checks

The default board picks the available preview automatically. To compare
renderers, open `/jetsnack/?dev=parity#/components`. This enables Live, JVM
and Diff in the toolbar. Diff marks differing pixels in magenta. Reload without the query to
return to the default canvas. The developer view uses the same network
policy as the board. For reproducible checks use `./mirror verify jetsnack`
or `./mirror verify jetsnack --fresh-board`. Both disable network images internally.
`./mirror verify jetsnack --board` checks the current publication's saved assets
against the JVM renders and lists the frames above `--threshold` (0.5% by default).

## Real images

Both modes always request network images through the
same-origin server proxy. Recordings with remote image models are composed
again so their images can load. For a packaged drawable model, the build
also records the resolved image for display. Published board verification checks
both the inspection and display recordings. The still comparison covers the saved
PNG and leaves the deferred network photo out of the comparison.

The recorder lists previews that consulted image handling in
`manifest.imageDependent`. The UI skips remote placeholder pictures.
Local drawable models have a resolved display pass. Verification uses
the original inspection pictures with network images off.

The server advertises the proxy with `X-Canvas-Images: proxy` on the manifest. Include `/img` when
forwarding through a reverse proxy. The board sends the full model URL, including its query string,
to this server. Avoid logging query strings if the models include signed URLs. The server fetches
public HTTP(S) images with no viewer credentials. It checks resolved addresses on every hop,
follows up to four redirects and limits the response to 10 MiB in 10 seconds. It checks the media
type and image signature, including the XML root for SVG. SVG is rasterized in a browser image context.
Cacheable responses live in `images/` beside the SQLite database for up to one hour, capped at 256 MiB.
A static export must also route `/img` to the proxy to show remote images.
Without a proxy, the app handles the failed request through its normal image
error path. The browser never retries a refused URL directly.

## Data flow

* The CLI copies native ES modules. The manifest response header
  `X-Design-Canvas: v1` enables collaboration. Plain static hosting makes no RPCs.
  `board.js` owns the camera and WASM bridge. `presence.js` and `comments.js` own
  UI. `collab/` handles Connect JSON framing, session state and sample timing.
* Each tab joins with a private random localStorage key. The server hashes it
  into a stable public author ID. The old public `user_id` is ignored. Old
  comments remain readable, but deletion requires the original private key.
* Watch starts with a snapshot. Joined also updates names. MoveCursor carries
  preview-relative or section-relative fractions, viewport centre and zoom,
  settings, selection and visibility. Older world-coordinate samples still work.
  Empty events are heartbeats. Ping renews a five-second lease. On disconnect
  or overflow the client rejoins with jittered backoff and replaces its state.
* Go packages under `server/internal` split Connect validation (`rpc`), bounded
  sessions and fan-out (`room`), and SQLite (`storage`). A room serializes comment
  mutations and broadcasts with snapshot subscription. Cursor delivery uses a
  separate lock. Defaults are 64 tabs per board (`-max-sessions`), 30 updates/s
  per tab, 2,000 characters per comment and 1,000 comments per board.

## Checks and generated code

Run from the root with Go, Node 22+, npm and Chrome (`MIRROR_CHROME` outside macOS).
The protocol script runs pinned Buf through npm and the two pinned Go tools in
`go.mod`. Commit the generated files in `server/gen`.

```sh
board/server/protocol generate
board/server/protocol check HEAD    # substitute the base revision for a branch check
(cd board/server && go vet ./... && go test -race ./...)
node --test board/test/*.test.mjs
cli/gradlew -p cli test
# After building the binary and the Jetsnack board
node board/test/browser.mjs
# With a built board served by Go, exercise live and board rebuilds in an open tab.
node board/test/publication.cjs http://127.0.0.1:8737/jetsnack/ jetsnack
# Playwright, with a fresh database created by the test
node board/test/review.cjs
node board/test/review-load.cjs
# With BASE pointing to the multi-board server
node board/test/design.cjs early
node board/test/layers.cjs
node board/test/theme.cjs
node board/test/devices.cjs
PIXELS=1 node board/test/devices.cjs
node board/test/device-collab.cjs
node board/test/live-settings.cjs
# With the Jetsnack comparison versions built, using a private review database
SHOTS=out/polish node board/test/polish.cjs
# With a Feeder live build and board, network access and the same binary
SCAN=1 node board/test/images.mjs feeder ReaderPreview
./mirror verify jetsnack
# With the multi-board server running on port 8737
MIRROR_BOARD_URL=http://127.0.0.1:8737/jetsnack/ MIRROR_BOARD_NETWORK=50mbps \
  MIRROR_BOARD_STARTUP_ONLY=1 node tools/board-bench.mjs jetsnack
```

The browser check uses a temporary database and Chrome profile, exercises
two isolated viewers, restarts the server and measures cursor delay and frame
rate under 20 extra streaming clients. On the shared build machine source
`~/.config/mirror/env` and use the machine's `tools/slot` wrapper for heavy work.

To compare cursor motion against the published [perfect-cursors](https://github.com/steveruizok/perfect-cursors)
module, run the optional replay after building the same binary and board.

```sh
mkdir -p out/cursor-test
(cd out/cursor-test && npm pack --ignore-scripts perfect-cursors@1.0.5 && tar -xzf perfect-cursors-1.0.5.tgz)
node board/test/browser.mjs --compare out/cursor-test/package/dist/esm/index.js
```

Chrome records scripted input and Watch samples, then feeds both interpolators
the same arrivals. Inspect `out/cursors.png` for the side-by-side frame positions
and `out/cursors.json` for the traces. The library is only loaded for this test.

### Checking for blank pictures

The Playwright check takes screenshots of the visible board with the annotation
overlay hidden. It checks for varied pixels in the opening viewport and at 1×
and 1.25× around a known tile. Run it with Jetsnack or Element X URLs on a
static host and the Go server. Set `MIRROR_CHROME` to a Chromium executable
or install Playwright's Chromium.

Add `MIRROR_DISABLE_WEBGL=1` to the screenshot test to exercise raster
replay without WebGL. Live interaction requires WebGL.

```sh
npm install --prefix out/replay-test playwright
NODE_PATH="$PWD/out/replay-test/node_modules" node board/test/replay.cjs \
  http://127.0.0.1:8790/board/jetsnack/ http://127.0.0.1:8737/jetsnack/ \
  http://127.0.0.1:8790/board/element-x/ http://127.0.0.1:8737/element-x/
```

With a fresh test database and a Jetsnack board built after verification, run
`NODE_PATH="$PWD/out/replay-test/node_modules" node board/test/features.cjs http://127.0.0.1:8737/jetsnack/`.
Set `MIRROR_BOARD_FEATURE=home` for the startup benchmark above to measure a feature.

### Checking interaction and redraws

With the production boards served together, point `BASE` at the server
origin. The browser checks use the same Playwright setup as above.

```sh
mkdir -p out/logs
export BASE=http://127.0.0.1:8737
node board/test/modes.cjs jetsnack
node board/test/modes.cjs element-x
node board/test/layers.cjs
node board/test/theme.cjs
node board/test/design.cjs early
node board/test/design.cjs
```

Run `node board/test/taps.cjs jetsnack` to check every clickable semantic
node with a runnable light-mode frame. Substitute another board name
to scan it. Each press gets a new composition. The probe compares stable
pixels before and after the press, skipping transient ripples. A pixel
change can include focus or an animation. It does not imply navigation.
Set `PROBE_RESUME=1` to resume an interrupted scan of the same build
from its last batch in `out/logs/`.
