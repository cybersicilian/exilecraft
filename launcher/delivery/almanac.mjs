import {siteViews} from "./map_photos.mjs";
import {accountButton,accountPanel,accountStyle} from "./account_ui.mjs";
import {faviconLinks} from "./page.mjs";
import {atlas,atlasStyle,pinIcon,globe,surface,overlayGroup} from "./atlas.mjs";
// Standard game calendar from Reckonings.FALL. The event date and overworld day can diverge.
const months="Thaw Sowing Blossom Haying Highsun Reaping Cider Leaffall Salting Frost Longnight Hunger".split(" ");
const seasons=["Spring","Summer","Autumn","Winter"];
export function calendar(day) {
  const d=((day%168)+168)%168, year=61+Math.floor(day/168);
  return {date:(d%14+1)+" "+months[Math.floor(d/14)],season:seasons[Math.floor(d/42)],
    year:year>0?"Year "+year+" of the Fall":(1-year)+" years before the Fall"};
}
const paths={
  Places:"M12 22S4 14 4 9a8 8 0 1 1 16 0c0 5-8 13-8 13ZM9 9a3 3 0 1 0 6 0 3 3 0 1 0-6 0",
  Blocks:"M12 2 2 7v10l10 5 10-5V7ZM2 7l10 5 10-5M12 12v10",
  Crafts:"m4 21-2-2 11-11 3 3ZM8 5l3-3 4 2 6 6-4 4-4-6ZM20 9l2-1-4-4-1 2",
  Creatures:"M5 13c-4 0-4-6-1-6s4 6 1 6ZM9 8c-3 0-4-6-1-6s4 6 1 6ZM15 8c3 0 4-6 1-6s-4 6-1 6ZM19 13c4 0 4-6 1-6s-4 6-1 6ZM12 11c3 0 8 7 6 9s-4 0-6 0-4 2-6 0 3-9 6-9Z",
  Chronicle:"M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14",
  Travel:"M3 21 21 3l-6 18-4-7-8-4 18-7",
  Compass:"M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20ZM17 7l-3 7-7 3 3-7Z",
  Search:"M10 3a7 7 0 1 0 0 14 7 7 0 1 0 0-14m5 12 6 6",
  Time:"M12 2a10 10 0 1 0 0 20 10 10 0 1 0 0-20ZM12 6v6l4 2",
  Clear:"M12 7a5 5 0 1 0 0 10 5 5 0 1 0 0-10M12 1v2m0 18v2M1 12h2m18 0h2M4 4l2 2m12 12 2 2M4 20l2-2M18 6l2-2",
  Rain:"M7 15a4 4 0 1 1-1-8 6 6 0 0 1 12 1 4 4 0 0 1 0 8M9 14l-2 6m7-6-2 6m5-2-1 4",
  Thunder:"M7 15a4 4 0 1 1-1-8 6 6 0 0 1 12 1 4 4 0 0 1 0 8M13 9l-4 7h6l-4 6"
};
export function icon(k){
  return '<svg aria-hidden="true" viewBox="0 0 24 24" width="20" height="20" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" fill="none"><path d="'+paths[k]+'"/></svg>';
}
const fmt=n=>n.toLocaleString("en-US");
const esc=s=>s.replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;");
const clock=m=>String(Math.floor(m/60)).padStart(2,"0")+":"+String(m%60).padStart(2,"0");
export function relative(seconds){
  const mins=Math.max(0,Math.floor((Date.now()/1000-seconds)/60));
  if (!mins) return "just now";
  return mins<60?mins+" min ago":mins<1440?Math.floor(mins/60)+" h ago":Math.floor(mins/1440)+" d ago";
}
function banner(s){
  if(!s) return '<div class="hero"><h1>World Almanac</h1><p>Waiting for the first world report.</p></div>';
  const d=s.date===null?null:calendar(s.date), stale=Date.now()/1000-s.updated>360;
  const travel=s.distance<1000?fmt(s.distance)+" m":fmt(Number((s.distance/1000).toPrecision(3)))+" km";
  return `<div class="hero">
   <div><h1>World Almanac</h1>
    <p class="date">${d?`<b>${d.date}</b> · ${d.year} · ${d.season} · `:""}Day ${fmt(s.day)}</p></div>
   <div class="conditions">
    <span class="status ${s.positionsExpired||(!s.observed&&stale)?"late":""}" title="Checked ${relative(s.observed??s.updated)}">${s.positionsExpired?"Positions unavailable":!s.observed&&stale?"Last report "+relative(s.updated):s.online.join(" / ")+" online"}</span>
    <span>${icon("Time")}${clock(s.minute)}</span>
    <span>${icon(s.weather)}${s.weather}</span>
    <span title="Total distance travelled" aria-label="Total distance travelled ${travel}">${icon("Travel")}${travel}</span>
   </div>
  </div>`;
}

