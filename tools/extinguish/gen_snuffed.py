#!/usr/bin/env python3
"""Generate Exile Compat's flame-out data: every burning block in the pack, and a snuffed twin for each that has no
unlit state of its own.

    python3 tools/extinguish/gen_snuffed.py [PACK_RUN] [--sheet DIR]

Reads every client jar in PACK_RUN (default: pack-run, what pack/tools/boot-test.sh installs) and Minecraft's client
jar. Writes into mods/exile-compat/src/main/resources (see README.md here for what each output is). --sheet writes
before/after contact sheets of every charred texture for review; overrides.json corrects what the colour rules get wrong.

A burning block is chosen by name (torch, candle, lantern, brazier...) minus what glows without fire (overrides.json
`not_burning` patterns). Then, for each:
- its blockstate keys on a lit-like property (`lit`, Twilight's `lighting`): it only joins the `burns` tag, and the
  game turns that property off;
- a carved twin exists (`X_jack_o_lantern` -> `X_carved_pumpkin`): a swap;
- otherwise a snuffed twin `exile_compat:snuffed/<ns>/<path>`: the source's blockstate, with each model re-textured
  where a texture shows a flame (char.py). The game still decides at start-up: a source that turns out to have a
  lit-like property, or a block entity, gets no twin (Snuffed.java), so over-generating here is harmless.
Blocks the Aether and Enhanced Extinguishing already handle (vanilla torch, wall torch, lantern, candles, campfire,
jack o'lantern) are left to them.
"""
from __future__ import annotations

import copy
import glob
import json
import os
import re
import sys
from collections import defaultdict

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from assets import Assets, map_models, rid, state_models  # noqa: E402
from char import sheet, snuff  # noqa: E402

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "model-preview"))
from coplanar import separate  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-compat/src/main/resources")
HERE = os.path.dirname(os.path.abspath(__file__))
MOD = "exile_compat"

BURNING = re.compile(r"torch|candle|campfire|brazier|sconce|jack_o_lantern|beet_o_lantern|fire_?pit|fire_?bowl|"
                     r"lantern|chandelier|oil_lamp|gas_lamp|paper_lamp|tiki")
