#!/usr/bin/env python3
"""Design frame rails for measured native controller footprints.

The native assembly, controller and its required operating space remain intact.
Only the structural course and its posts are paid for with Machine Frames.
Input comes from the independent native registry GameTest. It covers every
supported rotation, including Oritech's vertical and directionless states.
"""
import argparse
import csv
from collections import defaultdict
from itertools import product
import json
from pathlib import Path
from machine_frames import TIERS
from native_processes import describe, evidence

ROOT = Path(__file__).resolve().parents[2]
TABLE = ROOT / 'mods/exile-core/src/main/resources/data/exile_core/exile/native_frames.json'
AUDIT = ROOT / 'docs/multiblocks/native/mounts.csv'
GRADES = tuple(TIERS)
DIRS = dict(north=(0,-1), east=(1,0), south=(0,1), west=(-1,0))
SIDES = tuple(DIRS)
GENERATORS = {'big_solar_panel', 'bio_generator', 'fuel_generator', 'lava_generator',
              'steam_engine', 'large_storage', 'unstable_container', 'power_pole'}
STORAGE = {'large_storage', 'power_pole', 'unstable_container'}


def grade(r):
    key = r['controller'].split(':')[1].removesuffix('_block')
    if key in {'unstable_container', 'gravitational_collapser', 'penrose_engine',
               'rocket_shipyard', 'dark_matter_collector', 'matter_compactor', 'launch_platform'}:
        return 5
    if key in {'atomic_forge', 'deep_drill', 'arcane_augment_station', 'shrinker', 'supernova_chamber',
               'dwarf_reactor', 'giant_crucible', 'neutron_stabilizer', 'stellar_cannon', 'drone_hangar',
               'foundry_core', 'plasma_arc_furnace', 'laser_arm', 'tainted_refinery'}:
        return 4
    if key in {'centrifuge', 'bio_generator', 'cooler', 'fuel_generator', 'lava_generator',
               'refinery', 'refinery_module', 'pem_electrolyzer', 'cryogenizer', 'gas_centrifuge',
               'nebula_condenser', 'thermoelectric_generator'}:
        return 2
    return 3


def port_types(r):
    block = r['controller'].split(':')[1].removesuffix('_block')
    supports = defaultdict(list)
    for side in SIDES:
        slots, tanks, receive, send = r['layout']['ports'][side]
        if slots:
            if block != 'deep_drill':
                supports['input'].append(side)
            supports['output'].append(side)
        if tanks:
            supports['fluid'].append(side)
            if block not in {'fuel_generator','lava_generator','plasma_arc_furnace'}:
                supports['drain'].append(side)
        if receive and (block not in GENERATORS or block in STORAGE):
            supports['receiver'].append(side)
        if send and (block in GENERATORS or r['controller'].startswith('celestech:')):
            supports['generator'].append(side)
    return dict(supports)


def offsets(r):
    d = r['layout']
    occupied = {(0,0,0)}
    for role in ('cores', 'cells', 'pair', 'reserved'):
        occupied.update(tuple(p[:3]) for p in d.get(role, []))
    return occupied, set(map(tuple, d.get('addons', [])))


def extend(start, end, width):
    extra = max(0, width - (end-start+1))
    return start - extra//2, end + (extra+1)//2


def rails(r):
    """Pair load-bearing runners with cross members under the actual occupied
    columns. Keep the drill shaft, beam path and native addon positions open."""
    occupied, addons = offsets(r)
    x, y, z = zip(*occupied)
    p = min(y)-1
    key = r['design']
    # Use the real occupied width. The small vertical machines stand between
    # outer struts. Galleries over three cells use a cross tie at each third bay.
    left,right = extend(min(x),max(x),3)
    front,back = extend(min(z),max(z),3)
    frame = set()
    for a,b in product(range(left,right+1),range(front,back+1)):
        if (a in (left,right) or b in (front,back)
             or (a-left)%3 == 0 or (b-front)%3 == 0):
            frame.add((a,p,b))
    if key in {'deep_drill_block', 'laser_arm_block'}:
        frame.discard((0,p,0))
    # Flank the moving body with posts only in unused corners. Do not box
    # in an addon, a doorway, a landing surface or a loading aperture.
    free = {(a,p+1,back) for a in (left,right) if a < min(x) or a > max(x)}
    if key in {'laser_arm_block','destroyer_block','drone_port_block','panel_solar','power_pole_block'}:
        free.clear()
    frame.update(q for q in free if q not in occupied and q not in addons)
    if key not in {'deep_drill_block','laser_arm_block'} and (0,p,0) not in addons:
        frame.add((0,p,0))
    frame -= addons
    # Underside upgrade sockets require a clear throat. Bear on the
    # sides of the machine instead of filling that socket.
    if not any((a,p+1,b) in occupied for a,_,b in frame):
        for a in (left,right):
            if (a,p+1,0) not in occupied | addons and (a,p,0) in frame:
                frame.add((a,p+1,0))
    if frame & occupied or frame & addons:
        raise ValueError(f"{key} intersects a working cell")
    return frame


