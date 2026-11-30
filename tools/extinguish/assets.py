"""Read block assets across every jar in the pack: blockstates, models (with parents) and textures.

`Assets(jars)` indexes `assets/<ns>/...` entries of each jar (first jar wins, as resource packs stack the other way but
mods never ship the same path twice in practice). Used by gen_snuffed.py; nothing here is specific to extinguishing.
"""
from __future__ import annotations

import io
import json
import re
import zipfile
from dataclasses import dataclass, field
from typing import Iterator

from PIL import Image

ASSET = re.compile(r"assets/([^/]+)/(.+)$")


def rid(ref: str, default_ns: str = "minecraft") -> tuple[str, str]:
    """Split a resource id `ns:path` (namespace defaults to minecraft)."""
    ns, _, path = ref.rpartition(":")
    return (ns or default_ns), path


@dataclass
class Assets:
    jars: list[str]
    _where: dict[str, zipfile.ZipFile] = field(default_factory=dict)

    def __post_init__(self) -> None:
        for j in self.jars:
            try:
                z = zipfile.ZipFile(j)
            except (zipfile.BadZipFile, FileNotFoundError, IsADirectoryError):
                continue
            for n in z.namelist():
                if n.startswith("assets/") and n not in self._where:
                    self._where[n] = z

    def has(self, path: str) -> bool:
        return path in self._where

    def read(self, path: str) -> bytes | None:
        z = self._where.get(path)
        return z.read(path) if z else None

    def json(self, path: str) -> dict | None:
        raw = self.read(path)
        if raw is None:
            return None
        try:
            return json.loads(raw.decode("utf-8", "replace"))
        except json.JSONDecodeError:
            # a few mods ship lenient JSON (trailing commas, tabs); strip trailing commas and retry
            text = re.sub(r",(\s*[}\]])", r"\1", raw.decode("utf-8", "replace"))
            try:
                return json.loads(text)
            except json.JSONDecodeError:
                return None

    def blockstates(self, ns: str) -> Iterator[str]:
        prefix = f"assets/{ns}/blockstates/"
        for n in self._where:
            if n.startswith(prefix) and n.endswith(".json"):
                yield n[len(prefix):-5]

    def namespaces(self) -> set[str]:
        return {m.group(1) for n in self._where if (m := ASSET.match(n))}

    def blockstate(self, block: str) -> dict | None:
        ns, path = rid(block)
        return self.json(f"assets/{ns}/blockstates/{path}.json")

    def model(self, ref: str) -> dict | None:
        ns, path = rid(ref)
        return self.json(f"assets/{ns}/models/{path}.json")

    def texture(self, ref: str) -> Image.Image | None:
        ns, path = rid(ref)
        raw = self.read(f"assets/{ns}/textures/{path}.png")
        if raw is None:
            return None
        try:
            return Image.open(io.BytesIO(raw)).convert("RGBA")
        except OSError:
            return None

    def texture_meta(self, ref: str) -> bytes | None:
        ns, path = rid(ref)
        return self.read(f"assets/{ns}/textures/{path}.png.mcmeta")

    def resolved_textures(self, ref: str, depth: int = 0) -> dict[str, str]:
        """A model's texture variables after walking its parents; `#var` references resolved where possible."""
        m = self.model(ref)
        if not m or depth > 16:
            return {}
        merged = dict(self.resolved_textures(m["parent"], depth + 1)) if isinstance(m.get("parent"), str) else {}
        merged.update({k: v for k, v in (m.get("textures") or {}).items() if isinstance(v, str)})
        for _ in range(8):
            changed = False
            for k, v in merged.items():
                if v.startswith("#") and v[1:] in merged and not merged[v[1:]].startswith("#"):
                    merged[k] = merged[v[1:]]
                    changed = True
            if not changed:
                break
        return merged

    def has_loader(self, ref: str, depth: int = 0) -> bool:
        """True when the model (or a parent) uses a custom loader we cannot re-texture by overriding variables."""
        m = self.model(ref)
        if not m or depth > 16:
            return False
        if "loader" in m:
            return True
        return isinstance(m.get("parent"), str) and self.has_loader(m["parent"], depth + 1)


def state_models(state: dict) -> list[str]:
    """Every model id a blockstate file references (variants and multipart)."""
    out: list[str] = []

    def take(entry: object) -> None:
        for e in entry if isinstance(entry, list) else [entry]:
            if isinstance(e, dict) and isinstance(e.get("model"), str):
                out.append(e["model"])

    for v in (state.get("variants") or {}).values():
        take(v)
    for part in state.get("multipart") or []:
        if isinstance(part, dict):
            take(part.get("apply"))
    return list(dict.fromkeys(out))


def map_models(state: dict, rename: dict[str, str]) -> dict:
    """A copy of a blockstate file with model ids replaced per `rename` (ids not in it are kept)."""
    def fix(entry: object) -> object:
        if isinstance(entry, list):
            return [fix(e) for e in entry]
        if isinstance(entry, dict) and isinstance(entry.get("model"), str):
            return {**entry, "model": rename.get(entry["model"], entry["model"])}
        return entry

    out = dict(state)
    if "variants" in state:
        out["variants"] = {k: fix(v) for k, v in state["variants"].items()}
    if "multipart" in state:
        out["multipart"] = [{**p, "apply": fix(p.get("apply"))} if isinstance(p, dict) else p
                            for p in state["multipart"]]
    return out
