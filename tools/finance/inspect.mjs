// Optional. Run from check_worker.py with a local Playwright installation and Chrome.
const {chromium}=await import(process.env.FINANCE_PLAYWRIGHT||"playwright");
import assert from 'node:assert/strict';
import {mkdirSync} from 'node:fs';
import {createInterface} from 'node:readline';
async function walk(browser,site,flags){
  const out=process.env.FINANCE_SHOTS;
  if(out)mkdirSync(out,{recursive:true});
  for(const width of [1320,390,320]) {
    const p=await browser.newPage({viewport:{width,height:width>600?900:844},ignoreHTTPSErrors:true});
    const errors=[];
    p.on('pageerror',e=>errors.push(e.message));
    p.setDefaultTimeout(60000);
    p.setDefaultNavigationTimeout(180000);
    await p.goto(site+'/economy',{waitUntil:"domcontentloaded"});
    await p.locator('#capital').click();
    if(flags.STAFF||flags.PRESS){
      const press=flags.PRESS;
      const role=press?"Editor":"Underwriter";
      await p.locator("[name=book]").selectOption("News");
      await p.locator("[name=q]").fill(role);
      const filed=p.locator("#filings details:visible");
      assert.equal(await filed.count(),1);
      assert.equal(await filed.getAttribute("data-day"),"11");
      if(!await filed.evaluate(d=>d.open))await filed.locator("summary").click();
      const terms=await filed.locator(".deskWork").innerText();
      assert(terms.includes(role)&&terms.includes("Day 11")&&terms.includes(press?"one bead plus wages":"new shares"));
      if(press)assert(!(await p.locator("body").innerText()).includes("secret-diggings"));
      assert(!(await p.locator("body").innerText()).includes("n-staff"));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      if(out)await p.screenshot({path:out+(press?"/editor-":"/underwriter-")+width+".png",fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.GROUND){
      await p.locator('[name=q]').fill("Market Ground");
      const office=p.locator("#filings details[data-sector=HOARD]:visible");
      await office.locator("summary").click();
      const terms=await office.locator(".ground").innerText();
      assert(terms.includes("Registered to day 29")&&terms.includes("eligible sales this lease 60")&&terms.includes("rent paid 6"));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      if(out)await p.screenshot({path:out+"/ground-"+width+".png",fullPage:true});
      await p.locator("[name=book]").selectOption("Credit");
      const loan=p.locator("#contracts .contract[data-market]:visible");
      assert.equal(await loan.count(),1);
      const text=await loan.innerText();
      assert(text.includes("Mortgage")&&text.includes("Market Ground")&&text.includes("4 due"));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.LABOUR){
      await p.locator("[name=book]").selectOption("Claims");
      const row=p.locator("#claimsList [data-claim]:visible");
      assert.equal(await row.count(),1);
      const text=await row.innerText();
      assert(text.includes("Labour Shortage")&&text.includes("Hiring hall")&&text.includes("1 shift unfilled"));
      assert(!text.includes("beads")&&!text.includes("n-hand"));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      if(out)await p.screenshot({path:out+"/labour-"+width+".png",fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.WEEK){
      const book=p.locator('[name=book]');
      await book.selectOption('Compare');
      const rows=p.locator('#comparison [data-balance]:visible');
      const fund=rows.filter({hasText:"Dragon’s Rest Fund"});
      assert((await fund.innerText()).includes("7d · +25.0%"));
      assert((await rows.filter({hasText:"The Common Basket"}).innerText()).includes("7d · -50.0%"));
      assert((await rows.filter({hasText:"The Eternal Hoard"}).first().innerText()).includes("7d · —"));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/compare-'+width+'.png',fullPage:true});
      const toggle=fund.locator("button[data-reports]");
      assert.equal(await rows.filter({hasText:"The Eternal Hoard"}).locator("button[data-reports]").count(),0);
      assert.equal(await toggle.getAttribute("aria-expanded"),"false");
      await toggle.focus();
      await p.keyboard.press("Enter");
      const context=fund.locator(".interval:visible");
      assert.equal(await toggle.getAttribute("aria-expanded"),"true");
      assert.equal(await context.locator("li").count(),2);
      const detail=await context.innerText();
      assert(detail.includes("Days 2–8")&&detail.includes("Mill Recorded")&&detail.includes("Cargo Shortfall"));
      assert(detail.includes("Delivery receipts")&&detail.includes("2 units short")&&!detail.includes("Lean Season"));
      assert(!detail.includes("Beast Raid")&&!detail.includes("Flood"));
      assert.equal(await context.locator("a").getAttribute("href"),"?market=Salt%20Bay");
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out)await p.screenshot({path:out+"/reports-"+width+".png",fullPage:true});
      assert(await context.evaluate(node=>node.getBoundingClientRect().bottom<=node.closest("#filings").getBoundingClientRect().bottom+1));
      await p.keyboard.press("Space");
      assert.equal(await toggle.getAttribute("aria-expanded"),"false");
      assert(await toggle.evaluate(node=>node===document.activeElement));
      await fund.locator("button[data-open]").click();
      const result=p.locator('#filings details[open][data-sector="FUND"] .sessions');
      assert((await result.first().innerText()).includes("4 → 3 plus 2"));
      assert((await result.last().innerText()).includes("5 → 4 plus 1"));
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.MARINE){
      const book=p.locator('[name=book]');
      await book.selectOption('Other');
      assert((await p.locator("#contracts").innerText()).includes("Marine · cash invoices only"));
      await book.selectOption('Claims');
      const loss=p.locator("#claimsList [data-claim]").filter({hasText:"Shipwreck"});
      assert.equal((await loss.innerText()).split("20 beads").length,3);
      assert((await loss.innerText()).includes("Port invoices"));
      assert.equal(await loss.locator("a").count(),1);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/marine-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.PROBATE){
      await p.locator('[name=book]').selectOption('Banks');
      const bank=p.locator('#filings details[data-sector="BANK"]');
      if(!await bank.evaluate(el=>el.open))await bank.locator("summary").click();
      const fees=bank.locator(".probate");
      assert((await fees.innerText()).includes("1 earned at one bead per succession"));
      await fees.evaluate(el=>el.scrollIntoView({block:"center"}));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/probate-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.HISTORY){
      const issuer=p.locator('#filings details[data-sector="INDEX"]');
      if(!await issuer.evaluate(el=>el.open))await issuer.locator("summary").click();
      const table=name=>issuer.getByRole('table',{name,exact:true});
      assert.equal(await table("Common History").getByRole("row").count(),29);
      assert((await issuer.innerText()).includes("Close 6 · stale"));
      assert((await table("Common History").innerText()).includes("Day 58"));
      const receipts=await table("Common Options").innerText();
      assert(receipts.includes("Call · d58")&&receipts.includes("Put · d58"));
      await issuer.locator(".scrollDays").first().focus();
      await issuer.locator(".sessions").first().evaluate(el=>el.scrollIntoView({block:"start"}));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/history-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.CROWN){
      await p.locator('[name=book]').selectOption('Banks');
      const bank=p.locator('#filings details[data-sector="BANK"]');
      if(!await bank.evaluate(el=>el.open))await bank.locator("summary").click();
      const body=await bank.innerText();
      assert.match(body,/Royal Bank of Last Resort/);
      assert.match(body,/2 common at 10 each/);
      assert.match(body,/Bond\s+Lender\s+Signed/);
      await bank.locator("summary").evaluate(el=>el.scrollIntoView({block:"start"}));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/crown-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.PAIRS){
      const book=p.locator("[name=book]"),expiry=p.locator("[name=expiry]"),status=p.locator("[name=deal]");
      await book.selectOption("Options");
      const row=p.locator("#chains [data-expiry]:visible"),leg=p.locator("#chains [data-leg]:visible");
      assert.equal(await row.count(),6);
      assert.equal(await leg.count(),8);
      assert.equal(await p.locator("#chains .chain:visible").count(),2);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1&&document.querySelector("#filings").scrollWidth<=document.querySelector("#filings").clientWidth+1));
      await expiry.selectOption("13");
      assert.equal(await leg.count(),6);
      await status.selectOption("offer");
      assert.equal(await leg.count(),5);
      await p.reload();
      assert.equal(await expiry.inputValue(),"13");
      assert.equal(await status.inputValue(),"offer");
      const one=row.nth(1);
      assert.match(await one.innerText(),/4 × 1/);
      assert.equal(await one.locator("[data-leg]:visible").count(),2);
      assert.equal(await one.locator("[data-leg=Call] b").innerText(),"3");
      const contrast=await leg.locator("b").evaluateAll(labels=>{
        const channels=css=>css.match(/[0-9.]+/g).map(Number);
        function lum(css){
          const [r,g,b]=channels(css).map(x=>x/255).map(x=>x<=.04045?x/12.92:((x+.055)/1.055)**2.4);
          return .2126*r+.7152*g+.0722*b+.05;
        }
        return labels.map(label=>{
          let surface=label;
          while(surface.parentElement&&channels(getComputedStyle(surface).backgroundColor)[3]===0)surface=surface.parentElement;
          const fg=lum(getComputedStyle(label).color),bg=lum(getComputedStyle(surface).backgroundColor);
          return Math.max(fg,bg)/Math.min(fg,bg);
        });
      });
      assert(contrast.length===5 && Math.min(...contrast)>=4.5,contrast.join(","));
      await one.locator("[data-leg=Call]").focus();
      if(out)await p.screenshot({path:out+"/options-"+width+".png",fullPage:true});
      await p.keyboard.press("Enter");
      assert(await p.locator('#filings details[data-sector="BROKER"]').evaluate(el=>el.open));
      await book.selectOption("Options");
      await status.selectOption("signed");
      assert.equal(await leg.count(),1);
      assert.equal(await leg.locator("b").innerText(),"2");
      await expiry.selectOption("14");
      assert.equal(await leg.count(),0);
      assert.match(await p.locator("#noFilings").innerText(),/No matching options/);
      await p.locator("#prices").click();
      assert.equal(await p.locator("tbody tr:visible").count(),1);
      await p.locator("#capital").click();
      await p.locator("#filters button[type=reset]").click();
      await book.selectOption("Options");
      assert.equal(await leg.count(),8);
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.BALLOT){
      const q=p.locator("[name=q]");
      await q.fill("Receipted Rat");
      const issuer=p.locator("#filings details:visible");
      assert.equal(await issuer.count(),1);
      if(!await issuer.evaluate(d=>d.open)){
        await issuer.locator("summary").focus();
        await p.keyboard.press("Enter");
      }
      const meeting=issuer.locator(".meeting");
      assert.match(await meeting.innerText(),/3 of 5 common votes cast/);
      assert.match(await meeting.innerText(),/Retaining earnings/);
      assert(!(await p.locator("body").innerText()).includes("p-backer"));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      await meeting.evaluate(el=>el.scrollIntoView({block:"center"}));
      if(out)await p.screenshot({path:out+"/meeting-"+width+".png"});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.OUTFIT){
      await p.locator("[name=book]").selectOption("Works");
      const row=p.locator("#worksList [data-project]:visible");
      assert.equal(await row.count(),1);
      const text=await row.innerText();
      for(const value of ["Outfitting Commission","2 / 2","Day 2","1 tool used","2 extra ore","1 to the town","6 advanced","7 beads","Day 8"])assert(text.includes(value),text);
      await p.locator("[name=q]").fill("grain");
      assert.equal(await row.count(),0);
      await p.locator("[name=q]").fill("outfitting");
      assert.equal(await row.count(),1);
      await p.locator("[name=q]").fill("");
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      await row.getByRole("link").focus();
      if(out)await p.screenshot({path:out+"/outfit-"+width+".png",fullPage:true});
      await p.keyboard.press("Enter");
      await p.waitForURL(/market=Salt(%20|\+)Bay/);
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.YIELD){
      await p.locator("[name=book]").selectOption("Claims");
      const row=p.locator("#claimsList [data-claim]:visible");
      assert.equal(await row.count(),1);
      const text=await row.innerText();
      for(const value of ["Grain Shortfall","Annal Return","Days 0–1","8.25","→","0","units","smaller heroes"])assert(text.includes(value),text);
      assert(!(await p.locator("body").innerText()).includes("n-crew"));
      await p.locator("[name=q]").fill("district");
      assert.equal(await row.count(),0);
      await p.locator("[name=q]").fill("annal");
      assert.equal(await row.count(),1);
      await p.locator("[name=q]").fill("");
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
      await row.getByRole("link").focus();
      if(out)await p.screenshot({path:out+"/annal-"+width+".png",fullPage:true});
      await p.keyboard.press("Enter");
      await p.waitForURL(/market=Salt(%20|\+)Bay/);
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.HUNT){
      const book=p.locator("[name=book]");
      await book.selectOption("Expeditions");
      const shown=p.locator("#filings details:visible");
      assert.equal(await shown.count(),1);
      const heading=shown.locator("summary");
      if(!await shown.evaluate(el=>el.open)){
        await heading.focus();
        await p.keyboard.press("Enter");
      }
      const result=shown.getByRole("table",{name:"Writ Settlement"});
      assert.match(await result.innerText(),/Bounty paid\s+12\s+Hunter’s wage\s+[-−]3\s+Signing fee\s+[-−]2\s+Writ proceeds\s+7\s+Insurance premium\s+[-−]3\s+Claim paid\s+9\s+After insurance\s+13/);
      assert.match(await shown.innerText(),/Final blow uncredited/);
      assert.match(await shown.innerText(),/Patron recovered 12/);
      if(width<681)assert(await p.locator("#filings").evaluate(s=>s.scrollHeight<=s.clientHeight+1));
      const offer=p.locator("#contracts [data-kind=WRIT]:visible");
      assert.equal(await offer.count(),1);
      assert.match(await offer.innerText(),/Great Hunt/);
      const query=p.locator("[name=q]");
      await query.fill("Great Hunt");
      assert.equal(await shown.count(),1);
      assert.equal(await offer.count(),1);
      assert.equal(await p.locator("#count").textContent(),"1 venture · 1 writ");
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      await heading.evaluate(el=>el.scrollIntoView({block:"start"}));
      if(out)await p.screenshot({path:out+"/hunt-"+width+".png",fullPage:true});
      await query.fill("Final blow uncredited");
      assert.equal(await offer.count(),0);
      assert.equal(await shown.count(),1);
      await query.fill("Town Treasury");
      assert.equal(await shown.count(),0);
      assert.equal(await offer.count(),1);
      await query.fill("");
      assert(await shown.evaluate(el=>el.open));
      await book.selectOption("All");
      assert.equal(await shown.count(),0);
      assert.equal(await offer.count(),1);
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.COURT){
      const issuer=p.locator('#filings details[data-sector="VENTURE"]');
      if(!await issuer.evaluate(el=>el.open))await issuer.locator("summary").click();
      assert.match(await issuer.innerText(),/restitution 4.*fee 2\s+− court fee 1 = 11 net/);
      await issuer.locator("summary").evaluate(el=>el.scrollIntoView({block:"start"}));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/hearing-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.BRIDGE){
      const bank=p.locator('#filings details[data-sector="BANK"]');
      if(!await bank.evaluate(el=>el.open))await bank.locator("summary").click();
      assert.match(await bank.innerText(),/In Recovery/);
      const statement=bank.getByRole("table",{name:"Branch Advance"});
      assert.match(await statement.innerText(),/Collected\s+4\s+Still due\s+5/);
      await bank.locator("summary").evaluate(el=>el.scrollIntoView({block:"start"}));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/recovery-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.GROUP){
      const issuer=p.locator('#filings details[data-sector="FACTORY"]');
      const board=p.locator('#filings details[data-sector="CORPORATION"]');
      await p.locator('input[name="q"]').fill("Elected Director");
      if(!await issuer.evaluate(el=>el.open))await issuer.locator("summary").click();
      const control=issuer.getByRole("button",{name:/Several Limited Liabilities/});
      assert.match(await issuer.innerText(),/Other charters\s+3/);
      await control.scrollIntoViewIfNeeded();
      if(out&&width!==320)await p.screenshot({path:out+'/control-'+width+'.png',fullPage:true});
      await control.focus();
      await p.keyboard.press("Enter");
      assert(await board.evaluate(el=>el.open&&el.querySelector("summary")===document.activeElement));
      await board.getByRole("button",{name:/The Night Shift/}).click();
      assert(await issuer.evaluate(el=>el.open&&el.querySelector("summary")===document.activeElement));
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.HIRE){
      const issuer=p.locator("#filings details").filter({hasText:"The Night Shift"});
      if(!await issuer.evaluate(el=>el.open))await issuer.locator("summary").click();
      assert.match(await issuer.innerText(),/Two workers paid/);
      const operations=issuer.getByRole("table",{name:"Operations"});
      assert.match(await operations.innerText(),/Net earnings\s+10/);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      await operations.scrollIntoViewIfNeeded();
      if(out&&width!==320)await p.screenshot({path:out+'/evening-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.SQUEEZE){
      const reports=p.getByRole("table",{name:"Recent Settlements",includeHidden:true});
      const issuer=p.locator("#filings details").filter({has:reports.filter({hasText:"Default"})});
      const broker=issuer.filter({hasText:"Borrower"}).first();
      if(!await broker.evaluate(el=>el.open))await broker.locator("summary").click();
      assert.match(await broker.locator("summary .earn").innerText(),/-5/);
      const history=broker.getByRole("table",{name:"Recent Settlements"});
      assert.match(await history.innerText(),/Short[\s\S]*Borrower[\s\S]*Default/);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      await history.scrollIntoViewIfNeeded();
      if(out&&width!==320)await p.screenshot({path:out+'/squeeze-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.CASCADE){
      await p.locator('[name=q]').fill("Receiver Sales");
      const estate=p.locator('#filings details:visible');
      assert.equal(await estate.count(),1);
      await estate.locator("summary").click();
      assert.match(await estate.innerText(),/8 beads included in revenue/);
      assert.match(await estate.innerText(),/Debt remaining · 1/);
      const summary=estate.locator("summary");
      assert.match(await summary.locator(":scope > span").nth(1).innerText(),/1\s*Day 1/);
      assert.match(await summary.locator(":scope > span").nth(2).innerText(),/Closed/);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/estate-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.ASSAY){
      await p.locator('[name=q]').fill("fresh ore");
      const venture=p.locator('#filings details:visible');
      assert.equal(await venture.count(),1);
      await venture.locator("summary").click();
      assert.match(await venture.innerText(),/11 before shift costs/);
      assert.match(await venture.innerText(),/crew bonus 3/);
      assert.match(await venture.innerText(),/Delivered/);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/assay-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.CIRCLE){
      await p.locator('[name=q]').fill("Last Garnet");
      const bank=p.locator('#filings details:visible');
      assert.equal(await bank.count(),1);
      await bank.locator("summary").click();
      assert.match(await bank.innerText(),/mineral rights/);
      assert.match(await bank.innerText(),/Lender/);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/order-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    if(flags.CREDIT){
      assert.equal(await p.locator('#filings details:visible').count(),4);
      for(const [title,role] of [["The Night Shift","Borrower"],["Garnet Trust","Lender"]]){
        await p.locator('[name=q]').fill(title);
        const issuer=p.locator('#filings details:visible');
        assert.equal(await issuer.count(),1);
        if(!await issuer.evaluate(el=>el.open))await issuer.locator('summary').click();
        const record=issuer.getByRole('table',{name:"Recent Settlements"});
        assert.match(await record.innerText(),new RegExp("Mortgage[\\s\\S]*"+role+"[\\s\\S]*Repaid"));
        assert(await record.evaluate(el=>el.scrollWidth<=el.parentElement.clientWidth+1));
        assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
        if(out&&width!==320)await p.screenshot({path:out+'/'+role.toLowerCase()+'-'+width+'.png',fullPage:true});
      }
      await p.locator('[name=q]').fill('');
      await p.locator('[name=book]').selectOption('Claims');
      const shock=p.locator('#claimsList [data-claim]').filter({hasText:'Food Price Surge'});
      assert.match(await shock.innerText(),/25% more than a week ago/);
      assert.match(await shock.innerText(),/three days/);
      assert.equal(await shock.locator('a').count(),1);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/staples-'+width+'.png',fullPage:true});
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    assert.equal(await p.locator('#filings details:visible').count(),flags.WORKS?5:3);
    if(flags.WORKS){
      await p.locator('[name=q]').fill('heirloom');
      const expedition=p.locator('#filings details:visible');
      assert.equal(await expedition.count(),1);
      await expedition.locator('summary').click();
      assert.match(await expedition.innerText(),/8 net/);
      const events=expedition.getByRole("table",{name:"Recent Settlements"});
      assert.match(await events.innerText(),/Delivered/);
      assert(await events.evaluate(el=>el.scrollWidth<=el.parentElement.clientWidth+1));
      if(out&&width!==320)await p.screenshot({path:out+'/venture-'+width+'.png',fullPage:true});
      await p.locator('[name=q]').fill('smelter');
      const store=p.locator('#filings details:visible');
      assert.equal(await store.count(),1);
      await store.locator('summary').click();
      assert.match(await store.innerText(),/6 in commissions/);
      assert.match(await store.innerText(),/6 beads reserved until day 9/);
      await p.locator('[name=q]').fill('');
      await p.locator('[name=book]').selectOption('Works');
      const projects=p.locator('#worksList .project[data-market]:visible');
      assert.equal(await projects.count(),1);
      assert.match(await projects.innerText(),/Food Relief/);
      assert.match(await projects.innerText(),/2.55/);
      assert.match(await projects.innerText(),/Private subscription/);
      if(out&&width!==320)await p.screenshot({path:out+'/works-'+width+'.png',fullPage:true});
      assert(await p.evaluate(()=>document.body.scrollWidth<=innerWidth&&document.querySelector('#filings').scrollWidth<=document.querySelector('#filings').clientWidth+1));
      assert.deepEqual(errors,[]);
      await p.locator('[name=book]').selectOption('Claims');
      const claims=p.locator('#claimsList [data-claim]:visible');
      assert.equal(await claims.count(),4);
      assert.match(await claims.last().innerText(),/Beast Raid/);
      assert.match(await claims.last().innerText(),/Town watch/);
      assert(await p.evaluate(()=>document.body.scrollWidth<=innerWidth));
      assert.match(await claims.first().innerText(),/12 beads/);
      await p.reload();
      assert.equal(await p.locator('[name=book]').inputValue(),'Claims');
      if(out&&width!==320)await p.screenshot({path:out+'/claims-'+width+'.png',fullPage:true});
      await p.locator('[name=q]').fill('flood');
      assert.equal(await claims.count(),1);
      assert(await p.evaluate(()=>document.body.scrollWidth<=innerWidth && document.querySelector('#filings').scrollWidth<=document.querySelector('#filings').clientWidth+1));
      assert.deepEqual(errors,[]);
      await p.close();
      continue;
    }
    await p.locator('#filings summary').nth(1).click();
    assert.equal(await p.locator('#filings details[open]').count(),1);
    const current=p.locator('#filings details[open]');
    for(const title of ['Operations','Capital','Ownership','Common'])
      assert.equal(await current.getByRole('table',{name:title,exact:true}).count(),1);
    assert.match(await current.innerText(),/shares in these trades/);
    const desks=current.getByRole("table",{name:"Common Desks"});
    assert.match(await desks.innerText(),/Ask №1/);
    assert(await desks.evaluate(el=>el.scrollWidth<=el.clientWidth+1));
    if(out&&width!==320&&!flags.CHAIN)await p.screenshot({path:out+'/finance-'+width+'.png',fullPage:true});
    if(out&&width!==320&&!flags.CHAIN){
      await current.getByRole("table",{name:"Operations",exact:true}).evaluate(element=>element.scrollIntoView({block:"start"}));
      await p.screenshot({path:out+'/accounts-'+width+'.png',fullPage:true});
      await desks.evaluate(element=>element.scrollIntoView({block:"start"}));
      await p.screenshot({path:out+'/desks-'+width+'.png',fullPage:true});
    }
    const sizes=await p.evaluate(()=>[document.body.scrollWidth,document.querySelector('#filings').scrollWidth,document.querySelector('#filings').clientWidth]);
    assert(sizes[0]<=width && sizes[1]<=sizes[2]+1);
    await p.locator('[name=q]').fill('hoard');
    assert.equal(await p.locator('#filings details:visible').count(),1);
    await p.locator('[name=q]').fill('notfound');
    assert(await p.locator('#noFilings').isVisible());
    await p.locator('#filters button').click();
    await p.reload();
    assert(await p.locator('#filings').isVisible());
    const book=p.locator('[name=book]');
    await book.selectOption("Compare");
    await p.locator('[name=q]').fill('widows');
    const comparison=p.locator('#comparison [data-balance]:visible');
    assert.equal(await comparison.count(),1);
    await comparison.locator('button[data-open]').click();
    assert.equal(await book.inputValue(),"");
    assert.equal(await p.locator('[name=q]').inputValue(),'widows');
    assert.equal(await p.locator('#filings details[open]:visible').count(),1);
    await p.locator('[name=q]').fill('');
    for(const [kind,n] of Object.entries({Funds:1,Banks:1,News:3})){
      await book.selectOption(kind);
      assert.equal(await p.locator('#filings details:visible').count(),n);
    }
    assert(await p.locator('#filings').getByText("Formerly Lehman Brother's").count());
    await book.selectOption('Funds');
    assert.match(await p.locator('#filings details:visible').textContent(),/Equity Basket|No equity positions/);
    await book.selectOption('Options');
    if(flags.CHAIN){
      assert.equal(await p.locator('#chains .pair[data-expiry]:visible').count(),1);
      assert.equal(await p.locator('#chains [data-leg]:visible').count(),2);
      await p.reload();
      assert.equal(await book.inputValue(),'Options');
      await p.locator('[name=q]').fill('put');
      assert.equal(await p.locator('#chains [data-leg]:visible').count(),1);
      await p.locator('[name=q]').fill('');
      await book.selectOption('All');
      assert.equal(await p.locator('#contracts .contract[data-market]:visible').count(),5);
      if(out&&width!==320)await p.screenshot({path:out+'/terms-'+width+'.png',fullPage:true});
      await book.selectOption('Credit');
      assert.equal(await p.locator('#contracts .contract[data-market]:visible').count(),2);
      assert.match(await p.locator("#contracts").innerText(),/1 principal paid · 3 due · Daily · Next 1 on day 6/);
      await book.selectOption('Claims');
      const crop=p.locator('#claimsList [data-claim]').filter({hasText:'Grain Shortfall'});
      assert.match(await crop.innerText(),/Expedition crews/);
      assert.match(await crop.innerText(),/District Scales/);
      assert.equal(await crop.locator('a').count(),1);
      assert(await p.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth+1));
      const losses=p.locator("#claimsList [data-claim]").filter({hasText:'Cargo Shortfall'});
      assert.match(await losses.innerText(),/2 units/);
      assert.match(await losses.innerText(),/Excluded/);
      if(out&&width!==320)await p.screenshot({path:out+'/freight-'+width+'.png',fullPage:true});
      await book.selectOption('Commodities');
      assert.equal(await p.locator('#contracts .contract[data-market]:visible').count(),1);
      assert(await p.evaluate(()=>document.querySelector('#filings').scrollWidth<=document.querySelector('#filings').clientWidth+1));
    }else assert(await p.locator('#noFilings').isVisible());
    await p.locator('#connections').click();assert(await p.locator('#routes').isVisible());
    await p.locator('#prices').click();assert(await p.locator('#quotes').isVisible());
    assert.deepEqual(errors,[]);
    await p.close();
  }
}

const browser=await chromium.launch({channel:'chrome',headless:true});
try {
  if(process.argv[2]!=="--serial")await walk(browser,process.argv[2],process.env);
  else for await(const line of createInterface({input:process.stdin})){
    const [site,scenario]=JSON.parse(line);
    await walk(browser,site,{[scenario]:true});
    console.log("Responsive",scenario,"1320 390 320");
  }
} finally {await browser.close()}
