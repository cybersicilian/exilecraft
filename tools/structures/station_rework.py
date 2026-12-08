"""Hand reworks of the crowded station templates (#2621, docs/structures/station-census.md § Templates for a hand
rework), written losslessly with nbt_patch.py into the exile-world data pack.

Each rework folds a template's crowd of vanilla work blocks into one workplace of the pack's own: a bloomery (its
hearth and a brick shaft, as ``exile_core/exile/multiblocks/bloomery_3.json`` forms it) with the smithy's anvil and
tinker station, or a kitchen counter (stove, cook's table, prep table), or one loom table. The rest of the crowd
becomes the room's own furnishing (crates, shelves, bolts of cloth, the wall it stands in). Only the cells named change:
chests keep their loot tables, entities and every other block keep their NBT, byte for byte. Stations a rework leaves
alone (a lone desk upstairs, a chandelier grindstone) are the runtime rewrite's (``StructureRewrites``) as before.

    python3 tools/structures/station_rework.py            # writes every rework, then checks it
    python3 tools/structures/station_rework.py --check    # checks the written files only

Sources come from the client's jars in ``pack-run/client/mods``. Coordinates are template-local; facings are as the
template stands (the game rotates them with the piece).
"""
from __future__ import annotations

import sys
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from nbt_patch import Template, parse_state  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
MODS = ROOT / "pack-run" / "client" / "mods"
OUT = ROOT / "datapacks" / "exile-world" / "data"

# The vanilla work blocks of the census (docs/structures/station-census.md § 1).
STATIONS = {f"minecraft:{n}" for n in (
    "crafting_table", "furnace", "loom", "smoker", "grindstone", "brewing_stand", "blast_furnace", "anvil",
    "smithing_table", "cartography_table", "fletching_table", "stonecutter", "damaged_anvil", "chipped_anvil",
    "enchanting_table", "crafter")}


def shaft(hearth: tuple[int, int, int], wall: str, tall: int = 3) -> list[tuple]:
    """A bloomery over ``hearth``: the shaft ``tall`` blocks of air and its top open, a ring of ``wall`` round it."""
    x, y, z = hearth
    ops: list[tuple] = []
    for dy in range(1, tall + 1):
        ops.append(("set", (x, y + dy, z), "minecraft:air"))
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            ops.append(("set", (x + dx, y + dy, z + dz), wall))
    ops.append(("set", (x, y + tall + 1, z), "minecraft:air"))
    return ops


def crates(cells: list[tuple[int, int, int]], facing: str) -> list[tuple]:
    """Crates (closed barrels) where spare stations stood: the room's stores."""
    return [("set", c, f"minecraft:barrel[facing={facing},open=false]") for c in cells]


def counter(cells: list[tuple[int, int, int]], facing: str) -> list[tuple]:
    """A kitchen counter along ``cells`` (two or three touching): stove, cook's table, then the prep table."""
    parts = ["farmersdelight:stove[facing={f},lit=false]", "exile_core:cooks_table[facing={f}]",
             "exile_core:prep_table[facing={f}]"]
    return [("set", c, parts[i].format(f=facing)) for i, c in enumerate(cells)]


