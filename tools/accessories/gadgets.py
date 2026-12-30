#!/usr/bin/env python3
"""Wings, jetpacks and grappling hooks (docs/accessories-catalogue.md; Ian, 2026-12-18: "Wings, grappling hooks, and
jetpacks are all necessaries"): the words and recipes of the three families.

What each piece does, and its numbers, are Java (libs/exile-rules/.../gadget/Wings.java, Jetpacks.java, Hooks.java);
this table gives each its name, its line, its recipe and its ledger row, and writes them out:

    python3 tools/accessories/gadgets.py           # write models, recipes, tags, lang, ledger rows, the doc's tables
    python3 tools/accessories/gadgets.py --check   # exit 1 if any of those is stale, or the table and the rules differ

Lang, the ledger and the progression table are shared files: only this script's own keys and rows are added or
changed in them, the rest is left byte for byte.
"""
from __future__ import annotations

import argparse
from collections.abc import Sequence
import csv
import io
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/progression"))
import big_recipes as grids  # noqa: E402

RULES = ROOT / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/gadget"
RES = ROOT / "mods/exile-core/src/main/resources"
LANG = RES / "assets/exile_core/lang/en_us.json"
LEDGER = ROOT / "docs/progression/ledger/accessories.csv"
PROGRESSION = RES / "data/exile_core/exile/progression/accessories.json"
DOC = ROOT / "docs/accessories-catalogue.md"
BEGIN, END = "<!-- gadgets:begin -->", "<!-- gadgets:end -->"

# id: (name, its line, the game it answers, recipe pattern, recipe key, made of (for the ledger))
Piece = tuple[str, str, str, list[str], dict[str, str], str]

WINGS: dict[str, Piece] = {
    "waxwing_pinions": ("Waxwing Pinions", "", "Terraria's first wings; Icarus",
                        ["FHF", "FSF", "F F"], {"F": "#c:feathers", "H": "#exile_core:comb_wax", "S": "#c:rods/wooden"},
                        "Feathers sealed with Beeswax or Amberwax on a wooden rod"),
    "duskmoth_wings": ("Duskmoth Wings", "In the dark, a climb costs half the stamina", "Hollow Knight's Mothwing Cloak",
                       ["PSP", "PTP"],
                       {"P": "minecraft:phantom_membrane", "S": "ars_nouveau:magebloom_fiber", "T": "#c:rods/wooden"},
                       "Phantom membranes bound with Magebloom Fiber on a wooden rod"),
    "samara_wings": ("Samara Wings", "No fall harms you, wings spread or not", "Terraria's Leaf Wings; the Deku Leaf",
                     ["LSL", "LTL", "L L"], {"L": "#minecraft:leaves", "S": "#c:strings", "T": "#c:rods/livingwood"},
                     "Leaves tied to a Livingwood Twig with cordage"),
    "cavebat_wings": ("Cavebat Wings", "Sneak in the air to hang in place", "Terraria's hovering wings",
                      ["LBL", "LIL"], {"L": "#c:leathers", "B": "minecraft:bone", "I": "#c:ingots/steel"},
                      "Leather on bone fingers, with a steel pin"),
    "cinder_wings": ("Cinder Wings", "Each beat sheds sparks: foes up to 5 blocks under you catch fire",
                     "Terraria's Flame Wings; Hades' Daedalus boons",
                     ["RMR", "FCF"], {"R": "minecraft:blaze_rod", "M": "minecraft:magma_cream", "F": "#c:feathers", "C": "#c:ingots/cobalt"},
                     "Blaze rods and feathers around magma cream, on cobalt"),
    "petrel_wings": ("Petrel Wings", "In rain or storm, a climb costs no stamina", "Terraria's Fishron Wings",
                     ["FF FF", " PNP ", "  W  ", "  D  "],
                     {"F": "#c:feathers", "N": "minecraft:nautilus_shell", "P": "minecraft:prismarine_shard",
                      "W": "#c:rods/dreamwood", "D": "#c:dusts/pixie"},
                     "Feathers, prismarine and a nautilus shell on a Dreamwood Twig with Pixie Dust"),
    "dragonfly_wings": ("Dragonfly Wings", "A climb drives you the way you look, not straight up",
                        "Terraria's dash wings; Celeste's dash",
                        ["AIA", "A A"], {"A": "minecraft:amethyst_shard", "I": "#c:ingots/nickel"},
                        "Amethyst panes on a nickel harness"),
    "aurora_wings": ("Aurora Wings", "A glide rests you: stamina comes back on the wing", "Terraria's endgame wings",
                     ["A    A", " APPA ", "  ME  ", "  DD  "],
                     {"A": "minecraft:amethyst_shard", "M": "exile_tinkers:wing_membrane", "P": "#c:ingots/platinum", "E": "minecraft:echo_shard", "D": "celestech:stardust"},
                     "A wing membrane and echo shard below platinum spars, with amethyst tips and Stardust"),
}

