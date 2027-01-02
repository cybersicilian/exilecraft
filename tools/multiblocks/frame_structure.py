"""Structural members in each selected drawing, independent of the machine's job.

Keys name load-bearing material in the original declaration. Other keys remain
functional even if the base mod loosely calls an entire assembly its 'frame'.
Positions are plant-local, with Z increasing towards the operator.
"""

# Structural conversions are explicit. The RHS is checked against the declared
# part name and never overrides the controller, a port, a kept part or an addon.
BEAMS = {
    'flywheel_bank': {'F': 'frame'},
    'accumulator_bank': {'F': 'frame'},
    'optical_reservoir': {'F': 'frame'},
    'abattoir': {'S': 'floor'},
    'ballast_breaker': {'d': 'frame', 'S': 'frame'},
    'cloning_vat': {'F': 'frame'},
    'deep_bore': {'C': 'frame'},  # dedicated legs carry the bore's external chime
    'descent_rig': {'S': 'frame'},
    'escapement_mill': dict.fromkeys('Scd', 'frame'),
    'evaporation_tower': {'B': 'base'},
    'field_gantry': {'S': 'footing'},
    'fish_weir': {'S': 'stakes'},
    'fusion_reactor': {'F': 'frame'},
    'grain_silo': {'F': 'footing'},
    'arrastra': {'S': 'frame'},
    'rocker_box': {'S': 'frame'},
    'gravel_riddle': {'S': 'frame'},
    'greenhouse': {'P': 'glazing'},  # vertical logs only, never the panes, stove or vent
    'horizon_scope': {'a': 'frame'},  # sourcestone, not the S collimators
    'latex_works': {'F': 'frame'},
    'lumber_factory': {'F': 'frame'},
    'machine_shop': {'F': 'frame'},
    'milking_parlour': {'L': 'floor'},
    'prism_veil': {'c': 'frame'},
    'quartz_splitter': {'S': 'frame'},
    'reclaimer': {'S': 'footing'},  # F denotes the paid augers
    'rift_stabilizer': {'F': 'frame'},
    'sintering_furnace': {'F': 'frame'},
    'soul_winnower': {'S': 'frame'},
    'spring_house': {'P': 'post'},
    'starfire_temper': dict.fromkeys('Sf', 'frame'),
    'stoneworks_yard': {'F': 'frame'},
    'storm_ground': dict.fromkeys('Sc', 'frame'),
    'teleporter_pad': {'F': 'frame'},
    'void_anchor': {'S': 'frame'},
    'windmill': {'W': 'tower'},
}

# No free structural block in a full vessel, retained pressure shell or small
# mechanism. Specify the mounting structure, and the volume it must not occupy.
SUPPORTS = {
    'biogas_digester': 'Sealed Vessel Cradle',
    'catalytic_plant': 'Catalyst Manifold',
    'curing_chamber': 'Drying Rack Sill',
    'daylight_breeder': 'Collector Stand',
    'dissolving_plant': 'Acid Pump Stand',
    'gas_wash_plant': 'Scrubber Manifold',
    'glazing_lehr': 'Annealing Rack',
    'grand_assembly': 'Press Bed',
    'great_cauldron': 'Cauldron Stand',
    'heartblood_circle': 'Altar Support',
    'observatory': 'Instrument Pedestal',
    'power_loom': 'Treadle Stand',
    'pulp_beater': 'Roller Stand',
    'rbmk': 'Shield Support',
    'relay_stripper': 'Contact Stand',
}

