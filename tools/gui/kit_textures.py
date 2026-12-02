#!/usr/bin/env python3
"""Recolour vanilla's container screens and widgets, and Curios', Sophisticated's, Create's, Iron's, Tinkers' and L2 Tabs' screens and slot icons into the UI kit (design bible, The UI kit: "dark
parchment with brass trim and rivets; the same slot, button, tab and scrollbar art everywhere").

Vanilla and Curios draw their panels in pure greys, so one ramp maps any grey to the kit: the panel becomes aged
parchment, slots become recessed brown wells, and a panel's outer bevel becomes a brass band with a rivet in each
corner. Only pure greys change; coloured pixels (enchanting runes, the anvil's hammer) are left as they are. Empty-
slot icons (armour, shield, smithing, every Curios slot type) are re-inked as marks engraved into the well. The
brass and outline colours are Exile Core's Bezel constants (hud/client/Bezel.java), so the inventory and the HUD
plate are one material; the parchment grain is the same function as storage/client/StorageClient.grain.

Also writes Exile Core's own inventory in the same style: the six-row panel with the accessory column's pieces and
the vanity strip's, and the blocked-slot sprite (ui/client/BlockedSlot.java), and engraves the pack's own slot icons from tools/gui/icons/.

Usage: python3 tools/gui/kit_textures.py [client.jar [mod jars, in MODS order]]
(defaults: the jars NeoForge's Gradle cache keeps). Writes under mods/exile-core/src/main/resources/assets/, which
overrides the originals (a mod's resources sit above vanilla's and the other mods'). Re-run after an update.
"""
import io
import sys
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "mods/exile-core/src/main/resources"
CACHE = Path.home() / ".gradle/caches"
CLIENT_JAR = CACHE / "neoformruntime/artifacts/minecraft_1.21.1_client.jar"

# Bezel.java
OUTLINE, BRASS, BRASS_DARK, BRASS_HI = 0x1E120A, 0xB8913E, 0x7A5A22, 0xE8CC80

# Grey value -> kit colour; anything between two anchors is mixed between them.
RAMP = [
    (0x00, OUTLINE),     # outlines, the player preview's backdrop
    (0x37, 0x3A2A1C),    # a slot's shadowed top-left edge
    (0x55, 0x5E4A32),    # the panel's shadowed bevel
    (0x8B, 0x8A7352),    # a slot's well
    (0xC6, 0xB9A47C),    # the panel: aged parchment
    (0xFF, 0xEEDFB8),    # highlights
]
PANEL, GRAIN, SHADOW = 0xB9A47C, 0xAC966E, 0x6B553A
HATCH = 0x9C8662   # a blocked slot's hatching: grain-dark, so it reads as filled in, not as a slot
# An engraved mark: the cut in dark ink, its lower-right lip catching the light.
ENGRAVE, LIP = 0x4A3826, 0xA38C64

# (jar prefix, kind). Panels get the brass bevel; sprites only the ramp; icons are engraved.
VANILLA = [
    ("assets/minecraft/textures/gui/container/", "panel"),
    ("assets/minecraft/textures/gui/sprites/container/", "sprite"),
    ("assets/minecraft/textures/gui/sprites/recipe_book/", "sprite"),
    ("assets/minecraft/textures/gui/sprites/widget/", "sprite"),   # buttons, tabs, scrollbars, sliders, text fields
    ("assets/minecraft/textures/item/empty_armor_slot_", "icon"),
    ("assets/minecraft/textures/item/empty_slot_", "icon"),
]
CURIOS = [
    ("assets/curios/textures/gui/curios/inventory.png", "panel"),
    ("assets/curios/textures/gui/curios/", "sprite"),
    ("assets/curios/textures/slot/", "icon"),
]
# Sophisticated's storage screens (a worn backpack hosts the inventory): the panel, its slot wells, and its controls
# atlas (upgrade column, tabs, buttons), whose coloured icons the ramp leaves alone.
SOPHISTICATED = [
    ("assets/sophisticatedcore/textures/gui/storage_background_", "panel"),
    ("assets/sophisticatedcore/textures/gui/slots_background.png", "sprite"),
    ("assets/sophisticatedcore/textures/gui/gui_controls.png", "sprite"),
]
# Mod screens with their own atlases (#32): ramp only, since their panels share atlases with controls the brass
# band would cut across. Coloured art (Create's brass and andesite, Iron's runes) is left as it is.
def _sprites(ns, *names):
    return [(f"assets/{ns}/textures/gui/{n}.png", "sprite") for n in names]


