#!/usr/bin/env python3
"""Every book in the pack as a Supplementaries book pile, and the guide books on the Wake Hall library's shelves.

Ian, 2026-12-01: nobody spawns with a guide book any more; the Wake Hall's antechamber, the library, holds four of
every guide in book piles, and every book in the pack can be set down as a pile. One table here writes:
  - data/exile_core/supplementaries/placeable_books/<ns>__<item>.json, one Supplementaries book type per book
    (loaded only when the item exists, so a mod leaving the pack drops its books quietly);
  - assets/exile_core/placeable_books_visuals/book_<colour>.json, a fixed cover colour per book;
  - data/exile_core/tags/item/sneak_to_place_books.json, the books set down only on a sneak-use, so a plain use
    still opens them (compat/books/SneakPlacedBooks);
  - data/exile_core/exile/library/mod_guides.json, the mods' guide books in shelf order (the Wake Hall library;
    the pack's own guides come from gen_survivalist_guide.py and gen_bug_bible.py).

Vanilla's book, written, writable and enchanted books are Supplementaries' own entries already. Left out: Ars
Nouveau's spell books, which cast on every use, sneaking too, so a sneak-cast at the floor would set the book down;
and decorative book blocks (Decocraft, Dusty Decorations, Handcrafted), which are piles of their own.

Run: python3 tools/guides/gen_library.py   (add --check to fail if the outputs are stale)
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from book import CORE_RES, REPO, to_json, write_or_check  # noqa: E402

TYPES = CORE_RES / "data/exile_core/supplementaries/placeable_books"
VISUALS = CORE_RES / "assets/exile_core/placeable_books_visuals"
SNEAK_TAG = CORE_RES / "data/exile_core/tags/item/sneak_to_place_books.json"
SHELF = CORE_RES / "data/exile_core/exile/library/mod_guides.json"

# How a book sits in a pile: a guide or a record stands upright like a shelved book; a tome or a spell book lies flat.
UPRIGHT, FLAT = True, False

# (item, cover colour, upright?). Colours are Supplementaries' book models, picked from each item's own texture.
GUIDES = [
    ("tconstruct:materials_and_you", "yellow", UPRIGHT),
    ("tconstruct:puny_smelting", "light_gray", UPRIGHT),
    ("tconstruct:mighty_smelting", "gray", UPRIGHT),
    ("tconstruct:fantastic_foundry", "red", UPRIGHT),
    ("tconstruct:tinkers_gadgetry", "cyan", UPRIGHT),
    ("tconstruct:encyclopedia", "brown", UPRIGHT),
    ("alexsmobs:animal_dictionary", "green", UPRIGHT),
    ("wildernature:field_guide", "lime", UPRIGHT),
    ("betterfishtanks:guide_book", "cyan", UPRIGHT),
    ("tide:fishing_journal", "blue", UPRIGHT),
    ("botania:lexica_botania", "green", UPRIGHT),
    ("ars_nouveau:worn_notebook", "brown", UPRIGHT),
    ("neovitae:guide_book", "red", UPRIGHT),
    ("immersiveengineering:manual", "brown", UPRIGHT),
    ("ae2:guide", "purple", UPRIGHT),
    ("minetorio:guide_book", "orange", UPRIGHT),
    ("alexscaves:cave_book", "brown", UPRIGHT),
    ("aether:book_of_lore", "light_blue", UPRIGHT),
    ("parcool:parcool_guide", "light_gray", UPRIGHT),
]

# Patchouli guides are one item, patchouli:guide_book, told apart by the book id it carries. Shelved after the rest.
PATCHOULI_GUIDES = [
    "complicated_bees:field_guide",
    "dynamictrees:guide",
    "mysticalagriculture:guide",
    "goety:black_book",
    "goety:witches_brew",
    "irons_spellbooks:iss_guide_book",
    "apotheosis:apoth_chronicle",
    "modulargolems:golem_guide",
    "superbwarfare:superb_warfare_manual",
    "twilightdelight:twilight_guide",
]

# Books that aren't guides: records that fill in as you play, tomes, grimoires and spell books. Placeable, not shelved.
OTHER_BOOKS = [
    ("exile_core:artificers_bestiary", "red", UPRIGHT),
    ("exile_legends:chronicle", "black", UPRIGHT),
    ("exile_wilderness:atlas", "blue", UPRIGHT),
    ("exile_commons:town_ledger", "gray", UPRIGHT),
    ("butterflies:butterfly_book", "orange", UPRIGHT),
    ("aquamirae:logbook", "brown", UPRIGHT),
    ("computercraft:printed_book", "white", UPRIGHT),
    ("alexscaves:cave_codex", "yellow", UPRIGHT),
    ("ars_nouveau:annotated_codex", "purple", UPRIGHT),
    ("farmers_spell:wheat_book", "yellow", UPRIGHT),
    ("goetydelight:viziers_cookbook", "brown", UPRIGHT),
    ("minetorio:blueprint_book", "blue", UPRIGHT),
    ("irons_spellbooks:chronicle", "orange", UPRIGHT),
    ("irons_spellbooks:archevoker_logbook_translated", "gray", UPRIGHT),
    ("irons_spellbooks:archevoker_logbook_untranslated", "gray", UPRIGHT),
    ("irons_spellbooks:chained_book", "gray", FLAT),
    ("irons_spellbooks:unchained_book", "gray", FLAT),
    ("irons_spellbooks:ruined_book", "green", FLAT),
    ("irons_spellbooks:eldritch_manuscript", "light_gray", FLAT),
    ("irons_spellbooks:iron_spell_book", "gray", FLAT),
    ("irons_spellbooks:diamond_spell_book", "cyan", FLAT),
    ("irons_spellbooks:netherite_spell_book", "black", FLAT),
    ("goety:grimoire_of_goodwill", "orange", FLAT),
    ("goety:grimoire_of_grounding", "brown", FLAT),
    ("goety:grimoire_of_grudges", "red", FLAT),
    ("goety:infernal_tome", "purple", FLAT),
    ("goety:withered_manuscript", "black", FLAT),
] + [(f"apothic_enchanting:{t}_tome", "purple", FLAT) for t in (
    "boots", "bow", "chestplate", "extraction", "fishing", "helmet", "improved_scrap", "leggings", "other",
    "pickaxe", "scrap", "weapon")]

PATCHOULI_BOOK = "patchouli:guide_book"
# Titles the library has room for, four copies each, across every shelf file (WakeStalls.spots in Exile Frontier: 48
# piles of up to four books).
LIBRARY_ROOM = 48
MIXED = "supplementaries:normal_book"  # Supplementaries' own visuals: a cover colour shifted per book


def book_type(item: str, visuals: str, upright: bool) -> dict:
    """A Supplementaries book type, loaded only while the item exists and placeable books are switched on."""
    return {
        "_comment": "Generated by tools/guides/gen_library.py; edit the table there.",
        "neoforge:conditions": [
            {"type": "neoforge:item_exists", "item": item},
            {"type": "supplementaries:flag", "flag": "placeable_books"},
        ],
        "item": item,
        "horizontal": upright,
        "enchant_power": 0.0,  # guides and tomes are no road to enchanting power
        "book_visuals": visuals,
    }


def visuals(colour: str) -> dict:
    model = f"supplementaries:special_models/block/books/book_{colour}"
    return {"variants": [{"models": [{"model": model, "color": colour, "neighbor_hue_shift": 0.2}]}]}


def stack(item: str, components: dict | None = None) -> dict:
    out: dict = {"id": item, "count": 1}
    if components:
        out["components"] = components
    return out


def main() -> None:
    books = GUIDES + OTHER_BOOKS
    ids = [b[0] for b in books]
    dupes = {i for i in ids if ids.count(i) > 1}
    if dupes:
        sys.exit(f"listed twice: {sorted(dupes)}")
    outputs: dict[Path, str] = {}
    for item, colour, upright in books:
        ns, path = item.split(":")
        outputs[TYPES / f"{ns}__{path}.json"] = to_json(book_type(item, f"exile_core:book_{colour}", upright))
    outputs[TYPES / "patchouli__guide_book.json"] = to_json(book_type(PATCHOULI_BOOK, MIXED, UPRIGHT))
    for colour in sorted({c for _, c, _ in books}):
        outputs[VISUALS / f"book_{colour}.json"] = to_json(visuals(colour))
    sneak = sorted(ids + [PATCHOULI_BOOK])
    outputs[SNEAK_TAG] = to_json({"values": [{"id": i, "required": False} for i in sneak]})
    shelf = [stack(i) for i, _, _ in GUIDES] + [stack(PATCHOULI_BOOK, {"patchouli:book": b}) for b in PATCHOULI_GUIDES]
    others = sum(len(json.loads(p.read_text())["books"]) for p in SHELF.parent.glob("*.json") if p != SHELF)
    if others + len(shelf) > LIBRARY_ROOM:
        sys.exit(f"{others + len(shelf)} books for the library's {LIBRARY_ROOM} pile spots; widen WakeLibrary first")
    outputs[SHELF] = to_json({
        "_comment": "Generated by tools/guides/gen_library.py: the mods' guide books, in shelf order.",
        "order": 20,
        "books": shelf,
    })
    # Entries for books dropped from the table go too.
    stale = [p for d, pat in ((TYPES, "*.json"), (VISUALS, "book_*.json")) for p in d.glob(pat) if p not in outputs]
    if "--check" in sys.argv and stale:
        for p in stale:
            print(f"stale: {p.relative_to(REPO)}")
        sys.exit(1)
    for p in stale:
        p.unlink()
        print(f"removed {p.relative_to(REPO)}")
    write_or_check(outputs, "tools/guides/gen_library.py")
    print(f"{len(books) + 1} placeable books, {len(shelf)} guides on the library shelves")


if __name__ == "__main__":
    main()
