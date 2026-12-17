// Kotlin/Wasm imports Skiko through the generated import object, even
// when the legacy js-skiko-reexport-symbols bridge is unused.
config.module.rules.push({
  test: /live\.import-object\.mjs$/,
  use: require.resolve('./kotlin/board-skiko-loader.cjs'),
});
