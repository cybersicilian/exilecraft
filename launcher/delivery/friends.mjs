// Browser PKCE proof is exchanged server-side. No identity claims are accepted from the desktop.
const BASE = "https://login.microsoftonline.com/consumers/oauth2/v2.0";
const MC = "https://api.minecraftservices.com";
const modes = {minecraft:"XboxLive.signin", microsoft:"https://graph.microsoft.com/User.Read"};
const headers = {"Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff"};
const reply = (status, value={}) => Response.json(value,{status,headers});
const encoder = new TextEncoder();
export function hex(bytes) {
  return [...new Uint8Array(bytes)].map(n=>n.toString(16).padStart(2,"0")).join("");
}
export async function digest(token) {
  return hex(await crypto.subtle.digest("SHA-256",encoder.encode(token)));
}
export function id(kind,value) {
  if (typeof value !== "string" || !/^(?:[0-9a-f]{16}|[0-9a-f]{32}|[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})$/i.test(value))
    throw new TypeError();
  const result = value.replaceAll("-","").toLowerCase();
  if (kind==="minecraft" && result.length!==32) throw new TypeError();
  return result;
}
async function json(request) {
  if (!request.headers.has("content-length") || Number(request.headers.get("content-length"))>8192)
    throw new TypeError();
  return request.json();
}
export function secret(auth, key) {
  if (!key || key.length<32 || !auth) return false;
  const a=encoder.encode(auth), b=encoder.encode("Bearer "+key);
  return a.length===b.length && crypto.subtle.timingSafeEqual(a,b);
}
export async function authorized(env, auth) {
  if (!/^Bearer [a-f0-9]{64}$/.test(auth||"")) return false;
  const found = await env.DB.prepare(`SELECT 1 AS ok FROM sessions s
    JOIN friends f ON s.kind=f.kind AND s.subject=f.subject
    WHERE s.digest=? AND s.kind=? AND s.expires>?`).bind(
    await digest(auth.slice(7)),env.IDENTITY_MODE,Date.now()).first();
  return found?.ok===1;
}
async function trusted(send, url, init={}) {
  const res = await send(url,{...init,redirect:"manual",cf:{cacheTtl:0}});
  if (!res.ok) throw new Error("provider");
  return res.json();
}
function post(body) {
  return {method:"POST",headers:{"Content-Type":"application/json","Accept":"application/json"},
    body:JSON.stringify(body)};
}
function bearer(token) {
  if (!token || typeof token!=="string") throw new TypeError();
  return {headers:{Authorization:"Bearer "+token}};
}
async function verify(send, env, grant) {
  const kind = env.IDENTITY_MODE;
  if (!Object.hasOwn(modes,kind) || !env.MS_CLIENT_ID) throw new TypeError();
  const {code,verifier,port}=grant;
  if (!Number.isInteger(port) || port<1024 || port>65535 || typeof code!=="string" || !code ||
      !/^[a-zA-Z0-9._~-]{43,128}$/.test(verifier)) throw new TypeError();
  const result = await trusted(send,BASE+"/token",{
    method:"POST", body:new URLSearchParams({client_id:env.MS_CLIENT_ID, code, code_verifier:verifier,
      redirect_uri:"http://localhost:"+port+"/",grant_type:"authorization_code",scope:modes[kind]})
  });
  const ms = bearer(result.access_token);
  if (kind==="microsoft") {
    const me = await trusted(send,"https://graph.microsoft.com/v1.0/me?$select=id",ms);
    return id(kind,me.id);
  }
  const xbl = await trusted(send,"https://user.auth.xboxlive.com/user/authenticate",post({
    Properties:{AuthMethod:"RPS",SiteName:"user.auth.xboxlive.com",RpsTicket:"d="+result.access_token},
    RelyingParty:"http://auth.xboxlive.com", TokenType:"JWT"
  }));
  if (!xbl.Token) throw new TypeError();
  const xsts = await trusted(send,"https://xsts.auth.xboxlive.com/xsts/authorize",post({
    Properties:{SandboxId:"RETAIL",UserTokens:[xbl.Token]},
    RelyingParty:"rp://api.minecraftservices.com/",TokenType:"JWT"
  }));
  const uhs = xsts.DisplayClaims.xui[0].uhs;
  if (!uhs || !xsts.Token) throw new TypeError();
  const game = await trusted(send,MC+"/authentication/login_with_xbox",post({
    identityToken:"XBL3.0 x="+uhs+";"+xsts.Token
  }));
  const auth=bearer(game.access_token);
  const rights = await trusted(send,MC+"/entitlements/mcstore",auth);
  if (!rights.items?.some(x=>["game_minecraft","product_minecraft"].includes(x.name)))
    throw new Error("no Java entitlement");
  const profile = await trusted(send,MC+"/minecraft/profile",auth);
  return id(kind,profile.id);
}
export async function identity(request, env, path, send=fetch) {
  const auth=request.headers.get("Authorization");
  const kind=env.IDENTITY_MODE;
  const db=env.DB;
  if (!Object.hasOwn(modes,kind) || !env.MS_CLIENT_ID || !db) return reply(503);
  if (path==="auth/config" && request.method==="GET")
    return reply(200,{kind,client:env.MS_CLIENT_ID,scope:modes[kind]});
  if (path==="auth/logout" && request.method==="POST") {
    if (auth?.startsWith("Bearer ")) await db.prepare("DELETE FROM sessions WHERE digest=?")
      .bind(await digest(auth.slice(7))).run();
    return reply(200);
  }
  if (path==="auth/exchange" && request.method==="POST") {
    let subject;
    try { subject = await verify(send,env,await json(request)); }
    catch { return reply(401,{error:"verification_failed"}); }
    const token=hex(crypto.getRandomValues(new Uint8Array(32)));
    const now=Date.now(), expires=now+4*3600*1000;
    const [,insert] = await db.batch([
      db.prepare("DELETE FROM sessions WHERE expires<=?").bind(now),
      db.prepare("INSERT INTO sessions SELECT ?,kind,subject,? FROM friends WHERE kind=? AND subject=?")
        .bind(await digest(token),expires,kind,subject)
    ]);
    if (!insert.meta.changes) return reply(403,{error:"not_listed",kind,subject});
    return reply(200,{token,expires,kind,subject});
  }
  if (!secret(auth,env.ADMIN_TOKEN)) return reply(401);
  if (path==="admin/list" && request.method==="GET")
    return reply(200,(await db.prepare("SELECT kind,subject,label FROM friends ORDER BY kind,label").all()).results);
  if (request.method!=="POST") return reply(405);
  const params=await json(request);
  if (path==="admin/revoke") {
    const subject=id(params.kind,params.subject);
    await db.batch([
      db.prepare("DELETE FROM sessions WHERE kind=? AND subject=?").bind(params.kind,subject),
      db.prepare("DELETE FROM friends WHERE kind=? AND subject=?").bind(params.kind,subject)
    ]);
    return reply(200,{revoked:subject});
  }
  if (path==="admin/add" && params.kind===kind) {
    let subject,label;
    if (kind==="minecraft") {
      if (!/^[a-zA-Z0-9_]{1,16}$/.test(params.name)) return reply(400);
      const info = await trusted(send,MC+"/minecraft/profile/lookup/name/"+params.name);
      if (info.name.toLowerCase()!==params.name.toLowerCase()) return reply(400);
      subject=id(kind,info.id);
      label=info.name;
    } else {
      subject=id(kind,params.subject);
      label=subject;
    }
    await db.prepare(`INSERT INTO friends(kind,subject,label) VALUES(?,?,?)
      ON CONFLICT(kind,subject) DO UPDATE SET label=excluded.label`).bind(kind,subject,label).run();
    return reply(200,{kind,subject,label});
  }
  return reply(400);
}
