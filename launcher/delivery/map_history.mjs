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
      timeline.push({position,id,saved,date,day,minute});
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
  function label({id,day,date,minute}){
    const d=date==null?null:calendar(date);
    const time=[Math.floor(minute/60),minute%60].map(v=>String(v).padStart(2,"0")).join(":");
    return {id,text:(d?d.date+" · "+d.year.replace(" of the Fall",""):"Day "+day)+" · "+time};
  }
  if(!report.timeline?.length&&!report.atlas?.territory)return [];
  return [...(report.timeline||[]).filter(r=>r.saved!==report.saved).map(label),label(report)];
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
    <input type="range" min="0" step="1" aria-label="Territorial history">
    <button type="button" aria-label="Next survey">›</button>
    <select aria-label="Playback speed" title="Playback speed · 1× shows each survey for two seconds">
      <option value="0.5">0.5×</option><option selected value="1">1×</option>
      <option value="2">2×</option><option value="4">4×</option>
    </select>
    <button type="button" class="today" title="Return to the latest map">Live</button>
  </div>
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
@media(max-width:830px){
  .chart:has(.map-years:not([hidden])){height:clamp(404px,54svh,554px)}
  .expanded .chart:has(.map-years:not([hidden])){height:100%}
  .map-years{padding:3px 5px;font-size:11px}
  .map-years>div{gap:2px}
  .map-years .today{padding:0 6px}
  .map-years select{padding:0 1px}
}
`;

export const timeClient=String.raw`
const savedMaps=new Map();
function mapTime(bar,stops,state,surface,replace,draw){
  if(!stops.length){const noop=()=>{};return {update:noop,cancel:noop,latest:noop,restore:noop}}
  const slider=bar.querySelector('input'),date=bar.querySelector('output');
  const [wars,play,prev,next,live]=bar.querySelectorAll('button');
  const speed=bar.querySelector('select');
  let targets=0,applied=stops.length-1,timer,pending,loading=false;
  const end=applied;
  slider.max=end;play.disabled=speed.disabled=!end;
  function indicate(i){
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
