"""16px reactor faces and fuel icons. Run with --check to verify the baked assets."""
import argparse
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TARGET = ROOT / "mods/hbm-ntm/src/main/resources/assets/hbm/textures"
IRON = "#202333 #383b4b #55596a #797d8a #a3a7af #dce1dc #fffff0".split()
AMBER, RED, MINT, BLUE = "#ffba49", "#e2403a", "#72efba", "#79caed"
FUELS = {
    "meu": ("436128", "a8df49"), "thmeu": ("686023", "e2c857"),
    "mox": ("8f334e", "fc8998"), "ra226be": ("195854", "43e4b7"),
    "po210be": ("7c3679", "e698ec"), "heu233": ("934118", "ffa739"),
    "u238": ("415729", "78b46b"), "th232": ("265980", "91d2ef"),
}
FACES = """absorber az5_front blank boiler console_front control control_auto cooling_tower debris
fuel gauge_front keypad_front lever_0 lever_1 lever_2 lever_3 lever_4 lid moderator outgasser
panel_side reflector shield storage""".split()


def face(name):
    im = Image.new("RGB", (16, 16), IRON[0])
    draw = ImageDraw.Draw(im)

    def plate(a, b, x, y, level=3):
        draw.rectangle((a, b, x, y), IRON[level])
        draw.line((a, y, a, b, x, b), IRON[level + 1])
        draw.line((a, y, x, y, x, b), IRON[level - 1])

    def light(x, y, colour):
        draw.rectangle((x, y, x + 1, y + 1), colour)
        draw.point((x, y), IRON[6])

    plate(0, 0, 14, 14)
    for x in (1, 12):
        for y in (1, 12):
            draw.line((x, y, x + 1, y + 1), IRON[1])
            draw.point((x, y + 1), IRON[4])
    if name in ("shield", "lid", "panel_side", "blank"):
        if name == "shield":
            for x in (0, 8):
                for y in (0, 8):
                    plate(x, y, x + 6, y + 6, 4)
                    draw.rectangle((x + 2, y + 2, x + 4, y + 4), IRON[3], IRON[2])
        elif name == "lid":
            plate(3, 3, 11, 11, 4)
            draw.rectangle((4, 6, 10, 9), IRON[1])
            draw.line((5, 7, 9, 7), AMBER)
        elif name == "panel_side":
            for y in range(4, 12, 2):
                draw.line((3, y, 11, y), IRON[1])
                draw.line((3, y + 1, 11, y + 1), IRON[4])
        else:
            plate(3, 3, 11, 11)
            draw.line((4, 9, 9, 4), IRON[4])
    elif name == "debris":
        draw.rectangle((0, 0, 15, 15), IRON[0])
        for x, y, w in [(0, 1, 6), (9, 0, 5), (6, 5, 5), (1, 7, 3), (12, 8, 3),
                        (0, 12, 6), (8, 11, 6), (4, 3, 4)]:
            draw.polygon([(x, y+2), (x+2, y), (x+w, y+1), (x+w-1, y+4), (x+1, y+4)], IRON[2])
            draw.line((x, y+2, x+2, y, x+w, y+1), IRON[4])
        draw.line((4, 14, 7, 11, 7, 9), AMBER)
    elif name.endswith("_front") or name.startswith("lever"):
        draw.rectangle((2, 3, 12, 11), IRON[1], IRON[0])
        if name == "az5_front":
            draw.ellipse((4, 4, 10, 10), "#8c2634")
            draw.ellipse((4, 4, 10, 9), RED)
            draw.line((5, 6, 6, 5, 8, 5), "#ffbf8b")
            for x in (2, 5, 8, 11):
                draw.line((x, 2, x+1, 1), AMBER)
        elif name == "gauge_front":
            draw.pieslice((3, 4, 11, 12), 180, 360, IRON[5])
            draw.line((7, 9, 10, 5), RED)
            draw.point((7, 9), IRON[0])
        elif name == "keypad_front":
            for x in (4, 7, 10):
                for y in (4, 7, 10):
                    light(x, y, MINT if x+y == 20 else IRON[3])
        elif name == "console_front":
            draw.rectangle((3, 4, 11, 8), "#153944")
            draw.line((3, 7, 5, 7, 7, 5, 9, 7, 11, 7), MINT)
            for x, colour in zip((4, 7, 10), (MINT, AMBER, RED)):
                light(x, 10, colour)
        else:
            for x in range(3, 12, 2):
                draw.line((x, 4, x, 5), IRON[5])
            draw.rectangle((3, 7, 11, 9), IRON[0])
            x = 3 + int(name[-1]) * 2
            draw.rectangle((x-1, 6, x+1, 10), RED)
            draw.line((x-1, 6, x+1, 6), AMBER)
    elif name in ("cooling_tower", "storage", "outgasser"):
        for x in (2, 6, 10):
            plate(x, 0, x+2, 14, 4 if name == "cooling_tower" else 2)
        for y in (3, 10):
            draw.rectangle((0, y, 14, y+1), IRON[2])
            draw.line((0, y, 14, y), IRON[4] if name == "cooling_tower" else AMBER)
        if name == "outgasser":
            for x in (3, 7, 11):
                draw.line((x-1, 7, x, 6, x+1, 7), MINT)
                draw.line((x, 7, x, 9), MINT)
        elif name == "storage":
            plate(4, 5, 10, 9, 4)
            draw.line((5, 7, 9, 7), IRON[1])
    else:
        draw.ellipse((2, 2, 12, 12), IRON[2], IRON[5])
        draw.ellipse((3, 3, 11, 11), IRON[0])
        if name in ("control", "control_auto"):
            draw.rectangle((4, 6, 10, 8), RED)
            draw.rectangle((6, 4, 8, 10), RED)
            if name == "control_auto":
                light(6, 6, MINT)
                draw.line((4, 1, 10, 1), MINT)
        elif name in ("boiler", "moderator", "absorber"):
            colour = {"boiler": BLUE, "moderator": IRON[4], "absorber": "#b18768"}[name]
            draw.ellipse((4, 4, 10, 10), colour)
            if name == "boiler":
                draw.ellipse((5, 5, 9, 9), "#224e72")
            elif name == "absorber":
                draw.line((5, 7, 9, 7), IRON[1])
            else:
                draw.rectangle((6, 5, 8, 9), IRON[2])
        elif name == "reflector":
            draw.polygon([(3, 7), (7, 3), (11, 7), (7, 11)], IRON[5])
            draw.line((6, 8, 8, 6), IRON[3])
        elif name == "fuel":
            for x in (5, 8):
                for y in (5, 8):
                    light(x, y, "#b1da58")
        else:
            raise ValueError(name)
    return im


