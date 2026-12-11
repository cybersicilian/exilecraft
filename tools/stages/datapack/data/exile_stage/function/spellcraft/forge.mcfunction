# The scroll forge (exile_core:spellcraft/forge), act 1
gamemode survival @s
advancement grant @s from exile_core:landfall/root
advancement grant @s until exile_core:spellcraft/scroll
advancement grant @s until exile_frontier:tolling_ring/root
exile trial skill all 5
give @s irons_spellbooks:scroll 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The scroll forge"}]
