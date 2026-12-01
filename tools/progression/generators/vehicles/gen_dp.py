# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 371 files (115+/612- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/vehicles/gen_dp.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import json, os, copy
import sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from ci import load, flat
R={}
for j in ['bellsandwhistles','create-aeronautics-bundled','createbigcannons','create_jetpack','pantographs','Create-Guardian','railways-']:
    for s_ in flat(load(j)): R.update(s_.get('recipes',{}))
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
 # wave 3 folds: one-recipe steps with no verb of their own
 'createbigcannons:empty_powder_charge',                    # folded into powder_charge
 'createbigcannons:hardened_nitro',                         # smelting step folded: millstone takes congealed nitro
 'createbigcannons:pair_of_cannon_wheels',                  # folded into cannon_carriage
]: remove(rid)

ABSENT=['biomesoplenty','byg','tfc','blue_skies','natures_spirit','hexcasting','create_dd']
for rid in sorted(R):
    if rid.startswith('railways:') and '/track_' in rid and any(f'_{m}_' in rid for m in ABSENT):
        remove(rid)  # tracks for wood mods not in the pack (wave 2 holes)

# --- rewrites to pack materials at their act ---
replace('simulated:physics_assembler', lambda r: (r.__setitem__('pattern',[" B "," N ","ARA"]), r['key'].__setitem__('B',{"tag":"c:plates/bronze"})))
replace('offroad:tire', key('K',{"tag":"c:ingots/rubber"}))
replace('offroad:small_tire', lambda r: r.__setitem__('ingredients',[{"item":"create:shaft"},{"tag":"c:ingots/rubber"}]))
replace('offroad:monstrous_tire', key('K',{"tag":"c:ingots/rubber"}))
replace('offroad:borehead_bearing', key('S',{"tag":"c:plates/steel"}))
replace('offroad:rockcutting_wheel', key('S',{"tag":"c:plates/steel"}))
replace('aeronautics:adjustable_burner', key('S',{"tag":"c:plates/steel"}))
def jet(r):
    # create-core cut the copper backtank (gear rule): the jetpack holds its own air, so a fluid tank is its tank
    r['type']='create:mechanical_crafting'
    r['key']['E']={"item":"create:propeller"}; r['key']['P']={"tag":"c:plates/steel"}; r['key']['X']={"item":"create:fluid_tank"}
replace('create_jetpack:jetpack', jet)
for rid in ['createbigcannons:cannon_mount','createbigcannons:fixed_cannon_mount']:
    replace(rid, swaptag('c:plates/iron','c:plates/bronze'))
for rid in ['createbigcannons:he_shell','createbigcannons:ap_shell','createbigcannons:ap_shot','createbigcannons:shrapnel_shell','createbigcannons:fluid_shell']:
    replace(rid, swaptag('c:ingots/iron','c:ingots/steel'))
for m in ['steel','nethersteel']:
    for f in ['ingot','block','nugget']:
        replace(f'createbigcannons:melting/melt_{m}_{f}', lambda r: r.__setitem__('heat_requirement','superheated'))
replace('pantographsandwires:mechanical_crafting/pantograph', key('I',{"tag":"c:ingots/nickel"}))
replace('pantographsandwires:mechanical_crafting/tensioning_device', key('S',{"tag":"c:ingots/nickel"}))
# wave 3 folds
replace('createbigcannons:powder_charge', lambda r: r.__setitem__('ingredients',[{"item":"createbigcannons:packed_gunpowder"},{"item":"minecraft:string"},{"item":"minecraft:string"},{"tag":"minecraft:wool"}]))
replace('createbigcannons:milling/nitropowder', lambda r: r.__setitem__('ingredients',[{"item":"createbigcannons:congealed_nitro"}]))
def carriage(r):
    r['pattern']=[" SP","PPP","BLB"]; del r['key']['W']
    r['key']['B']={"tag":"c:plates/bronze"}; r['key']['L']={"tag":"minecraft:logs"}
replace('createbigcannons:cannon_carriage', carriage)
def eng(r):
    r['results']=[x if x['id']!='minecraft:iron_helmet' else {"id":"minecraft:iron_ingot"} for x in r['results']]
replace('simulated:sequenced_assembly/engine_assembly', eng)

# Create: Ornithopter Glider is cut (Ian, 2026-11-29: "Paraglider early, cut glider"): Paraglider is the one glider.
# Every one of its recipes is removed, written from the jar's list so this holds even after the jar leaves the index.
_COL = ['','_black','_blue','_brown','_cyan','_gray','_green','_light_blue','_light_gray','_lime','_magenta','_orange',
        '_pink','_purple','_red','_yellow']
