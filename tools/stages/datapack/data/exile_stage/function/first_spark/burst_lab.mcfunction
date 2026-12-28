# Around the Corner (exile_frontier:first_spark/burst_lab), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/mana_clock
advancement grant @s until exile_frontier:first_spark/mana_clock
exile trial skill all 15
give @s botania:mana_detector 1
give @s botania:mana_powder 1
give @s botania:animated_torch 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Around the Corner"}]
