import {seal} from "./desk_art.mjs";
import {money,spoken} from "./desk_view.mjs";
// Trading sessions are sparse. Require both endpoints before comparing a week.
export function validSeries(q,max,day,integer){
  for(const [key,cap,width] of [["daily",28,4],["premiums",8,6]]){
    if(!Object.hasOwn(q,key))continue;
    if(!Array.isArray(q[key])||!q[key].length||q[key].length>cap)return false;
    let last=day;
    for(const r of q[key]){
      if(!Array.isArray(r)||r.length!==width||!integer(r[0],0,last))return false;
      if(key==="daily"){
        if(!integer(r[1],1,1e12)||!integer(r[2],1,1e12)||!integer(r[3],0,Math.min(max,r[2])))return false;
        last=r[0]-1;
      }else{
        if(!integer(r[1],r[0]+1,r[0]+120)||!integer(r[2],0,1)||!r.slice(3).every(n=>integer(n,1,1e6))||!r[2]&&r[4]>max)return false;
        last=r[0];
      }
    }
  }
  return !q.daily||!q.tape.length||q.daily[0][0]===q.tape[0][0]&&q.daily[0][1]===q.tape[0][1];
}
export function validWeek(f,day,integer){
  let total=0;
  for(const q of [f.common,f.preferred]){
    if(!Object.hasOwn(q,"weekCash"))continue;
    if(f.failed||!q.issued||!integer(q.weekCash,0,f.dividends)||q.daily?.[0]?.[0]!==day||
       !q.daily.some(r=>r[0]===day-7))return false;
    total+=q.weekCash;
  }
  return total<=f.dividends;
}
export function weekly(q,day){
  if(q.weekCash===undefined)return null;
  const first=q.daily.find(r=>r[0]===day-7)[1],last=q.daily[0][1];
  const net=last-first+q.weekCash;
  return {first,last,change:(net>0?"+":"")+(100*net/first).toFixed(1)+"%"};
}
export function sessions(q,kind,day,fmt,schedule){
  const rows=q.daily||[],last=rows[0],first=rows.at(-1);
  let body="";
  if(rows.length>1||last&&!q.tape.length){
    const high=Math.max(...rows.map(r=>r[1])),peak=Math.max(...rows.map(r=>r[2]));
    const caption=`${kind} · Days ${first[0]}–${last[0]} · Close `,age=day-last[0]>2?" · stale":"";
    const week=weekly(q,day);
    const basis=week?`<small>7-Day Return · ${week.change} · ${money(week.first)} → ${money(week.last)} plus ${money(q.weekCash)} in dividends per share before fees</small>`:"";
    const marks=rows.map(([d,p,n],i)=>{
      const x=280-(i+1)*280/rows.length+140/rows.length,h=54*p/high,v=20*n/peak;
      return `<g><title>Day ${d} · close ${spoken(p)} · volume ${n}</title><path d="M${x} 58v-${h}" stroke="var(--gold)" stroke-width="4"/><circle cx="${x}" cy="${58-h}" r="3" fill="var(--gold)"/><path d="M${x} 86v-${v}" stroke="var(--sky)" stroke-width="7"/></g>`;
    });
    body=`<div class="sessions"><div><b>${caption}${money(last[1])}${age}</b>${basis}<svg viewBox="0 0 280 90" role="img" aria-label="${caption}${spoken(last[1])}${age}. Price above volume."><path stroke="var(--rule)" d="M0 58H280 M0 86H280"/>${marks.join("")}</svg>
      <small>● Close above · ▮ volume below · trading days only</small></div>
      <div class="scrollDays" tabindex="0" aria-label="${kind} daily prices and volume">${schedule(kind+" History",["Close","Units","New"],rows.map(([d,p,n,a])=>["Day "+d,p,n,a]))}</div></div>`;
  }
  if(q.premiums)body+=`<div class="premiums">${schedule(kind+" Options",["Expiry","Strike","Units","Paid"],q.premiums.map(([d,end,put,k,n,fee])=>[(put?"Put":"Call")+" · d"+d,end,k,n,fee]))}<small>Premiums paid per contract at signing · charter writers only</small></div>`;
  return body;
}

// A contract premium covers a whole lot. Compare only identical terms within
// one discovered market. A filing can include an unnamed third party's offer.
// Buttons therefore identify the public filing, never a presumed writer.
export function optionFields(filings){
  const ends=new Set();
  for(const f of filings)for(const [kind,,,,,end] of f.terms)
    if(kind==="CALL"||kind==="PUT")ends.add(end);
  return `<select hidden name="expiry" aria-label="Option expiry">
    <option value="">All Expiries</option>
    ${[...ends].sort((a,b)=>a-b).map(e=>`<option value="${e}">Day ${e}</option>`).join("")}
    </select><select hidden name="deal" aria-label="Option status">
    <option value="">All Statuses</option><option value="offer">Offered</option><option value="signed">Signed</option></select>`;
}

