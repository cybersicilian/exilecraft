// Local dated evidence is shared by the claims register and matched returns.
// Only the counter that filed the event can supply it. No resident IDs enter either view.
import {seal} from "./desk_art.mjs";
import {money} from "./desk_view.mjs";
const titleReport=["Title register","Public credit paused for seven days"];
const risks={
  WILDFIRE:["Wildfire"],FLOOD:["Flood"],TORNADO:["Tornado"],SACK:["Sacking"],
  WAR:["War Declared",...titleReport],CONTEST:["Contested Succession",...titleReport],
  REVOLT:["Revolt",...titleReport],PARTITION:["Title Divided",...titleReport],
  PLAGUE:["Plague","Health register","Higher wages for returning crews. Towns can borrow to stock two days of provisions."],
  BEAST:["Beast Raid","Town watch","Higher expedition risk for seven days. “Please retain the tooth as proof of service.”"],
  LEAN:["Lean Season","Crop calendar","Shops can hedge produce costs before stocks run low."],
  BASKET:["Food Price Surge","Market board","A basket of grain, produce and a prepared meal costs at least 25% more than a week ago. Banks cut new loan limits for three days. “Bread has outbid the smith.”"],
  GRAIN:["Grain Shortfall","Weighhouse","Recorded output fell by at least half in a day. Expedition crews can buy ahead. “Or hire smaller heroes.”"],
  CROP:["Produce Shortfall","Weighhouse","Recorded output fell by at least half in a day. Shops can hedge their costs."],
  WRECK:["Shipwreck","Port invoices","Cash invoices only. “The manifest floated. The merchandise declined.”"],
  LABOUR:["Labour Shortage","Hiring hall","Cautious banks pause new unsecured loans to idle firms for up to three days. “Our estimate of hands included the ones holding the ledger.”"],
  FREIGHT:["Cargo Shortfall","Delivery receipts","Banks halve the capital they count for unsecured trader loans for seven days."],
  MILL:["Mill Recorded","Town survey","An extra shift needs an extra lot, wage and toll."]
};
const sources={
  ANNAL:["Annal Return",2],FIELD:["District Scales",1],TOWN:["Town Tally",0]
};
function validHarvest({cause,day,harvest:h},row,integer){
  if(!["CROP","GRAIN"].includes(cause)||!row(h,["source","observed","before","after"])||
    typeof h.source!=="string"||!Object.hasOwn(sources,h.source))return false;
  return integer(h.observed,1,day)&&h.observed===day-sources[h.source][1]&&
    Number.isFinite(h.before)&&h.before>=2&&h.before<=1e9&&
    Number.isFinite(h.after)&&h.after>=0&&h.after<=h.before/2&&
    (h.source!=="FIELD"||integer(h.before,2,1e9)&&integer(h.after,1,1e9));
}
function cropChange(h,fmt){
  return `<b>${fmt(h.before)} <span aria-hidden="true">→</span><span class="yieldTo"> to </span>${fmt(h.after)}</b> units`;
}
function cropSource(h,fmt){
  return `${sources[h.source][0]}<small>Days ${fmt(h.observed-1)}–${fmt(h.observed)}</small>`;
}
export function validLoss(a,day,row,integer){
  const crop=!!a&&Object.hasOwn(a,"harvest");
  if(!row(a,["cause","day","lost","paid",...(crop?["harvest"]:[])])||typeof a.cause!=="string"||!Object.hasOwn(risks,a.cause)||
     !integer(a.day,0,day)||!integer(a.lost,0,1e12)||!integer(a.paid,0,Math.min(1e6,a.lost)))return false;
  if(crop&&!validHarvest(a,row,integer))return false;
  if(a.cause==="LABOUR")return a.lost>0&&a.lost<=63&&a.paid===0;
  if(a.cause==="FREIGHT")return a.lost>0&&a.paid===0;
  return ["FLOOD","WILDFIRE","TORNADO","WRECK"].includes(a.cause)||a.paid===0&&(a.cause==="SACK"||a.lost===0);
}
function measured(cause,lost,fmt){
  if(cause==="LABOUR")return fmt(lost)+(lost===1?" shift":" shifts")+" unfilled";
  if(cause==="FREIGHT")return fmt(lost)+" units short";
  if(cause==="WRECK")return money(lost);
  return fmt(lost)+" units";
}
export function period(events,market,day,rank,fmt){
  return `<div hidden role="row" id="reports-${rank}" class="interval"><div role="cell" aria-colspan="5">
    <b>${market} · Days ${fmt(day-6)}–${fmt(day)}</b>
    <small>Recent local filings during this return period. Price effects are unknown.</small>
    <ol>${events.map(({cause,day,lost,paid,harvest})=>{
      const [title,source]=risks[cause];
      if(harvest)return `<li>Day ${fmt(day)} · ${title} · ${cropChange(harvest,fmt)}<small>${sources[harvest.source][0]} · Days ${fmt(harvest.observed-1)}–${fmt(harvest.observed)}</small></li>`;
      const amount=lost?` · ${measured(cause,lost,fmt)}`:"";
      const cover=paid?` · ${money(paid)} paid`:"";
      return `<li><b>Day ${fmt(day)}</b> · ${title}${amount}${cover}<small>${source||"Relief ledger"}</small></li>`;
    }).join("")}</ol>
    <a href="?market=${encodeURIComponent(market)}">Market Prices ↗</a>
  </div></div>`;
}
export function claimsTable(filings,markets,fmt){
  const items=filings.flatMap(f=>(f.incidents||[]).map(a=>({...a,market:markets.get(f.market)})));
  items.sort((a,b)=>b.day-a.day||a.market.localeCompare(b.market));
  return `<div id="claimsList" role="table" aria-label="Risks and Claims" hidden>
    <div role="row" class="project headers">${["Event / Market","Filed","Source","Impact","Paid"].map(h=>`<b role="columnheader">${h}</b>`).join("")}</div>
    ${items.map(({day,market,cause,lost,paid,harvest})=>{
      const [label,office,note]=risks[cause];
      const marine=cause==="WRECK",freight=cause==="FREIGHT",excluded=cause==="SACK"||freight,source=office||"Relief ledger";
      const status=note||(excluded?"“Arson with a flag is foreign policy.”":paid?"Stores indemnity":"No indemnity filed");
      return `<div class="project" role="row" data-claim="1" data-market="${market}">
       <span role="cell"><b>${label}</b> · ${market}<small>${status}</small><a href="?market=${encodeURIComponent(market)}">Market Prices ↗</a></span>
       <span role="cell"><i>Filed</i>${fmt(day)}</span>
       <span role="cell"><i>Source</i>${harvest?cropSource(harvest,fmt):source}</span>
       <span role="cell"><i>Impact</i>${harvest?cropChange(harvest,fmt):!lost&&office&&!marine?"—":measured(cause,lost,fmt)}</span>
       <span role="cell"><i>Paid</i>${marine?money(paid):office&&!freight?"—":freight?"Excluded from stores":excluded?"Excluded":money(paid)}</span>
      </div>`;
    }).join("")}</div>`;
}

