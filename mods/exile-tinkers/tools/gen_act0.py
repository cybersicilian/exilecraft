"""Act 0 data for Exile Tinkers (knapping patterns and stones, loose rocks, fallen sticks, grid recipes for
handles and bindings, vanilla wooden and stone tools removed).

Run from the repo root after editing: python3 mods/exile-tinkers/tools/gen_act0.py [mods/exile-tinkers/src/main/resources]
Check committed files match:          python3 mods/exile-tinkers/tools/gen_act0.py --check
"""
import argparse, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_R = os.path.normpath(os.path.join(HERE, '../src/main/resources'))
ap = argparse.ArgumentParser(description='Generate or verify Exile Tinkers Act 0 resources.')
ap.add_argument('resources', nargs='?', default=DEFAULT_R, help='Path to mods/exile-tinkers/src/main/resources')
ap.add_argument('--check', action='store_true', help='Verify committed files match generator output without writing')
args = ap.parse_args()
R = args.resources
CHECK = args.check
STALE = []
CHECKED = 0
sys.path.insert(0, os.path.join(HERE, '../../../tools/model-preview'))
from coplanar import separate  # noqa: E402


def w(path, obj):
    global CHECKED
    if isinstance(obj.get('elements'), list):
        separate(obj['elements'], '/models/block/' in path)  # no z-fighting faces
    p = os.path.join(R, path)
    rendered = json.dumps(obj, indent=2) + '\n'
    CHECKED += 1
    if CHECK:
        if not os.path.exists(p):
            STALE.append(('missing', path))
        else:
            with open(p) as f:
                if f.read() != rendered:
                    STALE.append(('stale', path))
        return
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w') as f:
        f.write(rendered)


def read(path, default):
    """The file as it stands, for keys other generators layer on it; default when it is not there yet."""
    p = os.path.join(R, path)
    if not os.path.exists(p):
        return default
    with open(p) as f:
        return json.load(f)

NS = 'exile_tinkers'
ROCKS = ["stone","andesite","granite","diorite","tuff","deepslate","basalt","sandstone","limestone","calcite"]
TEX = {"stone":"minecraft:block/stone","andesite":"minecraft:block/andesite","granite":"minecraft:block/granite",
       "diorite":"minecraft:block/diorite","tuff":"minecraft:block/tuff","deepslate":"minecraft:block/deepslate",
       "basalt":"minecraft:block/basalt_side","sandstone":"minecraft:block/sandstone",
       "limestone":"create:block/palettes/stone_types/limestone","calcite":"minecraft:block/calcite"}
DISPLAY = {"stone":"minecraft:stone","andesite":"minecraft:andesite","granite":"minecraft:granite",
           "diorite":"minecraft:diorite","tuff":"minecraft:tuff","deepslate":"minecraft:deepslate",
           "basalt":"minecraft:basalt","sandstone":"minecraft:sandstone","limestone":"create:limestone",
           "calcite":"minecraft:calcite"}

# ---- knapping: head patterns (data/exile_tinkers/exile/knapping/<name>.json)
patterns = {
  "pick_head": (0, "tconstruct:pick_head", [
    "........",
    "..####..",
    ".######.",
    "##....##",
    "#......#",
    "........",
    "........",
    "........"], None),
  "axe_head": (1, "tconstruct:small_axe_head", [
    "........",
    ".####...",
    "######..",
    "#######.",
    "######..",
    ".####...",
    "........",
    "........"], None),
  "shovel_head": (2, "tconstruct:adze_head", [
    "........",
    "..####..",
    ".######.",
    ".######.",
    ".######.",
    "..####..",
    "........",
    "........"], None),
  "knife_blade": (3, "tconstruct:small_blade", [
    "......#.",
    ".....##.",
    "....###.",
    "...###..",
    "..###...",
    ".##.....",
    "........",
    "........"], None),
  # No hoe blade or spearhead: their previews could not be told apart from the knife blade's (d8a8afeb).
  "arrowhead": (6, "tconstruct:arrow_head", [
    "........",
    "...##...",
    "..####..",
    ".######.",
    ".##..##.",
    "........",
    "........",
    "........"], None),   # flint's, and slime crystals' and prismarine's (#2574): TinkersParts.canMake decides
}
for name, (order, result, rows, mats) in patterns.items():
    obj = {"order": order, "result": result, "pattern": rows}
    if mats: obj["materials"] = mats
    w(f"data/{NS}/exile/knapping/{name}.json", obj)