function registry(s) {
  const views=siteViews(s);
  const categories=["Places","Blocks","Crafts","Creatures"],rows=[...s.sites,...s.items];
  const mapped=new Map();
  for(const [id,map] of Object.entries({[surface]:s.atlas,...s.atlas?.layers})){
    for(const [i,x,z] of map?.pins??[]) mapped.set(i,{id,x,z});
  }
  const verbs={Blocks:"Mined",Crafts:"Crafted",Creatures:"Defeated"};
  const cut=s.totals[0]>s.sites.length||s.totals[2]>s.items.length;
  return `<section id="finds" aria-labelledby="find-title">
    <div class="heading"><h2 id="find-title">${icon("Compass")}Discoveries</h2>
    <label class="search">${icon("Search")}<input aria-label="Search discoveries" type="search" placeholder="Search"></label></div>
    <div class="choices" role="group" aria-label="Type of discovery">
     <button data-group="All" aria-pressed="true">All</button>
     ${categories.map(k=>{
       const count=k==="Places"?s.totals[0]:s.items.filter(r=>r.kind===k).length;
       return `<button data-group="${k}" aria-label="${k}" title="${k}" aria-pressed="false">${icon(k)}${fmt(count)}</button>`;
     }).join("")}
    </div>
    <div class="scroll"><table aria-label="Shared discoveries"><thead><tr><th>Discovery</th><th>Record</th></tr></thead><tbody>
    ${rows.map((r,i)=>{
      const place="day" in r, key=place?"Places":r.kind;
      const coords=mapped.get(i),view=views.get(i);
      const photo=view?`<img class="view-thumb" loading="lazy" width="54" height="32" src="${view.path}" alt="${esc(view.alt)}">`:"";
      const symbol=place?pinIcon(r.kind):icon(key);
      const range=r.levels?" · Lv "+r.levels.join("–"):"";
      const title=symbol+`<span><b>${esc(r.name)}</b><small>${place?r.kind+range+(coords?" · "+globe[coords.id].name:""):verbs[key]}</small></span>`;
      const name=coords?`<button class="destination" data-overlay="${overlayGroup(r.kind)}" data-range="${range}" data-site="${i}" data-jump="${i}" data-layer="${coords.id}" data-x="${coords.x}" data-z="${coords.z}" title="Locate in ${globe[coords.id].name}" aria-label="Locate ${esc(r.name)} in ${globe[coords.id].name}${view?", screenshot available":""}">${title}${photo}</button>`:`<div>${title}</div>`;
      return `<tr data-kind="${key}"><td>${name}</td><td>${place?"Day "+fmt(r.day):"× "+fmt(r.count)}</td></tr>`;
    }).join("")}</tbody></table>
    <p class="blank" id="empty" ${rows.length?"hidden":""}>${rows.length?"No matching discoveries.":"The first find will appear after the world saves."}</p></div>
    ${cut?`<p class="caption">Latest 250 places and up to 500 common finds of ${fmt(s.totals[2])}.</p>`:""}
    </section>`;
}

function chronicle(s){
  const years=[...new Set(s.events.map(e=>calendar(e.day).year))];
  return `<section id="history" aria-labelledby="history-title">
    <div class="heading"><h2 id="history-title">${icon("Chronicle")}Chronicle <small>${fmt(s.totals[1])}</small></h2>
    <select aria-label="Filter history by year"><option value="">All years</option>${years.map(y=>"<option>"+y+"</option>").join("")}</select>
    <button id="order" aria-label="Change history order, newest first" title="Newest first">↓</button></div>
    <ol class="scroll">${s.events.map(e=>{
      const d=calendar(e.day);
      return `<li data-year="${d.year}"><strong>${d.date} · ${d.year}</strong><p>${esc(e.text)}</p></li>`;
    }).join("")}${s.events.length?"":'<li class="blank">Read the Chronicle or study a memorial to uncover the first story.</li>'}</ol>
    ${s.totals[1]>s.events.length?'<p class="caption">Latest 250 entries.</p>':""}</section>`;
}

