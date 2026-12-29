// Login events and the JVM count establish the online roster. Each position is from a
// separate save. Expire both independently even when publishing or polling stops.
const statusTTL=360, saveTTL=600;
export function validPlayers(players,online,globe,label){
  if(!Array.isArray(players)||players.length>Math.min(online,12))return false;
  const names=new Set();
  return players.every(p=>{
    if(!p)return false;
    const profile=Object.hasOwn(p,"profile"),skin=Object.hasOwn(p,"skin");
    if(skin&&(typeof p.skin!=="string"||!/^[0-9a-f]{32,64}$/.test(p.skin)))return false;
    if(profile){
      const c=p.profile;
      if(!c||Object.keys(c).length!==4||![c.character,c.species,c.role].every(v=>v===null||label(v))||
         !(c.level===null||(Number.isSafeInteger(c.level)&&c.level>=0&&c.level<=100000)))return false;
    }
    if(Object.keys(p).length!==5+Number(profile)+Number(skin)||typeof p.name!=="string"||!/^[A-Za-z0-9_]{1,16}$/.test(p.name)||
       names.has(p.name)||typeof p.layer!=="string"||!Object.hasOwn(globe,p.layer))return false;
    names.add(p.name);
    return [p.x,p.z].every(n=>Number.isSafeInteger(n)&&Math.abs(n)<=30000000)&&
      Number.isSafeInteger(p.saved)&&p.saved>=0&&p.saved<=Date.now()/1000+30;
  });
}
function expiry(s,p){
  return Math.min(s.updated+statusTTL,p.saved+saveTTL);
}
export function currentPlayers(s){
  if(s?.players)s.players=s.players.filter(p=>expiry(s,p)>Date.now()/1000);
}
export function playerBar(s,globe,icon){
  const now=Date.now()/1000;
  if(!s.online[0]||s.updated+statusTTL<=now)return "";
  const buttons=(s.players??[]).map(p=>{
    const where=globe[p.layer].name+" · X "+p.x+" · Z "+p.z;
    const saved=new Date(p.saved*1000).toISOString().slice(11,19)+" UTC";
    const ttl=Math.ceil((expiry(s,p)-now)*1000);
    const {character,species,role,level}=p.profile??{};
    const details=[species,role,level!=null?"Level "+level:""].filter(Boolean).join(" · ");
    const portrait=p.skin?` style="--skin:url(https://textures.minecraft.net/texture/${p.skin})"`:"";
    return `<button type="button" data-player data-layer="${p.layer}" data-x="${p.x}" data-z="${p.z}" data-ttl="${ttl}"
      aria-label="Show ${p.name}’s profile in ${where}, saved ${saved}" title="Saved ${saved}">
      ${icon("player")}<span><b>${p.name}</b><small>${where}</small></span>
      <template><div class="account-face" aria-hidden="true"${portrait}>${p.name[0]}</div>
        <div><strong>${character||p.name}</strong>${character?` <span>@${p.name}</span>`:""}
          ${details?`<div>${details}</div>`:""}<div>${where}</div><small>Saved ${saved}</small></div>
      </template></button>`;
  }).join("");
  return `<div class="player-list" data-online="${s.online[0]}" data-ttl="${Math.ceil((s.updated+statusTTL-now)*1000)}" role="group" aria-label="Online players, last saved positions">
    <span>Last saved</span>${buttons}<small></small></div>`;
}

export const profilePanel=`<section class="player-profile" hidden aria-live="polite" aria-label="Player profile">
  <div></div><button type="button" aria-label="Close player profile">×</button></section>`;

