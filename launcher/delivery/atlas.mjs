// The browser receives sparse, already masked tiles. '.' never paints a pixel.
const glyphs={
  zoomIn:"M4 12h16M12 4v16",zoomOut:"M4 12h16",fit:"M4 9V4h5m6 0h5v5m0 6v5h-5m-6 0H4v-5M9 12h6m-3-3v6",
  expand:"M4 10V4h6m4 0h6v6m0 4v6h-6m-4 0H4v-6",
  mountain:"M2 19 9 5l4 8 3-6 6 12ZM6 11l3 2 2-3",
  map:"M2 5l7-3 6 3 7-3v17l-7 3-6-3-7 3ZM9 2v17m6-14v17",
  flag:"M5 22V3m0 1c5-5 9 4 15 0v10c-6 4-10-5-15 0",home:"M3 10l9-7 9 7v11H3ZM9 21v-8h6v8",
  water:"M2 8q3-4 7 0t7 0q3-4 6 0M2 15q3-4 7 0t7 0q3-4 6 0",
  locate:"M12 2v4m0 12v4M2 12h4m12 0h4M4 12a8 8 0 1 0 16 0 8 8 0 1 0-16 0M11 12h2"
};
function icon(k){
  return `<svg aria-hidden="true" width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" stroke-linecap="round"><path d="${glyphs[k]}"/></svg>`;
}
function pinIcon(kind){
  if(["Land","Region","Peak"].includes(kind)) return icon("mountain");
  if(["River","Lake","Sea"].includes(kind)) return icon("water");
  return icon(kind==="Village"?"home":"flag");
}
function control(action,title){
  return `<button type="button" data-cmd="${action}" aria-label="${title}" title="${title}">${icon(action)}</button>`;
}
export function atlas(s){
  const {pins,tiles,limited}=s.atlas??{pins:[],tiles:[]};
  const choices=pins.map(([i,x,z])=>{
    const r=s.sites[i];
    return `<button type="button" class="destination" data-site="${i}" data-x="${x}" data-z="${z}">
      ${pinIcon(r.kind)}<span><b>${r.name}</b><small>${r.kind} · Day ${r.day}</small></span>${icon("locate")}</button>`;
  }).join("");
  return `<section class="world-map" aria-labelledby="map-title" id="atlas">
    <h2 id="map-title">${icon("map")}World map<span>Overworld</span></h2>
    <explorer-map>
      <template>${JSON.stringify(tiles)}</template>
      <div class="viewport" aria-label="Overworld. Arrow keys pan, plus and minus zoom, Home fits the map." tabindex="0">
        <svg class="mist" aria-hidden="true" width="100%" height="100%">
          <filter id="clouds" x="0" y="0" width="100%" height="100%" color-interpolation-filters="sRGB">
            <feTurbulence type="fractalNoise" baseFrequency=".008 .014" numOctaves="4" seed="31"/>
            <feColorMatrix type="matrix" values="0 0 0 0 .48 0 0 0 0 .67 0 0 0 0 .76 1.5 0 0 0 -.54"/>
          </filter><rect width="100%" height="100%" filter="url(#clouds)"/>
        </svg>
        <canvas aria-hidden="true"></canvas><div class="pins"></div>
        <div class="north" aria-hidden="true">N<svg viewBox="0 0 44 52"><path fill="#ffcf88" d="M22 2 9 42 22 34Z"/><path fill="#aa793e" d="M22 2 35 42 22 34Z"/><circle cx="22" cy="26" r="19" fill="none" stroke="#f6cb83" stroke-opacity=".55"/></svg></div>
        <div class="tools">${control("zoomIn","Zoom in")}${control("zoomOut","Zoom out")}${control("fit","Show all discoveries")}${control("expand","Expand map")}</div>
        <div class="ruler"><span></span><i></i></div>
        <div class="fogkey"><i></i>Unexplored</div>
        ${!s.atlas?'<p class="unknown">Waiting for the first map report from the server.</p>':tiles.length||pins.length?"":'<p class="unknown">The terrain will appear as players explore.</p>'}
      </div>
      <div class="directory"><h3>Places <span>${pins.length}</span></h3>
        <div class="destinations">${choices||'<p>Discovered places will appear here when their positions are known.</p>'}</div>
        <div class="readout" aria-live="polite"></div>
      </div>
    </explorer-map>
    <p class="caption">Only visited chunks and inked atlas terrain are visible. A discovered place can have its centre in the fog.${limited?" Some terrain is outside this report’s display limit.":""}</p>
  </section>`;
}

