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

function page(link) {
  const rows=builds.map(([file,title,note])=>
    `<a href="/get/${link}/${file}"><div><b>${title}</b><small>${note}</small></div><span aria-hidden="true">↓</span></a>`).join("");
  return `<!doctype html><html lang="en"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Download Exilecraft</title><style>
*{box-sizing:border-box}body{margin:0;background:radial-gradient(ellipse at top,#203c50,#0a1420 70%);
color:#f6f1df;font:16px/1.5 system-ui,sans-serif;min-height:100vh;display:grid;place-items:center}
main{width:min(94vw,530px);padding:32px 15px}header{color:#eec582;font-size:12px;font-weight:700;letter-spacing:.18em}
h1{font-size:clamp(38px,10vw,62px);line-height:1.1;letter-spacing:-.055em;margin:10px 0}
p{color:#d3dee5;margin:12px 0 26px}a{display:flex;align-items:center;justify-content:space-between;gap:14px;
text-decoration:none;color:inherit;background:#132838;border:1px solid #365366;margin:10px 0;border-radius:12px;padding:16px 20px}
a:hover,a:focus-visible{background:#1d394a;border-color:#eec582}small,footer{display:block;color:#b9cbd5;font-size:14px}
span{color:#102234;background:#eec582;border-radius:9px;font-size:23px;min-width:38px;text-align:center;font-weight:700}
footer{margin-top:24px}strong{color:#f6f1df}</style>
<main><header>◆ &nbsp; MINECRAFT JAVA EDITION</header><h1>Exilecraft</h1>
<p>Download once. The launcher checks for updates every time you open it. Java is included.</p>
${rows}
<footer><strong>Before you play</strong><br>Sign in with Minecraft Launcher or Prism. If you use the official launcher, run Minecraft 1.21.1 once. Close the game and its launcher before installing the pack.<br><br>
These builds have no verified publisher signature. macOS or Windows may flag the first launch. Only open a copy you trust.</footer></main></html>`;
}

export async function download(request,env,link,name,key) {
  if (env.IDENTITY_MODE!=="launcher" || !env.LAUNCHER_READ ||
      !secret("Bearer "+link,env.DOWNLOAD_ID)) return empty(404);
  if (!["GET","HEAD"].includes(request.method)) return empty(405);
  const head=request.method==="HEAD";
  if (!name) return new Response(head ? null : page(link),{headers:{...headers,
    "Content-Type":"text/html; charset=utf-8",
    "Content-Security-Policy":"default-src 'none'; style-src 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'"}});
  if (name!==player && !native(name)) return empty(404);
  const path=name===player ? key : key+"/"+name;
  const file=head ? await env.PACK.head(path) : await env.PACK.get(path);
  if (!file) return empty(404);
  return new Response(file.body ?? null,{headers:{...headers,
    "Content-Type":name.endsWith(".exe")?"application/vnd.microsoft.portable-executable":"application/zip",
    "Content-Length":String(file.size),"Content-Disposition":'attachment; filename="'+name+'"'
  }});
}

// Only the authenticated publisher can replace a named native build. R2 checks the
// streamed body before committing, keeping the previous download on a bad upload.
export async function publishNative(request,bucket,key,name) {
  if (!native(name)) return empty(404);
  const size=Number(request.headers.get("Content-Length"));
  const hash=request.headers.get("X-Content-SHA256");
  if (!request.body || !Number.isSafeInteger(size) || size<=0 || size>95*1024*1024) return empty(413);
  if (!/^[a-f0-9]{64}$/.test(hash)) return empty(400);
  await bucket.put(key+"/"+name,request.body,{sha256:hash,storageClass:"Standard"});
  return empty(204);
}
