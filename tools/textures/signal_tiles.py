"""Generate the workshop controls and the Frontier signal lamp at 16 px.

Run signal_tiles.py [--check]. The daylight-detector base samples side
rows 10–15. Both faces share the station palette and its light direction.
"""
from __future__ import annotations

import argparse
from io import BytesIO
from pathlib import Path

from station_tiles import paint

ROOT = Path(__file__).resolve().parents[2]
GATES = {
    "and": ("11111100", "11111110", "11111111", "11111111", "11111111", "11111111", "11111110", "11111100"),
    "or":  ("11110000", "01111100", "00111110", "00111111", "00111111", "00111110", "01111100", "11110000"),
    "xor": ("10111000", "01011100", "00101110", "00101111", "00101111", "00101110", "01011100", "10111000"),
}
DIGITS = {
    1: ("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    3: ("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    5: ("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
}


def face(name: str, rows: list[str], trim="brass", lens="glass", body="blackened_iron"):
    return paint(f"{name} {body} {trim} {lens} cut", rows)


def gate(symbol: str, invert: bool, lit: bool):
    name = (("xnor" if symbol == "xor" else "n" + symbol) if invert else symbol) + "_gate" + ("_on" if lit else "")
    rows = [list(row) for row in (
        "..1..........1..", ".fg..........fg.", ".da##########da.", "..############..",
        "..############..", "dee###########..", "abc###########..", "..##############",
        "..##############", "dee###########..", "abc###########..", "..############..",
        "..############..", ".fg##########fg.", ".ca..........ca.", "..1..........1..")]
    # The leading edge of the brass insert catches the light. An open ring
    # on the output is the inversion bubble in a logic diagram.
    mask = GATES[symbol]
    x0 = 3 if invert else 4
    for y, line in enumerate(mask):
        for x, value in enumerate(line):
            if value == "0":
                continue
            edge = not y or mask[y - 1][x] == "0" or not x or line[x - 1] == "0"
            low = y == 7 or mask[y + 1][x] == "0"
            rows[y + 4][x0 + x] = ("G" if edge else "D" if low else "F") if lit else (
                "g" if edge else "d" if low else "f")
    # Keep a visible gap in the extra curve of the exclusive gates.
    for y in (5, 6, 9, 10):
        for x in range(3, x0 + 3):
            if rows[y][x] != "#":
                break
            rows[y][x] = "d" if y in (5, 9) else "b"
    if invert:
        for y, strip in enumerate(("#gg#", "g##e", "e##d", "#ed#"), 6):
            rows[y][11:15] = strip
        start = 15
    else:
        start = 12
    for y, colour in [(7, "G" if lit else "C"), (8, "E" if lit else "A")]:
        rows[y][start:] = colour * (16 - start)
    if lit:
        for x in (6, 7, 8, 9):
            rows[1][x] = rows[14][x] = "F"
    return face(name, ["".join(r).replace("#", "1") for r in rows], lens="ember" if lit else "glass")


def timer(seconds: int, state: str):
    name = f"timer_{seconds}s" + state
    rows = [list(r) for r in (
        "......1..1......", ".ef..deffed..ef.", ".ba.eg####fe.ba.", "...fg##D###fe...",
        "..eg########ed..", ".ce##########c..", ".db##########b..", ".faD########Dc..",
        ".ea##########b..", ".db##########a..", ".be##########a..", "..cd########b...",
        "...cd##D###b....", ".ef.bc####ba.ef.", ".ba..abccba..ba.", "......0..0......")]
    for y, line in enumerate(DIGITS[seconds], 4):
        for x, ink in enumerate(line, 5):
            if ink == "1":
                rows[y][x] = "G" if state else "E"
    if state:
        for x, y in [(4, 4), (11, 4), (4, 11), (11, 11)]:
            rows[y][x] = "F"
    if state == "_pulse":
        for y, row in enumerate(rows):
            for x, v in enumerate(row):
                if v in "abcdefg":
                    row[x] = "G" if v in "efg" else "E"
                elif v == "D":
                    row[x] = "G"
    return face(name, ["".join(r) for r in rows], lens="ember" if state else "glass")


def tiles():
    for symbol in GATES:
        for invert in (False, True):
            for lit in (False, True):
                yield "exile_core", gate(symbol, invert, lit)
    for seconds in DIGITS:
        for state in ("", "_on", "_pulse"):
            yield "exile_core", timer(seconds, state)
    for state, window, lens in [("", "ABBBA", "glass"), ("_on", "CFGFC", "ember"),
                                ("_pulse", "GGGGG", "ember")]:
        yield "exile_core", face("housing" + state, [
            "feeeeeeeeeeeeeed", "b..#.....##...#b", "b.#...##....#..b", "b....#....#....b",
            "b..#....#...#..b", "b#...#....#...#b", "b..#...##....#.b", "b....#....#....b",
            "b.#.....#...#..b", "baaaaaaaaaaaaaaa", "gffffeeeeeeeeddd", "..00.######.00..",
            ".eg.#" + window + "#..eg.", ".ca.#######..ca.", "2221222222212221", "0000000000000000"
        ], lens=lens, body="cast_iron")
    # A broken lens has a split through it even when the light is off.
    for active in (False, True):
        yield "exile_core", face("faulty_logic_gate_lamp" + ("_on" if active else ""), [
            "ef..cggc..fd", "da.ef#be..ba", "..gfB#DDee..", ".fgDC#BBBed.", "ceDC##BCAAed", "gaC#BD##AAcb",
            "gb#BBDDA##db", "edBAACB##Bdc", ".dcAAC#AAbc.", "..dbA#BAab..", "ef.d#cbba.ef", "ba..#aaa..ba"
        ], trim="copper", lens="ember" if active else "glass", body="cast_iron")
    # Beacon states have different shapes in addition to their lens colours.
    for label, lens, symbol in [
        ("", "glass", ("AAABBAAA", "AABBBAAA", "ABABABAA", "ABAAAABA", "ABAAAABA", "AABAAABA", "AAABABAA", "AAAABAAA")),
        ("_red", "ruby_lens", ("AABBBBAA", "ABCCCCBA", "BCDDDDCB", "DGGGGGGD", "EGGGGGGE", "BCDDDDCB", "ABCCCCBA", "AABBBBAA")),
        ("_amber", "ember", ("AAAGGAAA", "AAGFFGAA", "AGFEEFGA", "GFECCEFG", "GFECCEFG", "AGFEEFGA", "AAGFFGAA", "AAAGGAAA")),
    ]:
        rows = ["ge..ffff..ge", "ba.gggggg.ba"]
        rows += [("ed" if 0 < y < 7 else ".d") + row + ("ba" if 0 < y < 7 else "a.") for y, row in enumerate(symbol)]
        rows += ["ge.bbbbbb.ge", "ba..aaaa..ba"]
        yield "exile_frontier", face("signal_lamp" + label, rows, trim="copper", lens=lens, body="cast_iron")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    seen = set()
    for ns, (name, image) in tiles():
        if image.size != (16, 16) or image.tobytes() in seen:
            raise ValueError(f"Invalid or duplicate control face {name}")
        seen.add(image.tobytes())
        dest = ROOT / "mods" / ns.replace("_", "-") / "src/main/resources/assets" / ns
        file = dest / "textures/block/wiring" / (name + ".png")
        buf = BytesIO()
        image.save(buf, "PNG")
        if file.is_file() and file.read_bytes() == buf.getvalue():
            continue
        if args.check:
            raise SystemExit(f"Stale signal tile {file}")
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(buf.getvalue())
    print(f"{len(seen)} distinct signal tiles")


if __name__ == "__main__":
    main()
