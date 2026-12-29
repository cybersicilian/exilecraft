import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {tradeBar,tradeClient} from "./map_trade.mjs";

const {cartPose,cargoLabel}=runInNewContext(tradeClient+"\n({cartPose,cargoLabel})");
const bend={xy:[2,3,5,3,5,7],along:[0,3,7]};
for(const [t,forward,x,z,degrees] of [
  [0,true,2.5,3.5,0], [3/7,true,5.5,3.5,90], [1,true,5.5,7.5,90],
  [1,false,5.5,7.5,-90], [5/7,false,5.5,5.5,-90], [3/7,false,5.5,3.5,180],
  [0,false,2.5,3.5,180]
]){
  const p=cartPose(bend,t,forward);
  assert.equal(p.x,x);assert.equal(p.z,z);
  assert.equal((p.heading*180/Math.PI+360)%360,(degrees+360)%360);
}
const slope={xy:[0,1,1,0],along:[0,Math.SQRT2]};
assert.equal(cartPose(slope,.5,true).heading,-Math.PI/4);
assert.equal(cartPose(slope,.5,false).heading,3*Math.PI/4);

assert.equal(cargoLabel(16,"Grain").text,"16 × Grain");
assert.equal(cargoLabel(8.5,"Iron Ore").quantity,"8.5");
assert.equal(cargoLabel(8.5,"Iron Ore").text,"Iron Ore · 8.5 trade units · 8 whole items");
assert.equal(cargoLabel(8.9999,"Ore").quantity,"8.999");
assert.equal(cargoLabel(.8,"Ore").quantity,"0.8");
assert.match(cargoLabel(1.5,"Ore").text,/1 whole item$/);
assert.match(cargoLabel(.0001,"Ore").text,/<0.001 trade units.*no whole items/);
const defaults=new URL("../../mods/exile-commons/src/main/resources/data/exile_commons/exile/economy/defaults.json",import.meta.url);
const {commodities}=JSON.parse(readFileSync(defaults,"utf8"));
const icons=new Set(Array.from(tradeBar.matchAll(/data-good="([^"]+)"/g),m=>m[1]));
for(const id of [...Object.keys(commodities),"parcel"])assert.ok(icons.has(id),"Missing cargo icon for "+id);
console.log("PASS caravan bearings, inventory, fractional trade balances and commodity coverage");
