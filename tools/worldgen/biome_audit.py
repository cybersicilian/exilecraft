#!/usr/bin/env python3
"""Biome variety, measured on a world-map export (docs/worldmap.md, `/exile_wilderness worldmap`).

Counting registered biomes says little: a biome that holds a hundredth of a percent of the land is never seen. This
reads the export's biome and ring grids, weighs every sample by the ball area it stands for (docs/globe.md: a sample's
square shrinks by k = sin(r/R)/(r/R) toward the south pole), and reports, per ring and for the whole land:

- present: land biomes that hold any sample;
- effective: exp(Shannon entropy) of the land shares, the number of equally common biomes that would give the same
  variety (a ring that is 42% plains and 21% meadow scores about 6 whatever it lists);
- top: the commonest biome and its share;
- ghosts: biomes the ring data lists for that ring that hold under `ghost` of its land;
- patch: the area-weighted mean width of one connected run of a biome (blocks), the expansiveness guard;
- sea: the share of the ball that is sea or coast.

`--check` compares against tools/worldgen/biome_targets.json and exits 1 on a miss. Plain Python, no game.

    python3 tools/worldgen/biome_audit.py <world>/exile_worldmap/overworld.json [--check] [--json out.json]
"""
from __future__ import annotations

import argparse
import base64
import gzip
import json
import math
import struct
import sys
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RINGS = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness/rings/overworld.json"
TARGETS = Path(__file__).with_name("biome_targets.json")
VOID = 65535
SPHERE_R = 3189.0
POLE = 10019.0
# Sea and coast pass through every ring (RingBiomeSource Kind.PASS); caves are read at the surface only by accident.
WATER = ("ocean", "river", "beach", "shore", "boundary_sea", "seagrass_meadow", "tide_pool", "reef")
CAVE = ("cave/", "caves", "foxfire_hollows", "deep_dark", "underground")


def grid(data: str, fmt: str) -> tuple[int, ...]:
    raw = gzip.decompress(base64.b64decode(data))
    n = len(raw) // struct.calcsize(fmt)
    return struct.unpack(f"<{n}{fmt}", raw)


def kind(biome_id: str) -> str:
    if any(w in biome_id for w in CAVE):
        return "cave"
    if any(w in biome_id for w in WATER):
        return "water"
    return "land"


def ball_weight(x: float, z: float, sphere: float) -> float:
    r = math.hypot(x, z)
    return 1.0 if r == 0 else math.sin(r / sphere) / (r / sphere)


def shares_stats(area: Counter) -> dict:
    total = sum(area.values())
    if total <= 0:
        return {"present": 0, "effective": 0.0, "top": None, "top_share": 0.0}
    p = [a / total for a in area.values() if a > 0]
    entropy = -sum(x * math.log(x) for x in p)
    top, top_area = area.most_common(1)[0]
    return {"present": len(p), "effective": round(math.exp(entropy), 1), "top": top,
            "top_share": round(top_area / total, 3)}


def patches(g, size: int, land: set[int], weight) -> float:
    """Area-weighted mean width (sqrt of area) of one connected run of a land biome, 4-neighbours."""
    seen = bytearray(size * size)
    areas = []
    for s0 in range(size * size):
        b = g[s0]
        if seen[s0] or b not in land:
            continue
        stack, a = [s0], 0.0
        seen[s0] = 1
        while stack:
            s = stack.pop()
            a += weight[s]
            i, j = s % size, s // size
            for t, ok in ((s - 1, i > 0), (s + 1, i < size - 1), (s - size, j > 0), (s + size, j < size - 1)):
                if ok and not seen[t] and g[t] == b:
                    seen[t] = 1
                    stack.append(t)
        areas.append(a)
    total = sum(areas)
    return math.sqrt(sum(a * a for a in areas) / total) if total else 0.0


def ring_lists() -> dict[str, set[str]]:
    """Each ring's own land and mountain ids from the ring data (tags are skipped: the export has no tag table)."""
    if not RINGS.exists():
        return {}
    data = json.loads(RINGS.read_text())
    return {r["name"]: {b for b in r.get("land", []) + r.get("mountain", []) if not b.startswith("#")}
            for r in data.get("rings", [])}


def sea_shares() -> dict[str, str]:
    """Each sea biome that shares another's slot, and that other (`slot_sharing.like`): no ring lists it as land."""
    data = json.loads(RINGS.read_text()) if RINGS.exists() else {}
    return {b: host for b, host in data.get("slot_sharing", {}).get("like", {}).items() if kind(b) == "water"}


