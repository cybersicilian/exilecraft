#!/usr/bin/env python3
"""Brewin' and Chewin' in the pack: the keg is the fermenter for drinks, cheese and preserves (docs/guns-and-brewing.md).

    python3 tools/progression/generators/brewing/brewing_gen.py JAR_OR_DIR

JAR_OR_DIR is Brewin' and Chewin's jar (or the folder it was unzipped into). Writes:
  - docs/progression/ledger/brewing.csv (the family's rows; then run tools/progression/build.py --write)
  - datapacks/exile-progression/data/brewinandchewin/:
      every BnC recipe that names a vanilla item a `#c:` tag covers, rewritten onto the tag (rule 7);
      the keg's jerky removed (Twilight Forest's drying rack makes the pack's jerky; strongroot ale takes #c:foods/jerky);
      three fluid tags fixed (scarlet cheese listed flaxen cheese's flowing fluid; grenadine and rum listed their
      source twice and missed the flowing one).
Heat: campfires already count (#farmersdelight:heat_sources holds #minecraft:campfires); Exile Core adds its pit kiln
in its own resources. Drinks as fluids (spout, drain, keg pouring) come from tools/beverages/gen_beverages.py.
Idempotent.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/brewing.csv is kept by hand now. A run on 30 Nov changed 3 files (38+/75- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/brewing.csv"), "generators/brewing/brewing_gen.py")
import csv
import json
import os
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data/brewinandchewin")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/brewing.csv")
NS = "brewinandchewin"
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}

# Vanilla items a pack tag covers (NeoForge's own `c:` tags unless noted); recipes take the tag instead.
TAGS = {
    "minecraft:wheat": "c:crops/wheat", "minecraft:wheat_seeds": "c:seeds/wheat",
    "minecraft:iron_ingot": "c:ingots/iron", "minecraft:iron_nugget": "c:nuggets/iron",
    "minecraft:string": "c:strings", "minecraft:coal_block": "c:storage_blocks/coal", "minecraft:egg": "c:eggs",
    "minecraft:bread": "c:foods/bread", "minecraft:bone": "c:bones", "minecraft:glowstone_dust": "c:dusts/glowstone",
    "minecraft:nether_wart": "c:crops/nether_wart", "minecraft:sugar_cane": "c:crops/sugar_cane",
    "brewinandchewin:jerky": "c:foods/jerky",  # Twilight Forest's jerkies
}
REMOVE = {"fermenting/jerky"}
FLUID_TAGS = ("scarlet_cheese", "glittering_grenadine", "saccharine_rum")

K1 = "exile:kitchen"
KEG = "brewinandchewin:keg"
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]


def row(item, name, kind, act, gate, station="", skill="", level="", change="keep", mech="none", rep="", notes=""):
    return (NS, item, name, kind, str(act), gate, station, skill, str(level), change, mech, rep, notes)


def drink(item, name, act, base, adds, temp=""):
    lv = {1: 5, 2: 10, 4: 22, 7: 46}[act]
    gate = f"Fermented in the keg from {base} with {adds}" + (f"; {temp}" if temp else "")
    return row(f"{NS}:{item}", name, "item", act, gate, KEG, "cooking", lv, "recipe", "datapack", "",
               "Also a fluid (250 mB a tankard); spout, drain and keg pour it (Exile Core beverages)")


# Earlier rows are globs; later rows win (build.py): the fallback first, then what has its own place.
ROWS = [
    row(f"{NS}:*", "", "item", 1, "Fallback: Act 1 kitchen and keg, Cooking 5", K1, "cooking", 5,
        notes="Fallback for every Brewin' and Chewin' id; specific rows below"),
    row(KEG, "Keg", "block", 1, "Planks, iron hoops (#c:ingots/iron) and a honeycomb seal", "exile:carpentry_bench",
        "construction", 5, "recipe", "datapack", "",
        "The fermenter: four ingredients and a base fluid, temperature from #farmersdelight:heat_sources (lit campfires, "
        "the pit kiln) minus #brewinandchewin:freeze_sources within 2 blocks. Broken, it keeps its contents (sealed "
        "storage). Pipes and spouts reach its tank. Iron, not copper: iron is the infrastructure metal (material roles)"),
    row(f"{NS}:tankard", "Tankard", "item", 1, "Planks and iron nuggets, 4 a craft", "exile:carpentry_bench",
        "construction", 5, "recipe", "datapack", "", "The container every keg drink is served in"),
    row(f"{NS}:ice_crate", "Ice Crate", "block", 1, "Packed ice (Act 1), string and planks", "exile:carpentry_bench",
        "construction", 5, "recipe", "datapack", "", "A freeze source: cools a keg"),
    row(f"{NS}:heating_cask", "Heating Cask", "block", 4, "Blaze powder (Blazing heat, Act 4), magma and coal blocks",
        "exile:carpentry_bench", "construction", 22, "recipe", "datapack", "",
        "A heat source that needs no fire; until then a brewer's campfires and kilns warm the keg"),
    row(f"{NS}:coaster", "Coaster", "block", 1, "Canvas", "exile:loom", "tailoring", 1, notes="Decor: shows drinks"),
    row(f"{NS}:beer_tankard", "Beer tankard (model)", "item", 1, "No source", change="hide",
        notes="A display model item"),
    row(f"{NS}:glittering_grenadine_model", "Grenadine (model)", "item", 1, "No source", change="hide",
        notes="A display model item"),
    drink("beer", "Beer", 1, "water", "wheat, wheat seeds and a brown mushroom"),
    drink("vodka", "Vodka", 1, "water", "potato, wheat and wheat seeds"),
    drink("rice_wine", "Rice Wine", 1, "water", "rice and a brown mushroom"),
    drink("mead", "Mead", 1, "honey", "wheat, wheat seeds and sweet berries"),
    drink("egg_grog", "Egg Grog", 1, "milk", "egg, cabbage and sugar"),
    drink("strongroot_ale", "Strongroot Ale", 1, "beer", "beetroot, potato, mushroom and any jerky"),
    drink("saccharine_rum", "Saccharine Rum", 1, "mead", "sweet berries, sugar cane and melon", "warm"),
    drink("pale_jane", "Pale Jane", 1, "rice wine", "honey, tree bark, lily of the valley and sugar", "warm"),
    drink("salty_folly", "Salty Folly", 1, "vodka", "sea pickle, dried kelp and seagrass", "cold"),
    drink("bloody_mary", "Bloody Mary", 1, "vodka", "tomato, cabbage and sweet berries", "warm"),
    drink("dread_nog", "Dread Nog", 2, "egg grog", "an ominous bottle (raid captains, Act 2), turtle egg and spider eye",
          "frigid"),
    drink("glittering_grenadine", "Glittering Grenadine", 4, "water",
          "glow berries, glow ink and glowstone dust (the Nether, Act 4)", "cold"),
    drink("red_rum", "Red Rum", 4, "bloody mary", "crimson fungus, nether wart, spider eye and shroomlight", "hot"),
    drink("steel_toe_stout", "Steel-Toe Stout", 4, "strongroot ale", "iron, crimson fungus, nether wart and wheat",
          "frigid"),
    drink("withering_dross", "Withering Dross", 7, "salty folly",
          "a wither rose (a mob the Wither slew, Act 7), ink, nether wart and bone", "hot"),
    row(f"{NS}:kombucha", "Kombucha", "item", 1, "No source: its recipe needs Farmer's Respite, not in the pack",
        change="hide", notes="Its fluid stays registered; nothing makes it"),
    row(f"{NS}:jerky", "Jerky", "item", 0, "merged", change="merge", mech="datapack", rep="#c:foods/jerky",
        notes="Twilight Forest's drying rack makes the pack's jerky (one way each); the keg recipe is removed and "
              "strongroot ale takes any #c:foods/jerky"),
    row(f"{NS}:unripe_flaxen_cheese_wheel", "Unripe Flaxen Cheese Wheel", "block", 1,
        "1000 mB of flaxen cheese (milk, mushroom, pumpkin seeds, sugar; warm) poured onto a honeycomb", KEG, "cooking", 5,
        notes="Ripens in place into the wheel; cut with a dagger on the board into wedges"),
    row(f"{NS}:flaxen_cheese_*", "Flaxen cheese wheel and wedge", "item", 1, "Ripened from the unripe wheel", KEG,
        "cooking", 5, notes="The pack's cheese (Tinkers' cheese is cut for it)"),
    row(f"{NS}:unripe_scarlet_cheese_wheel", "Unripe Scarlet Cheese Wheel", "block", 4,
        "1000 mB of scarlet cheese (milk, crimson fungus, nether wart; hot) poured onto a honeycomb", KEG, "cooking", 22),
    row(f"{NS}:scarlet_cheese_*", "Scarlet cheese wheel and wedge", "item", 4, "Ripened from the unripe wheel", KEG,
        "cooking", 22),
    row(f"{NS}:scarlet_pierogi", "Scarlet Pierogi", "item", 4, "Scarlet cheese at the cooking pot", K1, "cooking", 22),
    row(f"{NS}:fiery_fondue*", "Fiery Fondue pot and serving", "block", 4, "Scarlet cheese wheel at the cooking pot",
        K1, "cooking", 22, notes="A feast block: served by the bowl"),
    row(f"{NS}:horror_lasagna", "Horror Lasagna", "item", 4, "Scarlet and any cheese at the cooking pot", K1, "cooking",
        22),
    row(f"recipe:{NS}:fermenting/*", "Keg fermenting", "recipe", 1, "The keg, at its recipe's temperature", KEG, "cooking",
        5, "recipe", "datapack", "", "Vanilla items a #c: tag covers now take the tag; Cooking XP when a ferment finishes"),
    row(f"recipe:{NS}:pouring/*", "Keg pouring", "recipe", 1, "A container used on the keg, or its screen", KEG,
        notes="250 mB a serving, the same as a spout; Exile Core's beverage table adds the pack's other drinks"),
    row(f"mechanic:{NS}:keg_temperature", "Keg temperature", "mechanic", 1,
        "Heat sources minus freeze sources in a 5x5x5 cube, plus biome and dimension", KEG, change="retag",
        mech="datapack", notes="Exile Core's pit kiln joins #farmersdelight:heat_sources (lit only); campfires were in"),
    row(f"fluid:{NS}:*", "Brewin' and Chewin' fluids", "fluid", 1, "Fermented in the keg", KEG, change="retag",
        mech="datapack", notes="Fluid tags for scarlet cheese, grenadine and saccharine rum fixed"),
    row(f"effect:{NS}:*", "Tipsy, Intoxication, Raging, Sweet Heart", "effect", 1, "Drinking", change="keep",
        notes="Intoxication's saturation block is moot (Exile Core keeps saturation at 0); Tipsy is ale's small buff "
              "and cost"),
]


class Jar:
    """Reads the data files of a jar or an unzipped jar folder."""

    def __init__(self, path):
        self.zip = zipfile.ZipFile(path) if os.path.isfile(path) else None
        self.dir = None if self.zip else path

    def names(self):
        if self.zip:
            return self.zip.namelist()
        return [os.path.relpath(os.path.join(d, f), self.dir).replace(os.sep, "/")
                for d, _, fs in os.walk(self.dir) for f in fs]

    def json(self, name):
        raw = self.zip.read(name) if self.zip else open(os.path.join(self.dir, name), "rb").read()
        return json.loads(raw)


def retag(node):
    """The node with every {"item": X} a pack tag covers turned into {"tag": T}; also returns whether it changed."""
    if isinstance(node, list):
        out = [retag(n) for n in node]
        return [o for o, _ in out], any(c for _, c in out)
    if isinstance(node, dict):
        if set(node) == {"item"} and node["item"] in TAGS:
            return {"tag": TAGS[node["item"]]}, True
        changed, out = False, {}
        for k, v in node.items():
            if k in ("result", "results", "output"):
                out[k] = v
                continue
            out[k], c = retag(v)
            changed |= c
        return out, changed
    return node, False


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def main(argv):
    if not argv:
        print(__doc__)
        return 2
    jar = Jar(argv[0])
    prefix = f"data/{NS}/recipe/"
    recipes = sorted(n for n in jar.names() if n.startswith(prefix) and n.endswith(".json"))
    if not recipes:
        print("no Brewin' and Chewin' recipes in", argv[0])
        return 1
    rewritten, removed = 0, 0
    for name in recipes:
        rid = name[len(prefix):-5]
        out = os.path.join(DP, "recipe", rid + ".json")
        if rid in REMOVE:
            write_json(out, OFF)
            removed += 1
            continue
        body, changed = retag(jar.json(name))
        if changed:
            write_json(out, body)
            rewritten += 1
        elif os.path.exists(out):
            os.remove(out)
    missing = REMOVE - {n[len(prefix):-5] for n in recipes}
    if missing:
        print("recipes to remove are not in the jar:", sorted(missing))
        return 1
    for fluid in FLUID_TAGS:
        write_json(os.path.join(DP, "tags/fluid", fluid + ".json"),
                   {"replace": True, "values": [f"{NS}:{fluid}", f"{NS}:flowing_{fluid}"]})
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(COLS)
        w.writerows(ROWS)
    print(f"{rewritten} recipes retagged, {removed} removed, {len(FLUID_TAGS)} fluid tags fixed; {len(ROWS)} ledger rows")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
