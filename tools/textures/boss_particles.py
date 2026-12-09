#!/usr/bin/env python3
"""A boss's own particles (Ian, 2026-12-03: "particle effects should be bespoke for bosses too").

Each boss with a set has ``assets/exile_frontier/boss_particles/<boss>.json`` (what each particle does: frames,
life, size, colour and alpha over life, gravity, drag, spin, glow; which of the boss's models throw the set; which
vanilla stand-in each replaced) and, beside its drafts, ``boss_drafts/<boss>.particles.txt``: the sprites, pixeled by
hand from ``palette.json`` ramps, 8 px a frame as vanilla's are. In game each particle is
``exile_frontier:<boss>/<name>``, for effects files and a server's ``sendParticles`` alike.

    python3 tools/textures/boss_particles.py draw [BOSS ...]     write the sprites and particle descriptions
    python3 tools/textures/boss_particles.py check               sets whole and sound; vanilla particles still thrown
    python3 tools/textures/boss_particles.py preview OUT.png [BOSS ...]   every frame, large, on dark and light
    python3 tools/textures/boss_particles.py swap BOSS [--files F ...]    a set's stand-ins to its own particles

``swap`` rewrites the ``particle`` of every entry in the set's models' effects files, and the ``effect`` of the baked
keyframes in their animation files, by the set's ``replaces`` (a whole argument first, then the bare id), so nothing
needs a re-bake; ``--files`` names other files to rewrite instead (a copy of the committed text, say).
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "mods/exile-frontier/src/main/resources/assets/exile_frontier"
SETS = ASSETS / "boss_particles"
DRAFTS = ROOT / "tools/textures/boss_drafts"
PALETTE = json.loads((ROOT / "tools/textures/palette.json").read_text())["ramps"]
NAMESPACE = "exile_frontier"

FIELDS = {"_doc", "replaces", "frames", "pick", "life", "size", "scale", "alpha", "tint", "gravity", "friction",
          "jitter", "pop", "spin", "glow", "collide", "flat", "far"}
"""What a particle may say (boss/fx/ParticleLook reads the same)."""
PICKS = {"age", "random", "flicker"}
JSON_STRING = r'"((?:[^"\\]|\\.)*)"'


def sets() -> dict[str, dict]:
    """Every boss's particle set, by boss."""
    return {p.stem: json.loads(p.read_text()) for p in sorted(SETS.glob("*.json"))}


