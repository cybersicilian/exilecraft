import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

import world_page as web
from world_economy import add_economy, project, MAX_QUOTES


class MarketTest(unittest.TestCase):
    def setUp(self):
        self.tmp = TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.world = Path(self.tmp.name)
        folder = self.world/'exile'
        folder.mkdir()
        self.path = folder/'economy.json'
        self.history = folder/'economy-history.jsonl'
        self.atlas = dict(tiles=[[-16, 0, 1, 'E'+'.'*255]], pins=[[0,-15,0]], limited=False)
        self.report = dict(atlas=self.atlas, sites=[dict(kind='Village', name='Salt Bay')])
        self.item = dict(good='iron_ore', stock=3.75, target=7, price=21, reserve=40)
        self.town = dict(id='private', name='Salt Bay', dimension='minecraft:overworld',
                         x=-16, z=0, treasury=1234, people=['private'], market=[self.item])
        self.raw = dict(version=1, day=12, towns=[self.town], world='private')

    def test_joint_charter(self):
        q=dict(issued=3,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="COOP",cash=14,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[])
        for name in ("GUILD","ORDER"):
            self.town["filings"]=[f|dict(charter=name)]
            self.assertEqual(project(self.raw,self.report,{})["finance"][0]["charter"],name)
        for bad in ["FAMILY", [],"spouse",None,{"name":"private"}]:
            self.town["filings"]=[f|dict(charter=bad)]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_receiver_sale(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        sale=dict(kind="CONVERTIBLE",price=6,principal=8,promised=10,day=4)
        f=dict(id=2,kind="BANK",cash=0,reserve=2,income=0,wages=0,inputs=0,fees=6,debt=10,
               dividends=0,newsDay=3,news="LIQUIDATED",failed=True,common=q,preferred=q,terms=[],transfer=sale)
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["transfer"],sale)
        for change in (dict(price=5),dict(price=False),dict(depositor="hidden"),dict(principal=5),
                       dict(day=13),dict(promised=8),dict(kind=[]),dict(kind="SAVINGS")):
            self.town["filings"]=[f | dict(transfer=sale|change)]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_press_privacy(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        shift=dict(role="EDITOR",day=11)
        f=dict(id=2,kind="BANK",cash=15,reserve=2,income=0,wages=1,inputs=0,fees=1,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],shift=shift)
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["shift"],shift)
        for change in (dict(kind="COOP"),dict(fees=0),dict(wages=0),dict(shift=shift|dict(origin="hidden")),
                       dict(shift=shift|dict(ore=10)),dict(shift=shift|dict(day=13))):
            self.town["filings"]=[f|change]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_institutional_receipts(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        row=dict(day=12,kind="SHORT",writer=True,result="RETURNED")
        f=dict(id=1,kind="HOARD",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],
               events=[row],steward="TITHE")
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["events"],[row])
        for bad in [dict(writer="name"),dict(holder=2),dict(kind="CALL"),dict(result=[]),dict(day=13),dict(kind=[])]:
            self.town["filings"]=[f | dict(events=[row | bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))
        for bad in [dict(events=[row]*6),dict(steward="secret"),dict(events=[row|dict(day=8),row])]:
            self.town["filings"]=[f | bad]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_voyage(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        a=dict(result="KIN",day=12,award=24,wages=6,restitution=8,fee=2)
        f=dict(id=2,kind="VENTURE",cash=1,reserve=2,income=24,wages=6,inputs=0,fees=10,debt=0,
               dividends=0,newsDay=12,news="WRIT",failed=False,common=q,preferred=q,terms=[],voyage=a)
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["voyage"],a)
        for bad in [dict(site=22),dict(officer='secret'),dict(wages=3),dict(result=[]),dict(day=13),dict(fee=12),
                    dict(result="REST"),dict(restitution=9),dict(award=None)]:
            self.town["filings"]=[f | dict(voyage=a | bad)]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_salvage(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        a=dict(result="ASSAY",day=12,award=15,wages=3,restitution=0,fee=1)
        t=['WRIT','ore',1,15,1,15,False]
        f=dict(id=2,kind="VENTURE",cash=46,reserve=2,income=15,wages=5,inputs=1,fees=3,debt=0,
               dividends=0,newsDay=12,news="WRIT",failed=False,common=q,preferred=q,terms=[t],voyage=a)
        self.town["market"]=[dict(self.item,good="ore")]
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["voyage"],a)
        self.town["filings"]=[dict(f,voyage=dict(a,result="LOST",award=0,wages=0))]
        self.assertIn("finance",project(self.raw,self.report,{}))
        for bad in [dict(result="LOST"),dict(worker="private"),dict(wages=4),dict(restitution=1)]:
            self.town["filings"]=[dict(f,voyage=a|bad)]
            self.assertNotIn("finance",project(self.raw,self.report,{}))
        for bad in [['WRIT','c2',*t[2:]],['WRIT','ore',2,*t[3:]],['WRIT','ore',1,8,3,15,False]]:
            self.town["filings"]=[dict(f,terms=[bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_bonded_hunt(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        a=dict(result="PEST",day=12,award=12,wages=3,restitution=0,fee=6)
        t=['WRIT','hunt',1,24,6,15,False]
        f=dict(id=2,kind="VENTURE",cash=12,reserve=2,income=12,wages=3,inputs=0,fees=6,debt=0,
               dividends=0,newsDay=12,news="WRIT",failed=False,common=q,preferred=q,terms=[t],voyage=a)
        def view(**override):
            self.town["filings"]=[f | override]
            return project(self.raw,self.report,{})
        self.assertEqual(view()["finance"][0]["voyage"],a)
        self.assertIn("finance",view(voyage=a | dict(result='RIVAL')))
        self.assertIn("finance",view(voyage=a | dict(result='QUARRY',award=24,wages=6)))
        for bad in (dict(hunter="private"),dict(quarry=[2]),dict(act=4),dict(result="QUARRY"),dict(fee=7),dict(wages=4)):
            self.assertNotIn("finance",view(voyage=a | bad))
        for bad in (['BOND',*t[1:]],['WRIT','hunt',2,*t[3:]],['WRIT','hunt',1,24,7,15,False]):
            self.assertNotIn("finance",view(terms=[bad]))

    def test_linked_writ_policy(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        c=dict(day=12,bounty=25,premium=3,limit=12,paid=10)
        a=dict(result='RIVAL',day=11,award=12,wages=3,restitution=0,fee=2,cover=c)
        f=dict(id=2,kind="VENTURE",cash=14,reserve=2,income=22,wages=3,inputs=0,fees=5,debt=0,
               dividends=0,newsDay=12,news="RECOVERY",failed=False,common=q,preferred=q,terms=[])
        def accepted(result='RIVAL',**patch):
            self.town["filings"]=[dict(f,voyage=a|dict(result=result,cover=c|patch))]
            return "finance" in project(self.raw,self.report,{})
        self.assertTrue(accepted())
        self.assertTrue(accepted(result='CLEAR',limit=8,paid=8))
        self.assertTrue(accepted(result='PEST',paid=0))
        self.assertTrue(accepted(premium=2,paid=0))
        for bad in [dict(paid=9),dict(result='PEST'),dict(result='QUARRY'),dict(premium=2),dict(paid=True),
                    dict(day=10),dict(day=13),dict(policy=3),dict(limit=0),dict(bounty=26),dict(officer='x')]:
            self.assertFalse(accepted(**bad))

    def test_receiver_proceeds(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="TRADER",cash=0,reserve=2,income=8,wages=0,inputs=10,fees=0,debt=1,
               dividends=0,newsDay=12,news="LIQUIDATED",failed=True,common=q,preferred=q,terms=[],proceeds=8)
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["proceeds"],8)
        for bad in [dict(failed=False),dict(buyer="private"),dict(proceeds=True),dict(proceeds=9),dict(proceeds=0)]:
            self.town["filings"]=[f|bad]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_counter(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        c=dict(shop="smelter",end=17,gross=123,earned=6)
        f=dict(id=2,kind="SHOP",cash=1,reserve=2,income=6,wages=2,inputs=0,fees=4,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],counter=c,corporate=[1,0])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["counter"],c)
        for bad in [dict(counter=c | dict(keeper="secret")),dict(counter=c | dict(earned=9)),dict(corporate=[3,0]),
                    dict(counter=c | dict(shop=[])),dict(corporate=["name",0]),dict(kind="BANK"),dict(counter=c | dict(end=20))]:
            self.town["filings"]=[f | bad]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_principal_receipt(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="SHOP",cash=10,reserve=2,income=3,wages=0,inputs=0,fees=0,debt=7,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,
               terms=[["MORTGAGE","c3",1,8,1,13,True,2]])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["terms"],f["terms"])
        for bad in (0,8,True,"witness",[]):
            self.town["filings"]=[f|dict(terms=[f["terms"][0][:-1]+[bad]])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_daily_principal(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        row=["MORTGAGE","c3",1,8,1,16,True]
        f=dict(id=2,kind="SHOP",cash=10,reserve=2,income=3,wages=0,inputs=0,fees=0,debt=5,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,
               terms=[row+[4,8],row[:-1]+[False,0,9]])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["terms"],f["terms"])
        for bad in ([3,8],[9,0],[4,"keeper"],[4,True],[4,13],[4,[]],[False,8]):
            self.town["filings"]=[f|dict(terms=[row+bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_construction(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="SHOP",cash=10,reserve=2,income=3,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],plant=[1,6,13])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["plant"],[1,6,13])
        for bad in [[1,5,13],[2,0,13],[1,6,11],[1,6,13,"foreman"],[True,0,0],[]]:
            self.town["filings"]=[f|dict(plant=bad)]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_evening_shift(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="FACTORY",cash=50,reserve=2,income=26,wages=4,inputs=10,fees=2,debt=0,
               dividends=0,newsDay=2,news="EVENING",failed=False,common=q,preferred=q,terms=[])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["news"],"EVENING")
        for bad in [dict(kind="SHOP"),dict(wages=1),dict(inputs=0),dict(fees=1),dict(income=2),dict(worker="private")]:
            self.town["filings"]=[f|bad]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_transfer_receipts(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=1,kind="HOARD",cash=4,reserve=2,income=3,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],desk=[0,65,0,20,1,2])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["desk"],f["desk"])
        for bad in [3,-1,True,[],{"resident":"secret"}]:
            self.town["filings"]=[f|dict(desk=f["desk"][:-1]+[bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_execution_desks(self):
        level=[1,0,20,4,20]
        q=dict(issued=0,bid=0,ask=20,depth=4,tape=[],desks=[level])
        f=dict(id=1,kind="HOARD",cash=1,reserve=2,income=3,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],desk=[0,65,0,20,1])
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["common"],q)
        for bad in [[level,level],[[*level,"account"]],[[1,0,21,4,20]],[[True,0,20,4,20]],[[1,0,20,5,0]]]:
            self.town["filings"]=[f|dict(common=q|dict(desks=bad))]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_dated_crop_measurements(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=1,kind="HOARD",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[])
        def filed(event):
            self.town["filings"]=[f|dict(incidents=[event])]
            return project(self.raw,self.report,{}).get("finance",[])
        for source,day in (("TOWN",8),("FIELD",7),("ANNAL",6)):
            harvest=dict(source=source,observed=day,before=8,after=4)
            event=dict(cause="CROP",day=8,lost=0,paid=0,harvest=harvest)
            self.assertEqual(filed(event)[0]["incidents"],[event])
            self.assertFalse(filed(event|dict(cause="MILL")))
            for patch in (dict(resident="secret"),dict(before=1),dict(before=10**10),dict(after=4.01),
                          dict(observed=True),dict(observed=day-1),dict(source=[]),dict(after=False),
                          dict(after=-1),dict(after=float("nan")),dict(before=float("inf"))):
                self.assertFalse(filed(event|dict(harvest=harvest|patch)))
            self.assertEqual(bool(filed(event|dict(harvest=harvest|dict(after=0)))),source!="FIELD")
            self.assertEqual(bool(filed(event|dict(harvest=harvest|dict(before=9.25)))),source!="FIELD")
        self.raw["towns"]=[self.town|dict(x=32)]
        self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_public_observations(self):
        q = dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f = dict(id=1,kind="HOARD",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
                 dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[])
        for cause in ("REVOLT","PARTITION","BEAST","LEAN","MILL","CROP","GRAIN","BASKET"):
            hit = dict(cause=cause,day=4,lost=0,paid=0)
            self.town["filings"]=[f | dict(incidents=[hit])]
            self.assertEqual(project(self.raw,self.report,{})["finance"][0]["incidents"],[hit])
            for bad in [dict(lost=1),dict(paid=1),dict(lair=2),dict(heir="private")]:
                self.town["filings"]=[f | dict(incidents=[hit | bad])]
                self.assertNotIn("finance",project(self.raw,self.report,{}))

        freight=dict(cause="FREIGHT",day=4,lost=1,paid=0)
        self.town["filings"]=[f | dict(incidents=[freight])]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["incidents"],[freight])
        for bad in [dict(paid=1),dict(lost=0),dict(origin="unknown")]:
            self.town["filings"]=[f | dict(incidents=[freight|bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

        opening=dict(cause="LABOUR",day=4,lost=2,paid=0)
        self.town["filings"]=[f|dict(incidents=[opening])]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["incidents"],[opening])
        for bad in [dict(paid=1),dict(lost=0),dict(lost=64),dict(lost=True),dict(worker="private")]:
            self.town["filings"]=[f|dict(incidents=[opening|bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_incidents(self):
        q = dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f = dict(id=1,kind="HOARD",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
                 dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[])
        hit = dict(cause="FLOOD",day=4,lost=12,paid=10)
        self.town["filings"]=[f | dict(incidents=[hit])]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["incidents"],[hit])
        for bad in [dict(paid=13),dict(owner="private"),dict(day=13),dict(cause="SACK"),dict(cause=[]),dict(lost=None)]:
            self.town["filings"]=[f | dict(incidents=[hit | bad])]
            self.assertNotIn("finance",project(self.raw,self.report,{}))
        self.town["filings"]=[f | dict(incidents=[hit]*5)]
        self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_local_option_classes(self):
        q=dict(issued=2,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="SHOP",cash=2,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[])
        def listed(kind,asset,size):
            self.town["filings"]=[f|dict(terms=[[kind,asset,size,4,2,14,False]])]
            return project(self.raw,self.report,{}).get("finance",[])
        for a in ["c2","p2"]:
            self.assertTrue(listed("CALL",a,2)[0]["terms"])
        self.assertTrue(listed("PUT","c2",20)[0]["terms"])
        for bad in ("beads","p1","iron_ore",None,[],"p-private"):
            self.assertFalse(listed("PUT",bad,1))
        self.assertFalse(listed("CALL","c2",11))
        self.assertFalse(listed("CALL","p2",5))
        self.assertEqual(listed("CALL","c7",1)[0]["terms"],[])
        f["failed"]=True
        self.assertEqual(listed("CALL","c2",1)[0]["terms"],[])

    def test_common_meeting(self):
        q=dict(issued=4,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=2,kind="SHOP",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="ELECTION",failed=False,common=q,preferred=q,terms=[])
        def publish(result):
            self.town["filings"]=[f|dict(meeting=result)]
            return project(self.raw,self.report,{}).get("finance",[])
        for meeting in ([4,0],[2,1],[0,1]):
            self.assertEqual(publish(meeting)[0]["meeting"],meeting)
        for missing in (None,"private",{},[],[0,0],[5,1],[3,1,"nominee"],[True,0],[4,False],[1,2]):
            self.assertFalse(publish(missing))
        f["failed"]=True
        self.assertFalse(publish([3,1]))

    def test_outfit_and_quarantine(self):
        a=dict(need="OUTFIT",good="tools",units=2,received=1500,day=6,principal=6,interest=1,end=13,
               lender=4,status="FUNDED",repaid=0)
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f=dict(id=1,kind="HOARD",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
               dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[])
        def publish(notice):
            self.town["filings"]=[f | dict(project=notice)]
            return project(self.raw,self.report,{}).get("finance",[])
        rations=a|dict(need="QUARANTINE",good="fish")
        result=dict(day=8,ore=2)
        for notice in (rations,a,a|dict(trial=result),a|dict(trial=dict(day=7,ore=0))):
            self.assertEqual(publish(notice)[0]["project"],notice)
        for bad in (None,[],result|dict(x=1),dict(day=6,ore=0),dict(day=13,ore=0),
                    dict(day=True,ore=2),dict(day=7,ore=1),dict(day=7,ore=False)):
            self.assertFalse(publish(a|dict(trial=bad)))
        for bad in (rations,a|dict(need="TOOLS"),a|dict(good="ore"),a|dict(received=980)):
            self.assertFalse(publish(bad|dict(trial=result)))
        self.raw["day"]=14
        closed=a|dict(status="DEFAULT",repaid=2,trial=result)
        self.assertEqual(publish(closed)[0]["project"],closed)
        self.assertFalse(publish(closed|dict(trial=dict(day=13,ore=2))))

    def test_public_works(self):
        notice = dict(need="FOOD",good="grain",units=4,received=3400,day=6,principal=9,
                      interest=1,end=13,lender=0,status="FUNDED",repaid=0)
        q = dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        f = dict(id=1,kind="HOARD",cash=1,reserve=2,income=0,wages=0,inputs=0,fees=0,debt=0,
                 dividends=0,newsDay=1,news="CHARTER",failed=False,common=q,preferred=q,terms=[],project=notice)
        self.town["filings"]=[f]
        self.assertEqual(project(self.raw,self.report,{})["finance"][0]["project"],notice)
        for bad in [dict(good="ore"),dict(origin="secret"),dict(status="REPAID"),dict(lender=True),
                    dict(need=[]),dict(interest=0),dict(received=4001),dict(day=14),dict(repaid=4)]:
            self.town["filings"]=[f | dict(project=notice | bad)]
            self.assertNotIn("finance",project(self.raw,self.report,{}))
        self.raw["day"]=13
        for status,amount in [("REPAID",10),("DEFAULT",2)]:
            self.town["filings"]=[f | dict(project=notice | dict(status=status,repaid=amount))]
            self.assertEqual(project(self.raw,self.report,{})["finance"][0]["project"]["repaid"],amount)
        self.town['x']=-15
        self.assertNotIn("finance",project(self.raw,self.report,{}))

    def test_last_shift_discloses_only_local_settled_flows(self):
        q=dict(issued=0,bid=0,ask=0,depth=0,tape=[])
        slip=dict(day=10,lots=1,bought=1,inputs=8,wages=1,sold=1,gross=21,rent=0)
        f=dict(id=2,kind="FACTORY",cash=12,reserve=2,income=21,wages=1,inputs=8,fees=1,debt=0,
               dividends=0,newsDay=12,news="RETURN",failed=False,common=q,preferred=q,terms=[],batch=slip)
        def rows(**changed):
            self.town["filings"]=[dict(f,batch=slip | changed)]
            return project(self.raw,self.report,{}).get("finance",[])
        self.raw["towns"].append(dict(self.town,x=32,id="hidden",filings=[dict(f,id=3)]))
        self.assertEqual(rows(),[dict(f,market=0)])
        for fields in [dict(day=13),dict(gross=22),dict(wages=2),dict(bought=2),dict(lots=True),
                       dict(lots=2),dict(rent=1),dict(bought=0),dict(sold=0),dict(worker="n-far")]:
            self.assertFalse(rows(**fields))
        self.assertEqual(len(rows(sold=0,gross=0,inputs=0,bought=0)),1)
        self.raw["towns"]=[self.raw["towns"][1]]
        self.assertFalse(rows())

    def test_board_requires_visible_live_local_parent(self):
        q = dict(issued=0, bid=0, ask=0, depth=0, tape=[])
        f = dict(id=2, kind="FACTORY", cash=9, reserve=2, income=2, wages=0, inputs=0, fees=0, debt=0,
                 dividends=0, newsDay=1, news="CHARTER", failed=False, common=q, preferred=q, terms=[])
        parent = dict(f, id=5, kind="CORPORATION")
        target = dict(f, parent=5)
        def rows(*items):
            self.town["filings"] = list(items)
            return project(self.raw,self.report,{}).get("finance",[])
        self.assertEqual(rows(target,parent)[0]["parent"],5)
        for other in (dict(parent, failed=True),dict(parent,kind="BANK"),dict(parent,owner="private")):
            self.assertNotIn("parent",rows(target,other)[0])
        self.assertNotIn("parent",rows(target)[0])
        for key in ("n-chair",True,0,2,[],None):
            self.assertFalse(rows(dict(f,parent=key)))

    def test_charter_privacy(self):
        q = dict(issued=0, bid=0, ask=0, depth=0, tape=[])
        f = dict(id=1, kind="HOARD", cash=9, reserve=2, income=2, wages=0, inputs=0, fees=0, debt=0,
                 dividends=0, newsDay=1, news="CHARTER", failed=False, common=q, preferred=q, terms=[])
        self.town["filings"] = [f]
        self.assertEqual(project(self.raw, self.report, {})["finance"], [dict(f, market=0)])
        fund = f | dict(id=2, kind="INDEX", basket=[[1, 1, 0]])
        self.town["filings"] = [f, fund]
        self.assertEqual(project(self.raw, self.report, {})["finance"][1], dict(fund, market=0))
        for malformed in [[[1, 1, 0, "name"]], [[2, 1, 0]], [[1, True, 0]], [[1, 1, 0]]*2, [[1, 12, 0]]]:
            self.town["filings"] = [fund | dict(basket=malformed)]
            self.assertNotIn("finance", project(self.raw, self.report, {}))
        self.town["filings"] = [f | dict(desk=[0, 30, 5])]
        self.assertEqual(project(self.raw, self.report, {})["finance"][0]["desk"], [0, 30, 5])
        for bad in [dict(desk=[1, 30, 10]), dict(desk=[1, 101, 3]), dict(desk=[1, 30, "private"]), dict(basket=[]), dict(holder="private"), dict(id=True), dict(news="private"), dict(cash=-1),
                    dict(common=q | dict(tape=[[13, 2, 2, 1]])), dict(terms=[["CALL","private",2,2,1,14,True]])]:
            self.town["filings"] = [f | bad]
            self.assertNotIn("finance", project(self.raw, self.report, {}))
        self.town.update(filings=[f], x=-15)
        self.assertNotIn("finance", project(self.raw, self.report, {}))

    def test_snapshot(self):
        self.path.write_text(json.dumps(self.raw))
        self.history.write_text(''.join(json.dumps(dict(day=d,towns={'private':{'iron_ore':p}}))+'\n'
                                        for d,p in [(5,10),(7,36),(11,28),(12,33)])+'{invalid}\n{"day":')
        with patch.object(web,'read',side_effect=lambda p,**kw: json.loads(p.read_bytes()) if p==self.path
                          else dict(Data=dict(DayTime=288000,LastPlayed=1000))), \
             patch.object(web.Exploration,'render',return_value=self.atlas), \
             patch.object(web,'locations',return_value=[('village@1',self.report['sites'][0])]):
            report = web.snapshot(self.world, [0, 6])
        self.assertEqual(report['economy'],dict(day=12,limited=False,routes=[],markets=[
            dict(site=0,tile=0,layer='minecraft:overworld',quotes=[
                ['iron_ore',3.75,7,None,36,None,None,None,28,21]])]))
        self.assertNotIn('private', json.dumps(report))

    def test_ink_and_public_names_only(self):
        self.raw['towns'] = [self.town|change for change in (
            dict(x=-15),dict(z=16),dict(dimension='secret:world'),dict(name='Not Discovered'))]
        result = project(self.raw, self.report, {})
        self.assertEqual(len(result['markets']),1)
        self.assertIsNone(result['markets'][0]['site'])
        self.assertNotIn('Not Discovered',json.dumps(result))
        self.atlas['tiles'][0][3] = 'E'*16384
        self.assertFalse(project(self.raw, self.report, {})['markets'])

    def test_only_public_routes_and_recorded_loads(self):
        self.atlas['tiles'].append([16,0,1,'E'*256])
        self.raw['towns'].extend([self.town|dict(id='other',x=16),self.town|dict(id='hidden',x=32)])
        road=dict(a='private',b='other',kind='road',length=60,cargoPerDay=32,carries=True,owed=123)
        self.raw['links']=[road,road|dict(b='hidden'),road|dict(a='other',b='private')]
        load={'from':'other','to':'private','good':'grain','units':2,'received':1.9,'paid':200}
        self.raw['shipments']=[load,load|dict(to='hidden'),load|dict(received=200)]
        result=project(self.raw,self.report,{})
        self.assertEqual(result['routes'],[dict(a=0,b=1,kind='road',length=60,capacity=32,
                         open=True,sea=False,loads=[[1,'grain',2,1.9]])])
        for private in ['private','hidden','owed','paid']:
            self.assertNotIn(private,json.dumps(result))

    def test_bad_exports_are_optional(self):
        for value in ['{', 'null',json.dumps(self.raw|dict(sample=True)),json.dumps(self.raw|dict(version=2))]:
            self.path.write_text(value)
            add_economy(self.world,self.report,web.read)
            self.assertNotIn('economy',self.report)
        self.path.unlink()
        self.history.write_text(json.dumps(self.raw))
        self.path.symlink_to(self.history)
        add_economy(self.world,self.report,web.read)
        self.assertNotIn('economy',self.report)

    def test_quote_limit_and_types(self):
        self.town['market'] = [self.item|change for change in (
            dict(good='<x>'),dict(price=True),dict(stock=float('nan')),dict(target=-1))]
        self.town['market'].extend(self.item|dict(good='item_'+str(i)) for i in range(MAX_QUOTES+1))
        result = project(self.raw,self.report,{})
        self.assertTrue(result['limited'])
        self.assertEqual(len(result['markets'][0]['quotes']),MAX_QUOTES)
