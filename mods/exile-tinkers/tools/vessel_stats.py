"""Wand and staff material stats (docs/progression/spellcraft.md, Vessels; #736).

Run from the repo root: python3 mods/exile-tinkers/tools/vessel_stats.py [jar] [--check]

A wand or staff is a focus crystal, a shaft and a binding (Exile Tinkers' `vessel/VesselStats`). Tinkers merges
material stats key by key across packs, so this writes only the vessel keys:

- **Shaft** (`exile_tinkers:shaft`), for every material with handle stats: a quick handle casts quickly and a true one
  aims true. Cast delay is 10 ticks less 20 per unit of the handle's melee speed; spread is 2 degrees less 10 per unit
  of its mining speed (wood: 0.5 s, 2 degrees).
- **Binding** (`exile_tinkers:vessel_binding`), for every material with binding stats, by its tier: recharge
  40 - 5 x tier ticks, burn 1.1 - 0.1 x tier (tier 1 pays full Resonance, tier 4 pays 70%).
- **Crystal** (`exile_tinkers:crystal`), only the crystals below: Act 1's Starglass and Act 2's Shardglass, each
  taking its act's schools (the ladder's Magic cells). Each is a Tinkers material of ours, made from the item tag
  `c:gems/<name>` (datapacks/exile-progression: the planned Exile Core gem and a glass stand-in until it lands, #1528).
"""
from __future__ import annotations

import json
import os
import sys
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from tinkers_sprites import jar as find_jar  # noqa: E402

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../.."))
RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources")
DATA = os.path.join(RES, "data")
SHAFT, BINDING, CRYSTAL = "exile_tinkers:shaft", "exile_tinkers:vessel_binding", "exile_tinkers:crystal"

# name -> (act, capacity, draw, schools, colour ramp of 7 stops dark to light, sort order)
CRYSTALS = {
    "starglass": (1, 3, 1, ["lightning", "evocation"],
                  ["0E1430", "26306A", "3E5AA8", "6A8FD8", "A0C4F4", "D4ECFF", "FFFFFF"], 40),
    "shardglass": (2, 4, 1, ["ice", "nature", "holy"],
                   ["160C24", "34204E", "56387A", "7E5AA6", "A888CC", "D2BCEC", "F6EEFF"], 41),
}
STOPS = ("000", "063", "102", "140", "178", "216", "255")


def shaft(handle: dict) -> dict:
    delay = round(10 * (1 - 2 * handle.get("melee_speed", 0.0)))
    spread = round(2.0 - 10 * handle.get("mining_speed", 0.0), 1)
    return {"cast_delay": max(4, min(20, delay)), "spread": max(0.0, min(6.0, spread))}


def binding(tier: int) -> dict:
    tier = max(1, min(4, tier))
    return {"recharge": 40 - 5 * tier, "burn": round(1.1 - 0.1 * tier, 2)}


def crystal(name: str) -> dict:
    _, capacity, draw, schools, *_ = CRYSTALS[name]
    return {"capacity": capacity, "draw": draw, "schools": schools}


def materials(jar_path: str) -> dict[str, tuple[dict, int]]:
    """Material id -> (its stats object, its tier), Tinkers' from the jar and ours from the resources."""
    out: dict[str, tuple[dict, int]] = {}
    with zipfile.ZipFile(jar_path) as z:
        names = set(z.namelist())
        for n in sorted(names):
            if n.startswith("data/tconstruct/tinkering/materials/stats/") and n.endswith(".json"):
                m = os.path.basename(n)[:-5]
                d = f"data/tconstruct/tinkering/materials/definition/{m}.json"
                tier = json.loads(z.read(d)).get("tier", 1) if d in names else 1
                out[f"tconstruct:{m}"] = (json.loads(z.read(n)).get("stats", {}), tier)
    own = os.path.join(DATA, "exile_tinkers/tinkering/materials")
    for f in sorted(os.listdir(os.path.join(own, "stats"))):
        m = f[:-5]
        if m in CRYSTALS:
            continue
        stats = json.load(open(os.path.join(own, "stats", f))).get("stats", {})
        d = os.path.join(own, "definition", f)
        tier = json.load(open(d)).get("tier", 1) if os.path.exists(d) else 1
        out[f"exile_tinkers:{m}"] = (stats, tier)
    return out


def dump(obj: dict) -> str:
    return json.dumps(obj, indent=2) + "\n"


def stats_path(material: str) -> str:
    ns, m = material.split(":")
    return os.path.join(DATA, ns, "tinkering/materials/stats", m + ".json")


def outputs(jar_path: str) -> dict[str, str]:
    """Repository path -> file text."""
    files: dict[str, str] = {}
    for material, (stats, tier) in materials(jar_path).items():
        want = {}
        if "tconstruct:handle" in stats:
            want[SHAFT] = shaft(stats["tconstruct:handle"])
        if "tconstruct:binding" in stats:
            want[BINDING] = binding(tier)
        if not want:
            continue
        path = stats_path(material)
        current = json.load(open(path)) if os.path.exists(path) else {"stats": {}}
        if material.startswith("tconstruct:"):   # our file merges into Tinkers' own: only what we add or override
            current = {"stats": {k: v for k, v in current.get("stats", {}).items() if not k.startswith("exile_tinkers:")}}
        current["stats"].update(want)
        files[path] = dump(current)
    for name, (act, _cap, _draw, _schools, ramp, sort) in CRYSTALS.items():
        base = os.path.join(DATA, "exile_tinkers")
        files[os.path.join(base, "tinkering/materials/stats", name + ".json")] = dump({"stats": {CRYSTAL: crystal(name)}})
        files[os.path.join(base, "tinkering/materials/definition", name + ".json")] = dump(
            {"craftable": True, "hidden": False, "sortOrder": sort, "tier": act})
        files[os.path.join(base, "recipe/materials", name + ".json")] = dump(
            {"type": "tconstruct:material", "ingredient": {"tag": f"c:gems/{name}"},
             "material": f"exile_tinkers:{name}", "needed": 1, "value": 1})
        files[os.path.join(RES, "assets/exile_tinkers/tinkering/materials", name + ".json")] = dump(
            {"color": "FF" + ramp[4], "fallbacks": ["crystal", "rock"],
             "generator": {"supported_stats": [CRYSTAL],
                           "transformer": {"type": "tconstruct:recolor_sprite", "color_mapping": {
                               "type": "tconstruct:grey_to_color",
                               "palette": {s: "FF" + c for s, c in zip(STOPS, ramp)}}}}})
    return files


def main(argv: list[str]) -> int:
    args = [a for a in argv if not a.startswith("--")]
    stale = []
    for path, text in outputs(find_jar(args[0] if args else None)).items():
        if "--check" in argv:
            if not os.path.exists(path) or open(path).read() != text:
                stale.append(os.path.relpath(path, ROOT))
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as f:
            f.write(text)
    if stale:
        print(f"{len(stale)} stale, e.g. {stale[0]}")
    return 1 if stale else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
