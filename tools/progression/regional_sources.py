"""Discover sources affected by deposits, ground cover and biome removals.

These are supply obligations, not a world simulator. A removal may be behind
a server option. Check the difficult case where that removal takes effect.
"""
from __future__ import annotations

from collections import defaultdict
import json
from pathlib import Path
import re

import world

ROOT = Path(world.ROOT)
DATA = Path(world.DP)
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core"
WILD = ROOT / "mods/exile-wilderness/src/main/resources/data/exile_wilderness"
RETIRED = {"cut", "merge", "hide"}


def read(path):
    return json.loads(path.read_bytes())


def entries(values):
    return {v if isinstance(v, str) else v["id"] for v in values}


def members(pack, kind, name):
    """Resolve the pack's block, entity and biome additions, which aren't item tags."""
    def visit(key, seen):
        if key in seen:
            raise ValueError(f"Recursive {kind} tag {key}")
        ns, path = key.split(":")
        values = set(pack.tags.get(f"{ns}:{kind}/{path}", ()))
        file = DATA / ns / "tags" / kind / (path + ".json")
        if file.exists():
            row = read(file)
            if row.get("replace"):
                values.clear()
            values.update(entries(row["values"]))
            values.difference_update(entries(row.get("remove", ())))
        result = {k for k in values if not k.startswith("#")}
        for nested in values - result:
            result.update(visit(nested[1:], seen | {key}))
        return result
    return visit(name, set())


def live(pack, item):
    return item in pack.items and pack.last.get(item, {}).get("change") not in RETIRED


def missing(label, expected, actual):
    if absent := set(expected) - set(actual):
        yield f"{label} missing {', '.join(sorted(absent))}"


def block_table(tables, item):
    return tables.get(item.replace(":", ":blocks/")) or {}


STONE = "minecraft:stone"
CLAY = "minecraft:clay"
SAND = "minecraft:sand"
GRAVEL = "minecraft:gravel"
SILT = "immersive_weathering:silt"
BLACK = "exile_wilderness:black_sand"
TARGETS = {STONE, CLAY, SAND, GRAVEL}
HOSTS = {"minecraft:stone_ore_replaceables", "minecraft:base_stone_overworld",
         "minecraft:deepslate_ore_replaceables"}
# A different resource occupying a small seam is not automatically a poor
# building stone. Scope exceptions to the displaced material, never a whole mod.
OTHER_DEPOSITS = {
    STONE: {
        "minecraft:blue_ice", "vampirism:cursed_earth",  # ice and soil
        "fossilslegacy:permafrost", "immersive_weathering:permafrost",
        "dustydecorations:stone_marine_fossil", "dustydecorations:deepslate_marine_fossil",
        "culturaldelights:salt_block", "exile_wilderness:schiller_larvikite",  # salt and gem seams
    },
    SAND: {"dustydecorations:seaglass_sand"},  # brushable archaeology
    GRAVEL: {"dustydecorations:seaglass_gravel"},
}


def worldgen(index):
    """Read the same provider snapshot as the recipes, including nested mods and pack overrides."""
    rows = {}
    def collect(provider):
        for key, value in provider.get("worldgen", {}).items():
            if isinstance(value, dict) and any(part in key for part in
                                               (":configured_feature/", ":placed_feature/", ":biome_modifier/")):
                rows[key] = value
        for child in provider.get("jarjar", {}).values():
            collect(child)

    for path in sorted(Path(index).glob("*.json"), key=lambda p: (p.name.endswith("_src_main_resources.json"), p)):
        raw = path.read_bytes()
        if b'"worldgen"' in raw:
            collect(json.loads(raw))
    for folder in ("worldgen/configured_feature", "worldgen/placed_feature", "neoforge/biome_modifier"):
        for path in sorted((ROOT / "datapacks").glob(f"*/data/*/{folder}/**/*.json")):
            namespace, kind, *name = path.relative_to(ROOT / "datapacks").with_suffix("").parts[2:]
            rows[f"{kind}/{namespace}:{'/'.join(name)}"] = read(path)
    return rows


