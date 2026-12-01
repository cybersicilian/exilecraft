# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/create is kept by hand now. A run on 30 Nov rewrote 85 files before failing on a dropped mod.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/create"), "generators/create-core/gen_dp.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
exec(open('rx.py').read())
import os, copy
DP=_REPO + '/datapacks/exile-progression/data'
OFF={"neoforge:conditions":[{"type":"neoforge:false"}]}
written={}
def put(rid, obj, why):
    ns,p=rid.split(':',1)
    path=f'{DP}/{ns}/recipe/{p}.json'
    os.makedirs(os.path.dirname(path),exist_ok=True)
    with open(path,'w') as f: json.dump(obj,f,indent=2); f.write('\n')
    written[rid]=why
ALL={}
for j in JARS:
    for p,s in flat(load(j)): ALL.update(s.get('recipes',{}))
def need(rid):
    assert rid in ALL, rid
    return copy.deepcopy(ALL[rid])
def off(rid, why):
    need(rid); put(rid, OFF, 'cut: '+why)

# --- Create rewrites ---
r=need('create:crafting/materials/andesite_alloy'); r['key']['B']=[{"tag":"c:nuggets/iron"},{"tag":"c:nuggets/copper"}]; put('create:crafting/materials/andesite_alloy',r,'recipe: copper nuggets too, so andesite alloy is Act 0')
r=need('create:mixing/andesite_alloy'); r['ingredients'][1]=[{"tag":"c:nuggets/iron"},{"tag":"c:nuggets/copper"}]; put('create:mixing/andesite_alloy',r,'recipe: copper nuggets too')
r=need('create:mixing/brass_ingot'); r['ingredients']=[{"tag":"c:ingots/copper"},{"tag":"c:ingots/copper"},{"tag":"c:ingots/zinc"}]; r['results']=[{"id":"create:brass_ingot","count":3}]; put('create:mixing/brass_ingot',r,'recipe: Cu2Zn 2:1 per the materials table')
r=need('create:crafting/kinetics/wrench'); r['key']['G']={"tag":"c:ingots/copper"}; put('create:crafting/kinetics/wrench',r,'recipe: copper, not gold, so the wrench is Act 0')
r=need('create:crafting/kinetics/empty_blaze_burner'); r['key']['A']={"item":"minecraft:campfire"}; put('create:crafting/kinetics/empty_blaze_burner',r,'recipe: an iron cage round a campfire, not netherrack (Act 1, not 4)')
put('create:crafting/kinetics/blaze_burner_from_coal',{"type":"minecraft:crafting_shapeless","category":"misc","ingredients":[{"item":"create:empty_blaze_burner"},{"tag":"c:storage_blocks/coal"}],"result":{"id":"create:blaze_burner","count":1}},'new: a coal-fired burner at Act 1 (Heated on coal); Superheated needs a blaze cake (cinder flour, Act 4)')
r=need('create:crafting/kinetics/item_vault'); r['pattern']=["B","C","Z"]; r['key']['Z']={"tag":"c:ingots/bronze"}; put('create:crafting/kinetics/item_vault',r,'gate: bronze, so vaults are Act 3 (storage ladder)')
r=need('create:crafting/logistics/packager'); r['pattern']=[" C ","CAC","RSR"]; r['key']['S']={"tag":"c:ingots/steel"}; put('create:crafting/logistics/packager',r,'gate: steel, so Create logistics open at Act 4')
r=need('create:crafting/logistics/redstone_link'); r['pattern']=["C","D","S"]; r['key']['D']={"tag":"c:dusts/glowstone"}; put('create:crafting/logistics/redstone_link',r,'gate: glowstone, so wireless links are Act 4 (wiring plan)')
r=need('create:splashing/gravel'); r['results']=[x for x in r['results'] if x['id']!='minecraft:iron_nugget']; put('create:splashing/gravel',r,'loot: no iron from washed gravel (cobble generator would make it infinite)')
for src,dst in [('create:crushing/diorite','create:milling/diorite'),('create:crushing/diorite_recycling','create:milling/diorite_recycling')]:
    r=need(src); r.pop('neoforge:conditions',None); r['type']='create:milling'; r['processing_time']=250; put(dst,r,'new: quartz from milled diorite, so electron tubes are reachable at Act 1 (crushing wheels run milling too)'); off(src,'moved to milling, same recipe on both machines')
