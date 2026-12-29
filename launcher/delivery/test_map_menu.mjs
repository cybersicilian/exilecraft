// Run with Playwright installed, or set PLAYWRIGHT_MODULE to its index.mjs.
import assert from 'node:assert/strict';
import {almanac,live} from './almanac.mjs';
import {atlasClient,surface} from './atlas.mjs';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const terrain=[[-16,0,1,'E'.repeat(256)],[0,0,1,'F'.repeat(256)]];
const report={
  updated:Date.now()/1000,saved:1,day:1,date:0,minute:800,weather:'Clear',distance:1250,online:[0,8],
  totals:[1,0,0],sites:[{name:'Salt Bay',kind:'Village',day:0}],events:[],items:[],
  atlas:{tiles:terrain,pins:[[0,-9,8]],territory:{areas:[['Salt Bay','Kingdom of Salt','House Flint',14]],tiles:[[0,256],[1,256]]}}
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
      if(path==='/world')return route.fulfill({contentType:'text/html',body:html});
      if(path==='/world/atlas.js'||path==='/world/live.js')return route.fulfill({
        contentType:'text/javascript',body:path.endsWith('atlas.js')?atlasClient:live
      });
      return route.abort();
    });
    await page.goto('https://example.test/world');
    const q=s=>page.locator(s),view=q('.viewport'),menu=q('.map-menu'),pin=q('.map-pin[data-overlay=Marked]');
    const saved=()=>page.evaluate(()=>JSON.parse(localStorage.getItem('almanac.localMarks.v1')));
    const action=name=>menu.getByRole('menuitem',{name,exact:true});
    const frame=()=>page.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(()=>resolve()))));
    const camera=()=>q('explorer-map').evaluate(el=>el.camera());
    const right={button:'right'};
    const inBounds=async()=>{
      const box=await view.boundingBox(),m=await menu.boundingBox();
      assert(m&&m.x>=box.x&&m.y>=box.y&&m.x+m.width<=box.x+box.width&&m.y+m.height<=box.y+box.height);
    };
    await frame();
    const data=await camera(),box=await view.boundingBox();
    const x=Math.floor(box.width/2+data.scale*5.5),y=Math.floor(box.height/2+data.scale*2.5);
    await view.click({...right,position:{x,y}});
    await inBounds();
    assert(await action('Realm Details').isVisible());
    assert(!await action('Remove Marker').isVisible());
    await action('Mark Here').click();
    console.log(mobile?'Touch':'Desktop','placed',await saved());
    const input=q('.edit-mark input');
    await input.fill('Coast');
    await input.press('Enter');
    await frame();
    assert.deepEqual(await saved(),[[surface,5,10,'Coast']]);
    if(mobile){
      const r=await pin.locator('svg').boundingBox();
      const client=await page.context().newCDPSession(page);
      await client.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x:r.x+16,y:r.y+16}]});
      await menu.waitFor();
      await client.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});
      await frame();
    }else await pin.locator('span').click(right);
    await inBounds();
    if(process.env.MAP_PREVIEW)await view.screenshot({path:process.env.MAP_PREVIEW+(mobile?'mobile':'desktop')+'.png'});
    assert(await action('Remove Marker').isVisible());
    assert(!await action('Mark Here').isVisible());
    assert(await input.isHidden());
    if(mobile)await action('Rename Marker').tap();
    else await action('Rename Marker').click();
    await input.fill('Cliff');
    await input.press('Enter');
    await frame();
    await pin.focus();
    await page.keyboard.press('Shift+F10');
    await page.keyboard.press('End');
    assert(await action('Remove Marker').evaluate(el=>document.activeElement===el));
    await page.keyboard.press('Escape');
    assert(await menu.isHidden()&&await pin.evaluate(el=>document.activeElement===el));
    await view.focus();
    await page.keyboard.press('ArrowLeft');
    await q('[data-cmd=mark]').click();
    await input.fill('Keep');
    await frame();
    const cliff=pin.filter({hasText:'Cliff'});
    assert.equal((await saved()).length,2);
    await cliff.locator('svg').click(right);
    if(mobile)await action('Remove Marker').tap();
    else await action('Remove Marker').click();
    assert.deepEqual((await saved()).map(m=>m[3]),['Keep']);
    await q('.readout button').click();
    assert.deepEqual((await saved())[1],[surface,5,10,'Cliff']);
    await frame();
    await cliff.focus();await page.keyboard.press('Shift+F10');
    await page.keyboard.press('ArrowUp');await page.keyboard.press('Enter');
    assert.deepEqual((await saved()).map(m=>m[3]),['Keep']);
    await page.reload();
    await frame();
    assert.equal(await pin.count(),1);
    await q('.map-pin[data-overlay=Villages] svg').click(right);
    assert(!await action('Remove Marker').isVisible()&&!await action('Rename Marker').isVisible());
    await action('Realm Details').click();
    assert(await q('.realm-info').isVisible());
    await page.keyboard.press('Escape');
    await view.click({...right,position:{x:5,y:box.height-6}});
    await inBounds();
    await view.click({position:{x:box.width-70,y:box.height/2-20}});
    assert(await menu.isHidden()&&await q('.realm-info').isHidden());
    await pin.locator('svg').click();
    await q('[data-cmd=remove]').click();
    assert.deepEqual(await saved(),[]);
    assert.deepEqual(errors,[]);
    console.log('PASS',mobile?'touch':'desktop','map actions, persistence, undo, public pins, realm and dismissal');
    await page.close();
  }
}finally{await browser.close()}
