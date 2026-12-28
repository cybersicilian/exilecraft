import {atlas,atlasStyle} from "./atlas.mjs";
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
function icon(k){
  return '<svg aria-hidden="true" viewBox="0 0 24 24" width="20" height="20" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" fill="none"><path d="'+paths[k]+'"/></svg>';
}
const fmt=n=>n.toLocaleString("en-US");
const esc=s=>s.replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;");
const clock=m=>String(Math.floor(m/60)).padStart(2,"0")+":"+String(m%60).padStart(2,"0");
function relative(seconds){
  const mins=Math.max(0,Math.floor((Date.now()/1000-seconds)/60));
  if (!mins) return "just now";
  return mins<60?mins+" min ago":mins<1440?Math.floor(mins/60)+" h ago":Math.floor(mins/1440)+" d ago";
}
function banner(s){
  if(!s) return '<div class="hero"><label>Exilecraft</label><h1>World almanac</h1><p>Waiting for the first world report.</p></div>';
  const d=s.date===null?null:calendar(s.date), stale=Date.now()/1000-s.updated>360;
  const facts=[
    ["Places",fmt(s.totals[0]),"Places found"],["Blocks",fmt(s.totals[2]),"Finds recorded"],
    ["Chronicle",fmt(s.totals[1]),"History entries"],["Travel",fmt(Math.round(s.distance/100)/10)+" km","Travelled"]
  ];
  return `<div class="hero">
   <div class="kicker">World almanac <i></i> Day ${fmt(s.day)}</div>
   <h1>${d?d.date:"Day "+fmt(s.day)}</h1>
   <p>${d?d.year+" &nbsp; · &nbsp; "+d.season:"Overworld"}</p>
   <div class="conditions">${icon("Time")}${clock(s.minute)} <i></i> ${icon(s.weather)}${s.weather}</div>
   <div class="status ${stale?"late":""}"><b>${stale?"Last report":s.online.join(" / ")+" online"}</b>
   <small>Checked ${relative(s.updated)}</small></div>
  </div>
  <dl>${facts.map(([k,n,title])=>`<div>${icon(k)}<dt>${title}</dt><dd>${n}</dd></div>`).join("")}</dl>`;
}

function registry(s) {
  const categories=["Places","Blocks","Crafts","Creatures"];
  const rows=[...s.sites,...s.items];
  const mapped=new Set(s.atlas?.pins.map(pin=>pin[0]));
  const verbs={Blocks:"Mined",Crafts:"Crafted",Creatures:"Defeated"};
  const cut=s.totals[0]>s.sites.length||s.totals[2]>s.items.length;
  return `<section id="finds">
    <h2>${icon("Compass")}Discoveries</h2>
    <div class="filter"><div class="choices">${["All",...categories].map(k=>`<button data-group="${k}" aria-pressed="${k==="All"}">${k}</button>`).join("")}</div>
    <label class="search">${icon("Search")}<input aria-label="Search discoveries" type="search" placeholder="Search"></label></div>
    <div class="scroll"><table><thead><tr><th>Discovery</th><th>Record</th></tr></thead><tbody>
    ${rows.map((r,i)=>{
      const place="day" in r, key=place?"Places":r.kind;
      const title=mapped.has(i)?`<button data-jump="${i}" title="Locate on map">${esc(r.name)} ↗</button>`:esc(r.name);
      return `<tr data-kind="${key}"><td><div>${icon(key)}<span>${title}<small>${place?r.kind:verbs[key]}</small></span></div></td>
        <td>${place?"Day "+fmt(r.day):"× "+fmt(r.count)}</td></tr>`;
    }).join("")}</tbody></table>
    <p class="blank" id="empty" ${rows.length?"hidden":""}>${rows.length?"No matching discoveries.":"The first find will appear here after the world saves."}</p></div>
    <p class="caption">${cut?"Showing the latest 250 places and up to 500 most frequent finds. ":""}Counts combine all players’ records.</p>
    </section>`;
}

