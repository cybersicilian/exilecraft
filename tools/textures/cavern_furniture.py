#!/usr/bin/env python3
"""Models, textures, loot, recipes and room-scoring entries for the Larvikite and Marble 8-piece furniture sets,
plus the three cavern drop sprites (larvikite_core, gorgon_eye, hoplite_spearhead).

    python3 tools/textures/cavern_furniture.py           # write everything
    python3 tools/textures/cavern_furniture.py --check   # exit 1 if any file is stale
"""
from __future__ import annotations

import argparse
import io
import json
import os
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import pbr  # noqa: E402
from designs import slab_frame  # noqa: E402
from pixel_style import N, Canvas, clumps, path, rings, stamp, streaks  # noqa: E402
from sprite_kit import dome_shade, mask_of, sparkle  # noqa: E402

ROOT = HERE.parent.parent
NS = "exile_wilderness"
RES = ROOT / "mods/exile-wilderness/src/main/resources"
ASSETS = RES / "assets" / NS
DATA = RES / "data" / NS
RAMPS: dict[str, list[str]] = json.loads((HERE / "families.json").read_text())["ramps"]
PALETTE_RAMPS: dict[str, list[str]] = json.loads((HERE / "palette.json").read_text())["ramps"]
ALL_RAMPS = {**PALETTE_RAMPS, **RAMPS}
ALL = np.ones((N, N), bool)
TURNS = {"north": 0, "east": 90, "south": 180, "west": 270}


