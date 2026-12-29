"""Workshop contact surfaces at one pixel per texel.

Each drawing names three palette ramps and up to ten 10-pixel rows. Lowercase
is bevelled, uppercase polished, 1/2/3 recessed. The tuned part gets two
opposed clamps and a four-corner key. Animated side instruments remain separate.
Run before frame_components.py and installations.py. --check only compares.
"""
from io import BytesIO
from pathlib import Path
import argparse
import sys

from machine_faces import paint, RAMPS

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE.parent / "multiblocks"))
import frame_components as components
import installations

OUTPUT = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/block/mechanisms"
INKS = ("abcdef", "ABCDEF", "123456")


def designs(file):
    seen = set()
    for line in file.read_text().splitlines():
        if not line or line.startswith("#"):
            continue
        key, *values = line.split()
        materials, marks = values[:3], values[3:]
        if key in seen or not 1 <= len(marks) <= 10 or any(len(row) != 10 for row in marks):
            raise ValueError((key, marks))
        if not set(materials) <= RAMPS.keys() or len(set(materials)) != 3:
            raise ValueError((key, materials))
        if not set("".join(marks)) <= set(".-+abcABC123"):
            raise ValueError((key, marks))
        while len(marks) < 10:
            marks.insert(0 if len(marks) % 2 == 0 else len(marks), "..........")
        seen.add(key)
        yield key, (materials, marks)


def raised(rows):
    """Light from upper left. Keep one-pixel wires bright across dark gaps."""
    def dose(x, y):
        v = rows[y][x]
        if v in ".-+":
            return v
        kind = "abc".index(v.lower()) if v.isalpha() else int(v) - 1
        if v.isupper():
            return INKS[kind][5]
        if v.isdigit():
            return INKS[kind][1]
        material = "abc"[kind]

        def edge(i, j):
            return (not 0 <= i < 10 or not 0 <= j < 10
                    or rows[j][i].lower() not in (material, str(kind + 1)))
        if edge(x, y - 1):
            light = 5 if edge(x - 1, y) else 4
        elif edge(x, y + 1):
            light = 1
        elif edge(x - 1, y):
            light = 4
        elif edge(x + 1, y):
            light = 2
        else:
            light = 3
        return INKS[kind][light]
    return ["".join(dose(x, y) for x in range(10)) for y in range(10)]


def face(act, materials, marks, tuned=False):
    age = "hearth" if act < 2 else ("mill" if act < 5 else ("foundry" if act < 8 else "star"))
    sides = "..+------+.."
    rows = [sides, *["." + row + "." for row in raised(marks)], sides]
    if tuned:
        # These braces remain visible within the ten exposed rows on the insert.
        for i, v in enumerate("fE......Cb", 1):
            rows[i] = v + rows[i][1:-1] + v
        for i in (1, 10):
            rows[i] = rows[i][0] + "F" + rows[i][2:10] + "D" + rows[i][-1]
        rows[0] = ".ed......de."
        rows[-1] = ".cb......bc."
    return paint(age, materials, rows)


def tiles():
    frames = components.catalog()[1]
    sites = {s["part"]: s for s in installations.SPECS if "part" in s}
    for filename, entries, prefix in (("internal_faces.txt", frames, ""),
                                      ("installation_faces.txt", sites, "installation_")):
        drawings = dict(designs(HERE / filename))
        if drawings.keys() != entries.keys():
            raise ValueError((filename, entries.keys() ^ drawings.keys()))
        for key, (materials, marks) in drawings.items():
            act = entries[key]["act"] if prefix else entries[key][1]
            yield prefix + key, face(act, materials, marks)
            if not prefix:
                yield "tuned_" + key, face(act, materials, marks, True)


def verify(check):
    outputs, visible, stale = set(), {}, []
    for key, img in tiles():
        path = OUTPUT / (key + ".png")
        if path in outputs or img.size != (16, 16):
            raise ValueError(key)
        outputs.add(path)
        mark = img.crop((0, 3, 16, 13)).tobytes()
        if mark in visible:
            raise ValueError((key, visible[mark]))
        visible[mark] = key
        buf = BytesIO()
        img.save(buf, format="PNG")
        if path.exists() and buf.getvalue() == path.read_bytes():
            continue
        if check:
            stale.append(key)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(buf.getvalue())
    if stale or set(OUTPUT.glob("*.png")) - outputs:
        raise SystemExit(f"Review {OUTPUT.name} surfaces and obsolete files {stale[:5]}")
    print(len(outputs), "distinct workshop mechanisms")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    verify(parser.parse_args().check)