function chronicle(s){
  const years=[...new Set(s.events.map(e=>calendar(e.day).year))];
  return `<section id="history"><h2>${icon("Chronicle")}Chronicle</h2>
    <div class="filter"><select aria-label="Filter history by year"><option value="">All years</option>${years.map(y=>"<option>"+y+"</option>").join("")}</select>
    <button id="order" aria-label="Change history order">Newest first ↓</button></div>
    <ol class="scroll">${s.events.map(e=>{
      const d=calendar(e.day);
      return `<li data-year="${d.year}"><strong>${d.date} · ${d.year}</strong><p>${esc(e.text)}</p></li>`;
    }).join("")}${s.events.length?"":'<li class="blank">No shared history yet. Read the Chronicle, study a memorial or witness an event to uncover a story.</li>'}</ol>
    <p class="caption">${s.totals[1]>s.events.length?"Latest 250 entries. ":""}Only stories learned by at least one character appear here. Glimpses stay private.</p></section>`;
}

export function almanac(s){
  return `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
  <title>World almanac · Exilecraft</title><link rel="icon" href="/favicon.ico"><style>${style}${atlasStyle}</style>
  <body><header><nav><a href="/" aria-label="Exilecraft home"><img src="/download/exilecraft_logo.png" alt="Exilecraft"></a>
  <a href="/world" aria-current="page">World</a><a href="/wiki">Wiki</a><a href="/changelog">Changelog</a><a class="play" href="/downloads">Play ↗</a></nav></header>
  <main data-update="${s?.updated??0}">${banner(s)}${s?atlas(s):""}
  ${s?`<div class="columns">${registry(s)}${chronicle(s)}</div>
  <footer>World saved ${relative(s.saved)} · <a href="/world">Refresh</a> · <a href="/downloads">Join the server ↗</a></footer>`:""}
  </main><script defer src="/world/atlas.js"></script><script defer src="/world/live.js"></script></body></html>`;
}

export const live=`(function client(){
  const q=s=>document.querySelector(s);
  function filter(){
    const group=q("[aria-pressed=true]").dataset.group;
    const term=q("input").value.trim().toLowerCase();
    let found=false;
    for(const row of document.querySelectorAll("tbody tr")){
      row.hidden=(group!=="All"&&row.dataset.kind!==group)||!row.textContent.toLowerCase().includes(term);
      if(!row.hidden) found=true;
    }
    q("#empty").hidden=found;
  }
  function year(){
    for(const el of document.querySelectorAll("li[data-year]"))
      el.hidden=!!q("select").value && el.dataset.year!==q("select").value;
  }
  function reverse(){
    const button=q("#order"), list=q("ol");
    for(const entry of Array.from(list.children).reverse()) list.append(entry);
    button.textContent=button.textContent.startsWith("Newest")?"Oldest first ↑":"Newest first ↓";
  }
  function wire(){
    if(!q("#finds")) return;
    for(const button of document.querySelectorAll("[data-group]")) button.onclick=()=>{
      q("[aria-pressed=true]").setAttribute("aria-pressed","false");
      button.setAttribute("aria-pressed","true");filter();
    };
    q("#order").onclick=reverse;
    for(const jump of document.querySelectorAll("[data-jump]")) jump.onclick=()=>q("explorer-map")?.jump(jump.dataset.jump);
    q("input").oninput=filter;
    q("select").onchange=year;
    filter();year();
  }
  wire();
  const editing=()=>document.activeElement?.matches("input,select")||q("explorer-map:active");
  setInterval(async()=>{
    if(document.hidden||editing()) return;
    try {
      const res=await fetch("/world");
      if(!res.ok) return;
      const next=new DOMParser().parseFromString(await res.text(),"text/html").querySelector("main");
      if(!next||editing()) return;
      const focus=document.activeElement;
      const cat=q("[aria-pressed=true]")?.dataset.group||"All",term=q("input")?.value||"",y=q("select")?.value;
      const old=q("#order")?.textContent.startsWith("Oldest");
      const positions=Array.from(document.querySelectorAll(".scroll"),el=>el.scrollTop);
      const camera=q("explorer-map")?.camera?.();
      const inMap=focus.closest("explorer-map");
      q("main").replaceWith(next);
      q("explorer-map")?.restore?.(camera);
      if(inMap) q(".viewport")?.focus({preventScroll:true});
      if(!q("input")) return;
      q("input").value=term;
      if(y) q("select").value=y;
      if(q("select").selectedIndex<0) q("select").selectedIndex=0;
      wire();
      const current=q('[data-group="'+cat+'"]');
      current.click();if(old) reverse();
      if(focus.dataset.group) current.focus({preventScroll:true});
      if(focus.id==="order") q("#order").focus({preventScroll:true});
      document.querySelectorAll(".scroll").forEach((el,i)=>el.scrollTop=positions[i]||0);
    } catch { /* keep last report */ }
  },120000);
})();`;

