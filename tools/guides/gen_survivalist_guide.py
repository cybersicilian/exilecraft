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
     "Make a knife blade and a crafting stump. Your inventory has no grid until you take Joinery at "
     "Construction level 5.\n\nLook at a block and tap How-to for help. Hold it to watch a demo where available."),
    ("The First Hour",
     "Take food, torches and bandages from the barrels by the pod door. Go south. Pull grass for fibre, "
     "gather loose stones and sticks, and break a tree by hand for a log."),
    ("Knapping",
     "Sneak and use flint, andesite, granite or basalt on a solid surface. Repeat to select the knife blade, "
     "fourth in the list. Use a second stone to chip away everything outside the outline."),
    ("The Stump",
     "Stand upright and use the bare blade on top of a log. Place ingredients on the stump and use the side "
     "to craft. One log makes planks. Two planks make sticks. Break the stump to move it."),
    ("Cordage",
     "Cut grass with the blade. Craft three fibres into a cord and two cords into a binding. To carve a "
     "handle, sneak and use a stick on a block. Hold Use with the blade and sweep outside the outline."),
    ("A Tool",
     "Sneak and place a head on a crafting stump. Add a handle and binding. Skip the binding for a dagger. "
     "Use a loose rock or hammer when the head hangs straight. Keep it straight until it locks."),
    ("Fire",
     "Place two sticks above two logs for a campfire. Craft two sticks and cordage into a bow drill. Hold "
     "Use on the fire until it lights. Feed it sticks or logs and keep rain off it."),
    ("Food and Night",
     "Cook food to get more from each meal. Eat a different dish each time for more XP. Before dark, light "
     "your shelter with torches or a campfire to keep monsters from spawning inside."),
    ("Clay",
     "Dig a clay block for four balls. Sneak and use one on flat ground. Empty both hands. Use the right "
     "half to see the next shape or the left to go back. Add clay with Use and remove it with Attack."),
    ("Reading the Clay",
     "The pale outline shows the current layer. The fainter outline shows the layers above. Pinch off red "
     "clay. Match every layer to collect the piece and any unused whole clay balls."),
    ("The Forms",
     "Axe mould, blade mould, bowl, bricks, clay cauldron, cooking pot, crock, crucible (4 balls), flower "
     "pot, ingot mould, pick mould (8 balls), shingles, storage jar. The list repeats."),
    ("Pit Kiln",
     "Dig a pit one block deep in earth or stone. Sneak and place up to four unfired pieces on the floor. "
     "Add plant fibre, then sticks or logs until the dial fills. Light it with a bow drill."),
    ("Firing",
     "Allow eight logs for a crucible or six for most pieces, plus kindling. Stay nearby and keep rain off "
     "the kiln for 10 to 13 minutes. When the fire dies, collect each piece with an empty hand."),
    ("Copper",
     "Mine copper ore with a stone pick. Set a fired crucible on a lit campfire. Add two raw copper for a "
     "pick, axe or blade mould. Use the top empty-handed to check the melt."),
    ("Pouring",
     "Wait for the last piece to melt. Empty both hands and lift the crucible by its side. Pour into a fired "
     "mould on the ground. When the glow and hiss fade, open it with an empty hand."),
    ("Keeping Things",
     "Keep loose items in baskets, pots or chests. For blocks, stand upright and use sticks to plant four "
     "posts in a rectangle. Connect all four with cordage and close the loop. Stack blocks inside."),
    # new pages go last: a book already handed out keeps its page count, so its pages stay in place (#370)
    ("Going",
     "When the pot appears, sneak and use the top of a grass block, dirt or sand empty-handed. A composter "
     "works too. Use a clay toilet without sneaking. Feed crops with Night Soil. Wash in water or rain after accidents."),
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
