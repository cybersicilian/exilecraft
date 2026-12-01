#!/usr/bin/env python3
"""Build the Exile Alchemy Map (the 3D brew map of #1219) from the repository's alchemy tables (#1334).

    python3 mods/exile-core/tools/alchemy_map/build.py              # write build/alchemy-map/ (page + data.js)
    python3 mods/exile-core/tools/alchemy_map/build.py --out <dir>  # write the page somewhere else
    python3 mods/exile-core/tools/alchemy_map/build.py --check      # exit 1 if the map can't be built cleanly
    python3 mods/exile-core/tools/alchemy_map/build.py --settle     # after publishing: this map becomes "the last map"

Reads the effect roster, alchemy_maps/*.json (node x, y, z), every mod's alchemy_ingredients (legs [east, north, up],
salts), alchemy_finishes, en_us names and the Java sources (works / recorded / needs-its-system status), and writes
data.js beside the page sources in page/. The output folder is the whole artifact: publish it as is.

Fields the repository doesn't hold live in carried.json: each brew's Terraria name, its wave (2 is the second-wave
batch) and the base it sat on in the last published map (`was`, shown as "Moved"); each ingredient's group, herb habitat
and, while it's new since the last map, `new`. A brew missing from carried.json is new since the last map (wave 3); an
ingredient missing from it is new and "Ungrouped" until someone writes its group. --settle rewrites carried.json from
the current tables so the next refresh rings only what changed after it; run it once the page is published.
"""
from __future__ import annotations

import argparse
import glob
import json
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
EX = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
CARRIED = HERE / "carried.json"
BASE_ORDER = ["water", "brine", "milk", "tincture", "oil", "gravewater", "resonant"]  # a brew's home: earliest base


def load(path: str | Path) -> dict:
    with open(path, encoding="utf-8") as fh:
        return json.load(fh)


def files(pattern: str) -> list[str]:
    return sorted(glob.glob(str(ROOT / pattern), recursive=True))


def read_tables() -> dict:
    lang: dict[str, str] = {}
    for f in files("mods/*/src/main/resources/assets/*/lang/en_us.json"):
        lang.update(load(f))
    maps = {m["base"]: m for m in map(load, sorted(EX.glob("alchemy_maps/*.json")))}
    ingredients: dict[str, dict] = {}
    salts: dict[str, dict] = {}
    for f in files("mods/*/src/main/resources/data/*/exile/alchemy_ingredients/*.json"):
        j = load(f)
        ingredients.update(j.get("ingredients", {}))
        salts.update(j.get("salts", {}))
    finishes: dict[str, list[str]] = {}
    for f in files("mods/*/src/main/resources/data/*/exile/alchemy_finishes/*.json"):
        for k, items in load(f)["finishes"].items():
            have = finishes.setdefault(k, [])
            have += [i for i in items if i not in have]
    wiring = "".join(Path(f).read_text(encoding="utf-8") for f in files("mods/*/src/main/java/**/*.java")
                     if "GameTest" not in f)
    wiring += "".join(Path(f).read_text(encoding="utf-8")
                      for f in files("mods/*/src/main/resources/data/*/exile/forms/*.json"))
    return {"lang": lang, "roster": load(EX / "alchemy_effects/roster.json")["effects"], "maps": maps,
            "ingredients": ingredients, "salts": salts, "finishes": finishes, "wiring": wiring}


def status(t: dict, eid: str, v: dict) -> str:
    """works: Exile Core handles it; system: drunk and timed, waits for its system; instant: refuses until then."""
    def wired(key: str) -> bool:
        return f'"{key}"' in t["wiring"]
    if "instant" in v:
        return "works" if wired(v["instant"]) else "instant"
    if v.get("custom"):
        return "works" if wired(eid) else "system"
    return "works"


