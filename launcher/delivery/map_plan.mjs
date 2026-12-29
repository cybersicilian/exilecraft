// Inspect only the same masked tiles and active markers as the map. Later tiles
// are drawn over earlier sheets. Transparent samples fall through to the sheet.
export const planClient=String.raw`
function terrainAt(tiles,x,z){
  for(let i=tiles.length-1;i>=0;i--){
    const tile=tiles[i],u=x-tile.x,v=z-tile.z;
    if(u<0||v<0||u>=tile.span||v>=tile.span)continue;
    const n=Math.sqrt(tile.ink.length),step=tile.span/n;
    const cell=tile.ink[Math.floor(v/step)*n+Math.floor(u/step)];
    if(cell!=='.')return {kind:(cell.charCodeAt(0)-65)>>2,step};
  }
  return null;
}
function bearing([x,z],[u,v]){
  return ['N','NE','E','SE','S','SW','W','NW'][(Math.round(Math.atan2(u-x,z-v)*4/Math.PI)+8)%8];
}
function walkingRoads(trade,layer){
  const roads=[];
  for(const [i,xy] of trade?.runs||[]){
    const r=trade.routes[i];
    if(trade.markets[r.a].layer===layer&&['road','trail'].includes(r.kind)&&!r.sea)
      roads.push([r.kind==='road',xy]);
  }
  return roads;
}

function mapPlan(q,view,state,{read,project,draw,go,fit,pick,survey}){
  const ink=document.createElement('canvas');
  ink.className='plan-ink';ink.setAttribute('aria-hidden','true');view.append(ink);
  const ctx=ink.getContext('2d');
  let points=[],undo=[],visible=true,position,selected,stored=true;
  let worker,shortest=false,segments=[],pending,failed=false;
  const cache=new Map();
  const modes=[...view.closest('explorer-map').querySelectorAll('[data-walk]')];
  function dispose(){
    if(worker)worker.terminate();
    worker=null;pending=null;cache.clear();segments=[];
  }
  function unavailable(){
    dispose();failed=true;update();draw();
  }
  function search(){
    if(pending||failed)return;
    const index=segments.findIndex((s,i)=>i>0&&!s);
    if(index<0)return;
    const from=points[index-1],to=points[index];
    try{
      if(!worker){
        const w=new Worker('/world/routing.js');
        worker=w;
        w.onmessage=({data})=>{
          if(w!==worker||data.id!==pending)return;
          cache.set(data.id,data);
          if(cache.size>200)cache.delete(cache.keys().next().value);
          pending=null;update();draw();
        };
        w.onerror=()=>{if(w===worker)unavailable()};
        w.postMessage(survey());
      }
      pending=legKey(from,to);
      worker.postMessage({id:pending,from,to,shortest});
    }catch{queueMicrotask(unavailable)}
  }
  const legKey=(a,b)=>[+shortest,...a,...b].join(',');
  for(const button of modes)button.onclick=()=>{
    shortest=button.dataset.walk==='short';save();
  };
  const key=()=>'almanac.route.v1.'+state.layer;
  const centre=()=>[Math.floor(state.x),Math.floor(state.z)];
  const distance=n=>n.toLocaleString('en-US',{maximumFractionDigits:1})+(n===1?' block':' blocks');
  const coords=([x,z])=>'X '+x+' · Z '+z;
  function load(){
    dispose();shortest=failed=false;
    undo=[];position=selected=null;points=[];visible=true;stored=true;
    try{
      const data=JSON.parse(localStorage.getItem(key()));
      const coord=n=>Number.isSafeInteger(n)&&Math.abs(n)<=30002048;
      if(data&&Array.isArray(data.points)&&data.points.length<=100&&
          data.points.every(p=>Array.isArray(p)&&p.length===2&&p.every(coord))){
        points=data.points;visible=data.visible!==false;shortest=data.shortest===true;
      }
    }catch{stored=false}
  }
  function save(){
    try{localStorage.setItem(key(),JSON.stringify({points,visible,shortest}));stored=true}catch{stored=false}
    update();draw();
  }
  function change(next){
    undo.push({points,visible});
    if(undo.length>100)undo.shift();
    points=next;visible=true;save();
  }
  function add(xy){
    if(!xy.every(n=>Number.isSafeInteger(n)&&Math.abs(n)<=30002048)){
      q('.plan-note').textContent='Outside the world border.';return;
    }
    if(points.length>=100){q('.plan-note').textContent='This route has 100 stops. Remove one to add another.';return}
    if(points.length&&points.at(-1).every((n,i)=>n===xy[i]))return;
    change([...points,xy]);
    const list=q('.plan-list');list.scrollTop=list.scrollHeight;
  }
  const el=(tag,text)=>{
    const node=document.createElement(tag);
    node.textContent=text;return node;
  };
  function update(){
    const scroll=q('.plan-list').scrollTop;
    const focus=q('.plan-list').contains(document.activeElement)?[...q('.plan-list').querySelectorAll('button')].indexOf(document.activeElement):-1;
    for(const b of modes)b.setAttribute('aria-pressed',String((b.dataset.walk==='short')===shortest));
    let total=0,road=0,climb=0,gaps=0,estimated=false,busy=false;
    segments=points.map((p,i)=>{
      if(!i)return null;
      const r=failed?{error:'Router unavailable'}:cache.get(legKey(points[i-1],p));
      if(!r)busy=true;
      else if(r.error)gaps++;
      else {total+=r.distance;road+=r.onRoad;climb+=r.climb;estimated||=r.estimated}
      return r;
    });
    const info=q('.route-info');
    const limited=segments.some(leg=>leg?.error==='Search limit');
    info.classList.toggle('gap',gaps>0);
    q('.distance strong').textContent=busy?'Routing…':gaps?'Incomplete':distance(total);
    const stats=[road?Math.round(100*road/total)+'% on roads and trails':'Off-road',
      estimated?'Estimated from surface colours':climb?'↑ '+distance(climb):'Level or downhill'];
    info.textContent=busy?'Checking surveyed crossings…':
      gaps?(failed?'Reopen the map to retry.':limited?'Search limit reached. Add a closer stop.':gaps+(gaps===1?' gap':' gaps')+' · Move stops onto connected, surveyed ground.') :
      points.length<2?'Tap the map or a pin. Walking routes avoid water, lava and unexplored ground.':stats.join(' · ');
    q('[data-fit-plan]').disabled=busy||!points.length;
    search();
    q('.distance span').textContent=points.length+(points.length===1?' stop':' stops');
    q('[data-undo]').disabled=!undo.length;
    q('[data-visible]').setAttribute('aria-pressed',String(visible));
    for(const sel of ['[data-visible]','[data-clear]'])q(sel).disabled=!points.length;
    q('.plan-note').textContent=stored?'Saved in this browser for this dimension.':'Only on this page.';
    const list=q('.plan-list');list.replaceChildren();
    const known=read().here||[];
    points.forEach((p,i)=>{
      const match=known.find(item=>item.group!=='Players'&&item.x===p[0]&&item.z===p[1]);
      const row=el('div',''),leg=segments[i],jump=el('button','');
      const title=el('span',(i+1)+'. '+(match?.label||coords(p)));
      if(match)title.append(el('small',coords(p)));
      jump.append(title);
      const detail=!i?'Start':!leg?'Routing…':leg.error?
        'Stop '+(leg.start?i:i+1)+' · '+leg.error:bearing(points[i-1],p)+' · '+distance(leg.distance);
      const label=el('small',detail);
      if(leg?.error)label.className='gap';
      jump.append(label);
      jump.onclick=()=>go(...p);
      const remove=el('button','×');
      remove.setAttribute('aria-label','Remove stop '+(i+1));
      remove.onclick=()=>change(points.filter((_,j)=>i!==j));
      row.append(jump,remove);list.append(row);
    });
    list.scrollTop=scroll;
    if(focus>=0)list.querySelectorAll('button')[focus]?.focus({preventScroll:true});
  }
  q('[data-add]').onclick=()=>add(centre());
  q('[data-clear]').onclick=()=>change([]);
  q('[data-undo]').onclick=()=>{if(undo.length){({points,visible}=undo.pop());save()}};
  q('[data-visible]').onclick=()=>{visible=!visible;save()};
  q('[data-fit-plan]').onclick=()=>{
    const bounds=points.map(([x,z])=>[x,z,x,z]);
    for(const leg of segments)if(leg?.line){
      const b=[Infinity,Infinity,-Infinity,-Infinity];
      for(let i=0;i<leg.line.length;i+=2){
        const x=leg.line[i],z=leg.line[i+1];
        b[0]=Math.min(b[0],x);b[1]=Math.min(b[1],z);
        b[2]=Math.max(b[2],x);b[3]=Math.max(b[3],z);
      }
      bounds.push(b);
    }
    visible=true;fit(bounds);save();
  };
  function inspect(xy,item){
    if(xy){position=xy;selected=item}
    position??=centre();
    const [x,z]=position,{tiles,places,areas}=read();
    const tile=terrainAt(tiles,x,z);
    const facts=q('[data-details]');
    const lines=el('dl','');
    const fact=(key,value)=>lines.append(el('dt',key),el('dd',value));
    fact('Location',coords(position));
    fact('Surface',tile?terrainNames[tile.kind]:'Unexplored');
    if(tile)fact('Resolution',tile.step+' × '+tile.step+(tile.step===1?' block':' blocks'));
    const area=tile&&state.layer==='minecraft:overworld'&&areas.at(x,z);
    if(area){
      if(!state.off.includes('Regions'))fact('Region',area[0]);
      if(!state.off.includes('Realms')){
        fact('Realm',area[1]||'Unknown');
        if(area[2])fact('Ruler',area[2]);
      }
    }
    facts.replaceChildren(el('h3',places.includes(selected)?selected.label:'Survey Point'),lines);
    const nearby=q('[data-nearby]');
    nearby.replaceChildren();
    const sorted=places.map(p=>({p,d:Math.hypot(x-p.x,z-p.z)})).sort((a,b)=>a.d-b.d);
    for(const {p,d} of sorted.slice(0,5)){
      const node=el('button',p.label);node.append(el('small',distance(d)));
      node.onclick=()=>{pick(p);inspect([p.x,p.z],p)};
      nearby.append(node);
    }
    if(!sorted.length)nearby.append(el('p','No visible features in this dimension.'));
    draw();
  }
  q('[data-center]').onclick=()=>inspect(centre());
  function paint(tool,ratio,w,h){
    ink.hidden=tool!=='inspect'&&(!visible||!points.length||!!state.era);
    if(ink.hidden)return;
    if(ink.width!==Math.round(w*ratio))ink.width=Math.round(w*ratio);
    if(ink.height!==Math.round(h*ratio))ink.height=Math.round(h*ratio);
    ctx.setTransform(ratio,0,0,ratio,0,0);
    ctx.clearRect(0,0,w,h);
    ctx.save();ctx.lineJoin='round';ctx.lineCap='round';
    if(visible&&points.length&&!state.era){
      // Match the trade overlay at the centre of each surveyed block.
      const centreOf=(x,z)=>project(x+.5,z+.5);
      const screen=points.map(p=>centreOf(...p));
      ctx.beginPath();
      for(const leg of segments)if(leg?.line){
        const p=leg.line;
        ctx.moveTo(...centreOf(p[0],p[1]));
        for(let i=2;i<p.length;i+=2)ctx.lineTo(...centreOf(p[i],p[i+1]));
      }
      ctx.strokeStyle='#172532';ctx.lineWidth=6;ctx.stroke();
      ctx.strokeStyle='#ffe179';ctx.lineWidth=3;ctx.stroke();
      ctx.font='bold 12px system-ui';ctx.textAlign='center';ctx.textBaseline='middle';
      screen.forEach(([x,y],i)=>{
        ctx.beginPath();ctx.arc(x,y,i<9?10:13,0,Math.PI*2);
        const gap=segments[i]?.error&&!segments[i].start||segments[i+1]?.start;
        ctx.fillStyle=gap?'#ffa87b':'#ffe179';ctx.fill();ctx.strokeStyle='#152938';ctx.lineWidth=2;ctx.stroke();
        ctx.fillStyle='#152938';ctx.fillText(String(i+1),x,y);
      });
    }
    if(tool==='inspect'&&position){
      const [x,y]=project(...position);
      ctx.beginPath();ctx.arc(x,y,13,0,Math.PI*2);
      ctx.moveTo(x-19,y);ctx.lineTo(x+19,y);ctx.moveTo(x,y-19);ctx.lineTo(x,y+19);
      ctx.lineWidth=4;ctx.strokeStyle='#132635';ctx.stroke();
      ctx.lineWidth=2;ctx.strokeStyle='#fff9ce';ctx.stroke();
    }
    ctx.restore();
  }
  return {dispose,inspect,location:()=>position||centre(),add,load,paint,update,resetPoint(){position=selected=null}};
}
`;