# ---- knapping: stone families (data/exile_tinkers/exile/knapping/stones/<family>.json)
hard = {
  "flint": {"items": ["minecraft:flint"], "material": "tconstruct:flint", "display": "minecraft:blackstone"},
  # No obsidian: its heads were flint's, so it brought no verb, and laying it as a stone stopped it placing (#168).
  "basalt": {"items": [f"{NS}:loose_basalt"], "material": "tconstruct:flint#basalt", "display": "minecraft:basalt"},
  "andesite": {"items": [f"{NS}:loose_andesite"], "material": "tconstruct:rock#andesite", "display": "minecraft:andesite"},
  "granite": {"items": [f"{NS}:loose_granite"], "material": "tconstruct:rock#granite", "display": "minecraft:granite"},
}
# Blows a stone takes as a hammerstone before it splits (fuel is energy: hand tools wear, docs/decisions.md).
# The soft sedimentary stones split soonest, the tough igneous ones last.
HAMMER_USES = {"flint": 24, "basalt": 64, "andesite": 64, "granite": 64, "stone": 48, "diorite": 64,
               "tuff": 24, "deepslate": 64, "sandstone": 16, "limestone": 24, "calcite": 16}
for fam, row in hard.items():
    w(f"data/{NS}/exile/knapping/stones/{fam}.json", dict(row, knappable=True, hammer_uses=HAMMER_USES[fam]))
for fam in ["stone","diorite","tuff","deepslate","sandstone","limestone","calcite"]:
    w(f"data/{NS}/exile/knapping/stones/{fam}.json",
      {"items": [f"{NS}:loose_{fam}"], "knappable": False, "display": DISPLAY[fam], "hammer_uses": HAMMER_USES[fam]})

# ---- whittling and carving: a stick or bone laid with a knife in the other hand, cut at the pixel (act0/carving).
# The patterns are the parts' own sprites, written by tools/gen_carving.py; here only the stock rows and tags.
w(f"data/{NS}/exile/knapping/stones/stick.json", {"tag": "c:rods/wooden", "medium": "wood",
  "material": "tconstruct:wood", "display": "minecraft:stripped_oak_log", "knappable": True})
w(f"data/{NS}/exile/knapping/stones/bone.json", {"items": ["minecraft:bone"], "medium": "bone",
  "material": "tconstruct:bone", "display": "minecraft:bone_block", "knappable": True})
# The other stock rows (wood, bone, hide, fibre, crystal, hard blocks; their tags) are tools/gen_carving.py's (#2574).
w(f"data/{NS}/tags/item/carving_stock.json", {"values": ["#c:rods/wooden", "minecraft:bone",
    *[f"#{NS}:carving_stock/{n}" for n in ["wood_stock", "bone_stock", "hide", "fibre"]]]})
w(f"data/{NS}/tags/item/carving_knives.json", {"values": [f"#{NS}:fibre_cutters"]})

# ---- tags
w(f"data/{NS}/tags/item/loose_rocks.json", {"values": [f"{NS}:loose_{r}" for r in ROCKS]})
w(f"data/{NS}/tags/item/hard_knapping_stones.json", {"values": ["minecraft:flint",
    *[f"{NS}:loose_{r}" for r in ["basalt", "andesite", "granite"]],
    *[f"#{NS}:knapping_stock/{n}" for n in ["crystal", "hard_blocks"]]]})
w(f"data/{NS}/tags/item/soft_knapping_stones.json", {"values": [
    f"{NS}:loose_{r}" for r in ["stone", "diorite", "tuff", "deepslate", "sandstone", "limestone", "calcite"]]})
w(f"data/{NS}/tags/item/knapping_stones.json", {"values": [
    f"#{NS}:hard_knapping_stones", f"#{NS}:soft_knapping_stones"]})
