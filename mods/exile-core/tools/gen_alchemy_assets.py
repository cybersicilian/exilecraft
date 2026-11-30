"""Writes alchemy assets and data (models, blockstates, tags, loot, recipes, lang) into exile-core resources.

Safe to rerun: item models match tools/textures/core_items.py's sprites, the bench's block model is left to the art
thread's, tags are merged and lang keys only added when missing (#587).
"""
import json
import os
import sys

R = sys.argv[1]  # mods/exile-core/src/main/resources
LANG_EXTRA = sys.argv[2]  # generated effect/ingredient lang


def w(path, obj):
    full = os.path.join(R, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def tag(path, values):
    """Adds values to a tag file other generators also write, keeping what is there."""
    full = os.path.join(R, path)
    old = json.load(open(full))["values"] if os.path.exists(full) else []
    w(path, {"replace": False, "values": old + [v for v in values if v not in old]})


A = "assets/exile_core"
D = "data/exile_core"

# blocks
# the bench's and cauldron's block models and textures are the art thread's (stations v4; the bench's tool atlas is
# hand art on palette.json's ramps); the clay cauldron's come from gen_clay_cauldron_art.py
w(f"{A}/blockstates/alchemy_bench.json", {"variants": {"": {"model": "exile_core:block/alchemy_bench"}}})
w(f"{A}/models/item/alchemy_bench.json", {"parent": "exile_core:block/alchemy_bench"})

# items: the sprites are tools/textures/core_items.py's; a brew puts its tinted liquid in layer0 under the vessel
for k in ("paddle", "ladle", "bellows", "mortar_and_pestle", "recipe_card", "flask_body", "sea_salt", "rock_salt",
          "saltpeter", "alum"):
    w(f"{A}/models/item/{k}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"exile_core:item/{k}"}})
for k, liquid in {"flask": "flask_liquid_3", "draught": "draught_liquid", "coating": "coating_liquid"}.items():
    w(f"{A}/models/item/{k}.json", {"parent": "minecraft:item/generated", "textures": {
        "layer0": f"exile_core:item/{liquid}", "layer1": f"exile_core:item/{k}_vessel"}})

# loot and mining
for b in ("cauldron", "alchemy_bench"):
    w(f"{D}/loot_table/blocks/{b}.json", {
        "type": "minecraft:block",
        "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"exile_core:{b}"}],
                   "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
tag("data/minecraft/tags/block/mineable/pickaxe.json", ["exile_core:cauldron"])
tag("data/minecraft/tags/block/mineable/axe.json", ["exile_core:alchemy_bench"])
w(f"{D}/tags/block/alchemy_heat_sources.json", {"replace": False, "values": [
    "#minecraft:campfires", "#minecraft:fire", "minecraft:lava", "minecraft:magma_block"]})
for base in ("tincture", "oil", "resonant"):
    w(f"{D}/tags/item/alchemy_bases/{base}.json", {"replace": False, "values": []})

# recipes (1.21.1 format)
def shaped(name, pattern, key, result, count=1):
    w(f"{D}/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                                  "key": {k: ({"tag": v[1:]} if v.startswith("#") else {"item": v}) for k, v in key.items()},
                                  "result": {"id": result, "count": count}})


def shapeless(name, items, result, count=1, conditions=None):
    w(f"{D}/recipe/{name}.json", {**({"neoforge:conditions": conditions} if conditions else {}),
                                  "type": "minecraft:crafting_shapeless", "category": "misc",
                                  "ingredients": [({"tag": v[1:]} if v.startswith("#") else {"item": v}) for v in items],
                                  "result": {"id": result, "count": count}})


# the cauldron's recipe (vanilla shape, #c:ingots/iron) and cauldron_from_vanilla are kept by hand
shaped("alchemy_bench", ["BGB", "PPP"], {"B": "minecraft:glass_bottle", "G": "minecraft:glass", "P": "#minecraft:planks"}, "exile_core:alchemy_bench")
shaped("paddle", ["P", "S", "S"], {"P": "#minecraft:planks", "S": "minecraft:stick"}, "exile_core:paddle")
shapeless("ladle", ["minecraft:bowl", "minecraft:stick"], "exile_core:ladle")
shaped("bellows", ["PLP", " S "], {"P": "#minecraft:planks", "L": "minecraft:leather", "S": "minecraft:stick"}, "exile_core:bellows")
shapeless("mortar_and_pestle", ["minecraft:bowl", "minecraft:stone", "minecraft:stick"], "exile_core:mortar_and_pestle")
shaped("flask_body", [" G ", "G G", "GGG"], {"G": "minecraft:glass"}, "exile_core:flask_body", 2)
# placeholder salts until the chemistry thread (#34) makes the real ones
# sea salt is retired into ChemLib's (the salt pan makes chemlib:sodium_chloride_dust, #169): crafted only without ChemLib
shapeless("sea_salt", ["minecraft:water_bucket", "minecraft:sand"], "exile_core:sea_salt", 4,
          [{"type": "neoforge:not", "value": {"type": "neoforge:mod_loaded", "modid": "chemlib"}}])
shapeless("rock_salt", ["minecraft:calcite"], "exile_core:rock_salt", 4)
shapeless("saltpeter", ["minecraft:gunpowder", "minecraft:bone_meal"], "exile_core:saltpeter", 2)
shapeless("alum", ["minecraft:clay_ball", "minecraft:bone_meal"], "exile_core:alum", 2)

# vanilla brewing is removed: no brewing stand recipe
w("data/minecraft/recipe/brewing_stand.json", {"neoforge:conditions": [{"type": "neoforge:false"}],
                                               "type": "minecraft:crafting_shaped", "pattern": ["X"],
                                               "key": {"X": {"item": "minecraft:stone"}},
                                               "result": {"id": "minecraft:brewing_stand", "count": 1}})

# lang
lang_path = os.path.join(R, f"{A}/lang/en_us.json")
lang = json.load(open(lang_path))
new = {
    "block.exile_core.cauldron": "Cauldron",
    "block.exile_core.alchemy_bench": "Alchemy bench",
    "item.exile_core.flask": "Flask",
    "item.exile_core.draught": "Draught",
    "item.exile_core.coating": "Coating",
    "item.exile_core.recipe_card": "Recipe card",
    "item.exile_core.paddle": "Paddle",
    "item.exile_core.ladle": "Water ladle",
    "item.exile_core.bellows": "Bellows",
    "item.exile_core.mortar_and_pestle": "Mortar and pestle",
    "item.exile_core.flask_body": "Flask body",
    "item.exile_core.sea_salt": "Sea salt",
    "item.exile_core.rock_salt": "Rock salt",
    "item.exile_core.saltpeter": "Saltpeter",
    "item.exile_core.alum": "Alum",
    "exile_core.alchemy.map.water": "Water",
    "exile_core.alchemy.map.tincture": "Tincture",
    "exile_core.alchemy.map.oil": "Oil",
    "exile_core.alchemy.map.resonant": "Resonant base",
    "exile_core.alchemy.finish.sealed": "Sealed",
    "exile_core.alchemy.finish.concentrated": "Concentrated",
    "exile_core.alchemy.finish.splash": "Splash",
    "exile_core.alchemy.finish.lingering": "Lingering",
    "exile_core.alchemy.finish.stabilised": "Stabilised",
    "exile_core.alchemy.finish.quick": "Quick",
    "exile_core.alchemy.finish.deep": "Deep",
    "exile_core.alchemy.finish.tacky": "Tacky",
    "exile_core.alchemy.finish.resonant": "Resonant",
    "exile_core.alchemy.finish_refused.no_slot": "No finishing slot left on this vial",
    "exile_core.alchemy.finish_refused.duplicate": "This vial already has that finish",
    "exile_core.alchemy.finish_refused.wrong_kind": "That finish doesn't suit this brew",
    "exile_core.alchemy.finish_refused.not_thrown": "Only a splash or lingering brew takes that",
    "exile_core.alchemy.finish_refused.already_thrown": "It's already a thrown brew",
    "exile_core.alchemy.finish_refused.sludge": "Sludge can't be finished",
    "exile_core.alchemy.finish_refused.ok": "",
    "exile_core.alchemy.finished": "Finished: %s",
    "exile_core.alchemy.bench_hint": "Hold a brew in your main hand and a finishing ingredient in the other",
    "exile_core.alchemy.filled": "Filled with %s",
    "exile_core.alchemy.emptied": "You tip the cauldron out",
    "exile_core.alchemy.status": "%s, %s effects brewed, %s",
    "exile_core.alchemy.fire_lit": "fire lit",
    "exile_core.alchemy.fire_out": "no fire below",
    "exile_core.alchemy.no_base": "The cauldron is empty: fill it with a base",
    "exile_core.alchemy.bottling": "Bottle what's brewed before adding more",
    "exile_core.alchemy.sludged": "The brew has curdled to sludge",
    "exile_core.alchemy.curdled": "The marker crosses a curdle patch: sludge",
    "exile_core.alchemy.no_path": "Nothing left to stir along: add an ingredient",
    "exile_core.alchemy.at_edge": "The marker is at the edge of the map: ladle it back",
    "exile_core.alchemy.no_fire": "There is no fire under the cauldron",
    "exile_core.alchemy.heat_nothing": "The marker isn't on an effect",
    "exile_core.alchemy.heating": "Heating %s (%s/%s)",
    "exile_core.alchemy.brewed": "%s brews into the liquid",
    "exile_core.alchemy.full": "This brew holds all the effects it can",
    "exile_core.alchemy.nothing_brewed": "Nothing is brewed yet",
    "exile_core.alchemy.needs_flask": "A flask brew goes into a flask body",
    "exile_core.alchemy.needs_vial": "This brew goes into a glass vial",
    "exile_core.alchemy.card_written": "You write down the recipe",
    "exile_core.alchemy.card_repeated": "You follow the recipe card",
    "exile_core.alchemy.card_wrong_base": "This card is for %s",
    "exile_core.alchemy.card_needs_fresh": "Follow a card in a fresh base",
    "exile_core.alchemy.card_unreadable": "The card is unreadable",
    "exile_core.alchemy.card_unknown": "The card calls for %s, which no longer exists",
    "exile_core.alchemy.card_missing": "You don't carry the ingredients this card needs",
    "exile_core.alchemy.card_failed": "The recipe didn't take this time",
    "exile_core.alchemy.card_name": "Recipe card: %s",
    "exile_core.alchemy.card_base": "Base: %s",
    "exile_core.alchemy.card_steps": "%s steps",
    "exile_core.alchemy.not_ingredient": "That isn't an alchemy ingredient",
    "exile_core.alchemy.ground": "Ground %s%%",
    "exile_core.alchemy.mortar_hint": "Hold an ingredient in your other hand and use to grind it",
    "exile_core.alchemy.flask_empty": "The flask is empty: kills refill it",
    "exile_core.alchemy.tolerance": "You can't stomach another draught (%s at once)",
    "exile_core.alchemy.coating_needs_weapon": "Hold the weapon in your other hand",
    "exile_core.alchemy.coated": "Coated: %s (%s/%s hits)",
    "exile_core.alchemy.effect_line": "%s %s",
    "exile_core.alchemy.name_more": "%s (+%s)",
    "exile_core.alchemy.masterwork": "Masterwork %s",
    "exile_core.alchemy.charges": "Charges %s/%s",
    "exile_core.alchemy.not_yet": "%s needs a system that isn't built yet",
    "exile_core.alchemy.no_brewing_stand": "Brewing is done in a cauldron",
    "exile_core.alchemy.unknown_map": "No alchemy base called %s",
    "exile_core.alchemy.look_at_cauldron": "Look at a cauldron",
}
new.update(json.load(open(LANG_EXTRA)))
for k, v in new.items():  # the shipped strings have been edited since; only add the missing ones
    lang.setdefault(k, v)
with open(lang_path, "w") as f:
    json.dump(lang, f, indent=2, ensure_ascii=False)
    f.write("\n")
print(len(lang), "lang keys")