def fuel(index, colours):
    im = Image.new("RGBA", (16, 16))
    dark, bright = ("#" + v for v in colours)
    # A diagonal glass tube, machined bands and a keyed terminal.
    for y in range(16):
        for x in range(16):
            u, v = x-y, x+y-15
            cap = (index % 4 == 1 and u >= 7) or (index % 4 == 2 and u <= -7)
            band = (index % 4 == 3 and abs(u) <= 1) or (index >= 4 and -6 <= u <= -4)
            collar = abs(u) in (7, 8, 9) or cap or band
            width = 4 if collar else 3 if abs(u) <= 10 else 2
            if abs(v) > width or abs(u) > 12:
                continue
            colour = IRON[0]
            if abs(v) < width and abs(u) < 12:
                if collar or abs(u) > 9:
                    colour = IRON[5 if v < -1 else 4 if v < 1 else 2]
                else:
                    colour = (IRON[6], bright, bright, dark, dark)[v+2]
            im.putpixel((x, y), bytes_to_rgb(colour))
    return im


def bytes_to_rgb(colour):
    return (*bytes.fromhex(colour[1:]), 255)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    images = {"block/rbmk_" + key: face(key) for key in FACES}
    for i, (key, colours) in enumerate(FUELS.items()):
        images["item/rbmk_fuel_" + key] = fuel(i, colours)
    for key, image in images.items():
        path = TARGET / (key + ".png")
        if args.check:
            if Image.open(path).convert("RGBA").tobytes() != image.convert("RGBA").tobytes():
                raise SystemExit(f"Stale {path}")
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            image.save(path)
    print(len(images), "reactor textures")


if __name__ == "__main__":
    main()
