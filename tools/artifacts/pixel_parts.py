"""Native 16px part drawings for the heirloom library (#3285).

Run with --check for pixel parity, --into DIR for an alternate library, or --write to update resources.
Coordinates are local to layouts.json. Shared join lines let any grip, wrapping or stone fit its socket.
"""
import argparse
from pathlib import Path

from PIL import Image

from artparts import HERE, LIBRARY, SIZE, drawing_library, load

LAYOUTS = load(HERE / "layouts.json")
MATERIALS = load(HERE / "materials.json")
RAMPS = load(HERE.parent / "textures/palette.json")["ramps"]

# Six steps from the cut edge to the glint. Dots leave the layer underneath visible.
PIECES = {
    "blade/head": """
        .......000
        ......0540
        .....05530
        ....054210
        ...054210.
        ..054210..
        .054210...
        054210....
        04310.....
        0000......""",
    "blade/handle": """
        ..00.....
        ..050....
        ...0430..
        ....0420.
        ...03.210
        ..03.0.00
        003.0....
        0520.....
        000......""",
    "blade/binding": """
        ..000
        .0540
        04210
        0310.
        000..""",
    "axe/head": """
        ..0000...
        ..055500.
        ...044430
        000433340
        043322340
        032112340
        .00.02440
        ...04340.
        ...0000..""",
    "axe/handle": """
        ..........00
        .........040
        ........0310
        .......0310.
        ......0310..
        .....0410...
        ....0420....
        ...0420.....
        ..0420......
        .0420.......
        0530........
        000.........""",
    "axe/binding": """
        0540
        5430
        0432
        0031""",
    "helm/plate": """
        ....000000....
        ..0055544300..
        .054444333320.
        .054433332210.
        05433223222210
        05444453333310
        01000043000010
        04311043011210
        04232031023120
        04212021022120
        03212011022110
        .032212122210.
        ..0000000000..""",
    "helm/binding": """
        00......00
        040....030
        0520000420
        .04333220.
        ..000000..""",
    "ring/setting": """
        ...000000...
        ..05444320..
        .0542223310.
        054300003210
        0430....0320
        0420....0210
        0310....0210
        0320....0420
        042100004320
        .0432235430.
        ..03222210..
        ...000000...""",
    "amulet/setting": """
        ..0000..
        .054430.
        05444320
        05433320
        04322210
        04311230
        04432210
        .054320.
        ..0000..""",
    "amulet/binding": """
        50........40
        40........30
        040......030
        .040....030.
        ..40....30..
        ..040..030..
        ...030030...
        ....0420....
        .....00.....""",
    "crown/setting": """
        .......00.......
        ...00.0550.00...
        00.0400540030.00
        0504505443040030
        0544304433033320
        .05434322332220.
        .04322111122210.
        .01111111111110.
        .05554444443320.
        .04333332222210.
        ..000000000000..""",
    "chalice/setting": """
        ..00000000..
        005554443300
        041111111120
        055554444330
        054433332220
        044332222110
        .0432222110.
        .0433221210.
        ..04222210..
        ...004300...
        ....0420....
        ....0320....
        ...054320...
        .0054433200.
        054443332210
        000000000000""",
    "idol/plate": """
        ...0000...
        ..054430..
        .05433220.
        .04323210.
        .04100120.
        .04322310.
        ..043210..
        .00433200.
        0543443220
        0434332320
        0323332210
        .03222210.
        0542104320
        0432103210
        0544333220
        0000000000""",
    "banner/cloth": """
        00000000000
        05554433320
        04334322210
        04334322210
        04334322210
        04334322210
        04334322210
        04334222210
        04332012210
        04320.01220
        0320...0120
        000.....000""",
    "banner/handle": """
        .00.
        0540
        0320
        0400
        0400
        0300
        0300
        0300
        0300
        0300
        0300
        0300
        0300
        0300
        0420
        000.""",
    "book/cloth": """
        .0000000000000
        05443333333220
        04315333333210
        04314333332210
        04314333332210
        04314333332210
        04314333322210
        04314333222210
        04314332222210
        04314322222210
        03213322222210
        03211111111110
        02555444444430
        .0000000000000""",
    "book/setting": """
        .0000....00000
        05430....04530
        0430......0320
        030........020
        00..........00
        ..........0000
        .........05430
        .........03210
        ..........0000
        00..........00
        040........030
        0430......0310
        05430....04320
        .0000....00000""",
    "instrument/frame": """
        .........0000...
        .........05430..
        ........0544320.
        ........05433300
        .......054433210
        ......0544332210
        .....0544332210.
        00..0544332210..
        0500544322210...
        045543222110....
        .0322211000.....
        ..000000........""",
    "instrument/setting": """
        .00....
        0540...
        04530..
        004430.
        0404320
        .040320
        ..04020
        ...0000""",
}

