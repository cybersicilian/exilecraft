import assert from "node:assert/strict";
import { timingSafeEqual } from "node:crypto";
// Workers expose this method on SubtleCrypto. Use Node's equivalent in the fixture only.
crypto.subtle.timingSafeEqual ??= timingSafeEqual;
import { download, publishNative } from "./downloads.mjs";
import { builds } from "./page.mjs";
const host="mc.example.invalid", link="x".repeat(32), name="Exilecraft-Windows-Playtest.exe";
const store=new Map();
const env={PUBLIC_HOST:host,IDENTITY_MODE:"launcher",LAUNCHER_READ:"r".repeat(64),DOWNLOAD_ID:link,PACK:{
  put:async (key,body)=>store.set(key,new Uint8Array(await new Response(body).arrayBuffer())),
  get:async key=>store.has(key)?{body:store.get(key),size:store.get(key).length}:null,
}};
const req=new Request("https://"+host+"/download/"+name);
assert(!builds.some(([file])=>file===name));
assert.equal((await download(req,env,link,name,"fixture")).status,404);
const upload=new Request(req.url,{method:"PUT",body:"demo",headers:{"Content-Length":"4","X-Content-SHA256":"a".repeat(64)}});
assert.equal((await publishNative(upload,env.PACK,"fixture",name)).status,204);
assert.equal((await download(req,env,null,name,"fixture")).status,404);
assert.equal((await download(req,env,"z".repeat(32),name,"fixture")).status,404);
const result=await download(req,env,link,name,"fixture");
assert.equal(result.status,200);
assert.equal(await result.text(),"demo");
assert.equal((await download(req,env,null,"Exilecraft-Windows.exe","fixture")).status,404);
console.log("PASS separate invitation-only Windows download and public route isolation");