# --- Create removals ---
for rid,why in [
 ('create:mixing/lava_from_cobble','infinite lava from the cobble generator; lava stays finite until Act 7 (Oritech endless well)'),
 ('create:haunting/soul_sand','infinite soul sand (and gold and quartz by washing it); soul sand comes from the Nether'),
 ('create:haunting/soul_soil','infinite soul soil; it comes from the Nether'),
 ('create:crafting/appliances/chain_from_zinc','second recipe for chain'),
 ('create:crafting/appliances/book','second recipe for books'),
 ('create:crafting/appliances/item_frame','second recipe for item frames'),
 ('create:crafting/appliances/name_tag','second recipe for name tags'),
 ('create:crafting/appliances/slime_ball','slime from dough: second source of slime'),
 ('create:crafting/curiosities/cake','second recipe for cake'),
 ('create:crafting/materials/experience_block','no vanilla XP'),
 ('create:crafting/materials/experience_nugget_from_block','no vanilla XP'),
 ('create:filling/glowstone','second source of glowstone'),('create:filling/redstone','second source of redstone'),('create:filling/gunpowder','second source of gunpowder (chemistry owns it)'),
]+[(f'create:crafting/appliances/cardboard_{x}','gear rule: cardboard armor and sword') for x in ('boots','chestplate','helmet','leggings','sword')]+[
 ('create:crafting/appliances/copper_backtank','gear rule'),('create:crafting/appliances/copper_diving_boots','gear rule'),('create:crafting/appliances/copper_diving_helmet','gear rule'),
]+[(f'create:crafting/appliances/netherite_{x}{y}','gear rule') for x in ('backtank','diving_boots','diving_helmet') for y in ('','_from_netherite')]+[
 ('create:mechanical_crafting/potato_cannon','gear rule'),('create:mechanical_crafting/extendo_grip','gear rule'),
]: off(rid,why)
# strip XP nuggets from every Create recipe that gives them
n=0
for rid,r in sorted(ALL.items()):
    if not rid.startswith('create:') or not isinstance(r,dict) or rid in written: continue
    res=r.get('results')
    if isinstance(res,list) and any(isinstance(x,dict) and x.get('id')=='create:experience_nugget' for x in res):
        r=copy.deepcopy(r); r['results']=[x for x in res if x.get('id')!='create:experience_nugget']
        if not r['results']: put(rid,OFF,'cut: only gave XP'); continue
        put(rid,r,'loot: experience nugget removed (no vanilla XP)'); n+=1
print('xp stripped',n)
# --- Ultimate Factory ---
UF={'compacting_asurine':'infinite zinc (crush it back)','compacting_crimsite':'infinite iron','compacting_ochrum':'infinite gold','compacting_veridium':'infinite copper',
 'compacting_blazepowder':'blaze rods only from blazes','compacting_coalblock':'diamonds from coal: out of act (Act 6) and a second source','compacting_tuff':'tuff crushes into four metals: an ore source with no ore',
 'compat/aeronautics_crushing_endstone':'infinite ender pearls','compat/aeronautics_mixing_endstonepowder':'infinite end stone','crushing_endstone':'infinite ender pearls',
 'compat/tfmg_crushing_limestone':'lapis and quartz from honey and lava','crushing_limestone':'lapis and quartz from honey and lava',
 'compat/wst_crushing_blackstone':'infinite wither skulls','crushing_blackstone':'infinite wither skulls (Act 7 boss material)','crushing_coral':'hearts of the sea are treasure only',
 'crushing_netherite':'netherite from nether bricks (infinite with haunting)','crushing_redsandstone':'nautilus shells are fishing and loot only','crushing_scoria':'blaze powder without blazes',
 'crushing_soulsand':'second source of glowstone','haunting_apple':'chorus fruit is an End (Act 8) material','haunting_charcoal':'charcoal to coal: free fuel upgrade','haunting_netherrack':'second source of netherrack',
 'haunting_obsidian':'second source of crying obsidian (then amethyst by crushing)','haunting_spidereye':'second recipe for fermented spider eye (alchemy owns it)','haunting_witherrose':'wither roses come from the Wither (Act 7)',
 'mixing_gunpowder':'second source of gunpowder (chemistry owns it)','mixing_redstone':'redstone from lava and netherrack: a second source of an Act 1 ore','splashing_magma_cream':'second source of slime','splashing_packed_ice':'second recipe for blue ice'}
