# The Blaze Enchanter (exile_core:library/blaze_enchanter), act 4
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s until exile_core:library/liquid_resonance
advancement grant @s until exile_frontier:foundry_keeper/root
exile trial skill all 22
give @s create_enchantment_industry:experience_bucket 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Blaze Enchanter"}]
