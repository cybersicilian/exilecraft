#!/usr/bin/env python3
"""Modular Golems (automata family): turn off the recipes of what the design rules cut, and report what to hide.

    python3 -I tools/progression/generators/automata/gen_modulargolems.py <modulargolems-x.y.z.jar> [--write]

Reads the jar (never runs it). Without --write it only prints the plan. With --write it writes `neoforge:false`
overrides to datapacks/exile-progression/data/modulargolems/recipe/ for every recipe that makes a cut item or
crushes one back into metal. The ledger rows (docs/progression/ledger/automata.csv) are hand-written; this script
prints the ids each row covers so they can be checked against it. Decisions: docs/progression/DESIGN-CALLS.md
"automata"; open work #629.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data/modulargolems is kept by hand now. A run on 30 Nov re-added 143 recipe files recipe_rules.py folded.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data/modulargolems"), "generators/automata/gen_modulargolems.py")
import json, os, re, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/modulargolems/recipe")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
NS = "modulargolems:"

# Mods in the pack whose Modular Golems content stays reachable (mod ids, not Modrinth slugs).
PRESENT = {"minecraft", "modulargolems", "l2library", "create", "twilightforest", "mowziesmobs", "curios", "patchouli",
           "jei", "botania"}

# Rule 6 (no gear outside Tinkers): golem weapons and armour. Humanoid golems wield and wear Tinkers gear instead;
# metal and dog golems take armour as upgrades (diamond, netherite). The Golem Slicing Axe stays: only a metal golem
# holds it, and its verb is salvage (an iron golem, Warden or Wroughtnaut it kills drops a golem part of that metal).
GEAR = re.compile(r"(_golem_(sword|axe|spear)|^heavy_golem_spear|_mecha_bow"
                  r"|_(helmet|chestplate|shinguard|boots)|_upgrade_template"
                  r"|^(flame_thrower|beacon_cannon|sonic_cannon))$")
# Rule 2 (verbs, not numbers): the stronger twin of an upgrade that only raises a number.
STAT_TWINS = {"speed_high": "speed", "attack_high": "quartz"}
# Rule 8 (no XP, no emeralds): emeralds are cut pack-wide; XP orbs never spawn, so mending from them is dead.
NO_XP = {"emerald", "pickup_mending"}
# Creative and debug items: no survival recipe, hidden.
CREATIVE = re.compile(r"^(add_1_slot|add_100_slot|omnipotent_wand_\w+|hostile_wand|dummy_furnace)$")


def items(z):
    lang = json.loads(z.read("assets/modulargolems/lang/en_us.json"))
    return sorted(k.split(".", 2)[2] for k in lang if re.match(r"(item|block)\.modulargolems\.[a-z0-9_]+$", k))


def recipes(z):
    for n in z.namelist():
        if n.startswith("data/modulargolems/recipe/") and n.endswith(".json"):
            yield n.split("/recipe/", 1)[1], json.loads(z.read(n))


def result_id(r):
    res = r.get("result")
    if isinstance(res, dict):
        return res.get("id") or res.get("item")
    if isinstance(res, list) and res:
        return res[0].get("id") or res[0].get("item")
    return res if isinstance(res, str) else None


def needs(r):
    """Mod ids the recipe's mod_loaded conditions ask for."""
    return {c.get("modid") for c in r.get("neoforge:conditions", []) if c.get("type") == "neoforge:mod_loaded"}


def main(argv):
    z = zipfile.ZipFile(argv[0])
    all_items = items(z)
    cut = {i: "gear" for i in all_items if GEAR.search(i)}
    cut.update({i: "stat twin" for i in STAT_TWINS})
    cut.update({i: "no XP or emeralds" for i in NO_XP})
    hidden = {i for i in all_items if CREATIVE.match(i)}

    made_by = {}  # item -> list of (recipe, mods it needs)
    offs = []
    for name, r in recipes(z):
        rid = result_id(r)
        item = rid[len(NS):] if rid and rid.startswith(NS) else None
        if item:
            made_by.setdefault(item, []).append(needs(r))
        text = json.dumps(r.get("ingredients", r.get("ingredient", "")))
        crushes_cut = r.get("type") == "create:crushing" and any(f'"{NS}{c}"' in text for c in cut)
        if (item in cut) or crushes_cut:
            offs.append(name)
    # Reachable only through mods the pack doesn't have: hidden (their recipes never load).
    orphans = sorted(i for i, ms in made_by.items()
                     if i not in cut and all(m and not m <= PRESENT for m in ms))
    hidden.update(orphans)

    print(f"{len(all_items)} items; cut {len(cut)}; hidden {len(hidden)}; recipes off {len(offs)}")
    for why in ("gear", "stat twin", "no XP or emeralds"):
        print(f"cut ({why}):", " ".join(sorted(i for i, w in cut.items() if w == why)))
    print("hidden:", " ".join(sorted(hidden)))
    if "--write" in argv:
        for name in sorted(offs):
            path = os.path.join(OUT, name)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w") as f:
                json.dump(OFF, f, indent=2)
                f.write("\n")
        print(f"wrote {len(offs)} overrides under {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main(sys.argv[1:])
