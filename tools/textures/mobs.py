#!/usr/bin/env python3
"""Build Exile Frontier's mobs: every family's model, skins and clips, from ``fauna/`` (docs/creatures.md).

    python3 tools/textures/mobs.py [--check] [--only FAMILY ...] [--sheet OUT.png]

These replace the stand-ins the mobs were first built with (Ian, 2026-12-17: "Not just bosses, but the mobs, etc."). Each
family in ``fauna/`` gives ``build(m, form)``, its ``FORMS`` (form: {role: Look}) and its ``CLIPS``. Every form gets a model
of its own (``geo/entity/<form>.geo.json``), since a Stump Brute is not a Rootling drawn larger, and the family's clips
beside it under its own name (``animations/entity/<form>.animation.json``, the clips still ``animation.<family>.<clip>``),
where both GeckoLib and the server's hitboxes (``BedrockRig``) look for them. Skins are painted as one body (``skin_form.py``) at one texel a
model pixel, vanilla's own density, with a ``_glowmask`` and an empty ``_cracks`` sheet. ``--sheet`` draws what was built,
front and back, and writes nothing else.
"""
from __future__ import annotations

import copy
import importlib
import json
import os
import pkgutil
import sys

import numpy as np

import fauna as families_package
import skin
import skin_form
from entity_sheet import main
from fauna.kit import Look, Mob, ramp
from geo_cracks import cracks
from geo_paint import paint
from geo_zfight import separate
from markings import paint_marks

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "..", "mods", "exile-frontier", "src", "main", "resources", "assets", "exile_frontier")
DENSITY = 1
COLOURS, GLOWS = 24, 6  # a skin's, and its glowmask's
ONLY: list[str] = []


def families() -> dict[str, object]:
    """Every family in the package: its name and the namespace (a class in a module) that holds it."""
    out = {}
    for info in pkgutil.iter_modules(families_package.__path__):
        if info.name != "kit":
            out.update(importlib.import_module(f"fauna.{info.name}").FAMILIES)
    return {k: v for k, v in sorted(out.items()) if not ONLY or k in ONLY}


class Ramped(skin_form.FormSkin):
    """The painter with a form's own ramps beside the palette's (``geo_paint.paint`` makes it by name)."""
    looks: dict[str, Look] = {}

    def __init__(self, *args) -> None:
        super().__init__(*args)
        for role, look in self.looks.items():
            self.ramps["fauna_" + role] = np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)]
                                                    for c in ramp(look.colour, look.glow)], dtype=np.float64)

    def pattern(self, material, p, n):
        """The swatch's light, and less of its hue: a mob's colour is its own, and a grey pebble in brown earth would
        come out blue on a grey hide."""
        light, hue = super().pattern(material, p, n)
        return light, None if hue is None else 0.4 * hue


def materials(roles: dict[str, str], looks: dict[str, Look]) -> dict[str, dict]:
    """Each bone's look for the painter. The role's grain and its strength are told to the painter's own tables."""
    out = {}
    for bone, role in roles.items():
        look = looks[role]
        name = "fauna_" + role
        if look.grain:
            skin.SWATCH[name] = look.grain
        else:
            skin.SWATCH.pop(name, None)
        skin.CALM[name] = look.calm
        (skin.GLOWING.add if look.glow else skin.GLOWING.discard)(name)
        out[bone] = {"material": name, "finish": list(look.finish), "tone": look.tone}
    return out


def flat(image: np.ndarray, colours: int) -> np.ndarray:
    """The skin in a short palette with hard edges, as vanilla's are (docs/plans/mob-rosters.md): its own colours gathered
    into ``colours`` of them, seeded from the ones farthest apart so a small eye or claw keeps its colour."""
    on = image[..., 3] > 0
    found, where, count = np.unique(image[on][:, :3], axis=0, return_inverse=True, return_counts=True)
    if len(found) <= colours:
        return image
    look = found * np.array([0.55, 0.77, 0.33])  # about how much the eye weighs each channel
    weight = np.sqrt(count)[:, None]
    seeds = [int(count.argmax())]
    far = ((look - look[seeds[0]]) ** 2).sum(1)
    while len(seeds) < colours:
        seeds.append(int((far * weight[:, 0]).argmax()))
        far = np.minimum(far, ((look - look[seeds[-1]]) ** 2).sum(1))
    middle = look[seeds].copy()
    for _ in range(12):
        nearest = ((look[:, None] - middle[None]) ** 2).sum(2).argmin(1)
        for i in np.unique(nearest):
            mine = nearest == i
            middle[i] = (look[mine] * weight[mine]).sum(0) / weight[mine].sum()
    picked = np.array([(found[nearest == i] * weight[nearest == i]).sum(0) / weight[nearest == i].sum()
                       if (nearest == i).any() else (0, 0, 0) for i in range(colours)])
    out = image.copy()
    out[on, :3] = np.rint(picked[nearest][where.reshape(-1)]).astype(image.dtype)
    return out


def stand(family, form: str) -> tuple[dict, np.ndarray, np.ndarray, dict]:
    """One form's geometry with its UVs, its skin, its glowmask and its bones' looks (what its cracks are cut from)."""
    m = Mob()
    family.build(m, form)
    bones, roles = m.done()
    looks = {k: Look(*v) if isinstance(v, tuple) and not isinstance(v, Look) else Look(v) if isinstance(v, str) else v
             for k, v in family.FORMS[form].items()}
    width, height = family.BOUNDS
    geo = {"description": {"identifier": f"geometry.exile_frontier.{form}", "visible_bounds_width": width,
                           "visible_bounds_height": height, "visible_bounds_offset": [0, height / 2, 0]},
           "bones": copy.deepcopy(bones)}
    Ramped.looks = looks
    looked = materials(roles, looks)
    import geo_paint
    geo_paint.FormSkin, before = Ramped, geo_paint.FormSkin
    try:
        geo, base, glow = paint(geo, looked, DENSITY, 64)
    finally:
        geo_paint.FormSkin = before
    paint_marks(form, geo, base, glow)
    separate(geo)
    return geo, flat(base, COLOURS), flat(glow, GLOWS), looked