w(f"data/{NS}/tags/item/hammerstones.json", {"values": [
    f"#{NS}:loose_rocks", "minecraft:flint", {"id": "#c:cobblestones", "required": False}]})
w(f"data/{NS}/tags/block/ground_clutter.json", {"values": [f"{NS}:loose_{r}" for r in ROCKS] + [f"{NS}:fallen_sticks"]})
w("data/minecraft/tags/block/replaceable_by_trees.json", {"replace": False, "values": [f"#{NS}:ground_clutter"]})

# ---- loot tables
for r in ROCKS:
    w(f"data/{NS}/loot_table/blocks/loose_{r}.json", {
      "type": "minecraft:block", "random_sequence": f"{NS}:blocks/loose_{r}",
      "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:loose_{r}"}],
                 "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
w(f"data/{NS}/loot_table/blocks/fallen_sticks.json", {
  "type": "minecraft:block", "random_sequence": f"{NS}:blocks/fallen_sticks",
  "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": "minecraft:stick",
    "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}, "add": False}]}]}]})

# ---- worldgen
w(f"data/{NS}/worldgen/configured_feature/loose_rock.json", {"type": f"{NS}:loose_rock", "config": {}})
w(f"data/{NS}/worldgen/configured_feature/fallen_sticks.json", {"type": "minecraft:simple_block", "config": {
  "to_place": {"type": "minecraft:simple_state_provider", "state": {"Name": f"{NS}:fallen_sticks"}}}})
def placed(name, feature, count, chance=None):
    pl = [{"type": "minecraft:count", "count": count}]
    if chance: pl.append({"type": "minecraft:rarity_filter", "chance": chance})
    pl += [{"type": "minecraft:in_square"},
           {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"},
           {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}},
           {"type": "minecraft:biome"}]
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": f"{NS}:{feature}", "placement": pl})
placed("loose_rock", "loose_rock", 2)
placed("loose_rock_riverbank", "loose_rock", 6)
placed("fallen_sticks", "fallen_sticks", 3)
def modifier(name, biomes, feature):
    w(f"data/{NS}/neoforge/biome_modifier/{name}.json", {
      "type": "neoforge:add_features", "biomes": biomes, "features": f"{NS}:{feature}", "step": "vegetal_decoration"})
modifier("loose_rocks", "#minecraft:is_overworld", "loose_rock")
modifier("loose_rocks_riverbank", "#minecraft:is_river", "loose_rock_riverbank")
modifier("loose_rocks_beach", "#minecraft:is_beach", "loose_rock_riverbank")
# One modifier over the union: a biome in two of the tags (the redwood grove is forest and taiga) would otherwise get
# the feature twice, which is a feature-order cycle (#199).
modifier("fallen_sticks", {"type": "neoforge:or", "values": [f"#minecraft:is_{b}" for b in ["forest", "taiga", "jungle"]]},
         "fallen_sticks")

# ---- recipes: handles, bindings, shafts and fletching off the crafting grid (no part builder at Act 0)
def part(item, material, count=1):
    return {"id": item, "count": count, "components": {"minecraft:custom_data": {"Material": material}}}
# No handle recipe: a handle is whittled from a stick or carved from a bone with a knife (exile/knapping/tool_handle.json),
# and its grade goes into the tool's (assembly/).
# No tough handle: it is merged into the tool handle (tools/gen_one_handle.py); heavy tools take 2 handles.
w(f"data/{NS}/recipe/act0/tool_binding_string.json", {"type": "minecraft:crafting_shapeless", "category": "equipment",
  "ingredients": [{"tag": "c:strings"}, {"tag": "c:strings"}], "result": part("tconstruct:tool_binding", "tconstruct:string")})
w(f"data/{NS}/recipe/act0/tool_binding_vine.json", {"type": "minecraft:crafting_shapeless", "category": "equipment",
  "ingredients": [{"item": "minecraft:vine"}, {"item": "minecraft:vine"}], "result": part("tconstruct:tool_binding", "tconstruct:vine")})
w(f"data/{NS}/recipe/act0/tool_binding_rope.json", {
  "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "supplementaries"}],
  "type": "minecraft:crafting_shapeless", "category": "equipment",
  "ingredients": [{"item": "supplementaries:rope"}], "result": part("tconstruct:tool_binding", "tconstruct:string")})
w(f"data/{NS}/recipe/act0/arrow_shaft.json", {"type": "minecraft:crafting_shapeless", "category": "equipment",
  "ingredients": [{"tag": "c:rods/wooden"}], "result": part("tconstruct:arrow_shaft", "tconstruct:wood", 2)})
w(f"data/{NS}/recipe/act0/fletching.json", {"type": "minecraft:crafting_shapeless", "category": "equipment",
  "ingredients": [{"tag": "c:feathers"}], "result": part("tconstruct:fletching", "tconstruct:feather")})

# Exile Wilderness's woods as Tinkers wood: logs leave their own planks, as vanilla logs do. Every wood of the mod
# that has planks, so the family's tinkers_handle member is whole (#88): redwood and the fruitwoods (#2521).
WILD_WOODS = ["redwood", "mango", "pear", "peach", "hawthorn", "lychee", "mangosteen", "durian", "bayberry", "fig",
              "olive", "pawpaw", "guava", "starfruit", "windspar"]
for wood in WILD_WOODS:
    w(f"data/{NS}/recipe/act0/materials/wood_{wood}_logs.json", {
      "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "exile_wilderness"}],
      "type": "tconstruct:material", "ingredient": {"tag": f"exile_wilderness:{wood}_logs"},
      "leftover": f"exile_wilderness:{wood}_planks", "material": "tconstruct:wood", "needed": 1, "value": 4})
w("data/tconstruct/tags/item/wood_variants/logs.json", {"replace": False, "values": [
  {"id": f"#exile_wilderness:{wood}_logs", "required": False} for wood in WILD_WOODS]})

# No part builder override: the Part Builder is retired (#2574) and ledger_cuts removes its recipe (#2584).

# Vanilla wooden and stone tools are gone (the gear rule; the rest of vanilla gear is #145).
for mat in ["wooden", "stone"]:
    for tool in ["pickaxe", "axe", "shovel", "hoe", "sword"]:
        w(f"data/minecraft/recipe/{mat}_{tool}.json", {"neoforge:conditions": [{"type": "neoforge:false"}]})

# ---- assets: blockstates and models
A = f"assets/{NS}"
def faces(u0, v0, u1, v1, h):
    out = {}
    for d in ["north", "south", "east", "west", "up", "down"]:
        out[d] = {"uv": [u0, v0, u1, v1] if d in ("up", "down") else [u0, 0, u1, h], "texture": "#rock"}
    return out
w(f"{A}/models/block/loose_rock_template.json", {
  "ambientocclusion": False,
  "textures": {"particle": "#rock"},
  "elements": [
    {"from": [4, 0, 5], "to": [9, 2, 10], "faces": faces(0, 0, 5, 5, 2)},
    {"from": [8, 0, 8], "to": [11, 1.5, 11], "faces": faces(6, 6, 9, 9, 1.5)},
    {"from": [6, 0, 10], "to": [8, 1, 12], "faces": faces(10, 10, 12, 12, 1)}
  ],
  "display": {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 3, 0], "scale": [1.6, 1.6, 1.6]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.8, 0.8, 0.8]},
    "fixed": {"rotation": [90, 0, 0], "translation": [0, 0, -2], "scale": [1.2, 1.2, 1.2]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 3, 2], "scale": [0.6, 0.6, 0.6]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 4, 0], "scale": [0.8, 0.8, 0.8]}
  }})
