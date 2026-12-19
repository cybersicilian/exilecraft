#!/usr/bin/env python3
"""The sixteen worn pieces after other games' accessories (docs/accessories-catalogue.md, #3599; Ian, 2026-12-18:
"build everything"): their words and recipes.

What each piece does, and its numbers, are Java (libs/exile-rules/.../gadget/Trinkets.java, Exile Core's trinket/);
this table gives each its name, its line, its recipe and its ledger row, and writes them out:

    python3 tools/accessories/trinkets.py           # write models, recipes, tags, lang, ledger rows, the doc's table
    python3 tools/accessories/trinkets.py --check   # exit 1 if any of those is stale, or the table and the rules differ

Lang, the ledger and the progression table are shared files: only this script's own keys and rows are added or
changed in them (gadgets.py's helpers), the rest is left byte for byte.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gadgets as g  # noqa: E402

RULES = g.RULES / "Trinkets.java"
BEGIN, END = "<!-- trinkets:begin -->", "<!-- trinkets:end -->"

# id: (name, its line, the game it answers, recipe pattern, recipe key, made of, skill, what it leans on)
Piece = tuple[str, str, str, list[str], dict[str, str], str, str, str]

PIECES: dict[str, Piece] = {
    "hearth_pebble": ("Hearth Pebble", "It holds what it sat by: worn near a fire it warms you for 5 minutes after, worn in snow it cools you",
                      "Don't Starve's Thermal Stone",
                      [" C ", "CFC", " C "], {"C": "#c:cobblestones", "F": "minecraft:flint"},
                      "Cobblestone packed round a flint", "smithing", "body temperature"),
    "pitchers_mitt": ("Pitcher's Mitt", "What you throw leaves your hand a quarter faster: flatter, and half again as far",
                      "Spelunky's Pitcher's Mitt",
                      ["LL ", "LLS"], {"L": "#c:leathers", "S": "#c:strings"},
                      "Four leathers laced with string", "tailoring", "Throwing"),
    "hobnail_stompers": ("Hobnail Stompers", "Land on a creature and it takes your fall. You bounce off unharmed",
                         "Mario; Spelunky's Spike Shoes",
                         ["L L", "N N"], {"L": "#c:leathers", "N": "#c:nuggets/iron"},
                         "Leather soles shod with iron nuggets", "tailoring", "fall damage"),
    "dancers_charm": ("Dancer's Charm", "The emptier your bag, the faster you swing: up to a quarter faster with nothing in it",
                      "Elden Ring's Blue Dancer Charm",
                      ["S", "F", "C"], {"S": "#c:strings", "F": "#c:feathers", "C": "#c:ingots/copper"},
                      "A feather and a copper weight on a string", "tailoring", "the bag"),
    "trackers_nosegay": ("Tracker's Nosegay", "Creatures near you leave a trail only you can see: green for beasts, red for foes",
                         "Majora's Mask of Scents",
                         ["FSF", " B "], {"F": "#minecraft:small_flowers", "S": "#c:strings", "B": "minecraft:bone"},
                         "Flowers tied to a bone", "tailoring", "hunting"),
    "fallclimbers_fins": ("Fallclimber's Fins", "Hold jump in falling water to swim up it",
                          "Breath of the Wild's Zora Armor",
                          ["K K", "LSL"], {"K": "minecraft:dried_kelp", "L": "#c:leathers", "S": "#c:slime_balls"},
                          "Dried kelp fins on leather, sealed with slime", "tailoring", "waterfalls, streams, the Welkin's falls"),
    "flank_bracer": ("Flank Bracer", "Blows from the front harm a quarter less. Blows from behind harm a quarter more",
                     "Hades' Myrmidon Bracer",
                     ["BLB"], {"B": "#c:ingots/bronze", "L": "#c:leathers"},
                     "Two bronze plates on a leather strap", "smithing", "none"),
    "menders_cap": ("Mender's Cap", "Stand still for 2 seconds and you, your party and your animals within 4 blocks mend half a heart a second",
                    "Risk of Rain 2's Bustling Fungus",
                    ["MWM", "W W"], {"M": "#c:mushrooms", "W": "#minecraft:wool"},
                    "A wool cap grown over with mushrooms", "tailoring", "the body, parties"),
    "listeners_earring": ("Listener's Earring", "Speech and writing in a tongue you know less than half of read half clear",
                          "Majora's Mask of Truth",
                          ["N", "A"], {"N": "#c:nuggets/gold", "A": "minecraft:amethyst_shard"},
                          "An amethyst drop on a gold ring", "smithing", "tongues"),
    "coil_spring_greaves": ("Coil-Spring Greaves", "Hold sneak on the ground to coil, let go to leap: up to 6 blocks after a second and a half. The leap's own fall doesn't harm you",
                            "Castlevania's Gravity Boots",
                            ["S S", "C C", "L L"], {"S": "#c:ingots/steel", "C": "minecraft:chain", "L": "#c:leathers"},
                            "Steel shins on chain springs, strapped with leather", "engineering", "stamina"),
    "spinneret_belt": ("Spinneret Belt", "Sneak while falling to spin a web floor under you. It frays after 20 seconds",
                       "Deep Rock Galactic's Platform Gun",
                       ["SES", "LLL"], {"S": "#c:strings", "E": "minecraft:spider_eye", "L": "#c:leathers"},
                       "A leather belt with a spider's eye and string", "tailoring", "stamina"),
    "blast_boots": ("Blast Boots", "Blasts you set off throw you but don't harm you",
                    "Team Fortress 2's Gunboats",
                    ["L L", "SGS"], {"L": "#c:leathers", "S": "#c:ingots/steel", "G": "#c:gunpowders"},
                    "Leather boots plated in steel, proofed with gunpowder", "engineering", "explosives, the Powder Harness"),
    "aegis_phylactery": ("Aegis Phylactery", "A blow takes your mana before your health: 3 mana for each point of harm",
                         "Path of Exile's Mind over Matter",
                         ["CAC", " L "], {"C": "#c:ingots/cobalt", "A": "minecraft:amethyst_shard", "L": "#c:gems/lapis"},
                         "Amethyst in a cobalt case, over lapis", "smithing", "the mana bar"),
    "bloodletters_cuff": ("Bloodletter's Cuff", "When your mana is nearly gone, the cuff takes a heart and gives a quarter of the bar back",
                          "Path of Exile's Blood Magic",
                          ["S S", "SFS"], {"S": "#c:ingots/steel", "F": "minecraft:fermented_spider_eye"},
                          "A steel cuff set with a fermented spider eye", "smithing", "the mana bar"),
    "stride_air_soles": ("Stride-Air Soles", "Walk off a ledge and you keep walking on air for a second and a half. Jump or sneak to drop",
                         "Ocarina of Time's Hover Boots",
                         ["P P", "FLF"], {"P": "minecraft:phantom_membrane", "F": "#c:feathers", "L": "#c:leathers"},
                         "Phantom membrane and feathers on leather soles", "tailoring", "none"),
    "mourners_mask": ("Mourner's Mask", "A foe you kill rises to fight beside you for 20 seconds. One at a time; champions and bosses stay dead",
                      "Risk of Rain 2's Happiest Mask",
                      ["BSB", "BTB"], {"B": "minecraft:bone", "S": "minecraft:soul_sand", "T": "#c:strings"},
                      "A bone mask packed with soul sand, on string", "smithing", "Summoning"),
}

LANG_MORE = {
    "item.exile_core.hearth_pebble.warm": "Warm: %s seconds left",
    "item.exile_core.hearth_pebble.cold": "Cold: %s seconds left",
    "block.exile_core.spun_web": "Spun Web",
}

# Until their sheet is drawn (#3597), each piece shows a vanilla sprite. Drop a row once exile_core:item/<id> exists.
STANDIN = {
    "hearth_pebble": "flint", "pitchers_mitt": "leather", "hobnail_stompers": "leather_boots", "dancers_charm": "feather",
    "trackers_nosegay": "poppy", "fallclimbers_fins": "dried_kelp", "flank_bracer": "copper_ingot",
    "menders_cap": "red_mushroom", "listeners_earring": "amethyst_shard", "coil_spring_greaves": "chainmail_leggings",
    "spinneret_belt": "spider_eye", "blast_boots": "iron_boots", "aegis_phylactery": "lapis_lazuli",
    "bloodletters_cuff": "fermented_spider_eye", "stride_air_soles": "phantom_membrane", "mourners_mask": "bone",
}
BLOCK_TEXTURE = {"poppy": "minecraft:block/poppy", "red_mushroom": "minecraft:block/red_mushroom"}
NEVER_RISES = ["minecraft:creeper", "minecraft:wither", "minecraft:ender_dragon", "minecraft:warden", "minecraft:elder_guardian"]


def rules() -> dict[str, dict[str, str]]:
    """Each piece in the rules: its id to its act and verb, as written."""
    return {m[1]: {"act": m[2], "verb": m[3]}
            for m in re.finditer(r'new Piece\("(\w+)", (\d+), Verb\.(\w+)\)', RULES.read_text())}


def files() -> dict[Path, str]:
    """Every file this script owns whole."""
    out: dict[Path, str] = {}
    numbers = rules()
    for pid, piece in PIECES.items():
        still = STANDIN.get(pid)
        texture = BLOCK_TEXTURE.get(still, f"minecraft:item/{still}") if still else f"exile_core:item/{pid}"
        out[g.RES / f"assets/exile_core/models/item/{pid}.json"] = json.dumps(
            {"parent": "minecraft:item/generated", "textures": {"layer0": texture}}, indent=2) + "\n"
        out[g.RES / f"data/exile_core/recipe/trinket/{pid}.json"] = g.recipe(pid, piece[:6])
        out[g.RES / f"data/exile_core/tags/item/trinket/{numbers[pid]['verb'].lower()}.json"] = g.tag([f"exile_core:{pid}"])
    out[g.RES / "data/exile_core/tags/item/trinket/pieces.json"] = g.tag([f"exile_core:{pid}" for pid in PIECES])
    out[g.RES / "data/exile_core/tags/entity_type/trinket/never_rises.json"] = g.tag(NEVER_RISES)
    out[g.RES / "assets/exile_core/blockstates/spun_web.json"] = json.dumps(
        {"variants": {"": {"model": "exile_core:block/spun_web"}}}, indent=2) + "\n"
    out[g.RES / "assets/exile_core/models/block/spun_web.json"] = json.dumps({
        "render_type": "minecraft:cutout",
        "textures": {"web": "minecraft:block/cobweb", "particle": "minecraft:block/cobweb"},
        "elements": [{"from": [0, 15, 0], "to": [16, 15.5, 16], "faces": {
            "up": {"uv": [0, 0, 16, 16], "texture": "#web"}, "down": {"uv": [0, 0, 16, 16], "texture": "#web"}}}],
    }, indent=2) + "\n"
    return out


def lang() -> dict[str, str]:
    out = dict(LANG_MORE)
    for pid, piece in PIECES.items():
        out[f"item.exile_core.{pid}"] = piece[0]
        out[f"item.exile_core.{pid}.desc"] = piece[1]
    return out


def ledger_rows() -> list[list[str]]:
    numbers = rules()
    rows = []
    for pid, piece in PIECES.items():
        act, verb = numbers[pid]["act"], numbers[pid]["verb"].lower()
        line = piece[1][0].lower() + piece[1][1:]
        rows.append(["exile_core", f"exile_core:{pid}", piece[0], "item", act, f"{piece[5]}, at the workbench",
                     "exile:workbench", piece[6], str(int(act) * 5), "keep", "none", "",
                     f"verb: {line}; worn in the accessory pool (trinket/Pieces, tag exile_core:trinket/{verb}, rules "
                     f"gadget/Trinkets, docs/accessories-catalogue.md, #3599); after {piece[2]}"])
    return rows


def table() -> str:
    numbers = rules()
    out = ["| Piece | Act | Its verb | Made of | After | Leans on |", "|---|---|---|---|---|---|"]
    for pid in sorted(PIECES, key=lambda p: (int(numbers[p]["act"]), list(PIECES).index(p))):
        piece = PIECES[pid]
        out.append(f"| {piece[0]} (`exile_core:{pid}`) | {numbers[pid]['act']} | {piece[1]} | {piece[5]} | {piece[2]} | {piece[7]} |")
    return "\n".join(out) + "\n"


def with_table(text: str) -> str:
    head, rest = text.split(BEGIN, 1)
    _, tail = rest.split(END, 1)
    return f"{head}{BEGIN}\n{table()}{END}{tail}"


def problems() -> list[str]:
    numbers = rules()
    out = []
    if set(numbers) != set(PIECES):
        out.append(f"the rules have {sorted(numbers)}, the table {sorted(PIECES)}")
    verbs = [n["verb"] for n in numbers.values()]
    if len(set(verbs)) != len(verbs):
        out.append("a verb is used twice")
    names = [p[0] for p in PIECES.values()]
    taken = {p[0] for _, _, _, t, _ in g.FAMILIES for p in t.values()}
    if len(set(names)) != len(names) or taken & set(names):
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
    want[g.LANG] = g.with_lang(g.LANG.read_text(), lang())
    want[g.LEDGER] = g.with_ledger(g.LEDGER.read_text(), ledger_rows())
    want[g.PROGRESSION] = g.with_progression(g.PROGRESSION.read_text(), ledger_rows())
    if g.DOC.exists() and BEGIN in g.DOC.read_text():
        want[g.DOC] = with_table(g.DOC.read_text())
    stale = [p for p, text in want.items() if not p.exists() or p.read_text() != text]
    if args.check:
        if stale:
            sys.exit("stale: " + ", ".join(str(p.relative_to(g.ROOT)) for p in stale))
        return
    for p in stale:
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text := want[p])
        print(f"wrote {p.relative_to(g.ROOT)} ({len(text)} bytes)")


if __name__ == "__main__":
    main()
