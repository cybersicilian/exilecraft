"""Storage-form pairs: every compressed form packs and unpacks at one ratio, one way per pair.

Pure core, no file access: the CLI (compress.py) hands it a `Pack` (the effective recipe world) and the declarative
table (compression.json), and gets back one `Finding` per pair plus the recipes that fill the missing halves.

A pair is (small, big, ratio): nine iron ingots make an iron block and an iron block makes nine ingots. Pairs come from
  - families: tag patterns such as c:ingots/{m} -> c:storage_blocks/{m}, tried in order for every material m that has
    the big tag (the first family whose small tag has members claims it);
  - the table's explicit pairs (untagged vanilla or mod forms);
  - inference: a c:storage_blocks/{m} block no family claims takes its small from its own grid recipes;
  - extra pairs the caller adds (Exile Core's tiered bulk blocks, bulk.py).
Everything is compared after Almost Unified's choice of one item per tag (`unifier`), so several mods' iron blocks are
one block, and items the ledger cuts, merges or hides never take part and never get a recipe.
"""
from __future__ import annotations

import re
from dataclasses import dataclass, field
from typing import Callable, Iterable, Mapping

GRID_TYPES = re.compile(r".*:(crafting_shaped|crafting_shapeless|shaped|shapeless)$")
Resolver = Callable[[str], set]          # "c:ingots/iron" -> item ids


@dataclass(frozen=True)
class Grid:
    """A crafting recipe of one repeated ingredient: a pack (n copies -> 1) or an unpack (1 -> n)."""
    id: str
    label: str              # "#c:ingots/iron" or "minecraft:iron_ingot"
    inputs: frozenset       # unified item ids the ingredient matches
    copies: int             # ingredient copies in the grid
    output: str             # unified result id
    count: int              # result count

    @property
    def pack(self) -> bool:
        return self.copies > 1 and self.count == 1

    @property
    def ratio(self) -> int:
        return self.copies if self.pack else self.count


@dataclass(frozen=True)
class Pair:
    small: str              # "#c:ingots/iron" or an item id
    big: str                # "#c:storage_blocks/iron" or an item id
    ratio: int
    origin: str             # family name, "table", "inferred" or the caller's tag ("bulk")


@dataclass
class Finding:
    pair: Pair
    status: str             # ok, fixed, mismatch, ambiguous, conflict, excluded, cut, known
    detail: str = ""
    packs: list = field(default_factory=list)
    unpacks: list = field(default_factory=list)
    write: dict = field(default_factory=dict)   # recipe path ("pack/minecraft/iron_block") -> recipe json


@dataclass
class Pack:
    """The effective world the audit reads: tags, grid recipes, ledger cuts and Almost Unified's choices."""
    resolve: Resolver
    tag_names: set          # every item tag name with members, e.g. "c:ingots/iron"
    recipes: Mapping[str, dict]
    hidden: set             # ids the ledger cuts, merges or hides
    unify: Callable[[str], str] = staticmethod(lambda i: i)
    possible: Callable[[dict], bool] = staticmethod(lambda j: True)


FAIL = {"mismatch", "ambiguous", "conflict"}


# ---------------------------------------------------------------- Almost Unified

def unifier(au: dict, placeholders: dict, resolve: Resolver) -> dict:
    """item -> the item Almost Unified keeps for it: for each unified tag (patterns x materials, plus the tags
    substituted into it), the first mod in mod_priorities (or the tag's priority override) that has a member wins."""
    prio = au.get("mod_priorities", [])
    over = au.get("priority_overrides", {})
    subs = au.get("tag_substitutions", {})
    ignored = set(au.get("ignored_items", []))
    out = {}
    for pattern in au.get("tags", []):
        for m in (placeholders.get("material", []) if "{material}" in pattern else [None]):
            tag = pattern.replace("{material}", m) if m else pattern
            members = set(resolve(tag)) | {i for s in subs.get(tag, []) for i in resolve(s)}
            members -= ignored
            if len(members) < 2:
                continue
            order = [over[tag]] if tag in over else []
            order += [p for p in prio if p not in order]
            for mod in order:
                mine = sorted(i for i in members if i.split(":")[0] == mod)
                if mine:
                    for i in members:
                        out.setdefault(i, mine[0])
                    break
    return out


# ---------------------------------------------------------------- recipes

def ingredient(x, resolve: Resolver) -> tuple[str | None, set]:
    """(label, item ids) of one ingredient in 1.21.1 JSON (objects, lists) or 1.21.2+ strings."""
    if isinstance(x, list):
        labels, ids = [], set()
        for y in x:
            lab, s = ingredient(y, resolve)
            labels.append(lab or "?")
            ids |= s
        return ("|".join(sorted(labels)) if labels else None), ids
    if isinstance(x, str):
        return (x, set(resolve(x[1:]))) if x.startswith("#") else (x, {x})
    if isinstance(x, dict):
        if isinstance(x.get("tag"), str):
            return "#" + x["tag"], set(resolve(x["tag"]))
        if isinstance(x.get("item"), str):
            return x["item"], {x["item"]}
    return None, set()


