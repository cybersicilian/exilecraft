// Shared by the Almanac and the database viewer. The dedicated worker gets a copy, never a connection.
export function replayWorker() {
  self.onmessage=async ({data:{module,bytes,request}})=>{
    try {
      const {exports:e}=await WebAssembly.instantiate(module??await WebAssembly.compile(bytes));
      const input=new TextEncoder().encode(JSON.stringify(request));
      const ptr=e.reserve(input.length);
      if(!ptr)throw Error("Snapshot exceeds 32 MiB.");
      new Uint8Array(e.memory.buffer,ptr,input.length).set(input);
      const size=e.simulate();
      const reply=JSON.parse(new TextDecoder().decode(new Uint8Array(e.memory.buffer,e.result(),size)));
      self.postMessage(reply);
    } catch(err) {self.postMessage({error:"Replay stopped. "+err.message});}
  };
}

export async function mount(root,options) {
  const panel=root.attachShadow({mode:"open"});
  const $=id=>panel.getElementById(id);
  const fmt=x=>x==null?"—":Number(x).toLocaleString("en-US",{maximumFractionDigits:3});
  const title=id=>id.replaceAll("_"," ").replace(/\b\w/g,c=>c.toUpperCase());
  const esc=x=>String(x).replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;");
  const fields=[
    ["stock","Stock (%)",100,500],["demand","Local Demand (%)",100,500],
    ["money","All Towns’ Coin (%)",100,500],["workforce_loss","Adult Mortality (%)",0,100],
    ["tax","Wage Tax (%)",null,100],["dividend","Daily Dividend Per Person",null,10000],
    ["ceiling","Household Price Ceiling",null,1e9]
  ];
  const metrics={
    price:"Household Price",stock:"Closing Stock",target:"Stock Target",utility:"Town Utility",
    exports:"Exports",imports:"Imports",balance:"Trade Balance",real:"Real GDP",nominal:"Nominal GDP",
    cpi:"Consumer Price Index",level:"Price Level",money:"Town Money Supply",velocity:"Retail Velocity",
    wages:"Net Wages",spent:"Household Spending",employment:"Productive Adults (%)",
    taxes:"Wage Tax Receipts",relief:"Dividends Paid",arrears:"Dividend Debt",treasury:"Treasuries",gini:"Purse Gini"
  };
  const choices=(id,entries)=>$(id).replaceChildren(...entries.map(([key,label])=>new Option(label,key)));
  const table=(labels,rows)=>'<div class="scroll"><table><thead><tr>'+labels.map(v=>'<th scope="col">'+esc(v)+'</th>').join("")+
    '</tr></thead><tbody>'+rows.map(row=>'<tr>'+row.map(v=>'<td>'+esc(typeof v==="number"?fmt(v):v??"—")+'</td>').join("")+'</tr>').join("")+'</tbody></table></div>';
  panel.innerHTML=`<style>
    :host{display:block;background:#151b20;color:#eff2ed;font:15px/1.45 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;color-scheme:dark}
    *{box-sizing:border-box}main{max-width:1180px;margin:auto;padding:18px}h1,h2,h3{margin:0;font-weight:600}h1{font-size:24px}h2{font-size:18px}
    h3{font-size:15px;color:#edcf90;margin:14px 0 5px}p{margin:7px 0;color:#bdcacf}label,small{font-size:13px;color:#cfdbdf}
    header,.row{display:flex;align-items:center;flex-wrap:wrap;gap:10px}header{justify-content:space-between}
    input,button,select,.open{border:1px solid #50616a;background:#202932;color:inherit;border-radius:5px;padding:7px;font:inherit;min-height:38px;max-width:100%}
    button,.open,select{cursor:pointer}button:hover,.open:hover{background:#34434c}button:focus-visible,input:focus-visible,select:focus-visible,.open:focus-within{outline:2px solid #ffd788}
    input,select{width:100%;display:block;margin-top:4px}input[type=checkbox]{display:inline;width:auto;min-height:0}
    .open input{position:absolute;opacity:0;width:1px;height:1px;min-height:0}#run{background:#edcf90;color:#171d21;font-weight:600}
    .grid{display:grid;grid-template-columns:246px minmax(0,1fr);gap:24px;margin-top:16px}
    aside .actions{margin:10px 0}aside{border-top:2px solid #edcf90;padding-top:10px}aside label{display:block;margin:9px 0}
    .pair{display:grid;grid-template-columns:1fr 1fr;gap:8px}#out{min-width:0}
    section{background:#1c252b;padding:14px;border:1px solid #35454e;border-radius:6px;margin:8px 0}
    table{border-collapse:collapse;width:100%;font-size:13px;font-variant-numeric:tabular-nums}
    th,td{text-align:right;border-bottom:1px solid #34424c;padding:7px;white-space:nowrap}th{color:#b5c7cc;position:sticky;top:0;background:#1c252b}
    td:first-child,th:first-child{text-align:left}tr:hover{background:#293740}.scroll{overflow:auto;max-height:330px}
    svg{width:100%;display:block;max-height:300px}summary{cursor:pointer;font-weight:600;padding:6px}a,.gold{color:#edcf90}.sea{color:#79e1cf}
    #state{color:#edcf90}#stamp{overflow-wrap:anywhere}button:disabled{opacity:.6} [hidden]{display:none!important}
    @media(max-width:720px){main{padding:12px}.grid{display:block}aside{display:grid;grid-template-columns:1fr 1fr;gap:6px}#advanced:not([hidden]){display:contents}aside label{margin:0;min-width:0}aside .actions{order:1;margin:4px 0}aside small{order:2}aside .row,aside details,aside h2,aside small{grid-column:1/-1}section{padding:9px}}
  </style>
  <main><header><h1>Economic Observatory</h1><div class="row">
  <button id="pin">↻ Capture Latest</button><label class="open">Open Snapshot<input id="file" type="file" accept=".json"></label>
  </div></header><p id="stamp"></p><p id="state" role="status">Loading economic rules…</p>
  <div class="grid" id="lab" hidden><aside><h2>Scenario</h2>
  <label>Market<select id="town"></select></label><label>Good<select id="good"></select></label>
  <label><span id="stockLabel">Stock (%)</span><input id="stock" type="number" min="0" max="500" value="100"></label>
  <div class="row actions"><button id="run">▷ Compare</button><button id="reset">Reset</button></div>
  <div id="advanced"><label>Days<input id="days" type="number" min="1" max="60" value="7"></label>
  ${fields.slice(1).map(([id,name,v,max])=>'<label>'+name+'<input type="number" id="'+id+'" min="0" max="'+max+'" value="'+(v??'')+'" placeholder="Inherit"></label>').join("")}
  <label><input id="close" type="checkbox"> Halt Local Production</label>
  <label>Other Market<select id="dest"></select></label>
  <label>Road<select id="road"><option value="">Keep Current</option><option value="1">Open / Connect</option><option value="0">Close</option></select></label></div>
  <small id="help">100% keeps the starting quantity. Blank policies inherit the world’s rules. A zero ceiling removes the cap. A new road carries 32 units per day.</small>
  </aside><div id="out"></div></div></main>`;
  let module,wasm,worker,frame,data,boards=false,watch;
  const status=msg=>$("state").textContent=msg;
  function stop(){
    clearTimeout(watch);worker?.terminate();worker=null;
    $("run").textContent="▷ Compare";
  }
  function stockInput(){
    const input=$("stock");
    $("stockLabel").textContent=boards?"Stock (Units)":"Stock (%)";
    input.step=boards?"any":"1";
    input.max=boards?"1000000000000":"500";
    input.required=boards;
    input.value=boards?quote()[1]:100;
  }
  function quote(){
    return frame.markets[+$("town").value].quotes.find(q=>q[0]===$("good").value);
  }
  function reset(){
    for(const [id,,v] of fields) $(id).value=v??"";
    $("road").value="";$("close").checked=false;stockInput();
  }
  function invalidate(){
    stop();$("out").replaceChildren();status("Ready to compare against the frozen snapshot.");
  }
  function goods(){
    const i=+$("town").value,old=$("good").value;
    const ids=boards?frame.markets[i].quotes.map(q=>q[0]):frame.goods.map(g=>g.id);
    choices("good",ids.sort().map(g=>[g,title(g)]));
    if(ids.includes(old))$("good").value=old;
    else if(ids.includes("ore"))$("good").value="ore";
    if(!boards)choices("dest",frame.towns.flatMap((t,j)=>i!==j&&t.dimension===frame.towns[i].dimension?[[j,t.name]]:[]));
  }
  function capture(s,source){
    if(!s || !(s.markets?.length || (s.version===1 && s.towns?.length && s.goods?.length)))throw Error("No usable market snapshot.");
    const listing=Array.isArray(s.markets);
    if(listing?!s.markets.every(m=>m.quotes?.length&&m.quotes.every(q=>typeof q?.[0]==="string")):
      !s.goods.every(g=>typeof g?.id==="string")||!s.towns.every(t=>typeof t?.name==="string")||!Array.isArray(s.links))
      throw Error("Missing market, good or link data.");
    stop();frame=structuredClone(s);boards=listing;
    $("lab").hidden=false;
    $("advanced").hidden=$("help").hidden=boards;
    $("stamp").textContent=(s.sample?"Sample · ":"")+source+" · Day "+s.day+" · Frozen until recaptured";
    const places=frame.markets??frame.towns;
    for(const t of places)if(!t.name?.trim()){
      t.name=[t.dimension,Number.isFinite(t.x)&&Number.isFinite(t.z)?"X "+t.x+" · Z "+t.z:""].filter(Boolean).join(" · ")||"Unknown Location";
    }
    choices("town",places.map((t,i)=>[i,t.name]));
    goods();reset();invalidate();
    if(boards)publicMarket();
    else {
      status("Local simulation only. The game and live database stay unchanged.");
      if(s.sample&&options.demo){$("days").value=3;$("stock").value=50;compare();}
    }
  }
  function plot(series,names,xlabel,ylabel){
    const all=series.flat().filter(([x,y])=>Number.isFinite(x)&&Number.isFinite(y));
    if(!all.length)return "<p>No measurements available.</p>";
    const xs=all.map(a=>a[0]),ys=all.map(a=>a[1]),xmin=Math.min(...xs),xmax=Math.max(...xs);
    const lo=Math.min(...ys),hi=Math.max(...ys),pad=(hi-lo||Math.max(1,Math.abs(hi)))*.1;
    const x=v=>86+520*(v-xmin)/(xmax-xmin||1),y=v=>205-184*(v-lo+pad)/(hi-lo+2*pad);
    const lines=series.map((points,i)=>points.filter(([,v])=>Number.isFinite(v)).map(([a,b],j)=>
      '<circle cx="'+x(a)+'" cy="'+y(b)+'" r="'+(points.length<12?3:1.6)+'" fill="'+(i?"#79e1cf":"#edcf90")+'"><title>'+esc(names[i])+' · '+fmt(a)+' / '+fmt(b)+'</title></circle>').join("")+
      '<path stroke="'+(i?"#79e1cf":"#edcf90")+'" stroke-width="2.4" '+(i?'stroke-dasharray="6 4"':'')+' fill="none" d="'+
      points.map(([a,b],j)=>Number.isFinite(b)?(j&&Number.isFinite(points[j-1][1])?"L":"M")+x(a)+","+y(b):"").join("")+'"/>').join("");
    return '<p><span class="gold">━ '+esc(names[0])+'</span>　'+(names[1]?'<span class="sea">┄ '+esc(names[1])+'</span>':'')+
      ' · '+esc(ylabel)+'</p><svg viewBox="0 0 630 245" role="img" aria-label="'+esc(ylabel)+' by '+esc(xlabel)+'"><g fill="#bccbd0" font-size="14">'+
      [...new Set([lo,(lo+hi)/2,hi])].map(v=>'<path stroke="#414e54" d="M86 '+y(v)+'H606"/><text x="80" text-anchor="end" y="'+(y(v)+5)+'">'+fmt(v)+'</text>').join("")+
      '<text x="86" y="232">'+fmt(xmin)+'</text><text x="346" y="232" text-anchor="middle">'+esc(xlabel)+'</text><text x="606" y="232" text-anchor="end">'+fmt(xmax)+'</text></g>'+lines+'</svg>';
  }
  function publicMarket(){
    const [,stock,target,...prices]=quote();
    const price=prices.at(-1),next=Number($("stock").value);
    const ratio=wasm.price_ratio(stock,target),modified=wasm.price_ratio(next,target);
    const n=Array.from({length:65},(_,i)=>i*Math.max(1,stock,next,target*2)/64);
    const a=Array.from({length:61},(_,i)=>(i+4)/16);
    $("out").innerHTML='<section><h2>Stock and Price</h2>'+table(["Measure","Board","Scenario"],[
      ["Units",stock,next],["Price Multiplier",ratio,modified],["Unit Price ≈",price,price*modified/ratio]])+
      plot([n.map(v=>[v,wasm.price_ratio(v,target)])],["Market Price"],"Units in Stock","Multiple of base value")+
      '<p>The estimate holds other conditions fixed and uses the rounded board quote.</p></section><section><h2>Demand Elasticity</h2>'+
      plot([1,0].map(k=>a.map(v=>[v,wasm.demand(k,v)])),["Need","Want"],"Price / Base","Fraction of a portion")+
      '<p>These are the two game demand rules. The public board omits individual appetites and finances.</p></section>';
    status("Public market snapshot · Open a local economy.json for households, trade and macroeconomic scenarios.");
  }
  function timeline(){
    const key=$("metric").value;
    $("timeplot").innerHTML=plot([data.baseline,data.scenario].map(s=>s.map((row,i)=>[i+1,row[key]])),
      ["Baseline","Scenario"],"Day",metrics[key]);
  }
  function draw(){
    const day=+$("day").value;
    $("label").textContent="Day "+day+" of "+data.scenario.length;
    const a=data.baseline[day-1],b=data.scenario[day-1];
    const rows=Object.entries(metrics).map(([k,v])=>[v,a[k],b[k],a[k]==null||b[k]==null?null:b[k]-a[k]]);
    const headings=["Measure","Baseline","Scenario","Δ"];
    const point=b.curves.find(([,s,d],i)=>i>0&&s>=d&&s>0&&d>0&&b.curves[i-1][1]<b.curves[i-1][2]);
    const local=+$("town").value;
    const localGood=$("good").value;
    const context=esc(frame.towns[local].name)+" · "+esc(title(localGood));
    const earlier=day>1?data.scenario[day-2]:null;
    const growth=(x,y)=>y>0?100*(x/y-1):null;
    const trend=earlier?'<p>Daily change · Real GDP '+fmt(growth(b.real,earlier.real))+'% · CPI '+fmt(growth(b.cpi,earlier.cpi))+'%</p>':"";
    const heads=frame.goods.find(g=>g.id===localGood)?.food;
    const utility=heads?"Food comes from common stores. Household purchases exclude shared meals.":"One good at a time, before competing purchases. Needs come first. Wants compete for the remaining purse.";
    const prices=b.markets;
    const routes=frame.links.flatMap(l=>{
      const i=frame.towns.findIndex(t=>t.id===l.a),j=frame.towns.findIndex(t=>t.id===l.b);
      if(i<0||j<0||![i,j].includes(local))return [];
      const [from,to]=prices[i][0]<prices[j][0]?[i,j]:[j,i];
      return [[frame.towns[from].name,frame.towns[to].name,prices[to][0]-prices[from][0],l.cargoPerDay]];
    });
    $("report").innerHTML='<section><h2>'+context+'</h2>'+table(headings,rows.slice(0,7))+
      '<h3>Market Depth</h3>'+plot([1,2].map(k=>b.curves.map(q=>[q[0],q[k]])),["Export Supply","Import Demand"],"Unit Price","All towns · units")+
      '<p>'+(point?'First sampled crossing near '+fmt(point[0])+' beads.':'No positive crossing within the sampled range.')+
      ' Inventory above reserves and shortfalls backed by coin. Actual dispatch also depends on roads, capacity and losses.</p>'+
      table(["Market","Price","Can Ship","Can Fund","Treasury","Wages","Spent"],prices.map((v,i)=>[frame.towns[i].name,...v]))+
      '<h3>Connected Markets at Capture</h3>'+table(["From","To","Gross Gap","Capacity"],routes)+
      '<p>Gross gaps exclude freight and spoilage. Exports and imports count dispatch payments.</p></section>'+
      '<section><h2>Household Choice</h2>'+plot([b.curves.map(q=>[q[0],q[3]])],["Local Demand"],"Unit Price","Units per day")+
      plot([b.curves.map(q=>[q[3],q[4]])],["Utility"],"Units","Diminishing benefit")+
      '<p>'+utility+'</p>'+
      table(["Occupation","Purse","Wage","Output","Needs","Wants","Inputs / Unit","Margin / Unit"],
        b.people.map(([job,p,w,n,need,want,cost,margin,child])=>[child?"Child":title(job||"No modeled trade"),p,w,n,need<0?null:need,want<0?null:want,cost,margin]))+
      '</section><section><h2>World Economy</h2>'+table(headings,rows.slice(7))+
      '<p>GDP measures net output at current and base prices. CPI uses the opening consumption basket. Velocity measures retail spending per town coin. Employment counts adults with modeled output.</p>'+
      trend+'<h3>Value Added by Good</h3>'+table(["Good","Baseline","Scenario"],[...new Set([...Object.keys(a.industries),...Object.keys(b.industries)])].sort().map(g=>[title(g),a.industries[g]??0,b.industries[g]??0]))+
      plot([a,b].map(o=>o.lorenz.map((v,i)=>[100*i/(o.lorenz.length-1),100*v])),["Baseline","Scenario"],"Residents (%)","Share of purse balances (%)")+
      '<p>Lorenz curve of purse balances. Empty purses throughout give no curve.</p></section>';
  }
  function show(){
    $("out").innerHTML='<section><label>Compare Over Time<select id="metric"></select></label><div id="timeplot"></div>'+
      '<label><span id="label"></span><input id="day" type="range" min="1" max="'+data.scenario.length+'" value="'+data.scenario.length+'"></label></section><div id="report"></div>';
    choices("metric",Object.entries(metrics));$("metric").onchange=timeline;$("day").oninput=draw;
    timeline();draw();
    const audit=data.opening;
    const warning=audit?.mismatches?"Opening prices differ for "+audit.mismatches+" of "+audit.quotes+" quotes. ":"";
    status(warning+"Simulated · Day 1 ends at the next dawn. Weather, migration, new construction and player activity are held fixed."+
      (frame.inflation?"":" No inflation census supplied. The price level stays fixed."));
  }
  function compare(){
    if(worker){stop();status("Stopped. Snapshot retained.");return;}
    for(const el of panel.querySelectorAll('input[type="number"]'))if(!el.reportValidity())return;
    if(boards)return publicMarket();
    const change={close:$("close").checked};
    for(const [id,,v] of fields)if($(id).value!=="")change[id]=Number($(id).value);
    if($("road").value){
      if(!$("dest").value)return status("Select another town in this dimension.");
      change.road=$("road").value==="1";change.destination=+$("dest").value;
    }
    const request={snapshot:frame,town:+$("town").value,good:$("good").value,days:+$("days").value,change};
    worker=new Worker(options.worker,options.classic?{}:{type:"module"});
    $("run").textContent="■ Stop";status("Running paired worlds locally…");
    watch=setTimeout(()=>{stop();status("Time limit reached. Try fewer days.");},90000);
    worker.onerror=e=>{stop();status("Worker failed. "+(e.message||"Check the snapshot or try a shorter horizon."));};
    worker.onmessageerror=()=>{stop();status("Could not read the simulation result.");};
    worker.onmessage=({data:result})=>{
      stop();if(result.error)return status(result.error);
      data=result;show();
    };
    worker.postMessage(options.classic?{bytes:options.bytes,request}:{module,request});
  }
  async function latest(){
    try {const [s,label]=await options.latest();capture(s,label);}
    catch(err){status("No current frame. Open a local economy.json or retry. "+err.message);}
  }
  $("pin").disabled=$("file").disabled=true;
  try {
    module=await WebAssembly.compile(options.bytes);
    wasm=(await WebAssembly.instantiate(module)).exports;
  } catch {status("The simulation engine could not load. Reload to retry.");return;}
  $("pin").disabled=$("file").disabled=false;
  $("pin").onclick=latest;
  $("file").onchange=async e=>{
    const file=e.target.files[0];if(!file)return;
    try {
      if(file.size>32*1024*1024)throw Error("Maximum file size is 32 MiB.");
      capture(JSON.parse(await file.text()),file.name);
    }catch(err){status("Cannot open snapshot. "+err.message);}
    $("file").value="";
  };
  panel.querySelector("aside").oninput=e=>{
    if(e.target.id==="town")goods();
    if(boards&&["town","good"].includes(e.target.id))stockInput();
    invalidate();
    if(boards&&$("stock").checkValidity())publicMarket();
  };
  $("reset").onclick=()=>{reset();invalidate();if(boards)publicMarket();};
  $("run").onclick=compare;
  await latest();
}
