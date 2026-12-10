"""Writes the rare dye plants' resources (docs/dyes.md § Rare dye plants, #1536) and cochineal's (#1533) from
docs/progression/dyes.json: for each plant its block and potted models, blockstates, item model, loot, ground tag,
lang, flower tags and compost value (the five plants that give light get cross models with a full-bright overlay
layer, #1586), and a rare patch feature added to the biomes of its tag
exile_wilderness:dye_plant/<id> (that tag is tools/progression/gen_dyes.py's); for cochineal its item model, lang and a
global loot modifier that brushes it off Blooming Nature's prickly pear. Java: block/DyePlants.java. Textures:
tools/textures/designs_dyeplants.py (build_families.py).

    python3 mods/exile-wilderness/tools/gen_dye_plants.py           # write
    python3 mods/exile-wilderness/tools/gen_dye_plants.py --check   # exit 1 if any output is stale

Rarity: one patch of 3-6 plants per about 48 chunks of the biome, like Terraria's strange plants. Overworld and End
patches sit on the ground under any canopy (MOTION_BLOCKING_NO_LEAVES); Nether patches scan down from a random height
to a floor the plant can root on, twice as often because about half the scans find none. Tags and lang are merged
into the files on disk (gen_wake.py and others write the same ones), never overwritten.
"""
import json
import pathlib
import sys

REPO = pathlib.Path(__file__).resolve().parents[3]
ROOT = REPO / "mods/exile-wilderness/src/main/resources"
NS = "exile_wilderness"
PLANTS = json.loads((REPO / "docs/progression/dyes.json").read_text())["rare_plants"]

# What each plant roots on (its block tag exile_wilderness:dye_plant_ground/<id>), from its biomes' surfaces.
DIRT, SAND, TERRACOTTA, STONE = "#minecraft:dirt", "#minecraft:sand", "#minecraft:terracotta", "#minecraft:base_stone_overworld"
VOLCANIC = ["minecraft:basalt", "minecraft:smooth_basalt", "minecraft:blackstone"]
GROUND = {
    "pearlrush": [DIRT, SAND, "minecraft:clay", "minecraft:gravel"],
    "gildleaf": [DIRT, f"{NS}:chalk", "minecraft:calcite"],
    "four_oclock": [DIRT],
    "wispbell": [DIRT],
    "nightsedge": [DIRT, "minecraft:clay"],
    "prismheath": [DIRT, "minecraft:gravel"],
    "duskthorn": [DIRT],
    "mirage_lily": [SAND, DIRT, TERRACOTTA, "minecraft:calcite"],
    "dunebell": [SAND],
    "weepwort": [DIRT],
    "ochrebloom": [SAND, TERRACOTTA, DIRT, "minecraft:calcite"],
    "rimebloom": [DIRT, "minecraft:snow_block", "minecraft:calcite", "minecraft:gravel"],
    "brimstone_thistle": [DIRT, STONE, "minecraft:gravel", "minecraft:cobbled_deepslate"] + VOLCANIC,
    "ghostbriar": [DIRT, STONE, "minecraft:gravel", TERRACOTTA],
    "nightglory": [DIRT],
    "ashpetal": VOLCANIC,
    "soulwick": ["minecraft:soul_soil", "minecraft:soul_sand"],
    "starwort": ["minecraft:end_stone"],
}
# Flowers (bees visit them, suspicious stew takes them); the rush, sedge, briars, fern, herb and wick are not.
FLOWERS = {"four_oclock", "wispbell", "prismheath", "mirage_lily", "dunebell", "ochrebloom", "rimebloom",
           "brimstone_thistle", "nightglory", "ashpetal", "starwort"}
NETHER = {"ashpetal", "soulwick"}
RARITY = 48
# The plants that give light (DyePlants.java): their glowing pixels are drawn a second time, full bright, from the
# <id>_glow overlay build_families.py writes from the design's glow mask (#1586). Their block and potted models take
# the glowing_cross parents below, which lay the overlay on the same planes as the plant, lit 15 and unshaded.
GLOWS = {"wispbell", "nightsedge", "ashpetal", "soulwick", "starwort"}
FULL_BRIGHT = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
# Vanilla's flower_pot_cross pot (its first five elements), so the glowing potted parent can carry its own planes.
POT_TEX = {"particle": "minecraft:block/flower_pot", "flowerpot": "minecraft:block/flower_pot",
           "dirt": "minecraft:block/dirt"}


def _box(frm, to, faces):
    return {"from": frm, "to": to, "faces": {
        side: {"uv": uv, "texture": tex, **({"cullface": "down"} if side == "down" else {})}
        for side, (uv, tex) in faces.items()}}


