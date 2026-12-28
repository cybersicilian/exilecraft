import assert from "node:assert/strict";
import {mapEvents,stops,publishMap} from "./map_history.mjs";

const war={attacker:"Alder",defender:"Reed",cause:"CLAIM",goal:"Fort",role:"Attack",score:30,seasons:2};
const calm={ruler:"Anna",wars:[]};
const battle={ruler:"Rana",wars:[war]};
const bay=["Bay","North","Alder",14,0],hill=["Hill","North","Alder",14,0];
const captured=["Hill","South","Reed",11,1],salt=["Salt","South","Reed",11,1];
function frame(areas,profiles,tiles=[[0,256,512+32],[1,512]]){
  return {tiles:[[-16,0,1,"F".repeat(256)],[0,0,1,"F".repeat(256)]],territory:{areas,tiles,profiles}};
}
const first=frame([bay,hill],[calm]);
const next=frame([bay,captured],[battle,{...calm,wars:[{...war,role:"Defence"}]}]);
const changes=mapEvents(first,next);
assert.deepEqual(changes,[
  {kind:"start",count:1,lines:["Alder vs Reed · Fort"]},
  {kind:"ruler",count:1,lines:["North · Anna → Rana"]},
  {kind:"land",count:1,lines:["Hill · Alder → Reed"]}
]);
assert.equal(mapEvents(next,first)[0].kind,"end");
assert.deepEqual(mapEvents(first,frame([bay,hill],[battle])).map(e=>e.count),[1,1]);
assert.deepEqual(mapEvents(null,next),[]);
assert.deepEqual(mapEvents(first,frame([bay,hill],[{ruler:"Unknown",wars:[]}])),[]);
// Both the area and tile tables changed order. War progress is not a new war.
const reordered=frame([captured,bay],[{...battle,wars:[{...war,score:70,seasons:5}]},calm],[[1,512,256+32],[0,256]]);
reordered.tiles.reverse();
assert.deepEqual(mapEvents(next,reordered),[]);
// Distinct stretches of the same chunk, missing reports and new discoveries.
const partial=frame([hill],[calm],[[0,256,32]]);
const discovered=frame([captured],[calm,calm],[[0,0,512+32]]);
assert.deepEqual(mapEvents(partial,discovered),[]);
assert.deepEqual(mapEvents(discovered,partial),[]);
assert.deepEqual(mapEvents(first,frame([bay,salt],[calm,calm])),[]);
assert.deepEqual(mapEvents(first,frame([bay,["Hill",null,null,null]],[calm])),[]);
assert.equal(mapEvents(first,frame([bay,["Hill","Unclaimed",null,null]],[calm]))[0].kind,"land");
assert.deepEqual(mapEvents(next,frame([bay.slice(0,4),captured.slice(0,4)],[])),[]);
const other={...war,attacker:"Pine",defender:"Birch",role:"Attack ally"};
assert.deepEqual(mapEvents(first,frame([bay,hill],[{...calm,wars:[other]}])),[]);
const many=Array.from({length:100},(_,i)=>({...war,goal:"Fort "+i}));
const [batch]=mapEvents(first,frame([bay,hill],[{...calm,wars:many}]));
assert.equal(batch.count,100);assert.equal(batch.lines.length,2);

// A Live date takes over the newest marker until the clock advances. Chronicle
// reports are unrelated to territorial events. Replacing a world resets both.
let saved;
const bucket={get:async()=>saved,put:async(key,value,options)=>{
  if(key==="current")saved={...options,json:async()=>JSON.parse(value)};
}};
async function publish(day,atlas,series="a"){
  await publishMap(bucket,"current",{atlas,day,minute:0,saved:day,events:[{text:"Chronicle"}]},series.repeat(32));
  return stops(await saved.json());
}
assert.deepEqual((await publish(1,first))[0].events,[]);
const live=await publish(2,next);
assert.equal(live.length,2);assert.equal(live[1].id,undefined);assert.deepEqual(live[1].events,changes);
const advanced=await publish(3,next);
assert(advanced[1].id);assert.deepEqual(advanced[1].events,changes);assert.equal(advanced[2].events,undefined);
assert.deepEqual((await publish(4,first,"b"))[0].events,[]);
console.log("PASS war, succession and land changes, partial visibility, survey reordering, Live and reset");
