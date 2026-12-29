// Run the same request through the game rules natively and the website worker.
// Only counts and errors are logged. Private game exports stay on this machine.
import {readFileSync} from "node:fs";
import {spawnSync} from "node:child_process";
import assert from "node:assert/strict";
import engine from "../view/js/observatory-engine.mjs";
import {replayWorker} from "../view/js/observatory.mjs";

const [native,source,download]=process.argv.slice(2);
assert.ok(native,"Pass the path to the native replay example");
const snapshot=JSON.parse(readFileSync(source||new URL("../view/economy-sample.json",import.meta.url)));
const compiled=Buffer.from(engine,"base64");
const bytes=download?readFileSync(download):compiled;
assert.ok(bytes.equals(compiled),"The served engine differs from this revision");
const module=await WebAssembly.compile(bytes);
let result;
globalThis.self={postMessage:r=>{result=r}};
replayWorker();
// A real world can have empty stores in every market. Perturb demand there.
const stocked=snapshot.towns.some(t=>t.market.some(q=>q.stock>0));
const usable=q=>stocked?q.stock>0:q.target>0;
const town=snapshot.towns.findIndex(t=>t.market.some(usable));
assert.ok(town>=0,"No market with stock or demand to shock");
const good=snapshot.towns[town].market.find(usable).good;
const shock=stocked?{stock:50,money:150,dividend:1,tax:10}:{demand:150,money:150};
let numbers=0,maxError=0,leaves=0;
function check(a,b){
  if(typeof a==="number"){
    assert.ok(Number.isFinite(a)&&Number.isFinite(b),"Invalid numeric result");
    const delta=Math.abs(a-b);
    const exact=Number.isInteger(a)||Number.isInteger(b);
    assert.ok(delta<=(exact?0:1e-12*Math.max(1,Math.abs(a),Math.abs(b))),"Numeric mismatch");
    maxError=Math.max(maxError,delta);
    numbers++;
  }else if(a && typeof a==="object"){
    assert.ok(b&&typeof b==="object"&&Array.isArray(a)===Array.isArray(b));
    assert.ok(Object.keys(a).length===Object.keys(b).length);
    for(const k of Object.keys(a)){
      assert.ok(Object.hasOwn(b,k));
      check(a[k],b[k]);
    }
    return;
  }else assert.ok(a===b,"Value mismatch");
  leaves++;
}
for(const change of [{},shock]){
  const request={snapshot,town,good,days:3,change};
  const input=JSON.stringify(request);
  const proc=spawnSync(native,[],{input,maxBuffer:128*1024*1024});
  assert.ok(proc.status===0,"Native replay failed");
  result=undefined;
  await self.onmessage({data:{module,request}});
  assert.ok(result&&!result.error,"Worker replay failed");
  check(JSON.parse(proc.stdout),result);
  console.log("Opening prices",result.opening);
  if(!snapshot.sample)assert.equal(result.opening.mismatches,0,"Opening game prices differ");
  assert.equal(result.baseline.length,3);
  assert.equal(result.scenario.length,3);
  const same=JSON.stringify(result.baseline)===JSON.stringify(result.scenario);
  assert.equal(same,change!==shock,"Unexpected scenario response");
}
console.log({day:snapshot.day,sample:!!snapshot.sample,shock,towns:snapshot.towns.length,leaves,numbers,maxError});
