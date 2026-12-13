"""The look kit sleepers build a look from (docs/characters.md, The Look page): Exile Core's exile_appearance tables and
the bodies, parts and shapes they name. The common tones and the outfits are the townsfolk's textures."""
from __future__ import annotations

import json
from pathlib import Path
from typing import Callable

from PIL import Image

import body_parts as B
import features as F
import folk_designs as D
import hair_art as H
from bake import CORE, LEGENDS, SEED, SEXES, body_image, draw_body, nice, only, png
from forms import forms
from physiques import PHYSIQUES
from garments import (HAIR_COLOURS, IRISES, RAMPS, SKIN_TONES, SLEEPER_HAIR_COLOURS, SPECIES_EYES, SPECIES_IRISES,
                      SPECIES_TONES, hair_tint, tint_to)
from shapes import Shape
from skin_kit import Layer, build

FOLK = "exile_commons:textures/entity/folk"
OWN = "exile_core:textures/entity/sleeper"
PAINTS = dict(RAMPS, **F.FEATURE_RAMPS)

# One row of the Look page each, in its order: (id, palette, follows, required, % slender, % broad, z).
SLOTS = [
    ("hair", "hair", "", False, 97, 92, 10),
    ("beard", "hair", "hair", False, 0, 45, 9),
    ("ears", "ink", "tone", False, 60, 60, 11),
    ("horns", "ink", "tone", False, 60, 60, 12),
    ("face", "ink", "tone", False, 60, 60, 3),
    ("makeup", "ink", "", False, 30, 4, 5),
    ("hide", "ink", "tone", False, 45, 45, 2),
    ("scar", "", "", False, 12, 20, 4),
    ("tattoo", "ink", "", False, 12, 14, 6),
    ("paint", "ink", "", False, 6, 6, 7),
    ("tail", "ink", "tone", False, 70, 70, 13),
    ("back", "ink", "tone", False, 50, 50, 14),
    ("odd_eye", "eyes", "", False, 4, 4, 1),
    ("outfit", "", "", True, 100, 100, 8),
    ("physique", "", "", False, 35, 35, 0),
]
# How firm each slot's boxes are: a box is cut round the boxes of a firmer part worn with it (carve.py). Hair yields to
# everything, horns to nothing; a slot not named here is never cut and cuts nothing.
FIRM = {"hair": 1, "beard": 2, "tail": 4, "back": 5, "face": 6, "ears": 7, "horns": 8}  # worn clothes are 3 (carve.CLOTHES)
NAMES = {"makeup": "Make-up", "hide": "Markings", "scar": "Scars", "tattoo": "Tattoos", "paint": "Face paint", "odd_eye": "Odd eye"}
VIEWS = {"hide": "body", "scar": "body", "tattoo": "body", "outfit": "body", "tail": "back", "back": "back",
         "physique": "body"}  # the rest: the head
TONED = ("ears", "horns", "face", "hide", "tail", "back")  # drawn in the skin's colour until given another

# material -> how the game colours it; anything else is drawn as it is
TINTS = {"hair": "colour", "ink": "colour", "white": "colour", "stubble": "tone"}


