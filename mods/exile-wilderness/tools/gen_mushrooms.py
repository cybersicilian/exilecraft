"""Writes the woodland mushrooms' resources (#1776): textures, models, blockstates, loot, lang, tags, patches and the
biome modifier. Java: block/mushroom. The species and their prints are exile-rules mushroom/Species.

    python3 mods/exile-wilderness/tools/gen_mushrooms.py           # write
    python3 mods/exile-wilderness/tools/gen_mushrooms.py --check   # exit 1 if any output is stale

Textures are drawn here from ASCII by vanilla's plant rules: light from the top-left, 3 to 5 shades a part, clear ground.
"""
import io, json, pathlib, sys
from PIL import Image

REPO = pathlib.Path(__file__).resolve().parents[3]
ROOT = REPO / "mods/exile-wilderness/src/main/resources"
NS = "exile_wilderness"
CHECK = "--check" in sys.argv
stale = []

def put(rel, data):
    p = ROOT / rel
    if p.exists() and p.read_bytes() == data: return
    if CHECK: stale.append(rel); return
    p.parent.mkdir(parents=True, exist_ok=True); p.write_bytes(data)

def js(rel, obj): put(rel, (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode())

def merge(rel, add):
    p = ROOT / rel
    cur = json.loads(p.read_text()) if p.exists() else {}
    new = dict(cur); new.update(add)
    if new != cur: js(rel, new)

def tag(rel, values):
    p = ROOT / rel
    cur = json.loads(p.read_text()) if p.exists() else {"values": []}
    add = [v for v in values if v not in cur["values"]]
    if add: js(rel, {**cur, "values": cur["values"] + add})

def img(name, art, pal, w=16):
    im = Image.new("RGBA", (w, 16))
    for y, row in enumerate(art):
        for x, c in enumerate(row):
            if c in pal: im.putpixel((x, y), tuple(int(pal[c][i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    b = io.BytesIO(); im.save(b, "PNG"); put(f"assets/{NS}/textures/{name}.png", b.getvalue())

def pad(rows): return [""] * (16 - len(rows)) + [r.ljust(16) for r in rows]

PAL = {
    "chanterelle": dict(zip("abcde", ["#7a4a12", "#b06e1c", "#d99430", "#f0b84e", "#f9d98a"])),
    "oyster": dict(zip("abcde", ["#4e4a52", "#716c77", "#97929c", "#bab5bf", "#dcd8de"])),
    "puffball": dict(zip("abcde", ["#8b8069", "#b3a88e", "#d3c9b0", "#e9e2cf", "#f8f4e8"])),
    "ink_cap": dict(zip("abcde", ["#1c191b", "#4a423e", "#857a6e", "#bdb2a2", "#e0d8ca"])),
    "death_cap": dict(zip("abcde", ["#878a6c", "#afb193", "#d0d2b6", "#e7e8d4", "#f7f8ec"])),
    "truffle": dict(zip("abcde", ["#1a1210", "#2c201b", "#443329", "#5f4a3a", "#7c6550"])),
}
ART = {  # standing caps, drawn bottom up
    "chanterelle": ["  ee    ddd     ", " eddd  eddddd   ", " cddddccddcccb  ", "  bccccb bcbbb  ", "   bccb   bcb   ", "    cb    cb    ", "    cb    ba    "],
    "oyster": ["      eeee      ", "   eedddddde    ", "  edddddddccb   ", "  dcccccccbb eed", "   bbbbbbb edddc", "     aab  dcccbb", "      ab   bbaa "],
    "puffball": ["     eeee       ", "    eedddde     ", "    eddddcc  ee ", "    ddddccb edde", "    dcdccbb dccb", "     cccbb  cbbb", "      aba    aa "],
    "ink_cap": ["    ee      ee  ", "   edde    edd  ", "   dddc   eddcc ", "   dccc   ddccb ", "   ccbb   cccbb ", "   bbaa   bbaaa ", "    ee     ee   ", "    dc     dc   "],
    "death_cap": ["     eeee       ", "    eedddde     ", "    eddddcc  ee ", "    cddddcb edde", "      dcbb  ccbb", "     eddcc   dc ", "      dcb    cb "],
}
ITEM = {  # inventory icons, centred
    "chanterelle": ["      eee       ", "   eeeddddde    ", "  eddddddddccb  ", "  bcddddddccba  ", "    bccccbba    ", "     bcccba     ", "      dcba      ", "      dcb       ", "      cba       "],
    "oyster": ["     eeeee      ", "   eedddddde    ", "  eddddddddcc   ", "  ddddcccccccb  ", "   bcbcbcbcbb   ", "     cbcbcb     ", "      dcba      ", "       ba       "],
    "puffball": ["                ", "     eeeee      ", "    eeddddde    ", "   eeddddddcc   ", "   edddddccccb  ", "   edddccccbbb  ", "    cccccbbbb   ", "     bbbbbaa    ", "       ba       "],
    "ink_cap": ["      eee       ", "     eddde      ", "     edddcc     ", "    edddccc     ", "    dddcccb     ", "    ccccbbb     ", "    bbbbbaaa    ", "      dec       ", "      dec       "],
    "death_cap": ["                ", "     eeeee      ", "    eeddddde    ", "   eeddddddcc   ", "   edddddccccb  ", "   ccdddccccbb  ", "     eddcbb     ", "     edccbb     ", "      dcb       "],
    "truffle": ["                ", "     dedde      ", "    dcccccded   ", "   dcdccdccccb  ", "   cccbccccbccb ", "   dccccbcccbba ", "    cbccccbbaa  ", "     bbabaaa    "],
}
THREADS = ["                ", "   w    w   w   ", " w  w  w     w  ", "    w w  w w    "]

def texture():
    for s in ART: img(f"block/mushroom/{s}", pad(ART[s]), PAL[s])
    for s in ITEM: img(f"item/{s}", pad(ITEM[s]) if len(ITEM[s]) > 12 else [""] * 4 + [r for r in ITEM[s]], PAL[s])
    img("block/mushroom/threads", pad(THREADS), {"w": "#cfc7b4"})
    # truffle earth: dirt drawn as clumps, a hump of cracks when ripe
    import random
    for name, seed, ripe in (("truffle_earth", 11, False), ("truffle_earth_ripe", 11, True)):
        r = random.Random(seed); shades = ["#4a3525", "#5d442f", "#70543a", "#856648", "#96744f"]
        rows = [[r.choices("abcde", [2, 5, 8, 4, 1])[0] for _ in range(16)] for _ in range(16)]
        for y in range(16):
            for x in range(1, 16):
                if r.random() < 0.45: rows[y][x] = rows[y][x - 1]
        if ripe:
            for x, y in [(4, 7), (5, 6), (6, 6), (7, 7), (8, 8), (9, 8), (10, 7), (11, 6), (7, 9), (6, 10), (9, 10), (8, 11)]: rows[y][x] = "k"
        img(f"block/mushroom/{name}", ["".join(x) for x in rows], {**dict(zip("abcde", shades)), "k": "#2a1c13"})
    # paper, a cap on it, and the print it leaves
    paper = [["p"] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15): paper[y][x] = " "
            elif x == 14 or y == 14: paper[y][x] = "q"
            elif (x * 7 + y * 3) % 23 == 0: paper[y][x] = "o"
    base = {"p": "#e4dcc4", "q": "#bdb294", "o": "#d5ccb0"}
    prints = {"chanterelle": "#e3c37a", "oyster": "#c9bbd0", "puffball": "#6e6a34", "ink_cap": "#1e1a1c", "death_cap": "#f2f0e6"}
    for s, c in prints.items():
        dark = "#" + "".join(f"{int(int(c[i:i + 2], 16) * 0.72):02x}" for i in (1, 3, 5))
        laid, printed = [r[:] for r in paper], [r[:] for r in paper]
        for y in range(16):
            for x in range(16):
                d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** .5
                if d <= 4.6:
                    laid[y][x] = "e" if x + y < 12 else "d" if x + y < 16 else "c" if d < 3.8 else "b"
                    import math
                    ray = int((math.atan2(y - 7.5, x - 7.5) + math.pi) / math.tau * 24)
                    if d > 1.4: printed[y][x] = "S" if ray % 2 else "T"
        if s == "death_cap":  # white spores show by their shadowed rays
            c, dark = "#fbfaf4", "#b9b6a6"
        img(f"block/mushroom/spore_{s}_laid", ["".join(r) for r in laid], {**base, **PAL[s]})
        img(f"block/mushroom/spore_{s}_print", ["".join(r) for r in printed], {**base, "S": c, "T": dark})

NAMES = {"chanterelle": "Chanterelle", "oyster": "Oyster Mushroom", "puffball": "White Button", "ink_cap": "Ink Cap", "death_cap": "White Button", "truffle": "Truffle"}
KNOWN = {"puffball": "Puffball", "death_cap": "Death Cap", "chanterelle": "Chanterelle", "oyster": "Oyster Mushroom", "ink_cap": "Ink Cap"}
BIOMES = {  # where each grows
    "chanterelle": ["#minecraft:is_taiga", "#minecraft:is_forest"], "oyster": ["#minecraft:is_forest"],
    "puffball": ["#minecraft:is_forest", "minecraft:meadow"], "ink_cap": ["#minecraft:is_forest"],
    "death_cap": ["#minecraft:is_forest"], "truffle": ["minecraft:forest", "minecraft:dark_forest", "minecraft:flower_forest"],
}
RARITY = {"chanterelle": 10, "oyster": 8, "puffball": 12, "ink_cap": 12, "death_cap": 18, "truffle": 24}

def main():
    texture()
    lang = {"block.exile_wilderness.truffle_earth": "Disturbed Earth", "block.exile_wilderness.spore_paper": "Spore Print"}
    for s in ART:
        js(f"assets/{NS}/models/block/{s}.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"{NS}:block/mushroom/{s}"}})
        js(f"assets/{NS}/blockstates/{s}.json", {"variants": {"fruiting=false": {"model": f"{NS}:block/mushroom_threads"}, "fruiting=true": {"model": f"{NS}:block/{s}"}}})
        js(f"data/{NS}/loot_table/blocks/{s}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{s}"}],
            "conditions": [{"condition": "minecraft:block_state_property", "block": f"{NS}:{s}", "properties": {"fruiting": "true"}}, {"condition": "minecraft:survives_explosion"}]}]})
        lang[f"block.{NS}.{s}"] = NAMES[s]
    for s in ITEM:
        js(f"assets/{NS}/models/item/{s}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{s}"}})
        lang[f"item.{NS}.{s}"] = NAMES[s]
    for s, n in KNOWN.items(): lang[f"item.{NS}.{s}.known"] = n
    js(f"assets/{NS}/models/block/mushroom_threads.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": f"{NS}:block/mushroom/threads"}})
    for n in ("truffle_earth", "truffle_earth_ripe"):
        js(f"assets/{NS}/models/block/{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/mushroom/{n}"}})
    js(f"assets/{NS}/blockstates/truffle_earth.json", {"variants": {"fruiting=false": {"model": f"{NS}:block/truffle_earth"}, "fruiting=true": {"model": f"{NS}:block/truffle_earth_ripe"}}})
    js(f"data/{NS}/loot_table/blocks/truffle_earth.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:truffle"}], "conditions": [{"condition": "minecraft:block_state_property", "block": f"{NS}:truffle_earth", "properties": {"fruiting": "true"}}]},
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:dirt"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    variants = {}
    for s in KNOWN:
        for st in range(3):
            kind = "print" if st == 2 else "laid"
            js(f"assets/{NS}/models/block/spore_{s}_{kind}.json", {"parent": "minecraft:block/thin_block", "render_type": "minecraft:cutout", "ambientocclusion": False,
                "textures": {"top": f"{NS}:block/mushroom/spore_{s}_{kind}", "particle": "#top"},
                "elements": [{"from": [0, 0.5, 0], "to": [16, 0.5, 16], "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#top"}, "down": {"uv": [0, 16, 16, 0], "texture": "#top"}}}]})
            variants[f"cap={s},stage={st}"] = {"model": f"{NS}:block/spore_{s}_{kind}"}
    js(f"assets/{NS}/blockstates/spore_paper.json", {"variants": variants})
    for s in ITEM:
        block = "truffle_earth" if s == "truffle" else s
        state = {"Name": f"{NS}:{block}", "Properties": {"fruiting": "false", "wet": "0"}}
        if s == "truffle":
            conf = {"type": "minecraft:ore", "config": {"size": 3, "discard_chance_on_air_exposure": 1.0, "targets": [{"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:dirt"}, "state": state}]}}
            place = [{"type": "minecraft:rarity_filter", "chance": RARITY[s]}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR_WG"}, {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": 0}, "max_inclusive": {"absolute": 0}}}]
            place = [place[0], place[1], place[2], {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": -2}, {"type": "minecraft:biome"}]
        else:
            conf = {"type": "minecraft:random_patch", "config": {"tries": 10, "xz_spread": 4, "y_spread": 2, "feature": {"feature": {"type": "minecraft:simple_block", "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": state}}},
                "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [{"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}, {"type": "minecraft:would_survive", "state": state}]}}]}}}
            place = [{"type": "minecraft:rarity_filter", "chance": RARITY[s]}, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"}, {"type": "minecraft:biome"}]
        js(f"data/{NS}/worldgen/configured_feature/mushroom/{s}.json", conf)
        js(f"data/{NS}/worldgen/placed_feature/mushroom/{s}.json", {"feature": f"{NS}:mushroom/{s}", "placement": place})
        js(f"data/{NS}/tags/worldgen/biome/has_mushroom/{s}.json", {"values": BIOMES[s]})
        js(f"data/{NS}/neoforge/biome_modifier/mushroom/{s}.json", {"type": "neoforge:add_features", "biomes": f"#{NS}:has_mushroom/{s}", "features": f"{NS}:mushroom/{s}", "step": "vegetal_decoration"})
    js(f"data/{NS}/tags/entity_type/truffle_hunters.json", {"values": ["minecraft:pig", {"id": "naturalist:boar", "required": False}, {"id": "alexsmobs:warthog", "required": False}]})
    tag("data/minecraft/tags/block/mineable/shovel.json", [f"{NS}:truffle_earth"])
    tag("data/c/tags/item/mushrooms.json", [f"{NS}:{s}" for s in ("chanterelle", "oyster", "puffball", "ink_cap")])
    merge(f"assets/{NS}/lang/en_us.json", lang)
    if stale:
        print("stale:", *stale, sep="\n  "); sys.exit(1)

main()
