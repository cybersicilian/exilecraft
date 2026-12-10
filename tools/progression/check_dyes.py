#!/usr/bin/env python3
"""Check the dye roster: every colour from plants and animals, every look its own (docs/dyes.md; Ian, 2026-12-01).

    python3 tools/progression/check_dyes.py            (check, then write docs/progression/dyes.md)
    python3 tools/progression/check_dyes.py --check    (check, and fail when dyes.md is stale)

Reads docs/progression/dyes.json. Item and biome ids are checked against the content index when one is present
(pack-run/content-index, or $EXILE_CONTENT_INDEX); without it (CI) only the roster's own rules are checked.

Rules:
    1. Each of the 16 colours has a plant source; each colour vanilla doesn't mix has an animal source, and a mixed
       colour's parents do (the overlap Ian asked for: dyeing draws on plants and animal drops alike).
    2. Mordants, blends and effects only use programs the roster defines, and every program is used.
    3. Effect dyes: unique id, unique name, unique look (program and palette), an act from 0 to 10, at least one
       source, hex colours; a status dye names what it reads. A boss's dye with no source drops as the vial itself: it
       names its boss and the loot table (drop) the boss's kill rolls (#1539); a boss has one signature dye.
    4. Rare dye plants: each feeds at least one effect, an effect fed by a plant names the plant in its source and
       the plant lists it back, and a plant is never needed before its act.
    5. Paint has a plant and an animal binder; its coats' ids and names are unique and no dye's.
    6. With an index: every source item exists (or is in new_items, or is a rare plant), and every stand-in biome
       exists.
"""
import json, os, re, sys
from collections import Counter

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ROSTER = os.path.join(ROOT, "docs/progression/dyes.json")
REPORT = os.path.join(ROOT, "docs/progression/dyes.md")
INDEX = os.environ.get("EXILE_CONTENT_INDEX", os.path.join(ROOT, "pack-run/content-index"))
OUR_BIOMES = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/worldgen/biome")

PLAIN = ["white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow", "lime", "green", "cyan",
         "light_blue", "blue", "purple", "magenta", "pink"]
READS = {"health", "depth", "hour", "warmth", "speed"}
HEX = re.compile(r"^[0-9a-f]{6}$")
ID = re.compile(r"^[a-z0-9_.-]+:[a-z0-9/._-]+$")
WILD = "exile_wilderness:"


def load_index():
    """Item and biome ids from the content index, or (None, None) when there is no index."""
    if not os.path.isdir(INDEX):
        return None, None
    items, biomes = set(), set()
    for name in os.listdir(INDEX):
        if not name.endswith(".json"):
            continue
        try:
            with open(os.path.join(INDEX, name)) as f:
                d = json.load(f)
        except (OSError, ValueError):
            continue
        it = d.get("items") or []
        items.update(i if isinstance(i, str) else i.get("id", "") for i in it)
        for key in (d.get("worldgen") or {}):
            m = re.match(r"worldgen/([a-z0-9_.-]+):biome/(.+)$", key)
            if m:
                biomes.add(f"{m.group(1)}:{m.group(2)}")
            if key == "worldgen/c:biome_colors":
                biomes.update(d["worldgen"][key])
    if os.path.isdir(OUR_BIOMES):
        biomes.update(WILD + f[:-5] for f in os.listdir(OUR_BIOMES) if f.endswith(".json"))
    return items, biomes


