# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-core.csv is kept by hand now. It needs the acts.json and allids.json scratch files the auditor never committed.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-core.csv"), "generators/create-core/gen_ledger2.py")
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '../..'))
from repo_paths import REPO as _REPO  # noqa: E402  (#1042)
import json,csv,re
exec(open('gen_ledger.py').read())
A=json.load(open('acts.json'))['act']; IDS=json.load(open('allids.json'))
NAMES={}
import glob as G
for f in G.glob('ids_*.txt'):
    for l in open(f):
        i,n=l.rstrip('\n').split('\t'); NAMES[i]=n
def AUTO(ns,default=1,overrides=None,skip=()):
    for i in IDS[ns]:
        if any(re.search(p,i) for p in skip): continue
        a=A.get(i,default)
        R(ns,i,a,f'Engineering {LV[a]}; its recipe\'s materials (Act {a})',name=NAMES.get(i,''),**ENG)
# ---- create_connected ----
AUTO('create_connected',1)
cc='create_connected'
R(cc,'create_connected:*copycat*','-','',change='cut',mech='config',repl='Copycats+ (copycats:*) and Create\'s copycat panel and step',notes='feature_categories.copycats = false; placed ones migrate to Copycats+',name='Copycat set')
for p,a,n in [('*linked_*',4,'Linked buttons, levers, transmitter: wireless wiring, Act 4 like redstone links'),('redstone_link_wildcard',4,'Wildcard link'),('*kinetic_battery*',2,'Precision mechanism'),
  ('control_chip',2,''),('incomplete_control_chip',2,''),('brake',4,'Obsidian'),('fan_haunting_catalyst',4,'Soul fire'),('fan_seething_catalyst',4,'Blaze cake'),('fan_smoking_catalyst',1,'Fire'),
  ('fan_sculking_catalyst',6,'Sculk catalyst (Deep Dark)'),('fan_ending_catalyst_*',8,'Dragon head or breath (the End)'),('fan_withering_catalyst',7,'Wither rose'),('fan_enriched_catalyst',4,'Enriched soul soil (mod not in the pack)'),
  ('fan_resonance_catalyst',3,'Amethyst'),('item_silo',3,'Converted from an item vault (bronze, Act 3)'),('kinetic_bridge_destination',1,'Internal'),('wrapped_copycat_*','-','')]:
    if a=='-': continue
    R(cc,f'{cc}:{p}',a,f'Engineering {LV[a]}; {n}',change='gate' if p=='item_silo' else 'keep',mech='datapack' if p=='item_silo' else 'none',**ENG,notes='Direct recipe removed; only the vault conversion stays' if p=='item_silo' else '')
R(cc,f'{cc}:sequenced_pulse_generator',2,'Engineering 10; precision mechanism',change='hook',mech='core-hook',repl='Exile Core wiring timers (#22)',**ENG)
R(cc,f'{cc}:creative_fluid_vessel',0,'Creative only',change='hide',mech='datapack')
R(cc,f'{cc}:music_disc_*',1,'Music discs (loot)',notes='Keep as collectibles; the bosses family may place them in loot')
R(cc,'mechanic:fan_catalysts',1,'Fan catalysts per processing type and dye',kind='mechanic',notes='Each catalyst is reachable at the act of its source block (dyes 1, soul fire 4, sculk 6, the End 8)')
# ---- gnkinetics ----
AUTO('gnkinetics',1); R('gnkinetics','gnkinetics:creative_gear_motor',0,'Creative only',change='hide',mech='datapack')
R('gnkinetics','gnkinetics:*_struct',1,'Internal multiblock part')
# ---- petrolsparts ----
AUTO('petrolsparts',0)
R('petrolsparts','petrolsparts:*encased*',0,'Engineering 1; casing on a part',**ENG); R('petrolsparts','petrolsparts:brass_encased*',1,'Engineering 5; brass casing',**ENG)
R('petrolsparts','petrolsparts:bevel_cogwheel/*',0,'Model'); R('petrolsparts','petrolsparts:*assemblage*',0,'Engineering 1; shaft parts',**ENG)
R('petrolsparts','petrolsparts:pneumatic_tube','-','',name='Pneumatic Tube',change='cut',mech='config',repl='Create belts, chutes and chain conveyors',notes='recipes.pneumaticTube = false: one item transport (redundancy audit)')
R('petrolsparts','petrolsparts:friction_heater',4,'Engineering 22; high-friction compound (obsidian, superheated)',name='Friction Heater',change='config',mech='config',**ENG,notes='Heated from rotation; superHeatedMinSpeedDifference = 1024 so it never superheats')
R('petrolsparts','petrolsparts:redstone_transmission',1,'Engineering 5; shaft and redstone',change='hook',mech='core-hook',repl='Exile Core wiring (#22)',**ENG)
R('petrolsparts','petrolsparts:hydraulic_transmission',2,'Engineering 10; precision mechanism',**ENG); R('petrolsparts','petrolsparts:movement',2,'Engineering 10; precision mechanism',**ENG)
# ---- petrolpark (library) ----
R('petrolpark','petrolpark:*',1,'Library content',change='hide',mech='datapack',notes='Petrolpark\'s shared content is switched on only by a mod that asks for it (Destroy, not in the pack)')
R('petrolpark','petrolpark:badge/*',0,'Developer badges',change='hide',mech='datapack',notes='Awarded to named people; never offered')
R('petrolpark','petrolpark:shared/redstone_programmer',2,'Engineering 10; Petrol\'s Parts recipe (brass casing, precision mechanism, link)',change='hook',mech='core-hook',repl='Exile Core wiring timers (#22)',**ENG)
R('petrolpark','petrolpark:encased_crushing_wheel_controller',1,'Internal crushing wheel part')
# ---- createcasing ----
cs='createcasing'
R(cs,f'{cs}:*',1,'Engineering 5; casing variant of a Create part',name='Casing variants',kind='block',**ENG,notes='Looks, not systems: each variant runs the same job as its Create base (decor welcome)')
for w in ['oak','spruce','birch','jungle','acacia','dark_oak','mangrove','cherry','bamboo','crimson','warped','andesite','copper','glass']:
    R(cs,f'{cs}:{w}_*',0,'Engineering 1; wood or andesite/copper variant',kind='block',**ENG)
