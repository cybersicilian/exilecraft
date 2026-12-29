// Public titles and heraldry for surveyed, visible Overworld columns.
export const realmMarkup=`<aside class="realm-info" aria-labelledby="realm-name" hidden>
  <div class="realm-head"><div><small></small><h2 id="realm-name"></h2></div>
    <button type="button" aria-label="Close realm details" title="Close realm details">×</button></div>
  <div class="realm-body" tabindex="0" aria-label="Realm details"></div>
</aside>`;
export const territoryStyle=`
.realm-info{display:flex;flex-direction:column;min-width:0;height:var(--height);border:1px solid #806844;
  border-radius:5px;background:var(--paper);font:14px/1.4 system-ui;overflow-wrap:anywhere}
.realm-info:not([hidden])+.directory{display:none}
.realm-head{display:flex;align-items:center;gap:12px;padding:14px;background:linear-gradient(110deg,#172e39,#172128);border-bottom:1px solid #776141}
.realm-head h2{font:650 19px/1.2 system-ui;color:#ffe0a3}
.realm-head svg{width:38px;flex:none}
.realm-head button{margin-left:auto;justify-content:center;flex:none;font-size:24px;color:var(--gold);width:36px;height:36px}
.realm-info small{display:block;font-size:12px;color:var(--dim)}
.realm-head small{color:var(--sky);margin-bottom:3px}
.realm-body{padding:2px 15px 14px;min-height:0;overflow:auto;scrollbar-color:#786445 transparent}
.realm-body dl{margin:0;display:grid;grid-template-columns:auto 1fr;gap:8px 12px;padding:13px 0}
.realm-body dt{color:var(--dim)}
.realm-body dd{margin:0;text-align:right;font-weight:600}
.realm-body h3{display:flex;justify-content:space-between;align-items:center;font-size:14px;letter-spacing:.01em;
  margin:0;padding:10px 0 6px;border-top:1px solid var(--rule);color:var(--gold)}
.realm-body h3 span{font-variant-numeric:tabular-nums;color:var(--sky)}
.realm-body p{padding:5px 0 10px}
.realm-body p+p{border-top:1px solid #ffffff16;padding-top:9px}
.realm-body p small{margin-top:3px}
.realm-body strong{display:block;font-weight:550}
.realm-body em{font-style:normal;color:var(--sky);font-size:12px}
.realm-body dt,.realm-body dd{align-self:center}
.realm-body button{position:relative;text-align:left;display:block;width:100%;color:var(--fg);padding:9px 19px 9px 0;line-height:1.4}
.realm-body dd button{text-align:right;color:var(--sky);padding-block:4px;font-weight:600}
.realm-body button:hover,.realm-body button:focus-visible{background:#34445266;color:var(--sky)}
.realm-body button[data-open]::after{content:"›";position:absolute;right:3px;top:50%;transform:translateY(-50%);font-size:21px;color:var(--gold)}
.realm-body button+button{border-top:1px solid #ffffff1a}
.realm-body .realm-back{color:var(--sky);font-weight:600;padding:10px 0}
.realm-body .realm-back::before{content:"←";margin-right:8px}
.realm-body .realm-subject{font-size:18px;border-top:0;padding-top:4px;display:block}
.realm-body .realm-key{display:flex;align-items:center;gap:8px;padding:10px 0 4px;font-weight:600}
.realm-key i{width:17px;height:13px;flex:none;border:1px solid #ffffff80;border-radius:2px;background:var(--tint)}
.realm-key i.striped{background:repeating-linear-gradient(135deg,var(--tint) 0 4px,#172731 4px 6px)}
.realm-key i.target{background:repeating-linear-gradient(45deg,var(--tint) 0 2px,#172731 2px 5px)}
.realm-body .realm-lands{padding:0 0 8px 25px;line-height:1.5;color:var(--dim);font-size:13px}
.realm-point{position:absolute;z-index:3;pointer-events:none;transform:translate(-50%,-50%);height:17px;width:17px;
  border:2px solid white;border-radius:50%;box-shadow:0 0 0 2px #13202b,inset 0 0 0 2px #13202b}
.territory .inspect-hint{grid-column:1/-1;color:var(--gold);text-transform:none;font-size:11px;letter-spacing:0}
@media(min-width:831px){
  explorer-map.expanded:has(.realm-info:not([hidden])){grid-template-columns:minmax(0,1fr) minmax(340px,28%)}
  .expanded .realm-info{height:calc(100svh - 16px)}
}
@media(max-width:830px){
  .realm-info{height:auto;max-height:52svh}
  .expanded:has(.realm-info:not([hidden])){grid-template-rows:minmax(0,1fr) 43%;gap:6px}
  .expanded .realm-info{height:100%}
  .realm-head{padding:8px 10px}
}
.territory{position:absolute;z-index:6;pointer-events:none;width:max-content;max-width:calc(100% - 16px);
  border:1px solid #b9955d;border-radius:6px;background:#111b23f7;color:var(--fg);padding:10px 13px;
  box-shadow:0 4px 16px #020b1470;text-align:left;font:500 13px/1.3 system-ui;overflow-wrap:anywhere}
.territory:not([hidden]){display:grid;grid-template-columns:auto 1fr;gap:5px 10px;align-items:center}
.territory b{display:block;font-size:15px;color:#ffe0a3}
.territory small{font:600 10px/1.4 system-ui;letter-spacing:.08em;text-transform:uppercase;color:#a4c5d4;display:block}
.territory svg{width:33px;grid-row:1/4;align-self:start;margin-top:2px;filter:drop-shadow(0 1px 2px #000)}
.territory div{grid-column:2;max-width:215px}
.territory svg[hidden]{display:none}
`;
export const territoryMarkup=`<div class="territory" role="status" hidden>
  <svg aria-hidden="true" viewBox="0 0 30 36"><path/><path/><path d="M1 1H29V19Q28 29 15 35Q2 29 1 19Z" fill="none" stroke="#ffe5b7"/></svg>
  <div><small>Realm</small><b></b></div>
  <div><small>Ruling house</small><span></span></div>
  <div><small>Region</small><span></span></div>
  <small class="inspect-hint">Click for realm details</small>
</div>`;

