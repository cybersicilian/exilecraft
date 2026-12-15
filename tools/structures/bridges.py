#!/usr/bin/env python3
"""The masonry bridges' templates: Abridged's stone, tuff and sandstone bridges rebuilt to the pack's look.

Ian, 2026-12-12: "bridges and other structures should get some aesthetic improvements please", of a river bridge
that was a flat stone-brick deck on bare square pillars. Abridged builds a bridge from 16-block segments (an edge
template at each end, base templates between) and extends every column of its lowest layer down to the ground with
the config's `extensions`. These templates keep that contract and replace the look (docs/worldgen.md, "Bridges"):

- each segment is a **segmental arch** (span 12, rise 3) between piers, its ring in stairs, a chiseled keystone at
  the crown and a lantern hung under it;
- **piers** 4 long, with pointed **cutwaters** up- and downstream, rising as buttresses capped with stairs; the pier and cutwater columns
  are what Abridged extends down to the river bed (stone bricks, mossy at the waterline; rubble cutwaters);
- a 5-wide **road** of cobble between brick kerbs, a **parapet** of walls, a projecting drip course under it, and a
  **lantern post** over every pier;
- the **edge** ramps down to the bank in three steps over a small land arch and a solid abutment, ending at a lantern
  post on each side;
- two worn bases: one with its crown fallen in (Abridged's broken bridge), one weathered (gaps in the parapet,
  crumbling kerbs, vines, lanterns gone). Infested blocks are the crumble: the processor list makes half of them air.

Tuff bridges use the stone templates through `abridged:tuff`'s block swap; sandstone bridges get their own palette.
Also the oak, spruce, birch and jungle creek bridges, rebuilt as timber trestles (see `trestle`).
Writes datapacks/exile-world/data/abridged/structure/{stone,sandstone,oak/basic,spruce,birch,jungle}/*.nbt. Run with --check to compare without
writing.
"""
from __future__ import annotations

import argparse
import gzip
import random
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
sys.path.insert(0, str(HERE))
from nbt_write import dump, template  # noqa: E402

OUT = ROOT / "datapacks/exile-world/data/abridged/structure"
SIZE = (16, 8, 9)          # length (x), height (y), width (z)
DECK = 4                   # the road's layer on the span
TOP = SIZE[1] - 1
FACES = (1, 7)             # the deck's side faces; parapets stand on them
ROAD = range(2, 7)         # the walkway, between the parapets
NOSES = (0, 8)             # cutwater noses, outside the faces, at piers only
PIER = (14, 15, 0, 1)      # a pier straddles the segment seam
NOSE_X = (15, 0)
POST_X = 0                 # a lantern post over the pier at the segment's start
# The arch's opening, open up to and including this layer, for x = 2..13.
ARCH = dict(zip(range(2, 14), (0, 1, 2, 2, 3, 3, 3, 3, 2, 2, 1, 0)))
KEY = (7, 8)

PALETTES = {
    "stone": {
        "body": "minecraft:stone_bricks", "core": "minecraft:cobblestone", "pier": "minecraft:stone_bricks",
        "stair": "minecraft:stone_brick_stairs", "slab": "minecraft:stone_brick_slab",
        "key": "minecraft:chiseled_stone_bricks", "wall": "minecraft:stone_brick_wall",
        "kerb": "minecraft:stone_bricks", "road": "minecraft:cobblestone",
        "nose": "minecraft:cobblestone", "nose_cap": "minecraft:cobblestone_stairs", "post": "minecraft:stone_bricks",
        "crumble": "minecraft:infested_stone_bricks", "crumble_road": "minecraft:infested_cobblestone",
    },
    "sandstone": {
        "body": "minecraft:smooth_sandstone", "core": "minecraft:sandstone", "pier": "minecraft:smooth_sandstone",
        "stair": "minecraft:smooth_sandstone_stairs", "slab": "minecraft:smooth_sandstone_slab",
        "key": "minecraft:chiseled_sandstone", "wall": "minecraft:sandstone_wall",
        "kerb": "minecraft:cut_sandstone", "road": "minecraft:smooth_sandstone",
        "nose": "minecraft:sandstone", "nose_cap": "minecraft:sandstone_stairs", "post": "minecraft:cut_sandstone",
        "crumble": None, "crumble_road": None,
    },
}

