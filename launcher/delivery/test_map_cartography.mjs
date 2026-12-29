// Exercise the same browser drawing helpers the Worker serves, without a game or a DOM.
import assert from "node:assert/strict";
import {runInNewContext} from "node:vm";
import {cartographyClient,terrain} from "./atlas_style.mjs";
import {atlas,atlasClient,pinIcon} from "./atlas.mjs";

import {planClient} from "./map_plan.mjs";

const context={
  createImageData:(w,h)=>({data:new Uint8ClampedArray(w*h*4)}),
  putImageData(pixels){this.result=pixels.data},
  measureText:text=>({width:text.length*7})
};
const document={createElement:()=>({getContext:()=>context})};
const {decode,placeLabels,scaleDistance,shadeTile}=runInNewContext(
  cartographyClient+"\n;({decode,placeLabels,scaleDistance,shadeTile})",{document});
assert.ok(atlasClient.includes(cartographyClient));
const html=atlas({atlas:{tiles:[]},sites:[],players:[],online:[0,8]},"",()=>({}));
for(const [name,color] of terrain){
  assert.ok(html.includes(name));
  if(color)assert.ok(html.includes(color));
}
assert.match(pinIcon("River"),/data-water/);
assert.doesNotMatch(pinIcon("Landmark"),/data-water/);

// A masked cell has zero alpha. Every unshaded cell matches its actual key.
for(let id=1;id<terrain.length;id++){
  const ink="."+String.fromCharCode(65+4*id+1)+"..";
  const tile=decode([-4,8,2,ink]);
  assert.deepEqual([...tile.box],[-2,8,0,10]);
  assert.deepEqual([...context.result.slice(0,4)],[0,0,0,0]);
  assert.equal(context.result[7],255);
  assert.equal("#"+Buffer.from(context.result.slice(4,7)).toString("hex"),terrain[id][1]);
}
for(const scale of [.000001,.08,.45,1,6,32]){
  for(const width of [320,900]){
    const blocks=scaleDistance(scale,width);
    assert.match(String(blocks),/^[125]0*$/);
    assert.ok(blocks*scale<=(width<500?76:112));
  }
}

function marker(group,x,y){
  const flags=new Set();
  const classList={toggle:(k,v)=>v?flags.add(k):flags.delete(k),contains:k=>flags.has(k)};
  return {x,y,flags,p:{group,pin:{lastChild:{textContent:group},classList}}};
}
const village=marker("Villages",240,180),flag=marker("Landmarks",250,178);
const pins=[flag,village];
placeLabels(context,pins,null,640,400);
assert.ok(flag.flags.has("dot")&&!village.flags.has("dot"));
placeLabels(context,pins,flag.p,640,400);
assert.ok(!flag.flags.has("dot")&&village.flags.has("dot"));
flag.x=390;
placeLabels(context,pins,null,640,400);
assert.ok(!flag.flags.has("dot")&&!village.flags.has("dot"));
const {legs,terrainAt}=runInNewContext(planClient+"\n;({legs,terrainAt})",{});
const trip=legs([[0,0],[3,4],[3,-6]]);
assert.equal(trip.total,15);
assert.equal(trip.segments[1].bearing,"SE");
assert.equal(trip.segments[2].bearing,"N");
assert.equal(legs([]).total,0);

const sheet=decode([-4,8,2,".bJ."]),patch=decode([-4,8,1,".F.."]);
for(const material of [2,8,0]){
  shadeTile(sheet,material);
  assert.deepEqual([3,7,11,15].map(i=>context.result[i]),[0,255,255,0]);
  if(material===8)assert.equal(Buffer.from(context.result.slice(4,7)).toString("hex"),"4bceff");
  if(material===2)assert.equal(Buffer.from(context.result.slice(8,11)).toString("hex"),"71da8d");
}
assert.equal(terrainAt([sheet,patch],-4,8),null);
assert.equal(terrainAt([sheet,patch],-3,8).kind,1);
assert.equal(terrainAt([sheet,patch],-2,8).kind,8);
assert.equal(terrainAt([sheet,patch],-4,10).step,2);
assert.equal(terrainAt([sheet,patch],0,9),null);
console.log("PASS terrain, focus views, fog, inspection, distance, bearings, map scale and symbol priority");
