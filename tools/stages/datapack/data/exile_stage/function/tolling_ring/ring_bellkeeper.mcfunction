# The Bell Keeper (exile_frontier:tolling_ring/ring_bellkeeper), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/ring_recovery
advancement grant @s until exile_frontier:tolling_ring/ring_recovery
exile trial skill all 5
give @s exile_core:basket 1
give @s minecraft:campfire 1
exile boss tolling_ring trial
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Bell Keeper"}]
