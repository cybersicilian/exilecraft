import {secret} from "./friends.mjs";

const builds = [
  ["Exilecraft-Windows.exe","Windows","x64 · Open the EXE"],
  ["Exilecraft-Mac-Apple-Silicon.zip","Mac · Apple silicon","M-series · Unzip and open Exilecraft"],
  ["Exilecraft-Mac-Intel.zip","Mac · Intel","Intel processor · Unzip and open Exilecraft"],
];
const player = "Exilecraft-Player.zip";
const headers = {"Cache-Control":"private, no-store","X-Content-Type-Options":"nosniff",
  "X-Robots-Tag":"noindex, nofollow, noarchive","Referrer-Policy":"no-referrer"};
const empty = status => new Response(null,{status,headers});
const native = name => builds.some(([file])=>file===name);

const art = new Map([["exilecraft_title.jpg","image/jpeg"],["exilecraft_logo.png","image/png"]]);

function page(base,host) {
  const rows=builds.map(([file,title,note])=>
    `<a href="${base}/${file}"><div><b>${title}</b><small>${note}</small></div><span aria-hidden="true">↓</span></a>`).join("");
  const join=host ? `<section><div><small>Multiplayer server</small><b id="address">${host}</b></div>
<button hidden type="button" aria-live="polite">Copy address</button></section>
<script src="/copy.js" defer></script>` : "";
  return `<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Exilecraft · Download &amp; play</title><style>
*{box-sizing:border-box}body{margin:0;background:#0a1420;color:#f6f1df;font:16px/1.5 system-ui,sans-serif;min-height:100vh}
body:before{content:"";position:fixed;inset:0;background:linear-gradient(#08152733,#081420da 62%,#081420),url("${base}/exilecraft_title.jpg") center/cover;z-index:-1}
main{width:min(98vw,530px);margin:auto;padding:24px 16px 48px}header{text-align:center;color:#ffda99;font-size:12px;font-weight:700;letter-spacing:.15em}
h1{margin:0 auto 10px;text-align:center}img{width:95%;display:block;margin:auto;max-height:160px;object-fit:contain}
p{color:#e7eef7;margin:12px auto 22px;text-align:center;max-width:36ch}
a,section{display:flex;align-items:center;justify-content:space-between;gap:14px;
text-decoration:none;color:inherit;background:#102536f5;border:1px solid #416079;margin:10px 0;border-radius:12px;padding:15px 19px}
a:hover,a:focus-visible,button:focus-visible{background:#1d394a;border-color:#eec582}small,footer{display:block;color:#c6d6e2;font-size:14px}
span,button{color:#102234;background:#eec582;border-radius:9px;font-size:23px;min-width:38px;text-align:center;font-weight:700}
button{font:600 14px system-ui;padding:10px;border:none;cursor:pointer}button:focus-visible{color:white}
section{border-color:#977749;margin-top:24px;flex-wrap:wrap}section small{color:#ffda99}#address{user-select:all}
footer{margin-top:22px}strong{color:#f6f1df}</style>
<main><h1><img src="${base}/exilecraft_logo.png" alt="Exilecraft"></h1>
<header>MINECRAFT JAVA EDITION · 1.21.1</header>
<p>Java is included. Your launcher checks for updates every time you open it.</p>
${rows}${join}
<footer><strong>Before you play</strong><br>Sign in with Minecraft Launcher or Prism. If you use the official launcher, run Minecraft 1.21.1 once. Close the game and its launcher before installing the pack. ${host?"Choose Nightly, then add the address above in Multiplayer.":""}<br><br>
These builds have no verified publisher signature. macOS or Windows may flag the first launch. Only open a copy you trust.</footer></main></html>`;
}

const copyScript=`const button=document.querySelector('button');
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
  if (env.IDENTITY_MODE!=="launcher" || !env.LAUNCHER_READ ||
      (!direct && (!link || !secret("Bearer "+link,env.DOWNLOAD_ID)))) return empty(404);
  if (!["GET","HEAD"].includes(request.method)) return empty(405);
  const head=request.method==="HEAD";
  if (direct && name==="copy.js") return new Response(head ? null : copyScript,
    {headers:{...headers,"Content-Type":"application/javascript; charset=utf-8"}});
  if (!name) return new Response(head ? null : page(direct?"/download":"/get/"+link,direct?host:null),{headers:{...headers,
    "Content-Type":"text/html; charset=utf-8",
    "Content-Security-Policy":"default-src 'none'; img-src 'self'; script-src 'self'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'"}});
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