export function validGround(f,day,integer,row){
  const g=f.ground;
  if(f.kind!=="HOARD"||!row(g,["active","end","turnover","gross","rent","ask"])||
    typeof g.active!=="boolean"||!integer(g.end,0,day+28)||!integer(g.turnover,0,1e12)||
    !integer(g.gross,0,1e12)||!integer(g.rent,0,Math.floor(g.gross/10))||!integer(g.ask,0,1e6))return false;
  return g.end===0?g.active&&!g.gross&&!g.rent&&g.ask===8:g.end>day&&g.gross-g.rent*10<=64*9;
}
export function groundReport(g,fmt){
  if(!g)return "";
  const title=!g.end?"Open · 28 days":(g.active?"Registered":"Suspended")+" to day "+fmt(g.end);
  const ask=g.ask&&g.active?" · "+(g.end?"Resale ask ":"Grant ")+money(g.ask):"";
  return `<p class="ground"><b>Market Ground</b> · ${title}${ask}<br>
    Seven-day turnover ${money(g.turnover)} · eligible sales this lease ${money(g.gross)} · rent paid ${money(g.rent)}<br>
    ${money(1)} per ${money(10)} settled by each other firm. Moving the square can stop rent. The lease conveys no building rights.</p>`;
}

const shifts={
  BANKER:[["HOARD","BANK","COOP"],"Banker","Loan Funded","An officer screened a further debt application. The borrower still has to pay."],
  UNDERWRITER:[["HOARD","BANK","BROKER","FUND"],"Underwriter","Issue Underwritten","Bought new shares to fund a working shift. “The prospectus guarantees a place in the queue for bad news.”"],
  BROKER:[["HOARD","BANK","BROKER","EXCHANGE"],"Broker","Orders Crossed","Cleared a price gap between desks. “A third party has invoiced them for the difference.”"],
  EDITOR:[["HOARD","BANK","BROKER","EXCHANGE"],"Editor","The Daily Assay","A verified dispatch went to press for "+money(1)+" plus wages. “We withhold the price of ink for fear of a run.”"],
  ANALYST:[["HOARD","BANK","BROKER","FUND"],"Analyst","Stake Purchased","Bought an existing share after reviewing earnings. “Scrutiny confers no immunity to dragons.”"]
};
export function validShift(f,day,integer,row){
  const s=f.shift;
  return row(s,["role","day"])&&integer(s.day,0,day)&&typeof s.role==="string"&&Object.hasOwn(shifts,s.role)&&
    shifts[s.role][0].includes(f.kind)&&(!f.charter||s.role==="BANKER")&&f.wages>0&&
    (s.role!=="EDITOR"||f.fees>0);
}
export function validTransfer(f,day,integer,row){
  const r=f.transfer;
  return f.failed&&f.id!==1&&row(r,["day","kind","principal","price","promised"])&&
    ["BOND","SOVEREIGN","CONVERTIBLE"].includes(r.kind)&&integer(r.day,0,day)&&
    integer(r.principal,1,1e12)&&integer(r.price,1,1e6)&&r.price===Math.ceil(r.principal*3/4)&&
    integer(r.promised,r.principal+1,r.principal+1e6);
}
const recipes={FACTORY:["ore","ingots"],WORKSHOP:["timber","furniture"],SHOP:["produce","meals"],TRADER:["produce","meals"]};
export function validBatch(f,day,integer,row){
  const r=f.batch;
  return Object.hasOwn(recipes,f.kind)&&row(r,["day","lots","bought","inputs","wages","sold","gross","rent"])&&
    integer(r.day,0,day)&&integer(r.lots,1,11)&&integer(r.bought,0,r.lots)&&
    integer(r.inputs,r.bought,f.inputs)&&(r.bought>0||r.inputs===0)&&integer(r.wages,r.lots,Math.min(14*r.lots,f.wages))&&
    integer(r.sold,0,100)&&integer(r.gross,r.sold,f.income)&&(r.sold>0||r.gross===0)&&
    integer(r.rent,0,Math.min(Math.ceil(r.gross/10),f.fees-r.lots));
}
export function batchReport(f,schedule,link,market){
  const r=f.batch;
  if(!r)return "";
  const [input,output]=recipes[f.kind];
  const goods=id=>link(r.lots+" "+(r.lots===1?id.replace(/s$/,""):id),id);
  const rows=[["Town Sales × "+r.sold,r.gross],["Inputs × "+r.bought,-r.inputs],
    ["Wages",-r.wages],["Clearing",-r.lots]];
  if(r.rent)rows.push(["Ground Rent",-r.rent]);
  rows.push(["Cash Change",r.gross-r.inputs-r.wages-r.lots-r.rent]);
  const stored=r.bought<r.lots||r.sold!==r.lots?" Includes stored goods.":"";
  const routes="?view=routes&amp;market="+encodeURIComponent(market);
  return `<div class="batch"><div><b>${seal(f.kind)}Production · Day ${r.day}</b>
    <p>${goods(input)} → ${goods(output)}</p>
    <small>Included in accounts.${stored} Town sales stop at the gate.</small>
    <a class="batchRoute" href="${routes}">${seal("TRADER")}Trade Routes ↗</a></div>
    ${schedule("Last Shift",["Beads"],rows)}
  </div>`;
}
export function validRecruitment(f,day,integer,row){
  const r=f.recruitment;
  return ["SHOP","WORKSHOP","TRADER","FACTORY","VENTURE"].includes(f.kind)&&f.fees>0&&
    row(r,["posted","bonus","hired","wages"])&&integer(r.posted,0,day)&&integer(r.bonus,1,2)&&
    integer(r.hired,0,day)&&integer(r.wages,0,f.wages)&&
    (r.wages===0&&r.hired===0||r.wages>r.bonus&&r.posted<r.hired&&r.hired<=r.posted+7);
}
export function deskWork(f,headline,fmt){
  const last=receiverReport(f,headline,fmt),r=f.recruitment;
  if(!r)return last;
  const day=r.wages?r.hired:r.posted;
  const label=r.wages?"Outside Hire":"Hiring Notice";
  const result=r.wages?money(r.wages)+" paid for the shift, including the premium.":"No outside hire recorded.";
  const detail='<p class="recruitment">'+seal("HIRED")+'<b>'+label+'</b> · Day '+fmt(day)+'<br>'+
    'Posted day '+fmt(r.posted)+' for '+money(1)+' · +'+money(r.bonus)+' per lot. '+result+
    '<br>“The letter travelled first class. The applicant walked.”</p>';
  if(day<last.day)return {...last,detail:last.detail+detail};
  return {headline:label,day,detail:detail+'<small>'+last.headline+' · Day '+fmt(last.day)+'</small>'+last.detail};
}
function receiverReport(f,headline,fmt){
  const last=staffReport(f,headline,fmt),r=f.transfer;
  if(!r)return last;
  const label={BOND:"Corporate Bond",SOVEREIGN:"Treasury Bond",CONVERTIBLE:"Convertible Bond"}[r.kind];
  const detail=`<p class="receiverTransfer">${seal("ESTATES")}<b>Receiver Sale</b> · Day ${fmt(r.day)} · ${label}<br>
    ${money(r.price)} paid for ${money(r.principal)} principal. The buyer can collect ${money(r.promised)} if the issuer pays.
    Outstanding estate claims · ${money(f.debt)}. Depositors rank ahead of bonds.<br>
    “We sold the promise. Fulfilment was never in stock.”</p>`;
  if(r.day<last.day)return {...last,detail:last.detail+detail};
  return {headline:"Receiver Sale",day:r.day,detail:detail+`<small>${last.headline} · Day ${fmt(last.day)}</small>`+last.detail};
}
function staffReport(f,headline,fmt){
  const s=f.shift;
  if(!s)return {headline,day:f.newsDay,detail:""};
  const [,role,title,description]=shifts[s.role];
  const recent=s.day>f.newsDay||s.day===f.newsDay&&f.news==="CHARTER";
  const prior=recent?`<small>Day ${fmt(f.newsDay)} · ${headline}</small>`:"";
  return {headline:recent?title:headline,day:Math.max(s.day,f.newsDay),
    detail:`<p class="deskWork"><b>${role}</b> · Day ${fmt(s.day)} · Desk payroll<br>${description}${prior}</p>`};
}

