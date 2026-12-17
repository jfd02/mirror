import { createHash } from 'node:crypto';
import { constants as fsConstants, createReadStream, createWriteStream } from 'node:fs';
import { copyFile, readFile, readdir, rename, rm, stat, writeFile } from 'node:fs/promises';
import { extname, join, relative } from 'node:path';
import { pipeline } from 'node:stream/promises';
import { constants, createBrotliCompress, createGzip } from 'node:zlib';

const hash = (data) => createHash('sha256').update(data).digest('hex');

async function reuseFile(source, directory, name) {
  if (!source || !await stat(join(source, name)).catch(() => null)) return false;
  await copyFile(join(source, name), join(directory, name), fsConstants.COPYFILE_FICLONE);
  await reuseEncodings(join(source, name), join(directory, name));
  return true;
}

async function reuseEncodings(source, dest) {
  const original = await stat(source);
  for (const suffix of ['.br', '.gz', '.br.skip', '.gz.skip']) {
    const path = source + suffix;
    if ((await stat(path).catch(() => null))?.mtimeMs >= original.mtimeMs)
      await copyFile(path, dest + suffix, fsConstants.COPYFILE_FICLONE);
  }
}

async function pack(directory, previous) {
  const { pictures, errors, imageDependent, unrecorded = {} } = JSON.parse(await readFile(join(directory, 'captures.json')));
  const prior = previous && await readFile(join(previous, 'index.json')).then(JSON.parse, () => null);
  const reusable = new Map(Object.values(prior?.pictures || {}).map(entry => [entry.recordingHash, entry]));
  const index = Object.create(null);
  const assets = new Set();
  let packData = [], packEntries = [], packBytes = 0, rawBytes = 0, assetBytes = 0, tileBytes = 0, reused = 0;
  const flush = async () => {
    if (!packEntries.length) return;
    const bytes = Buffer.concat(packData, packBytes);
    const name = hash(bytes) + '.skp';
    if (!await reuseFile(previous, directory, name)) await writeFile(join(directory, name), bytes);
    for (const entry of packEntries) entry.pack = name;
    tileBytes += packBytes;
    packData = [];
    packEntries = [];
    packBytes = 0;
  };

  for (const { id, file, w, h, density, gpu, fonts, remote, localModel, drawables } of pictures) {
    try {
      const bytes = await readFile(join(directory, 'raw', file));
      const recordingHash = hash(bytes);
      const old = reusable.get(recordingHash);
      const pieces = old ? old.parts.map(([start, size]) => [start, start+size]) : assetRanges(bytes);
      const parts = [];
      const body = [];
      let offset = 0;
      for (const [i, [start, end]] of pieces.entries()) {
        const asset = bytes.subarray(start, end);
        const key = old ? old.parts[i][2] : hash(asset) + '.bin';
        if (!assets.has(key)) {
          if (!await reuseFile(previous, directory, key)) await writeFile(join(directory, key), asset);
          assets.add(key);
          assetBytes += asset.length;
        }
        body.push(bytes.subarray(offset, start));
        parts.push([start, asset.length, key]);
        offset = end;
      }
      body.push(bytes.subarray(offset));
      const length = body.reduce((sum, part) => sum + part.length, 0);
      if (packBytes + length > 64 * 1024) await flush();
      if (old) reused++;
      const entry = { w, h, density, recordingHash, ...(localModel ? { localModel } : {}), ...(remote ? { remote } : {}), ...(gpu ? { gpu } : {}), ...(fonts ? { fonts } : {}), offset: packBytes, length, parts };
      if (drawables?.length) entry.drawables = drawables;
      index[id] = entry;
      packEntries.push(entry);
      packData.push(...body);
      packBytes += length;
      rawBytes += bytes.length;
    } catch (error) {
      unrecorded[id] = String(error.message || error);
    }
  }
  await flush();
  const timing = Object.fromEntries(['settle', 'draw', 'serialize'].map(metric => {
    const values = pictures.map(p => p[metric]).sort((a, b) => a - b);
    return [metric, { p50: values[Math.floor(values.length * 0.50)], p95: values[Math.floor(values.length * 0.95)] }];
  }));
  const first = pictures[0];
  const sample = first && { id: first.id, settle: first.settle, draw: first.draw, serialize: first.serialize };
  console.log('pictures:', reused, 'byte-identical recordings reused');
  await writeFile(join(directory, 'index.json'), JSON.stringify({
    pictures: index, errors, imageDependent, unrecorded, stats: { rawBytes, assetBytes, tileBytes, assets: assets.size, timing, sample, reused },
  }));
}

