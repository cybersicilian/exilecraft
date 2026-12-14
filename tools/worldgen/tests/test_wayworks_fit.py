"""Survey the bundled Wayworks plans and exercise the actual saved terrace arithmetic."""
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'tools/structures'))
from templates import read_nbt, blocks_of

CORE = ROOT / 'mods/exile-core/src/main/java/com/cybersicilian/exile_core/world/gen'
DATA = 'src/main/resources/data'
TOWNS = ROOT / 'mods/exile-command' / DATA / 'exile_command/structure/wayworks_town'
SITES = ROOT / 'mods/exile-wilderness' / DATA / 'exile_wilderness/structure/wayworks_site'


class FitTest(unittest.TestCase):
    def test_terraces(self):
        with tempfile.TemporaryDirectory() as tmp:
            probe = Path(tmp) / 'Probe.java'
            probe.write_text(PROBE)
            subprocess.run(['javac', '-proc:none', '-d', tmp, CORE / 'TerraceGrid.java', probe], check=True)
            subprocess.run(['java', '-cp', tmp, 'com.cybersicilian.exile_core.world.gen.Probe'], check=True)

    def test_households(self):
        for size, minimum in [('steading', 2), ('hamlet', 5), ('hub', 10)]:
            plans = sorted((TOWNS / size).glob('*.nbt'))
            self.assertEqual(len(plans), 13)
            for path in plans:
                plan = read_nbt(path.read_bytes())
                self.assertEqual((plan['size'][0] % 32, plan['size'][2] % 32), (0, 0))
                cells = blocks_of(plan)
                feet = [(x,y,z) for x,y,z,b,s in cells if b.endswith('_bed') and s['part']=='foot']
                heads = [(x,y,z) for x,y,z,b,s in cells if b.endswith('_bed') and s['part']=='head']
                self.assertEqual(len(feet), len(heads), path)
                self.assertTrue(minimum <= len(feet) <= 24, path)
                self.assertFalse(any(b in ('minecraft:chest','minecraft:barrel') for x,y,z,b,s in cells), path)
                self.assertTrue(any(b.endswith('_door') for x,y,z,b,s in cells), path)

    def test_fort_thresholds(self):
        # Verify the source contract before the game adds the door leaves and lintels.
        plans = [p for kind in ('tower','keep') for p in (SITES / kind).glob('*.nbt')]
        self.assertEqual(len(plans),96)
        for path in plans:
            cells = {(x,y,z):b for x,y,z,b,_ in blocks_of(read_nbt(path.read_bytes()))}
            found = set()
            for x,y,z in cells:
                if y != 1 or any(cells.get((x,h,z))!='minecraft:air' for h in (1,2,3)):
                    continue
                if any(cells.get((x,h,z)) in (None,'minecraft:air') for h in (0,4)):
                    continue
                for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
                    if (x+dx,0,z+dz) in cells or cells.get((x-dx,0,z-dz)) in (None,'minecraft:air'):
                        continue
                    if all(cells.get(p)=='minecraft:air' for p in
                           ((x+dx,1,z+dz),(x+dx,2,z+dz),(x-dx,1,z-dz))):
                        found.add((x,z))
                        break
            # Both kinds can have two or four towers. Each ladder shaft has an entrance.
            half = read_nbt(path.read_bytes())['size'][0] / 2
            expected = {(x + (4 if x+2 < half else 0), z + (4 if z+1 < half else -2))
                        for (x,y,z),b in cells.items() if y==1 and b=='minecraft:ladder'}
            self.assertTrue(expected)
            self.assertEqual(found, expected, path)


PROBE = """
package com.cybersicilian.exile_core.world.gen;
import java.util.Random;
class Probe {
 public static void main(String[] args){
 var random=new Random(27);
 for(int w=2;w<=10;w+=2)for(int d=2;d<=10;d+=2)for(int run=0;run<15;run++){
  int[] heights=random.ints(w*d,-12,13).toArray();
  var grid=new TerraceGrid(16*w,16*d,heights);
  grid.limit();
  for(int i=0;i<16*w;i++)for(int j=0;j<16*d;j++){
   int h=grid.shift(i,j);
   if(i>0 && Math.abs(h-grid.shift(i-1,j))>1)throw new AssertionError();
   if(j>0 && Math.abs(h-grid.shift(i,j-1))>1)throw new AssertionError();
   int x=i%16,z=j%16;
   if(x>=2&&x<=13&&z>=2&&z<=13&&h!=heights[i/16+w*(j/16)])throw new AssertionError();
  }
 }
 System.out.println("375 terrain fields: rigid footprints and walkable steps");
 }
}
"""

if __name__ == "__main__":
    unittest.main()
