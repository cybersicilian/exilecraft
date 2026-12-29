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
function legs(points){
  let total=0;
  const segments=points.map(([x,z],i)=>{
    if(!i)return null;
    const dx=x-points[i-1][0],dz=z-points[i-1][1];
    const distance=Math.hypot(dx,dz);
    total+=distance;
    const bearing=['N','NE','E','SE','S','SW','W','NW'][(Math.round(Math.atan2(dx,-dz)*4/Math.PI)+8)%8];
    return {distance,bearing};
  });
  return {total,segments};
}

function mapPlan(q,view,state,{read,project,draw,go,fit,pick}){
  const ink=document.createElement('canvas');
  ink.className='plan-ink';ink.setAttribute('aria-hidden','true');view.append(ink);
  const ctx=ink.getContext('2d');
  let points=[],undo=[],visible=true,position,selected,stored=true;
  const key=()=>'almanac.route.v1.'+state.layer;
  const centre=()=>[Math.floor(state.x),Math.floor(state.z)];
  const distance=n=>n.toLocaleString('en-US',{maximumFractionDigits:1})+(n===1?' block':' blocks');
  const coords=([x,z])=>'X '+x+' · Z '+z;
  function load(){
    undo=[];position=selected=null;points=[];visible=true;stored=true;
    try{
      const data=JSON.parse(localStorage.getItem(key()));
      const coord=n=>Number.isSafeInteger(n)&&Math.abs(n)<=30002048;
      if(data&&Array.isArray(data.points)&&data.points.length<=100&&
          data.points.every(p=>Array.isArray(p)&&p.length===2&&p.every(coord))){
        points=data.points;visible=data.visible!==false;
      }
    }catch{stored=false}
  }
  function save(){
    try{localStorage.setItem(key(),JSON.stringify({points,visible}));stored=true}catch{stored=false}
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
    const {total,segments}=legs(points);
    q('.distance strong').textContent=distance(total);
    q('.distance span').textContent=points.length+(points.length===1?' stop':' stops');
    q('[data-undo]').disabled=!undo.length;
    q('[data-visible]').setAttribute('aria-pressed',String(visible));
    for(const sel of ['[data-fit-plan]','[data-visible]','[data-clear]'])q(sel).disabled=!points.length;
    q('.plan-note').textContent=stored?'Saved in this browser for this dimension.':'Only on this page.';
    const list=q('.plan-list');list.replaceChildren();
    const known=read().here||[];
    points.forEach((p,i)=>{
      const match=known.find(item=>item.group!=='Players'&&item.x===p[0]&&item.z===p[1]);
      const row=el('div',''),leg=segments[i],jump=el('button','');
      const title=el('span',(i+1)+'. '+(match?.label||coords(p)));
      if(match)title.append(el('small',coords(p)));
      jump.append(title);
      jump.append(el('small',leg?leg.bearing+' · '+distance(leg.distance):'Start'));
      jump.onclick=()=>go(...p);
      const remove=el('button','×');
      remove.setAttribute('aria-label','Remove stop '+(i+1));
      remove.onclick=()=>change(points.filter((_,j)=>i!==j));
      row.append(jump,remove);list.append(row);
    });
  }
  q('[data-add]').onclick=()=>add(centre());
  q('[data-clear]').onclick=()=>change([]);
  q('[data-undo]').onclick=()=>{if(undo.length){({points,visible}=undo.pop());save()}};
  q('[data-visible]').onclick=()=>{visible=!visible;save()};
  q('[data-fit-plan]').onclick=()=>{
    visible=true;fit(points.map(([x,z])=>[x,z,x,z]));save();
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
      const screen=points.map(p=>project(...p));
      ctx.beginPath();
      for(const [x,y] of screen)ctx.lineTo(x,y);
      ctx.strokeStyle='#172532';ctx.lineWidth=6;ctx.stroke();
      ctx.strokeStyle='#ffe179';ctx.lineWidth=3;ctx.setLineDash([8,5]);ctx.stroke();ctx.setLineDash([]);
      ctx.font='bold 12px system-ui';ctx.textAlign='center';ctx.textBaseline='middle';
      screen.forEach(([x,y],i)=>{
        ctx.beginPath();ctx.arc(x,y,i<9?10:13,0,Math.PI*2);
        ctx.fillStyle='#ffe179';ctx.fill();ctx.strokeStyle='#152938';ctx.lineWidth=2;ctx.stroke();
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
  return {inspect,location:()=>position||centre(),add,load,paint,update,resetPoint(){position=selected=null}};
}
`;
