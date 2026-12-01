# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-core.csv is kept by hand now. It needs the allids.json scratch file the auditor never committed.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-core.csv"), "generators/create-core/gen_core.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import json,re,collections
CORE=_REPO + '/mods/exile-core/src/main/resources/data/exile_core/exile'
ids=json.load(open('allids.json'))
def dump(path,obj):
    with open(path,'w') as f: json.dump(obj,f,indent=2); f.write('\n')
# --- machine_xp/create.json: extend ---
mx=json.load(open(f'{CORE}/machine_xp/create.json'))
for k,v in {'item_vault':{'build':3},'item_hatch':{'build':3},'display_board':{'build':3},'steam_whistle':{'build':3},'smart_fluid_pipe':{'build':3},
            'copper_valve_handle':{'build':3},'elevator_contact':{'build':3},'lit_blaze_burner':{'build':3},'flywheel':{'build':3},
            'factory_gauge':{'build':8},'redstone_requester':{'build':8},'controls':{'build':8},'linked_controller':{'build':3}}.items():
    mx.setdefault('create:'+k,v)
dump(f'{CORE}/machine_xp/create.json',mx)
base={k.split(':')[1]:v for k,v in mx.items()}
# --- createcasing: each variant pays as its base machine ---
suf={'press':'mechanical_press','mixer':'mechanical_mixer','deployer':'deployer','encased_fan':'encased_fan','mechanical_drill':'mechanical_drill','mechanical_saw':'mechanical_saw',
 'mechanical_harvester':'mechanical_harvester','mechanical_plough':'mechanical_plough','mechanical_roller':'mechanical_roller','depot':'depot','portable_storage_interface':'portable_storage_interface',
 'portable_fluid_interface':'portable_fluid_interface','gearbox':'gearbox','clutch':'clutch','gearshift':'gearshift','encased_chain_drive':'encased_chain_drive','adjustable_chain_gearshift':'adjustable_chain_gearshift',
 'chain_conveyor':'chain_conveyor','spout':'spout','item_drain':'item_drain','hose_pulley':'hose_pulley','mechanical_pump':'mechanical_pump','fluid_tank':'fluid_tank','fluid_valve':'fluid_valve',
 'steam_engine':'steam_engine','steam_whistle':'steam_whistle','smart_fluid_pipe':'smart_fluid_pipe','automatic_clutch':'clutch','configurable_gearbox':'gearbox','valve_handle':'copper_valve_handle'}
out={}
for i in ids['createcasing']:
    p=i.split(':')[1]
    if re.search(r'creative|refined_radiance|shadow_steel|chorium|slicer',p) or '_encased_' in p: continue
    for s,b in sorted(suf.items(),key=lambda x:-len(x[0])):
        if p.endswith('_'+s):
            if b in base: out[i]=base[b]
            break
dump(f'{CORE}/machine_xp/createcasing.json',dict(sorted(out.items())))
print('createcasing',len(out))
# mixed casing: gearboxes only
mc={i:{'build':3} for i in ids['create_mixed_casing'] if i.endswith('gearbox')}
dump(f'{CORE}/machine_xp/create_mixed_casing.json',dict(sorted(mc.items()))); print('mixed',len(mc))
dump(f'{CORE}/machine_xp/create_connected.json',{f'create_connected:{k}':v for k,v in {
 'brass_gearbox':{'build':3},'vertical_brass_gearbox':{'build':3},'parallel_gearbox':{'build':3},'vertical_parallel_gearbox':{'build':3},'six_way_gearbox':{'build':3},'vertical_six_way_gearbox':{'build':3},
 'inverted_clutch':{'build':3},'inverted_gearshift':{'build':3},'centrifugal_clutch':{'build':3},'freewheel_clutch':{'build':3},'overstress_clutch':{'build':3},'shear_pin':{'build':3},'encased_chain_cogwheel':{'build':3},
 'cross_connector':{'build':3},'brass_chute':{'build':3},'inventory_access_port':{'build':3},'inventory_bridge':{'build':3},'crank_wheel':{'build':3},'large_crank_wheel':{'build':3},'dashboard':{'build':3},
 'kinetic_bridge':{'build':8},'brake':{'build':8},'item_silo':{'build':8},'fluid_vessel':{'build':8},'kinetic_battery':{'build':8},'sequenced_pulse_generator':{'build':8},'linked_transmitter':{'build':3}}.items()})