def sprites(boss: str) -> dict[str, list[list[str]]]:
    """The hand-pixeled frames of a boss's sprite sheet, as rows of #rrggbb or None, by particle, in order."""
    legend: dict[str, str] = {}
    frames: dict[str, dict[int, list[str]]] = {}
    current: list[str] | None = None
    for n, line in enumerate((DRAFTS / f"{boss}.particles.txt").read_text().splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        if m := re.fullmatch(r"== (\w+) (\d+)", line.strip()):
            current = frames.setdefault(m[1], {}).setdefault(int(m[2]), [])
        elif current is None and (m := re.fullmatch(r"(\S) (\w+) (\d+)", line.strip())):
            ramp = PALETTE.get(m[2]) or sys.exit(f"{boss}.particles.txt:{n}: no ramp {m[2]!r} in palette.json")
            legend[m[1]] = "#" + ramp[int(m[3])]
        elif current is not None:
            if unknown := set(line.strip()) - set(legend) - {"."}:
                sys.exit(f"{boss}.particles.txt:{n}: not in the legend: {''.join(sorted(unknown))}")
            current.append(line.strip())
        else:
            sys.exit(f"{boss}.particles.txt:{n}: neither a legend line nor in a frame")
    out = {}
    for name, by in frames.items():
        if sorted(by) != list(range(len(by))):
            sys.exit(f"{boss}: {name}'s frames are not numbered 0 to {len(by) - 1}")
        out[name] = [[[None if c == "." else legend[c] for c in row] for row in by[i]] for i in range(len(by))]
        for i, rows in enumerate(out[name]):
            if len(rows) != len(rows[0]) or any(len(r) != len(rows[0]) for r in rows) or len(rows) not in (8, 16):
                sys.exit(f"{boss}: {name} {i} is not 8 or 16 px square")
    return out


def image(rows: list[list[str | None]]) -> Image.Image:
    img = Image.new("RGBA", (len(rows[0]), len(rows)), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c:
                img.putpixel((x, y), tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    return img


def draw(bosses: list[str]) -> None:
    for boss in bosses:
        spec = sets()[boss]["particles"]
        sheet = sprites(boss)
        if missing := set(spec) ^ set(sheet):
            sys.exit(f"{boss}: particles and sprites disagree on {sorted(missing)}")
        for name, frames in sheet.items():
            if len(frames) != spec[name]["frames"]:
                sys.exit(f"{boss}: {name} says {spec[name]['frames']} frames, the sheet has {len(frames)}")
            out = ASSETS / "textures/particle" / boss
            out.mkdir(parents=True, exist_ok=True)
            for i, rows in enumerate(frames):
                image(rows).save(out / f"{name}_{i}.png")
            desc = ASSETS / "particles" / boss / f"{name}.json"
            desc.parent.mkdir(parents=True, exist_ok=True)
            textures = [f"{NAMESPACE}:{boss}/{name}_{i}" for i in range(len(frames))]
            desc.write_text(json.dumps({"textures": textures}, indent=2) + "\n")
        print(f"{boss}: {len(sheet)} particles, {sum(len(f) for f in sheet.values())} frames")


def problems(boss: str, spec: dict) -> list[str]:
    """What is wrong with one set: fields, ranges, sprites and descriptions on disk."""
    out = []
    for name, p in spec["particles"].items():
        where = f"{boss}/{name}"
        if not re.fullmatch(r"[a-z0-9_]+", name):
            out.append(f"{where}: a particle's name is lower case letters, digits and _")
        if unknown := set(p) - FIELDS:
            out.append(f"{where}: unknown fields {sorted(unknown)}")
        if p.get("pick", "age") not in PICKS:
            out.append(f"{where}: pick is one of {sorted(PICKS)}")
        for pair in ("life", "size"):
            v = p.get(pair)
            if not (isinstance(v, list) and len(v) == 2 and 0 < v[0] <= v[1]):
                out.append(f"{where}: {pair} is [least, most], above 0")
        for tint in p.get("tint", []):
            if not re.fullmatch(r"[0-9a-f]{6}", tint):
                out.append(f"{where}: tint stops are rrggbb")
        for i in range(p.get("frames", 0)):
            if not (ASSETS / "textures/particle" / boss / f"{name}_{i}.png").exists():
                out.append(f"{where}: no sprite {name}_{i}.png (boss_particles.py draw {boss})")
        if not (ASSETS / "particles" / boss / f"{name}.json").exists():
            out.append(f"{where}: no particle description (boss_particles.py draw {boss})")
    return out


def vanilla(model: str) -> dict[str, int]:
    """The vanilla particles a model's effects file still throws, with how many entries throw each."""
    path = DRAFTS / f"{model}.effects.json"
    counts: dict[str, int] = {}
    if path.exists():
        for raw in re.findall(r'"particle":\s*' + JSON_STRING, path.read_text()):
            pid = json.loads(f'"{raw}"')
            if pid.startswith("minecraft:"):
                counts[pid] = counts.get(pid, 0) + 1
    return counts


def baked(model: str) -> dict[str, int]:
    """The vanilla particles a model's baked clips still throw (a bake from an older effects file), by count."""
    path = ASSETS / "animations/entity" / f"{model}.animation.json"
    counts: dict[str, int] = {}
    if path.exists():
        for clip in json.loads(path.read_text()).get("animations", {}).values():
            for keys in (clip.get("particle_effects") or {}).values():
                for key in keys if isinstance(keys, list) else [keys]:
                    if (pid := key.get("effect", "")).startswith("minecraft:"):
                        counts[pid] = counts.get(pid, 0) + 1
    return counts


def check() -> int:
    errors = []
    covered = set()
    for boss, spec in sets().items():
        errors += problems(boss, spec)
        covered.update(spec.get("models", []))
        for model in spec.get("models", []):
            if left := vanilla(model):
                errors.append(f"{boss}: {model} still throws {', '.join(f'{n}× {k}' for k, n in left.items())}"
                              f" (boss_particles.py swap {boss}, or add a particle that replaces it)")
            if left := baked(model):
                errors.append(f"{boss}: {model}'s baked clips still throw {sum(left.values())} vanilla keys"
                              f" ({', '.join(sorted(left))}; boss_particles.py swap {boss} after a bake)")
    for e in errors:
        print("error:", e)
    todo = {p.name.removesuffix(".effects.json"): vanilla(p.name.removesuffix(".effects.json"))
            for p in sorted(DRAFTS.glob("*.effects.json"))}
    todo = {m: v for m, v in todo.items() if m not in covered and v}
    if todo:
        print(f"{len(todo)} models with no particle set yet, still on vanilla's:")
        for m, v in todo.items():
            print(f"  {m}: {sum(v.values())} entries ({', '.join(sorted(k.removeprefix('minecraft:') for k in v))})")
    print(f"{len(sets())} boss particle sets, {'all sound' if not errors else f'{len(errors)} problems'}")
    return 1 if errors else 0


def swap_text(text: str, field: str, table: dict[str, str]) -> tuple[str, int]:
    """text with every "field": "<particle>" a stand-in replaced by its own particle, and how many were."""
    done = 0

    def one(m: re.Match) -> str:
        nonlocal done
        pid = json.loads(f'"{m[1]}"')
        new = table.get(pid) or table.get(pid.split("{", 1)[0])
        if not new:
            return m[0]
        done += 1
        return f'"{field}": {json.dumps(new)}'
    return re.sub(rf'"{field}":\s*' + JSON_STRING, one, text), done


def swap(boss: str, files: list[Path]) -> None:
    spec = sets()[boss]
    table = {old: f"{NAMESPACE}:{boss}/{name}" for name, p in spec["particles"].items() for old in p.get("replaces", [])}
    if not files:
        for model in spec.get("models", []):
            files += [DRAFTS / f"{model}.effects.json", ASSETS / "animations/entity" / f"{model}.animation.json"]
    for path in files:
        if not path.exists():
            continue
        text = path.read_text()
        field = "particle" if path.name.endswith(".effects.json") else "effect"
        new, n = swap_text(text, field, table)
        if n:
            path.write_text(new)
        print(f"{path.relative_to(ROOT) if path.is_relative_to(ROOT) else path}: {n} swapped")


def preview(out: Path, bosses: list[str]) -> None:
    """Every frame of each set at 12x, on the dark and the light, a row a particle."""
    rows = [(boss, name, frames) for boss in bosses for name, frames in sprites(boss).items()]
    z, pad, label = 12, 8, 210
    most = max(len(f) for *_, f in rows)
    px = max(len(f[0]) for *_, frames in rows for f in frames)
    width = label + 2 * (most * (px * z + pad) + pad * 2)
    height = sum(len(frames[0]) * z + pad for *_, frames in rows) + pad
    sheet = Image.new("RGBA", (width, height), (24, 22, 28, 255))
    g = ImageDraw.Draw(sheet)
    y = pad
    for boss, name, frames in rows:
        g.text((pad, y + 4 * z - 6), f"{boss}/{name}", fill=(230, 226, 214, 255))
        for col, bg in enumerate(((24, 22, 28, 255), (186, 196, 206, 255))):
            x = label + col * (most * (px * z + pad) + pad * 2)
            for rows_ in frames:
                tile = image(rows_)
                g.rectangle((x, y, x + tile.width * z - 1, y + tile.height * z - 1), fill=bg)
                big = tile.resize((tile.width * z, tile.height * z), Image.NEAREST)
                sheet.alpha_composite(big, (x, y))
                x += tile.width * z + pad
        y += len(frames[0]) * z + pad
    sheet.save(out)
    print(f"wrote {out}")


def main(argv: list[str]) -> int:
    if not argv or argv[0] not in {"draw", "check", "preview", "swap"}:
        print(__doc__)
        return 2
    cmd, rest = argv[0], argv[1:]
    if cmd == "draw":
        draw(rest or [b for b in sets() if (DRAFTS / f"{b}.particles.txt").exists()])
    elif cmd == "check":
        return check()
    elif cmd == "preview":
        preview(Path(rest[0]), rest[1:] or [b for b in sets() if (DRAFTS / f"{b}.particles.txt").exists()])
    else:
        files = [Path(f).resolve() for f in rest[rest.index("--files") + 1:]] if "--files" in rest else []
        swap(rest[0], files)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
