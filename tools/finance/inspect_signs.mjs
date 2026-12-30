import assert from "node:assert/strict";

export async function signWalk(p,out,width){
  const noLegend=async()=>{
    assert.equal(await p.locator(".chart .key").count(),0);
    assert.equal(await p.locator("#ledger + .key,.chart .heading img.bead").count(),0);
    assert.doesNotMatch(await p.locator(".chart .heading").first().innerText(),/100\s*=\s*1/);
  };
  await noLegend();
  const tabs=p.getByRole("group",{name:"Finance Shortcuts"});
  const button=name=>tabs.getByRole("button",{name,exact:true});
  const book=p.locator("[name=book]");
  const screenshot=async name=>{
    if(out)await p.screenshot({path:out+"/"+name+"-"+width+".png",fullPage:true});
    assert(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
    assert(await p.locator("#filings").evaluate(el=>el.scrollWidth<=el.clientWidth+1));
  };
  assert.equal(await button("Stocks").getAttribute("aria-pressed"),"true");
  const targets=await tabs.getByRole("button").evaluateAll(all=>all.map(el=>{
    const {width,height}=el.getBoundingClientRect();
    return width>=44 && height>=44 && el.scrollWidth<=el.clientWidth+1;
  }));
  assert.deepEqual(targets,Array(width<681?4:8).fill(true));
  await p.waitForFunction(()=>[...document.querySelectorAll("img.deskSign")].every(i=>i.complete));
  assert(await p.evaluate(()=>[...document.querySelectorAll("img.deskSign")].every(i=>
    i.naturalWidth===16&&i.naturalHeight===16&&i.alt===""&&i.getAttribute("aria-hidden")==="true")));
  const hoardRow=p.locator('details[data-sector="HOARD"] summary');
  assert.equal(await hoardRow.getByRole("img",{name:"4 garnet beads"}).count(),1);
  assert.equal(await hoardRow.getByRole("img",{name:"0 garnet beads"}).count(),1);
  assert.equal(await hoardRow.locator(".compact").isVisible(),width<=480);
  await screenshot("register");
  await button("Banks").focus();
  await p.keyboard.press("Enter");
  assert.equal(await book.inputValue(),"Banks");
  const hoard=p.locator("#filings details:visible");
  assert.equal(await hoard.count(),1);
  assert.match(await hoard.innerText(),/Formerly Lehman Brother's/);
  await hoard.locator("summary").click();
  assert.match(await hoard.locator(".ledgerPath").innerText(),/Stocks.*c1/);
  assert.match(await hoard.locator(".deskRates").innerText(),/Available/);
  assert.equal(await hoard.locator(".deskRates .deskSign").count(),8);
  assert.equal(await hoard.getByRole("table",{name:"Ownership"}).locator(".beadSum").count(),0);
  assert.equal(await hoard.getByRole("table",{name:"Capital"}).locator(".beadSum").count(),4);
  await screenshot("hoard-desk");
  await button("Options").click();
  assert.equal(await book.inputValue(),"Options");
  await noLegend();
  await p.reload();
  assert.equal(await button("Options").getAttribute("aria-pressed"),"true");
  assert.equal(await p.locator("#chains .chain:visible").count(),1);
  await button("Contracts").click();
  assert.equal(await book.inputValue(),"All");
  const swap=p.locator('#contracts [data-kind="SWAP"]');
  assert.equal(await swap.locator("a .deskSign").getAttribute("src"),"/economy/desk/ore.png");
  assert.equal(await swap.locator(".beadSum").count(),2);
  await Promise.all([
    p.waitForURL(url=>url.searchParams.get("market")==="Salt Bay"&&url.searchParams.get("good")==="ore",
      {waitUntil:"domcontentloaded"}),swap.locator("a").click()
  ]);
  await p.waitForFunction(()=>document.querySelector("#prices").getAttribute("aria-pressed")==="true"&&
    document.querySelector("[name=market]").value==="Salt Bay");
  assert.equal(await p.locator("[name=market]").inputValue(),"Salt Bay");
  assert.equal(await p.locator("[name=good]").inputValue(),"ore");
  assert.equal(await p.locator('tr[data-good="ore"]:visible .good img').getAttribute("src"),"/economy/desk/ore.png");
  assert(!(await tabs.isVisible()));
  await noLegend();
  await p.locator("#connections").click();
  await noLegend();
  await p.locator("#prices").click();
  await p.goBack();
  await button("Contracts").waitFor();
  assert.equal(await book.inputValue(),"All");
  await p.locator('[name=q]').fill("widows");
  await button("Stocks").click();
  // A text search includes the fund which discloses a holding in the venture.
  assert.equal(await p.locator("#filings details:visible").count(),2);
  assert.equal(await p.locator("#filings details:visible[data-sector=VENTURE]").count(),1);
  assert.equal(await p.locator("#filings details:visible[data-sector=INDEX]").count(),1);
  assert.equal(await p.locator('[name=q]').inputValue(),"widows");
  await book.selectOption("Compare");
  assert.equal(await p.locator("#hint img.bead").count(),2);
  assert.equal(await tabs.locator('[aria-pressed="true"]').count(),0);
}
