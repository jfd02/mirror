# Third-party source in Mirror

This inventory covers code copied or adapted into the repository. Each source header identifies
its license. The [Apache 2.0 text](LICENSES/Apache-2.0.txt) is shared. BlurHash and the Bitwarden
types carry their own license files. These terms apply to the listed components. Mirror’s own
code uses [GPL-3.0-only](LICENSE).

## Android ports

The [Android notice](live/android/NOTICE) accompanies the following Apache-2.0 ports. Each
file starts with its upstream path and revision. See the [update guide](live/android/README.md)
and run `./mirror upstream status` for the file-by-file list.

| Location | Upstream |
| --- | --- |
| [Framework](live/android/framework) | [Android framework](https://android.googlesource.com/platform/frameworks/base/+/android-17.0.0_r2/), [modules-utils](https://android.googlesource.com/platform/frameworks/libs/modules-utils/+/android-17.0.0_r2/) and [libcore](https://android.googlesource.com/platform/libcore/+/android-17.0.0_r2/) at `android-17.0.0_r2` |
| [Minikin](live/android/minikin) | [Android Minikin](https://android.googlesource.com/platform/frameworks/minikin/+/android-17.0.0_r2/) at the same tag |
| [Compose text](live/android/compose) | `androidx.compose.ui:ui-text-android:1.13.1` |
| [Native adapters](native/androidtext) | Android framework and [system/core](https://android.googlesource.com/platform/system/core/+/android-17.0.0_r2/) at the same Android tag |

## Browser libraries

Each link opens the component’s source and attribution notice. The runtime libraries compile
with every live build. The CLI stages optional sources under `_third_party` based on imports
and the adapters they require.

| Runtime library | License |
| --- | --- |
| [Accompanist Adaptive](live/third_party/runtime/accompanist-adaptive/NOTICE) | Apache-2.0 |
| [AppAuth for Android](live/third_party/runtime/appauth/NOTICE) | Apache-2.0 |
| [Compose UI](live/third_party/runtime/compose-ui/NOTICE) | Apache-2.0 |
| [Compose UI Graphics](live/third_party/runtime/compose-ui-graphics/NOTICE) | Apache-2.0 |
| [Compose UI Tooling Preview](live/third_party/runtime/compose-ui-tooling-preview/NOTICE) | Apache-2.0 |
| [Compose UI Unit](live/third_party/runtime/compose-ui-unit/NOTICE) | Apache-2.0 |

| Optional library | License |
| --- | --- |
| [Android DateFormat](live/third_party/optional/android-date-format/NOTICE) | Apache-2.0 |
| [AndroidX Core](live/third_party/optional/androidx-core/NOTICE) | Apache-2.0 |
| [Compose Animation Graphics](live/third_party/optional/animation-graphics/NOTICE) | Apache-2.0 |
| [Bitwarden SDK data types](live/third_party/optional/bitwarden-vault/NOTICE) | [GPL-3.0-only](live/third_party/optional/bitwarden-vault/LICENSE_GPL.txt) |
| [BlurHash](live/third_party/optional/blurhash/NOTICE) | [MIT](live/third_party/optional/blurhash/LICENSE) |
| [Improv Wi-Fi](live/third_party/optional/improv-wifi/NOTICE) | Apache-2.0 |
| [JetPref Material UI](live/third_party/optional/jetpref-material-ui/NOTICE) | Apache-2.0 |
| [Material Components colors](live/third_party/optional/material-colors/NOTICE) | Apache-2.0 |
| [Matrix Analytics Events](live/third_party/optional/matrix-analytics/NOTICE) | Apache-2.0 |

The five Bitwarden files define enums and data types for previews. The corresponding
[SDK crates](https://github.com/bitwarden/sdk-internal/tree/569e77563934bc7ad4a2d685c5bce2ed0e95c398/crates)
offer two licenses. Mirror uses the GPLv3 option for these copies.

## Build tooling and releases

The [CLI](cli/gradle/wrapper) and [live](live/gradle/wrapper) Gradle 9.6.0 wrappers use
Apache-2.0. The scripts retain their headers and each wrapper JAR contains `META-INF/LICENSE`.

CLI distributions include Mirror’s `LICENSE` and `NOTICE` at the top level. Board and live builds
include both in `licenses/`. The live build also places the Android notice, shared Apache license
and selected library notices there. Keep these files with each build.

When distributing Mirror binaries, including browser JavaScript and Wasm, provide the corresponding
source under [GPLv3 section 6](https://www.gnu.org/licenses/gpl-3.0.html#section6). For downloads,
one option is to offer the matching source alongside each build at no extra charge. Include local
modifications and build scripts. Live previews compile application code into the browser build.
Check the app’s redistribution terms and source requirements before sharing that build.

Before a public release, also review the actual artifacts
for build-time downloads and dependencies, including the [native inputs](native/aosp-sources.json),
Skiko, fonts, ICU and hyphenation data, [Wear](live/compat/wear/README.md) and layout libraries.
Review demo app code, assets and screenshots separately.

## Adding a library

1. Create a folder under `live/third_party/runtime/` or `live/third_party/optional/`. Keep local
   shims under `live/src/wasmJsMain/kotlin/shims/`, `live/compat/` or `native/wasm-shims/`.
2. Preserve upstream copyright and license blocks. Add an SPDX license identifier near the top
   of each source, mark modifications and retain any upstream notices. Record the source,
   revision and license in the folder’s `NOTICE`. Include applicable license texts.
3. Add an optional library’s import mapping in [Live.kt](cli/src/main/kotlin/mirror/cli/Live.kt),
   update this inventory and run `./cli/gradlew -p cli test` with JDK 21 or newer.
