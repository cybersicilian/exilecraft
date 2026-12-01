# RETIRED (2026-11-30, #1293): docs/progression/ledger/create-core.csv is kept by hand now. Part of the first-pass chain (gen_ledger2.py execs it); the scratch files it needs are gone.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/create-core.csv"), "generators/create-core/gen_ledger.py")
import csv,json
LV={0:1,1:5,2:10,3:15,4:22,5:30,6:38,7:46,8:55,9:65,10:75,11:85}
ROWS=[]
EB='exile:engineering_bench'; MAS='exile:masonry_table'; CAR='exile:carpentry_bench'; WB='exile:workbench'
def R(mod,item,act,gate,change='keep',name='',kind='item',station='',skill='',level='',mech='',repl='',notes=''):
    if skill and level=='' and str(act).isdigit(): level=LV[int(act)]
    if change in ('keep',) and not mech: mech='none'
    if not gate: gate={'cut':'Not offered: see replaced_by','hide':'Not offered'}.get(change,'Recipe removed: see replaced_by')
    ROWS.append(dict(mod=mod,item=item,name=name,kind=kind,act=act,gate=gate,station=station,skill=skill,level=level,change=change,mechanism=mech,replaced_by=repl,notes=notes))
def C(item,act,gate,**k): R('create',item,act,gate,**k)
ENG=dict(station=EB,skill='engineering')
CON=dict(station=MAS,skill='construction')
# ============ CREATE: broad decorative sets first (later rows win) ============
for st,a,why in [('andesite',0,''),('granite',0,''),('diorite',0,''),('calcite',0,''),('dripstone',0,''),('tuff',0,''),('deepslate',0,''),
                 ('limestone',1,'limestone: lava meeting honey (finite lava)'),('scoria',1,'scoria: lava meeting chocolate'),('scorchia',1,'scorchia: scoria with black dye; also the Nether layers'),
                 ('asurine',1,'no source while the Overworld striated layers are off (exile-ores); see design call'),('crimsite',1,'no source while the Overworld striated layers are off (exile-ores)'),
                 ('ochrum',1,'no source while the Overworld striated layers are off (exile-ores)'),('veridium',1,'no source while the Overworld striated layers are off (exile-ores)')]:
    C(f'create:*{st}*',a,f'Construction {LV[a]} at the masonry table; stonecut from {st}',name=f'{st.title()} palette (cut, polished, bricks, small bricks, layered, pillar, slabs, stairs, walls)',kind='block',**CON,notes=why)
