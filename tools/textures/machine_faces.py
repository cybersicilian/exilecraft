"""Paint the workshop's working faces. See machine_faces.txt, one 12 px carving per mechanism.

The two-pixel rim carries the era. Inside it the marks are the mechanism itself,
drawn at texture resolution. Lower case is the working material, upper case the
second material, digits the indicator. Each alphabet runs dark to light.
"""
import argparse
from io import BytesIO
import json
from pathlib import Path

from pixel_style import Canvas, stamp


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
TEXTURES = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/textures/formed"
RAMPS = json.loads((HERE / "palette.json").read_text())["ramps"]

# Top light, lower shadow, screws on the iron flanges, cut corners in ceramic.
RIMS = {
    "hearth": ("wood", "rope", (
        "1445544444554541", "4212211111111223", "42            13", "52            13",
        "32            12", "41            13", "31            12", "31            12",
        "51            12", "41            12", "41            13", "31            12",
        "41            12", "32            12", "3112211111122212", "1223322233322221")),
    "mill": ("iron", "brass", (
        "1355555544555541", "4e311111111113e2", "42            32", "51            12",
        "41            12", "41            12", "51            12", "41            12",
        "41            12", "51            12", "41            12", "41            12",
        "41            12", "43            32", "3c333333333333c2", "1222222122222221")),
    "foundry": ("steel", "steel", (
        "2445566416445531", "4d322220b22223d2", "53            32", "52            12",
        "62            12", "52            12", "42            11", "01            00",
        "63            32", "52            12", "42            12", "52            12",
        "42            12", "43            32", "3d333334133333b2", "1222222301222221")),
    "star": ("quartz", "gold", (
        "abed55555555deba", "bc411111111114cb", "e4            3d", "d1            1c",
        "51            12", "51            12", "41            12", "41            12",
        "51            12", "51            12", "41            12", "41            12",
        "d1            1c", "e3            2d", "bc333333333333cb", "abcd22222222dcba")),
}


def tone(material, index, high):
    return material, round(index * (len(RAMPS[material]) - 1) / high)


def paint(age, materials, drawing):
    border, trim, rim = RIMS[age]
    mapping = {str(i): tone(border, i, 6) for i in range(7)}
    mapping.update({ch: tone(trim, i, 4) for i, ch in enumerate("abcde")})
    tile = Canvas("blackened_iron")
    for symbol, mask in stamp(list(rim)).items():
        if symbol != " ":
            material, shade = mapping[symbol]
            tile.set(mask, shade, material)
    inks = {".": ("blackened_iron", 0), "-": ("blackened_iron", 2), "+": ("blackened_iron", 4)}
    for material, chars in zip(materials, ("abcdef", "ABCDEF", "123456"), strict=True):
        inks.update({ch: tone(material, i, 5) for i, ch in enumerate(chars)})
    pixels = ["." * 16] * 2 + [".." + row + ".." for row in drawing] + ["." * 16] * 2
    for symbol, mask in stamp(pixels).items():
        material, shade = inks[symbol]
        tile.set(mask, shade, material)
    return tile.render(RAMPS)


def plates():
    seen = set()
    for record in (HERE / "machine_faces.txt").read_text().strip().split("\n\n"):
        header, *rows = record.splitlines()
        age, part, *materials = header.split()
        if len(rows) != 12 or any(len(row) != 12 for row in rows):
            raise ValueError((part, [row for row in rows if len(row) != 12], len(rows)))
        if part in seen:
            raise ValueError(f"repeated plate {part}")
        seen.add(part)
        yield TEXTURES / age / (part + ".png"), paint(age, materials, rows)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    stale, images = [], {}
    for path, image in plates():
        if image.tobytes() in images:
            raise ValueError((path, images[image.tobytes()]))
        images[image.tobytes()] = path
        buf = BytesIO()
        image.save(buf, format="PNG")
        if path.is_file() and path.read_bytes() == buf.getvalue():
            continue
        if args.check:
            stale.append(path.name)
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(buf.getvalue())
    if stale:
        raise SystemExit(f"Outdated working faces: {stale}")
    print(f"{len(images)} distinct 16 px working faces")


if __name__ == "__main__":
    main()