const style=`
*{box-sizing:border-box}
:root{color-scheme:dark;--fg:#edf3f4;--dim:#a2b7c8;--gold:#ffd090;--sky:#95dce2;--rule:#273b49;--night:#08121c}
body{margin:0;background:var(--night);color:var(--fg);font:15px/1.52 system-ui,sans-serif}
header{background:#09131ef5;border-bottom:1px solid var(--rule)}
main,nav{width:min(1140px,94%);margin:auto}
nav,nav a,.conditions,.kicker,h2,.filter,.choices,.search,td div{display:flex;align-items:center}
nav{height:74px;gap:32px}
nav img{width:170px}
nav a:first-child{margin-right:auto}
a{color:inherit;text-decoration:none;font-weight:600}
nav a{height:100%;color:#c6d7e3}
nav [aria-current]{box-shadow:inset 0 -3px var(--gold);color:var(--gold)}
nav .play{background:var(--gold);color:#201a16;height:37px;padding:0 18px;border-radius:5px}
a:hover,button:hover{color:white;text-decoration:underline}
nav .play:hover{color:#201a16}
main{padding:24px 0}
.hero{position:relative;isolation:isolate;overflow:hidden;border-radius:12px 12px 0 0;padding:34px 40px;
background:linear-gradient(90deg,#081322ed, #0a142860 54%,#060a1538),linear-gradient(0deg,#091828ae,transparent 60%),url(/download/exilecraft_title.jpg) center 48% / cover,#122842}
h1,h2,p,dd,dl,ol{margin:0}
h1{font-size:clamp(44px,5vw,72px);letter-spacing:-.05em;line-height:1.15;margin:10px 0 2px}
.hero p{font-size:19px;font-weight:500}
.kicker{font-size:12px;letter-spacing:.16em;font-weight:750;text-transform:uppercase;color:var(--gold);gap:14px}
i{width:1px;height:14px;background:currentColor;opacity:.6}
.conditions{gap:9px;margin-top:23px;font-variant-numeric:tabular-nums}
.conditions svg{color:var(--gold)}
.conditions i{margin:0 8px}
.status{position:absolute;right:23px;top:24px;background:#07151de8;border:1px solid #c3e7fb38;border-radius:8px;padding:10px 16px}
.status b:before{content:"";display:inline-block;width:9px;height:9px;background:#79e5aa;box-shadow:0 0 0 4px #79e5aa20;border-radius:50%;margin:0 10px 1px 2px}
.late b:before{background:var(--gold)}
small,.caption,footer{display:block;color:var(--dim);font-size:13px}
dl{display:grid;grid-template-columns:repeat(4,1fr);background:#102030;border:1px solid var(--rule);border-radius:0 0 12px 12px;padding:20px 0}
dl div{display:grid;grid-template-columns:auto 1fr;column-gap:18px;align-items:center;padding:0 12%;border-left:1px solid var(--rule)}
dl div:first-child{border:0}
dl svg{grid-row:1/3;width:30px;height:30px;color:var(--sky)}
dt{font-size:13px;color:var(--dim)}
dd{grid-row:1;grid-column:2;font-size:24px;font-weight:680;line-height:1.22;letter-spacing:-.02em}
.columns{display:grid;grid-template-columns:minmax(0,1.2fr) minmax(0,1fr);gap:4%;margin-top:36px}
h2{font-size:24px;letter-spacing:-.025em;gap:12px}
h2 svg{width:25px;height:25px;color:var(--gold)}
.filter{gap:10px;justify-content:space-between;flex-wrap:wrap;margin:16px 0;min-height:38px}
button,input,select,.search{font:inherit;font-size:14px;color:var(--dim);background:none;min-height:36px;border:0}
button,select{cursor:pointer;font-weight:600;border-radius:5px;padding:0 9px}
button[aria-pressed=true]{background:#23394e;color:#b3f3fe}
.search,select{gap:6px;border:1px solid #344954;border-radius:5px;padding:0 9px}
.search input{width:100px;color:white}
input::placeholder{color:var(--dim)}
:focus-visible{outline:2px solid var(--gold);outline-offset:2px}
.scroll{max-height:470px;overflow:auto;scrollbar-color:#435969 transparent;border-block:1px solid var(--rule)}
table{width:100%;border-collapse:collapse;text-align:left}
thead{background:#11202d;position:sticky;top:0}
th,td{padding:10px 12px;font-weight:570}
th{font-size:12px;color:var(--dim);letter-spacing:.09em;text-transform:uppercase}
th:last-child,td:last-child{text-align:right}
td:last-child{white-space:nowrap;color:#c7dbe7;font-variant-numeric:tabular-nums}
td div{gap:13px;overflow-wrap:anywhere}
svg{flex:none}
td svg{color:var(--sky)}
[data-kind=Crafts] svg{color:#efb07c}
[data-kind=Blocks] svg{color:#c5b2e4}
[data-kind=Creatures] svg{color:#9fd3a5}
td small{font-weight:450}
tr+tr{border-top:1px solid var(--rule)}
tbody tr:hover{background:#102030}
ol{list-style:none;padding:0 12px 0 6px}
li{padding:19px 0 12px 24px;position:relative;border-left:1px solid #435364}
li:before{content:"";position:absolute;top:26px;left:-5px;width:9px;height:9px;background:var(--gold);transform:rotate(45deg);box-shadow:0 0 0 4px var(--night)}
strong{color:var(--gold);font-size:14px}
li p{margin-top:4px;color:#d5e1ea}
.blank{padding:26px 18px;color:#b3c5d5}
.caption{margin:14px 0}
footer{padding:22px 0;border-top:1px solid var(--rule);margin-top:20px}
footer a{color:var(--gold)}
@media(max-width:1050px){
dl div{padding:0 7%;gap:0 10px}
.search,.search input{width:100%}
}
@media(max-width:820px){
.columns{grid-template-columns:100%;gap:24px}
nav{gap:18px}
dl{grid-template-columns:1fr 1fr;row-gap:20px}
dl div:nth-child(3){border:0}
.hero{padding:26px}
}
@media(max-width:620px){
main,nav{width:92%}
main{padding:15px 0}
nav{gap:14px;height:60px;font-size:13px}
nav img{width:110px}
nav a[href="/changelog"]{display:none}
nav .play{height:31px;padding:0 9px}
.hero{padding:22px 18px;background-position:65% center}
.hero p{font-size:16px}
.kicker{font-size:10px}
.status{display:flex;align-items:center;flex-wrap:wrap;gap:4px 14px;position:static;margin:20px -18px -22px;border:0;border-radius:0;padding:9px 18px;font-size:14px}
.conditions{margin-top:14px}
dl svg{width:21px;height:21px}
dt{font-size:12px}
dd{font-size:19px}
.columns{margin-top:22px}
.choices{justify-content:space-between;width:100%;flex-wrap:wrap}
.choices button{padding:0 5px;font-size:13px}
td{padding:9px 6px}
td div{gap:9px}
}
@media(max-width:370px){nav{gap:10px}nav img{width:94px}.choices button{font-size:12px;padding:0 3px}}
`;
