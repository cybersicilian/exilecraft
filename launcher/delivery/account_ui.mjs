// This strip stays outside <main> so a new survey cannot reset sign-in or keyboard focus.
export const accountButton=`<button id="account" aria-controls="minecraft" aria-expanded="false">
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true">
    <circle cx="12" cy="7" r="4"/><path d="M4 21v-2a8 6 0 0 1 16 0v2Z"/></svg><span>Sign In</span></button>`;
export const accountPanel=`<section id="minecraft" aria-label="Minecraft Account" hidden>
  <div><h2>Minecraft Account</h2><p role="status"></p></div>
  <button id="connect" hidden></button><button id="locate" hidden>◎ Find Me</button>
  <button id="logout" hidden>Sign Out</button>
  <button id="dismiss" aria-label="Close account panel">×</button></section>`;

export const accountStyle=`
#account,#minecraft button{font:inherit;font-weight:600;gap:6px;padding:6px 10px;border:1px solid var(--rule);border-radius:4px;
  color:var(--gold);background:var(--paper);min-height:34px;white-space:nowrap;cursor:pointer}
#account span{max-width:16ch;text-overflow:ellipsis;overflow:hidden}
#account[aria-expanded=true],#account:hover,#minecraft button:hover{border-color:var(--gold)}
#minecraft{width:min(94%,1320px);margin:auto;border-top:1px solid var(--rule);padding:14px 0;
  display:flex;align-items:center;gap:10px;flex-wrap:wrap}
#minecraft div{flex:1 1 300px}
#minecraft [hidden],#minecraft[hidden]{display:none}
#minecraft p{margin-top:3px;color:var(--dim)}
#minecraft #connect,#minecraft #locate{background:var(--gold);color:#231b12}
#minecraft #dismiss{font-size:20px;line-height:1;margin-left:auto}
#minecraft button:disabled{opacity:.65;cursor:wait}
@media(max-width:780px){#account span{max-width:9ch}nav:has(#account){gap:10px}}
@media(max-width:540px){nav:has(#account) img{width:86px}#account{padding:5px 7px}#account span{max-width:6ch}}
@media(max-width:440px){nav:has(#account){gap:7px}nav:has(#account) img{width:74px}
  #account{min-width:32px;justify-content:center;padding:5px}#account span{display:none}
  #account[data-verified]::after{content:"✓";font-size:11px}}
@media(max-width:355px){nav:has(#account) img{width:58px}nav:has(#account){gap:5px;font-size:12px}}
`;

export const accountClient=String.raw`
(function(){
  const q=s=>document.querySelector(s);
  const panel=q('#minecraft'),toggle=q('#account');
  if(!panel||!toggle)return;
  const status=q('#minecraft p'),connect=q('#connect'),logout=q('#logout'),locate=q('#locate');
  let ticket='',source='',player={},busy=false,expiry;
  const help='Join the server in Minecraft and choose Website in the pause menu. You can also type /website for a private link.';
  function open(show){
    panel.hidden=!show;
    toggle.setAttribute('aria-expanded',String(show));
  }
  function display(message){
    const name=player.name;
    toggle.querySelector('span').textContent=name||'Sign In';
    toggle.toggleAttribute('data-verified',!!name);
    toggle.title=name?'Minecraft account · '+name:'Sign in with Minecraft';
    toggle.setAttribute('aria-label',toggle.title);
    logout.hidden=locate.hidden=!name||!!ticket;
    connect.hidden=!ticket;
    status.textContent=message||(name?'✓ Signed in as '+name+' on this browser.':help);
    clearTimeout(expiry);
    if(name&&!ticket)expiry=setTimeout(()=>{player={};display('Session expired. '+help)},Math.max(0,player.expires-Date.now()));
  }
  async function request(action){
    const options=action==='me'?{}:{method:'POST',headers:{'Content-Type':'application/json','X-Exilecraft':'website'},
      body:JSON.stringify(ticket?{ticket,source}:{})};
    const result=await fetch('/v1/account/'+action,{...options,cache:'no-store',signal:AbortSignal.timeout(10000)});
    if(action==='launch'&&result.status===409)return result.json();
    if(result.status===410)throw new Error('expired');
    if(!result.ok)throw new Error('unavailable');
    return result.json();
  }
  async function run(action){
    if(busy)return;
    busy=connect.disabled=logout.disabled=locate.disabled=true;
    try{
      const result=await request(action==='locate'?'me':action);
      if(action==='preview'||result.current){
        if(!ticket)return;
        connect.textContent=(result.current?'Switch to ':'Sign In as ')+result.name;
        display(result.current?'This browser is signed in as '+result.current+'. Switch to '+result.name+'?':
          'Continue only if you requested this link as '+result.name+'. This browser will stay signed in for seven days.');
        return;
      }
      player=result;
      const signingIn=action==='connect'||action==='launch';
      if(signingIn){
        ticket='';
        player={};
        player=await request('me');
        if(!player.name){display('Allow cookies for this website and try again. '+help);return}
      }
      display(action==='logout'?'Signed out. '+help:'');
      if(action==='locate'||signingIn)find();
    }catch(error){
      const expired=error.message==='expired';
      if(action==='preview'||action==='launch'||expired)ticket='';
      display(expired?'This link expired or was already used. '+help:'Could not reach the account service. Try again.');
    }finally{busy=connect.disabled=logout.disabled=locate.disabled=false}
  }
  function find(){
    if(!player.name)return;
    if(!q('explorer-map')?.findPlayer?.(player.name))
      display('Signed in as '+player.name+'. No recent map position. Join the world and try Find Me again.');
  }
  function route(initial=false){
    const hash=location.hash;
    const play=hash.startsWith('#play=');
    if(play||hash.startsWith('#connect=')||hash==='#account'){
      // A second link must never redeem under the name from an earlier preview.
      if(busy){location.reload();return}
      history.replaceState(null,'',location.pathname);
      clearTimeout(expiry);
      ticket='';
      connect.hidden=logout.hidden=locate.hidden=true;
      open(true);
      if(play||hash.startsWith('#connect=')){
        source=play?'play':'chat';
        ticket=hash.slice(play?6:9);
        if(!/^[a-f0-9]{64}$/.test(ticket)){ticket='';display('Invalid link. '+help);return}
        status.textContent='Checking your Minecraft account…';
        const launch=play&&initial&&document.body.hasAttribute('data-game-launch');
        run(launch?'launch':'preview');return;
      }
    }
    if(!ticket)run('me');
  }
  function close(){
    open(false);toggle.focus();
    if(ticket){ticket='';connect.hidden=true;run('me')}
  }
  toggle.onclick=()=>{if(panel.hidden){open(true);run('me')}else close()};
  q('#dismiss').onclick=close;
  panel.onkeydown=e=>{if(e.key==='Escape')close()};
  connect.onclick=()=>{if(ticket)run('connect')};
  logout.onclick=()=>run('logout');
  locate.onclick=()=>run('locate');
  window.addEventListener('hashchange',()=>route());
  window.addEventListener('pageshow',e=>{if(e.persisted&&!ticket)run('me')});
  document.addEventListener('visibilitychange',()=>{if(!document.hidden&&!ticket)run('me')});
  route(true);
})();
`;
