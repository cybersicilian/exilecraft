// Indices refer only to verified visible boards in this snapshot.
export function validRoutes(e,{list,row,integer}){
  if(!Object.hasOwn(e,"routes"))return true;
  const seen=new Set(),amount=n=>Number.isFinite(n)&&n>=0&&n<=1e12;
  let budget=1024;
  return list(e.routes,512,r=>{
    if(!row(r,["a","b","kind","length","capacity","open","sea","loads"]))return false;
    const {a,b,kind,length,capacity,open,sea,loads}=r;
    if(![a,b].every(i=>integer(i,0,e.markets.length-1))||a===b||e.markets[a].layer!==e.markets[b].layer)return false;
    const key=Math.min(a,b)+":"+Math.max(a,b);
    if(seen.has(key))return false;
    seen.add(key);
    return ["trail","road","river","train","barge"].includes(kind)&&integer(length,1,1e8)&&
      amount(capacity)&&typeof open==="boolean"&&typeof sea==="boolean"&&list(loads,1024,load=>{
        if(--budget<0||!Array.isArray(load)||load.length!==4)return false;
        const [from,good,sent,received]=load;
        return (from===a||from===b)&&typeof good==="string"&&/^[a-z][a-z0-9_]{0,47}$/.test(good)&&
          integer(sent,1,1e12)&&amount(received)&&received<=sent;
      });
  });
}

export function routePanel(routes,runs){
  const mapped=new Set(runs.map(([index])=>index));
  const links=routes.map((r,i)=>({...r,mapped:mapped.has(i)}));
  return `<div id="routes" hidden data-links='${JSON.stringify(links)}'>
    <p class="caption">Lines connect market chunks. Dashed links are out of range. Price gaps exclude tolls, losses and shop adjustments.</p>
    <div class="network"></div>
    <p class="blank" id="no-links" hidden></p>
    <div class="scroll transfers" role="region" aria-label="Trade routes" tabindex="0"></div>
    <p class="caption">Capacity is the daily limit. Cargo shows recorded shipments from the last game day. The daily report omits database caravans.</p>
  </div>`;
}