# Only unoccupied spaces in a fixed drawing can be declared as new uprights.
# The builder may not nominate another cell, even when it is empty in the world.
POSTS = {
    'horizon_scope': [(0,1,2),(2,1,2),(0,2,2),(2,2,2)],  # frame the operator aisle, leave the sight and bed intact
    'ballast_breaker': [(0,1,1),(4,1,1)],  # clear the north chime and leave both approaches open
    'charge_retort': [(0,1,2), (4,1,2), (0,1,0), (4,1,0)],
    'cinder_bath': [(0,1,2), (2,1,2), (0,2,2), (2,2,2)],
    'ember_chimney': [(0,1,3), (4,1,3), (0,2,3), (4,2,3)],
    # Extend the pillar bank to the operator's aisle without touching the tinted panes.
    'prism_veil': [(15,1,34),(16,1,34),(18,1,34),(19,1,34),
                   (15,2,34),(16,2,34),(18,2,34),(19,2,34)],
    'pearl_recovery': [(0,0,2), (4,0,2), (0,1,2), (4,1,2)],
    'soul_condenser': [(0,0,2), (4,0,2), (0,1,2), (4,1,2)],
    'trip_hammer_forge': [(0,0,1), (2,0,1), (0,1,1), (2,1,1)],
    'vacuum_freezer': [(0,1,3), (4,1,3), (0,2,3), (4,2,3)],
}

def uprights(family, layers):
    if family in ('kiln','bloomery'):
        # Keep the complete heat chamber, flue, bellows and charging hatch.
        return [(x,y,z) for y in range(len(layers)-1)
                for x in (0,len(layers[0][0])-1) for z in (0,len(layers[0])-1)]
    return POSTS.get(family, ())


def with_posts(layers, posts, mark):
    drawing = [[list(row) for row in layer] for layer in layers]
    for x,y,z in posts:
        assert drawing[y][z][x] == ' ', (x,y,z,drawing[y][z][x])
        drawing[y][z][x] = mark
    return [[''.join(row) for row in layer] for layer in drawing]


def verify_selection(data, plan):
    """Prove a declared structural drawing changes only the approved supports."""
    form = data['form']
    expected = data['layers']
    frame = plan['frame']
    structural = plan.get('structural', {})
    for k in [frame, *plan.get('members', [])]:
        if k == '@':
            assert k not in data['keys']
            continue
        assert k in data['keys'] and k != data['controller'] and k not in form.get('keep', ())
        assert k not in data.get('addon_slots', ())
        role = form['parts'].get(k,'frame')
        assert role == structural[k] and role not in plan['ports'].values(), (k,role)
        if k != frame:
            expected = [[s.replace(k,frame) for s in layer] for layer in expected]
    expected = with_posts(expected, plan.get('posts', []), frame)
    extra = len(plan['layers']) - len(expected)
    assert 0 <= extra <= 2 and plan['controller']==data['controller']
    assert plan['layers'][extra:]==expected
    for layer in plan['layers'][:extra]:
        assert all(set(row) <= {' ',frame} for row in layer)


def reservations(data, layers, frame, required, mounts, clearance=None):
    """Fittings.locate picks the first exposed part, controller first, then body, then retained parts.
    Use the active drawing. A chime, brake or outlet must keep only the face it occupies."""
    from check_fittings import DELTAS, interior
    form = data['form']
    keys, control, kept = data['keys'], data['controller'], form.get('keep', [])
    cells = [((x,y,z), k) for y,layer in enumerate(layers) for z,line in enumerate(layer)
             for x,k in enumerate(line) if k != ' ']
    cells.sort(key=lambda c: 0 if c[1]==control else 2 if c[1] in kept else 1)
    roles = [(p,k,form['parts'].get(k,'core' if k==control else 'frame'))
             for p,k in cells if k==frame or k==control or k in kept or not interior(keys[k])]
    found = []
    for mount in mounts:
        side = mount['face']
        if side in ('up','down'):
            continue
        a,b,c = DELTAS[side]
        def distance(p):
            return p[0]*a + p[2]*c
        end = max(distance(p) for p,_ in cells)
        location = next(((p,k) for p,k,r in roles if r==mount['part'] and distance(p)==end), None)
        if not location:
            raise ValueError(f"Mount {mount} has no exposed part in the selected drawing")
        pos,key = location
        if clearance is not None:
            x,y,z=pos
            clearance.add((x+a,y,z+c))
            if mount['role']=='patient':
                clearance.add((x+a,y+1,z+c))
        if key==frame and list(pos) not in required:
            entry=dict(at=list(pos),side=side)
            if entry in found:
                raise ValueError(f"Two fittings share {entry}")
            found.append(entry)
    return found
