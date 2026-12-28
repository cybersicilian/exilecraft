// Archive only validated public map fields. One exporter writes a rolling, world-scoped
// index. The spare slot keeps the prior index valid until publication succeeds.
const limit=128;
const slot=n=>"world/atlas/"+n+".json";

function survey(atlas){
  if(!atlas?.territory?.tiles?.length)return null;
  const tiles=[],positions=new Map();
  atlas.tiles.forEach((tile,i)=>{
    if(tile[3].length===256){positions.set(i,tiles.length);tiles.push(tile)}
  });
  const borders=(atlas.borders??[]).map(([i,edges])=>[positions.get(i),edges]);
  const territory={...atlas.territory,tiles:atlas.territory.tiles.map(([i,...runs])=>[positions.get(i),...runs])};
  return {tiles,borders,territory};
}

// Match visible columns in world coordinates. Table indices (including profile
// references) are local to one survey and runs can split as fog clears.
function compareLand(before,after,visit){
  const key=(frame,i)=>frame.tiles[i][0]+","+frame.tiles[i][1];
  const rows=new Map(before.territory.tiles.map(row=>[key(before,row[0]),row]));
  const seen=new Set();
  for(const b of after.territory.tiles){
    const a=rows.get(key(after,b[0]));
    if(!a)continue;
    let i=1,j=1;
    while(i<a.length&&j<b.length){
      const left=a[i]>>8,right=b[j]>>8,pair=left*1025+right;
      if(left&&right&&!seen.has(pair)){
        seen.add(pair);
        visit(before.territory.areas[left-1],after.territory.areas[right-1]);
      }
      const x=i+1<a.length?a[i+1]&255:256,y=j+1<b.length?b[j+1]&255:256;
      if(x<=y)i++;
      if(y<=x)j++;
    }
  }
}

// A war appears on several profiles. A principal must still be observable
// across the change, since allies can enter or leave a continuing war.
function conflicts({areas,profiles=[]}){
  const houses=new Set(areas.filter(a=>a.length===5).map(a=>a[2]));
  const wars=new Map();
  for(const p of profiles)for(const w of p.wars){
    const {attacker,defender,cause,goal}=w;
    wars.set(JSON.stringify([attacker,defender,cause,goal]),w);
  }
  return {houses,wars};
}

export function mapEvents(before,after){
  if(!before||!after)return [];
  const groups=new Map();
  function add(kind,description){
    if(!groups.has(kind))groups.set(kind,{kind,count:0,lines:[]});
    const group=groups.get(kind);
    // Keep the public index bounded even for a continent-wide change.
    if(++group.count<=2)group.lines.push(description);
  }
  const old=conflicts(before.territory),now=conflicts(after.territory);
  function changes(from,to,kind){
    for(const [key,{attacker,defender,goal}] of from.wars){
      if(to.wars.has(key))continue;
      if(![attacker,defender].some(h=>from.houses.has(h)&&to.houses.has(h)))continue;
      add(kind,attacker+" vs "+defender+(goal?" · "+goal:""));
    }
  }
  changes(now,old,"start");
  changes(old,now,"end");
  const crowns=new Set();
  compareLand(before,after,(a,b)=>{
    if(a[0]!==b[0]||!a[1]||!b[1])return;
    const owner=x=>x[2]||x[1];
    if(a[2]!==b[2]||a[1]!==b[1]){
      const label=a[2]===b[2]?x=>x[1]:owner;
      add("land",b[0]+" · "+label(a)+" → "+label(b));
    }
    if(a[1]!==b[1]||a.length!==5||b.length!==5)return;
    const pair=a[4]+","+b[4];
    if(crowns.has(pair))return;
    crowns.add(pair);
    const prev=before.territory.profiles[a[4]].ruler,next=after.territory.profiles[b[4]].ruler;
    if(prev!==next&&prev!=="Unknown"&&next!=="Unknown")add("ruler",b[1]+" · "+prev+" → "+next);
  });
  return [...groups.values()];
}