export const territoryClient=String.raw`
// Chain adjacent unit edges so dashes follow the boundary through turns and chunk seams.
function linework(tiles,borders,realm){
  const graph=new Map();
  function link(a,b){
    if(!graph.has(a))graph.set(a,new Set());
    graph.get(a).add(b);
  }
  for(const [index,codes] of borders){
    const [x,z]=tiles[index];
    for(const code of codes){
      if(realm!==Boolean(code&512))continue;
      const u=x+(code&15),v=z+((code>>4)&15);
      const a=u+','+v,b=(code&256)?(u+1)+','+v:u+','+(v+1);
      link(a,b);link(b,a);
    }
  }
  if(!graph.size)return null;
  const path=new Path2D();
  function follow(start){
    let current=start;
    path.moveTo(...start.split(',').map(Number));
    while(graph.get(current).size){
      const next=graph.get(current).values().next().value;
      graph.get(current).delete(next);graph.get(next).delete(current);
      path.lineTo(...next.split(',').map(Number));current=next;
    }
  }
  for(const [point,links] of graph)if(links.size===1)follow(point);
  for(const [point,links] of graph)while(links.size)follow(point);
  return path;
}
function territories(view,tiles,data,dyes,state,surface,fit,draw){
  const tip=view.querySelector('.territory'),shield=tip.querySelector('svg');
  const [realm,house,region]=tip.querySelectorAll('div');
  const cells=new Map(),paths=new Map(),regions=new Map();
  let highlights=[];
  const shades={gold:'#ffd36e',teal:'#62e2df',red:'#ff7663',blue:'#66baff'};
  const targets=[...new Set((data?.profiles??[]).flatMap(p=>p.wars.flatMap(w=>w.objective??[])))];
  function illuminate(ctx,groups){
    if(groups===highlights){
      ctx.globalAlpha=.57;ctx.fillStyle='#06131e';
      for(const path of paths.values())ctx.fill(path);
    }
    for(const {ids,color,pattern} of groups){
      ctx.fillStyle=color;
      for(const id of ids){
        const {path,box:[l,t,r,b]}=regions.get(id);
        ctx.globalAlpha=.76;
        if(pattern!=='target')ctx.fill(path);
        if(pattern){
          ctx.save();ctx.clip(path);ctx.beginPath();
          const step=pattern==='target'?6:10;
          ctx.lineWidth=(pattern==='target'?2:3)/state.scale;
          ctx.strokeStyle=pattern==='target'?color:'#112337';
          const x1=Math.max(l,state.x-view.clientWidth/state.scale),x2=Math.min(r,state.x+view.clientWidth/state.scale);
          const y1=Math.max(t,state.z-view.clientHeight/state.scale),y2=Math.min(b,state.z+view.clientHeight/state.scale);
          for(let i=x1;i<x2+y2-y1;i+=step/state.scale){
            ctx.moveTo(i,pattern==='target'?y2:y1);ctx.lineTo(i-y2+y1,pattern==='target'?y1:y2);
          }
          ctx.stroke();ctx.restore();
        }
      }
    }
  }
  const field=a=>a&15,charge=a=>(a>>4)&15;
  const ink=a=>[0,4].includes(field(a))?charge(a):field(a);
  for(const [index,...runs] of data?.tiles||[]){
    const [x,z]=tiles[index];
    cells.set(x+','+z,runs);
    for(let i=0;i<runs.length;i++){
      const id=(runs[i]>>8)-1,arms=data.areas[id]?.[3];
      if(id<0)continue;
      if(!regions.has(id))regions.set(id,{path:new Path2D(),box:[Infinity,Infinity,-Infinity,-Infinity]});
      const area=regions.get(id),bounds=area.box;
      const dye=arms==null?-1:ink(arms);
      if(!paths.has(dye))paths.set(dye,new Path2D());
      const path=paths.get(dye),end=i+1<runs.length?runs[i+1]&255:256;
      // Coalesce full rows, including a single rectangle for uniform chunks.
      for(let start=runs[i]&255;start<end;){
        const u=start%16,v=start>>4;
        const width=Math.min(16-u,end-start),height=width===16?(end-start)>>4:1;
        path.rect(x+u,z+v,width,height);
        area.path.rect(x+u,z+v,width,height);
        bounds[0]=Math.min(bounds[0],x+u);bounds[1]=Math.min(bounds[1],z+v);
        bounds[2]=Math.max(bounds[2],x+u+width);bounds[3]=Math.max(bounds[3],z+v+height);
        start+=width*height;
      }
    }
  }
  function paint(ctx,x,z){
    sync(x,z);
    if(!paths.size||state.layer!==surface||state.off.includes('Realms'))return;
    ctx.save();ctx.translate(x,z);ctx.scale(state.scale,state.scale);ctx.globalAlpha=(state.opacity?.Realms??1)*(state.mapView==='Control'?.64:.19);
    for(const [dye,path] of paths)if(dye>=0){ctx.fillStyle=dyes[dye];ctx.fill(path)}
    if(highlights.some(group=>group.ids.length))illuminate(ctx,highlights);
    else if(!state.hideWars&&targets.length&&!state.detail?.page)
      illuminate(ctx,[{ids:targets,color:shades.gold,pattern:'target'}]);
    ctx.restore();
  }
  function at(x,z){
    const x0=Math.floor(x/16)*16,z0=Math.floor(z/16)*16;
    const runs=cells.get(x0+','+z0);
    if(!runs)return;
    const offset=(z-z0)*16+x-x0;
    for(let i=runs.length-1;i>=0;i--)if((runs[i]&255)<=offset)return data.areas[(runs[i]>>8)-1];
  }
  // Arms.Division order. Clip the field and charge to the same shield.
  const divisions=['M0 12H30V24H0Z','M10 0H20V36H10Z','M0 0H30V12H0Z',
    'M0 0H15V18H0ZM15 18H30V36H15Z','M0 0H30V36H0ZM5 5V19Q6 26 15 30Q24 26 25 19V5Z',
    'M11 0H19V13H30V22H19V36H11V22H0V13H11Z'];
  const hide=()=>{tip.hidden=true};
  let last;
  function armsOn(svg,arms){
    const [base,mark,outline]=svg.children;
    base.setAttribute('d',outline.getAttribute('d'));
    base.setAttribute('fill',dyes[field(arms)]);
    mark.setAttribute('d',divisions[arms>>8]);
    mark.setAttribute('fill',dyes[charge(arms)]);
    mark.style.clipPath='path("'+outline.getAttribute('d')+'")';
  }
  function show(u,v){
    const W=view.clientWidth,H=view.clientHeight;
    const a=state.layer===surface&&at(Math.floor(state.x+(u-W/2)/state.scale),Math.floor(state.z+(v-H/2)/state.scale));
    const political=!state.off.includes('Realms'),geographic=!state.off.includes('Regions');
    if(!a||(!political&&!geographic)||selected===a)return hide();
    if(tip.hidden||last!==a){
      last=a;
      const [place,title,ruler,arms]=a;
      realm.hidden=!political;house.hidden=!political;region.hidden=!geographic;
      realm.lastElementChild.textContent=title||'Unknown';
      house.lastElementChild.textContent=ruler||(title?'None':'Unknown');
      region.lastElementChild.textContent=place;
      shield.toggleAttribute('hidden',!political||arms===null);
      if(political&&arms!==null)armsOn(shield,arms);
      tip.querySelector('.inspect-hint').hidden=!political||a[4]===undefined;
      tip.hidden=false;
    }
    const w=tip.offsetWidth,h=tip.offsetHeight;
    const x=u+16+w<W?u+16:u-w-16,y=v+18+h<H?v+18:v-h-18;
    tip.style.left=clamp(x,8,W-w-8)+'px';
    tip.style.top=clamp(y,8,H-h-8)+'px';
  }
  const panel=view.closest('explorer-map').querySelector('.realm-info');
  const head=panel.querySelector('.realm-head'),body=panel.querySelector('.realm-body');
  const dot=document.createElement('i');
  dot.className='realm-point';dot.hidden=true;view.append(dot);
  let selected,showRegion;
  const add=(parent,tag,value)=>{
    const el=document.createElement(tag);el.textContent=value;parent.append(el);return el;
  };
  const count=(n,unit)=>n+' '+unit+(n===1?'':'s');
  const causes={CLAIM:'Claim',CONTEST:'Contested succession',REVOLT:'Revolt',CONQUEST:'Conquest',HOSTILITY:'Hostility'};
  const roles={Attack:'Attacking',Defence:'Defending','Attack ally':'Allied with attacker','Defence ally':'Allied with defender'};
  function signature(item){
    return item&&JSON.stringify([item.title,item.ruler,item.house,item.attacker,item.defender,item.cause,item.goal,item.role]);
  }
  function action(parent,text,kind,index=0,item){
    const btn=add(parent,'button',text);
    btn.type='button';btn.dataset.open=kind+'-'+index;
    btn.onclick=()=>{
      const {x,z,auto,scale}=state;
      state.detail.page={kind,index,key:signature(item),camera:{x,z,scale,auto},top:body.scrollTop};
      state.detail.scroll=0;render(selected);body.scrollTop=0;
      const bounds=highlights.flatMap(group=>group.ids.map(id=>regions.get(id).box));
      if(bounds.length){state.auto=false;fit(bounds)}
      draw();body.querySelector('.realm-back').focus({preventScroll:true});
      view.scrollIntoView({block:'nearest',inline:'nearest'});
    };
    return btn;
  }
  function resetPage(){
    const d=state.detail;
    if(!d?.page)return;
    const page=d.page;
    if(state.layer===surface)Object.assign(state,page.camera);
    d.scroll=page.top;delete d.page;highlights=[];
    return page;
  }
  function back(){
    const page=resetPage();
    if(!page)return false;
    render(selected);body.scrollTop=page.top;draw();
    const btn=body.querySelector('[data-open="'+page.kind+'-'+page.index+'"]');
    (btn||body).focus({preventScroll:true});
    return true;
  }
  function highlight(label,ids,color,pattern=''){
    highlights.push({ids,color,pattern});
    const key=add(body,'div','');key.className='realm-key';
    const mark=add(key,'i','');mark.style.setProperty('--tint',color);mark.className=pattern;
    add(key,'span',label+' · '+ids.length);
    const labels=ids.map(id=>data.areas[id][0]);
    if(!ids.length||showRegion){
      const row=add(body,'div',ids.length?labels.join(' · '):'No explored territory');
      row.className='realm-lands';
    }
  }
  function drill(p,houseName){
    const page=state.detail.page;
    if(!page)return false;
    const {kind,index,key}=page;
    const list=kind==='war'?p?.wars:kind==='vassal'?p?.vassals:null;
    const item=list?.[index];
    // Never inherit a different conflict or oath when a fresh report reorders the rows.
    if(!p?.governed||signature(item)!==key){
      resetPage();draw();return false;
    }
    const go=add(body,'button','Back to realm');go.className='realm-back';go.onclick=back;
    const heading=add(body,'h3','');heading.className='realm-subject';
    const stats=add(body,'dl','');
    function fact(label,value){add(stats,'dt',label);add(stats,'dd',value)}
    function mapped(){add(body,'h3','Explored regions')}
    if(kind==='ruler'){
      heading.textContent=p.ruler;
      if(p.age!=null)fact('Age',p.age);
      fact('House',houseName);fact('Titles held',p.titles);
      fact('Legitimacy',p.legitimacy+'%');fact('Direct vassal titles',p.vassals.length);
      const direct=new Set(p.personal);
      mapped();highlight('Personal holdings',p.personal,shades.gold);
      highlight('Through vassals',p.governed.filter(id=>!direct.has(id)),shades.teal,'striped');
    }else if(kind==='house'){
      heading.textContent=houseName;
      fact('Founded','Year '+p.founded);fact('Living members',p.members);
      fact('Titled members',p.titledMembers);fact('Titles held',p.houseTitles);
      fact('Independent realms',p.realms);fact(state.era?'Wars at this date':'Current wars',p.wars.length);
      mapped();highlight('Under house titles',p.family,shades.gold);
      const titles=new Set(p.family.map(id=>data.areas[id][1]).filter(Boolean));
      if(titles.size){add(body,'h3','Realms containing these lands');for(const name of titles)add(body,'p',name)}
    }else if(kind==='vassal'){
      heading.textContent=item.title;
      fact('Holder',item.ruler);if(item.age!=null)fact('Age',item.age);
      fact('House',item.house);fact('Sworn to',p.ruler);
      fact('Regions',item.regions);fact('Subordinate titles',item.subtitles);
      fact('Legitimacy',item.legitimacy+'%');
      mapped();highlight('Under this title',item.lands,shades.teal);
    }else{
      heading.textContent=causes[item.cause]+(item.goal?' · '+item.goal:'');
      fact('House role',roles[item.role]);fact('Duration',item.seasons?count(item.seasons,'season'):'First season');
      fact('War score',item.score===0?'Even':(item.score>0?'Attacker':'Defender')+' +'+Math.abs(item.score));
      fact('Attacker',item.attacker);if(item.alliesA.length)fact('Attacking allies',item.alliesA.join(', '));
      fact('Defender',item.defender);if(item.alliesD.length)fact('Defending allies',item.alliesD.join(', '));
      mapped();highlight('Attacking side',item.attack,shades.red);
      highlight('Defending side',item.defence,shades.blue,'striped');
      if(item.goal)highlight('War objective',item.objective,shades.gold,'target');
    }
    return true;
  }
  function render(a){
    selected=a;
    const [place,title,houseName,arms,ref]=a,p=data.profiles?.[ref];
    showRegion=!state.off.includes('Regions');
    head.querySelector('small').textContent=showRegion?place:'Realm';
    head.querySelector('h2').textContent=title||'Unknown realm';
    head.querySelector('svg')?.remove();
    if(arms!==null){
      const crest=shield.cloneNode(true);
      crest.removeAttribute('hidden');armsOn(crest,arms);head.prepend(crest);
    }
    body.replaceChildren();highlights=[];
    if(drill(p,houseName))return;
    const linked=!!p?.governed;
    const stats=add(body,'dl','');
    function fact(key,value,kind){
      add(stats,'dt',key);const dd=add(stats,'dd','');
      if(linked&&kind)action(dd,value,kind);else dd.textContent=value;
    }
    if(p)fact('Ruler',p.ruler+(p.age==null?'':' · age '+p.age),'ruler');
    if(houseName)fact('Ruling house',houseName,'house');
    if(!p){
      add(body,'p',title==='Unclaimed'?'This region has no ruling house.':'Further realm records are unavailable in this save.');
      return;
    }
    fact('House founded','Year '+p.founded);
    fact('Living members',p.members);
    fact('Regions',p.regions);
    fact('Legitimacy',p.legitimacy+'%');
    const wars=add(body,'h3',state.era?'Wars at this date':'Current wars');add(wars,'span',p.wars.length);
    if(!p.wars.length)add(body,'p','The ruling house is at peace.');
    for(const [index,w] of p.wars.entries()){
      const line=linked?action(body,'','war',index,w):add(body,'p','');
      add(line,'em',roles[w.role]+' · '+causes[w.cause]);
      add(line,'strong',w.attacker+' vs '+w.defender);
      if(w.goal)add(line,'small','Over '+w.goal);
      const score=w.score===0?'Even':(w.score>0?'Attacker':'Defender')+' leads by '+Math.abs(w.score);
      add(line,'small',score+' · '+(w.seasons?count(w.seasons,'season'):'Started this season'));
    }
    const sworn=add(body,'h3','Direct vassal titles');add(sworn,'span',p.vassals.length);
    if(!p.vassals.length)add(body,'p','No direct vassals.');
    for(const [index,v] of p.vassals.entries()){
      const line=linked?action(body,v.title,'vassal',index,v):add(body,'p',v.title);
      add(line,'small',v.ruler+' · '+v.house);
    }
  }
  function close(focus=true){
    if(!state.detail)return false;
    if(resetPage())draw();
    delete state.detail;selected=null;panel.hidden=dot.hidden=true;hide();
    if(focus)view.focus({preventScroll:true});
    return true;
  }
  function sync(ox,oz){
    if(!state.detail)return;
    const {x,z,scroll}=state.detail;
    const a=state.layer===surface&&!state.off.includes('Realms')&&at(x,z);
    if(!a)return close(false);
    if(a!==selected||showRegion===state.off.includes('Regions')){
      render(a);panel.hidden=false;body.scrollTop=scroll;
    }
    dot.hidden=!!state.detail.page;
    dot.style.left=ox+(x+.5)*state.scale+'px';
    dot.style.top=oz+(z+.5)*state.scale+'px';
  }
  const canOpen=(x,z)=>state.layer===surface&&!state.off.includes('Realms')&&!!at(x,z);
  function open(u,v){
    const W=view.clientWidth,H=view.clientHeight;
    const x=Math.floor(state.x+(u-W/2)/state.scale),z=Math.floor(state.z+(v-H/2)/state.scale);
    if(!canOpen(x,z)){
      close(false);show(u,v);return;
    }
    if(state.detail?.page){highlights=[];draw()}
    hide();state.detail={x,z,scroll:0};selected=null;
    sync(W/2-state.x*state.scale,H/2-state.z*state.scale);
    body.focus({preventScroll:true});
    panel.scrollIntoView({block:'nearest',inline:'nearest'});
  }
  body.onscroll=()=>{if(state.detail)state.detail.scroll=body.scrollTop};
  panel.querySelector('button').onclick=()=>close();
  const events=new AbortController();
  view.addEventListener('pointerleave',e=>{if(e.pointerType!=='touch')hide()},{signal:events.signal});
  view.addEventListener('focusout',hide,{signal:events.signal});
  function dispose(){events.abort();dot.remove();hide()}
  const bounds=group=>Array.from(regions,([id,r])=>group==='Regions'||data.areas[id]?.[3]!=null?r.box:null).filter(Boolean);
  return {at,bounds,dispose,targets:targets.length,paint,show,hide,open,canOpen,close,back,shaded:paths.size>Number(paths.has(-1)),available:cells.size>0};
}
`;
