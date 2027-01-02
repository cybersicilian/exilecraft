"""Generate fixed, selectable machine designs and check their mounting layouts.

Run at the checkout root.  The legacy definition is still the authority for every
working part and its material alternatives. Never add a facade to that matcher.
"""
import csv
import io
import json
import sys
import site_frames
from pathlib import Path

from machine_frames import TIERS
from frame_structure import BEAMS, SUPPORTS, uprights, with_posts, verify_selection, reservations

ROOT = Path(__file__).resolve().parents[2]
DATA = Path('mods/exile-core/src/main/resources/data/exile_core/exile')
PLANS = ROOT / DATA / 'interface_frames.json'
AUDIT = ROOT / 'docs/multiblocks/frame_layouts.csv'
SOURCES = 'mods/*/src/main/resources/data/*/exile/multiblocks/**/*.json'
# A load class is a design decision, not an implicit gate on the controller, recipe or interface.
LOADS = {
    'primitive': 'windmill kiln bloomery rocker_box arrastra gravel_riddle pulp_beater curing_chamber fish_weir grain_silo spring_house',
    'brass': 'flywheel_bank power_loom milking_parlour abattoir heartblood_circle '
             'relay_stripper quartz_splitter glazing_lehr greenhouse',
    'bronze': 'accumulator_bank stoneworks_yard biogas_digester evaporation_tower gas_wash_plant catalytic_plant',
    'steel': 'machine_shop lumber_factory deep_bore great_cauldron latex_works field_gantry trip_hammer_forge cinder_bath charge_retort '
             'ballast_breaker soul_winnower ember_chimney pearl_recovery vacuum_freezer',
    'cobalt': 'optical_reservoir observatory grand_assembly reclaimer horizon_scope '
              'soul_condenser rbmk dissolving_plant descent_rig void_anchor',
    'duratium': 'sintering_furnace daylight_breeder fusion_reactor rift_stabilizer cloning_vat teleporter_pad '
                'escapement_mill storm_ground starfire_temper prism_veil',
}
BASE = {family: grade for grade, families in LOADS.items() for family in families.split()}
# These names bind to real native working cells. Retained blocks such as a drive
# shaft or a reactor column retain their own capabilities and never become sockets.
PORTS = {
    'grand_assembly': dict(receiver='press'),
    'flywheel_bank': dict(crank='intake'),
    'accumulator_bank': dict(receiver='intake', generator='outlet'),
    'machine_shop': dict(input='rack', output='bins', receiver='power'),
    'lumber_factory': dict(input='deck', output='tables', receiver='power'),
    'sintering_furnace': dict(input='press', output='output', receiver='power', fluid='gas'),
    'fusion_reactor': dict(generator='power_port'),
    'stoneworks_yard': dict(input='bed', output='tables'),
    'gas_wash_plant': dict(input='drum', output='chute', receiver='power', fluid='manifold'),
    'dissolving_plant': dict(input='washer', output='column', receiver='power', fluid='tank'),
    'power_loom': dict(input='warp', output='cloth'),
    'daylight_breeder': dict(input='blanket'),
    'grain_silo': dict(input='hatch', output='chute'),
    'curing_chamber': dict(input='beam', output='wall'),
    'evaporation_tower': dict(fluid='inlet', output='outlet'),
    'greenhouse': dict(input='stove', fluid='base'),
    'great_cauldron': dict(fluid='firebox'),
    'heartblood_circle': dict(fluid='chalice'),
    'spring_house': dict(drain='spout'),
    'fish_weir': dict(output='basket'),
    # A retained store keeps the original inventory. Fitted faces meter visits
    # to that exact cell and never install a second inventory on its behalf.
    'kiln': dict(input='hatch', output='hatch'),
    'bloomery': dict(input='taphole', output='taphole'),
    'biogas_digester': dict(input='hatch', output='outlet', drain='dome'),
    'latex_works': dict(input='intake', output='output', fluid='water', receiver='power'),
    'reclaimer': dict(input='inlet', output='outlet', drain='water'),
    'deep_bore': dict(output='spoil', drain='well'),
    'field_gantry': dict(input='bin', output='bin'),
    'cloning_vat': dict(input='feed'),
    'milking_parlour': dict(input='rack', output='rack'),
    'abattoir': dict(output='bin'),
    'catalytic_plant': dict(input='feed', output='out', receiver='power', fluid='tank', drain='out'),
}
BRACES = {'fusion_reactor': [[2, 0, 0]], 'sintering_furnace': [[x, 1, z] for z in (0, 4) for x in (0, 4)]}
DIRECTIONS = {'W': (-1, 0), 'E': (1, 0), 'N': (0, -1), 'S': (0, 1)}
PREFER = dict(panel='S', input='W', output='E', receiver='N', generator='E', fluid='W', drain='E')