def rotate(p, turns):
    x,y,z = p
    for _ in range(turns):
        x,z = -z,x
    return x,y,z


def require_connected(frame, design):
    unseen = set(frame)
    todo = [unseen.pop()]
    while todo:
        x,y,z = todo.pop()
        for dx,dy,dz in ((1,0,0),(-1,0,0),(0,0,1),(0,0,-1),(0,1,0),(0,-1,0)):
            q = (x+dx, y+dy, z+dz)
            if q in unseen:
                unseen.remove(q)
                todo.append(q)
    if unseen:
        raise ValueError(f'{design} unsupported members {sorted(unseen)}')


def choose(eligible, roles, reverse):
    """A complete set must fit at once. Reserve the front centre for the panel.
    Each cable gets a separate space and an unblocked route to the aisle."""
    selected, sockets, used = [], set(), set()
    for role in ['panel', *sorted(roles, key=lambda k: (len(roles[k]), k))]:
        acceptable = ('north','west','east','south') if role == 'panel' else roles[role]
        preference = tuple(reversed(acceptable)) if reverse else acceptable
        available = [e for e in eligible if e[1] in acceptable and e[2] not in used]
        if not available:
            raise ValueError(f'No accessible {role} position')
        def priority(entry):
            (x,y,z),side,_ = entry
            return (entry[0] in sockets, preference.index(side), abs(x)+abs(z), -y, x, z)
        pos, side, above = min(available,key=priority)
        selected.append(dict(role=role, offset=pos, face=DIRS[side]))
        sockets.add(pos)
        used.add(above)
    candidates = [e for e in eligible if e[2] not in used]
    if len({e[2] for e in candidates}) < 2:
        raise ValueError('Too few usable spare positions')
    # Spend a spare connection in each layout. Use a second instrument where
    # this controller deliberately does not accept automated materials.
    options = ['input','output','receiver','generator','fluid','drain','panel']
    for role in options:
        allowed = SIDES if role == 'panel' else roles.get(role, ())
        spares = [entry for entry in candidates if entry[1] in allowed]
        if spares:
            position, side, _ = min(spares, key=lambda e: (e[0] in sockets, e[0], e[1]))
            selected.append(dict(role=role, offset=position, face=DIRS[side]))
            return selected, len({e[2] for e in candidates})
    raise ValueError('No usable spare')


def work_bay(frame,occupied,addons):
    """A support within the actual plan and beside the original housing.
    Never obscure a native part, move a frame, widen the footprint or put
    a prop in an addon socket. Enclosed bodies use the operator window."""
    options=[]
    for x,y,z in frame:
        space=(x,y+1,z)
        if space in occupied|frame|addons:
            continue
        for priority,(dx,dz) in enumerate(DIRS.values()):
            behind=(x-dx,y+1,z-dz)
            if behind not in occupied or (x+dx,y+1,z+dz) in occupied|addons|frame:
                continue
            score=(abs(y+1),priority!=0,abs(x)+abs(z),priority)
            options.append((score,[x,y,z,dx,dz]))
    return min(options)[1] if options else []