class Writer:
    def __init__(self, check: bool):
        self.check = check
        self.stale: list[str] = []

    def write(self, path: Path, raw: bytes) -> None:
        old = path.read_bytes() if path.exists() else None
        if old == raw:
            return
        if self.check:
            self.stale.append(str(path.relative_to(ROOT)))
            return
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(raw)

    def json(self, path: Path, obj: object) -> None:
        self.write(path, (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode("utf-8"))

    def png(self, path: Path, img: Image.Image, pbr_kind: str = "none", glow: np.ndarray | None = None) -> None:
        buf = io.BytesIO()
        img.save(buf, "PNG", optimize=True)
        self.write(path, buf.getvalue())
        if pbr_kind != "none":
            n_map, s_map = pbr.maps(img, pbr_kind, glow)
            stem = str(path)[:-4]
            for suffix, m in (("_n.png", n_map), ("_s.png", s_map)):
                b = io.BytesIO()
                m.save(b, "PNG", optimize=True)
                self.write(Path(stem + suffix), b.getvalue())


# ================================================================ 1. BLOCK TEXTURES

def draw_block_textures(out: Writer) -> None:
    tex_dir = ASSETS / "textures/block/cavern"

    # cavern_larvikite_trim: bevelled dark Blue Pearl stone with brass corners and schiller inlay line
    c = Canvas("larvikite", 3)
    c.set(ALL, clumps(4301, [2, 3, 4], [2, 5, 2]))
    slab_frame(c)
    c.set(path([(2, 2), (13, 2)]) | path([(2, 13), (13, 13)]), 2, "schiller")
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        c.mat[y, x], c.idx[y, x] = "brass", 4
    out.png(tex_dir / "cavern_larvikite_trim.png", c.render(ALL_RAMPS), "stone")

    # cavern_larvikite_seat: smooth dark stone tabletop/seat cushion with subtle schiller centre medallion
    c = Canvas("larvikite", 4)
    c.set(ALL, clumps(4302, [3, 4, 5], [2, 6, 2], grain=2))
    slab_frame(c)
    d = rings(7.5, 7.5, p=1)
    c.set((d >= 3.0) & (d < 4.0), 2, "larvikite")
    c.set(d < 1.8, clumps(4303, [2, 3, 4], [2, 3, 1]), "schiller")
    out.png(tex_dir / "cavern_larvikite_seat.png", c.render(ALL_RAMPS), "stone")

    # cavern_schiller_core & cavern_schiller_dim: faceted glowing schiller crystal vs unlit mineral core
    c = Canvas("schiller", 3)
    d = rings(7.5, 7.5, p=1)
    c.set(ALL, clumps(4304, [2, 3, 4], [2, 4, 3]))
    c.set(d < 4.5, 4, "schiller")
    c.set(d < 2.2, 5, "schiller")
    slab_frame(c)
    c.idx = np.clip(c.idx, 1, 5)
    out.png(tex_dir / "cavern_schiller_core.png", c.render(ALL_RAMPS), "stone", np.ones((N, N), bool))

    c_dim = Canvas("larvikite", 2)
    c_dim.set(ALL, clumps(4305, [1, 2, 3], [3, 4, 2]))
    c_dim.set(d < 3.2, 1, "schiller")
    out.png(tex_dir / "cavern_schiller_dim.png", c_dim.render(ALL_RAMPS), "stone")

    # cavern_marble_trim: dressed white marble framed with gilded bead-and-reel trim
    c = Canvas("marble", 4)
    c.set(ALL, clumps(4311, [4, 5, 6], [2, 6, 2], grain=2))
    slab_frame(c)
    c.set(path([(1, 1), (14, 1)]) | path([(1, 14), (14, 14)]), clumps(4312, [2, 3, 4], [2, 4, 2]), "gild")
    out.png(tex_dir / "cavern_marble_trim.png", c.render(ALL_RAMPS), "stone")

    # cavern_marble_fluted: narrow fluted marble leg/pedestal texture with gilded collar
    c = Canvas("marble", 4)
    c.set(ALL, streaks(4313, 0, [4, 5], [3, 4], run=(4, 10)))
    for x in (2, 6, 10, 14):
        c.idx[:, x] = 2
        c.idx[:, (x + 1) % N] = 6
    c.set(path([(0, 1), (15, 1)]) | path([(0, 14), (15, 14)]), 3, "gild")
    out.png(tex_dir / "cavern_marble_fluted.png", c.render(ALL_RAMPS), "stone")

    # cavern_marble_bolster: classical symposium crimson-and-gold bolster & amphora band
    c = Canvas("palette_crimsite", 2)
    c.set(ALL, streaks(4314, 1, [1, 2, 3, 4], [2, 4, 4, 2], run=(3, 7)))
    c.set(path([(0, 2), (15, 2)]) | path([(0, 13), (15, 13)]), clumps(4315, [2, 3, 4], [2, 4, 2]), "gild")
    for x in range(1, 15, 4):
        c.mat[3, x], c.idx[3, x] = "gild", 4
        c.mat[12, x + 2], c.idx[12, x + 2] = "gild", 3
    out.png(tex_dir / "cavern_marble_bolster.png", c.render(ALL_RAMPS), "stone")

    # cavern_brazier_coals & cavern_brazier_ash: burning ember bed (heat = ember ramp!) vs cold ash
    c = Canvas("ember", 2)
    c.set(ALL, clumps(4316, [1, 2, 3, 4], [2, 4, 3, 2]))
    char = clumps(4317, [0, 1], [5, 2], grain=1) == 1
    c.set(char, 1, "cast_iron")
    out.png(tex_dir / "cavern_brazier_coals.png", c.render(ALL_RAMPS), "stone", ~char)

    c_ash = Canvas("cast_iron", 2)
    c_ash.set(ALL, clumps(4318, [1, 2, 3], [3, 4, 2]))
    out.png(tex_dir / "cavern_brazier_ash.png", c_ash.render(ALL_RAMPS), "stone")


# ================================================================ 2. ITEM SPRITES (docs/sprite-style.md)

CORE_ART = [
    "................",
    "......####......",
    "....##cccc##....",
    "...#cccccccc#...",
    "..#ccsssssscc#..",
    "..#csSSSSSSsc#..",
    ".#ccsSSWWSSscc#.",
    ".#ccsSSWWSSscc#.",
    ".#ccsSSSSSSscc#.",
    "..#csSSSSSSsc#..",
    "..#ccsssssscc#..",
    "...#cccccccc#...",
    "....##cccc##....",
    "......####......",
    "................",
    "................",
]

EYE_ART = [
    "................",
    ".....######.....",
    "...##mmmmmm##...",
    "..#mmmmmmmmmm#..",
    ".#mmmggggggmmm#.",
    ".#mmgbbppbbgmm#.",
    ".#mgbbpPPpbbgm#.",
    ".#mgbbpPPpbbgm#.",
    ".#mgbbpPPpbbgm#.",
    ".#mmgbbppbbgmm#.",
    ".#mmmggggggmmm#.",
    "..#mmmmmmmmmm#..",
    "...##mmmmmm##...",
    ".....######.....",
    "................",
    "................",
]

SPEARHEAD_ART = [
    ".............##.",
    "...........##bb#",
    ".........##bbbb#",
    "........#bbbbbb#",
    ".......#bbbbbb#.",
    "......#bbbbbb#..",
    ".....#bbgbbb#...",
    "....#bbggbb#....",
    "...#bbggbb#.....",
    "...#ggggg#......",
    "..#mmgg#........",
    ".#mmmm#.........",
    "#mmmm#..........",
    "#mmm#...........",
    ".###............",
    "................",
]


def draw_item_sprites(out: Writer) -> None:
    item_dir = ASSETS / "textures/item"
    model_dir = ASSETS / "models/item"

    # 1. Larvikite Core: dark larvikite bezel framing a dome-shaded glowing cyan schiller heart
    c = Canvas("larvikite", 0)
    c.alpha[:] = 0
    body = mask_of(CORE_ART, "#csSW")
    inner = mask_of(CORE_ART, "sSW")
    dome_shade(c, body, "larvikite", 4401, shades=(0, 5))
    dome_shade(c, inner, "schiller", 4402, shades=(1, 5))
    sparkle(c, 6, 6, "schiller", 5, 4)
    out.png(item_dir / "larvikite_core.png", c.render(ALL_RAMPS))

    # 2. Gorgon Eye: carved marble cabochon ringed in gilded bronze around a vertical serpent-slit beryl iris
    c = Canvas("marble", 0)
    c.alpha[:] = 0
    stone = mask_of(EYE_ART, "#mgbpP")
    ring = mask_of(EYE_ART, "gbpP")
    iris = mask_of(EYE_ART, "bpP")
    slit = mask_of(EYE_ART, "pP")
    dome_shade(c, stone, "marble", 4403, shades=(0, 6))
    dome_shade(c, ring, "gild", 4404, shades=(1, 5))
    dome_shade(c, iris, "beryl", 4405, shades=(1, 5))
    c.mat[slit], c.idx[slit], c.alpha[slit] = "obsidian", 0, 255
    sparkle(c, 6, 5, "marble", 6)
    out.png(item_dir / "gorgon_eye.png", c.render(ALL_RAMPS))

    # 3. Hoplite Spearhead: diagonal leaf-bladed bronze javelin head with gilded collar and marble socket ferrule
    c = Canvas("bronze", 0)
    c.alpha[:] = 0
    whole = mask_of(SPEARHEAD_ART, "#bgm")
    collar = mask_of(SPEARHEAD_ART, "g")
    socket = mask_of(SPEARHEAD_ART, "m")
    dome_shade(c, whole, "bronze", 4406, shades=(0, 5))
    dome_shade(c, collar, "gild", 4407, shades=(1, 5))
    dome_shade(c, socket, "marble", 4408, shades=(1, 6))
    out.png(item_dir / "hoplite_spearhead.png", c.render(ALL_RAMPS))

    for name in ("larvikite_core", "gorgon_eye", "hoplite_spearhead"):
        out.json(model_dir / f"{name}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{NS}:item/{name}"},
        })