CREATE = _sprites("create", "player_inventory", "schematics", "schematics_2", "filters", "filters_2", "curiosities",
                  "curiosities_2", "display_link", "schedule", "schedule_2", "assemble", "computer",
                  "frogport_and_mailbox")
IRONS = _sprites("irons_spellbooks", "arcane_anvil", "inscription_table", "scroll_forge", "gui_vanilla") + [
    ("assets/irons_spellbooks/textures/gui/icons.png", "spell_hud")]
TINKERS = _sprites("tconstruct", "tinker", "generic", "panel", "blank", "blank_extra_row", "part_builder", "worktable",
                   "tool_inventory", "melter", "alloyer", "heater", "heating_structure", "duct", "icons")
# name, Gradle cache glob for the pack's pin, rules
MODS = [
    ("Curios", "modules-2/files-2.1/maven.modrinth/vvuO3ImH/8lywiRts/*/*.jar", None),   # 9.6.1
    ("Sophisticated Core", "modules-2/files-2.1/maven.modrinth/nmoqTijg/h272jVeM/*/*.jar", None),   # 1.5.43
    ("Create", "modules-2/files-2.1/curse.maven/create-328085/*/*/create-*.jar", CREATE),
    ("Iron's Spells", "modules-2/files-2.1/curse.maven/irons-spells-n-spellbooks-855414/*/*/irons-*.jar", IRONS),
    ("Tinkers' Construct", "modules-2/files-2.1/curse.maven/neotinkers-1809650/*/*/neotinkers-*.jar", TINKERS),
]

# L2 Library carries L2 Tabs (the tabs over vanilla's inventory) nested, and no build of ours depends on it, so it
# comes from a synced pack client or server.
L2_LIBRARY, L2_TABS = "pack-run/*/mods/l2library-*.jar", [
    (f"assets/l2tabs/textures/gui/sprites/{side}/", "sprite") for side in ("up", "bottom", "left", "right")]

# Atlases whose panels touch their buttons: only these rectangles (x0, y0, x1, y1) get the brass band.
PANEL_RECTS = {"assets/curios/textures/gui/curios/inventory.png": [(0, 0, 32, 256), (92, 0, 124, 256)]}
# Creative tabs and the game-mode switcher keep vanilla's look: their tabs and icons are sprites this ramp doesn't reach.
SKIP = ("/creative_inventory/", "/gamemode_switcher.png")

def grain(x, y):
    """Parchment grain, in texture pixels; StorageClient.grain is the same function, so patches match the panel."""
    return ((x * 31 + y * 17) ^ (x * y)) % 11 == 0


def rgb(c):
    return (c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF)


def mix(a, b, t):
    a, b = rgb(a), rgb(b)
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def ramp(v):
    for (v0, c0), (v1, c1) in zip(RAMP, RAMP[1:]):
        if v <= v1:
            return mix(c0, c1, (v - v0) / (v1 - v0))
    return rgb(RAMP[-1][1])


def edge_distance(im):
    """Chebyshev distance of each opaque pixel to the nearest transparent one (or the image edge), capped at 5."""
    w, h = im.size
    px = im.load()

    def clear(x, y):
        return not (0 <= x < w and 0 <= y < h) or px[x, y][3] == 0

    dist = {}
    for y in range(h):
        for x in range(w):
            if px[x, y][3] == 0:
                continue
            dist[x, y] = next((r for r in range(1, 5) if any(
                clear(x + dx, y + dy) for dy in range(-r, r + 1) for dx in range(-r, r + 1)
                if max(abs(dx), abs(dy)) == r)), 5)
    return dist


