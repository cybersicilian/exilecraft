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
COVERS = ("red", "cyan", "brown", "green", "purple", "blue")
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
    # Corner posts meet the recessed back. Variant inlay at the edges retains the local carving and patina.
    depth, inset = (7, 1.5) if chiseled else (3, 3)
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
        # Two small brass stops divide the empty places without a painted book silhouette.
        for x in (5, 10) if chiseled else (6, 10):
            front.append(box((x-.25, lo, .25, x+.25, lo+.625, depth), "#brass",
                             ("north", "up", "west", "east"), cull="north"))
        for i in range(1 if chiseled else 4):
            parts.extend(turn(element, i) for element in front)
    return {"parent": "minecraft:block/block", "textures": textures, "elements": parts}


def volume(slot, chiseled):
    row, column = divmod(slot, 3)
    # The north face is viewed from negative Z. Screen left is positive X.
    x = ((12.75, 7.5, 3.25) if chiseled else (11.5, 8, 4.5))[column]
    y = 1 if row else 8.5
    z = (.625, .375, .75, .375, .875, .5)[slot]
    width = (1.25, 1.375, 1, 1, 1.375, 1.25)[slot]
    top = y + (5.75, 6.125, 5, 5.375, 5.75, 6.125)[slot]
    back = 6 if chiseled else 2.875
    a, b = x-width, x+width
    # Binding, light page block between the raised covers, and two bands on the spine.
    parts = [box((a, y, z, b, top, back), "#cover", ("north", "east", "west", "up"), cull="north"),
             box((a+.25, top, z+.375, b-.25, top+.0625, back), "#paper", ("up",), cull="north")]
    if slot in (0, 2, 4):
        parts.append(box((a+.375, top-2.625, z-.0625, b-.375, top-1.75, z), "#paper", ("north",), cull="north"))
    for at in (y+.625, top-1.125):
        parts.append(box((a, at, z-.125, b, at+.375, z), "#band",
                         ("north", "up", "down", "west", "east"), cull="north"))
    textures = {"cover": f"minecraft:block/{COVERS[slot]}_wool", "band": BRASS,
                "paper": "minecraft:block/birch_planks", "particle": "#cover"}
    return {"textures": textures, "elements": [turn(part, i) for i in range(1 if chiseled else 4) for part in parts]}


def outputs():
    assets = RES / "assets"
    models = assets / "exile_core/models/block/bookcase"
    vanilla = assets / "minecraft/models/block"
    yield models / "frame.json", frame(False)
    variants = list(cases())
    for key, wood, trim in variants:
        mod, name = key.split(":")
        layer = assets if mod == "minecraft" else RES / "resourcepacks/mod_look/assets"
        for suffix in ("", "_1", "_2", "_3") if mod == "twilightforest" else ("",):
            yield layer / mod / f"models/block/{name}{suffix}.json", {
                "parent": BLOCK+"frame", "textures": {"wood": wood, "trim": trim+suffix}}
    yield RES / "data/exile_core/tags/block/bookcases.json", {"values": [
        key if key.startswith("minecraft:") else {"id": key, "required": False} for key, _, _ in variants]}
    yield RES / "data/minecraft/tags/item/bookshelf_books.json", {"replace": False, "values": ["#exile_core:sneak_to_place_books"]}
    # Keep native multipart rotations and occupancy predicates. The frame provides the empty recesses.
    yield vanilla / "chiseled_bookshelf.json", frame(True)
    yield vanilla / "chiseled_bookshelf_inventory.json", {"parent": "minecraft:block/chiseled_bookshelf"}
    for slot in range(6):
        suffix = ("top" if slot < 3 else "bottom") + "_" + ("left", "mid", "right")[slot % 3]
        yield vanilla / f"chiseled_bookshelf_empty_slot_{suffix}.json", {"textures": {"particle": "minecraft:block/oak_planks"}, "elements": []}
        yield vanilla / f"chiseled_bookshelf_occupied_slot_{suffix}.json", volume(slot, True)
        yield models / f"slot_{slot}.json", volume(slot, False)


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
    print(f"{len(list(cases()))} full-cube bookcases and six chiseled slots")


if __name__ == "__main__":
    main()
