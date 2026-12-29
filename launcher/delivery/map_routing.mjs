// Matches world_atlas.walking_cells. A single A is an entirely level chunk.
const alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
export function validWalking(map,visible){
  if(!Array.isArray(map.walk)||map.walk.length>4096)return false;
  const seen=new Set();
  for(const row of map.walk){
    if(!Array.isArray(row)||row.length!==2)return false;
    const [index,data]=row;
    if(!Number.isInteger(index)||seen.has(index)||typeof data!=="string")return false;
    const tile=map.tiles[index];
    if(!tile||tile[3].length!==256)return false;
    seen.add(index);
    if(data==="A")continue;
    if(data.length!==256||!/^[A-Za-z0-9_-]+$/.test(data))return false;
    const [x,z,,ink]=tile;
    const west=visible.get((x-16)+","+z),north=visible.get(x+","+(z-16));
    for(let i=0;i<256;i++){
      if(data[i]==="A")continue;
      if(ink[i]===".")return false;
      const code=alphabet.indexOf(data[i]);
      if((code&3)&&!/[E-h]/.test((i%16?ink[i-1]:west?.[i+15])||""))return false;
      if((code&12)&&!/[E-h]/.test((i>=16?ink[i-16]:north?.[i+240])||""))return false;
    }
  }
  return true;
}

