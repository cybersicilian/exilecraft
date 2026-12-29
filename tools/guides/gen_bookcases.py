"""Build the matching case frames, storage tag and slot meshes. Run with --check after edits."""
import argparse
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "mods/exile-core/src/main/resources"
FURNITURE = RES / "data/exile_core/exile/furniture"
BLOCK = "exile_core:block/bookcase/"
SIDES = ("north", "east", "south", "west")
FACES = SIDES + ("up", "down")
# Screen order. A hand-bound row mixes short folios, narrow notebooks and taller ledgers.
PLAIN, CHISELED = 8, 9
COVERS = ("red_wool", "brown_terracotta", "yellow_terracotta", "cyan_wool", "blue_terracotta",
          "green_wool", "red_terracotta", "light_gray_terracotta", "blue_wool",
          "green_terracotta", "orange_terracotta", "purple_terracotta", "brown_wool",
          "warped_planks", "yellow_wool", "red_wool", "cyan_terracotta", "blue_terracotta")
HEIGHTS = (5.875, 5.125, 4, 5.625, 6.125, 4.375, 4.875, 5.75, 4.5,
           4.125, 5.625, 5.25, 3.875, 5.875, 4.75, 6, 5.375, 4.25)
# Eighths of a texel of clear space inside each place, before scaling to its pitch.
GAPS = (1, 2, 1, .5, 1.5, 1, 2.5, 1, 1.5, .5, 1, 2, 1, 1.5, 1, 2, .5, 1)
BRASS = "exile_core:block/cut_brass"


def cases():
    """Only simple cube-column shelves. Never intercept another inventory or an enchanting device."""
    yield "minecraft:bookshelf", "minecraft:block/oak_planks", "minecraft:block/bookshelf"
    for mod in ("chipped", "quark"):
        for key in sorted(json.loads((FURNITURE / f"{mod}.json").read_text())):
            if not key.endswith("_bookshelf"):
                continue
            name = key.split(":")[1]
            if mod == "chipped":
                yield key, "minecraft:block/oak_planks", f"chipped:block/bookshelf/{name}"
            else:
                wood = name.removesuffix("_bookshelf")
                ns = "quark" if wood in ("ancient", "azalea", "blossom") else "minecraft"
                yield key, f"{ns}:block/{wood}_planks", f"quark:block/{name}"
    for wood in ("chorus", "corrupt_chorus", "crypt", "haunted", "marsh", "pine", "rotten", "windswept"):
        end = "crypt_bookshelf_end" if wood == "crypt" else f"{wood}_planks"
        yield f"goety:{wood}_bookshelf", f"goety:block/{end}", f"goety:block/{wood}_bookshelf"
    yield "aether:skyroot_bookshelf", "aether:block/construction/skyroot_planks", "aether:block/construction/skyroot_bookshelf"
    yield "twilightforest:canopy_bookshelf", "twilightforest:block/wood/planks_canopy_0", "twilightforest:block/wood/bookshelf_canopy"


def box(bounds, texture, faces=FACES, *, cull=None, uv=None):
    return {"from": list(bounds[:3]), "to": list(bounds[3:]), "faces": {
        f: {"texture": texture, **({"cullface": cull} if cull else {}), **({"uv": uv} if uv else {})}
        for f in faces}}


def turn(element, turns):
    """Rotate around the block centre and keep every surface in its opening's cull group."""
    def rotate(side):
        return SIDES[(SIDES.index(side) + turns) % 4] if side in SIDES else side
    x, y, z = element["from"]
    X, Y, Z = element["to"]
    for _ in range(turns):
        x, z, X, Z = 16 - Z, x, 16 - z, X
    return {"from": [x, y, z], "to": [X, Y, Z], "faces": {
        rotate(side): {**face, "cullface": rotate(face["cullface"])} for side, face in element["faces"].items()}}


def frame(chiseled):
    # Plain wood at the corners. Keep decorative inlay only on carved Chipped variants.
    depth, inset = (7, 1.25) if chiseled else (3, 3)
    textures = {"particle": "#wood", "back": "minecraft:block/dark_oak_planks", "brass": BRASS}
    if chiseled:
        textures.update(wood="minecraft:block/chiseled_bookshelf_top", trim="minecraft:block/chiseled_bookshelf_side")
    parts = []
    for lo, hi in ((0, 1), (7.5, 8.5), (15, 16)):
        board = box((0, lo, 0, 16, hi, 16), "#wood")
        for side in SIDES:
            board["faces"][side]["cullface"] = side
        if lo == 0:
            board["faces"]["down"]["cullface"] = "down"
        if hi == 16:
            board["faces"]["up"]["cullface"] = "up"
        parts.append(board)
    if chiseled:
        parts.append(box((0, 1, depth, 16, 15, 16), "#trim", ("east", "west", "south")))
    for lo, hi in ((1, 7.5), (8.5, 15)):
        front = [box((inset, lo, depth, 16-inset, hi, depth+.25), "#back", ("north",), cull="north")]
        for left, right, inner in ((0, inset, "east"), (16-inset, 16, "west")):
            post = box((left, lo, 0, right, hi, depth), "#wood", ("north", inner), cull="north")
            if not chiseled:
                # Leave a wood border around each strip so the trim never reads as a loose book.
                del post["faces"]["north"]
                for offset, tex in enumerate(("#wood", "#trim", "#wood")):
                    front.append(box((left+offset, lo, 0, left+offset+1, hi, 1), tex, ("north",), cull="north"))
            if chiseled:
                outer = "west" if inner == "east" else "east"
                post["faces"][outer] = {"texture": "#trim", "cullface": outer}
            front.append(post)
        # Low indexing marks on the board never intrude into the book openings.
        columns = CHISELED if chiseled else PLAIN
        for cut in range(1, columns):
            x = inset + cut * (16 - 2 * inset) / columns
            front.append(box((x-.0625, lo, .1875, x+.0625, lo+.0625, .875), "#brass",
                             ("north", "up"), cull="north"))
        for i in range(1 if chiseled else 4):
            parts.extend(turn(element, i) for element in front)
    return {"parent": "minecraft:block/block", "textures": textures, "elements": parts}