// Only an adjudicated shortfall may carry a matched receipt. A smaller award
// reduces wages too. Calculate the actual forgone net before applying the cap.
export function validIndemnity(a,day,row,integer){
  if(!Object.hasOwn(a,"cover"))return true;
  const c=a.cover;
  if(!["CLEAR","PEST","RIVAL"].includes(a.result)||!row(c,["bounty","premium","limit","paid","day"])||
     !integer(c.bounty,8,1e6)||Math.floor(c.bounty/2)!==a.award||!integer(c.day,a.day,day)||
     !integer(c.limit,1,1e12)||!integer(c.premium,1,1e6)||!integer(c.paid,0,1e6))return false;
  const net=c.bounty-Math.floor(c.bounty/4)-(a.award-a.wages);
  return c.paid===(a.result!=="PEST"&&c.premium*4>=c.limit?Math.min(net,c.limit):0);
}

// Publication stops at the local loan and the crew’s return. No land patent,
// site, crew identity or source of the survey belongs on the public tape.
export function validTrial(a,day,row,integer){
  if(!Object.hasOwn(a,"trial"))return true;
  const r=a.trial;
  return a.need==="OUTFIT"&&a.received>=1000&&row(r,["day","ore"])&&
    integer(r.day,a.day+1,Math.min(a.end-1,day))&&[0,2].includes(r.ore);
}
export function trialResult(a,fmt){
  if(!a.trial)return "";
  const result=a.trial.ore?"2 extra ore · 1 to the town, 1 to the crew.":"No ore. “The bond survives the pick.”";
  return `<small>Day ${fmt(a.trial.day)} · 1 tool used<br>${result}</small>`;
}

