#!/usr/bin/env python3
"""The Survivalist's Guide: the first book on the Wake Hall library's shelves (Act 0, by hand).

Nobody spawns with it any more (Ian, 2026-12-01): the library by the pods holds four copies. One source for the
guide's text. Writes
  - the lang lines  exile_core.guide.survivalist.<n>.title / .<n>  into Exile Core's en_us.json, and
  - the library shelf data/exile_core/exile/library/survivalist_guide.json, a vanilla written book whose pages
    are translatable, so editing a page here and rebuilding updates books players already hold (the page count is
    fixed when the book is made).

A vanilla book page fits about 14 lines of 19 characters: keep each body under about 220 characters
(book.py writes the stack and the lang lines, shared with the Bug Collector's Bible).
The facts here follow the code (audit 2026-11-29); change them when the crafts change.

Run: python3 tools/guides/gen_survivalist_guide.py   (add --check to fail if the outputs are stale)
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from book import CORE_LANG, CORE_RES, Book, lang_with, to_json, write_or_check  # noqa: E402

SHELF = CORE_RES / "data/exile_core/exile/library/survivalist_guide.json"

PAGES = [
    ("Survivalist's Guide",
     "You woke with nothing. So did we. These pages are what we learned in the first days, one craft to a page.\n\n"
     "Those who woke before"),
    ("The First Hour",
     "Pull grass for plant fibre. Pick up loose stones and fallen sticks. Strike a tree bare-handed for a log. "
     "The barrels by the pod door hold food, torches and bandages."),
    ("The Stump",
     "Peel a log bare-handed for a bark strip. The strip in your one grid square makes a crafting mat; lay the mat "
     "on a log for a crafting stump. Use its top to lay items, a side to craft. A log makes planks; two make sticks."),
    ("Cordage",
     "Three plant fibre twist into cordage; two cordage make a binding. To whittle a handle, hold a knife, sneak-use "
     "a stick on a block top to lay it, then sweep the blade across it. A knife also cuts fibre from grass."),
    ("Knapping",
     "Only hard stone flakes: flint, or loose andesite, granite or basalt. Sneak-use it on a block top to lay it, "
     "sneak-use again to pick a head, then strike the chips outside the outline with another stone."),
    ("A Tool",
     "Head, handle and binding make a tool; a knife needs no binding. Two patterns over two planks make a Tinker "
     "Station: join the parts there. Mend a tool when it wears."),
    ("Fire",
     "Two sticks over two logs make a campfire; it sets down cold. A bow drill is two sticks and cordage: hold use "
     "on the fire until the tinder catches. Feed it sticks and logs. Rain puts it out."),
    ("Food and Night",
     "Cooked goes further than raw, and the body pays you back for variety: eat a different dish each time. "
     "Keep a fire or a torch close after dark."),
    ("Clay",
     "Dig a clay block for four balls. Sneak-use a ball on flat ground to start a piece. Use with both hands empty "
     "for the next form, sneak-use for the one before. Use with clay in either hand to add. Attack to pinch."),
    ("Reading the Clay",
     "The pale ghost is the layer you are on, the fainter one above it the rest of the piece; red is clay out of "
     "place. Match every layer and the piece pops free, with any whole ball it didn't need."),
    ("The Forms",
     "In turn: axe mould, blade mould, bowl, bricks, clay cauldron, cooking pot, crock, crucible (4 balls), "
     "flower pot, ingot mould, pick mould (8 balls), shingles, storage jar. Then round again."),
    ("Pit Kiln",
     "Dig a hole one deep in earth or stone. Sneak-use up to four unfired pieces on its floor. Pack in plant fibre "
     "as kindling, then sticks and logs until it is full. Light it with the bow drill."),
    ("Firing",
     "A crucible wants fibre and eight logs; most pieces six. It burns about thirteen minutes while you stay near. "
     "Keep rain off it. Then use it with an empty hand to take each piece out."),
    ("Copper",
     "Mine copper ore with a stone pick for raw copper. Set the fired crucible on a lit fire and put the copper in. "
     "Two raw copper fill a pick, axe or blade mould."),
    ("Pouring",
     "Sneak-use the crucible with both hands empty to lift it, then use it on a set-down mould. Wait twenty "
     "seconds, then use the mould with an empty hand: it breaks around a copper head."),
    ("Keeping Things",
     "Baskets, pots and chests hold loose things only. Plant four stick posts at the corners of a square and rope "
     "them with cordage: blocks set down inside are stored and counted."),
    # new pages go last: a book already handed out keeps its page count, so its pages stay in place (#370)
    ("Going",
     "When you need to go, use a composter with an empty hand while sneaking, or a clay toilet. Wait too long and "
     "you soil yourself: wash in water or rain. Night soil feeds a crop like weak bone meal."),
]

BOOK = Book(
    prefix="exile_core.guide.survivalist",
    title="Survivalist's Guide",
    author="Those who woke before",
    lore="Everything you need for the first days",
    pages=PAGES,
)


def main():
    shelf = {"_comment": "Generated by tools/guides/gen_survivalist_guide.py; edit the text there.", "order": 0,
             "books": [BOOK.stack()]}
    write_or_check({CORE_LANG: lang_with(BOOK), SHELF: to_json(shelf)}, "tools/guides/gen_survivalist_guide.py")


if __name__ == "__main__":
    main()
