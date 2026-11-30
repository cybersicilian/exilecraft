import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import json, os, copy
S='/tmp/claude-0/-home-user/8e631c1a-66c1-558e-bfdc-5ddcc23f8b21/scratchpad'
R=json.load(open(S+'/allrecipes.json'))
DP=_REPO + '/datapacks/exile-progression/data'
written=[]
def path(rid, kind='recipe'):
    ns,p=rid.split(':',1)
    return f"{DP}/{ns}/{kind}/{p}.json"
def write(p,obj):
    os.makedirs(os.path.dirname(p),exist_ok=True)
    with open(p,'w') as f: json.dump(obj,f,indent=2); f.write('\n')
    written.append(p)
def remove(rid):
    assert rid in R, rid
    write(path(rid), {"neoforge:conditions":[{"type":"neoforge:false"}]})
def replace(rid, fn):
    assert rid in R, rid
    r=copy.deepcopy(R[rid]); fn(r); write(path(rid), r)
def key(k, ing):
    def f(r): 
        assert k in r['key'], (r, k)
        r['key'][k]=ing
    return f
def swaptag(old,new):
    def f(r):
        s=json.dumps(r); assert f'"{old}"' in s, (old, r); r.clear(); r.update(json.loads(s.replace(f'"{old}"', f'"{new}"')))
    return f

# --- removals (one way per job) ---
for rid in [
 'aeronautics:mechanical_crafting/mounted_potato_cannon',   # CBC autocannon is the mounted gun
 'aeronautics:aviators_goggles',                            # head armor: gear rule
 'aeronautics:steam_vent',                                  # one envelope heater: the hot-air burner
 'createornithopterglider:elytra',                          # makes vanilla elytra: gear rule
 'createornithopterglider:crushing/elytra_crushing',
 'createornithopterglider:elytra_piece',                    # wing mesh takes leather instead
 'createornithopterglider:rope',                            # one rope (#c:ropes)
 'create_jetpack:netherite_jetpack', 'create_jetpack:netherite_jetpack_upgrade',
 'create_jetpack:netherite_jetpack_upgrade_from_netherite', # stat tier only
 'railways:benchcart',                                      # no portable crafting grid
 'pantographsandwires:book_and_pencil',                     # second writable-book recipe
 'pantographsandwires:blasting/coal_coke', 'pantographsandwires:coal_coke', 'pantographsandwires:coal_coke_block',
 'pantographsandwires:milling/crushed_coal_coke',           # one coke (materials)
 'pantographsandwires:deploying/copper_wire',               # one copper wire (materials)
 'pantographsandwires:cutting/iron_rod',                    # one iron rod (materials)
 'creategbd:beam_reactor_helmet',                           # helmet: gear rule
 'createbigcannons:mixing/alloy_steel',                     # steel is Fe+C at Act 4, Blazing (materials)
 'createbigcannons:mixing/alloy_bronze_tin', 'createbigcannons:mixing/alloy_bronze_brass',
 'createbigcannons:mixing/alloy_bronze_tinless',            # one bronze recipe, Cu3Sn (materials)
 'createbigcannons:mixing/alloy_nethersteel_cast_iron',     # one nethersteel recipe
 'createbigcannons:compacting/iron_to_cast_iron_ingot',
 'createbigcannons:compacting/iron_to_cast_iron_block',     # cast iron from the smeltery (materials)
 'createbigcannons:cutting/spring_wire_iron',               # recoil springs need steel: autocannons at Act 4
]: remove(rid)

# --- rewrites to pack materials at their act ---
replace('simulated:physics_assembler', lambda r: (r.__setitem__('pattern',[" B "," N ","ARA"]), r['key'].__setitem__('B',{"tag":"c:plates/bronze"})))
replace('offroad:tire', key('K',{"tag":"c:ingots/rubber"}))
replace('offroad:small_tire', lambda r: r.__setitem__('ingredients',[{"item":"create:shaft"},{"tag":"c:ingots/rubber"}]))
replace('offroad:monstrous_tire', key('K',{"tag":"c:ingots/rubber"}))
replace('offroad:borehead_bearing', key('S',{"tag":"c:plates/steel"}))
replace('offroad:rockcutting_wheel', key('S',{"tag":"c:plates/steel"}))
replace('aeronautics:adjustable_burner', key('S',{"tag":"c:plates/steel"}))
def jet(r):
    r['key']['E']={"item":"create:propeller"}; r['key']['P']={"tag":"c:plates/steel"}
replace('create_jetpack:jetpack', jet)
replace('createornithopterglider:wing_mesh', key('P',{"tag":"c:leathers"}))
for rid in ['createbigcannons:cannon_mount','createbigcannons:fixed_cannon_mount','createbigcannons:pair_of_cannon_wheels']:
    replace(rid, swaptag('c:plates/iron','c:plates/bronze'))
for rid in ['createbigcannons:he_shell','createbigcannons:ap_shell','createbigcannons:ap_shot','createbigcannons:shrapnel_shell','createbigcannons:fluid_shell']:
    replace(rid, swaptag('c:ingots/iron','c:ingots/steel'))
for m in ['steel','nethersteel']:
    for f in ['ingot','block','nugget']:
        replace(f'createbigcannons:melting/melt_{m}_{f}', lambda r: r.__setitem__('heat_requirement','superheated'))
replace('pantographsandwires:mechanical_crafting/pantograph', key('I',{"tag":"c:ingots/nickel"}))
replace('pantographsandwires:mechanical_crafting/tensioning_device', key('S',{"tag":"c:ingots/nickel"}))
def eng(r):
    r['results']=[x if x['id']!='minecraft:iron_helmet' else {"id":"minecraft:iron_ingot"} for x in r['results']]
replace('simulated:sequenced_assembly/engine_assembly', eng)

# --- tags ---
write(f"{DP}/createornithopterglider/tags/item/ropes.json", {"replace":False,"values":[{"id":"#c:ropes","required":False}]})
write(f"{DP}/createbigcannons/tags/item/nitro_acidifiers.json", {"replace":True,"values":[{"id":"#c:dusts/saltpeter","required":False},{"id":"#c:dusts/niter","required":False}]})
write(f"{DP}/aeronautics/tags/item/burner_fire.json", {"replace":False,"values":[{"id":"#c:storage_blocks/coal_coke","required":False}]})
print(len(written)); 
for p in written: print(p.replace(DP+'/',''))