class Kit:
    """Collects the files and the parts as they are drawn."""

    def __init__(self):
        self.files: dict[Path, bytes] = {}
        self.parts: list[dict] = []
        self.shapes: dict[str, dict] = {}

    def texture(self, path: str, img: Image.Image) -> str:
        self.files[CORE / f"textures/entity/sleeper/{path}.png"] = png(img)
        return f"{OWN}/{path}.png"

    def part(self, slot: str, ident: str, draw: Callable[[Layer, Shape], None], species=(), name: str | None = None):
        """A part drawn once for each build: what it paints on the body, and the boxes it stands on it."""
        drawn = {}
        for b in ("wide", "slim"):
            with build(b):
                drawn[b] = Layer(), Shape(Layer())
                draw(*drawn[b])
        p = {"id": ident, "name": name or nice(ident), "slot": slot,
             "layers": self._layers(f"{slot}/{ident}", slot in TONED and slot != "face", {b: d[0] for b, d in drawn.items()})}
        wide, slim = (drawn[b][1] for b in ("wide", "slim"))
        if wide.cubes:
            key = f"{slot}/{ident}"
            self.shapes[key] = shape_json(wide, slim)
            p["shape"] = {"id": f"exile_core:{key}",
                          "layers": self._layers(f"shape/{key}", slot in TONED, {"wide": wide.layer, "slim": slim.layer})}
        if species:
            p["species"] = list(species)
        self.parts.append(p)

    def _layers(self, path: str, toned: bool, drawn: dict[str, Layer]) -> list[dict]:
        """A texture for each way its pixels are coloured."""
        tints = {**TINTS, "tone": "colour" if toned else "tone"}
        out = []
        for kind in ("none", "tone", "colour"):
            wide, slim = (only(drawn[b], lambda m: tints.get(m, "none") == kind).render(PAINTS) for b in ("wide", "slim"))
            if not (wide.getbbox() or slim.getbbox()):
                continue
            suffix = f"_{kind}" if out else ""
            entry = {"texture": self.texture(path + suffix, wide), "tint": kind}
            if wide.tobytes() != slim.tobytes():
                entry["slim"] = self.texture(f"{path}{suffix}_slim", slim)
            out.append(entry)
        return out


def shape_json(wide: Shape, slim: Shape) -> dict:
    return {"wide": wide.json()} | ({"slim": slim.json()} if slim.json() != wide.json() else {})


def _painted(f: Callable, *args) -> Callable[[Layer, Shape], None]:
    return lambda L, _: f(L, *args)


def _boxes(f: Callable, seed: int) -> Callable[[Layer, Shape], None]:
    return lambda _, S: f(S, seed)


def outfit(name: str, ns: str) -> dict:
    return {"id": name, "name": nice(name.removeprefix("commoner_")), "slot": "outfit",
            "layers": [{"texture": f"{ns}:textures/entity/folk/outfit/{name}.png",
                        "slim": f"{ns}:textures/entity/folk/outfit/{name}_slim.png", "tint": "none"}]}


def tones(kit: Kit) -> list[dict]:
    def entry(t: str, ramp: list[str], species: list[str], eyes: list[str], folder: str) -> dict:
        return {"id": t, "name": nice(t), "swatch": "#" + ramp[3], "light": "#" + ramp[5], "species": species,
                "eyes": eyes, "body": f"{folder}/body/{t}_{{eyes}}_{{sex}}.png"}

    common = {t: entry(t, ramp, [], list(IRISES), FOLK) for t, ramp in SKIN_TONES.items()}
    for i, (t, ramp) in enumerate(F.SLEEPER_TONES.items()):
        for sex in SEXES:
            kit.texture(f"body/{t}_brown_{sex}", draw_body(ramp, IRISES["brown"], SEED + 220 + i, sex == "female"))
        common[t] = entry(t, ramp, [], ["brown"], OWN)
    out = sorted(common.values(), key=lambda e: -sum(int(e["swatch"][i:i + 2], 16) for i in (1, 3, 5)))
    for t, (species, ramp) in SPECIES_TONES.items():
        eyes = SPECIES_EYES[species]
        for e in eyes:
            for sex in SEXES:
                kit.texture(f"body/{t}_{e}_{sex}", body_image(t, e, sex == "female"))
        out.append(entry(t, ramp, [species], eyes, OWN))
    return out


def palettes() -> dict[str, list[dict]]:
    def swatch(ident: str, colour: str, tint: str, **more) -> dict:
        return {"id": ident, "name": nice(ident), "colour": "#" + colour, "tint": "#" + tint, **more}

    irises = {**IRISES, **SPECIES_IRISES, **F.COMMON_IRISES}
    eyes = [swatch(e, irises[e][1], irises[e][0], common=True) for e in F.COMMON_EYES]
    eyes += [swatch(e, r[1], r[0]) for e, r in irises.items() if e not in F.COMMON_EYES]
    mids = {**{c: m for c, (m, _) in HAIR_COLOURS.items()}, **SLEEPER_HAIR_COLOURS, **F.HAIR_DYES}
    hair = [swatch(c, m, hair_tint(c) if c not in F.HAIR_DYES else tint_to(m)) for c, m in mids.items()]
    return {"eyes": eyes, "hair": hair, "ink": [swatch(c, h, h) for c, h in F.INKS.items()]}


