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
            subprocess.run(['javac', '-proc:none', '-d', tmp, CORE / 'TerraceGrid.java', CORE / 'StreetGrades.java', probe], check=True)
            subprocess.run(['java', '-cp', tmp, 'com.cybersicilian.exile_core.world.gen.Probe'], check=True)

    def test_distant_coverage(self):
        with tempfile.TemporaryDirectory() as tmp:
            probe = Path(__file__).with_name('HorizonProbe.java')
            source = CORE.parents[1] / 'progress/client/HorizonCover.java'
            subprocess.run(['javac','-proc:none','-d',tmp,source,probe],check=True)
            subprocess.run(['java','-cp',tmp,'com.cybersicilian.exile_core.progress.client.HorizonProbe'],check=True)

    def test_candidates(self):
        with tempfile.TemporaryDirectory() as tmp:
            source = ROOT / 'mods/exile-wilderness/src/main/java/com/cybersicilian/exile_wilderness/world/wayworks/StartIndex.java'
            probe = Path(__file__).with_name('StartProbe.java')
            rules = Path(tmp) / 'rules'
            rules.write_text('0 0 0 false\n7 2 321 true\n1 0 1 false\n23 4 61 false\n0 0 0 false\n')
            subprocess.run(['javac','-proc:none','-d',tmp,source,probe],check=True)
            subprocess.run(['java','-cp',tmp,'com.cybersicilian.exile_wilderness.world.wayworks.StartProbe',rules],check=True)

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
                doors = {(x,y,z):(b,s) for x,y,z,b,s in cells if b.endswith('_door')}
                self.assertTrue(doors, path)
                for (x,y,z),(name,props) in doors.items():
                    step = 1 if props['half']=='lower' else -1
                    other, partner = doors[x,y+step,z]
                    self.assertEqual((name,props['facing']), (other,partner['facing']), path)
                    self.assertNotEqual(props['half'], partner['half'], path)

    def test_inn_and_camp_space(self):
        # Exercise the anchor conditions on each authored style. A service
        # counter needs a clear aisle between seats and the common room.
        for path in (TOWNS / 'steading').glob('*.nbt'):
            blocks = blocks_of(read_nbt(path.read_bytes()))
            cells = {(x,y,z): (b,s) for x,y,z,b,s in blocks}
            door, props = cells[8,2,10]
            self.assertTrue(door.endswith('_door') and props['facing']=='north', path)
            for x in range(8,11):
                for z in range(4,9):
                    self.assertNotEqual(cells[x,1,z][0], 'minecraft:air', path)
                    for y in [2,3]:
                        self.assertEqual(cells[x,y,z][0], 'minecraft:air', path)
            for z in [5,7]:
                self.assertTrue(cells[11,2,z][0].endswith('_planks'), path)
        camps = sorted((SITES / 'camp').glob('*.nbt'))
        self.assertTrue(camps)
        for path in camps:
            cells = {(x,y,z):b for x,y,z,b,_ in blocks_of(read_nbt(path.read_bytes()))}
            slopes = [(x,z) for (x,y,z),b in cells.items() if y==0 and b.endswith('_wool')
                      and (x,1,z) not in cells and any(cells.get((x+dx,1,z+dz))==b
                      and cells.get((x+2*dx,0,z+2*dz))==b for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])]
            self.assertTrue(slopes,path)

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
  int[] low=new int[w*d], high=new int[w*d];
  java.util.Arrays.fill(low,-100);
  java.util.Arrays.fill(high,100);
  if(!StreetGrades.fit(w,low,high,heights)) throw new AssertionError();

  for(int i=0;i<16*w;i++)for(int j=0;j<16*d;j++){
   int h=grid.shift(i,j);
   if(i>0 && Math.abs(h-grid.shift(i-1,j))>1)throw new AssertionError();
   if(j>0 && Math.abs(h-grid.shift(i,j-1))>1)throw new AssertionError();
   int x=i%16,z=j%16;
   if(x>=2&&x<=13&&z>=2&&z<=13&&h!=heights[i/16+w*(j/16)])throw new AssertionError();
  }
 }
 if(StreetGrades.fit(2,new int[]{0,8},new int[]{2,9},new int[]{1,9}))throw new AssertionError("cliff");
 int[] shore={-1,2,3,6};
 if(!StreetGrades.fit(2,new int[]{0,1,2,3},new int[]{1,4,4,7},shore) || shore[0]!=0)
    throw new AssertionError("shore");
 boolean[] road=new boolean[32*32];
 for(int z=0;z<32;z++)for(int x=13;x<=18;x++)road[z*32+x]=true;
 int[] patch=StreetGrades.approaches(32,32,road,(x,z)->0,(x,z)->z<0 ? 3 : -3);
 int[] grade=new int[32*32];
 for(int i=0;i<patch.length;i+=3) grade[patch[i]+32*patch[i+1]]=patch[i+2];
 if(grade[15]!=3 || grade[15+31*32]!=-3)throw new AssertionError("unjoined");
 for(int i=0;i<grade.length;i++) {
    if(!road[i] && grade[i]!=0)throw new AssertionError("yard");
    if(i>=32 && Math.abs(grade[i]-grade[i-32])>1)throw new AssertionError("step");
    if(i%32>0 && Math.abs(grade[i]-grade[i-1])>1)throw new AssertionError("crossfall");
 }
 System.out.println("375 terrain fields: rigid footprints and walkable steps");
 }
}
"""

if __name__ == "__main__":
    unittest.main()
