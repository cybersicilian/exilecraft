// Keep menu events out of the map's pan, pinch, and realm inspection handlers.
export const menuStyle=`
.map-menu{position:absolute;z-index:9;cursor:default;width:210px;max-width:calc(100% - 12px);
  max-height:calc(100% - 12px);overflow:auto;overscroll-behavior:contain;padding:4px;
  background:#101c26;border:1px solid #ba985e;border-radius:7px;box-shadow:0 5px 18px #0008}
.map-menu header{display:flex;align-items:baseline;justify-content:space-between;gap:6px;white-space:nowrap;background:none;padding:4px 9px 7px;border-bottom:1px solid #43525c;margin-bottom:3px;font-size:12px}
.map-menu b{display:block;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:var(--sky);font-size:14px}
.map-menu button{width:100%;min-height:36px;gap:9px;color:var(--fg);text-align:left}
.map-menu svg{color:var(--gold);flex:none}
.map-menu [data-action=remove],.map-menu [data-action=remove] svg{color:#ffb399}
.map-menu button:is(:hover,:focus-visible){background:#294052}
@media(pointer:coarse){.map-menu button{min-height:44px}}
`;

export function menuMarkup(icon){
  const actions={mark:"Mark Here",rename:"Rename Marker",locate:"Center Here",crown:"Realm Details",remove:"Remove Marker"};
  return `<div hidden class="map-menu" role="menu" aria-label="Map Actions">
    <header aria-hidden="true"></header>
    ${Object.entries(actions).map(([key,title])=>
      `<button type="button" tabindex="-1" role="menuitem" data-action="${key}">${icon(key)}${title}</button>`).join("")}
  </div>`;
}

export const menuClient=String.raw`
function mapMenu(view,point,actions){
  const menu=view.querySelector('.map-menu'),heading=menu.querySelector('header');
  const buttons=Array.from(menu.querySelectorAll('button'));
  let source,hold;
  const cancel=()=>clearTimeout(hold);
  function close(restore=false){
    cancel();
    if(menu.hidden)return;
    menu.hidden=true;
    if(restore)(source.isConnected&&!source.hidden?source:view).focus({preventScroll:true});
  }
  function open(target,u,v){
    cancel();
    const pin=target.closest('.map-pin');
    source=pin||view;
    const {label,x,z,commands}=actions(pin,u,v);
    heading.replaceChildren();
    if(label){
      const title=document.createElement('b');title.textContent=label;heading.append(title);
    }
    const coords='X '+x+' · Z '+z;
    heading.append(coords);
    menu.setAttribute('aria-label',(label?label+', ':'')+coords);
    for(const button of buttons){
      const run=commands[button.dataset.action];
      button.hidden=!run;
      button.onclick=()=>{close(true);run()};
    }
    menu.hidden=false;
    const place=(p,size,limit)=>clamp(p+size+14>limit?p-size-8:p+8,6,limit-size-6)+'px';
    menu.style.left=place(u,menu.offsetWidth,view.clientWidth);
    menu.style.top=place(v,menu.offsetHeight,view.clientHeight);
    buttons.find(b=>!b.hidden).focus({preventScroll:true});
    menu.scrollTop=0;
  }
  const eligible=target=>!target.closest('.tools,.player-profile,.place-photo,.wagons,.map-menu');
  // A held touch can synthesize a mouse press on release and steal menu focus.
  view.addEventListener('touchend',e=>{
    if(!menu.hidden&&!menu.contains(e.target)&&e.cancelable)e.preventDefault();
  },{passive:false});
  view.oncontextmenu=e=>{
    if(!eligible(e.target))return;
    e.preventDefault();
    if(e.pointerType==='touch'&&!menu.hidden)return;
    open(e.target,...point(e));
  };
  view.addEventListener('keydown',e=>{
    if(!eligible(e.target)||!(e.key==='ContextMenu'||e.shiftKey&&e.key==='F10'))return;
    e.preventDefault();
    const pin=e.target.closest('.map-pin');
    if(!pin)return open(view,view.clientWidth/2,view.clientHeight/2);
    const r=pin.firstElementChild.getBoundingClientRect();
    open(pin,...point({clientX:r.left+r.width/2,clientY:r.top+r.height/2}));
  });
  menu.onkeydown=e=>{
    const items=buttons.filter(b=>!b.hidden),i=items.indexOf(e.target);
    const index={ArrowUp:i-1,ArrowDown:i+1,Home:0,End:items.length-1}[e.key];
    if(e.key==='Escape')close(true);
    else if(index!==undefined)items[(index+items.length)%items.length].focus();
    else return;
    e.preventDefault();e.stopPropagation();
  };
  menu.onfocusout=e=>{if(!menu.contains(e.relatedTarget))close()};
  menu.onmousedown=e=>e.preventDefault(); // Safari may blur the menu before dispatching the click.
  menu.onpointerdown=menu.onwheel=menu.ondblclick=e=>e.stopPropagation();
  function start(e){
    cancel();
    if(e.pointerType==='touch'&&eligible(e.target))hold=setTimeout(()=>open(e.target,...point(e)),500);
  }
  return {start,cancel,close,visible:()=>!menu.hidden};
}
`;