for r in ROCKS:
    w(f"{A}/models/block/loose_{r}.json", {"parent": f"{NS}:block/loose_rock_template", "textures": {"rock": TEX[r]}})
    w(f"{A}/models/item/loose_{r}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/loose_{r}"}})
    w(f"{A}/blockstates/loose_{r}.json", {"variants": {"": [
        {"model": f"{NS}:block/loose_{r}"}, {"model": f"{NS}:block/loose_{r}", "y": 90},
        {"model": f"{NS}:block/loose_{r}", "y": 180}, {"model": f"{NS}:block/loose_{r}", "y": 270}]}})
def stick(fr, to, rot=None):
    fc = {d: {"uv": [7, 0, 9, 16], "texture": "#stick"} for d in ["north", "south", "east", "west", "up", "down"]}
    e = {"from": fr, "to": to, "faces": fc}
    if rot is not None:
        e["rotation"] = rot
    return e
w(f"{A}/models/block/fallen_sticks.json", {
  "ambientocclusion": False,
  "textures": {"particle": "minecraft:block/oak_log", "stick": "minecraft:block/oak_log"},
  "elements": [
    stick([3, 0, 7], [13, 1, 8]),
    stick([7, 0.5, 2], [8, 1.5, 12], {"origin": [8, 1, 8], "axis": "y", "angle": 22.5}),
    stick([4, 0, 10], [11, 1, 11], {"origin": [8, 0, 8], "axis": "y", "angle": -45})
  ]})
