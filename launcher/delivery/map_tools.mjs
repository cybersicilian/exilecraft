// View presets choose the relevant overlays. The existing survey is the only terrain source.
const views={
  Survey:null, Water:["Geography","Villages","Marked"], Woodland:["Geography","Landmarks","Marked"],
  Settlements:["Villages","Landmarks","Marked"], Trade:["Villages","Trade","Marked"],
  Control:["Realms","Regions","Invasions"]
};
const symbols={
  route:"M4 8a3 3 0 1 0 0-6 3 3 0 1 0 0 6ZM4 8v7a4 4 0 0 0 8 0V9a4 4 0 0 1 8 0v6M20 15l-3 3 3 3 3-3Z",
  inspect:"M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0M15 15l6 6M7 10h6M10 7v6",
  show:"M2 12Q12-3 22 12Q12 27 2 12ZM15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0",
  solo:"M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M16 12a4 4 0 1 1-8 0 4 4 0 1 1 8 0",
  reset:"M4 5v6h6M4 11a8 8 0 1 1 1 6",
  undo:"M9 4l-6 6 6 6M3 10h12a6 6 0 0 1 0 12",
  close:"M5 5l14 14M19 5 5 19"
};
function glyph(k,icon){
  return symbols[k]?`<svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="${symbols[k]}"/></svg>`:icon(k);
}
export function dock(icon,control,key){
  const tools=[["layers","Layers"],["inspect","Inspect"],["route","Route"]];
  return `<div class="map-dock" role="group" aria-label="Map Tools">
    ${tools.map(([id,label])=>`<button data-tool="${id}" aria-expanded="false" aria-controls="map-panel">${glyph(id,icon)}${label}</button>`).join("")}
    ${control("mark","Mark map centre in this browser")}${key}
    <span class="readout" aria-live="polite"></span>
  </div>`;
}
export function mapPanel(groups,options,icon,control){
  const button=(key,label,attrs,text="")=>`<button type="button" aria-label="${label}" title="${label}" ${attrs}>${glyph(key,icon)}${text}</button>`;
  const rows=Object.entries(groups).map(([name,[symbol,details]])=>
    `<div class="layer-row" data-symbol="${name}">
      <button type="button" data-filter="${name}" aria-label="${name}" aria-pressed="true" title="${details}">
        ${glyph("show",icon)}${icon(symbol)}<span>${name}</span><small></small>
      </button>
      <input type="range" min="10" max="100" step="5" value="100" data-opacity="${name}" aria-label="${name} opacity">
      ${button("solo","Isolate "+name,`data-solo="${name}" aria-pressed="false"`)}
      ${button("fit","Zoom to "+name,`data-fit="${name}"`)}
    </div>`).join("");
  const presets=Object.keys(views).map(name=>`<button data-preset="${name}" aria-pressed="false"><i aria-hidden="true"></i>${name}</button>`).join("");
  return `<aside class="map-panel" id="map-panel" aria-labelledby="tool-title" hidden>
    <div class="panel-head"><h2 id="tool-title">Map Layers</h2>
      ${button("reset","Reset Layers",'data-reset',"Reset")}${button("close","Close Map Tool","data-close-tool")}</div>
    <div class="panel-body">
      <div class="layer-bar"><label>${icon("layers")}<select aria-label="World Dimension">${options}</select></label>
        ${control("up","Layer above")}${control("down","Layer below")}</div>
      <section data-pane="layers">
        <h3>Map View</h3><div class="map-presets">${presets}</div>
        <div class="layer-titles"><h3>Layers</h3><span>Opacity</span><span>Solo</span><span>Fit</span></div>
        <div class="layer-list" role="group" aria-label="Map Layers">${rows}</div>
        <p class="layer-notice" role="status"></p>
      </section>
      <section data-pane="inspect" hidden>
        <div class="plan-actions"><button data-center>Inspect Centre</button><button data-to-route>Add to Route</button></div>
        <div data-details></div><h3>Nearest Features</h3><div data-nearby></div>
      </section>
      <section data-pane="route" hidden>
        <div class="map-presets route-modes" role="group" aria-label="Walking Route">
          <button data-walk="roads" aria-pressed="true">Prefer Roads</button>
          <button data-walk="short" aria-pressed="false">Shortest Walk</button>
        </div>
        <div class="distance" role="status"><strong></strong><span></span></div>
        <p class="route-info" aria-live="polite"></p>
        <div class="plan-actions"><button data-add>Add Centre</button>
          ${button("undo","Undo route change","data-undo","Undo")}${button("fit","Fit route","data-fit-plan")}
          ${button("show","Show route on map",'data-visible aria-pressed="true"')}
          <button data-clear>Clear</button></div>
        <div class="plan-list"></div><p class="plan-note" role="status"></p>
      </section>
    </div>
  </aside>`;
}

