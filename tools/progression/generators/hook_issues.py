"""Name the tracking issue on every `hook` ledger row that cites none (#2260, #1528).

A `hook` row is content that waits on our own code; the README's change words say each names the issue that builds
it. master_list.py flags a hook row whose mechanism, notes and gate hold no `#N`. tag_text() appends "Tracked: #N."
to the notes of such a row, by theme (below), and leaves every other line byte for byte. The folded generators call
it on the text they emit (so `--check` still matches the CSV), and `python3 hook_issues.py FILE.csv...` applies it to
a CSV kept by hand. Once a hook is built, change the row to `keep` and name the class in `verb:`; remove its theme.
"""
import csv
import io
import os
import re
import sys

WIRING, RESONANCE, DRAUGHTS, SOIL, FUEL, GEAR, VANILLA, RITUALS, MISC = 2498, 2499, 2500, 2501, 2502, 2503, 2504, 2505, 2506
FIRST_AID, LORE_BOOKS, MAPS = 1796, 45, 1789
ISSUE = re.compile(r"#\d+")


def theme(fam: str, item: str) -> int:
    """The issue that tracks a hook row, by ledger family and item."""
    name = item.split(":")[-1]
    if item.startswith("firstaid:"):
        return FIRST_AID
    if item == "botania:lexica_botania" or "guide_book" in item or (
            item.startswith("irons_spellbooks:") and re.search(r"book$|book_|logbook", name)):
        return LORE_BOOKS
    if (fam == "twilight" and ("map" in item or "ore_meter" in item)) or (
            fam == "vanilla" and re.search(r"compass|lodestone|map$|maps$", item)):
        return MAPS
    if fam == "vitae":
        return RITUALS
    if re.search(r"elixir|fire_ale|casters_tea|greater_healing_potion", item):
        return DRAUGHTS
    if fam == "quark" or re.search(r"button|redstone|pulse", item):
        return WIRING
    if fam == "vanilla" and (item in ("minecraft:chest", "minecraft:trapped_chest", "minecraft:barrel", "mechanic:chest_blocks")
                             or re.search(r"villager|trader|golem|raids|spawn|breeding|crafting_grid|iron_smelting", item)):
        return VANILLA
    if re.search(r"xp|mana|glyph|resonance|arcane_essence|spell_|blaze_|enchant|ars_nouveau:ritual|ars_mana", item) or fam in ("ars", "magic"):
        return RESONANCE
    if re.search(r"soil|fertilizer|bee|gene_lab|apiary|crop_growth|microscope|apid|butterflies|animal_breeding|rooty", item):
        return SOIL
    if re.search(r"fuel|efficiency|flare_stack|aeronautics", item):
        return FUEL
    if fam == "gear" or re.search(r"travellers|spectralibur|goggles", item):
        return GEAR
    return MISC


def tag_text(text: str, fname: str) -> str:
    fam = os.path.basename(fname).replace(".csv", "")
    lines = text.splitlines(keepends=True)
    head = next(csv.reader([lines[0]]))
    ci = {c: i for i, c in enumerate(head)}
    for n, line in enumerate(lines[1:], 1):
        try:
            row = next(csv.reader([line]))
        except (csv.Error, StopIteration):
            continue
        if len(row) != len(head) or row[ci["change"]] != "hook":
            continue
        if ISSUE.search(row[ci["mechanism"]] + row[ci["notes"]] + row[ci["gate"]]):
            continue
        note = row[ci["notes"]].rstrip()
        sep = "" if not note else " " if note.endswith(".") else ". "
        row[ci["notes"]] = f"{note}{sep}Tracked: #{theme(fam, row[ci['item']])}."
        buf = io.StringIO()
        csv.writer(buf, lineterminator="").writerow(row)
        lines[n] = buf.getvalue() + line[len(line.rstrip("\r\n")):]
    return "".join(lines)


if __name__ == "__main__":
    for p in sys.argv[1:]:
        raw = open(p, newline="", encoding="utf-8").read()
        new = tag_text(raw, p)
        if new != raw:
            open(p, "w", newline="", encoding="utf-8").write(new)