w(f"{A}/blockstates/fallen_sticks.json", {"variants": {"": [
    {"model": f"{NS}:block/fallen_sticks"}, {"model": f"{NS}:block/fallen_sticks", "y": 90},
    {"model": f"{NS}:block/fallen_sticks", "y": 180}, {"model": f"{NS}:block/fallen_sticks", "y": 270}]}})
w(f"{A}/models/block/knapping_surface.json", {"textures": {"particle": "minecraft:block/stone"}})
w(f"{A}/blockstates/knapping_surface.json", {"variants": {"": {"model": f"{NS}:block/knapping_surface"}}})

# ---- bindings by hand, in any biome (#156 follow-up; Ian: "some other way to get a binding ... without string or
# vines"). Plant fibre from grass (bare hands 1 in 3, a blade 3 in 4 and up to two), twisted three to a cordage on
# the stump; bark strips from stripping any log (Java: act0/BarkStrips); rawhide strips from hoofed animals.
# Each binding is its own Tinkers material, tier 0, with a behaviour trait and no stats (bindings carry none).
BINDINGS = {
  # material: (item, items per binding, sort order, trait, color, palette 063..255)
  "cordage": ("cordage", 2, 1, f"{NS}:retwined", "FFB9A062",
              ["FF3B301A", "FF5E4E2C", "FF7F6A3D", "FF9C8450", "FFB9A062", "FFD6C083"]),
  "bark": ("bark_strip", 2, 2, ["tconstruct:stripping", f"{NS}:kindling"], "FF6B4F2F",
           ["FF22180D", "FF3A2A17", "FF4F3A21", "FF6B4F2F", "FF85663F", "FFA08050"]),
  "rawhide": ("rawhide_strip", 2, 3, f"{NS}:shrink_tight", "FFC9A27E",
              ["FF4A3324", "FF6E4D37", "FF8F6A4D", "FFAD8664", "FFC9A27E", "FFE2C3A2"]),
}
for mat, (item, count, order, trait, color, pal) in BINDINGS.items():
    w(f"data/{NS}/tinkering/materials/definition/{mat}.json",
      {"craftable": True, "hidden": False, "sortOrder": order, "tier": 0})
    # Other generators layer their keys on this file (vessel_stats.py's exile_tinkers:vessel_binding): keep them.
    w(f"data/{NS}/tinkering/materials/stats/{mat}.json",
      {"stats": {**read(f"data/{NS}/tinkering/materials/stats/{mat}.json", {}).get("stats", {}), "tconstruct:binding": {}}})
    traits = trait if isinstance(trait, list) else [trait]
    w(f"data/{NS}/tinkering/materials/traits/{mat}.json", {"default": [{"level": 1, "name": t} for t in traits]})
    w(f"{A}/tinkering/materials/{mat}.json", {
      "color": color, "fallbacks": ["primitive", "cloth"],
      "generator": {"supported_stats": ["tconstruct:binding"], "transformer": {
        "type": "tconstruct:recolor_sprite", "color_mapping": {"type": "tconstruct:grey_to_color", "palette": dict(
          zip(["000", "063", "102", "140", "178", "216", "255"], ["FF000000"] + pal))}}}})
    # The material's own item, so knapping stock and repairs at the gunsmith's vise know it.
    w(f"data/{NS}/recipe/tools/materials/{mat}.json", {"type": "tconstruct:material",
      "ingredient": {"item": f"{NS}:{item}"}, "material": f"{NS}:{mat}", "needed": count, "value": 1})
    w(f"data/{NS}/recipe/act0/tool_binding_{mat}.json", {"type": "minecraft:crafting_shapeless", "category": "equipment",
      "ingredients": [{"item": f"{NS}:{item}"}] * count, "result": part("tconstruct:tool_binding", f"{NS}:{mat}")})