// Keep visibility separate from opacity. A dimmed layer returns at its previous strength.
export const toolsClient=`const mapPresets=${JSON.stringify(views)};`+String.raw`
function mapTools(q,view,state,{refresh,select,fit,draw,closeArea,read,plan}){
  const root=view.closest('explorer-map'),panel=q('.map-panel'),rows=[...panel.querySelectorAll('.layer-row')];
  const names=rows.map(r=>r.dataset.symbol),presets=[...panel.querySelectorAll('[data-preset]')];
  const tools=[...root.querySelectorAll('[data-tool]')],note=q('.layer-notice');
  const key=()=> 'almanac.layers.v1.'+state.layer;
  let solo=null,previous,active='',lastTiles;
  const pressed=(el,on)=>el.setAttribute('aria-pressed',String(on));
  function save(){
    try{localStorage.setItem(key(),JSON.stringify([state.mapView,state.off,state.opacity,solo,previous]))}catch{}
  }
  function load(){
    let data;
    try{data=JSON.parse(localStorage.getItem(key()))}catch{}
    const [preset,off,opacity,isolated,prior]=Array.isArray(data)?data:[];
    state.mapView=Object.hasOwn(mapPresets,preset)?preset:'Survey';
    state.off=names.filter(n=>Array.isArray(off)&&off.includes(n));
    state.opacity=Object.fromEntries(names.map(n=>[n,Number.isFinite(opacity?.[n])?clamp(opacity[n],.1,1):1]));
    solo=names.includes(isolated)&&Array.isArray(prior)?isolated:null;
    previous=solo?names.filter(n=>prior.includes(n)):[];
    note.textContent='';plan.load();
  }
  function apply(){
    refresh();select(null);save();draw();
  }
  function show(id,focus=true){
    if(id==='route'&&state.era)return;
    if(id)closeArea();
    active=id;panel.hidden=!id;
    root.dataset.tool=id;
    for(const el of tools)el.setAttribute('aria-expanded',String(id===el.dataset.tool));
    for(const pane of panel.querySelectorAll('[data-pane]'))pane.hidden=pane.dataset.pane!==id;
    q('[data-reset]').hidden=id!=='layers';
    q('#tool-title').textContent={layers:'Map Layers',inspect:'Inspect',route:'Plan Route'}[id]||'';
    if(id){
      q('.panel-body').scrollTop=0;
      if(id!=='layers')select(null);
      if(id==='inspect'){if(focus)plan.resetPoint();plan.inspect()}
      if(id==='route')plan.update();
      if(focus){
        q('[data-close-tool]').focus({preventScroll:true});
        if(innerWidth<=830&&!state.wide)q('.chart').scrollIntoView({block:'start'});
      }
    }else if(focus)view.focus({preventScroll:true});
    draw();
  }
  for(const button of tools)button.onclick=()=>show(active===button.dataset.tool?'':button.dataset.tool);
  q('[data-close-tool]').onclick=()=>show('');
  q('[data-reset]').onclick=()=>{
    state.mapView='Survey';state.opacity={};state.off=[];solo=null;apply();
  };
  function bounds(group){
    const {here,areas,traffic}=read();
    const points=here.filter(p=>p.group===group).map(p=>[p.x,p.z,p.x,p.z]);
    if(group==='Trade')return traffic.bounds();
    if(group==='Realms'||group==='Regions'){
      if(state.layer==='minecraft:overworld')points.push(...areas.bounds(group));
    }
    return points;
  }
  function focusOn(boxes){
    if(!boxes.length)return;
    state.auto=false;fit(boxes);
    // A single point should show its surroundings as well.
    state.scale=Math.min(6,state.scale);draw();
  }
  for(const row of rows){
    const group=row.dataset.symbol;
    row.querySelector('[data-filter]').onclick=()=>{
      solo=null;
      state.off=state.off.includes(group)?state.off.filter(g=>g!==group):[...state.off,group];
      apply();
    };
    row.querySelector('[data-solo]').onclick=()=>{
      if(solo===group){state.off=previous;solo=null}
      else {if(!solo)previous=state.off;solo=group;state.off=names.filter(g=>g!==group)}
      apply();
    };
    row.querySelector('[data-fit]').onclick=()=>{
      if(state.off.includes(group)){state.off=state.off.filter(g=>g!==group);solo=null;apply()}
      select(null);focusOn(bounds(group));
    };
    row.querySelector('input').oninput=e=>{
      state.opacity[group]=+e.target.value/100;
      applyOpacity(row);save();draw();
    };
  }
  function applyOpacity(row){
    const group=row.dataset.symbol,alpha=state.opacity[group]??1;
    const input=row.querySelector('input');
    input.value=Math.round(100*alpha);
    input.title=input.value+'%';
    input.setAttribute('aria-valuetext',input.title);
    root.style.setProperty('--opacity-'+group,alpha);
  }
  for(const button of presets)button.onclick=()=>{
    const name=button.dataset.preset,keep=mapPresets[name];
    state.mapView=name;solo=null;
    state.off=keep?names.filter(g=>!keep.includes(g)):[];
    apply();
    if(name==='Water'||name==='Woodland'){
      const index=name==='Water'?8:2,boxes=read().tiles.filter(t=>t.materials.has(index)).map(t=>t.box);
      if(boxes.length)focusOn(boxes);
      else note.textContent='No surveyed '+name.toLowerCase()+' in this dimension.';
    }else if(name==='Trade'||name==='Settlements'||name==='Control'){
      const group={Trade:'Trade',Settlements:'Villages',Control:'Realms'}[name];
      const boxes=bounds(group);
      if(name==='Settlements')boxes.push(...bounds('Landmarks'));
      if(!boxes.length)note.textContent='No mapped '+name.toLowerCase()+' in this survey.';
      else focusOn(boxes);
    }
  };
  function update(){
    const {here,traffic,tiles}=read();
    const mode=state.mapView,material=mode==='Water'?8:mode==='Woodland'?2:0;
    for(const button of presets)pressed(button,button.dataset.preset===mode);
    if(lastTiles!==tiles||tiles[0]?.tone!==material){
      for(const t of tiles)if(t.tone!==material)shadeTile(t,material);
      lastTiles=tiles;
    }
    for(const row of rows){
      const group=row.dataset.symbol,on=!state.off.includes(group);
      const count=group==='Trade'?traffic.count():here.filter(p=>p.group===group).length;
      const button=row.querySelector('[data-filter]'),fit=row.querySelector('[data-fit]');
      const available=count>0||bounds(group).length>0;
      row.classList.toggle('empty',!available);
      button.querySelector('small').textContent=count||(!available?'0':'');
      pressed(button,on);pressed(row.querySelector('[data-solo]'),group===solo);
      fit.disabled=!available;
      row.querySelector('[data-solo]').disabled=!available&&group!==solo;
      row.querySelector('input').disabled=!on||!available;
      applyOpacity(row);
    }
    // Keep available layers first in keyboard order as well as on screen.
    const list=q('.layer-list'),ordered=[...rows].sort((a,b)=>Number(a.classList.contains('empty'))-Number(b.classList.contains('empty')));
    for(const [i,row] of ordered.entries())if(list.children[i]!==row)list.insertBefore(row,list.children[i]);
    root.dataset.theme=mode;
    note.textContent=state.era?'Showing historical terrain and borders. Return to Live for current features.':
      solo?'Showing only '+solo+'. Press Solo again to restore the previous layers.':
      material?'Highlighted '+mode.toLowerCase()+' comes from surveyed surface blocks.':
      'Only surveyed terrain and reported features are shown.';
    q('[data-tool=route]').disabled=!!state.era;
    q('[data-to-route]').disabled=!!state.era;
    if(state.era&&active==='route')show('',false);
    if(active==='inspect')plan.inspect();
  }
  function act(x,z,p){
    if(active!=='inspect'&&active!=='route')return false;
    if(active==='inspect')plan.inspect([x,z],p);
    else plan.add([x,z]);
    return true;
  }
  q('[data-to-route]').onclick=()=>{const xy=plan.location();show('route');plan.add(xy)};
  function reveal(group){
    if(solo&&group!==solo)solo=null;
    state.off=state.off.filter(g=>g!==group);save();
  }
  return {load,show,update,act,reveal,get active(){return active}};
}
`;
