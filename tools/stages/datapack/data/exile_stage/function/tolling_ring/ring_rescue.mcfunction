# Repairs in the Field (exile_frontier:tolling_ring/ring_rescue), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_broad_forge
advancement grant @s until exile_frontier:tolling_ring/ring_broad_forge
exile trial skill all 5
give @s tconstruct:hammer_head 1
give @s tconstruct:sledge_hammer 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Repairs in the Field"}]
