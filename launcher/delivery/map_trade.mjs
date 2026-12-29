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

// Shared with the browser Observatory. Derive names only from the public layer's pins.
// Tile centres locate already visible chunks, never the settlement's private position.
export function marketLocations(report,globe){
  const {atlas,sites,economy}=report;
  const locations=economy.markets.map(({layer,tile,site})=>{
    const map=atlas.layers?.[layer]??atlas;
    const [x,z]=map.tiles[tile];
    const area=globe[layer].name+" · "+x/16+", "+z/16;
    const coordinates=globe[layer].name+" · X "+(x+8)+" · Z "+(z+8);
    let linked,local,near;
    for(const [index,px,pz] of map.pins){
      const pin=sites[index];
      if(!pin?.name)continue;
      const village=pin.kind==="Village";
      if(village&&index===site)linked=pin.name;
      const distance=Math.hypot(px-x-8,pz-z-8);
      const candidate={name:pin.name,distance};
      const closer=other=>!other||distance<other.distance||(distance===other.distance&&pin.name<other.name);
      if(village&&px>=x&&px<x+16&&pz>=z&&pz<z+16&&closer(local))local=candidate;
      if(distance<=96&&!["Region","Land"].includes(pin.kind)&&closer(near))near=candidate;
    }
    const name=linked??local?.name??(near?"Near "+near.name:coordinates);
    const previous=linked?linked+" · "+area:area;
    return {layer,x,z,name,coordinates,previous};
  });
  const counts=new Map();
  for(const {name} of locations)counts.set(name,(counts.get(name)??0)+1);
  for(const m of locations)if(counts.get(m.name)>1)m.name+=" · "+m.coordinates;
  return locations;
}

// Only the data needed for the overlay, without duplicating the price history.
export function tradeData(s,globe){
  if(!s.trade)return null;
  const markets=marketLocations(s,globe).map(({layer,x,z,name})=>({layer,x,z,name}));
  return {...s.trade,markets,routes:s.economy.routes.map(({a,b,kind,sea,length,capacity})=>
    ({a,b,kind:sea&&kind==="river"?"sea lane":kind,length,capacity}))};
}