export const playerStyle=`
.player-list{display:flex;align-items:center;gap:6px;overflow-x:auto;white-space:nowrap;padding:0 8px 6px;font-size:12px;color:var(--dim)}
.player-list button{flex:none;font-size:12px;gap:6px;border:1px solid #497678;padding:3px 8px;background:#152c2c}
.player-list button span{display:grid;text-align:left;line-height:1.35}
.player-list button small{font-size:11px;color:var(--dim)}
.player-list b,.player-list svg,.overlays button[data-filter=Players][aria-pressed=true]:not(.empty){color:#83f5de}
.player-list button[aria-current=location]{border-color:#83f5de}
.player-list small{font-size:12px}
.map-pin[data-overlay=Players]{z-index:3}
.map-pin[data-overlay=Players] svg{background:#83f5de;border-color:white;box-shadow:0 0 0 3px #092529bb,0 3px 8px #000b}
.player-list[hidden]{display:none}
.player-profile{position:absolute;bottom:8px;left:8px;z-index:5;padding:9px 32px 9px 10px;max-width:min(370px,100% - 66px);
  background:#0b202bf7;border:1px solid #71cabd;color:#eff9f6;border-radius:5px;box-shadow:0 4px 16px #0007;
  font:500 13px/1.45 system-ui;cursor:auto;overflow-wrap:anywhere;max-height:55%;overflow:auto;user-select:text}
.player-profile>div{display:flex;align-items:center;gap:12px}
.player-profile strong{color:#97f3de;font-size:15px}
.player-profile span,.player-profile small{font-size:11px;color:#c5d6d9}
.player-profile button{position:absolute;right:0;top:0;min-width:32px;justify-content:center;font-size:20px}
.account-face{position:relative;flex:none;--side:48px;width:var(--side);height:var(--side);display:grid;place-items:center;border-radius:4px;background:#25474c;color:#abf8e9;font:bold 24px system-ui}
.account-face[style]:before,.account-face[style]:after{content:"";position:absolute;inset:0;image-rendering:pixelated;background-image:var(--skin);background-size:800% auto;background-position:calc(-1 * var(--side)) calc(-1 * var(--side))}
.account-face[style]:after{background-position:calc(-5 * var(--side)) calc(-1 * var(--side))}
.map-pin .account-face{--side:28px;margin:2px;box-shadow:0 0 0 2px #83f5de,0 2px 8px #000c;font-size:16px;overflow:hidden}
.map-pin.active .account-face{box-shadow:0 0 0 2px white,0 0 0 6px #9af4ff55}
@container(max-width:495px){
  .player-profile{font-size:11px;line-height:1.3;left:4px;bottom:4px;max-height:47%;padding:5px 26px 5px 6px}
  .player-profile>div{gap:6px}.account-face{--side:32px}.player-profile strong{font-size:12px}
}
@media(max-width:830px){.world-map explorer-map:not(.expanded) .chart:has(.player-list:not([hidden])){height:clamp(400px,54svh,550px)}}
`;

export const playerClient=String.raw`
function mapPlayers(q,add,pick,remove,close){
  const panel=q('.player-profile');
  panel.querySelector('button').onclick=close;
  function profile(item){
    panel.hidden=item?.group!=='Players';
    const content=panel.querySelector('div');
    content.replaceChildren();
    if(!panel.hidden)content.append(item.button.querySelector('template').content.cloneNode(true));
  }
  const bar=q('.player-list');
  if(!bar)return {profile,update(){},dispose(){}};
  const online=+bar.dataset.online;
  const buttons=Array.from(bar.querySelectorAll('[data-player]'));
  const timers=buttons.map(b=>{
    const d=b.dataset;
    const item=add(b,d.layer,+d.x,+d.z,b.querySelector('b').textContent,'Players');
    const face=b.querySelector('template').content.querySelector('.account-face[style]');
    if(face)item.pin.firstChild.replaceWith(face.cloneNode(true));
    b.onclick=()=>pick(item);
    item.pin.setAttribute('aria-label',b.getAttribute('aria-label'));
    return setTimeout(()=>{b.remove();remove(item)},+d.ttl);
  });
  timers.push(setTimeout(()=>bar.remove(),+bar.dataset.ttl));
  return {
    profile,update(state){
      bar.hidden=!!state.era||state.off.includes('Players');
      const count=bar.querySelectorAll('button').length;
      bar.querySelector('span').hidden=!count;
      bar.querySelector(':scope > small').textContent=count===online?'':(online-count)+' awaiting a recent position';
    },
    dispose(){timers.forEach(clearTimeout)}
  };
}
`;