def result(j: dict) -> tuple[str | None, int]:
    r = j.get("result")
    if isinstance(r, str):
        return r, 1
    if isinstance(r, dict):
        return r.get("id") or r.get("item"), int(r.get("count", 1))
    return None, 0


def grid(rid: str, j: dict, resolve: Resolver, unify: Callable[[str], str]) -> Grid | None:
    """The recipe as a pack or unpack, or None when it is anything else."""
    if not isinstance(j, dict) or not GRID_TYPES.match(str(j.get("type", ""))):
        return None
    out, n = result(j)
    if not out or n < 1:
        return None
    if "pattern" in j:
        cells = "".join(j.get("pattern", [])).replace(" ", "")
        if not cells or any(ch not in j.get("key", {}) for ch in cells):
            return None
        ings = [ingredient(j["key"][ch], resolve) for ch in cells]
    else:
        ings = [ingredient(i, resolve) for i in j.get("ingredients", [])]
    if not ings or any(not lab or not ids for lab, ids in ings):
        return None
    # one repeated ingredient, though a mod may spell it two ways (Tinkers: the tag around, its own nugget centre)
    common = frozenset.intersection(*(frozenset(unify(i) for i in ids) for _, ids in ings))
    if not common:
        return None
    labels = sorted({lab for lab, _ in ings}, key=lambda lab: (not lab.startswith("#"), lab))
    copies = len(ings)
    if copies > 1 and n == 1 or copies == 1 and n > 1:
        return Grid(rid, labels[0], common, copies, unify(out), n)
    return None


def pack_recipe(small: str, big_item: str, ratio: int) -> dict:
    side = {4: 2, 9: 3}[ratio]
    key = {"tag": small[1:]} if small.startswith("#") else {"item": small}
    return {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["#" * side] * side,
            "key": {"#": key}, "result": {"id": big_item, "count": 1}}


def unpack_recipe(big: str, small_item: str, ratio: int) -> dict:
    ing = {"tag": big[1:]} if big.startswith("#") else {"item": big}
    return {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [ing],
            "result": {"id": small_item, "count": ratio}}


def with_conditions(recipe: dict, items: Iterable[str]) -> dict:
    """Load only when every mod the recipe names is loaded (the pack carries them all; a missing one skips it)."""
    mods = sorted({i.split(":")[0] for i in items} - {"minecraft"})
    if not mods:
        return recipe
    return {"neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": m} for m in mods], **recipe}


# ---------------------------------------------------------------- pairs

def materials(pattern: str, tag_names: Iterable[str]) -> dict:
    """{material: tag} for every tag name matching a pattern with one {m}."""
    head, tail = pattern.split("{m}")
    rx = re.compile(re.escape(head) + r"([a-z0-9_]+)" + re.escape(tail) + "$")
    return {m.group(1): t for t in tag_names if (m := rx.match(t))}


def family_pairs(table: dict, pack: Pack) -> tuple[list[Pair], set]:
    """Pairs from the table's tag families, and the big tags they claimed."""
    pairs, claimed = [], set()
    ratios = table.get("ratios", {})
    for fam in table.get("families", []):
        for m, big in sorted(materials(fam["big"], pack.tag_names).items()):
            if big in claimed:
                continue
            for pattern in fam["small"]:
                small = pattern.replace("{m}", m)
                if small in pack.tag_names and live(pack, pack.resolve(small)):
                    pairs.append(Pair("#" + small, "#" + big, ratios.get(big, fam.get("ratio", 9)), fam["name"]))
                    claimed.add(big)
                    break
    return pairs, claimed


def inferred_pairs(pattern: str, claimed: set, grids: list[Grid], pack: Pack, skip: set) -> tuple[list[Pair], list]:
    """Storage blocks no family claimed: the small is what their own grid recipes pack from or unpack to."""
    pairs, unresolved = [], []
    for m, big in sorted(materials(pattern, pack.tag_names).items()):
        if big in claimed or "#" + big in skip:
            continue
        bigs = units(pack, pack.resolve(big))
        if not bigs:
            continue
        smalls = {g.label for g in grids if g.pack and g.output in bigs}
        smalls |= {g.output for g in grids if not g.pack and g.inputs & bigs}
        smalls = collapse(smalls, pack)
        if len(smalls) == 1:
            pairs.append(Pair(smalls.pop(), "#" + big, 9, "inferred"))
        else:
            unresolved.append((big, sorted(smalls)))
    return pairs, unresolved


def collapse(labels: set, pack: Pack) -> set:
    """Labels for the same unified items count once; a tag label beats an item it covers."""
    out = {}
    for lab in sorted(labels, key=lambda s: not s.startswith("#")):
        ids = frozenset(pack.unify(i) for i in members(lab, pack))
        if not any(ids <= k or k <= ids for k in out):
            out[ids] = lab
    return set(out.values())


def members(ref: str, pack: Pack) -> set:
    return set(pack.resolve(ref[1:])) if ref.startswith("#") else {ref}


