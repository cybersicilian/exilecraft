"""Writes the Foxfire Hollows' resources (docs/biomes.md, "Foxfire Hollows"): the cave biome, foxfire and its huge
caps, the glowworm, the Spore Cow's name, the spore air, the bait and the Alchemy ingredient.

    python3 mods/exile-wilderness/tools/gen_hollows.py

The biome's feature lists are vanilla lush caves' with its lush vegetation taken out and ours added at the end of the
vegetal step, so no feature-order cycle (#199). Tags and lang merge into the files on disk. Textures come from
tools/textures (designs_hollows.py, families foxfire_hollows and spore_cow). The climate slot is in
TerraBlenderCompat; mushroom fields are retired in rings/overworld.json.
"""
import json
import pathlib

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
NS = "exile_wilderness"


def w(path, obj):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + "\n")


def merge_tag(kind, path, values):
    ns, name = path.split(":")
    p = ROOT / f"data/{ns}/tags/{kind}/{name}.json"
    old = json.loads(p.read_text())["values"] if p.exists() else []
    w(f"data/{ns}/tags/{kind}/{name}.json", {"replace": False, "values": old + [v for v in values if v not in old]})


def merge_lang(ns, entries):
    p = ROOT / f"assets/{ns}/lang/en_us.json"
    lang = json.loads(p.read_text()) if p.exists() else {}
    lang.update(entries)
    w(f"assets/{ns}/lang/en_us.json", lang)


def state(name, **props):
    s = {"Name": name}
    if props:
        s["Properties"] = {k: str(v).lower() for k, v in props.items()}
    return {"type": "minecraft:simple_state_provider", "state": s}


SIDES = dict(north=True, east=True, south=True, west=True)

# ---------------------------------------------------------------- worldgen

CAVE_FLOOR = [  # lush caves' floor scan: any air above solid ground, bottom of the world to 256
    {"type": "minecraft:count", "count": 110},
    {"type": "minecraft:in_square"},
    {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 0},
                                                  "max_inclusive": {"absolute": 256}}},
    {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 12,
     "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
     "target_condition": {"type": "minecraft:solid"}},
    {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1},
    {"type": "minecraft:biome"},
]


def worldgen():
    w(f"data/{NS}/worldgen/configured_feature/huge_foxfire.json", {
        "type": "minecraft:huge_red_mushroom",
        "config": {"cap_provider": state(f"{NS}:foxfire_cap", down=False, up=True, **SIDES),
                   "stem_provider": state("minecraft:mushroom_stem", down=False, up=False, **SIDES),
                   "foliage_radius": 2}})
    w(f"data/{NS}/worldgen/configured_feature/foxfire_vegetation.json", {
        "type": "minecraft:random_selector",
        "config": {
            "features": [{"chance": 0.07, "feature": {"feature": f"{NS}:huge_foxfire", "placement": []}}],
            "default": {"feature": {"type": "minecraft:simple_block",
                                    "config": {"to_place": state(f"{NS}:foxfire")}}, "placement": []}}})
    # Mycelium carpets the floors (the hollows are now its only home), foxfire and the odd huge cap on it.
    w(f"data/{NS}/worldgen/configured_feature/foxfire_floor.json", {
        "type": "minecraft:vegetation_patch",
        "config": {"surface": "floor", "depth": 1, "vertical_range": 5, "extra_bottom_block_chance": 0.0,
                   "extra_edge_column_chance": 0.3, "vegetation_chance": 0.3,
                   "xz_radius": {"type": "minecraft:uniform", "min_inclusive": 4, "max_inclusive": 7},
                   "replaceable": "#minecraft:moss_replaceable",
                   "ground_state": state("minecraft:mycelium", snowy=False),
                   "vegetation_feature": {"feature": f"{NS}:foxfire_vegetation", "placement": []}}})
    w(f"data/{NS}/worldgen/placed_feature/foxfire_floor.json", {"feature": f"{NS}:foxfire_floor", "placement": CAVE_FLOOR})


