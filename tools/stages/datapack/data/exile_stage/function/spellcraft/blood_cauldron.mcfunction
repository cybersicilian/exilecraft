# The blood cauldron (exile_core:spellcraft/blood_cauldron), act 5
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s until exile_core:spellcraft/rare_ink
advancement grant @s until exile_frontier:slag_regent/root
exile trial skill all 30
give @s irons_spellbooks:rare_ink 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The blood cauldron"}]
