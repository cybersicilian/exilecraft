import {secret} from "./friends.mjs";
import {almanac,live} from "./almanac.mjs";

const key="world/current.json";
const headers={"Cache-Control":"no-store","X-Content-Type-Options":"nosniff","Referrer-Policy":"no-referrer",
  "X-Robots-Tag":"noindex, nofollow","Content-Security-Policy":"default-src 'none'; img-src 'self'; style-src 'unsafe-inline'; script-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'"};
const empty=status=>new Response(null,{status,headers});
const integer=(n,min=0,max=Number.MAX_SAFE_INTEGER)=>Number.isSafeInteger(n)&&n>=min&&n<=max;
const name=s=>typeof s==="string" && /^[\p{L}][\p{L} .’'–-]{0,71}$/u.test(s);
const row=(obj,fields)=>obj && Object.keys(obj).length===fields.length && fields.every(k=>Object.hasOwn(obj,k));
const list=(a,n,test)=>Array.isArray(a) && a.length<=n && a.every(test);
const date=n=>integer(n,-10000000,10000000);

// Reject unknown fields at every level. The public route cannot select arbitrary bucket keys.
export function valid(s) {
  return row(s,["online","day","date","minute","distance","weather","sites","events","items","totals","saved"]) &&
    list(s.online,2,n=>integer(n,0,10000)) && s.online.length===2 && s.online[1]>0 &&
    integer(s.day) && (s.date===null||date(s.date)) && integer(s.minute,0,1439) && integer(s.distance) &&
    ["Clear","Rain","Thunder"].includes(s.weather) && integer(s.saved) &&
    list(s.sites,250,r=>row(r,["name","kind","day"]) && name(r.name) && integer(r.day) &&
      ["Region","River","Peak","Lake","Sea","Village","Land","Landmark"].includes(r.kind)) &&
    list(s.events,250,r=>row(r,["day","text"]) && date(r.day) && typeof r.text==="string" &&
      /^[\p{L} .,;’'–-]{1,220}$/u.test(r.text)) &&
    list(s.items,500,r=>row(r,["kind","name","count"]) && name(r.name) && integer(r.count,1) &&
      ["Blocks","Creatures","Crafts"].includes(r.kind)) &&
    list(s.totals,3,n=>integer(n)) && s.totals.length===3 &&
    [s.sites,s.events,s.items].every((rows,i)=>s.totals[i]>=rows.length);
}

export async function world(req,env,path) {
  if (path==="/v1/world/snapshot") {
    if (req.method!=="PUT") return empty(405);
    if (!secret(req.headers.get("Authorization"),env.WORLD_WRITE)) return empty(403);
    const size=Number(req.headers.get("Content-Length"));
    if (!integer(size,2,200000)) return empty(413);
    let payload;
    try {payload=await req.json(); if (!valid(payload)) return empty(400);}
    catch {return empty(400);}
    await env.PACK.put(key,JSON.stringify({...payload,updated:Math.floor(Date.now()/1000)}));
    return empty(204);
  }
  if (!["GET","HEAD"].includes(req.method)) return empty(405);
  const reply=(body,type)=>new Response(req.method==="HEAD"?null:body,{headers:{...headers,"Content-Type":type+"; charset=utf-8"}});
  if (path==="/world/live.js") return reply(live,"text/javascript");
  const file=await env.PACK.get(key);
  const snapshot=file?await file.json():null;
  if (path==="/world/snapshot.json") return reply(JSON.stringify(snapshot),"application/json");
  return reply(almanac(snapshot),"text/html");
}
