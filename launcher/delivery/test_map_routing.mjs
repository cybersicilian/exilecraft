// Run the shipped routing worker against known geography. No game, browser or network.
import assert from 'node:assert/strict';
import {runInNewContext} from 'node:vm';
import {routingClient} from './map_routing.mjs';
import {planClient} from './map_plan.mjs';

const make=runInNewContext(routingClient+'\n;walkingMap',{self:{}});
const roads=runInNewContext(planClient+'\n;walkingRoads',{});
const grid=fn=>Array.from({length:256},(_,i)=>fn(i%16,i>>4)).join('');
const tile='F'.repeat(256);
const route=(ink=tile,walk=[],roads=[])=>make({tiles:[[0,0,1,ink]],walk,roads});
const a=[1,8],b=[14,8];
const types=['road','trail','river','train','barge','sea lane','road','road'];
const trade={markets:[{layer:'A'},{layer:'B'}],routes:types.map((kind,i)=>({kind,a:+(i===6),sea:i===7})),
  runs:types.map((_,i)=>[i,[1,8,1,5,14,5,14,8]])};
const land=roads(trade,'A');
assert.equal(land.length,2);
assert.equal(land[0][0],true);
assert.equal(land[1][0],false);
assert.equal(roads(null,'A').length,0);
const road=route(tile,[],land);
assert(road(a,b).onRoad>12);
assert(road(a,b).distance>13);
assert.equal(road(a,b,true).distance,13);
assert.equal(road(a,b,true).onRoad,0);
assert.equal(road(a,b,false,1).error,'Search limit');
assert.equal(road(b,a).distance,road(a,b).distance);
const broken=route(tile,[],[[true,[1,8,4,8]],[true,[11,8,14,8]]]);
assert.equal(broken(a,b).onRoad,6);
const paved=route(tile,[[0,grid((x,z)=>z===6?'Q':'A')]]);
assert(paved(a,b).onRoad>=9);
assert.equal(paved(a,b).estimated,false);
const woods=route(grid((x,z)=>x>3&&x<12&&z===8?'J':'F'));
assert(woods(a,b).distance>13);
assert.equal(woods(a,b,true).distance,13);
for(const hazard of ['.','b','f']){
  const barrier=grid((x,z)=>x===7?hazard:'F');
  assert(route(barrier,[],land)(a,b).error);
  const bridge=grid((x,z)=>x===7&&z!==4?hazard:'F');
  const detour=route(bridge)(a,b);
  assert(detour.distance>13);
  assert(detour.line.some((v,i)=>i%2&&v===4));
  assert(route(barrier)([7,7],b).start);
}
// No cutting across diagonal fog, low headroom or a two-block rise.
assert(route(grid((x,z)=>x===z?'F':'.'))([0,0],[1,1]).error);
for(const code of ['D','g']){
  const cliff=route(tile,[[0,grid(x=>x===7?code:'A')]],land);
  assert(cliff(a,b).error);
  assert(cliff(b,a,true).error);
}
const slope=route(tile,[[0,grid(x=>x===7?'B':'A')]]);
assert.equal(slope(a,b).climb,1);
assert.equal(slope(b,a).climb,0);
const steps=route(tile,[[0,grid((x,z)=>x===1?(z===1?'F':'B'):(z===1?'E':'A'))]]);
assert.equal(steps([0,0],[1,1]).distance,2);
const seam=make({tiles:[[-16,0,1,tile],[0,0,1,tile]],walk:[[0,'A'],[1,grid(x=>x===0?'D':'A')]],roads:[]});
assert(seam([-1,7],[0,7]).error);
const mixed=make({tiles:[[-16,0,2,'F'.repeat(16384)],[0,0,1,grid(x=>x===0?'f':'.')]],walk:[],roads:[]});
assert.equal(mixed([-4,7],[3,7]).estimated,true);
assert(mixed([-4,7],[3,7]).distance>7);
console.log('PASS walking costs, roads, barriers, corners, slopes, sheet fallback, seams and bounded search');