export async function publishMap(bucket,key,report,series){
  const latest={...report,updated:Math.floor(Date.now()/1000)};
  if(!series||!(/^[a-f0-9]{32}$/).test(series)){
    await bucket.put(key,JSON.stringify(latest));
    return;
  }
  const prior=await bucket.get(key);
  const same=prior?.customMetadata?.series===series;
  const old=same?await prior.json():null;
  const timeline=old?.timeline??[];
  const frame=survey(report.atlas);
  const {saved,date,day,minute}=report;
  const last=timeline.at(-1);
  // Repeated status polls, changes of weather and the calendar clock alone add no stops.
  if(frame&&(!last||saved>last.saved)){
    const previous=survey(old?.atlas);
    const season=Math.floor((date??day)/42);
    if(!previous||season!==Math.floor((last.date??last.day)/42)||
       JSON.stringify([previous.territory,previous.borders])!==JSON.stringify([frame.territory,frame.borders])||
       previous.tiles.some((t,i)=>t[0]!==frame.tiles[i]?.[0]||t[1]!==frame.tiles[i]?.[1])){
      const position=last?(last.position+1)%(limit+1):0;
      const id=crypto.randomUUID();
      await bucket.put(slot(position),JSON.stringify(frame),{customMetadata:{id}});
      const events=mapEvents(last&&previous,frame);
      timeline.push({position,id,saved,date,day,minute,events});
      if(timeline.length>limit)timeline.shift();
    }
  }
  latest.timeline=timeline;
  await bucket.put(key,JSON.stringify(latest),{customMetadata:{series}});
}

export async function readMap(bucket,key,id){
  if(!id||!/^[a-f0-9-]{36}$/.test(id))return null;
  const current=await bucket.get(key);
  const entry=(await current?.json())?.timeline?.find(item=>item.id===id);
  if(!entry||!Number.isInteger(entry.position)||entry.position<0||entry.position>limit)return null;
  const file=await bucket.get(slot(entry.position));
  return file?.customMetadata?.id===id?file.body:null;
}

export function stops(report,calendar){
  function label({id,day,date,minute,events}){
    const d=date==null?null:calendar(date);
    const time=[Math.floor(minute/60),minute%60].map(v=>String(v).padStart(2,"0")).join(":");
    return {id,events,text:(d?d.date+" · "+d.year.replace(" of the Fall",""):"Day "+day)+" · "+time};
  }
  if(!report.timeline?.length&&!report.atlas?.territory)return [];
  const past=report.timeline||[],live=label(report);
  live.events=past.at(-1)?.saved===report.saved?past.at(-1)?.events:undefined;
  return [...past.filter(r=>r.saved!==report.saved).map(label),live];
}

