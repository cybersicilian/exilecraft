import {timeBar,timeClient,timeStyle,stops} from "./map_history.mjs";
import {realmMarkup,territoryStyle,territoryMarkup,territoryClient} from "./territory.mjs";
// The browser receives sparse, already masked tiles. '.' never paints a pixel.
// Sky to centre, then the parallel 1:1 world. Scales follow rings/dimensions.json.
export const surface="minecraft:overworld";
export const globe={
  "aether:the_aether":{name:"Aether",scale:1},
  "exile_wilderness:welkin":{name:"Welkin",scale:1},
  [surface]:{name:"Overworld",scale:1},
  "minetorio:biter_dimension":{name:"Hive",scale:1/2},
  "undergarden:undergarden":{name:"Undergarden",scale:1/4},
  "minecraft:the_nether":{name:"Nether",scale:1/8},
  "exile_wilderness:core":{name:"Core",scale:1/16},
  "deeperdarker:otherside":{name:"Otherside",scale:1,parallel:true}
};
export const symbols={
  Seat:{group:"Realms",label:"Seat banner",icon:"shield"},
  Boundary:{group:"Realms",label:"Boundary stone",icon:"stone"},
  Toll:{group:"Realms",label:"Toll post",icon:"gate"},
  Capital:{group:"Realms",label:"Capital",icon:"crown"},
  Invasion:{group:"Invasions",label:"Invasion",icon:"swords"},
  Siege:{group:"Invasions",label:"Siege",icon:"swords"},
  Herald:{group:"Invasions",label:"Invasion heralded",icon:"horn"}
};
const groups={
  Realms:["crown","Realm colours and borders, capitals, seat banners, boundary stones and toll posts"],
  Regions:["region","Region borders and recommended levels"],
  Marked:["star","Locations marked in this browser"],
  Invasions:["swords","Heralded invasions, active assaults and sieges"],
  Villages:["home","Discovered villages"],
  Landmarks:["flag","Discovered landmarks"],
  Geography:["mountain","Peaks, rivers, lakes, seas and land"]
};
export function overlayGroup(kind){
  return ({Region:"Regions",Village:"Villages",Landmark:"Landmarks"})[kind]??"Geography";
}
const glyphs={
  crown:"M3 6l5 5 4-8 4 8 5-5-2 11H5ZM5 21h14",
  region:"m3 7 6-4 7 2 5 5-3 9-8 2-7-6ZM9 3l1 8 8 8m-8-8-7 4",
  shield:"M12 2 3 5v6q0 7 9 11 9-4 9-11V5ZM12 3v18",
  gate:"M3 21V4h4v3h3V4h4v3h3V4h4v17h-6v-6a3 3 0 0 0-6 0v6Z",
  stone:"M4 21h16M7 21V6l5-4 5 4v15M10 10h4",
  star:"m12 2 3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1Z",
  swords:"M3 3l4 1 13 16m-6-1 5-5M3 3l1 4 11 10M21 3l-4 1-3 4m7-5-1 4-4 4M4 20l6-7m-5 1 5 5",
  horn:"M3 10v4h5l12 6V4L8 10ZM8 14l2 6h3l-2-5",
  mark:"M16 11a6 6 0 1 0-12 0c0 4 6 11 6 11s3-3 4-6M8 11h4m6-9v8m-4-4h8",
  remove:"M5 5l14 14M19 5 5 19",
  layers:"M2 7l10-5 10 5-10 5Zm0 5 10 5 10-5M2 17l10 5 10-5",
  up:"m5 15 7-7 7 7",down:"m5 9 7 7 7-7",
  zoomIn:"M4 12h16M12 4v16",zoomOut:"M4 12h16",fit:"M4 9V4h5m6 0h5v5m0 6v5h-5m-6 0H4v-5M9 12h6m-3-3v6",
  expand:"M4 10V4h6m4 0h6v6m0 4v6h-6m-4 0H4v-6",
  mountain:"M2 19 9 5l4 8 3-6 6 12ZM6 11l3 2 2-3",
  flag:"M5 22V3m0 1c5-5 9 4 15 0v10c-6 4-10-5-15 0",home:"M3 10l9-7 9 7v11H3ZM9 21v-8h6v8",
  water:"M2 8q3-4 7 0t7 0q3-4 6 0M2 15q3-4 7 0t7 0q3-4 6 0",
  locate:"M12 2v4m0 12v4M2 12h4m12 0h4M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0M11 12h2"
};
function icon(k){
  return `<svg aria-hidden="true" width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round"><path d="${glyphs[k]}"/></svg>`;
}
export function pinIcon(kind){
  if(kind==="Region")return icon("region");
  if(["Land","Peak"].includes(kind)) return icon("mountain");
  if(["River","Lake","Sea"].includes(kind)) return icon("water");
  return icon(kind==="Village"?"home":"flag");
}
function control(action,title){
  return `<button type="button" data-cmd="${action}" aria-label="${title}" title="${title}">${icon(action)}</button>`;
}
export function atlas(s,directory,calendar){
  const {tiles=[],layers={},limited}=s.atlas??{};
  const maps={[surface]:tiles,...Object.fromEntries(Object.entries(layers).map(([id,m])=>[id,m.tiles]))};
  const options=Object.entries(globe).map(([id,{name,scale,parallel}])=>{
    const label=name+(scale===1?"":" · 1∶"+1/scale);
    const option=`<option data-scale="${scale}" data-name="${name}" value="${id}" ${id===surface?"selected":""}>${label}</option>`;
    return parallel?`<optgroup label="Parallel world">${option}</optgroup>`:option;
  }).join("");
  const switches=Object.entries(groups).map(([name,[glyph,details]])=>
    `<button type="button" aria-pressed="true" data-filter="${name}" aria-label="${name}" title="${details}">${icon(glyph)}<span>${name}</span><small></small></button>`).join("");
  const extras=Object.entries({[surface]:s.atlas,...layers}).flatMap(([id,map])=>
    (map?.marks??[]).map(([kind,x,z,arms])=>{
      const {group,label,icon:glyph}=symbols[kind];
      return `<i data-extra data-overlay="${group}" data-layer="${id}" data-x="${x}" data-z="${z}" data-arms="${arms??""}">${icon(glyph)}<b>${label}</b></i>`;
    })).join("");
  return `<section class="world-map" aria-labelledby="map-title" id="atlas">
    <explorer-map>
      <template>${JSON.stringify({maps,borders:s.atlas?.borders??[],territory:s.atlas?.territory,dates:stops(s,calendar)})}</template>
      <div class="chart">
      <div class="layer-bar">
        <h2 id="map-title"><label>${icon("layers")}<select aria-label="Map layer">${options}</select></label></h2>
        ${control("up","Layer above")}${control("down","Layer below")}
        ${control("mark","Mark map centre in this browser")}
        <span class="readout" aria-live="polite"></span>
      </div>
      <div hidden>${extras}<i data-star>${icon("star")}</i></div>
      <div class="overlays" role="group" aria-label="Map overlays">${switches}</div>
      <div class="edit-mark" hidden>
        <input maxlength="48" aria-label="Private marker name" placeholder="Marked location">
        <span>Only in this browser</span>${control("remove","Remove this mark")}
      </div>
      <div class="viewport" aria-label="Overworld. Arrow keys pan, plus and minus zoom, Home fits the map." tabindex="0">
        <svg class="mist" aria-hidden="true" width="100%" height="100%">
          <filter id="clouds" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB">
            <feTurbulence type="fractalNoise" baseFrequency=".008 .014" numOctaves="4" seed="31"/>
            <feColorMatrix type="matrix" values="0 0 0 0 .48 0 0 0 0 .67 0 0 0 0 .76 1.5 0 0 0 -.54"/>
          </filter><rect width="100%" height="100%" filter="url(#clouds)"/>
        </svg>
        <canvas aria-hidden="true"></canvas><div class="pins"></div>${territoryMarkup}
        <div class="north" aria-hidden="true">N<svg viewBox="0 0 44 52"><path fill="#ffcf88" d="M22 2 9 42 22 34Z"/><path fill="#aa793e" d="M22 2 35 42 22 34Z"/><circle cx="22" cy="26" r="19" fill="none" stroke="#f6cb83" stroke-opacity=".55"/></svg></div>
        <div class="tools">${control("zoomIn","Zoom in")}${control("zoomOut","Zoom out")}${control("fit","Show all discoveries")}${control("expand","Expand map")}</div>
        <div class="ruler"><span></span><i></i></div>
        <div class="line-key"><span hidden>Realm</span><span hidden>Region</span></div>
        <div class="fogkey"><i></i>Unexplored</div>
        <p class="unknown" hidden>${s.atlas?"Explore this layer to reveal its terrain.":"Waiting for the first map report from the server."}</p>
      </div>
      ${timeBar}
      ${limited?'<p class="caption">Some terrain or marks exceed the map limit.</p>':""}
      </div>
      ${realmMarkup}<div class="directory">${directory}</div>
    </explorer-map>
  </section>`;
}

