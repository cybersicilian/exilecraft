#!/usr/bin/env python3
"""Ancient City centres the Sift can be sung open from (#3202).

Dungeons and Taverns' Ancient City overhaul and the Sift both ship
`data/minecraft/structure/ancient_city/city_center/city_center_{1,2,3}.nbt`. Load order picks one, so a world can have
centres with no `the_sift:sonorous_deepslate` console and no way into the Sift. This writes the pack's own three
centres into the top datapack: Dungeons and Taverns' centre, with the Sift's console blocks set where the Sift's own
centre has them, measured from the reinforced deepslate frame both centres are built round. Where the overhaul's
cell under a console is open or not a whole block (a candle, a stair), the Sift's own block under it comes too, so no
console stands on a candle or in the air.

    python3 tools/worldgen/sift_city_centres.py            # write the three centres from the pack's jars
    python3 tools/worldgen/sift_city_centres.py --check    # the shipped centres: whole frame, eight consoles each;
                                                           # and, when the jars are at hand, byte for byte what
                                                           # this would write

The jars are looked for in `pack-run/client/mods` (what `pack/tools/boot-test.sh` installs); `--sift` and `--dnt`
name them otherwise. It refuses to write a centre when the two frames differ in shape, when a console would land
outside the centre, or when a centre does not end with exactly eight consoles. No third-party packages.
"""
import argparse
import glob
import gzip
import io
import os
import struct
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "datapacks/exile-progression/data/minecraft/structure/ancient_city/city_center")
MODS = os.path.join(ROOT, "pack-run/client/mods")
CENTRES = ("city_center_1", "city_center_2", "city_center_3")
INNER = "data/minecraft/structure/ancient_city/city_center/{}.nbt"
FRAME = "minecraft:reinforced_deepslate"
CONSOLE = "the_sift:sonorous_deepslate"
# The Sift's songs are eight notes (the int[8] sequences in mielon.thesift.portal.SonorousConsoles, 2.0.6), and each of
# its own three centres has eight consoles, one a note. (#3202 first said nine; the jars say eight.)
CONSOLES = 8
# A block that does not seat a console: open, or less than a whole block. The Sift's block under the console goes there.
UNSEATED = ("minecraft:air", "minecraft:cave_air")
UNSEATED_SUFFIXES = ("candle", "_stairs", "_slab", "_wall", "_carpet")

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)
_NUMBER = {BYTE: ">b", SHORT: ">h", INT: ">i", LONG: ">q", FLOAT: ">f", DOUBLE: ">d"}


class Refused(Exception):
    """A centre that cannot be merged safely; the message says why."""


# ---- NBT, kept with its tag types so a template is written back exactly as it was read -----------------------------
# A value is (tag, payload): a number, bytes, a str, (element tag, [payloads]) for a list, {name: (tag, payload)} for
# a compound (a dict keeps its order), or a list of ints for the two array tags.

def _take(f, n):
    data = f.read(n)
    if len(data) != n:
        raise Refused("the template ends in the middle of a value")
    return data


def _read_payload(f, tag):
    if tag in _NUMBER:
        fmt = _NUMBER[tag]
        return struct.unpack(fmt, _take(f, struct.calcsize(fmt)))[0]
    if tag == BYTES:
        return _take(f, struct.unpack(">i", _take(f, 4))[0])
    if tag == STRING:
        return _take(f, struct.unpack(">H", _take(f, 2))[0]).decode("utf-8", "surrogatepass")
    if tag == LIST:
        of = _take(f, 1)[0]
        n = struct.unpack(">i", _take(f, 4))[0]
        return (of, [_read_payload(f, of) for _ in range(n)])
    if tag == COMPOUND:
        out = {}
        while True:
            t = _take(f, 1)[0]
            if t == END:
                return out
            name = _read_payload(f, STRING)
            out[name] = (t, _read_payload(f, t))
    if tag in (INTS, LONGS):
        n = struct.unpack(">i", _take(f, 4))[0]
        fmt = ">%d%s" % (n, "i" if tag == INTS else "q")
        return list(struct.unpack(fmt, _take(f, struct.calcsize(fmt))))
    raise Refused("unknown NBT tag %d" % tag)