C('create:*_window',0,'Construction 1 at the carpentry bench; glass and planks',name='Wood windows',kind='block',station=CAR,skill='construction',notes='Logical completion: Every Compat gives other woods their Create windows (decor family)')
C('create:*_window_pane',0,'Construction 1 at the carpentry bench',name='Wood window panes',kind='block',station=CAR,skill='construction')
C('create:*ornate_iron_window*',1,'Construction 5; iron',name='Ornate iron windows',kind='block',**CON)
C('create:*industrial_iron_window*',1,'Construction 5; iron',name='Industrial iron windows',kind='block',**CON)
C('create:*weathered_iron_window*',1,'Construction 5; iron, washed',name='Weathered iron windows',kind='block',**CON)
C('create:*framed_glass*',0,'Construction 1; glass',name='Framed glass, panes, doors, trapdoors',kind='block',**CON)
C('create:*tiled_glass*',0,'Construction 1; glass',name='Tiled glass',kind='block',**CON)
C('create:*copper_shingle*',0,'Construction 1; copper (stonecut)',name='Copper shingles, every weathering and wax',kind='block',**CON)
C('create:*copper_tile*',0,'Construction 1; copper (stonecut)',name='Copper tiles, every weathering and wax',kind='block',**CON)
C('create:*_seat',0,'Construction 1 at the carpentry bench; wool and a slab',name='Seats, every dye',kind='block',station=CAR,skill='construction',notes='Furniture (seat) in exile/furniture/create.json; 16 dyes complete')
C('create:*_toolbox',2,'Engineering 10; gold sheet',name='Toolboxes, every dye',kind='block',**ENG,notes='Furniture (storage); dyed in the grid')
C('create:*_postbox',4,'Engineering 22; package logistics',name='Postboxes, every dye',kind='block',**ENG,change='gate',mech='core-hook',notes='Inputs are Act 0 (alloy, barrel, dye); useful only with packages, so the level gates it')
C('create:*_table_cloth',0,'Construction 1; wool or metal (stonecut)',name='Table cloths, every dye and metal',kind='block',station=CAR,skill='construction',notes='Decor and furniture (table); the shop use needs a stock ticker (Act 4)')
C('create:*_valve_handle',1,'Engineering 5; copper sheet',name='Valve handles, every dye',kind='block',**ENG)
C('create:*_sail',0,'Engineering 1; wool and andesite alloy',name='Sails, every dye',kind='block',**ENG)
C('create:*nixie_tube',1,'Engineering 5; electron tube',name='Nixie tubes, every dye',kind='block',**ENG)
C('create:*_door',0,'Construction 1; casing and a wooden door',name='Casing doors',kind='block',**CON)
C('create:*_bars',0,'Construction 1; stonecut from metal',name='Metal bars',kind='block',**CON)
C('create:*_ladder',0,'Construction 1; stonecut from metal',name='Metal ladders',kind='block',**CON)
C('create:*_scaffolding',0,'Construction 1; stonecut from metal',name='Metal scaffolding',kind='block',**CON)
for m in ('brass',): C(f'create:{m}_bars',1,'Construction 5; brass',kind='block',**CON); C(f'create:{m}_ladder',1,'Construction 5; brass',kind='block',**CON); C(f'create:{m}_scaffolding',1,'Construction 5; brass',kind='block',**CON); C(f'create:{m}_door',1,'Construction 5; brass casing',kind='block',**CON); C(f'create:{m}_table_cloth',1,'Construction 5; brass',kind='block',**CON)
C('create:copper_door',0,'Construction 1; copper casing',kind='block',**CON)
C('create:train_door',4,'Construction 22; railway casing',kind='block',**CON); C('create:train_trapdoor',4,'Construction 22; railway casing',kind='block',**CON)
C('create:industrial_iron_block',1,'Construction 5; iron (stonecut)',kind='block',**CON); C('create:weathered_iron_block',1,'Construction 5; iron, washed',kind='block',**CON)
# ============ CREATE: materials ============
C('create:andesite_alloy',0,'Engineering 1; andesite with a copper or iron nugget',name='Andesite Alloy',change='recipe',mech='datapack',**ENG,notes='Crafting and mixing accept #c:nuggets/copper as well as iron (materials table)')
C('create:andesite_alloy_block',0,'Andesite alloy',kind='block',**CON)
C('create:copper_nugget',0,'Copper ingot',**ENG)
C('create:copper_sheet',1,'Pressed (mechanical press, Act 1)',station='create:mechanical_press',skill='engineering')
C('create:iron_sheet',1,'Pressed; iron',station='create:mechanical_press',skill='engineering')
C('create:golden_sheet',2,'Pressed; gold (Act 2)',station='create:mechanical_press',skill='engineering')
C('create:brass_sheet',1,'Pressed; brass',station='create:mechanical_press',skill='engineering')
C('create:brass_ingot',1,'Heated mixing on a coal burner; 2 copper with 1 zinc',name='Brass Ingot',station='create:mechanical_mixer',skill='engineering',change='recipe',mech='datapack',notes='Cu2Zn 2:1 makes 3 (was 1:1 makes 2)')
C('create:brass_nugget',1,'Brass',**ENG); C('create:brass_block',1,'Brass',kind='block',**CON)
C('create:zinc_ingot',1,'Smelted zinc ore (Act 1)',station='minecraft:furnace',skill='smithing'); C('create:zinc_nugget',1,'Zinc'); C('create:zinc_block',1,'Zinc',kind='block',**CON)
C('create:zinc_ore',1,'Mining 5; placed by datapacks/exile-ores',kind='block',skill='mining',mech='none',notes='Ore placement is world generation\'s (exile-ores); Mining XP in skill_xp/create.json')
C('create:deepslate_zinc_ore',1,'Mining 5; placed by datapacks/exile-ores',kind='block',skill='mining')
C('create:raw_zinc',1,'Mining zinc ore',skill='mining'); C('create:raw_zinc_block',1,'Raw zinc',kind='block')
for m,a in [('copper',1),('iron',1),('zinc',1),('tin',1),('gold',2),('lead',2),('silver',2),('aluminum',3),('nickel',7),('platinum',8),('uranium',8)]:
    C(f'create:crushed_raw_{m}',a,f'Crushing wheels (Act 1) on {m} ore',station='create:crushing_wheel',skill='engineering',notes='Act of its metal; the washing step for non-Create metals is the materials family\'s (request)' if m not in ('copper','iron','zinc','gold') else '')