// Keep the checked V2 index intact. Assets remain shared by hash across every
// feature and All. Only the small command slices need new offsets.
async function featurePacks(directory, plan, previous) {
  const index = JSON.parse(await readFile(join(directory, 'index.json')));
  const { groups, alternate, display, single, deviceSources = {} } = JSON.parse(await readFile(plan));
  const singles = new Set(single);
  const sources = new Map();
  async function importPictures(key, prefix) {
    if (!key) return {};
    const source = join(directory, '..', key);
    const { pictures, stills } = JSON.parse(await readFile(join(source, 'index.json')));
    const assets = new Set();
    for (const [id,name] of Object.entries(stills || {})) {
      index.stills[prefix + id] = join(key, name);
    }
    for (const entry of Object.values(pictures)) {
      sources.set(entry, source);
      for (const part of entry.parts) assets.add(part[2]);
    }
    for (const name of assets) {
      if (!await stat(join(directory, name)).catch(() => null)) await reuseFile(source, directory, name);
    }
    return pictures;
  }
  index.stills = {};
  index.alternatePictures = await importPictures(alternate, '~');
  index.displayPictures = await importPictures(display, '');
  index.devices = {};
  for (const [device, keys] of Object.entries(deviceSources)) {
    const main = await importPictures(keys.display, device + '/');
    const other = await importPictures(keys.alternate, device + '/~');
    const saved = index.devices[device] = { ...main };
    for (const [id, picture] of Object.entries(other)) saved['~' + id] = picture;
    for (const themes of groups) for (const [i, ids] of themes.entries()) {
      await packEntries([...ids.map(id => main[id]), ...themes[1-i].map(id => other[id])].filter(Boolean));
    }
    const entries = Object.values(saved);
    console.log('pictures:', device, entries.length, 'saved,', entries.reduce((n,p) => n+p.length, 0), 'command bytes');
  }
  for (const themes of groups) for (const [i, ids] of themes.entries()) {
    const entries = [
      ...ids.map(id => index.pictures[id]),
      ...ids.map(id => index.displayPictures[id]),
      ...themes[1-i].filter(id => singles.has(id)).map(id => index.alternatePictures[id]),
    ].filter(Boolean);
    await packEntries(entries);
  }
  async function packEntries(entries) {
    if (!entries.length) return;
    const chunks = [];
    let offset = 0;
    for (const entry of entries) {
      const pack = await readFile(join(sources.get(entry) || directory, entry.pack));
      const chunk = pack.subarray(entry.offset, entry.offset + entry.length);
      if (chunk.length !== entry.length) throw new Error('Incomplete picture pack ' + entry.pack);
      chunks.push(chunk);
      entry.offset = offset;
      offset += entry.length;
    }
    const bytes = Buffer.concat(chunks);
    const name = hash(bytes) + '.skp';
    if (!await stat(join(directory, name)).catch(() => null)) {
      if (!await reuseFile(previous, directory, name)) {
        const temp = join(directory, name + '.' + process.pid + '.tmp');
        await writeFile(temp, bytes);
        await rename(temp, join(directory, name));
      }
    }
    for (const entry of entries) entry.pack = name;
  }
  await writeFile(plan, JSON.stringify(index));
}

// SKP stores typeface descriptors followed by their complete font bytes. Keep descriptors
// in the picture so different variations can share the same font data. Skia shaders and
// filters can contain their own complete SKPs, so walk those typeface tables as well.
function typefaces(bytes, start, ranges) {
  const end = bytes.length;
  let position = start + 29;
  const u32 = () => {
    const value = bytes.readUInt32LE(position);
    position += 4;
    return value;
  };
  const packed = () => {
    const value = bytes.readUInt8(position++);
    if (value === 0xff) return u32();
    if (value !== 0xfe) return value;
    const wide = bytes.readUInt16LE(position);
    position += 2;
    return wide;
  };
  const skip = length => {
    position += length;
    if (position > end) throw new Error('Truncated Skia picture');
  };
  const tag = value => u32() === value;
  if (bytes[start + 28] !== 1 || !tag(0x72656164)) throw new Error('Missing Skia picture commands'); // read
  skip(u32());
  if (!tag(0x66616374)) throw new Error('Missing Skia picture factories'); // fact
  skip(u32());
  if (!tag(0x74706663)) throw new Error('Missing Skia picture typefaces'); // tpfc
  const fonts = u32();
  for (let i = 0; i < fonts; i++) {
    packed(); // font style
    for (let field; (field = packed()) !== 0xff;) {
      if ([0x01, 0x04, 0x06].includes(field)) skip(packed());
      else if (field >= 0x10 && field <= 0x13) skip(4);
      else if (field === 0xfa) skip(8 * packed());
      else if (field === 0xf9) {
        const count = packed();
        for (let j = 0; j < count; j++) {
          packed();
          skip(4);
        }
      } else if ([0xf8, 0xfc, 0xfd].includes(field)) packed();
      else if (field !== 0xf6 && field !== 0xf7) throw new Error('Unknown Skia font descriptor field');
    }
    const length = packed();
    if (length) ranges.push([position, position + length]);
    skip(length);
  }
  return position;
}

