#!/usr/bin/env python3
"""The nether family: Eternal Nether 21.1.3 (Bygone Nether's continuation), fitted to the Nether at Act 4.

    python3 tools/progression/generators/nether/gen_nether.py INDEX_DIR

INDEX_DIR holds index_jars.py output for the Eternal Nether jar (eternal-nether*.json). Writes
docs/progression/ledger/nether.csv and, under datapacks/exile-progression/data/eternalnether/, the loot rewrites and
the wider structure spacing. Notes: docs/progression/families/nether.md. Rerunning is safe.

Bygone Nether itself has no 1.21.1 build; Eternal Nether carries its mobs and three structures on. Its reworked
fortress (Bygone Fortress Plus) has no build either, so the two intersect (Ian, 2026-11-29): YUNG's Better Nether
Fortresses keeps the fortress layout, and Bygone's knights and Wex join its spawn pool. Run with an index that also
holds the YUNG's Better Nether Fortresses jar to write that override.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/nether.csv is kept by hand now. A run on 30 Nov changed 3 files (156+/355- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/nether.csv"), "generators/nether/gen_nether.py")
import copy, csv, glob, json, os, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/nether.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
NS = "eternalnether"
SILVER = "exile_commons:silver_coin"
NETHER = "The Nether (Act 4: the Foundry Keeper's portal)"
GEAR = {"eternalnether:cutlass", "eternalnether:gilded_netherite_shield", "eternalnether:gilded_netherite_shield_blocking"}
LOOT_DROP = {"minecraft:experience_bottle", "minecraft:enchanted_book"}
# Spacing 12 put a structure every few hundred blocks beside Incendium, Amplified Nether and YUNG's fortresses.
SPACING = {"catacomb": (28, 10), "citadel": (32, 12), "piglin_manor": (28, 10)}
MOBS = {
    "wither_skeleton_knight": (4, "Soul sand valley Catacombs and YUNG's fortresses", "mob"),
    "wither_skeleton_horse": (4, "ridden by the Wither Skeleton Knights", "mob"),
    "wex": (4, "Catacombs and YUNG's fortresses", "mob"),
    "wraither": (4, "soul sand valleys", "mob"),
    "corpor": (4, "Catacombs", "mob"),
    "piglin_hunter": (4, "Piglin Manors, crimson forests", "mob"),
    "piglin_prisoner": (4, "Catacomb cells: free one", "mob"),
    "warped_enderman": (5, "the Citadel only, warped forests; Enderman Overhaul owns the biome's endermen (#647)", "mob"),
}


# Bygone's fortress mobs in YUNG's fortress (Ian: "intersect"): added to its monster pool, wither skeletons thinned.
FORTRESS = "worldgen/betterfortresses:structure/fortress"
FORTRESS_ADD = [{"type": f"{NS}:wither_skeleton_knight", "weight": 4, "minCount": 1, "maxCount": 2},
                {"type": f"{NS}:wex", "weight": 3, "minCount": 1, "maxCount": 2}]
FORTRESS_WEIGHT = {"minecraft:wither_skeleton": 5}


def load_fortress(index_dir):
    for p in glob.glob(os.path.join(index_dir, "*.json")):
        d = json.load(open(p, encoding="utf-8"))
        if FORTRESS in d.get("worldgen", {}):
            return d["worldgen"][FORTRESS]
    return None


def load(index_dir):
    for p in glob.glob(os.path.join(index_dir, "*.json")):
        d = json.load(open(p, encoding="utf-8"))
        if any(m["id"] == NS for m in d.get("mods", [])):
            return d
    sys.exit("no eternal nether index in " + index_dir)


def name_of(d, i):
    ns, p = i.split(":")
    return d["lang"].get(f"item.{ns}.{p}") or d["lang"].get(f"block.{ns}.{p}") or d["lang"].get(f"entity.{ns}.{p}") or ""


def row(item, name="", kind="block", act=4, gate=NETHER, station="", skill="", level="", change="keep", mech="none",
        rep="", notes=""):
    return {"mod": NS, "item": item, "name": name, "kind": kind, "act": str(act), "gate": gate, "station": station,
            "skill": skill, "level": str(level), "change": change, "mechanism": mech, "replaced_by": rep, "notes": notes}


def ledger_rows(d):
    rows = [row(f"{NS}:*", "Eternal Nether blocks and items (anything not listed)", notes="catch-all"),
            row(f"{NS}:*_spawn_egg", "Spawn eggs", "item", 4, "Creative only", change="hide"),
            row(f"{NS}:*withered_blackstone*", "Withered blackstone set", "block", 4, NETHER + "; pieces at the masonry table",
                "exile:masonry_table", "construction", 22, notes="Building stone only (material-roles)"),
            row(f"{NS}:*warped_nether_brick*", "Warped nether brick set", "block", 4, NETHER + "; pieces at the masonry table",
                "exile:masonry_table", "construction", 22, notes="Building stone only"),
            row(f"{NS}:soul_stone", "Soul Stone", "block", 4, "Blobs in soul sand valleys", notes="Building stone only"),
            row(f"{NS}:withered_bone*", "Withered bone, block and meal", "item", 4, "Wither Skeleton Knights and Catacombs",
                notes="Bone meal for Nether fungi: Farming"),
            row(f"{NS}:netherite_bell", "Netherite Bell", "block", 5, "Citadel loot", notes="Decor; never a recipe for netherite"),
            row(f"{NS}:warped_ender_pearl", "Warped Ender Pearl", "item", 5, "Warped Enderman drop",
                notes="A thrown pearl; check against Enderman Overhaul's pearls at #647"),
            row(f"{NS}:wither_waltz_music_disc", "Music Disc", "item", 4, "Catacomb loot")]
    for i in sorted(GEAR):
        if i.endswith("_blocking"):
            rows.append(row(i, "", "item", 4, "not offered", change="hide", notes="Model state"))
        else:
            rows.append(row(i, name_of(d, i), "item", "-", "removed", change="cut", mech="datapack",
                            rep="Tinkers + Apotheosis (gear family)", notes="All gear is Tinkers (rule 6); out of every loot table"))
    for m, (act, gate, kind) in sorted(MOBS.items()):
        rows.append(row(f"mob:{NS}:{m}", name_of(d, f"{NS}:{m}"), kind, act, gate, change="loot", mech="datapack",
                        notes="drops: no gear"))
    for s, (sp, sep) in sorted(SPACING.items()):
        rows.append(row(f"structure:{NS}:{s}", s.replace("_", " ").title(), "structure", 5 if s == "citadel" else 4,
                        NETHER, change="worldgen", mech="datapack",
                        notes=f"spacing {sp}, separation {sep} (was 12, 4): room for Incendium, Amplified Nether and YUNG's fortresses"))
    return rows


def write(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def fix_entries(entries, log):
    out = []
    for e in entries:
        if not isinstance(e, dict):
            out.append(e)
            continue
        e = dict(e)
        if "children" in e:
            e["children"] = fix_entries(e["children"], log)
            if not e["children"]:
                continue
        n = e.get("name")
        if e.get("type") == "minecraft:item" and isinstance(n, str):
            if n in GEAR or n in LOOT_DROP or n.endswith(("_sword", "_axe", "_helmet", "_chestplate", "_leggings", "_boots")):
                log.append("-" + n)
                continue
            if n in ("minecraft:emerald", "minecraft:diamond"):
                log.append(f"{n}>{SILVER}")
                e["name"] = SILVER
        out.append(e)
    return out


def loot(d):
    changed = {}
    for tid, t in sorted(d["loot_tables"].items()):
        if not tid.startswith(NS + ":") or not isinstance(t, dict) or "/blocks/" in "/" + tid.split(":", 1)[1]:
            continue
        log, new = [], copy.deepcopy(t)
        new["pools"] = [dict(p, entries=fix_entries(p.get("entries", []), log)) for p in new.get("pools", [])]
        new["pools"] = [p for p in new["pools"] if p["entries"]]
        if log:
            write(os.path.join(DP, NS, "loot_table", tid.split(":", 1)[1] + ".json"), new)
            changed[tid] = sorted(set(log))
    return changed


def fortress(index_dir):
    v = load_fortress(index_dir)
    if v is None:
        return False
    v = copy.deepcopy(v)
    pool = v["spawn_overrides"]["monster"]["spawns"]
    for e in pool:
        e["weight"] = FORTRESS_WEIGHT.get(e["type"], e["weight"])
    pool += [e for e in FORTRESS_ADD if all(x["type"] != e["type"] for x in pool)]
    write(os.path.join(DP, "betterfortresses", "worldgen/structure/fortress.json"), v)
    return True


def world(d):
    for s, (sp, sep) in SPACING.items():
        v = copy.deepcopy(d["worldgen"][f"worldgen/{NS}:structure_set/{s}"])
        v["placement"]["spacing"], v["placement"]["separation"] = sp, sep
        write(os.path.join(DP, NS, "worldgen/structure_set", s + ".json"), v)


def main(argv):
    d = load(argv[0])
    rows = ledger_rows(d)
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=COLS)
        w.writeheader()
        w.writerows(rows)
    changed = loot(d)
    world(d)
    if fortress(argv[0]):
        rows.append(row("structure:betterfortresses:fortress", "YUNG's Nether fortress", "structure", 4, NETHER,
                        change="worldgen", mech="datapack",
                        notes="Bygone's Wither Skeleton Knights and Wex join its monster pool (Ian: intersect)"))
        with open(LEDGER, "w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, fieldnames=COLS)
            w.writeheader()
            w.writerows(rows)
    else:
        print("no YUNG's fortress in the index: its spawn override was not written")
    print(f"{len(rows)} ledger rows, {len(changed)} loot tables cleaned: {changed}")


if __name__ == "__main__":
    main(sys.argv[1:])