C('create:crushed_raw_osmium',0,'No osmium in the pack',change='hide',mech='datapack',notes='Compat item for Mekanism, not in the pack')
C('create:crushed_raw_quicksilver',0,'No quicksilver in the pack',change='hide',mech='datapack',notes='Compat item for mods not in the pack')
C('create:rose_quartz',1,'Quartz (milled diorite, Act 1) with redstone',**ENG); C('create:polished_rose_quartz',1,'Sanded rose quartz',**ENG)
C('create:rose_quartz_block',1,'Rose quartz',kind='block',**CON); C('create:rose_quartz_tiles',1,'Rose quartz',kind='block',**CON); C('create:small_rose_quartz_tiles',1,'Rose quartz',kind='block',**CON)
C('create:rose_quartz_lamp',1,'Rose quartz, zinc, redstone',kind='block',**ENG,notes='Furniture (lamp)')
C('create:electron_tube',1,'Polished rose quartz and iron sheet',**ENG)
C('create:transmitter',1,'Copper sheet, lightning rod, redstone',**ENG)
C('create:precision_mechanism',2,'Sequenced assembly on gold sheet (gold is Act 2)',station='create:deployer',skill='engineering',notes='Gates arms, steam engines and speed controllers to Act 2: a new verb at the gold act')
C('create:incomplete_precision_mechanism',2,'Sequenced assembly',station='create:deployer',skill='engineering')
C('create:sand_paper',0,'Paper and sand',**ENG); C('create:red_sand_paper',0,'Paper and red sand',**ENG)
C('create:pulp',1,'Mixing wood into pulp',station='create:mechanical_mixer',skill='engineering'); C('create:cardboard',1,'Pressed pulp',station='create:mechanical_press',skill='engineering')
C('create:cardboard_block',1,'Cardboard',kind='block',**CON); C('create:bound_cardboard_block',1,'Cardboard and string',kind='block',**CON)
C('create:cinder_flour',4,'Crushed netherrack (the Nether, Act 4)',station='create:crushing_wheel',skill='engineering')
C('create:powdered_obsidian',4,'Crushed obsidian (Act 4)',station='create:crushing_wheel',skill='engineering')
C('create:unprocessed_obsidian_sheet',4,'Obsidian powder',station='create:mechanical_press',skill='engineering'); C('create:sturdy_sheet',4,'Sequenced assembly on obsidian (Act 4)',station='create:mechanical_press',skill='engineering',notes='Is #c:plates/obsidian: the train gate')
C('create:experience_nugget',None,'',change='cut',mech='datapack',repl='Resonance (Arcana machines)',notes='No vanilla XP (rule 8): removed from every crushing recipe and its block recipes')
ROWS[-1]['act']='-'
C('create:experience_block',None,'',kind='block',change='cut',mech='datapack',repl='Resonance (Arcana machines)',notes='No vanilla XP'); ROWS[-1]['act']='-'
for i in ('chromatic_compound','refined_radiance','shadow_steel','refined_radiance_casing','shadow_steel_casing'):
    C('create:'+i,7,'No source in Create 6',change='hide',mech='datapack',notes='Legacy items with no recipe; Create: Chromatic Return (materials family) has its own copies')
