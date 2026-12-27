# A Charm for Rain (exile_frontier:first_spark/rain_garden), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/mana_loom
advancement grant @s until exile_frontier:first_spark/mana_loom
exile trial skill all 15
give @s botania:mana_string 1
give @s botania:manaweave_cloth 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A Charm for Rain"}]