for k,why in UF.items(): off('create_ultimate_factory:'+k,why)
# --- Things and Misc ---
for k,why in [('brass_knife_craft','gear rule'),('copper_knife_craft','gear rule'),('zinc_knif_craft','gear rule'),('slime_boost_craft','gear rule: sticky boots'),
 ('spout_craft','gear rule: spout gun'),('water_gun_c_raft','gear rule'),('lava_gun_craft','gear rule'),('honey_gun_craft','gear rule'),('chocolate_gun_craft','gear rule'),('slime_gun_craft','gear rule'),
 ('experiencesheetcraft','no vanilla XP'),('mendingrunecraft','Mending leaves the pack'),('netheriteportablewithlecraft','stat tier of the portable whistle with no new verb'),
 ('mangrove_sail_craft_backport','duplicate of the mangrove sail (wildbackport is not in the pack)')]:
    off('create_things_and_misc:'+k,why)
for w in ['oak','spruce','birch','jungle','dark_oak','mangrove','cherry','crimson','warped']:
    k={'dark_oak':'dark_oak_craft','crimson':'crimson_sail_craft','warped':'warped_sail_c_raft'}.get(w,w+'_sail_craft')
    r=need('create_things_and_misc:'+k); r['key']['S']={"tag":"c:rods/wooden"}; r['key']['W']={"item":f"minecraft:{w}_planks"}
    res=r['result']; r['result']={"id":res.get('id',res.get('item')),"count":res.get('count',1)}; r['category']='building'
    put('create_things_and_misc:'+k,r,'retag: c:rods/wooden (forge: tags are empty on NeoForge 1.21), 1.21.1 result')
for k in ['chorus_sail_craft','jaboticaba_sail_craft','raboutan_sail_c_raft']:
    off('create_things_and_misc:'+k,'wood from a mod not in the pack')
import re as _re
for rid,r in sorted(ALL.items()):
    if not rid.startswith('create_things_and_misc:') or rid in written or not isinstance(r,dict): continue
    res=r.get('result')
    if isinstance(res,dict) and 'item' in res and 'id' not in res:
        r=copy.deepcopy(r); r['result']={"id":res['item'],"count":res.get('count',1)}
        put(rid,r,'recipe: 1.21.1 result format (id, not item)')
# --- Power Loader: stationary andesite loader cut ---
off('create_power_loader:empty_andesite_chunk_loader','stationary chunk loader; towns and Outpost Deeds keep chunks loaded (#72)')
off('create_power_loader:empty_brass_chunk_loader','chunk loader; trains run through unloaded chunks on their own and stations sit in kept towns or deeds (#72)')
for k,why in [('freezing/breeze_rod_from_blaze_rod','breeze rods come from breezes (trial chambers)'),('freezing/slime_ball_from_magma_cream','second source of slime'),
  ('freezing/blue_ice_from_packed_ice','second recipe for blue ice'),('freezing/packed_ice_from_ice','second (1:1) recipe for packed ice')]: off('create_dragons_plus:'+k,why)
off('create_connected:crafting/kinetics/item_silo','silos come from item vaults (Act 3) by conversion, like vaults themselves')
json.dump(written,open('written.json','w'),indent=1)
print(len(written),'files')
