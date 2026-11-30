#!/usr/bin/env python3
"""Fit the late-game holes mods (#451's accepted rows, wave 3 lane mods-a). Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave3_mods_a.py --index DIR [--only NS ...]

DIR is a content index holding these mods' jars (tools/progression/index_jars.py over them, beside the pack's index).
Writes each mod's recipe rules, replaced recipes, ledger rows (every row of the mod is replaced) and matrix entry, and
fit_wave3_mods_a.json beside this file (every file written, for staging by path). Helpers are fit_wave_1129d's.
The calls are in docs/progression/DESIGN-CALLS.md, "Mod verdicts, wave 3 mods-a".
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as W  # noqa: E402  (write, row, cut_row, write_ledger, write_matrix, write_rules, sub, take)
from fit_wave_1129d import row, cut_row, sub, take, LEVEL  # noqa: E402

REPORT = os.path.join(HERE, "fit_wave3_mods_a.json")
FITS = {}


def fit(ns, stem):
    """Register a fitter for namespace ns, reading the index file whose name starts with stem."""
    def deco(fn):
        FITS[ns] = (stem, fn)
        return fn
    return deco


def item_rows(d, ns, decide):
    """One row per item or block of the jar: decide(path, name, kind) returns a row or None (the glob row covers it)."""
    out = []
    for i in W.ids(d):
        r = decide(i.split(":")[1], W.name_of(d, ns, i), W.kind_of(d, i))
        if r:
            out.append(r)
    return out

# ---------------------------------------------------------------- Schematic Energistics (storage, #866)

SE = "schematicenergistics"


@fit(SE, "schematicenergistics")
def fit_schematic_energistics(d):
    gate = "AE2 interface and engineering processor (Act 7), Engineering 55 at the engineering bench"
    rows = [row(SE, f"{SE}:*", "Cannon Interface", "block", 8, gate, "exile:engineering_bench", "engineering",
                LEVEL[8], notes="Keep. Verb: the schematicannon prints from the ME network and autocrafts what is "
                "missing, gunpowder too. Act 8 by its skill level: AE2 opens at Act 7, mass printing a step after. "
                "The panel and block forms swap one for one")]
    rows.append(row(SE, f"{SE}:display_base", "", "item", 8, "Internal", change="hide",
                    notes="the terminal's screen model, no recipe"))
    W.write_ledger("storage", rows, {SE})
    W.write_matrix("storage", SE, {"name": "Schematic Energistics", "subsystems": {"cannon_interface": sub(
        "The Cannon Interface: the schematicannon fed by AE2", "build", 8,
        "The schematicannon draws its blocks from the ME network and autocrafts the ones it lacks: late building on "
        "the one copy tool (Create's schematics) and the one storage network, with no second builder.",
        [take("ae2:network", "part", "an ME interface and an engineering processor in its recipes"),
         take("create:kinetics", "part", "brass casing, cogwheels and andesite alloy"),
         take("create:schematics", "host", "it feeds a schematicannon placed beside it"),
         take("exile_core:skills", "gate", "Engineering 55 (Act 8)")],
        leaf="a sink: it spends the network's stock on builds")}})
    return len(rows)

# ---------------------------------------------------------------- Ars Creo (ars, #862)

AC = "ars_creo"


@fit(AC, "ars_creo")
def fit_ars_creo(d):
    rows = [row(AC, "mechanic:ars_creo_contraptions", "Spell turrets, Source jars and braziers on contraptions",
                "mechanic", 3, "A spell turret (Act 3) mounted on a Create contraption", "", "arcana", LEVEL[3],
                notes="Keep. Verb: a moving contraption casts: a drill train's turret breaks or harvests as it goes, "
                "jars on board feed it, a brazier rides along. Its display sources show jar and turret state on "
                "Create display boards. Reachable with the first turret (Act 3); it adds no item to gate"),
            cut_row(AC, f"{AC}:starbuncle_wheel", "Starbuncle Wheel", "block", "create:kinetics (water wheels, "
                    "windmills, engines)", "rule 1: a second rotation source (a starbuncle running a wheel); "
                    "Create's own generators make rotation")]
    W.write_rules(AC, remove=[f"{AC}:starbuncle_wheel"], outputs_=[f"{AC}:starbuncle_wheel"])
    W.write_ledger("ars", rows, {AC})
    W.write_matrix("ars", AC, {"name": "Ars Creo", "subsystems": {"contraptions": sub(
        "Spells on contraptions: turrets, jars and braziers that ride", "magic", 3,
        "Ars' turrets, Source jars and ritual braziers keep working on a moving Create contraption, so a drill rig "
        "or a train casts its spells as it goes: magic rooted in Create's machines.",
        [take("ars_nouveau:glyphs", "host", "the turrets and the spells inscribed in them"),
         take("ars_nouveau:source", "power", "Source jars carried on the contraption"),
         take("create:contraptions", "host", "pistons, bearings, carts and trains that carry them")],
        leaf="spells cast in the world: a verb, not a resource")}})
    return len(rows)

# ---------------------------------------------------------------- main


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip())
        return 2
    idx = argv[argv.index("--index") + 1]
    only = set(argv[argv.index("--only") + 1:]) if "--only" in argv else set(FITS)
    counts = {ns: fn(W.load(idx, stem)) for ns, (stem, fn) in FITS.items() if ns in only}
    json.dump({"written": sorted(set(W.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(f"ledger rows {counts}; report {os.path.relpath(REPORT, W.ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
