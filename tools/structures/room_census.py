"""What room each enclosed room of a structure template reads as, by the pack's room rules (#3198, docs/rooms.md).

A rough Python twin of the game's room judging, for looking over blueprints without a client: Exile Core's flood fill
(`RoomScan`: open cells fill, doors, glass and walls bound, an escape past the template's box is outdoors), the furniture
table (`exile/furniture/*.json`), the structure rewrites a placed piece goes through (vanilla stations become the pack's,
`structure_rewrites/stations.json`, docs/structure-rewrites.md) and Exile Commons' room rules: the code-weighed types
ported from `RoomTypeRules` and the data types from `room_types.json`. Light, climate and animals are guessed (a light
source in the room makes it lit; no cold, no animals), so treat a verdict on those as a hint.

    python3 -I tools/structures/room_census.py PATH...            # rooms of each .nbt (or every .nbt under a folder)
    python3 -I tools/structures/room_census.py --jars pack-run/client/mods [--only NS:] [--rooms-only] [--json OUT]
                                                    # every template that spawns in the world (the pack's override where
                                                    # it ships one, else the mod jar's own)
    python3 -I tools/structures/room_census.py --blueprints STYLE [--only ID] [--last]
                                                    # a Command style's buildings stage by stage (each stage laid over
                                                    # the ones before), with each blueprint's tags and trades
    add --json OUT to write the rooms as JSON

Each room prints its bounds (template-local, inclusive), volume, its type and runner-up with scores, and what it holds.
"""
from __future__ import annotations

import argparse
import glob
import json
import os
import re
import zipfile
import sys
from collections import Counter, deque
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from templates import blocks_of, read_nbt  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
BLUEPRINTS = ROOT / "datapacks/exile-world/data/exile_command"
CATALOG = ROOT / "mods/exile-commons/src/main/resources/data/exile_commons/exile/room_types.json"
MAX_VOLUME, MIN_VOLUME = 4096, 24

# What a vanilla work block becomes when the piece is placed (structure_rewrites/stations.json, single-block fallbacks).
REWRITE = {
    "minecraft:crafting_table": "exile_core:oak_crafting_stump", "minecraft:furnace": "farmersdelight:stove",
    "minecraft:blast_furnace": "exile_core:blast_furnace", "minecraft:smoker": "smoker:smoking_station",
    "minecraft:brewing_stand": "exile_core:alchemy_bench", "minecraft:anvil": "tconstruct:tinkers_anvil",
    "minecraft:chipped_anvil": "tconstruct:tinkers_anvil", "minecraft:damaged_anvil": "tconstruct:tinkers_anvil",
    "minecraft:smithing_table": "tconstruct:tinkers_anvil", "minecraft:grindstone": "exile_core:crank_stone_saw",
    "minecraft:fletching_table": "exile_core:arrow_rack", "minecraft:stonecutter": "chipped:mason_table",
    "minecraft:loom": "chipped:loom_table", "minecraft:cartography_table": "handcrafted:oak_desk",
    "minecraft:enchanting_table": "exile_core:arcana_bench", "minecraft:cauldron": "exile_core:cauldron",
    "minecraft:water_cauldron": "exile_core:cauldron", "minecraft:lava_cauldron": "exile_core:cauldron",
}
SMITHY_NEAR = ("anvil", "grindstone", "smithing_table", "lava")
# Cells the fill passes: no collision box (Java asks the block; here by name). Anything else unlisted is a wall.
OPEN_EXACT = {"air", "cave_air", "void_air", "lever", "rail", "powered_rail", "detector_rail", "activator_rail", "vine",
              "ladder", "short_grass", "tall_grass", "fern", "large_fern", "tripwire", "cobweb", "redstone_wire",
              "dead_bush", "snow", "seagrass", "tall_seagrass", "kelp", "kelp_plant", "wheat", "carrots", "potatoes",
              "beetroots", "sugar_cane", "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy",
              "cornflower", "lily_of_the_valley", "wither_rose", "sunflower", "lilac", "rose_bush", "peony", "torchflower",
              "pink_petals", "glow_lichen", "string", "light", "structure_void", "nether_portal", "water", "lava"}
