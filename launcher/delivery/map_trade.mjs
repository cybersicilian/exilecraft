// A run stops at fog. Recheck the full supercover of each edge, not just its endpoints.
export function validTrade({atlas,economy,trade},surface,{row,list,integer}){
  if(!economy?.routes||!row(trade,["survey","runs"])||!survey(trade.survey))return false;
  const layers=new Map();
  let budget=12000,steps=160000;
  return list(trade.runs,1024,run=>{
    if(!Array.isArray(run)||run.length!==2||!integer(run[0],0,economy.routes.length-1))return false;
    const [i,flat]=run,route=economy.routes[i];
    if(!route.open||!Array.isArray(flat)||flat.length<4||flat.length%2||(budget-=flat.length/2)<0||
       !flat.every(n=>integer(n,-30000000,30000000)))return false;
    const layer=economy.markets[route.a].layer;
    if(!layers.has(layer)){
      const map=layer===surface?atlas:atlas.layers[layer];
      layers.set(layer,new Map(map.tiles.filter(t=>t[3].length===256).map(([x,z,,ink])=>[x+","+z,ink])));
    }
    function ink(x,z){
      const tile=layers.get(layer).get((x&~15)+","+(z&~15));
      return tile&&tile[(z&15)*16+(x&15)]!==".";
    }
    let [x,z]=flat;
    if(!ink(x,z))return false;
    for(let k=2;k<flat.length;k+=2){
      const dx=flat[k]-x,dz=flat[k+1]-z,nx=Math.abs(dx),nz=Math.abs(dz);
      const sx=Math.sign(dx),sz=Math.sign(dz);
      if(!nx&&!nz||nx+nz>256||(steps-=nx+nz)<0)return false;
      let u=0,v=0;
      while(u<nx||v<nz){
        const delta=(1+2*u)*nz-(1+2*v)*nx;
        if(!delta&&(!ink(x+sx,z)||!ink(x,z+sz)))return false;
        if(delta<=0){x+=sx;u++}
        if(delta>=0){z+=sz;v++}
        if(!ink(x,z))return false;
      }
    }
    return true;
  });
}
const survey=value=>typeof value==="string"&&/^[a-f0-9]{24}$/.test(value);
export function validCarts(data,{row,list,integer}){
  const seen=new Set(),age=Date.now()/1000-data?.observed;
  return row(data,["survey","observed","linked","carts"])&&survey(data.survey)&&integer(data.observed)&&
    age>=-2&&age<=10&&typeof data.linked==="boolean"&&list(data.carts,data.linked?128:0,c=>{
      if(!Array.isArray(c)||c.length!==6)return false;
      const [tag,index,progress,forward,good,count]=c;
      if(typeof tag!=="string"||!/^[a-f0-9]{16}$/.test(tag)||seen.has(tag))return false;
      seen.add(tag);
      return integer(index,0,1023)&&Number.isFinite(progress)&&progress>=0&&progress<=1&&typeof forward==="boolean"&&
        typeof good==="string"&&/^[a-z][a-z0-9_]{0,47}$/.test(good)&&Number.isFinite(count)&&count>0&&count<=1e12;
    });
}

// Only the data needed for the overlay, without duplicating the price history.
export function tradeData(s,surface){
  if(!s.trade)return null;
  const markets=s.economy.markets.map(({tile,layer,site})=>{
    const [x,z]=(layer===surface?s.atlas:s.atlas.layers[layer]).tiles[tile];
    return {layer,name:s.sites[site]?.name??"Market "+x/16+", "+z/16,x,z};
  });
  return {...s.trade,markets,routes:s.economy.routes.map(({a,b,kind,sea,length,capacity})=>
    ({a,b,kind:sea&&kind==="river"?"sea lane":kind,length,capacity}))};
}

export const tradeBar=`<div class="trade-bar" hidden>
  <select aria-label="Locate trade route"></select><span class="freight-state"></span>
  <select aria-label="Locate caravan" hidden></select><a href="/economy?view=routes">Prices ↗</a>
</div>`;