// Small map symbols for the Commons commodities. Keep the subjects consistent with
// Legends' roads/goods.json. Extra data packs get a parcel and a visible name.
const freight={
  grain:["#ffcf59","M3 18 16 5M7 14Q1 13 3 8Q8 9 7 14M11 10Q5 9 7 4Q12 5 11 10M7 14Q12 13 13 17Q8 19 7 14M11 10Q16 9 17 13Q12 15 11 10M14 7Q12 2 18 2Q19 7 14 7"],
  produce:["#ff9047","M3 17Q6 1 13 7Q19 14 3 17Z","M14 6 18 2M13 5V2M15 7H18","#93dc88"],
  meat:["#ff9484","M3 16C-1 10 9 0 15 3S19 13 14 14 6 20 3 16Z","M10 7a2 2 0 1 0 4 0 2 2 0 1 0-4 0"],
  fish:["#8ce3fa","M2 10Q7 1 14 9L18 5V15L14 11Q7 19 2 10Z","M7 9v1M10 8v4"],
  meals:["#edab55","M2 13C3 7 11 0 16 4S16 14 9 17Q1 20 2 13Z","M6 8l3 3m0-6 3 3m0-5 3 3"],
  drink:["#ffb657","M3 4H14V17H3Z","M14 7H18V13H14M4 7H13M7 10V14M10 10V14"],
  wool:["#fff5dd","M5 16Q0 15 3 10Q0 5 6 5Q10 0 14 5Q20 5 17 10Q20 16 14 16Q10 20 5 16Z","M7 9q4-5 6 0t-5 4"],
  timber:["#e3aa65","M2 11 12 2 18 5V10L8 18 2 16Z","M2 11 8 13 18 5M8 13V18M5 8 10 10 15 6"],
  stone:["#c4cdd2","M2 12 5 5 12 3 18 10 16 16 6 17Z","M2 12 9 10 12 3M9 10 16 16"],
  ore:["#f3b28c","M2 12 5 8 10 10 11 15 6 18 2 16ZM8 7 11 2 16 3 18 8 14 11 11 8Z","M3 12 7 13 9 11M7 13 6 17M10 6 14 7 16 4M14 7V10"],
  ingots:["#dce8f5","M2 12 11 4 16 5 18 10 9 17 2 15Z","M2 12 8 13 16 5M8 13 9 17"],
  cloth:["#f3e4ed","M2 5 11 3 18 6 16 16 9 14 3 17Z","M11 4 9 14M4 13 8 11M12 11 16 12"],
  glass:["#83def4","M3 4H17V17H3Z","M5 10 10 5M7 13 13 7M13 15 15 13"],
  fuel:["#97a5b8","M2 10 7 4 14 3 18 9 14 16 6 17Z","M3 10 9 8 14 4M9 8 13 12 17 9M13 12 7 16"],
  tools:["#c9dce5","M3 16 12 7 14 9 5 18ZM6 6 10 2 18 10 14 14Z"],
  furniture:["#e7aa78","M4 2H8V11H17V18H14V14H7V18H4Z"],
  create_parts:["#ffbd68","M8 2H12L13 5 17 5 18 9 16 11 17 15 13 17 10 15 7 18 3 15 4 12 2 9 4 5 7 6Z","M7 10a3 3 0 1 0 6 0 3 3 0 1 0-6 0"],
  armor_parts:["#b4cbe4","M2 4 7 2Q10 9 13 2L18 4 15 10V17H5V10Z","M6 12H14M10 7V11"],
  blade_parts:["#d4e4ed","M3 13 6 16 17 6 18 2 13 3Z","M7 13 15 5"],
  arrow_parts:["#f7dfbf","M9 4 18 2 16 11 13 8 5 17 3 15 11 7Z"],
  flasks:["#86daf7","M7 2H13V5H12V8Q22 17 12 18H8Q-2 17 8 8V5H7Z","M5 12H15M8 5H12"],
  paper:["#f6eed8","M4 2H12L16 6V18H4Z","M12 3V7H16M7 10H13M7 13H11"],
  deeds:["#f5ce92","M3 3H16V15H3Z","M6 6H12M6 9H9M12 14V18M10 12a3 3 0 1 0 6 0 3 3 0 1 0-6 0"],
  resonance_goods:["#d7aeff","M3 9 6 5 8 11 10 2 14 5 13 12 17 8 18 13 12 18 5 16Z"],
  salt:["#f6f9ff","M1 16 7 6 11 9 14 5 19 16Z","M5 14 8 11M13 10 15 13"],
  hides:["#efa675","M3 5 6 2Q10 7 14 2L17 5Q12 10 17 15L14 18Q10 13 6 18L3 15Q8 10 3 5Z"],
  gems:["#78ead5","M2 8 6 3H14L18 8 10 18Z","M2 8H18M10 18 7 8 10 3 13 8 10 18"],
  dyes:["#fc84bd","M10 2Q2 11 5 15Q10 21 15 15Q18 11 10 2Z","M8 11Q7 14 10 15"],
  books:["#df8a65","M3 5 13 2 17 5V17H5L3 15Z","M4 6H16M7 7V16M10 10H14"],
  abyssal_goods:["#91beff","M2 12Q1 3 10 3T18 12L11 17H9Z","M5 8 9 15M10 6V15M15 8 11 15"],
  grove_goods:["#98e883","M4 15Q-1 5 17 2Q19 19 4 15Z","M2 18 13 7M8 12V8"],
  stores:["#ffcf83","M4 4H16L18 10 16 17H4L2 10Z","M4 7H16M4 14H16M8 4V17M12 4V17"],
  parcel:["#efca93","M2 6 10 2 18 6V14L10 18 2 14Z","M2 6 10 10 18 6M10 10V18M6 4 14 8V12"]
};
function cargoSymbol([id,[color,shape,detail,accent]]){
  return `<svg data-good="${id}" aria-hidden="true" viewBox="0 0 20 20" fill="${color}" stroke-linejoin="round" stroke-linecap="round">
    <path d="${shape}" stroke="${color}" stroke-width="1.4"/>
    ${detail?`<path d="${detail}" fill="none" stroke="${accent??"#182630"}" stroke-width="1.6"/>`:""}
  </svg>`;
}

export const tradeBar=`<div class="trade-bar" hidden>
  <select aria-label="Locate trade route"></select><span class="freight-state"></span>
  <select aria-label="Locate caravan" hidden></select><a href="/economy?view=routes">Prices ↗</a>
  <div hidden>${Object.entries(freight).map(cargoSymbol).join("")}
    <svg data-heading aria-hidden="true" viewBox="0 0 20 20">
      <path d="M2 2 18 10 2 18 5 10Z" fill="#ffcd53" stroke="#10212b" stroke-width="2.5" stroke-linejoin="round"/>
      <path d="M5 5 15 10 7 10Z" fill="#fff6cd"/>
    </svg>
  </div>
</div>`;

export const tradeStyle=`
.trade-bar{display:flex;align-items:center;gap:7px;padding:1px 8px 7px;font-size:12px;color:var(--dim)}
.trade-bar select{flex:1;max-width:42%;min-width:0;height:34px;color:var(--fg)}
.trade-bar select:first-child{color:var(--gold)}
.trade-bar a{color:var(--sky);margin-left:auto;white-space:nowrap}
.trade-bar option{background:var(--night)}
.wagons{position:absolute;inset:0;pointer-events:none}
.wagons button{position:absolute;transform:translate(-50%,-50%);display:flex;padding:0;width:30px;height:30px;min-height:0;pointer-events:auto;z-index:3;white-space:nowrap;border-radius:50%}
.wagons .cart{width:30px;height:30px;color:#122029;background:#ffe09f;border:2px solid #14232d;box-shadow:0 2px 5px #0008,inset 0 0 0 1px #fff3cd;border-radius:50%;padding:3px}
.wagons [data-heading]{position:absolute;left:5px;top:5px;width:20px;height:20px;transform:rotate(var(--heading)) translateX(24px);pointer-events:none;filter:drop-shadow(0 1px 1px #0007)}
.wagons .cargo{position:absolute;left:calc(100% + var(--gap));display:flex;align-items:center;gap:4px;padding:3px 7px 3px 5px;background:#10212bfa;color:white;border-radius:5px;box-shadow:0 1px 3px #0006;font-size:13px;font-weight:700}
.wagons .west .cargo{left:auto;right:calc(100% + var(--gap))}
.wagons [data-good]{width:19px;height:19px}
.wagons .cargo small{max-width:var(--room);overflow:hidden;text-overflow:ellipsis;font-size:12px;font-weight:600}
.wagons button:is(.active,:hover,:focus-visible){z-index:5}
.wagons button.active .cart{box-shadow:0 0 0 3px #c7f7ff}
.wagons button:not(:hover,:focus-visible,.active) .cargo:not(.unlisted) small,
.wagons button.compact:not(:hover,:focus-visible,.active) .cargo{display:none}
@container(max-width:650px){
 .trade-bar{font-size:11px;gap:3px;padding:0 4px 4px}
 .trade-bar select{max-width:none;font-size:12px;padding-inline:4px}
 .trade-bar:has(select:last-of-type:not([hidden])) .freight-state{display:none}
 .viewport:has(.wagons:not([hidden]) button:not([hidden])) .map-pin:not(:hover,:focus-visible,.active) span{display:none}
}
@media(max-width:830px){
 explorer-map:not(.expanded) .chart:has(.trade-bar:not([hidden])){height:clamp(450px,58svh,560px)}
}
`;

export const tradeClient=String.raw`
// The economy keeps the remainder after route losses. CaravanRoads.traveler
// loads only whole pieces, and a sub-unit balance has no physical stack.
function cargoLabel(count,name){
  const quantity=count<.001?'<0.001':count.toLocaleString('en-US',{maximumFractionDigits:3,roundingMode:'trunc'});
  if(Number.isInteger(count))return {quantity,text:quantity+' × '+name};
  const pieces=Math.floor(count);
  const stack=pieces===0?'no whole items':pieces===1?'1 whole item':pieces.toLocaleString('en-US')+' whole items';
  return {quantity,text:name+' · '+quantity+' trade units · '+stack};
}

// At a bend use the outgoing segment. At the very end retain the arrival bearing.
function cartPose({along,xy},t,forward){
  const want=t*along.at(-1);
  let lo=1,hi=along.length-1;
  while(lo<hi){
    const mid=(lo+hi)>>1;
    if(along[mid]<want||(forward&&along[mid]===want))lo=mid+1;else hi=mid;
  }
  const i=2*lo,k=(want-along[lo-1])/(along[lo]-along[lo-1]);
  const dx=xy[i]-xy[i-2],dz=xy[i+1]-xy[i-1],sign=forward?1:-1;
  return {x:xy[i-2]+k*dx+.5,z:xy[i-1]+k*dz+.5,heading:Math.atan2(sign*dz,sign*dx)};
}

function mapTrade(q,data,state,project,fit,draw,view){
  const bar=q('.trade-bar'),select=bar.querySelector('select'),loads=bar.querySelector('select:last-of-type');
  const status=bar.querySelector('.freight-state'),holder=q('.wagons');
  if(!data)return {update:()=>0,count:()=>0,bounds:()=>[],paint(){},dispose(){}};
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
  const symbols=new Map([...bar.querySelectorAll('[data-good]')].map(el=>[el.dataset.good,el]));
  symbols.set('iron_ore',symbols.get('ore'));
  function makePin(id){
    const pin=document.createElement('button'),cart=q('[data-cart] svg').cloneNode(true);
    cart.classList.add('cart');
    const badge=document.createElement('span');
    badge.className='cargo';
    pin.type='button';
    pin.append(cart,q('[data-heading]').cloneNode(true),badge);
    pin.onpointerdown=e=>e.stopPropagation();
    pin.onfocus=pin.onblur=()=>move();
    pin.onclick=()=>{loads.value=id;loads.onchange()};
    holder.append(pin);
    return {id,pin,badge};
  }
  function showCargo(c,good,count){
    if(c.good===good&&c.count===count)return;
    const name=title(good),{quantity,text}=cargoLabel(count,name);
    const symbol=symbols.get(good),label=document.createElement('small');
    label.textContent=name;
    c.badge.classList.toggle('unlisted',!symbol);
    c.badge.replaceChildren((symbol??symbols.get('parcel')).cloneNode(true),quantity,label);
    Object.assign(c,{good,count,text,width:39+quantity.length*9,extra:Math.min(120,name.length*8+5),unlisted:!symbol});
  }
  function position(c,now){
    const k=reduced.matches?1:Math.min(1,Math.max(0,(now-c.start)/c.duration));
    return c.prev+k*(c.to-c.prev);
  }
  function move(){
    cancelAnimationFrame(anim);
    if(disposed||bar.hidden||document.hidden)return;
    const now=performance.now(),busy=[],visible=[];
    const width=view.clientWidth,height=view.clientHeight;
    let moving=false;
    for(const c of items.values()){
      const pin=c.pin;
      pin.hidden=c.run.layer!==state.layer;
      if(pin.hidden)continue;
      const t=position(c,now),pose=cartPose(c.run,t,c.forward),[x,z]=project(pose.x,pose.z);
      moving||=t!==c.to&&now<c.start+c.duration&&!reduced.matches;
      pin.hidden=x<0||z<0||x>width||z>height;
      if(pin.hidden)continue;
      pin.style.left=x+'px';pin.style.top=z+'px';
      pin.style.setProperty('--heading',pose.heading+'rad');
      pin.classList.toggle('active',loads.value===c.id);
      visible.push({c,x,z,dx:Math.cos(pose.heading)});
      busy.push([x-34,x+34,z,c]);
    }
    // Reserve the wagons and their arrows before placing any inventory.
    for(const {c,x,z,dx} of visible){
      const {pin}=c,preferred=Math.abs(dx)<.35?(x>width/2?-1:1):dx>0?-1:1;
      const expanded=c.unlisted||pin.classList.contains('active')||pin.matches(':focus-visible');
      const extra=expanded?c.extra:0;
      const options=[preferred,-preferred].map(side=>{
        const gap=side*dx>.35?21:3,start=x+side*(15+gap);
        const room=(side>0?width-(z<225?58:4)-start:start-(z<86?63:4))-c.width;
        const end=start+side*(c.width+Math.min(extra,Math.max(0,room))),l=Math.min(start,end),r=Math.max(start,end);
        const fits=room>=0&&!busy.some(([a,b,h,owner])=>owner!==c&&Math.abs(h-z)<32&&l<b&&r>a);
        return {side,gap,room,l,r,fits};
      });
      const choice=options.find(o=>o.fits&&o.room>=extra)
        ??options.reduce((a,b)=>a.fits!==b.fits?(a.fits?a:b):a.room>b.room?a:b);
      pin.classList.toggle('west',choice.side<0);
      pin.classList.toggle('compact',!choice.fits);
      pin.style.setProperty('--gap',choice.gap+'px');
      pin.style.setProperty('--room',Math.max(0,Math.min(120,choice.room))+'px');
      if(choice.fits)busy.push([choice.l,choice.r,z]);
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
      if(!c){c=makePin(id);items.set(id,c)}
      // Never extrapolate or join two runs across fog, a time skip or an expired feed.
      const smooth=c.run===run&&c.forward===forward&&frame.observed-stamp<=6;
      const prev=smooth?position(c,now):t;
      showCargo(c,good,count);
      const trip=names(run.r,forward);
      Object.assign(c,{run,forward,trip,prev,to:t,start:now,duration:Math.min(4000,(frame.observed-stamp)*1000)});
      c.pin.title=c.text+' · '+trip;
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
      ctx.globalAlpha=(state.opacity?.Trade??1)*(select.value===''||chosen?1:.5);
      ctx.setLineDash([]);ctx.strokeStyle='#1c1714';ctx.lineWidth=(chosen?7:5)*unit;ctx.stroke(path);
      ctx.strokeStyle=chosen?'#ffffff':r.sea||r.kind==='river'?'#75e5ff':'#ffbd5c';
      if(r.kind==='trail'||r.sea)ctx.setLineDash([5*unit,5*unit]);
      ctx.lineWidth=(chosen?4:2.6)*unit;ctx.stroke(path);
    }
    ctx.restore();move();
  }
  timer=setTimeout(poll,0);
  function bounds(){
    return active.map(({xy})=>{
      let x=Infinity,z=Infinity,r=-Infinity,b=-Infinity;
      for(let i=0;i<xy.length;i+=2){
        x=Math.min(x,xy[i]);z=Math.min(z,xy[i+1]);r=Math.max(r,xy[i]);b=Math.max(b,xy[i+1]);
      }
      return [x,z,r,b];
    });
  }
  return {update,paint,bounds,count:()=>new Set(active.map(r=>r.route)).size,dispose(){disposed=true;clearTimeout(timer);clearTimeout(expires);cancelAnimationFrame(anim)}};
}
`;
