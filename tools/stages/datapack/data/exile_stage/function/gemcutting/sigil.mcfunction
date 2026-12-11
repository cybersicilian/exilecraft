# A new socket (exile_core:gemcutting/sigil), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:gemcutting/socket
advancement grant @s until exile_frontier:shards_and_steam/root
exile trial skill all 10
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A new socket"}]
