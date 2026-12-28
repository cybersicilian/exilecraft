#!/usr/bin/env python3
"""Scenery blocks above their place's act, swapped in the templates that place them (#3115).

    python3 tools/structures/act_leaks.py [--run PACK_RUN] [--check]

Exile Core's structure rewrites swap blocks the ledger cuts, but nothing holds a kept block to the act of the place it
stands in, so an Act 0 desert ruin could hand out an Act 2 gold block and Create LTAB's cave rig five Act 1 drills.
Each entry below names templates and the block they should place instead, chosen to keep the look: honeycomb blocks
for the gold trim (same yellow, Act 0), andesite casing for the rig's drills (the rig stripped of its heads). The
templates are read from the pack's jars and written, changed only there, as data-pack overrides
(datapacks/exile-progression/data/NS/structure/...) through nbt_patch, which keeps every other tag as it was.
A swap marked to keep its properties (stairs keep their facing, half and shape) copies them onto the new block.
Where a whole piece is out of act, its template pool is overridden without it (POOL_DROPS: YUNG's jungle temples
pick Create trap rooms whenever Create is loaded, so an Act 0 temple would hold saws, cart assemblers, pistons and
cogwheels; #3218). Immersive Engineering's village houses are swapped house by house (ie_villages.py, #3311) and
written to datapacks/exile-world, where the world room fits keep their overrides: each is the jar's template, then the
swaps, then the template's room-fit edits (room_fits/world/*.json), so act_leaks.py and room_fit.py apply agree.
--check exits 1 when an override is missing or differs from what a run would write.
"""
from __future__ import annotations

import json
import os
import re
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from nbt_patch import Template, string  # noqa: E402
from ie_villages import HOUSES, Swap, swaps  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
DP = ROOT / "datapacks" / "exile-progression" / "data"
WORLD = ROOT / "datapacks" / "exile-world" / "data"
FITS = Path(__file__).resolve().parent / "room_fits" / "world"

# (jar prefix, template paths in the jar, block placed, block that replaces it[, keep its properties])
LEAKS = [
    ("AdditionalStructures-", ["data/additionalstructures/structure/" + n + ".nbt" for n in
                               ("sphinx", "pyramid_2", "desert_pillars_2", "villager_statue_1", "villager_statue_4",
                                "villager_statue_5")], "minecraft:gold_block", "minecraft:honeycomb_block"),
    ("trek-", ["data/trek/structure/overworld/common/small_desert_ruins.nbt"],
     "minecraft:gold_block", "minecraft:honeycomb_block"),
    ("create_ltab-", ["data/create_ltab/structure/cave_ruins/cave_ruin3.nbt",
                      "data/create_ltab/structures/cave_ruins/cave_ruin3.nbt"],
     "create:mechanical_drill", "create:andesite_casing"),
    # #3218: an End stone (purpur) and an overworld stair in a Nether-brick room of YUNG's fortresses
    ("YungsBetterNetherFortresses-", ["data/betterfortresses/structure/halls/room/quarters_sm.nbt"],
     "minecraft:purpur_stairs", "minecraft:nether_brick_stairs", True),
    ("YungsBetterNetherFortresses-", ["data/betterfortresses/structure/halls/room/quarters_sm.nbt"],
     "minecraft:stone_brick_stairs", "minecraft:nether_brick_stairs", True),
    # #3218: the dread mausoleum's dragonforge ice bricks (a dragon forge's late block) become its own dread stone
    ("IceAndFireCE-", ["data/iceandfire/structure/mausoleum/building.nbt"],
     "iceandfire:dragonforge_ice_brick", "iceandfire:dread_stone_bricks"),
    ("IceAndFireCE-", ["data/iceandfire/structure/mausoleum/building.nbt"],
     "iceandfire:dragonforge_ice_input", "iceandfire:dread_stone_bricks"),
]

# (jar prefix, template pool in the jar, location prefix of the elements to drop)
POOL_DROPS = [
    ("YungsBetterJungleTemples-", "data/betterjungletemples/worldgen/template_pool/floor_2_room.json",
     "betterjungletemples:mod_integration/create_"),
]


def jar(run: Path, prefix: str) -> Path:
    for side in ("server", "client"):
        for f in sorted((run / side / "mods").glob(prefix + "*.jar")):
            return f
    raise SystemExit(f"no {prefix}*.jar in {run}")


def patched(raw: bytes, old: str, new: str, keep_props: bool = False) -> tuple[bytes, int]:
    t = Template(raw)
    n = 0
    for i in t.find_states(old):
        t.set_state(i, new, t.state(i)[1] if keep_props else None)
        n += 1
    return t.pack(), n