def dimensions(layers):
    return len(layers[0][0]), len(layers), len(layers[0])


def points(layers, mark):
    return [(x, y, z) for y, layer in enumerate(layers)
            for z, line in enumerate(layer) for x, key in enumerate(line) if key == mark]


def sites(layers, frame, required, blocked):
    w, h, d = dimensions(layers)
    for x, y, z in points(layers, frame):
        if [x, y, z] in required:
            continue
        for side, (a, b) in DIRECTIONS.items():
            if not (0 <= x+a < w and 0 <= z+b < d):
                if [x, y, z, a, b] not in blocked:
                    yield x, y, z, side


def path(pos, operator=False):
    # A two-block run leaves room for a connector and a pump or elbow. A
    # working panel reserves a two-deep aisle from the floor up to eye level.
    x, y, z, side = pos
    dx, dz = DIRECTIONS[side]
    heights = range(max(2, y+1)) if operator else [y]
    return {(x+dx*n, h, z+dz*n) for n in (1, 2) for h in heights}


def fit(available, roles, avoid=None, clearance=()):
    # Outward runs perpendicular to a rectangular envelope cannot cross.
    # Try every usable operator position before giving up on a narrow layout.
    def options(name):
        def rank(pos):
            x, y, z, side = pos
            return (bool(avoid and name in avoid and side == avoid[name][3]),
                    side != PREFER.get(name.split('+')[0]), y, abs(x-1), z, x)
        return sorted((p for p in available if not avoid or p != avoid.get(name)), key=rank)

    for panel in options('panel'):
        if panel[1] > 2:
            continue
        used = path(panel, True)
        if not used.isdisjoint(clearance):
            continue
        used.update(clearance)
        fittings = {'panel': panel}
        for role in roles:
            for pos in options(role):
                if role.startswith(('panel','crank')) and pos[1] > 2:
                    continue
                route = path(pos, role.startswith(('panel','crank')))
                if route.isdisjoint(used):
                    used |= route
                    fittings[role] = pos
                    break
            else:
                break
        if len(fittings) == len(roles)+1:
            return fittings
    return {}


def arrangements(faces, ports, compact=False, clearance=()):
    # A second route into an existing store shares its limits. A machine
    # without a port can still add a Signal Interface and another control tile.
    expansion = next((k+'+2' for k in ('receiver','input','fluid','generator','drain','output') if k in ports), 'panel+2')
    # Charge is built into the Control Panel. Reserve a clear run for later
    # instrumentation on powered designs, without requiring another purchase.
    instrument = 'spare' if {'receiver','generator'}.intersection(ports) else 'signal'
    roles = [*ports, expansion, instrument]
    first = fit(faces, roles, clearance=clearance)
    if first:
        other = fit(faces, roles, first, clearance)
        if other:
            for layout in (first, other):
                layout.pop('spare', None)
            return first, other
    if compact:
        # The two uprights of the 3x2x1 riddle have six exterior faces.
        # Keep its chime. Demonstrate a second input or a Signal Interface in the fifth free position.
        first = fit(faces, [*ports, expansion], clearance=clearance)
        if first:
            other = fit(faces, [*ports, instrument], first, clearance)
            if other:
                return first, other
    return None


def extra_routes(available, layout):
    used = set()
    for role, pos in layout.items():
        used.update(path(pos, role.startswith(('panel','crank'))))
    return sum(path(pos).isdisjoint(used) for pos in available)


def keep_clear(family, layers, frame, form):
    # Exterior columns that are also a door, anvil, livestock gate, drive
    # or hopper approach. Never include these in the spare capacity.
    protected = set(form.get('keep', []))
    if family == 'fish_weir':
        protected.clear()  # actual water stays in the channel
    if family == 'field_gantry':
        protected.add('C')
    blocked = []
    w, _, d = dimensions(layers)
    for x, y, z in points(layers, frame):
        for side, (a, b) in DIRECTIONS.items():
            if 0 <= x+a < w and 0 <= z+b < d:
                continue
            if any(layer[z][x] in protected for layer in layers[max(y-1, 0):y+3]) or (
                    family == 'trip_hammer_forge' and side == 'S' and x == 1):
                blocked.append([x, y, z, a, b])
    return blocked


