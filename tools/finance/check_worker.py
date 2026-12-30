"""Feed the actual Java probe's final JSON line through the public exporter and local HTTPS Worker."""
import json
import os
from pathlib import Path
import secrets
import sys
import tempfile
import requests

root = Path(__file__).resolve().parents[2]
sys.path[:0] = [str(root/'launcher/delivery'), str(root/'server')]
from test_delivery import worker
from world_economy import project


def check(path, filings, contracts, works, inspect=False, credit=None, circles=(), assay=None, cascade=None, squeeze=None, hire=None, group=None, bridge=None, court=None, crown=None, timeseries=None, probate=None, marine=None, week=None, labour=None, ground=None, staff=None, hunt=None, output=None, outfit=None, ballot=None, pairs=None):
    world = secrets.token_urlsafe(48)
    report = dict(day=2, date=0, minute=800, distance=1250, online=[1,8], saved=1, weather='Clear', totals=[1,1,1],
                  sites=[dict(name='Salt Bay', kind='Village', day=1)], events=[], items=[],
                  atlas=dict(tiles=[[-16,0,1,'E'+'.'*255]], pins=[[0,-15,0]], limited=False))
    town = dict(id='private', name='Salt Bay', dimension='minecraft:overworld', x=-16, z=0, filings=filings,
                market=[dict(good='ore', stock=3.75, target=7, price=10)])
    raw = dict(day=2, towns=[town, dict(town, x=32, id='hidden')])
    e = report['economy'] = project(raw, report, {})
    assert len(e['finance']) == len(filings) and 'private' not in json.dumps(e)
    with worker(path, 'launcher', secrets.token_urlsafe(48), world=world) as (publisher, player):
        if inspect:
            import hashlib
            logo=(root/'pack/config/fancymenu/assets/exilecraft_logo.png').read_bytes()
            publisher.call("PUT", "native/exilecraft_logo.png", logo,
                           headers={"X-Content-SHA256": hashlib.sha256(logo).hexdigest()})
        site = player.endpoint.removesuffix('/v1/')
        session = requests.Session()
        session.verify = str(path/'cert.pem')

        def put(items):
            return session.put(site+'/v1/world/snapshot', json=report | dict(economy=e | dict(finance=items)),
                               headers={'Authorization':'Bearer '+world}).status_code

        rows = e['finance']
        for bad in [dict(market=1), dict(kind='constructor'), dict(desk=[1, 25, "name"]), dict(basket=[[3,1,0]]), dict(owner='private'), dict(terms=[['CALL','secret',1,1,1,3,False]])]:
            assert put([rows[0] | bad]) == 400
        assert rows[0]['desk'][5]==0
        for hidden in ["address",True,[],rows[0]["income"]+1]:
            assert put([rows[0] | dict(desk=rows[0]["desk"][:5]+[hidden])])==400
        assert rows[1]['plant']==[1,0,0]
        for bad in [[0,0,0],[10,7,4],[1,17,2],[1,7,10],[1,0,0,"n-builder"]]:
            assert put([rows[1] | dict(plant=bad)])==400
        assert put([rows[0] | dict(plant=[1,0,0])])==400
        book=rows[1]["common"]
        level=book["desks"][0]
        assert level[0]==1 and level[2]==book["ask"] and level[-1]==20
        for bad in [[*level,"private"],[0,*level[1:]],[*level[:2],0,*level[3:]],[*level[:-1],100]]:
            assert put([rows[1] | dict(common=book | dict(desks=[bad]))])==400
        assert put([rows[1] | dict(common=book | dict(desks=[level,level]))])==400
        assert put([rows[0] | dict(desk=[0,30,0,40,0])])==400
        assert put(rows*2)==400 and put(rows)==204
        html = session.get(site+'/economy?view=finance').text
        assert "The address is sealed. The postage is public." in html
        assert 'Filing Desk №1' in html and 'The Eternal Hoard' in html and "Formerly Lehman Brother's" in html and 'Widows’ Walk' in html
        assert session.get(site+'/world/snapshot.json').json()['economy']['finance']==rows
        print('PASS real Java filings → exporter → HTTPS Worker. Private fields and hidden markets rejected.', flush=True)
        civic=project(dict(day=2,towns=[dict(town, filings=works)]), report, {})['finance']
        assert len(civic)==len(rows)+2 and put(civic)==204
        assert 'n-smith' not in json.dumps(civic) and 'shop-owner' not in json.dumps(civic)
        assert civic[0]['steward'] in ('TITHE','VELLUM')
        assert civic[0]['events'][0]==dict(day=2,kind='SAVINGS',writer=True,result='RETURNED')
        event=civic[-1]['events'][0]
        assert event==dict(kind='WRIT',result='DELIVERED',writer=False,day=2)
        for bad in [dict(writer=1),dict(holder='private'),dict(kind='LOAN'),dict(result='constructor'),dict(day=3)]:
            assert put([civic[-1] | dict(events=[event | bad])])==400
        assert put([civic[0] | dict(steward='private')])==400
        assert put([civic[-1] | dict(steward='TITHE')])==400
        assert put([civic[-1] | dict(events=[event]*6)])==400
        print('PASS bounded institutional settlements and named Hoard mandate without counterparties',flush=True)
        voyage=civic[-1]['voyage']
        assert voyage==dict(result="KIN",day=2,award=24,wages=6,restitution=8,fee=2)
        for bad in [dict(result="LAPSED"),dict(wages=8),dict(restitution=7),dict(officer="name"),dict(site=2)]:
            assert put([civic[-1] | dict(voyage=voyage | bad)])==400
        print("PASS filed expedition, wage and prior claim arithmetic and evidence secrecy", flush=True)
        store=civic[-2]
        assert store['plant']==[1,6,9]
        assert store['counter']['earned']==6 and store['counter']['gross']==121
        for bad in [dict(shop='private'),dict(keeper='private'),dict(earned=7),dict(end=10)]:
            assert put([store | dict(counter=store['counter'] | bad)])==400
        for bad in [[11,0], [0,5], [True,0], ['name',0]]:
            assert put([store | dict(corporate=bad)])==400
        print('PASS counter receipts and ownership without keeper or shareholder identities', flush=True)
        incident=civic[0]['incidents'][0]
        assert incident==dict(cause='FLOOD',day=2,lost=18,paid=12)
        assert "underwriter" not in json.dumps(civic)
        warning=civic[0]["incidents"][-1]
        assert warning==dict(cause="BEAST",day=2,lost=0,paid=0)
        for bad in [dict(lair=3),dict(lost=1),dict(paid=1),dict(officer="private")]:
            assert put([civic[0] | dict(incidents=[warning | bad])])==400
        for bad in [dict(beneficiary='private'),dict(cause='SACK'),dict(paid=19),dict(lost=-1),dict(day=3),dict(cause='constructor')]:
            assert put([civic[0] | dict(incidents=[incident | bad])])==400
        print('PASS capped loss, hidden writer and invalid incident rejection', flush=True)
        notice=civic[0]['project']
        assert notice['received']==2550 and notice['principal']==3 and notice['lender']==0
        html=session.get(site+'/economy?view=finance&book=Works').text
        assert 'Food Relief' in html and '2.55' in html and 'private-source' not in html
        for bad in [dict(beneficiary="private"), dict(good="secret"), dict(received=3001), dict(interest=-1),
                    dict(status="DEFAULT"), dict(lender="private"),dict(need="constructor")]:
            assert put([civic[0] | dict(project=notice | bad)])==400
        print('PASS public works, delivery losses, inconsistent maturity and private-field rejection', flush=True)
        if inspect:
            import subprocess
            subprocess.run(['node', inspect, site], check=True, env=dict(os.environ, WORKS='1'))
        extra = project(dict(day=2, towns=[dict(town, filings=contracts)]), report, {})['finance']
        assert len(extra)==len(rows) and put(extra)==204
        html = session.get(site+'/economy?view=finance&book=Options').text
        assert 'Grain Shortfall' in html and 'smaller heroes' in html
        grain=dict(cause='GRAIN',day=2,lost=0,paid=0,harvest=dict(source="FIELD",observed=1,before=8,after=3))
        assert extra[0]['incidents'][0]==grain
        for bad in (dict(farm="private"),dict(lost=1),dict(paid=1)):
            assert put([extra[0] | dict(incidents=[grain | bad])])==400
        print('PASS grain receipts, field identity and false insurance rejection',flush=True)
        assert 'Cargo Shortfall' in html and 'Delivery receipts' in html
        for bad in [dict(lost=0),dict(paid=1),dict(origin='hidden')]:
            freight=dict(day=2,cause="FREIGHT",lost=2,paid=0)
            assert put([extra[0] | dict(incidents=[freight | bad])])==400
        assert html.count('data-group="Options"')==2 and '10.00% promised for term' in html
        assert '37.50% to maturity if paid' in html and 'investor' not in json.dumps(extra)
        for bad in [[8,0,3], [8,"private",1],[0,0,0]]:
            assert put([extra[0] | dict(terms=[['BOND','beads',1,10,1,8,True,*bad]])])==400
        assert "1 principal paid · 3 due · Daily · Next 1 on day 6" in html
        for bad in ([1,3],[1,True],[1,{}],[1,"owner"],[3,2],[False,1]):
            assert put([extra[-1] | dict(terms=[['LOAN','c2',1,3,1,8,True,*bad]])])==400
        for tail in [0,3,"private",True]:
            assert put([extra[-1] | dict(terms=[['LOAN','c2',1,3,1,8,True,tail]])])==400
        assert put([extra[-1] | dict(terms=[['LOAN','c2',1,3,1,8,False,1]])])==400
        assert 'data-group="Commodities"' in html and 'Equity Basket' in html
        assert put([extra[-1] | dict(basket=[[1,2,0,"private"]])])==400
        print('PASS option chain, bond terms, commodity, index constituents and privacy', flush=True)
        if inspect:
            import subprocess
            subprocess.run(['node', inspect, site], check=True, env=dict(os.environ, CHAIN='1'))
            assert put(rows)==204
            subprocess.run(['node', inspect, site], check=True, env=dict(os.environ, CHAIN=''))
        if circles:
            report["day"]=11
            names={"FAMILY":"Family Bank","GUILD":"Craft Mutual","ORDER":"Order of the Last Garnet"}
            assert len(circles)==len(names)
            for source in circles:
                e=project(dict(day=11,towns=[dict(town,filings=source)]),report,{})
                rows=e["finance"]
                assert not any(who in json.dumps(e) for who in ("n-first","n-second","n-maker"))
                desk=next(f for f in rows if "charter" in f)
                assert desk["common"]["issued"]==3 and desk["cash"]==14
                assert put(rows)==204
                html=session.get(site+'/economy?view=finance').text
                assert names.pop(desk["charter"]) in html and "Lender" in html
                for bad in [dict(charter="secret"),dict(kind="TRADER"),dict(charter=["ORDER"]),dict(spouse="family")]:
                    assert put([desk|bad])==400
            assert not names
            print("PASS three joint bank charters with funded loans, public mandates and no member identity",flush=True)
            if inspect:
                subprocess.run(['node',inspect,site],check=True,env=dict(os.environ,CIRCLE='1'))
        if assay:
            report["day"]=2
            visible=dict(town,filings=assay)
            e=project(dict(day=2,towns=[visible,dict(visible,x=32,id="unseen")]),report,{})
            assert len(e["finance"])==len(assay)==3
            assert not any(key in json.dumps(e) for key in ("n-leader","n-forge","n-miner","n-smith","unseen"))
            row=next(f for f in e["finance"] if f["kind"]=="VENTURE")
            assert row["voyage"]==dict(result="ASSAY",day=2,award=15,wages=3,restitution=0,fee=1)
            assert put([row|dict(terms=[["WRIT","ore",1,15,1,5,False]])])==204
            assert put([row|dict(terms=[["WRIT","ore",2,15,1,5,False]])])==400
            for bad in [dict(worker="private"),dict(result="LOST"),dict(wages=2),dict(restitution=1)]:
                assert put([row|dict(voyage=row["voyage"]|bad)])==400
            assert put(e["finance"])==204
            print("PASS funded ore writ, one visible recovery, forged payment and identity rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,ASSAY="1"))
        if cascade:
            report["day"]=3
            visible=dict(town,filings=cascade)
            e=project(dict(day=3,towns=[visible,dict(visible,x=32,id="unseen")]),report,{})
            assert len(e["finance"])==len(cascade)==4
            assert not any(key in json.dumps(e) for key in ("p-depositor","n-bank","n-forge","n-smith","unseen"))
            row=next(f for f in e["finance"] if "proceeds" in f)
            assert row["failed"] and row["proceeds"]==row["income"]==8 and row["debt"]==1
            for bad in [dict(proceeds=9),dict(failed=False),dict(buyer="private"),dict(proceeds=False)]:
                assert put([row|bad])==400
            assert put(e["finance"])==204
            print("PASS actual receiver proceeds, estate debt, buyer privacy and excessive revenue rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,CASCADE="1"))
        if staff:
            report["day"]=11
            register=dict(town,filings=staff)
            e=project(dict(day=11,towns=[register,dict(register,x=32,id="hidden")]),report,{})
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
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,STAFF="1"))
        if ground:
            report["day"]=2
            register=dict(town,filings=ground)
            e=project(dict(day=2,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==4 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("n-forge","ground-","hidden","district","-337","p-heir"))
            record=entries[0]["ground"]
            assert record==dict(active=True,end=29,ask=0,gross=60,turnover=79,rent=6)
            deed=entries[-1]["terms"][0]
            assert deed==["MORTGAGE","ground",1,3,1,8,True]
            for bad in (dict(parcel=1),dict(holder="private"),dict(rent=7),dict(end=31),dict(ask=True),
                        dict(gross=False),dict(active=1),dict(end=0)):
                assert "finance" not in project(dict(day=2,towns=[dict(town,filings=[ground[0]|dict(ground=record|bad)])]),report,{})
                assert put([entries[0]|dict(ground=record|bad)])==400
            for claims in ([deed,deed],[deed[:2]+[2]+deed[3:]],[["BOND"]+deed[1:]],[deed[:5]+[29,True]]):
                assert put([entries[0],entries[-1]|dict(terms=claims)])==400
            assert put([entries[-1]])==400
            assert put([entries[0]|dict(ground=record|dict(ask=3)),entries[-1]])==400
            assert put(entries)==204
            print("PASS surveyed ground lease, real proceeds and secured debt, no duplicate lien, identity, coordinates or excess rent",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,GROUND="1"))
        if labour:
            report["day"]=11
            register=dict(town,filings=labour)
            e=project(dict(day=11,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==4 and put(entries)==204
            vacancy=entries[0]["incidents"][0]
            assert vacancy==dict(cause="LABOUR",day=11,lost=1,paid=0)
            assert entries[2]["wages"]==4 and entries[2]["debt"]==7
            assert not any(k in json.dumps(e) for k in ("n-hand","n-baker","n-maker","hidden"))
            for altered in (dict(paid=1),dict(lost=0),dict(lost=64),dict(lost=True),dict(worker="private")):
                assert put([entries[0]|dict(incidents=[vacancy|altered])])==400
            assert put(entries)==204
            print("PASS lender-funded contested shift, one idle employer, no invented claim or worker identity",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,LABOUR="1"))
        if week:
            report["day"]=8
            register=dict(town,filings=week)
            report["atlas"]["tiles"].append([0,0,1,"E"+"."*255])
            second=dict(town,x=0,name="Unmarked",id="other",filings=[week[0]|dict(incidents=[warning])])
            unseen=dict(register,x=32,id="hidden",filings=[week[0]|dict(incidents=[incident])])
            e=project(dict(day=8,towns=[register,second,unseen]),report,{})
            entries=e["finance"]
            assert len(entries)==4 and put(entries)==204
            assert entries[-1]["market"]==1 and entries[-1]["incidents"]==[warning]
            assert "FLOOD" not in json.dumps(entries)
            fund=entries[1]
            assert fund["common"]["weekCash"]==2 and fund["preferred"]["weekCash"]==1
            assert entries[2]["common"]["weekCash"]==0
            assert {a["cause"] for a in entries[0]["incidents"]}=={"LEAN","MILL","FREIGHT"}
            for altered in (dict(day=9),dict(actor="private"),dict(cause="constructor")):
                fake=week[0]|dict(incidents=[week[0]["incidents"][0]|altered])
                assert "finance" not in project(dict(day=8,towns=[dict(town,filings=[fake])]),report,{})
                assert put([entries[0]|dict(incidents=fake["incidents"])])==400
            print("PASS local evidence for matched week, private, invalid and future records refused",flush=True)
            assert not any(k in json.dumps(e) for k in ("n-holder","p-client","hidden"))
            for bad in (dict(weekCash=True),dict(weekCash=10),dict(weekCash=-1),
                        dict(daily=[[8,3,1,0],[2,4,2,2]]),dict(daily=[[8,3,1,0]]),dict(weekCash=[2])):
                q=fund["common"]|bad
                assert "finance" not in project(dict(day=8,towns=[dict(town,filings=[week[1]|dict(common=q)])]),report,{})
                assert put([fund|dict(common=q)])==400
            assert put(entries)==204
            print("PASS matched endpoints, preferred payout, real zero, private holdings and excess income rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,WEEK="1"))
            report["atlas"]["tiles"].pop()
        if marine:
            report["day"]=5
            register=dict(town,filings=marine)
            e=project(dict(day=5,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==1 and put(entries)==204 and "hidden" not in json.dumps(e)
            issuer=entries[0]
            accident=issuer["incidents"][-1]
            assert accident==dict(cause="WRECK",day=5,lost=20,paid=20)
            for bad in (dict(incidents=[accident|dict(paid=21)]),dict(incidents=[accident|dict(origin="hidden")]),
                        dict(incidents=[accident|dict(cause="FREIGHT")]),dict(terms=[["CALAMITY","ore",1,8,1,8,False]])):
                assert "finance" not in project(dict(day=5,towns=[dict(town,filings=[marine[0]|bad])]),report,{})
                assert put([issuer|bad])==400
            assert put(entries)==204
            print("PASS marine terms, cash loss and indemnity, hidden origin, overclaim and false freight cover rejected",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,MARINE="1"))
        if probate:
            report["day"]=1
            register=dict(town,filings=probate)
            e=project(dict(day=1,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==3 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("n-banker","p-parent","p-child","hidden","00000000-"))
            bank=entries[1]
            assert bank["probate"]==1
            for bad in (dict(probate=0),dict(probate=True),dict(probate=2),dict(heir="secret"),
                        dict(probate=1,desk=bank["desk"][:4]+[1,0])):
                assert "finance" not in project(dict(day=1,towns=[dict(town,filings=[probate[1]|bad])]),report,{})
                assert put([bank|bad])==400
            assert put([entries[-1]|dict(probate=1,income=1)])==400
            assert put(entries)==204
            print("PASS only earned bank fees, private heirs, invalid probate and double counting rejected",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,PROBATE="1"))
        if timeseries:
            report["day"]=65
            register=dict(town,filings=timeseries)
            e=project(dict(day=65,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==3 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("n-desk","p-owner","hidden","p-client","buyer"))
            fund=entries[1]
            quote=fund["common"]
            assert len(quote["daily"])==28 and quote["daily"][0]==[58,6,2,0] and not quote["tape"]
            assert len(quote["premiums"])==2
            for bad in (dict(daily=[[66,4,2,0]]),dict(daily=[[1,2,1,2]]),dict(daily=[[3,4,2,0]]*2),
                        dict(daily=[[2,4,1,0,"private"]]),dict(premiums=[[58,58,0,4,1,2]]),
                        dict(premiums=[[58,65,2,4,1,2]]),dict(premiums=[[58,65,0,4,1,2]]*9),
                        dict(daily=None),dict(premiums=[[58,65,0,4,1,True]])):
                assert "finance" not in project(dict(day=65,towns=[dict(town,filings=[timeseries[1]|dict(common=quote|bad)])]),report,{})
                assert put([fund|dict(common=quote|bad)])==400
            assert put(entries)==204
            print("PASS stale market, signed premiums, volume, hidden market and malformed history rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,HISTORY="1"))
        if crown:
            report["day"]=3
            register=dict(town,filings=crown)
            e=project(dict(day=3,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==3 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("n-smith","p-original","hidden","kingdom","ruler"))
            bank=entries[-1]
            assert bank["charter"]=="CROWN" and bank["common"]["issued"]==2 and bank["cash"] in (12,13)
            assert entries[1]["debt"]==9 and entries[1]["wages"]==4
            for bad in (dict(ruler="secret"),dict(kind="COOP"),dict(land=2),dict(charter="THRONE")):
                assert "finance" not in project(dict(day=3,towns=[dict(town,filings=[crown[-1]|bad])]),report,{})
                assert put([bank|bad])==400
            assert put(entries)==204
            print("PASS treasury charter, bank service, no government identity, hidden realm and wrong charter rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,CROWN="1"))
        if pairs:
            report["day"]=8
            market=dict(town,filings=pairs)
            e=project(dict(day=8,towns=[market,dict(market,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==4 and sum(len(f["terms"]) for f in entries)==8 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("private","first","second","p-buyer","hidden"))
            for asset,qty in (("beads",1),("p1",1),("c99",1),("ore",1),("p2",5),("c2",11)):
                assert put([entries[1]|dict(terms=[["CALL",asset,qty,4,1,13,False]])])==400
            assert put([entries[-1]])==400
            assert put(entries)==204
            print("PASS paired option series, charter references, separate signed quotes, absent and concealed underlyings",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,PAIRS="1"))
        if ballot:
            report["day"]=1
            market=dict(town,filings=ballot)
            e=project(dict(day=1,towns=[market,dict(market,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==2 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("private","p-backer","p-founder","slate","p-nominee","hidden"))
            assert entries[1]["meeting"]==[3,1] and entries[1]["common"]["issued"]==5
            for meeting in ([1],[0,0],[True,1],[1,2],[6,0],[3,1,2],{"turnout":1},None):
                altered=ballot[1]|dict(meeting=meeting)
                assert put([altered|dict(market=0)])==400
                assert "finance" not in project(dict(day=1,towns=[dict(town,filings=[altered])]),report,{})
            assert put([entries[1]|dict(failed=True)])==400
            assert put(entries)==204
            print("PASS minority coalition, aggregate turnout and policy only, invalid votes and hidden shareholders rejected",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,BALLOT="1"))
        if outfit:
            report["day"]=2
            local=dict(town,filings=outfit)
            e=project(dict(day=2,towns=[local,dict(local,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==4 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("private","n-maker","n-crew","hidden","STRIKE","GRANT","feature"))
            notice=entries[0]["project"]
            assert notice["trial"]==dict(day=2,ore=2) and notice["lender"]==8 and notice["principal"]==6
            rations={k:v for k,v in notice.items() if k!="trial"}|dict(need="QUARANTINE",good="grain")
            assert put([entries[0]|dict(project=rations)])==204
            for bad in (dict(need="TOOLS"),dict(need="QUARANTINE",good="grain"),dict(received=500),dict(trial=False),
                        dict(trial=dict(day=3,ore=0)),dict(trial=dict(day=1,ore=2)),dict(trial=dict(day=2,ore=False)),
                        dict(trial=dict(day=2,ore=1)),dict(trial=dict(day=2,ore=2,site=17))):
                altered=outfit[0]|dict(project=notice|bad)
                assert put([altered|dict(market=0)])==400
                assert "finance" not in project(dict(day=2,towns=[dict(town,filings=[altered])]),report,{})
            assert put(entries)==204
            print("PASS bank loan, funded supply and actual ore split without a survey, wrong dates and invented returns rejected",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,OUTFIT="1"))
        if output:
            report["day"]=3
            record=dict(town,filings=output)
            e=project(dict(day=3,towns=[record,dict(record,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==3 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("private","n-factor","n-crew","hidden","production"))
            event=entries[0]["incidents"][0]
            sample=event["harvest"]
            assert event==dict(cause="GRAIN",day=3,lost=0,paid=0,harvest=dict(source="ANNAL",observed=1,before=8.25,after=0))
            for patch in (dict(before=True),dict(after=False),dict(observed=0),dict(observed=2),dict(after=4.13),
                          dict(before=1),dict(source="constructor"),dict(source="FIELD"),dict(district=9)):
                assert put([entries[0]|dict(incidents=[event|dict(harvest=sample|patch)])])==400
            for bad in (dict(cause="SACK"),dict(paid=1),dict(lost=1),dict(worker="private"),dict(harvest=None)):
                assert put([entries[0]|dict(incidents=[event|bad])])==400
            assert put(entries)==204
            print("PASS actual return, dated evidence, private roster, missing market and mixed scales rejected",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,YIELD="1"))
        if hunt:
            report["day"]=2
            register=dict(town,filings=hunt)
            e=project(dict(day=2,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==3 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("p-officer","p-patron","n-insurer","hunter","quarry","hidden","standing"))
            bounty,company,insurer=entries
            term=["WRIT","hunt",1,24,1,16,False]
            assert bounty["terms"]==[term] and bounty["incidents"][0]["cause"]=="BEAST"
            result=company["voyage"]
            assert result==dict(result="RIVAL",day=2,award=12,wages=3,restitution=0,fee=2,
                                cover=dict(day=2,bounty=24,limit=12,premium=3,paid=9))
            for bad in (dict(policy=8),dict(day=1),dict(premium=2),dict(paid=10),dict(bounty=26),dict(limit=8),dict(paid=False)):
                assert put([company|dict(voyage=result|dict(cover=result["cover"]|bad))])==400
            assert insurer["income"]-insurer["wages"]-insurer["fees"]==-6
            for bad in (dict(hunter="private"),dict(act=4),dict(species="dragon"),dict(town="hidden"),
                        dict(result="constructor"),dict(award=4),dict(wages=2),dict(fee=7),dict(restitution=1)):
                altered=dict(hunt[1],voyage=result|bad)
                assert "finance" not in project(dict(day=2,towns=[dict(town,filings=[altered])]),report,{})
                assert put([company|dict(voyage=result|bad)])==400
            for bad in (["BOND",*term[1:]],["WRIT","hunt",2,*term[3:]],["WRIT","hunt",1,24,7,16,False]):
                assert put([bounty|dict(terms=[bad])])==400
            assert put(entries)==204
            print("PASS Great Hunt, matched wages, real policy loss and funded town commission without disclosing hunters or quarry",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,HUNT="1"))
        if court:
            report["day"]=2
            register=dict(town,filings=court)
            e=project(dict(day=2,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==2 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("p-bearer","p-patron","hidden","testimony"))
            row=entries[1]
            result=row["voyage"]
            assert result==dict(result="HEARING",day=2,award=24,wages=6,restitution=4,fee=2)
            assert row["income"]-row["wages"]-row["fees"]==11
            for bad in (dict(officer="private"),dict(testimony=True),dict(result="KIN"),dict(restitution=8),dict(fee=0)):
                altered=dict(court[1],voyage=result|bad)
                assert "finance" not in project(dict(day=2,towns=[dict(town,filings=[altered])]),report,{})
                assert put([row|dict(voyage=result|bad)])==400
            assert put(entries)==204
            print("PASS public court ruling with private evidence, rejected relabelled and forged prior charges",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,COURT="1"))
        if bridge:
            report["day"]=7
            register=dict(town,filings=bridge)
            e=project(dict(day=7,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==2 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("n-saver","n-banker","hidden","00000000-"))
            bank=entries[1]
            advance=bank["advance"]
            assert bank["failed"] and bank["debt"]==1 and advance["collected"]==4
            for bad in (dict(address="secret"),dict(principal=True),dict(promised=13),dict(promised=8),
                        dict(collected=9),dict(impaired=False),dict(impaired=1),dict(due=22)):
                altered=dict(bridge[1],advance=advance|bad)
                assert "finance" not in project(dict(day=7,towns=[dict(town,filings=[altered])]),report,{})
                assert put([bank|dict(advance=advance|bad)])==400
            assert put([bank|dict(kind="FACTORY")])==400
            assert put(entries)==204
            print("PASS cross-town collection, anonymous bank shortfall and malformed advance rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,BRIDGE="1"))
        if group:
            report["day"]=3
            register=dict(town,filings=group)
            e=project(dict(day=3,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==3 and put(entries)==204
            _,factory,office=entries
            assert factory["parent"]==office["id"] and factory["corporate"]==[3,0]
            assert not any(k in json.dumps(e) for k in ("n-chair","p-original","hidden"))
            assert put([factory])==400
            for bad in ("private", True, 0, 1, factory["id"], [], None):
                assert put([dict(factory,parent=bad),office])==400
            for bad in (dict(failed=True),dict(kind="BANK"),dict(market=1)):
                assert put([factory, office | bad])==400
            assert put(entries)==204
            print("PASS control filing, hidden town, identity, missing and closed board rejection",flush=True)
            if inspect:
                subprocess.run(["node",inspect,site],check=True,env=dict(os.environ,GROUP="1"))
        if hire:
            report["day"]=2
            register=dict(town,filings=hire)
            e=project(dict(day=2,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==len(hire)==2 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("n-alt","n-owner","n-smith","hidden"))
            shift=entries[1]
            assert shift["news"]=="EVENING" and shift["wages"]==4 and shift["inputs"]==10 and shift["fees"]==2
            for bad in (dict(crew="private"),dict(kind="TRADER"),dict(wages=1),dict(fees=0),dict(income=3)):
                assert put([shift | bad])==400
            assert "Evening workshop hired" in session.get(site+'/economy?view=finance').text
            print("PASS hired shift from two workers, actual costs, hidden town and forged labour rejection",flush=True)
            if inspect:
                subprocess.run(['node',inspect,site],check=True,env=dict(os.environ,HIRE='1'))
        if squeeze:
            report["day"]=5
            register=dict(town,filings=squeeze)
            e=project(dict(day=5,towns=[register,dict(register,x=32,id="hidden")]),report,{})
            entries=e["finance"]
            assert len(entries)==len(squeeze)==6 and put(entries)==204
            assert not any(k in json.dumps(e) for k in ("p-corner","n-chief","hidden"))
            brokers=[f for f in entries if f["kind"]=="BROKER"]
            assert len(brokers)==2 and all(f["fees"]==5 and f["income"]==0 for f in brokers)
            sides=[a for f in brokers for a in f["events"] if a["kind"]=="SHORT" and not a["writer"]]
            assert sorted(a["result"] for a in sides if a["result"]!="SIGNED")==["DEFAULT","RETURNED"]
            for bad in (dict(buyer="private"),dict(result="REPAID"),dict(day=6)):
                assert put([brokers[0] | dict(events=[sides[0] | bad])])==400
            html=session.get(site+'/economy?view=finance').text
            assert html.count("Day 5 · Short")==2 and html.count("Day 4 · Short")==2
            print("PASS two competing shorts, one default, one return, anonymous and visible sides only",flush=True)
            if inspect:
                subprocess.run(['node',inspect,site],check=True,env=dict(os.environ,SQUEEZE='1'))
        if credit:
            report['day']=17
            visible=dict(town,filings=credit)
            hidden=dict(visible,x=32,id="undiscovered")
            e=project(dict(day=17,towns=[visible,hidden]),report,{})
            published=e["finance"]
            assert len(published)==len(credit)==4
            assert not any(name in json.dumps(e) for name in ("n-smith","n-banker","n-worker","undiscovered"))
            works=next(f for f in published if f["kind"]=="FACTORY")
            assert works["wages"]==2 and works["inputs"]==5 and works["debt"]==0
            assert put(published)==204
            html=session.get(site+'/economy?view=finance').text
            alert=dict(cause="BASKET",day=17,lost=0,paid=0)
            assert published[0]["incidents"]==[alert] and "Food Price Surge" in html
            for bad in (dict(holder="private"),dict(lost=1),dict(paid=1),dict(day=18)):
                assert put([published[0] | dict(incidents=[alert | bad])])==400
            print("PASS measured weekly basket, no household or fictitious claim, future observation rejected",flush=True)
            assert "Borrower" in html and "Lender" in html and html.count("Day 17 · Mortgage")==2
            print("PASS real resident mortgage close, one public market, both sides and no identities",flush=True)
            if inspect:
                subprocess.run(['node',inspect,site],check=True,env=dict(os.environ,CREDIT='1'))


if __name__ == '__main__':
    with tempfile.TemporaryDirectory() as folder:
        lines = Path(sys.argv[1]).read_text().splitlines()
        check(Path(folder), json.loads(lines[-1]), json.loads(lines[-2].removeprefix('CONTRACTS ')), json.loads(lines[-3].removeprefix('WORKS ')),
              sys.argv[2] if len(sys.argv)>2 else None,
              next((json.loads(line[7:]) for line in lines if line.startswith("CREDIT ")), None),
              [json.loads(line[7:]) for line in lines if line.startswith("CIRCLE ")],
              next((json.loads(line[6:]) for line in lines if line.startswith("ASSAY ")), None),
              next((json.loads(line[8:]) for line in lines if line.startswith("CASCADE ")), None),
              next((json.loads(line[8:]) for line in lines if line.startswith("SQUEEZE ")), None),
              next((json.loads(line[5:]) for line in lines if line.startswith("HIRE ")), None),
              next((json.loads(line[6:]) for line in lines if line.startswith("GROUP ")), None),
              next((json.loads(line[7:]) for line in lines if line.startswith("BRIDGE ")), None),
              next((json.loads(line[6:]) for line in lines if line.startswith("COURT ")), None),
              next((json.loads(line[6:]) for line in lines if line.startswith("CROWN ")), None),
              next((json.loads(line[8:]) for line in lines if line.startswith("HISTORY ")), None),
              next((json.loads(line[8:]) for line in lines if line.startswith("PROBATE ")), None),
              next((json.loads(line[7:]) for line in lines if line.startswith("MARINE ")), None),
              next((json.loads(line[5:]) for line in lines if line.startswith("WEEK ")), None),
              next((json.loads(line[7:]) for line in lines if line.startswith("LABOUR ")), None),
              next((json.loads(line[7:]) for line in lines if line.startswith("GROUND ")), None),
              next((json.loads(line[6:]) for line in lines if line.startswith("STAFF ")), None),
              next((json.loads(line[5:]) for line in lines if line.startswith("HUNT ")), None),
              next((json.loads(line[6:]) for line in lines if line.startswith("YIELD ")), None),
              next((json.loads(line[7:]) for line in lines if line.startswith("OUTFIT ")), None),
              next((json.loads(line[7:]) for line in lines if line.startswith("BALLOT ")), None),
              next((json.loads(line[6:]) for line in lines if line.startswith("PAIRS ")), None))