for rid in (['createornithopterglider:elytra', 'createornithopterglider:crushing/elytra_crushing',
             'createornithopterglider:elytra_piece', 'createornithopterglider:rope', 'createornithopterglider:wing_mesh']
            + [f'createornithopterglider:mechanical_crafting/ornithopterglider{c}' for c in _COL]
            + [f'createornithopterglider:coloring_meshes/wing_mesh{c}_coloring' for c in _COL]):
    write(path(rid), {"neoforge:conditions":[{"type":"neoforge:false"}]})

# TFMG's jar disables CBC's only nethersteel recipe (and its forge and steel-melt recipes); bring nethersteel back
write(path('createbigcannons:mixing/alloy_nethersteel_steel'), R['createbigcannons:mixing/alloy_nethersteel_steel'])

# #c:glass is the pre-1.21 tag and is empty: metro windows take #c:glass_blocks
replace('bellsandwhistles:metro/metro_window', swaptag('c:glass','c:glass_blocks'))

# --- tags ---
write(f"{DP}/createbigcannons/tags/item/nitro_acidifiers.json", {"replace":True,"values":[{"id":"#c:dusts/saltpeter","required":False},{"id":"#c:dusts/niter","required":False}]})
write(f"{DP}/aeronautics/tags/item/burner_fire.json", {"replace":False,"values":[{"id":"#c:storage_blocks/coal_coke","required":False}]})

# --- wave 3b: colour framework (frameworks.md, "Requests to families", vehicles 1) ---
# Bulk dyeing is Garnished's fan dye blowing through Dragons Plus dye fluid; Create's fan splashing clears colour.
# One dye_blowing recipe per set and colour (input: any colour of the set), one splashing recipe per set back to its base.
COL=['white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black']
def blow(ns, setname, col, ing, out):
    write(f"{DP}/{ns}/recipe/dye_blowing/{col}/{setname}.json",
          {"type":f"garnished:{col}_dye_blowing","ingredients":[ing],"results":[{"id":out,"count":1}]})
def splash(ns, setname, members, base):
    write(f"{DP}/{ns}/tags/item/dyed/{setname}.json", {"replace":False,"values":members})
    write(f"{DP}/{ns}/recipe/splashing/{setname}.json",
          {"type":"create:splashing","ingredients":[{"tag":f"{ns}:dyed/{setname}"}],"results":[{"id":base}]})
SETS=[]  # (ns, setname, input ingredient, colour -> id, base or None)
# Steam 'n' Rails locometal: the set input is the mod's own dye group tag, read from its grid dyeing recipe
LOCO=['brass_wrapped_locometal','brass_wrapped_locometal_boiler','copper_wrapped_locometal','copper_wrapped_locometal_boiler',
      'iron_wrapped_locometal','iron_wrapped_locometal_boiler','flat_riveted_locometal','flat_slashed_locometal','locometal_boiler',
      'locometal_pillar','locometal_smokebox','plated_locometal','riveted_locometal','slashed_locometal']
for st in LOCO:
    ing=[i for i in R[f'railways:crafting/palettes/dyeing_1x/red_{st}']['ingredients'] if 'dye_groups' in i.get('tag','')][0]
    SETS.append(('railways',st,ing,lambda c,st=st:f'railways:{c}_{st}',f'railways:{st}'))
SETS.append(('railways','conductor_cap',{"tag":"railways:conductor_caps"},lambda c:f'railways:{c}_conductor_cap','railways:white_conductor_cap'))
SETS.append(('aeronautics','envelope',{"tag":"aeronautics:shaftless_envelope"},lambda c:f'aeronautics:{c}_envelope',None))  # Aeronautics ships envelope_washing
SETS.append(('simulated','handle',None,lambda c:f'simulated:{c}_handle','simulated:iron_handle'))
SETS.append(('simulated','nameplate',{"tag":"simulated:nameplate_items"},lambda c:f'simulated:{c}_nameplate','simulated:white_nameplate'))
for ns,st,ing,idf,base in SETS:
    if ing is None:  # handles: the undyed iron handle or any dyed one
        write(f"{DP}/simulated/tags/item/dyeable_handles.json", {"replace":False,"values":["simulated:iron_handle","#simulated:handle_variants"]})
        ing={"tag":"simulated:dyeable_handles"}
    for c in COL:
        blow(ns, st, c, ing, idf(c))
    if base:
        splash(ns, st, [idf(c) for c in COL if idf(c)!=base], base)
print(len(written))

