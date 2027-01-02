"""Author the material path in controller space alongside the mechanism.
Keep these anchors in original drawing pixels, independent of a model's bake scale.
Run with --check for repository verification, without it to regenerate.
"""
import json
import sys
from pathlib import Path

BASE = Path(__file__).resolve().parents[2] / 'mods/exile-core/src/main/resources'
DEST = BASE / 'assets/exile_core/process_paths.json'
ACTIONS = {
    'arrastra': 'CRUSH', 'rocker_box': 'WASH',
    'ballast_breaker': 'CRUSH', 'cinder_bath': 'WASH', 'charge_retort': 'HEAT',
    'descent_rig': 'SIFT', 'ember_chimney': 'HEAT', 'escapement_mill_works': 'CRUSH',
    'glazing_lehr': 'HEAT', 'gravel_riddle': 'SIFT', 'horizon_scope': 'FOCUS',
    'pearl_recovery': 'WASH', 'prism_veil_works': 'FOCUS', 'pulp_beater': 'PULP',
    'quartz_splitter': 'PRESS', 'relay_stripper': 'SPIN', 'soul_condenser': 'CONDENSE',
    'soul_winnower': 'SIFT', 'starfire_temper_works': 'HAMMER', 'storm_ground_works': 'DISCHARGE',
    'vacuum_freezer': 'CHILL', 'void_anchor': 'PRESS',
}


def point(values):
    return dict(zip('xyz', values, strict=True))


def path(stock, action, feed, tool, release, bin_at, size, table='table', **kwargs):
    return dict(stock=stock, table=table, action=action, feed=point(feed), tool=point(tool),
                release=point(release), bin=point(bin_at), size=size, **kwargs)


