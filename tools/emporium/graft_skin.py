"""Living grafts. Four 32 by 64 UV columns shared with GraftModel."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / 'mods/exile-core/src/main/resources/assets/exile_core/textures/entity/grafts.png'

def skin():
    atlas = Image.new("RGB", (128, 64))
    def paint(offset, colors, body, bands):
        palette = [tuple(bytes.fromhex(c)) for c in colors.split()]
        for y in range(64):
            row = body[y-4] if 4 <= y < 16 else "1121"
            for start, pattern in bands:
                if y >= start:
                    row = pattern[(y-start) % len(pattern)]
            for x in range(32):
                atlas.putpixel((offset+x,y),palette[int(row[x % len(row)])])

    # Suckers have a raised lip of rose against cool plum.
    paint(0,"271738 4a2359 793a82 b7568e ed8297 ffbf9d ffe6bf",
          ["2221","4543","1011","2331","2432","1322","2231","3342","2432","1321","2231","2332"],
          [(16,["233231","342221","231132","123321"]),(40,["4444","5654"])])
    # Segmented shell, pale tips, dark ridges.
    paint(32,"371632 6c1d32 a82e32 de4731 ff783c ffb750 fff1ab",
          ["3321","4542","1011","3442","3422","1211","4543","3321","3321","4543","3222","1111"],
          [(16,["343322","454332","353222","332221","222111","121110"]),
           (30,["3321","3432","4322","3321","2211"]),(42,["4453","5554","6654"]),(55,["5443","6655"])])
    # Mottled frog skin with tangerine pads.
    paint(64,"122738 21503c 4a8845 88bc4b b5dc67 f79532 ffd676",
          ["2322","4333","1111","3231","2412","2321","3232","4412","3221","2422","3231","2321"],
          [(16,["23342","34433","43223","32432","23222"]),(30,["2321","3432","3221"]),
           (40,["2221","3442"]),(49,["5555","6655","6555"])])
    # Silver-green scales and bright, ribbed fins.
    paint(96,"122244 194066 236994 299da6 55d6bf 9bf6d9 ffe08a",
          ["2321","6654","1111","2432","3321","4232","2321","2432","3321","4232","2321","3432"],
          [(16,["4152","4253","4354"]),(32,["24342","35453","24342","35453"]),(42,["4545","5655"])])
    return atlas

if __name__ == "__main__":
    OUT.parent.mkdir(parents=True,exist_ok=True)
    skin().save(OUT)
