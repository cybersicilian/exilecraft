#!/usr/bin/env python3
"""Writes the Life, Stamina and Mana crystal blocks' data for Exile Core (vitals/Crystals.java).

Blockstates, block and item models, block loot tables and the wild clusters' worldgen. Run from the repository root;
it overwrites only its own files.

Each kind has its own profile (Ian, 2026-12-09: "They should have distinct visual profiles"), drawn with model
elements so the shape reads before the colour does:
  Life     a squat, wide geode clump crowned by two round lobes, a heart seen side-on; warm and heavy.
  Stamina  a tuft of tall thin needles all leaning one way, as grass in a wind; light and quick.
  Mana     a small cradle on the ground and a diamond gem hanging free above it, with motes; still and strange.
Each stage is the same shape smaller (shard, bud, cluster, crystal), so a patch reads as one kind at every size.
The faces use pale vanilla quartz tinted per kind (Crystals.Kind.colour) until #3108 draws their own textures.
"""
import json
import pathlib

ROOT = pathlib.Path("mods/exile-core/src/main/resources")
KINDS = ("life", "stamina", "mana")
STAGES = {"shard": 0.4, "bud": 0.6, "cluster": 0.8, "crystal": 1.0}
TEXTURE = {"life": "minecraft:block/calcite", "stamina": "minecraft:block/quartz_block_side",
           "mana": "minecraft:block/quartz_block_side"}
FACING = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
          "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}


def write(rel, data):
    p = ROOT / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, indent=2) + "\n")


def item(name, conditions=None):
    e = {"type": "minecraft:item", "name": name}
    if conditions:
        e["conditions"] = conditions
    return e


def pool(entry):
    return {"rolls": 1, "entries": [entry], "conditions": [{"condition": "minecraft:survives_explosion"}]}


def box(x0, y0, z0, x1, y1, z1, axis=None, angle=0, origin=None):
    """One tinted cuboid; an optional single-axis turn (vanilla allows -45, -22.5, 0, 22.5, 45)."""
    face = {"texture": "#crystal", "tintindex": 0}
    e = {"from": [round(v, 2) for v in (x0, y0, z0)], "to": [round(v, 2) for v in (x1, y1, z1)],
         "faces": {f: dict(face) for f in ("north", "south", "east", "west", "up", "down")}}
    if axis:
        o = origin or [(x0 + x1) / 2, y0, (z0 + z1) / 2]
        e["rotation"] = {"origin": [round(v, 2) for v in o], "axis": axis, "angle": angle}
    return e


def life(k):
    """A heart-shaped geode: a wide low clump, a body turned 45 degrees, two round lobes on top."""
    w, h = 10 * k, 6 * k
    lo, hi = 8 - w / 2, 8 + w / 2
    parts = [box(lo, 0, 8 - w / 2 + 1, hi, 2.5 * k, 8 + w / 2 - 1),
             box(8 - w / 2 + 1, 0, lo, 8 + w / 2 - 1, 2.5 * k, hi),
             box(8 - 3 * k, 0, 8 - 3 * k, 8 + 3 * k, h, 8 + 3 * k, "y", 45)]
    if k >= 0.6:
        r = 2.4 * k
        for cx in (8 - 2.2 * k, 8 + 2.2 * k):
            parts.append(box(cx - r, h - 0.5, 8 - r, cx + r, h - 0.5 + 2 * r, 8 + r, "z", 45, [cx, h - 0.5 + r, 8]))
    return parts


def stamina(k):
    """Needles leaning one way: tall, thin, staggered, all bent 22.5 degrees by the same wind."""
    needles = [(8, 8, 15), (5, 10, 11), (10.5, 5.5, 12), (6, 5, 8), (11, 10.5, 7), (8.5, 12, 6)]
    count = {0.4: 2, 0.6: 3, 0.8: 5, 1.0: 6}[k]
    parts = []
    for x, z, tall in needles[:count]:
        t = 0.8 if tall >= 11 else 0.65
        parts.append(box(x - t, 0, z - t, x + t, tall * k, z + t, "x", -22.5, [x, 0, z]))
    return parts


