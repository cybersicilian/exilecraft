import {marketLocations} from "./map_trade.mjs";
import {validFinance,financePanel,financeStyle,filingFilters,filingClient} from "./finance.mjs";
import {validRoutes,routePanel,routeClient,routeStyle} from "./trade_routes.mjs";
import {globe,surface} from "./atlas.mjs";
import {icon,navigation,relative,style} from "./almanac.mjs";
import {faviconLinks} from "./page.mjs";

// Quotes are [good, stock, target, six earlier daily prices (nullable), current price].
// Reference public tiles and discoveries by index. No raw town names, coordinates or IDs.
export function validEconomy({economy:e,atlas,sites},{row,list,integer}){
  let budget=2048;
  const used=new Set(),amount=n=>Number.isFinite(n)&&n>=0&&n<=1e12;
  return atlas&&row(e,["day","limited","markets",...(e&&Object.hasOwn(e,"finance")?["finance"]:[]),...(e&&Object.hasOwn(e,"routes")?["routes"]:[])])&&integer(e.day,0,1e7)&&typeof e.limited==="boolean"&&
    list(e.markets,128,m=>{
      if(!row(m,["layer","tile","site","quotes"])||typeof m.layer!=="string"||!Object.hasOwn(globe,m.layer))return false;
      const layer=m.layer===surface?atlas:atlas.layers?.[m.layer];
      if(!layer||!integer(m.tile,0,layer.tiles.length-1))return false;
      const [x,z,,ink]=layer.tiles[m.tile],key=[m.layer,x,z].join();
      if(ink.length!==256||used.has(key))return false;
      used.add(key);
      if(m.site!==null&&(!integer(m.site,0,sites.length-1)||sites[m.site].kind!=="Village"||
          !layer.pins.some(([i,a,b])=>i===m.site&&Math.hypot(x+8-a,z+8-b)<=108)))return false;
      const goods=new Set();
      return list(m.quotes,2048,q=>{
        if(--budget<0||!Array.isArray(q)||q.length!==10)return false;
        const [good,stock,target,...prices]=q;
        if(typeof good!=="string"||!/^[a-z][a-z0-9_]{0,47}$/.test(good)||goods.has(good))return false;
        goods.add(good);
        return amount(stock)&&amount(target)&&prices.every((p,i)=>i<6&&p===null||integer(p,1,1e12));
      })&&m.quotes.length>0;
    })&&validRoutes(e,{list,row,integer})&&validFinance(e,{list,row,integer});
}

const fmt=n=>n.toLocaleString("en-US",{maximumFractionDigits:2});
const title=id=>id.split("_").filter(Boolean).map(word=>word[0].toUpperCase()+word.slice(1)).join(" ");