AIR = "minecraft:air"
LANTERN = "minecraft:lantern"
VINE = "minecraft:vine"


class Build:
    def __init__(self, pal: dict[str, str]):
        self.pal = pal
        self.cells: dict[tuple[int, int, int], tuple[str, dict[str, str]]] = {}

    def put(self, x: int, y: int, z: int, role_or_name: str, **props: str) -> None:
        name = self.pal.get(role_or_name, role_or_name)
        self.cells[(x, y, z)] = (name, dict(props))

    def name(self, x: int, y: int, z: int) -> str | None:
        c = self.cells.get((x, y, z))
        return c[0] if c else None

    def drop(self, x: int, y: int, z: int) -> None:
        self.cells.pop((x, y, z), None)

    def stair(self, x, y, z, facing, half="bottom", role="stair"):
        self.put(x, y, z, role, facing=facing, half=half, shape="straight", waterlogged="false")

    def slab_top(self, x, y, z):
        self.put(x, y, z, "slab", type="top", waterlogged="false")

    def lantern(self, x, y, z, hanging: bool):
        self.put(x, y, z, LANTERN, hanging=str(hanging).lower(), waterlogged="false")

    # -- parts --------------------------------------------------------------------------------------------------
    def pier(self, x: int, up_to: int) -> None:
        """A pier column across the deck's width: the pier layer at 0 (extended down by Abridged), body above."""
        for z in range(FACES[0], FACES[1] + 1):
            self.put(x, 0, z, "pier")
            for y in range(1, up_to + 1):
                self.put(x, y, z, "body" if z in FACES else "core")

    def nose(self, x: int) -> None:
        """Cutwaters: a rubble nose each side of the pier, rising to a buttress capped by a stair sloping out."""
        for z, facing in ((NOSES[0], "south"), (NOSES[1], "north")):
            self.put(x, 0, z, "nose")
            self.put(x, 1, z, "nose")
            self.stair(x, 2, z, facing, role="nose_cap")

    def arch(self, x: int, opening: int, deck: int, left: bool, right: bool, keystone: bool = False) -> None:
        """One column of an arch: open up to `opening`, its ring above, then body to under the deck.
        `left`/`right`: the next column toward the crown opens higher, so the ring here is a stair."""
        for z in range(FACES[0], FACES[1] + 1):
            for y in range(opening + 1, deck):
                face = z in FACES
                if y == opening + 1 and (left or right):
                    self.stair(x, y, z, "west" if left else "east", half="top")
                elif keystone and face and y == opening + 1:
                    self.put(x, y, z, "key")
                else:
                    self.put(x, y, z, "body" if face else "core")

    def deck(self, x: int, y: int, keystone: bool = False, drip: bool = True) -> None:
        for z in range(FACES[0], FACES[1] + 1):
            if z in FACES:
                self.put(x, y, z, "key" if keystone else "body")
            elif z in (ROAD.start, ROAD.stop - 1):
                self.put(x, y, z, "kerb")
            else:
                self.put(x, y, z, "road")
        if drip and not keystone:
            for z in NOSES:
                self.slab_top(x, y, z)

    def parapet(self, x: int, y: int) -> None:
        for z in FACES:
            self.put(x, y, z, "wall")

    def post(self, x: int, y: int) -> None:
        """A lantern post on the parapet line: a block, a wall post, the lantern."""
        for z in FACES:
            self.put(x, y, z, "post")
            self.put(x, y + 1, z, "wall")
            self.lantern(x, y + 2, z, hanging=False)

    def clear(self, x: int, y_from: int) -> None:
        """Air over the road, so a bank or a tree never blocks the way."""
        for z in ROAD:
            for y in range(y_from, TOP + 1):
                if (x, y, z) not in self.cells:
                    self.put(x, y, z, AIR)

    # -- finishing ----------------------------------------------------------------------------------------------
    def connect_walls(self, open_ends: tuple[str, ...] = ()) -> None:
        """Wall shapes as the game would make them: low to a wall or a full block beside, a post where it ends,
        turns or carries something. `open_ends` are sides at the template's edge where the parapet runs on."""
        solid = {self.pal[k] for k in ("body", "post", "kerb", "key", "pier", "core", "road")}
        walls = {self.pal["wall"]}
        dirs = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
        for (x, y, z), (name, props) in list(self.cells.items()):
            if name not in walls:
                continue
            sides = set()
            for d, (dx, dz) in dirs.items():
                nx, nz = x + dx, z + dz
                n = self.name(nx, y, nz)
                beyond = not (0 <= nx < SIZE[0])
                if n in walls or n in solid or (beyond and d in open_ends and self.name(x - dx, y, z) is not None):
                    sides.add(d)
            above = self.name(x, y + 1, z)
            straight = sides in ({"east", "west"}, {"north", "south"})
            up = above not in (None, AIR) or not straight
            for d in dirs:
                props[d] = "low" if d in sides else "none"
            props["up"] = str(up).lower()
            props["waterlogged"] = "false"

    def placed(self):
        return [((x, y, z), name, props) for (x, y, z), (name, props) in sorted(self.cells.items())]


