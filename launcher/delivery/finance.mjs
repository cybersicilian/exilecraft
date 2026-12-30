import {period, claimsTable, validLoss, validGround, groundReport, validShift, validTransfer, validRecruitment, validBridge, bridgeSchedule, deskWork, validIndemnity, validTrial, trialResult} from "./finance_reports.mjs";
// The public tape contains no principal, order ID, town key or user-written text.
import {validSeries, validWeek, weekly, sessions, optionFields, optionChains, filterChains} from "./finance_history.mjs";
export {financeStyle} from "./finance_style.mjs";
const names={
  HOARD:"The Eternal Hoard",VENTURE:"Widows’ Walk Salvage",SHOP:"The Receipted Rat",WORKSHOP:"Saw & Surviving Son",
  FACTORY:"The Night Shift",TRADER:"Last Cart Out",BANK:"Garnet Trust",COOP:"Mutual Misfortune",
  BROKER:"The Middle Goblin",INSURER:"Acts of Gods",FUND:"Dragon’s Rest Fund",INDEX:"The Common Basket",
  EXCHANGE:"The Bid Pit",CORPORATION:"Several Limited Liabilities"
};
const affiliations={CROWN:"Royal Bank of Last Resort",FAMILY:"Family Bank",GUILD:"Craft Mutual",ORDER:"Order of the Last Garnet"};
const nameOf=f=>f.charter?affiliations[f.charter]:names[f.kind];
const news={
  WRIT:"Expedition accounts filed",LAPSED:"The officer missed the deadline. The fee survived.",
  EVENING:"Evening workshop hired. Two workers paid. The town sent the room its own payslip.",
  CHARTER:"Charter filed",WAGES:"Crew paid",RETURN:"Goods recovered. The crew requests a larger share.",
  EATEN:"Crew missing. The expedition is now a matter for the executors.",
  SALVAGE:"The guild recognised its pick marks. A fifth of salvage was returned.",
  DISPUTE:"Claim refused. The alleged troll was collecting a statutory toll.",
  RUN:"Withdrawals impaired. Vellum has stopped taking visitors.",
  DEFAULT:"Payment missed",LIQUIDATED:"Creditors seized the estate. Equity trading closed.",
  DIVIDEND:"Dividend paid from realised profit",ELECTION:"Director elected",EXPANSION:"Expansion financed",
  MERGER:"Merger recorded",RECOVERY:"Insurance paid",AUDIT:"Accounts examined",MARGIN:"Additional short collateral required"
};
const kinds="CALL PUT FORWARD FUTURE BOND SOVEREIGN CONVERTIBLE MORTGAGE LOAN SHORT POLICY SWAP CREDIT SAVINGS CALAMITY WRIT".split(" ");
const counters="fishmonger chandler smelter gem_dealer sawyer mason corn_factor greengrocer draper tanner collier victualler ironmonger glazier joiner stationer apothecary armourer importer".split(" ");
const figures="cash reserve income wages inputs fees debt dividends".split(" ");
const commission={BANK:25,COOP:40,HOARD:20,BROKER:40,EXCHANGE:50};
function validDepth(q,max,integer){
  if(!Object.hasOwn(q,"desks"))return true;
  if(!Array.isArray(q.desks)||!q.desks.length||q.desks.length>6)return false;
  const seen=new Set(),prior=[0,0],count=[0,0];
  for(const line of q.desks){
    if(!Array.isArray(line)||line.length!==5)return false;
    const [desk,bid,price,size,rate]=line;
    if(!integer(desk,1,999999999)||!integer(bid,0,1)||!integer(price,1,1e12)||
       !integer(size,1,bid?512000000:max)||!Object.values(commission).includes(rate))return false;
    const key=[desk,bid,price].join("-");
    if(seen.has(key)||++count[bid]>3)return false;
    if(prior[bid]?(bid?price>prior[bid]:price<prior[bid]):price!==(bid?q.bid:q.ask))return false;
    seen.add(key);prior[bid]=price;
  }
  return !!count[0]===!!q.ask&&!!count[1]===!!q.bid;
}
export function validFinance(e,{list,row,integer}){
  if(!Object.hasOwn(e,"finance"))return true;
  const liens=new Set(),keys=new Set(),amount=n=>integer(n,0,1e12);
  const quote=(q,max)=>row(q,["issued","bid","ask","depth","tape",...["desks","daily","premiums","weekCash"].filter(k=>q&&Object.hasOwn(q,k))])&&validDepth(q,max,integer)&&integer(q.issued,0,max)&&
    integer(q.depth,0,max)&&amount(q.bid)&&amount(q.ask)&&list(q.tape,7,p=>Array.isArray(p)&&p.length===4&&
      integer(p[0],0,e.day)&&integer(p[1],1,1e12)&&integer(p[2],1,max)&&integer(p[3],0,1))&&validSeries(q,max,e.day,integer);
  return list(e.finance,96,f=>{
    if(!row(f,["market","id","kind","news","newsDay","failed","common","preferred","terms",...(f&&Object.hasOwn(f,"project")?["project"]:[]),...(f&&Object.hasOwn(f,"desk")?["desk"]:[]),...(f&&Object.hasOwn(f,"basket")?["basket"]:[]),...(f&&Object.hasOwn(f,"incidents")?["incidents"]:[]),...["corporate","counter","voyage","steward","events","plant","charter","proceeds","parent","advance","probate","ground","shift","meeting","transfer","bridge","recruitment"].filter(k=>f&&Object.hasOwn(f,k)),...figures])||
       !integer(f.market,0,e.markets.length-1)||!integer(f.id,1,999999999))return false;
    const key=f.market+"-"+f.id;
    if(keys.has(key))return false;
    keys.add(key);
    if(Object.hasOwn(f,"meeting")){
      const m=f.meeting;
      if(f.failed||!Array.isArray(m)||m.length!==2||!integer(m[0],0,10)||!integer(m[1],0,1)||
         !m.some(Boolean)||m[0]>f.common?.issued)return false;
    }
    if(Object.hasOwn(f,"recruitment")&&!validRecruitment(f,e.day,integer,row))return false;
    if(Object.hasOwn(f,"transfer")&&!validTransfer(f,e.day,integer,row))return false;
    if(Object.hasOwn(f,"shift")&&!validShift(f,e.day,integer,row))return false;
    if(Object.hasOwn(f,"ground")&&!validGround(f,e.day,integer,row))return false;
    if(Object.hasOwn(f,"advance")){
      const a=f.advance;
      if(!["BANK","COOP","HOARD"].includes(f.kind)||!row(a,["principal","promised","collected","due","impaired"])||
         !integer(a.principal,2,1e6)||!integer(a.promised,a.principal+1,Math.floor(a.principal*1.5))||
         !integer(a.collected,0,a.promised-1)||!integer(a.due,1,e.day+14)||
         typeof a.impaired!=="boolean"||!a.impaired&&a.collected!==0)return false;
    }
    if(Object.hasOwn(f,"bridge")&&!validBridge(f,integer))return false;
    if(Object.hasOwn(f,"parent")&&(f.failed||["HOARD","CORPORATION"].includes(f.kind)||!integer(f.parent,2,999999999)||
       !e.finance.some(p=>p?.market===f.market&&p.id===f.parent&&p.kind==="CORPORATION"&&!p.failed)))return false;
    if(Object.hasOwn(f,"desk")&&(!["HOARD","BANK","COOP","BROKER","EXCHANGE"].includes(f.kind)||
       !Array.isArray(f.desk)||![3,5,6].includes(f.desk.length)||
       f.desk.length===6&&(!amount(f.desk[5])||f.desk[5]+f.desk[4]>f.income||
         f.desk[5]&&!["HOARD","BANK","COOP"].includes(f.kind))||
       f.desk.length>=5&&(f.desk[3]!==commission[f.kind]||!amount(f.desk[4])||f.desk[4]>f.income)||!amount(f.desk[0])||!integer(f.desk[1],0,100)||
       !amount(f.desk[2])||f.desk[2]>f.cash))return false;
    if(Object.hasOwn(f,"probate")&&(!["BANK","COOP","HOARD"].includes(f.kind)||
       !integer(f.probate,1,f.income-(f.desk?.[4]??0)-(f.desk?.[5]??0))))return false;
    if(Object.hasOwn(f,"proceeds")&&(!f.failed||f.id===1||!integer(f.proceeds,1,f.income)))return false;
    if(Object.hasOwn(f,"charter")&&!(f.kind==="BANK"&&["FAMILY","CROWN"].includes(f.charter)||
       f.kind==="COOP"&&["GUILD","ORDER"].includes(f.charter)))return false;
    if(Object.hasOwn(f,"plant")){
      if(!["SHOP","WORKSHOP","FACTORY","VENTURE","TRADER"].includes(f.kind)||
         !Array.isArray(f.plant)||f.plant.length!==3)return false;
      const [scale,held,end]=f.plant;
      if(!integer(scale,1,10)||!integer(held,0,1000005)||!integer(end,0,e.day+7)||
         (held===0?end!==0:scale===10||held<6||end<=e.day||f.failed))return false;
    }
    if(Object.hasOwn(f,"steward")&&(f.kind!=="HOARD"||!["VELLUM","TITHE"].includes(f.steward)))return false;
    let prior=e.day;
    if(Object.hasOwn(f,"events")&&!list(f.events,5,a=>{
      if(!row(a,["day","kind","writer","result"])||!integer(a.day,0,prior)||typeof a.writer!=="boolean"||
         typeof a.result!=="string"||!Object.hasOwn(results,a.result)||!results[a.result].includes(a.kind))return false;
      prior=a.day;
      return true;
    }))return false;
    if(Object.hasOwn(f,"voyage")){
      const a=f.voyage;
      if(f.kind!=="VENTURE"||!row(a,["result","day","award","wages","restitution","fee",...(a&&Object.hasOwn(a,"cover")?["cover"]:[])])||
         typeof a.result!=="string"||!Object.hasOwn(outcomes,a.result)||!integer(a.day,0,e.day)||
         !integer(a.fee,1,250000)||!integer(a.award,0,1e6)||a.wages!==Math.floor(a.award/4)||!validIndemnity(a,e.day,row,integer)||
         a.restitution!==(a.result==="KIN"?Math.floor(a.award/3):a.result==="HEARING"?Math.floor(a.award/6):0))return false;
      if(["LAPSED","LOST"].includes(a.result)?a.award!==0:["CLEAR","RIVAL","PEST"].includes(a.result)?
          a.award<Math.max(4,2*a.fee)||a.award>5e5:a.award<Math.max(8,4*a.fee))return false;
    }
    if(Object.hasOwn(f,"corporate")&&(!Array.isArray(f.corporate)||f.corporate.length!==2||
       !integer(f.corporate[0],0,10)||!integer(f.corporate[1],0,4)||f.corporate[0]>f.common?.issued||f.corporate[1]>f.preferred?.issued))return false;
    if(Object.hasOwn(f,"counter")){
      const a=f.counter;
      if(!["SHOP","WORKSHOP","FACTORY","TRADER","CORPORATION"].includes(f.kind)||
         !row(a,["shop","end","gross","earned"])||!counters.includes(a.shop)||!integer(a.end,7,e.day+7)||
         !amount(a.gross)||!amount(a.earned)||a.earned!==Math.floor(a.gross/20)||a.earned>f.income)return false;
    }
    if(Object.hasOwn(f,"incidents")&&(f.kind!=="HOARD"||!list(f.incidents,4,a=>validLoss(a,e.day,row,integer))))return false;
    if(Object.hasOwn(f,"project")){
      const a=f.project;
      const fields=["need","good","units","received","day","principal","interest","end","lender","status","repaid"];
      if(a&&Object.hasOwn(a,"trial"))fields.push("trial");
      if(f.kind!=="HOARD"||!row(a,fields)||
          typeof a.need!=="string"||!Object.hasOwn(causes,a.need)||!causes[a.need].goods.includes(a.good)||
          !integer(a.units,1,12)||!integer(a.received,1,a.units*1000)||!integer(a.day,0,e.day)||a.end!==a.day+7||
          !integer(a.principal,1,1e6)||!integer(a.interest,1,a.principal)||!integer(a.lender,0,999999999)||
          !integer(a.repaid,0,a.principal+a.interest)||!validTrial(a,e.day,row,integer))return false;
      if(a.end>e.day?a.status!=="FUNDED"||a.repaid!==0:a.status!==(a.repaid===a.principal+a.interest?"REPAID":"DEFAULT"))return false;
    }
    const holdings=new Set();
    if(Object.hasOwn(f,"basket")&&(!["INDEX","FUND"].includes(f.kind)||!list(f.basket,63,lot=>{
      if(!Array.isArray(lot)||lot.length!==3)return false;
      const [id,c,p]=lot;
      if(!integer(id,1,999999999)||holdings.has(id)||id===f.id)return false;
      holdings.add(id);
      return integer(c,0,10)&&integer(p,0,4)&&c+p>0;
    })))return false;
    return typeof f.kind==="string"&&Object.hasOwn(names,f.kind)&&(f.kind==="HOARD")===(f.id===1)&&
      typeof f.news==="string"&&Object.hasOwn(news,f.news)&&integer(f.newsDay,0,e.day)&&typeof f.failed==="boolean"&&
      (f.news!=="EVENING"||!f.failed&&["WORKSHOP","FACTORY"].includes(f.kind)&&f.wages>=2&&f.fees>=2&&f.inputs>=1&&f.income>=4)&&
      figures.every(k=>amount(f[k]))&&quote(f.common,10)&&quote(f.preferred,4)&&validWeek(f,e.day,integer)&&list(f.terms,12,t=>{
        if(!Array.isArray(t)||![7,8,9,10].includes(t.length))return false;
        const [kind,asset,size,price,fee,end,live,ask,paid,when]=t;
        if(kind==="CALL"||kind==="PUT"){
          if(typeof asset!=="string"||!/^[cp][1-9][0-9]{0,8}$/.test(asset)||asset==="p1"||
             kind==="CALL"&&!integer(size,1,asset.startsWith("p")?4:10)||
             !e.finance.some(x=>x?.market===f.market&&x.id===Number(asset.slice(1))&&!x.failed))return false;
        }
        if(asset==="ground"){
          const g=e.finance.find(x=>x?.market===f.market&&x.id===1)?.ground;
          if(kind!=="MORTGAGE"||size!==1||!g||g.ask!==0||end>=g.end||liens.has(f.market))return false;
          liens.add(f.market);
        }
        if(t.length===8&&(!["LOAN","MORTGAGE"].includes(kind)||!live||!integer(size,1,1e6)||
           !integer(price,1,1e6)||!integer(ask,1,size*price-1)))return false;
        if(t.length===9&&(!["LOAN","MORTGAGE"].includes(kind)||typeof asset!=="string"||!(asset==="ground"||/^[cp][1-9][0-9]{0,8}$/.test(asset))||
           !integer(size,1,1e6)||!integer(price,1,1e6)||size*price<2||!integer(ask,0,size*price-1)||
           !integer(paid,0,e.day)||!integer(end,e.day+1,paid+120)||
           (live?ask<Math.floor(size*price*(e.day-paid)/(end-paid)):ask!==0)))return false;
        if(t.length===10&&(!["BOND","SOVEREIGN","CONVERTIBLE"].includes(kind)||!live||
           !integer(ask,0,1e6)||!integer(paid,0,1e6)||!integer(when,0,e.day)||!(ask||paid)||(!paid&&when)))return false;
        return kinds.includes(kind)&&(kind!=="WRIT"||["beads","ore","hunt"].includes(asset)&&size===1&&integer(fee,1,250000)&&integer(price,8,1e6)&&fee*4<=price)&&(kind!=="CALAMITY"||["beads","cargo"].includes(asset)&&size===1&&integer(fee,1,1e6)&&integer(price,4,1e6)&&fee*4<=price)&&typeof asset==="string"&&(asset!=="hunt"||kind==="WRIT")&&(asset==="beads"||asset==="ground"||asset==="hunt"||kind==="CALAMITY"&&asset==="cargo"||/^[cp][1-9][0-9]{0,8}$/.test(asset)||
          e.markets[f.market].quotes.some(q=>q[0]===asset))&&[size,price,fee].every(n=>integer(n,1,1e6))&&
          integer(end,e.day+1,e.day+120)&&typeof live==="boolean";
      });
  });
}
const fmt=n=>n.toLocaleString("en-US"),label=s=>s[0].toUpperCase()+s.slice(1).toLowerCase();
function resale(ask,paid,when,due){
  const listing=ask?"Ask "+fmt(ask)+" · "+(100*(due-ask)/ask).toFixed(2)+"% to maturity if paid":"";
  return [listing,paid?"Last transfer "+fmt(paid)+" · Day "+fmt(when):""].filter(Boolean).join(" · ");
}
function transfer(kind,ask,paid,when,due,fee,end,live){
  if(kind==="LOAN"||kind==="MORTGAGE"){
    const summary=ask?fmt(ask)+" principal paid · "+fmt(due-ask)+" due":fmt(due)+" due";
    if(paid===undefined)return summary+" at maturity";
    // Daily deeds carry cumulative principal and the opening date in the two extra columns.
    if(!live)return summary+" · Daily principal from signing";
    const next=paid+Math.ceil((ask+1)*(end-paid)/(due-fee));
    const amount=next===end?due-ask:Math.floor((due-fee)*(next-paid)/(end-paid))-ask;
    return summary+" · Daily · Next "+fmt(amount)+" on day "+fmt(next);
  }
  return resale(ask,paid,when,due);
}
function rider(face,premium){
  return (premium*4<face?"Excludes levies, empty tombs and lost final blows":"Includes levies, empty tombs and lost final blows · net bounty loss only")+" · lesser quarry excluded";
}
function terms([kind,asset,n,price,fee,end,live,ask,paid,when]){
  const debt=["BOND","SOVEREIGN","LOAN","MORTGAGE","SAVINGS","CONVERTIBLE"].includes(kind);
  const rate=debt?" · "+(100*fee/(n*price)).toFixed(1)+"% promised over term":"";
  return `<li><b>${label(kind)}</b> · ${asset==="ground"?"Market Ground":asset==="hunt"?"Great Hunt":asset} × ${fmt(n)} @ ${fmt(price)} · ${debt?"interest":"fee"} ${fmt(fee)}${rate}${kind==="POLICY"?" · "+rider(n*price,fee):""} · due day ${end} · ${live?"Signed":"Offered"} ${transfer(kind,ask,paid,when,n*price+fee,fee,end,live)}</li>`;
}
// Finance is nested in the market page, whose goods table owns its own sort controls.
function schedule(title,head,rows){
  const cell=(item,role)=>`<span role="${role}">${typeof item==="number"?fmt(item):item}</span>`;
  return `<div class="statement" role="table" aria-label="${title}" style="--measures:${head.length}">
    <div role="row">${[title,...head].map(x=>cell(x,"columnheader")).join("")}</div>
    ${rows.map(([name,...values])=>`<div role="row">${cell(name,"rowheader")}${values.map(x=>cell(x,"cell")).join("")}</div>`).join("")}
  </div>`;
}
const close=q=>q.daily?.[0]??q.tape[0];
function valuation(f,day){
  const classes=f.kind==="HOARD"?[f.common]:[f.common,f.preferred];
  const float=classes.filter(q=>q.issued>0);
  const recent=q=>close(q)&&day-close(q)[0]<=2;
  return !f.failed&&float.length&&float.every(recent)?
    float.reduce((sum,q)=>sum+q.issued*close(q)[1],0):"—";
}
function comparison(filings,markets,day){
  const observed=new Map(filings.filter(f=>f.incidents).map(f=>[f.market,
    f.incidents.filter(a=>day-7<a.day&&a.day<=day).sort((a,b)=>b.day-a.day)]));
  // Never sum unlike currencies, count unplaced stock as issued, or invent missing quotes.
  return `<div id="comparison" role="table" aria-label="Compare Charters" hidden>
    <div class="project headers" role="row">${["Charter / Market","Net","Market Cap","Dividends","Cash / Debt"].map(h=>`<b role="columnheader">${h}</b>`).join("")}</div>
    ${filings.map((f,rank)=>({f,rank,net:f.income-f.wages-f.inputs-f.fees})).sort((a,b)=>b.net-a.net).map(({f,rank})=>{
      const market=markets.get(f.market),earn=f.income-f.wages-f.inputs-f.fees;
      const cap=valuation(f,day),week=weekly(f.common,day);
      const events=week&&observed.get(f.market);
      const toggle=events?.length?`<button type="button" data-reports aria-expanded="false" aria-controls="reports-${rank}"
        aria-label="${nameOf(f)} · ${market} · ${events.length} local reports for the seven-day return">
        <span aria-hidden="true"></span> ${events.length} ${events.length===1?"Report":"Reports"}</button>`:"";
      return `<div role="rowgroup" data-balance="${rank}" data-market="${market}" data-earn="${earn}" data-income="${f.dividends}">
       <div role="row" class="project">
       <span role="cell"><button type="button" data-open="${rank}">${nameOf(f)}${f.id===1?"":" №"+f.id} ↗</button>
        <small>${market} · ${f.failed?"Closed":label(f.kind)}</small></span>
       <span role="cell"><i>Net</i><b>${fmt(earn)}</b><small>${fmt(f.income)} revenue</small></span>
       <span role="cell"><i>Market Cap</i>${cap==="—"?"—":fmt(cap)}
         <small>7d · ${week?.change??"—"}</small>${toggle}</span>
       <span role="cell"><i>Dividends</i>${fmt(f.dividends)}</span>
       <span role="cell"><i>Cash / Debt</i>${fmt(f.cash)} / ${fmt(f.debt)}</span>
       </div>
       ${toggle?period(events,market,day,rank,fmt):""}
      </div>`;
    }).join("")}
  </div>`;
}
function accounts(f,profit,day){
  const classes=f.kind==="HOARD"?[f.common]:[f.common,f.preferred],cap=valuation(f,day);
  const holders=[["Outstanding",...classes.map(q=>q.issued)]];
  if(f.corporate)holders.push(["Other charters",...classes.map((q,i)=>f.corporate[i])],
    ["Other holders",...classes.map((q,i)=>q.issued-f.corporate[i])]);
  holders.push(["Unissued",...classes.map((q,i)=>(i?4:10)-q.issued)]);
  return `<div class="accounts">
    ${schedule("Operations",["Beads"],[["Revenue",f.income],["Wages",-f.wages||0],["Inputs",-f.inputs||0],
      ["Fees and losses",-f.fees||0],["Net earnings",profit]])}
    ${schedule("Capital",["Beads"],[["Cash",f.cash],["Reserve target",f.reserve],["Debt due",f.debt],
      ["Dividends paid",f.dividends],["Market cap",cap]])}
    ${schedule("Ownership",classes.length===1?["Common"]:["Common","Preferred"],holders)}
    </div>${f.meeting?`<p class="meeting"><b>Director Election</b> · ${f.meeting[0]} of ${f.common.issued} common votes cast<br>
      ${f.meeting[1]?"Retaining earnings":"Scheduled dividends from available surplus"}. “The minutes are public. The minutes before the meeting cost extra.”</p>`:""}
    <small>Lifetime totals through day ${fmt(day)}. Market cap requires a trade in each outstanding class within two days. — means unavailable.</small>`;
}
function tape(q,day,kind){
  const rows=q.tape.map(([d,p,n,i])=>[i?"Issue":"Resale",d,p,n]);
  if(!rows.length)return `<div><b>${kind}</b><small>${q.daily?"Earlier trades below":"No recorded trades"}</small></div>`;
  const volume=q.tape.reduce((sum,t)=>sum+t[2],0);
  const gap=q.tape[0][1]-q.tape.at(-1)[1];
  const move=rows.length>1?` · <span aria-label="Price change">${gap>0?"↑ +":gap<0?"↓ ":"→ "}${fmt(gap)}</span>`:"";
  const stale=day-q.tape[0][0]>2?" · stale":"";
  return `<div>${schedule(kind,["Day","Price","Units"],rows)}
      <small>${fmt(volume)} shares in these trades${move}${stale}</small></div>`;
}
// Each entry is already public. Never derive a trader's identity or a price from an unfilled offer.
function instruments(filings,markets){
  const batches=new Map();
  for(const f of filings)for(const t of f.terms){
    const [kind,asset,n,price,fee,end,live,ask,paid,when]=t;
    const group=["CALL","PUT"].includes(kind)?"Options":
      ["BOND","SOVEREIGN","LOAN","CONVERTIBLE","MORTGAGE","SAVINGS"].includes(kind)?"Credit":
      ["FUTURE","FORWARD","SWAP"].includes(kind)?"Commodities":"Other";
    const market=markets.get(f.market);
    const key=[group,f.market,asset,end,price].join("/");
    const batch=batches.get(key)||{group,market,asset,end,price,items:[]};
    batch.items.push({f,kind,n,fee,live,ask,paid,when});
    batches.set(key,batch);
  }
  const output=[];
  for(const {group,market,asset,end,price,items} of [...batches.values()].sort((a,b)=>
      a.market.localeCompare(b.market)||a.asset.localeCompare(b.asset)||a.end-b.end||a.price-b.price)){
    for(const {f,kind,n,fee,live,ask,paid,when} of items.sort((a,b)=>a.kind.localeCompare(b.kind)||a.fee-b.fee)){
      const rate=kind==="POLICY"?`<small>${rider(n*price,fee)}</small>`:kind==="WRIT"?(asset==="ore"?"<small>3 fresh ore · crew receives a quarter</small>":
        asset==="hunt"?"<small>Great Hunt · half for a lesser quarry or a lost final blow</small>":"<small>Restless dead · officer must return</small>"):kind==="CALAMITY"?(asset==="cargo"?"<small>Marine · cash invoices only</small>":"<small>Storm and fire cover · town stores</small>"):group==="Credit"?`<small>${(100*fee/(n*price)).toFixed(2)}% promised for term</small>`:"";
      const issuer=kind==="SOVEREIGN"?"Town Treasury":kind==="WRIT"&&f.id===1?"Town Treasury":nameOf(f)+(f.id===1?"":" №"+f.id);
      const title=asset==="hunt"?"Great Hunt":asset==="ground"?"Market Ground":/^[cp][0-9]+$/.test(asset)?(asset[0]==="c"?"Common №":"Preferred №")+asset.slice(1):asset.replaceAll("_"," ");
      output.push(`<div role="row" class="contract" data-kind="${kind}" data-group="${group}" data-market="${market}">
        <span role="cell"><b>${label(kind)}</b> · ${title}<small>${market} · ${kind==="WRIT"?"Patron":"Filing"} ${issuer}</small></span>
        <span role="cell"><i>Expires </i>Day ${fmt(end)}</span>
        <span role="cell"><i>Units </i>${fmt(n)}</span>
        <span role="cell"><i>${group==="Options"?"Strike":kind==="WRIT"?"Bounty":"Price"} </i>${fmt(price)}</span>
        <span role="cell"><i>${group==="Credit"?"Interest":"Fee"} </i>${fmt(fee)}${rate}</span>
        <span role="cell">${live?"◆ Signed":"◇ Offered"}<small>${transfer(kind,ask,paid,when,n*price+fee,fee,end,live)}</small></span></div>`);
    }
  }
  return `<div id="contracts" role="table" aria-label="Contract terms in garnet beads" hidden>
    <div role="row" class="contract headings">${["Instrument / Market","Expiry","Units","Price / Strike","Fee / Interest","Status"].map(h=>`<b role="columnheader">${h}</b>`).join("")}</div>
    ${output.join("")}</div>`;
}
export function filingFilters(filings=[]){
  return `<select hidden name="book" aria-label="Finance view">
    <option value="">All Charters</option><option value="Compare">Compare Charters</option><option value="Options">Option Chains</option>
    <option value="Credit">Bonds and Loans</option><option value="Commodities">Commodity Contracts</option>
    <option value="Expeditions">Expeditions and Writs</option><option value="Other">Insurance, Shorts and Letters</option><option value="All">All Contracts</option>
    <option value="Funds">Funds and Indices</option><option value="Banks">Financial Institutions</option>
    <option value="Works">Public Works</option><option value="Claims">Risks and Claims</option><option value="News">Latest Notices</option></select>${optionFields(filings)}`;
}
function filterFilings(form,term){
  const group=form.elements.book.value,market=form.elements.market.value;
  const contracts=["All","Credit","Commodities","Options","Other"].includes(group);
  const section=document.querySelector("#filings"),news=group==="News";
  section.classList.toggle("notices",news);
  section.classList.toggle("works",group==="Works");
  const compare=group==="Compare",summary=section.querySelector("#comparison");
  summary.hidden=!compare;
  section.onclick=event=>{
    const toggle=event.target.closest("button[data-reports]");
    if(toggle){
      const region=document.getElementById(toggle.getAttribute("aria-controls"));
      region.hidden=!region.hidden;
      toggle.setAttribute("aria-expanded",String(!region.hidden));
      if(!region.hidden)region.scrollIntoView({block:"nearest"});
      return;
    }
    const button=event.target.closest("button[data-open]");
    if(!button)return;
    const detail=section.querySelector('details[data-rank="'+button.dataset.open+'"]');
    if(!detail.textContent.toLowerCase().includes(term))form.elements.q.value="";
    form.elements.book.value="";
    form.elements.book.dispatchEvent(new Event("input",{bubbles:true}));
    detail.open=true;
    detail.querySelector("summary").focus({preventScroll:true});
    detail.scrollIntoView({block:"nearest"});
  };
  const expeditions=group==="Expeditions";
  const chains=group==="Options";
  section.querySelector("#chains").hidden=!chains;
  section.querySelector("#contracts").hidden=chains||!contracts&&!expeditions;
  section.querySelector("#claimsList").hidden=group!=="Claims";
  section.querySelector("#worksList").hidden=group!=="Works";
  section.querySelector(".ruling").hidden=compare||contracts||group==="Works"||group==="Claims";
  section.querySelector(".totals").hidden=chains||compare||group==="Works"||group==="Claims";
  let count=0,earnings=0,dividends=0,writs=0;
  for(const row of section.querySelectorAll("details,.contract[data-market],.project[data-market],[data-balance]")){
    const match=(market===""||market===row.dataset.market)&&row.textContent.toLowerCase().includes(term);
    const sector=row.dataset.sector;
    const view=expeditions?sector==="VENTURE"||row.dataset.kind==="WRIT":compare?row.dataset.balance!==undefined:group==="Claims"?row.dataset.claim==="1":group==="Works"?row.dataset.project==="1":contracts?!!row.dataset.group&&(group==="All"||group===row.dataset.group):
      !!sector&&(news||!group||group==="Funds"&&["FUND","INDEX"].includes(sector)||
        group==="Banks"&&["HOARD","BANK","COOP","INSURER","BROKER","EXCHANGE"].includes(sector));
    row.hidden=!(match&&view);
    if(!row.hidden){
      count++;
      if(expeditions&&row.dataset.kind==="WRIT")writs++;
      if(compare){earnings+=Number(row.dataset.earn);dividends+=Number(row.dataset.income);}
    }
  }
  const noun=contracts?"contract":"charter";
  document.querySelector("#count").textContent=count+" "+noun+(count===1?"":"s");
  const none=section.querySelector("#noFilings");
  none.hidden=count>0;
  none.textContent=contracts?"No matching public contracts. Change the view or clear the filters.":none.dataset.message;
  if(contracts)document.querySelector("#hint").textContent="Grouped by market, asset and expiry. Prices are per unit. Fees cover the whole deed. A filing may list a third party’s offer on its shares. Offered terms can expire unsigned.";
  if(compare){
    document.querySelector("#hint").textContent="Selected filings · "+earnings.toLocaleString("en-US")+" net · "+
      dividends.toLocaleString("en-US")+" paid. Caps exclude stale prices. 7d uses common closes exactly a week apart plus cash dividends before fees.";
  }
  if(expeditions){
    const companies=count-writs;
    section.querySelector("#contracts").hidden=!writs;
    section.querySelector(".ruling").hidden=!companies;
    section.querySelector(".totals").hidden=true;
    document.querySelector("#count").textContent=companies+(companies===1?" venture":" ventures")+" · "+writs+(writs===1?" writ":" writs");
    document.querySelector("#hint").textContent="Latest local returns and unexpired writs. Only a signed crew can earn the bounty. Proof stays private until filed.";
    none.textContent="No matching expeditions or public writs in these markets.";
  }
  if(group==="Works"){
    document.querySelector("#hint").textContent="Latest town borrowing for food, repairs, roads and tools. Quantities show what arrived after losses.";
    none.textContent="No public works filed for these markets.";
    document.querySelector("#count").textContent=count+(count===1?" project":" projects");
  }
  if(group==="Claims"){
    document.querySelector("#hint").textContent="Four recent reports per market. Stores cover pays one bead per unit. Marine cover pays cash invoices. Both stop at the signed cap.";
    none.textContent="No local reports for these markets.";
    document.querySelector("#count").textContent=count+(count===1?" report":" reports");
  }
  if(chains)filterChains(form,term,market);
  if(news)document.querySelector("#hint").textContent="The latest filed event for each visible charter, newest first.";
  const list=section.querySelector(".charters");
  const details=Array.from(list.children).sort((a,b)=>news?Number(b.dataset.day)-Number(a.dataset.day)||a.dataset.rank-b.dataset.rank:a.dataset.rank-b.dataset.rank);
  if(list.firstElementChild!==details[0]||list.dataset.sorted!==String(news)){
    list.append(...details);
    list.dataset.sorted=String(news);
  }
  section.scrollTop=0;
}
export const filingClient=filterChains.toString()+"\n"+filterFilings.toString();

