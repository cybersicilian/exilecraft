"""Check the normal preset and exercise the pinned terrain without a game or Gradle."""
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
            self.assertEqual(generator['type'], 'exile_wilderness:wayworks' if name == 'minecraft:overworld'
                             else 'minecraft:noise')
            settings = name.replace('minecraft:the_', 'minecraft:')
            self.assertEqual(generator['settings'], settings)
            source = {'type': 'minecraft:the_end'} if name == 'minecraft:the_end' else {
                'type': 'minecraft:multi_noise', 'preset': settings}
            self.assertEqual(generator['biome_source'], source)

    def test_relief_and_protected_areas(self):
        with TemporaryDirectory() as directory:
            probe = Path(directory) / 'Probe.java'
            probe.write_text(PROBE)
            subprocess.run(['javac', '-proc:none', '-d', directory, WORLD / 'sky/Lift.java',
                            *(WORLD / 'wayworks' / (n + '.java') for n in ['Relief', 'ReliefSeed', 'WayworksTerrain']),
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
    }
}
"""


if __name__ == '__main__':
    unittest.main()
