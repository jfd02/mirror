import assert from 'node:assert/strict';
import test from 'node:test';
import { directDraws } from '../static/board-stills.mjs';

for (const zoomIn of [true, false]) {
  test(`zooming ${zoomIn ? 'in' : 'out'} keeps the decoded still until its replacement is ready`, async t => {
    const requests = [];
    const original = globalThis.Image;
    const page = globalThis.document;
    t.after(() => {
      if (original === undefined) delete globalThis.Image;
      else globalThis.Image = original;
      if (page === undefined) delete globalThis.document;
      else globalThis.document = page;
    });
    // The loader keys images by absolute URL, resolved against the page.
    globalThis.document = { baseURI: 'https://board.test/jetsnack/' };
    globalThis.Image = class {
      decode() {
        requests.push(this);
        return new Promise(resolve => { this.finish = resolve; });
      }
    };
    const drawn = [];
    const ctx = {
      save() {}, restore() {}, translate() {}, scale() {}, fillRect() {},
      drawImage(image) { drawn.push(image.src); },
    };
    const stills = directDraws(() => {});
    const still = {width:400, height:800, small:'small.png', full:'full.png'};
    const draw = width => stills.draw(ctx,'build',still,0,0,width,2*width,1,false,width/200);
    const [start, end] = zoomIn ? [100,101] : [101,100];
    const paths = [still.small,still.full].map(file => 'pictures/build/' + file);
    if (!zoomIn) paths.reverse();

    assert.equal(draw(start),'pending');
    assert.deepEqual(requests.map(r => r.src),[paths[0]]);
    requests[0].finish();
    await new Promise(setImmediate);
    assert.equal(draw(start),'ready');
    stills.trim();
    assert.equal(draw(end),'loading');
    assert.deepEqual(drawn,[paths[0],paths[0]]);
    assert.deepEqual(requests.map(r => r.src),paths);
    requests[1].finish();
    await new Promise(setImmediate);
    assert.equal(draw(end),'ready');
    assert.equal(drawn.at(-1),paths[1]);
  });
}
