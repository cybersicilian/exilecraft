// Full exports live in a different R2 namespace from player-readable blobs.
import {secret} from "./friends.mjs";

const hash = /^[0-9a-f]{64}$/;
const chunk = 16 * 1024 * 1024;
const headers = {"Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff"};
const reply = status => new Response(null,{status,headers});

export async function part(request, bucket, id) {
  if (!hash.test(id)) return reply(400);
  const key = "host-parts/"+id;
  if (request.method==="HEAD") return reply(await bucket.head(key) ? 200 : 404);
  if (request.method!=="PUT") return reply(405);
  const size=Number(request.headers.get("Content-Length"));
  if (!request.body || !Number.isSafeInteger(size) || size<=0 || size>chunk) return reply(413);
  await bucket.put(key,request.body,{onlyIf:{etagDoesNotMatch:"*"},sha256:id,storageClass:"Standard"});
  return reply(204);
}

// Check every part before moving the shared pointer. Keep below 50 R2 subrequests.
export async function complete(bucket, host) {
  if (!host || typeof host.sha256!=="string" || !hash.test(host.sha256) ||
      !Number.isSafeInteger(host.size) || host.size<=0 || host.size>32*chunk ||
      !Array.isArray(host.parts) || host.parts.length!==Math.ceil(host.size/chunk) ||
      !host.parts.every(id=>typeof id==="string" && hash.test(id))) return false;
  for (let i=0;i<host.parts.length;i++) {
    const object=await bucket.head("host-parts/"+host.parts[i]);
    if (!object || object.size!==Math.min(chunk,host.size-i*chunk)) return false;
  }
  return true;
}

export async function serve(request, env, id, ctx) {
  if (!secret(request.headers.get("Authorization"),env.SERVER_READ)) return reply(401);
  if (request.method!=="GET") return reply(405);
  const current=await env.PACK.get("channels/nightly");
  const host=current && (await current.json()).host;
  if (!host) return reply(404);
  const file="Exilecraft-"+host.sha256+".mrpack";
  if (id==="release.json") return Response.json({file,sha256:host.sha256},{headers});
  if (id!==file) return reply(404);
  // Stream one part at a time. The supervisor checks the whole SHA-256 before unpacking.
  const {readable,writable}=new FixedLengthStream(host.size);
  ctx.waitUntil((async()=>{
    try {
      for (const key of host.parts) {
        const piece=await env.PACK.get("host-parts/"+key);
        if (!piece) throw new Error("Missing archive part");
        await piece.body.pipeTo(writable,{preventClose:true});
      }
      await writable.close();
    } catch (error) {
      await writable.abort(error);
    }
  })());
  return new Response(readable,{headers:{...headers,"Content-Type":"application/octet-stream"}});
}
