"""Original inventory art for shared sprites in the mod_look top pack. No jar writes."""
import argparse
import json
from pathlib import Path

from PIL import Image, ImageDraw

from gems import ramp
from crop_mineral_drafts import kernel
from sprite_kit import ascii_canvas

OUT = Path(__file__).resolve().parents[2] / "mods/exile-core/src/main/resources/resourcepacks/mod_look/assets"
SEEDS = {
    "agave": (5, "5aa894"), "alfalfa": (2, "96b954"), "aloe": (15, "78bf6b"),
    "barrelcactus": (11, "d58b48"), "bokchoy": (8, "bede8a"), "calabash": (13, "e5ba6a"),
    "canola": (20, "edbd42"), "cattail": (22, "94562c"), "chia": (3, "68637a"),
    "cloudberry": (14, "f89b42"), "guarana": (19, "b9372f"), "lotus": (9, "ec95b4"),
    "nettles": (17, "68894d"), "nopales": (12, "84a54a"), "papyrus": (23, "ddd497"),
    "sorghum": (10, "c67946"), "truffle": (1, "704637"), "wolfberry": (24, "cf483e"),
    "yucca": (6, "91a862"),
}
# Piece, thickness, bone position, browning. Both states keep the same cut.
CUTS = {
    "ankylosaurus": (0, 2, 6, 0), "brachiosaurus": (1, 2, 5, 1), "carnotaurus": (2, 1, 8, 2),
    "compsognathus": (3, 0, 7, 1), "cryolophosaurus": (1, 0, 6, 2), "dilophosaurus": (3, 1, 6, 2),
    "dimetrodon": (0, 1, 8, 1), "futabasaurus": (2, 0, 0, 0), "gallimimus": (1, 1, 8, 0),
    "moa": (3, 2, 5, 0), "mosasaurus": (2, 2, 0, 1), "pachycephalosaurus": (0, 0, 5, 2),
    "pteranodon": (3, 0, 5, 0), "spinosaurus": (2, 2, 6, 2), "stegosaurus": (0, 1, 5, 0),
    "therizinosaurus": (1, 1, 5, 1), "triceratops": (0, 2, 8, 2), "tyrannosaurus": (1, 2, 8, 2),
    "velociraptor": (3, 1, 8, 1),
}


def meat(cooked, form, depth, bone, roast):
    im = Image.new("RGBA", (16, 16))
    pen = ImageDraw.Draw(im)
    colours = ("b05f32", "9e4522", "803423") if cooked else ("d65a62", "bc3548", "a72d39")
    p = ["#" + h for h in ramp(colours[roast])]
    cream = "#ffedc4" if cooked else "#ffddb9"
    if form == 3:
        pen.line((8, 8, 13, 13), p[0], 4)
        pen.line((8, 8, 13, 13), cream, 2)
        for x, y in ((13, 11), (11, 13)):
            pen.ellipse((x-1, y-1, x+2, y+2), cream, p[0])
    outlines = [
        [(0,8), (4,4-depth), (11,3-depth), (15,6), (14,10), (9,12), (3,11)],
        [(0,5), (4,2), (9,3), (14,6), (15,9+depth), (12,11+depth), (5,10), (1,8)],
        [(0,9), (3,6-depth), (12,2), (15,4), (12,8+depth), (5,12), (1,11)],
        [(0,5), (3,2-depth), (8,2-depth), (11,5), (10,9), (6,11), (2,10)],
    ]
    top = outlines[form]
    pen.polygon([(x, y+2) for x, y in top], p[1], p[0])
    pen.polygon(top, p[3], p[0])
    pen.line([(x+1, y+1) for x, y in top[:3]], p[4])
    for x in range(4, 10 if form == 3 else 12, 3):
        y = 6 + (x % 2) - depth//2
        pen.line((x-1, y+2, x+1, y), p[1] if cooked else p[4])
    if bone:
        pen.ellipse((bone-2, 5, bone+1, 8), cream, p[2])
        pen.point((bone, 7), p[4])
    return im