def supports(family, layers, form):
    # A new, explicitly selected lower course. Keep wells, growing beds,
    # through-shafts and the interiors of hollow structures open.
    w, h, d = dimensions(layers)
    def support(x, z):
        if layers[0][z][x] in form.get('keep', []):
            return ' '
        if family == 'deep_bore' and (x, z) in ((0, 2), (1, 2), (1, 1)):
            return ' '
        if family == 'trip_hammer_forge' and x == 1 and z == 1:
            return ' '
        if family in ('gas_wash_plant', 'dissolving_plant') and x == w-1:
            return ' '
        return '@' if x in (0, w-1) or z in (0, d-1) else ' '
    return [''.join(support(x, z) for x in range(w)) for z in range(d)]


def choices(components, identity, data, frame):
    row = components.get(identity, {})
    slots = row.get('slots', {})
    if row.get('controller') != data['controller'] or not all(
            data['keys'].get(k) == v['base'] for k, v in slots.items()):
        slots = {}
    result = {}
    for k, base in data['keys'].items():
        if k == frame:
            continue
        matchers = slots.get(k, {}).get('choices', base)
        if k in data.get('properties', {}).get('bulk_bins', []):
            assert k in data['form']['keep']
            matchers = [s for s in matchers if s in ('exile_core:work_crate', 'minecraft:hopper')]
            assert matchers, identity
        result[k] = matchers if isinstance(matchers, list) else [matchers]
    return result


def profile(components, identity, data, mounts=()):
    form = data['form']
    family = form.get('group', identity.split(':')[1])
    minimum = BASE[family]
    grades = list(TIERS)[list(TIERS).index(minimum):]
    ports = PORTS.get(family, {})
    if process := form.get('process'):
        ports = {'input': 'plate'}
        if 'output' in process:
            ports['output'] = 'bed'
            if family in {'gravel_riddle', 'pulp_beater', 'rocker_box', 'arrastra'}:
                ports['crank'] = 'plate'
    assert set(ports.values()) <= set(form['parts'].values()), (identity, ports)
    layers = data['layers']
    members = BEAMS.get(family, {})
    posts = uprights(family, layers)
    assert bool(members or posts) != (family in SUPPORTS), identity
    frame = next(iter(members), '@')
    braces = list(members)[1:]
    required = BRACES.get(family, [])
    for other in braces:
        layers = [[row.replace(other, frame) for row in layer] for layer in layers]
    if members:
        design = 'Structural Members'
        # The originally paid mechanisms keep their own positions, even if the
        # author called all metalwork "frame".
        for k in members:
            choice = components.get(identity, {}).get('slots', {}).get(k, {}).get('choices', data['keys'][k])
            primary = choice if isinstance(choice, str) else choice[0]
            assert not primary.startswith('exile_core:') or primary=='exile_core:steel_pillar', (identity,k,primary)
            if members[k] == 'glazing':
                assert primary.endswith('_log'), primary
    if posts:
        design = 'Corner Posts' if not members else 'Braced Members'
        layers = with_posts(layers, posts, frame)
    elif not members:
        design = SUPPORTS[family]
        support = supports(family, layers, form)
        courses = 2 if family in {'gas_wash_plant', 'dissolving_plant'} else 1
        layers = [support] * courses + layers
    blocked = keep_clear(family, layers, frame, form)
    clearance = set()
    reserved = reservations(data, layers, frame, required, mounts, clearance)
    for entry in reserved:
        face = [*entry['at'], *DIRECTIONS[entry['side'][0].upper()]]
        if face not in blocked:
            blocked.append(face)
    faces = list(sites(layers, frame, required, blocked))
    original_faces = len(faces) if members else 0
    examples = arrangements(faces, ports, compact=family in {"gravel_riddle", "rocker_box"}, clearance=clearance)
    assert examples, (identity, ports, len(faces), faces[:4])
    cfg = dict(controller=data['controller'], layers=layers, frame=frame, required=required,
               members=braces, structural=members, posts=[list(p) for p in posts],
               blocked=blocked, grades=grades, ports=ports, choices=choices(components, identity, data, frame))
    cfg['minimum_grade'] = minimum
    if reserved:
        cfg['reservedFaces'] = reserved
    verify_selection(data, cfg)
    first, other = examples
    (cx, cy, cz), = points(layers, data['controller'])
    cfg['arrangements'] = [
        [dict(role=role.split('+')[0], offset=[x-cx, y-cy, z-cz], face=list(DIRECTIONS[side]))
         for role, (x,y,z,side) in layout.items()]
        for layout in examples]
    return cfg, dict(design=design,
                     grade=minimum, original_faces=original_faces, frames=len(points(layers, frame)),
                     fixed=len(required), usable_faces=len(faces), raw_spares=len(faces)-len(ports)-1,
                     remaining_routes=min(extra_routes(faces, layout) for layout in examples),
                     connected=' '.join(['panel', *ports]), expansion=' '.join(dict.fromkeys(k for option in examples for k in option if k!='panel' and k not in ports)),
                     example=describe(first), alternate=describe(other),
                     dedicated=' '.join(sorted(form.get('keep', []))))


