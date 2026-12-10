#!/usr/bin/env python3
"""The dusk art that is drawn rather than inked: flat buttons, sliders, tabs, scrollbars and text fields, the hotbar,
effect frames, the pack's own inventory, the blocked slot, small panels, the marks in empty slots, and Iron's spell frames.

Screens drawn in vanilla's greys need nothing here: the game inks them as they load (ui/client/dusk/DuskInk.java).
The palette is ui/client/dusk/Dusk.java's; keep the two in step. The look (Ian, 2026-12-02): dark warm panels, one
thin gold line, flat dark slots, cream text; no bevels, rivets or grain.

Usage: python3 tools/gui/dusk_textures.py   (writes under mods/exile-core/src/main/resources/assets/)
"""
import io
import json
import re
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main"
OUT = CORE / "resources/assets"
CACHE = Path.home() / ".gradle/caches"
CLIENT_JAR = CACHE / "neoformruntime/artifacts/minecraft_1.21.1_client.jar"
CURIOS = "modules-2/files-2.1/maven.modrinth/vvuO3ImH/8lywiRts/*/*.jar"   # 9.6.1
IRONS = "modules-2/files-2.1/curse.maven/irons-spells-n-spellbooks-855414/*/*/irons-*.jar"
DUSK = {n: int(v, 16) for n, v in re.findall(
    r"(\w+) = 0x([0-9A-F]{6})", (CORE / "java/com/cybersicilian/exile_core/ui/client/dusk/Dusk.java").read_text())}
OWN_ICONS = ROOT / "tools/gui/icons"   # the pack's own slot marks
LIP = 0xA38C64                         # the lit lip of a mark engraved in the old look; dropped


def rgba(c, a=255):
    return (c >> 16 & 255, c >> 8 & 255, c & 255, a)


def mix(a, b, t):
    return tuple(round(p + (q - p) * t) for p, q in zip(rgba(a), rgba(b)))


class Art:
    def __init__(self, w, h):
        self.im = Image.new("RGBA", (w, h))
        self.w, self.h = w, h

    def fill(self, x, y, w, h, colour, a=255):
        if w > 0 and h > 0:
            c = rgba(DUSK[colour], a) if isinstance(colour, str) else rgba(colour, a) if isinstance(colour, int) else colour
            self.im.paste(c, (x, y, x + w, y + h))

    def box(self, x, y, w, h, colour, a=255):
        self.fill(x, y, w, 1, colour, a)
        self.fill(x, y + h - 1, w, 1, colour, a)
        self.fill(x, y, 1, h, colour, a)
        self.fill(x + w - 1, y, 1, h, colour, a)

    def diamond(self, cx, cy, r, colour):
        for d in range(-r, r + 1):
            self.fill(cx - (r - abs(d)), cy + d, 2 * (r - abs(d)) + 1, 1, colour)

    def panel(self, x, y, w, h):
        """As DuskInk leaves a screen's panel: outline with clipped corners, one hairline, a diamond at each corner."""
        self.fill(x + 1, y, w - 2, h, "EDGE")
        self.fill(x, y + 1, w, h - 2, "EDGE")
        self.fill(x + 1, y + 1, w - 2, h - 2, "PANEL")
        for px, py in ((x + 1, y + 1), (x + w - 2, y + 1), (x + 1, y + h - 2), (x + w - 2, y + h - 2)):
            self.fill(px, py, 1, 1, "EDGE")
        self.fill(x + 6, y + 3, w - 12, 1, "LINE")
        self.fill(x + 6, y + h - 4, w - 12, 1, "LINE")
        self.fill(x + 3, y + 6, 1, h - 12, "LINE")
        self.fill(x + w - 4, y + 6, 1, h - 12, "LINE")
        for cx, cy in ((x + 4, y + 4), (x + w - 5, y + 4), (x + 4, y + h - 5), (x + w - 5, y + h - 5)):
            self.diamond(cx, cy, 1, "GILT")

    def slot(self, x, y, w=18, h=18):
        self.fill(x, y, w, h, "SLOT_EDGE")
        self.fill(x + 1, y + 1, w - 2, h - 2, "SLOT")

    def mask(self, x, y, rows, colour):
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch == "#":
                    self.fill(x + i, y + j, 1, 1, colour)

    def save(self, name, scaling=None):
        out = OUT / (name + ".png")
        out.parent.mkdir(parents=True, exist_ok=True)
        self.im.save(out)
        meta = OUT / (name + ".png.mcmeta")
        if scaling:
            meta.write_text(json.dumps({"gui": {"scaling": scaling}}, indent=2) + "\n")
        elif meta.exists():
            meta.unlink()