# ============ CREATE: kinetics (Act 0 andesite tier) ============
for i,n,a,g in [('shaft','Shaft',0,'Andesite alloy'),('cogwheel','Cogwheel',0,'Shaft and planks'),('large_cogwheel','Large Cogwheel',0,'Shaft and planks'),('andesite_casing','Andesite Casing',0,'Andesite alloy on a stripped log'),
  ('andesite_encased_shaft','',0,'Andesite casing'),('andesite_encased_cogwheel','',0,'Andesite casing'),('andesite_encased_large_cogwheel','',0,'Andesite casing'),('gearbox','Gearbox',0,'Andesite casing and cogwheels'),('vertical_gearbox','',0,'Andesite casing'),
  ('hand_crank','Hand Crank',0,'Andesite alloy and planks'),('water_wheel','Water Wheel',0,'Planks and a shaft'),('large_water_wheel','Large Water Wheel',0,'Planks and a water wheel'),('water_wheel_structure','',0,'Placed with the large water wheel'),
  ('windmill_bearing','Windmill Bearing',0,'Stone, slab, shaft'),('sail_frame','Sail Frame',0,'Andesite alloy and sticks'),('white_sail','Sail',0,'Wool'),('mechanical_bearing','Mechanical Bearing',0,'Andesite casing'),
  ('turntable','Turntable',0,'Shaft and slab'),('belt_connector','Mechanical Belt',0,'Dried kelp (raw rubber when it exists)'),('belt','',0,'Placed belt'),('basin','Basin',0,'Andesite alloy'),('depot','Depot',0,'Andesite alloy and casing'),
  ('millstone','Millstone',0,'Andesite casing, cogwheel, stone'),('wooden_bracket','',0,'Andesite alloy and planks'),('linear_chassis','',0,'Logs and alloy'),('secondary_linear_chassis','',0,'Logs and alloy'),('radial_chassis','',0,'Logs and alloy'),
  ('piston_extension_pole','',0,'Planks and alloy'),('mechanical_piston','Mechanical Piston',0,'Andesite casing and poles'),('mechanical_piston_head','',0,'Part of the piston'),('chain_conveyor','Chain Conveyor',0,'Andesite casing and large cogwheel'),
  ('analog_lever','',0,'Andesite casing'),('nozzle','Nozzle',0,'Wool and alloy'),('andesite_funnel','Andesite Funnel',0,'Alloy and kelp'),('andesite_belt_funnel','',0,'Andesite funnel'),('andesite_tunnel','Andesite Tunnel',0,'Alloy and kelp'),
  ('copper_casing','Copper Casing',0,'Copper on a stripped log'),('copper_encased_shaft','',0,'Copper casing'),('copper_encased_cogwheel','',0,'Copper casing'),('copper_encased_large_cogwheel','',0,'Copper casing'),
  ('spout','Spout',0,'Copper casing and kelp'),('clipboard','Clipboard',0,'Alloy, planks, paper'),('clipboard_0','',0,'Clipboard model'),('clipboard_1','',0,'Clipboard model'),('clipboard_2','',0,'Clipboard model'),
  ('wrench','Wrench',0,'Copper ingots and a cogwheel'),('wrench/gear','',0,'Wrench model'),('wrench/item','',0,'Wrench model'),
  ('empty_schematic','Empty Schematic',0,'Paper and dye'),('schematic_and_quill','',0,'Schematic and a feather'),('schematic','',0,'Written schematic'),('schematic_table','Schematic Table',0,'Slabs and smooth stone'),('powered_shaft','',0,'Internal shaft block')]:
    C('create:'+i,a,f'Engineering {LV[a]}; {g}',name=n,kind='block' if i not in('wrench','clipboard','empty_schematic','schematic_and_quill','schematic','sail_frame','belt_connector') else 'item',**ENG)
