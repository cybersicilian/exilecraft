#!/usr/bin/env python3
"""CC: Tweaked in the pack: Lua computers at Act 3, turtles and the colour tier at Act 4 (#534).

    python3 tools/progression/generators/computers/computers_gen.py [INDEX_DIR]

Writes:
  - docs/progression/ledger/computers.csv (the family's rows; then run tools/progression/build.py --write)
  - datapacks/exile-progression/data/computercraft/recipe/: CC's recipes rewritten to pack materials, and the ones
    the pack has no place for switched off.
With INDEX_DIR (a content index holding CC: Tweaked's jar, tools/progression/index_jars.py) it also reports every
CC recipe this script neither rewrites, switches off nor keeps on purpose, so a CC update can't slip one past.

Materials follow docs/progression/material-roles.md: iron plate for housings, a Create electron tube for the logic,
tin plate as the solder (C10g gives tin the circuit step), copper wire for anything that carries signal, brass plate
for the mechanisms (drive and printer), steel plate for a body under load (the turtle), and a precision mechanism
with the three primary dyes for the colour tier (colour screen, mouse and touch). Gold stays gilding.

Tool turtles take Tinkers tools, any materials and modifiers (Ian, 29 Nov 2026: "work turtles; but genericized to
tinkers tools"). It also writes, from TOOL_JOBS:
  - datapacks/exile-progression/data/exile_core/computercraft/turtle_upgrade/tinkers_<job>.json: one CC tool upgrade
    per job, taking any tool in the job's tag. CC keeps the whole stack, so materials, modifiers, wear and Tinkers'
    own harvest logic carry over.
  - datapacks/exile-progression/data/exile_core/tags/item/turtle_tools[/<job>].json: the job tags, disjoint so one
    tool makes one kind of turtle. They ship beside the upgrades, not in Exile Core: CC builds a creative-tab turtle
    from each upgrade's first item at server start and throws on an empty tag (found 29 Nov 2026). Exile Core's
    TurtleToolDamageMixin reads the umbrella tag: a turtle hits with its tool's own attack damage.
What else the family relies on lives in Exile Core and is edited there, not here:
  - data/exile_core/tags/block/needs_power.json: computers, turtles and the redstone relay emit redstone only with
    a power source beside them (PowerCells, "redstone runs on electricity").
  - data/exile_core/exile/machine_xp/computercraft.json: Engineering for building computers and turtles.
Idempotent.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/computers.csv is kept by hand now. A run on 30 Nov changed 22 files (68+/131- lines).
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/computers.csv"), "generators/computers/computers_gen.py")
import csv
import glob
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))))
DP = os.path.join(ROOT, "datapacks/exile-progression/data/computercraft/recipe")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/computers.csv")
UPGRADES = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/computercraft/turtle_upgrade")
TOOL_TAGS = os.path.join(ROOT, "datapacks/exile-progression/data/exile_core/tags/item")
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
LOADED = [{"type": "neoforge:mod_loaded", "modid": "computercraft"}]
NS = "computercraft"

# Ingredients by role.
I = {"tag": "c:plates/iron"}          # housing
T = {"tag": "c:plates/tin"}           # solder: the circuit step
E = {"item": "create:electron_tube"}  # the logic
G = {"tag": "c:glass_panes"}          # the screen
R = {"tag": "c:dusts/redstone"}       # signal
W = {"tag": "c:wires/copper"}         # carries signal
B = {"tag": "c:plates/brass"}         # mechanism
S = {"tag": "c:plates/steel"}         # body under load
P = {"item": "create:precision_mechanism"}
CHEST = {"tag": "c:chests/wooden"}
COLOUR = {"1": {"tag": "c:dyes/red"}, "2": {"tag": "c:dyes/green"}, "3": {"tag": "c:dyes/blue"}, "P": P}


def item(name):
    return {"item": f"{NS}:{name}"}


def shaped(result, pattern, key, count=1):
    return {"neoforge:conditions": LOADED, "type": "minecraft:crafting_shaped", "category": "redstone",
            "key": key, "pattern": pattern, "result": {"count": count, "id": f"{NS}:{result}"}}


def transform(result, source, pattern, key):
    """CC's transform_shaped: the source's components (computer id, label, fuel, upgrades) carry over."""
    return {"neoforge:conditions": LOADED, "type": f"{NS}:transform_shaped", "category": "redstone",
            "function": [{"type": f"{NS}:copy_components", "from": item(source)}],
            "key": key, "pattern": pattern, "result": {"count": 1, "id": f"{NS}:{result}"}}


REWRITES = {
    # Act 3
    "computer_normal": shaped("computer_normal", ["IGI", "TET", "IRI"], {"I": I, "G": G, "T": T, "E": E, "R": R}),
    "monitor_normal": shaped("monitor_normal", ["IGI", "GEG", "IGI"], {"I": I, "G": G, "E": E}, 4),
    "cable": shaped("cable", [" W ", "WRW", " W "], {"W": W, "R": R}, 6),
    "wired_modem": shaped("wired_modem", ["IWI", "WRW", "IWI"], {"I": I, "W": W, "R": R}),
    "wireless_modem_normal": shaped("wireless_modem_normal", ["IWI", "WXW", "IWI"],
                                    {"I": I, "W": W, "X": {"tag": "c:ender_pearls"}}),
    "disk_drive": shaped("disk_drive", ["III", "BRB", "IRI"], {"I": I, "B": B, "R": R}),
    "printer": shaped("printer", ["III", "BRB", "IDI"], {"I": I, "B": B, "R": R, "D": {"tag": "c:dyes"}}),
    "speaker": shaped("speaker", ["III", "INI", "IWI"], {"I": I, "N": {"item": "minecraft:note_block"}, "W": W}),
    "redstone_relay": shaped("redstone_relay", ["IRI", "RMR", "IRI"], {"I": I, "R": R, "M": item("wired_modem")}),
    "pocket_computer_normal": shaped("pocket_computer_normal", ["IGI", "TET", "III"],
                                     {"I": I, "G": G, "T": T, "E": E}),
    # Act 4: the turtle body, the colour tier, the ender modem
    "turtle_normal": transform("turtle_normal", "computer_normal", ["SSS", "SCS", "SKS"],
                               {"S": S, "C": item("computer_normal"), "K": CHEST}),
    "turtle_advanced": transform("turtle_advanced", "computer_advanced", ["SSS", "SCS", "SKS"],
                                 {"S": S, "C": item("computer_advanced"), "K": CHEST}),
    "computer_advanced_upgrade": transform("computer_advanced", "computer_normal", ["123", " C ", " P "],
                                           {**COLOUR, "C": item("computer_normal")}),
    "pocket_computer_advanced_upgrade": transform("pocket_computer_advanced", "pocket_computer_normal",
                                                  ["123", " C ", " P "], {**COLOUR, "C": item("pocket_computer_normal")}),
    "turtle_advanced_upgrade": transform("turtle_advanced", "turtle_normal", ["123", " C ", " P "],
                                         {**COLOUR, "C": item("turtle_normal")}),
    "monitor_advanced": shaped("monitor_advanced", ["M1M", "2P3", "M M"], {**COLOUR, "M": item("monitor_normal")}, 4),
    "wireless_modem_advanced": shaped("wireless_modem_advanced", ["IWI", "WYW", "IWI"],
                                      {"I": I, "W": W, "Y": {"item": "minecraft:ender_eye"}}),
}

# Tool turtles by job: (job, CC's adjective key, breakable block tag or None, Tinkers tools). The tags are disjoint
# (Tinkers' own pickaxes/axes/shovels tags overlap: the mattock and pickadze are in two), and hold only the tools
# the gear ledger keeps. CC's matching jobs set the breakable tags; mining and felling dig anything, and the tool
# itself decides speed and drops. The multiplier is 1: TurtleToolDamageMixin already counts the tool's damage.
TOOL_JOBS = [
    ("mining", "diamond_pickaxe", None, ["pickaxe", "sledge_hammer", "pickadze", "war_pick"]),
    ("felling", "diamond_axe", None, ["hand_axe", "broad_axe", "mattock", "minotaur_axe"]),
    ("digging", "diamond_shovel", "computercraft:turtle_shovel_harvestable", ["excavator"]),
    ("farming", "diamond_hoe", "computercraft:turtle_hoe_harvestable", ["kama", "scythe"]),
    ("fighting", "diamond_sword", "computercraft:turtle_sword_harvestable", ["dagger", "sword", "cleaver", "swasher"]),
]


def tool_upgrade(job, adjective, breakable):
    body = {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "tconstruct"}],
            "type": "computercraft:tool",
            "adjective": {"translate": f"upgrade.minecraft.{adjective}.adjective"},
            "item": {"tag": f"exile_core:turtle_tools/{job}"},
            "damageMultiplier": 1.0,
            "allowEnchantments": True,
            "consumeDurability": "always"}
    if breakable:
        body["breakable"] = breakable
    return body


def tag(values):
    return {"values": [{"id": v, "required": False} if ":" in v and not v.startswith("#") else v for v in values]}


TOOL_UPGRADES = ["crafting_table", "diamond_axe", "diamond_hoe", "diamond_pickaxe", "diamond_shovel", "diamond_sword"]
OFF_RECIPES = (
    ["computer_command", "skull_cloudy", "skull_dan200",
     "computer_advanced", "pocket_computer_advanced"]  # the colour tier is made only by upgrading the plain one
    + [f"{tier}/minecraft/{u}" for tier in ("turtle_normal", "turtle_advanced") for u in TOOL_UPGRADES]
)
# CC's own recipes that stay as they are (dynamic or conversion recipes, upgrades the pack can reach).
KEPT = {"wired_modem_full_from", "wired_modem_full_to", "disk", "colour", "clear_colour", "printed_book",
        "printed_pages", "pocket_computer_upgrade", "turtle_upgrade",
        "turtle_normal_overlays/rainbow_flag", "turtle_normal_overlays/trans_flag",
        "turtle_advanced_overlays/rainbow_flag", "turtle_advanced_overlays/trans_flag"}
KEPT |= {f"disk_{n}" for n in range(1, 17)}
KEPT |= {f"{t}/{NS}/{u}" for t in ("turtle_normal", "turtle_advanced", "pocket_normal", "pocket_advanced")
         for u in ("speaker", "wireless_modem_normal", "wireless_modem_advanced")}

ST = "exile:engineering_bench"
G3 = "Engineering 15 at the engineering bench"
G4 = "Engineering 22 at the engineering bench"
COLOUR_GATE = f"{G4}; the plain one with red, green and blue dyes and a precision mechanism"
TOOLS_NOTE = ("A Tinkers tool beside the turtle in a crafting grid (CC's upgrade recipe), or turtle.equipLeft(): "
              "pickaxe, sledge hammer, pickadze or war pick mines; hand axe, broad axe, mattock or minotaur axe "
              "fells; excavator digs; kama or scythe farms; dagger, sword, cleaver or swasher fights. The turtle keeps "
              "the whole tool (materials, modifiers, wear) and hits with its attack damage (TurtleToolDamageMixin)")

COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by",
        "notes"]
# Globs first, specific rows after them (later rows win in build.py).
ROWS = [
    (NS, f"{NS}:pocket_computer_*", "Pocket computer states and colours", "item", "3",
     "The pocket computer's own forms", ST, "engineering", "15", "keep", "none", "", "Model and state variants"),
    (NS, f"{NS}:computer_normal", "Computer", "block", "3",
     f"{G3}; iron plates, a glass pane, tin plates, an electron tube and redstone", ST, "engineering", "15",
     "recipe", "datapack", "", "Lua; reads and drives Create's speed controllers, gearshifts, gauges, display links, "
     "stations, signals and stock tickers through Create's own peripherals. Redstone out needs power (needs_power)"),
    (NS, f"{NS}:monitor_normal", "Monitor", "block", "3", f"{G3}; iron plates, glass panes, an electron tube; 4 per craft",
     ST, "engineering", "15", "recipe", "datapack", "", "The in-world screen (#38): a wall of monitors, no menu"),
    (NS, f"{NS}:cable", "Networking Cable", "block", "3", f"{G3}; copper wire and redstone; 6 per craft", ST,
     "engineering", "15", "recipe", "datapack", "", "Carries data only, never FE: power stays on the four wires"),
    (NS, f"{NS}:wired_modem", "Wired Modem", "block", "3", f"{G3}; iron plates, copper wire, redstone", ST,
     "engineering", "15", "recipe", "datapack", "",
     "Puts any block on the network; Oritech, Create vaults and tanks show as CC's generic energy, item and fluid "
     "peripherals"),
    (NS, f"{NS}:wired_modem_full", "Wired Modem (full block)", "block", "3", "Converted from the wired modem", "", "",
     "", "keep", "none", "", ""),
    (NS, f"{NS}:wireless_modem_normal", "Wireless Modem", "block", "3", f"{G3}; iron plates, copper wire, an ender pearl",
     ST, "engineering", "15", "recipe", "datapack", "", "Rednet over a short range; also a pocket and turtle upgrade"),
    (NS, f"{NS}:disk_drive", "Disk Drive", "block", "3", f"{G3}; iron and brass plates, redstone", ST, "engineering",
     "15", "recipe", "datapack", "", ""),
    (NS, f"{NS}:disk", "Floppy Disk", "item", "3", "Paper, redstone and a dye (CC's own recipe)", "", "", "", "keep",
     "none", "", ""),
    (NS, f"{NS}:treasure_disk", "Treasure Disk", "item", "3", "CC's built-in programs; never crafted", "", "", "",
     "keep", "none", "", ""),
    (NS, f"{NS}:printer", "Printer", "block", "3", f"{G3}; iron and brass plates, redstone, a dye", ST, "engineering",
     "15", "recipe", "datapack", "", "Pages and books a program writes: town notices, ledgers, maps in text"),
    (NS, f"{NS}:printed_page", "Printed Page", "item", "3", "Printed by a printer", f"{NS}:printer", "", "", "keep",
     "none", "", ""),
    (NS, f"{NS}:printed_pages", "Printed Pages", "item", "3", "Pages and string", "", "", "", "keep", "none", "", ""),
    (NS, f"{NS}:printed_book", "Printed Book", "item", "3", "Pages, leather and string", "", "", "", "keep", "none",
     "", "Reads on a lectern (computercraft:lectern)"),
    (NS, f"{NS}:lectern", "Lectern with a printed book", "block", "3", "A printed book on a lectern", "", "", "",
     "keep", "none", "", ""),
    (NS, f"{NS}:speaker", "Speaker", "block", "3", f"{G3}; iron plates, a note block, copper wire", ST, "engineering",
     "15", "recipe", "datapack", "", "Also a pocket and turtle upgrade"),
    (NS, f"{NS}:redstone_relay", "Redstone Relay", "block", "3", f"{G3}; iron plates, redstone, a wired modem", ST,
     "engineering", "15", "recipe", "datapack", "", "Redstone at a distance; needs power to emit (needs_power)"),
    (NS, f"{NS}:pocket_computer_normal", "Pocket Computer", "item", "3",
     f"{G3}; iron plates, a glass pane, tin plates, an electron tube", ST, "engineering", "15", "recipe", "datapack",
     "", "Takes a wireless modem or speaker by CC's upgrade recipe"),
    (NS, f"{NS}:turtle_normal", "Turtle", "block", "4", f"{G4}; a computer in a steel body with a chest", ST,
     "engineering", "22", "recipe", "datapack", "",
     "Moves, places, sorts and scouts; takes a modem, a speaker, or a Tinkers tool to mine, fell, dig, farm or "
     "fight (mechanic:turtle_tool_upgrades)"),
    (NS, f"{NS}:computer_advanced", "Advanced Computer", "block", "4", COLOUR_GATE, ST, "engineering", "22", "recipe",
     "datapack", "", "Colour, mouse and touch: a verb of its own, not a bigger number. Gold stays gilding"),
    (NS, f"{NS}:monitor_advanced", "Advanced Monitor", "block", "4",
     f"{G4}; four monitors, the three dyes and a precision mechanism; 4 per craft", ST, "engineering", "22", "recipe",
     "datapack", "", "Colour and touch"),
    (NS, f"{NS}:pocket_computer_advanced", "Advanced Pocket Computer", "item", "4", COLOUR_GATE, ST, "engineering",
     "22", "recipe", "datapack", "", ""),
    (NS, f"{NS}:turtle_advanced", "Advanced Turtle", "block", "4",
     f"{G4}; an advanced computer in a steel body, or a turtle with the three dyes and a precision mechanism", ST,
     "engineering", "22", "recipe", "datapack", "", "Colour terminal; same upgrades as the turtle"),
    (NS, f"{NS}:wireless_modem_advanced", "Ender Modem", "block", "4", f"{G4}; iron plates, copper wire, an eye of ender",
     ST, "engineering", "22", "recipe", "datapack", "", "Rednet without range limit, across dimensions"),
    (NS, f"{NS}:computer_command", "Command Computer", "block", "-", "none", "", "", "", "cut", "datapack",
     "operators' commands", "Needs a command block; creative only"),
    (NS, "recipe:computercraft:skull_*", "Player-head easter eggs", "recipe", "-", "none", "", "", "", "cut",
     "datapack", "none", "A monitor or command computer into a named player head"),
    (NS, "mechanic:turtle_tool_upgrades", "Mining, felling, digging, farming and fighting turtles", "mechanic", "4",
     "A turtle and a Tinkers tool", "", "", "", "hook", "core-hook", "", TOOLS_NOTE + ". CC's diamond tool "
     "upgrades stay registered but their display recipes are off: the tools are cut (rule 6)"),
    (NS, "mechanic:crafting_turtle", "Crafting turtle", "mechanic", "-", "none", "", "", "", "cut", "datapack",
     "create:mechanical_crafter", "CC makes it from the crafting table, which is cut (#170); its display recipes are off"),
    (NS, "mechanic:create_peripherals", "Create peripherals", "mechanic", "3",
     "A computer or wired modem beside Create's speed controller, sequenced gearshift, gauges, display link, nixie "
     "tube, station, signal, track observer, stock ticker, packager, frogport or postbox", "", "", "", "keep", "none",
     "", "Create 6 ships them; nothing to add"),
    (NS, "mechanic:redstone_on_power", "Computer redstone runs on electricity", "mechanic", "3",
     "A charged cell, wire or FE block beside the computer, turtle or relay", "", "", "", "hook", "core-hook", "",
     "exile_core:needs_power tag (PowerCells); no code"),
]

# Rule 2 and the README's "settle each piece": every kept piece names its one verb (Rules every family follows,
# applied 29 Nov 2026). Prepended to the row's notes as "Verb: ...".
VERBS = {
    f"{NS}:computer_normal": "runs a program against the blocks beside it",
    f"{NS}:monitor_normal": "shows a program's output in the world, a screen built from blocks",
    f"{NS}:cable": "carries a program's data to blocks far away",
    f"{NS}:wired_modem": "puts any block on a computer's network as a peripheral",
    f"{NS}:wired_modem_full": "the wired modem as a full block (CC's conversion recipe)",
    f"{NS}:wireless_modem_normal": "sends rednet messages between computers without a cable",
    f"{NS}:disk_drive": "moves programs and files between computers on a floppy",
    f"{NS}:disk": "carries a program from one computer to another",
    f"{NS}:treasure_disk": "brings CC's sample programs, found as loot",
    f"{NS}:printer": "puts a program's text on paper",
    f"{NS}:printed_page": "text a program wrote, kept in the world",
    f"{NS}:printed_pages": "printed pages bound with string",
    f"{NS}:printed_book": "printed pages bound into a book that reads on a lectern",
    f"{NS}:lectern": "shows a printed book on a lectern",
    f"{NS}:speaker": "plays sounds and audio a program chooses",
    f"{NS}:redstone_relay": "gives a computer redstone sides at the far end of a cable",
    f"{NS}:pocket_computer_normal": "a computer you carry: rednet and programs on the move",
    f"{NS}:pocket_computer_*": "the pocket computer's model and state forms",
    f"{NS}:turtle_normal": "a program that moves and acts in the world, and works with a tool it carries",
    f"{NS}:computer_advanced": "colour and mouse: menus and images a plain computer can't show",
    f"{NS}:monitor_advanced": "touch: a monitor wall becomes a control panel",
    f"{NS}:pocket_computer_advanced": "colour and mouse in the hand",
    f"{NS}:turtle_advanced": "colour and mouse on a turtle",
    f"{NS}:wireless_modem_advanced": "rednet without a range limit, across dimensions",
    "mechanic:turtle_tool_upgrades": "selective, programmed work: a turtle digs, fells, farms or fights only where "
                                     "its program says, where Create's drills, saws and harvesters clear a fixed "
                                     "pattern",
    "mechanic:create_peripherals": "a program reads and drives Create's own blocks",
}


def with_verb(row):
    verb = VERBS.get(row[1])
    if not verb:
        return row
    notes = row[-1]
    return (*row[:-1], f"Verb: {verb}." + (f" {notes}" if notes else ""))


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def unhandled(index_dir):
    ids = set()
    for f in glob.glob(os.path.join(index_dir, "cc-tweaked*.json")):
        ids |= {k.split(":", 1)[1] for k in json.load(open(f, encoding="utf-8")).get("recipes", {})
                if k.startswith(NS + ":")}
    if not ids:
        return None
    return sorted(ids - set(REWRITES) - set(OFF_RECIPES) - KEPT)


def main(argv):
    for name, body in REWRITES.items():
        write_json(os.path.join(DP, name + ".json"), body)
    for name in OFF_RECIPES:
        write_json(os.path.join(DP, name + ".json"), OFF)
    for job, adjective, breakable, tools in TOOL_JOBS:
        write_json(os.path.join(UPGRADES, f"tinkers_{job}.json"), tool_upgrade(job, adjective, breakable))
        write_json(os.path.join(TOOL_TAGS, "turtle_tools", job + ".json"), tag([f"tconstruct:{t}" for t in tools]))
    write_json(os.path.join(TOOL_TAGS, "turtle_tools.json"), tag([f"#exile_core:turtle_tools/{j[0]}" for j in TOOL_JOBS]))
    with open(LEDGER, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f)
        w.writerow(COLS)
        w.writerows(with_verb(r) for r in ROWS)
    print(f"{len(REWRITES)} CC recipes rewritten, {len(OFF_RECIPES)} switched off, {len(TOOL_JOBS)} Tinkers turtle "
          f"upgrades; {len(ROWS)} ledger rows")
    if argv:
        left = unhandled(argv[0])
        if left is None:
            print("no CC: Tweaked jar in", argv[0])
            return 1
        if left:
            print("CC recipes this script does not handle:", ", ".join(left))
            return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