export function navigation(page,accounts=false){
  const current=id=>page===id?'aria-current="page"':"";
  return `<header><nav><a href="/" aria-label="Exilecraft home"><img src="/download/exilecraft_logo.png" alt="Exilecraft"></a>
  <a href="/world" ${current("world")}>World</a><a href="/economy" ${current("economy")}>Economy</a><a href="/wiki">Wiki</a><a href="/changelog">Changelog</a>${accounts?accountButton:""}<a class="play" href="/downloads">Play ↗</a></nav>
  ${accounts?accountPanel:""}</header>`;
}

export function almanac(s,accounts=false,direct=false){
  return `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
  <title>World Almanac · Exilecraft</title>${faviconLinks()}<style>${style}${atlasStyle}${accounts?accountStyle:""}</style>
  <body${accounts&&direct?" data-game-launch":""}>${navigation("world",accounts)}
  <main data-update="${s?.updated??0}">${banner(s)}${s?atlas(s,registry(s)+chronicle(s),calendar):""}
  ${s?`<footer><span>Saved ${relative(s.saved)} · Checked ${relative(s.updated)}</span>
    <span><a href="/world">Refresh</a><a href="/downloads">Join server ↗</a></span></footer>`:""}
  </main><script defer src="/world/atlas.js"></script><script defer src="/world/live.js"></script></body></html>`;
}

export const live=`(function client(){
  const q=s=>document.querySelector(s);
  function filter(){
    const group=q("[data-group][aria-pressed=true]").dataset.group;
    const term=q("#finds input").value.trim().toLowerCase();
    let found=false;
    for(const row of document.querySelectorAll("tbody tr")){
      row.hidden=(group!=="All"&&row.dataset.kind!==group)||!row.textContent.toLowerCase().includes(term);
      if(!row.hidden) found=true;
    }
    q("#empty").hidden=found;
  }
  function year(){
    for(const el of document.querySelectorAll("li[data-year]"))
      el.hidden=!!q("#history select").value && el.dataset.year!==q("#history select").value;
  }
  function reverse(){
    const button=q("#order"), list=q("ol");
    for(const entry of Array.from(list.children).reverse()) list.append(entry);
    const oldest=button.title==="Newest first";
    button.title=oldest?"Oldest first":"Newest first";
    button.setAttribute('aria-label','Change history order, '+button.title.toLowerCase());
    button.textContent=oldest?"↑":"↓";
  }
  function wire(){
    if(!q("#finds")) return;
    for(const button of document.querySelectorAll("[data-group]")) button.onclick=()=>{
      q("[data-group][aria-pressed=true]").setAttribute("aria-pressed","false");
      button.setAttribute("aria-pressed","true");filter();
    };
    q("#order").onclick=reverse;
    for(const jump of document.querySelectorAll("[data-jump]")) jump.onclick=()=>q("explorer-map")?.jump(jump.dataset.jump);
    q("#finds input").oninput=filter;
    q("#history select").onchange=year;
    filter();year();
  }
  wire();
  const editing=()=>document.activeElement?.matches("input:not([type=range]),select:not(.map-years select)")||q('.place-view[open],.place-photo:focus,explorer-map:active,.map-panel:focus-within,explorer-map[data-tool="route"],.map-menu:not([hidden]),.event-list:not([hidden]),.map-years[aria-busy="true"]');
  setInterval(async()=>{
    if(document.hidden||editing()) return;
    try {
      const res=await fetch("/world");
      if(!res.ok) return;
      const next=new DOMParser().parseFromString(await res.text(),"text/html").querySelector("main");
      if(!next||editing()) return;
      const focus=document.activeElement;
      const cat=q("[data-group][aria-pressed=true]")?.dataset.group||"All",term=q("#finds input")?.value||"",y=q("#history select")?.value;
      const old=q("#order")?.title==="Oldest first";
      const positions=Array.from(document.querySelectorAll(".scroll"),el=>el.scrollTop);
      const camera=q("explorer-map")?.camera?.();
      const inTime=focus.closest(".map-years"),inMap=focus.closest(".viewport"),inRealm=focus.closest(".realm-info");
      q("main").replaceWith(next);
      q("explorer-map")?.restore?.(camera);
      if(inTime){
        // Marker groups are laid out after resize. Their count varies with chart width.
        const controls="button:not(.survey-marks button,.event-list button),input,select";
        const i=Array.from(inTime.querySelectorAll(controls)).indexOf(focus);
        (q(".map-years")?.querySelectorAll(controls)[i]||q(".event-summary:not([hidden])")||
          q(".map-years input"))?.focus({preventScroll:true});
      }
      if(inMap) q(".viewport")?.focus({preventScroll:true});
      if(inRealm)requestAnimationFrame(()=>{
        const target=q(".realm-info:not([hidden]) "+(focus.matches("button")?"button":".realm-body"));
        (target||q(".viewport"))?.focus({preventScroll:true});
      });
      if(!q("#finds input")) return;
      q("#finds input").value=term;
      if(y) q("#history select").value=y;
      if(q("#history select").selectedIndex<0) q("#history select").selectedIndex=0;
      wire();
      const current=q('[data-group="'+cat+'"]');
      current.click();if(old) reverse();
      if(focus.dataset.group) current.focus({preventScroll:true});
      if(focus.id==="order") q("#order").focus({preventScroll:true});
      document.querySelectorAll(".scroll").forEach((el,i)=>el.scrollTop=positions[i]||0);
    } catch { /* keep last report */ }
  },120000);
})();`;

