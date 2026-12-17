import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { basename, join } from 'node:path';
import test from 'node:test';

test('a new build reuses packed ranges only for byte-identical fresh recordings', async t => {
  const root = await mkdtemp(join(tmpdir(), 'recording-cache-'));
  t.after(() => rm(root, {recursive:true,force:true}));
  async function pack(name, changed, previous) {
    const directory = join(root,name);
    await mkdir(join(directory,'raw'),{recursive:true});
    // Minimal picture header and empty command, factory and typeface tables.
    const main = Buffer.alloc(53);
    main.write('skiapict');
    main[28] = 1;
    for (const [offset,tag] of [[29,0x72656164],[37,0x66616374],[45,0x74706663]]) main.writeUInt32LE(tag,offset);
    await writeFile(join(directory,'raw','0'),main);
    const other = Buffer.from(main);
    other.writeUInt32LE(changed,8);
    await writeFile(join(directory,'raw','1'),other);
    const pictures = ['a','b'].map((id,i) => ({id,file:String(i),w:10,h:10,density:2}));
    await writeFile(join(directory,'captures.json'),JSON.stringify({pictures,errors:{},imageDependent:[]}));
    execFileSync(process.execPath,['tools/board-assets.mjs','pack',directory,...(previous ? [previous] : [])]);
    return { directory,index:JSON.parse(await readFile(join(directory,'index.json'))) };
  }
  const before = await pack('before',1);
  const after = await pack('after',2,before.directory);
  assert.equal(after.index.stats.reused,1);
  assert.equal(after.index.pictures.a.recordingHash,before.index.pictures.a.recordingHash);
  assert.notEqual(after.index.pictures.b.recordingHash,before.index.pictures.b.recordingHash);
  assert.notEqual(after.index.pictures.b.pack,before.index.pictures.b.pack);
});

test('feature packs regroup checked bytes, skip fallbacks and keep shared assets', async t => {
  const dir = await mkdtemp(join(tmpdir(), 'board-packs-'));
  t.after(() => rm(dir, { recursive: true, force: true }));
  const parts = [[1, 5, 'font.bin']];
  const entry = offset => ({ pack: 'old.skp', offset, length: 2, parts });
  const index = { pictures: { a: entry(0), b: entry(2), c: entry(4) }, unrecorded: { d: 'fallback' } };
  await writeFile(join(dir, 'old.skp'), 'aabbcc');
  await writeFile(join(dir, 'index.json'), JSON.stringify(index));
  const regroup = async groups => {
    const plan = join(dir, 'plan.json');
    await writeFile(plan, JSON.stringify({groups: groups.map(ids => [ids, []]), single: []}));
    execFileSync(process.execPath, ['tools/board-assets.mjs', 'features', dir, plan]);
    const output = JSON.parse(await readFile(plan));
    assert.deepEqual(output.unrecorded, index.unrecorded);
    return output.pictures;
  };
  const first = await regroup([['a', 'c'], ['b'], ['d']]);
  assert.equal(first.a.pack, first.c.pack);
  assert.notEqual(first.b.pack, first.a.pack);
  assert.equal(await readFile(join(dir, first.c.pack), 'utf8'), 'aacc');
  assert.equal(first.c.offset, 2);
  assert.equal(first.b.offset, 0);
  assert.deepEqual(first.c.parts, parts);
  const second = await regroup([['c'], ['a', 'b', 'd']]);
  assert.equal(await readFile(join(dir, second.c.pack), 'utf8'), 'cc');
  assert.deepEqual(JSON.parse(await readFile(join(dir, 'index.json'))), index);
});

test('alternate and resolved image streams join only their own theme and share assets', async t => {
  const root = await mkdtemp(join(tmpdir(), 'theme-packs-'));
  t.after(() => rm(root, {recursive:true, force:true}));
  const entry = {pack:'data.skp', offset:0, length:1, parts:[[1,1,'image.bin']]};
  const write = async (prefix, byte) => {
    const dir = await mkdtemp(join(root, prefix));
    await writeFile(join(dir, 'data.skp'), byte);
    await writeFile(join(dir, 'image.bin'), 'i');
    await writeFile(join(dir, 'index.json'), JSON.stringify({ pictures:{ a:entry } }));
    return dir;
  };
  const dir = await write('original', 'A');
  const display = await write('display', 'B');
  const alternate = await write('alternate', 'C');
  const plan = join(root, 'plan.json');
  await writeFile(plan, JSON.stringify({groups:[[['a'],[]]], single:['a'],
    display:basename(display), alternate:basename(alternate)}));
  execFileSync(process.execPath, ['tools/board-assets.mjs', 'features', dir, plan]);
  const result = JSON.parse(await readFile(plan));
  assert.equal(result.pictures.a.pack, result.displayPictures.a.pack);
  assert.equal(await readFile(join(dir, result.displayPictures.a.pack), 'utf8'), 'AB');
  assert.equal(await readFile(join(dir, result.alternatePictures.a.pack), 'utf8'), 'C');
});