POT = [
    _box([5, 0, 5], [6, 6, 11], {"down": ([5, 5, 6, 11], "#flowerpot"), "up": ([5, 5, 6, 11], "#flowerpot"),
                                 "north": ([10, 10, 11, 16], "#flowerpot"), "south": ([5, 10, 6, 16], "#flowerpot"),
                                 "west": ([5, 10, 11, 16], "#flowerpot"), "east": ([5, 10, 11, 16], "#flowerpot")}),
    _box([10, 0, 5], [11, 6, 11], {"down": ([10, 5, 11, 11], "#flowerpot"), "up": ([10, 5, 11, 11], "#flowerpot"),
                                   "north": ([5, 10, 6, 16], "#flowerpot"), "south": ([10, 10, 11, 16], "#flowerpot"),
                                   "west": ([5, 10, 11, 16], "#flowerpot"), "east": ([5, 10, 11, 16], "#flowerpot")}),
    _box([6, 0, 5], [10, 6, 6], {"down": ([6, 10, 10, 11], "#flowerpot"), "up": ([6, 5, 10, 6], "#flowerpot"),
                                 "north": ([6, 10, 10, 16], "#flowerpot"), "south": ([6, 10, 10, 16], "#flowerpot")}),
    _box([6, 0, 10], [10, 6, 11], {"down": ([6, 5, 10, 6], "#flowerpot"), "up": ([6, 10, 10, 11], "#flowerpot"),
                                   "north": ([6, 10, 10, 16], "#flowerpot"), "south": ([6, 10, 10, 16], "#flowerpot")}),
    _box([6, 0, 6], [10, 4, 10], {"down": ([6, 12, 10, 16], "#flowerpot"), "up": ([6, 6, 10, 10], "#dirt")}),
]


def cross_planes(tex, y0=0, inset=0.8, shade=False, lit=False):
    """Vanilla's two crossed planes (cross: from the ground, inset 0.8, unshaded; flower_pot_cross: from y 4, inset
    2.6, shaded); `lit` makes them the full-bright overlay layer."""
    rot = {"origin": [8, 8, 8], "axis": "y", "angle": 45, "rescale": True}
    lo, hi = inset, 16 - inset
    planes = []
    for frm, to, sides in (([lo, y0, 8], [hi, 16, 8], ("north", "south")), ([8, y0, lo], [8, 16, hi], ("west", "east"))):
        e = {"from": frm, "to": to, "rotation": rot}
        if not shade or lit:
            e["shade"] = False
        if lit:
            e["neoforge_data"] = FULL_BRIGHT
        e["faces"] = {s: {"uv": [0, 0, 16, 16], "texture": tex} for s in sides}
        planes.append(e)
    return planes


GLOWING_CROSS = {"ambientocclusion": False, "textures": {"particle": "#cross"}, "render_type": "minecraft:cutout",
                 "elements": cross_planes("#cross") + cross_planes("#glow", lit=True)}
GLOWING_POT = {"ambientocclusion": False, "textures": POT_TEX, "render_type": "minecraft:cutout",
               "elements": POT + cross_planes("#plant", 4, 2.6, shade=True) + cross_planes("#glow", 4, 2.6, lit=True)}


class Out:
    """Collects writes so --check can compare without writing."""

    def __init__(self, check):
        self.check, self.stale = check, []

    def json(self, rel, obj):
        self.text(rel, json.dumps(obj, indent=2, ensure_ascii=False) + "\n")

    def text(self, rel, data):
        p = ROOT / rel
        if p.exists() and p.read_text() == data:
            return
        if self.check:
            self.stale.append(rel)
            return
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(data)

    def remove(self, rel):
        p = ROOT / rel
        if not p.exists():
            return
        if self.check:
            self.stale.append(f"{rel} (orphaned)")
            return
        p.unlink()


def read(rel, default):
    p = ROOT / rel
    return json.loads(p.read_text()) if p.exists() else default


def merge_lang(out, entries, gone=()):
    """Adds missing keys at the end of the lang file as text, so other writers' escaping and order stay as they are
    (a key already there keeps its line; a changed name is for whoever owns that key), and drops the lines of the keys
    in {@code gone} (a retired plant's; one key a line, as the file is written)."""
    rel = f"assets/{NS}/lang/en_us.json"
    text = (ROOT / rel).read_text()
    if gone:
        keep = [line for line in text.split("\n") if line.strip().split(":")[0].strip('"') not in gone]
        close = max(k for k, line in enumerate(keep) if line.strip() == "}")
        last = max(k for k in range(close) if keep[k].strip())
        keep[last] = keep[last].rstrip().rstrip(",")
        text = "\n".join(keep)
    have = json.loads(text)
    new = [f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in entries.items() if k not in have]
    if new:
        body = text.rstrip()
        assert body.endswith("}"), rel
        text = body[:-1].rstrip() + ",\n" + ",\n".join(new) + "\n}\n"
    out.text(rel, text)