// Draw only the endpoints already in the public table. The save has no public road geometry.
export const routeClient=`
function tradeView(form,rows,amount,selectGood){
  const root=q("#routes"),map=q(".network"),table=q(".transfers");
  const markets=new Map();
  for(const row of rows){
    const {index,market,good,price,stock,x,z,layer}=row.dataset;
    if(!markets.has(+index))markets.set(+index,{name:market,x:+x,z:+z,layer,id:row.dataset.layerId,quotes:new Map()});
    markets.get(+index).quotes.set(good,{price:+price,stock:+stock});
  }
  const links=JSON.parse(root.dataset.links);
  const fmt=n=>n.toLocaleString("en-US");
  const title=s=>s.replaceAll("_"," ").replace(/(^| )[a-z]/g,c=>c.toUpperCase());
  const goodField=form.elements.good,marketField=form.elements.market;
  function node(tag,text,cls){
    const el=document.createElement(tag);
    if(text!==undefined)el.textContent=text;
    if(cls)el.className=cls;
    return el;
  }
  function cost(value){
    const el=node("span",undefined,"price");
    if(value)amount(el,value);else el.textContent="Equal";
    return el;
  }
  function range(){
    const good=goodField.value,box=q("#range");
    box.replaceChildren();box.hidden=true;
    if(!good)return;
    const prices=Array.from(markets.values()).filter(m=>m.quotes.has(good))
      .map(m=>({name:m.name,price:m.quotes.get(good).price})).sort((a,b)=>a.price-b.price);
    if(prices.length<2)return;
    const low=prices[0],high=prices.at(-1);
    box.hidden=false;
    if(low.price===high.price){
      box.append("Same price at all "+prices.length+" markets ",cost(low.price));return;
    }
    box.append(node("b",title(good)+" · All Markets"),node("span",low.name),cost(low.price),
      "→",node("span",high.name),cost(high.price),node("b","Gap"),cost(high.price-low.price));
  }
  function plot(routes){
    map.replaceChildren();
    const groups=new Map();
    for(const r of routes){
      const layer=markets.get(r.a).layer;
      if(!groups.has(layer))groups.set(layer,[]);
      groups.get(layer).push(r);
    }
    for(const [layer,paths] of groups){
      const ids=[...new Set(paths.flatMap(r=>[r.a,r.b]))];
      const coords=ids.map(i=>markets.get(i)),xs=coords.map(p=>p.x),zs=coords.map(p=>p.z);
      const minX=Math.min(...xs),minZ=Math.min(...zs);
      const width=Math.max(...xs)-minX,height=Math.max(...zs)-minZ;
      const panel=node("div",undefined,"diagram");
      panel.append(node("small",layer+" · ↑ N"));
      const svg=document.createElementNS("http://www.w3.org/2000/svg","svg");
      svg.setAttribute("viewBox","0 0 100 100");
      svg.setAttribute("preserveAspectRatio","none");
      svg.setAttribute("aria-hidden","true");
      panel.append(svg);
      const pos=new Map();
      for(const id of ids){
        const m=markets.get(id);
        const x=width?12+76*(m.x-minX)/width:50,z=height?21+58*(m.z-minZ)/height:50;
        const mark=node("button",String(id+1));
        mark.title=m.name;
        if(ids.length<=6){
          const label=node("span",m.name.split(" · ")[0]===m.layer?m.x/16+", "+m.z/16:m.name.split(" · ")[0]);
          label.style[z>50?"bottom":"top"]="33px";
          mark.append(label);
        }
        mark.setAttribute("aria-label","Filter routes for "+m.name);
        mark.setAttribute("aria-pressed",String(marketField.value===m.name));
        mark.style.left=x+"%";mark.style.top=z+"%";
        mark.onclick=()=>{
          marketField.value=marketField.value===m.name?"":m.name;
          marketField.dispatchEvent(new Event("input",{bubbles:true}));
          marketField.focus({preventScroll:true});
        };
        panel.append(mark);
        pos.set(id,[x,z]);
      }
      for(const r of paths){
        const line=document.createElementNS(svg.namespaceURI,"line");
        for(const [i,id] of [r.a,r.b].entries()){
          line.setAttribute("x"+(i+1),pos.get(id)[0]);
          line.setAttribute("y"+(i+1),pos.get(id)[1]);
        }
        if(!r.open)line.classList.add("closed");
        svg.append(line);
        r.line=line;
      }
      map.append(panel);
    }
  }
  function endpoint(id,quote){
    const el=node("div",undefined,"endpoint");
    el.append(node("b",String(id+1)),node("span",markets.get(id).name));
    if(quote)el.append(cost(quote.price),node("small",fmt(quote.stock)+" in stock"));
    return el;
  }
  function show(r){
    const block=node("details"),head=node("summary"),best=r.pairs[0];
    const a=best?.from??r.a,b=a===r.a?r.b:r.a;
    const mode=r.sea&&r.kind==="river"?"Sea Lane":title(r.kind);
    const line=node("div",undefined,"connection");
    line.append(endpoint(a,best?.low),node("strong",best?.gap?"→":"↔"),endpoint(b,best?.high));
    const meta=node("div",undefined,"freight");
    meta.append(node("b",mode+(r.open?"":" · Out of range")),
      node("small",fmt(r.length)+" blocks · "+fmt(r.capacity)+" units/day"));
    if(r.loads.length)meta.append(node("small",r.loads.length+" recorded shipment"+(r.loads.length===1?"":"s")));
    const gap=node("div",undefined,"difference");
    if(best)gap.append(node("span",title(best.good)+" · Gap"),cost(best.gap));
    else gap.textContent="No shared price";
    head.append(meta,line,gap);block.append(head);
    head.onpointerenter=head.onfocus=()=>r.line.classList.add("active");
    head.onpointerleave=head.onblur=()=>r.line.classList.remove("active");
    block.ontoggle=()=>{
      if(!block.open||block.querySelector(".breakdown"))return;
      const body=node("div",undefined,"breakdown");
      if(r.mapped){
        const m=markets.get(r.a),n=markets.get(r.b);
        const jump=node("a","View on World Map ↗");
        jump.href="/world?route="+encodeURIComponent([m.id,m.x,m.z,n.x,n.z].join(","))+"#atlas";
        body.append(jump);
      }
      if(r.loads.length){
        body.append(node("h3","Recorded Cargo"));
        for(const [from,good,sent,received] of r.loads){
          const to=from===r.a?r.b:r.a;
          body.append(node("p",from+1+" → "+(to+1)+" · "+title(good)+" · "+fmt(sent)+" sent · "+fmt(received)+" received"));
        }
      }
      if(r.pairs.length){
        body.append(node("h3","Price Gaps"));
        for(const pair of r.pairs){
          const to=pair.from===r.a?r.b:r.a;
          const entry=node("div"),item=node("button",title(pair.good));
          item.onclick=()=>selectGood(pair.good);
          entry.append(item,node("span",pair.from+1+" → "+(to+1)),cost(pair.low.price),"→",cost(pair.high.price),cost(pair.gap));
          body.append(entry);
        }
      }
      block.append(body);
    };
    return block;
  }
  function draw(){
    const term=form.elements.q.value.trim().toLowerCase(),good=goodField.value,market=marketField.value;
    const result=[];
    for(const link of links){
      const a=markets.get(link.a),b=markets.get(link.b);
      if(market&&market!==a.name&&market!==b.name)continue;
      if(form.elements.travel.value&&link.open!==(form.elements.travel.value==="open"))continue;
      const full=[a.name,b.name,link.kind,link.sea?"sea lane":""].join(" ").toLowerCase().includes(term);
      const match=id=>(!good||id===good)&&(full||id.replaceAll("_"," ").includes(term));
      const pairs=[];
      for(const [id,left] of a.quotes){
        const right=b.quotes.get(id);
        if(!right||!match(id))continue;
        const forward=left.price<=right.price;
        pairs.push({good:id,gap:Math.abs(left.price-right.price),from:forward?link.a:link.b,
          low:forward?left:right,high:forward?right:left});
      }
      const loads=link.loads.filter(load=>match(load[1]));
      if(!pairs.length&&!loads.length&&(good||!full))continue;
      pairs.sort((x,y)=>y.gap-x.gap);
      result.push({...link,pairs,loads});
    }
    result.sort((x,y)=>Number(y.open)-Number(x.open)||(y.pairs[0]?.gap??-1)-(x.pairs[0]?.gap??-1));
    plot(result);
    table.replaceChildren(...result.map(show));
    table.hidden=!result.length;
    q("#no-links").hidden=!!result.length;
    q("#no-links").textContent=links.length?"No matching routes. Clear the filters to see all connections.":"No routes reported between visible markets yet.";
    q("#count").textContent=result.length+(result.length===1?" route":" routes");
  }
  return {draw,range};
}
`;