# Three-by-five enamel marks distinguish effects in monochrome. Bands show strength,
# longer necks mark the two duration variants.
ELIXIRS = {
    "bow_power": ("cc4a47", "27222"), "bow_velocity": ("62bdbe", "12421"),
    "fortune": ("42c883", "25752"), "hidden_knowledge": ("9d62de", "72527"),
    "holy_water": ("75c8f9", "27220"), "looting": ("dfa943", "75757"),
    "melee": ("b93856", "11462"), "quick_draw": ("e48e45", "32643"),
    "silk_touch": ("d5b6ef", "52525"), "smelting": ("f26028", "13675"),
    "voiding": ("623a9c", "75257"),
    "weapon_repair": ("78b5a6", "55722"),
}


def vial(colour, mark, suffix):
    im = Image.new("RGBA", (16, 16))
    pen = ImageDraw.Draw(im)
    dark, rim, glass = "#1f1d33", "#73768e", "#c7e4e6"
    p = ["#" + h for h in ramp(colour)]
    long = {"_l": 1, "_xl": 2}.get(suffix, 0)
    bands = {"_2": 2, "_3": 3, "_strong": 3}.get(suffix, 1)
    y = 4 + long
    pen.rectangle((5, 0, 10, y+1), "#9a582d", dark)
    pen.line((6, 1, 8, 1), "#ffdf94")
    pen.rectangle((4, 2, 11, 3), rim, dark)
    pen.line((5, 2, 9, 2), glass)
    pen.polygon([(5,y), (10,y), (13,y+2), (13,13), (11,15), (4,15), (2,13), (2,y+2)], rim, dark)
    pen.line((3,11,3,y+2,5,y+1), glass)
    pen.rectangle((4, y+2, 11, 13), p[2])
    pen.line((4,y+2,10,y+2), p[4])
    pen.line((11,y+3,11,13), p[1])
    for dy, row in enumerate(mark):
        for dx in range(3):
            if int(row) & (4 >> dx):
                pen.point((6+dx, 8+dy), p[5])
    for i in range(bands):
        pen.line((5+i*2,14,5+i*2,13), "#f6c25c")
    if suffix == "_strong":
        pen.line((4, 3, 11, 3), "#f6c25c")
    return im


def metal_icons():
    """Hand-fitted draft. Digits shade the metal, letters its second material."""
    sheet = Path(__file__).with_name("item_drafts") / "foundry_metals_fit.json"
    data = json.loads(sheet.read_text(encoding="utf-8"))
    for item, cell in data["icons"].items():
        namespace, name = item.split(":")
        keys = ("0123456789", "ABCDEFGHIJ")
        if not 1 <= len(cell["ramps"]) <= len(keys):
            raise ValueError(f"Expected one or two ramps for {item}")
        legend = {keys[slot][shade]: (material, shade)
                  for slot, material in enumerate(cell["ramps"])
                  for shade in range(len(data["ramps"][material]))}
        rows = cell["pixels"]
        if unknown := set("".join(rows)) - legend.keys() - {"."}:
            raise ValueError(f"Unknown shades in {item}: {sorted(unknown)}")
        yield namespace, name, ascii_canvas(rows, legend).render(data["ramps"])


def icons():
    yield from metal_icons()
    for name, (number, colour) in SEEDS.items():
        yield "pamhc2crops", name+"seeditem", kernel(number, 0, ramp(colour))
    for name, spec in CUTS.items():
        for state in ("cooked", "raw"):
            if state == "raw" and name == "triceratops":
                continue  # Already has its own art.
            yield "fossilslegacy", state+"_"+name, meat(state == "cooked", *spec)
    for name, (colour, mark) in ELIXIRS.items():
        suffixes = [""]
        if name not in ("silk_touch", "smelting", "voiding"):
            suffixes.extend(("_2", "_3"))
        suffixes.extend(("_l", "_xl"))
        if name == "bow_power":
            suffixes.append("_strong")
        for suffix in suffixes:
            yield "neovitae", name+"_anointment"+suffix, vial(colour, mark, suffix)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    seen = set()
    for ns, name, image in icons():
        path = OUT / ns / "textures/item" / (name+".png")
        if image.tobytes() in seen:
            raise ValueError(f"Duplicate art for {name}")
        seen.add(image.tobytes())
        if args.check:
            if Image.open(path).convert("RGBA").tobytes() != image.tobytes():
                raise SystemExit(f"Stale {path}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path)
    print(len(seen), "mod_look icons")


if __name__ == "__main__":
    main()
