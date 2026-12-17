#!/bin/bash
# From the repository root, with the same JDK as the live build.
set -eu
dir="$PWD/out/window-fixture"
mkdir -p "$dir/src/kotlin"
cp board/test/window-fixture/kotlin/Registry.kt "$dir/src/kotlin/"
live/gradlew -p live --project-cache-dir "$dir/cache" \
  -Pcanvas.generated="$dir/src" -Pcanvas.buildDir="$dir/build" \
  wasmJsBrowserDevelopmentExecutableDistribution
dist="$dir/build/dist/wasmJs/developmentExecutable"
mkdir -p "$dist/res"
echo '{}' > "$dist/res/values.json"
echo '[]' > "$dist/compose-fonts.json"
echo '[]' > "$dist/res/compose-values.json"
echo "WINDOW_FIXTURE=$dist"
