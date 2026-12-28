// Public titles and heraldry for surveyed, visible Overworld columns.
export const territoryStyle=`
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
</div>`;

export const territoryClient=String.raw`
function territories(view,tiles,data,dyes,state,surface){
  const tip=view.querySelector('.territory'),shield=tip.querySelector('svg');
  const [realm,house,region]=tip.querySelectorAll('div');
  const cells=new Map(),paths=new Map();
  const field=a=>a&15,charge=a=>(a>>4)&15;
  const ink=a=>[0,4].includes(field(a))?charge(a):field(a);
  for(const [index,...runs] of data?.tiles||[]){
    const [x,z]=tiles[index];
    cells.set(x+','+z,runs);
    for(let i=0;i<runs.length;i++){
      const arms=data.areas[(runs[i]>>8)-1]?.[3];
      if(arms==null)continue;
      const dye=ink(arms);
      if(!paths.has(dye))paths.set(dye,new Path2D());
      const path=paths.get(dye),end=i+1<runs.length?runs[i+1]&255:256;
      // Coalesce full rows, including a single rectangle for uniform chunks.
      for(let start=runs[i]&255;start<end;){
        const u=start%16,v=start>>4;
        const width=Math.min(16-u,end-start),height=width===16?(end-start)>>4:1;
        path.rect(x+u,z+v,width,height);
        start+=width*height;
      }
    }
  }
  function paint(ctx,x,z){
    if(!paths.size||state.layer!==surface||state.off.includes('Realms'))return;
    ctx.save();ctx.translate(x,z);ctx.scale(state.scale,state.scale);ctx.globalAlpha=.60;
    for(const [dye,path] of paths){ctx.fillStyle=dyes[dye];ctx.fill(path)}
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
  function show(u,v){
    const W=view.clientWidth,H=view.clientHeight;
    const a=state.layer===surface&&at(Math.floor(state.x+(u-W/2)/state.scale),Math.floor(state.z+(v-H/2)/state.scale));
    const political=!state.off.includes('Realms'),geographic=!state.off.includes('Regions');
    if(!a||(!political&&!geographic))return hide();
    if(tip.hidden||last!==a){
      last=a;
      const [place,title,ruler,arms]=a;
      realm.hidden=!political;house.hidden=!political;region.hidden=!geographic;
      realm.lastElementChild.textContent=title||'Unknown';
      house.lastElementChild.textContent=ruler||(title?'None':'Unknown');
      region.lastElementChild.textContent=place;
      shield.toggleAttribute('hidden',!political||arms===null);
      if(political&&arms!==null){
        const [base,mark,outline]=shield.children;
        base.setAttribute('d',outline.getAttribute('d'));
        base.setAttribute('fill',dyes[field(arms)]);
        mark.setAttribute('d',divisions[arms>>8]);
        mark.setAttribute('fill',dyes[charge(arms)]);
        mark.style.clipPath='path("'+outline.getAttribute('d')+'")';
      }
      tip.hidden=false;
    }
    const w=tip.offsetWidth,h=tip.offsetHeight;
    const x=u+16+w<W?u+16:u-w-16,y=v+18+h<H?v+18:v-h-18;
    tip.style.left=clamp(x,8,W-w-8)+'px';
    tip.style.top=clamp(y,8,H-h-8)+'px';
  }
  view.addEventListener('pointerleave',e=>{if(e.pointerType!=='touch')hide()});
  view.addEventListener('focusout',hide);
  return {paint,show,hide,shaded:paths.size>0,available:cells.size>0};
}
`;
