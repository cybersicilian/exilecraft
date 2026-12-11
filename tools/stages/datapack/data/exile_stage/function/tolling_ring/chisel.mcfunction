# Iron Chisel (exile_frontier:tolling_ring/chisel), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/concrete
exile trial skill all 5
give @s tfmg:liquid_concrete_bucket 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Iron Chisel"}]
