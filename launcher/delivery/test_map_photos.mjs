import assert from "node:assert/strict";
import {siteViews,viewImage} from "./map_photos.mjs";
import {world} from "./world.mjs";
import {almanac} from "./almanac.mjs";

const oak={kind:"Landmark",name:"Highshaw Honey Oak",day:12};
const grove={kind:"Landmark",name:"Grove of Einhar",day:2};
const river={kind:"River",name:"Brindle River",day:13};
const report={sites:[river,oak,grove],atlas:{pins:[[1,40,200],[0,133,521],[2,0,0]],tiles:[]},
  day:13,date:0,minute:800,distance:1200,online:[0,8],weather:"Clear",totals:[3,0,0],events:[],items:[],saved:1};
const path="/world/views/brindle.webp";
assert.equal(siteViews(report).get(0).path,path);
assert.equal(siteViews(report).size,2);
assert.equal(siteViews(null).size,0);
assert.equal(siteViews({...report,sites:[river,{...oak,name:"Another Oak"},grove]}).size,0);
assert.equal(siteViews({...report,sites:[{...river,kind:"Lake"},oak,grove]}).size,1);
assert.equal(siteViews({...report,sites:[grove,oak,river]}).size,0);
assert.equal(siteViews({...report,atlas:{pins:[[1,40,200],[0,134,521]],layers:{
  "minecraft:the_nether":{pins:[[2,0,0]]}}}}).size,0);
assert.equal(viewImage(report,"/world/views/unknown.webp"),null);
assert.equal(almanac(report).match(/class="view-thumb"/g).length,2);
const env={PACK:{get:async()=>({json:async()=>report})}};
const read=(method,bindings)=>world(new Request("https://example.org"+path,{method}),bindings,path);
const photo=await read("GET",env);
assert.equal(photo.headers.get("Content-Type"),"image/webp");
assert.equal(Buffer.from(await photo.arrayBuffer()).toString("ascii",8,12),"WEBP");
assert.equal((await read("HEAD",env)).body,null);
assert.equal((await read("POST",env)).status,405);
assert.equal((await read("GET",{PACK:{get:async()=>null}})).status,404);
console.log("Location screenshots passed");