PACKS: dict[str, Piece] = {
    "kettle_pack": ("Kettle Pack", "Hold jump in the air to rise on steam. It burns the first coal, charcoal or Bio-Pellet in your bag",
                    "Terraria's Jetpack; Create's backtank",
                    ["CLC", "CBC", "Z Z"], {"C": "#c:ingots/copper", "L": "#c:leathers", "B": "minecraft:bucket", "Z": "#c:ingots/bronze"},
                    "A copper boiler round a bucket, on leather, with bronze jets"),
    "powder_harness": ("Powder Harness", "Jump in the air for one blast upward. Each blast takes one gunpowder from your bag",
                       "Terraria's Rocket Boots; Team Fortress 2's rocket jump",
                       ["LCL", "S S", "G G"],
                       {"L": "exile_core:dry_leather", "S": "#c:ingots/steel", "G": "#c:gunpowders", "C": "#c:ingots/cinderslime"},
                       "A Cinderslime Ingot between Dry Leather straps, with two steel tubes over gunpowder"),
    "arc_pack": ("Arc Pack", "Hold jump in the air to fly the way you look. It draws on the charge cells you carry",
                 "Tribes' and Titanfall's jump kits",
                 ["NCN", "NRN"], {"N": "#c:ingots/nickel", "C": "exile_core:charge_cell", "R": "#c:storage_blocks/redstone"},
                 "A charge cell and a redstone block cased in nickel"),
}
FUEL_LINE = {"kettle_pack": "Steam: %s of %s seconds", "powder_harness": "Blasts: %s of %s", "arc_pack": "Charge: %s of %s seconds"}
FUEL = {
    "kettle_pack": ["minecraft:coal", "minecraft:charcoal", {"id": "createbiomass:bio_pellet", "required": False}],
    "powder_harness": ["#c:gunpowders"],
    "arc_pack": [],
}

HOOKS: dict[str, Piece] = {
    "hemp_grapnel": ("Hemp Grapnel", "It draws you to where it holds and hangs you there. Jump lets go",
                     "Terraria's Grappling Hook; Zelda's Hookshot",
                     ["IHI", " S ", " S "], {"I": "#c:ingots/iron", "H": "tide:fishing_hook", "S": "exile_tinkers:cordage"},
                     "A Tide Fishing Hook between two iron prongs, tied to plant cordage"),
    "silk_line": ("Silk Line", "The line keeps its length: you swing on it. Jump lets go with your speed",
                  "Worms' Ninja Rope; Spider-Man",
                  ["I SS", " SRS", "  SS"], {"I": "#c:ingots/iron", "S": "#c:strings", "R": "createaddition:spool"},
                  "An iron hook and a spool wound with six lengths of cordage"),
    "barbed_grapnel": ("Barbed Grapnel", "It bites creatures too: small ones are drawn to you, and you to large ones",
                       "Zelda's Hookshot; Just Cause's grapple",
                       ["FIF", " S ", " S "], {"F": "minecraft:flint", "I": "#c:ingots/steel", "S": "#c:strings"},
                       "A steel head with flint barbs, on string"),
    "sinew_sling": ("Sinew Sling", "It flings you toward where it holds and lets go as you pass",
                    "Terraria's Slime Hook; Titanfall's grapple",
                    ["I  ", " SL", " LS"], {"I": "#c:ingots/queens_slime", "S": "#c:slime_balls", "L": "#c:leathers"},
                    "A Queen's Slime hook on a band of leather and slime"),
    "reel_winch": ("Reel Winch", "A winch: jump winds in, sneak pays out, and you hang where you stop. Use lets go",
                   "Deep Rock Galactic's zipline and grapple; Sekiro",
                   ["  I  ", "HBCBH", "  B  "],
                   {"I": "#c:ingots/iron", "H": "minecraft:chain", "B": "#c:ingots/brass", "C": "create_submarine:steel_cable"},
                   "An iron hook above a brass drum with Steel Cable at the centre and chain at both ends"),
    "void_anchor": ("Void Anchor", "It holds in open air at the end of its reach",
                    "Terraria's Static Hook and Anti-Gravity Hook",
                    ["EPE", " P ", " S "], {"E": "minecraft:ender_pearl", "P": "#c:ingots/platinum", "S": "#c:strings"},
                    "Ender pearls on a platinum anchor, on string"),
}

