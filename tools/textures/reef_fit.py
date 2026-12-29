"""Regenerate the reef blocks or check them with --check. --sheet FILE
also previews the published roe item, which belongs to item_drafts.py.
"""
import argparse

from PIL import Image

from depths import WILD, reef_sprites, sync


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--sheet")
    args = parser.parse_args()
    sync(reef_sprites(), check=args.check)
    if args.sheet:
        icons = [image for _, image in reef_sprites()]
        with Image.open(WILD.parent / "item/urchin_roe.png") as roe:
            icons.append(roe.convert("RGBA"))
        sheet = Image.new("RGB", (4 * 140, 170), (40, 40, 44))
        for k, image in enumerate(icons):
            big = image.resize((128, 128), Image.Resampling.NEAREST)
            sheet.paste(big, (k * 140 + 6, 6), big)
            sheet.paste(image, (k * 140 + 60, 146), image)
        sheet.save(args.sheet)


if __name__ == "__main__":
    main()
