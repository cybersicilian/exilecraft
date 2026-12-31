"""Visual processes for the two native catalogs. Activity always belongs to
the native renderer. Describe actual storage groups only when the installed
version publishes their direction. A transfer remains visible at any fitted
material port even if the owner exposes no process or storage presentation.
"""

# One entry per real controller. Direction and bank height affect the measured
# drawing, not the identity or internal logic of a controller.
PROCESSES = {
    'SMELT': 'powered_furnace foundry plasma_arc_furnace foundry_core',
    'CRUSH': 'resonant_pulverizer fragment_forge',
    'ASSEMBLE': 'assembler atomic_forge stellar_fabricator rocket_shipyard structure_loader',
    'PRESS': 'matter_compactor gravitational_collapser shrinker',
    'ROLL': 'magnetic_rolling_mill',
    'SPIN': 'centrifuge gas_centrifuge',
    'SEPARATE': 'pem_electrolyzer refinery tainted_refinery refinery_module',
    'CHILL': 'cooler cryogenizer',
    'CONDENSE': 'nebula_condenser dark_matter_collector',
    'HEAT': 'forge_core supernova_chamber',
    'FIRE': 'lava_generator fuel_generator bio_generator thermoelectric_generator steam_engine',
    'DISCHARGE': 'dwarf_reactor giant_crucible neutron_stabilizer penrose_engine',
    'DRESS': 'augment_application implant_table implant_table_2 implant_table_3 implant_table_4 implant_table_5',
    'MINE': 'destroyer deep_drill laser_arm',
    'CARGO': 'drone_port launch_platform',
    'STORE': 'large_storage energy_bank charger',
    'FOCUS': 'stellar_cannon star_radar',
    'NATIVE': ('advanced_augment_station arcane_augment_station simple_augment_station big_solar_panel '
               'power_pole unstable_container drone_hangar security_console solar_panel surgery_chair tracking_antenna'),
}
ACTIONS = {block:action for action,blocks in PROCESSES.items() for block in blocks.split()}
assert len(ACTIONS)==sum(len(blocks.split()) for blocks in PROCESSES.values())
# CelesTech 0.1.10 public ENTRADAS, SLOT_SALIDA and SALIDAS. Keep cells,
# player inventories, work orders and non-consumed upgrade slots private.
POSITIONS = {
    'rocket_shipyard': (range(12),range(12,20)), 'matter_compactor': (range(4),[4]),
    'stellar_fabricator': (range(9),range(9,12)), 'structure_loader': (range(12),[12]),
    'thermoelectric_generator': ([0],[1]), 'dark_matter_collector': ([],[0]),
    'gravitational_collapser': (range(4),[4]), 'forge_core': ([0],[]),
    'deep_drill': ([],[0]), 'bio_generator': ([0],[]),
}
for key in ['dwarf_reactor','giant_crucible','neutron_stabilizer','penrose_engine']:
    POSITIONS[key]=([1],[2])
for key in (k for k in ACTIONS if k.startswith('implant_table')):
    POSITIONS[key]=(range(9),[9])

ORITECH = {'powered_furnace','assembler','atomic_forge','foundry','centrifuge','cooler','fragment_forge',
           'refinery','tainted_refinery'}
PROCESADO = {'pem_electrolyzer','resonant_pulverizer','plasma_arc_furnace','magnetic_rolling_mill'}
FLUID_IN = {'rocket_shipyard':2,'launch_platform':2,'thermoelectric_generator':2,'plasma_arc_furnace':1,
            'supernova_chamber':1,'pem_electrolyzer':1,'gas_centrifuge':1,'cryogenizer':1,
            'refinery':1,'tainted_refinery':1,'cooler':1,'fuel_generator':1,'lava_generator':1}
GAUGES = {'stellar_cannon':('progresoDisparo',1), 'star_radar':('progresoAnalisis',1),
          'launch_platform':('progresoMontaje',1), 'forge_core':('progresoPorcentaje',100),
          'nebula_condenser':('progresoCondensado',1)}

def describe(controller):
    key=controller.split(':')[1].removesuffix('_block')
    slots=('oritech' if key in ORITECH else 'procesado' if key in PROCESADO
           else 'positions' if key in POSITIONS else 'none')
    feed,receipts=POSITIONS.get(key,([],[]))
    gauge,divisor=GAUGES.get(key,('',1))
    return dict(action=ACTIONS[key],slots=slots,feed=list(feed),receipts=list(receipts),
                fluids=FLUID_IN.get(key,-1),gauge=gauge,divisor=divisor)

def evidence(work,roles):
    if work['slots'] in ('procesado','oritech'):
        return 'native work gauge and controller inventory'
    if work['gauge']:
        return 'native gauge and visible stock' if work['feed'] else 'native gauge'
    if work['feed'] or work['receipts'] or work['fluids']>=0:
        return 'native stock and hatch transfers, no inferred recipe clock'
    if {'input','output','fluid','drain'}.intersection(roles):
        return 'hatch transfers, no public processing slot map'
    return 'original mechanism, no material port'
