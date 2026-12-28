import json
import os
from pathlib import Path
import struct
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import zlib

import world_atlas as atlas
import world_page


class AtlasTest(unittest.TestCase):
    def test_pins_are_not_terrain_evidence(self):
        places={}
        seen=atlas.Exploration()
        records={'region:2':dict(name='North Reach',x=8192,z=-5012),
                 'river:1':dict(name='Heard Of',charted=True,x=300,z=1200),
                 'charted@x':dict(name='Secret',x=0,z=0),
                 'peak:1':dict(name='Peak',x=0,z=0,dim='minecraft:the_nether'),
                 'land:3':dict(name='Island',x=411,z=812)}
        world_page.knowledge({'NeoForgeData':{'exile_wilderness:places':records}},set(),places,seen)
        with patch.object(atlas,'read_chunk') as chunk:
            result=seen.render(Path('.'),['river:1','region:2','charted@x','peak:1'],None,None)
            chunk.assert_not_called()
        self.assertEqual(result,dict(tiles=[],pins=[[1,8192,-5012]],limited=False,
                                     layers={"minecraft:the_nether":dict(tiles=[],pins=[[3,0,0]])}))

    def test_only_occupied_overworld_cells(self):
        seen=atlas.Exploration()
        body=dict(Dimension=atlas.OVERWORLD,playerGameType=0,Pos=[-0.1,90,31.75])
        seen.learn(body)
        seen.learn(dict(body,Pos=[400,80,500],playerGameType=3))
        seen.learn(dict(body,Pos=[1,80,2],Dimension='minecraft:the_nether'))
        seen.visit_log([struct.unpack('<q',struct.pack('<ii',x,z))[0] for x,z in [(-1,1),(10,-6)]])
        with patch.object(atlas,'read_chunk',return_value=None) as chunk:
            seen.render(Path('.'),[],None,None)
            self.assertEqual([c.args[1:3] for c in chunk.call_args_list],[(-1,1),(10,-6)])

    def test_only_bound_matching_ink(self):
        seen=atlas.Exploration()
        ref=dict(dimension=atlas.OVERWORLD,scale=1,id=9,x=-64,z=448)
        seen.learn({'Inventory':[{'components':{'exile_wilderness:atlas':{'maps':[ref,ref]}}}]})
        colors=bytes([48,1])+bytes(16382)
        data=dict(dimension=atlas.OVERWORLD,xCenter=-64,zCenter=448,scale=1,colors=colors)
        def read(path):
            self.assertEqual(path.name,'map_9.dat')
            return dict(data=data)
        tiles=seen.render(Path('.'),[],read,None)['tiles']
        self.assertEqual(tiles,[[-192,320,2,chr(65+8*4)+'.'*16383]])
        for changes in [dict(xCenter=0),dict(scale=4),dict(locked=True),dict(unlimitedTracking=True),
                        dict(dimension='minecraft:the_end'),dict(colors=bytes(16384))]:
            self.assertFalse(seen.render(Path('.'),[],lambda p:dict(data=data|changes),None)['tiles'])

    def test_surface_and_anvil(self):
        sections=[dict(Y=3,block_states=dict(palette=[dict(Name='stone')])),
                  dict(Y=4,block_states=dict(palette=[dict(Name='air'),dict(Name='water')],
                                             data=[1]+[0]*255))]
        chunk=dict(sections=sections,xPos=-1,zPos=0,Status='minecraft:full')
        with TemporaryDirectory() as folder:
            world=Path(folder)
            (world/'region').mkdir()
            path=world/'region/r.-1.0.mca'
            def write(x):
                raw=zlib.compress(json.dumps(dict(chunk,xPos=x)).encode())
                header=bytearray(8192)
                struct.pack_into('>I',header,31*4,(2<<8)|1)
                path.write_bytes(header+struct.pack('>IB',len(raw)+1,2)+raw)
            write(-1)
            seen=atlas.Exploration()
            self.assertFalse(seen.render(world,[],None,json.loads)['tiles'])
            seen.chunks.add((-1,0))
            result=seen.render(world,[],None,json.loads)['tiles']
            self.assertEqual(result[0][:3],[-16,0,1])
            self.assertEqual((ord(result[0][3][0])-65)//4,8)
            self.assertEqual((ord(result[0][3][1])-65)//4,5)
            write(0)
            self.assertFalse(seen.render(world,[],None,json.loads)['tiles'])

    def test_report_matches_discoveries_and_old_pack(self):
        body=dict(Dimension=atlas.OVERWORLD,playerGameType=0,Pos=[-0.1,90,31.75])
        body['NeoForgeData']={'exile_wilderness:places':{'region:1':dict(x=20,z=14,name='Ash',lo=12,hi=38)},
                              'exile_wilderness:landmarks':{
            'village:1':dict(x=789,z=-598,name='Fir Hill'),
            'village:2':dict(x=0,z=0,charted=True,name='Unknown')}}
        data={'level.dat':{'Data':dict(LastPlayed=1000,DayTime=500)},
              'exile_wilderness_discoveries.dat':{'data':dict(firsts={'region:1':dict(day=3),'village:1':dict(day=0)})},
              'a.dat':body,'a.dat_old':dict(body,Pos=[112.5,61,33.0])}
        with TemporaryDirectory() as folder,patch.object(world_page,'read',lambda p:data[p.name]), \
                patch.object(atlas,'read_chunk',return_value='F'*256),patch.dict(os.environ,STATE_DIRECTORY=folder):
            root=Path(folder)
            for key in data:
                path=root/('playerdata' if key.startswith('a.') else 'data')/key
                path.parent.mkdir(exist_ok=True)
                path.touch()
            report=world_page.snapshot(root,[1,8])
            self.assertEqual(report['atlas']['pins'],[[0,20,14],[1,789,-598]])
            self.assertEqual(report['sites'][0]['levels'],[12,38])
            cells={(x//16,z//16) for x,z,_,_ in report['atlas']['tiles']}
            self.assertEqual(len(cells),50)
            self.assertTrue({(-3,-1),(1,3),(5,0),(9,4)}<=cells)
            self.assertFalse({(-4,1),(4,2),(10,2)} & cells)
            self.assertEqual(world_page.snapshot(root,[1,8])['atlas'],report['atlas'])
            self.assertEqual(len(json.loads((root/'visits.json').read_bytes())['cells']),2)
            data['exile_wilderness_discoveries.dat']['data']['visited']=[3]
            data['exile_legends_atlas_borders.dat']=dict(data=dict(tiles=[dict(x=48,z=0,edges=[513,256])]))
            (root/'data'/'exile_legends_atlas_borders.dat').touch()
            report=world_page.snapshot(root,[1,8])
            self.assertEqual(report['atlas']['borders'],[[1,[513]]])
            self.assertEqual([t[:2] for t in report['atlas']['tiles']],[[-16,16],[48,0]])
            data['exile_wilderness_discoveries.dat']['data']['visitedLayers']={
                'minecraft:the_nether':dict(chunks=[5],ceiling=1)}
            report=world_page.snapshot(root,[1,8])
            self.assertEqual(report['atlas']['layers']['minecraft:the_nether']['tiles'][0][:2],[80,0])
            for text in ['Unknown','112.5','village:1','a.dat','90.0']:
                self.assertNotIn(text,json.dumps(report))

    def test_shared_views_include_edges_once_without_inventing_paths(self):
        self.assertEqual(len(atlas.minimum_view({(0,0),(1,0)})),30)
        self.assertFalse(atlas.minimum_view(set()))
        seen=atlas.Exploration()
        def pack(cx,cz):
            return struct.unpack('<q',struct.pack('<ii',cx,cz))[0]
        # A pair of disjoint per-player views, including a larger rounded one.
        cells=set()
        for cx,cz,r in [(-4,5,2),(40,0,8)]:
            cells.update((cx+x,cz+z) for x in range(-r,r+1) for z in range(-r,r+1)
                         if max(abs(x)-1,0)**2+max(abs(z)-1,0)**2<r*r)
        seen.visit_log([pack(*p) for p in cells]*2)
        self.assertEqual(seen.chunks,cells)
        self.assertTrue({(-6,3),(48,0)}<=seen.chunks)
        self.assertFalse({(-7,5),(49,0),(48,8),(15,0)} & seen.chunks)

    def test_globe_matches_dimension_borders_and_caps_are_shared(self):
        config=Path(__file__).resolve().parents[1]/'mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/dimensions.json'
        rules=json.loads(config.read_text())['dimensions']
        globe={k for k,v in rules.items() if not v.get('exempt') and v.get('centre')!='origin'
               and v.get('shape')!='square'}
        self.assertEqual(set(atlas.ROOTS),globe|{atlas.OVERWORLD})
        seen=atlas.Exploration()
        seen.visit_log(range(50))
        seen.visit_layers({k:dict(chunks=[0],ceiling=0) for k in [*globe,'minecraft:the_end','../../private',atlas.OVERWORLD]})
        with patch.object(atlas,'MAX_TILES',8),patch.object(atlas,'read_chunk',return_value='F'*256) as read:
            report=seen.render(Path('world'),[],None,None)
        self.assertTrue(report['limited'])
        self.assertEqual(set(report['layers']),globe)
        self.assertEqual(len(report['tiles']),1)
        self.assertEqual(read.call_count,8)
        self.assertEqual({c.args[0] for c in read.call_args_list},
                         {Path('world')/path for path in atlas.ROOTS.values()})

    def test_nether_roof_and_surface_are_independent(self):
        dim='minecraft:the_nether'
        def section(y,name):
            return dict(Y=y,block_states=dict(palette=[dict(Name=name)]))
        chunk=dict(sections=[section(4,'air'),section(3,'bedrock'),section(1,'lava')],
                   xPos=0,zPos=0,Status='minecraft:full')
        raw=zlib.compress(json.dumps(chunk).encode())
        header=bytearray(8192)
        struct.pack_into('>I',header,0,(2<<8)|1)
        with TemporaryDirectory() as folder:
            world=Path(folder)
            for root in (world,world/'DIM-1'):
                (root/'region').mkdir(parents=True)
                (root/'region/r.0.0.mca').write_bytes(header+struct.pack('>IB',len(raw)+1,2)+raw)
            seen=atlas.Exploration()
            seen.visit_log([0])
            seen.visit_layers({dim:dict(chunks=[0],ceiling=1)})
            report=seen.render(world,[],None,json.loads)
            self.assertEqual(report['tiles'][0][3],chr(65+5*4+1)*256)
            self.assertEqual(report['layers'][dim]['tiles'][0][3],chr(65+9*4+1)*256)
        chunk['sections'].insert(2,section(2,'stone'))
        self.assertEqual(atlas.surface(chunk,True),'.'*256)
        chunk['sections'][2]=section(2,'air')
        self.assertEqual(atlas.surface(chunk,True),chr(65+9*4+1)*256)

    def test_layer_sheet_cannot_paint_overworld(self):
        dim='exile_wilderness:welkin'
        ref=dict(dimension=dim,scale=0,id=4,x=0,z=0)
        seen=atlas.Exploration()
        seen.learn({'exile_wilderness:atlas':{'maps':[ref]}})
        data=dict(dimension=dim,xCenter=0,zCenter=0,scale=0,colors=bytes([48])+bytes(16383))
        def report():
            return seen.render(Path('.'),[],lambda _:dict(data=data),None)
        self.assertFalse(report()['tiles'])
        self.assertEqual(report()['layers'][dim]['tiles'][0][3].count('.'),16383)
        data['dimension']=atlas.OVERWORLD
        self.assertNotIn('layers',report())

    def test_public_overlays_require_visible_chunks_and_hide_targets(self):
        def packed(x,z):
            return (x<<38)|((z&0x3ffffff)<<12)|24
        dim='minecraft:the_nether'
        layer=dict(tiles=[[-16,0,1,'F'*256]],pins=[])
        report=dict(tiles=[[-16,0,1,'.'+'F'*255]],pins=[],layers={dim:layer},limited=False)
        data={'exile_legends_realm_marks':dict(stones={'a':dict(pos=packed(-15,1)),'b':dict(pos=packed(-16,0))},
            banners={'private':dict(pos=packed(-8,3),arms=0x345)}),
            'exile_legends_toll_posts':dict(posts={'b':dict(pos=packed(5,0))}),
            'exile_commons_settlements':dict(towns=[dict(id=[1,2,3,4],name='private',capital=1,
                dim=atlas.OVERWORLD,center=packed(-4,15))]),
            'exile_legends_invasions':dict(active=dict(center=[-12,61,2],target=[301,999,123],dim=dim,
                id='private',alive=[dict(at=800)],siegeWar=1,siegeTown=0),herald=dict(town=[1,2,3,4]))}
        atlas.overlays(report,data.get)
        self.assertEqual(layer['marks'],[['Siege',-8,8]])
        self.assertEqual(report['marks'],[['Herald',-8,8],['Capital',-4,15],['Seat',-8,3,69],['Boundary',-15,1]])
        self.assertNotIn('private',json.dumps(report))
        self.assertNotIn('999',json.dumps(report))
        blank=dict(tiles=[],pins=[],limited=False)
        atlas.overlays(blank,data.get)
        self.assertNotIn('marks',blank)
        self.assertEqual(atlas.column(packed(-12,-102)),(-12,-102))
        rows=world_page.locations({'village@minecraft:the_nether@42':{'day':2}}, {})
        self.assertEqual(rows[0][1]['kind'],'Village')

    def test_territory_only_exposes_visible_names_and_columns(self):
        report=dict(tiles=[[-16,0,1,'FF.F'+'.'*252],[0,0,1,'F'*256]],limited=False)
        survey=dict(areas=[dict(region="Sands",realm="March of Salt",house="House Alder",arms=14),
                           dict(region="Fen"),dict(region="Secret"),dict(discovery="region:1,2,3")],
                    tiles=[dict(x=-16,z=0,runs=[0,257,514,3]),dict(x=0,z=0,runs=[768]),
                           dict(x=16,z=0,runs=[512])])
        atlas.borders(report,survey,{"region:1,2,3":"Hill"})
        self.assertEqual(report['territory'],dict(
            areas=[['Sands','March of Salt','House Alder',14],['Fen','Unclaimed',None,None],
                   ['Hill',None,None,None]],tiles=[[0,256,513,2,259,4],[1,768]]))
        for private in ['Secret','region:', '1,2,3']:
            self.assertNotIn(private,json.dumps(report))
        self.assertEqual(atlas.area_label(dict(region='Salt',realm='Vale',house='<script>',arms=14),{}),
                         ('Salt',None,None,None))

    def test_visible_titles_share_filtered_profiles(self):
        vassal=dict(title='Steading of Salt',ruler='Tarn',house='House Birch',x=15)
        war=dict(attacker='House Birch',defender='House Reed',role='Attack ally',cause='CLAIM',
                 goal='Steading of Fen',score=-30,seasons=4,levy=124)
        profile=dict(ruler='Rana II',age=42,regions=3,legitimacy=95,members=4,founded=-5,
                     vassals=[vassal],wars=[war],uuid='private')
        area=dict(region='West',realm='March of Salt',house='House Flint',arms=14,profile=1)
        survey=dict(tiles=[dict(x=0,z=0,runs=[0,257,514])],
                    areas=[area,area|dict(region='East'),area|dict(region='Fog',profile=0)],
                    profiles=[profile|dict(ruler='Hidden'),profile])
        report=dict(tiles=[[0,0,1,'FF'+'.'*254]],limited=False)
        atlas.borders(report,survey)
        t=report['territory']
        self.assertEqual([a[4] for a in t['areas']],[0,0])
        self.assertEqual(len(t['profiles']),1)
        self.assertEqual(t['profiles'][0]['wars'][0]['score'],-30)
        self.assertEqual(t['profiles'][0]['vassals'][0]['ruler'],'Tarn')
        for key in ('Hidden','Fog','uuid','levy','"x"'):
            self.assertNotIn(key,json.dumps(t))
        self.assertIsNone(atlas.realm_profile(profile|dict(wars=[war|dict(score=150)])))
        self.assertNotIn('age',atlas.realm_profile(profile|dict(ruler='Player ruler')))

    def test_drilldown_reindexes_same_named_areas_and_excludes_fog(self):
        v=dict(title='Steading of Salt',ruler='Tarn',house='House Birch',lands=[0],age=30,
               regions=1,legitimacy=90,subtitles=0)
        w=dict(attacker='House Birch',defender='House Reed',role='Defence',cause='REVOLT',
               goal=v['title'],score=-30,seasons=4,attack=[0],defence=[1,2],objective=[0],
               alliesA=['House Flint'],alliesD=[])
        p=dict(ruler='Rana II',regions=3,legitimacy=95,members=4,founded=-5,vassals=[v],wars=[w],
               titles=2,houseTitles=3,realms=1,titledMembers=2,personal=[1,2],governed=[0,1,2],family=[0,1,2])
        area=dict(region='Salt',realm='March of Salt',house='House Reed',arms=14,profile=0)
        survey=dict(tiles=[dict(x=0,z=0,runs=[512,1,258])],areas=[area]*3,profiles=[p])
        report=dict(tiles=[[0,0,1,'FF'+'.'*254]],limited=False)
        atlas.borders(report,survey)
        t=report['territory']
        self.assertEqual(len(t['areas']),2)
        self.assertEqual(t['tiles'],[[0,256,513,2]])
        profile=t['profiles'][0]
        self.assertEqual(profile['personal'],[0])
        self.assertEqual(profile['family'],[0,1])
        self.assertEqual(profile['vassals'][0]['lands'],[1])
        self.assertEqual(profile['wars'][0]['objective'],[1])
        self.assertEqual(profile['wars'][0]['defence'],[0])

    def test_territory_requires_ordered_survey_and_discovered_name(self):
        for runs in ([],[1],[0,0],[0,20,19],[256],[0,-1],['bad'],[0]):
            report=dict(tiles=[[0,0,1,'F'*256]],limited=False)
            atlas.borders(report,dict(areas=[dict(discovery='region:1')],tiles=[dict(x=0,z=0,runs=runs)]))
            self.assertNotIn('territory',report)

    def test_border_visibility_at_chunk_seams(self):
        tiles=[[-16,0,1,'F'*256],[0,-16,1,'F'*256],[0,0,1,'F'*256]]
        survey=dict(tiles=[dict(x=0,z=0,edges=[0,768,1,272,1024,-1]),
                           dict(x=16,z=0,edges=[0])])
        def draw(visible):
            report=dict(tiles=visible,limited=False)
            atlas.borders(report,survey)
            return report.get('borders',[])
        self.assertEqual(draw(tiles),[[2,[0,768,1,272]]])
        self.assertEqual(draw(tiles[1:]),[[1,[768,1,272]]])
        self.assertEqual(draw(tiles[2:]),[[0,[1,272]]])
        tiles[2][3]='.'+'F'*255
        self.assertEqual(draw(tiles),[])
        tiles[2][3]='F'*256
        tiles[0][3]='F'*15+'.'+'F'*240
        self.assertEqual(draw(tiles),[[2,[768,1,272]]])
        self.assertEqual(draw([[0,0,1,'F'*16384]]),[])

    def test_visits_stay_with_world(self):
        with TemporaryDirectory() as folder,patch.dict(os.environ,STATE_DIRECTORY=folder):
            world=Path(folder)/'a'
            world.mkdir()
            seen=atlas.Exploration()
            seen.chunks.add((-3,4))
            seen.retain(world)
            other=atlas.Exploration()
            other.retain(world)
            self.assertEqual(other.chunks,seen.chunks)
            new=Path(folder)/'b'
            new.mkdir()
            other=atlas.Exploration()
            other.retain(new)
            self.assertFalse(other.chunks)