def merge_tag(out, kind, tag, values, gone=()):
    ns, name = tag.split(":")
    rel = f"data/{ns}/tags/{kind}/{name}.json"
    old = [v for v in read(rel, {"values": []})["values"] if v not in gone]
    out.json(rel, {"replace": False, "values": old + [v for v in values if v not in old]})


def i(name):
    return f"{NS}:{name}"


def b(name):
    return f"{NS}:block/{name}"


def drop(name, *items):
    pools = [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": it}],
              "conditions": [{"condition": "minecraft:survives_explosion"}]} for it in items]
    return {"type": "minecraft:block", "pools": pools, "random_sequence": f"{NS}:blocks/{name}"}


def patch(pid):
    """A small random patch: 10 tries within 3 blocks across and 1 up or down, each only where the plant roots and
    nothing stands but grass. That lands 3-7 plants on flat ground (median 5) and 2-5 on a slope."""
    return {"type": "minecraft:random_patch", "config": {"tries": 10, "xz_spread": 3, "y_spread": 1, "feature": {
        "feature": {"type": "minecraft:simple_block", "config": {"to_place": {
            "type": "minecraft:simple_state_provider", "state": {"Name": i(pid)}}}},
        "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
            {"type": "minecraft:matching_blocks", "blocks": ["minecraft:air", "minecraft:short_grass", "minecraft:fern",
                                                             "minecraft:dead_bush"]},
            {"type": "minecraft:would_survive", "state": {"Name": i(pid)}}]}}]}}}