export const tradeStyle=`
.trade-bar{display:flex;align-items:center;gap:7px;padding:1px 8px 7px;font-size:12px;color:var(--dim)}
.trade-bar select{flex:1;max-width:42%;min-width:0;height:34px;color:var(--fg)}
.trade-bar select:first-child{color:var(--gold)}
.trade-bar a{color:var(--sky);margin-left:auto;white-space:nowrap}
.trade-bar option{background:var(--night)}
.wagons{position:absolute;inset:0;pointer-events:none}
.wagons button{position:absolute;transform:translate(-15px,-15px);display:flex;padding:0;gap:4px;pointer-events:auto;z-index:3;white-space:nowrap}
.wagons svg{width:30px;height:30px;color:#122029;background:#ffe09f;border:2px solid #fff3cd;box-shadow:0 2px 6px #0009;border-radius:8px;padding:3px}
.wagons span{background:#10212bef;color:white;padding:4px 7px;border-radius:3px;font-size:12px}
.wagons button:before{content:"";position:absolute;left:12px;top:0;width:8px;height:8px;border-top:3px solid #15232a;border-right:3px solid #15232a;background:#fff1b2;transform-origin:3px 15px;transform:rotate(calc(var(--heading) + 90deg)) translateY(-5px) rotate(-45deg);pointer-events:none}
.wagons button.west:before{left:auto;right:11px}
.wagons button.active,.wagons button:hover,.wagons button:focus-visible{z-index:5}
.wagons button.active svg{box-shadow:0 0 0 3px #c7f7ff}
.wagons button.west{flex-direction:row-reverse;transform:translate(calc(-100% + 15px),-15px)}
.wagons button.compact:not(:hover,:focus-visible,.active) span{display:none}
@container(max-width:650px){
 .trade-bar{font-size:11px;gap:3px;padding:0 4px 4px}
 .trade-bar select{max-width:none;font-size:12px;padding-inline:4px}
 .trade-bar:has(select:last-of-type:not([hidden])) .freight-state{display:none}
 .wagons span{font-size:11px;padding:3px 5px}
 .viewport:has(.wagons:not([hidden]) button:not([hidden])) .map-pin:not(:hover,:focus-visible,.active) span{display:none}
 .overlays{display:grid;grid-template-columns:repeat(3,1fr);gap:2px}
 .overlays button{flex-direction:row;min-height:30px}
 .overlays button svg{display:block}
}
@media(max-width:830px){
 explorer-map:not(.expanded) .chart:has(.trade-bar:not([hidden])){height:clamp(450px,58svh,560px)}
}
`;

