import assert from "node:assert/strict";

// Check statements from the public site. Private parties and destination
// addresses should have disappeared before the snapshot reached the Worker.
export async function eventWalk(p,flags,out,width){
  if(flags.FACTORY){
    const factory=p.locator('details[data-sector="FACTORY"]');
    await factory.locator("summary").click();
    const shift=factory.locator(".batch");
    assert(await shift.isVisible());
    assert.match(await shift.innerText(),/Production · Day 7/);
    const links=await shift.getByRole("link").evaluateAll(list=>list.map(a=>a.getAttribute("href")));
    assert.deepEqual(links,["?market=Salt%20Bay&good=ore","?view=routes&market=Salt%20Bay"]);
    assert(await shift.getByRole("link").evaluateAll(list=>list.every(a=>a.offsetHeight>=44)));
    assert(await shift.locator(".batchRoute").evaluate(a=>getComputedStyle(a).flexDirection==="row"));
    const slip=shift.getByRole("table",{name:"Last Shift"});
    const values=await slip.getByRole("img").evaluateAll(rows=>rows.map(r=>r.getAttribute("aria-label")));
    assert.deepEqual(values,["21 garnet beads","minus 8 garnet beads","minus 1 garnet bead","minus 1 garnet bead","11 garnet beads"]);
    assert(await shift.evaluate(el=>el.scrollWidth<=el.clientWidth+1));
    assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
    await shift.scrollIntoViewIfNeeded();
    if(out)await shift.screenshot({path:out+"/shift-"+width+".png"});
    return;
  }
  if(flags.RECRUIT){
    await p.locator("[name=book]").selectOption("News");
    await p.locator("[name=q]").fill("Outside Hire");
    const employer=p.locator("#filings details:visible");
    assert.equal(await employer.count(),1);
    assert.equal(await employer.getAttribute("data-day"),"6");
    if(!await employer.evaluate(d=>d.open))await employer.locator("summary").click();
    const work=await employer.locator(".recruitment").innerText();
    assert(work.includes("Outside Hire")&&work.includes("Posted day 3")&&work.includes("+2 per lot")&&work.includes("4 paid"));
    assert(!(await p.locator("body").innerText()).includes("n-director"));
    assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
    if(out)await p.screenshot({path:out+"/recruitment-"+width+".png",fullPage:true});
    return;
  }
  if(flags.RELAY){
    await p.locator("[name=book]").selectOption("Banks");
    await p.locator("[name=q]").fill("bridge bond");
    const bank=p.locator("#filings details:visible");
    assert.equal(await bank.count(),1);
    if(!await bank.evaluate(d=>d.open))await bank.locator("summary").click();
    const report=bank.locator(".bridge");
    const table=report.getByRole("table",{name:"Branch Cash Flow"});
    const amounts=await table.getByRole("cell").allTextContents();
    assert.deepEqual(amounts,["10","13","12","8"]);
    assert.match(await report.innerText(),/Bridge Bond · Signed.*7 principal/);
    assert(!(await p.locator("body").innerText()).includes("n-depositor"));
    assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
    if(out)await p.screenshot({path:out+"/bridge-bond-"+width+".png",fullPage:true});
    return;
  }
  const press=flags.PRESS;
  const {ESTATE}=flags;
  const role=ESTATE?"Receiver Sale":press?"Editor":"Underwriter";
  const day=ESTATE?"3":"11";
  await p.locator("[name=book]").selectOption("News");
  await p.locator("[name=q]").fill(role);
  const filed=p.locator("#filings details:visible");
  assert.equal(await filed.count(),1);
  assert.equal(await filed.getAttribute("data-day"),day);
  if(!await filed.evaluate(d=>d.open))await filed.locator("summary").click();
  const terms=await filed.locator(ESTATE?".receiverTransfer":".deskWork").innerText();
  assert(terms.includes(role)&&terms.includes("Day "+day));
  if(ESTATE)assert(terms.includes("6 paid")&&terms.includes("collect 10 if")&&terms.includes("Depositors rank ahead"));
  else assert(terms.includes(press?"1 plus wages":"new shares"));
  if(press)assert(!(await p.locator("body").innerText()).includes("secret-diggings"));
  assert(!(await p.locator("body").innerText()).includes("n-staff"));
  assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
  if(out)await p.screenshot({path:out+(ESTATE?"/estate-":press?"/editor-":"/underwriter-")+width+".png",fullPage:true});
}
