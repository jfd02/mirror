# Wear Compose on Wasm

Google publishes Android binaries for these libraries. The browser compiles the upstream Kotlin sources in a separate tree. `LiveWear` stages only `androidx/wear/` Kotlin entries from SHA-256 checked Google Maven archives. Its private porting functions receive the archive path and version at extraction time. Project sources never enter that step. Generated Kotlin is under `live/src/kotlin/wear` in each build output, separate from `app`. The compiler and ordinary pruning rules then apply to both trees.

| Google Maven coordinate under androidx.wear | Versions |
| --- | --- |
| compose:compose-foundation, compose:compose-material-core, compose:compose-material3 | 1.6.2 (default), 1.7.2 |
| compose:compose-ui-tooling | 1.6.2 |
| compose:compose-material | 1.7.2 |
| wear-tooling-preview | 1.0.0 |

The Material AARs supply original resource files. The hashes for every source JAR and AAR are in `LiveWear.kt`. Only those versions are accepted. Update source and resource pins together and check both versions before upgrading.

The port bridges JVM annotations, collections, atomics and time units, Android Canvas and density, and window, input and device-service APIs unavailable on Wasm. TimeText uses a coroutine at minute boundaries in place of Android broadcasts. The host supplies the same watch inspection clock as the JVM. No watch hardware is attached. Rotary haptics and synthetic events are absent, accessibility exploration and left-handed mode are off and the system supplies no watch-face palette. The 1.7.2 date and time pickers remain unavailable. The port must preserve the upstream UI and must never select an app, change a preview or compensate for a screenshot difference.

Grid 2.9.0 and fast scrollbar 0.3.0 are separate library ports in `LiveLayoutLibraries`. They use the same verified archive reader, their own staging directory and only the published common sources plus browser platform declarations.
