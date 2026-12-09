"""Draws people as the game will, from the files build.py writes: a contact sheet of a cast crowd, its trades and the
specialists, and the flat faces the wiki shows. The layering is LookKit.java's and the casting Casting.java's, loosely."""
from __future__ import annotations

import io
import json
import random
from pathlib import Path

from PIL import Image, ImageDraw

import carve
from bake import COMMONS, CORE, FRONTIER, LEGENDS, png
from folk import WIKI_FACES
from preview import Scene
from skin_kit import stack, tint

CROWN_Y = -7.5  # WornMesh.java: a hair box that starts above this rises over the crown, and a hat hides it
ASSETS = {"exile_core": CORE, "exile_commons": COMMONS, "exile_legends": LEGENDS, "exile_frontier": FRONTIER}


class Files:
    """What build.py writes, read as the game reads it."""

    def __init__(self, files: dict[Path, bytes]):
        self.files = files
        self.kit: dict[str, list] = {}
        self.looks: dict[str, dict] = {}
        self.shapes: dict[str, dict] = {}
        for p, b in files.items():
            kind = p.parent.name
            if p.suffix != ".json" or kind not in ("exile_appearance", "exile_looks", "exile_shapes"):
                continue
            table = json.loads(b)
            if kind == "exile_shapes":
                self.shapes.update({f"{p.parents[1].name}:{k}": v for k, v in table.items()})
                continue
            into = self.kit if kind == "exile_appearance" else self.looks
            for k, v in table.items():
                if isinstance(v, list):
                    into.setdefault(k, []).extend(v)
                elif isinstance(v, dict):
                    into.setdefault(k, {}).update(v)
                else:
                    into[k] = v
        self.part = {(p["slot"], p["id"]): p for p in self.kit["parts"]}
        self.slot = {s["id"]: s for s in self.kit["slots"]}
        self.tone = {t["id"]: t for t in self.kit["tones"]}

    def image(self, texture: str) -> Image.Image:
        ns, rest = texture.split(":")
        return Image.open(io.BytesIO(self.files[ASSETS[ns] / rest])).convert("RGBA")

    def colour(self, palette: str, ident: str) -> str:
        return next(c["tint"] for c in self.kit["palettes"][palette] if c["id"] == ident).lstrip("#")

    def cubes(self, shape: str, slim: bool) -> list[dict]:
        s = self.shapes.get(shape, {"wide": []})
        return s["slim"] if slim and "slim" in s else s["wide"]

    def layers(self, entries: list[dict], slim: bool, colour: str | None, light: str) -> Image.Image:
        out = []
        for l in entries:
            img = self.image(l["slim"] if slim and "slim" in l else l["texture"])
            t = l.get("tint", "none")
            c = {"none": None, "tone": light, "colour": colour or light}.get(t, t.lstrip("#"))
            out.append(tint(img, c) if c else img)
        return stack(*out)

    def picked(self, look: dict, slim: bool):
        """(slot, part, layers, shape's layers) in the order they are painted."""
        tone = self.tone[look["tone"]]
        light, picks = tone["light"].lstrip("#"), look["picks"]
        for slot in sorted(self.kit["slots"], key=lambda s: s["z"]):
            pick = picks.get(slot["id"])
            if not pick:
                continue
            part = self.part[slot["id"], pick["part"]]
            ident = pick.get("colour") or picks.get(slot.get("follows"), {}).get("colour")
            c = self.colour(slot["palette"], ident) if ident and slot.get("palette") else None
            shape = part.get("shape")
            yield slot["id"], part, self.layers(part["layers"], slim, c, light), shape and self.layers(shape["layers"], slim, c, light)

    def skin(self, look: dict, slim: bool) -> Image.Image:
        tone = self.tone[look["tone"]]
        eyes = look["eyes"] if look["eyes"] in tone["eyes"] else tone["eyes"][0]
        out = [self.image(tone["body"].format(eyes=eyes, sex="female" if slim else "male"))]
        if eyes != look["eyes"]:
            out.append(tint(self.image(self.kit["iris"]), self.colour("eyes", look["eyes"])))
        return stack(*out, *(img for _, _, img, _ in self.picked(look, slim)))

    def person(self, look: dict, wears: list[tuple[str, dict]], slim: bool, yaw=28, scale=4.2, size=(92, 160),
               build: dict | None = None) -> Image.Image:
        scene = Scene(*size, scale, yaw, build=build)
        scene.top = 16 * scale
        scene.skin(self.skin(look, slim), slim)
        crowned = any(g.get("covers") for _, g in wears)
        firm = {s["id"]: s.get("firm", 0) for s in self.kit["slots"]}
        drawn = [(firm.get(slot, 0), img, self.cubes(part["shape"]["id"], slim), slot)
                 for slot, part, _, img in self.picked(look, slim) if img]
        worn = [(carve.CLOTHES, g, self.cubes(g["shape"], slim), place) for place, g in wears]
        # each is cut round the firmer parts and garments worn with it (carve.py, WornMesh.java)
        def around(f: int) -> list[dict]:
            return [c for f2, _, cs, _ in drawn + worn if 0 < f < f2 for c in cs]
        for f, img, cubes, slot in drawn:
            if crowned and slot == "hair":
                cubes = [c for c in cubes if c["bone"] != "head" or c["at"][1] >= CROWN_Y]
            scene.worn(img, cubes, slim, around=around(f))
        for f, g, cubes, place in worn:
            scene.worn(self.layers(g["layers"], slim, None, "ffffff"), cubes, slim, place, around=around(f))
        return scene.image()

    def species(self) -> dict[str, Image.Image]:
        """Each species in its own build and parts, front and back (LookKit.portrait, loosely)."""
        out = {}
        for f in [{"species": "human", "build": None, "features": {}, "bare": []}, *self.kit["forms"]]:
            who = f["species"]
            tone = next((t for t in self.kit["tones"] if who in t.get("species", [])), self.kit["tones"][0])
            picks = {"outfit": {"part": next(p["id"] for p in self.kit["parts"] if p["slot"] == "outfit")}}
            if "hair" not in f["bare"]:
                picks["hair"] = {"part": "cropped", "colour": self.kit["palettes"]["hair"][0]["id"]}
            picks |= {slot: {"part": part} for slot, part in f["features"].items()}
            look = {"tone": tone["id"], "eyes": tone["eyes"][0], "picks": picks}
            sides = [self.person(look, [], False, yaw, 3.6, (104, 150), f["build"]) for yaw in (28, 208)]
            both = Image.new("RGBA", (208, 150))
            for i, side in enumerate(sides):
                both.paste(side, (i * 104, 0))
            out[who] = both
        return out

    # ---- casting

    def cast(self, rng: random.Random, slim: bool) -> dict:
        cast, sex = self.looks["casting"], "female" if slim else "male"

        def on(w: dict) -> int:
            return w.get(sex, w.get("weight", 1))

        def choose(weights: dict) -> str:
            return rng.choices(list(weights), list(weights.values()))[0]
        picks = {}
        for ident, slot in self.slot.items():
            s = cast["slots"].get(ident)
            options = [p for p in self.kit["parts"] if p["slot"] == ident and not p.get("species")]
            if not options or rng.random() * 100 >= (on(s) if s else slot["slender" if slim else "broad"]):
                continue
            weights = {p["id"]: on(s["parts"][p["id"]]) if p["id"] in s["parts"] else 0 for p in options} if s and "parts" in s \
                else {p["id"]: 1 for p in options}
            pick = {"part": choose(weights)}
            part = self.part[ident, pick["part"]]
            tinted = [l for l in part["layers"] + part.get("shape", {}).get("layers", []) if l["tint"] == "colour"]
            if tinted and slot.get("palette") and (s and s.get("colours") or not slot.get("follows")):
                pick["colour"] = choose(s["colours"] if s and s.get("colours") else {c["id"]: 1 for c in self.kit["palettes"][slot["palette"]]})
            picks[ident] = pick
        return {"tone": choose(cast["tones"]), "eyes": choose(cast["eyes"]), "picks": picks}

    def dressed(self, rng: random.Random, role: str, slim: bool, village: str = ""):
        r, sex = self.looks["roles"][role], "female" if slim else "male"

        def choose(options: list[dict]) -> dict | None:
            weights = [o.get(sex, o.get("weight", 1)) for o in options]
            return rng.choices(options, weights)[0] if any(weights) else None
        look = self.cast(rng, slim)
        outfit = choose(r["outfits"])
        if outfit:
            look["picks"]["outfit"] = {"part": outfit["part"]}
        accent = self.looks["accents"].get(village, {}).get("wears", {})
        wears = []
        for place in {**r.get("wears", {}), **accent}:
            own = choose(r["wears"][place]) if place in r.get("wears", {}) else None
            own = own if own and "layers" in own else choose(accent[place]) if place in accent else None
            if own:
                wears.append((place, own))
        return look, wears