def check(d):
    errs = []
    programs = d["programs"]
    used = {"tint"}
    if d["colours"] != PLAIN:
        errs.append("colours must be the 16 vanilla dyes in vanilla order")

    # 1. Both kingdoms.
    by = {(s["colour"], s["kingdom"]) for s in d["sources"]}
    for s in d["sources"]:
        if s["colour"] not in PLAIN:
            errs.append(f"source {s['item']}: unknown colour {s['colour']}")
        if s["kingdom"] not in ("plant", "animal"):
            errs.append(f"source {s['item']}: kingdom must be plant or animal")
        if s["kingdom"] == "animal" and not s.get("existing") and not s.get("from"):
            errs.append(f"source {s['item']}: a new animal route says what it is (from)")
    dupes = [k for k, n in Counter((s["colour"], s["item"]) for s in d["sources"]).items() if n > 1]
    errs += [f"source {i} listed twice for {c}" for c, i in dupes]
    mixed = {k: v for k, v in d["mixed"].items() if not k.startswith("_")}
    for c in PLAIN:
        if (c, "plant") not in by:
            errs.append(f"{c}: no plant source")
        if c in mixed:
            errs += [f"{c}: mixed from {p}, which has no animal source" for p in mixed[c] if (p, "animal") not in by]
        elif (c, "animal") not in by:
            errs.append(f"{c}: no animal source (or list it under mixed)")

    # 2. Programs.
    for m in d["mordants"]:
        used.add(m["program"])
        if not (m.get("item") or m.get("items")):
            errs.append(f"mordant {m['id']}: no item")
    used.add(d["blend"]["program"])
    for e in d["effects"]:
        used.add(e["program"])
    errs += [f"unknown program {p}" for p in sorted(used - set(programs))]
    errs += [f"program {p} is never used" for p in sorted(set(programs) - used)]

    # 3. Effects.
    for field in ("id", "name"):
        errs += [f"effect {field} {v} repeated" for v, n in Counter(e[field] for e in d["effects"]).items() if n > 1]
    looks = Counter((e["program"], tuple(e["colours"])) for e in d["effects"])
    errs += [f"two effects share the look {p} {c}" for (p, c), n in looks.items() if n > 1]
    errs += [f"boss {b} has {n} signature dyes" for b, n in Counter(e["boss"] for e in d["effects"]
                                                                       if e.get("boss")).items() if n > 1]
    mordant_names = {f"{m['name']} {c.replace('_', ' ').title()}" for m in d["mordants"] for c in PLAIN}
    for e in d["effects"]:
        tag = f"effect {e['id']}"
        if e["name"] in mordant_names:
            errs.append(f"{tag}: name collides with a mordanted plain dye")
        if not (0 <= e["act"] <= 10):
            errs.append(f"{tag}: act {e['act']} outside 0 to 10")
        if e.get("drop") and not (e.get("boss") and ID.fullmatch(e["drop"]) and ID.fullmatch(e["boss"])):
            errs.append(f"{tag}: a dropped dye names its boss and the loot table it drops from as ids")
        if not e["source"] and not e.get("drop"):
            errs.append(f"{tag}: no source (or a boss drop)")
        errs += [f"{tag}: bad colour {c}" for c in e["colours"] if not HEX.match(c)]
        if e["program"] == "blend" and not (d["blend"]["min"] <= len(e["colours"]) <= d["blend"]["max"]):
            errs.append(f"{tag}: a blend dye runs {d['blend']['min']} to {d['blend']['max']} colours")
        if e["program"] == "status" and e.get("reads") not in READS:
            errs.append(f"{tag}: a status dye reads one of {sorted(READS)}")
        if not e.get("look"):
            errs.append(f"{tag}: no look line")

    # 4. Rare plants.
    effects = {e["id"]: e for e in d["effects"]}
    plants = {p["id"]: p for p in d["rare_plants"]}
    errs += [f"rare plant {v} repeated" for v, n in Counter(p["id"] for p in d["rare_plants"]).items() if n > 1]
    for p in d["rare_plants"]:
        tag = f"rare plant {p['id']}"
        if not p["feeds"]:
            errs.append(f"{tag}: feeds no effect")
        if not p.get("biomes"):
            errs.append(f"{tag}: no biome to grow in")
        for f in p["feeds"]:
            e = effects.get(f)
            if e is None:
                errs.append(f"{tag}: feeds unknown effect {f}")
            elif WILD + p["id"] not in e["source"]:
                errs.append(f"{tag}: {f} does not take the plant")
            elif e["act"] < p["act"]:
                errs.append(f"{tag}: {f} is act {e['act']} but the plant is act {p['act']}")
    for e in d["effects"]:
        for s in e["source"]:
            pid = s[len(WILD):] if s.startswith(WILD) else None
            if pid in plants and e["id"] not in plants[pid]["feeds"]:
                errs.append(f"effect {e['id']}: takes {pid}, which doesn't list it in feeds")

    # 5. Paint: binders from both kingdoms, coats unique and distinct from the dyes' names.
    p = d["paint"]
    if p["uses"] < 1:
        errs.append("paint: uses must be at least 1")
    kingdoms = {b["kingdom"] for b in p["binders"]}
    errs += [f"paint: no {k} binder" for k in ("plant", "animal") if k not in kingdoms]
    for field in ("id", "name"):
        errs += [f"paint coat {field} {v} repeated" for v, n in Counter(c[field] for c in p["coats"]).items() if n > 1]
    taken = mordant_names | {e["name"] for e in d["effects"]} | {title(c) for c in PLAIN}
    for c in p["coats"]:
        if c["name"] in taken:
            errs.append(f"paint coat {c['id']}: name collides with a dye")
        if c["id"] in PLAIN:
            errs.append(f"paint coat {c['id']}: id collides with a colour")
        if not (0 <= c["act"] <= 10):
            errs.append(f"paint coat {c['id']}: act {c['act']} outside 0 to 10")
        if not c["sources"] or not c.get("does"):
            errs.append(f"paint coat {c['id']}: needs sources and a does line")
    return errs


def check_index(d, items, biomes):
    errs = []
    new = {k for k in d["new_items"] if not k.startswith("_")}
    plants = {WILD + p["id"] for p in d["rare_plants"]}
    known = items | new | plants
    refs = [s["item"] for s in d["sources"]]
    refs += [m["item"] for m in d["mordants"] if m.get("item")]
    refs += [i for m in d["mordants"] for i in m.get("items", [])]
    refs += [s for e in d["effects"] for s in e["source"]]
    refs += [b["item"] for b in d["paint"]["binders"]] + [s for c in d["paint"]["coats"] for s in c["sources"]]
    errs += [f"item {i} is not in the content index" for i in sorted(set(refs)) if i not in known]
    for p in d["rare_plants"]:
        errs += [f"rare plant {p['id']}: biome {b} is not in the index" for b in p["biomes"] if b not in biomes]
    return errs