def audit(export: dict, ghost: float) -> dict:
    biomes = [b["id"] for b in export["biomes"]]
    kinds = [kind(b) for b in biomes]
    size, step, origin = export["size"], export["step"], export["origin"]
    sea = export.get("sea", {})
    sphere = sea.get("sphere", SPHERE_R)
    pole = sea.get("pole", POLE)
    names = [r["name"] for r in export["rings"]]
    g = grid(export["grids"]["biome"], "H")
    rg = grid(export["grids"]["ring"], "B") if "ring" in export["grids"] else None
    weight = [0.0] * (size * size)
    ball = water = 0.0
    land_all: Counter = Counter()
    sea_all: Counter = Counter()
    by_ring: dict[int, Counter] = defaultdict(Counter)
    for j in range(size):
        z = origin + j * step
        for i in range(size):
            s = j * size + i
            b = g[s]
            x = origin + i * step
            if b == VOID or math.hypot(x, z) > pole:
                continue
            w = ball_weight(x, z, sphere) * step * step
            weight[s] = w
            ball += w
            if kinds[b] == "water":
                water += w
                sea_all[biomes[b]] += w
            elif kinds[b] == "land":
                land_all[biomes[b]] += w
                if rg is not None:
                    by_ring[rg[s]][biomes[b]] += w
    land_ids = {i for i, k in enumerate(kinds) if k == "land"}
    listed = ring_lists()
    rings = []
    for k, name in enumerate(names):
        area = by_ring.get(k, Counter())
        total = sum(area.values())
        row = {"ring": name, "land_mkm2": round(total / 1e6, 2), **shares_stats(area)}
        own = listed.get(name, set())
        row["ghosts"] = sorted(b for b in own if total == 0 or area.get(b, 0) / total < ghost)
        rings.append(row)
    return {
        "seed": export.get("seed"), "made": export.get("made"), "version": export.get("version"),
        "ball_mkm2": round(ball / 1e6, 1), "sea_share": round(water / ball, 3) if ball else 0,
        "land": shares_stats(land_all), "patch_width": round(patches(g, size, land_ids, weight)),
        "rings": rings,
        "sea": [{"biome": b, "host": host, "mkm2": round(sea_all[b] / 1e6, 2),
                 "ghost": sea_all[b] <= ghost * (sea_all[b] + sea_all[host])} for b, host in sorted(sea_shares().items())],
        "commonest": [[b, round(a / sum(land_all.values()), 4)] for b, a in land_all.most_common(15)],
    }


def check(report: dict, targets: dict) -> list[str]:
    misses = []
    rings = {r["ring"]: r for r in report["rings"]}
    for name, t in targets.get("rings", {}).items():
        r = rings.get(name)
        if r is None:
            misses.append(f"{name}: not in the export")
            continue
        if r["effective"] < t.get("effective", 0):
            misses.append(f"{name}: effective {r['effective']} < {t['effective']}")
        if r["top_share"] > t.get("top_share", 1):
            misses.append(f"{name}: {r['top']} holds {r['top_share']:.0%} > {t['top_share']:.0%}")
        if t.get("no_ghosts") and r["ghosts"]:
            misses.append(f"{name}: ghosts {', '.join(r['ghosts'])}")
    misses += [f"sea: ghost {r['biome']} (shares {r['host']})" for r in report["sea"] if r["ghost"]]
    if report["patch_width"] < targets.get("patch_width_min", 0):
        misses.append(f"patch width {report['patch_width']} < {targets['patch_width_min']}")
    lo, hi = targets.get("sea_share", [0, 1])
    if not lo <= report["sea_share"] <= hi:
        misses.append(f"sea share {report['sea_share']:.0%} outside {lo:.0%} to {hi:.0%}")
    return misses


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("export", type=Path)
    ap.add_argument("--check", action="store_true", help="exit 1 when a target in biome_targets.json is missed")
    ap.add_argument("--json", type=Path, help="write the report here")
    args = ap.parse_args()
    targets = json.loads(TARGETS.read_text()) if TARGETS.exists() else {}
    report = audit(json.loads(args.export.read_text()), targets.get("ghost_share", 0.0025))
    print(f"seed {report['seed']}  made {report['made']}  ball {report['ball_mkm2']}M blocks²  "
          f"sea and coast {report['sea_share']:.0%}  patch width {report['patch_width']} blocks")
    land = report["land"]
    print(f"{'all land':<10} present {land['present']:>3}  effective {land['effective']:>5}  "
          f"top {land['top']} {land['top_share']:.0%}")
    for r in report["rings"]:
        print(f"{r['ring']:<10} present {r['present']:>3}  effective {r['effective']:>5}  "
              f"top {r['top']} {r['top_share']:.0%}  land {r['land_mkm2']}M  ghosts {len(r['ghosts'])}"
              + (f": {', '.join(r['ghosts'])}" if r["ghosts"] else ""))
    for r in report["sea"]:
        print(f"sea        {r['biome']} (shares {r['host']})  {r['mkm2']}M" + ("  ghost" if r["ghost"] else ""))
    if args.json:
        args.json.write_text(json.dumps(report, indent=1))
    if args.check:
        misses = check(report, targets)
        for m in misses:
            print("MISS", m)
        return 1 if misses else 0
    return 0


if __name__ == "__main__":
    sys.exit(main())
