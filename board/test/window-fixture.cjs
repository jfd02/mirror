// Use the real board and live renderer with a small test-only preview registry.
const fs = require('node:fs');
const path = require('node:path');

async function fixture(page, base, id, theme, dist = process.env.WINDOW_FIXTURE, feature = "frontend") {
  const board = new URL(base);
  const assetPath = url => url.origin === board.origin && url.pathname.startsWith(board.pathname)
    ? url.pathname.slice(board.pathname.length).replace(/^_builds\/[a-f0-9-]{36}\//, '') : '';
  const [w,h] = id.endsWith('-small') ? [280,112] : [411,891];
  const file = 'Registry.kt';
  const tile = {class:'test.Registry',method:id,file,line:1,label:'',variants:{[theme]:id},x:56,y:184,w,h};
  const preview = {...tile,size:[w,h],px:[2*w,2*h],night:theme==='dark',liveOnly:true,
    name:'',group:'',locale:'',device:'',fontScale:1,widthDp:-1,heightDp:-1};
  const manifest = {
    app:board.pathname.split('/').at(-2),title:'Preview tests',feature,packages:[],tokens:{},live:[id],liveBuild:true,
    sections:[{title:file,file,x:0,y:0,w:w+112,h:h+240,header:128,color:0}],
    tiles:[tile],previews:{[id]:preview},pictures:{}
  };
  await page.route(url => assetPath(url) === `features/${feature}.json`, route=>route.fulfill({json:manifest}));
  await page.route(url => assetPath(url).startsWith('live/'), route=>{
    const url = new URL(route.request().url());
    const relative = assetPath(url).slice('live/'.length);
    const file = path.join(dist,relative);
    return fs.existsSync(file) ? route.fulfill({path:file}) : route.continue();
  });
  return tile;
}
module.exports = {fixture};