OPEN_ENDS = ("_button", "_pressure_plate", "_sign", "_banner", "_sapling", "_tulip", "_carpet", "_vines", "_roots",
             "_sprouts", "_fungus", "_mushroom", "_crop", "_coral_fan", "_coral", "_stem")
PARTIAL = ("_pane", "_slab", "_stairs", "_fence", "_bars", "_button", "_carpet", "_rail", "_sign", "_lantern",
           "_candle", "_torch", "_pot", "_rod", "_chain", "_plate", "_ladder", "_banner", "_shelf", "_table", "_chair")
LIGHT_ENDS = ("torch", "lantern", "candle", "campfire", "chandelier", "end_rod")
LIGHT_SOLID = ("sea_lantern", "jack_o_lantern")
CROP_WORDS = ("wheat", "carrots", "potatoes", "beetroots", "farmland", "_crop", "melon_stem", "pumpkin_stem")
HIVE_WORDS = ("beehive", "bee_nest", "apiary")


def _furniture():
    exact, wild, hints = {}, [], {}
    for f in sorted(glob.glob(str(ROOT / "mods/*/src/main/resources/data/*/exile/furniture/*.json"))):
        for key, row in json.load(open(f)).items():
            if not isinstance(row, dict) or "category" not in row:
                continue
            if key.endswith(":*"):
                wild.append((key[:-1], row))
            else:
                exact[key.split("[")[0]] = row
    return exact, wild


EXACT, WILD = _furniture()
TAG_GUESS = (("#minecraft:beds", lambda n: n.endswith("_bed")), ("#c:bookshelves", lambda n: "bookshelf" in n),
             ("#minecraft:banners", lambda n: n.endswith("_banner")), ("#minecraft:candles", lambda n: n.endswith("candle")),
             ("#c:barrels/wooden", lambda n: n == "minecraft:barrel"), ("#minecraft:wool_carpets", lambda n: n.endswith("_carpet")))


MODS = ROOT / "pack-run/client/mods"
_TAGS: dict | None = None


def block_tags() -> dict:
    """Every block tag the pack's jars (and the pack's own sources) define, flattened: tag -> block ids. Cached."""
    global _TAGS
    if _TAGS is not None:
        return _TAGS
    import pickle
    import tempfile
    cache = Path(tempfile.gettempdir()) / "exile_room_census_tags.pkl"
    jars = sorted(glob.glob(str(MODS / "*.jar")))
    vanilla = Path("~/.gradle/caches/fabric-loom/1.21.1/minecraft-extracted_server.jar").expanduser()
    if vanilla.exists():
        jars.append(str(vanilla))  # vanilla's own tags (#minecraft:wooden_stairs and the rest)
    stamp = (len(jars), max((os.path.getmtime(j) for j in jars), default=0))
    if cache.exists():
        got = pickle.load(open(cache, "rb"))
        if got.get("stamp") == stamp:
            _TAGS = got["tags"]
            return _TAGS
    raw_tags: dict[str, list] = {}
    rx = re.compile(r"^data/([^/]+)/tags/blocks?/(.+)\.json$")

    def add(ns, path, data):
        try:
            vals = json.loads(data).get("values", [])
        except ValueError:
            return
        raw_tags.setdefault(f"#{ns}:{path}", []).extend(v if isinstance(v, str) else v.get("id", "") for v in vals)

    for jar in jars:
        try:
            with zipfile.ZipFile(jar) as z:
                for e in z.namelist():
                    m = rx.match(e)
                    if m:
                        add(m.group(1), m.group(2), z.read(e))
        except (zipfile.BadZipFile, OSError):
            continue
    for f in glob.glob(str(ROOT / "mods/*/src/main/resources/data/*/tags/block/**/*.json"), recursive=True):
        m = re.search(r"data/([^/]+)/tags/block/(.+)\.json$", f)
        add(m.group(1), m.group(2), open(f).read())
    flat: dict[str, set] = {}

    def resolve(tag, seen=()):
        if tag in flat:
            return flat[tag]
        out = set()
        for v in raw_tags.get(tag, []):
            if v.startswith("#"):
                if v not in seen:
                    out |= resolve(v, seen + (tag,))
            else:
                out.add(v)
        flat[tag] = out
        return out

    for t in raw_tags:
        resolve(t)
    pickle.dump({"stamp": stamp, "tags": flat}, open(cache, "wb"))
    _TAGS = flat
    return flat