def profile(row):
    frame = rails(row)
    require_connected(frame, row['design'])
    occupied, addons = offsets(row)
    low = min(q[1] for q in frame)
    x, _, z = zip(*frame)
    a,b = min(x),max(x)
    f,g = min(z),max(z)
    width,depth = b-a+1,g-f+1
    layers,blocked,eligible,required = [],[],[],[]
    for y in range(low,1):
        layer = []
        for k in range(f,g+1):
            text = ''
            for i in range(a,b+1):
                point = (i,y,k)
                text += 'C' if point==(0,0,0) else 'F' if point in frame else ' '
                if point not in frame:
                    continue
                if i not in (a,b) and k not in (f,g):
                    required.append([i-a,y-low,k-f])
                for side,(dx,dz) in DIRS.items():
                    outward = i+dx,y,k+dz
                    if a<=i+dx<=b and f<=k+dz<=g:
                        continue
                    if outward in addons | occupied or (i+2*dx,y,k+2*dz) in addons | occupied:
                        blocked.append([i-a,y-low,k-f,dx,dz])
                        continue
                    eligible.append((point,side,outward))
            layer.append(text)
        layers.append(layer)
    roles = port_types(row)
    arrangements = [choose(eligible, roles, reverse) for reverse in [False,True]]
    first,second = (placement for placement,_ in arrangements)
    if first==second:
        raise ValueError(f"No alternative for {row['design']}")
    direction = 'horizontal' if row['direction']=='north' else row['direction']
    key = row['controller'] + '/' + row['design'] + '/' + direction
    minimum = grade(row)
    specs = dict(controller='C', layers=layers, frame='F', choices={'C':[row['controller']]},
                 required=required, blocked=blocked, minimum_grade=GRADES[minimum], grades=GRADES[minimum:],
                 ports={k:'controller' for k in roles}, controls=['panel'], arrangements=[first,second])
    mode = 'oritech' if row['controller'].startswith('oritech:') else 'celestech'
    contract = dict(block=row['controller'], kind=mode, orientation=direction, height=int(row['formation'].get('height',0)),
                    plan=specs, sides=roles,work=describe(row['controller']))
    bay=work_bay(frame,occupied,addons)
    contract['work']['bay']=bay
    report = dict(controller=row['controller'], design=row['design'], direction=direction, structural=specs['grades'][0],
                  width=width, depth=depth, frames=len(frame), fixed=len(required), usable=len(eligible),
                  spare=min(n for _,n in arrangements), roles=' '.join(['panel',*roles]), expansion=first[-1]['role'],
                  window=' '.join(map(str,bay)) if bay else 'panel',process=contract['work']['action'],observed=evidence(contract['work'],roles),
                  original='native controller, work cells and required clear volume retained')
    return key,contract,report


def generate(source):
    rows=json.loads(source.read_text())['placements']
    selected, reports = {}, []
    turns=0
    for row in rows:
        if row['controller'] in {'celestech:matter_injector','celestech:water_pump'}:
            continue
        turns+=1
        if row['direction'] in SIDES[1:]:
            continue
        key,contract,report = profile(row)
        if key in selected:
            raise ValueError(f'Duplicate {key}')
        selected[key]=contract
        reports.append(report)
    for row in rows:
        side = row['direction']
        if side not in SIDES[1:]:
            continue
        key = row['controller'] + '/' + row['design'] + '/horizontal'
        if key not in selected:
            continue
        spec=selected[key]
        n=SIDES.index(side)
        base=next(r for r in rows if r['controller']==row['controller'] and
                  r['design']==row['design'] and r['direction']=='north')
        frame={rotate(p,n) for p in rails(base)}
        occupied,addons=offsets(row)
        if frame & (occupied | addons):
            raise ValueError(f"Native fit collision {key} {side}")
        actual=port_types(row)
        for role,positions in spec['sides'].items():
            expected = {SIDES[(SIDES.index(s)+n)%4] for s in positions}
            if expected!=set(actual.get(role,())):
                raise ValueError(f"Non-rotating ports {key} {role} {side}")
    print(len(reports),'structural drawings,',turns,'orientations,',sum(r['frames'] for r in reports),
          'members,',min(r['spare'] for r in reports),'minimum spare faces')
    return selected,reports


def main():
    import io
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('footprints',type=Path)
    p.add_argument('--write',action='store_true')
    args=p.parse_args()
    data,reports=generate(args.footprints)
    text=json.dumps(data,indent=2)+'\n'
    stream=io.StringIO()
    writer=csv.DictWriter(stream,fieldnames=list(reports[0]),lineterminator='\n')
    writer.writeheader()
    writer.writerows(reports)
    for target,payload in ((TABLE,text),(AUDIT,stream.getvalue())):
        if args.write:
            target.parent.mkdir(parents=True,exist_ok=True)
            target.write_text(payload)
        elif target.read_text()!=payload:
            raise ValueError(f'{target} is out of date')


if __name__=='__main__':
    main()