def pieces(im, least=24):
    """The texture's separate opaque pieces (4-connected) at least {@code least} pixels each way, as pixel sets.
    An atlas such as Curios' packs small buttons beside its panels; only the panels get a brass band."""
    w, h = im.size
    px = im.load()
    seen, found = set(), []
    for y in range(h):
        for x in range(w):
            if (x, y) in seen or px[x, y][3] == 0:
                continue
            todo, piece = [(x, y)], set()
            seen.add((x, y))
            while todo:
                cx, cy = todo.pop()
                piece.add((cx, cy))
                for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                    if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in seen and px[nx, ny][3]:
                        seen.add((nx, ny))
                        todo.append((nx, ny))
            xs, ys = [p[0] for p in piece], [p[1] for p in piece]
            if max(xs) - min(xs) + 1 >= least and max(ys) - min(ys) + 1 >= least:
                found.append(piece)
    return found


def within(im, rect):
    """A copy with everything outside rect cleared, so a panel's edge is measured on its own."""
    out = Image.new("RGBA", im.size)
    out.paste(im.crop(rect), rect[:2])
    return out


def kit(im, panel, rects=None):
    im = im.convert("RGBA")
    src = im.copy()
    px, sp = im.load(), src.load()
    big, dist = [], {}
    if panel:
        for part in [within(src, r) for r in rects] if rects else [src]:
            found = pieces(part)
            big += found
            dist.update({p: d for p, d in edge_distance(part).items() if any(p in piece for piece in found)})
    w, h = im.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = sp[x, y]
            if a == 0 or not (r == g == b):
                continue
            c = ramp(r)
            d = dist.get((x, y), 5)
            if panel and d in (2, 3):              # the bevel: a brass band, lit from the top left
                c = rgb(BRASS_DARK if r < 0x80 or r == 0xC6 else BRASS_HI if d == 2 else BRASS)
            elif panel and d == 4 and r == 0xC6:   # the band's shadow on the parchment, as on the HUD plate
                c = rgb(SHADOW)
            elif r == 0xC6 and grain(x, y):
                c = rgb(GRAIN)                     # parchment grain, fixed to the texture
            px[x, y] = (*c, a)
    for piece in big:
        rivets(im, dist, piece)
    return im


def rivets(im, dist, piece):
    """A rivet on the brass band at each of a panel's four outer corners."""
    xs, ys = [p[0] for p in piece], [p[1] for p in piece]
    x0, y0, x1, y1 = min(xs), min(ys), max(xs) + 1, max(ys) + 1
    px = im.load()
    for cx, cy in ((x0 + 2, y0 + 2), (x1 - 4, y0 + 2), (x0 + 2, y1 - 4), (x1 - 4, y1 - 4)):
        if dist.get((cx, cy), 0) < 2:
            continue
        px[cx, cy] = (*rgb(BRASS_HI), 255)
        for p in ((cx + 1, cy), (cx, cy + 1), (cx + 1, cy + 1)):
            if dist.get(p, 0) >= 2:
                px[p] = (*rgb(OUTLINE), 255)


def engrave(im):
    """Any opaque pixel is the cut; the clear pixel below-right of a cut is its lit lip."""
    im = im.convert("RGBA")
    w, h = im.size
    src = im.load()
    cut = {(x, y) for y in range(h) for x in range(w) if src[x, y][3] > 0}
    out = Image.new("RGBA", (w, h))
    px = out.load()
    for x, y in cut:
        if (x + 1, y + 1) not in cut and x + 1 < w and y + 1 < h:
            px[x + 1, y + 1] = (*rgb(LIP), 255)
    for x, y in cut:
        px[x, y] = (*rgb(ENGRAVE), 255)
    return out


