import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {runInNewContext} from "node:vm";
import {marketLocations,tradeData,tradeBar,tradeClient} from "./map_trade.mjs";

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

// Market sites refer to discoveries. Keep matches on their own layer and do not
// assign a neighbouring village's name merely because its pin is close.
{
  const surface="minecraft:overworld",cave="minecraft:the_nether";
  const globe={[surface]:{name:"Overworld"},[cave]:{name:"Nether"}};
  const market=(tile,site=null,layer=surface)=>({tile,site,layer,quotes:[]});
  const s={sites:[{name:"Salt Bay",kind:"Village"},{name:"Dawn Hill",kind:"Landmark"},
      {name:"Southwatch",kind:"Village"},{name:"Unmapped",kind:"Village"}],
    atlas:{tiles:[[0,0],[96,0],[512,-16]],pins:[[0,8,8],[1,105,0],[2,48,8]],
      layers:{[cave]:{tiles:[[0,0]],pins:[]}}},
    economy:{markets:[market(0),market(1),market(2),market(0,null,cave)],routes:[]},trade:{runs:[]}};
  const labels=()=>marketLocations(s,globe).map(m=>m.name);
  assert.deepEqual(labels(),["Salt Bay","Near Dawn Hill","Overworld · X 520 · Z -8","Nether · X 8 · Z 8"]);
  assert.deepEqual(tradeData(s,globe).markets.map(m=>m.name),labels());
  s.economy.markets[0].site=2;
  assert.equal(labels()[0],"Southwatch");
  s.economy.markets[0].site=null;
  s.atlas.pins.reverse();
  assert.equal(labels()[0],"Salt Bay");
  s.atlas.pins.push([0,104,8]);
  assert.deepEqual(labels().slice(0,2),["Salt Bay · Overworld · X 8 · Z 8","Salt Bay · Overworld · X 104 · Z 8"]);
  s.atlas.pins=[[2,48,8]];
  assert.equal(labels()[0],"Near Southwatch · Overworld · X 8 · Z 8");
}
console.log("PASS market labels, pinned settlements, nearby features, duplicate names and layer isolation");