def describe(layout):
    return ' '.join(f'{role}@{x},{y},{z}{side}' for role, (x, y, z, side) in layout.items())


def native(components, identity, data):
    name = identity.rsplit('/',1)[-1].split(':')[-1]
    grade, frame, ports = site_frames.parts(name, data)
    layers = data['layers']
    positions = points(layers, frame)
    blocked = list(site_frames.forbidden(name, data, frame, positions, DIRECTIONS))
    available = list(sites(layers, frame, [], blocked))
    # A native building has no charge-sensing circuit. Expand with another
    # working item hatch or a second pair of controls and keep the native door.
    extra = 'input+2' if ports else 'panel+3'
    roles = [*ports, 'panel+2', extra]
    one = fit(available, roles)
    two = fit(available, roles, one) if one else {}
    if not one or not two:
        raise ValueError(f'Insufficient usable faces on {name}: {available}')
    (cx,cy,cz), = points(layers, data['controller'])
    palette = choices(components, identity, data, frame)
    palette.setdefault(data['controller'], [data['properties']['plan']['controller']])
    profile = dict(controller=data['controller'], layers=layers, frame=frame, required=[],
                   members=[], structural={frame:'support'}, posts=[], blocked=blocked,
                   controls=['panel','signal'] if identity=='exile_core:storehouse' else ['panel'],
                   minimum_grade=grade, grades=list(TIERS)[list(TIERS).index(grade):], ports=ports, choices=palette)
    profile['arrangements'] = [
        [dict(role=role.split('+')[0], offset=[x-cx,y-cy,z-cz], face=list(DIRECTIONS[side]))
         for role,(x,y,z,side) in layout.items()] for layout in (one,two)]
    return profile, dict(design='Commissioned Site' if 'fortification' in data['properties'] else 'Watched Building',
        grade=grade, original_faces=len(available), frames=len(positions), fixed=0,
        usable_faces=len(available), raw_spares=len(available)-len(ports)-1,
        remaining_routes=min(extra_routes(available,layout) for layout in (one,two)),
        connected=' '.join(['panel', *ports]), expansion='panel+2 '+extra,
        example=describe(one), alternate=describe(two),
        dedicated=' '.join(sorted(set(data['keys'])-{frame})))


def generate():
    components = json.loads((DATA/'frame_components.json').read_text())
    output, others, rows = {}, {}, []
    fittings = {}
    for f in sorted(Path().glob('mods/*/src/main/resources/data/*/exile/fittings/*.json')):
        fittings.update(json.loads(f.read_text()))
    for path in sorted(Path().glob(SOURCES)):
        data = json.loads(path.read_text())
        identity = path.parts[6] + ':' + '/'.join(path.with_suffix('').parts[9:])
        assert identity not in output
        if 'form' in data:
            host = path.parts[6] + ':' + data['form'].get('group', path.stem)
            cfg, details = profile(components, identity, data, fittings[host].get('mounts', []))
            output[identity] = cfg
            layers = cfg['layers']
        else:
            assert identity.startswith('exile_core:fortifications/') or path.stem in {'storehouse','factory_hall'}
            others[identity], details = native(components, identity, data)
            layers = data['layers']
        rows.append(dict(id=identity, size='x'.join(map(str, dimensions(layers))), **details))
    assert output and len({r['id'] for r in rows}) == len(rows)
    stream = io.StringIO()
    table = csv.DictWriter(stream, fieldnames=list(max(rows, key=len)), lineterminator='\n')
    table.writeheader()
    table.writerows(rows)
    assert len(others)==len(site_frames.SITES)
    for path, text in [(PLANS.with_name('site_frames.json'), json.dumps(others, indent=2)+'\n'), (PLANS, json.dumps(output, indent=2) + '\n'), (AUDIT, stream.getvalue())]:
        if '--write' in sys.argv:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
        elif not path.exists() or path.read_text() != text:
            raise SystemExit(f'Review design drift in {path}, then run frame_designs.py --write')
    print(len(rows), 'structures,', len(output), 'formed designs,', len(others), 'native designs,',
          sum(r.get('usable_faces', 0) for r in rows), 'mountable faces')


if __name__ == '__main__':
    generate()
