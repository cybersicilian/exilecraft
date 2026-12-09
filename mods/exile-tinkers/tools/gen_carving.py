"""Carving patterns: a whittled or carved part is cut to its own item sprite, pixel for pixel (Ian, 2026-11-29).

Reads Tinkers' part sprites (assets/tconstruct/textures/item/tool/parts/<part>.png) and writes each as a 16-row
pattern under data/exile_tinkers/exile/knapping/, where KnapTable reads it as a carved pattern (media wood, bone or
cut). A cell cut on the bench is then the same pixel on the item, and on the tool the part goes into. Deterministic.

The Part Builder is retired (#2574): every part it made is made by hand here instead. Parts of stone and glass are
knapped, to the sprite shrunk to the knapping grid's 8x8; the rest are whittled (wood), carved (bone, horn, shell,
scale) or cut (leather, hide, string, vines, feathers, paper, wool, leaves). The stock rows below read each item's own
Tinkers material from Tinkers' material recipes ("material": "*"), so crimson planks make crimson parts; a part a
material can't be made of never shows on the wheel (TinkersParts.canMake). This also writes the plating dummies'
grid recipes (the Part Builder's other output): a sand cast for plating is pressed from one on a casting table.

Run from the repo root:
  python3 mods/exile-tinkers/tools/gen_carving.py mods/exile-tinkers/src/main/resources [path/to/tconstruct.jar]
"""
import json
import os
import sys
import zipfile

from tinkers_sprites import jar, rows

OUT = sys.argv[1]
JAR = jar(sys.argv[2] if len(sys.argv) > 2 else None)
NS = "exile_tinkers"

WOOD_BONE = ["wood", "bone"]

# file name: (result, sprite, wheel order, media). The gun stock is carved to Tinkers' tough handle sprite, its
# placeholder art, until it has its own (then read that sprite from this mod's textures instead).
CARVED = {
    "tool_handle": ("tconstruct:tool_handle", "tool_handle", 20, WOOD_BONE),
    "tool_binding": ("tconstruct:tool_binding", "tool_binding", 21, ["wood", "bone", "cut"]),
    "gun_stock": ("exile_tinkers:gun_stock", "tough_handle", 22, WOOD_BONE),
    # The Part Builder's craftable-material parts, cut by hand instead of in its menu (#2560). They come after the
    # gun stock's forms (23-26) on the wheel; a part a material can't be made of never shows (TinkersParts.canMake).
    "tough_handle": ("tconstruct:tough_handle", "tough_handle", 27, WOOD_BONE),
    "tough_binding": ("tconstruct:tough_binding", "tough_binding", 28, ["wood", "bone", "cut"]),
    "bow_limb": ("tconstruct:bow_limb", "bow_limb", 29, WOOD_BONE),
    "bow_grip": ("tconstruct:bow_grip", "bow_grip", 30, WOOD_BONE),
    "arrow_shaft": ("tconstruct:arrow_shaft", "arrow_shaft", 31, WOOD_BONE),
    "repair_kit": ("tconstruct:repair_kit", "repair_kit", 32, ["wood", "bone", "cut"]),
    "shield_core": ("tconstruct:shield_core", "shield_core", 33, WOOD_BONE),
    "wand_shaft": ("exile_tinkers:wand_shaft", "exile_tinkers:wand_shaft", 34, WOOD_BONE),
    # The rest of the Part Builder (#2574): heads of wood and bone, and the soft parts, cut from leather and fibre.
    "carved_pick_head": ("tconstruct:pick_head", "pick_head", 35, WOOD_BONE),
    "carved_small_axe_head": ("tconstruct:small_axe_head", "small_axe_head", 36, WOOD_BONE),
    "carved_small_blade": ("tconstruct:small_blade", "small_blade", 37, WOOD_BONE),
    "carved_adze_head": ("tconstruct:adze_head", "adze_head", 38, WOOD_BONE),
    "carved_hammer_head": ("tconstruct:hammer_head", "hammer_head", 39, WOOD_BONE),
    "carved_broad_axe_head": ("tconstruct:broad_axe_head", "broad_axe_head", 40, WOOD_BONE),
    "carved_broad_blade": ("tconstruct:broad_blade", "broad_blade", 41, WOOD_BONE),
    "carved_large_plate": ("tconstruct:large_plate", "large_plate", 42, WOOD_BONE),
    "carved_arrow_head": ("tconstruct:arrow_head", "arrow_head", 43, ["bone", "cut"]),
    "bowstring": ("tconstruct:bowstring", "bowstring", 44, ["cut"]),
    "fletching": ("tconstruct:fletching", "fletching", 45, ["cut"]),
    "laces": ("tconstruct:laces", "laces", 46, ["cut"]),
    "maille": ("tconstruct:maille", "maille", 47, ["bone", "cut"]),
    "shell": ("tconstruct:shell", "shell", 48, ["bone", "cut"]),
    "ribcage": ("tconstruct:ribcage", "ribcage", 49, ["bone"]),
    "wand_binding": ("exile_tinkers:wand_binding", "exile_tinkers:wand_binding", 50, ["cut"]),
}