# Local tool marks. A dot keeps the light from the shape, + and - raise or cut it.
# These repeat inside each piece, leaving its silhouette and holes intact.
FINISH = {
    "amethyst": ".+.../+.--./...+./..+..",
    "quartz": ".+..-/+..-./..-../.-..+",
    "starglass": "...+./..+5+/...+./-....",
    "oak": "..-/..-/..+/.../..-",
    "dragon_bone": "...++/++.../..---/...++/++...",
    "moonhorn": "..+./.+../+..-/-..+",
    "stone": "..-../...+./.+.../.-..-",
    "flint": "..-+/.-+./-+../+..-",
    "leather": "..../.-../.+../....",
    "dreadvelvet": ".-..+/.+..+/.+..-",
    "cordage": "..+/.+./+..",
    "copper": ".-.../..+../..-../...+.",
    "bellbronze": ".../+++/---/.../...",
    "cast_iron": "....-/.-.../..-../....+",
    "iron": "...-./...+./.-.../..+..",
    "lead": "..../----/..../....",
    "silver": "....+/...+./..+../.+.../+....",
    "gold": ".+..-/..+../..-../...+.",
    "electrum": "....++/...++./..++../.++.../++...-",
    "brass": ".+..-/.+..-/.+.../.+...",
    "rose_gold": "...../..+../.+-+./..+../.....",
    "bronze": "....../---.../+++.../....../...---/...+++",
    "steel": "..+.-./.+.-../+.-.../.-...+/-...+.",
    "scorchsteel": ".5.../...5./..5../.5.../..5..",
    "obsidian": ".+.../..+../.--+./....+",
    "manasteel": "..+./.+../..+./...+",
    "knightmetal": "...../..+../.+.+./..-../.....",
    "cobalt": "...-/..-+/-+../+...",
    "manyullyn": "...+./..+-./.+-../..+../...+.",
    "terrasteel": "...../..+.+/...+./..+../.+...",
    "elementium": "...+./..+.+/.+.../..+..",
    "gravewax": "...../.-.../.+.-./...+./..+..",
    "starsteel": "....../..+.../.+5+../..+.../.....5/......",
    "adamant": "...+../..+.+./.+...+/..+.+./...+..",
    "enderite": "...-./..-+./...+./....+",
    "nullium": "..5../.5.5./..0../...5./....5",
}

# Cuts are per socket, from a tiny triangular cabochon to a six-pixel signet.
SOCKETS = {
    "blade": "050/431/010", "helm": "040/531/020",
    "ring": ".0000./054430/543321/432211/032140/.0000.",
    "amulet": ".54./5431/2321/.12.", "crown": "0550/5431/3211/0120",
    "chalice": ".55./4321/3213/.11.", "idol": "0540/4321/3214/0110",
}
FACETS = {
    "starglass": "5.5/.5./5.5", "shardglass": ".5./5../..4", "amethyst": ".4./.2./.4.",
    "ruby": "5../.3./..4", "sapphire": "..4/.4./3..", "quartz": ".55/5../.3.", "amber": "5../..4/.4.",
}


def colour(ramp, step):
    shades = RAMPS[ramp]
    return bytes.fromhex(shades[round(step * (len(shades) - 1) / 5)] + "ff")


# Keep the entire stack within 16 colours, reserving three for inlay and two for wear.
# In particular the blade can have four independent materials under both marks.
STEPS = {
    2: (0, 0, 0, 4, 4, 4),
    3: (0, 0, 3, 3, 5, 5),
    4: (0, 2, 2, 3, 5, 5),
    5: (0, 1, 2, 3, 3, 5),
}
BUDGETS = {
    "blade": {"head": 4, "binding": 2, "handle": 3, "gem": 2},
    "axe": {"head": 5, "binding": 3, "handle": 3},
    "helm": {"plate": 5, "binding": 3, "gem": 3},
    "amulet": {"setting": 5, "binding": 3, "gem": 3},
}


# The culture's material can be the primary part even when it usually
# only fills a socket. Crystal blades have a stepped edge, the cut bowl
# sits on a taller foot, and square signets leave room for the round gem.
CRYSTAL = {"amethyst", "obsidian", "quartz", "starglass"}
CUT_STONE = {
    "blade": """
        .......000
        ......0550
        .....05430
        ....054321
        ...0054310
        ..0544310.
        .0544310..
        0544310...
        044310....
        00000.....""",
    "ring": """
        ..00000000..
        .0554443320.
        054332221320
        043300003220
        0430....0320
        0420....0420
        0410....0310
        0320....0210
        032000000320
        043332223210
        .0432222210.
        ..00000000..""",
    "crown": """
        ...0...00...0...
        ..050.0550.050..
        .0540054400430..
        .05440544304330.
        0544435443323320
        0544334333222230
        .04432111123320.
        .04321111112310.
        .05555544444320.
        ..043332222210..
        ...0000000000...""",
    "chalice": """
        000000000000
        055554444330
        042111111120
        054444333330
        .0434332320.
        .0433322320.
        .0433322320.
        ..04332220..
        ...043220...
        ....0420....
        ....0520....
        ....0430....
        ...054320...
        ..05444320..
        ..04333210..
        ..00000000..""",
}