# Loose fibre mends a cordage-bound tool (the retwined trait), six to a material's worth.
w(f"data/{NS}/recipe/tools/materials/cordage_fibre.json", {"type": "tconstruct:material",
  "ingredient": {"item": f"{NS}:plant_fibre"}, "material": f"{NS}:cordage", "needed": 6, "value": 1})
# Retwined: the binding frays and is twisted back with a handful of grass. Same module as Tinkers' stringy.
w(f"data/{NS}/tinkering/modifiers/retwined.json", {"level_display": "tconstruct:default", "modules": [
  {"type": "tconstruct:material_repair", "durability": 60, "material": f"{NS}:cordage"}]})

# Shrink-tight (rawhide, #212): wet rawhide tightens as it dries, so a tool used wet (feet in water, or out in the
# rain) wears half as fast. Kindling (bark, #212): no module; once the tool breaks it burns as kindling
# (Java: modifier/Kindling, a fuel burn time any fire reads).
WET = {"type": "tconstruct:conditional", "condition_type": "mantle:feet_in_water", "if_true": 0.5,
       "if_false": {"type": "tconstruct:conditional", "condition_type": "mantle:raining_at", "if_true": 0.5,
                    "if_false": 0.0}}
w(f"data/{NS}/tinkering/modifiers/shrink_tight.json", {"level_display": "tconstruct:single_level", "modules": [
  {"type": "tconstruct:reduce_tool_damage", "formula": ["$wet"], "reinforced_tooltip": True,
   "variables": {"wet": dict(WET, type="tconstruct:entity", entity_type="tconstruct:conditional", fallback=0.0)}}]})
w(f"data/{NS}/tinkering/modifiers/kindling.json", {"level_display": "tconstruct:single_level", "modules": []})

w(f"data/{NS}/recipe/act0/cordage.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
  "ingredients": [{"item": f"{NS}:plant_fibre"}] * 3, "result": {"id": f"{NS}:cordage", "count": 1}})

# Cordage does a string's work in the Act 0 recipes that take #exile_core:cordage (Core owns the tag; this adds to it).
w("data/exile_core/tags/item/cordage.json", {"replace": False, "values": ["#c:strings", f"{NS}:cordage"]})

# Plant fibre from grass and ferns (Mantle's add_entry loot modifier, as Tinkers' own lustrous drops use).
w(f"data/{NS}/tags/block/yields_plant_fibre.json", {"values": [
  "minecraft:short_grass", "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern"]})
# A bare knapped blade cuts fibre and so whittles: the first handle needs no handle (#1356).
# Artefact refs (#exile_tinkers:artefacts/<form>) are layered on by tools/progression/artefact_items.py; keep them.
_ours = lambda v: (v if isinstance(v, str) else v.get("id", "")).startswith(f"#{NS}:artefacts/")
w(f"data/{NS}/tags/item/fibre_cutters.json", {"values": [f"#{NS}:bare_blades",
  "tconstruct:dagger", "tconstruct:sword", "tconstruct:cleaver", "tconstruct:scythe", "tconstruct:kama",
  "#minecraft:swords", {"id": "#c:tools/knife", "required": False}]
  + [v for v in read(f"data/{NS}/tags/item/fibre_cutters.json", {"values": []}).get("values", []) if _ours(v)]})
