"""Survey the bundled Wayworks plans and exercise the actual saved terrace arithmetic."""
import json
from pathlib import Path
import random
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

    def test_houses_stay_whole_on_a_hillside(self):
        """Every marked patch of every town keeps one height, and no step between columns is over a block."""
        with tempfile.TemporaryDirectory() as tmp:
            subprocess.run(['javac','-proc:none','-d',tmp,CORE/'TerraceGrid.java',CORE/'HouseGrades.java',Path(__file__).with_name('HouseProbe.java')],check=True)
            for n, path in enumerate(sorted(TOWNS.glob('*/*.nbt'))):
                plan = read_nbt(path.read_bytes())
                w, _, d = plan['size']
                marked = {(x,z) for x,y,z,b,_ in blocks_of(plan) if y==0 and b=='minecraft:smooth_stone'}
                self.assertTrue(marked, path)
                rng, nx, floors = random.Random(n), w//16, []
                for i in range(nx*(d//16)):          # as steep as the pack lets neighbouring plots be
                    near = ([floors[i-1]] if i%nx else [])+([floors[i-nx]] if i>=nx else [])
                    floors.append(rng.randint(max(near)-3,min(near)+3) if near else 0)
                data = Path(tmp)/'plan.txt'
                data.write_text(f"{w} {d} {' '.join(map(str,floors))} "+''.join('01'[(x,z) in marked] for z in range(d) for x in range(w)))
                out = subprocess.run(['java','-cp',tmp,'com.cybersicilian.exile_core.world.gen.HouseProbe',data],check=True,capture_output=True,text=True)
                grade = list(map(int,out.stdout.split()))
                for z in range(d):
                    for x in range(w):
                        for a, c in ((x+1,z),(x,z+1)):
                            if a<w and c<d:
                                step = abs(grade[z*w+x]-grade[c*w+a])
                                self.assertLessEqual(step, 0 if {(x,z),(a,c)}<=marked else 1, path)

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
            # Four for each tradition, as WayworksTownPiece.VARIANTS picks them.
            names = {p.stem.rsplit('_', 1)[0] if p.stem[-1].isdigit() else p.stem for p in plans}
            self.assertEqual({p.stem for p in plans}, {n+s for n in names for s in ('', '_2', '_3', '_4')})
            self.assertEqual(len(names), 13)
            for path in plans:
                plan = read_nbt(path.read_bytes())
                self.assertEqual((plan['size'][0] % 32, plan['size'][2] % 32), (0, 0))
                cells = blocks_of(plan)
                feet = [(x,y,z) for x,y,z,b,s in cells if b.endswith('_bed') and s['part']=='foot']
                heads = [(x,y,z) for x,y,z,b,s in cells if b.endswith('_bed') and s['part']=='head']
                self.assertEqual(len(feet), len(heads), path)
                beds = {(x,y,z): (b,s) for x,y,z,b,s in cells if b.endswith('_bed')}
                offsets = {'north': (0,-1), 'south': (0,1), 'east': (1,0), 'west': (-1,0)}
                for x,y,z in feet:
                    name, state = beds[x,y,z]
                    dx,dz = offsets[state['facing']]
                    head = beds.get((x+dx,y,z+dz))
                    self.assertIsNotNone(head, (path, (x,y,z)))
                    self.assertEqual((name, 'head', state['facing']),
                                     (head[0], head[1]['part'], head[1]['facing']), (path, (x,y,z)))
                self.assertTrue(minimum <= len(feet) <= 24, path)
                self.assertFalse(any(b in ('minecraft:chest','minecraft:barrel') for x,y,z,b,s in cells), path)
                doors = {(x,y,z):(b,s) for x,y,z,b,s in cells if b.endswith('_door')}
                self.assertTrue(doors, path)
                for (x,y,z),(name,props) in doors.items():
                    step = 1 if props['half']=='lower' else -1
                    other, partner = doors[x,y+step,z]
                    self.assertEqual((name,props['facing']), (other,partner['facing']), path)
                    self.assertNotEqual(props['half'], partner['half'], path)

    def test_inn_space(self):
        # Exercise the anchor conditions on each authored style. A service
        # counter needs a clear aisle between seats and the common room.
        inns = sorted((TOWNS.parent / 'wayworks_inn').glob('*.nbt'))
        self.assertEqual(len(inns), 13)
        for path in inns:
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

    def test_forts_bring_their_own_doors(self):
        """Towers and keeps (wayworks site_net, 2026-12-16) hang their own doors, so WayworksDetails must find no bare
        opening to fill: a second door in a finished wall would shut a passage."""
        plans = [p for kind in ('tower','keep') for p in (SITES / kind).glob('*.nbt')]
        self.assertEqual(len(plans),144)
        for path in plans:
            blocks = blocks_of(read_nbt(path.read_bytes()))
            cells = {(x,y,z):b for x,y,z,b,_ in blocks}
            halves = {(x,y,z):s['half'] for x,y,z,b,s in blocks if b.endswith('_door')}
            self.assertTrue(halves, path)
            for (x,y,z),half in halves.items():
                other = (x,y+(1 if half=='lower' else -1),z)
                self.assertEqual({half,halves.get(other)}, {'lower','upper'}, path)
            air = lambda *p: cells.get(p)=='minecraft:air'
            solid = lambda *p: not air(*p) and p in cells
            bare = [(x,z) for x,y,z in cells if y==1 and all(air(x,h,z) for h in (1,2,3)) and solid(x,0,z) and solid(x,4,z)
                    and any(air(x+dx,1,z+dz) and air(x+dx,2,z+dz) and (x+dx,0,z+dz) not in cells
                            and air(x-dx,1,z-dz) and solid(x-dx,0,z-dz) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))]
            self.assertEqual(bare, [], path)

    def test_sites_have_stores_and_dwellers(self):
        """Every built site keeps something for the host to fill and marks where its dwellers stand, in roles it knows."""
        roles = json.loads((SITES.parents[1] / 'wayworks/dwellers.json').read_text())['roles']
        plans = [p for kind in ('tower','keep','camp','dungeon') for p in (SITES / kind).glob('*.nbt')]
        self.assertEqual(len(plans), 174)
        empty = 0
        for path in plans:
            plan = read_nbt(path.read_bytes())
            names = {s['Name'] for s in plan['palette']}
            self.assertTrue(names & {'minecraft:chest','minecraft:barrel'}, path)
            marks = [b['nbt']['metadata'] for b in plan['blocks'] if b.get('nbt',{}).get('mode')=='DATA']
            empty += not marks          # an abandoned site may have nobody at all
            self.assertLessEqual({m.removeprefix('dweller:') for m in marks}, set(roles), path)
        self.assertLess(empty, len(plans)/4)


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