def routes():
    plans = {p.stem: json.loads(p.read_text())['form'] for p in
             sorted((BASE / 'data/exile_core/exile/multiblocks').glob('*.json')) if 'form' in json.loads(p.read_text())}
    jobs = {k for k, f in plans.items() if 'process' in f}
    if jobs != ACTIONS.keys():
        raise ValueError(f'No material path for {jobs ^ ACTIONS.keys()}')
    profiles = {}
    # Each shelf is entered at its real height. The mill's cosmetic stack gives
    # way to the actual goods and species. The bed and fence stay on the body.
    profiles['lumber_factory'] = path('mill', 'SAW', (-13,15.25,8.5), (8,15.25,8.5),
        (10,15.25,8.5), (31.6,13.2,8.8), .41, standIn='exile_core:formed/lumber_factory_stock',
        prop=dict(material='W', lo=point((16.9,11.9,3.2)), hi=point((46.25,23.9,14.35))))
    profiles['machine_shop'] = path('shop', 'TURN', (-19,23.2,8), (-5,23.2,8),
        (11,23.2,8), (40,20,12), .47, standIn='exile_core:formed/machine_shop_stock')
    profiles['stoneworks_yard'] = path('yard', 'DRESS', (-19,17,9), (5,17,12.3),
        (10,17,13), (22,17,13), .54, table='tables', standIn='exile_core:formed/stoneworks_yard_stock')
    profiles['power_loom'] = path('loom', 'WEAVE', (-8,20,12), (8,24,14), (10,19,14), (24,16,12), .4,
                                 standIn='exile_core:formed/power_loom_warp')
    profiles['gas_wash_plant'] = path('wash', 'WASH', (-5,17,14), (8,23,16), (15,19,15), (24,13,13), .4)
    profiles['dissolving_plant'] = path('dissolve', 'MIX', (-6,19,14), (8,24,15), (14,23,14), (23,26,13), .38)
    profiles['catalytic_plant'] = path('stock', 'MIX', (9,33,11), (8,26,14), (17,18,12), (24,13,10), .38)
    profiles['sintering_furnace'] = path('sinter', 'PRESS', (-16,10,-24), (8,6,-23), (18,6,-31), (21,6,-40), .66)
    profiles['daylight_breeder'] = path('blanket', 'FOCUS', (-6,14,13), (8,18,12), (15,16,12), (22,13,10), .41)
    profiles['reclaimer'] = path('', 'RECLAIM', (8,21,11), (24,21,-2), (31,17,-2), (40,13,11), .48)
    # Kept controllers still own the contents. Co-ordinates are in the
    # authored pose before the world quarter-turn, including mirrored hatches.
    profiles['grand_assembly'] = path('', 'ASSEMBLE', (40,18,10), (8,16,9),
        (9,16.8,10), (24,17.5,15), .41)
    profiles['heartblood_circle'] = path('', 'FOCUS', (8,30,16), (8,34,8),
        (8,35,8), (8,37,14), .34)
    profiles['biogas_digester'] = path('', 'DIGEST', (8,50,-24), (24,18,9),
        (21,7,15), (8,-3,16), .46, fluidBin=point((8,39,-8)))
    profiles['latex_works'] = path('', 'CURE', (-8,17,23), (8,21,14),
        (56,17,10), (56,17,24), .42)
    for height in range(3,9):
        profiles[f'bloomery_{height}'] = path('', 'SMELT', (8,7,34), (8,-2,32),
            (8,-6,32), (8,-9,37), .36)
    for name, form in plans.items():
        if form.get('group')!='kiln':
            continue
        pattern=json.loads((BASE / 'data/exile_core/exile/multiblocks' / (name+'.json')).read_text())
        def cell(symbol):
            (at,) = [(x,y,z) for y,layer in enumerate(pattern['layers']) for z,row in enumerate(layer)
                     for x,token in enumerate(row) if token==symbol]
            return at
        a,b,c=cell(pattern['controller'])
        i,j,k=cell('H')
        x,y,z=(i-a)*16+8,(j-b)*16+8,(k-c)*16+8
        profiles[name]=path('', 'FIRE', (x,y-2,z+11), (x,y+2,z+6),
            (x,y+1,z+7), (x,y-2,z+12), .36)
    profiles['milking_parlour'] = path('', 'TEND', (24,16,-40), (24,24,-31),
        (24,20,-31), (24,16,-40), .46)
    profiles['abattoir'] = path('', 'TEND', (-40,17,-40), (-40,21,-56),
        (-40,17,-56), (-24,14,-56), .42)
    for width in (5,9,13):
        profiles[f'field_gantry_{width}'] = path('', 'TEND', (24,13,8), (8,21,8),
            (24,21,8), (24,10,8), .48)
    profiles['fish_weir'] = path('', 'TEND', (8,10,-8), (8,15,8),
        (8,13,10), (8,10,8), .38)
    profiles['deep_bore'] = path('', 'MINE', (8,-51,8), (8,-40,8),
        (8,-40,8), (8,-40,24), .49, fluidBin=point((-8,-40,24)))
    profiles['cloning_vat'] = path('', 'MIX', (24,-16,8), (8,-20,8),
        (8,-16,8), (8,-8,20), .44)
    profiles['curing_chamber'] = path('', 'TEND', (8,-19,43), (8,-16,21),
        (8,-20,34), (8,-23,44), .40)
    profiles['great_cauldron'] = path('', 'MIX', (24,35,14), (24,23,8),
        (24,24,11), (24,27,23), .43)
    for height in (5,7,9):
        profiles[f'grain_silo_{height}'] = path('', 'ROLL', (8,16*height-11,-24),
            (8,16*height-30,-24), (8,9,15), (8,6,25), .39)
    for side in (5,7,9):
        profiles[f'greenhouse_{side}x{side}'] = path('', 'FIRE', (8,15,21),
            (8,11,13), (8,12,10), (8,14,17), .40, fluidFeed=point((40,14,8)))
    profiles['spring_house'] = path('', 'ROLL', (8,12,8), (8,13,8),
        (8,11,16), (8,10,23), .41, fluidBin=point((8,12,24)))
    for height in (4,6,8):
        top=16*(height-1)
        profiles[f'evaporation_tower_{height}'] = path('outlet', 'SEPARATE', (8,10,8),
            (8,top*.66,6), (8,top+5,3), (8,top+5,14), .48)
    for name, action in ACTIONS.items():
        body = plans[name]
        signature = body['signature']
        x, y, z = signature['pivot']
        span = min(3, max(1, body.get('body', {}).get('scale', 1) * .57))
        # Rotate with the original body. Sit on the near lip of the actual
        # sieve, roller, hot channel or die, outside its swept metal volume.
        frontage = {'SIFT': 4, 'PRESS': 5, 'HAMMER': 4, 'WASH': 6, 'PULP': 6, 'CRUSH': 6}.get(action, 7)
        height = {'SIFT': 3, 'PRESS': -4, 'HAMMER': -4, 'WASH': 2, 'CHILL': 2}.get(action, 0)
        z += frontage * span
        y += height * span
        size = round(.4 * span, 3)
        feed = (x-8*span, y+3*span, z)
        release = (x+2*span, y-span, z)
        dest = (x+8*span, y-2*span, z)
        if name == 'gravel_riddle':
            feed, (x,y,z), release, dest = (-3,15,7), (8,12,8), (8,7,12), (16,5,12)
        if name == 'arrastra':
            feed, (x,y,z), release, dest = (3,12,12), (8,4,23), (13,4,23), (21,-6,20)
        if name == 'rocker_box':
            feed, (x,y,z), release, dest = (-3,14,6), (8,10,6), (10,6,12), (18,-6,11)
        profiles[name] = path('stroke_stock', action, feed, (x,y,z), release, dest, size)
    return {plans[n]['model']: v for n,v in sorted(profiles.items())}


if __name__ == '__main__':
    paths = routes()
    formatted = json.dumps(paths, indent=2) + '\n'
    if '--check' in sys.argv:
        if DEST.read_text() != formatted:
            raise SystemExit('Regenerate the material paths')
    else:
        DEST.write_text(formatted)
    print(len(paths), 'workpiece routes checked')
