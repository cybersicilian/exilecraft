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
    const caption=`${kind} · Days ${first[0]}–${last[0]} · Close ${fmt(last[1])}${day-last[0]>2?" · stale":""}`;
    const week=weekly(q,day);
    const basis=week?`<small>7-Day Return · ${week.change} · ${fmt(week.first)} → ${fmt(week.last)} plus ${fmt(q.weekCash)} in dividends per share before fees</small>`:"";
    const marks=rows.map(([d,p,n],i)=>{
      const x=280-(i+1)*280/rows.length+140/rows.length,h=54*p/high,v=20*n/peak;
      return `<g><title>Day ${d} · close ${p} · volume ${n}</title><path d="M${x} 58v-${h}" stroke="var(--gold)" stroke-width="4"/><circle cx="${x}" cy="${58-h}" r="3" fill="var(--gold)"/><path d="M${x} 86v-${v}" stroke="var(--sky)" stroke-width="7"/></g>`;
    });
    body=`<div class="sessions"><div><b>${caption}</b>${basis}<svg viewBox="0 0 280 90" role="img" aria-label="${caption}. Price above volume."><path stroke="var(--rule)" d="M0 58H280 M0 86H280"/>${marks.join("")}</svg>
      <small>● Close above · ▮ volume below · trading days only</small></div>
      <div class="scrollDays" tabindex="0" aria-label="${kind} daily prices and volume">${schedule(kind+" History",["Close","Units","New"],rows.map(([d,p,n,a])=>["Day "+d,p,n,a]))}</div></div>`;
  }
  if(q.premiums)body+=`<div class="premiums">${schedule(kind+" Options",["Expiry","Strike","Units","Paid"],q.premiums.map(([d,end,put,k,n,fee])=>[(put?"Put":"Call")+" · d"+d,end,k,n,fee]))}<small>Premiums paid per contract at signing · charter writers only</small></div>`;
  return body;
}
