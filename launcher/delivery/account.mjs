// The game authenticates the player. Browser sessions have no delivery or operator privileges.
import {digest,hex,id,secret} from "./friends.mjs";

const lifetime=7*24*60*60;
const cookie="__Host-exilecraft";
const headers={"Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff",
  "Referrer-Policy":"no-referrer","Cross-Origin-Resource-Policy":"same-origin"};
const reply=(status,value={},extra={})=>Response.json(value,{status,headers:{...headers,...extra}});
const random=()=>hex(crypto.getRandomValues(new Uint8Array(32)));
const token=value=>typeof value==="string" && /^[a-f0-9]{64}$/.test(value);
const setCookie=value=>({"Set-Cookie":cookie+"="+value+"; Path=/; Secure; HttpOnly; SameSite=Lax; Max-Age="+(value?lifetime:0)});

export function websiteEnabled(env) {
  return env.WEBSITE_ENABLED==="1" && !!env.WEBSITE_ISSUER;
}

async function body(req) {
  const size=Number(req.headers.get("Content-Length"));
  if (!(size>0 && size<=512) || req.headers.get("Content-Type")!=="application/json") return null;
  try {return await req.json()} catch {return null}
}

async function issue(req,env) {
  if (!secret(req.headers.get("Authorization"),env.WEBSITE_ISSUER)) return reply(403);
  const profile=await body(req);
  if (typeof profile?.name!=="string" || !/^[A-Za-z0-9_]{1,16}$/.test(profile.name)) return reply(400);
  let uuid;
  try {uuid=id("minecraft",profile.uuid)} catch {return reply(400)}
  const direct=Object.hasOwn(profile,"proof");
  if (direct && !token(profile.proof)) return reply(400);
  const ticket=direct?null:random(),now=Date.now();
  // Separate namespaces prevent a copied chat link from becoming a one-click ticket.
  const key=direct?await digest("play:"+profile.proof):await digest(ticket);
  await env.DB.batch([
    env.DB.prepare("DELETE FROM website_access WHERE expires<=?").bind(now),
    env.DB.prepare("DELETE FROM website_access WHERE uuid=? AND kind='ticket'").bind(uuid),
    env.DB.prepare("INSERT INTO website_access(digest,uuid,name,kind,expires) VALUES(?,?,?,'ticket',?)")
      .bind(key,uuid,profile.name,now+(direct?60000:120000))
  ]);
  return new Response(ticket,{status:direct?204:200,headers});
}

// Private identity for website features. Never put the UUID in a public report or use a map name for authorization.
export async function websitePlayer(req,db) {
  const key=await sessionKey(req);
  if (!key) return null;
  return db.prepare("SELECT uuid,name,expires FROM website_access WHERE digest=? AND kind='session' AND expires>?")
    .bind(key,Date.now()).first();
}

async function sessionKey(req){
  const raw=(req.headers.get("Cookie")||"").split(/;\s*/).find(pair=>pair.startsWith(cookie+"="))?.slice(cookie.length+1);
  return token(raw)?digest(raw):null;
}

export async function account(req,env,url) {
  if (!websiteEnabled(env) || url.search) return reply(404);
  const action=url.pathname.slice("/v1/account/".length);
  if (action==="issue") return req.method==="POST"?issue(req,env):reply(405);
  if (action==="me" && req.method==="GET") {
    const player=await websitePlayer(req,env.DB);
    return reply(200,player?{name:player.name,expires:player.expires}:{});
  }
  if (req.method!=="POST") return reply(405);
  if (req.headers.get("Origin")!==url.origin || req.headers.get("X-Exilecraft")!=="website") return reply(403);
  const db=env.DB;
  if (action==="logout") {
    const key=await sessionKey(req);
    if (key) await db.prepare("DELETE FROM website_access WHERE digest=? AND kind='session'").bind(key).run();
    return reply(200,{},setCookie(""));
  }
  if (!["preview","connect","launch"].includes(action)) return reply(404);
  const data=await body(req);
  if (!token(data?.ticket)) return reply(400);
  const direct=data.source==="play";
  if (action==="launch" && !direct) return reply(400);
  const hash=await digest(data.ticket);
  const key=direct?await digest("play:"+hash):hash,now=Date.now();
  if (action==="launch") {
    const current=await websitePlayer(req,db);
    if (current) {
      const target=await db.prepare("SELECT uuid,name FROM website_access WHERE digest=? AND kind='ticket' AND expires>?")
        .bind(key,now).first();
      if (!target) return reply(410);
      if (current.uuid!==target.uuid) return reply(409,{name:target.name,current:current.name});
    }
  }
  if (action==="preview") {
    const row=await db.prepare("SELECT name FROM website_access WHERE digest=? AND kind='ticket' AND expires>?")
      .bind(key,now).first();
    return row?reply(200,row):reply(410);
  }
  // One conditional write rotates the secret and consumes the ticket even across concurrent tabs.
  const session=random(),expires=now+lifetime*1000;
  const row=await db.prepare(`UPDATE website_access SET digest=?,kind='session',expires=?
    WHERE digest=? AND kind='ticket' AND expires>? RETURNING name,expires`)
    .bind(await digest(session),expires,key,now).first();
  if (!row) return reply(410);
  const previous=await sessionKey(req);
  if (previous) await db.prepare("DELETE FROM website_access WHERE digest=? AND kind='session'").bind(previous).run();
  return reply(200,row,setCookie(session));
}
