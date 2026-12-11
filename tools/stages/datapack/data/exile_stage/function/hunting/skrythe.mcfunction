# The Skrythe (exile_core:hunting/skrythe), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:hunting/predators
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
summon monsterexpansion:skrythe ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Skrythe"}]