# ================================================================ 3. 3D FURNITURE MODELS & BLOCKSTATES

def box(x0: float, y0: float, z0: float, x1: float, y1: float, z1: float,
        tex: str | dict[str, str], glow: bool = False) -> dict:
    faces = {}
    for d in ("north", "east", "south", "west", "up", "down"):
        t = tex[d] if isinstance(tex, dict) else tex
        faces[d] = {"texture": f"#{t}"}
    el: dict = {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}
    if glow:
        el["shade"] = False
        el["neoforge_data"] = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}
    return el


GUI_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}


def block_model(textures: dict[str, str], elements: list[dict], cutout: bool = False) -> dict:
    first_tex = next(iter(textures.values()))
    m: dict = {
        "textures": {"particle": first_tex, **textures},
        "display": GUI_DISPLAY,
        "elements": elements,
    }
    if cutout:
        m["render_type"] = "minecraft:cutout"
    return m


def chair_elements(marble: bool) -> list[dict]:
    els = [
        # Four carved legs
        box(2, 0, 2, 4, 7, 4, "leg"),
        box(12, 0, 2, 14, 7, 4, "leg"),
        box(2, 0, 12, 4, 7, 14, "leg"),
        box(12, 0, 12, 14, 7, 14, "leg"),
        # Seat slab (top is seat inlay/cushion, sides are trim)
        box(2, 7, 2, 14, 9, 14, {"up": "seat", "down": "base", "north": "trim", "south": "trim", "east": "trim", "west": "trim"}),
        # Rear stiles & carved crest rail (north-facing chair has backrest at z=12..14)
        box(2, 9, 12, 4, 16, 14, "leg"),
        box(12, 9, 12, 14, 16, 14, "leg"),
        box(4, 12, 12.25, 12, 15.5, 13.75, "trim"),
    ]
    if marble:
        # Classical klismos curved armrest/splat
        els.append(box(6, 9, 12.5, 10, 12, 13.5, "accent"))
    else:
        # Monolithic larvikite central splat
        els.append(box(5, 9, 12.5, 11, 12, 13.5, "base"))
    return els