def biome():
    ores = ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_granite_upper", "minecraft:ore_granite_lower",
            "minecraft:ore_diorite_upper", "minecraft:ore_diorite_lower", "minecraft:ore_andesite_upper",
            "minecraft:ore_andesite_lower", "minecraft:ore_tuff", "minecraft:ore_coal_upper", "minecraft:ore_coal_lower",
            "minecraft:ore_iron_upper", "minecraft:ore_iron_middle", "minecraft:ore_iron_small", "minecraft:ore_gold",
            "minecraft:ore_gold_lower", "minecraft:ore_redstone", "minecraft:ore_redstone_lower", "minecraft:ore_diamond",
            "minecraft:ore_diamond_medium", "minecraft:ore_diamond_large", "minecraft:ore_diamond_buried",
            "minecraft:ore_lapis", "minecraft:ore_lapis_buried", "minecraft:ore_copper", "minecraft:underwater_magma",
            "minecraft:disk_sand", "minecraft:disk_clay", "minecraft:disk_gravel"]
    caves = [{"type": t, "weight": wt, "minCount": lo, "maxCount": hi} for t, wt, lo, hi in (
        ("minecraft:spider", 100, 4, 4), ("minecraft:zombie", 95, 4, 4), ("minecraft:skeleton", 100, 4, 4),
        ("minecraft:creeper", 100, 4, 4), ("minecraft:slime", 100, 4, 4), ("minecraft:enderman", 10, 1, 4),
        ("minecraft:witch", 5, 1, 1))]
    w(f"data/{NS}/worldgen/biome/foxfire_hollows.json", {
        "has_precipitation": True, "temperature": 0.6, "downfall": 0.8,
        "effects": {
            "fog_color": 0x16303F, "sky_color": 7907327, "water_color": 0x3D8FA8, "water_fog_color": 0x0B2433,
            "particle": {"options": {"type": "minecraft:mycelium"}, "probability": 0.012},
            "mood_sound": {"block_search_extent": 8, "offset": 2.0, "sound": "minecraft:ambient.cave", "tick_delay": 6000},
        },
        "carvers": {"air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]},
        "features": [
            [], ["minecraft:lake_lava_underground", "minecraft:lake_lava_surface"], ["minecraft:amethyst_geode"],
            ["minecraft:monster_room", "minecraft:monster_room_deep"], [], [], ores, [],
            ["minecraft:spring_water", "minecraft:spring_lava"],
            ["minecraft:glow_lichen", f"{NS}:foxfire_floor"],
            ["minecraft:freeze_top_layer"],
        ],
        "spawn_costs": {},
        "spawners": {
            "ambient": [{"type": "minecraft:bat", "weight": 6, "minCount": 4, "maxCount": 6},
                        {"type": f"{NS}:glowworm", "weight": 12, "minCount": 3, "maxCount": 6}],
            # Spore Cows (mooshrooms) graze the mycelium under the caps' light; they need light above 8 to spawn.
            "creature": [{"type": "minecraft:mooshroom", "weight": 10, "minCount": 2, "maxCount": 4}],
            "monster": caves, "axolotls": [], "misc": [], "water_creature": [], "water_ambient": [],
            "underground_water_creature": [{"type": "minecraft:glow_squid", "weight": 10, "minCount": 4, "maxCount": 6}],
        },
    })


# ---------------------------------------------------------------- blocks, items, loot

def assets():
    m = f"assets/{NS}/models"
    w(f"assets/{NS}/blockstates/foxfire.json", {"variants": {"": {"model": f"{NS}:block/foxfire"}}})
    w(f"{m}/block/foxfire.json", {"parent": "minecraft:block/cross", "textures": {"cross": f"{NS}:block/foxfire"},
                                  "render_type": "minecraft:cutout"})
    w(f"{m}/item/foxfire.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/foxfire"}})
    # The huge cap: vanilla's multipart, a face where it meets air, the shared inside texture where it meets more cap.
    cap, inside = f"{NS}:block/foxfire_cap", "minecraft:block/mushroom_block_inside"
    rot = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    parts = []
    for side, r in rot.items():
        parts.append({"when": {side: "true"}, "apply": {"model": cap, **r, **({"uvlock": True} if side != "north" else {})}})
        parts.append({"when": {side: "false"}, "apply": {"model": inside, **r}})
    w(f"assets/{NS}/blockstates/foxfire_cap.json", {"multipart": parts})
    w(f"{m}/block/foxfire_cap.json", {"parent": "minecraft:block/template_single_face",
                                      "textures": {"texture": f"{NS}:block/foxfire_cap"}})
    w(f"{m}/item/foxfire_cap.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/foxfire_cap"}})
    w(f"{m}/item/glowworm.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/glowworm"}})
    w(f"{m}/item/glowworm_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})


def loot():
    w(f"data/{NS}/loot_table/blocks/foxfire.json", {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/foxfire",
        "pools": [{"rolls": 1, "bonus_rolls": 0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                   "entries": [{"type": "minecraft:item", "name": f"{NS}:foxfire"}]}]})
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    w(f"data/{NS}/loot_table/blocks/foxfire_cap.json", {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/foxfire_cap",
        "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "conditions": [silk], "name": f"{NS}:foxfire_cap"},
            {"type": "minecraft:item", "name": f"{NS}:foxfire", "functions": [
                {"function": "minecraft:set_count", "add": False, "count": {"type": "minecraft:uniform", "min": -6, "max": 2}},
                {"function": "minecraft:limit_count", "limit": {"min": 0}},
                {"function": "minecraft:explosion_decay"}]}]}]}]})
    w(f"data/{NS}/loot_table/entities/glowworm.json", {"type": "minecraft:entity", "random_sequence": f"{NS}:entities/glowworm",
        "pools": [{"rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:glowworm"}],
                   "conditions": [{"condition": "minecraft:killed_by_player"}]}]})


