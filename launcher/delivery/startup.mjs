import {secret} from "./friends.mjs";

const states=new Set(["opening","loading","core","joined","exit","oom","timeout","failed"]);
const fields=["session","build","seq","seconds","state","working","peak","free","minFree","heap","heapMax","exit"];
const sid=/^[0-9a-f]{16}$/;
const within=(v,min,max)=>Number.isSafeInteger(v) && v>=min && v<=max;
const reply=(status,body=null)=>new Response(body,{status,headers:{
  "Cache-Control":"private, no-store","Content-Type":"application/json","X-Content-Type-Options":"nosniff"}});

export function valid(s) {
  return s && typeof s==="object" && Object.keys(s).length===fields.length &&
    typeof s.session==="string" && sid.test(s.session) && typeof s.build==="string" &&
    /^[0-9a-f]{64}$/.test(s.build) && states.has(s.state) && within(s.seq,1,500) &&
    within(s.seconds,0,2800) && within(s.exit,-1,4294967295) &&
    ["working","peak","free","minFree","heap","heapMax"].every(k=>within(s[k],-1,2**48)) &&
    s.peak>=s.working && (s.free<0 || (s.minFree>=0 && s.minFree<=s.free)) && s.heap<=s.heapMax;
}

// The invitation has write access only. Never accept a user-selected destination or unstructured logs.
export async function startup(request,env,operator,id) {
  if (env.IDENTITY_MODE!=="launcher") return reply(404);
  const now=Math.floor(Date.now()/1000), cutoff=now-7*86400;
  const db=env.DB;
  if (request.method==="GET") {
    if (!operator) return reply(403);
    if (id!==undefined && !sid.test(id)) return reply(400);
    const stmt=id===undefined ?
      db.prepare("SELECT session, MAX(seq) AS seq, received, body FROM trial_startup WHERE received>=? GROUP BY session ORDER BY received DESC LIMIT 50").bind(cutoff) :
      db.prepare("SELECT received,body FROM trial_startup WHERE session=? AND received>=? ORDER BY seq LIMIT 500").bind(id,cutoff);
    const {results}=await stmt.all();
    return reply(200,JSON.stringify(results.map(r=>({received:r.received,...JSON.parse(r.body)}))));
  }
  if (request.method!=="POST" || id!==undefined) return reply(405);
  if (!secret(request.headers.get("Authorization"),env.TRIAL_WRITE)) return reply(403);
  const n=Number(request.headers.get("Content-Length"));
  if (!within(n,1,768)) return reply(413);
  let s;
  try {
    const data=await request.arrayBuffer();
    if (data.byteLength!==n) return reply(400);
    s=JSON.parse(new TextDecoder().decode(data));
    if (!valid(s)) return reply(400);
  } catch { return reply(400); }
  await db.batch([
    db.prepare("INSERT OR IGNORE INTO trial_startup(session,seq,received,body) VALUES (?,?,?,?)")
      .bind(s.session,s.seq,now,JSON.stringify(s)),
    db.prepare("DELETE FROM trial_startup WHERE received<?").bind(cutoff),
    db.prepare("DELETE FROM trial_startup WHERE rowid IN (SELECT rowid FROM trial_startup ORDER BY received DESC LIMIT -1 OFFSET 10000)")
  ]);
  return reply(204);
}