# Knapped from stone and glass (#2574), after the hand-drawn heads of gen_act0.py (orders 0-6) on the wheel: file
# name: (result, sprite, wheel order). Rock and flint have handle and binding stats too, as in the Part Builder.
KNAPPED = {
    "knapped_hammer_head": ("tconstruct:hammer_head", "hammer_head", 60),
    "knapped_broad_axe_head": ("tconstruct:broad_axe_head", "broad_axe_head", 61),
    "knapped_broad_blade": ("tconstruct:broad_blade", "broad_blade", 62),
    "knapped_large_plate": ("tconstruct:large_plate", "large_plate", 63),
    "knapped_tool_handle": ("tconstruct:tool_handle", "tool_handle", 64),
    "knapped_tool_binding": ("tconstruct:tool_binding", "tool_binding", 65),
    "knapped_tough_handle": ("tconstruct:tough_handle", "tough_handle", 66),
    "knapped_tough_binding": ("tconstruct:tough_binding", "tough_binding", 67),
    "knapped_repair_kit": ("tconstruct:repair_kit", "repair_kit", 68),
    "knapped_shield_core": ("tconstruct:shield_core", "shield_core", 69),
    "knapped_shell": ("tconstruct:shell", "shell", 70),
    "focus_crystal": ("exile_tinkers:focus_crystal", "exile_tinkers:focus_crystal", 71),
}

# Stock rows ("material": "*": each item's own Tinkers material). Stock that is a block (planks, logs, wool, leaves,
# packed ice) is laid only with a knife, or for knapping a hammerstone, in the other hand (KnapEvents).
def opt(i):
    return {"id": i, "required": False}