// A bridge is one of the published bonds. Never count a second obligation
// or infer a connection from coinciding maturity dates across markets.
export function validBridge(f,integer){
  const a=f.advance,b=f.bridge;
  return !!a&&!f.failed&&Array.isArray(b)&&b.length===2&&integer(b[0],2,10)&&
    b[0]<a.promised&&integer(b[1],0,1)&&a.promised-a.principal>1&&Array.isArray(f.terms)&&
    f.terms.some(t=>Array.isArray(t)&&t[0]==="BOND"&&t[1]==="beads"&&t[2]===1&&
      t[3]===b[0]&&t[4]===1&&t[5]===a.due+2&&t[6]===Boolean(b[1]));
}

export function bridgeSchedule(f,schedule){
  if(!f.bridge)return "";
  const [face,live]=f.bridge,a=f.advance;
  const rows=[["⇢ Expected",a.due,a.promised-a.collected],[live?"⇠ Due":"⇠ If funded",a.due+2,face+1]];
  return '<div class="bridge"><p>'+seal("BANK")+'<b>Bridge Bond · '+(live?"Signed":"Offered")+'</b> · '+money(face)+
    ' principal to meet withdrawals. Deposits rank first.</p>'+schedule("Branch Cash Flow",["Day","Beads"],rows)+
    '<small>Unsecured. A missed collection can break both promises. “The road is closed. Interest travels on foot.”</small></div>';
}
