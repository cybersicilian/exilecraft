#!/usr/bin/env python3
"""Find holes the ledger and data pack leave: recipes the pack offers that can't be made, and cut things still made.

    python3 tools/progression/check_holes.py [--index DIR] [--family FAMILY] [--out FILE] [--check]

--check exits 1 when anything is found (regen.sh --check runs it).

Effective recipes = every jar's recipes (content index), minus the data pack's disabled ones, plus its new or replaced
ones. Reports, per family (by recipe namespace):
  empty-tag    a recipe ingredient names a tag no item is in (vanilla, NeoForge, jars, the data pack and our mods)
  missing-item a recipe names an item no jar or mod registers
  cut-made     a recipe still makes an item the ledger cuts (a leak)
  cut-used     an enabled recipe needs an item the ledger cuts (it can never be made)
  merge-made   a recipe still makes an item the ledger merges into another, and Almost Unified does not unify it
  merge-used   an enabled recipe needs such an item (the ledger offers only its owner)
  cut-loot     a chest, barrel, archaeology, pot or vault table rolls an item the ledger cuts (a leak through loot)
Mantle's fluid transfers (filling and emptying an item) are read as recipes too, ids prefixed `fluid_transfer/`.
A swap (Exile Core's IngredientSwaps) answers cut-used and merge-used, also on vanilla's stonecutting and cooking
recipes (Core sets their one ingredient on its field), except on another mod's single-ingredient recipe, whose
ingredient list is a copy the swap cannot reach: those need an override file. A recipe that turns a merged item into
its own owner is a conversion and no hole.
Only recipes the data pack touched are checked for empty-tag and missing-item, unless --all. A fluid ingredient or
result (under a fluid key, or a stack with an amount) is checked against fluid tags, never as an item, and a tag may be
written with or without its leading '#' (Brewin' and Chewin's keg: {"tag": "#c:water"}).
"""
import os as _os, sys as _sys
_sys.path.insert(0, _os.path.join(_os.path.dirname(_os.path.abspath(__file__)), '.'))
from repo_paths import CONTENT_INDEX as _IDX  # noqa: E402  (#1042)
import glob, json, os, re, sys
from collections import defaultdict
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ingredient_rewrite, world

FLUID_KEYS = {"fluid", "fluids", "base_fluid", "fluid_ingredient", "fluid_input", "input_fluid", "fluid_output",
              "output_fluid", "fluid_result"}
# keys that name something other than items: a structure or structure tag (Ars Additions' locate recipes)
# or an entity or entity tag (Goety's rituals, Superb Warfare's vehicle bench, whose result is the vehicle)
# or a block tag (the Aether's placement bans: "bypass")
NOT_ITEM_KEYS = {"neoforge:conditions", "conditions", "type", "structure", "entity", "entity_to_convert",
                 "entity_to_sacrifice", "entity_to_convert_into", "bypass"}
# recipe types whose bare-string result is a Tinkers modifier or material id, not an item
ID_RESULT = re.compile(r"tconstruct:.*(modifier|material)")


