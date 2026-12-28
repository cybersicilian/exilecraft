# Two Kinds of Rice (exile_frontier:shards_and_steam/rice_steam), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s only exile_frontier:shards_and_steam/root
advancement grant @s until exile_frontier:shards_and_steam/rice_kitchen
advancement grant @s until exile_frontier:shards_and_steam/rice_kitchen
exile trial skill all 10
give @s wok_and_bowl:ingredient_cubby 1
give @s wok_and_bowl:rattan_basket 1
give @s kaleidoscope_cookery:pot 1
give @s kaleidoscope_cookery:kitchen_shovel 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Two Kinds of Rice"}]
