import json
import time
from tempfile import TemporaryDirectory
from unittest.mock import Mock
from world_page import read
from pathlib import Path
from unittest import TestCase
from uuid import UUID
from world_traffic import Traffic, publish_traffic


class RouteTest(TestCase):
    def setUp(self):
        self.ctx=Traffic(Path('.'))
        self.a,self.b=str(UUID(int=1)),str(UUID(int=2))
        self.ctx.ids={self.a:0,self.b:1}
        self.report=dict(atlas=dict(tiles=[[0,0,1,'E'*256]]),
            economy=dict(markets=[dict(layer="minecraft:overworld")]*2,routes=[dict(a=0,b=1,open=True)]))
        self.link=dict(a=[0,0,0,2],b=[0,0,0,1],route=[13,5,9,5,5,5,5,1])
        self.cart={'id':7,'from':self.a,'to':self.b,'good':'grain','cargo':12.5,'progress':.5}

    def carts(self, **change):
        return self.ctx.project(dict(observed=100,linked=True,carts=[self.cart|change]),101)['carts']

    def test_reverse_and_clock(self):
        self.ctx.attach(self.report,[self.link])
        self.assertEqual(self.report['trade']['runs'],[[0,[5,1,5,5,9,5,13,5]]])
        self.assertEqual(self.carts()[0][1:],[0,.5,True,'grain',12.5])
        self.assertEqual(self.carts(**{'from':self.b,'to':self.a},progress=.25)[0][1:4],[0,.75,False])
        self.assertNotIn(self.a,json.dumps([self.report,self.carts()]))
        self.assertFalse(self.carts(good='<script>'))
        self.assertFalse(self.carts(to='unknown'))
        self.assertFalse(self.carts(cargo=0))
        self.assertFalse(self.carts(progress=1))
        self.assertIsNone(self.ctx.project(dict(observed=1,linked=True,carts=[]),100))
        self.assertFalse(self.ctx.project(dict(observed=100,linked=False,carts=[self.cart]),101)['carts'])

    def test_no_line_or_caravan_across_fog(self):
        self.report['atlas']['tiles'][0][3]='E'*87+'.'+'E'*168
        self.ctx.attach(self.report,[self.link])
        self.assertEqual(self.report['trade']['runs'],[[0,[5,1,5,5]],[0,[9,5,13,5]]])
        self.assertFalse(self.carts())
        self.assertEqual(self.carts(progress=.25)[0][1:3],[0,.75])
        self.assertEqual(self.carts(progress=.75)[0][1:3],[1,.25])

    def test_missing_geometry_and_closed_links(self):
        self.ctx.attach(self.report,[self.link|dict(route=[])])
        self.assertNotIn('trade',self.report)
        self.report['economy']['routes'][0]['open']=False
        self.ctx.attach(self.report,[self.link])
        self.assertNotIn('trade',self.report)

    def test_independent_refreshes(self):
        self.ctx.attach(self.report,[self.link])
        fresh=Traffic(self.ctx.world)
        fresh.ids=self.ctx.ids
        fresh.attach(self.report,[self.link],self.ctx)
        self.assertEqual(fresh.survey,self.ctx.survey)
        self.assertNotEqual(fresh.key,self.ctx.key)
        changed=Traffic(self.ctx.world)
        changed.ids=self.ctx.ids
        changed.attach(self.report,[self.link|dict(route=[13,5,9,4,5,5,5,1])],fresh)
        self.assertNotEqual(changed.survey,fresh.survey)

    def test_private_input_and_active_generation(self):
        with TemporaryDirectory() as temp:
            root=Path(temp)
            self.ctx.world=root/'game/world'
            self.ctx.attach(self.report,[self.link])
            logs=root/'game/logs'
            logs.mkdir(parents=True)
            path=logs/'exilecraft-caravans.json'
            path.write_text(json.dumps(dict(observed=int(time.time()),linked=True,carts=[self.cart])))
            upload=Mock()
            def send(prior,world):
                return publish_traffic(self.ctx,root,'https://example.com/v1/world/snapshot',
                                       'credential',prior,lambda _:world,read,upload)
            self.assertIsNone(send(None,root/'other'))
            upload.assert_not_called()
            prior=send(None,self.ctx.world)
            self.assertEqual(send(prior,self.ctx.world),prior)
            upload.assert_called_once()
            endpoint,_,frame=upload.call_args.args
            self.assertEqual(endpoint,'https://example.com/v1/world/caravans')
            self.assertNotIn(self.a,json.dumps(frame))
            self.assertEqual(frame['carts'][0][1:],[0,.5,True,'grain',12.5])
