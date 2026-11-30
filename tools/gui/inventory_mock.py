#!/usr/bin/env python3
"""Pixel mock of the pack's inventory (inventory/client/ExileInventoryScreen.java), side by side in two states: the
start of the game (nothing on your back, one row of your own, your own grid one cell), and later (the elytra worn on
the back, which carries nothing, so the pack rows stay blocked; both pocket perks and both carpentry perks taken, so
three rows of your own and a 3x3 grid, with a boat being crafted by hand: the arrow half filled with brass, the boat
faded until it's done). Both show the accessory column (the back slot, the pool of 3, 3 more blocked, an eye beside each
open one, one shut, in the column's gutter) and the kit controls: sort on the head line over your rows, return-the-grid
under the arrow (kit_controls.py).

Reads the textures kit_textures.py writes and the layout numbers of inventory/InventoryLayout.java; the vanilla item
art (the elytra) comes from the client jar. Text is Minecraft's own font (mcfont.py).
Usage: python3 tools/gui/inventory_mock.py [docs/media/gui/inventory-mock.png]
"""
import io
import sys
import zipfile
from pathlib import Path

from PIL import Image

import kit_controls as kit
from kit_textures import CLIENT_JAR

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-core/src/main/resources/assets"
TEX = ASSETS / "exile_core/textures/gui/container/inventory.png"
BLOCKED = ASSETS / "exile_core/textures/gui/sprites/inventory/blocked.png"

# InventoryLayout.java
WIDTH, HEIGHT, SLOT, LEFT = 176, 254, 18, 8
CRAFT_X, CRAFT_Y, CRAFT_SIZE, PACK_Y, PACK_ROWS, PACK_MAX = 80, 8, 3, 84, 4, 36
OWN_Y, HEAD_Y = 172, 159
RESULT_X, RESULT_Y, ARROW_X, ARROW_Y = 152, 26, 134, 28   # ExileInventoryScreen's arrow
GUTTER = 9                           # InventoryControls.GUTTER
COLUMN_X, COLUMN_Y, COLUMN_INSET, CAP, COLUMN_W = -21, 8, 8 + GUTTER, 7, 32 + GUTTER
EYE_LEFT = 1 + 7 + 1                 # CuriosCompat: the view's eye inset, the eye, a pixel
ICONS = {   # slot (x, y) -> its empty icon
    (8, 8): "minecraft/textures/item/empty_armor_slot_helmet.png",
    (8, 26): "minecraft/textures/item/empty_armor_slot_chestplate.png",
    (8, 44): "minecraft/textures/item/empty_armor_slot_leggings.png",
    (8, 62): "minecraft/textures/item/empty_armor_slot_boots.png",
    (77, 62): "minecraft/textures/item/empty_armor_slot_shield.png",
}
COLUMN = [("back", True)] + [("curio", True)] * 3 + [("curio", False)] * 3
COLUMN_ICONS = {"back": "curios/textures/slot/empty_back_slot.png", "curio": "curios/textures/slot/empty_curio_slot.png"}


