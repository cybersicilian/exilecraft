"""Check the normal preset and exercise the pinned terrain without a game or Gradle."""
import gzip
import json
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory
import unittest

ROOT = Path(__file__).resolve().parents[3]
MAIN = ROOT / 'mods/exile-wilderness/src/main'
PACKAGE = 'com.cybersicilian.exile_wilderness.world'
WORLD = MAIN / 'java' / PACKAGE.replace('.', '/')
PRESET = 'data/minecraft/worldgen/world_preset/normal.json'


class WayworksTest(unittest.TestCase):
    def test_normal_preset(self):
        tag = ROOT / 'datapacks/exile-progression/data/minecraft/tags/worldgen/world_preset/normal.json'
        self.assertEqual(json.loads(tag.read_text())['values'][0], 'minecraft:normal')
        dimensions = json.loads((MAIN / 'resources' / PRESET).read_text())['dimensions']
        self.assertEqual(set(dimensions), {'minecraft:overworld', 'minecraft:the_end', 'minecraft:the_nether'})
        for name, dimension in dimensions.items():
            self.assertEqual(dimension['type'], name)
            generator = dimension['generator']
            self.assertEqual(generator['type'], 'exile_wilderness:wayworks_living' if name == 'minecraft:overworld'
                             else 'minecraft:noise')
            settings = name.replace('minecraft:the_', 'minecraft:')
            self.assertEqual(generator['settings'], settings)
            source = {'type': 'minecraft:the_end'} if name == 'minecraft:the_end' else {
                'type': 'minecraft:multi_noise', 'preset': settings}
            self.assertEqual(generator['biome_source'], source)

    def test_market_data(self):
        data = MAIN / 'resources/data/exile_wilderness'
        site = json.loads((data / 'worldgen/structure/wayworks_market.json').read_text())
        placement = json.loads((data / 'worldgen/structure_set/wayworks_market.json').read_text())
        self.assertEqual(site['type'], placement['structures'][0]['structure'])
        self.assertEqual(placement['placement']['exclusion_zone']['other_set'], 'exile_wilderness:sealed_gate')
        keys = 'crown hearth forge root tide watch warren cinder sun hollow fen fell light'.split()
        for key in keys:
            raw = gzip.decompress((data / 'structure/wayworks' / (key+'.nbt')).read_bytes())
            self.assertIn(b'_door', raw)
            self.assertIn(b'_bed', raw)
            self.assertNotIn(b'exile_core:find_', raw)
            self.assertNotIn(b'LootTable', raw)

    def test_relief_and_protected_areas(self):
        with TemporaryDirectory() as directory:
            probe = Path(directory) / 'Probe.java'
            probe.write_text(PROBE)
            subprocess.run(['javac', '-proc:none', '-d', directory, WORLD / 'sky/Lift.java', WORLD.parent / 'geo/Seeded.java',
                            *(WORLD / 'wayworks' / (n + '.java') for n in ['Relief', 'ReliefSeed', 'WayworksTerrain', 'Highlands', 'Karst', 'RealmTerrain',
                                                                       'WorldSpans', 'Section', 'Habitat', 'Districts']),
                            probe], check=True)
            subprocess.run(['java', '-ea', '-cp', directory, PACKAGE + '.wayworks.Probe'], check=True)


PROBE = """
package com.cybersicilian.exile_wilderness.world.wayworks;
import com.cybersicilian.exile_wilderness.world.sky.Lift;

class Probe {
    public static void main(String[] args) {
        var terrain = new WayworksTerrain(27L, 9251);
        var other = new WayworksTerrain(27L + (1L << 32), 9251);
        var reopened = new WayworksTerrain(27L, 9251);
        Relief flight = Relief.forSeed(27L);
        double plain = 77.0 / 128 - 1;
        int changed = 0, distinct = 0;
        for (int x = -10032; x <= 10032; x += 16) {
            for (int z = -512; z <= 512; z += 16) {
                double offset = terrain.offset(x, z, plain);
                assert offset == reopened.offset(x, z, plain);
                double radius = Math.hypot(x, z);
                if (radius <= 512 || radius >= 9251) assert offset == plain;
                if (radius >= 704 && radius <= 9059) {
                    assert Lift.height(offset) == 54 + flight.height(x, z);
                    if (offset != plain) changed++;
                    if (offset != other.offset(x, z, plain)) distinct++;
                }
                for (int h : new int[]{0, 48, 63, 224, 240, 320}) {
                    double original = h / 128.0 - 1;
                    assert terrain.offset(x, z, original) == original;
                }
            }
        }
        assert changed > 50000 && distinct > 50000;
        var living = new WayworksTerrain(27L,9251,true);
        var land = new WorldSpans(27,0,9251);
        var nether = new WorldSpans(27,1,9251);
        var end = new WorldSpans(27,2,9251);
        var replay = new WorldSpans(27,0,9251);
        int caves = 0, ridges = 0, vaults = 0, shelves = 0;
        var sections = new java.util.HashSet<Section>();
        for (int x=-2600; x<=2600; x+=11) for (int z=-320; z<320; z+=13) {
            double r = Math.hypot(x,z);
            if (r <= 512) assert living.offset(x,z,plain) == plain;
            if (living.offset(x,z,plain) > terrain.offset(x,z,plain)+.25) ridges++;
            if (nether.apply(x,65,z,1) < 0) vaults++;
            if (end.apply(x,60,z,-1) > 0) shelves++;
            assert nether.apply(x,10,z,1) == 1 && nether.apply(x,145,z,1) == 1;
            if (r <= 1088) assert end.apply(x,60,z,-1) == -1;
            sections.add(Districts.at(27,x,z));
            for (int y=-40; y<150; y+=6) {
                double d = land.apply(x,y,z,1);
                if (d < 0) caves++;
                if (r <= 704) assert d == 1;
                assert d == replay.apply(x,y,z,1);
            }
        }
        assert ridges > 0 && caves > 0 && vaults > 0 && shelves > 0;
        assert Section.values().length == 13 && sections.size() >= 5;
        for (Section s : Section.values()) for (boolean right : new boolean[]{true,false}) {
            for (int x=0; x<9; x++) for (int z=0; z<9; z++) assert s.roof(x,z,right) <= 4;
            for (int x=-2; x<=2; x++) for (int z=-3; z<=3; z++) assert s.shelter(x,z,right) <= 4;
        }
        assert ReliefSeed.key(27,"habitat/patch") == 527866908;
        var habitat = new Habitat(27);
        int[] plants = {0};
        habitat.sample(-16,0,62,(x,z)->x < -8 ? 61 : 63,(x,y,z,name) -> {
            assert x >= -16 && x < 0 && z >= 0 && z < 16;
            plants[0]++;
        });
        assert plants[0]>0;
        System.out.printf("seed 27: %d uplifts, %d cave samples, %d Nether openings, %d End shelf samples, %d plants%n",
                ridges,caves,vaults,shelves,plants[0]);
    }
}
"""


if __name__ == '__main__':
    unittest.main()