def couch_elements(part: str, marble: bool) -> list[dict]:
    left_arm = part in ("single", "left")
    right_arm = part in ("single", "right")
    els = [
        # Plinth/seat deck spanning full width so joined sections meet flush
        box(0, 3, 2, 16, 8, 15, {"up": "seat", "down": "base", "north": "trim", "south": "trim", "east": "trim", "west": "trim"}),
        # Backrest at south (z=12..15) for north-facing couch
        box(0, 8, 12, 16, 14, 15, "trim"),
    ]
    if left_arm:
        # Facing NORTH: left side viewed from front is EAST (x=13..16)
        els.extend([
            box(13, 0, 2, 15.5, 3, 5, "leg"),
            box(13, 0, 12, 15.5, 3, 15, "leg"),
            box(13, 8, 2, 16, 11, 12, "accent" if marble else "trim"),
        ])
    if right_arm:
        # Right side viewed from front is WEST (x=0..3)
        els.extend([
            box(0.5, 0, 2, 3, 3, 5, "leg"),
            box(0.5, 0, 12, 3, 3, 15, "leg"),
            box(0, 8, 2, 3, 11, 12, "accent" if marble else "trim"),
        ])
    if not left_arm and not right_arm:
        # Middle span recessed stretcher support
        els.append(box(6, 0, 7, 10, 3, 11, "leg"))
    return els


def lamp_elements(lit: bool, marble: bool) -> list[dict]:
    if marble:
        # Classical fluted tripod/pedestal fire-bowl brazier
        els = [
            box(3, 0, 3, 13, 2, 13, "base"),
            box(5, 2, 5, 11, 9, 11, "leg"),
            box(2, 9, 2, 14, 12, 14, "trim"),
            box(3, 12, 3, 13, 14, 4, "trim"),
            box(3, 12, 12, 13, 14, 13, "trim"),
            box(3, 12, 4, 4, 14, 12, "trim"),
            box(12, 12, 4, 13, 14, 12, "trim"),
            box(4, 12, 4, 12, 13.5, 12, "core", glow=lit),
        ]
    else:
        # Monolithic open-cage Larvikite obelisk lantern housing a floating schiller core
        els = [
            box(3, 0, 3, 13, 3, 13, "trim"),
            box(4, 3, 4, 6, 13, 6, "base"),
            box(10, 3, 4, 12, 13, 6, "base"),
            box(4, 3, 10, 6, 13, 12, "base"),
            box(10, 3, 10, 12, 13, 12, "base"),
            box(3, 13, 3, 13, 16, 13, "trim"),
            box(6, 5, 6, 10, 11, 10, "core", glow=lit),
        ]
    return els


