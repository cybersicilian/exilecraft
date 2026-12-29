export const chartStyle=`
explorer-map{display:grid;grid-template-columns:minmax(0,1fr) minmax(366px,35%);gap:18px;--height:clamp(474px,calc(100svh - 262px),760px)}
.chart{display:flex;flex-direction:column;min-width:0;min-height:var(--height)}
.layer-bar,.layer-bar label{display:flex;align-items:center;gap:6px}
.layer-bar{padding:5px 12px;min-height:46px;flex-wrap:wrap}
.layer-bar select{max-width:none;color:var(--fg);font-size:15px}
.layer-bar button{color:var(--gold);border:1px solid var(--rule);min-width:34px;justify-content:center}
.layer-bar button:disabled{opacity:.32;cursor:default}
.layer-bar option,.layer-bar optgroup{background:var(--night)}
.overlays,.edit-mark{display:flex;gap:3px;align-items:center;padding:0 8px 6px;flex-wrap:wrap}
.overlays button{flex:1;gap:4px;padding:0 4px;justify-content:center;font-size:12px}
.overlays button[aria-pressed=true]{color:var(--sky);background:#263942;box-shadow:inset 0 -2px var(--sky)}
.overlays button[aria-pressed=false]{text-decoration:line-through;opacity:.75}
.overlays button[data-filter=Invasions]:not(.empty){color:#ffaf91}
.overlays button.empty{color:#aaa699}
.overlays svg{width:16px;height:16px}
.overlays small{font-size:11px}
.edit-mark{font-size:12px;color:var(--dim);gap:6px}
.edit-mark input{border:1px solid var(--rule);padding:0 5px;flex:1;color:white}
.edit-mark button{color:#ffc291}
.chart{container-type:inline-size}
@container(max-width:795px){.overlays button{flex-direction:column;gap:1px;padding:4px 1px;font-size:11px}.overlays small{display:none}}
@container(max-width:495px){.overlays button{flex:1 1 21%;flex-direction:row}.overlays{padding:0 4px 4px}.overlays svg{width:14px}.layer-bar{padding:4px;gap:3px}.layer-bar label>svg{display:none}}
@container(max-width:350px){.overlays button{font-size:10px}.overlays button svg{display:none}}
.map-pin[data-overlay=Invasions]{z-index:2}
.map-pin[data-overlay=Invasions] svg{background:#ff9e7e;border-radius:7px}
.map-pin[data-overlay=Marked] svg{background:#e6b4ff}
.map-pin[data-overlay=Realms] svg{border-radius:5px}
.map-pin[data-overlay=Regions] svg{background:#a6dbbf}
.readout{margin-left:auto;color:var(--dim);font-weight:500;font-size:12px;letter-spacing:0;overflow-wrap:anywhere}
.readout b{color:var(--sky);margin-right:10px}
.directory{display:flex;min-width:0;flex-direction:column;gap:14px;height:var(--height)}
.viewport{flex:1;position:relative;isolation:isolate;overflow:hidden;touch-action:none;cursor:grab;user-select:none;background:radial-gradient(ellipse at 57% 34%,#234051,#102332 78%);border-top:1px solid var(--rule);color:var(--gold)}
.viewport:focus-visible{outline-offset:-3px}
.viewport:active{cursor:grabbing}
.viewport canvas,.mist,.pins{position:absolute;inset:0;width:100%;height:100%;pointer-events:none}
.mist{opacity:.46}
.map-pin,.map-pin:hover{line-height:1.35}
.north,.tools,.fogkey,.ruler{position:absolute;z-index:4}
.north{top:14px;left:16px;width:42px;text-align:center;font:bold 13px Georgia,serif;pointer-events:none}
.north svg{width:42px;display:block}
.tools{top:15px;right:14px;display:grid;gap:3px}
.tools button{display:grid;place-items:center;color:#f4dbac;background:#201f1bf2;border:1px solid #867152;min-width:40px;min-height:40px;padding:0}
.tools button:hover{background:#213c4e;color:var(--gold)}
.tools button:last-child{margin-top:6px}
.ruler,.fogkey{bottom:14px;font:600 12px/1.5 system-ui;color:#e6edf0;background:#0c1c28df;border-radius:4px;padding:5px 9px;pointer-events:none}
.ruler{left:14px;text-align:center}
.ruler i{display:block;border:1px solid;border-top:none;height:5px;opacity:1;background:none}
.fogkey{right:14px;display:flex;align-items:center;gap:7px}
.line-key{position:absolute;left:12px;top:92px;pointer-events:none;display:grid;gap:3px}
.line-key span{background:#081621dc;color:#fff;padding:3px 6px;border-radius:3px;font-size:11px}
.line-key span:before{content:"";display:inline-block;width:22px;vertical-align:middle;margin-right:5px;border-top:3px solid #ffca65}
.line-key span+span:before{border-top:2px dashed #9cf4ff}
.fogkey i{width:12px;height:12px;border:1px solid #b6d3db;background:repeating-linear-gradient(135deg,#496778 0 2px,#163342 2px 4px);opacity:.9}
.map-pin{position:absolute;display:flex;align-items:center;pointer-events:auto;gap:6px;color:#fff;transform:translate(-16px,-33px);padding:0;z-index:1}
.map-pin svg{width:32px;height:32px;padding:5px;color:#142535;background:#ffce85;border:2px solid #ffeaac;border-radius:50%;box-shadow:0 2px 9px #000a}
.map-pin:before{content:"";position:absolute;top:30px;left:11px;border:5px solid transparent;border-top:7px solid #ffda97}
.map-pin span{background:#071824ed;border-radius:4px;padding:4px 8px;font-size:13px;white-space:nowrap;max-width:210px;overflow:hidden;text-overflow:ellipsis}
.map-pin.flip{flex-direction:row-reverse;transform:translate(calc(-100% + 16px),-33px)}
.map-pin.flip:before{right:11px;left:auto}
.map-pin.active,.map-pin:hover,.map-pin:focus-visible{z-index:3}
.map-pin.active svg,.map-pin:hover svg{background:#9af4ff;border-color:white;box-shadow:0 0 0 5px #9af4ff49,0 3px 12px #0009}
.map-pin.distant svg{border-style:dashed;background:#182f40;color:#ffe8af}
.map-pin.distant:before{display:none}
.map-pin.active span{color:#acf6ff}
.map-pin[hidden],.map-pin.small:not(:hover):not(:focus-visible):not(.active) span{display:none}
.unknown{position:absolute;top:45%;width:100%;text-align:center;color:#dee7ed;padding:0 65px;pointer-events:none}
explorer-map.expanded{position:fixed;inset:8px;z-index:99;margin:0;background:var(--night);box-shadow:0 0 0 12px var(--night);grid-template-columns:1fr}
.expanded .directory{display:none}
.expanded .chart{min-height:0}
body:has(.expanded){overflow:hidden}
@media(max-width:830px){
  explorer-map{grid-template-columns:minmax(0,1fr);gap:12px}
  .chart{min-height:0;height:clamp(340px,47svh,492px)}
  .layer-bar{padding:4px 8px;gap:4px}
  .layer-bar select{font-size:14px}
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
`;