export const atlasStyle=`
.world-map{margin-top:30px}
[data-jump]{min-height:0;text-align:left;color:var(--sky);padding:0;line-height:inherit;font:inherit}
.map-pin,.map-pin:hover{line-height:1.35}

.world-map h2 span,.directory h3 span{font-size:12px;font-weight:600;color:var(--sky);background:#193544;border-radius:4px;padding:3px 8px;letter-spacing:.03em}
explorer-map{display:grid;grid-template-columns:minmax(0,1fr) minmax(245px,26%);margin-top:15px;border:1px solid #334b5d;border-radius:10px;overflow:hidden;background:#0e1e2c}
.viewport{height:432px;position:relative;isolation:isolate;overflow:hidden;touch-action:none;cursor:grab;user-select:none;background:radial-gradient(ellipse at 57% 34%,#243f50,#112636 78%);color:#f6d498}
.viewport:focus-visible{outline-offset:-3px}
.viewport:active{cursor:grabbing}
.viewport canvas,.mist,.pins{position:absolute;inset:0;width:100%;height:100%;pointer-events:none}
.mist{opacity:.48}
.directory{display:flex;min-width:0;flex-direction:column;border-left:1px solid #334b5d;max-height:432px}
.directory h3{margin:0;font-size:14px;font-weight:650;padding:15px 18px;display:flex;align-items:center;justify-content:space-between;border-bottom:1px solid var(--rule)}
.destinations{overflow:auto;scrollbar-color:#465b69 transparent}
.destination{border-radius:0;display:flex;gap:12px;align-items:center;width:100%;text-align:left;padding:13px 16px;border-block-end:1px solid #273946;line-height:1.45}
.destination svg:first-child{color:var(--gold)}
.destination svg:last-child{margin-left:auto;width:16px}
.destination b{display:block;font-size:14px;overflow-wrap:anywhere}
.destination small{font-weight:450}
.destination:hover,.destination.active{background:#1c3647;text-decoration:none;box-shadow:inset 3px 0 var(--gold);color:var(--gold)}
.destination:focus-visible{outline-offset:-3px}
.destinations p,.readout{font-size:13px;color:var(--dim);padding:14px 16px}
.readout{margin-top:auto;background:#0a1723;border-top:1px solid var(--rule);font-variant-numeric:tabular-nums}
.readout b{display:block;color:var(--gold);margin-bottom:3px}
.north,.tools,.fogkey,.ruler{position:absolute;z-index:4}
.north{top:14px;left:16px;width:42px;text-align:center;font:bold 13px Georgia,serif;pointer-events:none}
.north svg{width:42px;display:block}
.tools{top:15px;right:14px;display:grid;gap:3px}
.tools button{display:grid;place-items:center;color:#eff7f9;background:#071723eb;border:1px solid #49606e;min-width:40px;min-height:40px;padding:0}
.tools button:hover{background:#213c4e;color:var(--gold)}
.tools button:last-child{margin-top:6px}
.ruler,.fogkey{bottom:14px;font:600 12px/1.5 system-ui;color:#e6edf0;background:#0c1c28df;border-radius:4px;padding:5px 9px;pointer-events:none}
.ruler{left:14px;text-align:center}
.ruler i{display:block;border:1px solid;border-top:none;height:5px;opacity:1;background:none}
.fogkey{right:14px;display:flex;align-items:center;gap:7px}
.fogkey i{width:12px;height:12px;border:1px solid #b6d3db;background:repeating-linear-gradient(135deg,#496778 0 2px,#163342 2px 4px);opacity:.9}
.map-pin{position:absolute;display:flex;align-items:center;pointer-events:auto;gap:6px;color:#fff;transform:translate(-16px,-33px);padding:0;z-index:1}
.map-pin svg{width:32px;height:32px;padding:5px;color:#142535;background:#ffce85;border:2px solid #ffeaac;border-radius:50%;box-shadow:0 2px 9px #000a}
.map-pin:before{content:"";position:absolute;top:30px;left:11px;border:5px solid transparent;border-top:7px solid #ffda97}
.map-pin span{background:#071824ed;border-radius:4px;padding:4px 8px;font-size:13px;white-space:nowrap;max-width:160px;overflow:hidden;text-overflow:ellipsis}
.map-pin.flip{flex-direction:row-reverse;transform:translate(calc(-100% + 16px),-33px)}
.map-pin.flip:before{right:11px;left:auto}
.map-pin.active,.map-pin:hover,.map-pin:focus-visible{z-index:3}
.map-pin.active svg,.map-pin:hover svg{background:#9af4ff;border-color:white;box-shadow:0 0 0 5px #9af4ff49,0 3px 12px #0009}
.map-pin.distant svg{border-style:dashed;background:#182f40;color:#ffe8af}
.map-pin.distant:before{display:none}
.map-pin.active span{color:#acf6ff}
.map-pin[hidden],.map-pin.small:not(:hover):not(:focus-visible):not(.active) span{display:none}
.unknown{position:absolute;top:45%;width:100%;text-align:center;color:#dee7ed;padding:0 65px;pointer-events:none}
explorer-map.expanded{position:fixed;inset:10px;z-index:99;margin:0;box-shadow:0 0 0 20px #050e17}
.expanded .viewport{height:100%}
.expanded .directory{max-height:calc(100dvh - 22px)}
body:has(.expanded){overflow:hidden}
@media(max-width:740px){
  explorer-map{grid-template-columns:1fr}
  .viewport{height:338px}
  .directory{max-height:226px;border-left:none;border-top:1px solid #334b5d}
  .directory h3{padding:8px 14px}
  .destination{padding:9px 14px}
  .readout{padding:9px 14px}
  .readout b{display:inline;margin-right:10px}
  explorer-map.expanded{grid-template-rows:minmax(0,1fr) auto}
  .expanded .directory{max-height:30dvh}
  .north{top:10px;left:8px;transform:scale(.85)}
  .tools{right:8px;top:8px}
  .map-pin span{max-width:116px}
  .fogkey,.ruler{bottom:8px;font-size:11px}
}
`;