def nine(w, h, border):
    return {"type": "nine_slice", "width": w, "height": h, "border": border}


# ---- widgets

def button(w, h, line, fill):
    a = Art(w, h)
    a.fill(0, 0, w, h, "EDGE")
    a.box(1, 1, w - 2, h - 2, line)
    a.fill(2, 2, w - 4, h - 4, fill)
    return a


WIDGET = "minecraft/textures/gui/sprites/widget/"
LOCK = ["..####..", ".##..##.", ".##..##.", "########", "########", "###..###", "########", "########"]
UNLOCK = ["..####..", ".##..##.", ".##.....", "########", "########", "###..###", "########", "########"]


def widgets():
    plain, lit, off = ("BUTTON_LIT", "BUTTON"), ("GILT", 0x33281C), ("BUTTON", 0x14100C)
    for name, (line, fill) in (("button", plain), ("button_highlighted", lit), ("button_disabled", off)):
        button(200, 20, line, fill).save(WIDGET + name, nine(200, 20, 3))
    for name, line in (("slider", "SLOT_EDGE"), ("slider_highlighted", "GILT_DIM")):
        button(200, 20, line, "SLOT").save(WIDGET + name, nine(200, 20, 3))
    for name, line in (("slider_handle", "GILT_DIM"), ("slider_handle_highlighted", "GILT_HI")):
        button(8, 20, line, 0x3B2F22).save(WIDGET + name, nine(8, 20, {"left": 2, "top": 2, "right": 2, "bottom": 3}))
    for name, line in (("text_field", "SLOT_EDGE"), ("text_field_highlighted", "GILT")):
        a = Art(200, 20)
        a.fill(0, 0, 200, 20, "SLOT")
        a.box(0, 0, 200, 20, line)
        a.save(WIDGET + name, nine(200, 20, 1))
    for name, fill in (("text_field", "SLOT"), ("text_field_disabled", "PANEL")):   # the anvil's, under its name
        a = Art(110, 16)
        a.fill(0, 0, 110, 16, fill)
        a.box(0, 0, 110, 16, "SLOT_EDGE")
        a.save("minecraft/textures/gui/sprites/container/anvil/" + name)
    for name, top, fill in (("tab", "SLOT_EDGE", 0x14100C), ("tab_highlighted", "GILT_DIM", 0x1B1510),
                            ("tab_selected", "GILT", "BUTTON"), ("tab_selected_highlighted", "GILT_HI", "BUTTON")):
        a = Art(130, 24)
        a.fill(0, 0, 130, 24, "EDGE")
        a.fill(1, 1, 128, 23, fill)
        a.fill(3, 2, 124, 1, top)
        a.save(WIDGET + name, nine(130, 24, {"left": 2, "top": 3, "right": 2, "bottom": 0}))
    for name, line, on in (("checkbox", "SLOT_EDGE", False), ("checkbox_highlighted", "GILT", False),
                           ("checkbox_selected", "SLOT_EDGE", True), ("checkbox_selected_highlighted", "GILT", True)):
        a = Art(17, 17)
        a.fill(0, 0, 17, 17, "SLOT")
        a.box(0, 0, 17, 17, line)
        if on:
            a.diamond(8, 8, 4, "GILT")
        a.save(WIDGET + name)
    for name, ink in (("cross_button", "MUTED"), ("cross_button_highlighted", "GILT_HI")):
        a = button(14, 14, "BUTTON_LIT", "BUTTON")
        for k in range(6):
            a.fill(4 + k, 4 + k, 1, 1, ink)
            a.fill(9 - k, 4 + k, 1, 1, ink)
        a.save(WIDGET + name)
    for lock, mark in (("locked", LOCK), ("unlocked", UNLOCK)):
        for state, (line, fill), ink in (("", plain, "TEXT"), ("_highlighted", lit, "GILT_HI"), ("_disabled", off, "MARK")):
            a = button(20, 20, line, fill)
            a.mask(6, 6, mark, ink)
            a.save(WIDGET + lock + "_button" + state)
    scroller(6, 32, "GILT_DIM").save(WIDGET + "scroller", nine(6, 32, 1))
    track = Art(6, 32)
    track.fill(0, 0, 6, 32, "SLOT")
    track.save(WIDGET + "scroller_background", nine(6, 32, 1))
    for screen, w, h in (("creative_inventory", 12, 15), ("loom", 12, 15), ("stonecutter", 12, 15), ("villager", 6, 27)):
        base = f"minecraft/textures/gui/sprites/container/{screen}/scroller"
        scroller(w, h, "GILT_DIM").save(base)
        scroller(w, h, "SLOT_EDGE").save(base + "_disabled")


