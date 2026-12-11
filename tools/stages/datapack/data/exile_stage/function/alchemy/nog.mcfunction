# Dread nog (exile_core:alchemy/nog), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s until exile_core:alchemy/many_brews
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 15
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Dread nog"}]
