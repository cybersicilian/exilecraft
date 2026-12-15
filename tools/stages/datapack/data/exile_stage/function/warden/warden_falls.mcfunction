# The Warden (exile_frontier:warden/warden_falls), act 6
gamemode survival @s
exile flag set boss/tolling_ring
exile flag set boss/splinter_matriarch
exile flag set boss/mossback_engine
exile flag set boss/foundry_keeper
exile flag set boss/slag_regent
exile flag set boss/gale_orrery
advancement grant @s from exile_core:landfall/root
advancement grant @s from exile_frontier:tolling_ring/root
advancement grant @s from exile_frontier:shards_and_steam/root
advancement grant @s from exile_frontier:first_spark/root
advancement grant @s from exile_frontier:foundry_keeper/root
advancement grant @s from exile_frontier:slag_regent/root
advancement grant @s only exile_frontier:warden/root
advancement grant @s until exile_frontier:warden/deep_dark
advancement grant @s until exile_frontier:warden/cinderite
advancement grant @s until exile_frontier:warden/gimbal
advancement grant @s until exile_frontier:warden/deep_dark
advancement grant @s until exile_frontier:warden/echo_shards
advancement grant @s until exile_frontier:warden/tuning_bell
advancement grant @s until exile_frontier:warden/soundproof
advancement grant @s until exile_frontier:warden/eldritch
advancement grant @s until exile_frontier:warden/echo_shelf
advancement grant @s until exile_frontier:warden/aether
advancement grant @s until exile_frontier:warden/icestone_room
advancement grant @s until exile_frontier:warden/ambrosium
advancement grant @s until exile_frontier:warden/skyroot
advancement grant @s until exile_frontier:warden/zanite
advancement grant @s until exile_frontier:warden/core_sample
advancement grant @s until exile_frontier:warden/excavator
exile trial skill all 38
give @s exile_frontier:cinderite_ingot 1
give @s exile_frontier:orrery_gimbal 1
give @s minecraft:echo_shard 1
give @s exile_frontier:sculk_tuning_bell 1
give @s deeperdarker:soundproof_glass 1
give @s irons_spellbooks:eldritch_manuscript 1
give @s apothic_enchanting:echoing_deepshelf 1
give @s aether:icestone 1
give @s aether:ambrosium_torch 1
give @s aether:skyroot_planks 8
give @s aether:zanite_gemstone 1
give @s immersiveengineering:coresample 1
give @s immersiveengineering:bucket_wheel 1
execute in minecraft:overworld run locate structure minecraft:ancient_city
summon minecraft:warden ~6 ~ ~
tellraw @s [{"text":"Staged: ","color":"gold"},{"text":"The Warden"}]
