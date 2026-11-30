#!/usr/bin/env python3
"""Fit Clay Soldiers (our NeoForge 1.21.1 port, mods/clay-soldiers) in as Summoning's warband. Safe to re-run.

    python3 -I tools/progression/generators/_waves/fit_wave_1130_clay.py --index DIR

DIR is a content index holding the port's resources (index_jars.py over mods/clay-soldiers/src/main/resources or its
dist jar). Writes the soldier and horse recipes (common ink animates the clay), the automata ledger rows, the magic
matrix entry, and fit_wave_1130_clay.json beside this file (every file written, for staging by path).

The calls are in docs/progression/design-calls-mod-wave-1130.md. In short:
  - Verb: a warband, the swarm beside the few constructs. Small clay soldiers you set down from a doll; they arm
    themselves from what lies on the ground (a stick, flint, leather, wool, glowstone) and fight. The port's owner layer
    makes a soldier you placed fight your foes and follow you; colours still fight each other (the tabletop war).
  - Act 1, Summoning 1, at the workbench: a block of clay and a common ink (Act 1, Arcana 5) make four. The ink is the
    word written on the clay, so a soldier that dies and falls as a brick doll is written again with another ink (for
    upstream's ghast tear, which is Act 4). Soul sand leaves the horse recipes the same way.
  - Exile Core: Summoning sets the warband's size (4, and one more every ten levels: combat/Warband), and a hostile a
    soldier kills pays its owner Summoning (exile_core:minion_kill). The Command Post orders them (commandable tag).
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as w  # noqa: E402

DP, NS = w.DP, "clay"
REPORT = os.path.join(HERE, "fit_wave_1130_clay.json")
LANG = os.path.join(w.ROOT, "mods/clay-soldiers/src/main/resources/assets/clay/lang/en_us.json")
INK = {"item": "irons_spellbooks:common_ink"}
IF = [{"type": "neoforge:mod_loaded", "modid": NS}, {"type": "neoforge:mod_loaded", "modid": "irons_spellbooks"}]
COLOURS = ["red", "yellow", "green", "blue", "orange", "magenta", "lightblue", "lime", "pink", "cyan", "purple",
           "brown", "black", "gray", "white"]
# horse id -> its body block (upstream's recipes: "DSD / D D", S the soul sand)
HORSES = {"dirt": "minecraft:dirt", "sand": "#minecraft:sand", "gravel": "minecraft:gravel",
          "grassy": "minecraft:short_grass", "snowy": "minecraft:snow_block", "lapis": "minecraft:lapis_block",
          "carrot": "minecraft:carrot", "clay": "minecraft:clay", "soul_sand": "minecraft:soul_sand",
          "cake": "minecraft:cake"}
DISRUPTOR_CUT = {"disruptor/terracotta": "the clay disruptor; the same sweep with more uses is a number (rule 2)",
                 "disruptor/obsidian": "the clay disruptor; an unbreakable sweep is a number (rule 2)"}


def jar(idx):
    for f in sorted(os.listdir(idx)):
        if f.startswith(("clay", "resources")) and f.endswith(".json"):
            d = json.load(open(os.path.join(idx, f), encoding="utf-8"))
            if any(i.startswith(NS + ":") for i in d.get("items", [])):
                return d
    sys.exit(f"no clay index in {idx}")


def write_recipes():
    w.write(os.path.join(DP, NS, "recipe/soldier/soldier.json"), {
        "type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "minecraft:clay"}, INK],
        "result": {"count": 4, "id": f"{NS}:soldier/clay"}, "neoforge:conditions": IF})
    for kind in ("soldier", "horse"):
        w.write(os.path.join(DP, NS, f"recipe/{kind}/revived_clay.json"), {
            "type": "minecraft:crafting_shapeless", "category": "misc",
            "ingredients": [{"item": f"{NS}:{kind}/brick"}, INK],
            "result": {"count": 1, "id": f"{NS}:{kind}/clay"}, "neoforge:conditions": IF})
    for horse, body in HORSES.items():
        w.write(os.path.join(DP, NS, f"recipe/horse/{horse}.json"), {
            "type": "minecraft:crafting_shaped", "category": "misc",
            "key": {"D": {"tag": body[1:]} if body.startswith("#") else {"item": body}, "S": INK}, "pattern": ["DSD", "D D"],
            "result": {"count": 2, "id": f"{NS}:horse/{horse}"}, "neoforge:conditions": IF})
    w.write_rules(NS, outputs_=[f"{NS}:{p}" for p in DISRUPTOR_CUT])


def rows_for(d):
    known, rows = set(w.ids(d)), []
    lang = json.load(open(LANG, encoding="utf-8"))
    name = lambda p: lang.get(f"item.{NS}.{p.replace('/', '.')}") or p.replace("/", " ").replace("_", " ").title()  # noqa: E731
    kind = lambda p: w.kind_of(d, f"{NS}:{p}")  # noqa: E731
    gate = dict(station="exile:workbench", skill="summoning", level=1)
    rows.append(w.row(NS, f"{NS}:soldier/clay", name("soldier/clay"), kind("soldier/clay"), 1,
                      "Summoning 1; a block of clay and a common ink make four", **gate, change="recipe",
                      mech="datapack", notes="Keep. Verb: the warband, Summoning's swarm. Placed soldiers are yours: "
                      "they fight your foes, follow you, take orders from the Command Post, and pay you Summoning for "
                      "each hostile they kill. Summoning sets how many you field (4, +1 every ten levels)"))
    for c in COLOURS:
        p = f"soldier/{c}"
        rows.append(w.row(NS, f"{NS}:{p}", name(p), kind(p), 1, "A clay soldier and a dye", **gate,
                          notes="Keep: a team colour. Colours fight each other (the tabletop war); your own soldiers "
                          "of any colour never fight you or each other"))
    rows.append(w.row(NS, f"{NS}:soldier/brick", name("soldier/brick"), kind("soldier/brick"), 1,
                      "Dropped (with its doll) by a soldier that burns", change="recipe", mech="datapack", notes="Keep: the "
                      "fired soldier. Written again with a common ink (upstream: a ghast tear, Act 4)"))
    for horse in HORSES:
        p = f"horse/{horse}"
        rows.append(w.row(NS, f"{NS}:{p}", name(p), kind(p), 1, "Its block and a common ink make two", **gate,
                          change="recipe", mech="datapack", notes="Keep: a soldier's mount; its block is its look"))
    rows.append(w.row(NS, f"{NS}:horse/brick", name("horse/brick"), kind("horse/brick"), 1,
                      "Dropped (with its doll) by a horse that burns", change="recipe", mech="datapack",
                      notes="Keep: the fired horse, written again with a common ink"))
    rows.append(w.row(NS, f"{NS}:disruptor/clay", name("disruptor/clay"), kind("disruptor/clay"), 1,
                      "Clay, sticks and redstone", station="exile:workbench", notes="Keep. Verb: sweeps your soldiers "
                      "and unowned ones within 16 blocks back into dolls: the end of a battle, or a recall. Never "
                      "another player's (the port)"))
    for p, rb in DISRUPTOR_CUT.items():
        rows.append(w.cut_row(NS, f"{NS}:{p}", name(p), kind(p), f"{NS}:disruptor/clay", rb))
    rows.append(w.row(NS, "mechanic:clay:upgrades", "Soldier upgrades from the ground", "mechanic", 1,
                      "Items lying near a soldier", notes="Keep: a soldier picks up a stick (+2 attack), flint on a "
                      "stick (+1), leather (armour), wool on leather, glowstone (glows), and the port's other upgrade "
                      "items. Toy gear on a doll, not player gear (rule 6 is the player's)"))
    for i in sorted(known - {r["item"] for r in rows}):
        rows.append(w.row(NS, i, name(i.split(":")[1]), kind(i.split(":")[1]), 0, "No recipe ships", change="hide",
                          mech="datapack", notes="Technical or creative-only (#1050 checks it)"))
    return rows


def write_matrix():
    w.write_matrix("magic", NS, {"name": "Clay Soldiers (Friendsgiving port)", "subsystems": {"warband": w.sub(
        "The warband", "fight", 1,
        "Summoning's swarm: clay soldiers you set down, arm from the ground and send against your foes.",
        [w.take("irons_spellbooks:scribing", "part", "common ink writes the word on the clay"),
         w.take("exile_core:skills", "gate", "Summoning sets the warband's size; kills train it")],
        leaf="fight: nothing is made from it; the Command Post orders them (exile_command commandable tag)")}})


def main(argv):
    if "--index" not in argv:
        print(__doc__.strip().splitlines()[2].strip()); return 2
    d = jar(argv[argv.index("--index") + 1])
    w.WRITTEN.clear()
    rows = rows_for(d)
    w.write_ledger("automata", rows, {NS})
    write_recipes()
    write_matrix()
    json.dump({"written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"rows": len(rows)}), "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
