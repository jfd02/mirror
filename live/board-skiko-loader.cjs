// The replay module has the full API after prepareAndroidText(). Bind
// Kotlin's Wasm import namespace to that instance, in the iframe's realm.
// Keep the normal Skiko module in the same chunk for standalone previews.
module.exports = function(source) {
  const binding = /import \* as (\w+) from ['"]\.\/skiko\.mjs['"];/;
  if (!binding.test(source)) throw Error('Kotlin Skiko runtime import changed');
  return source.replace(binding,
    'const $1 = await (globalThis.__canvasReplaySkiko ?? import(/* webpackMode: "eager" */ "./skiko.mjs"));');
};