// Original Commons font glyphs, checked byte-for-byte by test_world.py.
const gems={
  diamond:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA4klEQVR4nGOcfu08AyWAiSLdDAwMLLgkuqpq/iPzy9paGIkyoAuqceviJXCxg48fwMXRDWJEDgOQIpBGGQ4ehocfPzMwszPCDUBSg2IIC7oLYJpjWqpRxD89eATSiOEFRpgLYLZH1lYxiCgoMigoKzKYKKuA5c7cvcNwZu8+uCHIrmDBFjAwzfayCnCxB3fvgw0gGIgwxTAAsh3Ef/MAIYbTgIOPH6DYAjMIpBmb7VhjoQzqR2wA3f8YLoABWGiDnA8DsADF6wIGpISEHmUwV+FNSNgMQnIV1qSM0wBiAcW5EQAjU38VqmLBwQAAAABJRU5ErkJggg==",
  sapphire:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA8ElEQVR4nGMsmHKNgRLARJFuBgYGFlwSy6d2/EfmR2ZXMBJlwHKoxjkLJsLF9p5+DhdHN4gJXTNI4+1LcxkUlFEcANIIxuguY0F3gb0RD8PDj58Z/AKmoIh/e3sHbABOLyyH2q7v2M7AI67IoGJsy6CtKg6Wu3r7JcOds2A1cFfAvMKCLWAkZGTAmp1NJeFiL54ogl2B0wXI4MWTJ3A2yHYQ/8vL+wzYAAsyBxTaMFteIBkE0ozNdhBgRE6JUL+B/YoNwOSQo5IFl0KY82EAFqB4XcCAlJDQowzmKvSEhGEAukFIrsKalHEaQCygODcCANI8eGFmU2bIAAAAAElFTkSuQmCC",
  topaz:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA8ElEQVR4nGN8szeNgRLARJFuBgYGFlwSrQ3L/yPzqxsiGYkyoBWqsX3JXLjYlzt74OLoBjEihwFIEUjjL6lAhocfPzOoft0DNwBJDYohLOgugGk+lqfOcAxJ/MbjHyCNuL3QCrV9YbwUg4oCL4OjoxKDkJI+WO7dvYsMDPvvwWwHq4W5ggVbwMgqioI186i4wMVU7r8GuwKnC5DB4/uvGRgYLsJtB/HvPPjMgA2wIHNAgYVsy+P7kMADacZmO9ZYqIb4EatimBzeWAABWGiDAw8KYAGK1wUMSAkJPcpgrsKbkLAZBAO4kjJOA4gFFOdGAB9Mf6qVTKgaAAAAAElFTkSuQmCC",
  garnet:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA80lEQVR4nGM8EpXBQAlgokg3AwMDCy6J5q2b/yPza719GYkyoBmqcV5nK1zs/qETcHF0g5jQNYM0rn7zgOFdiB+KwbXevmCM7jIWdBfwJkczPPz4mWGSjiWK+KPvX8AG4PRCM9T2YlkdBnluPgY7OXkGRRUliBfu3GM49OghSA3cFTCvsGALGHlhQbBmRTsLuNjDt+/BrsDpAmQAUszAcA9uO4j/8OsnBmyABZkDCm1kWx6+PQuhv37CajsIMCKnRKjfwH7FBmByyFHJgkshzPkwAAtQvC5gQEpI6FEGcxV6QsIwAN0gJFdhTco4DSAWUJwbAZ7BeGxyPCdjAAAAAElFTkSuQmCC",
};
export const beadPaths=Object.keys(gems).map(g=>"/economy/"+g+".png");
export function beadImage(path){
  return Uint8Array.from(atob(gems[path.slice(9,-4)]),c=>c.charCodeAt(0));
}
function bead(gem){
  return `<img class="bead" src="/economy/${gem}.png" alt=" ${gem}" title="${gem}" width="16" height="16">`;
}
// Coins.split / BeadText.format. Sort on the original total, largest denomination first for display.
function split(total){
  const parts=[];
  for(let index=3;index>=0&&total>0;index--){
    const count=index===0?total:total%100;
    if(count)parts.unshift([index,count]);
    total=Math.floor(total/100);
  }
  return parts;
}
function money(total){
  return split(total).map(([i,count])=>`<span>${fmt(count)}${bead(Object.keys(gems)[i])}</span>`).join(" ");
}

// Same thresholds as MarketBoard.mark and ShortWord.BELOW.
function supply(stock,target){
  return target<=0?"Even":stock<target*.7?"Short":stock>target/.7?"Surplus":"Even";
}

function chart(prices,day){
  const points=prices.filter(n=>n!==null),lo=Math.min(...points),hi=Math.max(...points);
  if(points.length<2)return '<span class="muted">No history</span>';
  const desc=prices.map((p,i)=>p===null?"":"Day "+fmt(day-6+i)+": "+fmt(p)+" garnets").filter(Boolean).join(", ");
  let line="",dots="";
  prices.forEach((p,i)=>{
    if(p===null)return;
    const x=4+18*i,y=hi===lo?16:28-24*(p-lo)/(hi-lo);
    line+=(prices[i-1]==null?"M":"L")+x+" "+y;
    dots+='<circle cx="'+x+'" cy="'+y+'" r="'+(i===6?3:1.7)+'"/>';
  });
  return `<button class="trend" data-prices="${prices.join(",")}" aria-haspopup="dialog" aria-label="Price history. ${desc}">
    <svg viewBox="0 0 116 32" aria-hidden="true" fill="currentColor">
    <title>${desc}</title><path stroke="currentColor" stroke-width="1.8" fill="none" d="${line}"/>${dots}</svg></button>`;
}