# -- the templates ----------------------------------------------------------------------------------------------

def base(pal: dict[str, str]) -> Build:
    b = Build(pal)
    for x in range(SIZE[0]):
        if x in PIER:
            b.pier(x, DECK - 1)
            if x in NOSE_X:
                b.nose(x)
        else:
            o = ARCH[x]
            left = x < 8 and ARCH.get(x + 1, -1) > o and o + 1 < DECK
            right = x > 7 and ARCH.get(x - 1, -1) > o and o + 1 < DECK
            b.arch(x, o, DECK, left, right)
        b.deck(x, DECK, keystone=x in KEY)
        if x == POST_X:
            b.post(x, DECK + 1)
        else:
            b.parapet(x, DECK + 1)
        b.clear(x, DECK + 1)
    b.lantern(KEY[0], DECK - 1, 4, hanging=True)
    b.connect_walls(open_ends=("east",))
    return b


def ramp(x: int) -> int:
    """The edge's road layer: the span's height by the pier, three steps down to the bank."""
    return 4 if x >= 10 else 3 if x >= 8 else 2 if x >= 6 else 1


EDGE_ARCH = {9: 0, 10: 1, 11: 2, 12: 1, 13: 0}


def edge(pal: dict[str, str]) -> Build:
    b = Build(pal)
    for x in range(SIZE[0]):
        road = ramp(x)
        if x in PIER:
            b.pier(x, road - 1)
            if x in NOSE_X:
                b.nose(x)
        elif x in EDGE_ARCH:
            o = EDGE_ARCH[x]
            left = EDGE_ARCH.get(x + 1, -1) > o
            right = EDGE_ARCH.get(x - 1, -1) > o
            b.arch(x, o, road, left and not right, right and not left, keystone=x == 11)
        else:  # the abutment: solid to the bank, its foot extended to the ground
            b.pier(x, road - 1)
        b.deck(x, road)
        if road < ramp(x + 1) if x + 1 < SIZE[0] else False:
            for z in ROAD:
                b.stair(x, road + 1, z, "east")
        if x == 0:
            b.post(x, road + 1)
        else:
            b.parapet(x, road + 1)
        b.clear(x, road + 1)
    b.connect_walls(open_ends=("east",))
    return b