R(cs,f'{cs}:*andesite_encased*',0,'Engineering 1; andesite casing',kind='block',**ENG); R(cs,f'{cs}:*copper_encased*',0,'Engineering 1; copper casing',kind='block',**ENG)
for m in ['brass','zinc','industrial_iron','weathered_iron']: R(cs,f'{cs}:*{m}*',1,f'Engineering 5; {m.replace("_"," ")}',kind='block',**ENG)
for s in ['press','mixer','deployer','encased_fan','mechanical_*','portable_*','clutch','automatic_clutch','gearshift','*chain_drive','*chain_gearshift','*fluid*','spout','item_drain','hose_pulley','configurable_gearbox']:
    R(cs,f'{cs}:*_{s}',1,'Engineering 5; same as the Create machine (Act 1)',kind='block',**ENG)
R(cs,f'{cs}:*steam_*',2,'Engineering 10; gold sheet (as the Create steam engine)',kind='block',**ENG)
R(cs,f'{cs}:*railway*',4,'Engineering 22; train casing (obsidian)',kind='block',**ENG)
R(cs,f'{cs}:*_sheet',1,'Pressed',station='create:mechanical_press',skill='engineering'); R(cs,f'{cs}:andesite_sheet',1,'Pressed andesite alloy',station='create:mechanical_press',skill='engineering')
for p,n in [('*creative*','Creative only'),('*refined_radiance*','Refined radiance has no source in Create 6'),('*shadow_steel*','Shadow steel has no source in Create 6'),('*chorium*','Chorium: not on the materials table'),('*slicer*','Slice and Dice is not in the pack')]:
    R(cs,f'{cs}:{p}',7,n,kind='block',change='hide',mech='datapack')
R(cs,f'{cs}:recaser*',1,'Engineering 5; swaps a part\'s casing',**ENG)
# ---- create_mixed_casing ----
mc='create_mixed_casing'
R(mc,f'{mc}:*',1,'Construction 5; mixed casing (decor)',name='Mixed casings',kind='block',**CON,notes='Decor: two casings in one block; same jobs as Create\'s encased parts')
R(mc,f'{mc}:*andesite*',0,'Construction 1; andesite and wood',kind='block',**CON); R(mc,f'{mc}:*casing_plank*',0,'Construction 1; planks',kind='block',**CON); R(mc,f'{mc}:*casing_plate*',1,'Construction 5',kind='block',**CON)
for m in ['brass','iron','copper']: R(mc,f'{mc}:*{m}*',1,f'Construction 5; {m}',kind='block',**CON)
R(mc,f'{mc}:*railway*',4,'Construction 22; train casing',kind='block',**CON)
for i in IDS['create'] :
    pass
