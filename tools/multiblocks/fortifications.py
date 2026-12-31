"""Compile sparse architectural drawings into ordinary Ledger and multiblock patterns.
Run with --check to compare the shipped data. Dimensions are width, depth, height.
The front is south. X and Z are signed offsets from the centre of the footprint.
"""
import json
import engineering
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT/'mods/exile-core/src/main/resources/data/exile_core/exile/multiblocks/fortifications'

# Bill first. Existing structures survive weathering and keep their socket effects.
def copper(cut):
    root = 'cut_copper' if cut else 'copper'
    states = [root if cut else 'copper_block', *[stage+'_'+root for stage in ('exposed','weathered','oxidized')]]
    return ['waxed_'+state for state in states] + states

CUT_METAL, SOLID_METAL = copper(True), copper(False)
BARRELS = ['exile_core:oak_barrel', '#exile_core:pack_barrels', 'barrel']
# Keep prior worlds and commands valid, while the visible bill uses available drives.
DRIVES = {
    'fletching_table':'exile_core:arrow_rack', 'smithing_table':'exile_core:ammo_crate',
    'iron_block':'create:gearbox',
    'anvil':'tconstruct:tinkers_anvil', 'observer':'create:content_observer', 'beacon':'ars_nouveau:arcane_core'
}
PALETTE = {
    'F':['stone_bricks','tconstruct:seared_bricks','deepslate_bricks','bricks','polished_andesite','cobblestone','mud_bricks'],
    'P':['spruce_log','#logs','#planks'], 'W':['spruce_planks','#planks','#logs'],
    'I':['iron_block','create:industrial_iron_block', *CUT_METAL], 'B':['iron_bars','create:metal_girder'], 'T':SOLID_METAL,
    'A':'amethyst_block', 'N':['polished_deepslate','blackstone','polished_blackstone','polished_blackstone_bricks'], 'Q':'quartz_block',
    'S':'soul_sand', 'V':'soul_lantern', 'Y':'sea_lantern', 'L':'lantern', 'E':['lightning_rod','end_rod'],
    'X':'chain','R':'lightning_rod','H':'hay_block','J':'jack_o_lantern','Z':'blue_ice',
    'G':'oak_fence_gate', 'D':'exile_core:listening_drum','U':'createbigcannons:cannon_mount',
    'M':BARRELS,'O':['glass','botania:managlass','exile_wilderness:crystal_glass','ae2:quartz_glass','tinted_glass'],
    'K':CUT_METAL + SOLID_METAL + ['create:brass_block','ae2:fluix_block'],
    'f':['stone_bricks','alloyed:steel_block','obsidian'], 'r':['quartz_block','ars_nouveau:source_gem_block','amethyst_block'],
    'c':['iron_block','packed_ice'], 's':['spruce_planks','create:redstone_link','target'], 'b':['iron_bars','create:deployer','dispenser'],
    'm':['spruce_planks', *BARRELS]
}
UPGRADES = dict(O='lens',K='capacitor',f='foundation',r='rune',c='cooling',s='link',b='barrel',m='magazine')
# Each moving part samples its own source in the stationary structure.
# A pair of keys selects opposed sides, even when the wood species differ.
SURFACES = {
    'bow':dict(wood='WW',iron='f'), 'slide':dict(iron='c',dark='F'),
    'winch':dict(wood='WW',iron='!'), 'scope':dict(brass='P',glow='O'),
    'needle':dict(brass='K',dark='F'), 'torsion':dict(wood='WW',iron='T'),
    'lift':dict(dark='N',brass='K'), 'crystal':dict(ice='!'),
    'bell':dict(brass='P',dark='N'), 'coil':dict(brass='T'),
    'radar':dict(iron='II',dark='N',glow='O'), 'halo':dict(glow='Y'),
    'dish':dict(iron='II',dark='N',glow='Y')
}
# A prepared supply pays for a whole batch. Ordinary fuel still buys a single pulse.
BATCHES = {
    'frost': ('hexalia:frost_sac', 8),
    'grave': ('exile_core:congealed_blood', 8),
    'storm': ('ae2:charged_certus_quartz_crystal', 12),
    'shield': ('ars_nouveau:source_gem', 8),
    'command': ('exile_core:prismium_dust', 16),
}
SPECS = {}
def ids(values):
    return [v if ':' in v else '#minecraft:'+v[1:] if v.startswith('#') else 'minecraft:'+v
            for v in (values if isinstance(values,list) else [values])]

