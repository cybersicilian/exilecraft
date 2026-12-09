#!/usr/bin/env python3
"""Spellcraft's found words (docs/progression/spellcraft.md, Learning and charges; #528 "data and words").

    python3 -I tools/progression/generators/magic/spellcraft_words.py

Writes into datapacks/exile-progression (re-runnable; it owns every file it writes):
- data/exile_core/loot_table/spellcraft/boss_words/act_<n>.json: one word for a boss of act n. An Iron's scroll of a
  school open by then (Iron's randomize_spell, filtered to the school, quality rising with the act) or an Ars glyph of
  that school whose act has come (ars_data.glyph_act). Schools that open at exactly that act weigh three times more:
  "every boss drops one word of the school its act opens".
- data/exile_core/loot_modifiers/spellcraft/boss_words/<ns>__<boss>.json: a neoforge:add_table modifier on each boss's
  entity loot table, for every `boss` row of docs/progression/ledger/*.csv that isn't cut, plus Exile Frontier's bosses
  (FRONTIER below). A Frontier boss without a loot table of its own gets an empty one for the modifier to hook; one
  with its own keeps it (an empty table here overrode the Tolling Ring's Bellbronze and Bell Shards until 2026-12-02).
- data/exile_core/loot_table/spellcraft/found_words.json and its modifiers: a one-in-four tier I glyph in Iron's
  library and bookshelf chests (MAGIC_CHESTS).
- Deck cards (#737): every boss of act 3 or later also drops one Exile Core deck card of a kind its act has opened
  (DECK_CARDS mirrors DeckCard.openAct; kinds that open at exactly that act weigh three times more), and the magic
  chests hold a one-in-eight Act 3 card (Twin, Trigger, Timer).
- data/neoforge/loot_modifiers/global_loot_modifiers.json: the modifiers above, in order.
"""
# RETIRED (2026-11-30, #1293): datapacks/exile-progression/data is kept by hand now. A run on 30 Nov changed 3 files.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "datapacks/exile-progression/data"), "generators/magic/spellcraft_words.py")
import csv
import glob
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(REPO, "tools/progression/generators/ars"))
from ars_data import GLYPHS, SCHOOL_ACT, glyph_act, glyph_item  # noqa: E402

DP = os.path.join(REPO, "datapacks/exile-progression/data")
LEDGER = os.path.join(REPO, "docs/progression/ledger")
# Exile Frontier's ladder bosses and their acts (docs/handoff/design-doc/02-whats-in-the-pack/03-celestech-evaluation.md).
FRONTIER = {"exile_frontier:tolling_ring": 1, "exile_frontier:foundry_keeper": 4,
            "exile_frontier:slag_regent": 5, "exile_frontier:gale_orrery": 5}
# Ledger "boss" rows that aren't one creature with an entity loot table (Apotheosis' invaders are a mechanic).
NOT_ENTITIES = {"apotheosis:invaders"}
MAGIC_CHESTS = ["irons_spellbooks:chests/additional_library_loot", "irons_spellbooks:chests/bookshelf_loot",
                "irons_spellbooks:chests/citadel/citadel_bookshelf"]
OPENING_WEIGHT, OPEN_WEIGHT = 3, 1
# exile_core:deck_card kinds and the act each opens at (libs/exile-rules spellcraft/DeckCard.openAct).
DECK_CARDS = {"twin": 3, "trigger": 3, "timer": 3, "triple": 5, "expiry": 5, "fan": 5,
              "echo": 8, "last_echo": 8, "divide": 9}
CHEST_CARD_CHANCE = 0.125