def values(x):
    return x if isinstance(x, list) else [x] if x else []


def ids(pack, kind, value):
    for key in values(value):
        if not isinstance(key, str):
            continue
        if key.startswith("#"):
            yield from members(pack, kind, key[1:])
        else:
            yield key if ":" in key else "minecraft:" + key


def named_states(tree):
    """Includes noise providers and the nested simple block of a random patch."""
    if isinstance(tree, list):
        for child in tree:
            yield from named_states(child)
    if isinstance(tree, dict):
        if isinstance(tree.get("Name"), str):
            yield tree["Name"]
        for child in tree.values():
            yield from named_states(child)


def displacements(features):
    """Return the source, the replacement and the feature that introduced it."""
    for key, row in features.items():
        if ":configured_feature/" not in key or key.startswith("worldgen/minecraft:"):
            continue
        cfg = row.get("config", {})
        if not isinstance(cfg, dict):
            continue
        if row.get("type") == "exile_wilderness:ground_cover":
            layers = cfg.get("layers", [])
            for item in set(named_states(layers)):
                if item.endswith("_sand"):
                    yield SAND, item, key
            # Catch a new beach substrate even when its name does not end in "_sand".
            if layers and cfg.get("biome", "").endswith(("_beach", "_coast")):
                for item in set(named_states(layers[-1])) - {SAND}:
                    yield SAND, item, key
        for entry in cfg.get("targets", []):
            if not isinstance(entry, dict) or not isinstance(target := entry.get("target"), dict):
                continue
            primary = target.get("block")
            if target.get("tag") in HOSTS:
                primary = STONE
            elif target.get("tag") in {"minecraft:sand", "c:sands"}:
                primary = SAND
            elif target.get("tag") == "c:gravels":
                primary = GRAVEL
            if primary not in TARGETS:
                continue
            for item in named_states(entry.get("state")):
                if item == primary or item in OTHER_DEPOSITS.get(primary, ()):
                    continue
                if primary == STONE and re.search(r"(?:^|_)ore(?:_|$)", item.split(":")[-1]):
                    continue
                yield primary, item, key


def ordinary_entries(node):
    """Check routine harvests, excluding Silk Touch and bonus rolls."""
    for cond in node.get("conditions", ()):
        test = cond.get("condition")
        if test == "minecraft:match_tool" and "minecraft:silk_touch" in str(cond):
            return
        if test in {"minecraft:random_chance_with_enchanted_bonus", "minecraft:table_bonus"}:
            return
        if test == "minecraft:random_chance" and cond.get("chance") != 1:
            return
    if node.get("type") == "minecraft:item":
        yield node
    for group in ("pools", "entries", "children"):
        for child in node.get(group, ()):
            yield from ordinary_entries(child)


def ordinary_drops(node):
    for entry in ordinary_entries(node):
        yield entry["name"]


def deposits(pack, tags, tables, features, recovery, stats):
    """Require both a known use and a real harvest. Let processing make an equivalent material."""
    rock = tags.items("exile_core:quarried_stone") | {"minecraft:cobblestone"}
    packed = tags.items("exile_core:pottery/clay_blocks")
    sand = tags.items("minecraft:smelts_to_glass")
    # A clay bank can also occupy a sand or gravel patch. In that case we
    # need an independent route to the lost aggregate as well as usable clay.
    accepted = {STONE: rock, CLAY: tags.items("exile_core:pottery/clay"),
                SAND: sand, GRAVEL: tags.items("c:gravels")}
    sites = defaultdict(set)
    minerals = members(pack, "block", "c:ores") | members(pack, "block", "quark:corundum")
    for primary, replacement, key in displacements(features):
        if primary != STONE or replacement not in minerals:
            sites[primary, replacement].add(key)
    for host in HOSTS:
        for item in members(pack, "block", host) - {"minecraft:end_stone", "minecraft:netherrack"}:
            if live(pack, item):
                sites[STONE, item].add("#" + host)
    stats["deposit pairs"] = len(sites)
    for (primary, item), keys in sorted(sites.items()):
        drops = set(ordinary_drops(block_table(tables, item)))
        where = min(keys)
        if not drops:
            yield f"{where} replaces {primary} with {item} but has no ordinary harvest"
            continue
        need = CLAY if item in packed and primary in {CLAY, SAND, GRAVEL} else primary
        if need != primary:
            yield from missing(f"{where} displaces {primary} with {item}. Check aggregate recovery from local rock",
                               rock, recovery[primary])
        stock = accepted[need] | recovery[need]
        if not drops & stock or (need == STONE and drops - stock):
            yield f"{where} replaces {primary} with {item}. Check a {need} route from {sorted(drops - stock)}"


