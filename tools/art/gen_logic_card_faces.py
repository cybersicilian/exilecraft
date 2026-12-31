"""Logic card faces (#1499; docs/progression/spellcraft.md, § 2a): a blank card, one sigil per test, one mark per kind
and the "not" strike, drawn as pixel grids in vanilla's manner (the deck card's frame and palette, ink lit from the top),
and the item models that stack them: one per kind, test and setting, chosen by the `exile_core:logic` item property
(LogicCardFace). Run from the repository root; writes into Exile Core's assets. A face drawn from a ChatGPT draft
(tools/textures/layered_drafts.py) is left to that script; a new test's sigil is drawn here until it has one.

    python3 tools/art/gen_logic_card_faces.py
"""
import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/textures"))
from item_drafts import drawn  # noqa: E402

ASSETS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
TEX = ASSETS / "textures/item/logic_card"
MODELS = ASSETS / "models/item"

# The deck card's palette: frame, parchment, shade, highlight; the ink is its emblem's two purples.
PAL = {"D": "3b2a1a", "c": "e8d6a8", "t": "b89a6a", "w": "fff4d6", "P": "5b3fa0", "p": "9b7be0", "R": "962828"}

CARD = """
................
...DDDDDDDDDD...
...DwcccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DccccccctD...
...DttttttttD...
...DDDDDDDDDD...
................"""

# Append only. The item property uses LogicCard.Kind and Check ordinals. When is Branch with one arm.
KINDS = {
    "branch": ("19463e", "24816b", (
        "DDDDDDDDDDDDDDDD", "DggwggggggggwggD", ".DggwwwggwwwggD.",
        "..DggggwwggggD..", "...DgggwwgggD...", "....DDDDDDDD....")),
    "seek": ("62301c", "b85820", (
        "..DDDDDDDDDD....", ".DgggggwwwggD...", ".DggggwgggwggD..",
        ".DgggggwwwggggD.", ".DggggggggwwgD..", "..DDDDDDDDDDD...")),
    "repeat": ("192e58", "355eb4", (
        "...DDDDDDDDDD...", "..DggwwwwwgggD..", "..DgwgggggwggD..",
        "..DggwggggwggD..", "..DgwwwwwwgggD..", "...DDDDDDDDDD...")),
    "when": ("512044", "9A4975", (
        "..DDDDDDDDDDDD..", ".DggggggggggggD.", ".DgggwgggggwggD.",
        ".DggggwgggwgggD.", "..DggggwwwgggD..", "...DDDDDDDDDD...")),
}


def ribbon(kind):
    shadow, silk, rows = KINDS[kind]
    shades = {"D": shadow, "g": silk, "w": PAL["w"]}
    im = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows, 10):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), rgba(shades[ch]))
    return im


CHECKS = {
    "foe": ["P.....P", ".P...P.", "..P.P..", "...P...", "..P.P..", ".P...P.", "P.....P"],
    "ally": [".PP.PP.", "PPPPPPP", "PPPPPPP", ".PPPPP.", "..PPP..", "...P...", "......."],
    "player": ["...P...", "..PPP..", "...P...", ".PPPPP.", "...P...", "..P.P..", ".P...P."],
    "undead": [".PPPPP.", "PPPPPPP", "P..P..P", "PPPPPPP", ".PP.PP.", ".P.P.P.", "......."],
    "arthropod": ["P.P.P.P", ".PPPPP.", "PPPPPPP", ".PPPPP.", "P.P.P.P", ".......", "......."],
    "wounded": ["...P...", "..PPP..", ".PPPPP.", ".PPPPP.", ".PPPPP.", "..PPP..", "......."],
    "stained": [".P...P.", "PPP.PP.", ".PPPPPP", "..PPP..", "PPPPP.P", ".PP.PP.", "P....P."],
    "ore": ["..PPP..", ".PPPPP.", "PP.P.PP", ".PPPPP.", "..PPP..", "...P...", "......."],
    "log": [".PPPPP.", "PP...PP", "P.PPP.P", "P.P.P.P", "P.PPP.P", "PP...PP", ".PPPPP."],
    "ripe_crop": ["...P...", "..PPP..", "...P...", "..PPP..", "...P...", "..PPP..", "...P..."],
    "liquid": [".......", ".PP..PP", "P..PP..", ".......", ".PP..PP", "P..PP..", "......."],
    "animal": [".P...P.", "PP...PP", ".PPPPP.", ".PPPPP.", ".P.P.P.", ".PPPPP.", "..PPP.."],
    "wet": ["...P...", "..PP...", "..PPP..", ".PPPPP.", "PP..PPP", ".PPPPP.", "..PPP.."],
    "oiled": ["....PP.", "..PPPPP", "..PP...", ".P..P..", "P....P.", "PP..PP.", ".PPPP.."],
    "chilled": ["P..P..P", ".P.P.P.", "..PPP..", "PPPPPPP", "..PPP..", ".P.P.P.", "P..P..P"],
    "burning": ["...P...", "..PP...", "..PPP.P", "P.PPPPP", "PPPPPPP", "PPP.PP.", ".P..P.."],
    "shocked": ["...PPP.", "..PPP..", ".PPP...", "PPPPPPP", "...PPP.", "..PPP..", ".PPP..."],
    "bloody": ["...P...", "...P...", ".P.P.P.", "..PPP..", "..PPP..", ".P.P.P.", "...P..."],
    "hallowed": ["..PPP..", ".PP.PP.", "..PPP..", "...P...", ".PPPPP.", "...P...", "...P..."],
    "cursed": [".PPPP..", "PP..PP.", "P..PP..", "P.P.P.P", "..PP..P", ".PP..PP", "..PPPP."],
    "growing_crop": ["....PPP", "PP.PP.P", "PPP.PP.", ".PPP...", "...P...", "...P...", ".PPPPP."],
    "water": ["...P...", "..P.P..", ".P...P.", ".P...P.", "..PPP..", ".......", "PP..PP."],
    "lava": ["..P..P.", ".P..P..", "..P..P.", ".......", ".PP..PP", "PPP.PPP", "PPPPPPP"],
    "powered": ["...P...", "...P...", ".P.P.P.", "P.....P", "P.....P", ".P...P.", "..PPP.."],
}
NOT = [(4 + i, 6) for i in range(7)]   # struck through: a red line across the sigil's middle