def placement(pid):
    if pid in NETHER:
        floor = {"type": "minecraft:all_of", "predicates": [
            {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
            {"type": "minecraft:would_survive", "state": {"Name": i(pid)}}]}
        find = [{"type": "minecraft:height_range", "height": {"type": "minecraft:uniform",
                                                               "min_inclusive": {"absolute": 32},
                                                               "max_inclusive": {"absolute": 110}}},
                {"type": "minecraft:environment_scan", "direction_of_search": "down", "max_steps": 32,
                 "target_condition": floor,
                 "allowed_search_condition": {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}]
        chance = RARITY // 2
    else:
        find = [{"type": "minecraft:heightmap", "heightmap": "MOTION_BLOCKING_NO_LEAVES"}]
        chance = RARITY
    return ([{"type": "minecraft:rarity_filter", "chance": chance}, {"type": "minecraft:in_square"}] + find
            + [{"type": "minecraft:biome"}])


def outputs(pid):
    """The files one plant owns: what main writes for it, and its texture (build_families.py draws it)."""
    potted = "potted_" + pid
    return [f"assets/{NS}/models/block/{pid}.json", f"assets/{NS}/models/block/{potted}.json",
            f"assets/{NS}/blockstates/{pid}.json", f"assets/{NS}/blockstates/{potted}.json",
            f"assets/{NS}/models/item/{pid}.json", f"assets/{NS}/textures/block/{pid}.png",
            f"assets/{NS}/textures/block/{pid}_glow.png", f"assets/{NS}/textures/block/{pid}_glow.png.mcmeta",
            f"data/{NS}/loot_table/blocks/{pid}.json", f"data/{NS}/loot_table/blocks/{potted}.json",
            f"data/{NS}/tags/block/dye_plant_ground/{pid}.json",
            f"data/{NS}/worldgen/configured_feature/dye_plant/{pid}.json",
            f"data/{NS}/worldgen/placed_feature/dye_plant/{pid}.json",
            f"data/{NS}/neoforge/biome_modifier/dye_plant/{pid}.json"]


def main():
    out = Out("--check" in sys.argv)
    ids = [p["id"] for p in PLANTS]
    missing = set(ids) ^ set(GROUND)
    if missing:
        sys.exit(f"dyes.json rare_plants and GROUND disagree: {sorted(missing)}")
    # A plant gone from dyes.json (renamed or cut) loses its files, tag entries, compost value and lang lines; the
    # ground-tag folder is this generator's alone, so its files name every plant it has written.
    gone = sorted({f.stem for f in (ROOT / f"data/{NS}/tags/block/dye_plant_ground").glob("*.json")} - set(ids))
    for pid in gone:
        for rel in outputs(pid):
            out.remove(rel)
    gone_ids = {i(x) for pid in gone for x in (pid, "potted_" + pid)}
    lang = {}
    out.json(f"assets/{NS}/models/block/glowing_cross.json", GLOWING_CROSS)
    out.json(f"assets/{NS}/models/block/glowing_flower_pot_cross.json", GLOWING_POT)
    for p in PLANTS:
        pid, potted = p["id"], "potted_" + p["id"]
        if pid in GLOWS:
            glow = b(pid + "_glow")
            out.json(f"assets/{NS}/models/block/{pid}.json", {"parent": b("glowing_cross"),
                                                             "textures": {"cross": b(pid), "glow": glow},
                                                             "render_type": "minecraft:cutout"})
            out.json(f"assets/{NS}/models/block/{potted}.json", {"parent": b("glowing_flower_pot_cross"),
                                                                "textures": {"plant": b(pid), "glow": glow},
                                                                "render_type": "minecraft:cutout"})
        else:
            out.json(f"assets/{NS}/models/block/{pid}.json", {"parent": "minecraft:block/cross",
                                                             "textures": {"cross": b(pid)},
                                                             "render_type": "minecraft:cutout"})
            out.json(f"assets/{NS}/models/block/{potted}.json", {"parent": "minecraft:block/flower_pot_cross",
                                                                "textures": {"plant": b(pid)},
                                                                "render_type": "minecraft:cutout"})
        for name in (pid, potted):
            out.json(f"assets/{NS}/blockstates/{name}.json", {"variants": {"": {"model": b(name)}}})
        out.json(f"assets/{NS}/models/item/{pid}.json", {"parent": "minecraft:item/generated",
                                                        "textures": {"layer0": b(pid)}})
        out.json(f"data/{NS}/loot_table/blocks/{pid}.json", drop(pid, i(pid)))
        out.json(f"data/{NS}/loot_table/blocks/{potted}.json", drop(potted, "minecraft:flower_pot", i(pid)))
        out.json(f"data/{NS}/tags/block/dye_plant_ground/{pid}.json", {"values": GROUND[pid]})
        out.json(f"data/{NS}/worldgen/configured_feature/dye_plant/{pid}.json", patch(pid))
        out.json(f"data/{NS}/worldgen/placed_feature/dye_plant/{pid}.json",
                 {"feature": i(f"dye_plant/{pid}"), "placement": placement(pid)})
        out.json(f"data/{NS}/neoforge/biome_modifier/dye_plant/{pid}.json", {
            "type": "neoforge:add_features", "biomes": f"#{NS}:dye_plant/{pid}",
            "features": i(f"dye_plant/{pid}"), "step": "vegetal_decoration"})
        lang[f"block.{NS}.{pid}"] = p["name"]
        lang[f"block.{NS}.{potted}"] = "Potted " + p["name"]
    flowers = [i(pid) for pid in ids if pid in FLOWERS]
    merge_tag(out, "block", "minecraft:small_flowers", flowers, gone_ids)
    merge_tag(out, "item", "minecraft:small_flowers", flowers, gone_ids)
    merge_tag(out, "block", "minecraft:flower_pots", [i("potted_" + pid) for pid in ids], gone_ids)
    compost = read("data/neoforge/data_maps/item/compostables.json", {"replace": False, "values": {}})
    compost["values"] = {k: v for k, v in compost["values"].items() if k not in gone_ids}
    compost["values"].update({i(pid): {"chance": 0.65} for pid in ids})  # vanilla's flowers
    out.json("data/neoforge/data_maps/item/compostables.json", compost)

    # Cochineal: about one in four prickly pears broken, more with Fortune (#1533).
    out.json(f"assets/{NS}/models/item/cochineal.json", {"parent": "minecraft:item/generated",
                                                        "textures": {"layer0": f"{NS}:item/cochineal"}})
    lang[f"item.{NS}.cochineal"] = "Cochineal"
    out.json(f"data/{NS}/loot_table/gameplay/cochineal.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:item", "name": i("cochineal")}],
        "conditions": [{"condition": "minecraft:survives_explosion"},
                       {"condition": "minecraft:table_bonus", "enchantment": "minecraft:fortune",
                        "chances": [0.25, 0.35, 0.45, 0.6]}]}]})
    out.json(f"data/{NS}/loot_modifiers/cochineal.json", {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "bloomingnature"}],
        "type": "neoforge:add_table",
        "conditions": [{"condition": "neoforge:loot_table_id",
                        "loot_table_id": "bloomingnature:blocks/prickly_pear_cactus"}],
        "table": i("gameplay/cochineal")})
    glm = read("data/neoforge/loot_modifiers/global_loot_modifiers.json", {"replace": False, "entries": []})
    if i("cochineal") not in glm["entries"]:
        glm["entries"].append(i("cochineal"))
    out.json("data/neoforge/loot_modifiers/global_loot_modifiers.json", glm)
    merge_lang(out, lang, {"block." + x.replace(":", ".") for x in gone_ids})

    if out.check and out.stale:
        print("stale:\n  " + "\n  ".join(out.stale))
        sys.exit(1)
    print("ok" if out.check else "written")


if __name__ == "__main__":
    main()