def chandelier_elements(lit: bool, marble: bool) -> list[dict]:
    els = [
        # Ceiling rose & central suspension rod
        box(6, 14, 6, 10, 16, 10, "trim"),
        box(7, 7, 7, 9, 14, 9, "leg"),
        # Cross arms & outer corona ring
        box(2, 6, 7, 14, 8, 9, "trim"),
        box(7, 6, 2, 9, 8, 14, "trim"),
        box(3, 6, 3, 13, 7.5, 4.5, "base"),
        box(3, 6, 11.5, 13, 7.5, 13, "base"),
        box(3, 6, 4.5, 4.5, 7.5, 11.5, "base"),
        box(11.5, 6, 4.5, 13, 7.5, 11.5, "base"),
    ]
    for cx, cz in ((2, 7), (12, 7), (7, 2), (7, 12)):
        if marble:
            # Gilded oil-lamp cups above the ring
            els.append(box(cx, 8, cz, cx + 2, 10.5, cz + 2, "core", glow=lit))
        else:
            # Hanging schiller crystal pendants below the ring
            els.append(box(cx, 2.5, cz, cx + 2, 6, cz + 2, "core", glow=lit))
    return els


def sconce_elements(marble: bool) -> list[dict]:
    # Facing NORTH: attached to wall at SOUTH (z=13..16)
    return [
        box(5.5, 3, 14, 10.5, 11, 16, "trim"),
        box(6.5, 5, 10, 9.5, 7, 14, "leg"),
        box(5.5, 7, 9, 10.5, 9, 13, "base"),
        box(6.5, 9, 9.5, 9.5, 13, 12.5, "core", glow=True),
    ]


def pedestal_elements(marble: bool) -> list[dict]:
    return [
        box(2, 0, 2, 14, 3, 14, "trim"),
        box(4, 3, 4, 12, 13, 12, "leg"),
        box(2, 13, 2, 14, 16, 14, {"up": "seat", "down": "base", "north": "trim", "south": "trim", "east": "trim", "west": "trim"}),
    ]


def vase_elements(marble: bool) -> list[dict]:
    els = [
        box(5, 0, 5, 11, 2, 11, "trim"),
        box(3, 2, 3, 13, 10, 13, "accent" if marble else "trim"),
        box(5, 10, 5, 11, 13, 11, "leg"),
        box(4, 13, 4, 12, 15, 12, "trim"),
    ]
    if marble:
        # Two classical amphora loop handles on left & right
        els.extend([
            box(1.5, 6, 7, 3, 12, 9, "leg"),
            box(13, 6, 7, 14.5, 12, 9, "leg"),
        ])
    return els


def horizontal_variants(model_id: str) -> dict:
    return {"variants": {f"facing={f}": {"model": model_id, **({"y": y} if y else {})} for f, y in TURNS.items()}}