STOCK = {
    # whittled: planks and logs of every wood (their variant: crimson, warped, the slimewoods), bamboo, cactus, chorus
    "wood_stock": ("wood", "minecraft:stripped_oak_log", "carving_stock", [
        "#minecraft:planks", "#minecraft:logs", "minecraft:bamboo", "#minecraft:bamboo_blocks", "minecraft:cactus",
        "minecraft:popped_chorus_fruit", opt("#c:treated_wood"), opt("tconstruct:blazewood"),
        opt("tconstruct:nahuatl")]),
    # carved: the other bones, horn, shell and scale
    "bone_stock": ("bone", "minecraft:bone_block", "carving_stock", [
        opt("#c:wither_bones"), opt("tconstruct:venombone"), opt("tconstruct:blazing_bone"),
        opt("tconstruct:necronium_bone"), "minecraft:goat_horn", "minecraft:nautilus_shell", "minecraft:shulker_shell",
        "minecraft:turtle_scute", opt("tconstruct:dragon_scale"), "#c:rods/blaze", "minecraft:end_rod"]),
    # cut: leather and hide
    "hide": ("cut", "minecraft:brown_wool", "carving_stock", [
        "#c:leathers", "minecraft:rabbit_hide", "minecraft:phantom_membrane", opt(f"{NS}:rawhide_strip"),
        opt("tconstruct:cheese_ingot")]),
    # cut: string, cordage, vines, feathers, paper, wool, leaves, slime
    "fibre": ("cut", "minecraft:white_wool", "carving_stock", [
        "#c:strings", opt(f"{NS}:cordage"), opt(f"{NS}:plant_fibre"), opt(f"{NS}:bark_strip"), "minecraft:vine",
        "minecraft:twisting_vines", "minecraft:weeping_vines", opt("tconstruct:sky_slime_vine"),
        opt("tconstruct:ender_slime_vine"), "#c:feathers", "minecraft:paper", "#minecraft:wool", "#minecraft:leaves",
        "#c:slimeballs", "minecraft:magma_cream"]),
    # knapped: crystals, gems and glass (slime crystals, prismarine shards, the Aether's zanite (#2584), shardglass and
    # starglass for focus crystals)
    "crystal": ("stone", "minecraft:amethyst_block", "knapping_stock", [
        opt("tconstruct:earth_slime_crystal"), opt("tconstruct:sky_slime_crystal"),
        opt("tconstruct:ender_slime_crystal"), opt("tconstruct:ichor_slime_crystal"), "#c:gems/prismarine",
        opt("aether:zanite_gemstone"), opt("#c:gems/shardglass"), opt("#c:gems/starglass")]),
    # knapped, as blocks: end stone, packed ice, glowstone
    "hard_blocks": ("stone", "minecraft:end_stone", "knapping_stock", [
        "#c:end_stones", "minecraft:packed_ice", "minecraft:glowstone"]),
}


def write(path, obj):
    path = os.path.join(OUT, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    print(path)


def shrink(pattern):
    """A 16-row sprite pattern as the knapping grid's 8 rows of 8: a cell is kept when any of its four pixels is, or,
    when that keeps every cell (a plate filling its sprite; a pattern must knock off a chip), only when all four are."""
    def at_least(n):
        return ["".join("#" if sum(pattern[2 * y + dy][2 * x + dx] == "#" for dy in (0, 1) for dx in (0, 1)) >= n
                        else "." for x in range(8)) for y in range(8)]
    out = at_least(1)
    return at_least(4) if all(r == "#" * 8 for r in out) else out


with zipfile.ZipFile(JAR) as z:
    for name, (result, sprite, order, media) in CARVED.items():
        write(f"data/{NS}/exile/knapping/{name}.json",
              {"order": order, "result": result, "media": media, "pattern": rows(z, sprite)})
    for name, (result, sprite, order) in KNAPPED.items():
        write(f"data/{NS}/exile/knapping/{name}.json", {"order": order, "result": result, "pattern": shrink(rows(z, sprite))})

for name, (medium, display, kind, values) in STOCK.items():
    tag = f"{NS}:{kind}/{name}"
    write(f"data/{NS}/tags/item/{kind}/{name}.json", {"values": values})
    write(f"data/{NS}/exile/knapping/stones/{name}.json",
          {"tag": tag, "medium": medium, "material": "*", "display": display, "knappable": True})

# The Part Builder's plating dummies (#2574): stone shapes a plating sand cast is pressed from on a casting table, laid
# on the stump in the armour piece's outline.
PLATING = {"helmet": ["SSS", "S S"], "chestplate": ["S S", "SSS", "SSS"], "leggings": ["SSS", "S S", "S S"],
           "boots": ["S S", "S S"]}
for piece, shape in PLATING.items():
    write(f"data/{NS}/recipe/part_builder/{piece}_plating_dummy.json", {
        "type": "minecraft:crafting_shaped", "category": "equipment", "pattern": shape,
        "key": {"S": {"tag": "c:normal_stone"}}, "result": {"id": f"tconstruct:{piece}_plating_dummy", "count": 1}})
