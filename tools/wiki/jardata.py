"""Facts about the pack's mod jars that build.py needs beyond their assets: which mods they declare (id and display
name, from META-INF/neoforge.mods.toml) and whether a data file's NeoForge load conditions pass in this pack, so
compat recipes and loot for mods that are not installed stay out, as they do in game.
"""
from __future__ import annotations

import re

MOD = re.compile(r'modId\s*=\s*"([^"]+)"(?:(?!\[\[mods\]\]).)*?displayName\s*=\s*"([^"]+)"', re.S)
MODID = re.compile(r'modId\s*=\s*"([^"]+)"')
ALWAYS = {"minecraft", "neoforge", "c", "forge"}


def mods_toml(text: str) -> dict[str, str]:
    """Mod id -> display name (the id itself when the toml gives none)."""
    out = {m: n for m, n in MOD.findall(text)}
    for m in MODID.findall(text):
        out.setdefault(m, m)
    return out


def conditions_pass(j: dict, modids: set[str] | dict[str, str]) -> bool:
    """False when a file's neoforge:conditions would keep it from loading in this pack."""
    conds = j.get("neoforge:conditions") or j.get("conditions") or []
    return all(_ok(c, modids) for c in conds if isinstance(c, dict))


def _ok(c: dict, modids: set[str] | dict[str, str]) -> bool:
    t = c.get("type", "")
    if t == "neoforge:false":
        return False
    if t == "neoforge:mod_loaded":
        return c.get("modid") in modids or c.get("modid") in ALWAYS
    if t == "neoforge:not":
        return not _ok(c.get("value") or {}, modids)
    if t == "neoforge:and":
        return all(_ok(x, modids) for x in c.get("values") or [])
    if t == "neoforge:or":
        return any(_ok(x, modids) for x in c.get("values") or [])
    return True  # tag_empty, item_exists, config flags: assume the default, which is to load
