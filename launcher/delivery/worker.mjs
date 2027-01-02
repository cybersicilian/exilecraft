import {viewPaths} from "./map_photos.mjs";
import {observatory} from "./observatory.mjs";
import {economyPaths} from "./desk_view.mjs";
import {launcherMetadata,packRelease} from "./releases.mjs";
import {account} from "./account.mjs";
import {startup} from "./startup.mjs";
import {world} from "./world.mjs";
import {isPage} from "./page.mjs";
import {download,publishNative} from "./downloads.mjs";
import {serve,part,complete} from "./host.mjs";
import {authorized,identity,secret} from "./friends.mjs";
// Private R2 binding. Immutable objects use SHA-256 keys. Only channel pointers can change.
const HASH = /^[a-f0-9]{64}$/;
const CHANNEL = /^(stable|beta|nightly)$/;
const headers = {"Cache-Control":"private, no-store", "X-Content-Type-Options":"nosniff"};
const response = (status, body = null) => new Response(body, {status, headers});
const data = value => Response.json(value, {headers});
const LIMIT = 32;
const SMALL = 65536;

async function digest(bytes) {
  const sum = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
  return [...sum].map(n => n.toString(16).padStart(2, "0")).join("");
}

async function immutable(bucket, key, hash, bytes) {
  if (await digest(bytes) !== hash) throw new RangeError("Invalid digest");
  await bucket.put(key, bytes, {onlyIf: {etagDoesNotMatch: "*"}, sha256:hash, storageClass:"Standard"});
}

async function bytesOf(request, limit) {
  const n = Number(request.headers.get("content-length"));
  if (!request.headers.has("content-length") || !Number.isSafeInteger(n) || n < 0 || n > limit)
    throw new RangeError("Size limit");
  const bytes = await request.arrayBuffer();
  if (bytes.byteLength !== n) throw new RangeError("Truncated");
  return bytes;
}

async function parse(request) {
  return JSON.parse(new TextDecoder().decode(await bytesOf(request, 8192)));
}

// At most 32 R2 subrequests per client batch, below the free tier's request limit.
async function batch(request, bucket, missing) {
  const ids = await parse(request);
  if (!Array.isArray(ids) || !ids.length || ids.length > LIMIT ||
      !ids.every(h => typeof h === "string" && HASH.test(h))) return response(400);
  if (missing) {
    const found = await Promise.all(ids.map(h => bucket.head("files/" + h)));
    return data(ids.filter((_, i) => !found[i]));
  }
  // Consume each body before releasing its connection. Promise.all preserves frame order.
  const buffers = [];
  async function read(h) {
    const file = await bucket.get("files/" + h);
    if (!file) return response(404);
    if (file.size > SMALL) return response(413);
    return file.arrayBuffer();
  }
  for (let i=0;i<ids.length;i+=5) {
    const group=await Promise.all(ids.slice(i,i+5).map(read));
    const error=group.find(part=>part instanceof Response);
    if (error) return error;
    buffers.push(...group);
  }
  return response(200, new Blob(buffers));
}

// Upload frames are hash (64 ASCII), size (big endian uint32), then bytes.
async function upload(request, bucket) {
  const bytes = await bytesOf(request, LIMIT * (SMALL + 68));
  const view = new DataView(bytes);
  let i = 0, count = 0;
  while (i < bytes.byteLength) {
    const h = new TextDecoder().decode(bytes.slice(i, i+64));
    const size = view.getUint32(i+64);
    i += 68;
    if (!HASH.test(h) || size > SMALL || i+size > bytes.byteLength || ++count > LIMIT) return response(400);
    await immutable(bucket, "files/" + h, h, bytes.slice(i,i+size));
    i += size;
  }
  return response(204);
}