export const timeBar=`<div class="map-years" role="group" aria-label="Territorial history" hidden>
  <output aria-live="polite"></output>
  <button type="button" class="war-key" aria-pressed="true" title="Highlight explored war objectives"><i></i><span></span></button>
  <div>
    <button type="button" class="play-map" aria-label="Play history" title="Play history">
      <svg width="17" height="17" viewBox="0 0 20 20" fill="currentColor" aria-hidden="true">
        <path d="M5 2 18 10 5 18Z"/><path d="M4 3h4v14H4zM12 3h4v14h-4z"/>
      </svg>
    </button>
    <button type="button" aria-label="Previous survey">‹</button>
    <div class="survey-track">
      <div class="survey-marks" role="group" aria-label="Major events by survey" hidden></div>
      <input type="range" min="0" step="1" aria-label="Territorial history">
    </div>
    <button type="button" aria-label="Next survey">›</button>
    <select aria-label="Playback speed" title="Playback speed · 1× shows each survey for two seconds">
      <option value="0.5">0.5×</option><option selected value="1">1×</option>
      <option value="2">2×</option><option value="4">4×</option>
    </select>
    <button type="button" class="today" title="Return to the latest map">Live</button>
  </div>
  <button type="button" class="event-summary" aria-expanded="false" hidden><b>Events ▴</b><span></span></button>
  <div class="event-list" role="group" aria-label="Jump to a major event" hidden></div>
</div>`;
export const timeStyle=`
.map-years{padding:4px 9px 5px;display:grid;grid-template-columns:1fr auto;align-items:center;
  background:#142632;border-top:1px solid #506473;color:var(--sky);font:600 12px/1.3 system-ui}
.map-years output{padding-left:5px;font-variant-numeric:tabular-nums}
.map-years>div{display:flex;align-items:center;gap:6px;grid-column:1/-1}
.map-years button{min-width:30px;justify-content:center;color:var(--sky);font-size:21px;padding:0;min-height:30px}
.map-years :disabled{opacity:.4}
.map-years .play-map{color:var(--gold);background:#304555;border-radius:50%}
.map-years .play-map[data-playing]{background:var(--gold);color:#132434}
.play-map:not([data-playing]) path+path,.play-map[data-playing] path:first-child{display:none}
.map-years select{flex:none;max-width:none;padding:0 4px;height:30px;min-height:30px;
  font:600 13px system-ui;color:var(--sky);background:#10212d;border-color:#586e7b}
.map-years input{flex:1;min-width:0;accent-color:var(--gold);cursor:ew-resize;min-height:26px;padding:0}
.map-years .today{font:650 13px system-ui;padding:0 10px;border:1px solid #627582;border-radius:4px}
.map-years .today[aria-pressed=true]{background:#29515b;color:white;border-color:#8bc7cf}
.map-years .war-key{font-size:11px;gap:5px;min-height:22px;color:var(--gold)}
.war-key i{width:14px;height:11px;background:repeating-linear-gradient(45deg,#ffd36e 0 2px,#172731 2px 5px);border:1px solid var(--gold)}
.war-key[aria-pressed=false]{text-decoration:line-through}
.map-years[data-past] output{color:var(--gold)}
.map-years{position:relative;grid-template-columns:minmax(0,1fr) auto}
.survey-track{flex:1;min-width:0;margin:0 8px}
.survey-track input{display:block;margin:0;width:100%}
.survey-marks{position:relative;height:30px}
.survey-marks button{position:absolute;transform:translateX(-50%);width:33px;height:29px;
  background:#233c4e;border:1px solid #557081;border-radius:6px;font-size:18px}
.survey-marks button:after{content:"";position:absolute;bottom:-6px;border:3px solid transparent;border-top-color:#8eb3bf}
.survey-marks [data-kind=start]{color:#ffae95}
.survey-marks [data-kind=end]{color:#97e2c6}
.survey-marks [data-kind=ruler]{color:var(--gold)}
.survey-marks sup{font:700 10px system-ui;align-self:flex-start;margin-top:2px}
.map-years .event-summary,.map-years .event-list button{font:600 12px/1.4 system-ui;justify-content:flex-start;text-align:left}
.map-years .event-summary{grid-column:1/-1;gap:8px;min-width:0;padding:0 5px}
.event-summary b,.event-list strong{color:var(--gold);flex:none}
.event-summary span{white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.map-years .event-list{display:block;position:absolute;bottom:30px;left:4px;right:4px;z-index:6;
  background:#10212d;border:1px solid #668493;max-height:min(210px,35svh);overflow:auto;box-shadow:0 -6px 25px #0008}
.map-years .event-list button{display:block;width:100%;padding:8px 12px;border-bottom:1px solid #395361;overflow-wrap:anywhere}
.event-list strong{display:block}
.map-years :is(.event-list,.survey-marks) button:is(:hover,:focus-visible,[aria-current=true]){
  color:#fff;background:#285064;box-shadow:inset 0 0 0 2px var(--gold)}
@container(max-width:510px){
  .map-years>div:has(.survey-marks:not([hidden])){display:grid;grid-template-columns:auto auto 1fr auto auto}
  .survey-track:has(.survey-marks:not([hidden])){grid-column:1/-1;grid-row:1;margin:0 12px}
  .map-years:has(.survey-marks:not([hidden])) select{justify-self:center;grid-column:3;grid-row:2}
  .map-years:has(.survey-marks:not([hidden])) .today{grid-column:5;grid-row:2}
}
@media(max-width:830px){
  .chart:has(.map-years:not([hidden])){height:clamp(404px,54svh,554px)}
  .chart:has(.map-years:not([hidden]) .survey-marks:not([hidden])){height:clamp(496px,63svh,648px)}
  .expanded .chart:has(.map-years:not([hidden])){height:100%}
  .map-years{padding:3px 5px;font-size:11px}
  .map-years>div{gap:2px}
  .map-years .today{padding:0 6px}
  .map-years select{padding:0 1px}
}
`;

