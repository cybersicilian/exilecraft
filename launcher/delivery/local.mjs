// No login, live bindings, persistent storage or outbound network. Only the test harness supplies fake providers.
import {Miniflare, Response} from "miniflare";
import {readFileSync} from "node:fs";
const cfg = JSON.parse(readFileSync(process.argv[2], "utf8"));
const javaId="a".repeat(32), msId="b".repeat(16);
async function provider(req) {
  const url = new URL(req.url);
  const route = url.host+url.pathname;
  const auth = req.headers.get("Authorization");
  if (route==="login.microsoftonline.com/consumers/oauth2/v2.0/token") {
    const body = new URLSearchParams(await req.text());
    const code = body.get("code");
    if (["approved","nojava","unlisted"].includes(code) && body.get("client_id")===cfg.client)
      return Response.json({access_token:code});
  }
  if (route==="graph.microsoft.com/v1.0/me" && auth==="Bearer approved")
    return Response.json({id:msId});
  if (route==="user.auth.xboxlive.com/user/authenticate")
    return Response.json({Token:(await req.json()).Properties.RpsTicket.slice(2)});
  if (route==="xsts.auth.xboxlive.com/xsts/authorize")
    return Response.json({Token:(await req.json()).Properties.UserTokens[0],DisplayClaims:{xui:[{uhs:"1"}]}});
  if (route==="api.minecraftservices.com/authentication/login_with_xbox")
    return Response.json({access_token:(await req.json()).identityToken.split(";")[1]});
  if (route==="api.minecraftservices.com/entitlements/mcstore")
    return Response.json({items:[{name:auth==="Bearer nojava" ? "game_minecraft_bedrock":"game_minecraft"}]});
  if (route==="api.minecraftservices.com/minecraft/profile")
    return Response.json({id:auth==="Bearer approved" ? javaId : "f".repeat(32)});
  if (route==="api.minecraftservices.com/minecraft/profile/lookup/name/Example")
    return Response.json({name:"Example",id:javaId});
  return Response.json({error:"denied"},{status:401});
}
const mf = new Miniflare({
  host:"127.0.0.1",port:0,https:true,httpsKeyPath:cfg.key,httpsCertPath:cfg.cert,
  modules:true,modulesRoot:new URL("../../",import.meta.url).pathname,scriptPath:new URL("worker.mjs",import.meta.url).pathname,
  compatibilityDate:"2025-09-01",r2Buckets:["PACK"],d1Databases:["DB"],outboundService:provider,
  bindings:{WEBSITE_ENABLED:cfg.issuer?"1":"",WEBSITE_ISSUER:cfg.issuer || "",PUBLIC_HOST:"127.0.0.1",WORLD_WRITE:cfg.world || "",SERVER_READ:cfg.server || "",DOWNLOAD_ID:"x".repeat(32),LAUNCHER_READ:cfg.read,OWNER_ID:"fixture",MS_CLIENT_ID:cfg.client,IDENTITY_MODE:cfg.mode,ADMIN_TOKEN:cfg.admin,PUBLISH_TOKEN:cfg.write}
});
const db = await mf.getD1Database("DB");
for (const stmt of readFileSync("schema.sql","utf8").split(";").filter(s=>s.trim()))
  await db.prepare(stmt).run();
console.log((await mf.ready).origin);
for await (const chunk of process.stdin) {
  if (chunk.toString().trim()==="stop") break;
  if (chunk.toString().trim()==="expire") {
    await db.prepare("UPDATE sessions SET expires=0").run();
    await db.prepare("UPDATE website_access SET expires=0").run();
    console.log("expired");
  }
}
await mf.dispose();
