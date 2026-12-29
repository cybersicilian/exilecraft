// Indices follow server/world_atlas.py material() and the saved map palette.
// Keep the key and the canvas in sync. Four shades encode the reported relief.
export const terrain=[
  ["Unexplored",""],["Grassland","#c4d39d"],["Woodland","#71a681"],
  ["Sand","#efdbaf"],["Earth","#c5aa88"],["Stone","#bbbcb3"],
  ["Timber","#a77754"],["Snow & Ice","#edf4ef"],["Water","#428fc1"],["Lava","#ed7946"]
];

export function mapKey(groups,icon){
  const samples=terrain.map(([label,color])=>
    `<span><i ${color?'style="background:'+color+'"':'class="hatch"'}></i>${label}</span>`);
  const symbols=Object.entries(groups).map(([title,[glyph]])=>
    `<span data-symbol="${title}">${icon(glyph)}${title}</span>`);
  return `<details class="map-key">
    <summary title="Map Key" aria-label="Map Key"><svg aria-hidden="true" viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 4h3v3H3zM3 11h3v3H3zM3 18h3v3H3zM10 5.5h11m-11 7h11m-11 7h11"/></svg><span>Map Key</span></summary>
    <section tabindex="0" aria-label="Map Key">
      <h3>Terrain</h3><div class="surface-key">${samples.join("")}</div>
      <div class="focus-key"><span><i></i><b></b></span><span><i></i>Other Terrain</span><span><i class="hatch"></i>Unexplored</span></div>
      <h3>Map Symbols</h3><div>${symbols.join("")}<span data-symbol="Geography">${icon("water")}Waterways</span></div>
      <div class="line-key"><span hidden>Realm Border</span><span hidden>Region Border</span></div>
    </section>
  </details>`;
}

export const cartographyClient=`
const terrainNames=${JSON.stringify(terrain.map(([name])=>name))};
const palette=${JSON.stringify(terrain.map(([,color])=>parseInt(color.slice(1),16)||0))};
`+String.raw`
const shade=[.94,1,1.055,.86];
function decode([x,z,step,ink]){
  const n=Math.sqrt(ink.length),image=document.createElement('canvas');
  image.width=image.height=n;
  const materials=new Set();
  let l=n,t=n,r=0,b=0;
  for(let i=0;i<ink.length;i++){
    if(ink[i]==='.')continue;
    materials.add((ink.charCodeAt(i)-65)>>2);
    const u=i%n,v=Math.floor(i/n);
    l=Math.min(l,u);t=Math.min(t,v);r=Math.max(r,u+1);b=Math.max(b,v+1);
  }
  const tile={x,z,ink,span:n*step,image,materials,box:[x+l*step,z+t*step,x+r*step,z+b*step]};
  shadeTile(tile,0);
  return tile;
}

// Desaturate only reported land. A focus view must preserve every transparent cell.
function shadeTile(tile,kind){
  const {image,ink}=tile,n=image.width,ctx=image.getContext('2d');
  const pixels=ctx.createImageData(n,n),out=pixels.data;
  for(let i=0;i<ink.length;i++){
    if(ink[i]==='.')continue;
    const code=ink.charCodeAt(i)-65,id=code>>2;
    const color=!kind?palette[id]:id===kind?(kind===8?0x4bceff:0x71da8d):0x59696c;
    const factor=shade[code&3];
    for(let k=0;k<3;k++)out[i*4+k]=((color>>>(16-8*k))&255)*factor;
    out[i*4+3]=255;
  }
  ctx.putImageData(pixels,0,0);tile.tone=kind;
}

// Round down in the conventional 1, 2, 5 sequence. Retain block units in every dimension.
function scaleDistance(scale,width){
  const limit=(width<500?76:112)/scale;
  const unit=10**Math.floor(Math.log10(limit));
  return Math.max(1,unit*(limit>=5*unit?5:limit>=2*unit?2:1));
}

// Reserve the exact position of each symbol. In crowded areas let smaller features
// recede to survey points. Their buttons, names on focus and directory entries remain.
function placeLabels(ctx,items,chosen,W,H){
  const rank={Players:1,Marked:2,Invasions:3,Realms:4,Villages:5,Geography:6,Regions:7,Landmarks:8};
  const score=p=>p===chosen?0:rank[p.group]||9;
  items.sort((a,b)=>score(a.p)-score(b.p));
  const busy=[],icons=[];
  for(const {p,x,y} of items){
    const ordinary=score(p)>4;
    const dot=ordinary&&icons.some(([u,v])=>Math.abs(x-u)<22&&Math.abs(y-v)<22);
    p.pin.classList.toggle('dot',dot);
    if(!dot)icons.push([x,y]);
    const r=dot?5:ordinary?13:17;
    busy.push([x-r,y-r,x+r,y+r]);
  }
  for(const {p,x,y} of items){
    const text=p.pin.lastChild.textContent;
    const region=p.group==='Regions';
    ctx.font=region?'bold 12px system-ui':'600 13px system-ui';
    const width=Math.min(W<500?156:210,Math.ceil(ctx.measureText(text).width)+14+(region?text.length:0));
    const preferred=x>W/2?-1:1;
    let side=0;
    if(y>12&&y<H-12&&!p.pin.classList.contains('dot')){
      for(const d of [preferred,-preferred]){
        const left=d>0?x+18:x-18-width,right=left+width;
        if(left<4||right>W-(y<202?60:4)||(y<84&&left<63)||(y>H-48&&(left<90||right>W-113)))continue;
        if(busy.some(([a,b,c,e])=>left<c&&right>a&&y-12<e&&y+12>b))continue;
        busy.push([left,y-13,right,y+13]);side=d;break;
      }
    }
    p.pin.classList.toggle('flip',(side||preferred)<0);
    p.pin.classList.toggle('small',!side);
  }
}
`;