C('create:wrench',0,'Engineering 1; copper ingots and a cogwheel',name='Wrench',change='recipe',mech='datapack',**ENG,notes='Gold sheet became copper ingots: the wrench is the first tool of Create and of wiring (Act 1 plan)')
# Act 1 kinetics and machines (iron, zinc, brass, redstone)
for i,n,a,g in [('clutch','Clutch',1,'Redstone'),('gearshift','Gearshift',1,'Redstone'),('encased_chain_drive','',1,'Iron or zinc nuggets'),('adjustable_chain_gearshift','',1,'Electron tube'),
  ('gantry_carriage','',1,'Andesite casing'),('gantry_shaft','',1,'Redstone'),('sticker','Sticker',1,'Redstone and slime'),('sticky_mechanical_piston','',1,'Slime'),('cart_assembler','Cart Assembler',1,'Redstone'),
  ('minecart_coupling','',1,'Iron sheet'),('controller_rail','Controller Rail',2,'Gold'),('rope_pulley','Rope Pulley',1,'Iron sheet and wool'),('pulley_magnet','',1,'Part of the pulley'),('rope','',1,'Part of the pulley'),
  ('elevator_pulley','Elevator Pulley',1,'Brass casing and iron'),('elevator_contact','',1,'Placed with the elevator'),('mechanical_press','Mechanical Press',1,'Iron block'),('whisk','Whisk',1,'Iron sheet'),('mechanical_mixer','Mechanical Mixer',1,'Whisk'),
  ('propeller','Propeller',1,'Iron sheet'),('encased_fan','Encased Fan',1,'Propeller'),('mechanical_saw','Mechanical Saw',1,'Iron'),('mechanical_drill','Mechanical Drill',1,'Iron'),('mechanical_harvester','Mechanical Harvester',1,'Iron sheet'),
  ('mechanical_plough','Mechanical Plough',1,'Iron sheet'),('mechanical_roller','Mechanical Roller',1,'Crushing wheel'),('brass_hand','Brass Hand',1,'Brass sheet'),('deployer','Deployer',1,'Brass hand, electron tube'),
  ('brass_casing','Brass Casing',1,'Brass on a stripped log'),('brass_encased_shaft','',1,'Brass casing'),('brass_encased_cogwheel','',1,'Brass casing'),('brass_encased_large_cogwheel','',1,'Brass casing'),
  ('mechanical_crafter','Mechanical Crafter',1,'Brass casing, electron tube'),('crafter_slot_cover','',1,'Brass nuggets'),('crushing_wheel','Crushing Wheel',1,'Mechanical crafting'),('crushing_wheel_controller','',1,'Internal'),
  ('flywheel','Flywheel',1,'Brass'),('clockwork_bearing','Clockwork Bearing',1,'Brass casing'),('sequenced_gearshift','Sequenced Gearshift',1,'Brass casing, electron tube'),('speedometer','Speedometer',1,'Compass'),('stressometer','Stressometer',1,'Compass'),
  ('fluid_pipe','Fluid Pipe',1,'Copper sheet'),('encased_fluid_pipe','',1,'Copper casing'),('glass_fluid_pipe','',1,'Pipe and glass'),('andesite_encased_fluid_pipe','',1,'Casing'),('brass_encased_fluid_pipe','',1,'Casing'),
  ('fluid_tank','Fluid Tank',1,'Copper sheet and a barrel'),('fluid_valve','Fluid Valve',1,'Iron sheet'),('mechanical_pump','Mechanical Pump',1,'Pipe and cogwheel'),('smart_fluid_pipe','Smart Fluid Pipe',1,'Brass sheet, electron tube'),
  ('hose_pulley','Hose Pulley',1,'Copper sheet'),('item_drain','Item Drain',1,'Iron bars'),('portable_storage_interface','',1,'Chute'),('portable_fluid_interface','',1,'Chute'),('chute','Chute',1,'Iron'),('smart_chute','Smart Chute',1,'Brass, electron tube'),
  ('brass_funnel','Brass Funnel',1,'Brass, electron tube'),('brass_belt_funnel','',1,'Brass funnel'),('brass_tunnel','Brass Tunnel',1,'Brass, electron tube'),('item_hatch','Item Hatch',1,'Iron trapdoor'),('filter','Filter',1,'Iron nuggets, wool'),
  ('attribute_filter','Attribute Filter',1,'Brass nuggets, wool'),('package_filter','Package Filter',4,'Zinc nuggets, wool; for packages'),('display_board','Display Board',1,'Electron tube'),('display_link','Display Link',1,'Brass casing, transmitter'),
  ('content_observer','Smart Observer',1,'Observer (wiring may replace observers)'),('stockpile_switch','Threshold Switch',1,'Comparator (wiring may replace comparators)'),('contraption_controls','',1,'Electron tube'),
  ('metal_bracket','',1,'Iron'),('metal_girder','Metal Girder',1,'Iron sheet'),('metal_girder_encased_shaft','',1,'Girder'),('copycat_panel','Copycat Panel',1,'Zinc'),('copycat_step','Copycat Step',1,'Zinc'),('copycat_base','',1,'Internal'),('copycat_bars','',1,'Internal'),
  ('schematicannon','Schematicannon',1,'Dispenser and iron block'),('peculiar_bell','Peculiar Bell',1,'Brass'),('placard','Placard',1,'Brass sheet'),('track','Train Track',1,'Iron and zinc nuggets on sleepers (useful with trains, Act 4)'),('incomplete_track','',1,'Sequenced assembly'),
  ('minecart_contraption','',1,'Cart assembler'),('chest_minecart_contraption','',1,'Cart assembler'),('furnace_minecart_contraption','',1,'Cart assembler'),
  ('weighted_ejector','Weighted Ejector',2,'Gold sheet'),('mechanical_arm','Mechanical Arm',2,'Precision mechanism'),('rotation_speed_controller','',2,'Precision mechanism'),('steam_engine','Steam Engine',2,'Gold sheet, copper block'),
  ('steam_whistle','Steam Whistle',2,'Gold sheet'),('steam_whistle_extension','',2,'Whistle'),('cuckoo_clock','Cuckoo Clock',2,'Clock (gold)'),('mysterious_cuckoo_clock','',2,'Clock'),('desk_bell','Desk Bell',2,'Gold sheet'),
  ('lit_blaze_burner','',1,'Flint and steel on an empty burner (decorative fire, no heat for recipes)')]:
    C('create:'+i,a,f'Engineering {LV[a]}; {g}',name=n,kind='block',**ENG)