# A piece with no texture of its own yet shows this vanilla sprite; none does since the gadgets_01 sheet was fitted
# (tools/textures/item_drafts.py). The wings' worn skins are tools/accessories/wing_skins.py.
STANDIN: dict[str, str] = {}

FAMILIES = (("wings", "Wings.java", "Wing", WINGS, "tailoring"), ("packs", "Jetpacks.java", "Pack", PACKS, "engineering"),
            ("hooks", "Hooks.java", "Hook", HOOKS, "smithing"))
SHARED_LANG = {
    "tooltip.exile_core.wings": "Worn on the back. Hold jump in the air to climb while your stamina lasts; keep it held to glide down",
    "tooltip.exile_core.hook": "Held in either hand. Use throws the line and use again lets go. Agility lengthens it",
}


def rules(java: str, record: str) -> dict[str, dict[str, str]]:
    """Each piece in a rules file: its id to its act, verb and the two numbers after it, as written."""
    out = {}
    for m in re.finditer(rf'new {record}\("(\w+)", (\d+), Verb\.(\w+), ([\d.]+), ([\d.]+)', (RULES / java).read_text()):
        out[m[1]] = {"act": m[2], "verb": m[3], "a": m[4], "b": m[5]}
    return out


def station(piece: Piece) -> str:
    return grids.STATIONS.get(grids.ring_of(piece[3]), "exile:workbench")


def spec(pid: str, piece: Piece) -> dict:
    return {"item": f"exile_core:{pid}", "category": "equipment", "pattern": piece[3], "key": piece[4]}


def recipe(pid: str, piece: Piece) -> str:
    if grids.ring_of(piece[3]) > 3:
        return grids.dump(grids.build_override(spec(pid, piece)))
    out: dict = {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": piece[3],
                 "key": {k: grids.ingredient(v) for k, v in piece[4].items()}, "result": {"id": f"exile_core:{pid}", "count": 1}}
    guards = grids.conditions(grids.mods_needed(spec(pid, piece)))
    if guards:
        out = {"neoforge:conditions": guards, **out}
    return json.dumps(out, indent=2) + "\n"


def recipe_files(family: str, pid: str, piece: Piece) -> dict[Path, str]:
    """Generate a matching mechanical layout whenever the hand recipe needs a larger grid."""
    root = RES / "data/exile_core/recipe"
    out = {root / family / f"{pid}.json": recipe(pid, piece)}
    if grids.ring_of(piece[3]) > 3:
        drive = grids.build_mechanical(spec(pid, piece))
        out[root / "mechanical" / family / f"{pid}.json"] = grids.dump(drive)
    return out


def check_powered(family: str, want: dict[Path, str]) -> None:
    for path in (RES / "data/exile_core/recipe/mechanical" / family).glob("*.json"):
        if path not in want:
            sys.exit(f"Obsolete powered recipe, review before removal: {path.relative_to(ROOT)}")


def cost(piece: Piece) -> str:
    ring = grids.ring_of(piece[3])
    if ring <= 3:
        return piece[5]
    return f"{piece[5]} ({ring}×{ring} {grids.STATION_WORDS[station(piece)]} or mechanical crafters)"