def volume(slot, chiseled):
    columns = CHISELED if chiseled else PLAIN
    row, column = divmod(slot, columns)
    # North is viewed from negative Z. The other three openings use the same local coordinates.
    pitch = 1.5 if chiseled else 1.25
    x = 8 + ((columns - 1) / 2 - column) * pitch
    y = 1 if row else 8.5
    back = 6 if chiseled else 2.875
    textures = {"band": BRASS, "paper": "minecraft:block/birch_planks", "particle": "#cover"}
    elements = []
    # Chiseled centre books rotate with the native multipart blockstate. Added places
    # and plain shelves use per-side meshes, indexed by their opening's cull direction.
    native = chiseled and slot % 3 == 1
    for side in range(1 if native else 4):
        style = (row * CHISELED + column + (3 if chiseled else 0) + (0 if chiseled else side * 5)) % len(COVERS)
        cover = "cover" if not side else f"cover{side}"
        textures[cover] = "minecraft:block/" + COVERS[style]
        half = (pitch - GAPS[style] / 8 - (.125 if chiseled else 0)) / 2
        a, b = x-half, x+half
        z = (.3125, .5, .625, .25, .4375)[style % 5]
        top = y + HEIGHTS[style]
        parts = [box((a, y, z, b, top, back), "#"+cover, ("north", "east", "west", "up"), cull="north"),
                 box((a+.125, top, z+.1875, b-.125, top+.0625, back), "#paper", ("up",), cull="north")]
        if style % 3 == 0:
            parts.append(box((a+.125, top-1.75, z-.0625, b-.125, top-1, z), "#paper", ("north",), cull="north"))
        bands = ((y+.5, top-.625), (top-.75,), (), (y+.625,), (top-.5, top-1))[style % 5]
        for at in bands:
            parts.append(box((a, at, z-.0625, b, at+.1875, z), "#band", ("north",), cull="north"))
        elements.extend(turn(part, side) for part in parts)
    return {"textures": textures, "elements": elements}


def outputs():
    assets = RES / "assets"
    models = assets / "exile_core/models/block/bookcase"
    vanilla = assets / "minecraft/models/block"
    yield models / "frame.json", frame(False)
    variants = list(cases())
    for key, wood, trim in variants:
        mod, name = key.split(":")
        layer = assets if mod == "minecraft" else RES / "resourcepacks/mod_look/assets"
        carved = mod == "chipped" and name not in ("oak_bookshelf", "oak_empty_bookshelf")
        for suffix in ("", "_1", "_2", "_3") if mod == "twilightforest" else ("",):
            yield layer / mod / f"models/block/{name}{suffix}.json", {
                "parent": BLOCK+"frame", "textures": {"wood": wood, "trim": trim+suffix if carved else wood}}
    yield RES / "data/exile_core/tags/block/bookcases.json", {"values": [
        key if key.startswith("minecraft:") else {"id": key, "required": False} for key, _, _ in variants]}
    yield RES / "data/minecraft/tags/item/bookshelf_books.json", {"replace": False, "values": ["#exile_core:sneak_to_place_books"]}
    # Keep native multipart rotations and occupancy predicates. The frame provides the empty recesses.
    yield vanilla / "chiseled_bookshelf.json", frame(True)
    yield vanilla / "chiseled_bookshelf_inventory.json", {"parent": "minecraft:block/chiseled_bookshelf"}
    for slot in range(6):
        suffix = ("top" if slot < 3 else "bottom") + "_" + ("left", "mid", "right")[slot % 3]
        yield vanilla / f"chiseled_bookshelf_empty_slot_{suffix}.json", {"textures": {"particle": "minecraft:block/oak_planks"}, "elements": []}
        yield vanilla / f"chiseled_bookshelf_occupied_slot_{suffix}.json", volume(3*slot + 1, True)
    for slot in range(2 * PLAIN):
        yield models / f"slot_{slot}.json", volume(slot, False)
    for slot in range(2 * CHISELED):
        if slot % 3 != 1:
            yield models / f"chiseled_{slot}.json", volume(slot, True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    stale = []
    for path, model in outputs():
        text = json.dumps(model, indent=2) + "\n"
        if model.get("elements"):
            header = json.dumps({k: v for k, v in model.items() if k != "elements"}, indent=2)[:-2]
            text = header + ',\n  "elements": [\n    ' + ',\n    '.join(map(json.dumps, model["elements"])) + '\n  ]\n}\n'
        if path.is_file() and path.read_text() == text:
            continue
        if args.check:
            stale.append(str(path.relative_to(ROOT)))
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
    if stale:
        raise SystemExit("Stale bookcase resources\n" + "\n".join(stale))
    print(f"{len(list(cases()))} full-cube bookcases with {2 * PLAIN} slots per side and {2 * CHISELED} chiseled slots")


if __name__ == "__main__":
    main()