C('create:super_glue',1,'Engineering 5; iron sheet, slime',name='Super Glue',**ENG)
C('create:minecart_anchor',1,'Internal cart part',kind='block')
C('create:pulse_repeater',1,'Engineering 5; brass, redstone torch',kind='block',change='hook',mech='core-hook',repl='Exile Core wiring logic gates (#22)',**ENG,notes='Redstone logic: stays until Terraria-style wiring lands, then hidden')
for i in ('pulse_extender','pulse_timer','powered_latch','powered_toggle_latch','redstone_contact'):
    C('create:'+i,1 if i!='pulse_timer' else 3,'Engineering; redstone components',kind='block',change='hook',mech='core-hook',repl='Exile Core wiring logic gates and timers (#22)',**ENG,notes='Redstone logic: stays until wiring lands (#22)')
# heat
C('create:empty_blaze_burner',1,'Engineering 5; iron sheets round a campfire',name='Empty Blaze Burner',kind='block',change='recipe',mech='datapack',**ENG,notes='Netherrack (Act 4) became a campfire')
C('create:blaze_burner',1,'Engineering 5; empty burner and a coal block: burns coal for Heated',name='Blaze Burner (coal-fired)',kind='block',change='recipe',mech='datapack',**ENG,notes='New recipe create:crafting/kinetics/blaze_burner_from_coal. Superheated needs a blaze cake (cinder flour, Act 4). Catching a blaze still works at Act 4. Retexture/rename to a coal burner until it is fed a cake (hook, resource pack)')
C('create:blaze_cake_base',4,'Cinder flour (Nether), egg, sugar',station='create:mechanical_press',skill='engineering'); C('create:blaze_cake',4,'Filled with lava: Superheated (Blazing heat, Act 4)',station='create:spout',skill='engineering')
C('create:creative_blaze_cake',0,'Creative only',change='hide',mech='datapack')
# trains (Act 4-5)
C('create:railway_casing',4,'Engineering 22; brass casing with a sturdy (obsidian) sheet',name='Train Casing',kind='block',**ENG)
for i in ('railway_encased_shaft','railway_encased_cogwheel','railway_encased_large_cogwheel','railway_encased_fluid_pipe'): C('create:'+i,4,'Engineering 22; train casing',kind='block',**ENG)
for i,n in [('track_station','Train Station'),('track_signal','Train Signal'),('track_observer','Train Observer'),('controls','Train Controls'),('small_bogey',''),('large_bogey','')]:
    C('create:'+i,4,'Engineering 22; train casing (obsidian, Act 4)',name=n,kind='block',**ENG)
C('create:schedule',4,'Engineering 22; obsidian sheet and paper',name='Train Schedule',**ENG)
C('create:fake_track',4,'Internal',kind='block',change='hide',mech='datapack')
# logistics (Act 4-5)
C('create:packager',4,'Engineering 22; cardboard, iron, redstone and steel',name='Packager',kind='block',change='gate',mech='datapack',**ENG,notes='Steel added so package logistics open at Act 4 (storage ladder)')
C('create:repackager',4,'Engineering 22; from a packager',kind='block',**ENG)
for i,n in [('package_frogport','Package Frogport'),('stock_link','Stock Link'),('stock_ticker','Stock Ticker'),('factory_gauge','Factory Gauge'),('redstone_requester','Redstone Requester')]:
    C('create:'+i,4,'Engineering 22; needs packagers (steel, Act 4)',name=n,kind='block',**ENG)
