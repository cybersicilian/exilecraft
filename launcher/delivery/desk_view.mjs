import {deskImage,deskPaths,seal} from "./desk_art.mjs";

// Source PNGs only. Both the outer router and the GET handler use this allowlist.
const fmt=n=>n.toLocaleString("en-US",{maximumFractionDigits:2});
// Original Commons font glyphs, checked byte-for-byte by test_world.py.
export const gems={
  diamond:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA4klEQVR4nGOcfu08AyWAiSLdDAwMLLgkuqpq/iPzy9paGIkyoAuqceviJXCxg48fwMXRDWJEDgOQIpBGGQ4ehocfPzMwszPCDUBSg2IIC7oLYJpjWqpRxD89eATSiOEFRpgLYLZH1lYxiCgoMigoKzKYKKuA5c7cvcNwZu8+uCHIrmDBFjAwzfayCnCxB3fvgw0gGIgwxTAAsh3Ef/MAIYbTgIOPH6DYAjMIpBmb7VhjoQzqR2wA3f8YLoABWGiDnA8DsADF6wIGpISEHmUwV+FNSNgMQnIV1qSM0wBiAcW5EQAjU38VqmLBwQAAAABJRU5ErkJggg==",
  sapphire:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA8ElEQVR4nGMsmHKNgRLARJFuBgYGFlwSy6d2/EfmR2ZXMBJlwHKoxjkLJsLF9p5+DhdHN4gJXTNI4+1LcxkUlFEcANIIxuguY0F3gb0RD8PDj58Z/AKmoIh/e3sHbABOLyyH2q7v2M7AI67IoGJsy6CtKg6Wu3r7JcOds2A1cFfAvMKCLWAkZGTAmp1NJeFiL54ogl2B0wXI4MWTJ3A2yHYQ/8vL+wzYAAsyBxTaMFteIBkE0ozNdhBgRE6JUL+B/YoNwOSQo5IFl0KY82EAFqB4XcCAlJDQowzmKvSEhGEAukFIrsKalHEaQCygODcCANI8eGFmU2bIAAAAAElFTkSuQmCC",
  topaz:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA8ElEQVR4nGN8szeNgRLARJFuBgYGFlwSrQ3L/yPzqxsiGYkyoBWqsX3JXLjYlzt74OLoBjEihwFIEUjjL6lAhocfPzOoft0DNwBJDYohLOgugGk+lqfOcAxJ/MbjHyCNuL3QCrV9YbwUg4oCL4OjoxKDkJI+WO7dvYsMDPvvwWwHq4W5ggVbwMgqioI186i4wMVU7r8GuwKnC5DB4/uvGRgYLsJtB/HvPPjMgA2wIHNAgYVsy+P7kMADacZmO9ZYqIb4EatimBzeWAABWGiDAw8KYAGK1wUMSAkJPcpgrsKbkLAZBAO4kjJOA4gFFOdGAB9Mf6qVTKgaAAAAAElFTkSuQmCC",
  garnet:"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAA80lEQVR4nGM8EpXBQAlgokg3AwMDCy6J5q2b/yPza719GYkyoBmqcV5nK1zs/qETcHF0g5jQNYM0rn7zgOFdiB+KwbXevmCM7jIWdBfwJkczPPz4mWGSjiWK+KPvX8AG4PRCM9T2YlkdBnluPgY7OXkGRRUliBfu3GM49OghSA3cFTCvsGALGHlhQbBmRTsLuNjDt+/BrsDpAmQAUszAcA9uO4j/8OsnBmyABZkDCm1kWx6+PQuhv37CajsIMCKnRKjfwH7FBmByyFHJgkshzPkwAAtQvC5gQEpI6FEGcxV6QsIwAN0gJFdhTco4DSAWUJwbAZ7BeGxyPCdjAAAAAElFTkSuQmCC",
};
const beadPaths=Object.keys(gems).map(g=>"/economy/"+g+".png");
function beadImage(path){
  return Uint8Array.from(atob(gems[path.slice(9,-4)]),c=>c.charCodeAt(0));
}
export function bead(gem){
  return `<img class="bead" src="/economy/${gem}.png" alt="" aria-hidden="true" title="${gem}" width="16" height="16">`;
}
// Coins.split / BeadText.format. Sort on the original total, largest denomination first for display.
export function split(total){
  const parts=[];
  for(let index=3;index>=0&&total>0;index--){
    const count=index===0?total:total%100;
    if(count)parts.unshift([index,count]);
    total=Math.floor(total/100);
  }
  return parts;
}
const denominations=Object.keys(gems);
export function spoken(total){
  const parts=split(Math.abs(total));
  if(!parts.length)return "0 garnet beads";
  return (total<0?"minus ":"")+parts.map(([i,n])=>fmt(n)+" "+denominations[i]+(n===1?" bead":" beads")).join(", ");
}
export function money(total){
  if(!Number.isSafeInteger(total))return "—";
  const parts=split(Math.abs(total));
  if(!parts.length)parts.push([3,0]);
  const label=spoken(total);
  // Allow a line break between denominations, never between a count and its gem.
  const face=parts.map(([i,n],j)=>"<span>"+(total<0&&!j?"−":"")+fmt(n)+bead(denominations[i])+"</span>").join(" ");
  return `<span class="beadSum" role="img" aria-label="${label}" title="${label}">${face}</span>`;
}
export const economyPaths=[...beadPaths,...deskPaths];
export const economyImage=path=>beadPaths.includes(path)?beadImage(path):deskImage(path);

