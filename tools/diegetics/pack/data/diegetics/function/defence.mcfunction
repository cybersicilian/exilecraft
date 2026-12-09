# Base defence (process registry: defence): every defence block to set by hand on a wall, with ammo for both turrets.
# Each block also has its own built kit with a target to try it on; click a line below.
gamemode creative @s
give @s exile_core:arrow_turret
give @s exile_core:coin_turret
give @s exile_core:arrow_rack
give @s exile_core:ammo_crate
give @s tconstruct:arrow 32
give @s exile_commons:diamond_bead 16
give @s exile_core:barbed_coping 8
give @s exile_core:listening_drum
give @s exile_command:alarm_bell
give @s minecraft:cobblestone 64
tellraw @s {"text":"Built kits, one block each (click):","color":"gold"}
tellraw @s [{"text":" arrow_turret","color":"aqua","clickEvent":{"action":"run_command","value":"/function diegetics:process/arrow_turret"}},{"text":"  arrows in the rack, a spider comes","color":"gray"}]
tellraw @s [{"text":" coin_turret","color":"aqua","clickEvent":{"action":"run_command","value":"/function diegetics:process/coin_turret"}},{"text":"  beads for shot","color":"gray"}]
tellraw @s [{"text":" barbed_coping","color":"aqua","clickEvent":{"action":"run_command","value":"/function diegetics:process/barbed_coping"}},{"text":"  coping on a wall top","color":"gray"}]
tellraw @s [{"text":" listening_drum","color":"aqua","clickEvent":{"action":"run_command","value":"/function diegetics:process/listening_drum"}},{"text":"  hears sappers","color":"gray"}]
tellraw @s [{"text":" alarm_bell","color":"aqua","clickEvent":{"action":"run_command","value":"/function diegetics:process/alarm_bell"}},{"text":"  the bell the drum rings","color":"gray"}]