cutter = {"condition": "minecraft:match_tool", "predicate": {"items": f"#{NS}:fibre_cutters"}}
grass = {"condition": "mantle:block_tag", "tag": f"{NS}:yields_plant_fibre"}
w(f"data/{NS}/loot_modifiers/plant_fibre.json", {"type": "mantle:add_entry",
  "conditions": [grass, {"condition": "minecraft:inverted", "term": cutter}],
  "entry": {"type": "minecraft:item", "name": f"{NS}:plant_fibre",
            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.34}]},
  "functions": [], "post_conditions": []})
w(f"data/{NS}/loot_modifiers/plant_fibre_cut.json", {"type": "mantle:add_entry",
  "conditions": [grass, cutter],
  "entry": {"type": "minecraft:item", "name": f"{NS}:plant_fibre",
            "conditions": [{"condition": "minecraft:random_chance", "chance": 0.75}]},
  "functions": [{"function": "minecraft:set_count", "add": False,
                 "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}],
  "post_conditions": []})

# Rawhide strips from hoofed animals (adults), as Tinkers' tasty bacon picks its pigs.
w(f"data/{NS}/tags/entity_type/drops_rawhide.json", {"values": [
  "minecraft:cow", "minecraft:mooshroom", "minecraft:pig", "minecraft:sheep", "minecraft:goat", "minecraft:horse",
  "minecraft:donkey", "minecraft:mule", "minecraft:llama", "minecraft:trader_llama", "minecraft:camel",
  "minecraft:hoglin",
  {"id": "twilightforest:deer", "required": False}, {"id": "twilightforest:boar", "required": False},
  {"id": "twilightforest:bighorn_sheep", "required": False}] + [
  {"id": f"naturalist:{animal}", "required": False}
  for animal in ["deer", "boar", "zebra", "giraffe", "rhino", "hippo", "elephant", "mammoth"]]})
w(f"data/{NS}/loot_modifiers/rawhide.json", {"type": "mantle:add_entry",
  "conditions": [
    {"condition": "tconstruct:has_context_set", "set": "minecraft:entity"},
    {"condition": "minecraft:entity_properties", "entity": "this",
     "predicate": {"type": f"#{NS}:drops_rawhide", "flags": {"is_baby": False}}}],
  "entry": {"type": "minecraft:item", "name": f"{NS}:rawhide_strip"},
  "functions": [
    {"function": "minecraft:set_count", "add": False, "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}},
    {"function": "minecraft:enchanted_count_increase", "enchantment": "minecraft:looting",
     "count": {"type": "minecraft:uniform", "min": 0.0, "max": 1.0}}],
  "post_conditions": []})
# A mob's leather drops as Exile Core's raw hide, which is tanned before it is leather (hide tanning).
w(f"data/{NS}/loot_modifiers/raw_hide.json", {"type": "mantle:replace_item",
  "conditions": [{"condition": "tconstruct:has_context_set", "set": "minecraft:entity"}],
  "original": {"item": "minecraft:leather"}, "replacement": "exile_core:raw_hide", "functions": []})
# raw_hide.json (leather becomes Core's raw hide) is written here too. Other generators append their own entries
# (gen_gun_forms.py: gun_salvage, gun_relics); ours come first and theirs are kept after them.
GLM = "data/neoforge/loot_modifiers/global_loot_modifiers.json"
OWN_GLM = [f"{NS}:plant_fibre", f"{NS}:plant_fibre_cut", f"{NS}:rawhide", f"{NS}:raw_hide"]
w(GLM, {"replace": False, "entries": OWN_GLM + [e for e in read(GLM, {}).get("entries", []) if e not in OWN_GLM]})

for item in ["plant_fibre", "cordage", "bark_strip", "rawhide_strip"]:
    w(f"{A}/models/item/{item}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{item}"}})

if CHECK:
    for kind, path in STALE:
        print(f"{kind}: {path}")
    if STALE:
        print(f"ERROR: {len(STALE)}/{CHECKED} Act 0 files differ from gen_act0.py (run python3 mods/exile-tinkers/tools/gen_act0.py)")
        sys.exit(1)
    print(f"OK: {CHECKED} Act 0 files match gen_act0.py")