# Iron's spell bar and wheel frames in icons.png (SpellBarOverlay, SpellWheelOverlay; #340): (x, y, w, h) -> how
# each is re-inked. Frames keep their shading but take a brass ramp (bright for the selection, dark for the rest,
# leather for a spell cast from an item rather than the spellbook); the veil over unselected spells is the kit's
# outline brown and the cooldown fill is parchment, both at their own alpha. The cast and mana bars in the same atlas
# are off (IronsSpellbooksCompat), so they stay as they are.
BRASS_RAMP = [(0.0, OUTLINE), (0.35, BRASS_DARK), (0.7, BRASS), (1.0, BRASS_HI)]
DARK_BRASS_RAMP = [(0.0, OUTLINE), (0.5, 0x5E4A32), (1.0, BRASS_DARK)]
LEATHER_RAMP = [(0.0, OUTLINE), (0.5, 0x4A3020), (1.0, 0x7A5038)]
SPELL_HUD = [
    ((0, 84, 22, 22), BRASS_RAMP),          # the selected spell's frame
    ((22, 84, 22, 22), DARK_BRASS_RAMP),    # an unselected spellbook spell: frame and veil
    ((44, 84, 22, 22), DARK_BRASS_RAMP),    # the cooldown frame and its fill
    ((66, 84, 22, 22), DARK_BRASS_RAMP),    # every slot's backing ring
    ((132, 84, 22, 22), LEATHER_RAMP),      # an unselected spell from an item
    ((0, 106, 32, 32), DARK_BRASS_RAMP),    # the wheel's frame
    ((32, 106, 32, 32), BRASS_RAMP),        # the wheel's frame on the selected spell
]
COOLDOWN = (0xFF, 0xFF, 0xFF)   # Iron's cooldown fill; its other translucent pixels are the veil


def ramp_of(stops, t):
    for (t0, c0), (t1, c1) in zip(stops, stops[1:]):
        if t <= t1:
            return mix(c0, c1, (t - t0) / (t1 - t0))
    return rgb(stops[-1][1])


def spell_hud(im):
    """Iron's spell bar and wheel frames in brass, its veil and cooldown fill in the kit's ink and parchment."""
    im = im.convert("RGBA")
    px = im.load()
    for (x0, y0, w, h), stops in SPELL_HUD:
        box = [(x, y) for y in range(y0, y0 + h) for x in range(x0, x0 + w) if px[x, y][3] > 0]
        lum = {p: sum(px[p][:3]) / 3 for p in box if px[p][3] == 255}
        lo, hi = min(lum.values(), default=0), max(lum.values(), default=255)
        for p in box:
            r, g, b, a = px[p]
            if a < 255:   # translucent: the veil darkens, the cooldown fill lightens
                c = rgb(OUTLINE) if (r, g, b) != COOLDOWN else rgb(0xEEDFB8)
            else:
                c = ramp_of(stops, (lum[p] - lo) / (hi - lo) if hi > lo else 0.0)
            px[p] = (*c, a)
    return im


def write(name, im, z=None):
    out = OUT / name
    out.parent.mkdir(parents=True, exist_ok=True)
    im.save(out)
    if z is not None and name + ".mcmeta" in z.namelist():
        (OUT / (name + ".mcmeta")).write_bytes(z.read(name + ".mcmeta"))


def recolour(jar, rules):
    count = 0
    with zipfile.ZipFile(jar) as z:
        for name in z.namelist():
            if not name.endswith(".png") or any(s in name for s in SKIP):
                continue
            kind = next((k for prefix, k in rules if name.startswith(prefix)), None)
            if kind is None:
                continue
            im = Image.open(io.BytesIO(z.read(name)))
            out = engrave(im) if kind == "icon" else spell_hud(im) if kind == "spell_hud" \
                else kit(im, kind == "panel", PANEL_RECTS.get(name))
            write(name, out, z)
            count += 1
    return count


# The pack's inventory (inventory/InventoryLayout.java): vanilla's top with your own grid made 3x3, then eight slot
# rows (the worn pack's four, a head line for the sort control, your own three, the hotbar) instead of four, so 254
# tall; the accessory column's pieces to its right at u 176, with a gutter left of each well for its eye, and below
# them at v 32 the vanity strip's (the vanity places and their dyes, right of the panel).
INVENTORY = "assets/exile_core/textures/gui/container/inventory.png"
BLOCKED = "assets/exile_core/textures/gui/sprites/inventory/blocked.png"
ROW, GAP, BOTTOM = (83, 101), (137, 141), (159, 166)   # vanilla's slot row, its gap above the hotbar, its bottom edge
HEIGHT, HEAD = 254, 4   # the panel's height; the head line over your own rows, in GAPs (16 px)
GUTTER = 9             # the eye's room left of a column well (KitButton.SMALL + 2)


