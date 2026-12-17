#!/bin/bash
# After ./mirror live nowinandroid. Reuse its compiled inputs in a separate test build.
set -eu
app="$PWD/out/nowinandroid/live"
dir="$PWD/out/search-input"
mkdir -p "$dir/src/kotlin/_generated"
cp -R "$app/src/kotlin/app" "$app/src/kotlin/_compat" "$dir/src/kotlin/"
if [[ -d "$app/src/kotlin/_third_party" ]]; then
  cp -R "$app/src/kotlin/_third_party" "$dir/src/kotlin/"
fi
cp -R "$app/src/kotlin/_generated/com" "$dir/src/kotlin/_generated/"
cp "$app/src/kotlin/_generated/ComposeStrings.kt" "$dir/src/kotlin/_generated/"
cp board/test/search-input/Registry.kt "$dir/src/kotlin/_generated/"
live/gradlew -p live --project-cache-dir "$dir/cache" \
  -Pcanvas.generated="$dir/src" -Pcanvas.buildDir="$dir/build" \
  -Pcanvas.deps="$app/deps.txt" -Pcanvas.optIns="$app/opt-ins.txt" \
  wasmJsBrowserDevelopmentExecutableDistribution
dist="$dir/build/dist/wasmJs/developmentExecutable"
cp -R "$app/dist/res" "$dist/"
cp "$app/dist/compose-fonts.json" "$dist/"
cp -R "$app/dist/composeResources" "$dist/"