async function setChannel(request, bucket, key, paired, publishedSite) {
  const {manifest, expected, host, expectedHost, versionId, publicNotes, buildTag} = await parse(request);
  if (!HASH.test(manifest) || !(expected === null || HASH.test(expected))) return response(400);
  const stored = await bucket.get("manifests/" + manifest);
  if (!stored) return response(404);
  const actual = (await stored.json()).versionId;
  // #3889. Never accept a caller-supplied version in place of the stored manifest.
  // Only add reviewed [manifest, paired archive] pins after the quantitative checks pass.
  const approvedChemistry = [];
  const protectedPack = /^(?:0\.10\.2|0\.1\.0-alpha\.[0-9]{8}\.10\.2)(?:[-.]|$)/;
  if ((protectedPack.test(actual) || protectedPack.test(versionId)) &&
      !approvedChemistry.some(([m, a]) => m === manifest && (!paired || a === host?.sha256))) return response(422);
  const current = await bucket.get(key);
  const old=current ? await current.json() : {};
  if ((old.manifest ?? null)!==expected) return response(409);
  if (versionId !== undefined && (typeof versionId !== "string" || versionId.length > 64)) return response(400);
  const next={manifest,previous:expected,versionId};
  if (paired) {
    if ((old.host?.sha256 ?? null)!==expectedHost) return response(409);
    if (!await complete(bucket,host)) return response(400);
    if (old.host?.sha256===host.sha256 && manifest===expected) return response(204);
    next.host=host;
    next.previousHost=old.host ?? null;
  } else if (host || old.host) return response(409);
  else if (manifest===expected) return response(204);
  next.site=await packRelease(bucket,key,old,current?.uploaded,next,publicNotes,buildTag);
  if (!next.site && publishedSite) return response(422);
  const result = await bucket.put(key, JSON.stringify(next), {
    onlyIf: current ? {etagMatches:current.etag} : {etagDoesNotMatch:"*"}, storageClass:"Standard"
  });
  return response(result ? 204 : 409);
}

async function playerKey(env) {
  return "launcher/"+await digest(new TextEncoder().encode(env.LAUNCHER_READ))+".zip";
}