class Drawing:
    def __init__(self, name, size, act, anchor, job, drive, reach, ticks, motion, fuel=None):
        self.name, self.size, self.act = name, size, act
        self.anchor = 'exile_core:'+anchor
        self.cells = {}
        self.spec = dict(job=job, range=reach, interval=ticks, motion=motion)
        if fuel:
            self.spec['fuel'] = ids(fuel)[0]
            if job in BATCHES:
                item,uses = BATCHES[job]
                assert 2 <= uses <= 64 and item != self.spec['fuel'], name
                self.spec['batch'] = {'item':item, 'uses':uses}
        self.drive = drive
        SPECS[name] = self

    def put(self,x,y,z,key):
        w,d,h=self.size
        assert abs(x)<=w//2 and -(d//2)<=z<=(d-1)//2 and 0<=y<h,(self.name,x,y,z)
        self.cells[x,y,z]=key

    def post(self,x,z,start,end,key):
        for y in range(start,end+1): self.put(x,y,z,key)

    def deck(self,a,b,y,key,trim=0):
        for x in range(-a,a+1):
            for z in range(-b,b+1):
                if abs(x)+abs(z)<=a+b-trim: self.put(x,y,z,key)

    def ring(self,r,y,key,step=1):
        for x in range(-r,r+1):
            for z in range(-r,r+1):
                if (r-.5)**2<=x*x+z*z<(r+.5)**2 and (x+z)%step==0:
                    self.put(x,y,z,key)

    def rim(self,r,y,key):
        # A connected octagon with bevelled corners.
        bevel=max(1,r//3)
        for x in range(-r,r+1):
            for z in range(-r,r+1):
                if (max(abs(x),abs(z))==r and abs(x)+abs(z)<=r+bevel
                        or r+bevel-1<=abs(x)+abs(z)<=r+bevel and max(abs(x),abs(z))<r):
                    self.put(x,y,z,key)

    def cross(self,r,y,key):
        for i in range(-r,r+1):
            self.put(i,y,0,key)
            self.put(0,y,i,key)

    def station(self,x,y,z,drive,sockets):
        self.put(x,y,z,'C')
        self.put(x,y-1,z,'M')
        self.put(*drive,'!')
        for key,pos in sockets.items(): self.put(*pos,key)

    def data(self):
        w,d,h=self.size
        layers=[[''.join(self.cells.get((x,y,z),' ') for x in range(-w//2+1,w//2+1))
                 for z in range(-(d//2),(d-1)//2+1)] for y in range(h)]
        present=set(self.cells.values())
        assert all(list(self.cells.values()).count(k)==1 for k in 'CM!'),self.name
        assert set('Of')<=present and len(present & UPGRADES.keys())>=4,self.name
        palette={**PALETTE,'C':self.anchor,'!':[DRIVES[self.drive],self.drive] if self.drive in DRIVES else self.drive}
        keys={k:ids(palette[k]) for k in sorted(present)}
        keys=engineering.fort_stock(self.name,keys,UPGRADES)
        mods={}
        for k,v in UPGRADES.items():
            if k not in keys: continue
            options=keys[k][len(CUT_METAL) if k=='K' else 1:]
            mods[k]=dict(effect=v,block=options[0])
            if len(options)>1: mods[k]['also']=options[1:]
        controller=next(p for p,k in self.cells.items() if k=='C')
        surfaces={}
        for role,symbols in SURFACES[self.spec['motion']].items():
            for i,k in enumerate(symbols):
                side=0 if len(symbols)==1 else 2*i-1
                options=[p for p,v in self.cells.items() if v==k and (not side or p[0]*side>0)]
                source=min(options,key=lambda p:(-p[1],abs(p[0])+abs(p[2]),p))
                surfaces[role+('2' if i else '')]=[a-b for a,b in zip(source,controller)]
        return dict(act=self.act, controller='C',layers=layers,keys=keys,recheck_ticks=20,
                    properties=dict(plan=dict(controller=self.anchor),fortification=dict(**self.spec,upgrades=mods,surfaces=surfaces)))

arrow, gun, relay='arrow_turret','musket_turret','fire_control'

# Open timber cage with a projecting arrow slit and a rear quiver.
a=Drawing('archers_nest',(3,3,4),1,arrow,'volley','fletching_table',22,14,'bow')
a.deck(1,1,0,'F')
for x in (-1,1):
    for z in (-1,1): a.post(x,z,1,2 if z>0 else 3,'P')
a.deck(1,1,1,'W')
a.station(0,2,0,(0,1,-1),dict(O=(-1,2,0),f=(0,0,0),m=(1,2,0),s=(0,2,-1),b=(1,2,1)))

# Earth-backed casemate. Both wings carry recessed embrasures.
a=Drawing('musket_emplacement',(5,4,3),1,gun,'salvo','smithing_table',26,32,'slide')
for x in range(-2,3):
    for z in range(-2,2):
        a.put(x,0,z,'F')
        if abs(x)==2 or z==-2: a.put(x,1,z,'H')
        if z==-2 or abs(x)==2 and z<1: a.put(x,2,z,'W')
for x in (-1,1): a.put(x,1,1,'F')
a.station(0,1,0,(0,1,-1),dict(f=(1,0,1),O=(-1,1,0),m=(1,1,0),b=(1,2,-1),c=(-1,0,1)))

# Twin stepped towers above a usable three-wide road.
a=Drawing('gatehouse',(7,5,8),1,arrow,'gate','iron_block',20,10,'winch')
for side in (-1,1):
    for x in (2*side,3*side):
        for z in range(-2,3):
            a.post(x,z,0,5,'F' if abs(z)==2 or abs(x)==3 else 'P')
            if abs(z)<=1: a.put(x,6,z,'W')
            if z==0: a.put(x,7,z,'L')
for x in range(-1,2):
    a.put(x,0,0,'G')
    for z in range(-2,3): a.put(x,4,z,'W')
    a.put(x,3,0,'B')
a.station(0,5,1,(0,4,0),dict(f=(2,0,0),O=(-1,5,1),s=(0,4,-2),b=(1,5,1),m=(0,5,0)))

# Flared signal basket, narrow timber legs and a clear lookout at the front.
a=Drawing('watchtower',(5,5,12),1,arrow,'watch','exile_command:alarm_bell',34,40,'scope')
a.deck(2,2,0,'F',1)
for x in (-1,1):
    for z in (-1,1): a.post(x,z,1,10,'P')
for y in (3,6): a.cross(1,y,'W')
a.deck(2,2,8,'W',1)
for x in (-2,2):
    for z in (-1,1): a.put(x,9,z,'B')
a.deck(1,1,11,'W')
a.station(0,9,1,(0,10,-1),dict(O=(0,9,2),f=(0,0,0),s=(1,8,0),m=(0,9,0),b=(-2,9,0)))

a=Drawing('seismic_listening_station',(5,5,3),3,relay,'seismic','note_block',36,10,'needle')
a.deck(2,2,0,'F',1)
for i,j in ((2,0),(-2,0),(0,-2),(0,2)):
    a.put(i,1,j,'D')
    a.put(i//2,1,j//2,'T')
a.put(0,2,-1,'R')
a.station(0,1,0,(0,1,-1),dict(f=(0,0,-1),O=(1,1,1),s=(-1,1,1),K=(1,1,-1)))

a=Drawing('ballista_tower',(7,7,10),3,arrow,'bolt','anvil',31,44,'torsion')
a.deck(3,3,0,'F',2)
for x in (-2,2):
    for z in (-2,2): a.post(x,z,1,6,'P')
for y in (2,5,6): a.deck(2,2,y,'W',1)
for x in range(-3,4):
    a.put(x,8,-abs(x)//2,'W')
    if abs(x)==3:
        a.put(x,9,-2,'B')
        a.put(x,8,-1,'T')
        a.post(x//3*2,-1,6,7,'P')
        a.put(x//3*2,7,0,'T')
a.post(0,-1,6,8,'P')
a.station(0,8,1,(0,7,0),dict(f=(1,0,1),O=(0,7,2),s=(1,6,0),m=(1,8,1),b=(-1,8,1),c=(0,6,1)))

# Leave the mount's forward side and the gun's swept area clear.
a=Drawing('artillery_battery',(13,17,7),3,relay,'cannon','create:gearbox',56,5,'lift')
a.deck(6,8,0,'F',3)
for x in (-5,5):
    for z in range(-6,6): a.post(x,z,1,2,'N')
    for z in (-6,-3):
        a.post(x,z,3,5,'I')
        a.put(x,6,z,'Y')
    for z in range(-6,-2): a.put(x,5,z,'T')
a.deck(2,2,1,'I')
a.put(0,2,0,'U')
a.station(0,2,-1,(0,1,-2),dict(f=(0,0,0),O=(1,2,-1),K=(-1,1,0),s=(0,1,1),m=(-1,2,-1),c=(1,1,0)))

a=Drawing('frost_spire',(7,7,15),4,relay,'frost','blue_ice',20,50,'crystal','snowball')
a.deck(3,3,0,'Q',2)
for y in range(1,15):
    a.put(0,y,0,'Z' if y%3 else 'Y')
    for i,j in ((1,0),(-1,0),(0,1),(0,-1)):
        radius=3-y//4
        if radius>0: a.put(i*radius,y,j*radius,'Q' if y%4 else 'Z')
for y in (3,7,11):
    a.cross(3-y//4,y,'Q')
    a.put(0,y,0,'Y')
a.station(0,2,2,(0,8,0),dict(O=(0,11,0),f=(0,0,0),K=(0,4,0),c=(1,1,2),r=(0,0,2)))

a=Drawing('grave_bell',(9,9,13),5,relay,'grave','bell',22,120,'bell','rotten_flesh')
a.deck(4,4,0,'N',2)
for x in (-3,3):
    for z in (-2,2):
        a.post(x,z,1,8,'N')
        a.put(x,9,z,'V')
    for z in range(-2,3): a.put(x,8,z,'P')
for x in range(-3,4): a.put(x,9-abs(x)//2,0,'P')
a.post(0,0,7,12,'X')
for x in range(-3,4): a.put(x,8,0,'P')
a.ring(2,1,'S')
a.station(0,2,3,(0,7,0),dict(O=(3,5,-2),f=(0,0,0),r=(0,0,-2),K=(-3,5,2),s=(3,4,2)))

a=Drawing('storm_coil',(11,11,21),7,relay,'storm','lightning_rod',35,64,'coil','redstone')
a.deck(5,5,0,'N',3)
a.post(0,0,1,19,'T')
for y in (3,6,9,12,15,18):
    r=3 if y<12 else 2
    a.cross(r,y,'I')
    a.rim(r,y,'T')
for x,z in ((4,0),(-4,0),(0,4),(0,-4)):
    a.post(x,z,1,5,'I')
    a.put(x,6,z,'R')
a.station(0,2,5,(0,20,0),dict(O=(0,17,0),f=(0,0,0),K=(0,7,0),r=(1,0,1),c=(0,4,-4),s=(1,0,-1)))

a=Drawing('anti_air_battery',(13,13,9),7,gun,'flak','observer',44,15,'radar')
a.deck(6,6,0,'F',3)
a.ring(4,1,'I')
for x in (-2,2):
    for i in range(6): a.put(x,2+i,-1+i//2,'I' if i%2 else 'N')
    a.post(x,-1,1,2,'T')
    a.put(x,3,0,'I')
    a.put(x,5,1,'I')
a.post(0,-4,1,6,'T')
for x in range(-3,4): a.put(x,6+abs(x)//2,-4,'B')
for x in (-2,2): a.put(x,6,-4,'B')
a.put(0,8,-4,'E')
a.station(0,2,1,(0,6,-4),dict(O=(0,7,-4),f=(0,0,1),m=(1,2,1),b=(-1,2,1),c=(2,2,-1),s=(-2,2,-1)))

a=Drawing('arcane_shield_generator',(17,17,19),8,relay,'shield','beacon',22,20,'halo','amethyst_shard')
a.deck(3,3,0,'Q',2)
a.ring(8,0,'N')
for x,z in ((8,0),(-8,0),(0,-8),(0,8)):
    a.post(x,z,1,10,'Q')
    a.put(x,11,z,'A')
    for y in (3,7,10): a.put(x,y,z,'Y')
a.post(0,0,1,18,'A')
for y in (5,13):
    a.cross(4,y,'A')
    a.rim(4,y,'Q')
a.station(0,2,3,(0,18,0),dict(O=(0,15,0),f=(0,0,0),K=(0,9,0),r=(0,0,2),s=(1,0,1)))

a=Drawing('strategic_defense_array',(31,31,25),10,relay,'command','lodestone',64,30,'dish','glowstone_dust')
a.deck(5,5,0,'N',2)
a.cross(15,0,'I')
a.ring(15,0,'N')
for x,z in ((15,0),(-15,0),(0,15),(0,-15)):
    a.post(x,z,1,11,'T')
    a.put(x,12,z,'R')
for y in range(1,17):
    if y%4==0: a.cross(3,y,'I')
    for x in (-2,2):
        for z in (-2,2): a.put(x,y,z,'N')
a.post(0,0,1,22,'T')
# Parabolic reflector with stepped risers and alternating copper ribs.
for x in range(-10,11):
    for z in range(-10,11):
        square=x*x+z*z
        if square>100 or not square: continue
        y=16+square//20
        inner=16+(square-2*max(abs(x),abs(z))+1)//20
        a.post(x,z,inner,y,'T' if x*z==0 or abs(x)==abs(z) else 'I')
a.put(0,24,0,'R')
for i in (-1,1):
    for j in (-1,1):
        for y in range(3,16,4): a.put(2*i,y,2*j,'Y')
a.station(0,2,4,(0,23,0),dict(O=(1,16,0),f=(0,0,0),K=(0,9,0),c=(0,0,2),s=(1,0,1),r=(0,0,-1)))

def check_support(drawing):
    remaining=set(drawing.cells)
    queue=[p for p in remaining if p[1]==0]
    remaining.difference_update(queue)
    for x,y,z in queue:
        for p in [(x-1,y,z),(x+1,y,z),(x,y+1,z),(x,y-1,z),(x,y,z+1),(x,y,z-1)]:
            if p in remaining:
                remaining.remove(p)
                queue.append(p)
    assert not remaining,(drawing.name,sorted(remaining)[:5])
    assert tuple(max(axis)-min(axis)+1 for axis in zip(*drawing.cells))==(
        drawing.size[0],drawing.size[2],drawing.size[1])

LANG=ROOT/'mods/exile-core/src/main/resources/assets/exile_fortifications/lang/en_us.json'
USES={
    'volley':("Archer’s Nest","Fire from a timber parapet. Load arrows below."),
    'salvo':("Musket Emplacement","Load bullets or charged cells below. Ice cools the gun."),
    'gate':("Gatehouse","Shut three gates on approach. Load arrows for covering fire."),
    'watch':("Watchtower","Muster guards on raids and mark targets for linked guns. Load arrows below."),
    'seismic':("Seismic Listening Station","Locate sappers and reveal nearby attackers as they dig."),
    'bolt':("Ballista Tower","Launch heavy, critical arrows. Feed arrows below."),
    'cannon':("Artillery Battery","Aim a mounted Create Big Cannon. Face the mount toward fire control."),
    'frost':("Frost Spire","Freeze groups of enemies."),
    'grave':("Grave Bell","Call spirits to hunt nearby enemies."),
    'storm':("Storm Coil","Strike visible enemies with lightning."),
    'flak':("Anti-Air Battery","Track flying enemies. Load bullets or charged cells below."),
    'shield':("Arcane Shield Generator","Intercept hostile projectiles."),
    'command':("Strategic Defense Array","Mark targets and intercept incoming fire.")
}

def supply_text(drawing):
    fuel=drawing.spec['fuel'].split(':')[1].replace('_',' ')
    fuel={'redstone':'Cinnabar Dust'}.get(fuel,fuel)
    if 'batch' not in drawing.spec: return fuel
    batch=drawing.spec['batch']
    name=batch['item'].split(':')[1].replace('_',' ').title()
    return f"{name} ({batch['uses']} pulses) or {fuel} (1 pulse)"


def language():
    entries={}
    for name,d in SPECS.items():
        title,use=USES[d.spec['job']]
        entries['exile_core.multiblock.fortifications/'+name]=title
        if 'fuel' in d.spec:
            use+=' Load '+supply_text(d)+' below.'
        entries['exile_core.multiblock.use.fortifications/'+name]=use+' Use the controller empty-handed to activate.'
    return json.dumps(entries,indent=2,ensure_ascii=False)+'\n'

def output(file,content):
    if '--check' in sys.argv:
        assert file.read_text()==content,file
    else:
        file.parent.mkdir(parents=True,exist_ok=True)
        file.write_text(content)

def guide():
    table=['| Act | Plan | Size | Blocks | Controller | Supply | Reach |',
           '| --- | --- | --- | ---: | --- | --- | ---: |']
    positions=[]
    for name,d in SPECS.items():
        label=USES[d.spec['job']][0]
        controller=d.anchor.split(':')[1].replace('_',' ').title()
        supply=supply_text(d) if 'fuel' in d.spec else {
            'arrow_turret':'arrows','musket_turret':'bullets or charged cells'}.get(
            d.anchor.split(':')[1],'CBC rounds' if d.spec['job']=='cannon' else 'none')
        size=' × '.join(map(str,d.size))
        table.append(f"| {d.act} | {label} | {size} | {len(d.cells)} | {controller} | {supply} | {d.spec['range']} |")
        points={k:pos for pos,k in d.cells.items() if k in 'C!' or k in UPGRADES}
        def offset(k):
            values=[str(a-b) for a,b in zip(points[k],points['C'])]
            return '('+', '.join(values)+')'
        drive=d.data()['keys']['!'][0].split(':')[-1].replace('_',' ')
        drive={'content observer':'Smart Observer','tinkers anvil':'Tinkers’ Anvil'}.get(drive,drive)
        sockets=[f'{v} {offset(k)}' for k,v in UPGRADES.items() if k in points]
        finishes=' · '.join(f"{role} ({', '.join(map(str,v))})" for role,v in d.data()['properties']['fortification']['surfaces'].items())
        positions.append(f"- **{label}** · {drive} drive {offset('!')} · "+' · '.join(sockets)+' · **Motion sources** '+finishes)
    return """# Fortifications

Open **Multiblocks** in the Ledger. Select a plan, turn it to face the approach and
follow the layers from the ground up. Place the controller on the barrel and use
the controller with an empty hand. The same action reports operating range,
upgrades or the coordinates of the first block to repair. The Act on the plan
is required for commissioning in Survival. Each structure has four rotations.

The outline is made of ordinary blocks. Put stripes in the stonework, mix planks,
turn the logs or change the finish later using the alternatives in the plan. The
frame stays in the world. Its block faces, orientation, lighting, inventories and
collisions stay with it. Moving parts copy the block states at the plan’s
surface coordinates. For example, use two woods on opposite sides of a Ballista
Tower to give its moving arms different finishes.

## Field Guide

Sizes are width × depth × height. The block total includes the controller and
magazine, and excludes the separate cannon and consumables.

{table}

### Working Positions

- The Archer’s Nest draws a bow and fires over the parapet. The Musket Emplacement
  cycles a sliding breech. The Ballista Tower winds two torsion arms and shoots
  critical, heavier arrows. Fit the extra barrel for a second paid shot.
- The Gatehouse winch covers a **three-wide** road. Its fence gates open when the
  approach is clear and shut on hostiles. A signal overrides the automatic
  close. Leave the approaches clear. The turret also fires arrows.
- The Watchtower sweeps a telescope, marks visible enemies and rings the town
  alarm on a raid. Guards muster without luring the next wave. A lookout waits
  at least 30 seconds between alarms.
- The Listening Station extends the drum network. A dig points the needles and
  reveals nearby hostiles. Each lost drum reduces the area covered.
- Face the Create Big Cannons mount toward Fire Control. Assemble the actual
  cannon and supply matching munitions. Keep the swept arc clear. The loading
  lift follows the fire signal. The cannon still controls which rounds it accepts.
- The Frost Spire slows groups. The Grave Bell calls a
  short-lived soul that pursues one enemy. A solid obstruction stops it. The Storm
  Coil arcs at visible hostiles without starting fires.
- The Anti-Air Battery tracks flying enemies. The Arcane Shield intercepts
  incoming hostile projectiles. Its pylons sustain its reach. The Strategic
  Defense Array sweeps a larger area, intercepts volleys and designates enemies
  for linked guns. It spends one charge per interception group or marking sweep.

## Supply, Damage and Upgrades

Build any Exilecraft barrel for the block directly below the controller. At a
carpentry bench, band six oak planks with two copper ingots for one oak barrel.
Load a single type of round before covering a recessed store. Guns can also
draw from adjoining stores. For a sealed magazine, use the extra barrel touching
the controller for refills. Powered defenses draw only from the main barrel.
Start dark walls with polished deepslate and the radar tip with a lightning rod.
Set the Smart Observer against a horizontal face at the centre of the radar.
Leave the arcane core above the shield tower clear. Existing drives still fit.
Load a prepared supply in the first available slot and keep single-use fuel behind it.
A powered defense takes the first usable item in slot order when a target calls for a pulse.
One pulse covers a whole group. The gauge shows the charges left in the current batch.
Stand-down and unloading preserve unused charges. Removing the controller ends its
commission and discards the reserve. The ordinary turret works before commissioning.

Use Seared Bricks in the masonry, Industrial Iron Blocks in the frame and Metal
Girders in place of iron bars. The Gatehouse winch takes a Create Gearbox or an iron block.
Use the Command Post for orders.

The controller checks the site once a second. A missing drive, main barrel or
cannon mount stops it. Losing the optic halves detection range. A missing
capacitor doubles the cycle time. A breach exceeding one fifth of the supporting
cells shuts the site down. Obsidian footings raise that limit to one third.
A partially unloaded site pauses. Replace the affected blocks to restore service.

Socket locations appear below as **(left, up, forward)** offsets from the controller,
looking out at the approach with the plan's front to the south. In the unrotated
plan positive X is east, positive Y is up and positive Z is south.

| Socket | Replacement | Effect |
| --- | --- | --- |
| Lens | Managlass, Crystal Glass, Quartz Glass or tinted glass | Eight extra blocks of range |
| Foundation | Steel block or obsidian | Tolerates a larger breach |
| Magazine | Any Exilecraft barrel | Another adjoining inventory for rounds |
| Barrel | Deployer | Fires a second shot after four ticks if ammunition and a target remain |
| Cooling | Packed ice | Shortens the cycle by a quarter, rounded down to whole ticks |
| Capacitor | Brass, Fluix or full copper block, including waxed or aged copper | Shortens the cycle by a fifth, rounded down to whole ticks |
| Link | Signal Link or target | Prioritizes marked enemies, extends designation or marks intercepted attackers |
| Rune | Source Gem Block or amethyst block | Doubles the targets or interceptions in a group |

No cycle runs faster than four ticks.

{positions}

## Authoring and Verification

Use `tools/multiblocks/fortifications.py` to regenerate the ordinary patterns under
`exile/multiblocks/fortifications/`, the Ledger text and this guide. Run with
`--check` to verify all three. The server reads the patterns directly on startup
and datapack reload. The `properties.fortification` section selects the action,
range, interval in ticks, motion, optional fuel and socket effects. A powered
drawing may add a batch item worth 2 to 64 pulses in BATCHES. New drawings
can reuse these behaviors. New actions and animation types require Java.

The surfaces map names source cells using (X, Y, Z) offsets from the controller.
The controller is C, the magazine M and the drive !. Each socket has a normal
block and a replacement. Add equivalent upgrade IDs or tags to the optional
`also` array and to the corresponding palette. The neutral block stays first.
Keep the launcher compatible with the action. For the
offline probe, compile `tools/multiblocks/FortProbe.java` on the Core game-test
classpath and pass all 13 definition paths to
`com.cybersicilian.exile_core.defense.FortProbe`. The world test is
`FortGameTest.rotatedNest`. In the pack, check all four turns, raid muster,
stand-down and resupply, a damaged magazine, the assembled CBC mount, a partial
chunk unload and a remote viewer after reconnect.
""".format(table='\n'.join(table),positions='\n'.join(positions))

if __name__=='__main__':
    output(ROOT/'docs/fortifications.md',guide())
    output(LANG,language())
    for name, drawing in SPECS.items():
        check_support(drawing)
        file=DATA/(name+'.json')
        content=json.dumps(drawing.data(),indent=2)+'\n'
        output(file,content)
        print(name,drawing.size,len(drawing.cells))