def units(pack: Pack, ids: Iterable[str]) -> set:
    """Unified ids, the ledger's cuts left out."""
    return {pack.unify(i) for i in ids if i not in pack.hidden} - pack.hidden


def live(pack: Pack, ids: Iterable[str]) -> bool:
    return bool(units(pack, ids))


# ---------------------------------------------------------------- the audit

def audit(table: dict, pack: Pack, extra: Iterable[Pair] = (), own: str = "exile_core:compression/") -> tuple[list[Finding], list]:
    """One finding per pair, and the storage blocks whose small could not be found. Recipes under `own` (what this
    tool wrote last time) are ignored, so the audit sees the pack as the mods ship it."""
    grids = [g for rid, j in pack.recipes.items() if not rid.startswith(own) and pack.possible(j)
             and (g := grid(rid, j, pack.resolve, pack.unify))]
    by_in, by_out = {}, {}
    for g in grids:
        for i in g.inputs:
            by_in.setdefault(i, []).append(g)
        by_out.setdefault(g.output, []).append(g)
    exclude = dict(table.get("exclude", {}))
    known = dict(table.get("known", {}))
    pairs, claimed = family_pairs(table, pack)
    pairs += [Pair(p["small"], p["big"], p.get("ratio", 9), "table") for p in table.get("pairs", [])]
    skip = {p.big for p in pairs} | set(exclude)
    more, unresolved = [], []
    for pattern in table.get("infer", []):
        found, unres = inferred_pairs(pattern, claimed, grids, pack, skip)
        more += found
        unresolved += unres
    pairs += more + list(extra)
    return [judge(p, pack, by_in, by_out, exclude, known) for p in pairs], unresolved


def judge(p: Pair, pack: Pack, by_in: dict, by_out: dict, exclude: dict, known: dict) -> Finding:
    for key in (p.big, p.small, p.big.lstrip("#")):
        if key in exclude:
            return Finding(p, "excluded", exclude[key])
    raw_big, raw_small = members(p.big, pack), members(p.small, pack)
    bigs, smalls = units(pack, raw_big), units(pack, raw_small)
    if not bigs or not smalls:
        return Finding(p, "cut", "every " + ("big" if not bigs else "small") + " form is cut")
    packs = [g for i in smalls for g in by_in.get(i, []) if g.pack and g.output in bigs]
    packs = list({g.id: g for g in packs}.values())
    unpacks = [g for b in bigs for g in by_in.get(b, []) if not g.pack and g.output in smalls]
    unpacks = list({g.id: g for g in unpacks}.values())
    f = Finding(p, "ok", packs=sorted(g.id for g in packs), unpacks=sorted(g.id for g in unpacks))
    has_pack = any(g.ratio == p.ratio for g in packs)
    has_unpack = any(g.ratio == p.ratio for g in unpacks)
    problems = []
    if len(bigs) > 1:
        problems.append(("ambiguous", "several blocks: " + " ".join(sorted(bigs))))
    if len(smalls) > 1 and not has_unpack:
        problems.append(("ambiguous", "an unpack needs one item; several: " + " ".join(sorted(smalls))))
    off = sorted({f"{g.id} ({g.ratio}:1)" for g in packs + unpacks if g.ratio != p.ratio})
    if off:
        problems.append(("mismatch", f"expected {p.ratio}:1; " + ", ".join(off)))
    rivals = sorted({f"{g.id} -> {g.output}" for i in smalls for g in by_in.get(i, [])
                     if g.pack and g.copies == p.ratio and g.output not in bigs and g.output not in pack.hidden
                     and g.inputs <= smalls})
    if rivals:
        problems.append(("conflict", "the same grid also makes: " + ", ".join(rivals)))
    if problems:
        status = problems[0][0]
        detail = "; ".join(d for _, d in problems)
        for key in (p.big, p.small, p.big.lstrip("#")):
            if key in known:
                return Finding(p, "known", detail + " | " + known[key], f.packs, f.unpacks)
        f.status, f.detail = status, detail
        return f
    if p.origin == "bulk":   # bulk.py writes both halves itself
        return f
    big_item = next(iter(bigs))
    if not has_pack:
        f.write["pack/" + big_item.replace(":", "/")] = with_conditions(
            pack_recipe(p.small, big_item, p.ratio), [big_item] + named(p.small))
    if not has_unpack:
        small_item = next(iter(smalls))
        f.write["unpack/" + big_item.replace(":", "/")] = with_conditions(
            unpack_recipe(p.big, small_item, p.ratio), [small_item] + named(p.big))
    if f.write:
        f.status, f.detail = "fixed", "wrote " + ", ".join(k.split("/")[0] for k in f.write)
    return f


def named(ref: str) -> list:
    """The item a recipe names outright (a tag needs no mod of its own)."""
    return [] if ref.startswith("#") else [ref]


def summary(findings: list[Finding]) -> dict:
    out = {}
    for f in findings:
        out[f.status] = out.get(f.status, 0) + 1
    return out