const provisions=["grain","produce","meals","fish","meat"];
const causes={
  FOOD:{title:"Food Relief",goods:provisions},
  QUARANTINE:{title:"Quarantine Provisions",goods:provisions},
  OUTFIT:{title:"Outfitting Commission",goods:["tools"]},
  ROAD:{title:"Road Materials",goods:["stone","ingots","create_parts"]},
  REPAIR:{title:"Housing Materials",goods:["stone","timber"]},
  TOOLS:{title:"Tool Shortage",goods:["tools"]}
};
function publicWorks(f,filings,market){
  const a=f.project;
  if(!a)return "";
  const lender=filings.find(x=>x.market===f.market&&x.id===a.lender);
  const source=!a.lender?"Private subscription":lender?nameOf(lender)+" №"+lender.id:"Local institution";
  const due=a.principal+a.interest;
  return `<p><b>${causes[a.need].title} · Day ${fmt(a.day)}</b><br>
    ${fmt(a.received/1000)} of ${a.units} ${a.good.replaceAll("_"," ")} reached the stores. ${trialResult(a,fmt)}
    ${source} advanced ${fmt(a.principal)} beads. ${fmt(due)} due on day ${fmt(a.end)}.
    ${a.status==="DEFAULT"?`Default · recovered ${fmt(a.repaid)}. “We are assured the mayor’s intentions were excellent.”`:
      a.status==="REPAID"?"Repaid in full.":"Repayment pending."}
    <a href="?view=routes&amp;market=${encodeURIComponent(market)}">Local Routes ↗</a></p>`;
}