export const chartStyle=`
explorer-map{display:grid;grid-template-columns:minmax(0,1fr) minmax(366px,35%);gap:18px;--height:clamp(474px,calc(100svh - 262px),760px)}
.chart{display:flex;flex-direction:column;min-width:0;min-height:var(--height)}
.chart{position:relative;container-type:inline-size}
.layer-bar,.layer-bar label,.map-key summary{display:flex;align-items:center;gap:6px}
.layer-bar{padding:7px 9px;min-height:46px;flex-wrap:wrap}
.layer-bar select{max-width:none;color:var(--fg);font-size:15px}
.layer-bar button,.map-key summary{color:var(--gold);border:1px solid var(--rule);min-width:34px;min-height:32px;justify-content:center}
.layer-bar button:disabled{opacity:.32;cursor:default}
.layer-bar option,.layer-bar optgroup{background:var(--night)}
.map-key summary{cursor:pointer;border-radius:3px;padding:0 8px;font-size:13px;font-weight:600}
.map-key summary::-webkit-details-marker{display:none}
.map-key[open] summary,.map-key summary:hover{background:#283b42;color:var(--sky)}
.map-key section{position:absolute;z-index:8;bottom:100%;left:4px;max-height:min(372px,40svh);overflow:auto;overscroll-behavior:contain;
  width:min(315px,100% - 16px);padding:12px 14px;border:1px solid #63747a;border-radius:6px;background:#12232dfa;color:#f2f6f4;
  box-shadow:0 8px 26px #0812176b;font-size:13px}
.map-key h3{margin:0 0 6px;color:var(--gold);font-size:13px}
.map-key h3:not(:first-child){border-top:1px solid #49606b;padding-top:10px;margin-top:12px}
.map-key section>div{display:grid;grid-template-columns:1fr 1fr;gap:4px 8px}
.map-key section span,.fogkey{align-items:center;gap:7px}
.map-key section span:not([hidden]){display:flex}
.map-key i,.fogkey i{width:16px;height:13px;border:1px solid #b6d3db8c;border-radius:2px}
.hatch,.fogkey i{background:repeating-linear-gradient(135deg,#496778 0 1px,#163342 1px 4px)}
.line-key{margin-top:10px}
.line-key span:before{content:"";width:20px;border-top:3px solid #ffcd76}
.line-key span+span:before{border-top:2px dashed #dcf5fa}
.edit-mark{display:flex;align-items:center;padding:5px 8px}
.map-key svg{color:var(--ink,var(--sky))}
.edit-mark{font-size:12px;color:var(--dim);gap:6px}
.edit-mark input{border:1px solid var(--rule);padding:0 5px;flex:1;color:white}
.edit-mark button{color:#ffc291}
[data-overlay=Villages],[data-symbol=Villages],[data-filter=Villages]{--ink:#ffda90}
[data-overlay=Landmarks],[data-symbol=Landmarks],[data-filter=Landmarks]{--ink:#fff1d7}
[data-overlay=Regions],[data-symbol=Regions],[data-filter=Regions]{--ink:#b4e7c5}
[data-overlay=Realms],[data-symbol=Realms],[data-filter=Realms]{--ink:#ffbd69}
[data-overlay=Geography],[data-symbol=Geography],[data-filter=Geography]{--ink:#a6dcfa}
[data-overlay=Invasions],[data-symbol=Invasions],[data-filter=Invasions]{--ink:#ff9e7e}
[data-overlay=Marked],[data-symbol=Marked],[data-filter=Marked]{--ink:#e6b4ff}
[data-symbol=Players],[data-filter=Players]{--ink:#83f5de}
[data-symbol=Trade],[data-filter=Trade]{--ink:#eadcb3}
.readout{margin-left:auto;color:var(--dim);font-weight:500;font-size:12px;letter-spacing:0;overflow-wrap:anywhere}
.readout b{color:var(--sky);margin-right:10px}
.directory{display:flex;min-width:0;flex-direction:column;gap:14px;height:var(--height)}
.viewport{flex:1;position:relative;isolation:isolate;overflow:hidden;touch-action:none;cursor:grab;user-select:none;background:repeating-linear-gradient(135deg,#98b2be0b 0 1px,transparent 1px 7px),radial-gradient(ellipse at 51% 41%,#264250,#152b39 85%);border-top:1px solid var(--rule);color:var(--gold)}
.viewport:focus-visible{outline-offset:-3px}
.viewport:active{cursor:grabbing}
.viewport canvas,.pins{position:absolute;inset:0;width:100%;height:100%;pointer-events:none}
.north,.tools,.fogkey,.ruler{position:absolute;z-index:4}
.north{top:14px;left:14px;width:42px;text-align:center;font:700 12px system-ui;pointer-events:none;filter:drop-shadow(0 1px 2px #142630)}
.north svg{width:38px;margin:auto;display:block}
.tools{top:14px;right:14px;display:grid;gap:0;border-radius:5px;box-shadow:0 2px 8px #0004}
.tools button{display:grid;place-items:center;color:#f5ecd9;background:#11242ef5;border:1px solid #566d77;min-width:40px;min-height:40px;padding:0;border-radius:0}
.tools button+button{border-top:none}
.tools button:first-child{border-radius:5px 5px 0 0}
.tools button:last-child{border-radius:0 0 5px 5px}
.tools button:hover{background:#295060;color:var(--gold)}
.ruler,.fogkey{bottom:12px;font:600 12px/1.5 system-ui;color:#edf5f7;background:#0c1c28df;border-radius:4px;padding:5px 8px;pointer-events:none}
.ruler{left:12px;text-align:center}
.ruler i{display:block;border:1px solid;height:5px;background:linear-gradient(90deg,#f6f6f0 50%,#0c1c28 50%);margin:auto}
.fogkey{right:12px;display:flex}
.map-pin{position:absolute;display:flex;align-items:center;justify-content:center;pointer-events:auto;min-height:0;width:32px;height:32px;
  transform:translate(-50%,-50%);padding:0;z-index:1;color:#fff}
.map-pin,.map-pin:hover{line-height:1.3;background:none}
.map-pin svg{width:23px;height:23px;padding:3px;stroke-width:2;color:#182d39;background:var(--ink,#ffe29f);border:1.5px solid #132a39;
  border-radius:50%;box-shadow:0 1px 3px #0b1b2b55,0 0 0 1px #ffffff73}
.map-pin[data-overlay=Realms] svg,.map-pin[data-overlay=Villages] svg{border-radius:5px;width:26px;height:26px}
.map-pin[data-overlay=Landmarks] svg{width:20px;height:20px}
.map-pin[data-overlay=Invasions]{z-index:2}
.map-pin span{position:absolute;left:calc(100% + 1px);padding:3px 2px;max-width:210px;overflow:hidden;text-overflow:ellipsis;
  white-space:nowrap;font:650 13px/1.3 system-ui;pointer-events:auto;color:#fffaf0;
  text-shadow:0 1px 3px #071722;-webkit-text-stroke:3px #102631;paint-order:stroke fill}
.map-pin.flip span{left:auto;right:calc(100% + 1px)}
.map-pin [data-water]+span{font-style:italic;color:#b4e8ff}
.map-pin[data-overlay=Regions] span{font-size:12px;color:#ceefdd;letter-spacing:.045em}
.map-pin.dot:not(:is(:focus-visible,:hover,.active)){z-index:0;width:24px;height:24px}
.map-pin.dot:not(:is(:focus-visible,:hover,.active)) svg{width:8px;height:8px;padding:2px;stroke:none}
.map-pin:is(.active,:hover,:focus-visible){z-index:4}
.map-pin:is(.active,:hover,:focus-visible) svg{background:#b5f4ff;border-color:#142934;box-shadow:0 0 0 2px #fff,0 0 0 5px #17344675;width:28px;height:28px}
.map-pin.distant svg{border-style:dashed;background:#182f40;color:#ffe8af;border-color:#b6cad1}
.map-pin:is(.active,:focus-visible,:hover) span{background:#102531f5;border-radius:4px;color:white;padding:4px 7px;-webkit-text-stroke:0}
.map-pin[hidden],.map-pin.small:not(:hover):not(:focus-visible) span{display:none}
.unknown{position:absolute;top:45%;width:100%;text-align:center;color:#dee7ed;padding:0 65px;pointer-events:none}
explorer-map.expanded{position:fixed;inset:8px;z-index:99;margin:0;background:var(--night);box-shadow:0 0 0 12px var(--night);grid-template-columns:1fr}
.expanded .directory{display:none}
.expanded .chart{min-height:0}
body:has(.expanded){overflow:hidden}
@media(max-width:830px){
  explorer-map{grid-template-columns:minmax(0,1fr);gap:12px}
  .chart{min-height:0;height:clamp(392px,56svh,550px)}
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
/* Instrument dock and side panel share the chart's vertical extent with the directory. */
.map-dock{display:flex;position:relative;align-items:center;gap:5px;padding:6px 8px;background:#152831;border-top:1px solid #485d64;flex-wrap:wrap;z-index:7}
.map-dock button,.map-dock summary,.panel-head button,.plan-actions button{
 display:flex;align-items:center;justify-content:center;gap:6px;min-height:34px;border:1px solid #465e69;
 background:#203640;color:#e7eff1;font-size:13px;white-space:nowrap}
.map-dock summary{min-width:36px}
.map-dock svg,.map-panel svg{width:17px;height:17px;color:var(--ink,var(--gold))}
.map-dock [aria-expanded=true],.map-dock button:hover,.map-panel button:hover,.map-dock details[open] summary{background:#34535e;color:white;border-color:var(--sky)}
.map-dock [aria-expanded=true]{box-shadow:inset 0 -3px var(--sky)}
.map-dock .readout{min-width:0;flex:1;text-align:right;color:#c7d7dc;font-size:12px}
.map-panel{border:1px solid #716042;background:var(--paper);border-radius:5px;min-width:0;display:flex;flex-direction:column;overflow:hidden;height:var(--height)}
.map-panel:not([hidden])~.directory{display:none}
.panel-head,.plan-actions,.distance,.layer-bar{display:flex;align-items:center;gap:6px}
.panel-head{padding:9px 12px;background:linear-gradient(110deg,#162f3c,#172128);border-bottom:1px solid var(--rule)}
.panel-head h2{margin-right:auto;color:#f7e5c2;font-size:17px}
.panel-head button{min-width:34px}
.panel-body{overflow:auto;overscroll-behavior:contain;scrollbar-color:#786445 transparent;padding:6px 12px 12px}
.map-panel .layer-bar{padding:0}
.layer-bar label{flex:1;min-width:0}
.layer-bar select{flex:1;min-width:0}
.map-panel h3,.layer-titles{color:var(--gold);font-size:13px;font-weight:600;margin:11px 0 6px}
.map-panel p{font-size:12px;color:var(--dim);margin:10px 0 2px}
.map-presets{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:5px}
.map-presets button{justify-content:center;gap:4px;min-height:34px;font-size:12px;padding:2px;border:1px solid var(--rule)}
.map-presets i{width:10px;height:10px;border-radius:50%;background:#cfdbb8}
[data-preset=Water] i{background:#4bceff}
[data-preset=Woodland] i{background:#71da8d}
[data-preset=Settlements] i{background:#ffda90;border-radius:2px}
[data-preset=Trade] i{background:none;height:2px;width:14px;border-top:2px dashed #ffbd5c}
[data-preset=Control] i{background:linear-gradient(120deg,#c4784c 50%,#65a7ce 50%);border-radius:2px}
.map-presets [aria-pressed=true],.layer-row [aria-pressed=true][data-solo]{border-color:#80c7e2;background:#213f4a;color:white}
.map-presets [aria-pressed=true]:after{content:"✓";font-weight:bold}
.layer-titles,.layer-row{display:grid;grid-template-columns:minmax(0,1fr) minmax(54px,23%) 34px 34px;gap:4px;align-items:center}
.layer-titles span{font-size:11px;font-weight:500;text-align:center;color:var(--dim)}
.layer-titles h3{margin:0}
.layer-row{border-top:1px solid #50473a;min-height:40px}
.layer-row button{justify-content:center;padding:0;border:1px solid transparent;color:#eee8dc;min-height:34px}
.layer-row [data-filter]{justify-content:flex-start;gap:6px;font-size:13px}
.layer-row [data-filter] small{margin-left:auto;font-size:11px;color:var(--dim)}
.layer-row button:not([data-filter]) svg{color:#d2dce0;width:16px}
.layer-row input{min-width:0;width:100%;padding:0;margin:0;accent-color:var(--ink);cursor:pointer}
.map-panel button:disabled,.map-panel input:disabled{opacity:.33;cursor:default}
.layer-row [aria-pressed=false][data-filter],.layer-row.empty [data-filter]{color:#b6b3a9}
.layer-row [aria-pressed=false] svg:first-child{opacity:.42}
.layer-row [aria-pressed=false][data-filter] svg:first-child,.plan-actions [aria-pressed=false] svg{background:linear-gradient(45deg,transparent 44%,#f4dec4 45% 54%,transparent 55%)}
.layer-row button[data-filter][aria-pressed=true] svg:first-child{color:var(--sky)}
.map-pin:not(:hover,:focus-visible,.active){opacity:var(--pin-alpha,1)}
.wagons{opacity:var(--opacity-Trade,1)}
.map-panel .route-modes{grid-template-columns:1fr 1fr;margin-top:10px}
.map-panel .route-info{line-height:1.4;margin-top:6px}
.plan-list .gap,.map-panel .route-info.gap{color:#ffc2a4}
.map-panel .distance{justify-content:space-between;border-block:1px solid var(--rule);margin-top:8px;padding:10px 0}
.distance strong{font-size:22px;color:var(--sky)}
.distance span,.plan-list small,[data-nearby] small{color:var(--dim);font-weight:500;font-size:12px}
.plan-actions{margin:12px 0;gap:4px;flex-wrap:wrap}
.plan-actions button{padding:4px 7px;min-width:33px}
.plan-actions [data-clear]{color:#ffc2b3}
.plan-list>div,[data-nearby] button{display:flex;align-items:center;border-bottom:1px solid var(--rule);min-height:41px;gap:5px}
.plan-list button,[data-nearby] button{font-size:13px;padding:2px 4px;text-align:left;color:var(--fg)}
.plan-list button:first-child,[data-nearby] button{flex:1;width:100%;justify-content:space-between;gap:8px;overflow-wrap:anywhere}
.plan-list button+button{min-width:32px;justify-content:center;color:#ffbaa2;font-size:20px}
[data-nearby] small{flex:none}
[data-details] dl{display:grid;grid-template-columns:auto 1fr;margin:0;gap:6px 10px;font-size:13px}
[data-details] dt{color:var(--dim)}
[data-details] dd{margin:0;text-align:right;overflow-wrap:anywhere}
explorer-map:is([data-tool=inspect],[data-tool=route]) .viewport{cursor:crosshair}
.viewport .plan-ink{z-index:4}
.plan-list{max-height:clamp(112px,28svh,320px);overflow:auto;scrollbar-color:#786445 transparent}
.plan-list span{overflow-wrap:anywhere;min-width:0;padding:4px 0}
.plan-list span small{display:block}
.map-key section .focus-key,explorer-map:is([data-theme=Water],[data-theme=Woodland]) .surface-key{display:none}
explorer-map:is([data-theme=Water],[data-theme=Woodland]) .focus-key{display:grid}
.focus-key span:nth-child(2) i{background:#59696c}
[data-theme=Water] .focus-key span:first-child i{background:#4bceff}
[data-theme=Woodland] .focus-key span:first-child i{background:#71da8d}
[data-theme=Water] .focus-key b:after{content:"Water"}
[data-theme=Woodland] .focus-key b:after{content:"Woodland"}
@container(max-width:700px){
 .map-dock{padding:4px;gap:3px}
 .map-dock button,.map-dock summary{font-size:12px;min-height:36px;padding:0 5px;gap:4px}
 .map-dock .readout{flex:1 0 100%;text-align:center;font-size:11px;line-height:1.25}
 .map-dock [data-tool]{flex:1}
 .map-key summary span{display:none}
}
@container(max-width:345px){.map-dock button,.map-dock summary{padding:0 3px;gap:2px;min-width:28px}.map-dock [data-tool] svg{width:14px}}
@media(min-width:831px){
 explorer-map.expanded:has(.map-panel:not([hidden])){grid-template-columns:minmax(0,1fr) minmax(358px,29%)}
 .expanded .map-panel{height:calc(100svh - 16px)}
}
@media(max-width:830px){
 explorer-map:has(.map-panel:not([hidden])){gap:5px}
 .map-panel{height:auto;max-height:52svh}
 .panel-head{padding:5px 10px}
 .expanded:has(.map-panel:not([hidden])){grid-template-rows:minmax(0,1fr) 42%}
 .expanded .map-panel{height:100%}
 .world-map explorer-map:not(.expanded):has(.map-panel:not([hidden])) .chart{height:clamp(325px,49svh,490px)}
}
@media(max-width:380px){
 .layer-row [data-filter]{font-size:12px;gap:3px}
 .layer-row svg{width:15px}
 .map-presets button{font-size:11px}
 .panel-body{padding-inline:7px}
 .plan-actions button{font-size:12px;padding-inline:5px}
 .map-presets i{display:none}
}
`;
