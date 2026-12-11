# A ward ring (exile_core:spellcraft/ward_ring), act 2
gamemode survival @s
exile flag set boss/tolling_ring
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s until exile_core:spellcraft/tome
exile trial skill all 10
give @s irons_spellbooks:iron_spell_book 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"A ward ring"}]
