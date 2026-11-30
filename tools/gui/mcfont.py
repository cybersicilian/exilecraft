"""Minecraft's default bitmap font (ascii.png) for pixel mocks, so mock text has the game's size, advance and spacing.

    from mcfont import Font
    font = Font()                      # reads ascii.png from the client jar NeoForge's Gradle cache keeps
    font.draw(image, "Crafting", x, y, (0x40, 0x40, 0x40, 255))
    font.width("Crafting")             # GUI pixels, as Font.width does in game
"""
import io
import zipfile
from pathlib import Path

from PIL import Image

CLIENT_JAR = Path.home() / ".gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar"
ASCII = "assets/minecraft/textures/font/ascii.png"
CELL = 8
HEIGHT = 8   # Font.lineHeight is 9; glyphs sit in the top 8


class Font:
    def __init__(self, jar=CLIENT_JAR):
        with zipfile.ZipFile(jar) as z:
            sheet = Image.open(io.BytesIO(z.read(ASCII))).convert("RGBA")
        self.glyphs = {}
        for code in range(32, 127):
            cx, cy = code % 16 * CELL, code // 16 * CELL
            glyph = sheet.crop((cx, cy, cx + CELL, cy + CELL))
            box = glyph.getbbox()
            width = 3 if code == 32 or not box else box[2]   # vanilla: a space is 3 wide, else to the last inked column
            self.glyphs[chr(code)] = (glyph, width)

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
            glyph, _ = self.glyphs.get(ch, self.glyphs["?"])
            gp = glyph.load()
            for j in range(CELL):
                for i in range(CELL):
                    if gp[i, j][3] and 0 <= x + i < image.width and 0 <= y + j < image.height:
                        px[x + i, y + j] = colour
            x += self.advance(ch)
