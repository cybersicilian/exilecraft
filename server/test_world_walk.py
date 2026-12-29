import json
from pathlib import Path
import unittest
import world_atlas as atlas


class WalkingTest(unittest.TestCase):
    def test_road_table(self):
        path=Path(__file__).resolve().parents[1]/'mods/exile-commons/src/main/resources/data/exile_commons/exile/road_surfaces/commons.json'
        table=json.loads(path.read_text())
        for name in [table['bare'],*[v for k,v in table['surfaces'].items() if not k.startswith('_')]]:
            self.assertTrue(atlas.path_block(name),name)
        for name in ['minecraft:stone','minecraft:gravel','minecraft:cobblestone','other:flagstone']:
            self.assertFalse(atlas.path_block(name))

    def test_only_surface_edges_and_paths_across_seams(self):
        def flat(y): return [y]*256,bytearray(256)
        columns={(0,0):flat(64),(-1,0):flat(63),(0,-1):flat(66)}
        heights,flags=columns[0,0]
        flags[0]=16
        heights[1]=63
        heights[2]=None
        cells=atlas.walking_cells(columns,0,0)
        self.assertEqual(atlas.WALK.index(cells[0]),16+12+1)
        self.assertEqual(atlas.WALK.index(cells[1]),12+2)
        self.assertEqual(cells[2],'A')
        self.assertEqual(cells[3],atlas.WALK[12])
        self.assertEqual(cells[17],atlas.WALK[4])
        self.assertEqual(atlas.walking_cells({(0,0):columns[0,0]},0,0)[0],'Q')

    def test_low_roof_and_paving(self):
        # One air block above a tamped floor beneath the roof.
        words=[0]*256
        words[14*16:15*16]=[0x1111111111111111]*16
        states=dict(palette=[dict(Name='minecraft:dirt_path'),dict(Name='minecraft:air')],data=words)
        chunk=dict(sections=[dict(Y=2,block_states=states)])
        ground=[]
        atlas.surface(chunk,True,ground)
        self.assertEqual(ground[0][0],45)
        self.assertEqual(ground[1][0],48)
        words[13*16:14*16]=[0x1111111111111111]*16
        ground=[]
        atlas.surface(chunk,True,ground)
        self.assertEqual(ground[1][0],16)

    def test_published_rows_match_tile_indices_and_budget(self):
        layer=dict(tiles=[[0,0,1,'F'*16384],[0,0,1,'F'*256]])
        report=dict(atlas=layer)
        surveys={atlas.OVERWORLD:{(0,0):([55]*256,bytearray(256))}}
        atlas.add_walking(report,surveys)
        self.assertEqual(layer.pop('walk'),[[1,'A']])
        atlas.add_walking(dict(report,large='x'*3500000),surveys)
        self.assertNotIn('walk',layer)
