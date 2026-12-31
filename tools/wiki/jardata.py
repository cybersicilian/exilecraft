"""Facts about the pack's mod jars that build.py needs beyond their assets: which mods they declare (id and display
name, from META-INF/neoforge.mods.toml) and whether a data file's NeoForge load conditions pass in this pack, so
compat recipes and loot for mods that are not installed stay out, as they do in game.
"""
from __future__ import annotations

import re
import tomllib
from collections.abc import Callable
from pathlib import Path

# Actions can restore a cache from an older pack. Keep that cache reusable while
# making this fetch's verified inputs explicit to the reader.
JAR_LIST = "wiki-jars.txt"


def local_providers(root: Path) -> set[str]:
    """Read the same project IDs as pack/tools/pack-artifacts.py without building jars.

    A namespace can also be present in compatibility data or in an archived
    fork. Only the active mod projects and separately packaged Tide count.
    """
    settings = root / "settings.gradle"
    if not settings.is_file():
        return set()
    projects = re.findall(r"^mod\('([a-z0-9-]+)'\)", settings.read_text(encoding="utf-8"), re.M)
    names = set()
    for project in projects:
        properties = root / "mods" / project / "gradle.properties"
        if project == "exile-lens" or not properties.is_file():
            continue
        text = properties.read_text(encoding="utf-8")
        if mid := re.search(r"^mod_id\s*=\s*([a-z0-9_]+)\s*$", text, re.M):
            names.add(mid[1])
    if (root / "mods/tide/build.gradle.kts").is_file():
        names.add("tide")
    return names


def jar_files(folder: Path) -> list[Path]:
    manifest = folder / JAR_LIST
    if manifest.is_file():
        names = manifest.read_text(encoding="utf-8").splitlines()
        return sorted(folder / n for n in names if n == Path(n).name and n.endswith((".jar", ".zip")))
    # Local authors may point --jars at an existing installation instead.
    return sorted(f for f in folder.rglob("*") if f.suffix in (".jar", ".zip"))


# Metadata under [[dependencies.*]] and compatibility data folders name
# optional mods as well. Only [[mods]] declares an installed provider.
MOD_BLOCK = re.compile(r"(?ms)^\s*\[\[\s*mods\s*\]\](.+?)(?=^\s*\[|\Z)")
FIELD = re.compile(r"""(?m)^\s*(modId|displayName)\s*=\s*["']([^"'\r\n]+)""")
ALWAYS = {"minecraft", "neoforge", "c", "forge"}


def mods_toml(text: str) -> dict[str, str]:
    """Mod id -> display name (the id itself when the toml gives none)."""
    try:
        entries = tomllib.loads(text).get("mods", ())
    except tomllib.TOMLDecodeError:
        # Some legacy manifests have unescaped descriptions. A dependency
        # declaration still cannot supply the enclosing mod's identity.
        entries = [dict(FIELD.findall(block)) for block in MOD_BLOCK.findall(text)]
    return {row["modId"]: row.get("displayName") or row["modId"] for row in entries
            if isinstance(row, dict) and row.get("modId")}


def conditions_pass(j: dict, modids: set[str] | dict[str, str],
                    has_item: Callable[[str], bool] | None = None,
                    has_tag: Callable[[str], bool] | None = None) -> bool:
    """Evaluate the same nested predicates for data files and conditional recipes."""
    conds = j.get("neoforge:conditions") or j.get("conditions") or []
    return all(_ok(c, modids, has_item, has_tag) for c in conds if isinstance(c, dict))


def _ok(c: dict, modids, has_item, has_tag) -> bool:
    t = c.get("type", "")
    if t.startswith("forge:"):
        t = "neo" + t
    if t == "neoforge:item_exists" and has_item and isinstance(c.get("item"), str):
        return has_item(c["item"])
    if t == "mantle:tag_filled" and has_tag and isinstance(c.get("tag"), str):
        return has_tag(c["tag"])
    if t == "neoforge:false":
        return False
    if t == "neoforge:mod_loaded":
        return c.get("modid") in modids or c.get("modid") in ALWAYS
    if t == "neoforge:not":
        return not _ok(c.get("value") or {}, modids, has_item, has_tag)
    if t == "neoforge:and":
        return all(_ok(x, modids, has_item, has_tag) for x in c.get("values") or [])
    if t == "neoforge:or":
        return any(_ok(x, modids, has_item, has_tag) for x in c.get("values") or [])
    return True  # Unknown predicates cannot prove that a file should be omitted.