def write(rel, obj):
    path = os.path.join(DP, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")
    return rel


def bosses():
    """(entity id, act) for every boss the ledger keeps, and Frontier's."""
    out = dict(FRONTIER)
    for path in sorted(glob.glob(os.path.join(LEDGER, "*.csv"))):
        with open(path, newline="") as f:
            for row in csv.DictReader(f):
                item = row.get("item", "")
                if row.get("kind") != "boss" or not item.startswith("mob:") or row.get("change") == "cut":
                    continue
                if row.get("act", "").isdigit() and item[len("mob:"):] not in NOT_ENTITIES:
                    out.setdefault(item[len("mob:"):], int(row["act"]))
    return sorted(out.items())


def kept_glyphs():
    """name -> (school, act) for every kept glyph with a school."""
    return {n: (school, glyph_act(n)) for n, (tier, school, cut, *_r) in GLYPHS.items() if school and not cut}


def scroll(school, act):
    return {"type": "minecraft:item", "name": "irons_spellbooks:scroll", "functions": [{
        "function": "irons_spellbooks:randomize_spell", "quality": {"min": 0.0, "max": round(min(1.0, act / 9), 2)},
        "spell_filter": {"school": f"irons_spellbooks:{school}"}}]}


def boss_words(act, glyphs):
    entries = []
    for school, opens in sorted(SCHOOL_ACT.items(), key=lambda kv: (kv[1], kv[0])):
        if opens > act:
            continue
        weight = OPENING_WEIGHT if opens == max(a for a in SCHOOL_ACT.values() if a <= act) else OPEN_WEIGHT
        entries.append(dict(scroll(school, act), weight=weight * 2))
        for name, (s, g_act) in sorted(glyphs.items()):
            if s == school and g_act <= act:
                entries.append({"type": "minecraft:item", "name": glyph_item(name), "weight": weight})
    return {"type": "minecraft:entity", "pools": [{"rolls": 1, "entries": entries}] + deck_cards(act)}


def deck_card(kind, weight=1):
    return {"type": "minecraft:item", "name": "exile_core:deck_card", "weight": weight,
            "functions": [{"function": "minecraft:set_components", "components": {"exile_core:deck_card": kind}}]}


def deck_cards(act):
    """One pool: a deck card of a kind open by {@code act}; none before the first kind opens."""
    opened = {k: a for k, a in DECK_CARDS.items() if a <= act}
    if not opened:
        return []
    newest = max(opened.values())
    return [{"rolls": 1, "entries": [deck_card(k, OPENING_WEIGHT if a == newest else OPEN_WEIGHT)
                                     for k, a in sorted(opened.items(), key=lambda kv: (kv[1], kv[0]))]}]


def modifier(table_id, loot_table):
    return {"type": "neoforge:add_table", "table": table_id,
            "conditions": [{"condition": "neoforge:loot_table_id", "loot_table_id": loot_table}]}


def main():
    glyphs = kept_glyphs()
    mods, written = [], []
    for act in sorted({a for _, a in bosses()}):
        written.append(write(f"exile_core/loot_table/spellcraft/boss_words/act_{act}.json", boss_words(act, glyphs)))
    for entity, act in bosses():
        ns, path = entity.split(":", 1)
        own = os.path.join(REPO, f"mods/exile-frontier/src/main/resources/data/{ns}/loot_table/entities/{path}.json")
        if entity in FRONTIER and not os.path.exists(own):
            written.append(write(f"{ns}/loot_table/entities/{path}.json", {"type": "minecraft:entity", "pools": []}))
        name = f"spellcraft/boss_words/{ns}__{path}"
        written.append(write(f"exile_core/loot_modifiers/{name}.json",
                             modifier(f"exile_core:spellcraft/boss_words/act_{act}", f"{ns}:entities/{path}")))
        mods.append(f"exile_core:{name}")
    tier_one = [n for n, (tier, school, cut, *_r) in sorted(GLYPHS.items()) if tier == 1 and not cut]
    written.append(write("exile_core/loot_table/spellcraft/found_words.json", {"type": "minecraft:chest", "pools": [{
        "rolls": 1, "conditions": [{"condition": "minecraft:random_chance", "chance": 0.25}],
        "entries": [{"type": "minecraft:item", "name": glyph_item(n)} for n in tier_one]}, {
        "rolls": 1, "conditions": [{"condition": "minecraft:random_chance", "chance": CHEST_CARD_CHANCE}],
        "entries": [deck_card(k) for k, a in sorted(DECK_CARDS.items()) if a == min(DECK_CARDS.values())]}]}))
    for chest in MAGIC_CHESTS:
        ns, path = chest.split(":", 1)
        name = f"spellcraft/found_words/{ns}__{path.replace('/', '__')}"
        written.append(write(f"exile_core/loot_modifiers/{name}.json",
                             modifier("exile_core:spellcraft/found_words", chest)))
        mods.append(f"exile_core:{name}")
    # The list is shared with other families (Paragliders' Spirit Orbs): keep every entry this generator doesn't own.
    glm = os.path.join(REPO, "datapacks/exile-progression/data/neoforge/loot_modifiers/global_loot_modifiers.json")
    others = []
    if os.path.exists(glm):
        others = [e for e in json.load(open(glm)).get("entries", []) if not e.startswith("exile_core:spellcraft/")]
    written.append(write("neoforge/loot_modifiers/global_loot_modifiers.json",
                         {"replace": False, "entries": mods + [e for e in others if e not in mods]}))
    print(f"wrote {len(written)} files: {len(mods)} modifiers, {len(bosses())} bosses, {len(tier_one)} tier I glyphs")


if __name__ == "__main__":
    main()
