# A tome (exile_core:spellcraft/tome), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:spellcraft/scroll
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
exile trial skill channeling 9
give @s irons_spellbooks:scroll 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A tome"}]
