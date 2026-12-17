"""Shared pieces of the ring biome tables (gen_ring_biomes.py and the tables it imports): feature shorthands that
write their own configured and placed features, and the table `B` every row joins through `biome()`.
"""
from biomegen import NS, i, w


def mc(block):
    return block if ":" in block else f"minecraft:{block}"


def one(block):
    return {"type": "minecraft:simple_state_provider", "state": {"Name": mc(block)}}


def mix(**weights):
    """A weighted provider: mix(granite=2, quark__jasper=1); a __ in a key becomes the colon."""
    ids = {mc(k.replace("__", ":")): v for k, v in weights.items()}
    if len(ids) == 1:
        return one(next(iter(ids)))
    return {"type": "minecraft:weighted_state_provider",
            "entries": [{"weight": v, "data": {"Name": k}} for k, v in ids.items()]}


def patches(seed, *blocks, scale=0.035):
    """Blocks in broad patches by noise, not speckled: the list runs from low noise to high."""
    return {"type": "minecraft:noise_provider", "seed": seed, "noise": {"firstOctave": 0, "amplitudes": [1.0]},
            "scale": scale, "states": [{"Name": mc(b)} for b in blocks]}


def span(v):
    return v if isinstance(v, int) else {"type": "minecraft:uniform", "min_inclusive": v[0], "max_inclusive": v[1]}


def layer(state, depth):
    return {"state": state if isinstance(state, dict) else one(state), "depth": span(depth)}


def placed(name, feature_id, placement):
    w(f"data/{NS}/worldgen/placed_feature/{name}.json", {"feature": feature_id, "placement": placement})
    return i(name)


def landform(name, rarity, site=None, **config):
    """A landform (LandformConfig) placed one in `rarity` chunks of its biome; a `site` names it as a place."""
    for k in ("radius", "height", "rim"):
        if k in config:
            config[k] = span(config[k])
    if site:
        config["site"] = site
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": f"{NS}:landform", "config": config})
    placement = [{"type": "minecraft:rarity_filter", "chance": rarity}]
    if site:
        placement.append({"type": f"{NS}:globe_density"})
    placement += [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
                  {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0}, {"type": "minecraft:biome"}]
    return placed(name, i(name), placement)


def ground(name, biome_id, layers=(), strata=None, dunes=0, clear=False):
    """The biome's own ground (GroundCoverConfig), run once per chunk in the last step."""
    config = {"biome": i(biome_id), "layers": list(layers)}
    if strata:
        depth, dip, bands = strata
        config["strata"] = {"depth": depth, "dip": dip,
                            "bands": [{"state": s if isinstance(s, dict) else one(s), "thickness": t} for s, t in bands]}
    if dunes:
        config["dunes"] = dunes
    if clear:
        config["clear"] = True
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": f"{NS}:ground_cover", "config": config})
    return placed(name, i(name), [])


def scatter(name, configured, count, heightmap="MOTION_BLOCKING"):
    """A vanilla configured patch under our own placed id, so its place in the feature order is ours alone."""
    return placed(name, mc(configured), [{"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
                                         {"type": "minecraft:heightmap", "heightmap": heightmap},
                                         {"type": "minecraft:biome"}])


def trees(name, configured, sapling, rarity):
    """A vanilla tree, sparse; Dynamic Trees cancels it and grows its own where the pack has Dynamic Trees."""
    return placed(name, mc(configured), [
        {"type": "minecraft:rarity_filter", "chance": rarity}, {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:block_predicate_filter", "predicate": {
            "type": "minecraft:would_survive", "state": {"Name": mc(sapling), "Properties": {"stage": "0"}}}},
        {"type": "minecraft:biome"}])


def column(name, layers, count):
    """Standing columns (vanilla block_column) of (height, block) layers from the ground up, `count` per chunk where
    the ground is solid: the Barrens' petrified trunks. A column cut short by something overhead loses its top."""
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "prioritize_tip": False,
        "allowed_placement": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        "layers": [{"height": span(h), "provider": one(b)} for h, b in layers]}})
    return placed(name, i(name), [
        {"type": "minecraft:count", "count": span(count)}, {"type": "minecraft:in_square"},
        {"type": "minecraft:surface_water_depth_filter", "max_water_depth": 0},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"},
        {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
            {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
            {"type": "minecraft:solid", "offset": [0, -1, 0]}]}},
        {"type": "minecraft:biome"}])


def flowers(name, provider, tries, count, heightmap="MOTION_BLOCKING"):
    """A patch of plants; `heightmap` "WORLD_SURFACE_WG" keeps it on the ground under a closed canopy."""
    feature = {"feature": {"type": "minecraft:simple_block", "config": {"to_place": provider}},
               # Solid ground under each plant: y_spread lets a try land in the air above a slope, and modded
               # plants with a lenient canSurvive (Alpine Whispers' hoarfrost grass) were left floating there.
               "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
                   {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                   {"type": "minecraft:solid", "offset": [0, -1, 0]}]}}]}
    w(f"data/{NS}/worldgen/configured_feature/{name}.json", {"type": "minecraft:random_patch", "config": {
        "tries": tries, "xz_spread": 7, "y_spread": 3, "feature": feature}})
    return scatter(name, i(name), count, heightmap)


WATER = {"Name": "minecraft:water", "Properties": {"level": "0"}}
LAKES, LOCAL, VEGETAL, TOP = 1, 2, 9, 10
GRANITE_FINDS = {"specimens": {"minecraft:granite": ["exile_core:quartz_point", "exile_core:beryl_crystal"]},
                 "specimen_chance": 0.05}


# name: title, ring, like (slot_sharing), base (vanilla feature lists), temperature, downfall, precipitation, effects,
# drop (base features left out), add (step -> our features), creatures, mods' spawns, biome tags.
B = {}


def biome(name, title, ring, like, base, temperature, downfall, effects, drop=(), add=None, creatures=(),
          mods=None, tags=(), precipitation=True, water=None):
    B[name] = dict(title=title, ring=ring, like=like, base=base, temperature=temperature, downfall=downfall,
                   effects=effects, drop=drop, add=add or {}, creatures=list(creatures), mods=mods or {},
                   tags=list(tags), precipitation=precipitation, water=water)