PATCHES = {
    "minecraft:bamboo_light": "poles", "minecraft:bamboo": "poles",
    "minecraft:patch_sugar_cane": "stalks", "minecraft:sheep": "wool",
    "minecraft:disk_sand": "sand", "minecraft:disk_gravel": "gravel",
    "minecraft:ore_gravel": "gravel", "minecraft:disk_clay": "clay",
}


def feature_sources(pack, features, feature):
    def row(kind, identifier):
        ns, tail = identifier.split(":", 1)
        return features.get(f"worldgen/{ns}:{kind}/{tail}", {})

    placed = row("placed_feature", feature)
    if not pack.enabled(placed) or not isinstance(placed.get("feature"), str):
        return
    configured = row("configured_feature", placed["feature"])
    if not pack.enabled(configured):
        return
    # A plant in a placement predicate (soil, adjacency, etc.) is not a crop.
    while configured.get("type") == "minecraft:random_patch":
        configured = configured.get("config", {}).get("feature", {}).get("feature")
        if not isinstance(configured, dict):
            return
    yield from named_states(configured.get("config", {}).get("to_place"))
    if configured.get("type") == "wok_and_bowl:rattan_branches":
        yield "wok_and_bowl:rattan_branch"


def habitats(pack, features, coats):
    """Resolve biome groups to individual habitats. Do not credit a nearby biome or an unloaded species."""
    needed, patches, removed, present = defaultdict(set), defaultdict(set), defaultdict(set), defaultdict(set)
    for key, row in features.items():
        if ":biome_modifier/" not in key:
            continue
        kind = row.get("type")
        if kind in ("neoforge:remove_spawns", "neoforge:remove_features") and pack.possible(row):
            entities = kind.endswith("spawns")
            targets = ids(pack, "entity_type" if entities else "worldgen/placed_feature",
                          row.get("entity_types" if entities else "features"))
            for target in targets:
                for biome in ids(pack, "worldgen/biome", row.get("biomes")):
                    removed[biome].add(target)
                    if target in PATCHES:
                        needed[biome, PATCHES[target]].add(key)
        elif kind == "neoforge:add_features" and pack.enabled(row):
            for biome in ids(pack, "worldgen/biome", row.get("biomes")):
                patches[biome].update(ids(pack, "worldgen/placed_feature", row.get("features")))
        elif kind == "naturalist:add_animals" and pack.enabled(row):
            for animal in coats:
                if not animal.startswith("naturalist:"):
                    continue
                species = animal.split(":")[1]
                areas = members(pack, "worldgen/biome", "naturalist:has_" + species)
                banned = members(pack, "worldgen/biome", "naturalist:blacklist/blacklist_" + species)
                for biome in areas - banned:
                    present[biome].add(animal)
    for biome, kind in sorted(needed):
        sources = present[biome] - removed[biome] if kind == "wool" else set()
        if kind != "wool":
            for patch in patches[biome] - removed[biome]:
                sources.update(feature_sources(pack, features, patch))
        yield biome, kind, sources, min(needed[biome, kind])