export const atlasClient=String.raw`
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
  return {x,z,span:n*step,image,box:[x+l*step,z+t*step,x+r*step,z+b*step]};
}
class ExplorerMap extends HTMLElement{
  connectedCallback(){
    if(!this.querySelector('canvas')) return;
    const q=s=>this.querySelector(s), view=q('.viewport'),canvas=q('canvas'),ctx=canvas.getContext('2d');
    const tiles=JSON.parse(q('template').content.textContent).map(decode);
    const places=Array.from(this.querySelectorAll('.destination'),button=>{
      const label=button.querySelector('b').textContent;
      const pin=document.createElement('button'),span=document.createElement('span');
      span.textContent=label;
      pin.className='map-pin';pin.title=label;pin.setAttribute('aria-label','Locate '+label);
      pin.append(button.querySelector('svg').cloneNode(true),span);q('.pins').append(pin);
      const item={x:+button.dataset.x,z:+button.dataset.z,button,pin,label};
      pin.onclick=button.onclick=()=>pick(item);
      return item;
    });
    let W,H,ratio,chosen=null,frame=0;
    const state=this.initial||{x:0,z:0,scale:1,auto:true,wide:false};
    const project=(x,z)=>[(x-state.x)*state.scale+W/2,(z-state.z)*state.scale+H/2];
    const boxes=tiles.map(t=>t.box);
    const all=boxes.concat(places.map(p=>[p.x,p.z,p.x,p.z]));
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
      const busy=[];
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
        const flip=x>W/2;
        p.pin.classList.toggle('flip',flip);
        p.pin.classList.toggle('small',busy.some(([a,b])=>Math.abs(y-b)<34&&Math.abs(x-a)<185));
        p.pin.style.left=x+'px';p.pin.style.top=y+'px';busy.push([x,y]);
      }
      const size=spacing/2;
      q('.ruler i').style.width=grid/2+'px';
      q('.ruler span').textContent=size.toLocaleString('en-US')+(size===1?' block':' blocks');
    }
    function draw(){if(!frame)frame=requestAnimationFrame(paint)}
    function select(p){
      chosen=p;
      const info=q('.readout');info.replaceChildren();
      for(const item of places){
        item.button.classList.toggle('active',item===p);
        item.pin.classList.toggle('active',item===p);
        item.button.setAttribute('aria-current',item===p?'location':'false');
      }
      if(p){
        const b=document.createElement('b');b.textContent=p.label;
        info.append(b,'X '+p.x+' · Z '+p.z);
        const box=p.button.parentElement;
        if(p.button.offsetTop-box.offsetTop<box.scrollTop || p.button.offsetTop-box.offsetTop+p.button.offsetHeight>box.scrollTop+box.clientHeight)
          box.scrollTop=p.button.offsetTop-box.offsetTop;
      }else info.textContent='Drag to pan · Scroll or pinch to zoom';
    }
    function pick(p){
      state.x=p.x;state.z=p.z;state.auto=false;
      state.scale=Math.max(state.scale,Math.min(6,W/60));select(p);draw();
    }
    function zoom(f,x=W/2,y=H/2){
      const prev=state.scale;
      state.auto=false;state.scale=clamp(prev*f,.000001,32);
      state.x+=(x-W/2)*(1/prev-1/state.scale);
      state.z+=(y-H/2)*(1/prev-1/state.scale);draw();
    }
    function home(){state.auto=false;fit(all);select(null);draw()}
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
    const point=e=>{const r=view.getBoundingClientRect();return [e.clientX-r.left,e.clientY-r.top]};
    function gesture(){
      const [a,b]=pointers.values();
      if(!b)return [a[0],a[1],0];
      return [(a[0]+b[0])/2,(a[1]+b[1])/2,Math.hypot(a[0]-b[0],a[1]-b[1])];
    }
    let origin,dragged;
    view.addEventListener('click',e=>{
      if(dragged&&e.detail&&e.target.closest('.map-pin')){e.stopPropagation();e.preventDefault()}
    },true);
    view.onpointerdown=e=>{
      if(e.target.closest('.tools')||e.button!==0||pointers.size>=2)return;
      if(!pointers.size){origin=point(e);dragged=false}
      else dragged=true;
      (e.target.closest('.map-pin')||view).setPointerCapture(e.pointerId);
      pointers.set(e.pointerId,point(e));
    };
    view.onpointermove=e=>{
      if(!pointers.has(e.pointerId))return;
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
    view.ondblclick=e=>{if(!e.target.closest('button'))zoom(2,...point(e))};
    this.onkeydown=e=>{
      if(e.key==='Escape'&&state.wide){toggle(false);q('[data-cmd=expand]').focus();return}
      if(e.target!==view)return;
      const dirs={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]};
      const d=dirs[e.key];
      if(d){state.auto=false;state.x+=d[0]*60/state.scale;state.z+=d[1]*60/state.scale;draw()}
      else if(e.key==='Home')home();
      else if(e.key==='+'||e.key==='=')zoom(1.6);
      else if(e.key==='-')zoom(1/1.6);
      else return;
      e.preventDefault();
    };
    this.camera=()=>({...state,selection:chosen&&[chosen.x,chosen.z,chosen.label]});
    this.jump=id=>{const p=places.find(p=>p.button.dataset.site===id);if(p){pick(p);view.focus();view.scrollIntoView({block:'center'})}};
    this.restore=value=>{
      if(!value)return;
      Object.assign(state,value);
      if(state.wide)toggle(true);
      const saved=value.selection;
      select(saved&&places.find(p=>p.x===saved[0]&&p.z===saved[1]&&p.label===saved[2]));
      resize();
    };
    select(null);resize();
    const observer=new ResizeObserver(resize);observer.observe(view);
    this.dispose=()=>{observer.disconnect();cancelAnimationFrame(frame)};
  }
  disconnectedCallback(){this.dispose?.()}
}
customElements.define('explorer-map',ExplorerMap);
`;