def title(c):
    return c.replace("_", " ").title()


def report(d):
    out = ["# Dye roster", "",
           "Generated by `tools/progression/check_dyes.py` from [dyes.json](dyes.json); the system is "
           "[docs/dyes.md](../dyes.md). Do not edit by hand.", ""]
    out += ["## Plain colours: plant and animal sources", "",
            "| Colour | Plants | Animals |", "| --- | --- | --- |"]
    mixed = {k: v for k, v in d["mixed"].items() if not k.startswith("_")}
    for c in PLAIN:
        plants = [f"`{s['item']}`" for s in d["sources"] if s["colour"] == c and s["kingdom"] == "plant"]
        animals = [f"`{s['item']}`" + ("" if s.get("existing") else " (new)") for s in d["sources"]
                   if s["colour"] == c and s["kingdom"] == "animal"]
        if not animals and c in mixed:
            animals = ["mix " + " and ".join(title(p) for p in mixed[c])]
        out.append(f"| {title(c)} | {', '.join(plants)} | {', '.join(animals)} |")
    out += ["", "## Mordants", "", "| Finish | Mordant | Does |", "| --- | --- | --- |"]
    for m in d["mordants"]:
        what = f"`{m['item']}`" if m.get("item") else f"`#{m['tag']}`"
        out.append(f"| {m['name']} | {what} | {m['does']} |")
    out += ["", f"{len(d['mordants']) * len(PLAIN)} mordanted dyes (each finish on each colour), plus blends of "
            f"{d['blend']['min']} to {d['blend']['max']} colours.", ""]
    out += ["## Effect dyes", "", "| Dye | Program | Act | Source | Look |", "| --- | --- | --- | --- | --- |"]
    for e in sorted(d["effects"], key=lambda e: (e["act"], e["program"], e["name"])):
        prog = e["program"] + (f" ({e['reads']})" if e.get("reads") else "")
        src = ", ".join(f"`{s}`" for s in e["source"]) or f"dropped (`{e['drop']}`)"
        src += f"; boss `{e['boss']}`" if e.get("boss") else ""
        out.append(f"| {e['name']} | {prog} | {e['act']} | {src} | {e['look']} |")
    out += ["", "## Rare dye plants", "", "| Plant | Home | Act | Grows now in | Feeds |",
            "| --- | --- | --- | --- | --- |"]
    names = {e["id"]: e["name"] for e in d["effects"]}
    for p in sorted(d["rare_plants"], key=lambda p: (p["act"], p["name"])):
        out.append(f"| {p['name']} | {p['home']} | {p['act']} | {', '.join(f'`{b}`' for b in p['biomes'])} | "
                   f"{', '.join(names.get(f, f) for f in p['feeds'])} |")
    p = d["paint"]
    out += ["", "## Paint", "", f"A pot paints {p['uses']} blocks. Binders: "
            + "; ".join(f"`{b['item']}` ({b['kingdom']}, {b['what']})" for b in p["binders"]) + ".", "",
            "| Coat | Act | Source | Does |", "| --- | --- | --- | --- |"]
    for c in p["coats"]:
        out.append(f"| {c['name']} | {c['act']} | {', '.join(f'`{s}`' for s in c['sources'])} | {c['does']} |")
    by_prog = Counter(e["program"] for e in d["effects"])
    out += ["", "## Programs", "", "| Program | Effect dyes | What it draws |", "| --- | --- | --- |"]
    for p, what in d["programs"].items():
        out.append(f"| {p} | {by_prog.get(p, 0)} | {what} |")
    return "\n".join(out) + "\n"


def main():
    with open(ROSTER) as f:
        d = json.load(f)
    errs = check(d)
    items, biomes = load_index()
    if items is None:
        print("no content index: item and biome ids not checked")
    else:
        errs += check_index(d, items, biomes)
    text = report(d)
    if "--check" in sys.argv:
        try:
            with open(REPORT) as f:
                if f.read() != text:
                    errs.append("docs/progression/dyes.md is stale: run tools/progression/check_dyes.py")
        except OSError:
            errs.append("docs/progression/dyes.md is missing: run tools/progression/check_dyes.py")
    elif not errs:
        with open(REPORT, "w") as f:
            f.write(text)
    for e in errs:
        print("FAIL", e)
    print(f"{len(d['effects'])} effect dyes, {len(d['rare_plants'])} rare plants, {len(d['sources'])} sources: "
          + ("ok" if not errs else f"{len(errs)} problems"))
    return 1 if errs else 0


if __name__ == "__main__":
    sys.exit(main())