def _write_payload(f, tag, v):
    if tag in _NUMBER:
        f.write(struct.pack(_NUMBER[tag], v))
    elif tag == BYTES:
        f.write(struct.pack(">i", len(v)))
        f.write(v)
    elif tag == STRING:
        data = v.encode("utf-8", "surrogatepass")
        f.write(struct.pack(">H", len(data)))
        f.write(data)
    elif tag == LIST:
        of, items = v
        f.write(bytes([of]))
        f.write(struct.pack(">i", len(items)))
        for item in items:
            _write_payload(f, of, item)
    elif tag == COMPOUND:
        for name, (t, payload) in v.items():
            f.write(bytes([t]))
            _write_payload(f, STRING, name)
            _write_payload(f, t, payload)
        f.write(bytes([END]))
    elif tag in (INTS, LONGS):
        f.write(struct.pack(">i", len(v)))
        f.write(struct.pack(">%d%s" % (len(v), "i" if tag == INTS else "q"), *v))
    else:
        raise Refused("unknown NBT tag %d" % tag)


def read_nbt(raw):
    """The root compound of a (gzipped or plain) NBT file, and its root name."""
    if raw[:2] == b"\x1f\x8b":
        raw = gzip.decompress(raw)
    f = io.BytesIO(raw)
    if _take(f, 1)[0] != COMPOUND:
        raise Refused("the template's root is not a compound")
    name = _read_payload(f, STRING)
    return name, _read_payload(f, COMPOUND)


def write_nbt(name, root):
    """Gzipped NBT with no timestamp, so the same template is always the same bytes."""
    f = io.BytesIO()
    f.write(bytes([COMPOUND]))
    _write_payload(f, STRING, name)
    _write_payload(f, COMPOUND, root)
    out = io.BytesIO()
    with gzip.GzipFile(fileobj=out, mode="wb", mtime=0, filename="") as z:
        z.write(f.getvalue())
    return out.getvalue()


# ---- structure templates -------------------------------------------------------------------------------------------

def _palettes(root):
    """Every palette of a template: one under `palette`, or several under `palettes` (same indices in each)."""
    if "palettes" in root:
        return [p[1] for p in root["palettes"][1][1]]
    if "palette" not in root:
        raise Refused("the template has no palette")
    return [root["palette"][1][1]]


def _name(state):
    return state["Name"][1]


def _pos(block):
    return tuple(block["pos"][1][1])


def _named(root, name):
    """The blocks of a template whose state is `name`, as [(pos, block)]; by the first palette, as the game names them."""
    palette = _palettes(root)[0]
    return [(_pos(b), b) for b in root["blocks"][1][1] if _name(palette[b["state"][1]]) == name]


def _frame(root, what):
    cells = [p for p, _ in _named(root, FRAME)]
    if not cells:
        raise Refused("%s has no %s frame to measure from" % (what, FRAME))
    low = tuple(min(c[i] for c in cells) for i in range(3))
    return low, {tuple(c[i] - low[i] for i in range(3)) for c in cells}


def _state_index(root, state):
    """The index of a block state in the template, added to every palette when it is new."""
    palettes = _palettes(root)
    for i, have in enumerate(palettes[0]):
        if have == state:
            return i
    for palette in palettes:
        palette.append(state)
    return len(palettes[0]) - 1


def _set(base, at, cell, block, sift_palette):
    """Sets the cell of the base to the Sift's block (its state and block entity), in place."""
    new = {"pos": (LIST, (INT, list(cell))), "state": (INT, _state_index(base, sift_palette[block["state"][1]]))}
    if "nbt" in block:
        new["nbt"] = block["nbt"]
    if cell in at:
        at[cell].clear()
        at[cell].update(new)
    else:
        base["blocks"][1][1].append(new)
        at[cell] = new


def _unseated(base, at, cell):
    if cell not in at:
        return True
    name = _name(_palettes(base)[0][at[cell]["state"][1]])
    return name in UNSEATED or name.endswith(UNSEATED_SUFFIXES)


