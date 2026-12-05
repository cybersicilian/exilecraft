"""Minecraft's default bitmap font (the client jar's bitmap sheets) for pixel mocks, so mock text has the game's size, advance and spacing.

    from mcfont import Font
    font = Font()                      # reads the font from the client jar NeoForge's Gradle cache keeps
    font.draw(image, "Crafting", x, y, (0x40, 0x40, 0x40, 255))
    font.width("Crafting")             # GUI pixels, as Font.width does in game
"""
import io
import json
import zipfile
from pathlib import Path

from PIL import Image

CLIENT_JAR = Path.home() / ".gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"
DEFAULT = "assets/minecraft/font/include/default.json"
CELL = 8
HEIGHT = 8   # Font.lineHeight is 9; glyphs sit in the top 8


class Font:
    """Every bitmap glyph of the default font: ASCII first, then its accented and other sheets (a multiply sign, a
    fraction). Each is (image, width, rows above the line's top, for the taller accented cells)."""

    def __init__(self, jar=CLIENT_JAR):
        self.glyphs = {}
        with zipfile.ZipFile(jar) as z:
            providers = json.loads(z.read(DEFAULT))["providers"]
            for p in sorted(providers, key=lambda p: not p["file"].endswith("ascii.png")):
                sheet = Image.open(io.BytesIO(z.read("assets/minecraft/textures/" + p["file"].split(":")[1]))).convert("RGBA")
                self.sheet(sheet, p["chars"], 7 - p["ascent"])
        self.glyphs[" "] = (Image.new("RGBA", (CELL, CELL)), 3, 0)   # vanilla: a space is 3 wide

    def sheet(self, sheet, rows, up):
        w, h = sheet.width // len(rows[0]), sheet.height // len(rows)
        for r, row in enumerate(rows):
            for c, ch in enumerate(row):
                if ch == "\0" or ch in self.glyphs:
                    continue
                glyph = sheet.crop((c * w, r * h, c * w + w, r * h + h))
                box = glyph.getbbox()
                if box:
                    self.glyphs[ch] = (glyph, box[2], up)   # to the last inked column

    def advance(self, ch):
        return self.glyphs.get(ch, self.glyphs["?"])[1] + 1

    def width(self, text):
        return sum(self.advance(ch) for ch in text) - (1 if text else 0)

    def draw(self, image, text, x, y, colour, shadow=False):
        """Draws at GUI pixel x, y on an RGBA image; a shadow is the colour at a quarter brightness, one pixel down-right."""
        if shadow:
            r, g, b, a = colour
            self.draw(image, text, x + 1, y + 1, (r // 4, g // 4, b // 4, a))
        px = image.load()
        for ch in text:
            glyph, _, up = self.glyphs.get(ch, self.glyphs["?"])
            gp = glyph.load()
            for j in range(glyph.height):
                for i in range(glyph.width):
                    if gp[i, j][3] and 0 <= x + i < image.width and 0 <= y + j + up < image.height:
                        px[x + i, y + j + up] = colour
            x += self.advance(ch)
