import assert from "node:assert/strict";
import {timingSafeEqual} from "node:crypto";
import {readFileSync} from "node:fs";
import {DatabaseSync} from "node:sqlite";
import worker from "./worker.mjs";

crypto.subtle.timingSafeEqual ??= timingSafeEqual;
const db=new DatabaseSync(":memory:");
db.exec(readFileSync(new URL("./schema.sql",import.meta.url),"utf8"));
const write="w".repeat(64), read="r".repeat(64), admin="p".repeat(64);
const env={IDENTITY_MODE:"launcher",TRIAL_WRITE:write,LAUNCHER_READ:read,PUBLISH_TOKEN:admin,
  DB:{
    prepare(sql){
      const statement=db.prepare(sql);
      return {bind(...args){return {run:()=>statement.run(...args),all:()=>({results:statement.all(...args)})}},
        run:()=>statement.run()};
    },
    batch:statements=>statements.map(s=>s.run())
  }};
const s={session:"0123456789abcdef",build:"a".repeat(64),state:"opening",seq:1,seconds:0,
  working:-1,peak:-1,free:500,minFree:500,heap:-1,heapMax:-1,exit:-1};
async function request(status,key,data,path=""){
  const headers={};
  if(key)headers.Authorization="Bearer "+key;
  const body=JSON.stringify(data);
  if(body)headers["Content-Length"]=String(Buffer.byteLength(body));
  const response=await worker.fetch(new Request("https://fixture.invalid/v1/trials"+path,
    {method:body?"POST":"GET",body,headers}),env,{});
  assert.equal(response.status,status);
  assert.match(response.headers.get("Cache-Control"),/no-store/);
  if(status===200)return response.json();
}
for (const key of [undefined,read,write]) await request(403,key);
for (const key of [undefined,read,admin]) await request(403,key,s);
for (const invalid of [{state:"chat"},{heap:2},{seq:0},{session:"Alice"},{free:-2},{extra:"path"},{exit:1.2}])
  await request(400,write,{...s,...invalid});
await request(413,write,{...s,raw:"x".repeat(769)});
await request(204,write,s);
await request(204,write,{...s,seq:3,state:"oom",seconds:3,working:512,peak:513,free:40,minFree:20});
await request(204,write,{...s,seq:2,state:"loading",seconds:1});
await request(204,write,{...s,seq:3,state:"exit"});
assert.deepEqual((await request(200,admin)).map(r=>r.state),["oom"]);
assert.deepEqual((await request(200,admin,undefined,"/"+s.session)).map(r=>r.state),["opening","loading","oom"]);
db.exec("UPDATE trial_startup SET received=1");
assert.deepEqual(await request(200,admin),[]);
await request(204,write,{...s,session:"1".repeat(16)});
assert.equal(db.prepare("SELECT count(*) AS n FROM trial_startup").get().n,1);
db.close();
console.log("PASS Windows trial access separation, validation, ordering, deduplication and expiry");