C('create:shopping_list',4,'From a stock ticker shop',**ENG,notes='Create shops sit beside Commons\' shop counters: design call')
C('create:package',4,'Made by a packager'); C('create:package/*',4,'Package models'); C('create:cardboard_package_*',4,'Package items')
C('create:rare_*',4,'Cosmetic package skins',change='hide',mech='datapack',notes='Developer-name package skins; not offered')
C('create:package_transforms',4,'Internal',change='hide',mech='datapack')
C('create:redstone_link',4,'Engineering 22; transmitter, glowstone, casing',name='Redstone Link',kind='block',change='gate',mech='datapack',**ENG,notes='Wireless wiring is Act 4 in the wiring plan (#22); glowstone added')
C('create:linked_controller',4,'Engineering 22; redstone links',**ENG); C('create:linked_controller/*',4,'Model'); C('create:lectern_controller',4,'Linked controller on a lectern',kind='block',**ENG)
# vaults
C('create:item_vault',3,'Engineering 15; iron sheet, barrel and bronze',name='Item Vault',kind='block',change='gate',mech='datapack',**ENG,notes='Vaults are the Act 3 item storage (storage ladder); holds only items you cannot place (stockpile rule, Core #16)')
# haunting and other Act 4
C('create:haunted_bell',4,'Haunted peculiar bell (soul fire, Act 4)',kind='block',station='create:encased_fan',skill='engineering')
C('create:wand_of_symmetry',5,'Construction 30; obsidian, ender pearl, precision mechanism',name='Wand of Symmetry',station=EB,skill='construction',notes='A building tool, not gear: kept')
C('create:wand_of_symmetry/*',5,'Model')
# foods
for i,n,a,g in [('wheat_flour','Wheat Flour',0,'Milled wheat'),('dough','Dough',0,'Flour and water'),('honey','Honey (fluid)',0,'Honey'),('honey_bucket','',0,'Honey'),('honeyed_apple','Honeyed Apple',0,'Honey on an apple'),
  ('chocolate','Chocolate (fluid)',1,'Heated mixing'),('chocolate_bucket','',1,'Chocolate'),('bar_of_chocolate','Bar of Chocolate',1,'Compacted chocolate'),('chocolate_glazed_berries','',1,'Chocolate on berries'),
  ('sweet_roll','Sweet Roll',0,'Milk on bread'),('builders_tea','Builder\'s Tea',1,'Heated mixing'),('tree_fertilizer','Tree Fertilizer',0,'Corals, flowers, bone meal')]:
    C('create:'+i,a,g,name=n,skill='cooking' if i not in('tree_fertilizer',) else 'farming',notes='Food row in exile/foods/create.json' if i in ('honeyed_apple','bar_of_chocolate','chocolate_glazed_berries','sweet_roll','builders_tea') else '')
# gear: cut or hook
for i,n in [('copper_backtank','Copper Backtank'),('copper_backtank_placeable',''),('netherite_backtank','Netherite Backtank'),('netherite_backtank_placeable','')]:
    C('create:'+i,'-','',name=n,change='cut',mech='datapack',repl='Tinkers armor (breathing and fluid-tank modifiers: gear family)',notes='Gear rule 6; the tools it powered are cut too')
for i,n,rp in [('copper_diving_helmet','Copper Diving Helmet','Tinkers helmet with Respiration (gear family)'),('copper_diving_boots','Copper Diving Boots','Tinkers boots with Depth Strider (gear family)'),
  ('netherite_diving_helmet','Netherite Diving Helmet','Tinkers helmet with Respiration (gear family)'),('netherite_diving_boots','Netherite Diving Boots','Tinkers boots with Depth Strider (gear family)'),
  ('potato_cannon','Potato Cannon','Tinkers bows and Create Big Cannons'),('potato_cannon/*','','Tinkers bows'),('extendo_grip','Extendo Grip','Tinkers Reach modifier (gear family)'),('extendo_grip/*','','Tinkers Reach modifier'),
  ('cardboard_sword','Cardboard Sword','Tinkers weapons'),('cardboard_sword/*','','Tinkers weapons'),('cardboard_helmet*','Cardboard armor','Tinkers armor'),('cardboard_chestplate*','','Tinkers armor'),('cardboard_leggings*','','Tinkers armor'),('cardboard_boots*','','Tinkers armor')]:
    C('create:'+i,'-','',name=n,change='cut',mech='datapack',repl=rp,notes='Gear rule 6')
C('create:goggles',2,'Engineering 10; gold sheet, glass',name='Engineer\'s Goggles',change='hook',mech='core-hook',repl='Tinkers helmet modifier that shows kinetic readouts (gear family)',**ENG,notes='Stays until the modifier exists (rule 9), then cut')
C('create:crafting_blueprint',0,'Painting and crafting table',name='Crafting Blueprint',change='hook',mech='core-hook',repl='Station recipe cards (Exile Core #20)',notes='Crafts from the inventory with no station: hidden once stations land')
C('create:handheld_worldshaper',0,'Creative only',change='hide',mech='datapack'); C('create:handheld_worldshaper/*',0,'Model',change='hide',mech='datapack')
for i in ('creative_motor','creative_fluid_tank','creative_crate'): C('create:'+i,0,'Creative only',kind='block',change='hide',mech='datapack')
# ============ CREATE: fluids and mechanics ============
for f,a,g in [('honey',0,'Honey bottles or blocks'),('chocolate',1,'Heated mixing'),('tea',1,'Heated mixing'),('potion',1,'Mixer brewing (alchemy family decides)')]:
    R('create','fluid:create:'+f,a,g,kind='fluid')
