#!/usr/bin/env python3
"""Entity textures, spawn-egg models, loot tables, bestiary entries and lang strings for the four guardians of the
Larvikite Caverns and Marble Galleries (larvikite_elemental, larvikite_golem, hoplite + thrown_javelin, gorgon).

    python3 tools/textures/cavern_mobs.py           # write everything
    python3 tools/textures/cavern_mobs.py --check   # exit 1 if any file is stale
    python3 tools/textures/cavern_mobs.py --skins --check  # textures only
"""
from __future__ import annotations

import argparse
import io
import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

ROOT = HERE.parent.parent
NS = "exile_wilderness"
RES = ROOT / "mods/exile-wilderness/src/main/resources"
ASSETS = RES / "assets" / NS
DATA = RES / "data" / NS
RAMPS: dict[str, list[str]] = {
    **json.loads((HERE / "palette.json").read_text())["ramps"],
    **json.loads((HERE / "families.json").read_text())["ramps"],
}


def hex_rgba(h: str, a: int = 255) -> tuple[int, int, int, int]:
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


class Sheet:
    """Box-UV painter: fills each face of a Minecraft ModelPart cube with clumpy shaded material from palette.json."""

    def __init__(self, w: int, h: int):
        self.arr = np.zeros((h, w, 4), dtype=np.uint8)

    def rect(self, x: int, y: int, w: int, h: int, ramp_name: str, seed: int,
             shades: tuple[int, ...] = (2, 3, 4), bevel_top: bool = True) -> None:
        if w <= 0 or h <= 0:
            return
        ramp = [hex_rgba(c) for c in RAMPS[ramp_name]]
        rng = np.random.default_rng(seed)
        grid = rng.choice(shades, size=(h, w))
        # Smooth clumps by 2x1 / 1x2 majority pass
        if h >= 3 and w >= 3:
            grid[1:, :] = np.where(rng.random((h - 1, w)) < 0.45, grid[:-1, :], grid[1:, :])
            grid[:, 1:] = np.where(rng.random((h, w - 1)) < 0.45, grid[:, :-1], grid[:, 1:])
        if bevel_top and h >= 2 and w >= 2:
            hi = min(len(ramp) - 1, max(shades) + 1)
            lo = max(0, min(shades) - 1)
            grid[0, :] = hi
            grid[:, 0] = np.maximum(grid[:, 0], min(len(ramp) - 1, max(shades)))
            grid[-1, :] = lo
            grid[:, -1] = np.minimum(grid[:, -1], max(0, min(shades)))
        for dy in range(h):
            for dx in range(w):
                idx = int(np.clip(grid[dy, dx], 0, len(ramp) - 1))
                self.arr[y + dy, x + dx] = ramp[idx]

    def box_uv(self, u: int, v: int, w: int, h: int, d: int, ramp_name: str, seed: int,
               shades: tuple[int, ...] = (2, 3, 4)) -> dict[str, tuple[int, int, int, int]]:
        """Paint all 6 faces of a Minecraft Box UV `(u, v, w, h, d)` and return face bounding rects."""
        faces = {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + d + w + d, v + d, w, h),
        }
        hi_shades = tuple(min(len(RAMPS[ramp_name]) - 1, s + 1) for s in shades)
        lo_shades = tuple(max(0, s - 1) for s in shades)
        for i, (fname, (fx, fy, fw, fh)) in enumerate(faces.items()):
            sh = hi_shades if fname == "top" else lo_shades if fname == "bottom" else shades
            self.rect(fx, fy, fw, fh, ramp_name, seed + i * 17, sh)
        return faces

    def px(self, x: int, y: int, ramp_name: str, idx: int) -> None:
        r = RAMPS[ramp_name]
        self.arr[y, x] = hex_rgba(r[min(max(idx, 0), len(r) - 1)])

    def motif(self, face: tuple[int, int, int, int], rows: str, *inks: tuple[str, int]) -> None:
        """Centre a hard-edged inlay. Dots keep the stone or metal grain beneath it."""
        x, y, w, h = face
        lines = rows.split()
        width = len(lines[0])
        if width > w or len(lines) > h or any(len(line) != width for line in lines):
            raise ValueError(f"Bad inlay {rows} for {w}x{h}")
        for j, line in enumerate(lines):
            for i, code in enumerate(line):
                if code != ".":
                    self.px(x + (w - width) // 2 + i, y + (h - len(lines)) // 2 + j, *inks[int(code)])

    def image(self) -> Image.Image:
        return Image.fromarray(self.arr, "RGBA")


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

    def png(self, path: Path, img: Image.Image) -> None:
        # As in entity_sheet.main, different PNG compression with identical RGBA is current.
        if path.exists():
            with Image.open(path) as existing:
                if np.array_equal(np.asarray(existing.convert("RGBA")), np.asarray(img)):
                    return
        buf = io.BytesIO()
        img.save(buf, "PNG", optimize=True)
        self.write(path, buf.getvalue())


def paint_entities(out: Writer) -> None:
    ent_dir = ASSETS / "textures/entity"

    # 1. Larvikite Elemental + eyes (64x64)
    s = Sheet(64, 64)
    e = Sheet(64, 64)
    core_faces = s.box_uv(0, 0, 8, 8, 8, "schiller", 4501, (2, 3, 4))
    for fx, fy, fw, fh in core_faces.values():
        s.rect(fx + 2, fy + 2, fw - 4, fh - 4, "schiller", 4502, (4, 5), bevel_top=False)
        e.rect(fx + 1, fy + 1, fw - 2, fh - 2, "schiller", 4503, (3, 4, 5), bevel_top=False)
    plate_faces = s.box_uv(0, 16, 3, 12, 8, "larvikite", 4504, (2, 3, 4))
    for fname in ("left", "right"):
        fx, fy, fw, fh = plate_faces[fname]
        s.rect(fx + 3, fy + 3, 2, 6, "schiller", 4505, (2, 3, 4), bevel_top=False)
        e.rect(fx + 3, fy + 4, 2, 4, "schiller", 4506, (3, 4), bevel_top=False)
    # Dark lodestone jaws framing the same exposed crystal as the golem's heart.
    stone = (("larvikite", 0), ("larvikite", 5), ("schiller", 3), ("schiller", 5))
    for side in ("left", "right"):
        s.motif(plate_faces[side], ".11..11. 0..11..0 10.00.01 .10..01. ..0..0.. "
                ".20..02. .20..02. ..0..0.. .10..01. 10.00.01 0..11..0 .00..00.", *stone)
    for side in ("front", "back"):
        s.motif(plate_faces[side], "101 020 .3. .2. .0. 000 101 .2. .2. .0.", *stone)
    out.png(ent_dir / "larvikite_elemental.png", s.image())
    out.png(ent_dir / "larvikite_elemental_eyes.png", e.image())

    # 2. Larvikite Golem + eyes (64x64)
    s = Sheet(64, 64)
    e = Sheet(64, 64)
    head = s.box_uv(0, 0, 8, 8, 8, "larvikite", 4510, (2, 3, 4))
    hx, hy, _, _ = head["front"]
    s.rect(hx + 1, hy + 3, 6, 2, "larvikite", 4511, (0, 1), bevel_top=False)
    s.rect(hx + 2, hy + 3, 4, 1, "schiller", 4512, (4, 5), bevel_top=False)
    e.rect(hx + 1, hy + 3, 6, 1, "schiller", 4513, (4, 5), bevel_top=False)
    s.box_uv(32, 0, 9, 4, 6, "larvikite", 4514, (1, 2, 3))
    torso = s.box_uv(0, 16, 14, 13, 9, "larvikite", 4515, (2, 3, 4, 5))
    tx, ty, _, _ = torso["front"]
    s.rect(tx + 5, ty + 4, 4, 4, "schiller", 4516, (2, 3, 4))
    e.rect(tx + 6, ty + 5, 2, 2, "schiller", 4517, (4, 5), bevel_top=False)
    s.rect(tx + 2, ty + 1, 10, 1, "brass", 4518, (3, 4), bevel_top=False)
    for ax in (0, 22):
        arm = s.box_uv(ax, 38, 5, 19, 6, "larvikite", 4520 + ax, (2, 3, 4))
        af_x, af_y, _, _ = arm["front"]
        s.rect(af_x + 1, af_y + 9, 3, 1, "schiller", 4521 + ax, (2, 3), bevel_top=False)
    s.box_uv(44, 38, 5, 11, 5, "larvikite", 4525, (1, 2, 3, 4))
    s.motif(head["front"], "11.22.11 .10..01. 00000000 0......0 .000000. .102201. ..0110.. ...00...", *stone)
    s.motif(torso["front"], "11........11 0011.22.1100 ..01233210.. ..021..120.. "
            "1023....3201 .023....320. .1021..1201. ..01233210.. ...002200... .11..00..11. ...000000...", *stone)
    for side in ("left", "right"):
        s.motif(torso[side], "11.11.11 00000000 ...22... ..2002.. .10..01. 00.11.00 ..00.0..", *stone)
    out.png(ent_dir / "larvikite_golem.png", s.image())
    out.png(ent_dir / "larvikite_golem_eyes.png", e.image())

    # 3. Hoplite (64x64) + ThrownJavelin (64x32)
    s = Sheet(64, 64)
    head = s.box_uv(0, 0, 8, 8, 8, "bronze", 4530, (2, 3, 4))
    hx, hy, _, _ = head["front"]
    # Corinthian T-shaped face opening showing skeletal bone & dark eye sockets beneath
    s.rect(hx + 1, hy + 3, 6, 4, "bone", 4531, (2, 3, 4), bevel_top=False)
    s.rect(hx + 3, hy + 2, 2, 3, "bronze", 4532, (3, 4), bevel_top=False)  # nasal guard
    s.px(hx + 2, hy + 4, "obsidian", 0)
    s.px(hx + 5, hy + 4, "obsidian", 0)
    # Crimson horsehair crest on gilded spine
    crest = s.box_uv(32, 0, 2, 5, 11, "carmine", 4533, (2, 3, 4))
    for fname in ("left", "right", "front", "back"):
        cx, cy, cw, ch = crest[fname]
        s.rect(cx, cy + ch - 1, cw, 1, "gild", 4534, (3, 4), bevel_top=False)
    # Bronze muscled cuirass & white marble-linen pteruges kilt
    torso = s.box_uv(0, 16, 8, 12, 4, "bronze", 4535, (2, 3, 4))
    tx, ty, _, _ = torso["front"]
    s.rect(tx + 1, ty + 1, 6, 1, "gild", 4536, (3, 4), bevel_top=False)
    kilt = s.box_uv(24, 16, 9, 5, 5, "marble", 4537, (3, 4, 5))
    for fx, fy, fw, fh in kilt.values():
        s.rect(fx, fy, fw, 1, "gild", 4538, (2, 3, 4), bevel_top=False)
    # Skeletal bone arms & legs with bronze greaves
    s.box_uv(0, 32, 3, 12, 3, "bone", 4539, (2, 3, 4))
    s.box_uv(12, 32, 3, 12, 3, "bone", 4540, (2, 3, 4))
    for lx in (0, 12):
        leg = s.box_uv(lx, 47, 3, 12, 3, "bone", 4541 + lx, (2, 3, 4))
        for fname in ("front", "left", "right", "back"):
            fx, fy, fw, fh = leg[fname]
            s.rect(fx, fy + 5, fw, 7, "bronze", 4542 + lx, (2, 3, 4))
    # Round hoplon shield: veined white marble face rimmed in gilded bronze with lambda/meander boss
    shield = s.box_uv(28, 26, 2, 12, 12, "gild", 4545, (2, 3, 4))
    for fname in ("left", "right"):
        fx, fy, fw, fh = shield[fname]
        s.rect(fx + 1, fy + 1, fw - 2, fh - 2, "marble", 4546, (4, 5, 6))
        s.rect(fx + 4, fy + 4, 4, 4, "gild", 4547, (3, 4, 5))
    # Held javelin (1x18x1 at 58, 26)
    jav = s.box_uv(58, 26, 1, 18, 1, "oak", 4548, (3, 4))
    for fname in ("front", "back", "left", "right"):
        fx, fy, fw, _ = jav[fname]
        s.rect(fx, fy, fw, 4, "bronze", 4549, (3, 4, 5), bevel_top=False)
    bronze = (("bronze", 0), ("bronze", 2), ("gild", 4), ("bone", 4), ("obsidian", 0))
    s.motif(head["front"], "12222221 .11..11. 00022000 03321330 04421440 13300331 10333301 20.44.02", *bronze)
    s.motif(torso["front"], "00222200 21011012 1.2002.1 1..22..1 01100110 .10..01. .110011. 02222220 00122100", *bronze)
    for side in ("left", "right"):
        # A bronze lambda on the pale field. Keep the rim visible at a grazing angle.
        s.motif(shield[side], "...0000... ..0.22.0.. .0..11..0. 0..1221..0 0..2002..0 "
                "0.12..21.0 0.20..02.0 .120..021. ..0....0.. ...0000...", *bronze)
        s.motif(crest[side], ".0..0...0.. .10.10..10. .110110.110 00000000000 22222222222",
                ("carmine", 0), ("carmine", 2), ("gild", 4))
    out.png(ent_dir / "hoplite.png", s.image())

    j = Sheet(64, 32)
    j.box_uv(0, 0, 1, 1, 20, "oak", 4550, (3, 4, 5))
    j.box_uv(0, 4, 3, 1, 4, "bronze", 4551, (3, 4, 5))
    out.png(ent_dir / "thrown_javelin.png", j.image())

    # 4. Gorgon + eyes (64x64)
    s = Sheet(64, 64)
    e = Sheet(64, 64)
    head = s.box_uv(0, 0, 8, 8, 8, "marble", 4560, (3, 4, 5))
    hx, hy, _, _ = head["front"]
    s.rect(hx + 1, hy + 1, 6, 1, "gild", 4561, (3, 4), bevel_top=False)  # golden diadem
    for ex_off in (1, 5):
        s.rect(hx + ex_off, hy + 4, 2, 1, "beryl", 4562, (3, 4), bevel_top=False)
        e.rect(hx + ex_off, hy + 4, 2, 1, "beryl", 4563, (4, 5), bevel_top=False)
    # Writhing hair serpents: bronze-and-malachite scales with tiny beryl eyes at tip
    serp = s.box_uv(32, 0, 2, 6, 2, "malachite", 4564, (2, 3, 4))
    sf_x, sf_y, _, _ = serp["front"]
    s.px(sf_x, sf_y + 1, "gild", 4)
    e.px(sf_x, sf_y + 1, "beryl", 4)
    # Draped marble & gilded chiton torso
    torso = s.box_uv(0, 16, 8, 11, 4, "marble", 4565, (4, 5))
    tx, ty, _, _ = torso["front"]
    s.rect(tx + 1, ty + 2, 6, 8, "gild", 4566, (2, 3, 4))
    s.rect(tx + 2, ty + 3, 4, 7, "marble", 4567, (4, 5), bevel_top=False)
    s.box_uv(24, 16, 3, 11, 3, "marble", 4568, (3, 4, 5))
    s.box_uv(36, 16, 3, 11, 3, "marble", 4569, (3, 4, 5))
    # Scaled marble-and-verdigris serpent tail
    coils = s.box_uv(0, 31, 7, 10, 6, "verdigris", 4570, (1, 2, 3, 4))
    tip = s.box_uv(0, 47, 5, 4, 11, "verdigris", 4571, (1, 2, 3))
    jade = (("beryl", 0), ("malachite", 2), ("gild", 4), ("beryl", 5), ("marble", 1))
    s.motif(head["front"], "01122110 22233222 1..22..1 004..400 0..44..0 14....41 1..00..1 04.44.40", *jade)
    s.motif(torso["front"], "11....11 021..120 .022220. ..0330.. ..1221.. .12..21. 12.44.21 2.4..4.2 02222220 10033001", *jade)
    for side in ("left", "right"):
        s.motif(head[side], "11011101 22222222 1.011101 0..00111 0..21001 1.020111 1.201101 00.01110", *jade)
        s.motif(coils[side], ".1221. 012210 301103 130031 .1331. 001100 310013 130031", *jade)
        s.motif(tip[side], "..11...11.. .1331.1331. 11001110011 .0..00..0..", *jade)
    s.motif(coils["front"], "2211122 1222221 0123210 3012103 1301031 0133310 3011103 1300031 .13331. ..111..", *jade)
    out.png(ent_dir / "gorgon.png", s.image())
    out.png(ent_dir / "gorgon_eyes.png", e.image())


def loot_pool(item: str, lo: float, hi: float, looting: float = 0.5, chance: float | None = None,
              player_only: bool = False) -> dict:
    fns: list[dict] = [
        {"function": "minecraft:set_count", "add": False,
         "count": {"type": "minecraft:uniform", "min": lo, "max": hi}},
    ]
    if looting > 0:
        fns.append({
            "function": "minecraft:enchanted_count_increase",
            "enchantment": "minecraft:looting",
            "count": {"type": "minecraft:uniform", "min": 0.0, "max": looting},
        })
    conds = []
    if player_only:
        conds.append({"condition": "minecraft:killed_by_player"})
    if chance is not None:
        conds.append({"condition": "minecraft:random_chance", "chance": chance})
    pool: dict = {
        "rolls": 1,
        "bonus_rolls": 0,
        "entries": [{"type": "minecraft:item", "name": item, "functions": fns}],
    }
    if conds:
        pool["conditions"] = conds
    return pool


def bestiary_doc(mob_id: str, act: int, level: int, weaknesses: list[str], resistances: list[str]) -> dict:
    return {
        "entity": f"{NS}:{mob_id}",
        "kind": "monster",
        "act": act,
        "level": level,
        "habitat": [f"{NS}:{'larvikite_caves' if 'larvikite' in mob_id else 'marble_caves'}"],
        "drops": f"{NS}:entities/{mob_id}",
        "weaknesses": weaknesses,
        "resistances": resistances,
        "lore": f"{NS}.bestiary.{mob_id}.lore",
        "behaviour": f"{NS}.bestiary.{mob_id}.behaviour",
        "stages": [
            {"at": 1, "reveals": ["name", "sketch"]},
            {"at": 3, "reveals": ["habitat", "level", "health"]},
            {"at": 6, "reveals": ["drops"]},
            {"at": 10, "reveals": ["weaknesses", "resistances", "behaviour"]},
            {"at": 15, "reveals": ["lore"]},
        ],
    }


def write_mob_data(out: Writer) -> None:
    mobs = ("larvikite_elemental", "larvikite_golem", "hoplite", "gorgon")
    for m in mobs:
        out.json(ASSETS / f"models/item/{m}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})

    # Loot tables (pack-legal drops, zero vanilla gear!)
    out.json(DATA / "loot_table/entities/larvikite_elemental.json", {
        "type": "minecraft:entity",
        "random_sequence": f"{NS}:entities/larvikite_elemental",
        "pools": [
            loot_pool(f"{NS}:cobbled_larvikite", 1, 3),
            loot_pool(f"{NS}:larvikite_core", 1, 1, chance=0.45, player_only=True),
        ],
    })
    out.json(DATA / "loot_table/entities/larvikite_golem.json", {
        "type": "minecraft:entity",
        "random_sequence": f"{NS}:entities/larvikite_golem",
        "pools": [
            loot_pool(f"{NS}:larvikite", 2, 4),
            loot_pool(f"{NS}:larvikite_core", 1, 2, player_only=True),
            loot_pool("exile_core:geode_nodule", 1, 1, looting=0.0, chance=0.35, player_only=True),
        ],
    })
    out.json(DATA / "loot_table/entities/hoplite.json", {
        "type": "minecraft:entity",
        "random_sequence": f"{NS}:entities/hoplite",
        "pools": [
            loot_pool("minecraft:bone", 1, 2),
            loot_pool(f"{NS}:marble", 1, 2, chance=0.5),
            loot_pool(f"{NS}:hoplite_spearhead", 1, 1, chance=0.4, player_only=True),
        ],
    })
    out.json(DATA / "loot_table/entities/gorgon.json", {
        "type": "minecraft:entity",
        "random_sequence": f"{NS}:entities/gorgon",
        "pools": [
            loot_pool(f"{NS}:polished_marble", 1, 3),
            loot_pool(f"{NS}:gorgon_eye", 1, 1, chance=0.65, player_only=True),
        ],
    })

    # Bestiary entries
    out.json(DATA / "exile/bestiary/larvikite_elemental.json",
             bestiary_doc("larvikite_elemental", 2, 160, ["blunt"], ["piercing", "fall"]))
    out.json(DATA / "exile/bestiary/larvikite_golem.json",
             bestiary_doc("larvikite_golem", 3, 210, ["blunt"], ["slashing", "piercing"]))
    out.json(DATA / "exile/bestiary/hoplite.json",
             bestiary_doc("hoplite", 2, 165, ["blunt"], ["piercing"]))
    out.json(DATA / "exile/bestiary/gorgon.json",
             bestiary_doc("gorgon", 3, 225, ["slashing"], ["poison"]))

    # Entity tags (undead Hoplite, fall-damage immune Elemental)
    for tag_rel, entries in (
        ("minecraft/tags/entity_type/fall_damage_immune.json", [f"{NS}:larvikite_elemental"]),
        ("minecraft/tags/entity_type/undead.json", [f"{NS}:hoplite"]),
    ):
        p = RES / "data" / tag_rel
        doc = json.loads(p.read_text()) if p.exists() else {"replace": False, "values": []}
        vals = list(doc["values"])
        for e in entries:
            if e not in vals:
                vals.append(e)
        out.json(p, {"replace": doc.get("replace", False), "values": vals})

    # Merge English lang entries
    lang_path = ASSETS / "lang/en_us.json"
    lang = json.loads(lang_path.read_text(encoding="utf-8"))
    entries = {
        f"entity.{NS}.cavern_seat": "Stone Seat",
        f"entity.{NS}.thrown_javelin": "Thrown Javelin",
        f"entity.{NS}.larvikite_elemental": "Larvikite Elemental",
        f"entity.{NS}.larvikite_golem": "Larvikite Golem",
        f"entity.{NS}.hoplite": "Hoplite",
        f"entity.{NS}.gorgon": "Gorgon",
        f"item.{NS}.larvikite_elemental_spawn_egg": "Larvikite Elemental Spawn Egg",
        f"item.{NS}.larvikite_golem_spawn_egg": "Larvikite Golem Spawn Egg",
        f"item.{NS}.hoplite_spawn_egg": "Hoplite Spawn Egg",
        f"item.{NS}.gorgon_spawn_egg": "Gorgon Spawn Egg",
        f"{NS}.bestiary.larvikite_elemental.behaviour": "Drifts over cavern ledges with four orbiting plates; when battered it clamps shut into an armoured shell that turns arrows aside until a pickaxe cracks it open.",
        f"{NS}.bestiary.larvikite_elemental.lore": "Where blue-pearl feldspar cools slowly in deep plutons, stray Resonance catches along its cleavage planes and lifts whole slabs around a shimmering core.",
        f"{NS}.bestiary.larvikite_golem.behaviour": "Crosses its massive stone forearms across its chest to shrug off frontal blows; circle behind its guard or bait its two-handed slam.",
        f"{NS}.bestiary.larvikite_golem.lore": "Carved or self-assembled from monolithic larvikite blocks, these sentinels stand watch beside the stepped schiller shrines of the deep caverns.",
        f"{NS}.bestiary.hoplite.behaviour": "Plants his feet to hurl bronze-tipped javelins at range, then locks his round marble hoplon across his chest to deflect arrows while closing.",
        f"{NS}.bestiary.hoplite.lore": "Long-dead garrison spearmen of the buried marble colonnades, still keeping drill among fallen fluted drums and shattered amphorae.",
        f"{NS}.bestiary.gorgon.behaviour": "Rears up with a serpentine hiss before releasing her petrifying glare; turn your eyes away or step behind a column before the glint fires, lest you turn to brittle stone.",
        f"{NS}.bestiary.gorgon.lore": "Crowned with living bronze-scaled vipers, the Gorgon haunts the quietest marble galleries, surrounded by intruders who met her gaze and shattered where they stood.",
    }
    changed = False
    for k, v in entries.items():
        if lang.get(k) != v:
            lang[k] = v
            changed = True
    if changed:
        out.json(lang_path, lang)


def build(check: bool, skins: bool = False) -> int:
    out = Writer(check)
    paint_entities(out)
    if not skins:
        write_mob_data(out)
    if check and out.stale:
        print("stale:\n  " + "\n  ".join(out.stale))
        return 1
    print("ok" if check else "wrote cavern mob textures" + ("" if skins else ", loot & bestiary"))
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--skins", action="store_true", help="only process entity sheets")
    args = ap.parse_args()
    return build(args.check, args.skins)


if __name__ == "__main__":
    raise SystemExit(main())