dump(f'{CORE}/machine_xp/gnkinetics.json',{f'gnkinetics:{k}':v for k,v in {'cog_crank':{'build':3},'large_cog_crank':{'build':3},'planetary_gear':{'build':8},'worm_gear':{'build':3},'magnet_gear':{'build':3},'large_magnet_gear':{'build':3},'chainable_cogwheel':{'build':3}}.items()})
dump(f'{CORE}/machine_xp/petrolsparts.json',{f'petrolsparts:{k}':v for k,v in {'differential':{'build':8},'planetary_gearset':{'build':8},'hydraulic_transmission':{'build':8},'overload_clutch':{'build':3},'brass_depot':{'build':3},
 'colossal_cogwheel':{'build':8},'redstone_transmission':{'build':3},'friction_heater':{'build':15,'first_run':10}}.items()})
dump(f'{CORE}/machine_xp/create_dragons_plus.json',{'create_dragons_plus:fluid_hatch':{'build':3},'create_dragons_plus:fragile_fluid_tank':{'build':3}})
dump(f'{CORE}/machine_xp/createcobblestone.json',{'createcobblestone:mechanical_generator':{'build':15}})
dump(f'{CORE}/machine_xp/create_mobile_packages.json',{'create_mobile_packages:bee_port':{'build':8}})
dump(f'{CORE}/machine_xp/create_things_and_misc.json',{f'create_things_and_misc:{k}':v for k,v in {'sprinkler':{'build':3},'card_press':{'build':8,'first_run':5},'card_reader':{'build':3},'radar':{'build':8},'brass_speaker':{'build':3},'sticky_launcher':{'build':3},'brass_sticky_launcher':{'build':3},'train_stop':{'build':3}}.items()})
# --- furniture/create.json ---
fu=json.load(open(f'{CORE}/furniture/create.json'))
cid=ids['create']
for i in cid:
    p=i.split(':')[1]
    if p.endswith('_seat'): fu.setdefault(i,{"category":"seat","value":3,"room":"any","act":0})
    if p.endswith('_toolbox'): fu[i]={"category":"storage","value":3,"room":"workshop","act":2}
    if p.endswith('_postbox'): fu.setdefault(i,{"category":"decor","value":2,"room":"any","act":4})
    if p.endswith('_table_cloth'): fu.setdefault(i,{"category":"table","value":2,"room":"any","act":0})
    if p.endswith('nixie_tube'): fu.setdefault(i,{"category":"decor","value":2,"room":"study","act":1})
for k,v in {'cuckoo_clock':{"category":"decor","value":5,"room":"any","act":2},'rose_quartz_lamp':{"category":"lamp","value":3,"room":"any","act":1},
            'placard':{"category":"decor","value":1,"room":"any","act":1},'desk_bell':{"category":"decor","value":2,"room":"any","act":2},'peculiar_bell':{"category":"decor","value":3,"room":"any","act":1}}.items():
    fu.setdefault('create:'+k,v)
for k in list(fu):
    if k.endswith('_seat'): fu[k]['act']=0
fu['create:schematic_table']['act']=0
dump(f'{CORE}/furniture/create.json',fu); print('furniture create',len(fu))
dump(f'{CORE}/furniture/create_things_and_misc.json',{'create_things_and_misc:neon_tube':{"category":"lamp","value":2,"room":"any","act":1},'create_things_and_misc:neon_tube_block':{"category":"lamp","value":2,"room":"any","act":1}})
# --- foods/create.json ---
dump(f'{CORE}/foods/create.json',{
 "create:bar_of_chocolate":{"calories":500,"carbs":30,"protein":3,"fat":14,"vitamins":1,"tier":"cooked","group":"preserved"},
 "create:chocolate_glazed_berries":{"calories":300,"carbs":18,"protein":1,"fat":7,"vitamins":5,"tier":"cooked","group":"fruit"},
 "create:honeyed_apple":{"calories":250,"carbs":16,"protein":0,"fat":0,"vitamins":6,"tier":"cooked","group":"fruit"},
 "create:sweet_roll":{"calories":450,"carbs":20,"protein":5,"fat":8,"vitamins":1,"tier":"cooked","group":"bread"},
 "create:builders_tea":{"calories":120,"carbs":6,"protein":1,"fat":2,"vitamins":2,"tier":"cooked","group":"never"}})