M=lambda n,a,g,**k: R('create','mechanic:'+n,a,g,kind='mechanic',**k)
M('create_rotation',0,'Water wheels, windmills, hand cranks',notes='The pack\'s power for Acts 0-3; 1 su = 10 W (units, #35)')
M('steam_power',2,'Steam engine (gold) on a heated boiler',notes='Boilers burn fuel from the one fuel table')
M('heat_heated',1,'Coal-fired blaze burner',change='recipe',mech='datapack',notes='Fire/Hot heat level ("Heated"); no blaze needed from Act 1')
M('heat_superheated',4,'Blaze cake (cinder flour from the Nether)',notes='Blazing heat level; Petrol\'s friction heater can no longer superheat (config)')
M('fan_washing',1,'Encased fan through water'); M('fan_smoking',1,'Encased fan through fire'); M('fan_blasting',1,'Encased fan through lava')
M('fan_haunting',4,'Encased fan through soul fire (soul sand from the Nether)',change='recipe',mech='datapack',notes='Haunting sand to soul sand and dirt to soul soil cut (infinite)')
M('contraptions',0,'Bearings, pistons, chassis, glue')
M('mechanical_crafting',1,'Mechanical crafters',change='hook',mech='core-hook',repl='One pattern system shared with Oritech and AE2 (Exile Core #22)',notes='Crafters stay; Core will require a learned pattern and pay base cost (no skill bonus)')
M('schematics',1,'Schematic table and schematicannon',notes='Prints from real materials; Create: Pattern Schematics adds repeats')
M('trains',4,'Train casing (obsidian), stations, schedules',notes='Act 4-5 logistics; train addons are the vehicles family\'s')
M('package_logistics',4,'Packagers (steel), frogports, stock links and tickers',change='gate',mech='datapack',notes='Act 4-5 storage ladder: links storehouses')
M('wireless_redstone',4,'Redstone links (glowstone)',change='gate',mech='datapack',notes='Create links are wireless wiring (#22)')
M('xp_from_crushing',0,'',change='cut',mech='datapack',repl='Resonance (Arcana machines)',notes='Experience nuggets stripped from 160 Create recipes'); ROWS[-1]['act']='-'
M('item_copying',0,'Copy clipboards, schedules, filters in the grid')
M('ponder',0,'Built-in Ponder scenes',notes='In-world, allowed (skeuomorphic rule)')
M('infinite_fluids',7,'Hose pulley and bottomless pumping',change='config',mech='config',notes='World generation owns create-server.toml [fluids] (hosePulleyBlockThreshold = -1)')
M('seated_mobs',0,'Seats hold players and passive mobs only',change='config',mech='config',notes='seatHostileMobs = false: no mob trap in a box')
M('gravel_iron',0,'',change='loot',mech='datapack',repl='Iron ore (exile-ores)',notes='Washed gravel no longer gives iron nuggets: cobble generator plus washing was infinite iron'); ROWS[-1]['act']='0'
M('quartz_from_diorite',1,'Millstone or crushing wheel on diorite',change='recipe',mech='datapack',notes='Moved from crushing to milling so the millstone reaches it: quartz for electron tubes before the Nether')
for rid,why in [('mixing/lava_from_cobble','infinite lava; Oritech\'s endless well at Act 7'),('haunting/soul_sand','infinite soul sand'),('haunting/soul_soil','infinite soul soil'),('crafting/appliances/chain_from_zinc','second chain recipe'),
  ('crafting/appliances/book','second book recipe'),('crafting/appliances/item_frame','second item frame recipe'),('crafting/appliances/name_tag','second name tag recipe'),('crafting/appliances/slime_ball','slime from dough'),
  ('crafting/curiosities/cake','second cake recipe'),('filling/glowstone','second glowstone source'),('filling/redstone','second redstone source'),('filling/gunpowder','second gunpowder source')]:
    rep={'mixing/lava_from_cobble':'Finite lava (world generation); oritech endless well at Act 7','haunting/soul_sand':'Nether soul sand','haunting/soul_soil':'Nether soul soil','filling/glowstone':'Nether glowstone','filling/redstone':'Redstone ore (exile-ores)','filling/gunpowder':'Chemistry gunpowder (KNO3, C, S)','crafting/appliances/slime_ball':'Slimes'}.get(rid,'The vanilla recipe')
    R('create','recipe:create:'+rid,'-','',kind='recipe',change='cut',mech='datapack',repl=rep,notes=why)
json.dump(ROWS,open('rows_create.json','w'))