def collapsed(pal: dict[str, str]) -> Build:
    """The crown fallen into the river: a gap of four with crumbling lips and the parapet broken back from it."""
    b = base(pal)
    rng = random.Random("abridged:collapsed")
    for x in range(6, 10):
        for y in range(DECK - 1, TOP + 1):
            for z in range(SIZE[2]):
                b.drop(x, y, z)
    for x in (5, 10):
        for z in range(SIZE[2]):
            if b.name(x, DECK, z) in (pal["body"], pal["kerb"], pal["key"]):
                b.put(x, DECK, z, "crumble")
            elif b.name(x, DECK, z) == pal["road"]:
                b.put(x, DECK, z, "crumble_road")
            elif b.name(x, DECK, z) is not None and b.cells[(x, DECK, z)][1].get("type") == "top":
                b.drop(x, DECK, z)
            if rng.random() < 0.5:
                b.drop(x, DECK - 1, z) if b.name(x, DECK - 1, z) == pal["stair"] else None
    for x in (4, 5, 10, 11):
        for z in FACES:
            if rng.random() < 0.7:
                b.drop(x, DECK + 1, z)
    for x in (3, 12):
        for z in FACES:
            if b.name(x, DECK, z) == pal["body"]:
                b.put(x, DECK, z, "crumble")
    _vines(b, rng, 3)
    b.connect_walls(open_ends=("east",))
    return b


def weathered(pal: dict[str, str]) -> Build:
    """Standing but neglected: lanterns gone, a third of the parapet down, kerbs and road crumbling, vines."""
    b = base(pal)
    rng = random.Random("abridged:weathered")
    for pos, (name, _) in list(b.cells.items()):
        if name == LANTERN:
            b.drop(*pos)
    for x in range(SIZE[0]):
        for z in FACES:
            if b.name(x, DECK + 1, z) == pal["wall"] and rng.random() < 0.35:
                b.drop(x, DECK + 1, z)
        for z in range(SIZE[2]):
            n = b.name(x, DECK, z)
            if n in (pal["kerb"], pal["body"]) and rng.random() < 0.18:
                b.put(x, DECK, z, "crumble")
            elif n == pal["road"] and rng.random() < 0.12:
                b.put(x, DECK, z, "crumble_road")
    _vines(b, rng, 6)
    b.connect_walls(open_ends=("east",))
    return b


def _vines(b: Build, rng: random.Random, count: int) -> None:
    """Vines down the spandrels from under the drip course, never over a cutwater."""
    spots = [x for x in range(2, 14)]
    rng.shuffle(spots)
    for x in spots[:count]:
        z, side = rng.choice(((NOSES[0], "south"), (NOSES[1], "north")))
        length = rng.randint(1, 3)
        for y in range(DECK - 1, DECK - 1 - length, -1):
            if b.name(x, y, FACES[0] if side == "south" else FACES[1]) is None:
                break
            props = {d: "false" for d in ("north", "south", "east", "west", "up")}
            props[side] = "true"
            b.cells[(x, y, z)] = (VINE, props)


# -- the timber trestles (creek bridges) ---------------------------------------------------------------------------
# Oak, spruce, birch and jungle creek bridges were a slab deck on bare log posts. Now a trestle: a bent of two log
# posts every 8 blocks (extended to the creek bed by the configs), knee braces under the deck, a cap beam across, a
# plank deck framed by log edge beams, fence rails between log posts, lanterns staggered on the bents, and a gateway
# (two tall posts, a beam, a hung lantern) at each bank.

WOODS = {
    "oak/basic": "oak", "spruce": "spruce", "birch": "birch", "jungle": "jungle",
}
W_SIZE = (16, 7, 7)
W_DECK = 2
W_BENTS = (4, 12)
W_SIDES = (1, 5)
W_WALK = range(2, 5)


def _wood(w: str) -> dict[str, str]:
    m = f"minecraft:{w}"
    return {"log": f"{m}_log", "planks": f"{m}_planks", "fence": f"{m}_fence", "stairs": f"{m}_stairs",
            "slab": f"{m}_slab"}