def mana(k):
    """A low cradle and a diamond hanging free above it (two cubes turned on different axes), with four motes."""
    c = 2.5 * k
    gem_y = 3 + 5 * k
    parts = [box(8 - 3 * k, 0, 8 - 3 * k, 8 + 3 * k, 1.5, 8 + 3 * k, "y", 45),
             box(8 - c, gem_y - c, 8 - c, 8 + c, gem_y + c, 8 + c, "z", 45, [8, gem_y, 8]),
             box(8 - c * .7, gem_y - c * .7, 8 - c * .7, 8 + c * .7, gem_y + c * .7, 8 + c * .7, "x", 45, [8, gem_y, 8])]
    if k >= 0.8:
        for x, y, z in ((3.5, gem_y + 2, 8), (12.5, gem_y - 1, 8), (8, gem_y + 3.5, 3.5), (8, gem_y - 2, 12.5)):
            parts.append(box(x - .5, y - .5, z - .5, x + .5, y + .5, z + .5))
    return parts


SHAPE = {"life": life, "stamina": stamina, "mana": mana}


def worldgen(kind):
    cluster = {"Name": f"exile_core:{kind}_crystal_cluster", "Properties": {"facing": "up", "waterlogged": "false"}}
    write(f"data/exile_core/worldgen/configured_feature/{kind}_crystal.json", {
        "type": "minecraft:simple_block",
        "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": cluster}}})
    scan = {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 64,
            "target_condition": {"type": "minecraft:solid"},
            "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}
    above = {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1}
    def band(lo, hi):
        return {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}}
    placement = {
        # Life: deep below ground, on cave floors.
        "life": [{"type": "minecraft:rarity_filter", "chance": 2}, {"type": "minecraft:count", "count": 3},
                 {"type": "minecraft:in_square"}, band(-60, 0), scan, above],
        # Stamina: high on mountains, in the open wind (it grows from y 140).
        "stamina": [{"type": "minecraft:rarity_filter", "chance": 3}, {"type": "minecraft:in_square"},
                    band(150, 260), scan, above],
        # Mana: on open ground under the sky.
        "mana": [{"type": "minecraft:rarity_filter", "chance": 10}, {"type": "minecraft:in_square"},
                 {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}],
    }[kind] + [{"type": "minecraft:biome"}]
    write(f"data/exile_core/worldgen/placed_feature/{kind}_crystal.json",
          {"feature": f"exile_core:{kind}_crystal", "placement": placement})
    biomes, step = {"life": ("#minecraft:is_overworld", "underground_decoration"),
                    "stamina": ("#minecraft:is_mountain", "vegetal_decoration"),
                    "mana": ("#minecraft:is_overworld", "vegetal_decoration")}[kind]
    write(f"data/exile_core/neoforge/biome_modifier/{kind}_crystal.json", {
        "type": "neoforge:add_features", "biomes": biomes, "features": f"exile_core:{kind}_crystal", "step": step})


def main():
    for kind in KINDS:
        shard = f"exile_core:{kind}_shard"
        for stage, scale in STAGES.items():
            bid = f"{kind}_crystal_{stage}"
            write(f"assets/exile_core/blockstates/{bid}.json", {"variants": {
                f"facing={f}": {"model": f"exile_core:block/{bid}", **rot} for f, rot in FACING.items()}})
            write(f"assets/exile_core/models/block/{bid}.json", {
                "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
                "textures": {"crystal": TEXTURE[kind], "particle": TEXTURE[kind]},
                "elements": SHAPE[kind](scale)})
            if stage == "crystal":
                grown = [{"condition": "minecraft:block_state_property", "block": f"exile_core:{bid}",
                          "properties": {"grown": "true"}}]
                pools = [pool(item(f"exile_core:{kind}_crystal")), pool(item(shard, grown))]
            else:
                pools = [pool(item(shard))]
            write(f"data/exile_core/loot_table/blocks/{bid}.json", {"type": "minecraft:block", "pools": pools})
        # The shard shows its kind's cluster, the crystal item the whole crystal: the 3D shape is the icon.
        write(f"assets/exile_core/models/item/{kind}_shard.json", {"parent": f"exile_core:block/{kind}_crystal_cluster"})
        write(f"assets/exile_core/models/item/{kind}_crystal.json", {"parent": f"exile_core:block/{kind}_crystal_crystal"})
        worldgen(kind)


if __name__ == "__main__":
    main()