def tag(values: Sequence[str | dict[str, str | bool]]) -> str:
    return json.dumps({"replace": False, "values": values}, indent=2) + "\n"


def files() -> dict[Path, str]:
    """Every file this script owns whole."""
    out: dict[Path, str] = {}
    ids: dict[str, list[str]] = {}
    for family, _, _, table, _ in FAMILIES:
        ids[family] = [f"exile_core:{pid}" for pid in table]
        for pid, piece in table.items():
            out[RES / f"assets/exile_core/models/item/{pid}.json"] = json.dumps(
                {"parent": "minecraft:item/handheld" if family == "hooks" else "minecraft:item/generated",
                 "textures": {"layer0": f"minecraft:item/{STANDIN[pid]}" if pid in STANDIN else f"exile_core:item/{pid}"}},
                indent=2) + "\n"
            out.update(recipe_files("gadget", pid, piece))
    for family in ids:
        out[RES / f"data/exile_core/tags/item/gadget/{family}.json"] = tag(ids[family])
    for pid, fuel in FUEL.items():
        out[RES / f"data/exile_core/tags/item/pack_fuel/{pid}.json"] = tag(fuel)
    return out


def lang() -> dict[str, str]:
    out = dict(SHARED_LANG)
    for _, _, _, table, _ in FAMILIES:
        for pid, piece in table.items():
            out[f"item.exile_core.{pid}"] = piece[0]
            if piece[1]:
                out[f"item.exile_core.{pid}.desc"] = piece[1]
    for pid, line in FUEL_LINE.items():
        out[f"item.exile_core.{pid}.fuel"] = line
    return out


def with_lang(text: str, keys: dict[str, str] | None = None) -> str:
    """The lang file with these keys set (this script's own by default): a key already there is rewritten in place, a
    new one goes last."""
    new = []
    for key, value in (lang() if keys is None else keys).items():
        line = f"  {json.dumps(key)}: {json.dumps(value, ensure_ascii=False)}"
        at = re.search(rf'^  {re.escape(json.dumps(key))}: .*?(,?)$', text, re.M)
        if at:
            text = text[:at.start()] + line + at[1] + text[at.end():]
        else:
            new.append(line)
    if new:
        body = text.rstrip()
        assert body.endswith("}"), "lang file must end with }"
        text = body[:-1].rstrip() + ",\n" + ",\n".join(new) + "\n}\n"
    return text


def ledger_rows() -> list[list[str]]:
    rows = []
    for family, java, record, table, skill in FAMILIES:
        numbers = rules(java, record)
        for pid, piece in table.items():
            act = numbers[pid]["act"]
            where = {"wings": "worn on the back (fly or carry)", "packs": "worn on the back (fly or carry)",
                     "hooks": "held in either hand"}[family]
            verb = piece[1] or "the plain pair: hold jump in the air to climb on stamina, keep it held to glide"
            rows.append(["exile_core", f"exile_core:{pid}", piece[0], "item", act, f"{piece[5]}, at the {grids.STATION_WORDS[station(piece)]}",
                         station(piece), skill, str(int(act) * 5), "keep", "none", "",
                         f"verb: {verb[0].lower() + verb[1:]}; {where} (gadget/Gadgets, rules gadget/{java[:-5]}, "
                         f"docs/accessories-catalogue.md); after {piece[2]}"])
    return rows


def with_ledger(text: str, rows: list[list[str]] | None = None) -> str:
    """The ledger with these rows (this script's own by default): a row already there (by item id) is replaced where it
    stands, a new one goes last."""
    lines = text.splitlines()
    for row in ledger_rows() if rows is None else rows:
        buf = io.StringIO()
        csv.writer(buf, lineterminator="").writerow(row)
        at = next((i for i, line in enumerate(lines) if line.startswith(f"exile_core,{row[1]},")), None)
        if at is None:
            lines.append(buf.getvalue())
        else:
            lines[at] = buf.getvalue()
    return "\n".join(lines) + "\n"


