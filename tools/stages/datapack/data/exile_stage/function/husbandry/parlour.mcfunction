# The milking parlour (exile_core:husbandry/parlour), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s until exile_core:husbandry/milk
advancement grant @s until exile_frontier:first_spark/root
exile trial skill all 15
give @s minecraft:milk_bucket 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The milking parlour"}]