export default {
  async fetch(request, env, ctx) {
    const auth = request.headers.get("Authorization");
    const admin = secret(auth, env.PUBLISH_TOKEN);
    const url = new URL(request.url);
    const publicHost=env.PUBLIC_HOST && url.hostname===env.PUBLIC_HOST;
    if (url.protocol !== "https:") {
      if (!publicHost || !["GET","HEAD"].includes(request.method)) return response(400);
      url.protocol="https:";
      return Response.redirect(url.href,308);
    }
    if (publicHost && env.IDENTITY_MODE==="launcher" && url.pathname.startsWith("/economy/observatory")) {
      return observatory(request,url.pathname) ?? response(404);
    }
    if (url.pathname.startsWith("/v1/account/")) {
      if (!publicHost || env.IDENTITY_MODE!=="launcher") return response(404);
      try { return await account(request,env,url); }
      catch { return response(503); }
    }
    if (publicHost && env.IDENTITY_MODE==="launcher" &&
        [...viewPaths,...economyPaths,"/economy","/economy/","/economy/explorer.js","/world","/world/","/world/live.js","/world/atlas.js","/world/routing.js","/world/snapshot.json","/world/map.json","/world/caravans","/v1/world/caravans","/world/players","/v1/world/players","/v1/world/snapshot"].includes(url.pathname)) {
      try { return await world(request,env,url.pathname); }
      catch { return response(503); }
    }
    if (publicHost) {
      const file=/^\/download\/([^/]+)$/.exec(url.pathname);
      const path=url.pathname.slice(1).replace(/\/$/,"");
      if (file && (isPage(file[1]) || file[1]==="copy.js")) return response(404);
      if (file || ["","download","copy.js","favicon.ico","apple-touch-icon.png"].includes(path) || isPage(path)) {
        const name=file?.[1] ?? (path==="download"?"":path);
        return download(request,env,null,name,await playerKey(env));
      }
    }
    const link=/^\/get\/([a-zA-Z0-9_-]{32})(?:\/([^/]*))?$/.exec(url.pathname);
    if (link) return download(request,env,link[1],link[2],await playerKey(env));
    if (url.search) return response(400);
    const [,version,kind,id,...rest] = url.pathname.split("/");
    if (version !== "v1" || rest.length) return response(404);
    if (kind==="trials") {
      try { return await startup(request,env,admin,id); }
      catch { return response(503); }
    }
    if (kind==="host" || kind==="host-parts") {
      try {
        if (kind==="host") return await serve(request,env,id,ctx);
        if (!admin || !env.SERVER_READ) return response(403);
        return await part(request,env.PACK,id);
      } catch { return response(502); }
    }
    const shared = env.IDENTITY_MODE === "launcher";
    if (kind === "auth" || kind === "admin") {
      if (shared) return response(403);
      try { return await identity(request,env,kind+"/"+id); }
      catch { return response(400); }
    }
    if (admin && ((kind==="files" && request.method==="GET") || kind==="batch")) return response(403);
    if (!admin) {
      try { if (!(shared ? secret(auth,env.LAUNCHER_READ) : await authorized(env,auth))) return response(401); }
      catch { return response(503); }
    }
    const bucket = env.PACK;
    const method = request.method;
    try {
      if (kind==="native" && admin && shared && env.LAUNCHER_READ && method==="PUT")
        return await publishNative(request,bucket,await playerKey(env),id);
      if (kind==="launcher" && admin && method==="PUT" && shared && env.LAUNCHER_READ && HASH.test(id)) {
        const bytes=new Uint8Array(await bytesOf(request,8<<20));
        if (bytes[0]!==80 || bytes[1]!==75 || await digest(bytes)!==id) return response(400);
        const update=request.headers.get("X-Launcher-Update") || "";
        const fields=update.split(" ");
        if (!/^Exilecraft\/1 [1-9][0-9]{0,9} [a-f0-9]{64} [a-f0-9]{64} [A-Za-z0-9+/]{86}==$/.test(update)
            || fields[3]!==id) return response(400);
        const key=await playerKey(env);
        const prior=await bucket.head(key);
        const old=prior?.customMetadata?.update;
        if (old && old!==update && Number(old.split(" ")[1])>=Number(fields[1])) return response(409);
        const customMetadata=await launcherMetadata(bucket,prior,update,request.headers.get("X-Release-Notes"),digest);
        const saved=await bucket.put(key,bytes,{sha256:id,storageClass:"Standard",customMetadata,
          onlyIf: prior ? {etagMatches:prior.etag} : {etagDoesNotMatch:"*"}});
        return response(saved ? 204 : 409);
      }
      if (kind==="updates" && shared && method==="GET" && !admin && (id==="latest" || HASH.test(id))) {
        const key=await playerKey(env);
        const file=id==="latest" ? await bucket.head(key) : await bucket.get(key);
        const update=file?.customMetadata?.update;
        if (!update) return response(404);
        if (id==="latest") return response(200,update);
        if (update.split(" ")[3]!==id) return response(409);
        return response(200,file.body);
      }
      if (method === "POST" && !id && kind === "batch") return await batch(request, bucket, false);
      if (admin && method === "POST" && !id && kind === "missing") return await batch(request, bucket, true);
      if (admin && method === "POST" && !id && kind === "upload") return await upload(request, bucket);
      if (admin && method === "GET" && kind === "identity" && !id) return data({account: env.OWNER_ID});
      if (!(kind === "channels" && CHANNEL.test(id)) &&
          !((kind === "manifests" || kind === "files") && HASH.test(id))) return response(404);
      const key = kind + "/" + id;
      if (method === "GET") {
        const object = await bucket.get(key);
        if (object && kind==="channels" && !admin) {
          const {manifest,previous,versionId}=await object.json();
          return data({manifest,previous,versionId});
        }
        return object ? response(200,object.body) : response(404);
      }
      if (!admin || method !== "PUT") return response(403);
      if (kind === "channels") return await setChannel(request,bucket,key,id==="nightly" && !!env.SERVER_READ,shared && !!env.PUBLIC_HOST);
      if (kind === "manifests") await immutable(bucket,key,id,await bytesOf(request,16<<20));
      else {
        // R2 validates the checksum while streaming, before committing the object.
        const size = Number(request.headers.get("content-length"));
        if (!request.body || !size || size > 95*1024*1024) return response(413);
        await bucket.put(key, request.body, {onlyIf:{etagDoesNotMatch:"*"},sha256:id,storageClass:"Standard"});
      }
      return response(204);
    } catch (error) {
      return response(error instanceof RangeError || error instanceof SyntaxError ? 400 : 502);
    }
  }
};