export function optionChains(filings,markets,day,fmt,nameOf){
  const classes=new Map();
  const ids=new Map(filings.map((f,i)=>[[f.market,f.id].join("/"),i]));
  const label=f=>nameOf(f)+" №"+f.id;
  filings.forEach((f,rank)=>{
    for(const [kind,asset,units,strike,fee,end,signed] of f.terms){
      if(kind!=="CALL"&&kind!=="PUT")continue;
      const issuer=ids.get([f.market,asset.slice(1)].join("/"));
      if(issuer===undefined)continue;
      const id=[f.market,asset].join("/");
      const batch=classes.get(id)||{asset,issuer,market:markets.get(f.market),rows:new Map()};
      classes.set(id,batch);
      const key=[end,strike,units,signed].join("/");
      const series=batch.rows.get(key)||{units,strike,end,signed,CALL:[],PUT:[]};
      series[kind].push({rank,fee});
      batch.rows.set(key,series);
    }
  });
  const groups=[];
  for(const {asset,issuer,market,rows} of [...classes.values()].sort((a,b)=>
      a.market.localeCompare(b.market)||a.issuer-b.issuer||a.asset.localeCompare(b.asset))){
    const charter=filings[issuer],common=asset.startsWith("c");
    const name=(common?"Common":"Preferred")+" · "+label(charter);
    const q=common?charter.common:charter.preferred;
    const last=q.daily?.[0]||q.tape[0];
    const price=last?`Last ${money(last[1])} · Day ${fmt(last[0])}${day-last[0]>2?" · Stale":""}`:"No Trade Reported";
    function side(offers,type){
      const entries=offers.sort((a,b)=>a.fee-b.fee||a.rank-b.rank).map(({rank,fee})=>{
        const source=filings[rank],who=label(source);
        return `<button type="button" data-leg="${type}" data-open="${rank}" data-filing="${who}"
          aria-label="${type} premium ${spoken(fee)}. Open filing ${who}"><b>${money(fee)}</b>
          <span>№${source.id} ↗</span></button>`;
      });
      return `<div role="cell" class="leg">${entries.join("")||'<span aria-label="No public quote">—</span>'}</div>`;
    }
    const series=[...rows.values()].sort((a,b)=>a.end-b.end||a.strike-b.strike||a.units-b.units||a.signed-b.signed);
    const entries=series.map(r=>`<div class="pair" role="row" data-expiry="${r.end}" data-deal="${r.signed?"signed":"offer"}">
      <div role="cell" class="terms"><b>${seal("DATE")}Day ${fmt(r.end)}</b> · ${r.signed?"◆ Signed":"◇ Offered"}</div>
      ${side(r.CALL,"Call")}
      <div role="cell" class="strike"><b>${money(r.strike)}</b> × ${fmt(r.units)}</div>
      ${side(r.PUT,"Put")}</div>`);
    groups.push(`<div role="table" class="chain" aria-label="${name} · ${market}" data-market="${market}">
      <div role="row" class="chainTitle"><div role="cell"><button type="button" data-open="${issuer}">${seal(charter.kind)}${name} ↗</button>
      <small>${market} · ${price}</small></div></div>
      <div role="row" class="pair heads">${["Expiry / Status","Calls","Strike × Lot","Puts"].map(h=>`<b role="columnheader">${h}</b>`).join("")}</div>
      ${entries.join("")}</div>`);
  }
  return `<div id="chains" hidden>${groups.join("")}</div>`;
}

export function filterChains(form,term,market){
  const {expiry,deal}=form.elements;
  let count=0;
  for(const group of document.querySelectorAll("#chains .chain")){
    group.hidden=market!==""&&group.dataset.market!==market;
    if(group.hidden)continue;
    const title=group.getAttribute("aria-label").toLowerCase();
    let total=0;
    for(const row of group.querySelectorAll("[data-expiry]")){
      row.hidden=!!(expiry.value&&expiry.value!==row.dataset.expiry||deal.value&&deal.value!==row.dataset.deal);
      if(row.hidden)continue;
      const common=title+" "+row.querySelector(".terms").textContent+" "+row.querySelector(".strike").textContent;
      let matches=0;
      for(const button of row.querySelectorAll("[data-leg]")){
        button.hidden=!(common+" "+button.dataset.leg+" "+button.dataset.filing+" "+button.textContent).toLowerCase().includes(term);
        if(!button.hidden)matches++;
      }
      row.hidden=!matches;
      total+=matches;
    }
    group.hidden=!total;
    count+=total;
  }
  document.querySelector("#count").textContent=count+(count===1?" option":" options");
  document.querySelector("#hint").textContent="Premium per lot · Signed = taken · — no quote";
  const empty=document.querySelector("#noFilings");
  empty.hidden=count>0;
  empty.textContent="No matching options. Try another expiry or clear the filters.";
}
