"""Piston brass and blued clockwork. UV islands follow ProsthesisModel in Exile Core."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[2] / 'mods/exile-core/src/main/resources/assets/exile_core/textures/entity/prosthesis.png'


def skin():
    atlas = Image.new("RGBA", (64, 64))
    for x, colours in [(0, "241b2b 4b2d32 8c4c31 cc7833 f6bf61 fff0ba 56efdb"),
                       (32, "171832 283150 365065 288584 63c9b2 d3ffff ffb444")]:
        pal = [tuple(bytes.fromhex(c)) + (255,) for c in colours.split()]
        def tile(u, v, lines):
            for i, row in enumerate(lines):
                for j, value in enumerate(row):
                    atlas.putpixel((x+u+j,v+i),pal[int(value)])
        top = ["1221","2342","2232","0110"]
        for u in (4,8):
            for v in (0,17,24,32):
                tile(u,v,top)
        for i in range(4):
            u=i*4
            tile(u,4,["3232","1001","2341","1452","1231","0110","1001","1651",
                      "1431","1001","3232","1412" if not i%2 else "2231"])
            tile(u,21,["3542","2101"])
            tile(u,28,["1342","2101"] if i%2 else ["2553","2442"])
            tile(u,36,["3523"])
        tile(16,0,["032320","143243","256352","143243"])
        tile(16,6,["032320","146243","123122"])
    return atlas


if __name__ == "__main__":
    OUT.parent.mkdir(parents=True,exist_ok=True)
    skin().save(OUT)