# ---------------------------------------------------------------- systems

def systems():
    # Spore air (Exile Core's area exposure, #1169): the deepest pockets, below y -24, breathe lung sickness in
    # about 11 minutes; a respirator stops it and the clearbreath draught wards it, like any lung sickness source.
    w(f"data/{NS}/exile/exposure/spore_air.json", {"sources": [{
        "_comment": "Foxfire Hollows spore air (docs/biomes.md): below y -24 the spores hang thick. About 11 minutes to lung sickness; a respirator stops it, the clearbreath draught wards it, a good home's bed cures it.",
        "sickness": "lung_sickness", "trigger": "area", "biomes": f"#{NS}:exposure/spore_air", "max_y": -24,
        "amount": 0.0015, "protected_by": "#exile_core:respirators", "protection": 1.0}]})
    # Tide bait (data/<ns>/bait): rare, the best luck of any bait, a little faster than plain.
    w(f"data/{NS}/bait/glowworm.json", {"item": f"{NS}:glowworm", "luck_bonus": 3, "speed_bonus": 1})
    # Alchemy (Exile Core's ingredient roster): foxfire runs east toward the light and sight brews (Lantern,
    # Owl-eye), a second road there besides glow berries and glow ink.
    w(f"data/{NS}/exile/alchemy_ingredients/foxfire.json", {
        "_comment": "Foxfire on the Alchemy map (docs/biomes.md, Foxfire Hollows): a cold light, so it heads east with the light and sight brews, bending north then south so it is not glow berries' or glow ink's road.",
        "ingredients": {"foxfire": {"items": [f"{NS}:foxfire"], "path": [[1.0, 0.5], [1.5, -0.5], [0.5, 0.0]]}}})


def tags():
    for t in ("minecraft:is_overworld", "c:is_cave", "c:is_underground", "c:is_mushroom", f"{NS}:exposure/spore_air"):
        merge_tag("worldgen/biome", t, [f"{NS}:foxfire_hollows"])
    merge_tag("block", "minecraft:mineable/axe", [f"{NS}:foxfire_cap"])
    merge_tag("block", "minecraft:enderman_holdable", [f"{NS}:foxfire"])
    merge_tag("block", "exile_core:scents", [f"{NS}:foxfire"])
    merge_tag("entity_type", "supplementaries:jar_catchable", [f"{NS}:glowworm"])


def lang():
    merge_lang(NS, {
        "biome.exile_wilderness.foxfire_hollows": "Foxfire Hollows",
        "block.exile_wilderness.foxfire": "Foxfire",
        "block.exile_wilderness.foxfire_cap": "Foxfire Cap",
        "item.exile_wilderness.glowworm": "Glowworm",
        "item.exile_wilderness.glowworm_spawn_egg": "Glowworm Spawn Egg",
        "entity.exile_wilderness.glowworm": "Glowworm",
    })
    # Mooshrooms are Spore Cows (Ian, 2026-11-30); the key is vanilla's, so the name follows it everywhere.
    merge_lang("minecraft", {"entity.minecraft.mooshroom": "Spore Cow",
                             "item.minecraft.mooshroom_spawn_egg": "Spore Cow Spawn Egg"})


if __name__ == "__main__":
    worldgen()
    biome()
    assets()
    loot()
    systems()
    tags()
    lang()
    print("Foxfire Hollows written.")