def merge(base, sift, what="the centre"):
    """Sets the Sift centre's consoles into the base centre (in place), by their place against the frame, each seated
    on the Sift's block under it where the base has nothing whole there. Returns the console cells set."""
    base_low, base_shape = _frame(base, what + " (Dungeons and Taverns)")
    sift_low, sift_shape = _frame(sift, what + " (the Sift)")
    if base_shape != sift_shape:
        raise Refused("%s: the two frames differ in shape (%d cells against the Sift's %d), so the consoles cannot be "
                      "placed against them" % (what, len(base_shape), len(sift_shape)))
    consoles = _named(sift, CONSOLE)
    if len(consoles) != CONSOLES:
        raise Refused("%s: the Sift's centre has %d consoles, not %d" % (what, len(consoles), CONSOLES))
    # the base's own consoles (a rerun on a merged centre, or an overhaul that learns of the Sift) are counted, not doubled
    size = base["size"][1][1]
    sift_palette = _palettes(sift)[0]
    sift_at = {_pos(b): b for b in sift["blocks"][1][1]}
    at = {_pos(b): b for b in base["blocks"][1][1]}
    framed = base_shape_at(base_low, base_shape)
    placed = []
    for pos, block in consoles:
        cell = tuple(pos[i] - sift_low[i] + base_low[i] for i in range(3))
        if any(cell[i] < 0 or cell[i] >= size[i] for i in range(3)):
            raise Refused("%s: a console would land at %s, outside the centre (size %s)" % (what, cell, tuple(size)))
        if cell in framed:
            raise Refused("%s: a console would replace a frame block at %s" % (what, cell))
        _set(base, at, cell, block, sift_palette)
        placed.append(cell)
        under, seat = (cell[0], cell[1] - 1, cell[2]), sift_at.get((pos[0], pos[1] - 1, pos[2]))
        if (seat is not None and under[1] >= 0 and under not in framed and _unseated(base, at, under)
                and _name(sift_palette[seat["state"][1]]) not in (CONSOLE, FRAME) + UNSEATED):
            _set(base, at, under, seat, sift_palette)
    have = len(_named(base, CONSOLE))
    if have != CONSOLES:
        raise Refused("%s: the merged centre has %d consoles, not %d" % (what, have, CONSOLES))
    if _frame(base, what)[1] != base_shape:
        raise Refused("%s: the merge changed the frame" % what)
    return placed


def base_shape_at(low, shape):
    return {tuple(c[i] + low[i] for i in range(3)) for c in shape}


def problems(root, what):
    """What is wrong with a shipped centre: [] when it has a frame and eight consoles."""
    out = []
    try:
        _frame(root, what)
    except Refused as e:
        out.append(str(e))
    n = len(_named(root, CONSOLE))
    if n != CONSOLES:
        out.append("%s has %d %s, not %d" % (what, n, CONSOLE, CONSOLES))
    return out


# ---- the jars ------------------------------------------------------------------------------------------------------

def _jar(given, patterns, what):
    if given:
        return given
    for pattern in patterns:
        found = sorted(glob.glob(os.path.join(MODS, pattern)))
        if found:
            return found[-1]
    raise Refused("no %s jar in %s; name it with the option" % (what, MODS))


def _centre(jar, name):
    with zipfile.ZipFile(jar) as z:
        try:
            return z.read(INNER.format(name))
        except KeyError:
            raise Refused("%s has no %s" % (os.path.basename(jar), INNER.format(name))) from None


def build(sift_jar, dnt_jar):
    """{centre name: bytes} of the three merged centres."""
    out = {}
    for name in CENTRES:
        root_name, base = read_nbt(_centre(dnt_jar, name))
        _, sift = read_nbt(_centre(sift_jar, name))
        merge(base, sift, name)
        out[name] = write_nbt(root_name, base)
    return out


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("--sift", help="the Sift's jar (default: mielon*the-sift*.jar in pack-run/client/mods)")
    ap.add_argument("--dnt", help="Dungeons and Taverns' Ancient City overhaul jar "
                                  "(default: dungeons-and-taverns-ancient-city-overhaul*.jar in pack-run/client/mods)")
    ap.add_argument("--out", default=OUT, help="the folder the three centres are written to")
    ap.add_argument("--check", action="store_true", help="check the shipped centres and write nothing")
    args = ap.parse_args(argv)
    try:
        made = None
        try:
            made = build(_jar(args.sift, ["mielon*the-sift*.jar", "*the-sift*.jar"], "Sift"),
                         _jar(args.dnt, ["dungeons-and-taverns-ancient-city-overhaul*.jar"],
                              "Dungeons and Taverns Ancient City overhaul"))
        except Refused:
            if not args.check or args.sift or args.dnt:
                raise
        if not args.check:
            os.makedirs(args.out, exist_ok=True)
            for name, data in made.items():
                with open(os.path.join(args.out, name + ".nbt"), "wb") as f:
                    f.write(data)
            print("wrote %d centres to %s, %d consoles each" % (len(made), os.path.relpath(args.out, ROOT), CONSOLES))
            return 0
        bad = []
        for name in CENTRES:
            path = os.path.join(args.out, name + ".nbt")
            if not os.path.exists(path):
                bad.append("%s.nbt is not shipped: run this without --check where the pack's jars are" % name)
                continue
            with open(path, "rb") as f:
                data = f.read()
            bad += problems(read_nbt(data)[1], name)
            if made is not None and data != made[name]:
                bad.append("%s.nbt is not what the jars give now: rerun this without --check" % name)
        for line in bad:
            print(line, file=sys.stderr)
        if not bad:
            print("%d centres: whole frame, %d consoles each%s"
                  % (len(CENTRES), CONSOLES, "" if made is not None else " (jars not at hand: not compared with them)"))
        return 1 if bad else 0
    except Refused as e:
        print(str(e), file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
