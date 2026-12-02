"""Writes the townsfolk skin layers, the looks tables the game reads, Frontier's specialist skins, the sleepers' look kit
(Exile Core's exile_appearance: species palettes and the parts a player builds a look from) and a review sheet.

    python3 tools/skins/build.py                  # write everything
    python3 tools/skins/build.py --sheet out.png  # also a contact sheet of sample townsfolk
    python3 tools/skins/build.py --check          # exit 1 if any output is stale

Deterministic: every layer has a fixed seed. Female townsfolk use the slim (Alex) build, so each outfit is drawn
twice: `<name>.png` for wide arms and `<name>_slim.png` for slim.
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

from PIL import Image

import folk_designs as D
from garments import (HAIR_COLOURS, HAIR_STYLES, IRISES, RAMPS, SKIN_TONES, SLEEPER_HAIR_COLOURS, SPECIES_EYES,
                      SPECIES_IRISES, SPECIES_TONES, body, hair, hair_tint)
from skin_kit import Layer, build, sheet, stack, tint

ROOT = Path(__file__).resolve().parents[2]
COMMONS = ROOT / "mods/exile-commons/src/main/resources/assets/exile_commons"
LEGENDS = ROOT / "mods/exile-legends/src/main/resources/assets/exile_legends"
CORE = ROOT / "mods/exile-core/src/main/resources/assets/exile_core"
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


def body_image(tone: str, eyes: str, female: bool) -> Image.Image:
    if tone in SKIN_TONES:
        skin, seed = SKIN_TONES[tone], SEED + list(SKIN_TONES).index(tone)
    else:
        skin, seed = SPECIES_TONES[tone][1], SEED + 50 + list(SPECIES_TONES).index(tone)
    iris = IRISES.get(eyes) or SPECIES_IRISES[eyes]
    ramps = dict(RAMPS, skin=skin, iris=iris, lip=lip_ramp(skin))
    with build("slim" if female else "wide"):
        return body(seed, female).render(ramps)


def hair_image(style: str) -> Image.Image:
    return hair(style, SEED + 100 + list(HAIR_STYLES).index(style)).render(RAMPS)


def outfit_image(name: str, slim: bool = False) -> Image.Image:
    L = Layer()
    with build("slim" if slim else "wide"):
        D.OUTFITS[name](L, SEED + 300 + sorted(D.OUTFITS).index(name) * 13)
    return L.render(RAMPS)


def accent_image(name: str) -> Image.Image:
    L = Layer()
    D.ACCENT_DESIGNS[name](L, SEED + 700 + sorted(D.ACCENT_DESIGNS).index(name) * 13)
    return L.render(RAMPS)


def png(img: Image.Image) -> bytes:
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return buf.getvalue()


def weights(pair: tuple[int, int]) -> dict[str, int]:
    return dict(zip(SEXES, pair))


def outputs() -> dict[Path, bytes]:
    out: dict[Path, bytes] = {}
    tex = lambda ns, p: f"{ns}:textures/entity/folk/{p}.png"  # noqa: E731
    bodies, hairs = [], []
    for tone in SKIN_TONES:
        for eyes in IRISES:
            for sex in SEXES:
                out[COMMONS / f"textures/entity/folk/body/{tone}_{eyes}_{sex}.png"] = png(
                    body_image(tone, eyes, sex == "female"))
                w = 2 if eyes == "brown" else 1
                bodies.append({"texture": tex("exile_commons", f"body/{tone}_{eyes}_{sex}"),
                               **weights((w, 0) if sex == "female" else (0, w))})
    for style in HAIR_STYLES:
        out[COMMONS / f"textures/entity/folk/hair/{style}.png"] = png(hair_image(style))
        hairs.append({"texture": tex("exile_commons", f"hair/{style}"), **weights(D.HAIR_WEIGHTS[style])})
    colours = [{"colour": "#" + hair_tint(c), "weight": w} for c, (_, w) in HAIR_COLOURS.items()]

    def outfits(ns: str, table: dict, base: Path) -> dict[str, list[dict]]:
        looks = {}
        for key, entries in table.items():
            looks[key] = []
            for n, pair in entries:
                out[base / f"textures/entity/folk/outfit/{n}.png"] = png(outfit_image(n))
                out[base / f"textures/entity/folk/outfit/{n}_slim.png"] = png(outfit_image(n, slim=True))
                looks[key].append({"texture": tex(ns, f"outfit/{n}"), "slim": tex(ns, f"outfit/{n}_slim"),
                                   **weights(pair)})
        return looks

    accents = {}
    for village, entries in D.ACCENTS.items():
        accents[village] = []
        for n, pair in entries:
            out[COMMONS / f"textures/entity/folk/accent/{n}.png"] = png(accent_image(n))
            accents[village].append({"texture": tex("exile_commons", f"accent/{n}"), **weights(pair)})
    commons = {"bodies": bodies, "hair": hairs, "hair_colours": colours,
               "outfits": outfits("exile_commons", D.TOWNSFOLK, COMMONS), "accents": accents}
    legends = {"outfits": outfits("exile_legends", D.TRAVELLERS, LEGENDS)}
    out[COMMONS / "exile_looks/townsfolk.json"] = (json.dumps(commons, indent=2) + "\n").encode()
    out[LEGENDS / "exile_looks/travellers.json"] = (json.dumps(legends, indent=2) + "\n").encode()
    for name, (skin, _) in specialists().items():
        out[FRONTIER / f"{name}.png"] = png(skin)
    out.update(sleeper_kit())
    return out


def nice(ident: str) -> str:
    return ident.replace("_", " ").capitalize()


def sleeper_kit() -> dict[Path, bytes]:
    """Species bodies and the look kit sleepers build a look from (docs/characters.md, The Look page). Common tones
    reuse the townsfolk bodies; species tones are drawn here, into Exile Core."""
    out: dict[Path, bytes] = {}
    folk = "exile_commons:textures/entity/folk"
    tones = [{"id": t, "name": nice(t), "swatch": "#" + ramp[3], "species": [], "eyes": list(IRISES),
              "body": f"{folk}/body/{t}_{{eyes}}_{{sex}}.png"} for t, ramp in SKIN_TONES.items()]
    for t, (species, ramp) in SPECIES_TONES.items():
        eyes = SPECIES_EYES[species]
        for e in eyes:
            for sex in SEXES:
                out[CORE / f"textures/entity/sleeper/body/{t}_{e}_{sex}.png"] = png(body_image(t, e, sex == "female"))
        tones.append({"id": t, "name": nice(t), "swatch": "#" + ramp[3], "species": [species], "eyes": eyes,
                      "body": f"exile_core:textures/entity/sleeper/body/{t}_{{eyes}}_{{sex}}.png"})
    irises = {**IRISES, **SPECIES_IRISES}
    kit = {
        "tones": tones,
        "eyes": [{"id": e, "name": nice(e), "colour": "#" + ramp[1]} for e, ramp in irises.items()],
        "hair": [{"id": h, "name": nice(h), "texture": f"{folk}/hair/{h}.png"} for h in HAIR_STYLES],
        "hair_colours": [{"id": c, "name": nice(c), "colour": "#" + hair_tint(c)}
                         for c in [*HAIR_COLOURS, *SLEEPER_HAIR_COLOURS]],
        "outfits": [{"id": n, "name": nice(n.removeprefix("commoner_")), "texture": f"{folk}/outfit/{n}.png",
                     "slim": f"{folk}/outfit/{n}_slim.png"} for n, _ in D.TOWNSFOLK[""]],
    }
    out[CORE / "exile_appearance/sleepers.json"] = (json.dumps(kit, indent=2) + "\n").encode()
    return out


def flatten(tone: str, eyes: str, style: str, colour: str, outfit: Image.Image, female: bool) -> Image.Image:
    return stack(body_image(tone, eyes, female), outfit, tint(hair_image(style), hair_tint(colour)))


def specialists() -> dict[str, tuple[Image.Image, bool]]:
    out = {}
    for i, (name, (tone, eyes, style, colour, dress, female)) in enumerate(D.SPECIALISTS.items()):
        L = Layer()
        with build("slim" if female else "wide"):
            dress(L, SEED + 900 + i * 17)
        out[name] = (flatten(tone, eyes, style, colour, L.render(RAMPS), female), female)
    return out


def review(path: Path):
    tones, colours = list(SKIN_TONES), list(HAIR_COLOURS)
    rows = []
    for sex in SEXES:
        female = sex == "female"
        styles = [s for s, w in D.HAIR_WEIGHTS.items() if w[0 if female else 1]]
        names = [n for entries in D.TOWNSFOLK.values() for n, w in entries if w[0 if female else 1]]
        names += [n for entries in D.TRAVELLERS.values() for n, _ in entries]
        for r in range(0, len(names), 8):
            skins = []
            for k, n in enumerate(names[r:r + 8]):
                j = r + k + (3 if female else 0)
                skins.append((flatten(tones[j % len(tones)], list(IRISES)[j % 3], styles[(j * 3) % len(styles)],
                                      colours[(j * 7) % 8], outfit_image(n, female), female), female))
            rows.append((f"{sex} {r}", skins))
    rows.append(("specialists", [(img, f) for img, f in specialists().values()]))
    sheet(rows).save(path)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--sheet", type=Path)
    a = ap.parse_args()
    files = outputs()
    stale = [p for p, b in files.items() if not p.exists() or p.read_bytes() != b]
    if a.check:
        for p in stale:
            print("stale:", p.relative_to(ROOT))
        return 1 if stale else 0
    for p in stale:
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(files[p])
    print(f"{len(files)} files, {len(stale)} written")
    if a.sheet:
        review(a.sheet)
    return 0


if __name__ == "__main__":
    sys.exit(main())