def scroller(w, h, colour):
    a = Art(w, h)
    a.fill(0, 0, w, h, "EDGE")
    a.fill(1, 1, w - 2, h - 2, colour)
    return a


# ---- the HUD

HUD = "minecraft/textures/gui/sprites/hud/"


def cell(a, x, y):
    a.fill(x, y, 20, 20, "EDGE", 175)
    a.fill(x + 1, y + 1, 18, 18, 0x1C1611, 160)


def hotbar():
    a = Art(182, 22)
    for i in range(9):
        cell(a, 1 + 20 * i, 1)
    a.save(HUD + "hotbar")
    a = Art(24, 23)
    a.box(1, 1, 22, 22, "EDGE", 220)
    a.box(2, 2, 20, 20, "GILT_HI")
    a.fill(10, 22, 4, 1, "GILT_HI")
    a.save(HUD + "hotbar_selection")
    for name, x in (("left", 1), ("right", 8)):
        a = Art(29, 24)
        cell(a, x, 2)
        a.save(HUD + "hotbar_offhand_" + name)
    for name, line in (("effect_background", "SLOT_EDGE"), ("effect_background_ambient", "GILT_DIM")):
        a = Art(24, 24)
        a.fill(0, 0, 24, 24, "EDGE", 120)
        a.box(1, 1, 22, 22, line)
        a.fill(2, 2, 20, 20, "PANEL", 220)
        a.save(HUD + name)


def separators():
    """The line under a menu's head and over its foot: the hairline."""
    for where in ("", "inworld_"):
        for name, first, second in (("header", "LINE", "EDGE"), ("footer", "EDGE", "LINE")):
            a = Art(32, 2)
            a.fill(0, 0, 32, 1, first, 200)
            a.fill(0, 1, 32, 1, second, 200)
            a.save(f"minecraft/textures/gui/{where}{name}_separator")


# ---- the pack's inventory (inventory/InventoryLayout.java)

GUTTER, STRIP_W, CAP = 9, 50, 7   # the eye's room left of a column well; VanityLayout.STRIP_WIDTH (47) and its tuck
ARROW = ["................", ".........##.....", ".........###....", ".........####...", ".........#####..",   # InventoryControls.ARROW
         "###############.", "################", "###############.", ".........#####..", ".........####...",
         ".........###....", ".........##.....", "................"]