REWORKS: list[dict] = [
    {
        # A lava forge in a Nether castle: two blast furnaces flank a lava fall, a hood of stairs over them, two anvils
        # and a grindstone before them, a quench cauldron beside. One bloomery on the west hearth, its shaft of
        # polished blackstone bricks rising through the hood; the lava fall keeps its east column (the west one is
        # walled off so it cannot pour into the shaft). The east hearth is walled up; the anvil pair becomes the
        # smithy's anvil and a crate, the grindstone its tinker station. The scrap anvils below and the one upstairs
        # stay the runtime's.
        "id": "incendium:castle/rooms/2x1/blacksmith",
        "jar": "Incendium_",
        "ops": [
            ("set", (13, 3, 1), "exile_core:blast_furnace[facing=south]"),
            *shaft((13, 3, 1), "minecraft:polished_blackstone_bricks"),
            ("set", (14, 7, 1), "minecraft:polished_blackstone_bricks"),  # the lava's west column stops above the ring
            ("set", (16, 3, 1), "minecraft:chiseled_polished_blackstone"),
            ("set", (19, 3, 2), "tconstruct:tinkers_anvil"),
            ("set", (19, 3, 4), "minecraft:barrel[facing=up,open=false]"),
            ("set", (9, 3, 3), "tconstruct:tinker_station"),
        ],
    },
    {
        # A dungeon armoury: a furnace, blast furnace, furnace hearth in the west wall under an andesite-wall
        # chimney, two anvils, a smithing table, and a grindstone and crafting table by the spirit cache. One bloomery
        # on the blast furnace (the chimney becomes its shaft of stone bricks, the flanking furnaces its cheeks), the
        # smithy's anvil, its tinker station and a crafting stump; the spare anvil and smithing table become crates.
        "id": "neovitae:mini_dungeon/armoury",
        "jar": "neovitae-",
        "ops": [
            ("set", (1, 2, 9), "exile_core:blast_furnace[facing=east]"),
            *shaft((1, 2, 9), "minecraft:stone_bricks"),
            ("set", (1, 2, 8), "minecraft:stone_bricks"),
            ("set", (1, 2, 10), "minecraft:stone_bricks"),
            ("set", (5, 1, 6), "tconstruct:tinkers_anvil"),
            ("set", (5, 1, 12), "minecraft:barrel[facing=up,open=false]"),
            ("set", (2, 1, 12), "minecraft:barrel[facing=up,open=false]"),
            ("set", (4, 1, 15), "tconstruct:tinker_station"),
            ("set", (5, 1, 15), "exile_core:spruce_crafting_stump"),
        ],
    },
    {
        # A one-room mushroom house with every station in it. One kitchen: the east wall's counter (prep table, stove,
        # cook's table) where the smoker, blast furnace and a shelf stood; the other ovens become crates and a shelf,
        # the west wall's map table and loom shelves like the wall round them, the ornaments on shelf tops potted
        # mushrooms. A spruce crafting stump stays at the south bench.
        "id": "trek:overworld/common/mushroom_house",
        "jar": "trek-",
        "ops": [
            ("set", (9, 7, 3), "exile_core:prep_table[facing=west]"),
            ("set", (9, 7, 4), "farmersdelight:stove[facing=west,lit=false]"),
            ("set", (9, 7, 5), "exile_core:cooks_table[facing=west]"),
            ("set", (9, 8, 3), "minecraft:barrel[facing=west,open=false]"),
            ("set", (9, 7, 6), "minecraft:bookshelf"),
            ("set", (9, 7, 7), "minecraft:barrel[facing=west,open=false]"),
            ("set", (9, 8, 7), "minecraft:barrel[facing=west,open=false]"),
            ("set", (1, 7, 4), "minecraft:bookshelf"),
            ("set", (1, 7, 6), "minecraft:bookshelf"),
            ("set", (1, 8, 3), "minecraft:potted_brown_mushroom"),
            ("set", (1, 8, 7), "minecraft:potted_red_mushroom"),
            ("set", (7, 8, 9), "minecraft:potted_brown_mushroom"),
            ("set", (3, 7, 9), "minecraft:barrel[facing=north,open=false]"),
            ("set", (5, 7, 9), "exile_core:spruce_crafting_stump"),
        ],
    },
    {
        # A pillager mansion (jigsaw): hand-fix the clusters, the rest is the runtime's. The ground-floor kitchen's run
        # of four furnaces and a smoker becomes one counter (prep table, cook's table, the stove over the campfire)
        # and two crates; each of the two mirrored tool racks (stonecutter, grindstone, anvil on a trapdoor shelf)
        # becomes the smithy's tinker station and anvil, its stonecutter a crate.
        "id": "trek:overworld/rare/pillager_mansion",
        "jar": "trek-",
        "ops": [
            ("set", (7, 1, 6), "minecraft:barrel[facing=east,open=false]"),
            ("set", (7, 1, 8), "minecraft:barrel[facing=east,open=false]"),
            ("set", (7, 1, 10), "exile_core:prep_table[facing=east]"),
            ("set", (7, 1, 11), "exile_core:cooks_table[facing=east]"),
            ("set", (7, 1, 12), "farmersdelight:stove[facing=east,lit=false]"),
            ("set", (16, 17, 8), "minecraft:barrel[facing=west,open=false]"),
            ("set", (16, 17, 9), "tconstruct:tinker_station"),
            ("set", (16, 17, 10), "tconstruct:tinkers_anvil"),
            ("set", (16, 17, 30), "minecraft:barrel[facing=west,open=false]"),
            ("set", (16, 17, 31), "tconstruct:tinker_station"),
            ("set", (16, 17, 32), "tconstruct:tinkers_anvil"),
        ],
    },
    {
        # Goety's dark manor: the weaving room's four looms become one loom table with bolts of its two wools beside
        # it, and the kitchen's two smokers by the sink cauldron a stove and a cook's table. The study's map tables
        # and the brewing stand stay the runtime's.
        "id": "goety:dark_manor/dark_manor",
        "jar": "goety-",
        "ops": [
            ("set", (20, 5, 7), "minecraft:light_blue_wool"),
            ("set", (20, 5, 8), "chipped:loom_table"),
            ("set", (20, 5, 10), "minecraft:cyan_wool"),
            ("set", (20, 5, 11), "minecraft:cyan_wool"),
            ("set", (26, 5, 14), "farmersdelight:stove[facing=south,lit=false]"),
            ("set", (27, 5, 14), "exile_core:cooks_table[facing=south]"),
        ],
    },

    # ---- round 2 (the rest of the census list) ----
    {
        # Incendium's cryostasis chamber: eight smithing tables are a floor inlay round its centre, and one is the
        # plinth under a brewing stand. All are its chiseled blackstone; no workplace (the brewing stand and the
        # enchanting table stay the runtime's).
        "id": "incendium:castle/rooms/1x1/cryostasis_chamber",
        "jar": "Incendium_",
        "ops": [("set", c, "minecraft:chiseled_polished_blackstone") for c in
                ((5, 0, 6), (5, 0, 8), (6, 0, 5), (6, 0, 9), (8, 0, 5), (8, 0, 9), (9, 0, 6), (9, 0, 8), (1, 0, 13))],
    },
    *[{
        # MVS's tall house: a forge face of seven furnaces in the back wall becomes one bloomery (the middle bottom
        # hearth, its shaft up the face in stone bricks, the back of the ring deepslate bricks); the smithy upstairs
        # keeps its anvil and tinker station, its blast furnace a crate; the crafting table a dark oak stump.
        "id": f"mvs:{v}/houses/tall_house",
        "jar": "MoogsVoyagerStructures-",
        "ops": [
            ("set", (9, 2, 4), "exile_core:blast_furnace[facing=south]"),
            *shaft((9, 2, 4), "minecraft:stone_bricks"),
            *[("set", (9, y, 3), "minecraft:deepslate_bricks") for y in (3, 4, 5)],
            ("set", (8, 2, 4), "minecraft:stone_bricks"),
            ("set", (10, 2, 4), "minecraft:stone_bricks"),
            ("set", (12, 6, 3), "tconstruct:tinkers_anvil"),
            ("set", (14, 6, 3), "tconstruct:tinker_station"),
            *crates([(14, 6, 5)], "west"),
            ("set", (13, 2, 8), "exile_core:dark_oak_crafting_stump"),
        ],
    } for v in ("1_21_0", "1_21_4")],
    {
        # Create LTAB's not-Juno's house: a chimney stack of furnace, two blast furnaces and a smoker. The bottom is
        # the bloomery's hearth, the stack above it brick; a toolbox stands where the shaft's ring would, so it is not
        # a formed shaft. The anvil on its smithing-table stand stays the smithy's anvil on tuff; a spruce stump.
        "id": "create_ltab:not__junos_house",
        "jar": "create_ltab-",
        "ops": [
            ("set", (4, 1, 8), "exile_core:blast_furnace[facing=north]"),
            *[("set", (4, y, 8), "minecraft:bricks") for y in (2, 3, 4)],
            ("set", (4, 2, 4), "tconstruct:tinkers_anvil"),
            ("set", (4, 1, 4), "minecraft:polished_cut_tuff"),
            ("set", (8, 1, 8), "exile_core:spruce_crafting_stump"),
        ],
    },
    {
        # Trek's desert ranch: a smith's corner. One bloomery on the north blast furnace (brick shaft, through the
        # ceiling plank); the other is its cheek. The scrap anvil is the smithy's anvil (the grindstone off its top),
        # the north bench a tinker station and a spruce stump, the smoker and stonecutter crates.
        "id": "trek:overworld/medium/desert_ranch",
        "jar": "trek-",
        "ops": [
            ("set", (6, 1, 7), "exile_core:blast_furnace[facing=east]"),
            *shaft((6, 1, 7), "minecraft:bricks"),
            ("set", (6, 1, 8), "minecraft:bricks"),
            ("set", (6, 1, 10), "tconstruct:tinkers_anvil"),
            ("set", (6, 2, 10), "minecraft:air"),
            *crates([(6, 1, 9), (3, 1, 4)], "east"),
            ("set", (4, 1, 4), "tconstruct:tinker_station"),
            ("set", (5, 1, 4), "exile_core:spruce_crafting_stump"),
        ],
    },
    {
        # Trek's plains cottage: its stove and smoker become a stove and cook's table, its workshop row (crafting
        # table, smithing table, anvil) a spruce stump, tinker station and anvil. The shelf-top looms, stonecutters
        # and brewing stands, and the attic grindstone, stay the runtime's (decor).
        "id": "trek:overworld/medium/plains_cottage",
        "jar": "trek-",
        "ops": [
            *counter([(19, 2, 21), (18, 2, 21)], "north"),
            ("set", (22, 3, 17), "exile_core:spruce_crafting_stump"),
            ("set", (22, 3, 18), "tconstruct:tinker_station"),
            ("set", (22, 3, 19), "tconstruct:tinkers_anvil"),
        ],
    },
    {
        # Dungeons and Taverns' illager mansion smithy (room 22): one bloomery on the north blast furnace, its shaft
        # in the stone-brick wall; the other its cheek. The chipped anvil is the smithy's anvil, one smithing table its
        # tinker station, the other a crate.
        "id": "minecraft:illager_mansion/mansion_large_room22",
        "jar": "dungeons-and-taverns-",
        "ops": [
            ("set", (10, 2, 2), "exile_core:blast_furnace[facing=west]"),
            *shaft((10, 2, 2), "minecraft:stone_bricks"),
            ("set", (10, 2, 4), "minecraft:stone_bricks"),
            ("set", (8, 2, 9), "tconstruct:tinkers_anvil"),
            ("set", (6, 2, 4), "tconstruct:tinker_station"),
            *crates([(6, 2, 7)], "west"),
        ],
    },
    {
        # Terralith's villager outpost has one of each, spread out. Its smithy corner folds: an open-air bloomery on
        # the blast furnace (stone-brick shaft), the grindstone a tinker station, the chipped anvil the anvil, its
        # smithing table a crate. The lone loom, map table, fletching table, stonecutter, smoker and brewing stand stay
        # the runtime's.
        "id": "terralith:unsorted/villager_outpost",
        "jar": "Terralith_",
        "ops": [
            ("set", (18, 1, 22), "exile_core:blast_furnace[facing=west]"),
            *shaft((18, 1, 22), "minecraft:stone_bricks"),
            ("set", (17, 1, 20), "tconstruct:tinker_station"),
            ("set", (11, 1, 23), "tconstruct:tinkers_anvil"),
            *crates([(10, 1, 23)], "east"),
        ],
    },
    {
        # Trek's explorer cabin: the stone hearth's smoker and furnace become a stove and cook's table; of the two
        # crafting tables by the cauldron one is a spruce stump, the other a crate. The study's crafting table among
        # chests, the anvil and the brewing stands stay the runtime's.
        "id": "trek:overworld/medium/explorer_cabin",
        "jar": "trek-",
        "ops": [
            *counter([(5, 3, 14), (5, 3, 13)], "east"),
            ("set", (8, 3, 16), "exile_core:spruce_crafting_stump"),
            *crates([(10, 3, 16)], "north"),
        ],
    },
    {
        # Additional Structures' nether villager house: a one-room smith. Its furnace is the bloomery's hearth (the
        # house is too low for a shaft), its chipped anvil the anvil, its crafting table a crimson stump. The map
        # table stays the runtime's.
        "id": "additionalstructures:nether_villager_house_1",
        "jar": "AdditionalStructures-",
        "ops": [
            ("set", (4, 1, 5), "exile_core:blast_furnace[facing=north]"),
            ("set", (5, 1, 5), "tconstruct:tinkers_anvil"),
            ("set", (2, 1, 5), "exile_core:crimson_crafting_stump"),
        ],
    },
    # ---- the kitchen sets: one counter each, the rest of the run crates ----
    {
        # TLC's lost castle, top middle: eleven smokers. The west island is the kitchen (stove and cook's table on
        # its north face, the prep table on its south), the east island and the upstairs row stores. The fireplace
        # corners and the furnace wall stay the runtime's.
        "id": "tlc:lost_castle/castle_tm",
        "jar": "tlc-",
        "ops": [
            *counter([(33, 2, 21), (34, 2, 21)], "north"),
            ("set", (33, 2, 23), "exile_core:prep_table[facing=south]"),
            *crates([(34, 2, 23), (43, 2, 23), (44, 2, 23)], "south"),
            *crates([(43, 2, 21), (44, 2, 21)], "north"),
            *crates([(43, 8, 17), (44, 8, 17), (45, 8, 17)], "south"),
        ],
    },
    {
        # TLC's lost castle, middle left: the row of three smokers is the kitchen counter; the six stacked smokers
        # by the fences are crates. The blast-furnace cross, fletching tables and stonecutter stay the runtime's.
        "id": "tlc:lost_castle/castle_ml",
        "jar": "tlc-",
        "ops": [
            *counter([(10, 8, 3), (11, 8, 3), (9, 8, 3)], "north"),
            *crates([(40, y, z) for y in (5, 6) for z in (7, 9, 11)], "east"),
        ],
    },
    {
        # Nova's donjon kitchen (2x1x2 room 1): smokers in wall niches. Two niches and the brick between become one
        # counter (stove, cook's table, prep table); the other niches hold crates. The crafting table under its pot
        # stays the runtime's.
        "id": "nova_structures:donjon/room/donjon_room_2x1x2_1",
        "jar": "dungeons-and-taverns-",
        "ops": [
            *counter([(3, 1, 9), (3, 1, 10), (3, 1, 11)], "east"),
            *crates([(3, 1, 3), (3, 1, 5)], "east"),
            *crates([(9, 1, 3), (9, 1, 5), (9, 1, 9), (9, 1, 11)], "west"),
        ],
    },
    {
        # Nova's donjon room 2x1x1 4: four pairs of furnaces along the south wall. One pair is the counter (stove and
        # cook's table), the other three crates. The two hopper-fed furnaces are a mechanism and stay the runtime's.
        "id": "nova_structures:donjon/room/donjon_room_2x1x1_4",
        "jar": "dungeons-and-taverns-",
        "ops": [
            *counter([(12, 1, 13), (13, 1, 13)], "north"),
            *crates([(9, 1, 13), (10, 1, 13), (16, 1, 13), (17, 1, 13), (19, 1, 13), (20, 1, 13)], "north"),
        ],
    },
    {
        # Create LTAB's birch house 3: two facing runs of four smokers and furnaces. The west run is the counter
        # (prep table, stove, cook's table) and a crate; the east run crates.
        "id": "create_ltab:birch/birch_house_3",
        "jar": "create_ltab-",
        "ops": [
            *counter([(2, 1, 4), (2, 1, 5), (2, 1, 3)], "east"),
            *crates([(2, 1, 2)], "east"),
            *crates([(5, 1, z) for z in (2, 3, 4, 5)], "west"),
        ],
    },
]