# Forms whose damage shows (geo_cracks.py): the zones that break off (BossParts, each leaving ``<zone>_stump``) and the
# bones the body's cracks start from. The Ringhorn takes the Moonram's.
SKIPPER = {"zones": ["legs"], "origins": ["body", "head"]}
RAM = {"zones": ["horns"], "origins": ["body", "head", "leg_fl", "leg_br"]}
CRACKS = {"dustskipper": SKIPPER, "shardskipper": SKIPPER, "moonram": RAM, "ringhorn": RAM}


class CrackSkin(skin.Skin):
    """The crack cutter's palette with the form's own ramps beside it (as ``Ramped`` gives the painter)."""

    def __init__(self, *args) -> None:
        super().__init__(*args)
        for role, look in Ramped.looks.items():
            self.ramps["fauna_" + role] = np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)]
                                                    for c in ramp(look.colour, look.glow)], dtype=np.float64)


def cut(geo: dict, looked: dict, form: str) -> np.ndarray:
    import geo_cracks
    geo_cracks.Skin, before = CrackSkin, geo_cracks.Skin
    try:
        return cracks(geo, looked, DENSITY, **CRACKS[form])
    finally:
        geo_cracks.Skin = before


def text(data: dict) -> str:
    return json.dumps(data, indent=1) + "\n"


def outputs() -> dict[str, np.ndarray | str]:
    out: dict[str, np.ndarray | str] = {}
    for name, family in families().items():
        for form in family.FORMS:
            geo, base, glow, looked = stand(family, form)
            out[os.path.join(ASSETS, "geo", "entity", form + ".geo.json")] = text(
                {"format_version": "1.12.0", "minecraft:geometry": [geo]})
            at = os.path.join(ASSETS, "textures", "entity", form)
            out[at + ".png"], out[at + "_glowmask.png"], out[at + "_cracks.png"] = base, glow, (cut(geo, looked, form) if form in CRACKS else np.zeros_like(base))
            if family.CLIPS is None:  # its clips are kept by hand
                continue
            have = {b["name"] for b in geo["bones"]}
            out[os.path.join(ASSETS, "animations", "entity", form + ".animation.json")] = text(
                {"format_version": "1.8.0", "animations": {
                    f"animation.{name}.{k}": {**v, "bones": {b: c for b, c in v["bones"].items() if b in have}}
                    for k, v in family.CLIPS.items()}})
    return out


def sheet(path: str, yaws: tuple[float, ...] = (145, 325), high: int = 340, pose: tuple[str, float] | None = None) -> None:
    """Draws every form built, front and back (or in a clip at a time), on one picture to look at."""
    from PIL import Image, ImageDraw

    from geo_preview import render
    cells = []
    for name, family in families().items():
        for form in family.FORMS:
            geo, base, glow, _ = stand(family, form)
            geo["bones"] = [{k: v for k, v in b.items() if k != "cubes"} if "stump" in b["name"] else b for b in geo["bones"]]
            at = posed(family.CLIPS[pose[0]], pose[1]) if pose and family.CLIPS and pose[0] in family.CLIPS else {}
            spans = [c["origin"][i] + s for b in geo["bones"] for c in b.get("cubes", []) for i in (0, 1, 2)
                     for s in (0, c["size"][i])]
            px = max(2, int(high * 1.1 / max(max(spans) - min(min(spans), 0), 1)))
            for yaw in yaws:
                im = render(geo, base, glow, yaw, px, at).convert("RGB")
                im.thumbnail((high, high), Image.NEAREST if im.width < high else Image.LANCZOS)
                cell = Image.new("RGB", (high, high + 16), (30, 28, 38))
                cell.paste(im, ((high - im.width) // 2, high - im.height))
                ImageDraw.Draw(cell).text((4, high + 2), f"{form} {base.shape[1]}x{base.shape[0]}", fill="white")
                cells.append(cell)
    across = min(6, len(cells))
    out = Image.new("RGB", (across * high, -(-len(cells) // across) * (high + 16)), (30, 28, 38))
    for i, cell in enumerate(cells):
        out.paste(cell, (i % across * high, i // across * (high + 16)))
    out.save(path)


def posed(clip: dict, at: float) -> dict:
    """A clip's values at a time, as ``geo_preview.render`` takes a pose."""
    out: dict[str, dict] = {}
    for bone, channels in clip["bones"].items():
        for channel, frames in channels.items():
            keys = sorted((float(t), v) for t, v in frames.items())
            out.setdefault(bone, {})[channel] = [float(np.interp(at, [t for t, _ in keys], [v[i] for _, v in keys]))
                                                 for i in range(3)]
    return out


if __name__ == "__main__":
    while "--only" in sys.argv:
        at = sys.argv.index("--only")
        ONLY.append(sys.argv[at + 1])
        del sys.argv[at:at + 2]
    if "--density" in sys.argv:
        at = sys.argv.index("--density")
        DENSITY = int(sys.argv[at + 1])
        del sys.argv[at:at + 2]
    if "--sheet" in sys.argv:
        at = sys.argv.index("--sheet")
        clip = sys.argv[sys.argv.index("--pose") + 1].split(":") if "--pose" in sys.argv else None
        sheet(sys.argv[at + 1], pose=(clip[0], float(clip[1])) if clip else None)
        sys.exit(0)
    sys.exit(main(__doc__, outputs))
