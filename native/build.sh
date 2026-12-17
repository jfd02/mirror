#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

skiko_version=v0.156.1
# Skia pack selected by this Skiko release: m156-6416302ae5
skiko_release=skiko-androidtext-0.156.1-r3
aosp_version=android-17.0.0_r2
aosp_source=${AOSP_SOURCE_DIR:-../../src/aosp}
if [[ ! -d "$aosp_source" && -z ${AOSP_SOURCE_DIR:-} ]]; then
    aosp_source=../.work/src/aosp
fi
variant=androidtext
prepare_args=("$aosp_source")
case ${1:-} in
    --baseline)
        variant=baseline
        prepare_args+=(--baseline)
        shift
        ;;
    --stock-hinting)
        variant=stock-hinting
        prepare_args+=(--stock-hinting)
        shift
        ;;
    --help)
        echo "Usage: native/build.sh [--baseline | --stock-hinting] [Gradle arguments]"
        exit 0
        ;;
esac

if [[ ! -d .skiko/.git ]]; then
    git clone --depth 1 --branch "$skiko_version" https://github.com/JetBrains/skiko.git .skiko
fi
if [[ $(git -C .skiko rev-parse HEAD) != 16bca5bed16bb926b6ae62c0a3fd937a7a159690 ]]; then
    echo "native/.skiko must be at $skiko_version" >&2
    exit 1
fi

if [[ $variant != baseline && ! -s .cache/icudt78l.dat ]]; then
    mkdir -p .cache
    if [[ ! -d .cache/icu/.git ]]; then
        git clone --filter=blob:none --no-checkout --depth 1 --branch "$aosp_version" \
            https://android.googlesource.com/platform/external/icu .cache/icu
    fi
    git -C .cache/icu show 1e7e33d3e9d275174ee05ff172ad48c88b710106:icu4c/source/stubdata/icudt78l.dat \
        > .cache/icudt78l.dat.tmp
    mv .cache/icudt78l.dat.tmp .cache/icudt78l.dat
fi
if [[ $variant != baseline ]]; then
    test "$(git -C "$aosp_source/base" rev-parse HEAD)" = 008444ab4b0b846a884dcbe6de97d8d5cd4e7451
    test "$(git -C "$aosp_source/minikin" rev-parse HEAD)" = 7f90b6efbcae9be2f1d04177bbfcb7cd901b9a74
fi

node prepare.mjs "${prepare_args[@]}"
time .skiko/skiko/gradlew -p .skiko/skiko -Pskiko.wasm.enabled=true \
    -Pskiko.awt.enabled=false --console=plain :optimizeWasm "$@" -Pskiko.debug=false

mkdir -p "build/$variant"
wasm=.skiko/skiko/build/out/optimize/Release-wasm-es6-wasm/skiko.wasm
cp "$wasm" "${wasm%.wasm}.mjs" "build/$variant/"
if [[ $variant != baseline ]]; then
    node runtime-module.mjs "build/$variant/skiko.mjs" androidtext
fi
if [[ $variant == androidtext ]]; then
    # Publish the loader and WASM together, including for concurrent live builds.
    runtime_tmp=$(mktemp -d "build/$variant/.package.XXXXXX")
    trap 'rm -rf "$runtime_tmp"' EXIT
    cp "build/$variant/skiko.wasm" "build/$variant/skiko.mjs" "$runtime_tmp/"
    (cd "$runtime_tmp" && TZ=UTC touch -t 198001010000 skiko.wasm skiko.mjs &&
        zip -X -q "$skiko_release.zip" skiko.wasm skiko.mjs)
    mv "$runtime_tmp/$skiko_release.zip" "build/$variant/"
fi
echo "WASM bytes (raw, gzip -9)"
wc -c < "build/$variant/skiko.wasm"
gzip -n -9c "build/$variant/skiko.wasm" | wc -c