def niche(a, x, y, w, h):
    """Where the player stands: a dark alcove, warm light behind, a gilt step at the foot."""
    a.fill(x, y, w, h, "SLOT_EDGE")
    for j in range(h - 2):
        for i in range(w - 2):
            dx, dy = (i - (w - 3) / 2) / (w * 0.55), (j - h * 0.62) / (h * 0.6)
            t = max(0.0, 1 - (dx * dx + dy * dy) ** 0.5)
            t = round(t * 5) / 5   # stepped, as pixel art
            a.fill(x + 1 + i, y + 1 + j, 1, 1, mix(0x080605, 0x3A2818, t))
    a.fill(x + 8, y + h - 5, w - 16, 1, "GILT_DIM")
    a.fill(x + 6, y + h - 4, w - 12, 1, "GILT")
    a.fill(x + 6, y + h - 3, w - 12, 2, 0x241A11)


def inventory():
    a = Art(256, 256)
    a.panel(0, 0, 176, 254)
    for k in range(4):
        a.slot(7, 7 + 18 * k)
    a.slot(76, 61)
    niche(a, 25, 7, 51, 72)
    for r in range(3):
        for c in range(3):
            a.slot(79 + 18 * c, 7 + 18 * r)
    a.mask(134, 28, ARROW, "MARK")
    a.slot(151, 25)
    for y in [83 + 18 * r for r in range(4)] + [171 + 18 * r for r in range(3)] + [229]:
        for c in range(9):
            a.slot(7 + 18 * c, y)
    column, w = Art(60, CAP * 2 + 36), 32 + GUTTER
    column.panel(0, 0, 60, CAP * 2 + 36)   # only its left, top and bottom show: the rest is under the panel
    a.im.paste(column.im.crop((0, 0, w, CAP)), (176, 0))
    band = Art(w, 18)
    band.im.paste(column.im.crop((0, CAP + 9, w, CAP + 27)))
    band.slot(CAP + GUTTER, 0)
    a.im.paste(band.im, (176, CAP))
    a.im.paste(column.im.crop((0, CAP + 36, w, CAP * 2 + 36)), (176, CAP + 18))
    strip = Art(80, CAP * 2 + 36)          # its top, right and bottom
    strip.panel(0, 0, 80, CAP * 2 + 36)
    x0 = 80 - STRIP_W
    a.im.paste(strip.im.crop((x0, 0, 80, CAP)), (176, 32))
    a.im.paste(strip.im.crop((x0, CAP + 9, 80, CAP + 27)), (176, 39))
    a.im.paste(strip.im.crop((x0, CAP + 36, 80, CAP * 2 + 36)), (176, 57))
    a.save("exile_core/textures/gui/container/inventory")
    shut = Art(18, 18)
    shut.fill(0, 0, 18, 18, "PANEL")
    shut.fill(8, 8, 2, 2, "SLOT_EDGE")
    shut.save("exile_core/textures/gui/sprites/inventory/blocked")


def small_panels():
    """Panels drawn at any size (the buff tray, nearby storage): the outline and the hairline, two in from the edge."""
    a = Art(24, 24)
    a.fill(1, 0, 22, 24, "EDGE")
    a.fill(0, 1, 24, 22, "EDGE")
    a.fill(1, 1, 22, 22, "PANEL")
    a.fill(4, 2, 16, 1, "LINE")
    a.fill(4, 21, 16, 1, "LINE")
    a.fill(2, 4, 1, 16, "LINE")
    a.fill(21, 4, 1, 16, "LINE")
    for x, y in ((3, 3), (20, 3), (3, 20), (20, 20)):
        a.fill(x, y, 1, 1, "GILT")
    a.save("exile_core/textures/gui/sprites/dusk/sheet", nine(24, 24, 6))
    for name, line in (("slot", "SLOT_EDGE"), ("slot_hover", "GILT_HI")):
        a = Art(18, 18)
        a.slot(0, 0)
        a.box(0, 0, 18, 18, line)
        a.save("exile_core/textures/gui/sprites/dusk/" + name, nine(18, 18, 2))
    for name, line, fill in (("button", "BUTTON_LIT", "BUTTON"), ("button_hover", "GILT", 0x33281C)):
        button(32, 16, line, fill).save("exile_core/textures/gui/sprites/dusk/" + name, nine(32, 16, 3))