# create_mixed_casing also registers a few create:* ids? covered by create rows
# ---- create_power_loader ----
pl='create_power_loader'
R(pl,f'{pl}:*andesite_chunk_loader','-','',name='Andesite Chunk Loader',kind='block',change='cut',mech='datapack',repl='Exile Commons towns and Outpost Deeds (chunk keeping)',notes='#72: chunk loading is the economy\'s; recipe removed, every mode off by config')
R(pl,f'{pl}:*brass_chunk_loader','-','',name='Brass Chunk Loader',kind='block',change='cut',mech='datapack',repl='Exile Commons towns and Outpost Deeds (chunk keeping)',notes='#72: not needed. Create trains run through unloaded chunks on the rail graph by themselves, and their stations sit in towns or under Outpost Deeds, which keep them loaded; a loader on a contraption that never moves would be a stationary loader. Recipe removed, every mode off by config')
# ---- create_mobile_packages ----
mp='create_mobile_packages'
for i,n in [('robo_bee','Robo Bee'),('bee_port','Bee Port'),('drone_port',''),('mobile_packager','Mobile Packager'),('portable_stock_ticker','Portable Stock Ticker')]:
    R(mp,f'{mp}:{i}',4,'Engineering 22; needs a packager or stock ticker (Act 4)',name=n,**ENG,change='config' if i=='robo_bee' else 'keep',mech='config' if i=='robo_bee' else 'none',notes='Load a Robo Bee Port with a bee and an addressed package. Hand launches leave the package with you.' if i=='robo_bee' else '')
R(mp,'mechanic:robo_bee_delivery',4,'Bee ports and packagers',kind='mechanic',change='config',mech='config',notes='Ports check a 256-block radius before sending to another port or a player on the network.')
# ---- create_pattern_schematics ----
for i in IDS['create_pattern_schematics']: R('create_pattern_schematics',i,1,'Engineering 5; iron sheet and paper',name=NAMES.get(i,''),**ENG)
# ---- extendedwrenches ----
ew='extendedwrenches'
R(ew,f'{ew}:*',1,'Engineering 5; a wrench with augments',name='Extended Wrench',**ENG,notes='A Create tool, not gear: kept. Augments use trim templates (structure loot)')
R(ew,f'{ew}:wrench_cog_augment',1,'Copper sheet',**ENG); R(ew,f'{ew}:nope_fake_wrench_name_i_hate_you_registrate',0,'Internal',change='hide',mech='datapack')
# ---- create_things_and_misc ----
AUTO('create_things_and_misc',1)
tm='create_things_and_misc'
for i,rp in [('*_knife','Tinkers dagger (gear family)'),('sticky_boots_boots','Tinkers boots (gear family)'),('spout_gun*','Create spouts and Tinkers tools'),('stoup_gun_water','Create spouts and Tinkers tools'),
  ('experience_sheet','Resonance (Arcana machines)'),('mending_rune','Tinkers repair (Mending leaves the pack)'),('incomplete_mending_rune','Tinkers repair'),('netherite_portable_whistle','create_things_and_misc:portable_whistle')]:
    R(tm,f'{tm}:{i}','-','',change='cut',mech='datapack',repl=rp,notes='Gear rule 6' if 'knife' in i or 'boots' in i or 'gun' in i else '')
for i,a,g in [('*_sail',0,'Engineering 1; planks, sticks, alloy (wood sails)'),('crimson_sail',4,'Crimson planks (Nether)'),('warped_sail',4,'Warped planks (Nether)'),('vibration_mechanism',6,'Amethyst and sculk (Act 6)'),('incomplete_vibration_mechanism',6,''),
  ('radar',6,'Vibration mechanism'),('brass_speaker',6,'Vibration mechanism'),('*sing*',4,'Train signs (decor)'),('train_buffer',4,'Train decor'),('train_stop',4,'Track buffer'),('ticket',4,'Train ticket'),('empty_ticket',4,'Train ticket'),
  ('portable_whistle',4,'Calls trains: gold, Act 4 use'),('blaze_ballon*',4,'Blaze burner balloon (superheat, Act 4)'),('blaze_balloon_fire',4,''),('sturdy_sheet*',4,'Sturdy sheet (obsidian)'),('powdered_obsidian_block',4,'Powdered obsidian'),('crushed_magma',4,'Crushed magma (Nether)'),
  ('magnifying_glass',3,'Amethyst lens')]:
    R(tm,f'{tm}:{i}',a,f'Engineering {LV[a]}; {g}',**ENG,change='recipe' if i=='*_sail' else 'keep',mech='datapack' if i=='*_sail' else 'none',notes='Recipes fixed: forge: tags and 1.20 result format don\'t load on NeoForge 1.21.1' if i=='*_sail' else '')
