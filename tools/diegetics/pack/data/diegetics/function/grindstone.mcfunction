# Salvage and arrows on an assembly bench: the vanilla grindstone and fletching table are cut (#2415).
# Arrows: sneak-use the head, shaft and fletching on the stump's top, then hit it with the hammerstone.
# Salvage: put the pickaxe together first, then sneak-use the finished pickaxe alone on the stump and hammer it apart.
gamemode creative @s
give @s tconstruct:arrow_head[custom_data={Material:"tconstruct:flint"}] 4
give @s tconstruct:arrow_shaft[custom_data={Material:"tconstruct:wood"}] 4
give @s tconstruct:fletching[custom_data={Material:"tconstruct:feather"}] 4
give @s exile_core:oak_crafting_stump
give @s tconstruct:tinker_station
give @s exile_core:arrow_rack
give @s exile_tinkers:loose_granite 16
give @s tconstruct:pick_head[custom_data={Material:"tconstruct:iron"}]
give @s tconstruct:tool_handle[custom_data={Material:"tconstruct:wood"}]
give @s tconstruct:tool_binding[custom_data={Material:"tconstruct:iron"}]
