"""What every skin table here shares: where the mods' resources are, the seeds, and turning drawn layers into files."""
from __future__ import annotations

import io
from pathlib import Path

from PIL import Image

from garments import HAIR_STYLES, IRISES, RAMPS, SKIN_TONES, SPECIES_IRISES, SPECIES_TONES, body, hair
from skin_kit import Layer, build

ROOT = Path(__file__).resolve().parents[2]
COMMONS = ROOT / "mods/exile-commons/src/main/resources/assets/exile_commons"
LEGENDS = ROOT / "mods/exile-legends/src/main/resources/assets/exile_legends"
CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
CORE_DATA = ROOT / "mods/exile-core/src/main/resources/data"
FRONTIER = ROOT / "mods/exile-frontier/src/main/resources/assets/exile_frontier/textures/entity/resident"
SEED = 2027
SEXES = ("female", "male")


def lip_ramp(skin: list[str]) -> list[str]:
    """The skin's own shades pulled toward a muted rose."""
    out = []
    for h in skin:
        r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4))
        out.append(f"{min(255, round(r * 0.92 + 18)):02x}{round(g * 0.72):02x}{round(b * 0.74):02x}")
    return out


def draw_body(skin: list[str], iris: list[str], seed: int, female: bool) -> Image.Image:
    ramps = dict(RAMPS, skin=skin, iris=iris, lip=lip_ramp(skin))
    with build("slim" if female else "wide"):
        return body(seed, female).render(ramps)


def body_image(tone: str, eyes: str, female: bool) -> Image.Image:
    if tone in SKIN_TONES:
        skin, seed = SKIN_TONES[tone], SEED + list(SKIN_TONES).index(tone)
    else:
        skin, seed = SPECIES_TONES[tone][1], SEED + 50 + list(SPECIES_TONES).index(tone)
    return draw_body(skin, IRISES.get(eyes) or SPECIES_IRISES[eyes], seed, female)


def hair_image(style: str) -> Image.Image:
    return hair(style, SEED + 100 + list(HAIR_STYLES).index(style)).render(RAMPS)


def only(layer: Layer, keep) -> Layer:
    """The pixels of a layer whose material passes."""
    out = Layer()
    for y in range(layer.alpha.shape[0]):
        for x in range(layer.alpha.shape[1]):
            if layer.alpha[y, x] and keep(layer.mat[y, x]):
                out.put(x, y, layer.mat[y, x], int(layer.idx[y, x]))
    return out


def png(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def nice(ident: str) -> str:
    return ident.replace("_", " ").capitalize()