function listings(s){
  const places=marketLocations(s,globe);
  return s.economy.markets.flatMap((m,index)=>{
    const {x,z,name:market,previous}=places[index];
    return m.quotes.map(([good,stock,target,...prices])=>{
      const price=prices[6],change=prices[5]===null?null:price-prices[5];
      return {index,x,z,layer:globe[m.layer].name,layerId:m.layer,good,market,previous,stock,target,prices,price,change,state:supply(stock,target)};
    });
  }).sort((a,b)=>a.good.localeCompare(b.good)||a.price-b.price||a.market.localeCompare(b.market));
}

function listing({index,x,z,layer,layerId,good,market,stock,target,prices,price,change,state},day){
  const delta=change===null?"—":change===0?"→":(change>0?"↑ ":"↓ ")+money(Math.abs(change));
  const movement=change===null?"No previous price":change===0?"Unchanged":(change>0?"Up ":"Down ")+fmt(Math.abs(change))+" garnet beads";
  const fill=target?Math.min(100,stock/target*70):0;
  return `<tr data-index="${index}" data-x="${x}" data-z="${z}" data-layer="${layer}" data-layer-id="${layerId}" data-good="${good}" data-market="${market}" data-price="${price}" data-stock="${stock}" data-state="${state}">
    <td><button class="good" title="Compare ${title(good)} across markets">${title(good)}</button><small>${market}</small></td>
    <td class="price" title="${fmt(price)} garnet beads">${money(price)}<small title="${movement}" aria-label="${movement}">${delta}</small></td>
    <td><span class="signal">${state==="Short"?"▽":state==="Surplus"?"△":"◇"} ${state}</span>
      <small>${fmt(stock)} / ${fmt(target)}</small>
      ${target?`<span class="gauge" aria-hidden="true"><i style="width:${fill}%"></i></span>`:""}</td>
    <td>${chart(prices,day)}</td></tr>`;
}

