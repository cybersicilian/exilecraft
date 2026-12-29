// Public views are deliberately curated. Never accept a URL, file path or image in a save.
import {wake,river} from "./map_assets.mjs";

const surface="minecraft:overworld";
const views=[
  {layer:surface,x:0,z:0,kind:"Landmark",name:"Grove of Einhar",path:"/world/views/wake.webp",
    alt:"The Wake Hall’s stone hearth and hanging lantern in the Grove of Einhar",bytes:wake},
  {layer:surface,x:133,z:521,kind:"River",name:"Brindle River",path:"/world/views/brindle.webp",
    alt:"Birches, a covered well and berries along the Brindle River",bytes:river}
];

export const viewPaths=views.map(view=>view.path);

function discovery(s,{layer,x,z,name,kind}){
  const map=layer===surface?s.atlas:s.atlas?.layers?.[layer];
  return map?.pins?.find(([i,a,b])=>x===a&&z===b&&s.sites[i]?.name===name&&s.sites[i]?.kind===kind)?.[0];
}

// The Grove is at the origin on every seed. Require a generated landmark from this world, too.
// Fail closed when the public discovery window no longer includes the landmark.
export function siteViews(s){
  const result=new Map();
  if(!s||discovery(s,{layer:surface,x:40,z:200,name:"Highshaw Honey Oak",kind:"Landmark"})===undefined)return result;
  for(const view of views){
    const index=discovery(s,view);
    if(index!==undefined)result.set(index,view);
  }
  return result;
}

export function viewImage(s,path){
  const view=Array.from(siteViews(s).values()).find(v=>v.path===path);
  return view?Uint8Array.from(atob(view.bytes),c=>c.charCodeAt(0)):null;
}

export function photoPanel(icon){
  return `<button hidden class="place-photo" type="button" aria-haspopup="dialog">
    <span></span>${icon("expand")}</button>
    <dialog class="place-view" aria-labelledby="view-title">
    <div><b id="view-title"></b><button type="button" autofocus aria-label="Close screenshot">${icon("remove")}</button></div>
    </dialog>`;
}

export const photoStyle=`
.destination .view-thumb{margin-left:auto;border-radius:3px;border:1px solid #ac8d5d;object-fit:cover}
.place-photo:not([hidden]){position:absolute;z-index:4;bottom:8px;left:8px;padding:0;overflow:hidden;
  display:block;width:min(274px,44%,var(--view-width,274px));aspect-ratio:16/9;border:2px solid var(--gold);
  border-radius:6px;background:var(--night);box-shadow:0 3px 16px #0009;cursor:zoom-in}
.viewport:has(.place-photo:not([hidden])) .ruler{visibility:hidden}
.place-photo img{display:block;width:100%;height:100%}
.place-photo svg{position:absolute;top:3px;right:3px;color:white;background:#071824d9;border-radius:3px;padding:3px;width:23px;height:23px}
.place-photo span{position:absolute;inset:auto 0 0;padding:15px 7px 5px;color:white;text-align:left;
  background:linear-gradient(transparent,#030b13ed);font:600 13px/1.2 system-ui;text-overflow:ellipsis;overflow:hidden;white-space:nowrap}
.place-photo:focus-visible,.place-photo:hover{border-color:white;outline:2px solid var(--sky);outline-offset:2px}
.place-view{margin:auto;width:min(804px,96vw);padding:0;color:var(--sky);background:var(--night);border:1px solid var(--gold);border-radius:6px}
.place-view::backdrop{background:#030c14de}
.place-view div{display:flex;align-items:center;justify-content:space-between;padding-left:12px}
.place-view button{width:44px;height:44px;justify-content:center;color:white}
.place-view img{display:block;width:100%;max-height:calc(90dvh - 48px);object-fit:contain}

`;

export const photoClient=String.raw`
function sitePhotos(q){
  const trigger=q('.place-photo'),dialog=q('.place-view');
  for(const thumb of q('.directory').querySelectorAll('.view-thumb')){
    thumb.onerror=()=>{thumb.hidden=true};
    if(thumb.complete&&!thumb.naturalWidth)thumb.hidden=true;
  }
  trigger.onpointerdown=e=>e.stopPropagation();
  dialog.onkeydown=e=>e.stopPropagation();
  dialog.querySelector('button').onclick=()=>dialog.close();
  dialog.onclick=e=>{if(e.target===dialog)dialog.close()};
  dialog.onclose=()=>dialog.querySelector('img')?.remove();
  trigger.onclick=()=>{
    const photo=trigger.querySelector('img');
    if(!photo)return;
    dialog.querySelector('b').textContent=trigger.querySelector('span').textContent;
    const big=photo.cloneNode();
    big.onerror=()=>dialog.close();
    dialog.append(big);dialog.showModal();
  };
  return item=>{
    const thumb=item?.button?.querySelector('.view-thumb');
    const old=trigger.querySelector('img');
    if(thumb&&old?.src===thumb.src)return;
    old?.remove();trigger.hidden=true;
    if(!thumb||thumb.hidden)return;
    const photo=new Image();
    photo.alt=thumb.alt;
    photo.onload=()=>{if(photo.parentNode===trigger)trigger.hidden=false};
    photo.onerror=()=>{photo.remove();thumb.hidden=true};
    trigger.setAttribute('aria-label','Enlarge screenshot of '+item.label);
    trigger.querySelector('span').textContent=item.label;
    trigger.append(photo);photo.src=thumb.src;
  };
}
`;