export function counterTabs(){
  const views=[
    ["","STOCKS","Stocks"],["Options","OPTIONS","Options"],["All","CONTRACTS","Contracts"],
    ["Banks","BANK","Banks"],["Funds","FUND","Funds"],["Expeditions","VENTURE","Writs"],
    ["Claims","RISK","Risks"],["News","NEWS","News"]
  ];
  return `<div id="counterTabs" role="group" aria-label="Finance Shortcuts" hidden>
    ${views.map(([key,icon,name])=>`<button type="button" data-counter="${key}" aria-pressed="false">${seal(icon)}${name}</button>`).join("")}
    </div>`;
}

export function deskRates(f,fmt){
  if(!f.desk)return "";
  const [missed,held,liquid,rate,fees,postage]=f.desk;
  const transfers=postage!==undefined&&["HOARD","BANK","COOP"].includes(f.kind);
  const cell=(pic,name,quantity)=>`<div><dt>${seal(pic)}${name}</dt><dd>${quantity}</dd></div>`;
  return `<section class="deskRates" aria-label="Filing Desk №${f.id}">
    <b>Filing Desk №${f.id}</b><dl>
    ${cell("BANK","Available",money(liquid))}
    ${cell("VAULT","Held",held+"%")}
    ${cell("RISK","Missed",fmt(missed))}
    ${cell("QUILL","Charter",money(1))}
    ${rate?cell("BROKER","Per Share",`${money(1)} / ${money(rate)}`)+cell("RECEIPTS","Fees",money(fees)):""}
    ${transfers?cell("POST","Transfer",money(1))+cell("TRADER","Postage",money(postage)):""}
    </dl><small>Today and tomorrow first. Reserve applies to later debts.${transfers?" “The address is sealed. The postage is public.”":""}</small>
    </section>`;
}

export function deskLinks(f,market){
  const place=encodeURIComponent(market);
  return `<div class="deskLinks"><a href="?market=${place}">${seal("GOODS")}Market Prices ↗</a>
    <a href="?view=routes&amp;market=${place}">${seal("TRADER")}Trade Routes ↗</a></div>
    <small class="ledgerPath">${seal("PORTFOLIO")}In Game · Crouch + Use Board → Stocks → c${f.id}${f.id===1?"":" / p"+f.id}</small>`;
}

export function issueBadge(f){
  return seal(f.failed?"ESTATES":f.kind);
}

export function deskHead(f,headline){
  if(f.news==="RETURN"&&f.kind!=="VENTURE")return f.kind==="TRADER"?"Delivery sold":"Shift completed";
  return headline;
}

export const deskStyle=`
.deskSign{width:16px;height:16px;vertical-align:-3px;image-rendering:pixelated;flex:none;pointer-events:none}
#ledger .deskSign{vertical-align:middle}
#counterTabs:not([hidden]){display:grid;grid-template-columns:repeat(8,minmax(0,1fr));margin:6px 18px 10px;gap:2px;border-block:1px solid var(--rule)}
#counterTabs button{padding:4px 2px;white-space:nowrap;display:flex;align-items:center;justify-content:center;gap:6px;min-height:44px;font-size:14px;color:var(--dim);background:transparent;border:none}
#counterTabs button[aria-pressed=true]{color:var(--fg);box-shadow:inset 0 -2px var(--gold);background:#ffdd9910}
#counterTabs button:hover{background:#ffffff12;color:var(--fg)}
#counterTabs button:focus-visible{outline:2px solid var(--sky);outline-offset:-2px}
#filings .deskSign,.good .deskSign{margin-right:5px}
#filings summary .deskSign{width:24px;height:24px;vertical-align:-6px}
.beadSum>span{display:inline-block;white-space:nowrap;font-variant-numeric:tabular-nums}
#filings .deskRates dd{border:0;padding:0}
#filings .deskRates dt{border:0;padding:3px 0}
#filings .compact{margin-right:.2em}
#filings .beadSum>span{font:inherit;color:inherit}
#chains .leg button{max-width:100%;flex-wrap:wrap;min-height:44px;gap:3px 6px}
#chains .leg button .beadSum{color:var(--fg);font:inherit}
#hint .bead,#filings .bead{vertical-align:-2px;image-rendering:pixelated}
#filings .bead{margin-left:1px;vertical-align:-2px;width:14px;height:14px}
#filings .deskRates{margin:12px 0;padding-block:8px;border-block:1px solid var(--rule)}
.deskRates dl{margin:6px 0 0;display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,118px),1fr));gap:6px 14px}
.deskRates dl div{min-width:0}
.deskRates dt{display:flex;align-items:center;color:var(--dim);font-size:13px}
.deskRates dd{margin:0 0 0 21px;font-weight:650}
.deskLinks{display:flex;gap:8px 14px;flex-wrap:wrap}
#filings .deskLinks a{display:inline-flex;align-items:center;min-height:44px}
#filings .ledgerPath{margin-top:0}
#filings .deskRates small{margin-top:10px}
#filings .ruling .deskSign,#filings .contract .deskSign{vertical-align:middle}
#filings .contract a{color:var(--sky)}
#chains .leg .bead{margin-left:3px}
#chains .chainTitle .deskSign{margin-right:6px}
@media(max-width:900px){
 #counterTabs button{flex-direction:column;font-size:12px;gap:3px;min-height:48px}
}
@media(max-width:680px){
 #counterTabs:not([hidden]){grid-template-columns:repeat(4,minmax(0,1fr));margin-inline:10px}
 #counterTabs button:nth-child(n+5){display:none}
 #filings .deskSign{margin-right:4px}
 #filings summary .deskSign{width:16px;height:16px;vertical-align:-3px}
 #filings .leg .bead{width:12px;height:12px}
}
@media(max-width:480px){
 #ledger .deskSign{display:none}
 #filings .deskLinks a{font-size:13px}
 #filings .deskValue .compact{margin-right:0}
 #ledger button{min-height:44px}
 #filings .deskValue .bead{width:12px;height:12px}
}
`;