function board(s){
  const e=s?.economy;
  const rows=e?listings(s):[];
  const markets=new Map(rows.map(r=>[r.market,r.previous]));
  const goods=[...new Set(rows.map(r=>r.good))];
  const stale=s&&Date.now()/1000-s.updated>360;
  const stamp=e?"Market Day "+fmt(e.day)+(e.day<s.day?" · World Day "+fmt(s.day):""):"Daily market boards";
  const check=s?`<span class="status ${stale?"late":""}">${stale?"Last report":"Checked"} ${relative(s.updated)}</span>`:"";
  const banner=`<div class="hero"><div><h1>Economy Explorer</h1><p class="date"><b>${stamp}</b></p></div>
    <div class="conditions">${rows.length?`<span>${icon("Places")}${fmt(markets.size)} ${markets.size===1?"market":"markets"}</span>
    <span>${icon("Blocks")}${fmt(goods.length)} ${goods.length===1?"good":"goods"}</span>`:""}${check}</div></div>`;
  if(!rows.length)return banner+`<p class="blank">${e?"No markets are visible yet. Explore a town and check again after the next world save.":"Waiting for the server’s first daily market report."}</p>`;
  const heading=(key,name)=>`<th scope="col" ${key==="good"?'aria-sort="ascending"':""}><button data-sort="${key}">${name}</button></th>`;
  return banner+`<section class="chart" aria-labelledby="ledger">
    <div class="heading"><h2 id="ledger"><button id="prices" aria-pressed="true">${icon("Chronicle")}Market Prices</button>
      <button id="connections" aria-pressed="false"><svg viewBox="0 0 24 24" width="20" height="20" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.7"><circle cx="5" cy="18" r="3"/><circle cx="19" cy="6" r="3"/><path d="M8 18h9a3 3 0 0 0 0-6H7a3 3 0 0 1 0-6h9"/></svg>Trade Routes</button><button id="capital" aria-pressed="false">Finance</button></h2>
      <span class="key">100${bead("garnet")} = 1${bead("topaz")} · 100${bead("topaz")} = 1${bead("sapphire")} · 100${bead("sapphire")} = 1${bead("diamond")}</span><span id="count" role="status">${fmt(rows.length)} listings</span></div>
    <p class="caption" id="hint">Prices per unit. Arrows show the change since yesterday. Shop prices can vary.</p>
    <form id="filters">
      <label class="search">${icon("Search")}<input name="q" type="search" placeholder="Find a good or market" aria-label="Search goods and markets"></label>
      <select name="market" aria-label="Market"><option value="">All Markets</option>${[...markets.keys()].sort().map(m=>`<option data-previous="${markets.get(m)}">${m}</option>`).join("")}</select>
      <select name="good" aria-label="Good"><option value="">All Goods</option>${goods.map(g=>`<option value="${g}">${title(g)}</option>`).join("")}</select>
      <select name="state" aria-label="Supply"><option value="">All Supply</option><option value="Short">▽ Short</option><option value="Even">◇ Even</option><option value="Surplus">△ Surplus</option></select>
      <select hidden name="travel" aria-label="Route status"><option value="">All Routes</option><option value="open">In Range</option><option value="closed">Out of Range</option></select>
      ${filingFilters(e.finance)}
      <button type="reset">Clear</button>
    </form>
    <div id="range" hidden role="status"></div>
    <div id="quotes" class="scroll" tabindex="0" role="region" aria-labelledby="ledger">
    <table aria-label="Market prices"><thead><tr>${heading("good","Good")}${heading("price","Price")}${heading("stock","Stock / Target")}<th scope="col">Last 7 Days</th></tr></thead>
    <tbody>${rows.map(r=>listing(r,e.day)).join("")}</tbody></table>
    <p id="none" class="blank" hidden>No matching listings. Clear the filters to see all markets.</p></div>
    ${routePanel(e.routes??[],s.trade?.runs??[])}
    ${financePanel(e,rows)}
    </section>
    <dialog aria-labelledby="detail" data-day="${e.day}">
      <form method="dialog" class="heading"><h2 id="detail">Price History</h2><button aria-label="Close" autofocus>×</button></form>
      <p class="caption"></p><dl></dl>
      <template>${Object.keys(gems).map(bead).join("")}</template>
    </dialog>
    <p class="caption" id="supply">Only markets visible on the shared map appear here. Unnamed markets show a nearby landmark or the centre of their map chunk. Short means below 70% of target. Surplus means above about 143%.
    </p>${e.limited?'<p class="caption">Only part of this market report is shown.</p>':""}`;
}

export function economy(s){
  return `<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Economy Explorer · Exilecraft</title>${faviconLinks()}<style>${style}${css}${routeStyle}${financeStyle}</style>
  <body>${navigation("economy")}<main><a href="/economy/observatory">⌁ Economic Observatory</a>${board(s)}
  <footer><a href="/world#atlas">↖ World Map</a><span id="notice" role="status"></span><a href="/economy" id="refresh">Refresh ↻</a></footer>
  </main><script defer src="/economy/explorer.js"></script></body></html>`;
}