function worksTable(filings,markets){
  const rows=filings.filter(f=>f.project).sort((a,b)=>b.project.day-a.project.day);
  return `<div id="worksList" role="table" aria-label="Public Works" hidden>
    <div role="row" class="project headers">${["Project / Market","Delivered","Lender","Due","Status"].map(h=>`<b role="columnheader">${h}</b>`).join("")}</div>
    ${rows.map(f=>{
      const a=f.project,market=markets.get(f.market);
      const institution=filings.find(x=>x.market===f.market&&x.id===a.lender);
      const lender=a.lender?institution?nameOf(institution)+" №"+a.lender:"Local institution":"Private subscription";
      const result=a.status==="REPAID"?"✓ Repaid":a.status==="DEFAULT"?"! Default":"◷ Open";
      return `<div role="row" data-project="1" class="project" data-market="${market}">
        <span role="cell"><b>${causes[a.need].title}</b> · Day ${fmt(a.day)}
          <small>${market}</small><a href="?view=routes&amp;market=${encodeURIComponent(market)}">Local Routes ↗</a></span>
        <span role="cell"><i>Delivered</i>${fmt(a.received/1000)} / ${fmt(a.units)}
          <small>${a.good.replaceAll("_"," ")}</small>${trialResult(a,fmt)}</span>
        <span role="cell"><i>Lender</i>${lender}<small>${fmt(a.principal)} advanced</small></span>
        <span role="cell"><i>Due</i>${fmt(a.principal+a.interest)} beads<small>Day ${fmt(a.end)}</small></span>
        <span role="cell"><b>${result}</b><small>${fmt(a.repaid)} repaid</small></span>
      </div>`;
    }).join("")}
  </div>`;
}
function fundReport(f,filings,day){
  if(!f.basket)return "";
  if(!f.basket.length)return "<p>No equity positions reported.</p>";
  const labels=[];
  let value=0,complete=true;
  for(const [id,c,p] of f.basket){
    const issuer=filings.find(x=>x.market===f.market&&x.id===id);
    labels.push((issuer?nameOf(issuer):"Charter")+" №"+id+" · "+[c&&c+" common",p&&p+" preferred"].filter(Boolean).join(", "));
    for(const [units,q] of [[c,issuer?.common],[p,issuer?.preferred]]){
      if(!units)continue;
      const last=q&&close(q);
      if(!last||day-last[0]>2||issuer.failed)complete=false;
      else value+=units*last[1];
    }
  }
  return `<p><b>Equity Basket · ${complete?fmt(value)+" beads":"Unpriced"}</b><br>
    Latest trades up to two days old. Excludes cash and other claims.</p><ul>${labels.map(x=>`<li>${x}</li>`).join("")}</ul>`;
}
const loans=["BOND","SOVEREIGN","SAVINGS","CONVERTIBLE","LOAN","MORTGAGE"];
const results={
  SIGNED:kinds,EXERCISED:["CALL","PUT","CONVERTIBLE","CREDIT"],DELIVERED:["FUTURE","FORWARD","WRIT"],
  RETURNED:["SHORT","SAVINGS"],DEFAULT:[...loans,"FUTURE","SHORT"],REPAID:loans,CLAIM:["POLICY","CALAMITY"],
  DENIED:["POLICY"],FIXED:["SWAP"],LAPSED:["CALL","PUT","CREDIT","POLICY","CALAMITY","WRIT"]
};
function settlementRole({kind,writer}){
  if(kind==="SAVINGS")return writer?"Bank":"Depositor";
  if(loans.includes(kind))return writer?"Borrower":"Lender";
  if(kind==="POLICY"||kind==="CALAMITY")return writer?"Insurer":"Policyholder";
  if(kind==="WRIT")return writer?"Patron":"Expedition";
  if(kind==="SHORT")return writer?"Lender":"Borrower";
  if(kind==="FUTURE"||kind==="FORWARD")return writer?"Seller":"Buyer";
  if(kind==="CREDIT")return writer?"Issuer":"Applicant";
  return writer?"Writer":"Holder";
}
function exposure(a,day){
  if(!a)return "";
  const state=a.impaired?"In Recovery":day>=a.due?"Awaiting Remittance":"Outstanding";
  const note=a.impaired?"The receiver has acknowledged a shortfall. Further payments depend on the estate.":
    day>=a.due?"The money has yet to arrive. A late courier proves no default.":"Funds in transit cannot pay local withdrawals.";
  return `<p><b>Branch Lending · ${state}</b><br>Due day ${fmt(a.due)} · ${note}</p>`+
    schedule("Branch Advance",["Beads"],[["Principal sent",a.principal],["Promised",a.promised],
      ["Collected",a.collected],["Still due",a.promised-a.collected]]);
}
function activity(f){
  const spirit=f.steward==="TITHE"?"Tithe · “Vellum counts the living. I prefer to count the insured.”":
    f.steward==="VELLUM"?"Vellum · “Six crowns have fallen. Their debts are standing.”":"";
  const rows=(f.events||[]).map(a=>["Day "+fmt(a.day)+" · "+label(a.kind),settlementRole(a),label(a.result)]);
  return (spirit?`<p><b>At the Counter</b><br>${spirit}</p>`:"")+
    (rows.length?schedule("Recent Settlements",["Side","Result"],rows):"");
}
const outcomes={
  QUARRY:"The named hunter struck the final blow. The assessor signs in pencil, in case the beast appeals.",
  PEST:"Below Act IV. The nuisance schedule pays half. The insurer classifies the teeth as a dental expense.",
  RIVAL:"Final blow uncredited. Half the bounty returns to the patron. A bystander is an act of competition.",
  ASSAY:"Three fresh ore delivered. The guild weighed the claim before it weighed the ore.",
  LOST:"The shift was lost. The patron recovered the bounty. The guild disputes ownership of the teeth.",
  REST:"The dead were laid to rest. Their creditors remain active.",
  CLEAR:"Site cleared without a prize. The patron reclaimed the unpaid balance.",
  PRIZE:"The heirloom was recovered. No prior family claim was filed.",
  HEARING:"The guild proved the cost of salvage. The treasury held a sixth for the family. The clerk charged for dividing by six.",
  KIN:"The family recognised the heirloom before the auditors could misplace it.",
  LAPSED:"No timely return. The patron recovered the bounty. The venture lost its fee."
};
function voyage(a){
  if(!a)return "";
  const shift=["ASSAY","LOST"].includes(a.result),court=a.result==="HEARING"?1:0;
  if(a.cover||["QUARRY","PEST","RIVAL"].includes(a.result)){
    const net=a.award-a.wages-a.fee,c=a.cover,hunt=a.result!=="CLEAR";
    const title=hunt?"Great Hunt":"Empty Tomb";
    const rows=[["Bounty paid",a.award],[hunt?"Hunter’s wage":"Officer’s wage",-a.wages],
      ["Signing fee",-a.fee],["Writ proceeds",net]];
    if(c)rows.push(["Insurance premium",-c.premium],["Claim paid",c.paid],
      ["After insurance",net+c.paid-c.premium]);
    return `<section class="huntReport" aria-label="${title} Return">
      <p><b>${title} · Day ${fmt(a.day)}</b><br>${outcomes[a.result]}
      ${c?`<small>Day ${fmt(c.day)} · ${c.paid?"Claim paid":"Claim denied"} · Limit ${fmt(c.limit)} · Patron recovered ${fmt(c.bounty-a.award)}</small>`:""}</p>
      ${schedule("Writ Settlement",["Beads"],rows)}
      <small>${hunt?"The reeve pays the hunter separately. ":""}${c?"Only this writ and its settled claim are shown.":"No linked insurance settlement reported."}</small>
    </section>`;
  }
  return `<p><b>Expedition Return · Day ${fmt(a.day)}</b><br>${outcomes[a.result]}<br>
    Award ${fmt(a.award)} − ${shift?"crew bonus":"wages"} ${fmt(a.wages)} − restitution ${fmt(a.restitution)} − fee ${fmt(a.fee)}
    ${court?"− court fee 1":""} = <b>${fmt(a.award-a.wages-a.restitution-a.fee-court)} ${shift?"before shift costs":"net"}</b></p>`;
}
function depthTable(f){
  const book=(q,title)=>{
    if(!q.desks)return "";
    const levels=q.desks.map(([desk,bid,price,size,divisor])=>[
      (bid?"↓ Bid":"↑ Ask")+" №"+desk,price,size,"1 / "+divisor]);
    return schedule(title,["Price","Shares","Fee"],levels);
  };
  if(!f.common.desks&&!f.preferred.desks)return "";
  return `<div class="depth">${book(f.common,"Common Desks")}${book(f.preferred,"Preferred Desks")}</div>
    <small>Up to three levels per side. Secondary sellers pay the desk fee per share, rounded down. New issues are exempt.</small>`;
}
function board(f,filings){
  if(!f.parent&&f.kind!=="CORPORATION")return "";
  const links=filings.flatMap((p,i)=>p.market===f.market&&(p.id===f.parent||p.parent===f.id)?
    [`<button type="button" data-open="${i}">${nameOf(p)} №${p.id} ↗</button>`]:[]);
  return links.length?`<p><b>${f.parent?"Elected Director":"Directs"}</b> · ${links.join(" · ")}<br>“The chair has changed hands. The debts prefer to sit where they are.”</p>`:"";
}
function filing(f,day,market,rank,filings){
  const q=f.common,last=close(q),profit=f.income-f.wages-f.inputs-f.fees;
  const work=deskWork(f,news[f.news],fmt);
  return `<details data-market="${market}" data-sector="${f.kind}" data-rank="${rank}" data-day="${work.day}">
   <summary><span><strong>${nameOf(f)}${f.id===1?"":" №"+f.id}</strong>${f.kind==="HOARD"?"<em>Formerly Lehman Brother's</em>":""}
     <small>${label(f.kind)} · ${market}</small></span>
    <span>${last?fmt(last[1]):"—"}<small>${last?"Day "+last[0]+(day-last[0]>2?" · stale":""):"No trades"}</small></span>
    <span>${f.failed?"Closed":`${q.bid||"—"} / ${q.ask||"—"}<small>${q.depth?q.depth+" at first ask":"No offer"}</small>`}</span>
    <span class="earn"><span class="compact">Net </span>${fmt(profit)}<small>${fmt(f.dividends)} paid</small></span>
    <span class="dispatch">${work.headline}<small>Day ${work.day}</small></span></summary>
   <div class="report">${groundReport(f.ground,fmt)}${publicWorks(f,filings,market)}<p class="mobileNews">Day ${work.day} · ${work.headline}</p>${work.detail}
   ${board(f,filings)}${voyage(f.voyage)}
   ${f.proceeds?`<p><b>Receiver Sales</b> · ${fmt(f.proceeds)} beads included in revenue through day ${fmt(day)}.<br>
     Debt remaining · ${fmt(f.debt)}. Depositors rank ahead of bonds. “The inventory has found a better home than its owners.”</p>`:""}
   ${f.kind==="VENTURE"?"<p>Your claim survives the death of the expedition. We regret that the collateral may not.</p>":""}
   ${f.charter==="CROWN"?`<p><b>Founding Subscription</b> · Town treasury · 2 common at 10 each + 1 filing fee<br>
     Commercial loans · “His Majesty guarantees the seal. The seal guarantees nothing.”</p>`:
     f.charter?`<p>${f.charter==="ORDER"?"Treasury loans · The poor inherit the earth. The Order retains the mineral rights.":f.charter==="GUILD"?"Private loans · A skilled hand is worth two endorsements.":"Private and treasury loans · Death is a change of management."}</p>`:""}
   ${exposure(f.advance,day)}${bridgeSchedule(f,schedule)}
   ${f.probate?`<p class="probate"><b>Estate Fees</b> · ${fmt(f.probate)} earned at one bead per succession.<br>
     “We waive the requirement that the client attend.”</p>`:""}
   ${activity(f)}
   ${accounts(f,profit,day)}
   ${f.plant?`<p><b>Operating Capacity</b> · ${fmt(f.plant[0])} ${f.plant[0]===1?"lot":"lots"} per shift${f.plant[1]?`<br>Building fund · ${fmt(f.plant[1])} beads reserved until day ${f.plant[2]}<br>Needs a free worker and local materials. Unspent capital returns to the charter.`:""}</p>`:""}
   ${sessions(q,"Common",day,fmt,schedule)}${sessions(f.preferred,"Preferred",day,fmt,schedule)}
   ${depthTable(f)}
   ${f.desk?`<p><b>Filing Desk №${f.id}</b> · 1 bead per charter · ${fmt(f.desk[0])} missed payments<br>
     ${fmt(f.desk[2])} available for operations · ${f.desk[1]}% held against longer debt. Today’s and tomorrow’s payments take priority.
     ${f.desk.length>=5?`<br>One bead per ${f.desk[3]} of each secondary sale per share · ${fmt(f.desk[4])} earned in trading fees.`:""}
     ${f.desk.length===6&&["HOARD","BANK","COOP"].includes(f.kind)?`<br>Household transfers · 1 bead each · ${fmt(f.desk[5])} earned. The address is sealed. The postage is public.`:""}</p>`:""}
   ${f.counter?`<p><b>${f.counter.shop.split("_").map(label).join(" ")} Counter</b> · ${day>=f.counter.end?"Ended":"Term to"} day ${f.counter.end}<br>
     ${fmt(f.counter.gross)} in receipts · ${fmt(f.counter.earned)} in commissions · 6 paid up front</p>`:""}
   ${fundReport(f,filings,day)}
   <div class="columns">${tape(q,day,"Common")}
   <div>${f.kind==="HOARD"?"":`${tape(f.preferred,day,"Preferred")}<small>Bid ${f.preferred.bid||"—"} / Ask ${f.preferred.ask||"—"}</small>`}</div>
   <div><b>Contracts</b><ul>${f.terms.map(terms).join("")||"<li>No public deeds</li>"}</ul></div></div>
   <a href="?market=${encodeURIComponent(market)}">Market Prices ↗</a> · <a href="?view=routes&amp;market=${encodeURIComponent(market)}">Trade Routes ↗</a></div></details>`;
}
export function financePanel(e,rows){
  const filings=e.finance||[],markets=new Map(rows.map(r=>[r.index,r.market]));
  return `<section id="filings" hidden aria-label="Finance">
    <div class="totals"><b>Day ${fmt(e.day)}</b> · ${filings.filter(f=>!f.failed).length} active · ${filings.filter(f=>f.failed).length} closed · ${fmt(filings.reduce((n,f)=>n+f.dividends,0))} paid out in reported markets</div>
    <div class="ruling"><b>Issuer / Branch</b><b>Common</b><b>Bid / Ask</b><b>Earnings</b><b class="dispatch">Latest Notice</b></div>
    <div class="charters">${filings.map((f,i)=>filing(f,e.day,markets.get(f.market),i,filings)).join("")}</div>
    ${instruments(filings,markets)}
    ${optionChains(filings,markets,e.day,fmt,nameOf)}
    ${worksTable(filings,markets)}
    ${claimsTable(filings,markets,fmt)}
    ${comparison(filings,markets,e.day)}
    <p id="noFilings" class="blank" hidden data-message="${filings.length?"No matching charters. Clear the filters to see all filings.":"No public filings from explored markets yet."}">${filings.length?"No matching charters. Clear the filters to see all filings.":"No public filings from explored markets yet."}</p>
    <p class="caption">Town Ledger filings · Day ${fmt(e.day)} · Garnet beads · Up to 28 trading days, seven recent trades per class and twelve deeds per filing. — means unavailable. Private holdings and orders stay in game. Crouch and use a market board for your account.</p>
  </section>`;
}
