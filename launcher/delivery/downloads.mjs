import {websiteEnabled} from "./account.mjs";
import {builds,player,page,isPage} from "./page.mjs";
import {releaseSections} from "./releases.mjs";
import {secret} from "./friends.mjs";

const headers = {"Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff",
  "X-Robots-Tag":"noindex, nofollow, noarchive","Referrer-Policy":"no-referrer"};
const empty = status => new Response(null,{status,headers});
const trial = "Exilecraft-Windows-Playtest.exe";
const native = name => name===trial || builds.some(([file])=>file===name);

const art = new Map([["exilecraft_title.jpg","image/jpeg"],["exilecraft_logo.png","image/png"],
  ["favicon.ico","image/x-icon"],["apple-touch-icon.png","image/png"]]);

const copyScript=`const button=document.getElementById('copy');
if(navigator.clipboard) {
  button.hidden=false;
  button.onclick=async()=>{
    const field=document.getElementById("address");
    try {await navigator.clipboard.writeText(field.textContent); button.textContent="Copied ✓";}
    catch {window.getSelection().selectAllChildren(field);button.textContent="Select & copy";}
    setTimeout(()=>button.textContent="Copy address",1800);
  };
}`;

export async function download(request,env,link,name,key) {
  const host=env.PUBLIC_HOST;
  const direct=link===null && host && new URL(request.url).hostname===host;
  if (direct && name===trial) return empty(404);
  if (env.IDENTITY_MODE!=="launcher" || !env.LAUNCHER_READ ||
      (!direct && (!link || !secret("Bearer "+link,env.DOWNLOAD_ID)))) return empty(404);
  if (!["GET","HEAD"].includes(request.method)) return empty(405);
  const head=request.method==="HEAD";
  if (direct && name==="copy.js") return new Response(head ? null : copyScript,
    {headers:{...headers,"Content-Type":"application/javascript; charset=utf-8"}});
  if (!name || isPage(name)) {
    const releases=head || name==="wiki" || name==="requirements" ? null : await releaseSections(env.PACK,key,name!=="downloads");
    return new Response(head ? null : page(direct?"/download":"/get/"+link,direct?host:null,releases,name,websiteEnabled(env)),
      {headers:{...headers,
    "Content-Type":"text/html; charset=utf-8",
    "Content-Security-Policy":"default-src 'none'; img-src 'self'; script-src 'self'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action https://cybersicilian.github.io/exilecraft/search.html"}});
  }
  if (name!==player && !native(name) && !art.has(name)) return empty(404);
  const path=name===player ? key : key+"/"+name;
  const file=head ? await env.PACK.head(path) : await env.PACK.get(path);
  if (!file) return empty(404);
  if (art.has(name)) return new Response(file.body ?? null,{headers:{...headers,"Content-Type":art.get(name)}});
  return new Response(file.body ?? null,{headers:{...headers,
    "Content-Type":name.endsWith(".exe")?"application/vnd.microsoft.portable-executable":"application/zip",
    "Content-Length":String(file.size),"Content-Disposition":'attachment; filename="'+name+'"'
  }});
}

// Only the authenticated publisher can replace a named native build. R2 checks the
// streamed body before committing, keeping the previous download on a bad upload.
export async function publishNative(request,bucket,key,name) {
  if (!native(name) && !art.has(name)) return empty(404);
  const size=Number(request.headers.get("Content-Length"));
  const hash=request.headers.get("X-Content-SHA256");
  if (!request.body || !Number.isSafeInteger(size) || size<=0 || size>95*1024*1024) return empty(413);
  if (!/^[a-f0-9]{64}$/.test(hash)) return empty(400);
  await bucket.put(key+"/"+name,request.body,{sha256:hash,storageClass:"Standard"});
  return empty(204);
}