# A culture's standard hangs from its ordinary pole. Plate scales, crystal
# fringe and rounded brocade give the three weights distinct hems.
STANDARDS = {
    "scales": """
        00000000000
        05455445540
        04322332220
        04435443430
        03221222120
        05445544430
        04322332220
        04435443430
        03221222120
        05544444330
        04333222210
        00000000000""",
    "fringe": """
        00000000000
        05544444330
        04433443320
        04533442320
        04332442320
        04533442320
        04332442320
        04331442220
        05430443020
        04200432010
        .00..030.0.
        ......0....""",
    "brocade": """
        00000000000
        05554444430
        04323333210
        04234444320
        04234333220
        04234333220
        04234333220
        04233333210
        04322222310
        .054444320.
        ..0433320..
        ...00000...""",
}


def outline(form, slot, material):
    if slot == "gem":
        return SOCKETS[form].split("/")
    if form == "banner" and slot == "cloth" and material not in {"leather", "dreadvelvet"}:
        if material in CRYSTAL:
            return STANDARDS["fringe"].split()
        if material in {"gold", "rose_gold", "silver", "electrum", "starsteel"}:
            return STANDARDS["brocade"].split()
        return STANDARDS["scales"].split()
    if material in CRYSTAL and slot in {"head", "setting"} and form in CUT_STONE:
        return CUT_STONE[form].split()
    return PIECES[f"{form}/{slot}"].split()


def piece(form, slot, material):
    gem = slot == "gem"
    design = outline(form, slot, material)
    relief = (FACETS if gem else FINISH)[material].split("/")
    x0, y0, x1, y1 = LAYOUTS[form][slot]["box"]
    assert len(design) == y1 - y0 and all(len(row) == x1 - x0 for row in design), (form, slot)
    ramp = MATERIALS[material]["ramps"][0]
    budget = BUDGETS.get(form, {}).get(slot, 5 if slot in {"gem", "cloth", "frame"} else 6)
    steps = STEPS.get(budget, range(6))
    pixels = {}
    for y, row in enumerate(design):
        for x, cell in enumerate(row):
            if cell == ".":
                continue
            step = int(cell)
            line = relief[y % len(relief)]
            cut = line[x % len(line)]
            if step:
                if cut.isdigit():
                    step = int(cut)
                elif cut != ".":
                    step = max(1, min(5, step + (1 if cut == "+" else -1)))
            pixels[x0 + x, y0 + y] = colour(ramp, steps[step])
    return pixels


# Row masks read left to right. Use full-size crests on broad surfaces and
# narrower cuts on blades, bands and mounts. All variants keep a dark recess.
WIDE = {
    "house_mark": [(31, 17, 31, 10, 4), (31, 21, 21, 10, 4), (21, 31, 17, 10, 4), (31, 17, 21, 14, 4)],
    "battle": [(17, 10, 4, 10, 17), (19, 10, 4, 10, 25), (25, 10, 4, 10, 19), (27, 10, 4, 10, 27)],
    "knot": [(14, 17, 14, 17, 14), (10, 21, 10, 21, 10), (6, 9, 14, 18, 12), (12, 18, 14, 9, 6)],
    "chain": [(12, 16, 17, 1, 6), (6, 1, 17, 16, 12), (24, 17, 2, 20, 3), (3, 17, 8, 5, 24)],
    "star": [(4, 4, 31, 4, 4), (4, 14, 27, 14, 4), (4, 14, 31, 14, 4), (4, 10, 17, 10, 4)],
}
SLIM = {
    "house_mark": [(7, 5, 7, 5, 2), (7, 5, 5, 7, 2), (5, 7, 5, 5, 2), (7, 7, 5, 7, 2)],
    "battle": [(5, 5, 2, 5, 5), (5, 2, 2, 5, 5), (5, 5, 2, 2, 5), (5, 2, 5, 2, 5)],
    "knot": [(2, 5, 2, 5, 2), (6, 5, 2, 5, 3), (3, 5, 2, 5, 6), (2, 5, 7, 5, 2)],
    "chain": [(6, 4, 0, 1, 3), (3, 1, 0, 4, 6), (6, 4, 1, 5, 3), (3, 1, 4, 5, 6)],
    "star": [(2, 2, 7, 2, 2), (2, 7, 2, 2, 2), (2, 2, 2, 7, 2), (2, 7, 5, 7, 2)],
}

