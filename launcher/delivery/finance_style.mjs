export const financeStyle=`
#ledger{flex-wrap:wrap}
#filings .project{display:grid;grid-template-columns:2fr 1fr 1.5fr 1fr .9fr;align-items:center;gap:15px;padding:18px;border-top:1px solid var(--rule);font-size:14px;overflow-wrap:anywhere}
#filings button[data-open]{color:var(--gold);background:none;border:0;text-align:left;min-height:32px;padding:0;max-width:100%;white-space:normal;overflow-wrap:anywhere}
#filings button[data-open]:is(:hover,:focus-visible){text-decoration:underline}
#comparison .project{align-items:start}
#filings button[data-reports]{border:0;background:none;color:var(--sky);min-height:32px;text-align:left;white-space:normal;padding:0 6px;font-size:13px}
#filings button[data-reports]:is(:hover,:focus-visible){text-decoration:underline}
#filings button[data-reports] span{display:inline-block;width:6px;height:6px;margin:0 6px 1px 0;border:solid currentColor;border-width:0 2px 2px 0;transform:rotate(-45deg)}
#filings button[data-reports][aria-expanded=true] span{transform:rotate(45deg)}
#filings .interval{margin:0 18px 16px;border-left:2px solid var(--sky);padding:2px 14px;font-size:14px;line-height:1.4;overflow-wrap:anywhere}
#filings .interval ol{list-style:none;margin:12px 0;padding:0;display:grid;gap:10px;grid-template-columns:repeat(auto-fit,minmax(min(100%,190px),1fr))}
#filings .interval b{color:var(--gold)}
#filings .headers{color:var(--dim);font-size:12px;padding-block:10px}
#filings .project span b{color:var(--gold)}
#filings .project i{display:none}
#filings .project a{display:inline-block;margin-top:8px}
@media(max-width:740px){
 #filings .project{grid-template-columns:1fr 1fr;gap:14px;padding:14px}
 #filings button[data-open],#filings button[data-reports]{min-height:44px}
 #filings .headers{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);padding:0}
 #filings .project span:first-child{grid-column:1/-1}
 #filings .project i{display:block;color:var(--dim);font-style:normal;font-size:12px;margin-bottom:3px}
}
#filings{font-variant-numeric:tabular-nums;max-height:max(330px,calc(100svh - 340px));overflow:auto}
#filings .ruling,#filings summary{display:grid;grid-template-columns:2fr 1fr 1fr 1fr 1.9fr;align-items:center;padding:12px 18px;gap:12px;border-top:1px solid var(--rule);font-size:14px}
#contracts .contract{display:grid;grid-template-columns:2.1fr 1fr .6fr 1fr 1.15fr .85fr;gap:10px;align-items:center;font-size:14px;padding:12px 18px;border-top:1px solid var(--rule);overflow-wrap:anywhere}
#contracts .headings{font-size:12px;color:var(--dim)}
#contracts .contract b:not([role]){color:var(--gold)}
#contracts i{display:none}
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
#filings .columns,#filings .accounts{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:18px;margin:14px 0}
#filings .depth{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr));gap:14px;margin:14px 0}
#filings .sessions{margin:16px 0;display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr));gap:14px}
#filings .sessions svg{display:block;width:100%;max-height:130px;margin:6px 0}
#filings .sessions b{color:var(--gold);font-size:14px}
#filings .scrollDays{max-height:174px;overflow:auto;padding-right:4px}
#filings .scrollDays [role=row]:first-child{position:sticky;top:0;background:#211e19;z-index:1}
#filings .premiums{overflow:auto;margin:12px 0}
#filings .premiums .statement{min-width:260px}
#filings .huntReport{display:grid;grid-template-columns:1.4fr minmax(220px,1fr);gap:6px 24px;align-items:center;border-block:1px solid var(--rule);padding:10px 0 12px;margin:12px 0}
#filings .huntReport p{margin:0}
#filings .huntReport small{grid-column:1/-1}
#filings .huntReport .statement [role=row]:last-child{font-weight:700;color:var(--gold)}
@media(max-width:680px){
 #filings{max-height:none;overflow:visible}
 #filings .huntReport{grid-template-columns:1fr;gap:10px}
}
#filings .statement{font-size:13px}
#filings .statement [role=row]{display:grid;grid-template-columns:1.45fr repeat(var(--measures),minmax(0,1fr));padding:5px 0;gap:5px;border-bottom:1px solid var(--rule);text-align:right;align-items:baseline}
#filings .statement [role=row]>:first-child{color:var(--dim);text-align:left}
#filings .statement [role=row]:first-child{color:var(--dim);font-size:12px}
#filings .statement [role=row]:first-child>:first-child{font-size:14px;color:var(--gold);font-weight:700}
#filings .accounts .statement:nth-child(-n+2) [role=row]:last-child{font-weight:700}
#filings .batch{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,250px),1fr));max-width:760px;gap:6px 24px;margin:12px 0}
#filings .batch p{margin:0;font-weight:600;line-height:44px}
#filings .batch p a{display:inline-block;min-height:44px}
#filings .batch .batchRoute{display:flex;flex-direction:row;align-items:center;gap:4px;width:fit-content;min-height:44px}
#filings .batch [role=row]:last-child{font-weight:700}
#filings .report small{line-height:1.4}
@media(max-width:1000px){#filings .accounts,#filings .columns{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media(max-width:740px){#filings .accounts,#filings .columns{grid-template-columns:1fr;gap:12px}}
#filings ul{list-style:none;padding:0;margin:4px 0 12px;color:var(--dim)}
#filings .mobileNews,#filings .compact{display:none}
#filters:has([name=good][hidden]){grid-template-columns:1.5fr 1fr 1fr auto}
@media(max-width:800px){
 #filings .ruling,#filings summary{grid-template-columns:2fr 1fr 1fr 1fr;gap:6px;padding:10px;font-size:12px}
 #filings .dispatch{display:none}
 #filings.notices .dispatch{display:block;grid-column:1/-1}
 #filings.notices .mobileNews{display:none}
 #contracts .contract{grid-template-columns:1fr 1fr 1fr;gap:10px;padding:12px 10px}
 #contracts .headings{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%);padding:0}
 #contracts .contract>span:first-child{grid-column:span 2}
 #contracts .contract>span:last-child{grid-column:1/-1;display:flex;flex-wrap:wrap;align-items:baseline;gap:4px 10px}
 #contracts .contract>span:last-child small{margin:0;flex:1 1 140px}
 #contracts i{display:block;color:var(--dim);font-size:12px;font-style:normal}
 #filters [name=book]{grid-column:1/-1}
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
.yieldTo{position:absolute;clip-path:inset(50%);width:1px;height:1px;overflow:hidden;white-space:nowrap}
#chains .chain{font-size:14px;border-top:1px solid var(--rule);font-variant-numeric:tabular-nums}
#chains .chainTitle{padding:6px 18px 12px}
#chains .chainTitle small{display:block;margin:0;color:var(--dim)}
#chains .pair{display:grid;grid-template-columns:1.5fr 1fr 1fr 1fr;align-items:center;border-top:1px solid var(--rule);padding:2px 18px;gap:8px}
#chains .heads{padding-block:9px;color:var(--dim);font-size:13px}
#chains .pair>*:not(.terms):not(:first-child){text-align:center}
#chains .strike{font-size:15px;background:#ffffff08;padding:7px 1px}
#chains .leg{display:flex;align-items:center;flex-direction:column;min-width:0}
#chains .leg button{display:flex;gap:8px;padding:4px;min-height:40px;align-items:center;justify-content:center}
#chains .leg b{color:var(--fg);font-size:16px}
#chains .leg span{font-size:13px;color:var(--gold)}
#chains .leg:has([data-leg]):not(:has([data-leg]:not([hidden])))::before{content:"Filtered";color:var(--dim);font-size:12px}
#chains [data-deal=signed] .terms{color:var(--dim)}
#chains [data-deal=signed] .leg span{color:var(--sky)}
#chains .pair>*{overflow-wrap:anywhere;min-width:0}
#filters:has([name=expiry]:not([hidden])){grid-template-columns:minmax(0,1.6fr) 1.1fr 1.2fr .95fr 1fr auto}
@media(max-width:980px){
 #filters:has([name=expiry]:not([hidden])){grid-template-columns:minmax(0,1.5fr) minmax(0,1fr) minmax(0,1fr) auto}
 #filters [name=expiry]{grid-row:2;grid-column:2}
 #filters [name=deal]{grid-row:2;grid-column:3}
}
@media(max-width:800px){
 #filters:has([name=expiry]:not([hidden])){grid-template-columns:minmax(0,1fr) minmax(0,1fr) auto}
 #filters:has([name=book]:not([hidden])){grid-template-columns:minmax(0,1fr) minmax(0,1fr) auto}
 #filters:has([name=book]:not([hidden])) [name=market]{grid-column:1;grid-row:2}
 #filters [name=book]{grid-column:2/-1;grid-row:2}
 #filters:has([name=book]:not([hidden])) select{font-size:13px;padding-inline:7px 17px}
 #filters:has([name=book]:not([hidden]))>*{min-height:44px}
 #filters [name=expiry]{grid-row:3;grid-column:1}
 #filters [name=deal]{grid-row:3;grid-column:2/-1}
 #chains .chainTitle{padding-inline:10px}
 #chains .pair{padding-inline:10px}
}
@media(max-width:600px){
 #chains .pair{grid-template-columns:1fr 1.15fr 1fr;gap:5px;padding-block:7px}
 #chains .terms{grid-column:1/-1;font-size:13px;color:var(--dim)}
 #chains .heads>:first-child{position:absolute;width:1px;height:1px;overflow:hidden;clip-path:inset(50%)}
 #chains .leg button{flex-wrap:wrap;gap:2px 5px;max-width:100%}
 #chains .leg span{font-size:12px}
 #chains .strike{font-size:14px}
}
`;