TAG_ROWS = [(k, row) for k, row in EXACT.items() if k.startswith("#")]


def furniture(name: str):
    if name in EXACT:
        return EXACT[name]
    if TAG_ROWS:
        tags = block_tags()
        for tag, row in TAG_ROWS:
            if name in tags.get(tag, ()):
                return row
    for tag, test in TAG_GUESS:
        if tag in EXACT and test(name):
            return EXACT[tag]
    for prefix, row in WILD:
        if name.startswith(prefix) and row["category"] not in ("decor", "decoration"):
            return row
    return None


def _tag_ids(path):
    out = set()
    for v in json.load(open(path))["values"]:
        out.add(v if isinstance(v, str) else v["id"])
    return out


TAGS = ROOT / "mods/exile-core/src/main/resources/data/exile_core/tags/block"
WORK_TAG = _tag_ids(TAGS / "work_blocks.json")


def _fixture_words() -> set[str]:
    """Work fixtures the room catalogue names. A template stores no block data for a fixture placed by hand (or by
    room_fit.py), though the game gives it its block entity when the piece is placed; these count as work blocks."""
    cat = json.load(open(ROOT / "mods/exile-commons/src/main/resources/data/exile_commons/exile/room_types.json"))
    words: set[str] = set()
    for k, e in cat.items():
        if k.startswith("_"):
            continue
        for g in e.get("requires", []):
            words.update(g.get("work", []))
        words.update(e.get("weights", {}).get("work", {}))
    return words


FIXTURE_WORDS = _fixture_words()
WORKROOM = {Path(f).stem: _tag_ids(f) for f in glob.glob(str(TAGS / "workroom/*.json"))}


def kind(name: str) -> str:
    path = name.split(":")[-1]
    if path.endswith(("_door", "trapdoor", "fence_gate")):
        return "DOOR"
    # LevelBlockGrid checks glazing before furniture. A pane marked as window furniture still seals the room.
    row = furniture(name)
    if "glass" in path and (row and row["category"] == "window"
                            or row is None and not any(f in name for f in FIXTURE_WORDS)):
        return "WINDOW"
    if path.endswith(("_stairs", "_slab")):
        return "WALL"  # LevelBlockGrid: stairs and slabs are walls and roofs, seats or not (counted from the shell)
    # LevelBlockGrid: a light that isn't a full block is a light the fill walks through, furniture or not
    if path.endswith(LIGHT_ENDS) and path not in LIGHT_SOLID and not (row and row["category"] in ("decor", "decoration")):
        return "LIGHT"
    if row is not None:
        # LevelBlockGrid: a full block of decor (a Chipped variant, a timber frame) is wall; guessed by its shape name
        if row["category"] in ("decor", "decoration") and not path.endswith(PARTIAL):
            return "WALL"
        return "OPEN"
    if path.endswith(LIGHT_ENDS) and path not in LIGHT_SOLID:
        return "LIGHT"
    if path in OPEN_EXACT or path.endswith(OPEN_ENDS):
        return "OPEN"
    return "WALL"


