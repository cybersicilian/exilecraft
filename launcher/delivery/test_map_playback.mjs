// Run the shipped browser controller with an explicit clock and deferred survey responses.
import assert from "node:assert/strict";
import {runInNewContext} from "node:vm";
import {timeClient} from "./map_history.mjs";

class Element extends EventTarget {
  attrs=new Map();
  children=[];
  style={};
  dataset={};
  clientWidth=400;
  replaceChildren(){this.children=[]}
  append(...items){this.children.push(...items)}
  focus(){}
  setAttribute(k,v){this.attrs.set(k,v)}
  getAttribute(k){return this.attrs.get(k)}
  removeAttribute(k){this.attrs.delete(k)}
  toggleAttribute(k,v){if(v)this.setAttribute(k,"");else this.removeAttribute(k)}
  querySelector(){return new Element()}
}
const document=new Element(),queue=[],timers=new Set();
document.createElement=()=>new Element();
class ResizeObserver {
  constructor(layout){this.layout=layout}
  observe(){this.layout()}
  disconnect(){}
}
const mapTime=runInNewContext(timeClient+"\nmapTime",{
  document,AbortController,ResizeObserver,
  setTimeout(fn,ms){const t={fn,ms};timers.add(t);return t},
  clearTimeout(t){timers.delete(t)},
  fetch(url,{signal}){
    return new Promise(resolve=>queue.push({url,signal,respond:ok=>resolve({ok,json:async()=>({url})})}));
  }
});
const settled=()=>new Promise(resolve=>setImmediate(resolve));
function advance(delay){
  assert.equal(timers.size,1);
  const [timer]=timers;timers.delete(timer);
  assert.equal(timer.ms,delay);
  timer.fn();
}
function setup(n,events=[],prefix=""){
  const bar=new Element(),buttons=Array.from({length:5},()=>new Element());
  const fields={input:new Element(),output:new Element(),select:new Element()};
  fields.select.value="1";
  for(const key of [".survey-marks",".event-list",".event-summary"])fields[key]=new Element();
  bar.querySelector=k=>fields[k];bar.querySelectorAll=()=>buttons;
  const state={layer:"surface",off:[]},shown=[];
  const stops=Array.from({length:n},(_,i)=>({id:i===n-1?undefined:prefix+i,text:"Day "+i}));
  for(const i of events)stops[i].events=[{kind:"ruler",lines:["A → B"],count:1}];
  const control=mapTime(bar,stops,state,"surface",frame=>shown.push(frame?.url??"Live"),()=>{});
  return {control,state,shown,marks:fields[".survey-marks"].children,play:buttons[1],speed:fields.select,slider:fields.input};
}

const single=setup(1);
assert(single.play.disabled&&single.slider.disabled&&single.speed.disabled);
single.control.cancel();

const {control,state,play,speed,slider,shown}=setup(4);
play.onclick();
const first=queue.shift();
play.onclick();
assert(first.signal.aborted);
first.respond(true);await settled();
assert.deepEqual(shown,[]);

play.onclick();queue.shift().respond(true);await settled();
assert.equal(state.era,"0");
advance(2000); // Next frame still in flight. No extra ticks or mismatched dates.
assert.equal(timers.size,0);assert.equal(slider.value,0);
queue.shift().respond(true);await settled();
assert.equal(state.era,"1");
speed.value="0.5";speed.onchange();
advance(4000);
queue.shift().respond(false);await settled();
assert(!state.playing);assert.equal(slider.value,1);

play.onclick();speed.value="2";speed.onchange();
queue.shift().respond(true);await settled();
advance(1000);await settled();
assert.equal(state.era,"2");
speed.value="4";speed.onchange();
advance(500);await settled();
assert(!state.playing);assert.equal(timers.size,0);
assert.deepEqual(shown,["0","1","2"].map(id=>"/world/map.json?id="+id).concat("Live"));

play.onclick();slider.value=1;slider.oninput();
assert(!state.playing);assert.equal(state.era,"1");
play.onclick();document.hidden=true;document.dispatchEvent(new Event("visibilitychange"));
assert(!state.playing);assert.equal(timers.size,0);
document.hidden=false;play.onclick();control.cancel();
assert.equal(timers.size,0);
console.log("PASS playback cadence, delayed responses, cancellation, visibility and Live");

const jump=setup(6,[4,5],"jump-");
assert.equal(jump.marks.length,2);
assert.match(jump.marks[0].title,/Day 4.*Ruler changed.*A → B/);
jump.play.onclick();
const prefetch=queue.shift();
jump.marks[0].onclick();
assert(prefetch.signal.aborted&&!jump.state.playing);
assert.equal(jump.marks[1].getAttribute("aria-current"),"true");
queue.shift().respond(true);await settled();
assert.equal(jump.marks[0].getAttribute("aria-current"),"true");
assert.equal(jump.state.era,"jump-4");
jump.marks[1].onclick();
prefetch.respond(true);await settled();
assert.deepEqual(jump.shown,["/world/map.json?id=jump-4","Live"]);
jump.control.cancel();
console.log("PASS event jumps pause playback, discard stale requests and return to Live");