export const explorer=`(function(){
  const split=${split.toString()};
  const q=selector=>document.querySelector(selector);
  ${routeClient}
  ${filingClient}
  let sort,desc;
  const mobile=matchMedia("(max-width:600px)");
  function wire(){
    const form=q("#filters"), params=new URLSearchParams(location.search);
    mobile.onchange=null;
    if(!form)return;
    const fields=Array.from(form.querySelectorAll("[name]"));
    for(const f of fields){
      f.value=params.get(f.name)||"";
      if(f.name==="market"&&f.selectedIndex===-1){
        const old=Array.from(f.options).find(o=>o.dataset.previous===params.get("market"));
        if(old)f.value=old.value;
      }
      if(f.selectedIndex===-1)f.selectedIndex=0;
    }
    if(!Array.from(form.elements.book.options).some(o=>o.value===form.elements.book.value))form.elements.book.value="";
    function charts(){
      for(const row of q("tbody").rows){
        const chart=row.querySelector(".trend");
        if(chart)row.cells[mobile.matches?0:3].append(chart);
      }
    }
    mobile.onchange=charts;
    charts();
    const headers=Array.from(document.querySelectorAll("[data-sort]"));
    const body=q("tbody"),rows=Array.from(body.rows);
    sort=headers.some(h=>h.dataset.sort===params.get("sort"))?params.get("sort"):"good";
    desc=params.get("dir")==="desc";
    function amount(el,value){
      const beads=q("dialog template").content.querySelectorAll("img");
      for(const [index,count] of split(Number(value))){
        const part=document.createElement("span");
        part.append(count.toLocaleString("en-US"),beads[index].cloneNode());
        el.append(part," ");
      }
    }
    function selectGood(good){
      form.elements.good.value=good;
      form.elements.market.value=form.elements.q.value=form.elements.state.value="";
      routes=false;sort="price";desc=false;order();
      form.elements.good.focus({preventScroll:true});
    }
    let finance=params.get("view")==="finance",routes=params.get("view")==="routes";
    const trade=tradeView(form,rows,amount,selectGood);
    q("#prices").onclick=()=>{finance=routes=false;filter()};
    q("#connections").onclick=()=>{finance=false;routes=true;filter()};
    q("#capital").onclick=()=>{finance=true;routes=false;filter()};
    function filter(){
      q("#prices").setAttribute("aria-pressed",String(!routes&&!finance));
      q("#connections").setAttribute("aria-pressed",String(routes));
      q("#quotes").hidden=q("#supply").hidden=form.elements.state.hidden=routes||finance;
      q("#capital").setAttribute("aria-pressed",String(finance));
      q("#filings").hidden=!finance;
      form.elements.good.hidden=finance;
      form.elements.book.hidden=!finance;
      form.elements.expiry.hidden=form.elements.deal.hidden=!finance||form.elements.book.value!=="Options";
      form.elements.q.placeholder=finance?"Find an issuer, market or deed":"Find a good or market";
      form.elements.q.setAttribute("aria-label",form.elements.q.placeholder);
      q("#routes").hidden=form.elements.travel.hidden=!routes;
      q("#hint").textContent=routes?"Select a market on the diagram or expand a route to compare goods. The largest price gap appears first on each link.":"Prices per unit. Arrows show the change since yesterday. Shop prices can vary.";
      if(finance){
        q("#range").hidden=true;
        q("#hint").textContent="Select a charter for ownership, contracts and trade history. Earnings include losses. Offered terms can expire unfilled.";
      }else trade.range();
      const url=new URL(location.href);
      url.search="";
      if(routes||finance)url.searchParams.set("view",finance?"finance":"routes");
      for(const f of fields)if(f.value)url.searchParams.set(f.name,f.value);
      if(sort!=="good")url.searchParams.set("sort",sort);
      if(desc)url.searchParams.set("dir","desc");
      if(url.href!==location.href)history.replaceState(null,"",url);
      if(routes){trade.draw();return}
      const term=form.elements.q.value.toLowerCase().trim();
      let count=0;
      if(finance){filterFilings(form,term);return}
      for(const row of rows){
        row.hidden=!(row.dataset.good.replaceAll("_"," ")+" "+row.dataset.market).toLowerCase().includes(term)||
          fields.some(f=>["good","market","state"].includes(f.name)&&f.value&&row.dataset[f.name]!==f.value);
        if(!row.hidden)count++;
      }
      q("#count").textContent=count.toLocaleString("en-US")+(count===1?" listing":" listings");
      q("#none").hidden=!!count;
      q(".scroll").scrollTop=0;
    }
    function order(){
      for(const h of headers){
        if(h.dataset.sort===sort)h.parentNode.setAttribute("aria-sort",desc?"descending":"ascending");
        else h.parentNode.removeAttribute("aria-sort");
      }
      rows.sort(({dataset:a},{dataset:b})=>{
        const diff=sort==="good"?a.good.localeCompare(b.good):Number(a[sort])-Number(b[sort]);
        return (desc?-diff:diff)||a.good.localeCompare(b.good)||a.price-b.price||a.market.localeCompare(b.market);
      });
      body.replaceChildren(...rows);
      filter();
    }
    for(const h of headers)h.onclick=()=>{
      desc=h.dataset.sort===sort?!desc:false;
      sort=h.dataset.sort;order();
    };
    function historyFor(trend){
      const dialog=q("dialog"),row=trend.closest("tr"),list=q("dialog dl");
      q("#detail").textContent=row.querySelector(".good").textContent+" · Price History";
      q("dialog p").textContent=row.dataset.market;
      list.replaceChildren();
      trend.dataset.prices.split(",").reverse().forEach((value,i)=>{
        if(dialog.dataset.day<i)return;
        const day=document.createElement("dt"),valueCell=document.createElement("dd");
        day.textContent="Day "+(dialog.dataset.day-i).toLocaleString("en-US");
        valueCell.className="price";
        if(!value)valueCell.textContent="No report";
        else amount(valueCell,value);
        list.append(day,valueCell);
      });
      dialog.showModal();
    }
    body.onclick=event=>{
      const trend=event.target.closest(".trend");
      if(trend)return historyFor(trend);
      const button=event.target.closest(".good");
      if(!button)return;
      selectGood(button.closest("tr").dataset.good);
    };
    form.oninput=filter;
    form.onsubmit=e=>e.preventDefault();
    form.onreset=event=>{
      event.preventDefault();
      for(const f of fields)f.value="";
      sort="good";desc=false;order();
    };
    order();
  }
  let busy=false;
  const editing=()=>document.activeElement.matches("input,select")||q(".scroll:active,dialog[open],details[open]");
  async function refresh(manual){
    if(busy||!manual&&(document.hidden||editing()))return;
    busy=true;
    try{
      const response=await fetch("/economy");
      if(!response.ok)throw Error();
      const next=new DOMParser().parseFromString(await response.text(),"text/html").querySelector("main");
      if(!next?.querySelector("#refresh"))throw Error();
      if(!manual&&editing())return;
      const pane=q("#filings")&&!q("#filings").hidden?"#filings":q("#routes")?.hidden?".scroll":".transfers";
      const offset=q(pane)?.scrollTop, focus=document.activeElement;
      q("main").replaceWith(next);wire();
      if(offset&&q(pane))q(pane).scrollTop=offset;
      if(focus.dataset.sort)q('[data-sort="'+focus.dataset.sort+'"]')?.focus({preventScroll:true});
      else if(["refresh","prices","connections","capital"].includes(focus.id))q("#"+focus.id)?.focus({preventScroll:true});
      else if(focus.closest(".scroll"))q(pane)?.focus({preventScroll:true});
    }catch{q("#notice").textContent="Refresh failed. Showing the last report."}
    finally{busy=false}
  }
  wire();
  document.addEventListener("click",e=>{if(e.target.closest("#refresh")){e.preventDefault();refresh(true)}});
  setInterval(()=>refresh(false),120000);
})();`;

