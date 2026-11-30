#!/usr/bin/env python3
"""The pack's energy wires: Exile Core's four colours, its facades and the binder they are made of (#22, #1230).

    python3 tools/progression/generators/wiring/wiring_gen.py

Writes docs/progression/ledger/wiring.csv (the family's rows; then run tools/progression/build.py --write). Until
30 Nov 2026 the wires were conduit types in Ender IO's bundle and this generator cut the other 950 Ender IO ids; Ian
chose "Rebuild wires, drop it" (#1230), so the wires are Exile Core's own blocks (mods/exile-core/.../wiring,
docs/wiring-conduits.md) and Ender IO is out of the pack. The ids kept Ender IO's names where it had them
(exile_core:conduit_binder, exile_core:conduit_facade, ...). Idempotent.
"""
import csv
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
LEDGER = os.path.join(ROOT, "docs/progression/ledger/wiring.csv")

GATE_WIRE = "Engineering 15; copper wire, a dye and a lead sheath plate (Act 2; C10a, #404); 8 per craft"
WIRE_NOTE = ("Exile Core wiring: four colours share one tile (exile_core:wire_bundle) and never join; 10,000 FE/t "
             "(20 MW) per connection; a wrench sets each side (both, insert, extract, off)")

COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
ROWS = [
    *[("exile_core", f"exile_core:{c}_wire", f"{c.title()} Energy Wire", "block", "3", GATE_WIRE,
       "exile:engineering_bench", "engineering", "15", "recipe", "core-hook", "", WIRE_NOTE)
      for c in ("red", "blue", "green", "yellow")],
    ("exile_core", "exile_core:wire_bundle", "Energy wire tile", "block", "3", "placed by the four wire items", "", "",
     "", "keep", "none", "", "verb: carries: the one block every wire colour lives in; it has no item of its own"),
    ("exile_core", "exile_core:conduit_binder_composite", "Conduit Binder Composite", "item", "3",
     "gravel, sand and clay; only wires and facades use it", "exile:workbench", "", "", "keep", "none", "", ""),
    ("exile_core", "exile_core:conduit_binder", "Conduit Binder", "item", "3", "Fired from the composite",
     "minecraft:furnace", "", "", "keep", "none", "", ""),
    ("exile_core", "exile_core:conduit_facade", "Conduit Facade", "item", "3",
     "8 binder; takes any block's look at the bench (exile_core:paint_facade)", "exile:engineering_bench",
     "engineering", "15", "recipe", "core-hook", "",
     "Hides wires inside a wall; a held wrench or worn goggles show them; wires show through a glass paint"),
    ("exile_core", "exile_core:transparent_conduit_facade", "Transparent Conduit Facade", "item", "3",
     "binder and clear glass", "exile:engineering_bench", "engineering", "15", "keep", "none", "",
     "Hides the wires even when painted with glass"),
    ("exile_core", "exile_core:hardened_conduit_facade", "Hardened Conduit Facade", "item", "4",
     "obsidian dust (Act 4): blast-proof", "exile:engineering_bench", "engineering", "22", "keep", "none", "", ""),
    ("exile_core", "exile_core:transparent_hardened_conduit_facade", "Transparent Hardened Conduit Facade", "item",
     "4", "obsidian dust (Act 4) and clear glass", "exile:engineering_bench", "engineering", "22", "keep", "none", "",
     ""),
    ("exile_core", "mechanic:painting", "Facade painting", "mechanic", "3", "a facade and any block at the bench",
     "exile:engineering_bench", "engineering", "15", "recipe", "core-hook", "",
     "exile_core:paint_facade replaces Ender IO's Painting Machine; the block comes back"),
    ("exile_core", "mechanic:wire_reveal", "Seeing wires behind facades", "mechanic", "0",
     "hold a wrench (#c:tools/wrench) or wear goggles (the wiring lens, #408)", "", "", "", "hook", "core-hook", "",
     "Exile Core WireReveal: the facade goes and the strands show, and the wrench aims at them"),
    ("enderio", "enderio:*", "Ender IO", "item", "-", "none", "", "", "", "cut", "datapack",
     "exile_core:red_wire, exile_core:conduit_facade (Exile Core wiring)",
     "Out of the pack 2026-11-30 (#1230): only its conduit bundle was kept, and Exile Core now has its own wires"),
]


def main(argv):
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(COLS)
        w.writerows(ROWS)
    print(f"{len(ROWS)} ledger rows")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
