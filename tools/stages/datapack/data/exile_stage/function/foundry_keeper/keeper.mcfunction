# The Keeper (exile_frontier:foundry_keeper/keeper), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s only exile_frontier:foundry_keeper/root
advancement grant @s until exile_frontier:foundry_keeper/sealed_door
advancement grant @s until exile_frontier:foundry_keeper/gearwork_heart
advancement grant @s until exile_frontier:foundry_keeper/sealed_door
advancement grant @s until exile_frontier:foundry_keeper/steel
advancement grant @s until exile_frontier:foundry_keeper/packager
advancement grant @s until exile_frontier:foundry_keeper/frogport
advancement grant @s until exile_frontier:foundry_keeper/pylons
advancement grant @s until exile_frontier:foundry_keeper/obsidian
advancement grant @s until exile_frontier:foundry_keeper/blast_proof
advancement grant @s until exile_frontier:foundry_keeper/turtle
advancement grant @s until exile_frontier:foundry_keeper/hover_pack
advancement grant @s until exile_frontier:foundry_keeper/apparatus
exile trial skill all 22
give @s exile_frontier:gearwork_heart 1
give @s alloyed:steel_ingot 1
give @s create:packager 1
give @s create:package_frogport 1
give @s light_bulb_addon_create_crafts_and__addions:pylon_foot 1
give @s immersiveengineering:transformer 1
give @s minecraft:obsidian 4
give @s exile_core:hardened_conduit_facade 1
give @s computercraft:turtle_normal 1
give @s create_jetpack:jetpack 1
give @s ars_nouveau:enchanting_apparatus 1
exile boss foundry_keeper trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Keeper"}]