export const routeStyle=`
#range,.freight,.difference,.endpoint,.connection,.network,.breakdown div{display:flex;align-items:center;gap:8px}
#range{padding:10px 18px;background:#162528;border-top:1px solid #35464b;flex-wrap:wrap;font-size:13px}
#range b{color:var(--sky)}
#range .price,#routes .price{font-size:15px}
#routes>.caption{padding-block:12px}
.network{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(340px,100%),1fr));margin:0 16px 12px}
.diagram{position:relative;height:184px;background:linear-gradient(#bdeaff09 1px,transparent 1px),linear-gradient(90deg,#bdeaff09 1px,transparent 1px),#141b1d;background-size:28px 28px;border:1px solid #434b44;border-radius:3px}
.diagram svg{width:100%;height:100%}
.diagram small{position:absolute;top:6px;left:10px;color:var(--dim)}
.diagram line{stroke:#cdaa72;stroke-width:2;vector-effect:non-scaling-stroke}
.diagram line.closed{stroke:#b1aaa1;stroke-dasharray:5 6}
.diagram line.active{stroke:var(--sky);stroke-width:4}
.diagram button,.endpoint b{display:grid;place-items:center;width:32px;height:32px;flex:none;border-radius:50%;background:#302b21;border:1px solid #b59563;color:var(--gold)}
.diagram button{position:absolute;transform:translate(-50%,-50%);padding:0}
.diagram button span{position:absolute;left:50%;transform:translateX(-50%);max-width:120px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-size:12px;color:var(--fg);background:#141b1df0;padding:1px 4px;pointer-events:none}
@media(max-width:560px){.diagram button span{max-width:65px;font-size:11px}}
.diagram button:hover,.diagram button[aria-pressed=true]{background:#245264;color:white;border-color:var(--sky)}
.transfers{max-height:440px}
.transfers details{border-bottom:1px solid var(--rule)}
.transfers summary{display:grid;grid-template-columns:18% 1fr 18% 18px;align-items:center;gap:14px;padding:12px 18px;cursor:pointer;overflow-wrap:anywhere}
.transfers summary:after{content:"+";font-size:22px;color:var(--sky)}
.transfers details[open] summary:after{content:"−"}
.transfers details[open],.transfers summary:hover{background:#ffffff07}
.connection{justify-content:space-between}
.connection strong{font-size:20px}
.freight,.difference,.endpoint{flex-direction:column;align-items:flex-start;gap:3px}
.endpoint{width:46%;display:grid;grid-template-columns:auto 1fr;column-gap:9px}
.endpoint b{grid-row:1/4;width:26px;height:26px;font-size:12px}
.endpoint>span,.endpoint small{grid-column:2;text-align:left}
.difference{align-items:flex-end;text-align:right}
.transfers small,.breakdown p{color:var(--dim)}
.breakdown{padding:0 5% 12px}
.breakdown a{display:inline-block;padding:8px 0;color:var(--sky)}
.breakdown h3{font-size:14px;margin:10px 0;color:var(--gold)}
.breakdown div{display:grid;grid-template-columns:2fr 1fr 1fr auto 1fr 1fr;border-top:1px solid var(--rule);padding:5px 0}
.breakdown button{color:var(--sky);text-align:left;overflow-wrap:anywhere;padding:0}
@media(max-width:760px){
 .transfers summary{grid-template-columns:1fr 1fr 16px;gap:9px;padding:10px}
 .connection{grid-area:2/1/3/4}
 .freight{grid-area:1/1}
 .transfers summary:after{grid-area:1/3}
 .difference{grid-area:1/2}
 .endpoint{font-size:13px;column-gap:5px}
 .breakdown div{font-size:12px;grid-template-columns:1fr auto 1fr auto 1fr 1fr;gap:4px}
 .breakdown div .price{font-size:12px!important}
 .breakdown{padding-inline:9px}
 .network{margin-inline:10px}
 #range{padding:10px}
}
`;
