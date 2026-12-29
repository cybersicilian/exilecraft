import {marketLocations} from "./map_trade.mjs";
import {globe} from "./atlas.mjs";
import {mount,replayWorker} from "../../libs/exile-sim/view/js/observatory.mjs";
import engine from "../../libs/exile-sim/view/js/observatory-engine.mjs";
import {navigation,style} from "./almanac.mjs";

const root="/economy/observatory";
const paths=[root,root+".js",root+"-worker.js",root+".wasm"];

// Never expose save files or an arbitrary database proxy. Only the existing public board
// endpoint can be read. A private export stays in the browser, even during a replay.
async function start(attach,locations,layers){
  const bytes=await (await fetch("/economy/observatory.wasm")).arrayBuffer();
  await attach(document.querySelector("#observatory"),{bytes,worker:"/economy/observatory-worker.js",latest:async()=>{
    const report=await (await fetch("/world/snapshot.json")).json();
    const e=report?.economy;
    const places=e?locations(report,layers):[];
    return [e&&{day:e.day,markets:e.markets.map((m,i)=>({quotes:m.quotes,
      name:places[i].name}))},"Shared Map · "+places.length+" Visible Market"+(places.length===1?"":"s")];
  }});
}

export function observatory(req,path){
  if(!paths.includes(path))return;
  if(!["GET","HEAD"].includes(req.method))return new Response(null,{status:405});
  const send=(type,body)=>new Response(req.method==="HEAD"?null:body,{headers:{
    "Content-Type":type,"X-Content-Type-Options":"nosniff","Cache-Control":"no-store",
    "Referrer-Policy":"no-referrer","X-Robots-Tag":"noindex, nofollow",
    "Content-Security-Policy":"default-src 'none'; style-src 'unsafe-inline'; script-src 'self' 'wasm-unsafe-eval'; worker-src 'self'; connect-src 'self'; img-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"
  }});
  if(path===root+".wasm")return send("application/wasm",Uint8Array.from(atob(engine),c=>c.charCodeAt(0)));
  if(path===root+".js")return send("text/javascript; charset=utf-8","("+start.toString()+")("+mount.toString()+","+marketLocations.toString()+","+JSON.stringify(globe)+").catch(()=>document.querySelector('#observatory').textContent='Could not load the economic rules. Reload to retry.');");
  if(path===root+"-worker.js")return send("text/javascript; charset=utf-8","("+replayWorker.toString()+")();");
  return send("text/html; charset=utf-8",`<!doctype html><html lang="en"><meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1"><title>Economic Observatory · Exilecraft</title>
  <style>${style}</style><body>${navigation("economy")}<div id="observatory">Loading economic rules…</div>
  <script type="module" src="/economy/observatory.js"></script></body></html>`);
}
