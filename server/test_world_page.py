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
        for private in ('private','78901','Secret','playerdata','Starfall','Ring','uuid'):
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
             patch.object(web,'snapshot',return_value={}),patch.object(web,'status',return_value=[0,8]),patch.object(web,'build_opener') as op:
            web.publish(Path('.'),'https://server.test/v1/world/snapshot',None)
            op.assert_not_called()

    def test_upload_identifies_exporter(self):
        with TemporaryDirectory() as folder, patch.object(web,'snapshot') as project, \
             patch.object(web,'status',return_value=[0,8]), patch.object(web,'build_opener') as op:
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

    def test_player_projection(self):
        uid = 'cafeface-1234-4333-8555-123456789abc'
        other = 'abbafeed-0000-4000-8000-123456789abc'
        names = {uid:'Avery_7'}
        body = dict(Dimension='minecraft:the_nether', playerGameType=0, Pos=[-1.1, 70, 23.9])
        with TemporaryDirectory() as folder:
            root = Path(folder)
            for rel in ['playerdata/'+uid, 'playerdata/'+other, 'exile_sleepers/one/'+uid]:
                path = root/(rel+'.dat')
                path.parent.mkdir(exist_ok=True, parents=True)
                path.touch()
            def data(path):
                if path.name == 'level.dat':
                    return dict(Data=dict(DayTime=1, LastPlayed=1000))
                return body if path.parent.name == 'playerdata' else body | dict(Pos=[99, 1, 99])
            with patch.object(web, 'read', side_effect=data):
                result = web.snapshot(root, [1,8], names)
                self.assertEqual(web.snapshot(root, [0,8], {})['players'], [])
            saved = int((root/'playerdata'/(uid+'.dat')).stat().st_mtime)
            self.assertEqual(result['players'], [dict(name='Avery_7', layer=body['Dimension'], x=-2, z=23, saved=saved)])
            self.assertNotIn(uid, json.dumps(result))
            self.assertEqual(result['atlas']['tiles'], [])
            for invalid in [dict(playerGameType=3), dict(Dimension='secret:world'), dict(Pos=[float('nan'), 0, 0])]:
                self.assertIsNone(web.location('Alex', body | invalid, saved))
            self.assertIsNone(web.location('Alex', body, saved-601))

    def test_authenticated_roster_matches_ping(self):
        uid = 'cafeface-1234-4333-8555-123456789abc'
        auth = ('[29Dec2026 05:53:41.223] [User Authenticator #1/INFO] '
                '[net.minecraft.server.network.ServerLoginPacketListenerImpl/]: UUID of player Avery_7 is '+uid+'\n')
        thread = '[29Dec2026 05:54:06.899] [Server thread/INFO] [net.minecraft.server.'
        join = thread+'players.PlayerList/]: Avery_7[/127.0.0.1:123] logged in with entity id 3 at (0, 0, 0)\n'
        leave = thread+'network.ServerGamePacketListenerImpl/]: Avery_7 lost connection: Disconnected\n'
        with TemporaryDirectory() as folder:
            world = Path(folder)/'world'
            log = world.parent/'logs/latest.log'
            log.parent.mkdir()
            self.assertEqual(web.roster(world, 1), {})
            for lines in [auth, join, auth+'<Chat> '+join, auth+join+leave, auth+join+leave+join]:
                log.write_text(lines)
                self.assertEqual(web.roster(world, 1), {})
            log.write_text(auth+join+'<Chat> '+leave)
            self.assertEqual(web.roster(world, 1), {uid:'Avery_7'})
            self.assertEqual(web.roster(world, 0), {})
            self.assertEqual(web.roster(world, 2), {})

    def test_profile_requires_account_and_awake_character(self):
        uid = [1,2,3,4]
        active = [5,6,7,8]
        body = {'UUID':uid, 'neoforge:attachments':{'exile_core:character':dict(id=active, created=1, name='Salt Wind')}}
        line = dict(id=active, created=1, species_name='Human', background_name='Cook', level=8, clothes='private')
        entry = dict(account=uid, awake=active, sleepers=[line | dict(id=uid, level=2), line])
        for wrong in [dict(account=active),dict(awake=uid),dict(sleepers=[])]:
            self.assertIsNone(web.active_character(body,dict(rosters=[entry|wrong])))
        self.assertEqual(web.active_character(body,dict(rosters=[entry])),
                         dict(character='Salt Wind',species='Human',role='Cook',level=8))

    def test_skin_is_only_a_mojang_texture_hash(self):
        uid = 'cafeface-1234-4333-8555-123456789abc'
        with patch.object(web,'_skins',{}),patch.object(web,'build_opener') as op:
            reply = op.return_value.open.return_value.__enter__.return_value
            for host in ['bad.example','textures.minecraft.net']:
                web._skins.clear()
                texture = dict(textures=dict(SKIN=dict(url='http://'+host+'/texture/'+'a'*64)))
                value = web.base64.b64encode(json.dumps(texture).encode()).decode()
                reply.read.return_value = json.dumps(dict(id=uid.replace('-',''),properties=[dict(name='textures',value=value)]))
                self.assertEqual(web.skin(uid), 'a'*64 if host=='textures.minecraft.net' else None)
                web.skin(uid)
            self.assertEqual(op.return_value.open.call_count,2)

    def test_live_frame_allowlist_and_expiry(self):
        player=dict(name='Avery_7',layer='minecraft:overworld',x=-2,z=12,y=75,uuid='private',
                    profile=dict(character='Salt Wind',species='Human',level=8,inventory='private'))
        frame=dict(observed=1000,online=[1,8],players=[player],seed=42)
        public=web.position_frame(frame,1001)
        self.assertEqual(public['players'],[dict(name='Avery_7',layer='minecraft:overworld',x=-2,z=12,
            profile=dict(character='Salt Wind',species='Human',role=None,level=8))])
        self.assertNotIn('seed',public)
        for invalid in [dict(observed=990), dict(observed=1002), dict(online=[0,8]),
                        dict(players=[player|dict(x=1.5)]),dict(players=[player|dict(name='<me>')])]:
            with self.assertRaises(ValueError):
                web.position_frame(frame|invalid,1001)
        self.assertEqual(web.position_frame(frame|dict(players=[player|dict(layer='private')]),1001)['players'],[])

    def test_native_watcher_ignores_duplicates_and_switched_world(self):
        with TemporaryDirectory() as folder, patch.object(web,'upload') as upload:
            root=Path(folder)
            world=root/'generation-a/game/world'
            logs=world.parent/'logs'
            logs.mkdir(parents=True)
            (root/'state.json').write_text(json.dumps(dict(active=dict(folder='generation-a'))))
            args=(root,'https://server.test/v1/world/snapshot',root/'credential')
            self.assertIsNone(web.publish_positions(*args,None))
            path=logs/'exilecraft-players.json'
            frame=dict(observed=int(web.time.time()),online=[0,8],players=[])
            path.write_text(json.dumps(frame))
            last=web.publish_positions(*args,None)
            self.assertIsNotNone(last)
            self.assertEqual(web.publish_positions(*args,last),last)
            upload.assert_called_once_with('https://server.test/v1/world/players',args[2],frame,timeout=4)
            with patch.object(web,'active_world',side_effect=[world,root/'generation-b/game/world']):
                self.assertIsNone(web.publish_positions(*args,None))
            upload.assert_called_once()
