"""Shared helpers for Exile Wilderness's biome generators (gen_wake.py, gen_ring_biomes.py): writing resources, merging
tags and lang, worldgen feature shorthands, and one biome writer.

Feature order (#199): a biome's feature lists keep vanilla's steps and relative order, and our own features go at the end
of a step, so no biome adds a cycle to the global feature order. `vanilla_steps` reads a vanilla biome's lists from the
1.21.1 client jar, so a new biome can start from the one whose ground it shares and only drop features or append ours.
"""
import json
import os
import pathlib
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources"
NS = "exile_wilderness"
JARS = ["~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar",
        "~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar",
        "~/.minecraft/versions/1.21.1/1.21.1.jar"]


def feature_conditions(cfg, *mods):
    """Registry entries referring to optional blocks must be gated along with their placements."""
    data = json.dumps(cfg)
    refs = [{"type": "neoforge:mod_loaded", "modid": mod} for mod in mods if f'"{mod}:' in data]
    return {"neoforge:conditions": refs} if refs else {}


def w(path, obj):
    p = ROOT / path
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(obj, indent=2) + "\n")


def merge_tag(kind, path, values):
    ns, name = path.split(":")
    p = ROOT / f"data/{ns}/tags/{kind}/{name}.json"
    tag = json.loads(p.read_text()) if p.exists() else {"replace": False, "values": []}
    tag["values"] = tag["values"] + [v for v in values if v not in tag["values"]]
    w(f"data/{ns}/tags/{kind}/{name}.json", tag)


def merge_lang(entries):
    p = ROOT / f"assets/{NS}/lang/en_us.json"
    lang = json.loads(p.read_text()) if p.exists() else {}
    lang.update(entries)
    p.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")


def i(name):
    return f"{NS}:{name}"


# ---- Worldgen shorthands ----------------------------------------------------------------------------------------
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

# ---- Biomes -----------------------------------------------------------------------------------------------------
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


def write_biome(name, temperature, downfall, effects, features, creatures, water=None, precipitation=True,
                monsters=None, carvers=None):
    """One biome file: standard fog and sky unless `effects` names them, vanilla's carvers, bats and glow squid; its
    air (particle, ambient sound) from atmosphere.py's table and its set pieces from setpieces.py's."""
    from atmosphere import apply as air
    from setpieces import apply as set_pieces
    w(f"data/{NS}/worldgen/biome/{name}.json", {
        "has_precipitation": precipitation, "temperature": temperature, "downfall": downfall,
        "effects": air(name, {"fog_color": effects.pop("fog", 12638463), "sky_color": effects.pop("sky", 7907327),
                              "water_color": effects.pop("water", 4159204),
                              "water_fog_color": effects.pop("water_fog", 329011),
                              **effects,
                              "mood_sound": {"block_search_extent": 8, "offset": 2.0, "sound": "minecraft:ambient.cave",
                                             "tick_delay": 6000}}),
        "carvers": {"air": carvers or ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]},
        "features": set_pieces(name, features),
        "spawn_costs": {},
        "spawners": {"ambient": [mob("minecraft:bat", 10, 8, 8)], "axolotls": [], "misc": [],
                     "underground_water_creature": [mob("minecraft:glow_squid", 10, 4, 6)],
                     "water_ambient": water or [], "water_creature": [], "creature": creatures,
                     "monster": MONSTERS if monsters is None else monsters}})


def spawns_modifier(name, modid, biome_id, spawners):
    """Another mod's creatures in our biome, only when that mod is loaded."""
    w(f"data/{NS}/neoforge/biome_modifier/{name}.json", {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}],
        "type": "neoforge:add_spawns", "biomes": biome_id, "spawners": spawners})


def _jar():
    for p in [os.environ.get("MC_CLIENT_JAR", "")] + JARS:
        p = os.path.expanduser(p)
        if p and os.path.isfile(p):
            return p
    raise FileNotFoundError("no Minecraft 1.21.1 client jar found; set MC_CLIENT_JAR")


def vanilla_steps(biome):
    """A vanilla biome's eleven feature steps, as lists of placed-feature ids, read from the client jar."""
    with zipfile.ZipFile(_jar()) as z:
        data = json.loads(z.read(f"data/minecraft/worldgen/biome/{biome}.json"))
    return [list(step) for step in data["features"]]


def derive_steps(base, drop=(), add=None):
    """`base`'s steps without its ores (exile-ores adds those by biome modifier) or the dropped ids, ours appended.

    Removing features and appending our own at a step's end keep the relative order every biome shares (#199).
    """
    keep_ore = set(STONE_BLOBS)
    dropped = {d if ":" in d else f"minecraft:{d}" for d in drop}
    steps = []
    for k, step in enumerate(vanilla_steps(base)):
        out = [f for f in step if f not in dropped
               and not (f.startswith("minecraft:ore_") and f not in keep_ore)]
        out += [f for f in (add or {}).get(k, []) if f not in out]
        steps.append(out)
    return steps
