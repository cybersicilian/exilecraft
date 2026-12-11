# Iron at the Anvil (exile_frontier:tolling_ring/iron_tool), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s only exile_frontier:tolling_ring/root
advancement grant @s until exile_frontier:tolling_ring/smeltery
exile trial skill all 5
give @s tconstruct:smeltery_controller 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Iron at the Anvil"}]