// Skia prefixes encoded images with their byte length. Confirm each complete
// payload before cutting it from the picture so incidental signatures in
// command data or compressed assets cannot turn a large picture into an asset.
const imageFormats = [
  [Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), 0,
    (b, s, e) => b.toString('ascii', e - 8, e - 4) === 'IEND'],
  [Buffer.from([255, 216, 255]), 0, (b, s, e) => b[e - 2] === 255 && b[e - 1] === 217],
  [Buffer.from('WEBP'), 8, (b, s, e) => b.toString('ascii', s, s + 4) === 'RIFF' && b.readUInt32LE(s + 4) + 8 === e - s],
  [Buffer.from('GIF8'), 0, (b, s, e) => b[e - 1] === 0x3b],
  [Buffer.from('pearPX01'), 0, (b, s, e) => e >= s + 32 && b.readUInt32LE(s + 12) * b.readUInt32LE(s + 24) + 32 === e - s],
];

function assetRanges(bytes) {
  const magic = Buffer.from('skiapict');
  if (!bytes.subarray(0, 8).equals(magic)) throw new Error('Skia did not serialize a replayable picture');
  const version = bytes.readUInt32LE(8);
  const ranges = [];
  const main = typefaces(bytes, 0, ranges);
  let offset = main;
  for (let found; (found = bytes.indexOf(magic, offset)) >= 0;) {
    offset = found + magic.length;
    if (found + 29 > bytes.length || bytes.readUInt32LE(found + 8) !== version) continue;
    const nested = [];
    try {
      offset = typefaces(bytes, found, nested);
      ranges.push(...nested);
    } catch {
      // A signature inside another payload is not a standalone picture stream.
    }
  }
  for (const [signature, lead, valid] of imageFormats) {
    for (let found = bytes.indexOf(signature, main); found >= 0; found = bytes.indexOf(signature, found + signature.length)) {
      const start = found - lead;
      if (start < main || start < 4) continue;
      const end = start + bytes.readUInt32LE(start - 4);
      if (end >= start + 16 && end <= bytes.length && valid(bytes, start, end)) ranges.push([start, end]);
    }
  }
  const assets = [];
  for (const range of ranges.sort(([a, ae], [b, be]) => a - b || be - ae)) {
    if (range[0] >= (assets.at(-1)?.[1] ?? 0)) assets.push(range);
  }
  return assets;
}

const compressible = new Set(['.html', '.js', '.mjs', '.wasm', '.css', '.json', '.xml', '.svg',
  '.txt', '.ttf', '.otf', '.ttc', '.skp', '.bin']);

async function compress(roots) {
  const files = [];
  let encoded = 0, input = 0, savings = 0;
  const start = performance.now();
  const previous = join(roots[0], '..', 'board', '.current');
  const stamp = '.compression-format';
  const format = '3';
  const canReuse = await readFile(join(previous, stamp), 'utf8').catch(() => '') === format;
  const visit = async (directory, deep) => {
    for (const entry of await readdir(directory, { withFileTypes: true })) {
      const file = join(directory, entry.name);
      if (deep && entry.isDirectory()) await visit(file, true);
      else if (entry.isFile() && compressible.has(extname(file))) files.push(file);
    }
  };
  for (const [index, root] of roots.entries()) await visit(root, index !== 0);
  const iterator = files.values();
  await Promise.all(Array.from({ length: 3 }, async () => {
    for (const file of iterator) {
      const info = await stat(file);
      const commands = ['.bin','.skp'].includes(extname(file));
      if (canReuse && !await stat(file + '.br').catch(() => null) && !await stat(file + '.br.skip').catch(() => null)) {
        const old = join(previous, relative(roots[0], file));
        if ((await stat(old).catch(() => null))?.size === info.size &&
            (await readFile(file)).equals(await readFile(old))) await reuseEncodings(old, file);
      }
      for (const [suffix, encode] of [
        ['br', () => createBrotliCompress({ params: { [constants.BROTLI_PARAM_QUALITY]: commands ? 4 : 7 } })],
        ['gz', () => createGzip({ level: 9 })],
      ]) {
        const dest = file + '.' + suffix;
        if (commands && suffix === 'gz') continue;
        const skipped = dest + '.skip';
        if ((await stat(dest).catch(() => null))?.mtimeMs >= info.mtimeMs) continue;
        if ((await stat(skipped).catch(() => null))?.mtimeMs >= info.mtimeMs) continue;
        const tmp = dest + '.' + process.pid + '.tmp';
        try {
          await pipeline(createReadStream(file), encode(), createWriteStream(tmp));
          const size = (await stat(tmp)).size;
          encoded++;
          input += info.size;
          savings += Math.max(0, info.size - size);
          if (size < info.size) await rename(tmp, dest);
          else {
            await rm(dest, { force: true });
            await writeFile(skipped, '');
          }
        } finally {
          await rm(tmp, { force: true });
        }
      }
    }
  }));
  await writeFile(join(roots[0], stamp), format);
  console.log(`compression: ${encoded} encodings, ${input} bytes in, ${savings} bytes saved, ${((performance.now()-start)/1000).toFixed(2)}s`);
}

const [command, ...args] = process.argv.slice(2);
if (command === 'pack') await pack(...args);
else if (command === 'features') await featurePacks(...args);
else if (command === 'compress') await compress(args);
else throw new Error('Expected pack, features or compress');
