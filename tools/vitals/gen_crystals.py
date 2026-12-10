#!/usr/bin/env python3
"""Writes the Life, Stamina and Mana crystal blocks' data for Exile Core (vitals/Crystals.java).

Blockstates, block and item models, block loot tables and the crystals' worldgen. Crystals come only from the world
(Ian, 2026-12-09): whole crystals generate where each kind belongs, and one broken drops its crystal item. Run from the
repository root; it overwrites only its own files.

Each kind has its own profile (Ian, 2026-12-09: "They should have distinct visual profiles"), drawn with model
elements so the shape reads before the colour does:
  Life     a squat, wide geode clump crowned by two round lobes, a heart seen side-on; warm and heavy.
  Stamina  a tuft of tall thin needles all leaning one way, as grass in a wind; light and quick.
  Mana     a cluster of pointed sapphire prisms, a tall one turned to show an edge and three smaller ones splayed
           out, hanging from cave roofs (Ian, 2026-12-10: "the crystals don't look very crystal like and shouldn't be
           surface common"; it was a tumbled cube over a cradle, one chunk in twelve on open ground).
Faces and icons are ChatGPT drafts fitted to the grid by fit_crystal_art.py, each kind on its own palette ramp. Mana's
face is a prism side (vertical facet bands, lit edge left, shadowed edge right), and each prism face is mapped onto a
band of it one texel to a unit, so the points read as cut crystal rather than squashed noise.
"""
import json
import pathlib

ROOT = pathlib.Path("mods/exile-core/src/main/resources")
KINDS = ("life", "stamina", "mana")
TEXTURE = {k: f"exile_core:block/{k}_crystal" for k in ("life", "stamina", "mana")}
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


def box(x0, y0, z0, x1, y1, z1, axis=None, angle=0, origin=None, uv=None):
    """One cuboid; an optional single-axis turn (vanilla allows -45, -22.5, 0, 22.5, 45). `uv` maps a face name to
    its explicit [u0, v0, u1, v1]; faces it leaves out take the game's default from the box's position."""
    e = {"from": [round(v, 2) for v in (x0, y0, z0)], "to": [round(v, 2) for v in (x1, y1, z1)],
         "faces": {f: {"texture": "#crystal", **({"uv": [round(v, 2) for v in uv[f]]} if uv and f in uv else {})}
                   for f in ("north", "south", "east", "west", "up", "down")}}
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


# Where each side of a prism starts on the prism face (bands of 4: pale, bright, mid, navy). Each side straddles a
# seam, so it shows a one-texel lit edge against its body colour; the east side sits in the shadowed band.
BAND = {"north": 3, "west": 7, "south": 9, "east": 12}


def prism(cx, cz, w, h, axis=None, angle=0, tip=1.25):
    """A crystal point standing on (cx, cz): a w x w body h tall, then a stepped tip one texel narrower a step up to
    a single texel, every step turned about the same root so a leaning point stays whole. Each side face samples its
    own band of the prism texture, one texel to a unit, so the facets keep their width; the tip's tops take the lit
    corner and the root's underside the dark one."""
    origin = [cx, 0, cz]
    parts, y, s = [], 0.0, w
    while s >= 1:
        top = h if s == w else y + tip
        off = (w - s) / 2
        uv = {f: [min(b + off, 16 - s), 16 - top, min(b + off, 16 - s) + s, 16 - y] for f, b in BAND.items()}
        uv["up"], uv["down"] = [0, 0, s, s], [16 - s, 16 - s, 16, 16]
        parts.append(box(cx - s / 2, y, cz - s / 2, cx + s / 2, top, cz + s / 2, axis, angle, origin, uv))
        y, s = top, s - 1
    return parts


def mana(k):
    """A cluster of sapphire points: a tall one turned 45 degrees to show an edge, and three smaller ones splayed out
    from it on different sides, so the outline reads as a crystal cluster from every side."""
    return (prism(8, 8, 4, 9 * k, "y", 45)
            + prism(5.5, 7.5, 3, 7 * k, "z", 22.5)
            + prism(10, 10.5, 3, 6 * k, "x", 22.5)
            + prism(10, 5.5, 2, 4.5 * k, "x", -22.5))


SHAPE = {"life": life, "stamina": stamina, "mana": mana}


def worldgen(kind):
    facing = "down" if kind == "mana" else "up"
    crystal = {"Name": f"exile_core:{kind}_crystal", "Properties": {"facing": facing, "waterlogged": "false"}}
    write(f"data/exile_core/worldgen/configured_feature/{kind}_crystal.json", {
        "type": "minecraft:simple_block",
        "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": crystal}}})
    scan = {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 32,  # the game allows 1 to 32
            "target_condition": {"type": "minecraft:solid"},
            "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}
    above = {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1}
    roof = {**scan, "direction_of_search": "up", "max_steps": 24}
    below = {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": -1}
    def band(lo, hi):
        return {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                "min_inclusive": {"absolute": lo}, "max_inclusive": {"absolute": hi}}}
    placement = {
        # Life: one chunk in four, deep below ground, on a cave floor.
        "life": [{"type": "minecraft:rarity_filter", "chance": 4}, {"type": "minecraft:in_square"},
                 band(-60, 0), scan, above],
        # Stamina: one mountain chunk in four, high in the open wind.
        "stamina": [{"type": "minecraft:rarity_filter", "chance": 4}, {"type": "minecraft:in_square"},
                    band(150, 260), scan, above],
        # Mana: one try in four chunks, hanging from a cave roof in the middle depths, a blue glint in the dark; a try
        # that starts in rock finds no roof and places nothing, so it lands only in caves. Never on open ground (Ian,
        # 2026-12-10: "shouldn't be surface common").
        "mana": [{"type": "minecraft:rarity_filter", "chance": 4}, {"type": "minecraft:in_square"},
                 band(-8, 40), roof, below],
    }[kind] + [{"type": "minecraft:biome"}]
    write(f"data/exile_core/worldgen/placed_feature/{kind}_crystal.json",
          {"feature": f"exile_core:{kind}_crystal", "placement": placement})
    biomes, step = {"life": ("#minecraft:is_overworld", "underground_decoration"),
                    "stamina": ("#minecraft:is_mountain", "vegetal_decoration"),
                    "mana": ("#minecraft:is_overworld", "underground_decoration")}[kind]
    write(f"data/exile_core/neoforge/biome_modifier/{kind}_crystal.json", {
        "type": "neoforge:add_features", "biomes": biomes, "features": f"exile_core:{kind}_crystal", "step": step})


def main():
    for kind in KINDS:
        bid = f"{kind}_crystal"
        write(f"assets/exile_core/blockstates/{bid}.json", {"variants": {
            f"facing={f}": {"model": f"exile_core:block/{bid}", **rot} for f, rot in FACING.items()}})
        write(f"assets/exile_core/models/block/{bid}.json", {
            "parent": "minecraft:block/block", "render_type": "minecraft:cutout",
            "textures": {"crystal": TEXTURE[kind], "particle": TEXTURE[kind]},
            "elements": SHAPE[kind](1.0)})
        write(f"data/exile_core/loot_table/blocks/{bid}.json",
              {"type": "minecraft:block", "pools": [pool(item(f"exile_core:{bid}"))]})
        write(f"assets/exile_core/models/item/{bid}.json",
              {"parent": "minecraft:item/generated", "textures": {"layer0": f"exile_core:item/{bid}"}})
        worldgen(kind)


if __name__ == "__main__":
    main()
