// Run with Playwright installed, or set PLAYWRIGHT_MODULE to its index.mjs.
import assert from 'node:assert/strict';
import {routingClient} from './map_routing.mjs';
import {almanac,live} from './almanac.mjs';
import {atlasClient,surface} from './atlas.mjs';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const terrain=[[-16,0,1,'F'.repeat(256)],[0,0,1,'F'.repeat(256)]];
const report={
  updated:Date.now()/1000,saved:1,day:1,date:0,minute:800,weather:'Clear',distance:1250,online:[0,8],
  totals:[2,0,0],sites:[{name:'Salt Bay',kind:'Village',day:0},{name:'Mill',kind:'Village',day:0}],events:[],items:[],
  economy:{markets:[0,1].map(site=>({site,layer:surface,tile:site})),
    routes:[{a:0,b:1,kind:'road',length:16,capacity:8,open:true}]},
  trade:{survey:'abc123',runs:[[0,[-9,8,-9,5,7,5,7,8]]]},
  atlas:{tiles:terrain,walk:[[0,"A"],[1,"A"]],pins:[[0,-9,8],[1,7,8]],territory:{areas:[['Salt Bay','Kingdom of Salt','House Flint',14]],tiles:[[0,256],[1,256]]}}
};
const html=almanac(report);
const browser=await chromium.launch({timeout:90000,channel:process.env.CHROME_CHANNEL||undefined});
try{
  for(const mobile of [true,false]){
    const page=await browser.newPage({viewport:mobile?{width:390,height:844}:{width:1400,height:960},hasTouch:mobile,isMobile:mobile});
    page.setDefaultTimeout(45000);
    const errors=[];
    page.on('pageerror',e=>{errors.push(e);console.error(e)});
    await page.route('**/*',route=>{
      const path=new URL(route.request().url()).pathname;
      if(path==='/world/routing.js')return route.fulfill({contentType:'text/javascript',body:routingClient});
      if(path==='/world')return route.fulfill({contentType:'text/html',body:html});
      if(path==='/world/atlas.js'||path==='/world/live.js')return route.fulfill({
        contentType:'text/javascript',body:path.endsWith('atlas.js')?atlasClient:live
      });
      return route.abort();
    });
    await page.goto('https://example.test/world');
    const q=s=>page.locator(s);
    const press=async s=>mobile?q(s).tap():q(s).click();
    const pressed=s=>q(s).getAttribute('aria-pressed');
    const distance=async()=>{
      await page.waitForFunction(()=>document.querySelector('.distance strong').textContent!=='Routing…');
      return q('.distance strong').innerText();
    };
    const dimension=id=>q('.map-panel select').selectOption(id);
    const dock=await q('.map-dock').boundingBox(),view=await q('.viewport').boundingBox();
    assert(dock.y>=view.y+view.height-1);
    await press('button[data-tool=layers]');
    for(const name of ['Water','Woodland','Control','Settlements','Trade','Survey']){
      const preset='[data-preset='+name+']';
      await press(preset);
      assert.equal(await pressed(preset),'true');
      if(name==='Trade')assert.equal(await q('[data-filter=Trade] small').innerText(),'1');
    }
    await press('[data-filter=Trade]');
    await press('[data-solo=Villages]');
    assert.equal(await pressed('[data-filter=Realms]'),'false');
    await press('[data-solo=Villages]');
    assert.equal(await pressed('[data-filter=Realms]'),'true');
    assert.equal(await pressed('[data-filter=Trade]'),'false');
    await q('[data-opacity=Villages]').fill('40');
    await press('[data-fit=Villages]');
    await press('button[data-tool=inspect]');
    await press('.map-pin[aria-label="Locate Salt Bay"]');
    assert.match(await q('[data-details]').innerText(),/House Flint/);
    await press('[data-to-route]');
    await press('.map-pin[aria-label="Locate Mill"]');
    assert(parseFloat(await distance())>16);
    assert.match(await q('.route-info').innerText(),/% on roads/);
    await press('[data-walk=short]');
    assert.equal(await distance(),'16 blocks');
    await press('[data-fit-plan]');
    await press('[data-visible]');
    assert.equal(await pressed('[data-visible]'),'false');
    await press('[data-clear]');
    assert.equal(await distance(),'0 blocks');
    await press('[data-undo]');
    await dimension('minecraft:the_nether');
    assert.equal(await distance(),'0 blocks');
    await press('[data-add]');
    await q('.viewport').press('ArrowRight');
    await press('[data-add]');
    assert.equal(await distance(),'Incomplete');
    assert.match(await q('.plan-list').innerText(),/Unsurveyed stop/);
    await dimension(surface);
    assert.equal(await distance(),'16 blocks');
    assert.match(await q('.plan-list').innerText(),/Salt Bay/);
    await page.reload();
    await press('button[data-tool=layers]');
    assert.equal(await q('[data-opacity=Villages]').inputValue(),'40');
    await press('[data-reset]');
    assert.equal(await q('[data-opacity=Villages]').inputValue(),'100');
    await press('button[data-tool=route]');
    assert.equal(await distance(),'16 blocks');
    assert.equal(await pressed('[data-walk=short]'),'true');
    await q('.viewport').press('Escape');
    assert(await q('.map-panel').isHidden());
    assert.deepEqual(errors,[]);
    console.log('PASS',mobile?'touch':'desktop','views, visibility, opacity, inspection, planning and dimension storage');
    await page.close();
  }
}finally{await browser.close()}