def trestle(wood: str, is_edge: bool) -> Build:
    pal = _wood(wood)
    pal.update({k: pal["planks"] for k in ("body", "post", "kerb", "key", "pier", "core", "road")})
    pal["wall"] = pal["fence"]
    b = Build(pal)
    start = 3 if is_edge else 0
    log = lambda axis: {"axis": axis}
    for x in range(start, SIZE[0]):
        # deck: log edge beams, planks between
        for z in W_SIDES:
            b.put(x, W_DECK, z, "log", **log("x"))
        for z in W_WALK:
            b.put(x, W_DECK, z, "planks")
        for z in W_WALK:
            for y in range(W_DECK + 1, W_SIZE[1]):
                b.put(x, y, z, AIR)
    if is_edge:  # a step up from the bank onto the deck
        for z in W_WALK:
            b.stair(2, W_DECK, z, "east", role="stairs")
            for y in range(W_DECK + 1, W_SIZE[1]):
                b.put(2, y, z, AIR)
    for bx in W_BENTS:
        if is_edge and bx == W_BENTS[0]:
            continue  # the bank end rests on its terminal posts
        for z in W_SIDES:
            for y in range(0, W_DECK + 2):
                b.put(bx, y, z, "log", **log("y"))
            for dx, facing in ((-1, "east"), (1, "west")):
                if bx + dx >= start:
                    b.stair(bx + dx, W_DECK - 1, z, facing, half="top", role="stairs")
        for z in W_WALK:
            b.put(bx, W_DECK - 1, z, "log", **log("z"))
    # rails: fences on the edge beams, log posts at the bents (and the bank end), lanterns staggered
    for x in range(start, SIZE[0]):
        for z in W_SIDES:
            if (x, W_DECK + 1, z) not in b.cells:
                b.put(x, W_DECK + 1, z, "fence")
    if is_edge:  # a gateway at the bank: two tall posts, a beam across, a lantern hung under it
        top = W_SIZE[1] - 1
        for z in W_SIDES:
            for y in range(W_DECK + 1, top):
                b.put(start, y, z, "log", **log("y"))
        for z in range(W_SIDES[0], W_SIDES[1] + 1):
            b.put(start, top, z, "log", **log("z"))
        b.lantern(start, top - 1, 3, hanging=True)
    for x in range(start + 4 if is_edge else 0, SIZE[0], 4):  # rail posts every four
        if x in W_BENTS:
            continue
        for z in W_SIDES:
            b.put(x, W_DECK + 1, z, "log", **log("y"))
    if not is_edge:
        b.lantern(W_BENTS[0], W_DECK + 2, W_SIDES[0], hanging=False)
        b.lantern(W_BENTS[1], W_DECK + 2, W_SIDES[1], hanging=False)
    _connect_fences(b, pal["fence"])
    return b


def _connect_fences(b: Build, fence: str) -> None:
    dirs = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
    for (x, y, z), (name, props) in list(b.cells.items()):
        if name != fence:
            continue
        for d, (dx, dz) in dirs.items():
            n = b.name(x + dx, y, z + dz)
            edge = not (0 <= x + dx < SIZE[0]) and d in ("east",)
            props[d] = str(bool(edge or (n not in (None, AIR, LANTERN) and dz == 0))).lower()
        props["waterlogged"] = "false"


def templates() -> dict[str, bytes]:
    out = {}
    for kind, pal in PALETTES.items():
        builds = {"base": base(pal), "edge": edge(pal)}
        if pal["crumble"]:
            builds["base_decayed1"] = collapsed(pal)
            builds["base_decayed2"] = weathered(pal)
        for name, b in builds.items():
            if not pal["crumble"]:
                assert not any(n is None for n, _ in b.cells.values())
            out[f"{kind}/{name}.nbt"] = gzip.compress(dump(template(SIZE, b.placed())), compresslevel=6, mtime=0)
    for path, wood in WOODS.items():
        for name, is_edge in (("base", False), ("edge", True)):
            b = trestle(wood, is_edge)
            out[f"{path}/{name}.nbt"] = gzip.compress(dump(template(W_SIZE, b.placed())), compresslevel=6, mtime=0)
    return out


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--check", action="store_true", help="compare with the files on disk, write nothing")
    args = parser.parse_args()
    stale = 0
    for rel, data in templates().items():
        path = OUT / rel
        if args.check:
            same = path.exists() and gzip.decompress(path.read_bytes()) == gzip.decompress(data)
            if not same:
                stale += 1
                print(f"{path.relative_to(ROOT)}: out of date")
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        print(f"wrote {path.relative_to(ROOT)}")
    if args.check:
        print("bridge templates: " + ("up to date" if not stale else f"{stale} out of date"))
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main())
