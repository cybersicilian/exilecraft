#!/usr/bin/env python3
"""Walk alchemy ingredients across every brew map and flag the ones that trivialise a brew (#3116).

    python3 tools/pack-audit/alchemy_walks.py FILE...      (ingredient files to check, e.g. the biter parts)

For each ingredient in FILE, its fully ground path is walked from the centre of every map (all bases share one plane;
depth is the reagents' job, so only the plan counts). It reports the nodes its end lands on in one use, any curdle a
leg crosses, the roster ingredients that end at the same place, and **shortcuts**: nodes it reaches in one use that no
other non-reagent ingredient reaches in fewer than two. A file's ``_targets`` (``{key: "base/node"}``, or a list whose
first is its own node and the rest shortcuts kept on purpose) names each ingredient's node, whose shortcut is the point
of the ingredient and isn't flagged. Exit 1 when any ingredient
misses its target, crosses a curdle or has a shortcut.
"""
from __future__ import annotations

import glob
import itertools
import json
import math
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ROSTERS = ["mods/*/src/main/resources/data/*/exile/alchemy_ingredients/*.json", "datapacks/*/data/*/exile/alchemy_ingredients/*.json"]
MAPS = "mods/exile-core/src/main/resources/data/exile_core/exile/alchemy_maps/*.json"


def end(path: list[list[float]]) -> tuple[float, float]:
    return sum(l[0] for l in path), sum(l[1] for l in path)


def flat(path: list[list[float]]) -> bool:
    return not any(len(l) > 2 and l[2] for l in path)


def crosses(a, b, c, r) -> bool:
    dx, dy = b[0] - a[0], b[1] - a[1]
    u = max(0.0, min(1.0, ((c[0] - a[0]) * dx + (c[1] - a[1]) * dy) / max(dx * dx + dy * dy, 1e-9)))
    return math.hypot(a[0] + u * dx - c[0], a[1] + u * dy - c[1]) < r


def load(files: list[str]) -> dict[str, list]:
    out = {}
    for f in files:
        for k, v in json.load(open(f, encoding="utf-8")).get("ingredients", {}).items():
            out[k] = v["path"]
    return out


def main(argv: list[str]) -> int:
    if not argv:
        print(__doc__)
        return 2
    checked = [os.path.abspath(a) for a in argv]
    os.chdir(ROOT)
    mine = load(checked)
    targets = {}
    for f in checked:
        targets.update(json.load(open(f, encoding="utf-8")).get("_targets", {}))
    others = {k: end(p) for k, p in load([f for g in ROSTERS for f in glob.glob(g) if os.path.abspath(f) not in checked]).items() if flat(p)}
    maps = {m["base"]: m for m in (json.load(open(f, encoding="utf-8")) for f in glob.glob(MAPS))}
    ends = list(others.values())
    fewest_cache: dict[tuple[str, str], int] = {}

    def fewest(base: str, n: dict) -> int:
        key = (base, n["id"])
        if key not in fewest_cache:
            fewest_cache[key] = 9
            for k in (1, 2, 3):
                if any(math.hypot(sum(c[0] for c in combo) - n["x"], sum(c[1] for c in combo) - n["y"]) <= n["radius"]
                       for combo in itertools.combinations_with_replacement(ends, k)):
                    fewest_cache[key] = k
                    break
        return fewest_cache[key]

    bad = 0
    for k, path in mine.items():
        e = end(path)
        print(f"{k}: ends {e[0]:.2f}, {e[1]:.2f}")
        same = [o for o, oe in others.items() if math.hypot(oe[0] - e[0], oe[1] - e[1]) < 0.6]
        if same:
            print(f"  same end as {', '.join(sorted(same))}")
        meant = targets.get(k) or []
        meant = [meant] if isinstance(meant, str) else meant
        target = meant[0] if meant else None
        hit = target is None
        for base, m in sorted(maps.items()):
            for n in m["nodes"]:
                if math.hypot(n["x"] - e[0], n["y"] - e[1]) > n["radius"]:
                    continue
                if f"{base}/{n['id']}" in meant:
                    hit = hit or f"{base}/{n['id']}" == target
                    continue
                if fewest(base, n) >= 2:
                    print(f"  SHORTCUT {base}/{n['id']}: one use here, others need {fewest(base, n)}")
                    bad += 1
            p = (0.0, 0.0)
            for leg in path:
                q = (p[0] + leg[0], p[1] + leg[1])
                for c in m.get("curdles", []):
                    if crosses(p, q, (c["x"], c["y"]), c["radius"]):
                        print(f"  CURDLE {base} at {c['x']}, {c['y']}")
                        bad += 1
                p = q
        if not hit:
            print(f"  MISSES its target {target}")
            bad += 1
    print(f"{bad} problem(s)")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