# ---- marks in empty slots, and Iron's spell frames

def mark(im):
    """A flat mark in the well: every opaque pixel in the icon ink."""
    im = im.convert("RGBA")
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            px[x, y] = rgba(DUSK["ICON"]) if a > 0 and (r << 16 | g << 8 | b) != LIP else (0, 0, 0, 0)
    return im


def write(name, im):
    out = OUT / name
    out.parent.mkdir(parents=True, exist_ok=True)
    im.save(out)


def marks():
    for jar, prefixes in ((CLIENT_JAR, ("assets/minecraft/textures/item/empty_armor_slot_", "assets/minecraft/textures/item/empty_slot_")),
                          (jar_of(CURIOS), ("assets/curios/textures/slot/",))):
        if jar is None:
            continue
        with zipfile.ZipFile(jar) as z:
            for name in z.namelist():
                if name.endswith(".png") and name.startswith(prefixes):
                    write(name[len("assets/"):], mark(Image.open(io.BytesIO(z.read(name)))))
    for src in sorted(OWN_ICONS.glob("*.png")):
        write("exile_core/textures/slot/" + src.name, mark(Image.open(src)))
    for src in sorted((OUT / "exile_core/textures/item").glob("empty_slot_*.png")):
        write("exile_core/textures/item/" + src.name, mark(Image.open(src)))


def jar_of(pattern):
    found = [j for j in sorted(CACHE.glob(pattern)) if "sources" not in j.name]
    if not found:
        print(f"no jar for {pattern} (run a Gradle build first); skipped")
    return found[-1] if found else None


# Iron's spell bar and wheel frames in icons.png (#340): (x, y, w, h) -> the ramp its shading takes, dark to light.
GILT = ("EDGE", "GILT_DIM", "GILT", "GILT_HI")
DARK = ("EDGE", "SLOT_EDGE", "BUTTON_LIT", "GILT_DIM")
SPELL_FRAMES = [((0, 84, 22, 22), GILT), ((22, 84, 22, 22), DARK), ((44, 84, 22, 22), DARK), ((66, 84, 22, 22), DARK),
                ((132, 84, 22, 22), ("EDGE", 0x3A2418, 0x5A3A28, 0x7A5038)), ((0, 106, 32, 32), DARK), ((32, 106, 32, 32), GILT)]


def spell_frames():
    jar = jar_of(IRONS)
    if jar is None:
        return
    name = "assets/irons_spellbooks/textures/gui/icons.png"
    with zipfile.ZipFile(jar) as z:
        im = Image.open(io.BytesIO(z.read(name))).convert("RGBA")
    px = im.load()
    for (x0, y0, w, h), stops in SPELL_FRAMES:
        stops = [DUSK[s] if isinstance(s, str) else s for s in stops]
        box = [(x, y) for y in range(y0, y0 + h) for x in range(x0, x0 + w) if px[x, y][3] > 0]
        lum = {p: sum(px[p][:3]) / 3 for p in box if px[p][3] == 255}
        lo, hi = min(lum.values(), default=0), max(lum.values(), default=255)
        for p in box:
            r, g, b, a = px[p]
            if a < 255:   # translucent: the veil darkens, the cooldown fill (white) lightens
                px[p] = rgba(DUSK["TEXT"] if (r, g, b) == (255, 255, 255) else DUSK["EDGE"], a)
                continue
            t = (lum[p] - lo) / (hi - lo) * (len(stops) - 1) if hi > lo else 0
            k = min(int(t), len(stops) - 2)
            px[p] = mix(stops[k], stops[k + 1], t - k)
    write(name[len("assets/"):], im)


if __name__ == "__main__":
    for step in (widgets, hotbar, separators, inventory, small_panels, marks, spell_frames):
        step()
    print(f"drew the dusk art under {OUT.relative_to(ROOT)}")