const css=`
main,nav{max-width:1120px}
#ledger button{gap:7px;padding:4px 6px;font-size:17px;min-height:41px}
#ledger [aria-pressed=true]{color:var(--fg);box-shadow:inset 0 -2px var(--gold)}
#ledger svg{width:18px}
.heading{flex-wrap:wrap}
@media(max-width:840px){.key{order:3;width:100%;margin:4px 0}}
@media(max-width:560px){
 #ledger{gap:5px}
 #ledger button{font-size:14px;padding-inline:2px;gap:4px}
 #count{font-size:11px!important}
}
@media(max-width:380px){#ledger svg{display:none}}
.heading{padding:16px 18px 0}
#count,.muted{font-size:13px;color:var(--dim)}
.caption{padding:4px 18px 12px;font-size:13px}
section+.caption{padding:12px 0}
#filters{display:grid;grid-template-columns:1.4fr 1.25fr 1fr .85fr auto;gap:8px;padding:0 18px 16px}
#filters>*{width:100%;max-width:none;min-height:40px;min-width:0}
#filters button{color:var(--sky);justify-content:center}
.scroll{max-height:max(320px,calc(100svh - 410px))}
th,td{padding:8px 18px}
th{padding-block:2px}
th button{padding:0;gap:7px;min-height:40px;font-size:13px}
th button:after{content:"↕";color:#bba98b}
[aria-sort=ascending] button:after{content:"↑";color:var(--gold)}
[aria-sort=descending] button:after{content:"↓";color:var(--gold)}
th:nth-child(2) button{margin-left:auto}
th:nth-child(2),.price{text-align:right}
th:first-child{width:36%}
th:nth-child(3),td:nth-child(3){padding-left:6%}
tr:hover{background:#ffffff05}
td{overflow-wrap:anywhere}
td button{color:var(--sky);text-align:left;padding:0;min-height:28px;overflow-wrap:anywhere}
td button:hover{text-decoration:underline}
td small{font-size:13px}
.bead{image-rendering:pixelated;vertical-align:middle}
.key{font-weight:500;font-size:13px;word-spacing:2px;color:var(--dim);margin-right:12px}
.price span{display:inline-block;white-space:nowrap}
.price .bead,.key .bead{margin-left:2px;vertical-align:-2px}
.price small .bead{width:13px;height:13px}
.price{color:var(--gold);font-weight:650;font-size:17px}
.signal{font-size:13px}
[data-state=Short] .signal{color:#ffb68d}
[data-state=Surplus] .signal{color:#a9e5b6}
.gauge{display:block;position:relative;margin-top:5px;width:105px;max-width:100%;height:4px;background:#575046}
.gauge i{display:block;height:100%;background:#b49a72}
.gauge:after{content:"";position:absolute;left:70%;top:-2px;height:8px;border-left:2px solid var(--fg)}
.trend{width:116px;min-height:40px;margin-left:auto}
.trend svg{width:100%}
.trend:hover{outline:1px solid var(--rule)}
dialog{color:var(--fg);background:var(--paper);border:1px solid var(--rule);border-radius:4px;padding:0;width:min(420px,94%)}
dialog::backdrop{background:#0009}
dialog .heading button{font-size:24px;width:40px;height:40px;justify-content:center}
dl{display:grid;grid-template-columns:auto 1fr;margin:0 18px 16px}
dt,dd{border-top:1px solid var(--rule);margin:0;padding:9px 0}
dd img{vertical-align:middle}
@media(max-width:800px){
 #filters{grid-template-columns:1fr 1fr auto}
 .search{grid-column:1/3}
 #filters select[name=market]{grid-column:1/3;grid-row:2}
 #filters select[name=good]{grid-column:1}
 #filters select:is([name=state],[name=travel]){grid-column:2}
 #filters button{grid-row:1;grid-column:3}
 #filters select[name=market],#filters select:is([name=state],[name=travel]){grid-column-end:4}
 th,td{padding-inline:9px}
 th:nth-child(3),td:nth-child(3){padding-left:12px}
}
@media(max-width:600px){
 #filters{padding:0 10px 12px;gap:6px}
 .heading{padding:12px 10px 0}
 .caption{padding-inline:10px}
 .heading{flex-wrap:wrap}
 .key{order:3;width:100%;margin:4px 0;font-size:12px;word-spacing:0}
 table{table-layout:fixed}
 th:last-child,td:last-child{display:none}
 td:first-child .trend{width:86px;min-height:30px;margin:0}
 th:nth-child(2){width:26%}
 th:nth-child(3),td:nth-child(3){padding-left:5px}
 .price{overflow-wrap:normal}
 .price span{white-space:normal;overflow-wrap:anywhere}
 .price .bead{width:14px;height:14px}
 th:first-child{width:40%}
 th button,td small{font-size:12px}
 th button{gap:3px}
 th,td{padding-inline:6px}
 .price{font-size:15px}
}
`;