def _paths(rid: str) -> tuple[str, Path]:
    ns, path = rid.split(":", 1)
    return f"data/{ns}/structure/{path}.nbt", OUT / ns / "structure" / f"{path}.nbt"


def source(rework: dict) -> bytes | None:
    """The template from the client's jar, or None if the jar is not here."""
    inner, _ = _paths(rework["id"])
    for jar in sorted(MODS.glob(f"{rework['jar']}*.jar")):
        with zipfile.ZipFile(jar) as z:
            if inner in z.namelist():
                return z.read(inner)
    return None


def apply(tpl: Template, ops: list[tuple]) -> set[tuple[int, int, int]]:
    touched: set[tuple[int, int, int]] = set()
    for op in ops:
        if op[0] != "set":
            raise ValueError(f"unknown op {op[0]}")
        _, pos, spec = op
        name, props = parse_state(spec)
        tpl.set_block(pos, name, props)
        touched.add(tuple(pos))
    return touched


def check(rework: dict, raw: bytes, written: bytes) -> list[str]:
    """What is wrong with a written rework: a cell not named that changed, entities touched, a station left in a cell
    it named."""
    before, after = Template(raw), Template(written)
    touched = {tuple(op[1]) for op in rework["ops"]}
    problems = []
    if before.root.get("entities") != after.root.get("entities"):
        problems.append("entities changed")
    old = {before._pos(b): (before.state(b.get("state").value), b.get("nbt")) for b in before.blocks()}
    new = {after._pos(b): (after.state(b.get("state").value), b.get("nbt")) for b in after.blocks()}
    for pos, was in old.items():
        if pos not in touched and new.get(pos) != was:
            problems.append(f"{pos} changed and was not named")
    for pos in touched:
        name = new[pos][0][0]
        if name in STATIONS:
            problems.append(f"{pos} is still {name}")
    return problems


def main(only_check: bool) -> int:
    failed = 0
    for rework in REWORKS:
        raw = source(rework)
        _, out = _paths(rework["id"])
        if raw is None:
            print(f"MISSING SOURCE {rework['id']} (no {rework['jar']}*.jar with it in {MODS})")
            failed += 1
            continue
        if not only_check:
            tpl = Template(raw)
            apply(tpl, rework["ops"])
            tpl.save(out)
        problems = check(rework, raw, out.read_bytes())
        left = sum(1 for _ in Template.load(out).where(STATIONS))
        was = sum(1 for _ in Template(raw).where(STATIONS))
        state = "ok" if not problems else "; ".join(problems)
        print(f"{rework['id']}: {len(rework['ops'])} cells, vanilla stations {was} -> {left}, {state}")
        failed += bool(problems)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
