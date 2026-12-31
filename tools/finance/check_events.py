"""Public financial events with no participant identities."""
import json
from functools import partial


def market(town, rows, report, project, put):
    # Negative controls must match a valid snapshot first. In particular the
    # previous scenario's economy day cannot date these events.
    branch = dict(town, filings=rows)
    snapshot = project(dict(day=report["day"],towns=[branch,dict(branch,x=32,id="hidden")]),report,{})
    assert snapshot["day"] == report["day"] and put(snapshot["finance"],snapshot=snapshot)==204
    return snapshot, partial(put, snapshot=snapshot)


def sale(town, filings, report, project, put):
    feed,put=market(town,filings,report,project,put)
    entries = feed["finance"]
    assert len(entries)==4
    assert not any(key in json.dumps(feed) for key in ("hidden","n-rival","p-saver","p-junior","p-miller","creditor"))
    row = next(f for f in entries if "transfer" in f)
    assert row["debt"]==10 and row["transfer"]==dict(kind="BOND",principal=8,price=6,promised=10,day=3)
    for invalid in (dict(day=4),dict(price=0),dict(price=5),dict(kind="SAVINGS"),dict(principal=False),
                    dict(promised=6),dict(holder="private"),dict(origin="private")):
        assert put([row | dict(transfer=row["transfer"]|invalid)])==400
    assert put([row | dict(failed=False)])==400
    assert put(entries)==204
    print("PASS executed estate bond sale, depositor privacy and missing or contradictory consideration",flush=True)


def press_receipt(town,press,report,project,put):
    report["day"]=11
    e,put=market(town,press,report,project,put)
    entries=e["finance"]
    bank=entries[1]
    assert len(entries)==2 and bank["shift"]==dict(day=11,role="EDITOR") and bank["fees"]==bank["wages"]==1
    assert not any(k in json.dumps(e) for k in ("n-chief","hidden","secret-diggings","private-harbour","printed","origin"))
    for bad in (dict(fees=0),dict(wages=0),dict(shift=bank["shift"]|dict(origin="secret-diggings")),
                dict(shift=bank["shift"]|dict(ore=48))):
        assert put([bank|bad])==400
    assert put(entries)==204
    print("PASS paid press licence, editor wages and rejection of private origin or quote",flush=True)


def staff_receipt(town,staff,report,project,put):
    report["day"]=11
    e,put=market(town,staff,report,project,put)
    entries=e["finance"]
    assert len(entries)==3 and put(entries)==204
    assert not any(k in json.dumps(e) for k in ("n-chief","n-staff","00000000-0000-001b-0000-0000000000bf","hidden","p-issuer","n-smith","officer"))
    bank=entries[1]
    assert bank["shift"]==dict(day=11,role="UNDERWRITER") and bank["wages"]==1
    assert entries[2]["wages"]==2 and entries[2]["inputs"]==5
    for bad in (dict(worker="n-staff"),dict(role="constructor"),dict(day=12),dict(role=[]),dict(day=False)):
        assert "finance" not in project(dict(day=11,towns=[dict(town,filings=[staff[1]|dict(shift=bank["shift"]|bad)])]),report,{})
        assert put([bank|dict(shift=bank["shift"]|bad)])==400
    assert put([bank|dict(wages=0)])==400
    assert put([entries[2]|dict(shift=bank["shift"])])==400
    assert put(entries)==204
    print("PASS desk payroll from real underwriting, stale identity, invented role, unpaid and future shift rejection",flush=True)


def bridge_receipt(town, filings, report, project, put):
    def feed(rows):
        desk = dict(town,filings=rows)
        return project(dict(day=6,towns=[desk,dict(desk,id="hidden",x=32)]),report,{}).get("finance",[])
    snapshot,put=market(town,filings,report,project,put)
    firms=snapshot["finance"]
    bank = next(f for f in firms if f.get("bridge"))
    assert bank["bridge"]==[7,1] and bank["advance"]["due"]==10 and bank["cash"]==41
    assert not any(k in json.dumps(firms) for k in ("n-b","hidden","depositor","00000000-","rivalDesk"))
    for bad in (dict(bridge=[7,0]),dict(bridge=[7,True]),dict(bridge=[8,1]),dict(bridge=[7,1,"rivalDesk"]),
                dict(advance=bank["advance"]|dict(due=11)),dict(advance=None),dict(terms=[]),dict(failed=True)):
        assert put([bank|bad])==400
        assert not any("bridge" in f for f in feed([filings[0],filings[1]|bad]))
    assert put(firms)==204
    print("PASS branch receipt and linked unsecured bond, no double debt or remote identity",flush=True)


def recruit_receipt(town, filings, report, project, put):
    def feed(rows):
        village=dict(town,filings=rows)
        return project(dict(day=6,towns=[village,dict(village,x=32,id="hidden")]),report,{}).get("finance",[])
    snapshot,put=market(town,filings,report,project,put)
    firms=snapshot["finance"]
    factory=next(f for f in firms if f.get("recruitment"))
    pay=factory["recruitment"]
    assert len(firms)==2 and pay==dict(posted=3,bonus=2,hired=6,wages=4)
    assert not any(k in json.dumps(firms) for k in ("n-director","n-smith","hidden","00000000-","homeTown"))
    for fields in (dict(hired=7),dict(posted=7),dict(wages=0),dict(wages=7),dict(bonus=3),
                   dict(bonus=False),dict(homeTown="private"),dict(worker="private")):
        bad=dict(recruitment=pay|fields)
        assert put([factory|bad])==400
        assert not any("recruitment" in f for f in feed([filings[0],filings[1]|bad]))
    assert put([factory|dict(fees=0)])==400
    assert put(firms)==204
    print("PASS paid vacancy, actual outside hire, bounded wages and hidden home town and family",flush=True)


def factory_receipt(town, filings, report, project, put):
    def visible(rows):
        branch=dict(town,filings=rows)
        return project(dict(day=9,towns=[branch]),report,{}).get("finance",[])
    snapshot,put=market(town,filings,report,project,put)
    firms=snapshot["finance"]
    factory=next(f for f in firms if f.get("batch"))
    r=factory["batch"]
    assert len(firms)==2 and r==dict(day=7,lots=1,bought=1,inputs=8,wages=1,sold=1,gross=21,rent=0)
    assert factory["cash"]==12 and factory["debt"]==0 and factory["events"][0]["result"]=="REPAID"
    assert not any(k in json.dumps(snapshot) for k in ("p-subscriber","p-owner","n-free","n-roster","hidden"))
    for fields in (dict(day=10),dict(wages=2),dict(inputs=9),dict(bought=0),dict(lots=0),dict(lots=2),
                   dict(sold=0),dict(gross=22),dict(rent=2),dict(sold=False),dict(account="private")):
        bad=dict(batch=r|fields)
        assert put([factory|bad])==400,fields
        assert not visible([filings[1]|bad]),fields
    assert put([factory|dict(fees=0)])==400
    assert put([firms[0]|dict(batch=r)])==400
    assert put(firms)==204
    print("PASS dated factory slip, funded shift, bond repayment, undiscovered branch and invalid shift suppression",flush=True)
