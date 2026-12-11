# Rare ink (exile_core:spellcraft/rare_ink), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s until exile_core:spellcraft/uncommon_ink
advancement grant @s until exile_frontier:first_spark/root
exile trial skill all 15
give @s irons_spellbooks:uncommon_ink 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Rare ink"}]