export const timeClient=String.raw`
// Keep nearby dates reachable on small screens. A cluster opens the dated
// list at its first entry, while a single marker goes straight to the map.
function eventMarkers(bar,stops,seek,pause){
  const dates=stops.map((s,i)=>i).filter(i=>stops[i].events?.length);
  if(!dates.length)return;
  const marks=bar.querySelector('.survey-marks'),menu=bar.querySelector('.event-list');
  const summary=bar.querySelector('.event-summary'),rows=new Map();
  const symbols={start:'⚔︎',end:'✓',ruler:'♛',land:'⚑'};
  const names={start:'War started',end:'War ended',ruler:'Ruler changed',land:'Territory changed hands'};
  const describe=i=>stops[i].events.map(({kind,lines,count})=>
    symbols[kind]+' '+names[kind]+' · '+lines.join(', ')+(count>lines.length?' +'+(count-lines.length):'')).join('  /  ');
  const heading=i=>(i===stops.length-1?'Live · ':'')+stops[i].text;
  let current,opener;
  function close(){
    menu.hidden=true;summary.setAttribute('aria-expanded','false');
  }
  function show(button,i){
    pause();opener=button;menu.hidden=false;summary.setAttribute('aria-expanded','true');
    const row=rows.get(i);
    row.focus({preventScroll:true});
    menu.scrollTop=row.offsetTop;
  }
  function jump(i){
    close();seek(i);
  }
  for(const i of dates){
    const row=document.createElement('button'),date=document.createElement('strong');
    row.type='button';date.textContent=heading(i);
    row.append(date,describe(i));
    row.onclick=()=>{jump(i);summary.focus({preventScroll:true})};
    menu.append(row);rows.set(i,row);
  }
  summary.hidden=marks.hidden=false;
  summary.onclick=()=>menu.hidden?show(summary,rows.has(current)?current:dates[0]):close();
  bar.addEventListener('keydown',e=>{
    if(e.key==='Escape'&&!menu.hidden){
      e.stopPropagation();close();(opener?.isConnected?opener:summary).focus({preventScroll:true});
    }
  });
  // A pointer click on a button can blur the active row without focusing
  // the new one (Safari). Keep the target visible until its click arrives.
  const outside=e=>{if(!menu.hidden&&!bar.contains(e.target))close()};
  document.addEventListener('pointerdown',outside);
  bar.addEventListener('focusout',e=>{if(e.relatedTarget&&!bar.contains(e.relatedTarget))close()});
  bar.addEventListener('click',e=>{
    if(!e.target.closest('.event-list,.event-summary,.survey-marks'))close();
  });
  function select(i){
    current=i;
    for(const [n,row] of rows)row.setAttribute('aria-current',String(n===i));
    for(const mark of marks.children)mark.setAttribute('aria-current',String(mark.dates.includes(i)));
    const label=rows.has(i)?describe(i):'Jump to a major event';
    summary.querySelector('span').textContent=label;
    summary.title=label;
    summary.setAttribute('aria-label','Major events · '+label);
  }
  function layout(){
    const width=marks.clientWidth;
    if(!width)return;
    const focused=document.activeElement?.dates?.[0];
    const groups=[];
    for(const i of dates){
      const x=8+(width-16)*i/Math.max(1,stops.length-1);
      const last=groups.at(-1);
      if(last&&x-last.x<36)last.dates.push(i);
      else groups.push({x,dates:[i]});
    }
    marks.replaceChildren();
    for(const group of groups){
      const mark=document.createElement('button'),indices=group.dates,i=indices[0];
      mark.type='button';mark.dates=indices;
      mark.style.left=group.x+'px';
      const events=stops[i].events;
      if(indices.length===1){
        mark.dataset.kind=events[0].kind;
        mark.textContent=symbols[events[0].kind];
        const count=events.reduce((sum,e)=>sum+e.count,0);
        if(count>1){
          const total=document.createElement('sup');total.textContent=count>9?'9+':count;mark.append(total);
        }
        mark.title=heading(i)+' · '+describe(i);
        mark.onclick=()=>jump(i);
      }else{
        mark.textContent='⋮'+indices.length;
        mark.title='Choose from '+indices.length+' event dates · '+heading(i)+' – '+heading(indices.at(-1));
        mark.onclick=()=>show(mark,i);
      }
      mark.setAttribute('aria-label',mark.title);
      marks.append(mark);
      if(indices.includes(focused))mark.focus({preventScroll:true});
    }
    select(current);
  }
  const observer=new ResizeObserver(layout);observer.observe(marks);
  return {select,close,disconnect(){
    document.removeEventListener('pointerdown',outside);observer.disconnect();
  }};
}
const savedMaps=new Map();
function mapTime(bar,stops,state,surface,replace,draw){
  if(!stops.length){const noop=()=>{};return {update:noop,cancel:noop,latest:noop,restore:noop}}
  const slider=bar.querySelector('input'),date=bar.querySelector('output');
  const [wars,play,prev,next,live]=bar.querySelectorAll('button');
  const speed=bar.querySelector('select');
  let targets=0,applied=stops.length-1,timer,pending,loading=false;
  const end=applied;
  const markers=eventMarkers(bar,stops,seek,pause);
  slider.max=end;play.disabled=speed.disabled=!end;
  function indicate(i){
    if(!loading)markers?.select(i);
    const current=i===end;
    slider.value=i;slider.disabled=!end;prev.disabled=!i;next.disabled=current;
    bar.toggleAttribute('data-past',!current);
    live.setAttribute('aria-pressed',String(current));
    const text=(current?'':'Past · ')+stops[i].text;
    slider.setAttribute('aria-valuetext',current?'Live · '+text:text);
    date.textContent=end?text:'First survey · '+text;
    slider.title=end?slider.getAttribute('aria-valuetext'):'History begins with the first recorded survey';
  }
  function update(n){
    targets=n;
    bar.hidden=state.layer!==surface;
    if(bar.hidden)markers?.close();
    wars.querySelector('span').textContent=targets+' war target'+(targets===1?'':'s');
    wars.setAttribute('aria-pressed',String(!state.hideWars));
    wars.disabled=!targets||state.off.includes('Realms');
  }
  // Only the next survey is prefetched. A slow response holds the current map
  // and date together. The next interval begins after the new map is applied.
  function discard(){
    pending?.controller.abort();pending=null;
  }
  function prepare(i){
    if(pending?.index===i)return;
    discard();
    const id=stops[i].id;
    if(!id||savedMaps.has(id))return;
    const controller=new AbortController();
    const ready=fetch('/world/map.json?id='+encodeURIComponent(id),{signal:controller.signal})
      .then(response=>response.ok?response.json():null).catch(()=>null);
    pending={index:i,controller,ready};
  }
  function playing(on){
    state.playing=on;
    play.toggleAttribute('data-playing',on);
    play.title=on?'Pause history':'Play history';
    play.setAttribute('aria-label',play.title);
    date.setAttribute('aria-live',on?'off':'polite');
  }
  function pause(){
    clearTimeout(timer);discard();playing(false);
    loading=false;bar.removeAttribute('aria-busy');indicate(applied);
  }
  function schedule(){
    clearTimeout(timer);
    if(!state.playing||loading)return;
    if(applied===end){pause();return}
    prepare(applied+1);
    timer=setTimeout(()=>choose(applied+1),2000/Number(speed.value));
  }
  async function choose(i){
    prepare(i);
    const id=stops[i].id;
    let frame=savedMaps.get(id);
    if(pending){
      const request=pending;
      loading=true;bar.setAttribute('aria-busy','true');
      if(!state.playing){
        indicate(i);date.textContent='Loading · '+stops[i].text;
      }
      frame=await request.ready;
      if(request!==pending)return;
      pending=null;loading=false;bar.removeAttribute('aria-busy');
      if(!frame){
        pause();date.textContent='Unavailable · '+stops[applied].text;return;
      }
      savedMaps.set(id,frame);
      if(savedMaps.size>4)savedMaps.delete(savedMaps.keys().next().value);
    }
    indicate(i);
    if(i!==applied){
      applied=i;state.era=id;replace(frame);
    }
    schedule();
  }
  function seek(i){pause();choose(i)}
  function start(){
    if(!end||document.hidden||state.layer!==surface)return;
    const i=+slider.value;
    playing(true);
    if(loading)return;
    if(i===end)choose(0);
    else schedule();
  }
  play.onclick=()=>state.playing?pause():start();
  speed.onchange=()=>{state.speed=speed.value;schedule()};
  slider.oninput=()=>seek(+slider.value);
  prev.onclick=()=>seek(+slider.value-1);
  next.onclick=()=>seek(+slider.value+1);
  live.onclick=()=>seek(end);
  wars.onclick=()=>{state.hideWars=!state.hideWars;update(targets);draw()};
  const hidden=()=>{if(document.hidden&&state.playing)pause()};
  document.addEventListener('visibilitychange',hidden);
  indicate(end);
  return {update,latest:()=>seek(end),cancel(){
    markers?.disconnect();
    document.removeEventListener('visibilitychange',hidden);
    pause();
  },restore(){
    const resume=state.playing;
    playing(false);
    speed.value=state.speed||'1';
    const i=stops.findIndex(d=>d.id===state.era);
    if(i>=0&&i!==end&&savedMaps.has(state.era)){
      choose(i);
      if(resume)start();
    }else {state.era=undefined;indicate(end)}
  }};
}
`;