export const style=`
*{box-sizing:border-box}
:root{color-scheme:dark;--fg:#f3eee2;--dim:#c3baaa;--gold:#f1c982;--sky:#bdeaff;--rule:#544733;--night:#121311;--paper:#221f19}
body{margin:0;background:radial-gradient(ellipse at 42% 0,#302b21,transparent 78%),var(--night);min-height:100svh;color:var(--fg);font:14px/1.45 system-ui,sans-serif;font-variant-numeric:tabular-nums}
main,nav{width:min(94%,1320px);margin:auto}
main{padding-top:16px}
header{background:#101211;border-bottom:1px solid var(--rule)}
nav,.heading,h2,.hero,.conditions,.conditions span,.choices,.search,td div,button,footer{display:flex;align-items:center}
nav{height:60px;gap:26px}
nav img{width:155px;display:block}
nav a:first-child{margin-right:auto}
a{color:inherit;text-decoration:none;font-weight:600}
nav a{display:grid;place-items:center;height:100%;color:var(--dim)}
nav [aria-current]{box-shadow:inset 0 -2px var(--gold);color:var(--gold)}
nav .play{background:var(--gold);color:#231b12;height:32px;padding:0 14px;border-radius:3px}
a:hover{text-decoration:underline}
h1,h2,p,ol{margin:0}
.hero{justify-content:space-between;gap:12px;flex-wrap:wrap;padding:17px 24px;margin-bottom:16px;background:linear-gradient(90deg,#0c161eeb,#10233230 52%,#0c1824bb),url(/download/exilecraft_title.jpg) center 46% / cover,#122842;border:1px solid #766342;box-shadow:inset 0 0 0 3px #100f0f66;text-shadow:0 2px 4px #0009}
h1{font-size:clamp(25px,2.6vw,36px);line-height:1.16;letter-spacing:-.04em}
.date{color:#f1eee6;margin-top:5px}
.date b{color:var(--gold)}
.conditions{gap:18px;background:#101c25d9;border:1px solid #d4dfeb30;border-radius:4px;padding:9px 13px}
.conditions span{gap:7px;white-space:nowrap;font-weight:550}
.status:before{content:"";width:8px;height:8px;border-radius:50%;background:#a9e5b6;box-shadow:0 0 0 3px #a9e5b61a}
.late:before{background:var(--gold);border-radius:0;transform:rotate(45deg)}
svg{flex:none}
.conditions svg,h2 svg{color:var(--gold);width:20px;height:20px}
#finds,#history,.chart{border:1px solid #716042;background:linear-gradient(113deg,#ffffff04,transparent 50%),var(--paper);border-radius:4px;overflow:hidden;box-shadow:inset 0 1px #fdd38924}
#finds,#history{display:flex;flex-direction:column;min-height:0}
#finds{flex:1 1 auto;min-height:196px}
#history{flex:1 1 auto;min-height:144px;max-height:47%}
h2{gap:9px;font-weight:650;font-size:18px;letter-spacing:-.025em}
.heading{gap:8px;padding:7px 13px;min-height:46px}
.heading h2{margin-right:auto}
h2 small{font-size:12px;font-weight:550;color:var(--gold)}
input,select,button{font:inherit;color:var(--dim);background:none;border:0;min-height:32px;min-width:0}
button,select{cursor:pointer;font-weight:600;border-radius:3px;padding:0 8px}
button:hover,select:hover,.search:focus-within{color:var(--sky);background:#bdeaff0a}
.search,select,#order{background:#141512;border:1px solid var(--rule);border-radius:3px;gap:6px;font-size:13px}
.search{width:38%;padding:0 8px}
.search svg{width:16px}
.search input{width:100%;color:white}
select{max-width:38%}
input::placeholder{color:var(--dim)}
#order{font-size:19px}
:focus-visible{outline:2px solid var(--sky);outline-offset:-2px}
.choices{margin:0 13px 9px;gap:3px}
.choices button{flex:1;gap:7px;justify-content:center;padding:0 5px;font-size:13px}
.choices svg{width:17px;height:17px}
.choices button[aria-pressed=true]{background:#263942;color:var(--sky);box-shadow:inset 0 -2px var(--sky)}
.scroll{overflow:auto;scrollbar-color:#786445 transparent;border-top:1px solid var(--rule)}
table{width:100%;border-collapse:collapse;text-align:left}
thead{background:#302b21;position:sticky;top:0;z-index:1}
th,td{padding:6px 14px;font-weight:550}
th{font-size:12px;color:var(--dim)}
th:last-child,td:last-child{text-align:right}
td:last-child{white-space:nowrap;color:var(--dim);font-size:13px}
td div,.destination{gap:10px;overflow-wrap:anywhere;text-align:left;padding:0;line-height:1.38}
td b{font-weight:600}
td svg{color:var(--gold)}
td small,.caption,.blank,footer{display:block;font-size:12px;color:var(--dim);font-weight:450}
td small{margin-top:1px}
.destination{width:100%;color:var(--sky)}
.destination:hover{background:none;text-decoration:underline}
tr+tr{border-top:1px solid #f1c98220}
tr:has(.destination){position:relative;cursor:pointer}
.destination:after{content:"";position:absolute;inset:0}
tr:has(.destination:hover),tr:has(.active){background:#26363c;box-shadow:inset 3px 0 var(--sky)}
ol{list-style:none;padding:0 15px 0 19px}
li{padding:11px 0 12px 17px;position:relative;border-left:1px solid #776142}
li:before{content:"";position:absolute;top:17px;left:-4px;width:7px;height:7px;background:var(--gold);transform:rotate(45deg);box-shadow:0 0 0 4px var(--paper)}
strong{color:var(--gold);font-size:13px;font-weight:600}
li p{margin-top:3px}
.blank,.caption{padding:10px 14px}
[hidden]{display:none!important}
footer{display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px 14px;padding:13px 0 19px}
footer a{color:var(--gold);margin-left:12px}
@media(max-width:960px){
 .hero{padding:14px 16px}
 .conditions{gap:12px;font-size:13px;padding:7px 10px}
}
@media(max-width:830px){
 main{padding-top:12px}
 .hero{margin-bottom:12px}
 .scroll{max-height:340px}
 #finds,#history{min-height:0;max-height:none}
 nav{gap:16px}
}
@media(max-width:660px){
 nav{height:49px;font-size:13px;gap:10px}
 nav img{width:112px}
 nav .play{height:29px;padding:0 9px}
 nav a[href="/changelog"]{display:none}
 .hero{padding:12px 12px 0;gap:10px;background-position:center}
 .conditions{width:calc(100% + 24px);margin-inline:-12px;justify-content:space-between;gap:6px;font-size:12px;border-radius:0;border:none;border-top:1px solid #8ab8cc42;padding:8px 12px}
 .conditions span{gap:4px}
 .conditions svg{width:16px;height:16px}
 .date{font-size:13px}
 .heading{padding:6px 10px;gap:5px}
 h2{font-size:16px;gap:6px}
 .choices{margin-inline:8px}
 .choices button{min-height:36px;gap:5px}
}
@media(max-width:370px){
 nav{gap:8px}
 nav img{width:80px}
 nav .play{padding-inline:6px}
 .conditions{font-size:11px;flex-wrap:wrap}
 .conditions span{gap:3px}
 h2 small{display:none}
 .choices button{padding:0 2px}
}
`;
