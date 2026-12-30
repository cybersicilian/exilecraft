// Monetary units, absolute quantities and unavailable prices stay distinct.
import assert from "node:assert/strict";
import {money,spoken,split} from "../../launcher/delivery/desk_view.mjs";
import {optionChains,sessions} from "../../launcher/delivery/finance_history.mjs";

for(const [total,label] of [
  [0,"0 garnet beads"],[1,"1 garnet bead"],[-11,"minus 11 garnet beads"],
  [101,"1 topaz bead, 1 garnet bead"],[-12000,"minus 1 sapphire bead, 20 topaz beads"],
  [1_020_304,"1 diamond bead, 2 sapphire beads, 3 topaz beads, 4 garnet beads"]
]){
  assert.equal(spoken(total),label);
  assert(money(total).includes('aria-label="'+label+'"'));
  assert.equal(money(total).includes("−"),total<0);
}
for(const n of [0,1,99,100,9999,10000,999999,1000000,10**12,Number.MAX_SAFE_INTEGER]){
  assert.equal(split(n).reduce((sum,[i,count])=>sum+count*100**(3-i),0),n);
}
for(const missing of [null,undefined,"0",1.3,NaN,Infinity,Number.MAX_SAFE_INTEGER+1])
  assert.equal(money(missing),"—");
const quote={daily:[[3,100,10,1],[2,99,1,0]],tape:[]};
const markup=sessions(quote,"Common",3,String,()=>"");
assert(markup.includes('aria-label="Common · Days 2–3 · Close 1 topaz bead. Price above volume."'));
assert(markup.includes("close 1 topaz bead · volume 10"));
assert(!markup.includes('aria-label="10 garnet beads"'));
const issuer={id:2,market:4,kind:"SHOP",common:quote,terms:[["CALL","c2",2,100,301,6,false]]};
const options=optionChains([issuer],new Map([[4,"Market"]]),3,String,()=>"Charter");
assert(options.includes("Call premium 3 topaz beads, 1 garnet bead."));
assert(!options.includes("301 garnet"));
assert(options.includes("1 topaz bead"));
assert(!options.includes("2 garnet beads"));
console.log("PASS gem units, zero, loss, missing, large sums, chart descriptions and option quote separation");
