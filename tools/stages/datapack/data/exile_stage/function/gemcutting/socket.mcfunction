# Set in a socket (exile_core:gemcutting/socket), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:gemcutting/rough
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s apotheosis:gem 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Set in a socket"}]