def write_furniture(out: Writer) -> None:
    sets = [
        ("larvikite", {
            "base": f"{NS}:block/polished_larvikite",
            "leg": f"{NS}:block/larvikite_pillar",
            "trim": f"{NS}:block/cavern/cavern_larvikite_trim",
            "seat": f"{NS}:block/cavern/cavern_larvikite_seat",
            "accent": f"{NS}:block/chiseled_larvikite",
            "core_lit": f"{NS}:block/cavern/cavern_schiller_core",
            "core_dim": f"{NS}:block/cavern/cavern_schiller_dim",
        }, False, {
            "chair": ("larvikite_chair", "Larvikite Chair"),
            "couch": ("larvikite_couch", "Larvikite Couch"),
            "table": ("larvikite_table", "Larvikite Table"),
            "lamp": ("larvikite_lamp", "Larvikite Lamp"),
            "chandelier": ("larvikite_chandelier", "Larvikite Chandelier"),
            "sconce": ("larvikite_sconce", "Larvikite Sconce"),
            "pedestal": ("larvikite_pedestal", "Larvikite Pedestal"),
            "vase": ("larvikite_vase", "Larvikite Vase"),
        }),
        ("marble", {
            "base": f"{NS}:block/polished_marble",
            "leg": f"{NS}:block/cavern/cavern_marble_fluted",
            "trim": f"{NS}:block/cavern/cavern_marble_trim",
            "seat": f"{NS}:block/polished_marble",
            "accent": f"{NS}:block/cavern/cavern_marble_bolster",
            "core_lit": f"{NS}:block/cavern/cavern_brazier_coals",
            "core_dim": f"{NS}:block/cavern/cavern_brazier_ash",
        }, True, {
            "chair": ("marble_chair", "Marble Chair"),
            "couch": ("marble_kline", "Marble Kline"),
            "table": ("marble_table", "Marble Table"),
            "lamp": ("marble_brazier", "Marble Brazier"),
            "chandelier": ("marble_chandelier", "Marble Chandelier"),
            "sconce": ("marble_sconce", "Marble Sconce"),
            "pedestal": ("marble_plinth", "Marble Plinth"),
            "vase": ("marble_amphora", "Marble Amphora"),
        }),
    ]

    all_ids: list[str] = []
    lang_entries: dict[str, str] = {
        f"item.{NS}.larvikite_core": "Larvikite Core",
        f"item.{NS}.gorgon_eye": "Gorgon Eye",
        f"item.{NS}.hoplite_spearhead": "Hoplite Spearhead",
    }
    furniture_scores: dict[str, dict] = {}

    for stone, tex, is_marble, pieces in sets:
        common_tex = {k: v for k, v in tex.items() if not k.startswith("core_")}

        # 1. Chair
        bid, title = pieces["chair"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "seat", "value": 4, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}.json", block_model(common_tex, chair_elements(is_marble)))
        out.json(ASSETS / f"blockstates/{bid}.json", horizontal_variants(f"{NS}:block/{bid}"))
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # 2. Couch / Kline (single, left, middle, right)
        bid, title = pieces["couch"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "seat", "value": 6, "room": "any", "act": 2}
        variants = {}
        for part in ("single", "left", "middle", "right"):
            suffix = "" if part == "single" else f"_{part}"
            out.json(ASSETS / f"models/block/{bid}{suffix}.json",
                     block_model(common_tex, couch_elements(part, is_marble)))
            for f, y in TURNS.items():
                variants[f"facing={f},part={part}"] = {"model": f"{NS}:block/{bid}{suffix}", **({"y": y} if y else {})}
        out.json(ASSETS / f"blockstates/{bid}.json", {"variants": variants})
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # 3. Table (multipart: top + 4 conditional corner legs)
        bid, title = pieces["table"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "table", "value": 4, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}_top.json", block_model(common_tex, [
            box(0, 13, 0, 16, 16, 16, {"up": "seat", "down": "base", "north": "trim", "south": "trim", "east": "trim", "west": "trim"}),
        ]))
        out.json(ASSETS / f"models/block/{bid}_leg_nw.json", block_model(common_tex, [box(1, 0, 1, 4, 13, 4, "leg")]))
        out.json(ASSETS / f"models/block/{bid}_inventory.json", block_model(common_tex, [
            box(0, 13, 0, 16, 16, 16, {"up": "seat", "down": "base", "north": "trim", "south": "trim", "east": "trim", "west": "trim"}),
            box(1, 0, 1, 4, 13, 4, "leg"),
            box(12, 0, 1, 15, 13, 4, "leg"),
            box(1, 0, 12, 4, 13, 15, "leg"),
            box(12, 0, 12, 15, 13, 15, "leg"),
        ]))
        out.json(ASSETS / f"blockstates/{bid}.json", {"multipart": [
            {"apply": {"model": f"{NS}:block/{bid}_top"}},
            {"when": {"north": "false", "west": "false"}, "apply": {"model": f"{NS}:block/{bid}_leg_nw"}},
            {"when": {"north": "false", "east": "false"}, "apply": {"model": f"{NS}:block/{bid}_leg_nw", "y": 90}},
            {"when": {"south": "false", "east": "false"}, "apply": {"model": f"{NS}:block/{bid}_leg_nw", "y": 180}},
            {"when": {"south": "false", "west": "false"}, "apply": {"model": f"{NS}:block/{bid}_leg_nw", "y": 270}},
        ]})
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}_inventory"})

        # 4. Standing Lamp / Brazier (lit=true / lit=false)
        bid, title = pieces["lamp"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "lamp", "value": 2, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}.json",
                 block_model({**common_tex, "core": tex["core_lit"]}, lamp_elements(True, is_marble)))
        out.json(ASSETS / f"models/block/{bid}_unlit.json",
                 block_model({**common_tex, "core": tex["core_dim"]}, lamp_elements(False, is_marble)))
        out.json(ASSETS / f"blockstates/{bid}.json", {"variants": {
            "lit=true": {"model": f"{NS}:block/{bid}"},
            "lit=false": {"model": f"{NS}:block/{bid}_unlit"},
        }})
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # 5. Chandelier (lit=true / lit=false)
        bid, title = pieces["chandelier"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "lamp", "value": 3, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}.json",
                 block_model({**common_tex, "core": tex["core_lit"]}, chandelier_elements(True, is_marble)))
        out.json(ASSETS / f"models/block/{bid}_unlit.json",
                 block_model({**common_tex, "core": tex["core_dim"]}, chandelier_elements(False, is_marble)))
        out.json(ASSETS / f"blockstates/{bid}.json", {"variants": {
            "lit=true": {"model": f"{NS}:block/{bid}"},
            "lit=false": {"model": f"{NS}:block/{bid}_unlit"},
        }})
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # 6. Wall Sconce
        bid, title = pieces["sconce"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "lamp", "value": 2, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}.json",
                 block_model({**common_tex, "core": tex["core_lit"]}, sconce_elements(is_marble)))
        out.json(ASSETS / f"blockstates/{bid}.json", horizontal_variants(f"{NS}:block/{bid}"))
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # 7. Display Pedestal / Plinth
        bid, title = pieces["pedestal"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "decor", "value": 3, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}.json", block_model(common_tex, pedestal_elements(is_marble)))
        out.json(ASSETS / f"blockstates/{bid}.json", horizontal_variants(f"{NS}:block/{bid}"))
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # 8. Vase / Amphora
        bid, title = pieces["vase"]
        all_ids.append(bid)
        lang_entries[f"block.{NS}.{bid}"] = title
        furniture_scores[f"{NS}:{bid}"] = {"category": "decor", "value": 2, "room": "any", "act": 2}
        out.json(ASSETS / f"models/block/{bid}.json", block_model(common_tex, vase_elements(is_marble)))
        out.json(ASSETS / f"blockstates/{bid}.json", horizontal_variants(f"{NS}:block/{bid}"))
        out.json(ASSETS / f"models/item/{bid}.json", {"parent": f"{NS}:block/{bid}"})

        # ---- Recipes (using #c: tags and dressed stone members) ---------------------------------------------------
        polished = f"{NS}:polished_{stone}"
        slab = f"{NS}:polished_{stone}_slab"
        pillar = f"{NS}:{stone}_pillar"
        metal = {"tag": "c:ingots/brass"} if not is_marble else {"tag": "c:nuggets/gold"}
        light_src = {"tag": f"{NS}:larvikite_lights"} if not is_marble else {"item": "minecraft:torch"}
        chandelier_pat = ([" M ", "SPS", " C "], {"M": metal, "S": {"item": slab}, "P": {"item": polished}, "C": light_src}, 1) \
            if not is_marble else ([" M ", "CPC", " C "], {"M": metal, "C": light_src, "P": {"item": polished}}, 1)

        recipes = {
            pieces["chair"][0]: (["P  ", "SSS", "L L"], {"P": {"item": polished}, "S": {"item": slab}, "L": {"item": pillar}}, 2),
            pieces["couch"][0]: (["P P", "SSS", "LML"], {"P": {"item": polished}, "S": {"item": slab}, "L": {"item": pillar}, "M": metal}, 2),
            pieces["table"][0]: (["PPP", "L L", "L L"], {"P": {"item": polished}, "L": {"item": pillar}}, 2),
            pieces["lamp"][0]: ([" S ", "MCM", " L "], {"S": {"item": slab}, "M": metal, "C": light_src, "L": {"item": pillar}}, 2),
            pieces["chandelier"][0]: chandelier_pat,
            pieces["sconce"][0]: (["C ", "PM"], {"C": light_src, "P": {"item": slab}, "M": metal}, 2),
            pieces["pedestal"][0]: (["SMS", " L ", "SSS"], {"S": {"item": slab}, "M": metal, "L": {"item": pillar}}, 1),
            pieces["vase"][0]: (["S S", "PMP", " S "], {"S": {"item": slab}, "P": {"item": polished}, "M": metal}, 2),
        }
        for rname, (pattern, key, count) in recipes.items():
            out.json(DATA / f"recipe/{rname}.json", {
                "type": "minecraft:crafting_shaped",
                "category": "building",
                "pattern": pattern,
                "key": key,
                "result": {"id": f"{NS}:{rname}", "count": count},
            })

    out.json(DATA / "tags/item/larvikite_lights.json", {
        "replace": False,
        "values": [
            f"{NS}:larvikite_core",
            f"{NS}:schiller_larvikite",
            "minecraft:amethyst_shard",
        ],
    })

    # Loot tables for all 16 furniture blocks
    for bid in all_ids:
        out.json(DATA / f"loot_table/blocks/{bid}.json", {
            "type": "minecraft:block",
            "random_sequence": f"{NS}:blocks/{bid}",
            "pools": [{
                "rolls": 1,
                "bonus_rolls": 0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{bid}"}],
            }],
        })

    # Merge mineable/pickaxe + needs_stone_tool tags
    for tag_rel in ("minecraft/tags/block/mineable/pickaxe.json", "minecraft/tags/block/needs_stone_tool.json"):
        p = RES / "data" / tag_rel
        doc = json.loads(p.read_text()) if p.exists() else {"replace": False, "values": []}
        vals = list(doc["values"])
        for bid in all_ids:
            q = f"{NS}:{bid}"
            if q not in vals:
                vals.append(q)
        out.json(p, {"replace": doc.get("replace", False), "values": vals})

    # Unify marble tags (#c:stones, #c:marble) so Goety and pack marble recipes accept our marble
    for kind in ("block", "item"):
        for tpath, entries in (
            ("c/tags/{}/marble.json", [f"{NS}:marble", f"{NS}:polished_marble"]),
            ("c/tags/{}/stones.json", [f"{NS}:larvikite", f"{NS}:marble"]),
        ):
            p = RES / "data" / tpath.format(kind)
            doc = json.loads(p.read_text()) if p.exists() else {"replace": False, "values": []}
            vals = list(doc["values"])
            for e in entries:
                if e not in vals:
                    vals.append(e)
            out.json(p, {"replace": doc.get("replace", False), "values": vals})

    # Room-scanner furniture scoring table
    out.json(DATA / "exile/furniture/caverns.json", furniture_scores)

    # Merge lang entries cleanly
    lang_path = ASSETS / "lang/en_us.json"
    lang = json.loads(lang_path.read_text(encoding="utf-8"))
    changed = False
    for k, v in lang_entries.items():
        if lang.get(k) != v:
            lang[k] = v
            changed = True
    if changed:
        out.json(lang_path, lang)


def build(check: bool) -> int:
    out = Writer(check)
    draw_block_textures(out)
    draw_item_sprites(out)
    write_furniture(out)
    if check and out.stale:
        print("stale:\n  " + "\n  ".join(out.stale))
        return 1
    print("ok" if check else "wrote cavern furniture & item sprites")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    return build(args.check)


if __name__ == "__main__":
    raise SystemExit(main())