LEDGER = json.load(open(ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/structure_rewrites/ledger.json"))["swaps"]


def rewrite(at: dict) -> dict:
    out = dict(at)
    for p, (n, props, nbt) in at.items():
        if n in LEDGER and n not in REWRITE:
            out[p] = (LEDGER[n], props, nbt)  # the ledger's swaps (a later-act block for its act-0 twin)
            continue
        if n not in REWRITE:
            continue
        to = REWRITE[n]
        if n == "minecraft:furnace" and any(any(w in at.get((p[0] + dx, p[1] + dy, p[2] + dz), ("",))[0] for w in SMITHY_NEAR)
                                            for dx in range(-4, 5) for dy in (-1, 0, 1) for dz in range(-4, 5)):
            to = "exile_core:blast_furnace"
        out[p] = (to, props, True)
    return out


def raw(path: str) -> bytes:
    """A template's bytes: a file, or ``JAR!entry`` inside a mod jar."""
    if "!" in path:
        jar, entry = path.split("!", 1)
        with zipfile.ZipFile(jar) as z:
            return z.read(entry)
    return open(path, "rb").read()


TEMPLATE_ENTRY = re.compile(r"^data/([^/]+)/structures?/(.+)\.nbt$")
OVERRIDES = ROOT / "datapacks"


def override_of(ns: str, rel: str) -> str | None:
    """The pack's own copy of a mod's template (a data pack override), if it ships one: that copy is what spawns."""
    for pack in sorted(OVERRIDES.glob("*/data")):
        for folder in ("structure", "structures"):
            f = pack / ns / folder / f"{rel}.nbt"
            if f.exists():
                return str(f)
    return None


def jar_templates(mods: str):
    """Every structure template in a mods folder, as (ns:path, readable path): the pack's override where it has one."""
    for jar in sorted(glob.glob(os.path.join(mods, "*.jar"))):
        try:
            z = zipfile.ZipFile(jar)
        except (zipfile.BadZipFile, OSError):
            continue
        with z:
            found: dict[str, str] = {}
            for name in z.namelist():
                m = TEMPLATE_ENTRY.match(name)
                # A jar that ships both structure/ and structures/ (explorify) is listed once, by the folder 1.21 loads.
                if m and (f"{m.group(1)}:{m.group(2)}" not in found or "/structure/" in name):
                    found[f"{m.group(1)}:{m.group(2)}"] = name
            for tid, name in found.items():
                ns, rel = tid.split(":", 1)
                yield tid, override_of(ns, rel) or f"{jar}!{name}"


def load(*paths: str) -> tuple[tuple, dict]:
    """A template's blocks; several paths are a Command building's stages, each laid over the last."""
    at, size = {}, None
    for path in paths:
        root = read_nbt(raw(path))
        has_nbt = {tuple(b["pos"]) for b in root.get("blocks") or [] if b.get("nbt")}
        for x, y, z, n, p in blocks_of(root):
            if n != "minecraft:structure_void":
                at[(x, y, z)] = (n, p, (x, y, z) in has_nbt)
        size = tuple(max(a, b) for a, b in zip(size, root["size"])) if size else tuple(root["size"])  # stages overlap
    return size, rewrite(at)


def rooms(size, at):
    sx, sy, sz = size
    seen_all, out = set(), []

    def cell(p):
        if p[1] < 0 and 0 <= p[0] < sx and 0 <= p[2] < sz:
            return "WALL"  # below the template is the ground it stands on (a pot sunk into the floor is not a leak)
        if not (0 <= p[0] < sx and 0 <= p[1] < sy and 0 <= p[2] < sz):
            return "OUT"
        b = at.get(p)
        return "OPEN" if b is None else kind(b[0])  # a cell the template leaves out is the cleared site's air

    def walled(p):
        return sum(cell((p[0] + dx, p[1], p[2] + dz)) == "WALL" for dx in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dz)

    def floor_hole(p, n):  # RoomScan.floorHole: HOLE_RING 5, HOLE_STEP 3
        a, b = walled(p), walled(n)
        return max(a, b) >= 5 and abs(a - b) >= 3

    for start in ((x, y, z) for x in range(sx) for y in range(sy) for z in range(sz)):
        if start in seen_all or cell(start) not in ("OPEN", "LIGHT"):
            continue
        seen, q, escaped = {start}, deque([start]), False
        doors, windows, shell = set(), set(), set()
        while q:
            p = q.popleft()
            for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                n = (p[0] + d[0], p[1] + d[1], p[2] + d[2])
                if n in seen:
                    continue
                k = cell(n)
                if k in ("OUT", "VOID"):
                    escaped = True
                elif k in ("OPEN", "LIGHT") and d[1] != 0 and floor_hole(p, n):
                    doors.add(n)  # RoomScan.floorHole: a ladder hole or stairwell; the next storey is its own room
                elif k in ("OPEN", "LIGHT"):
                    seen.add(n)
                    q.append(n)
                elif k == "DOOR":
                    doors.add(n)
                elif k == "WINDOW":
                    windows.add(n)
                elif d[1] == 0 or furniture(at.get(n, ("",))[0]) is None:
                    shell.add(n)  # RoomScan: shell furniture counts only beside the room (a stair roof is no seats)
            if len(seen) > MAX_VOLUME:
                escaped = True
                break
        seen_all |= seen
        if not escaped and len(seen) >= MIN_VOLUME:
            out.append(summary(seen, doors, windows, shell, at))
    return out


def summary(cells, doors, windows, shell, at):
    furn, hints, work, traits, mats = Counter(), Counter(), set(), Counter(), Counter()
    lights = crops = 0
    for p in list(cells) + list(shell):
        b = at.get(p)
        if not b:
            continue
        name, props, nbt = b
        row = furniture(name)
        if row and row["category"] == "seat" and p not in cells and (p[0], p[1] + 1, p[2]) not in cells:
            row = None  # RoomScan: a seat in the shell needs the room over it (a stair roof is no bench)
        if row and props.get("part") != "foot" and props.get("half") != "upper":  # LevelBlockGrid counts a bed once
            furn[row["category"]] += 1
            hints[row.get("room", "any")] += 1
        if (nbt or name in WORK_TAG or any(f in name for f in FIXTURE_WORDS)) and not name.endswith("_bed"):
            work.add(name)
        for fam, ids in WORKROOM.items():
            if name in ids:
                traits["workroom/" + fam] += 1
        if any(w in name for w in HIVE_WORDS):
            traits["hive"] += 1
        if p in cells and (kind(name) == "LIGHT" or name.split(":")[-1] in LIGHT_SOLID or "lamp" in name):
            lights += 1
        if any(w in name for w in CROP_WORDS):
            crops += 1
        if p in shell:
            mats[name.split(":")[-1]] += 1
    for p in doors:
        if p in at:  # a floor hole is an opening of air, no material
            mats[at[p][0].split(":")[-1]] += 1
    xs, ys, zs = zip(*cells)
    return {"bounds": [min(xs), min(ys), min(zs), max(xs), max(ys), max(zs)], "volume": len(cells), "furniture": dict(furn),
            "hints": dict(hints), "work": sorted(work), "traits": dict(traits), "materials": dict(mats),
            "light": 12 if lights else 0, "windows": len(windows), "doors": len(doors), "crops": crops}


from room_rules import classify  # noqa: E402  (the rules, ported)


def judge(*paths: str) -> list[dict]:
    size, at = load(*paths)
    out = []
    for r in rooms(size, at):
        ranked = classify(r)
        r["type"], r["score"] = ranked[0] if ranked[0][1] > 0 else ("unknown", 0)
        r["second"] = ranked[1][0] if ranked[1][1] > 0 else "unknown"
        r["second_score"] = ranked[1][1]
        out.append(r)
    return out


def show(path: str, rs: list[dict], label: str = "") -> None:
    print(f"== {label or path}  ({len(rs)} rooms)")
    for r in rs:
        held = ", ".join(f"{k} {v}" for k, v in sorted(r["furniture"].items()) if k not in ("decor", "decoration", "lamp"))
        work = ", ".join(w.split(":")[-1] for w in r["work"] if furniture(w) is None)
        print(f"  {r['type']:14} {r['score']:5.1f}  (then {r['second']} {r['second_score']:.1f})  vol {r['volume']:4}  "
              f"at {r['bounds']}  [{held}]" + (f"  work: {work}" if work else ""))


def _stage_files(v: dict) -> list[str]:
    """A variant's stage files that exist, in stage order."""
    out = []
    for s in sorted(v.get("stages", []), key=lambda s: s["stage"]):
        ns, rel = s["structure"].split(":")
        path = str(ROOT / "datapacks/exile-world/data" / ns / "structure" / (rel + ".nbt"))
        if os.path.exists(path):
            out.append((s, path))
    return out


def _parent_files(bps: dict, bp: dict, variant: str, seen: tuple = ()) -> list[str]:
    """A sub-building's ground (#3216): its parent's finished variant, itself laid over its own parent, same origin."""
    parent = bps.get(bp.get("sub_of"))
    if parent is None or parent["id"] in seen:
        return []
    v = next((v for v in parent.get("variants", []) if v.get("variant") == variant), None)
    if v is None:
        return []
    return _parent_files(bps, parent, variant, seen + (bp["id"],)) + [p for _, p in _stage_files(v)]


def blueprint_paths(style: str, only: str | None = None):
    """Each stage of each variant, with the stage files up to it (a Command building is built stage over stage). A
    sub-building (Millenaire's, ``sub_of``) is judged laid over its parent's finished building, as it stands."""
    bps = {}
    for f in sorted(glob.glob(str(BLUEPRINTS / "command_blueprints" / style / "*.json"))):
        bp = json.load(open(f))
        bps[bp["id"]] = bp
    for bp in bps.values():
        if only and bp["id"] != only:
            continue
        for v in bp.get("variants", []):
            done = _parent_files(bps, bp, v.get("variant"))
            for s, path in _stage_files(v):
                done.append(path)
                yield bp, s, list(done)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("paths", nargs="*")
    ap.add_argument("--blueprints")
    ap.add_argument("--only", help="one blueprint id; with --jars, a template id prefix such as yungs_better_mineshafts:")
    ap.add_argument("--last", action="store_true", help="only each variant's finished building (its last stage)")
    ap.add_argument("--jars", help="a mods folder: every template in its jars (the pack's override where it ships one)")
    ap.add_argument("--rooms-only", action="store_true", help="with --jars, print only templates holding a room")
    ap.add_argument("--json")
    a = ap.parse_args()
    report = {}
    if a.blueprints:
        for bp, stage, paths in blueprint_paths(a.blueprints, a.only):
            if a.last and stage["stage"] != max(s["stage"] for v in bp["variants"] for s in v["stages"]
                                                if s["structure"].split("/")[-1][0] == paths[-1].split("/")[-1][0]):
                continue
            path = paths[-1]
            rs = judge(*paths)
            label = f"{bp['id']} ({os.path.basename(path)[0]}) [{bp.get('category')}; tags {','.join(bp.get('tags', []))}; trades {','.join(bp.get('trades', []))}] stage {stage['stage']} act {stage.get('act')}  {os.path.relpath(path, ROOT)}"
            show(path, rs, label)
            report[os.path.relpath(path, ROOT)] = {"blueprint": bp["id"], "tags": bp.get("tags", []), "rooms": rs}
    if a.jars:
        for tid, path in jar_templates(a.jars):
            if a.only and not tid.startswith(a.only):
                continue
            try:
                rs = judge(path)
            except Exception as e:  # an unreadable or odd template is reported, not fatal
                print(f"!! {tid}: {e}")
                continue
            if rs or not a.rooms_only:
                show(path, rs, f"{tid}  {os.path.basename(path.split('!')[0])}")
            report[tid] = {"path": path, "rooms": rs}
    for p in a.paths:
        files = sorted(glob.glob(os.path.join(p, "**/*.nbt"), recursive=True)) if os.path.isdir(p) else [p]
        for f in files:
            rs = judge(f)
            show(f, rs)
            report[f] = {"rooms": rs}
    if a.json:
        json.dump(report, open(a.json, "w"), indent=1)


if __name__ == "__main__":
    main()
