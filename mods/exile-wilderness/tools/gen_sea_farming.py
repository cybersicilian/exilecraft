"""Writes the resources of sea farming and the tide (docs/oceans.md wave 2; calls dashboard csea-1 and csea-3): oyster
ropes, kelp lines, the fish pen's float, tidewater, the rock oyster, their loot, recipes, tags, lang, the Tidal Flats'
tidewater feature, and stand-in textures. Java: block/sea, world/sea.

    python3 mods/exile-wilderness/tools/gen_sea_farming.py

The harvest tables in the mod hold only the mod's own items, so they load in a dev run; the pack's tables in
datapacks/exile-progression add the pack's clam and pearl. The textures are stand-ins drawn here, to be redrawn to
docs/sprite-style.md; an existing texture is never overwritten.
"""
import json
import pathlib
from biomegen import NS, ROOT, i, merge_lang, merge_tag, w

A = f"assets/{NS}"
PACK = pathlib.Path(__file__).resolve().parents[3] / "datapacks/exile-progression/data" / NS


def pool(entries, rolls=1, conditions=None):
    p = {"rolls": rolls, "entries": entries}
    if conditions:
        p["conditions"] = conditions
    return p


def item(name, weight=1, count=None):
    e = {"type": "minecraft:item", "name": name, "weight": weight}
    if count:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": count[0], "max": count[1]}}]
    return e


def chance(p):
    return [{"condition": "minecraft:random_chance", "chance": p}]


def harvest(name, pools, pack_pools=None):
    w(f"data/{NS}/loot_table/harvest/{name}.json", {"type": "minecraft:chest", "pools": pools})
    if pack_pools:
        p = PACK / f"loot_table/harvest/{name}.json"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps({"type": "minecraft:chest", "pools": pack_pools}, indent=2) + "\n")


def drops_self(name):
    w(f"data/{NS}/loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [
        pool([{"type": "minecraft:item", "name": i(name)}], conditions=[{"condition": "minecraft:survives_explosion"}])]})


def shapeless(name, ingredients, result, count=1):
    w(f"data/{NS}/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc",
                                       "ingredients": ingredients, "result": {"id": result, "count": count}})


# The two lines: a cross of the line with its crop at four ages.
for line in ("oyster_rope", "kelp_line"):
    variants = {}
    for age in range(4):
        w(f"{A}/models/block/{line}_{age}.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                                                 "textures": {"cross": f"{NS}:block/sea/{line}_{age}"}})
        for wet in ("true", "false"):
            variants[f"age={age},waterlogged={wet}"] = {"model": f"{NS}:block/{line}_{age}"}
    w(f"{A}/blockstates/{line}.json", {"variants": variants})
    w(f"{A}/models/item/{line}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/sea/{line}_2"}})
    drops_self(line)

# The pen float: half a cask riding on the water, its head open while the feed is on it.
for fed, top in (("false", "minecraft:block/barrel_top"), ("true", "minecraft:block/barrel_top_open")):
    w(f"{A}/models/block/pen_float{'_fed' if fed == 'true' else ''}.json", {
        "textures": {"particle": "minecraft:block/barrel_side", "side": "minecraft:block/barrel_side", "top": top,
                     "bottom": "minecraft:block/barrel_bottom", "rope": "exile_core:block/fish_pot_rope"},
        "elements": [{"from": [2, 0, 2], "to": [14, 8, 14], "faces": {
            "up": {"texture": "#top", "uv": [2, 2, 14, 14]}, "down": {"texture": "#bottom", "uv": [2, 2, 14, 14]},
            **{side: {"texture": "#side", "uv": [2, 4, 14, 12]} for side in ("north", "south", "east", "west")}}}] + [
                {"from": start, "to": end, "faces": {face: {"texture": "#rope"} for face in
                 ("up", "down", "north", "south", "east", "west")}}
                for start, end in (([1, 0, 4], [15, 1, 5]), ([1, 0, 11], [15, 1, 12]),
                                   ([1, 0, 4], [2, 9, 5]), ([14, 0, 4], [15, 9, 5]),
                                   ([1, 0, 11], [2, 9, 12]), ([14, 0, 11], [15, 9, 12]),
                                   ([4, 0, 1], [5, 1, 15]), ([11, 0, 1], [12, 1, 15]),
                                   ([4, 0, 1], [5, 9, 2]), ([4, 0, 14], [5, 9, 15]),
                                   ([11, 0, 1], [12, 9, 2]), ([11, 0, 14], [12, 9, 15]))]})
w(f"{A}/blockstates/pen_float.json", {"variants": {"fed=false": {"model": f"{NS}:block/pen_float"},
                                                  "fed=true": {"model": f"{NS}:block/pen_float_fed"}}})
w(f"{A}/models/item/pen_float.json", {"parent": f"{NS}:block/pen_float"})
drops_self("pen_float")


# Tidewater: nothing at the ebb but the holes of what is buried, a skin of water at half tide, a hand deep at the flood.
def sheet(name, height, texture, render):
    w(f"{A}/models/block/{name}.json", {"render_type": render, "ambientocclusion": False,
                                       "textures": {"particle": f"{NS}:block/sea/tidewater", "sheet": texture},
                                       "elements": [{"from": [0, height - 0.05, 0], "to": [16, height, 16], "shade": False,
                                                     "faces": {"up": {"texture": "#sheet"}, "down": {"texture": "#sheet"}}}]})