LIT_KEYS = ("lit", "lighting")
HANDLED = {"minecraft:torch", "minecraft:wall_torch", "minecraft:lantern", "minecraft:jack_o_lantern",
           "minecraft:campfire", "minecraft:candle"} | {f"minecraft:{c}_candle" for c in (
    "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split())}
MINEABLE = ("mineable/pickaxe", "mineable/axe", "mineable/shovel", "mineable/hoe", "wall_post_override")


def load_overrides() -> dict:
    with open(os.path.join(HERE, "overrides.json")) as f:
        return json.load(f)


def state_keys(state: dict) -> set[str]:
    keys: set[str] = set()
    for k in (state.get("variants") or {}):
        keys |= {p.split("=")[0] for p in k.split(",") if "=" in p}
    for part in state.get("multipart") or []:
        when = part.get("when") if isinstance(part, dict) else None
        for clause in ([when] if isinstance(when, dict) else []) + list((when or {}).get("OR", []) if isinstance(when, dict) else []):
            if isinstance(clause, dict):
                keys |= {k for k in clause if k != "OR"}
    return keys


class Generator:
    def __init__(self, assets: Assets, ov: dict):
        self.a = assets
        self.ov = ov
        self.not_burning = re.compile("|".join(ov["not_burning"]))
        self.tex_users: dict[str, set[str]] = defaultdict(set)
        self.models_of: dict[str, list[str]] = {}

    # -- discovery --------------------------------------------------------------------------------------------------
    def all_blocks(self) -> list[str]:
        return sorted(f"{ns}:{p}" for ns in self.a.namespaces() for p in self.a.blockstates(ns))

    def is_burning(self, block: str) -> bool:
        if block in self.ov["include"]:
            return True
        if block in self.ov["exclude"] or block in HANDLED or block.startswith(("exile", "aether")):
            return False
        path = block.split(":", 1)[1]
        return bool(BURNING.search(path)) and not self.not_burning.search(path)

    def index_textures(self, blocks: list[str]) -> None:
        """Which blocks use each texture, so a texture shared with anything that does not burn is never charred."""
        for b in blocks:
            st = self.a.blockstate(b)
            models = state_models(st) if st else []
            self.models_of[b] = models
            for m in models:
                for t in self.a.resolved_textures(m).values():
                    if not t.startswith("#"):
                        self.tex_users[self.norm(t)].add(b)

    @staticmethod
    def norm(tex: str) -> str:
        ns, path = rid(tex)
        return f"{ns}:{path}"

    def swap_for(self, block: str) -> str | None:
        if block in self.ov["swaps"]:
            return self.ov["swaps"][block]
        ns, path = block.split(":", 1)
        for pat, rep in (("_jack_o_lantern", "_carved_pumpkin"), ("beet_o_lantern", "carved_beetroot")):
            if path.endswith(pat):
                cand = f"{ns}:{path[: -len(pat)]}{rep}" if pat.startswith("_") else f"{ns}:{rep}"
                if self.a.blockstate(cand):
                    return cand
        return None

    # -- twins ------------------------------------------------------------------------------------------------------
    def twin_id(self, block: str) -> str:
        ns, path = block.split(":", 1)
        return f"snuffed/{ns}/{path}"

    def charred_texture(self, tex: str, burning: set[str], made: dict, review: list) -> str | None:
        """The snuffed texture's id for `tex`, writing it once; None when the texture is left as it is."""
        key = self.norm(tex)
        if key in made:
            return made[key]
        made[key] = None
        mode = next((m for pat, m in self.ov["textures"].items() if re.fullmatch(pat, key)), "auto")
        if mode == "skip" or not self.tex_users[key] <= burning:
            return None
        img = self.a.texture(key)
        if img is None:
            return None
        out, n = snuff(img, None if mode == "auto" else mode)
        if not n:
            return None
        ns, path = rid(key)
        new = f"{MOD}:block/snuffed/{ns}/{path.removeprefix('block/')}"
        dst = os.path.join(OUT, "assets", MOD, "textures", new.split(":", 1)[1] + ".png")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        out.save(dst)
        meta = self.a.texture_meta(key)
        if meta:
            with open(dst + ".mcmeta", "wb") as f:
                f.write(meta)
        review.append((key, img, out))
        made[key] = new
        return new

    def twin_model(self, model: str, burning: set[str], made: dict, review: list) -> str:
        """A child model of `model` with flame textures swapped for charred ones (or `model` itself if none change)."""
        if self.a.has_loader(model):
            return model
        overrides = {}
        for var, tex in self.a.resolved_textures(model).items():
            if tex.startswith("#"):
                continue
            new = self.charred_texture(tex, burning, made, review)
            if new:
                overrides[var] = new
        if not overrides:
            return model
        ns, path = rid(model)
        child = f"{MOD}:block/snuffed/{ns}/{path.removeprefix('block/')}"
        dst = os.path.join(OUT, "assets", MOD, "models", child.split(":", 1)[1] + ".json")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        with open(dst, "w") as f:
            json.dump({"parent": f"{ns}:{path}", "textures": overrides, **self.separated(model)}, f, indent=2)
        return child

    def separated(self, model: str) -> dict:
        """The parent's elements with z-fighting faces separated (tools/model-preview/coplanar.py), when any fight."""
        seen, ref = set(), model
        while ref and ref not in seen:
            seen.add(ref)
            data = self.a.model(ref) or {}
            if isinstance(data.get("elements"), list):
                els = copy.deepcopy(data["elements"])
                return {"elements": els} if separate(els) else {}
            ref = data.get("parent")
        return {}

    def write_twin(self, block: str, burning: set[str], made: dict, review: list) -> None:
        st = self.a.blockstate(block)
        rename = {m: self.twin_model(m, burning, made, review) for m in state_models(st)}
        dst = os.path.join(OUT, "assets", MOD, "blockstates", self.twin_id(block) + ".json")
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        with open(dst, "w") as f:
            json.dump(map_models(st, rename), f, indent=2)

    # -- tags -------------------------------------------------------------------------------------------------------
    def mineable(self, sources: dict[str, str]) -> dict[str, list[str]]:
        """Copy the sources' mining-tool tags (and wall_post_override) onto their twins."""
        out: dict[str, list[str]] = defaultdict(list)
        for tag in MINEABLE:
            members: set[str] = set()
            for z in {id(z): z for z in self.a._where.values()}.values():
                for n in z.namelist():
                    if n.startswith("data/minecraft/tags/block/") and n.endswith(f"{tag}.json") and \
                            n == f"data/minecraft/tags/block/{tag}.json":
                        try:
                            vals = json.loads(z.read(n)).get("values", [])
                        except (json.JSONDecodeError, UnicodeDecodeError):
                            continue
                        members |= {v if isinstance(v, str) else v.get("id", "") for v in vals}
            for src, twin in sources.items():
                if src in members:
                    out[tag].append(twin)
        return out


def write_json(rel: str, data: object) -> None:
    dst = os.path.join(OUT, rel)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    with open(dst, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def write_load_order(namespaces: list[str]) -> None:
    """Optional, ordering=AFTER dependencies on every twin source's mod, between the markers in the mods.toml template."""
    path = os.path.join(ROOT, "mods/exile-compat/src/main/templates/META-INF/neoforge.mods.toml")
    with open(path) as f:
        text = f.read()
    begin = text.index("# BEGIN snuffed sources")
    begin = text.index("\n", text.index("copies their states.", begin)) + 1
    end = text.index("# END snuffed sources")
    deps = "".join(f'[[dependencies.${{mod_id}}]]\n    modId="{ns}"\n    type="optional"\n    versionRange="[0,)"\n'
                   f'    ordering="AFTER"\n    side="BOTH"\n' for ns in namespaces)
    with open(path, "w") as f:
        f.write(text[:begin] + deps + text[end:])


def optional(ids: list[str]) -> list[dict]:
    return [{"id": i, "required": False} for i in sorted(ids)]


def main() -> None:
    argv = sys.argv[1:]
    sheet_dir = None
    if "--sheet" in argv:
        i = argv.index("--sheet")
        sheet_dir = argv[i + 1]
        del argv[i:i + 2]
    run = argv[0] if argv else os.path.join(ROOT, "pack-run")
    jars = sorted(glob.glob(os.path.join(run, "client/mods/*.jar")))
    jars.append(os.path.expanduser("~/Library/Application Support/minecraft/versions/1.21.1/1.21.1.jar"))
    a = Assets(jars)
    g = Generator(a, load_overrides())

    blocks = g.all_blocks()
    g.index_textures(blocks)
    burning = {b for b in blocks if g.is_burning(b)}
    for sub in ("assets/exile_compat/blockstates/snuffed", "assets/exile_compat/models/block/snuffed",
                "assets/exile_compat/textures/block/snuffed"):
        os.system(f"rm -rf '{os.path.join(OUT, sub)}'")

    lit_like, swaps, twins = [], {}, []
    for b in sorted(burning):
        st = a.blockstate(b)
        if not st:
            continue
        if state_keys(st) & set(LIT_KEYS):
            lit_like.append(b)
        elif (s := g.swap_for(b)):
            swaps[b] = s
        else:
            twins.append(b)

    made: dict[str, str | None] = {}
    review: list = []
    for b in twins:
        g.write_twin(b, burning, made, review)

    sources = {b: f"{MOD}:{g.twin_id(b)}" for b in twins}
    write_json(f"data/{MOD}/extinguish/snuffed.json", {
        "_generated": "tools/extinguish/gen_snuffed.py; do not edit by hand",
        "off": {"lit": "false", "lighting": "none"},
        "swaps": dict(sorted(swaps.items())),
        "twins": twins,
    })
    write_json(f"data/{MOD}/tags/block/burns.json", {"values": optional(lit_like + list(swaps) + twins)})
    for tag, members in g.mineable(sources).items():
        write_json(f"data/minecraft/tags/block/{tag}.json", {"values": optional(members)})
    namespaces = sorted({b.split(":")[0] for b in twins} - {"minecraft"})
    write_load_order(namespaces)

    print(f"burning {len(burning)}: lit-like {len(lit_like)}, swaps {len(swaps)}, twins {len(twins)}, "
          f"charred textures {sum(1 for v in made.values() if v)}; twin namespaces {', '.join(namespaces)}")
    if sheet_dir:
        os.makedirs(sheet_dir, exist_ok=True)
        for i in range(0, len(review), 36):
            sheet(review[i:i + 36]).save(os.path.join(sheet_dir, f"snuffed-{i // 36:02d}.png"))
        with open(os.path.join(sheet_dir, "snuffed-index.txt"), "w") as f:
            for i, (k, _, _) in enumerate(review):
                f.write(f"{i // 36:02d} #{i % 36:02d} {k}\n")


if __name__ == "__main__":
    main()
