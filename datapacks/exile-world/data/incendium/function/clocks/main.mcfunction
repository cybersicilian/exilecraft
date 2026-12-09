# Exilecraft override of Incendium 5.4.4's 1-tick clock (#2257, docs/performance.md § Fifth pass).
# Incendium's own file scanned every entity in every dimension about eleven times a tick (3.3% of the server thread).
# This does the same work in four scans: each selector below runs once and the per-entity checks moved into
# exile_world:incendium/*. On an Incendium update, diff its clocks/main.mcfunction against this before shipping.
# The one difference: an entity summoned by a mob's init this tick is first checked next tick, not later this tick.

schedule function incendium:clocks/main 1t replace

function incendium:technical/main
execute as @a at @s run function incendium:player/main
function incendium:castle/main

# mob init, entity id, mob tick (was three scans)
execute as @e[type=#incendium:mobs_no_player] at @s run function exile_world:incendium/mob

# frozen countdown and its snowflakes (was two scans)
execute as @e[type=#incendium:mobs,scores={in.frozen=1..}] at @s run function exile_world:incendium/frozen

# other: init and tick (was two scans)
execute as @e[type=#incendium:other] at @s run function exile_world:incendium/other

execute if entity @a[tag=nbs_borderofli] run function incendium:border_of_life/tick

# shield cloud effect clear (was four scans)
execute as @e[scores={in.cd_shield=1..}] run function exile_world:incendium/shield