def tall_inventory(z):
    """Vanilla's inventory panel, grown to six rows, in greys (the ramp runs after)."""
    src = Image.open(io.BytesIO(z.read("assets/minecraft/textures/gui/container/inventory.png"))).convert("RGBA")
    out = Image.new("RGBA", (256, 256))
    parts = [(0, 83)] + [ROW] * 4 + [GAP] * HEAD + [ROW] * 3 + [GAP, ROW, BOTTOM]
    y = 0
    for y0, y1 in parts:
        out.paste(src.crop((0, y0, 176, y1)), (0, y))
        y += y1 - y0
    assert y == HEIGHT, y
    # Your own grid, 3x3 at (80, 8), its arrow and its result at (152, 26), where vanilla's 2x2 stood.
    out.paste(Image.new("RGBA", (76, 40), (198, 198, 198, 255)), (96, 16))
    well = src.crop((7, ROW[0], 25, ROW[1]))
    for r in range(3):
        for c in range(3):
            out.paste(well, (79 + 18 * c, 7 + 18 * r))
    out.paste(src.crop((135, 29, 151, 42)), (134, 28))   # the arrow
    out.paste(src.crop((153, 27, 171, 45)), (151, 25))   # the result's well
    return src, out


def column_pieces(src, slots=3):
    """The accessory column: vanilla's left edge, a gutter for the eye, one well, parchment, and its right edge far
    enough out to be cut off, so only the left, top and bottom carry the brass band. Returns top cap, one slot band,
    bottom cap, each 32 + GUTTER wide."""
    h, w = 7 + 18 * slots + 7, 32 + GUTTER
    col = Image.new("RGBA", (w + 8, h))
    fill = src.crop((25 + 8, ROW[0] + 8, 25 + 9, ROW[0] + 9))   # panel grey, from inside a gap
    for k in range(slots):
        y = 7 + 18 * k
        col.paste(src.crop((0, ROW[0], 7, ROW[1])), (0, y))
        col.paste(fill.resize((GUTTER, 18)), (7, y))
        col.paste(src.crop((7, ROW[0], 25, ROW[1])), (7 + GUTTER, y))
        col.paste(fill.resize((8, 18)), (25 + GUTTER, y))
    for y0, y1, at in ((0, 7, 0), (BOTTOM[0], BOTTOM[1], h - 7)):   # the caps, stretched across the gutter
        col.paste(src.crop((0, y0, 7, y1)), (0, at))
        col.paste(src.crop((7, y0, 8, y1)).resize((GUTTER, y1 - y0)), (7, at))
        col.paste(src.crop((7, y0, 33, y1)), (7 + GUTTER, at))
    for y in range(h):   # vanilla's right edge, past the crop
        col.paste(src.crop((169, min(max(y, 7), 20), 176, min(max(y, 7), 20) + 1)), (w + 1, y))
    col = kit(col, True).crop((0, 0, w, h))
    return col.crop((0, 0, w, 7)), col.crop((0, 7 + 18, w, 7 + 36)), col.crop((0, h - 7, w, h))


STRIP_W = 50   # the vanity strip's pieces: TUCK under the panel, then VanityLayout.STRIP_WIDTH (47) past its edge


