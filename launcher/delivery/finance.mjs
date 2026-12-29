// The public tape contains no principal, order ID, town key or user-written text.
const names={
  HOARD:"The Eternal Hoard",VENTURE:"Widows’ Walk Salvage",SHOP:"The Receipted Rat",WORKSHOP:"Saw & Surviving Son",
  FACTORY:"The Night Shift",TRADER:"Last Cart Out",BANK:"Garnet Trust",COOP:"Mutual Misfortune",
  BROKER:"The Middle Goblin",INSURER:"Acts of Gods",FUND:"Dragon’s Rest Fund",INDEX:"The Common Basket",
  EXCHANGE:"The Bid Pit",CORPORATION:"Several Limited Liabilities"
};
const news={
  CHARTER:"Charter filed",WAGES:"Crew paid",RETURN:"Goods recovered. The crew requests a larger share.",
  EATEN:"Crew missing. The expedition is now a matter for the executors.",
  SALVAGE:"The guild recognised its pick marks. A fifth of salvage was returned.",
  DISPUTE:"Claim refused. The alleged troll was collecting a statutory toll.",
  RUN:"Withdrawals impaired. Vellum has stopped taking visitors.",
  DEFAULT:"Payment missed",LIQUIDATED:"Creditors seized the estate. Equity trading closed.",
  DIVIDEND:"Dividend paid from realised profit",ELECTION:"Director elected",EXPANSION:"Expansion financed",
  MERGER:"Merger recorded",RECOVERY:"Insurance paid",AUDIT:"Accounts examined",MARGIN:"Additional short collateral required"
};
const kinds="CALL PUT FORWARD FUTURE BOND SOVEREIGN CONVERTIBLE MORTGAGE LOAN SHORT POLICY SWAP CREDIT SAVINGS".split(" ");
const figures="cash reserve income wages inputs fees debt dividends".split(" ");
export function validFinance(e,{list,row,integer}){
  if(!Object.hasOwn(e,"finance"))return true;
  const keys=new Set(),amount=n=>integer(n,0,1e12);
  const quote=(q,max)=>row(q,["issued","bid","ask","depth","tape"])&&integer(q.issued,0,max)&&
    integer(q.depth,0,max)&&amount(q.bid)&&amount(q.ask)&&list(q.tape,7,p=>Array.isArray(p)&&p.length===4&&
      integer(p[0],0,e.day)&&integer(p[1],1,1e12)&&integer(p[2],1,max)&&integer(p[3],0,1));
  return list(e.finance,96,f=>{
    if(!row(f,["market","id","kind","news","newsDay","failed","common","preferred","terms",...figures])||
       !integer(f.market,0,e.markets.length-1)||!integer(f.id,1,999999999))return false;
    const key=f.market+"-"+f.id;
    if(keys.has(key))return false;
    keys.add(key);
    return typeof f.kind==="string"&&Object.hasOwn(names,f.kind)&&(f.kind==="HOARD")===(f.id===1)&&
      typeof f.news==="string"&&Object.hasOwn(news,f.news)&&integer(f.newsDay,0,e.day)&&typeof f.failed==="boolean"&&
      figures.every(k=>amount(f[k]))&&quote(f.common,10)&&quote(f.preferred,4)&&list(f.terms,12,t=>{
        if(!Array.isArray(t)||t.length!==7)return false;
        const [kind,asset,size,price,fee,end,live]=t;
        return kinds.includes(kind)&&typeof asset==="string"&&(asset==="beads"||/^[cp][1-9][0-9]{0,8}$/.test(asset)||
          e.markets[f.market].quotes.some(q=>q[0]===asset))&&[size,price,fee].every(n=>integer(n,1,1e6))&&
          integer(end,e.day+1,e.day+120)&&typeof live==="boolean";
      });
  });
}
const fmt=n=>n.toLocaleString("en-US"),label=s=>s[0]+s.slice(1).toLowerCase();
function terms([kind,asset,n,price,fee,end,live]){
  const debt=["BOND","SOVEREIGN","LOAN","MORTGAGE","SAVINGS","CONVERTIBLE"].includes(kind);
  const rate=debt?" · "+(100*fee/(n*price)).toFixed(1)+"% promised over term":"";
  return `<li><b>${label(kind)}</b> · ${asset} × ${fmt(n)} @ ${fmt(price)} · ${debt?"interest":"fee"} ${fmt(fee)}${rate} · due day ${end} · ${live?"Signed":"Offered"}</li>`;
}
function tape(q,day){
  return q.tape.length?q.tape.map(([d,p,n,i])=>`<li>Day ${d} · ${n} × ${fmt(p)} · ${i?"Issue":"Resale"}${day-d>2?" · stale":""}</li>`).join(""):"<li>No recorded trades</li>";
}
function filing(f,day,market){
  const q=f.common,last=q.tape[0],profit=f.income-f.wages-f.inputs-f.fees;
  const cap=last&&(!f.preferred.issued||f.preferred.tape.length)&&!f.failed?
    fmt(last[1]*q.issued+(f.preferred.tape[0]?.[1]||0)*f.preferred.issued):"—";
  return `<details data-market="${market}" data-sector="${f.kind}">
   <summary><span><strong>${names[f.kind]}${f.id===1?"":" №"+f.id}</strong>${f.kind==="HOARD"?"<em>Formerly Lehman Brother's</em>":""}
     <small>${label(f.kind)} · ${market}</small></span>
    <span>${f.failed?"Closed":last?fmt(last[1]):"—"}<small>${last?"Day "+last[0]+(day-last[0]>2?" · stale":""):"No trades"}</small></span>
    <span>${q.bid||"—"} / ${q.ask||"—"}<small>${q.depth?q.depth+" at first ask":"No offer"}</small></span>
    <span class="earn"><span class="compact">Net </span>${fmt(profit)}<small>${fmt(f.dividends)} paid</small></span>
    <span class="dispatch">${news[f.news]}<small>Day ${f.newsDay}</small></span></summary>
   <div class="report"><p class="mobileNews">Day ${f.newsDay} · ${news[f.news]}</p>
   ${f.kind==="VENTURE"?"<p>Your claim survives the death of the expedition. We regret that the collateral may not.</p>":""}
   ${f.kind==="HOARD"?"<p>“A fallen kingdom is simply a debtor with an inconvenient forwarding address.” — Vellum</p>":""}
   <p>Cash ${fmt(f.cash)} · Reserve ${fmt(f.reserve)} · Debt ${fmt(f.debt)} · Revenue ${fmt(f.income)} · Wages ${fmt(f.wages)} · Inputs ${fmt(f.inputs)} · Fees and losses ${fmt(f.fees)}</p>
   <p>Outside shareholders hold ${q.issued}/10 common${f.kind!=="HOARD"?" and "+f.preferred.issued+"/4 preferred":""}. Market cap at last trades ${cap}.</p>
   <div class="columns"><div><b>Common · Last Trades</b><ul>${tape(q,day)}</ul></div>
   <div><b>Preferred · Bid ${f.preferred.bid||"—"} / Ask ${f.preferred.ask||"—"}</b><ul>${tape(f.preferred,day)}</ul></div>
   <div><b>Contracts</b><ul>${f.terms.map(terms).join("")||"<li>No public deeds</li>"}</ul></div></div>
   <a href="?market=${encodeURIComponent(market)}">Market Prices ↗</a> · <a href="?view=routes&amp;market=${encodeURIComponent(market)}">Trade Routes ↗</a></div></details>`;
}
export function financePanel(e,rows){
  const filings=e.finance||[],markets=new Map(rows.map(r=>[r.index,r.market]));
  return `<section id="filings" hidden aria-label="Finance">
    <div class="totals"><b>Day ${fmt(e.day)}</b> · ${filings.filter(f=>!f.failed).length} active · ${filings.filter(f=>f.failed).length} closed · ${fmt(filings.reduce((n,f)=>n+f.dividends,0))} paid out in reported markets</div>
    <div class="ruling"><b>Issuer / Branch</b><b>Common</b><b>Bid / Ask</b><b>Earnings</b><b class="dispatch">Latest Notice</b></div>
    ${filings.map(f=>filing(f,e.day,markets.get(f.market))).join("")}
    <p id="noFilings" class="blank" hidden>${filings.length?"No matching charters. Clear the filters to see all filings.":"No public filings from explored markets yet."}</p>
    <p class="caption">Town Ledger filings · Day ${fmt(e.day)} · Garnet beads · Up to seven recent trades per class. — means unavailable. Private holdings and orders stay in game. Crouch and use a market board for your account.</p>
  </section>`;
}
export const financeStyle=`
#ledger{flex-wrap:wrap}
#filings{font-variant-numeric:tabular-nums;max-height:max(330px,calc(100svh - 340px));overflow:auto}
#filings .ruling,#filings summary{display:grid;grid-template-columns:2fr 1fr 1fr 1fr 1.9fr;align-items:center;padding:12px 18px;gap:12px;border-top:1px solid var(--rule);font-size:14px}
#filings .totals{padding:0 18px 12px;color:var(--dim);font-size:13px}
#filings .ruling{color:var(--dim);font-size:12px}
#filings summary{cursor:pointer;overflow-wrap:anywhere}
#filings summary::-webkit-details-marker{display:none}
#filings summary strong{color:var(--gold)}
#filings summary strong:before{content:"▸ ";color:var(--sky)}
#filings details[open] strong:before{content:"▾ "}
#filings details[open],#filings summary:hover{background:#ffffff06}
#filings small,#filings em{display:block;color:var(--dim);font-size:12px;margin-top:4px}
#filings .report{padding:0 20px 16px;font-size:14px;line-height:1.55;overflow-wrap:anywhere}
#filings p{margin:8px 0}
#filings .columns{display:grid;grid-template-columns:1fr 1fr 1.4fr;gap:12px}
#filings ul{list-style:none;padding:0;margin:4px 0 12px;color:var(--dim)}
#filings .mobileNews,#filings .compact{display:none}
#filters:has([name=good][hidden]){grid-template-columns:1.5fr 1fr auto}
@media(max-width:800px){
 #filings .ruling,#filings summary{grid-template-columns:2fr 1fr 1fr 1fr;gap:6px;padding:10px;font-size:12px}
 #filings .dispatch{display:none}
 #filings .mobileNews{display:block}
 #filings .columns{grid-template-columns:1fr}
 #filings .report{padding:0 10px 10px}
 #filings .totals{padding-inline:10px}
 #filters:has([name=good][hidden]){grid-template-columns:1fr 1fr auto}
}
@media(max-width:480px){
 #ledger svg{display:none}
 #filings .ruling{display:none}
 #filings summary{grid-template-columns:repeat(3,minmax(0,1fr));gap:9px 5px;font-size:14px}
 #filings summary>span:first-child{grid-column:1/-1}
 #filings em,#filings summary>span:first-child small{margin-left:13px}
 #filings .compact{display:inline}
 #filings summary>span:nth-child(2):before{content:"Last "}
 #filings summary>span:nth-child(3):before{content:"Bid / Ask ";display:block;color:var(--dim);font-size:12px}
 #filings summary>span:nth-child(3) small{display:none}

 #filings .ruling{font-size:11px}
}
`;