w(f"{A}/models/block/tidewater_bare.json", {"textures": {"particle": f"{NS}:block/sea/tidewater"}})
sheet("tidewater_holes", 0.3, f"{NS}:block/sea/tidewater_holes", "minecraft:cutout")
sheet("tidewater_mid", 1.5, f"{NS}:block/sea/tidewater", "minecraft:translucent")
sheet("tidewater_high", 6, f"{NS}:block/sea/tidewater", "minecraft:translucent")
w(f"{A}/blockstates/tidewater.json", {"variants": {
    "tide=0,shellfish=false": {"model": f"{NS}:block/tidewater_bare"},
    "tide=0,shellfish=true": {"model": f"{NS}:block/tidewater_holes"},
    **{f"tide=1,shellfish={s}": {"model": f"{NS}:block/tidewater_mid"} for s in ("true", "false")},
    **{f"tide=2,shellfish={s}": {"model": f"{NS}:block/tidewater_high"} for s in ("true", "false")}}})

w(f"{A}/models/item/rock_oyster.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/rock_oyster"}})

# Harvests. The mod's tables; then the pack's, which add the clam (crabbersdelight) and the pearl of record.
oysters = pool([item(i("rock_oyster"), count=(2, 4))])
pearl = pool([item("crittersandcompanions:pearl")], conditions=chance(0.08))
harvest("oyster_rope", [oysters], [oysters, pearl])
harvest("kelp_line", [pool([item(i("giant_kelp"), count=(2, 3))])])
harvest("tide_flat", [pool([item(i("rock_oyster"))])],
        [pool([item("crabbersdelight:clam", 5), item(i("rock_oyster"), 2)])])

rope = {"tag": "c:ropes"}
shapeless("oyster_rope", [rope, {"item": i("rock_oyster")}, {"item": i("rock_oyster")}], i("oyster_rope"))
shapeless("kelp_line", [rope, {"item": i("giant_kelp")}, {"item": i("giant_kelp")}], i("kelp_line"))
shapeless("pen_float", [rope, {"item": "minecraft:barrel"}], i("pen_float"))

merge_tag("worldgen/biome", f"{NS}:salt_water", ["#minecraft:is_ocean", "#minecraft:is_deep_ocean", "#minecraft:is_beach"])
merge_tag("item", f"{NS}:fish_feed", ["minecraft:wheat_seeds", "minecraft:dried_kelp", i("urchin_roe"), i("rock_oyster")])
merge_tag("block", "minecraft:replaceable", [i("tidewater")])
merge_tag("block", "minecraft:mineable/axe", [i("pen_float")])

# The Tidal Flats get their tidewater by biome modifier, after the ground is laid (gen_sea_biomes.py needs the client jar).
w(f"data/{NS}/worldgen/configured_feature/tide_flat.json", {"type": i("tide_flat"), "config": {}})
w(f"data/{NS}/worldgen/placed_feature/tide_flat.json", {"feature": i("tide_flat"), "placement": []})
w(f"data/{NS}/neoforge/biome_modifier/tide_flat.json", {"type": "neoforge:add_features", "biomes": i("tidal_flats"),
                                                       "features": i("tide_flat"), "step": "top_layer_modification"})

merge_lang({f"block.{NS}.oyster_rope": "Oyster Rope", f"block.{NS}.kelp_line": "Kelp Line",
            f"block.{NS}.pen_float": "Pen Float", f"block.{NS}.tidewater": "Tidewater",
            f"item.{NS}.rock_oyster": "Rock Oyster"})


# Stand-in textures.
def draw(path, paint):
    from PIL import Image
    p = ROOT / A / "textures" / path
    if p.exists():
        return
    p.parent.mkdir(parents=True, exist_ok=True)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    paint(img.putpixel)
    img.save(p)


def line_art(crop, age):
    def paint(px):
        for y in range(16):
            px((7 + (y // 4) % 2, y), (120, 96, 62, 255))          # the line, with a lay to it
        spots = [(5, 3), (10, 6), (6, 10), (9, 13), (4, 7), (11, 11), (8, 1), (5, 14)][:age * 2 + (2 if crop == "kelp" else 0)]
        for x, y in spots:
            if crop == "oyster":
                for dx, dy, c in ((0, 0, (196, 190, 176, 255)), (1, 0, (160, 152, 138, 255)), (0, 1, (132, 124, 112, 255)),
                                  (1, 1, (104, 98, 90, 255))):
                    px((x + dx, y + dy), c)
            else:
                for k in range(1 + age):
                    px((min(15, max(0, x + (k % 2) * (1 if x > 7 else -1))), min(15, y + k)), (58 + 10 * (k % 2), 96, 40, 255))
    return paint


for age in range(4):
    draw(f"block/sea/oyster_rope_{age}.png", line_art("oyster", age))
    draw(f"block/sea/kelp_line_{age}.png", line_art("kelp", age))


def water(px):
    for x in range(16):
        for y in range(16):
            ripple = ((x + 2 * y) % 7 == 0) or ((3 * x - y) % 11 == 0)
            px((x, y), (140, 176, 168, 150) if ripple else (90, 122, 110, 110))


def holes(px):
    for x, y in ((3, 4), (11, 2), (7, 8), (13, 11), (4, 13), (9, 14)):
        px((x, y), (38, 30, 26, 255))
        px((x + 1, y), (86, 70, 58, 255))
        px((x, y + 1), (86, 70, 58, 255))


def oyster(px):
    rows = ["....####....", "..##aaaa##..", ".#aabbbbaa#.", "#aabbccbbaa#", "#abbccccbba#", ".#abbccbba#.", "..##abba##..", "....####...."]
    tone = {"#": (70, 64, 60, 255), "a": (128, 120, 110, 255), "b": (176, 168, 152, 255), "c": (214, 208, 196, 255)}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in tone:
                px((x + 2, y + 4), tone[ch])


draw("block/sea/tidewater.png", water)
draw("block/sea/tidewater_holes.png", holes)
draw("item/rock_oyster.png", oyster)
print("wrote sea farming and the tide")