def build(t: dict, carried: dict) -> dict:
    lang, maps = t["lang"], t["maps"]
    ce, ci = carried["effects"], carried["ingredients"]
    node_of: dict[str, dict] = {}
    for m in maps.values():
        for n in m["nodes"]:
            node_of.setdefault(n["id"], n)
    home: dict[str, str] = {}
    for base in BASE_ORDER:
        for n in maps[base]["nodes"]:
            home.setdefault(n["id"], base)

    effects = []
    for eid, v in t["roster"].items():
        o, n = ce.get(eid), node_of.get(eid)
        o_ = o or {}
        effects.append({
            "id": eid, "kind": v["kind"], "act": v.get("act", 0), "ingredients": v.get("ingredients", []),
            "name": lang.get(f"exile_core.alchemy.effect.{eid}", o_.get("name", eid)),
            "desc": lang.get(f"exile_core.alchemy.effect.{eid}.desc", o_.get("desc", "")),
            "terraria": o_.get("terraria"), "base": home.get(eid),
            "x": n["x"] if n else None, "y": n["y"] if n else None, "z": n.get("z", 0) if n else None,
            "r": n["radius"] if n else None, "element": n.get("element") if n else None,
            "was": o_.get("was"), "wave": o_.get("wave", 1) if o else 3, "status": status(t, eid, v),
        })

    ing_out = {}
    for k, v in t["ingredients"].items():
        o = ci.get(k)
        o_ = o or {}
        dz = round(sum(leg[2] for leg in v["path"] if len(leg) > 2), 2)
        ing_out[k] = {
            "name": lang.get(f"exile_core.alchemy.ingredient.{k}", o_.get("name", k.replace("_", " ").capitalize())),
            "items": v["items"], "path": v["path"], "group": o_.get("group", "Ungrouped"),
            "herb": o_.get("herb"), "element": v.get("element"), "dz": dz or None, "new": o is None or o_.get("new", False),
        }

    maps_out = {
        b: {"act": m["act"], "radius": m["outer_radius"], "inner": m["inner_radius"],
            "depth": m.get("depth", m["inner_radius"] / 2), "curdles": m.get("curdles", []),
            "far": [{"element": r["element"], "from": r["from"], "to": r["to"]} for r in m.get("far_regions", [])],
            "nodes": [n["id"] for n in m["nodes"]]}
        for b, m in maps.items()
    }
    salt_out = {k: {"name": lang.get(f"exile_core.alchemy.salt.{k}", k.replace("_", " ").capitalize()),
                    "items": v["items"], "degrees": v["degrees"]} for k, v in t["salts"].items()}
    return {"effects": effects, "maps": maps_out, "ingredients": ing_out, "salts": salt_out, "finishes": t["finishes"]}


def data_js(d: dict) -> str:
    body = json.dumps(d, separators=(",", ":"))
    return f"/* Generated by mods/exile-core/tools/alchemy_map/build.py from the alchemy tables. */\nconst D={body};\n"


def problems(d: dict, carried: dict) -> list[str]:
    effects = {e["id"] for e in d["effects"]}
    out = [f"brew {e['id']} needs ingredient {i}, which no alchemy_ingredients table holds"
           for e in d["effects"] for i in e["ingredients"] if i not in d["ingredients"]]
    out += [f"ingredient {k} has no group in carried.json" for k, v in d["ingredients"].items()
            if v["group"] == "Ungrouped"]
    out += [f"carried.json names brew {k}, which the roster no longer holds" for k in carried["effects"]
            if k not in effects]
    out += [f"carried.json names ingredient {k}, which no table holds" for k in carried["ingredients"]
            if k not in d["ingredients"]]
    return out


def settle(d: dict, carried: dict) -> dict:
    """This map becomes the last map: new brews settle into wave 1, every brew remembers its base."""
    effects = {}
    for e in d["effects"]:
        o = carried["effects"].get(e["id"], {})
        c = {k: o[k] for k in ("name", "desc") if k in o}
        c.update({k: v for k, v in (("terraria", e["terraria"]), ("wave", 2 if e["wave"] == 2 else 1),
                                    ("was", e["base"])) if v is not None})
        effects[e["id"]] = c
    ingredients = {}
    for k, v in d["ingredients"].items():
        o = carried["ingredients"].get(k, {})
        ingredients[k] = {x: o[x] for x in ("name", "group", "herb") if o.get(x) is not None}
    return {"effects": effects, "ingredients": ingredients}


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--out", type=Path, default=ROOT / "build/alchemy-map")
    ap.add_argument("--check", action="store_true", help="exit 1 if the map can't be built cleanly; write nothing")
    ap.add_argument("--settle", action="store_true", help="rewrite carried.json so this map is the last map")
    args = ap.parse_args()

    carried = load(CARRIED)
    d = build(read_tables(), carried)
    bad = problems(d, carried)
    for p in bad:
        print("alchemy map:", p, file=sys.stderr)
    if args.check:
        print(f"alchemy map: {len(d['effects'])} brews, {len(d['ingredients'])} ingredients, {len(bad)} problems")
        return 1 if bad else 0
    if args.settle:
        CARRIED.write_text(json.dumps(settle(d, carried), indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
        print("alchemy map: carried.json settled; the next build rings only what changes after this one")
        return 0

    args.out.mkdir(parents=True, exist_ok=True)
    for f in (HERE / "page").iterdir():
        shutil.copy2(f, args.out / f.name)
    (args.out / "data.js").write_text(data_js(d), encoding="utf-8")
    count = lambda key, vals: {v: sum(e[key] == v for e in d["effects"]) for v in vals}  # noqa: E731
    print(f"{len(d['effects'])} brews, {len(d['ingredients'])} ingredients -> {args.out}")
    print("status:", count("status", ("works", "system", "instant")), "waves:", count("wave", (1, 2, 3)))
    print("new since the last map:", [e["id"] for e in d["effects"] if e["wave"] == 3],
          [k for k, v in d["ingredients"].items() if v["new"]])
    return 0


if __name__ == "__main__":
    sys.exit(main())