def rgba(hexcode):
    return tuple(int(hexcode[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def ink(rows, x0, y0):
    """A transparent layer with the glyph at (x0, y0), lit from above: the top edge of a stroke two or more pixels deep
    is light; thin strokes stay dark, so a one-pixel line reads."""
    im = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != "P":
                continue
            above = y > 0 and rows[y - 1][x] == "P"
            below = y + 1 < len(rows) and rows[y + 1][x] == "P"
            lit = not above and below
            im.putpixel((x0 + x, y0 + y), rgba(PAL["p" if lit else "P"]))
    return im


def main():
    TEX.mkdir(parents=True, exist_ok=True)
    drafts = drawn()

    def save(im, path):
        if f"exile_core:{path.relative_to(ASSETS / 'textures').with_suffix('')}" not in drafts:
            im.save(path)

    card = Image.new("RGBA", (16, 16))
    for y, row in enumerate(CARD.strip().splitlines()):
        for x, ch in enumerate(row):
            if ch != ".":
                card.putpixel((x, y), rgba(PAL[ch]))
    save(card, ASSETS / "textures/item/logic_card.png")
    for kind in KINDS:
        save(ribbon(kind), TEX / f"kind_{kind}.png")
    for check, rows in CHECKS.items():
        save(ink(rows, 4, 3), TEX / f"check_{check}.png")
    slash = Image.new("RGBA", (16, 16))
    for x, y in NOT:
        slash.putpixel((x, y), rgba(PAL["R"]))
    save(slash, TEX / "not.png")

    (MODELS / "logic_card").mkdir(parents=True, exist_ok=True)
    overrides, index = [], 0
    for kind in KINDS:
        for check in CHECKS:
            for inverted in (False, True):
                name = f"{kind}_{check}" + ("_not" if inverted else "")
                layers = ["exile_core:item/logic_card", f"exile_core:item/logic_card/kind_{kind}",
                          f"exile_core:item/logic_card/check_{check}"] + (["exile_core:item/logic_card/not"] if inverted else [])
                model = {"parent": "minecraft:item/generated",
                         "textures": {f"layer{i}": t for i, t in enumerate(layers)}}
                (MODELS / "logic_card" / f"{name}.json").write_text(json.dumps(model, indent=2) + "\n")
                overrides.append({"predicate": {"exile_core:logic": index}, "model": f"exile_core:item/logic_card/{name}"})
                index += 1
    base = {"parent": "minecraft:item/generated", "textures": {"layer0": "exile_core:item/logic_card"},
            "overrides": overrides}
    (MODELS / "logic_card.json").write_text(json.dumps(base, indent=2) + "\n")
    print(f"logic card: {len(KINDS)} kinds, {len(CHECKS)} tests, {index} models")


if __name__ == "__main__":
    main()
