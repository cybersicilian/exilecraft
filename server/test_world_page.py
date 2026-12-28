import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import world_page as web


class AlmanacTest(unittest.TestCase):
    def test_visibility_and_rollup(self):
        body = {'neoforge:attachments':{'exile_core:annals':{'known':[8,9], 'glimpsed':[10]}},
                'NeoForgeData':{'exile_wilderness:places':{'region:1':{'name':'Beacon Hill','x':78901},
                                                         'unknown':{'name':'Secret Cave'}}}}
        data = {'level.dat':{'Data':{'DayTime':24000,'LastPlayed':1000}},
                'exile_core_calendar.dat':{'data':{'day':13}},
                'exile_wilderness_discoveries.dat':{'data':{'firsts':{'region:1':{'day':0,'by':'private'}}}},
                'sleep.dat':body, 'awake.dat':body,
                'exile_legends_chronicle.dat':{'data':{'entries':[
                    dict(id=8,kind='the_wake',day=0,dated=-1,args={'who':'private'}),
                    dict(id=9,kind='note',day=0,args={'text':'private'}),
                    dict(id=10,kind='record_starfall',day=-123),
                    dict(id=11,kind='record_ring_fell',day=-345)]}},
                'stats.json':{'stats':{'minecraft:mined':{'minecraft:stone':5},
                    'minecraft:killed':{'minecraft:player':1},'minecraft:custom':{'minecraft:walk_one_cm':764}}}}
        with TemporaryDirectory() as folder, patch.object(web,'read',lambda p,**kw:data[p.name]):
            root=Path(folder)
            for name in data:
                sub={'awake.dat':'playerdata','sleep.dat':'exile_sleepers/one','stats.json':'stats'}.get(name,'data')
                (root/sub).mkdir(exist_ok=True,parents=True)
                (root/sub/name).touch()
            report=web.snapshot(root,[1,8])
        self.assertEqual(report['totals'],[1,1,1])
        self.assertEqual(report['distance'],7)
        self.assertEqual(report['date'],13)
        self.assertEqual(report['minute'],360)
        self.assertEqual(report['sites'],[{'name':'Beacon Hill','kind':'Region','day':0}])
        self.assertEqual(report['events'],[{'day':-1,'text':web.STORIES['the_wake']}])
        for private in ('private','78901','Secret','player','Starfall','Ring','uuid'):
            self.assertNotIn(private,json.dumps(report))

    def test_missing_knowledge_is_not_global(self):
        self.assertEqual(web.timeline([dict(id=1,kind='the_wake',day=0)],set()),[])
        self.assertIsNone(web.label('123, 42'))
        self.assertIsNone(web.label('<b>name</b>'))

    def test_map_series_is_private_and_follows_only_promoted_world(self):
        with TemporaryDirectory() as folder,patch.dict('os.environ',STATE_DIRECTORY=folder):
            root=Path(folder)
            def record(name,previous=None,history=None):
                world=root/('generation-'+name)/'game/world'
                world.mkdir(exist_ok=True,parents=True)
                state=dict(active=dict(folder='generation-'+name,sha=name),
                           previous=dict(folder='generation-'+previous) if previous else None,
                           history=history or [name])
                (root/'state.json').write_text(json.dumps(state))
                return web.map_series(root,world)
            token=record('a')
            self.assertRegex(token,'^[a-f0-9]{32}$')
            self.assertEqual(token,record('a'))
            self.assertEqual(token,record('b','a',['a','b']))
            self.assertNotEqual(token,record('a','b',['a','b']))
            self.assertNotEqual(token,record('c'))
            self.assertIsNone(web.map_series(root,root/'generation-b/game/world'))

    def test_no_upload_after_generation_switch(self):
        with patch.object(web,'read',side_effect=[{'active':{'folder':'generation-'+s}} for s in 'ab']), \
             patch.object(web,'snapshot',return_value={}),patch.object(web,'status'),patch.object(web,'build_opener') as op:
            web.publish(Path('.'),'https://server.test/v1/world/snapshot',None)
            op.assert_not_called()

    def test_upload_identifies_exporter(self):
        with TemporaryDirectory() as folder, patch.object(web,'snapshot') as project, \
             patch.object(web,'status'), patch.object(web,'build_opener') as op:
            root=Path(folder)
            (root/'key').write_text('fixture-token\n')
            op.return_value.open.return_value.__enter__.return_value.status=204
            for day, folder in enumerate(('generation-old','generation-new'),1):
                (root/'state.json').write_text(json.dumps({'active':{'folder':folder}}))
                report={'day':day,'totals':[0,0,0]}
                project.return_value=report
                web.publish(root,'https://server.test/v1/world/snapshot',root/'key')
                self.assertEqual(project.call_args.args[0],root/folder/'game/world')
                request=op.return_value.open.call_args.args[0]
                self.assertEqual(request.get_method(),'PUT')
                self.assertEqual(request.get_header('User-agent'),'Exilecraft-World/1')
                self.assertEqual(request.get_header('Authorization'),'Bearer fixture-token')
                self.assertEqual(json.loads(request.data),report)
            self.assertEqual(op.return_value.open.call_count,2)