for i in ('chorus_sail','jaboticaba_sail','ramboutan_sail'): R(tm,f'{tm}:{i}',8 if i=='chorus_sail' else 0,'Wood from a mod not in the pack',change='hide',mech='datapack')
R(tm,f'{tm}:magnifying_glass',3,'Engineering 15; amethyst',change='hook',mech='core-hook',repl='Tinkers helmet goggles modifier (gear family)',**ENG,notes='An inspection tool like the goggles')
R(tm,f'{tm}:*card*',1,'Engineering 5; keycards: a wiring trigger',**ENG)
R(tm,'mechanic:things_recipe_format',0,'',kind='mechanic',change='recipe',mech='datapack',notes='20 recipes rewritten to 1.21.1 results (id, not item); unverified in game')
# ---- create_dragons_plus ----
dp='create_dragons_plus'
R(dp,f'{dp}:*',0,'Engineering 1; dye fluid from dye in a mixer',name='Dye fluids and buckets',**ENG,notes='Bulk colouring by fan')
R(dp,f'{dp}:*dragon_breath*',8,'Dragon\'s breath (the End, Act 8)',change='config',mech='config',notes='Dripstone duplication off')
R(dp,f'{dp}:fluid_hatch',1,'Engineering 5; item drain',**ENG); R(dp,f'{dp}:fragile_fluid_tank',2,'Engineering 10; gold',**ENG); R(dp,f'{dp}:levitite_fragile_fluid_tank',2,'Engineering 10; levitite (Aeronautics)',**ENG)
R(dp,f'{dp}:blaze_upgrade_smithing_template',4,'Switched off by the mod\'s own config',change='hide',mech='config'); R(dp,f'{dp}:rare_*',4,'Cosmetic package skins',change='hide',mech='datapack')
for m,a,g in [('fan_freezing',1,'Fan through powder snow'),('fan_sanding',1,'Fan through sand'),('fan_coloring',0,'Fan through dye fluid'),('fan_ending',8,'Fan through dragon\'s breath')]:
    R(dp,'mechanic:'+m,a,g,kind='mechanic')
for rid in ['freezing/breeze_rod_from_blaze_rod','freezing/slime_ball_from_magma_cream','freezing/blue_ice_from_packed_ice','freezing/packed_ice_from_ice']:
    R(dp,'recipe:create_dragons_plus:'+rid,'-','',kind='recipe',change='cut',mech='datapack',repl='The vanilla recipe or mob drop',notes='One way to make each thing')
R(dp,'mechanic:dye_lava_concrete','-','',kind='mechanic',change='cut',mech='config',repl='Mortar and concrete mixed in a basin (materials)')
# ---- createcobblestone ----
R('createcobblestone','createcobblestone:mechanical_generator',1,'Engineering 5; brass casing, drill, water and lava buckets',name='Mechanical Generator',kind='block',change='config',mech='config',**ENG,notes='The one infinite source before Act 7 (cobble and stone); basalt, limestone and scoria generators off')
# ---- mechanicals (library) ----
R('mechanicals','mechanicals:*',4,'Library package skins',change='hide',mech='datapack')
# ---- recipe-only and no-item mods ----
for ns,n in [('frogport_overhaul','Frogport capacity and relink controls (UI on Create\'s frogport, Act 4)'),('createschematicchecker','Checks a schematic against the world (client QoL)'),
             ('smart_bounds','Better contraption hitboxes'),('struts','Library for struts (Diesel Generators, Bits n Bobs)')]:
    R(ns,f'mechanic:{ns}',4 if ns=='frogport_overhaul' else 1,n,kind='mechanic')
uf='create_ultimate_factory'
exec(open('gen_dp.py').read().split("UF=")[1].split("\nfor k,why in UF.items()")[0].join(["UF=",""])) if False else None
UFd=eval(open('gen_dp.py').read().split("UF=",1)[1].split("\nfor k,why in UF.items()")[0])
for k,why in UFd.items():
    R(uf,f'recipe:{uf}:{k}','-','',kind='recipe',change='cut',mech='datapack',repl='The world source (ore, mob or loot) of that output',notes=why)
for k,a,g in [('compacting_calcite',0,'Bone meal and gravel'),('compacting_deepslate',1,'Stone and lava (finite)'),('crushing_brownmushroom',0,''),('crushing_redmushroom',0,''),('crushing_deadcorals',0,''),
              ('crushing_cryingobsidian',4,'Crying obsidian (finite)'),('mixing_dripstone',0,'Calcite and water'),('splashing_terracotta',0,'Washes dye off')]:
    R(uf,f'recipe:{uf}:{k}',a,g,kind='recipe')
with open(_REPO + '/docs/progression/ledger/create-core.csv','w',newline='') as f:
    w=csv.DictWriter(f,fieldnames=['mod','item','name','kind','act','gate','station','skill','level','change','mechanism','replaced_by','notes'])
    w.writeheader()
    for r in ROWS:
        r=dict(r); r['act']='-' if r['act'] in (None,'-') else r['act']; w.writerow(r)
print(len(ROWS))