export const atlasStyle=timeStyle+territoryStyle+`
explorer-map{display:grid;grid-template-columns:minmax(0,1fr) minmax(366px,35%);gap:18px;--height:clamp(474px,calc(100svh - 262px),760px)}
.chart{display:flex;flex-direction:column;min-width:0;min-height:var(--height)}
.layer-bar,.layer-bar label{display:flex;align-items:center;gap:6px}
.layer-bar{padding:5px 12px;min-height:46px;flex-wrap:wrap}
.layer-bar select{max-width:none;color:var(--fg);font-size:15px}
.layer-bar button{color:var(--gold);border:1px solid var(--rule);min-width:34px;justify-content:center}
.layer-bar button:disabled{opacity:.32;cursor:default}
.layer-bar option,.layer-bar optgroup{background:var(--night)}
.overlays,.edit-mark{display:flex;gap:3px;align-items:center;padding:0 8px 6px;flex-wrap:wrap}
.overlays button{flex:1;gap:4px;padding:0 4px;justify-content:center;font-size:12px}
.overlays button[aria-pressed=true]{color:var(--sky);background:#263942;box-shadow:inset 0 -2px var(--sky)}
.overlays button[aria-pressed=false]{text-decoration:line-through;opacity:.75}
.overlays button[data-filter=Invasions]:not(.empty){color:#ffaf91}
.overlays button.empty{color:#aaa699}
.overlays svg{width:16px;height:16px}
.overlays small{font-size:11px}
.edit-mark{font-size:12px;color:var(--dim);gap:6px}
.edit-mark input{border:1px solid var(--rule);padding:0 5px;flex:1;color:white}
.edit-mark button{color:#ffc291}
.chart{container-type:inline-size}
@container(max-width:795px){.overlays button{flex-direction:column;gap:1px;padding:4px 1px;font-size:11px}.overlays small{display:none}}
@container(max-width:495px){.overlays button{flex:1 1 21%;flex-direction:row}.overlays{padding:0 4px 4px}.overlays svg{width:14px}.layer-bar{padding:4px;gap:3px}.layer-bar label>svg{display:none}}
@container(max-width:350px){.overlays button{font-size:10px}.overlays button svg{display:none}}
.map-pin[data-overlay=Invasions]{z-index:2}
.map-pin[data-overlay=Invasions] svg{background:#ff9e7e;border-radius:7px}
.map-pin[data-overlay=Marked] svg{background:#e6b4ff}
.map-pin[data-overlay=Realms] svg{border-radius:5px}
.map-pin[data-overlay=Regions] svg{background:#a6dbbf}
.readout{margin-left:auto;color:var(--dim);font-weight:500;font-size:12px;letter-spacing:0;overflow-wrap:anywhere}
.readout b{color:var(--sky);margin-right:10px}
.directory{display:flex;min-width:0;flex-direction:column;gap:14px;height:var(--height)}
.viewport{flex:1;position:relative;isolation:isolate;overflow:hidden;touch-action:none;cursor:grab;user-select:none;background:radial-gradient(ellipse at 57% 34%,#234051,#102332 78%);border-top:1px solid var(--rule);color:var(--gold)}
.viewport:focus-visible{outline-offset:-3px}
.viewport:active{cursor:grabbing}
.viewport canvas,.mist,.pins{position:absolute;inset:0;width:100%;height:100%;pointer-events:none}
.mist{opacity:.46}
.map-pin,.map-pin:hover{line-height:1.35}
.north,.tools,.fogkey,.ruler{position:absolute;z-index:4}
.north{top:14px;left:16px;width:42px;text-align:center;font:bold 13px Georgia,serif;pointer-events:none}
.north svg{width:42px;display:block}
.tools{top:15px;right:14px;display:grid;gap:3px}
.tools button{display:grid;place-items:center;color:#f4dbac;background:#201f1bf2;border:1px solid #867152;min-width:40px;min-height:40px;padding:0}
.tools button:hover{background:#213c4e;color:var(--gold)}
.tools button:last-child{margin-top:6px}
.ruler,.fogkey{bottom:14px;font:600 12px/1.5 system-ui;color:#e6edf0;background:#0c1c28df;border-radius:4px;padding:5px 9px;pointer-events:none}
.ruler{left:14px;text-align:center}
.ruler i{display:block;border:1px solid;border-top:none;height:5px;opacity:1;background:none}
.fogkey{right:14px;display:flex;align-items:center;gap:7px}
.line-key{position:absolute;left:12px;top:92px;pointer-events:none;display:grid;gap:3px}
.line-key span{background:#081621dc;color:#fff;padding:3px 6px;border-radius:3px;font-size:11px}
.line-key span:before{content:"";display:inline-block;width:22px;vertical-align:middle;margin-right:5px;border-top:3px solid #ffca65}
.line-key span+span:before{border-top:2px dashed #9cf4ff}
.fogkey i{width:12px;height:12px;border:1px solid #b6d3db;background:repeating-linear-gradient(135deg,#496778 0 2px,#163342 2px 4px);opacity:.9}
.map-pin{position:absolute;display:flex;align-items:center;pointer-events:auto;gap:6px;color:#fff;transform:translate(-16px,-33px);padding:0;z-index:1}
.map-pin svg{width:32px;height:32px;padding:5px;color:#142535;background:#ffce85;border:2px solid #ffeaac;border-radius:50%;box-shadow:0 2px 9px #000a}
.map-pin:before{content:"";position:absolute;top:30px;left:11px;border:5px solid transparent;border-top:7px solid #ffda97}
.map-pin span{background:#071824ed;border-radius:4px;padding:4px 8px;font-size:13px;white-space:nowrap;max-width:210px;overflow:hidden;text-overflow:ellipsis}
.map-pin.flip{flex-direction:row-reverse;transform:translate(calc(-100% + 16px),-33px)}
.map-pin.flip:before{right:11px;left:auto}
.map-pin.active,.map-pin:hover,.map-pin:focus-visible{z-index:3}
.map-pin.active svg,.map-pin:hover svg{background:#9af4ff;border-color:white;box-shadow:0 0 0 5px #9af4ff49,0 3px 12px #0009}
.map-pin.distant svg{border-style:dashed;background:#182f40;color:#ffe8af}
.map-pin.distant:before{display:none}
.map-pin.active span{color:#acf6ff}
.map-pin[hidden],.map-pin.small:not(:hover):not(:focus-visible):not(.active) span{display:none}
.unknown{position:absolute;top:45%;width:100%;text-align:center;color:#dee7ed;padding:0 65px;pointer-events:none}
explorer-map.expanded{position:fixed;inset:8px;z-index:99;margin:0;background:var(--night);box-shadow:0 0 0 12px var(--night);grid-template-columns:1fr}
.expanded .directory{display:none}
.expanded .chart{min-height:0}
body:has(.expanded){overflow:hidden}
@media(max-width:830px){
  explorer-map{grid-template-columns:minmax(0,1fr);gap:12px}
  .chart{min-height:0;height:clamp(340px,47svh,492px)}
  .layer-bar{padding:4px 8px;gap:4px}
  .layer-bar select{font-size:14px}
  .expanded .chart{height:100%}
  .directory{height:auto;gap:12px}
  .readout{font-size:11px}
  .north{top:10px;left:8px;transform:scale(.85)}
  .tools{right:8px;top:8px}
  .map-pin span{max-width:min(156px,42vw)}
  .fogkey,.ruler{bottom:8px;font-size:11px}
}
@media(max-width:500px){
 .readout b{display:none}
}
`;