def swapped(raw: bytes, rules: list[Swap]) -> bytes:
    """The template with every palette state a rule matches swapped (the first rule that matches wins)."""
    t = Template(raw)
    done: dict[int, Swap] = {}
    for i in range(len(t.palette())):
        name, props = t.state(i)
        rule = next((r for r in rules if r.old == name and r.when.items() <= props.items()), None)
        if rule is None:
            continue
        new_props = {k: props[k] for k in rule.keep if k in props} | rule.fixed
        t.set_state(i, rule.new, new_props or None)
        done[i] = rule
    for b in t.blocks():
        rule = done.get(b.get("state").value)  # type: ignore[union-attr,arg-type]
        nbt = b.get("nbt")
        if rule is None or nbt is None:
            continue
        if rule.nbt_id:
            nbt.value.put("id", string(rule.nbt_id))  # type: ignore[union-attr]
        else:
            b.drop("nbt")
    return t.pack()


def fit_edits() -> dict[str, list[dict]]:
    """Each world template's room-fit edits (room_fit.py's world fits), keyed by template id."""
    out: dict[str, list[dict]] = {}
    for f in sorted(FITS.glob("*.json")):
        for tid, fit in json.loads(f.read_text()).items():
            if not tid.startswith("_"):
                out.setdefault(tid, []).extend(fit.get("edits", []))
    return out


def fitted(raw: bytes, edits: list[dict]) -> bytes:
    if not edits:
        return raw
    t = Template(raw)
    for e in edits:
        if e.get("clear"):
            t.clear(tuple(e["pos"]))
        else:
            t.set_block(tuple(e["pos"]), e["block"], e.get("props") or None)
    return t.pack()


def dropped_pool(raw: bytes, prefix: str) -> tuple[bytes, int]:
    """The pool without the elements whose location starts with prefix (YUNG's pools carry // line comments)."""
    pool = json.loads(re.sub(r"^\s*//.*$", "", raw.decode("utf-8"), flags=re.M))
    keep = [e for e in pool["elements"] if not e["element"].get("location", "").startswith(prefix)]
    n = len(pool["elements"]) - len(keep)
    pool["elements"] = keep
    # The upstream processor list leaves with the provider. Keep the pool conditional too.
    owner = pool["name"].split(":")[0]
    pool.setdefault("neoforge:conditions", []).append({"type": "neoforge:mod_loaded", "modid": owner})
    return (json.dumps(pool, indent=2) + "\n").encode("utf-8"), n


def write_or_check(out: Path, data: bytes, check: bool, what: str) -> int:
    if check:
        if not out.exists() or out.read_bytes() != data:
            print(f"stale: {out.relative_to(ROOT)}")
            return 1
        return 0
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(data)
    print(f"{out.relative_to(ROOT)}: {what}")
    return 0


def main(argv: list[str]) -> int:
    run = Path(argv[argv.index("--run") + 1]) if "--run" in argv else ROOT / "pack-run"
    check = "--check" in argv
    bad = 0
    staged: dict[Path, bytes] = {}   # a template with several swaps takes them one after another
    for prefix, paths, old, new, *keep in LEAKS:
        z = zipfile.ZipFile(jar(run, prefix))
        for p in paths:
            out = DP / p[len("data/"):]
            staged[out], n = patched(staged.get(out) or z.read(p), old, new, bool(keep and keep[0]))
            if not check:
                print(f"{out.relative_to(ROOT)}: {old} -> {new} ({n} palette state(s))")
    for out, data in staged.items():
        bad |= write_or_check(out, data, check, "written")
    z = zipfile.ZipFile(jar(run, "ImmersiveEngineering-"))
    edits = fit_edits()
    for rel, house in HOUSES.items():
        data = fitted(swapped(z.read(f"data/immersiveengineering/structure/{rel}.nbt"), swaps(house)),
                      edits.get("immersiveengineering:" + rel, []))
        bad |= write_or_check(WORLD / "immersiveengineering" / "structure" / f"{rel}.nbt", data, check,
                              f"Act 0 swaps ({house.plank}, {house.stone}, {house.stump} stump)")
    for prefix, path, drop in POOL_DROPS:
        data, n = dropped_pool(zipfile.ZipFile(jar(run, prefix)).read(path), drop)
        bad |= write_or_check(DP / path[len("data/"):], data, check, f"{n} element(s) under {drop} dropped")
    return bad


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