def with_progression(text: str, rows: list[list[str]] | None = None) -> str:
    """The generated progression table with these rows merged in, as tools/progression/build.py would write them."""
    data = json.loads(text)
    entries = {e["id"]: e for e in data["entries"]}
    for row in ledger_rows() if rows is None else rows:
        entries[row[1]] = {"id": row[1], "act": int(row[4]), "change": "keep", "skill": row[7], "level": int(row[8]),
                           "station": row[6]}
    data["entries"] = [entries[k] for k in sorted(entries)]
    return json.dumps(data, indent=2) + "\n"


def tables() -> str:
    """The doc's three tables, between its markers."""
    out = []
    heads = {"wings": ("Wings", "Climb, blocks a second", "Stamina a second"),
             "packs": ("Jetpacks", "Thrust, blocks a second", "One piece of fuel gives"),
             "hooks": ("Grappling hooks", "Reach at Agility 50", "Draws at, blocks a second")}
    for family, java, record, table, _ in FAMILIES:
        numbers = rules(java, record)
        title, a, b = heads[family]
        out += [f"### {title}", "", f"| Piece | Act | Its verb | {a} | {b} | Made of | After |", "|---|---|---|---|---|---|---|"]
        for pid, piece in table.items():
            n = numbers[pid]
            first, second = float(n["a"]), float(n["b"])
            if family == "wings":
                x, y = f"{first * 20:g}", f"{second:g}"
            elif family == "packs":
                x = f"{first * 20:g}" + (" (one blast)" if n["verb"] == "BURST" else "")
                y = "1 blast" if n["verb"] == "BURST" else f"{second:g} s"
            else:
                x, y = f"{first:g}", ("" if second == 0 else f"{second * 20:g}")
            verb = piece[1] or "The plain pair: climbs and glides, nothing more"
            bill = cost(piece)
            out.append(f"| {piece[0]} (`exile_core:{pid}`) | {n['act']} | {verb} | {x} | {y} | {bill} | {piece[2]} |")
        out.append("")
    return "\n".join(out).rstrip() + "\n"


def with_tables(text: str) -> str:
    head, rest = text.split(BEGIN, 1)
    _, tail = rest.split(END, 1)
    return f"{head}{BEGIN}\n{tables()}{END}{tail}"


def problems() -> list[str]:
    """Where the table and the rules disagree."""
    out = []
    for family, java, record, table, _ in FAMILIES:
        numbers = rules(java, record)
        if list(numbers) != list(table):
            out.append(f"{family}: the rules have {list(numbers)}, the table {list(table)}")
        for pid, piece in table.items():
            pattern, key = piece[3:5]
            if len(set(map(len, pattern))) != 1 or set("".join(pattern)) - {" "} != set(key):
                out.append(f"{pid}: malformed pattern or key")
            ring = grids.ring_of(pattern)
            if ring > 3 and pid in numbers and ring != grids.ring_for_act(int(numbers[pid]["act"])):
                out.append(f"{pid}: grid {ring} does not match its act")
        verbs = [n["verb"] for n in numbers.values()]
        if len(set(verbs)) != len(verbs):
            out.append(f"{family}: a verb is used twice")
    names = [p[0] for _, _, _, t, _ in FAMILIES for p in t.values()]
    if len(set(names)) != len(names):
        out.append("a name is used twice")
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    bad = problems()
    if bad:
        sys.exit("\n".join(bad))
    want = files()
    check_powered("gadget", want)
    want[LANG] = with_lang(LANG.read_text())
    want[LEDGER] = with_ledger(LEDGER.read_text())
    want[PROGRESSION] = with_progression(PROGRESSION.read_text())
    if DOC.exists():
        want[DOC] = with_tables(DOC.read_text())
    stale = [p for p, text in want.items() if not p.exists() or p.read_text() != text]
    if args.check:
        if stale:
            sys.exit("stale: " + ", ".join(str(p.relative_to(ROOT)) for p in stale))
        return
    for p in stale:
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text := want[p])
        print(f"wrote {p.relative_to(ROOT)} ({len(text)} bytes)")


if __name__ == "__main__":
    main()
