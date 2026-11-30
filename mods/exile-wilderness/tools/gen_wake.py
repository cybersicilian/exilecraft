"""Writes the Wake ring biomes' resources (docs/biomes.md): the Sedgemere, the Chalk Downs and the Hazel Coppice, with
their blocks (rush, the chalk family and flinty chalk, coppice stools, withies, wattle fences), worldgen, recipes,
loot, tags, lang and spawn modifiers.

    python3 mods/exile-wilderness/tools/gen_wake.py

Tags and lang are merged into the files on disk (gen_redwood.py writes into the same ones), never overwritten.
Biome feature lists keep vanilla's steps and relative order, and our own features go at the end of a step, so the
biomes add no feature-order cycle (#199). Textures come from tools/textures (build_families.py).
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
NS = "exile_wilderness"
SETS = [("chalk", "chalk"), ("polished_chalk", "polished_chalk"), ("chalk_bricks", "chalk_brick")]


def w(path, obj):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + "\n")


def merge_tag(kind, path, values):
    ns, name = path.split(":")
    p = ROOT / f"data/{ns}/tags/{kind}/{name}.json"
    old = json.loads(p.read_text())["values"] if p.exists() else []
    w(f"data/{ns}/tags/{kind}/{name}.json", {"replace": False, "values": old + [v for v in values if v not in old]})


def merge_lang(entries):
    p = ROOT / f"assets/{NS}/lang/en_us.json"
    lang = json.loads(p.read_text()) if p.exists() else {}
    lang.update(entries)
    w(f"assets/{NS}/lang/en_us.json", lang)


def i(name):
    return f"{NS}:{name}"


def b(name):
    return f"{NS}:block/{name}"


def model(name, obj):
    w(f"assets/{NS}/models/block/{name}.json", obj)


def item_model(name, obj):
    w(f"assets/{NS}/models/item/{name}.json", obj)


def states(name, obj):
    w(f"assets/{NS}/blockstates/{name}.json", obj)


def loot(name, pools):
    w(f"data/{NS}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": pools,
                                                   "random_sequence": f"{NS}:blocks/{name}"})


def pool(entry, conditions=None):
    p = {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry]}
    if conditions:
        p["conditions"] = conditions
    return p


SURVIVES = [{"condition": "minecraft:survives_explosion"}]
SILK = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
    {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}


def drop_self(name):
    loot(name, [pool({"type": "minecraft:item", "name": i(name)}, SURVIVES)])


def recipe(name, obj, mod=None):
    if mod:
        obj = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": mod}], **obj}
    w(f"data/{NS}/recipe/{name}.json", obj)


def shaped(name, pattern, key, result, count, mod=None, category="building"):
    recipe(name, {"type": "minecraft:crafting_shaped", "category": category, "pattern": pattern, "key": key,
                  "result": {"count": count, "id": result}}, mod)


def cutting(src, out, count=1):
    recipe(f"{out}_from_{src}_stonecutting", {"type": "minecraft:stonecutting", "ingredient": {"item": i(src)},
                                              "result": {"count": count, "id": i(out)}})


# ---- Blocks: models, states, items, loot ---------------------------------------------------------------------
LANG = {}

# Rush: a cross plant, cut for rush (its own item).
model("rush", {"parent": "minecraft:block/cross", "textures": {"cross": b("rush")}, "render_type": "minecraft:cutout"})
states("rush", {"variants": {"": {"model": b("rush")}}})
item_model("rush", {"parent": "minecraft:item/generated", "textures": {"layer0": b("rush")}})
# The rushlight (#471): rush dipped in fat, on vanilla's torch model; RushlightBlock burns it out. No loot: it is spent.
model("rushlight", {"parent": "minecraft:block/template_torch", "textures": {"torch": b("rushlight")},
                    "render_type": "minecraft:cutout"})
states("rushlight", {"variants": {"": {"model": b("rushlight")}}})
item_model("rushlight", {"parent": "minecraft:item/generated", "textures": {"layer0": b("rushlight")}})
loot("rush", [pool({"type": "minecraft:item", "name": i("rush"), "functions": [
    {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}}]}, SURVIVES)])
LANG["block.exile_wilderness.rush"] = "Rush"
LANG["block.exile_wilderness.rushlight"] = "Rushlight"

# Chalk: three dressed forms, each with stairs, a slab and a wall; flinty chalk breaks into flint.
STAIR_Y = {"east": 0, "south": 90, "west": 180, "north": 270}


def stairs_states(name, base):
    variants = {}
    for facing, y0 in STAIR_Y.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                m = name + ("" if shape == "straight" else "_inner" if shape.startswith("inner") else "_outer")
                left = shape.endswith("left")
                right = shape.endswith("right")
                if half == "bottom":
                    y = y0 + (270 if left else 0)
                else:
                    y = y0 + (90 if right else 0)
                v = {"model": b(m)}
                if half == "top":
                    v["x"] = 180
                if y % 360:
                    v["y"] = y % 360
                if "x" in v or "y" in v:
                    v["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = v
    return {"variants": variants}


def wall_states(name):
    parts = [{"when": {"up": "true"}, "apply": {"model": b(name + "_post")}}]
    for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for height, suffix in (("low", "_side"), ("tall", "_side_tall")):
            a = {"model": b(name + suffix), "uvlock": True}
            if y:
                a["y"] = y
            parts.append({"when": {d: height}, "apply": a})
    return {"multipart": parts}


def title(name):
    return name.replace("_", " ").capitalize()


for base, prefix in SETS:
    tex = b(base)
    model(base, {"parent": "minecraft:block/cube_all", "textures": {"all": tex}})
    states(base, {"variants": {"": {"model": b(base)}}})
    item_model(base, {"parent": b(base)})
    drop_self(base)
    LANG[f"block.{NS}.{base}"] = title(base)
    st, sl, wa = prefix + "_stairs", prefix + "_slab", prefix + "_wall"
    side = {"bottom": tex, "top": tex, "side": tex}
    model(st, {"parent": "minecraft:block/stairs", "textures": side})
    model(st + "_inner", {"parent": "minecraft:block/inner_stairs", "textures": side})
    model(st + "_outer", {"parent": "minecraft:block/outer_stairs", "textures": side})
    states(st, stairs_states(st, base))
    model(sl, {"parent": "minecraft:block/slab", "textures": side})
    model(sl + "_top", {"parent": "minecraft:block/slab_top", "textures": side})
    states(sl, {"variants": {"type=bottom": {"model": b(sl)}, "type=top": {"model": b(sl + "_top")},
                             "type=double": {"model": b(base)}}})
    for suffix, parent in (("_post", "template_wall_post"), ("_side", "template_wall_side"),
                           ("_side_tall", "template_wall_side_tall"), ("_inventory", "wall_inventory")):
        model(wa + suffix, {"parent": f"minecraft:block/{parent}", "textures": {"wall": tex}})
    states(wa, wall_states(wa))
    item_model(st, {"parent": b(st)})
    item_model(sl, {"parent": b(sl)})
    item_model(wa, {"parent": b(wa + "_inventory")})
    drop_self(st)
    drop_self(wa)
    loot(sl, [pool({"type": "minecraft:item", "name": i(sl), "functions": [
        {"function": "minecraft:set_count", "count": 2.0, "add": False, "conditions": [
            {"condition": "minecraft:block_state_property", "block": i(sl), "properties": {"type": "double"}}]},
        {"function": "minecraft:explosion_decay"}]})])
    LANG[f"block.{NS}.{st}"] = title(st)
    LANG[f"block.{NS}.{sl}"] = title(sl)
    LANG[f"block.{NS}.{wa}"] = title(wa)

model("flinty_chalk", {"parent": "minecraft:block/cube_all", "textures": {"all": b("flinty_chalk")}})
states("flinty_chalk", {"variants": {"": {"model": b("flinty_chalk")}}})
item_model("flinty_chalk", {"parent": b("flinty_chalk")})
loot("flinty_chalk", [pool({"type": "minecraft:alternatives", "children": [
    {"type": "minecraft:item", "name": i("flinty_chalk"), "conditions": [SILK]},
    {"type": "minecraft:item", "name": "minecraft:flint", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1.0, "max": 2.0}},
        {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
        {"function": "minecraft:explosion_decay"}]}]})])
LANG[f"block.{NS}.flinty_chalk"] = "Flinty Chalk"

# Coppice stool: a stump with shoots by age; full shoots cut as withies (CoppiceStoolBlock).
STUMP = {"from": [3, 0, 3], "to": [13, 6, 13], "faces": {
    "down": {"uv": [3, 3, 13, 13], "texture": "#top", "cullface": "down"},
    "up": {"uv": [3, 3, 13, 13], "texture": "#top"},
    "north": {"uv": [3, 10, 13, 16], "texture": "#side"},
    "south": {"uv": [3, 10, 13, 16], "texture": "#side"},
    "west": {"uv": [3, 10, 13, 16], "texture": "#side"},
    "east": {"uv": [3, 10, 13, 16], "texture": "#side"}}}


def cross_plane(axis_x):
    rot = {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True}
    if axis_x:
        return {"from": [0.8, 4, 8], "to": [15.2, 20, 8], "rotation": rot, "shade": False, "faces": {
            "north": {"uv": [0, 0, 16, 16], "texture": "#cross"}, "south": {"uv": [0, 0, 16, 16], "texture": "#cross"}}}
    return {"from": [8, 4, 0.8], "to": [8, 20, 15.2], "rotation": rot, "shade": False, "faces": {
        "west": {"uv": [0, 0, 16, 16], "texture": "#cross"}, "east": {"uv": [0, 0, 16, 16], "texture": "#cross"}}}


for age in range(4):
    tex = {"particle": b("coppice_stool_side"), "side": b("coppice_stool_side"), "top": b("coppice_stool_top")}
    elements = [STUMP]
    if age:
        tex["cross"] = b(f"coppice_shoots_{age}")
        elements = elements + [cross_plane(True), cross_plane(False)]
    model(f"coppice_stool_stage{age}", {"parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                                        "ambientocclusion": False, "textures": tex, "elements": elements})
states("coppice_stool", {"variants": {f"age={a}": {"model": b(f"coppice_stool_stage{a}")} for a in range(4)}})
item_model("coppice_stool", {"parent": b("coppice_stool_stage3")})
loot("coppice_stool", [
    pool({"type": "minecraft:item", "name": i("coppice_stool")}, SURVIVES),
    pool({"type": "minecraft:item", "name": i("withy"), "functions": [
        {"function": "minecraft:set_count", "count": 2.0}, {"function": "minecraft:explosion_decay"}]},
        [{"condition": "minecraft:block_state_property", "block": i("coppice_stool"), "properties": {"age": "3"}}])])
LANG[f"block.{NS}.coppice_stool"] = "Coppice Stool"
item_model("withy", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/withy"}})
LANG[f"item.{NS}.withy"] = "Withy"

# Wattle fence and gate: the redwood ones' states and model shapes, on the woven wattle texture.
RES = ROOT / f"assets/{NS}"
for kind in ("fence", "fence_gate"):
    states(f"wattle_{kind}", json.loads((RES / f"blockstates/redwood_{kind}.json").read_text()
                                        .replace(f"redwood_{kind}", f"wattle_{kind}")))
for part, parent in (("fence_post", "fence_post"), ("fence_side", "fence_side"), ("fence_inventory", "fence_inventory"),
                     ("fence_gate", "template_fence_gate"), ("fence_gate_open", "template_fence_gate_open"),
                     ("fence_gate_wall", "template_fence_gate_wall"),
                     ("fence_gate_wall_open", "template_fence_gate_wall_open")):
    model(f"wattle_{part}", {"parent": f"minecraft:block/{parent}", "textures": {"texture": b("wattle")}})
item_model("wattle_fence", {"parent": b("wattle_fence_inventory")})
item_model("wattle_fence_gate", {"parent": b("wattle_fence_gate")})
drop_self("wattle_fence")
drop_self("wattle_fence_gate")
LANG[f"block.{NS}.wattle_fence"] = "Wattle Fence"
LANG[f"block.{NS}.wattle_fence_gate"] = "Wattle Gate"

# ---- Tags ----------------------------------------------------------------------------------------------------
chalk_blocks = [i(n) for n, _ in SETS] + [i("flinty_chalk")]
stairs = [i(p + "_stairs") for _, p in SETS]
slabs = [i(p + "_slab") for _, p in SETS]
walls = [i(p + "_wall") for _, p in SETS]
merge_tag("block", "minecraft:mineable/pickaxe", chalk_blocks + stairs + slabs + walls)
merge_tag("block", "minecraft:mineable/axe", [i("coppice_stool"), i("wattle_fence"), i("wattle_fence_gate")])
for kind in ("block", "item"):
    merge_tag(kind, "minecraft:stairs", stairs)
    merge_tag(kind, "minecraft:slabs", slabs)
    merge_tag(kind, "minecraft:walls", walls)
    merge_tag(kind, "minecraft:wooden_fences", [i("wattle_fence")])
    merge_tag(kind, "minecraft:fence_gates", [i("wattle_fence_gate")])
merge_tag("block", "minecraft:fences", [i("wattle_fence")])
merge_tag("block", "minecraft:replaceable_by_trees", [i("rush")])
merge_tag("block", "minecraft:sword_efficient", [i("rush")])
# The chalk family is one Chipped-style group of looks later (#297); for now the stonecutter converts between them.

# ---- Recipes -------------------------------------------------------------------------------------------------
recipe("cordage_from_rush", {"type": "minecraft:crafting_shapeless", "category": "misc",
                             "ingredients": [{"item": i("rush")}, {"item": i("rush")}],
                             "result": {"count": 1, "id": "exile_tinkers:cordage"}}, mod="exile_tinkers")
recipe("rushlight", {"type": "minecraft:crafting_shapeless", "category": "misc",
                     "ingredients": [{"item": i("rush")}, {"item": i("rush")}, {"item": "naturalist:fat"}],
                     "result": {"count": 4, "id": i("rushlight")}}, mod="naturalist")
shaped("thatch_from_rush", ["##", "##"], {"#": {"item": i("rush")}}, "quark:thatch", 1, mod="quark")
shaped("polished_chalk", ["##", "##"], {"#": {"item": i("chalk")}}, i("polished_chalk"), 4)
shaped("chalk_bricks", ["##", "##"], {"#": {"item": i("polished_chalk")}}, i("chalk_bricks"), 4)
for base, prefix in SETS:
    k = {"#": {"item": i(base)}}
    shaped(prefix + "_stairs", ["#  ", "## ", "###"], k, i(prefix + "_stairs"), 4)
    shaped(prefix + "_slab", ["###"], k, i(prefix + "_slab"), 6)
    shaped(prefix + "_wall", ["###", "###"], k, i(prefix + "_wall"), 6)
order = [n for n, _ in SETS]
for x, (base, prefix) in enumerate(SETS):
    for src in order[: x + 1]:
        if src != base:
            cutting(src, base)
        cutting(src, prefix + "_stairs")
        cutting(src, prefix + "_slab", 2)
        cutting(src, prefix + "_wall")
shaped("basket_from_withies", ["##", "##"], {"#": {"item": i("withy")}}, "exile_core:basket", 1, mod="exile_core",
       category="misc")
shaped("wattle_fence", ["W#W", "W#W"], {"W": {"item": i("withy")}, "#": {"item": "minecraft:stick"}},
       i("wattle_fence"), 3)
shaped("wattle_fence_gate", ["#W#", "#W#"], {"W": {"item": i("withy")}, "#": {"item": "minecraft:stick"}},
       i("wattle_fence_gate"), 1)

# ---- Worldgen features ---------------------------------------------------------------------------------------
def feature(name, configured, placement):
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", configured)
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": i(name), "placement": placement})


def surface(*extra):
    return list(extra) + [{"type": "minecraft:in_square"},
                          {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                          {"type": "minecraft:biome"}]


def simple(state, predicate):
    return {"feature": {"type": "minecraft:simple_block", "config": {"to_place": state}},
            "placement": [{"type": "minecraft:block_predicate_filter", "predicate": predicate}]}


def block_state(name, props=None):
    s = {"Name": name}
    if props:
        s["Properties"] = props
    return {"type": "minecraft:simple_state_provider", "state": s}


AIR = {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}
NEAR_WATER = {"type": "minecraft:any_of", "predicates": [
    {"type": "minecraft:matching_fluids", "offset": o, "fluids": ["minecraft:water", "minecraft:flowing_water"]}
    for o in ([1, -1, 0], [-1, -1, 0], [0, -1, 1], [0, -1, -1])]}
RUSH_OK = {"type": "minecraft:would_survive", "state": {"Name": i("rush")}}

# Sedgemere: shallow pools with clay and mud banks; rush thick by the water, scattered elsewhere.
# A lake fills the 16x16 east and south of its origin and reads the biome of every column (to freeze it), and the
# biome lookup's fuzz reaches four more blocks. From an in_square origin that touches the chunk two over, outside the
# 3x3 region a feature may read, and chunk generation crashes ("Requested chunk unavailable", #527). Shifting the
# origin 8 back on both axes keeps the footprint within a chunk of the centre chunk.
feature("sedgemere_pool", {"type": "minecraft:lake", "config": {
    "fluid": block_state("minecraft:water", {"level": "0"}),
    "barrier": {"type": "minecraft:weighted_state_provider", "entries": [
        {"weight": 2, "data": {"Name": "minecraft:mud"}}, {"weight": 1, "data": {"Name": "minecraft:clay"}}]}}},
    [{"type": "minecraft:rarity_filter", "chance": 2}, {"type": "minecraft:in_square"},
     {"type": "minecraft:random_offset", "xz_spread": -8, "y_spread": 0},
     {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}])
feature("rush_waterside", {"type": "minecraft:random_patch", "config": {"tries": 96, "xz_spread": 6, "y_spread": 2,
        "feature": simple(block_state(i("rush")), {"type": "minecraft:all_of", "predicates": [AIR, RUSH_OK, NEAR_WATER]})}},
    surface({"type": "minecraft:count", "count": 8}))
feature("rush_scattered", {"type": "minecraft:random_patch", "config": {"tries": 24, "xz_spread": 4, "y_spread": 1,
        "feature": simple(block_state(i("rush")), {"type": "minecraft:all_of", "predicates": [AIR, RUSH_OK]})}},
    surface({"type": "minecraft:count", "count": 2}))

# Chalk Downs: chalk replaces the upper stone, flint nodules in it, bare chalk where the turf breaks.
feature("chalk_mass", {"type": "minecraft:ore", "config": {"size": 64, "discard_chance_on_air_exposure": 0.0,
        "targets": [{"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"},
                     "state": {"Name": i("chalk")}}]}},
    [{"type": "minecraft:count", "count": 28}, {"type": "minecraft:in_square"},
     {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": 24},
                                                   "max_inclusive": {"absolute": 200}}},
     {"type": "minecraft:biome"}])
feature("flint_nodules", {"type": "minecraft:ore", "config": {"size": 6, "discard_chance_on_air_exposure": 0.0,
        "targets": [{"target": {"predicate_type": "minecraft:block_match", "block": i("chalk")},
                     "state": {"Name": i("flinty_chalk")}}]}},
    [{"type": "minecraft:count", "count": 30}, {"type": "minecraft:in_square"},
     {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": 24},
                                                   "max_inclusive": {"absolute": 200}}},
     {"type": "minecraft:biome"}])
feature("chalk_scar", {"type": "minecraft:disk", "config": {
    "state_provider": {"fallback": {"type": "minecraft:weighted_state_provider", "entries": [
        {"weight": 8, "data": {"Name": i("chalk")}}, {"weight": 1, "data": {"Name": i("flinty_chalk")}}]}, "rules": []},
    "target": {"type": "minecraft:matching_blocks", "blocks": ["minecraft:grass_block", "minecraft:dirt"]},
    "radius": {"type": "minecraft:uniform", "min_inclusive": 1, "max_inclusive": 3}, "half_height": 1}},
    [{"type": "minecraft:count", "count": 2}, {"type": "minecraft:in_square"},
     {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
     {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": -1}, {"type": "minecraft:biome"}])

# Hazel Coppice: stools under a few tall oaks, cornflower blue in the clearings.
feature("coppice_stools", {"type": "minecraft:random_patch", "config": {"tries": 24, "xz_spread": 6, "y_spread": 1,
        "feature": simple({"type": "minecraft:randomized_int_state_provider", "property": "age",
                  "values": {"type": "minecraft:uniform", "min_inclusive": 0, "max_inclusive": 3},
                  "source": block_state(i("coppice_stool"), {"age": "0"})},
                 {"type": "minecraft:all_of", "predicates": [AIR, {"type": "minecraft:matching_blocks",
                  "offset": [0, -1, 0], "blocks": ["minecraft:grass_block", "minecraft:dirt", "minecraft:podzol"]}]})}},
    surface({"type": "minecraft:count", "count": 3}))
w(f"data/{NS}/worldgen/placed_feature/coppice_oaks.json", {"feature": "minecraft:fancy_oak", "placement": [
    {"type": "minecraft:rarity_filter", "chance": 2}, {"type": "minecraft:in_square"},
    {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
    {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
    {"type": "minecraft:block_predicate_filter", "predicate": {
        "type": "minecraft:would_survive", "state": {"Name": "minecraft:oak_sapling", "Properties": {"stage": "0"}}}},
    {"type": "minecraft:biome"}]})
feature("coppice_bluebells", {"type": "minecraft:random_patch", "config": {"tries": 48, "xz_spread": 6, "y_spread": 2,
        "feature": simple(block_state("minecraft:cornflower"), AIR)}},
    surface({"type": "minecraft:count", "count": 2}))

# ---- Biomes --------------------------------------------------------------------------------------------------
STONE_BLOBS = ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_granite_upper", "minecraft:ore_granite_lower",
               "minecraft:ore_diorite_upper", "minecraft:ore_diorite_lower", "minecraft:ore_andesite_upper",
               "minecraft:ore_andesite_lower", "minecraft:ore_tuff"]
MONSTERS = [{"type": "minecraft:spider", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:zombie", "maxCount": 4, "minCount": 4, "weight": 95},
            {"type": "minecraft:zombie_villager", "maxCount": 1, "minCount": 1, "weight": 5},
            {"type": "minecraft:skeleton", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:creeper", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:slime", "maxCount": 4, "minCount": 4, "weight": 100},
            {"type": "minecraft:enderman", "maxCount": 4, "minCount": 1, "weight": 10},
            {"type": "minecraft:witch", "maxCount": 1, "minCount": 1, "weight": 5}]


def mob(t, weight, lo, hi):
    return {"type": t, "maxCount": hi, "minCount": lo, "weight": weight}


def biome(name, temperature, downfall, effects, lakes, ores_extra, vegetation, creatures, water=None):
    w(f"data/{NS}/worldgen/biome/{name}.json", {
        "has_precipitation": True, "temperature": temperature, "downfall": downfall,
        "effects": {"fog_color": 12638463, "sky_color": effects.pop("sky", 7907327),
                    "water_color": effects.pop("water", 4159204), "water_fog_color": effects.pop("water_fog", 329011),
                    **effects,
                    "mood_sound": {"block_search_extent": 8, "offset": 2.0, "sound": "minecraft:ambient.cave",
                                   "tick_delay": 6000}},
        "carvers": {"air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]},
        # Vanilla's steps and order; ores come from exile-ores' biome modifiers; ours go last in a step.
        "features": [
            [], ["minecraft:lake_lava_underground", "minecraft:lake_lava_surface"] + lakes,
            ["minecraft:amethyst_geode"], ["minecraft:monster_room", "minecraft:monster_room_deep"], [], [],
            STONE_BLOBS + ["minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel"] + ores_extra,
            [], ["minecraft:spring_water", "minecraft:spring_lava"],
            ["minecraft:glow_lichen"] + vegetation, ["minecraft:freeze_top_layer"]],
        "spawn_costs": {},
        "spawners": {"ambient": [mob("minecraft:bat", 10, 8, 8)], "axolotls": [], "misc": [],
                     "underground_water_creature": [mob("minecraft:glow_squid", 10, 4, 6)],
                     "water_ambient": water or [], "water_creature": [], "creature": creatures, "monster": MONSTERS}})


biome("sedgemere", 0.7, 0.9,
      {"water": 0x4E7A6B, "water_fog": 0x23382F, "grass_color": 0x8AA35C, "foliage_color": 0x6F9A4A},
      [i("sedgemere_pool")], [],
      ["minecraft:trees_plains", "minecraft:patch_grass_normal", "minecraft:patch_waterlily",
       "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal", "minecraft:patch_sugar_cane",
       i("rush_waterside"), i("rush_scattered")],
      [mob("minecraft:frog", 10, 2, 5), mob("minecraft:sheep", 6, 2, 4), mob("minecraft:cow", 4, 2, 4),
       mob("minecraft:chicken", 6, 2, 4)],
      water=[mob("minecraft:salmon", 6, 1, 3)])
biome("chalk_downs", 0.7, 0.4, {"grass_color": 0x93B35B, "foliage_color": 0x7BA84A},
      [], [i("chalk_mass"), i("flint_nodules")],
      ["minecraft:flower_plains", "minecraft:patch_grass_plain", "minecraft:brown_mushroom_normal",
       "minecraft:red_mushroom_normal", i("chalk_scar")],
      [mob("minecraft:sheep", 14, 3, 6), mob("minecraft:rabbit", 6, 2, 3), mob("minecraft:horse", 2, 2, 4),
       mob("minecraft:cow", 4, 2, 4)])
biome("hazel_coppice", 0.65, 0.8, {"grass_color": 0x79A951, "foliage_color": 0x6AA03E},
      [], [],
      ["minecraft:forest_flowers", "minecraft:flower_default", "minecraft:patch_grass_forest",
       "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal",
       i("coppice_oaks"), i("coppice_stools"), i("coppice_bluebells")],
      [mob("minecraft:sheep", 8, 2, 4), mob("minecraft:pig", 6, 2, 4), mob("minecraft:chicken", 6, 2, 4),
       mob("minecraft:fox", 6, 2, 3), mob("minecraft:rabbit", 4, 2, 3)])

BIOMES = [i("sedgemere"), i("chalk_downs"), i("hazel_coppice")]
for t in ("is_overworld", "stronghold_biased_to", "has_structure/mineshaft"):
    merge_tag("worldgen/biome", f"minecraft:{t}", BIOMES)
merge_tag("worldgen/biome", "minecraft:is_forest", [i("hazel_coppice")])
merge_tag("worldgen/biome", "c:is_plains", [i("chalk_downs"), i("sedgemere")])
merge_tag("worldgen/biome", "c:is_wet/overworld", [i("sedgemere")])

# Other mods' creatures, only when they are loaded (Naturalist, Alex's Mobs Continued).
SPAWNS = {
    "sedgemere_naturalist": ("naturalist", i("sedgemere"), [mob("naturalist:duck", 8, 2, 4),
                                                             mob("naturalist:dragonfly", 6, 1, 3),
                                                             mob("naturalist:bass", 6, 1, 3),
                                                             mob("naturalist:catfish", 4, 1, 2)]),
    "chalk_downs_alexsmobs": ("alexsmobs", i("chalk_downs"), [mob("alexsmobs:crow", 6, 2, 4)]),
    "hazel_coppice_naturalist": ("naturalist", i("hazel_coppice"), [mob("naturalist:deer", 6, 1, 3),
                                                                     mob("naturalist:hedgehog", 4, 1, 2)]),
}
for name, (modid, biome_id, spawners) in SPAWNS.items():
    w(f"data/{NS}/neoforge/biome_modifier/{name}.json", {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}],
        "type": "neoforge:add_spawns", "biomes": biome_id, "spawners": spawners})

LANG.update({f"biome.{NS}.sedgemere": "Sedgemere", f"biome.{NS}.chalk_downs": "Chalk Downs",
             f"biome.{NS}.hazel_coppice": "Hazel Coppice"})
merge_lang(LANG)
print("ok")
