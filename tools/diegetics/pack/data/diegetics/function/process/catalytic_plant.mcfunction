# exile_core:catalytic_plant: Act 7. Strike the Sample Prism with the loose stone. Set lapis there, pour Resonance at lower left and feed 8 cobblestone above. Take 8 lapis at lower right after 5 seconds.
# Written by tools/diegetics/gen_processes.py from processes.json; edit that, not this.
gamemode creative @s
execute if entity @s[y_rotation=-45..45] unless entity @s[y_rotation=45] rotated 0 0 run function diegetics:process/setup/catalytic_plant
execute if entity @s[y_rotation=45..135] unless entity @s[y_rotation=135] rotated 90 0 run function diegetics:process/setup/catalytic_plant
execute if entity @s[y_rotation=135..-135] unless entity @s[y_rotation=-135] rotated 180 0 run function diegetics:process/setup/catalytic_plant
execute if entity @s[y_rotation=-135..-45] unless entity @s[y_rotation=-45] rotated -90 0 run function diegetics:process/setup/catalytic_plant
give @s exile_tinkers:loose_stone
give @s minecraft:lapis_lazuli
give @s create_enchantment_industry:experience_bucket
give @s minecraft:cobblestone 8
tellraw @s [{"text": "catalytic_plant: ", "color": "aqua"}, {"text": "Act 7. Strike the Sample Prism with the loose stone. Set lapis there, pour Resonance at lower left and feed 8 cobblestone above. Take 8 lapis at lower right after 5 seconds.", "color": "gray"}]
