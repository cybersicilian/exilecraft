"""The eighteen rare dye plants on the Alchemy map (#1585): each is one more road into a brew its look or lore suggests.

Run: `python3 mods/exile-wilderness/tools/gen_dye_plant_alchemy.py` (or --check to audit saved roads;
with a lang file as its one argument it only
merges the names into that file, for a --compose landing). It writes
data/exile_wilderness/exile/alchemy_ingredients/dye_plants.json and merges the plants' ingredient names into Exile
Core's en_us.json (`exile_core.alchemy.ingredient.<id>`). Each path is found by mods/exile-core/tools/alchemy_roads.py
against the maps as written: ground with the brew's own depth reagents, the plant brings that brew to strongest.

A plant keys no new brew (lean: the brews are already there, README rule 13 gives each later problem more roads), so
its verb is the brew's. Run it again after gen_alchemy.py moves a target node; it fails loudly if a road is gone.
"""
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "mods/exile-core/tools"))
import alchemy_roads  # noqa: E402

CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources")
OUT = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/exile/alchemy_ingredients/"
                   "dye_plants.json")

# plant id: (display name, the brew it feeds, why)
PLANTS = {
    "pearlrush": ("Pearlrush", "kelp_draught", "a river rush: breathe underwater"),
    "gildleaf": ("Gildleaf", "gilt_oil", "leaves like beaten gold: kills drop more coin"),
    "four_oclock": ("Four O'Clock", "purging_draught", "Mirabilis jalapa, the jalap purge: clears poison"),
    "wispbell": ("Wispbell", "lantern_draught", "a bell glowing in the mist: you glow"),
    "nightsedge": ("Nightsedge", "wary_draught", "a fen's marsh-light: gas pockets and bad ground glow"),
    "prismheath": ("Prismheath", "hush_draught", "heather, a quieting tea: fewer creatures spawn"),
    "duskthorn": ("Duskthorn", "bramble", "a black briar: attackers take damage"),
    "mirage_lily": ("Mirage Lily", "mirage_draught", "petals that waver: a double of light"),
    "dunebell": ("Dunebell", "cool_draught", "a desert bell: the hot sun doesn't sap you"),
    "weepwort": ("Weepwort", "mending", "a fern weeping sap, a wound salve: health regenerates"),
    "ochrebloom": ("Ochrebloom", "prospectors_draught", "an ore-indicator plant of the scarps: vein sense"),
    "rimebloom": ("Rimebloom", "frostward_draught", "frost-furred by warm springs: Frostvein can't take hold"),
    "brimstone_thistle": ("Brimstone Thistle", "ember_hide_draught", "crusted by the vents: fire and lava immunity"),
    "ghostbriar": ("Ghostbriar", "veil_draught", "a half-clear bramble: invisible to most creatures"),
    "nightglory": ("Nightglory", "moonstep_draught", "open only under the moon: half gravity"),
    "ashpetal": ("Ashpetal", "smolder", "an ember flower: nearby enemies catch fire"),
    "soulwick": ("Soulwick", "soulsight_draught", "a cold soul-candle: hostiles glow through walls"),
    "starwort": ("Starwort", "mana_flask_4", "an End starburst: restores mana"),
}


NAMES = {f"exile_core.alchemy.ingredient.{p}": name for p, (name, _, _) in PLANTS.items()}


def merge_names(path):
    """Puts the plants' ingredient names into the lang file at path, after the last ingredient name; nothing else
    in it moves (as gen_alchemy.merge_lang does)."""
    with open(path, encoding="utf-8") as f:
        cur = json.load(f)
    fresh = {k: v for k, v in NAMES.items() if k not in cur}
    cur.update({k: v for k, v in NAMES.items() if k in cur})
    last = [k for k in cur if k.startswith("exile_core.alchemy.ingredient.")][-1]
    out = {}
    for k, v in cur.items():
        out[k] = v
        if k == last:
            out.update(fresh)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(out, indent=2, ensure_ascii=False) + "\n")


def check():
    """Check the saved roster against the plant catalogue and the actual 3D brew maps."""
    with open(os.path.join(ROOT, "docs/progression/dyes.json"), encoding="utf-8") as f:
        plants = {p["id"] for p in json.load(f)["rare_plants"]}
    with open(OUT, encoding="utf-8") as f:
        ingredients = json.load(f)["ingredients"]
    roads = alchemy_roads.Roads(os.path.join(CORE, "data/exile_core/exile"))
    errors = []
    if plants != set(PLANTS) or plants != set(ingredients):
        errors.append(f"plant coverage differs: catalogue={plants}, assignments={set(PLANTS)}, roster={set(ingredients)}")
    for pid in sorted(plants & set(PLANTS) & set(ingredients)):
        brew = PLANTS[pid][1]
        row = ingredients[pid]
        if row.get("items") != [f"exile_wilderness:{pid}"]:
            errors.append(f"{pid}: wrong ingredient item")
        if brew not in roads.effects or brew not in roads.homes:
            errors.append(f"{pid}: missing effect or map node {brew}")
        elif not roads.check(pid, row["path"], brew):
            errors.append(f"{pid}: saved path misses {brew}")
    if errors:
        print("\n".join(errors))
        raise SystemExit(1)
    print(f"OK: {len(plants)} rare dye plants reach their assigned brew")


def main():
    if sys.argv[1:] == ["--check"]:
        check()
        return
    if len(sys.argv) > 1:  # a lang file only (a --compose landing of en_us.json)
        merge_names(sys.argv[1])
        return
    roads = alchemy_roads.Roads(os.path.join(CORE, "data/exile_core/exile"))
    ings = {}
    for pid, (_, brew, _) in PLANTS.items():
        ings[pid] = dict(items=[f"exile_wilderness:{pid}"], path=roads.find(pid, brew))
    doc = dict(_comment="The rare dye plants on the Alchemy map (#1585), by mods/exile-wilderness/tools/"
                        "gen_dye_plant_alchemy.py: each is a road into one brew (" +
                        "; ".join(f"{p} to {b}" for p, (_, b, _) in PLANTS.items()) + ").",
               ingredients=ings)
    with open(OUT, "w") as f:
        json.dump(doc, f, indent=2)
        f.write("\n")
    merge_names(os.path.join(CORE, "assets/exile_core/lang/en_us.json"))
    print(len(ings), "dye plants, each a road into its brew")


if __name__ == "__main__":
    main()