# First row and centreline. The pendant carries a horizontal cut under the stone.
CUTS = {
    "blade": (2, [13, 12, 11, 10, 9]), "axe": (2, [12, 12, 12, 12, 12]),
    "helm": (2, [4] * 5), "ring": (8, [4] * 5), "amulet": (12, [7] * 5),
    "crown": (7, [4] * 5), "chalice": (3, [4] * 5), "idol": (8, [7] * 5),
    "banner": (4, [9] * 5), "book": (5, [7] * 5), "instrument": (6, [9, 9, 8, 7, 6]),
}


def inlay_cells(form):
    broad = form in {"helm", "idol", "banner", "book"}
    width = 5 if broad else 3
    y, centres = CUTS[form]
    for row, cx in enumerate(centres):
        for col in range(width):
            x = cx + col - width // 2
            point = (cx + row - 2, y + col) if form == "amulet" else (x, y + row)
            yield point, row, col, width


def engraving(form, name):
    motif, variant = name.rsplit("_", 1)
    gold, glint, dark = colour("starglass", 3), colour("gold", 5), colour("ink", 0)
    pixels = {}
    for point, row, col, width in inlay_cells(form):
        bits = (WIDE if width == 5 else SLIM)[motif][int(variant)][row]
        lit = bits & (1 << (width - col - 1))
        highlight = row < 2 or col == width // 2
        pixels[point] = (glint if highlight else gold) if lit else dark
    return pixels


# Anchor an exposed edge and a second scrape, away from the gem and the inlay.
# Local x can run either way so the cuts face into the object.
SCARS = {
    "blade": ((15, 0, -1), (8, 7, 1)), "axe": ((14, 4, 1), (9, 3, -1)),
    "helm": ((12, 3, -1), (3, 9, 1)), "ring": ((12, 8, -1), (8, 13, 1)),
    "amulet": ((11, 8, -1), (4, 9, 1)), "crown": ((13, 7, -1), (7, 11, 1)),
    "chalice": ((12, 4, -1), (5, 13, 1)), "idol": ((10, 2, 1), (5, 13, 1)),
    "banner": ((12, 3, 1), (6, 9, 1)), "book": ((12, 3, -1), (4, 10, 1)),
    "instrument": ((14, 5, -1), (3, 10, 1)),
}
# Bright paired scores, a branching fracture, or a spreading oxide bloom.
WEATHERING = {
    "worn": (("silver", 5), ("silver", 0), ("..X/.Xo/Xo.", ".X./Xo./o..")),
    "battered": (("ink", 0), ("silver", 5), ("XXo/.XX/Xo.", "Xo./XXo/.X.")),
    "tarnished": (("chord_teal", 3), ("verdigris", 1), ("oXo/XXo/Xo.", "oX./XXo/oX.")),
}


def marks(form, slot, name):
    if slot == "engraving":
        return engraving(form, name)
    light, shadow, cuts = WEATHERING[name]
    colours = {"X": colour(*light), "o": colour(*shadow)}
    protected = {point for point, *_ in inlay_cells(form)}
    if form in SOCKETS:
        x0, y0, _, _ = LAYOUTS[form]["gem"]["box"]
        protected.update((x0 + x, y0 + y) for y, row in enumerate(SOCKETS[form].split("/"))
                         for x, cell in enumerate(row) if cell != ".")
    pixels = {}
    for (cx, cy, dx), cut in zip(SCARS[form], cuts):
        for y, row in enumerate(cut.split("/")):
            for x, cell in enumerate(row):
                point = (cx + dx * x, cy + y)
                if cell != "." and point not in protected:
                    pixels[point] = colours[cell]
    return pixels


def draw(pid):
    form, slot, name = pid.split("/")
    if slot in {"engraving", "wear"}:
        pixels = marks(form, slot, name)
        x0, y0, x1, y1 = LAYOUTS[form]["marks"]
        pixels = {(x, y): c for (x, y), c in pixels.items() if x0 <= x < x1 and y0 <= y < y1}
    else:
        pixels = piece(form, slot, name)
    data = b"".join(pixels.get((x, y), bytes(4)) for y in range(SIZE) for x in range(SIZE))
    return Image.frombytes("RGBA", (SIZE, SIZE), data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--check", action="store_true")
    mode.add_argument("--write", action="store_true")
    mode.add_argument("--into", type=Path)
    args = parser.parse_args()
    stale = []
    for ids in drawing_library().values():
        for pid in ids:
            path = (args.into or LIBRARY) / f"{pid}.png"
            image = draw(pid)
            if path.exists() and Image.open(path).convert("RGBA") == image:
                continue
            if args.check:
                stale.append(pid)
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                image.save(path)
    if stale:
        raise SystemExit("Stale parts: " + ", ".join(stale))


if __name__ == "__main__":
    main()