// A dedicated same-origin worker. No network, saved stops or player data.
// Cell codes hold the original map ink, optional movement survey, and road class.
export const routingClient='const alphabet='+JSON.stringify(alphabet)+';\n'+String.raw`
function walkingMap({tiles,walk,roads}){
  const chunkKey=(x,z)=>(x>>4)*4194304+(z>>4);
  const offset=(x,z)=>(z&15)*16+(x&15);
  const chunks=new Map(),sheets=[],pages=[],byKey=new Map(),survey=new Map(walk);
  const lowRoof=32<<6,known=1<<12,path=1<<13,trail=1<<14;
  const hasRoad=roads.length>0||walk.some(([,flags])=>{
    for(const c of flags)if(alphabet.indexOf(c)&16)return true;
    return false;
  });
  for(let index=0;index<tiles.length;index++){
    const [x,z,step,ink]=tiles[index];
    if(ink.length===256)chunks.set(chunkKey(x,z),index);
    else sheets.push({x,z,step,ink,span:128*step,index});
  }
  // Build 16 by 16 pages on demand. A coarse sheet can cover millions of blocks.
  function pageAt(x,z){
    const key=chunkKey(x,z);
    if(byKey.has(key))return byKey.get(key);
    const index=chunks.get(key),chunk=tiles[index],flags=survey.get(index);
    const ox=x&~15,oz=z&~15;
    let cells;
    for(const t of sheets){
      if(ox+16<=t.x||oz+16<=t.z||ox>=t.x+t.span||oz>=t.z+t.span)continue;
      cells??=new Uint16Array(256);
      for(let i=0;i<256;i++){
        const a=ox+(i&15)-t.x,b=oz+(i>>4)-t.z;
        if(a<0||b<0||a>=t.span||b>=t.span)continue;
        const c=t.ink.charCodeAt(Math.floor(b/t.step)*128+Math.floor(a/t.step))-65;
        if(c>=4)cells[i]=c;
      }
    }
    if(chunk){
      cells??=new Uint16Array(256);
      for(let i=0;i<256;i++){
        const c=chunk[3].charCodeAt(i)-65;
        if(c<4)continue;
        const bits=flags&&flags.length>1?alphabet.indexOf(flags[i]):0;
        cells[i]=c|(flags?known:0)|(bits<<6);
        if(bits&16)cells[i]|=path;
      }
    }
    if(!cells){byKey.set(key,null);return null}
    const page={x:ox,z:oz,cells,base:pages.length*256};
    pages.push(page);byKey.set(key,page);
    return page;
  }
  // Existing open land runs have already been clipped at the fog boundary.
  // Rasterize each run separately. Never connect two pieces over a missing span.
  for(const [paved,xy] of roads){
    const mark=(x,z)=>{
      const c=pageAt(x,z),i=offset(x,z);
      if(c?.cells[i])c.cells[i]|=paved?path:trail;
    };
    let [x,z]=xy;
    mark(x,z);
    for(let i=2;i<xy.length;i+=2){
      const dx=xy[i]-x,dz=xy[i+1]-z,n=Math.max(Math.abs(dx),Math.abs(dz));
      for(let k=1;k<=n;k++)mark(x+Math.round(dx*k/n),z+Math.round(dz*k/n));
      x=xy[i];z=xy[i+1];
    }
  }
  const cell=(x,z)=>pageAt(x,z)?.cells[offset(x,z)]||0;
  const terrain=c=>(c>>2)&15;
  const costs=[0,1,2.2,1.35,1.1,1.4,1.2,1.75,0,0];
  const pass=c=>c&&!(c&lowRoof)&&terrain(c)<8;
  const issue=c=>!c?'Unsurveyed stop':c&lowRoof?'Low ceiling':terrain(c)===8?'Water at stop':'Lava at stop';
  function weight(c,shortest){
    if(shortest)return 1;
    if(c&path)return .48;
    if(c&trail)return .65;
    // Older surveys and paper maps encode relative shading, never exact heights.
    return costs[terrain(c)]+(c&known?0:[.35,0,.35,.95][c&3]);
  }
  // Positive means a step up. The destination owns west and north edges.
  function rise(a,b,dx,dz){
    if(!(a&b&known))return 0;
    const forward=dx+dz>0,code=((forward?b:a)>>(dx?6:8))&3;
    return code===3?Infinity:code===0?0:(forward?1:-1)*(code===1?1:-1);
  }
  function step(x,z,a,b,dx,dz){
    if(!dx||!dz)return rise(a,b,dx,dz);
    const h=cell(x+dx,z),v=cell(x,z+dz);
    if(!pass(h)||!pass(v))return Infinity;
    const u=rise(a,h,dx,0)+rise(h,b,0,dz),w=rise(a,v,0,dz)+rise(v,b,dx,0);
    if(Math.abs(u)>1||Math.abs(w)>1)return Infinity;
    return a&b&h&v&known?u:0;
  }
  function point(id){
    const p=pages[id>>8];
    return [p.x+(id&15),p.z+((id>>4)&15)];
  }
  function result(id){
    const pathIds=[];
    while(id!==-1){pathIds.push(id);id=pages[id>>8].parent[id&255]}
    pathIds.reverse();
    let distance=0,onRoad=0,climb=0,estimated=false,lastDx,lastDz;
    let [x,z]=point(pathIds[0]),a=cell(x,z);
    const line=[x,z];
    for(let i=1;i<pathIds.length;i++){
      const [u,v]=point(pathIds[i]),dx=u-x,dz=v-z,b=cell(u,v);
      const length=dx&&dz?Math.SQRT2:1;
      distance+=length;
      if((a&(path|trail))&&(b&(path|trail)))onRoad+=length;
      if(!(a&b&known))estimated=true;
      climb+=Math.max(0,step(x,z,a,b,dx,dz));
      if(dx===lastDx&&dz===lastDz)line.length-=2;
      line.push(u,v);
      x=u;z=v;a=b;lastDx=dx;lastDz=dz;
    }
    return {line,distance,onRoad,climb,estimated};
  }
  let run=0;
  const directions=[[1,0],[0,1],[-1,0],[0,-1],[1,1],[1,-1],[-1,1],[-1,-1]];
  // A* with an octile lower bound. Independent generation tags let adjacent legs
  // reuse the same sparse pages without clearing the entire map between searches.
  function route([sx,sz],[tx,tz],shortest=false,limit=450000){
    if(!pass(cell(sx,sz)))return {error:issue(cell(sx,sz)),start:true};
    if(!pass(cell(tx,tz)))return {error:issue(cell(tx,tz))};
    const minimum=shortest||!hasRoad ? 1 : .48;
    const heap=[];
    run++;
    function visit(p,x,z,g,from){
      if(!p.tag){
        p.tag=new Int32Array(256);
        p.cost=new Float64Array(256);
        p.parent=new Int32Array(256);
      }
      const idx=offset(x,z);
      if(p.tag[idx]===-run||p.tag[idx]===run&&p.cost[idx]<=g)return;
      p.tag[idx]=run;p.cost[idx]=g;p.parent[idx]=from;
      const a=Math.abs(tx-x),b=Math.abs(tz-z);
      const f=g+minimum*(Math.max(a,b)+(Math.SQRT2-1)*Math.min(a,b));
      let i=heap.length;
      while(i){
        const j=(i-1)>>1;
        if(heap[j].f<=f)break;
        heap[i]=heap[j];i=j;
      }
      heap[i]={f,id:p.base+idx};
    }
    visit(pageAt(sx,sz),sx,sz,0,-1);
    while(heap.length){
      const {id}=heap[0],end=heap.pop();
      if(heap.length){
        let i=0;
        while(2*i+1<heap.length){
          let j=2*i+1;
          if(j+1<heap.length&&heap[j+1].f<heap[j].f)j++;
          if(heap[j].f>=end.f)break;
          heap[i]=heap[j];i=j;
        }
        heap[i]=end;
      }
      const p=pages[id>>8],idx=id&255;
      if(p.tag[idx]===-run)continue;
      p.tag[idx]=-run;
      const x=p.x+(idx&15),z=p.z+(idx>>4);
      if(x===tx&&z===tz)return result(id);
      if(--limit<=0)return {error:'Search limit'};
      const a=p.cells[idx],cost=weight(a,shortest);
      for(const [dx,dz] of directions){
        const u=x+dx,v=z+dz,q=pageAt(u,v),b=q?.cells[offset(u,v)];
        if(!pass(b))continue;
        const delta=step(x,z,a,b,dx,dz);
        if(!Number.isFinite(delta))continue;
        const length=dx&&dz?Math.SQRT2:1;
        const effort=shortest?0:delta>0?1.5:delta<0 ? .35 : 0;
        visit(q,u,v,p.cost[idx]+length*(cost+weight(b,shortest))/2+effort,id);
      }
    }
    return {error:'No surveyed crossing'};
  }
  // Discard old search arrays after very long trips across many coarse sheets.
  // Keep the raw survey and rasterized roads, which live only on detailed chunks.
  return (...args)=>{
    const result=route(...args);
    if(pages.length>8192){
      const keep=pages.filter(p=>chunks.has(chunkKey(p.x,p.z)));
      byKey.clear();pages.length=0;
      for(const p of keep){
        p.base=pages.length*256;
        pages.push(p);byKey.set(chunkKey(p.x,p.z),p);
      }
    }
    return result;
  };
}
let route;
self.onmessage=({data})=>{
  if(data.tiles){route=walkingMap(data);return}
  const {id,from,to,shortest}=data;
  self.postMessage({id,...route(from,to,shortest)});
};
`;
