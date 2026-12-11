# The Wilden Chimera (exile_core:glyphcraft/chimera), act 5
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s until exile_core:glyphcraft/glyphs
advancement grant @s until exile_frontier:slag_regent/root
exile trial skill all 30
give @s ars_nouveau:scribes_table 1
give @s ars_nouveau:novice_spell_book 1
summon ars_nouveau:wilden_boss ~4 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Wilden Chimera"}]