export const tradeClient=String.raw`
function mapTrade(q,data,state,project,fit,draw,view){
  const bar=q('.trade-bar'),select=bar.querySelector('select'),loads=bar.querySelector('select:last-of-type');
  const status=bar.querySelector('.freight-state'),holder=q('.wagons');
  if(!data)return {update:()=>0,paint(){},dispose(){}};
  const {markets,routes,survey}=data;
  const key=i=>{
    const {a,b}=routes[i],m=markets[a],n=markets[b];
    return [m.layer,m.x,m.z,n.x,n.z].join(',');
  };
  const runs=data.runs.map(([route,xy])=>{
    const path=new Path2D(),along=[0];
    path.moveTo(xy[0]+.5,xy[1]+.5);
    for(let i=2;i<xy.length;i+=2){
      path.lineTo(xy[i]+.5,xy[i+1]+.5);
      along.push(along.at(-1)+Math.hypot(xy[i]-xy[i-2],xy[i+1]-xy[i-1]));
    }
    const r=routes[route];
    return {route,r,layer:markets[r.a].layer,path,xy,along};
  });
  const title=id=>id.replaceAll('_',' ').replace(/(^| )[a-z]/g,s=>s.toUpperCase());
  const names=(r,forward)=>markets[forward?r.a:r.b].name+' → '+markets[forward?r.b:r.a].name;
  const menu=(name,value)=>new Option(name,String(value));
  const items=new Map(),reduced=matchMedia('(prefers-reduced-motion: reduce)');
  let disposed=false,timer,expires,anim,stamp=0,linked=null,active=[],layer;
  function point(run,t){
    const {along,xy}=run,want=t*along.at(-1);
    let lo=1,hi=along.length-1;
    while(lo<hi){
      const mid=(lo+hi)>>1;
      if(along[mid]<want)lo=mid+1;else hi=mid;
    }
    const i=2*lo,k=(want-along[lo-1])/(along[lo]-along[lo-1]);
    return [xy[i-2]+k*(xy[i]-xy[i-2])+.5,xy[i-1]+k*(xy[i+1]-xy[i-1])+.5];
  }
  function position(c,now){
    const k=reduced.matches?1:Math.min(1,Math.max(0,(now-c.start)/c.duration));
    return c.prev+k*(c.to-c.prev);
  }
  function move(){
    cancelAnimationFrame(anim);
    if(disposed||bar.hidden||document.hidden)return;
    const now=performance.now(),busy=[];
    let moving=false;
    for(const c of items.values()){
      const pin=c.pin;
      pin.hidden=c.run.layer!==state.layer;
      if(pin.hidden)continue;
      const t=position(c,now),[x,z]=project(...point(c.run,t));
      moving||=t!==c.to&&now<c.start+c.duration&&!reduced.matches;
      pin.hidden=x<0||z<0||x>view.clientWidth||z>view.clientHeight;
      if(pin.hidden)continue;
      pin.style.left=x+'px';pin.style.top=z+'px';
      const west=x>view.clientWidth/2;
      pin.classList.toggle('west',west);
      const [aheadX,aheadZ]=point(c.run,Math.max(0,Math.min(1,t+(c.forward ? .001 : -.001))));
      const [ax,az]=project(aheadX,aheadZ);
      pin.style.setProperty('--heading',Math.atan2(az-z,ax-x)+'rad');
      pin.classList.toggle('active',loads.value===c.id);
      pin.classList.toggle('compact',busy.some(([a,b])=>Math.abs(x-a)<155&&Math.abs(z-b)<32));
      busy.push([x,z]);
    }
    if(moving)anim=requestAnimationFrame(move);
  }
  function refresh(){
    const chosen=loads.value;
    const here=[...items.values()].filter(c=>c.run.layer===state.layer);
    const labels=here.map(c=>menu(c.text+' · '+c.trip,c.id));
    loads.replaceChildren(menu(here.length+' Caravan'+(here.length===1?'':'s'),''),...labels);
    if(here.some(c=>c.id===chosen))loads.value=chosen;
    loads.hidden=!here.length;
    status.textContent=linked===null?'Awaiting report':!linked?'Trade feed offline':here.length?'In transit':'No visible caravans';
    move();
  }
  function clear(){
    linked=null;items.clear();holder.replaceChildren();refresh();
  }
  function accept(frame,delay){
    if(disposed||frame.survey!==survey||frame.observed<=stamp||frame.age*1000+delay>=12000)return;
    const now=performance.now(),seen=new Set();
    for(const [id,index,t,forward,good,count] of frame.carts){
      const run=runs[index];
      if(!run)continue;
      let c=items.get(id);
      if(!c){
        const pin=document.createElement('button');
        pin.append(q('[data-cart] svg').cloneNode(true),document.createElement('span'));
        pin.onpointerdown=e=>e.stopPropagation();
        pin.onclick=()=>{loads.value=id;loads.onchange()};
        c={id,pin};items.set(id,c);holder.append(pin);
      }
      // Never extrapolate or join two runs across fog, a time skip or an expired feed.
      const smooth=c.run===run&&c.forward===forward&&frame.observed-stamp<=6;
      const prev=smooth?position(c,now):t;
      const text=count.toLocaleString('en-US',{maximumFractionDigits:3})+' × '+title(good);
      const trip=names(run.r,forward);
      Object.assign(c,{run,forward,text,trip,prev,to:t,start:now,duration:Math.min(4000,(frame.observed-stamp)*1000)});
      c.pin.lastChild.textContent=text;
      c.pin.title=text+' · '+trip;
      c.pin.setAttribute('aria-label',c.pin.title);
      seen.add(id);
    }
    for(const [id,c] of items)if(!seen.has(id)){c.pin.remove();items.delete(id)}
    stamp=frame.observed;linked=frame.linked;
    clearTimeout(expires);expires=setTimeout(clear,Math.max(0,12000-frame.age*1000-delay));
    refresh();
  }
  async function poll(){
    if(disposed)return;
    if(!document.hidden&&!bar.hidden){
      try{
        const start=performance.now();
        const res=await fetch('/world/caravans?survey='+survey,{signal:AbortSignal.timeout(5000)});
        if(!disposed&&res.status===200)accept(await res.json(),performance.now()-start);
      }catch{} // A stalled feed still expires independently of polling.
    }
    if(!disposed)timer=setTimeout(poll,2000);
  }
  function focus(index){
    const boxes=[];
    for(const r of active)if(r.route===index){
      for(let i=0;i<r.xy.length;i+=2)boxes.push([r.xy[i],r.xy[i+1],r.xy[i]+1,r.xy[i+1]+1]);
    }
    state.auto=false;fit(boxes);view.focus({preventScroll:true});draw();
  }
  select.onchange=()=>{
    state.tradeRoute=select.value===''?null:key(+select.value);
    loads.value='';
    if(select.value!=='')focus(+select.value);else draw();
  };
  loads.onchange=()=>{
    const c=items.get(loads.value);
    if(!c){move();return}
    select.value=String(c.run.route);
    state.tradeRoute=key(c.run.route);
    focus(c.run.route);
  };
  function update(){
    active=state.era?[]:runs.filter(r=>r.layer===state.layer);
    bar.hidden=!active.length||state.off.includes('Trade');
    holder.hidden=bar.hidden;
    const indices=[...new Set(active.map(r=>r.route))];
    if(layer!==state.layer||select.options.length!==indices.length+1){
      layer=state.layer;
      select.replaceChildren(menu('Routes · '+indices.length,''),...indices.map(i=>{
        const r=routes[i];
        return menu(title(r.kind)+' · '+names(r,true).replace(' → ',' ↔ ')+' · '+r.length+' blocks',i);
      }));
    }
    select.value=String(indices.find(i=>key(i)===state.tradeRoute)??'');
    refresh();
    return indices.length;
  }
  function paint(ctx,ox,oz){
    if(bar.hidden)return;
    ctx.save();ctx.translate(ox,oz);ctx.scale(state.scale,state.scale);
    ctx.lineJoin='round';ctx.lineCap='round';
    for(const {path,route,r} of active){
      const unit=1/state.scale,chosen=select.value===String(route);
      ctx.globalAlpha=select.value===''||chosen?1:.5;
      ctx.setLineDash([]);ctx.strokeStyle='#1c1714';ctx.lineWidth=(chosen?7:5)*unit;ctx.stroke(path);
      ctx.strokeStyle=chosen?'#ffffff':r.sea||r.kind==='river'?'#75e5ff':'#ffbd5c';
      if(r.kind==='trail'||r.sea)ctx.setLineDash([5*unit,5*unit]);
      ctx.lineWidth=(chosen?4:2.6)*unit;ctx.stroke(path);
    }
    ctx.restore();move();
  }
  timer=setTimeout(poll,0);
  return {update,paint,dispose(){disposed=true;clearTimeout(timer);clearTimeout(expires);cancelAnimationFrame(anim)}};
}
`;
