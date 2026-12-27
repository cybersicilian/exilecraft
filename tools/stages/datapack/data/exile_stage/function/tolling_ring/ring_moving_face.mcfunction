# The Moving Face (exile_frontier:tolling_ring/ring_moving_face), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_landing
advancement grant @s until exile_frontier:tolling_ring/ring_landing
exile trial skill all 5
give @s create:portable_storage_interface 2
give @s create:chute 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Moving Face"}]