def _face(name: str, seed: int) -> Callable[[Layer, Shape], None]:
    def go(L: Layer, S: Shape):
        if hasattr(F, "face_" + name):
            getattr(F, "face_" + name)(L)
        if name in B.DRAWN["face"]:
            B.DRAWN["face"][name](S, seed)
    return go


def parts(kit: Kit):
    for i, h in enumerate(H.STYLES):
        kit.part("hair", h, lambda L, S: H.draw(h, SEED + 1600 + i * 13, L, S), name=nice(h))
    for i, (b, draw) in enumerate(H.BEARDS.items()):
        kit.part("beard", b, lambda L, S: draw(L, S, SEED + 2500 + i * 13))
    for slot in ("ears", "horns"):
        for i, (n, species) in enumerate(B.SPECIES[slot].items()):
            kit.part(slot, n, _boxes(B.DRAWN[slot][n], SEED + 2800 + i * 13), species)
    for i, (f, species) in enumerate(F.FACES.items()):
        kit.part("face", f, _face(f, SEED + 3100 + i * 13), species)
    for slot, table in (("makeup", F.MAKEUP), ("scar", F.SCARS), ("tattoo", F.TATTOOS), ("paint", F.PAINTS)):
        for ident, draw in table.items():
            kit.part(slot, ident, _painted(draw))
    for i, (h, species) in enumerate(F.HIDES.items()):
        kit.part("hide", h, _painted(getattr(F, "hide_" + h), SEED + 1100 + i * 13), species)
    for slot in ("tail", "back"):
        for i, (n, species) in enumerate(B.SPECIES[slot].items()):
            kit.part(slot, n, _boxes(B.DRAWN[slot][n], SEED + 3500 + i * 13), species)
    for side, columns in (("left", (2,)), ("right", (5,))):
        kit.part("odd_eye", side, lambda L, _: F.iris(columns, L))
    for ident, build in PHYSIQUES.items():
        kit.parts.append({"id": ident, "name": nice(ident), "slot": "physique", "layers": [], "build": build})
    for name in [n for n, _ in D.TOWNSFOLK[""]] + sorted(k for k in D.TOWNSFOLK if k not in ("", "guard")):
        kit.parts.append(outfit(name, "exile_commons"))


def shapes_file(shapes: dict[str, dict]) -> bytes:
    """One shape a line: a box a word would be long, a box a line endless."""
    rows = ",\n".join(f"  {json.dumps(k)}: {json.dumps(v, separators=(', ', ': '))}" for k, v in shapes.items())
    return ("{\n" + rows + "\n}\n").encode()


def sleeper_kit() -> dict[Path, bytes]:
    kit = Kit()
    table = {
        "tones": tones(kit),
        "palettes": palettes(),
        "slots": [{"id": i, "name": NAMES.get(i, nice(i)), **({"palette": p} if p else {}), **({"follows": f} if f else {}),
                   **({"required": True} if r else {}), "slender": sl, "broad": br, "z": z,
                   "view": VIEWS.get(i, "head"), **({"firm": FIRM[i]} if i in FIRM else {})}
                  for i, p, f, r, sl, br, z in SLOTS],
        "iris": kit.texture("iris", F.iris().render(PAINTS)),
    }
    kit.texture("fangs", F.fangs().render(PAINTS))   # a vampire's, laid over the body by the client (#3059); not a part
    parts(kit)
    table["parts"] = kit.parts
    table["forms"] = forms(kit.parts)
    kit.files[CORE / "exile_appearance/sleepers.json"] = (json.dumps(table, indent=1) + "\n").encode()
    kit.files[CORE / "exile_shapes/sleepers.json"] = shapes_file(kit.shapes)
    # the outfits travellers wear, not their roles: a bounty hunter wears the refugee's
    travellers = {"parts": [outfit(n, "exile_legends") for n in dict.fromkeys(n for e in D.TRAVELLERS.values() for n, _ in e)]}
    kit.files[LEGENDS / "exile_appearance/travellers.json"] = (json.dumps(travellers, indent=1) + "\n").encode()
    return kit.files
