# The Splinter Matriarch (exile_frontier:shards_and_steam/matriarch), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/steam
advancement grant @s until exile_frontier:shards_and_steam/bellbronze
advancement grant @s until exile_frontier:shards_and_steam/precision
advancement grant @s until exile_frontier:shards_and_steam/steam
advancement grant @s until exile_frontier:shards_and_steam/arm
advancement grant @s until exile_frontier:shards_and_steam/ejector
advancement grant @s until exile_frontier:shards_and_steam/battery
advancement grant @s until exile_frontier:shards_and_steam/grey_metals
advancement grant @s until exile_frontier:shards_and_steam/deep_map
advancement grant @s until exile_frontier:shards_and_steam/heart_of_the_sea
advancement grant @s until exile_frontier:shards_and_steam/feast
advancement grant @s until exile_frontier:shards_and_steam/quicksilver
advancement grant @s until exile_frontier:shards_and_steam/tome
advancement grant @s until exile_frontier:shards_and_steam/ward_ring
advancement grant @s until exile_frontier:shards_and_steam/crossbow
advancement grant @s until exile_frontier:shards_and_steam/discord_hearts
exile trial skill all 10
give @s create:fluid_tank 1
give @s create:steam_engine 1
give @s create:steam_engine 2
give @s exile_frontier:bellbronze_ingot 1
give @s exile_frontier:tuned_core 1
give @s create:precision_mechanism 1
give @s create:mechanical_arm 1
give @s create:weighted_ejector 1
give @s create_connected:kinetic_battery 1
give @s chemlib:lead_ingot 1
give @s chemlib:silver_ingot 1
give @s minecraft:heart_of_the_sea 1
give @s minecraft:conduit 1
give @s farmersdelight:roast_chicken_block 1
give @s chemlib:mercury 1
give @s irons_spellbooks:iron_spell_book 1
give @s irons_spellbooks:frostward_ring 1
give @s tconstruct:crossbow 1
give @s exile_frontier:discord_heart 3
exile boss splinter_matriarch trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Splinter Matriarch"}]