def _wears(person: dict) -> list[tuple[str, dict]]:
    return [(place, g) for place, garbs in person.get("wears", {}).items() for g in garbs[:1]]


def _specialists(f: Files):
    from folk import everyone
    for k, p in everyone().items():
        yield k, f.looks["people"][k], p.female


def faces(files: dict[Path, bytes]) -> dict[Path, bytes]:
    """Each specialist's skin laid flat, with the crown of what they wear on their head."""
    f, out = Files(files), {}
    for k, person, female in _specialists(f):
        head = [f.layers(g["layers"], female, None, "ffffff").crop((0, 0, 64, 16)) for place, g in _wears(person) if place == "head"]
        skin = f.skin(person["look"], female)
        for img in head:
            skin.alpha_composite(img, (0, 0))
        out[WIKI_FACES / f"{k.replace(':', '/')}.png"] = png(skin)
    return out


def review(path: Path, files: dict[Path, bytes]):
    f, rng = Files(files), random.Random(11)
    items = []
    for i in range(24):
        slim = i % 2 == 0
        items.append(("common folk", *f.dressed(rng, "", slim), slim))
    for i, role in enumerate(r for r in f.looks["roles"] if r):
        for slim in (True, False):
            items.append((role, *f.dressed(rng, role, slim), slim))
    for village in f.looks["accents"]:
        for slim in (True, False):
            items.append((village, *f.dressed(rng, "smith" if village in ("snow", "taiga") else "tailor", slim, village), slim))
    for k, person, female in _specialists(f):
        items.append((k.split(":")[-1], person["look"], _wears(person), female))
    cols, w, h = 12, 98, 174
    sheet = Image.new("RGBA", (cols * w, (len(items) + cols - 1) // cols * h), (92, 96, 102, 255))
    d = ImageDraw.Draw(sheet)
    for i, (name, look, wears, slim) in enumerate(items):
        x, y = i % cols * w, i // cols * h
        d.text((x + 4, y + 1), name, fill="white")
        sheet.alpha_composite(f.person(look, wears, slim), (x + 3, y + 12))
    sheet.save(path)


def species_sheet(path: Path, files: dict[Path, bytes], cols: int = 6) -> None:
    """Every species side by side, on the creation sheet's paper."""
    drawn = Files(files).species()
    im = Image.new("RGBA", (cols * 208, -(-len(drawn) // cols) * 164), (234, 220, 184, 255))
    d = ImageDraw.Draw(im)
    for i, (name, one) in enumerate(drawn.items()):
        x, y = i % cols * 208, i // cols * 164
        im.alpha_composite(one, (x, y))
        d.text((x + 4, y + 150), name, fill=(40, 28, 18, 255))
    im.save(path)
