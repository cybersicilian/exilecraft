import {validWalking,routingClient} from "./map_routing.mjs";
import {viewImage} from "./map_photos.mjs";
import {websiteEnabled} from "./account.mjs";
import {currentPlayers,validPlayers,playerBar,liveLifetime} from "./map_players.mjs";
import {publishMap,readMap} from "./map_history.mjs";
import {secret} from "./friends.mjs";
import {atlasClient,globe,surface,symbols,icon} from "./atlas.mjs";
import {accountClient} from "./account_ui.mjs";
import {economyPaths,economyImage} from "./desk_view.mjs";
import {economy,explorer,validEconomy} from "./economy.mjs";
import {validTrade,validCarts} from "./map_trade.mjs";
import {almanac,live} from "./almanac.mjs";

const key="world/current.json";
const headers={"Cache-Control":"no-store","X-Content-Type-Options":"nosniff","Referrer-Policy":"no-referrer",
  "X-Robots-Tag":"noindex, nofollow","Content-Security-Policy":"default-src 'none'; img-src 'self' https://textures.minecraft.net; style-src 'unsafe-inline'; script-src 'self'; worker-src 'self'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'"};
const empty=status=>new Response(null,{status,headers});
const integer=(n,min=0,max=Number.MAX_SAFE_INTEGER)=>Number.isSafeInteger(n)&&n>=min&&n<=max;
const name=s=>typeof s==="string" && /^[\p{L}][\p{L} .’'–-]{0,71}$/u.test(s);
const row=(obj,fields)=>obj && Object.keys(obj).length===fields.length && fields.every(k=>Object.hasOwn(obj,k));
const list=(a,n,test)=>Array.isArray(a) && a.length<=n && a.every(test);
const date=n=>integer(n,-10000000,10000000);

// A boundary is part of a visible tile. Never accept shapes in fog or on unrelated dimensions.
function validBorders(map,visible){
  const seen=new Set();
  let budget=32768;
  return list(map.borders,4096,b=>{
    if(!Array.isArray(b)||b.length!==2) return false;
    const [index,codes]=b;
    if(!integer(index,0,map.tiles.length-1)||seen.has(index)) return false;
    seen.add(index);
    const [x,z,,ink]=map.tiles[index];
    if(ink.length!==256) return false;
    const used=new Set();
    return list(codes,512,code=>{
      if(--budget<0||!integer(code,0,1023)||used.has(code&511)) return false;
      used.add(code&511);
      const i=code&255;
      if(ink[i]===".") return false;
      const u=i%16-(code&256?0:1),v=(i>>4)-(code&256?1:0);
      const other=visible.get((u<0?x-16:x)+","+(v<0?z-16:z));
      return !!other && other[(v&15)*16+(u&15)]!==".";
    });
  });
}

function validProfile(p,size){
  const linked=Object.hasOwn(p,"governed");
  const fields=linked?["personal","governed","family","titles","houseTitles","realms","titledMembers"]:[];
  const lands=values=>list(values,size,n=>integer(n,0,size-1))&&new Set(values).size===values.length;
  const allies=values=>list(values,256,name);
  const age=Object.hasOwn(p,"age")?["age"]:[];
  const amount=n=>integer(n,0,10000000);
  if(linked){
    if(![p.personal,p.governed,p.family].every(lands)||
       ![p.titles,p.houseTitles,p.realms,p.titledMembers].every(amount))return false;
    const family=new Set(p.family),governed=new Set(p.governed);
    if(p.personal.some(n=>!governed.has(n))||p.governed.some(n=>!family.has(n)))return false;
  }
  return row(p,["ruler","regions","legitimacy","members","founded","wars","vassals",...fields,...age])&&
    name(p.ruler)&&(!age.length||(p.ruler!=="Player ruler"&&amount(p.age)))&&
    integer(p.regions,1,10000000)&&integer(p.legitimacy,0,100)&&amount(p.members)&&date(p.founded)&&
    list(p.vassals,256,v=>{
      if(!v||!name(v.title)||!name(v.ruler)||!name(v.house))return false;
      const base=["title","ruler","house"];
      if(!linked)return row(v,base);
      const age=Object.hasOwn(v,"age")?["age"]:[];
      return row(v,[...base,"lands","regions","legitimacy","subtitles",...age])&&lands(v.lands)&&
        amount(v.regions)&&amount(v.subtitles)&&integer(v.legitimacy,0,100)&&
        (!age.length||(v.ruler!=="Player ruler"&&amount(v.age)));
    })&&
    list(p.wars,256,w=>{
      const sides=linked?["attack","defence","objective","alliesA","alliesD"]:[];
      if(linked){
        if(![w.attack,w.defence,w.objective].every(lands)||![w.alliesA,w.alliesD].every(allies))return false;
        const attack=new Set(w.attack);
        if(w.defence.some(n=>attack.has(n)))return false;
      }
      const goal=Object.hasOwn(w,"goal")?["goal"]:[];
      return row(w,["attacker","defender","cause","role","score","seasons",...sides,...goal])&&
        name(w.attacker)&&name(w.defender)&&(!goal.length||name(w.goal))&&
        ["CLAIM","CONTEST","REVOLT","CONQUEST","HOSTILITY"].includes(w.cause)&&
        ["Attack","Defence","Attack ally","Defence ally"].includes(w.role)&&
        integer(w.score,-100,100)&&amount(w.seasons);
    });
}

function validTerritory({territory:t,tiles}){
  if(!t)return false;
  const extra=Object.hasOwn(t,"profiles")?["profiles"]:[];
  const referenced=new Set();
  if(!Array.isArray(t.areas)||t.areas.length>1024)return false;
  if(extra.length&&!list(t.profiles,1024,p=>p&&validProfile(p,t.areas.length)))return false;
  if(!row(t,["areas","tiles",...extra])||!list(t.areas,1024,area=>{
    if(!Array.isArray(area)||!name(area[0])) return false;
    if(area.length===5){
      if(!extra.length||area[3]===null||!integer(area[4],0,t.profiles.length-1))return false;
      referenced.add(area[4]);
    }else if(area.length!==4)return false;
    const [,realm,house,arms]=area;
    if(arms===null) return (realm===null||realm==="Unclaimed")&&house===null;
    return name(realm)&&name(house)&&integer(arms,0,1535)&&
      [0,4].includes(arms&15)!==[0,4].includes((arms>>4)&15);
  })) return false;
  if(extra.length&&referenced.size!==t.profiles.length)return false;
  const seen=new Set(),used=new Set();
  let budget=32768;
  return list(t.tiles,4096,line=>{
    if(!Array.isArray(line)||line.length<2||line.length>257) return false;
    const [index,...runs]=line;
    if(!integer(index,0,tiles.length-1)||seen.has(index)||(runs[0]&255)!==0) return false;
    seen.add(index);
    const ink=tiles[index][3];
    if(ink.length!==256) return false;
    let painted=false,previous=-1;
    for(let i=0;i<runs.length;i++){
      const code=runs[i];
      if(--budget<0||!integer(code,0,(t.areas.length+1)*256-1)) return false;
      const start=code&255,end=i+1<runs.length?runs[i+1]&255:256,id=code>>8;
      if(start>=end||id===previous) return false;
      previous=id;
      if(!id) continue;
      if(ink.slice(start,end).includes(".")) return false;
      used.add(id);
      painted=true;
    }
    return painted;
  })&&used.size===t.areas.length;
}

function validAtlas(a,sites) {
  const coord=n=>integer(n,-30002048,30002048);
  const ids=new Set();
  let sheets=0,chunks=0,count=0;
  function layer(map,id){
    const visible=new Map();
    if(!map || typeof map!=="object" || Array.isArray(map)) return false;
    const fields=["pins","tiles"];
    if(id===surface) {
      fields.push("limited");
      if(Object.hasOwn(map,"territory")) fields.push("territory");
      if(Object.hasOwn(map,"borders")) fields.push("borders");
      if(Object.hasOwn(map,"layers")) fields.push("layers");
    }
    if(Object.hasOwn(map,"marks")) fields.push("marks");
    if(Object.hasOwn(map,"walk")) fields.push("walk");
    if(!row(map,fields)) return false;
    if (!list(map.pins,sites.length,p=>{
      if (!Array.isArray(p)||p.length!==3||!integer(p[0],0,sites.length-1)||ids.has(p[0])) return false;
      ids.add(p[0]);
      return coord(p[1]) && coord(p[2]);
    })) return false;
    if(!list(map.tiles,4144,t=>{
      if (!Array.isArray(t)||t.length!==4) return false;
      const [x,z,step,ink]=t;
      if (!coord(x)||!coord(z)||![1,2,4,8,16].includes(step)||typeof ink!=="string") return false;
      if (ink.length===16384) {if (++sheets>48) return false;}
      else if (ink.length!==256||step!==1||x%16||z%16||++chunks>4096) return false;
      else visible.set(x+","+z,ink);
      return /^[.E-h]+$/.test(ink) && /[E-h]/.test(ink);
    })) return false;
    if(Object.hasOwn(map,"walk")&&!validWalking(map,visible)) return false;
    if(Object.hasOwn(map,"territory")&&!validTerritory(map)) return false;
    if(Object.hasOwn(map,"borders")&&!validBorders(map,visible)) return false;
    return !Object.hasOwn(map,"marks")||list(map.marks,256,m=>{
      if(++count>256||!Array.isArray(m)) return false;
      const [kind,x,z,arms]=m;
      if(typeof kind!=="string"||!Object.hasOwn(symbols,kind)||!coord(x)||!coord(z)) return false;
      if(kind==="Seat"?m.length!==4||!integer(arms,0,255):m.length!==3) return false;
      const x0=Math.floor(x/16)*16,z0=Math.floor(z/16)*16,ink=visible.get(x0+","+z0);
      if(!ink) return false;
      if(symbols[kind].group==="Invasions") return x===x0+8&&z===z0+8;
      return (id===surface||kind==="Capital")&&ink[(z-z0)*16+x-x0]!==".";
    });
  }
  if(!a||typeof a.limited!=="boolean"||!layer(a,surface)) return false;
  if(!Object.hasOwn(a,"layers")) return true;
  return a.layers && typeof a.layers==="object" && !Array.isArray(a.layers) &&
    Object.entries(a.layers).every(([id,m])=>id!==surface && Object.hasOwn(globe,id) && layer(m,id));
}

// Reject unknown fields at every level. The public route cannot select arbitrary bucket keys.
export function valid(s) {
  const extra=Object.hasOwn(s,"atlas")?["atlas"]:[];
  const players=Object.hasOwn(s,"players")?["players"]:[];
  const markets=Object.hasOwn(s,"economy")?["economy"]:[];
  const trade=Object.hasOwn(s,"trade")?["trade"]:[];
  return row(s,[...extra,...players,...markets,...trade,"online","day","date","minute","distance","weather","sites","events","items","totals","saved"]) &&
    list(s.online,2,n=>integer(n,0,10000)) && s.online.length===2 && s.online[1]>0 &&
    (!players.length||validPlayers(s.players,s.online[0],globe,name)) &&
    integer(s.day) && (s.date===null||date(s.date)) && integer(s.minute,0,1439) && integer(s.distance) &&
    ["Clear","Rain","Thunder"].includes(s.weather) && integer(s.saved) &&
    list(s.sites,250,r=>(row(r,["name","kind","day"]) ||
      (row(r,["name","kind","day","levels"]) && r.kind==="Region" && list(r.levels,2,n=>integer(n,0,100000)) &&
        r.levels.length===2 && r.levels[0]<=r.levels[1])) && name(r.name) && integer(r.day) &&
      ["Region","River","Peak","Lake","Sea","Village","Land","Landmark"].includes(r.kind)) &&
    list(s.events,250,r=>row(r,["day","text"]) && date(r.day) && typeof r.text==="string" &&
      /^[\p{L} .,;’'–-]{1,220}$/u.test(r.text)) &&
    list(s.items,500,r=>row(r,["kind","name","count"]) && name(r.name) && integer(r.count,1) &&
      ["Blocks","Creatures","Crafts"].includes(r.kind)) &&
    list(s.totals,3,n=>integer(n)) && s.totals.length===3 &&
    [s.sites,s.events,s.items].every((rows,i)=>s.totals[i]>=rows.length) &&
    (!extra.length||validAtlas(s.atlas,s.sites)) &&
    (!markets.length||validEconomy(s,{row,list,integer}))&&
    (!trade.length||validTrade(s,surface,{row,list,integer}));
}

const liveKey="world/players.json",cartKey="world/caravans.json";

async function latest(bucket){
  const file=await bucket.get(liveKey);
  if(!file)return null;
  const data=await file.json();
  if(data.observed+liveLifetime(data)>Date.now()/1000)return data;
  // Once the native feed has started, an older survey must not resurrect a departed player.
  return {observed:data.observed,players:[],positionsExpired:true};
}

export async function world(req,env,path) {
  if(path==="/v1/world/caravans"){
    if(req.method!=="PUT")return empty(405);
    if(!secret(req.headers.get("Authorization"),env.WORLD_WRITE))return empty(403);
    if(!integer(Number(req.headers.get("Content-Length")),2,32768))return empty(413);
    let frame;
    try{
      frame=await req.json();
      if(!validCarts(frame,{row,list,integer}))return empty(400);
    }catch{return empty(400)}
    await env.PACK.put(cartKey,JSON.stringify(frame));
    return empty(204);
  }
  if(path==="/v1/world/players"){
    if(req.method!=="PUT")return empty(405);
    if(!secret(req.headers.get("Authorization"),env.WORLD_WRITE))return empty(403);
    if(!integer(Number(req.headers.get("Content-Length")),2,16384))return empty(413);
    let frame;
    try{
      frame=await req.json();
      if(!row(frame,["observed","online","players"])||!integer(frame.observed)||
         Math.abs(Date.now()/1000-frame.observed)>10||
         !list(frame.online,2,n=>integer(n,0,10000))||frame.online.length!==2||!frame.online[1]||
         !validPlayers(frame.players,frame.online[0],globe,name,true))return empty(400);
    }catch{return empty(400)}
    // One synchronous writer. No positions in the rolling territorial archive.
    await env.PACK.put(liveKey,JSON.stringify(frame));
    return empty(204);
  }
  if (path==="/v1/world/snapshot") {
    if (req.method!=="PUT") return empty(405);
    if (!secret(req.headers.get("Authorization"),env.WORLD_WRITE)) return empty(403);
    const size=Number(req.headers.get("Content-Length"));
    if (!integer(size,2,3600000)) return empty(413);
    let payload;
    try {payload=await req.json(); if (!valid(payload)) return empty(400);}
    catch {return empty(400);}
    await publishMap(env.PACK,key,payload,req.headers.get("X-Atlas-Series"));
    return empty(204);
  }
  if (!["GET","HEAD"].includes(req.method)) return empty(405);
  const reply=(body,type)=>new Response(req.method==="HEAD"?null:body,{headers:{...headers,"Content-Type":type+"; charset=utf-8"}});
  if(economyPaths.includes(path))return new Response(req.method==="HEAD"?null:economyImage(path),
    {headers:{...headers,"Content-Type":"image/png","Cache-Control":"public, max-age=86400"}});
  if (path==="/economy/explorer.js") return reply(explorer,"text/javascript");
  if (path==="/world/routing.js") return reply(routingClient,"text/javascript");
  if (path==="/world/atlas.js") return reply(atlasClient,"text/javascript");
  if (path==="/world/live.js") return reply(websiteEnabled(env)?accountClient+live:live,"text/javascript");
  if(path==="/world/map.json"){
    const id=new URL(req.url).searchParams.get("id");
    const frame=await readMap(env.PACK,key,id);
    return frame?reply(frame,"application/json"):empty(404);
  }
  if(path==="/world/caravans"){
    const file=await env.PACK.get(cartKey);
    if(!file)return empty(204);
    const frame=await file.json(),age=Date.now()/1000-frame.observed;
    if(age>12||age< -2||frame.survey!==new URL(req.url).searchParams.get("survey"))return empty(204);
    return reply(JSON.stringify({...frame,age}),"application/json");
  }
  if(path==="/world/players"){
    const frame=await latest(env.PACK);
    return frame&&!frame.positionsExpired?reply(playerBar(frame,globe,icon),"text/html"):empty(204);
  }
  const file=await env.PACK.get(key);
  const snapshot=file?await file.json():null;
  if(path.startsWith("/world/views/")){
    const bytes=viewImage(snapshot,path);
    return bytes?new Response(req.method==="HEAD"?null:bytes,{headers:{...headers,"Content-Type":"image/webp"}}):empty(404);
  }
  if(path==="/economy"||path==="/economy/") return reply(economy(snapshot),"text/html");
  currentPlayers(snapshot);
  if(snapshot){
    const frame=await latest(env.PACK);
    if(frame)Object.assign(snapshot,frame);
  }
  if (path==="/world/snapshot.json") return reply(JSON.stringify(snapshot),"application/json");
  // Only a fresh browser navigation from outside the web may skip the identity prompt.
  const direct=req.headers.get("Sec-Fetch-Site")==="none" && req.headers.get("Sec-Fetch-Mode")==="navigate"
    && req.headers.get("Sec-Fetch-Dest")==="document";
  return reply(almanac(snapshot,websiteEnabled(env),direct),"text/html");
}