def strip_pieces(src, slots=3):
    """The vanity strip right of the panel (vanity/VanityLayout.strip, drawn by VanityClient.strip): parchment two
    slots wide and vanilla's right edge, its left edge far enough out to be cut off (it tucks under the panel), so
    only the top, right and bottom carry the brass band. The wells are the vanity frames, drawn over it. Returns top
    cap, one slot row's band, bottom cap, each STRIP_W wide."""
    h, w = 7 + 18 * slots + 7, STRIP_W
    strip = Image.new("RGBA", (8 + w, h))
    fill = src.crop((25 + 8, ROW[0] + 8, 25 + 9, ROW[0] + 9))   # panel grey, from inside a gap
    strip.paste(fill.resize((8 + w - 7 - 7, h)), (7, 0))
    for y in range(h):   # vanilla's left edge, before the crop, and its right edge
        edge = min(max(y, 7), 20)
        strip.paste(src.crop((0, edge, 7, edge + 1)), (0, y))
        strip.paste(src.crop((169, edge, 176, edge + 1)), (8 + w - 7, y))
    for y0, y1, at in ((0, 7, 0), (BOTTOM[0], BOTTOM[1], h - 7)):   # the caps, stretched across, with their corners
        strip.paste(src.crop((0, y0, 7, y1)), (0, at))
        strip.paste(src.crop((7, y0, 8, y1)).resize((8 + w - 14, y1 - y0)), (7, at))
        strip.paste(src.crop((169, y0, 176, y1)), (8 + w - 7, at))
    strip = kit(strip, True).crop((8, 0, 8 + w, h))
    return strip.crop((0, 0, w, 7)), strip.crop((0, 7 + 18, w, 7 + 36)), strip.crop((0, h - 7, w, h))


def blocked(panel):
    """A blocked-out slot: the well's rim kept, filled level with the parchment and hatched."""
    well = panel.crop((7, ROW[0], 25, ROW[1])).copy()
    px = well.load()
    for y in range(1, 17):
        for x in range(1, 17):
            hatch = (x + y) % 4 == 0
            px[x, y] = (*rgb(GRAIN if grain(x, y) else PANEL), 255) if not hatch else (*rgb(HATCH), 255)
    return well


def inventory(client):
    with zipfile.ZipFile(client) as z:
        src, tall = tall_inventory(z)
    panel = kit(tall.crop((0, 0, 176, HEIGHT)), True)
    out = Image.new("RGBA", (256, 256))
    out.paste(panel, (0, 0))
    top, band, bottom = column_pieces(src)
    out.paste(top, (176, 0))
    out.paste(band, (176, 7))
    out.paste(bottom, (176, 25))
    top, band, bottom = strip_pieces(src)   # the vanity strip's, below them at v 32 (VanityClient.STRIP_V)
    out.paste(top, (176, 32))
    out.paste(band, (176, 39))
    out.paste(bottom, (176, 57))
    write(INVENTORY, out)
    write(BLOCKED, blocked(panel))
    return 2


# The pack's own slot icons: silhouettes kept in tools/gui/icons/ (engraving is not idempotent, so the source stays
# apart from the output), engraved like vanilla's and Curios'.
OWN_ICONS = ROOT / "tools/gui/icons"
OWN_ICON_DIR = "assets/exile_core/textures/slot/"


def own_icons():
    for src in sorted(OWN_ICONS.glob("*.png")):
        write(OWN_ICON_DIR + src.name, engrave(Image.open(src)))
    return len(list(OWN_ICONS.glob("*.png")))


def l2_tabs():
    found = sorted(ROOT.glob(L2_LIBRARY))
    if not found:
        print("No l2library jar under pack-run; L2 Tabs' sprites were skipped")
        return 0
    with zipfile.ZipFile(found[-1]) as z:
        nested = next(n for n in z.namelist() if "/l2tabs-" in n)
        return recolour(io.BytesIO(z.read(nested)), L2_TABS)


def main(client=CLIENT_JAR, *jars):
    count = recolour(client, VANILLA) + inventory(client) + own_icons()
    rules = {"Curios": CURIOS, "Sophisticated Core": SOPHISTICATED}
    for i, (name, pattern, own) in enumerate(MODS):
        found = [j for j in sorted(CACHE.glob(pattern)) if "sources" not in j.name]
        jar = jars[i] if i < len(jars) else (found[-1] if found else None)
        if jar:
            count += recolour(jar, own or rules[name])
        else:
            print(f"{name} jar not found (run a Gradle build first); its screens were skipped")
    count += l2_tabs()
    print(f"wrote {count} textures under {OUT.relative_to(ROOT)}/assets")


if __name__ == "__main__":
    main(*[Path(a) for a in sys.argv[1:]])