# Cut items Exile Core's IngredientSwaps re-points at load (data/*/exile/ingredient_swaps/*.json): world.load already
# swapped them, and a recipe it could not rewrite still gets its replacement in game unless it copies its ingredient list
SWAPPED = set(ingredient_rewrite.load_swaps())
# a recipe that hands out a copy of its one ingredient, of a type Core can't set on its field: no swap lands (#1624)
NO_SWAP = ingredient_rewrite.copies_ingredients
# loot tables a player opens: what they roll is found loot (structure_loot.py rewrites cut items out of these)
CONTAINER = re.compile(r"chest|barrel|archaeolog|(^|/|_)pots?(/|_|$)|vault|supply|crate|reward")


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else _IDX
    fam_only = argv[argv.index("--family") + 1] if "--family" in argv else None
    check_all = "--all" in argv
    w = world.load(idxdir)
    items, recipes, touched, resolve, cut, nsfam = w.items, w.recipes, w.touched, w.resolve, w.cut, w.nsfam
    problems = defaultdict(list)

    def tag_key(tag, kind):
        tag = tag.lstrip("#")
        ns, path = tag.split(":", 1) if ":" in tag else ("minecraft", tag)
        return f"{ns}:{kind}/{path}"

    def fluid_tag_full(key, seen=frozenset()):
        """A fluid tag holds something: a fluid id, or a nested fluid tag that does (no fluid registry to check ids)."""
        if key in seen:
            return False
        return any(fluid_tag_full(tag_key(v, "fluid"), seen | {key}) if v.startswith("#") else bool(v)
                   for v in w.tags.get(key, ()))

    def scan(o, rid, out_ids, in_ids, key=None, fluid=False):
        if isinstance(o, dict):
            # a fluid stack: an amount beside the fluid itself (items count with "count"; {"amount", "ingredient"} wraps items)
            # or AE2's transform circumstance: {"type": "fluid", "tag": ...}
            fluid = fluid or "amount" in o and any(k in o for k in ("fluid", "id", "tag", "FluidName")) \
                or o.get("type") == "fluid"
            if "tag" in o and isinstance(o["tag"], str) and key != "result":
                full = fluid_tag_full(tag_key(o["tag"], "fluid")) if fluid else resolve(tag_key(o["tag"], "item"))
                if not full:
                    in_ids.append(("#" + o["tag"].lstrip("#") + (" (fluid)" if fluid else ""), "empty"))
            for k in ("item", "id"):
                v = o.get(k)
                if not fluid and isinstance(v, str) and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", v):
                    (out_ids if key in ("result", "results", "output", "outputs") else in_ids).append((v, "item"))
            for k, v in o.items():
                # Stack components describe the item, not additional recipe items. A Tinkers material
                # ingredient's material selector similarly addresses the material registry; its match
                # remains an ordinary item ingredient and must still be checked.
                if k in NOT_ITEM_KEYS or k == "components" or (k == "material" and o.get("type") == "tconstruct:material"):
                    continue
                scan(v, rid, out_ids, in_ids, k if k in ("result", "results", "output", "outputs", "key", "ingredients", "ingredient") else key,
                     fluid or k in FLUID_KEYS)
        elif isinstance(o, list):
            for v in o:
                scan(v, rid, out_ids, in_ids, key, fluid)
        elif isinstance(o, str) and not fluid and key in ("result", "output") and re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_/.-]+", o):
            out_ids.append((o, "item"))

    flows = [(rid, j) for rid, j in recipes.items()] + \
        [("fluid_transfer/" + rid, j) for rid, j in w.fluid_transfer.items()]
    touched = set(touched) | {"fluid_transfer/" + rid for rid in w.touched_transfer}
    for rid, j in flows:
        if not isinstance(j, dict):
            continue
        if not w.enabled(j):
            continue
        ns = rid.split(":")[0].split("/")[-1]
        fam = nsfam.get(ns, "?")
        if fam_only and fam != fam_only:
            continue
        outs, ins = [], []
        named = ID_RESULT.match(str(j.get("type", "")))  # its result names a modifier or material
        scan({k: v for k, v in j.items() if k != "id" and not (named and k in ("result", "output") and isinstance(v, str))},
             rid, outs, ins)  # a recipe's own top-level id names no item
        for o, _ in outs:
            if o in cut:
                problems[fam].append(f"cut-made {rid} -> {o} (cut by {cut[o]})")
        swaps = set() if NO_SWAP(j) else SWAPPED
        for i, kind in ins:
            if kind == "item" and i in cut and i not in swaps:
                problems[fam].append(f"cut-used {rid} needs {i} (cut by {cut[i]})")
        made = {o for o, _ in outs}
        for o in sorted(made):
            if o in w.merged and o not in w.unified:
                problems[fam].append(f"merge-made {rid} -> {o} (merged into {w.merged[o]['replaced_by'][:60]})")
        for i, kind in ins:
            if kind == "item" and i in w.merged and i not in w.unified and i not in swaps:
                owner = w.merged[i]["replaced_by"].split(" ")[0]
                if owner in made or (owner.startswith("#") and made & resolve(tag_key(owner, "item"))):
                    continue   # a conversion: the merged item into its owner
                problems[fam].append(f"merge-used {rid} needs {i} (merged into {w.merged[i]['replaced_by'][:60]})")
        if rid in touched or check_all:
            for i, kind in ins:
                if kind == "empty":
                    problems[fam].append(f"empty-tag {rid} needs {i}")
                elif i not in items and not i.startswith("minecraft:") and i != "minecraft:air":
                    problems[fam].append(f"missing-item {rid} names {i}")
            for o, _ in outs:
                if o not in items and not o.startswith("minecraft:"):
                    problems[fam].append(f"missing-item {rid} makes {o}")
    for tid, table in sorted(loot_tables(idxdir).items()):
        ns, path = tid.split(":", 1)
        if path.startswith(("blocks/", "entities/", "equipment/")) or not CONTAINER.search(path):
            continue
        fam = nsfam.get(ns, "?")
        if fam_only and fam != fam_only:
            continue
        for i in sorted(rolled(table) & set(cut)):
            problems[fam].append(f"cut-loot {tid} rolls {i} (cut by {cut[i]})")
    out = []
    for fam in sorted(problems):
        ps = sorted(set(problems[fam]))
        counts = defaultdict(int)
        for p in ps:
            counts[p.split()[0]] += 1
        out.append(f"## {fam}: " + ", ".join(f"{k} {v}" for k, v in sorted(counts.items())))
        out += ps
    text = "\n".join(out) + "\n"
    if "--out" in argv:
        open(argv[argv.index("--out") + 1], "w").write(text)
    print("\n".join(l for l in out if l.startswith("## ")))
    if "--check" in argv and out:   # regen.sh --check: a new hole fails (TIGHTENING phase 0, #1403)
        print(f"{sum(1 for l in out if not l.startswith('## '))} holes: python3 tools/progression/check_holes.py --out FILE lists them")
        sys.exit(1)

def loot_tables(idxdir):
    """Loot table id -> JSON as the game loads it: every indexed jar's, then our data packs' and mods' over them."""
    tables = {}
    def walk(d):
        tables.update(d.get("loot_tables") or {})
        for sub in (d.get("jarjar") or {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            walk(json.load(open(f, encoding="utf-8")))
        except (OSError, ValueError):
            pass
    for base in glob.glob(os.path.join(world.ROOT, "datapacks/*/data")) + \
            glob.glob(os.path.join(world.ROOT, "mods/*/src/main/resources/data")):
        for p in glob.glob(os.path.join(base, "*/loot_table/**/*.json"), recursive=True):
            try:
                tables[world.rid_from(p, base, "loot_table")] = json.load(open(p, encoding="utf-8"))
            except (OSError, ValueError):
                pass
    return tables


def rolled(o):
    """Item ids a loot table's item entries name (a table it rolls in turn is checked on its own)."""
    out = set()
    if isinstance(o, dict):
        if o.get("type") in ("minecraft:item", "item") and isinstance(o.get("name"), str):
            out.add(o["name"])
        for v in o.values():
            out |= rolled(v)
    elif isinstance(o, list):
        for v in o:
            out |= rolled(v)
    return out


if __name__ == "__main__":
    main(sys.argv[1:])