export const atlasClient=timeClient+territoryClient+String.raw`
const palette=['','#aebe68','#568b57','#dfc18c','#ac8159','#a19d92','#996242','#e2f0ec','#449bb2','#ec9042'];
const shade=[.84,1,1.15,.66];
const clamp=(x,min,max)=>Math.max(min,Math.min(x,max));
function decode([x,z,step,ink]){
  const n=Math.sqrt(ink.length),image=document.createElement('canvas');
  image.width=image.height=n;
  const ctx=image.getContext('2d'),pixels=ctx.createImageData(n,n),out=pixels.data;
  let l=n,t=n,r=0,b=0;
  for(let i=0;i<ink.length;i++){
    if(ink[i]==='.') continue;
    const code=ink.charCodeAt(i)-65,col=parseInt(palette[code>>2].slice(1),16);
    const u=i%n,v=Math.floor(i/n);
    l=Math.min(l,u); t=Math.min(t,v); r=Math.max(r,u+1); b=Math.max(b,v+1);
    const factor=shade[code&3]*(.95+((Math.imul((x+u*step)|0,73856093)^Math.imul((z+v*step)|0,19349663))&15)/150);
    for(let k=0;k<3;k++)out[i*4+k]=((col>>>(16-8*k))&255)*factor;
    out[i*4+3]=255;
  }
  ctx.putImageData(pixels,0,0);
  return {x,z,ink,span:n*step,image,box:[x+l*step,z+t*step,x+r*step,z+b*step]};
}
class ExplorerMap extends HTMLElement{
  connectedCallback(){
    if(!this.querySelector('canvas')) return;
    const q=s=>this.querySelector(s), view=q('.viewport'),canvas=q('canvas'),ctx=canvas.getContext('2d');
    const {maps,borders,territory,dates}=JSON.parse(q('template').content.textContent);
    const surface='minecraft:overworld';
    let political,internal,areas;
    const keyRealm=q('.line-key span'),keyRegion=q('.line-key span+span');
    const picker=q('.layer-bar select'),up=q('[data-cmd=up]'),down=q('[data-cmd=down]');
    const options=new Map(Array.from(picker.options,o=>[o.value,o]));
    const stack=Array.from(options.values()).filter(o=>!o.closest('optgroup'));
    const filters=Array.from(this.querySelectorAll('[data-filter]'));
    const editor=q('.edit-mark'),name=q('.edit-mark input'),saveKey='almanac.localMarks.v1';
    const dyes=['#eee','#e87a26','#c959c9','#79caff','#ffd74c','#86ca46','#ff9eba','#555','#aaa','#30a7af','#8758d7','#5071e5','#9e6740','#719341','#dd4845','#252525'];
    let W,H,ratio,chosen=null,frame=0;
    const state={layer:picker.value,x:0,z:0,scale:1,auto:true,wide:false,off:[]};
    const time=mapTime(q('.map-years'),dates,state,surface,swap,draw);
    function survey(rows,edges,data){
      areas?.dispose();
      political=linework(rows,edges,true);internal=linework(rows,edges,false);
      areas=territories(view,rows,data,dyes,state,surface,fit,draw);
    }
    survey(maps[surface],borders,territory);
    function swap(past){
      const rows=past?.tiles??maps[surface];
      survey(rows,past?.borders??borders,past?.territory??territory);
      // Most political changes leave thousands of terrain canvases unchanged.
      const previous=new Map();
      for(const tile of tiles)if(tile.span===16)previous.set(tile.x+','+tile.z,tile);
      tiles=rows.map(row=>{
        const old=previous.get(row[0]+','+row[1]);
        return old?.ink===row[3]?old:decode(row);
      });
      boxes=tiles.map(t=>t.box);
      for(const p of destinations)p.pin.hidden=true;
      updateFilters();select(null);draw();
    }
    const destinations=[];
    function add(button,layer,x,z,label,group,local=false){
      const pin=document.createElement('button'),span=document.createElement('span');
      span.textContent=label;
      pin.className='map-pin';pin.title=label;pin.setAttribute('aria-label','Locate '+label);
      pin.dataset.overlay=group;
      const svg=button.querySelector('svg').cloneNode(true);
      if(button.dataset.arms){
        const arms=+button.dataset.arms;
        svg.style.background=dyes[arms&15];svg.style.color=dyes[arms>>4];
      }
      pin.append(svg,span);q('.pins').append(pin);
      const item={layer,x,z,button:button.matches('button')?button:null,pin,label,group,local};
      pin.onclick=()=>pick(item);
      destinations.push(item);
      return item;
    }
    for(const b of this.querySelectorAll('.destination,[data-extra]')){
      const d=b.dataset;
      add(b,d.layer,+d.x,+d.z,b.querySelector('b').textContent+(d.range||''),d.overlay);
    }
    const marks=()=>destinations.filter(p=>p.local);
    const store=()=>{
      try{localStorage.setItem(saveKey,JSON.stringify(marks().map(p=>[p.layer,p.x,p.z,p.label])))}
      catch{q('.edit-mark span').textContent='Only on this page'}
    };
    try{
      const saved=JSON.parse(localStorage.getItem(saveKey)||'[]');
      for(const [id,x,z,title] of saved.slice(0,100)){
        if(options.has(id)&&Number.isSafeInteger(x)&&Number.isSafeInteger(z)&&typeof title==='string')
          add(q('[data-star]'),id,x,z,title.slice(0,48),'Marked',true);
      }
    }catch{}
    const project=(x,z)=>[(x-state.x)*state.scale+W/2,(z-state.z)*state.scale+H/2];
    let tiles,places,boxes,all,summary;
    function loadLayer(id){
      state.layer=picker.value=id;
      const opt=picker.selectedOptions[0],index=stack.indexOf(opt);
      up.disabled=index<=0;down.disabled=index<0||index===stack.length-1;
      view.setAttribute('aria-label',opt.dataset.name+'. Arrow keys pan, plus and minus zoom, Home fits the map.'+(id===surface&&areas.available?' Click or tap for realm details. Enter opens the centre.':''));
      for(const p of destinations) p.pin.hidden=true;
      tiles=(maps[id]||[]).map(decode);
      boxes=tiles.map(t=>t.box);
      updateFilters();
    }
    function updateFilters(){
      time.update(areas.targets);
      q('[data-cmd=mark]').disabled=!!state.era;
      keyRealm.hidden=state.layer!==surface||!political||state.off.includes('Realms');
      keyRegion.hidden=state.layer!==surface||!(internal||(political&&keyRealm.hidden))||state.off.includes('Regions');
      const here=state.era?[]:destinations.filter(p=>p.layer===state.layer);
      for(const button of filters){
        const group=button.dataset.filter;
        const count=here.filter(p=>p.group===group).length;
        button.setAttribute('aria-pressed',String(!state.off.includes(group)));
        const bordersOn=(group==='Realms'&&!keyRealm.hidden)||(group==='Regions'&&!keyRegion.hidden);
        const filled=state.layer===surface&&((group==='Realms'&&areas.shaded)||(group==='Regions'&&areas.available));
        button.classList.toggle('empty',!count&&!bordersOn&&!filled);
        button.querySelector('small').textContent=count||'';
      }
      places=here.filter(p=>!state.off.includes(p.group));
      for(const p of here) p.pin.hidden=state.off.includes(p.group);
      all=boxes.concat(places.map(p=>[p.x,p.z,p.x,p.z]));
      const chunks=tiles.filter(t=>t.span===16).length;
      summary=[[chunks,'chunk'],[tiles.length-chunks,'sheet']].filter(([n])=>n)
        .map(([n,unit])=>n.toLocaleString('en-US')+' '+unit+(n===1?'':'s')).join(' · ');
      q('.unknown').hidden=all.length>0;
      if(!all.length) summary='Unexplored';
      if(!boxes.length&&here.length){q('.unknown').hidden=true;summary=places.length?'':'Markers hidden'}
    }
    for(const button of filters) button.onclick=()=>{
      const group=button.dataset.filter;
      state.off=state.off.includes(group)?state.off.filter(g=>g!==group):[...state.off,group];
      updateFilters();
      select(places.includes(chosen)?chosen:null);draw();
    };
    q('[data-cmd=mark]').onclick=()=>{
      const x=Math.round(state.x),z=Math.round(state.z);
      const existing=marks().find(p=>p.layer===state.layer&&p.x===x&&p.z===z);
      if(!existing&&marks().length>=100){q('.readout').textContent='100 marks saved. Remove one first.';return}
      const item=existing||add(q('[data-star]'),state.layer,x,z,'Marked location','Marked',true);
      updateFilters();pick(item);store();name.focus();name.select();
    };
    name.oninput=()=>{
      if(!chosen?.local)return;
      chosen.label=name.value.trim()||'Marked location';
      chosen.pin.setAttribute('aria-label','Locate '+chosen.label);
      q('.readout b').textContent=chosen.label;store();draw();
    };
    name.onkeydown=e=>{if(e.key==='Enter'){select(null);view.focus();draw()}};
    q('[data-cmd=remove]').onclick=()=>{
      if(!chosen?.local)return;
      chosen.pin.remove();destinations.splice(destinations.indexOf(chosen),1);
      const removed=chosen;
      store();updateFilters();select(null);draw();view.focus();
      const undo=document.createElement('button');
      undo.textContent='Undo removal';
      undo.onclick=()=>{destinations.push(removed);q('.pins').append(removed.pin);store();updateFilters();pick(removed)};
      q('.readout').replaceChildren(undo);
    };
    function changeLayer(id){
      time.latest();
      const old=options.get(state.layer);
      loadLayer(id);
      // A manually chosen point stays at the same latitude and longitude.
      const factor=Number(picker.selectedOptions[0].dataset.scale)/Number(old.dataset.scale);
      state.x*=factor;state.z*=factor;state.scale=clamp(state.scale/factor,.000001,32);
      if(state.auto) overview();
      select(null);draw();
    }
    picker.onchange=()=>changeLayer(picker.value);
    const step=n=>changeLayer(stack[stack.indexOf(picker.selectedOptions[0])+n].value);
    up.onclick=()=>step(-1);
    down.onclick=()=>step(1);
    function fit(bounds){
      if(!bounds.length) return;
      const x1=Math.min(...bounds.map(b=>b[0])),z1=Math.min(...bounds.map(b=>b[1]));
      const x2=Math.max(...bounds.map(b=>b[2])),z2=Math.max(...bounds.map(b=>b[3]));
      state.x=(x1+x2)/2;state.z=(z1+z2)/2;
      state.scale=clamp(Math.min((W-124)/Math.max(16,x2-x1),(H-126)/Math.max(16,z2-z1)),.000001,24);
    }
    function overview(){
      fit(all);
      if(boxes.length && !boxes.some(b=>Math.max(b[2]-b[0],b[3]-b[1])*state.scale>=24)) fit(boxes);
    }
    function paint(){
      frame=0;
      ctx.setTransform(ratio,0,0,ratio,0,0);
      ctx.clearRect(0,0,W,H);ctx.imageSmoothingEnabled=false;
      const spacing=2**Math.ceil(Math.log2(68/state.scale));
      const [ox,oz]=project(0,0),grid=spacing*state.scale;
      ctx.strokeStyle='rgba(174,213,226,.105)';ctx.lineWidth=1;
      ctx.beginPath();
      for(let x=ox%grid;x<W;x+=grid){ctx.moveTo(x,0);ctx.lineTo(x,H)}
      for(let y=oz%grid;y<H;y+=grid){ctx.moveTo(0,y);ctx.lineTo(W,y)}
      ctx.stroke();
      for(const tile of tiles){
        const [x,y]=project(tile.x,tile.z),size=tile.span*state.scale;
        if(x>W||y>H||x+size<0||y+size<0) continue;
        ctx.drawImage(tile.image,x,y,size,size);
      }
      areas.paint(ctx,ox,oz);
      if(!keyRegion.hidden||!keyRealm.hidden){
        ctx.save();ctx.translate(ox,oz);ctx.scale(state.scale,state.scale);ctx.lineJoin='round';
        function stroke(path,realm){
          if(!path)return;
          const unit=1/state.scale;
          ctx.setLineDash(realm?[]:[6*unit,4*unit]);
          ctx.lineWidth=(realm?5:3.5)*unit;ctx.strokeStyle='#13202b';ctx.stroke(path);
          ctx.lineWidth=(realm?3:1.8)*unit;ctx.strokeStyle=realm?'#ffca65':'#9cf4ff';ctx.stroke(path);
        }
        if(!keyRegion.hidden)stroke(internal,false);
        if(!keyRealm.hidden||!keyRegion.hidden)stroke(political,!keyRealm.hidden);
        ctx.restore();
      }
      const busy=[],onscreen=[];
      ctx.font='600 13px system-ui';
      for(const p of places){
        let [x,y]=project(p.x,p.z);
        const outside=x<0||y<0||x>W||y>H;
        const nearEdge=outside && state.auto && places.length<=8;
        p.pin.hidden=outside&&!nearEdge;
        if(p.pin.hidden) continue;
        p.pin.classList.toggle('distant',nearEdge);
        if(nearEdge){
          const dx=x-W/2,dy=y-H/2;
          const k=Math.min((W/2-70)/Math.abs(dx),(H/2-58)/Math.abs(dy));
          x=W/2+dx*k;y=H/2+dy*k;
          const arrow='→↘↓↙←↖↑↗'[(Math.round(Math.atan2(dy,dx)*4/Math.PI)+8)%8];
          p.pin.lastChild.textContent=arrow+' '+p.label;
          p.pin.title=p.label+' · '+Math.round(Math.hypot(dx,dy)/state.scale).toLocaleString('en-US')+' blocks away';
        }else{p.pin.lastChild.textContent=p.label;p.pin.title=p.label}
        p.pin.style.left=x+'px';p.pin.style.top=y+'px';
        busy.push([x-18,x+18,y]);
        onscreen.push({p,x,y});
      }
      // Reserve every icon first, then try the name on either side.
      for(const {p,x,y} of onscreen){
        const w=Math.min(210,Math.ceil(ctx.measureText(p.pin.lastChild.textContent).width)+20);
        const preferred=x>W/2?-1:1;
        let side=0;
        for(const d of [preferred,-preferred]){
          const l=d>0?x+22:x-22-w,r=l+w;
          if(l<4||r>W-(y<225?58:4)||(y<120&&l<63))continue;
          if(busy.some(([a,b,h])=>Math.abs(y-h)<34&&l<b&&r>a))continue;
          busy.push([l,r,y]);side=d;break;
        }
        p.pin.classList.toggle('flip',(side||preferred)<0);
        p.pin.classList.toggle('small',!side);
      }
      const size=spacing/2;
      q('.ruler i').style.width=grid/2+'px';
      q('.ruler span').textContent=size.toLocaleString('en-US')+(size===1?' block':' blocks');
    }
    function draw(){areas.hide();if(!frame)frame=requestAnimationFrame(paint)}
    function select(p){
      chosen=p;
      editor.hidden=!p?.local;
      if(p?.local) name.value=p.label;
      const info=q('.readout');info.replaceChildren();
      for(const item of destinations){
        item.button?.classList.toggle('active',item===p);
        item.pin.classList.toggle('active',item===p);
        item.button?.setAttribute('aria-current',item===p?'location':'false');
      }
      if(p){
        const b=document.createElement('b');b.textContent=p.label;
        info.append(b,'X '+p.x+' · Z '+p.z);
        if(!p.button)return;
        const box=p.button.closest('.scroll');
        const delta=p.button.getBoundingClientRect().top-box.getBoundingClientRect().top;
        if(!p.button.closest('tr').hidden && (delta<32||delta+p.button.offsetHeight>box.clientHeight)) box.scrollTop+=delta-32;
      }else info.textContent=summary;
    }
    function pick(p){
      time.latest();
      if(p.layer!==state.layer) loadLayer(p.layer);
      if(state.off.includes(p.group)){state.off=state.off.filter(g=>g!==p.group);updateFilters()}
      state.x=p.x;state.z=p.z;state.auto=false;
      state.scale=Math.max(state.scale,Math.min(6,W/60));select(p);draw();
    }
    function zoom(f,x=W/2,y=H/2){
      const prev=state.scale;
      state.auto=false;state.scale=clamp(prev*f,.000001,32);
      state.x+=(x-W/2)*(1/prev-1/state.scale);
      state.z+=(y-H/2)*(1/prev-1/state.scale);draw();
    }
    function home(){state.auto=true;fit(all);select(null);draw()}
    function expand(wide){
      state.wide=wide;this.classList.toggle('expanded',wide);
      const button=q('[data-cmd=expand]');
      button.title=wide?'Collapse map':'Expand map';button.setAttribute('aria-label',button.title);
      if(wide) view.focus({preventScroll:true});
    }
    const toggle=expand.bind(this);
    q('[data-cmd=zoomIn]').onclick=()=>zoom(1.6);
    q('[data-cmd=zoomOut]').onclick=()=>zoom(1/1.6);
    q('[data-cmd=fit]').onclick=home;
    q('[data-cmd=expand]').onclick=()=>toggle(!state.wide);
    function resize(){
      W=view.clientWidth;H=view.clientHeight;
      ratio=Math.min(devicePixelRatio||1,2);
      canvas.width=Math.round(W*ratio);canvas.height=Math.round(H*ratio);
      if(state.auto) overview();draw();
    }
    const pointers=new Map();
    const point=e=>{const r=view.getBoundingClientRect();return [e.clientX-r.left-view.clientLeft,e.clientY-r.top-view.clientTop]};
    function gesture(){
      const [a,b]=pointers.values();
      if(!b)return [a[0],a[1],0];
      return [(a[0]+b[0])/2,(a[1]+b[1])/2,Math.hypot(a[0]-b[0],a[1]-b[1])];
    }
    let origin,dragged,touch;
    view.addEventListener('click',e=>{
      if(!dragged&&!e.target.closest('button'))areas.open(...point(e));
      if(dragged&&e.detail&&e.target.closest('.map-pin')){e.stopPropagation();e.preventDefault()}
    },true);
    view.onpointerdown=e=>{
      areas.hide();
      if(e.target.closest('.tools')||e.button!==0||pointers.size>=2)return;
      if(!pointers.size){origin=point(e);dragged=false;touch=e.pointerType==='touch'}
      else dragged=true;
      (e.target.closest('.map-pin')||view).setPointerCapture(e.pointerId);
      pointers.set(e.pointerId,point(e));
    };
    view.onpointermove=e=>{
      if(!pointers.has(e.pointerId)){
        if(!pointers.size&&e.pointerType!=='touch'&&!e.target.closest('.tools'))areas.show(...point(e));
        else areas.hide();
        return;
      }
      if(!dragged){
        const [x,y]=point(e);if(Math.hypot(x-origin[0],y-origin[1])<4)return;
        dragged=true;
      }
      const [x,y,gap]=gesture();pointers.set(e.pointerId,point(e));
      const [a,b,next]=gesture();
      state.auto=false;state.x-=(a-x)/state.scale;state.z-=(b-y)/state.scale;
      if(gap>0 && next>0)zoom(next/gap,a,b);draw();
    };
    view.onpointerup=view.onpointercancel=view.onlostpointercapture=e=>pointers.delete(e.pointerId);
    view.addEventListener('wheel',e=>{
      if(!e.deltaY)return;
      e.preventDefault();zoom(Math.exp(-clamp(e.deltaY*(e.deltaMode?15:1),-220,220)*.003),...point(e));
    },{passive:false});
    view.ondblclick=e=>{
      if(touch&&state.layer===surface&&areas.available)return;
      if(!e.target.closest('button'))zoom(2,...point(e));
    };
    this.onkeydown=e=>{
      if(e.key==='Escape'&&(areas.back()||areas.close()))return;
      if(e.key==='Escape'&&!q('.territory').hidden){areas.hide();return}
      if(e.key==='Escape'&&chosen?.local){select(null);view.focus();draw();return}
      if(e.key==='Escape'&&state.wide){toggle(false);q('[data-cmd=expand]').focus();return}
      if(e.target!==view)return;
      const dirs={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]};
      const d=dirs[e.key];
      if(d){state.auto=false;state.x+=d[0]*60/state.scale;state.z+=d[1]*60/state.scale;draw()}
      else if(e.key==='Enter')areas.open(W/2,H/2);
      else if(e.key==='Home')home();
      else if(e.key==='+'||e.key==='=')zoom(1.6);
      else if(e.key==='-')zoom(1/1.6);
      else return;
      e.preventDefault();
    };
    this.camera=()=>({...state,selection:chosen&&[chosen.x,chosen.z,chosen.label,chosen.group]});
    this.jump=id=>{const p=destinations.find(p=>p.button.dataset.site===id);if(p){pick(p);view.focus({preventScroll:true});if(view.getBoundingClientRect().bottom<100||view.getBoundingClientRect().top<0)view.scrollIntoView({block:'center'})}};
    this.restore=value=>{
      if(!value)return;
      Object.assign(state,value);
      if(picker.value!==state.layer) loadLayer(state.layer);else updateFilters();
      time.restore();
      if(state.wide)toggle(true);
      const saved=value.selection;
      select(saved&&places.find(p=>p.x===saved[0]&&p.z===saved[1]&&p.label===saved[2]&&p.group===saved[3]));
      resize();
    };
    loadLayer(state.layer);select(null);resize();
    const observer=new ResizeObserver(resize);observer.observe(view);
    this.dispose=()=>{time.cancel();areas.dispose();observer.disconnect();cancelAnimationFrame(frame)};
  }
  disconnectedCallback(){this.dispose?.()}
}
customElements.define('explorer-map',ExplorerMap);
`;
