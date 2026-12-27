# Field Dispatch (exile_frontier:first_spark/dispatch), act 3
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s only exile_frontier:first_spark/root
advancement grant @s until exile_frontier:first_spark/factory_bell
advancement grant @s until exile_frontier:first_spark/factory_bell
advancement grant @s until exile_frontier:first_spark/town_manual
exile trial skill all 15
give @s computercraft:speaker 1
give @s computercraft:redstone_relay 1
give @s computercraft:cable 1
give @s computercraft:printed_pages 1
give @s computercraft:printed_book 1
give @s minecraft:lectern 1
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"Field Dispatch"}]