def pack_xy(i):
    return LEFT + (i % 9) * SLOT, PACK_Y + (PACK_ROWS - 1 - i // 9) * SLOT


def icon(im, img, x, y):
    im.alpha_composite(img.convert("RGBA"), (x, y))


def screen(pack, back_item=None, own=1, ring=1, craft=None):
    """One state of the screen, with room on the left for the column and on the right for the sort stud. craft is
    (cell image, cells, result image, progress) for a recipe being worked in your own grid."""
    tex = Image.open(TEX).convert("RGBA")
    blocked = Image.open(BLOCKED).convert("RGBA")
    left = COLUMN_INSET - COLUMN_X   # room for the column
    im = Image.new("RGBA", (left + WIDTH, HEIGHT), (0, 0, 0, 0))
    cx = left + COLUMN_X - COLUMN_INSET   # the column, under the panel
    im.alpha_composite(tex.crop((176, 0, 176 + COLUMN_W, CAP)), (cx, 0))
    for k in range(len(COLUMN)):
        im.alpha_composite(tex.crop((176, CAP, 176 + COLUMN_W, CAP + SLOT)), (cx, CAP + k * SLOT))
    im.alpha_composite(tex.crop((176, CAP + SLOT, 176 + COLUMN_W, CAP * 2 + SLOT)), (cx, CAP + len(COLUMN) * SLOT))
    im.alpha_composite(tex.crop((0, 0, WIDTH, HEIGHT)), (left, 0))
    for (x, y), path in ICONS.items():
        icon(im, Image.open(ASSETS / path), left + x, y)
    for n, (kind, open_) in enumerate(COLUMN):
        x, y = left + COLUMN_X, COLUMN_Y + n * SLOT
        if not open_:
            icon(im, blocked, x - 1, y - 1)
        elif kind == "back" and back_item is not None:
            icon(im, back_item, x, y)
        else:
            icon(im, Image.open(ASSETS / COLUMN_ICONS[kind]), x, y)
    for i in range(pack, PACK_MAX):
        x, y = pack_xy(i)
        icon(im, blocked, left + x - 1, y - 1)
    for r in range(CRAFT_SIZE):
        for c in range(CRAFT_SIZE):
            if max(r, c) + 1 > ring:
                icon(im, blocked, left + CRAFT_X + c * SLOT - 1, CRAFT_Y + r * SLOT - 1)
    for row in range(3 - own):   # your own rows open from the hotbar up
        for c in range(9):
            icon(im, blocked, left + LEFT + c * SLOT - 1, OWN_Y + row * SLOT - 1)
    if craft:
        cell, cells, made, progress = craft
        for r, c in cells:
            icon(im, cell, left + CRAFT_X + c * SLOT, CRAFT_Y + r * SLOT)
        icon(im, made, left + RESULT_X, RESULT_Y)
        kit.work_arrow(im, left + ARROW_X, ARROW_Y, progress)
        if progress < 1:
            kit.veil(im, left + RESULT_X, RESULT_Y)
    kit.stud(im, left + LEFT, HEAD_Y, "sort")
    kit.stud(im, left + ARROW_X + (16 - kit.SIZE) // 2, CRAFT_Y + (CRAFT_SIZE - 1) * SLOT + 3, "empty_grid")   # under the arrow
    for n, (kind, open_) in enumerate(COLUMN):   # CuriosCompat: an eye left of each open accessory
        if open_:
            x, y = left + COLUMN_X, COLUMN_Y + n * SLOT
            kit.stud(im, x - EYE_LEFT, y + 4, "eye_shut" if n == 2 else "eye", kit.SMALL)
    return im


def main(out):
    with zipfile.ZipFile(CLIENT_JAR) as z:
        elytra = Image.open(io.BytesIO(z.read("assets/minecraft/textures/item/elytra.png")))
        planks = Image.open(io.BytesIO(z.read("assets/minecraft/textures/block/oak_planks.png")))
        boat = Image.open(io.BytesIO(z.read("assets/minecraft/textures/item/oak_boat.png")))
    boat_cells = [(1, 0), (1, 2), (2, 0), (2, 1), (2, 2)]
    states = [screen(0), screen(0, elytra, own=3, ring=3, craft=(planks, boat_cells, boat, 0.55))]
    w = sum(s.width for s in states) + 8 * (len(states) + 1)
    sheet = Image.new("RGBA", (w, HEIGHT + 16), (34, 30, 26, 255))
    x = 8
    for s in states:
        sheet.alpha_composite(s, (x, 8))
        x += s.width + 8
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    sheet.resize((sheet.width * 3, sheet.height * 3), Image.NEAREST).save(out)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else str(ROOT / "docs/media/gui/inventory-mock.png"))
