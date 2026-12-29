#!/usr/bin/env python3
"""Pressing goods: every compressed block is made by a Mechanical Press over a Basin, never in a 3x3 grid.

Ian, 2026-12-11: "make it so making 'blocks' of things (compressed goods) has a technological / automation challenge".
A packing recipe is a uniform 2x2 or 3x3 crafting grid of one item (or tag) that makes one block, where the block
either unpacks back to the same count by hand or sits in #c:storage_blocks. This script finds every one in the content
index, then:

* writes `datapacks/exile-progression/data/exile_core/exile/recipe_rules/pressing.json`, which removes the grid
  recipes by id (unpacking by hand stays);
* writes one `create:compacting` recipe per live block under
  `datapacks/exile-progression/data/exile_core/recipe/pressing/<ns>/<block>.json`, tuned by the family of the input
  (pressing.json `tiers`): cold (press and basin), wet (a water binder in the basin), hot (a lit blaze burner) or
  superheated (a blaze cake);
* writes `docs/progression/pressing.md`, the table of every pressed block and its tier.

Blocks the ledger cuts, merges or hides get no press recipe (their grid is still removed). Compacting drawers and the
backpack compacting upgrade read crafting recipes, so they stop making these blocks too.

Usage: python3 tools/progression/pressing.py [--index DIR] [--check]
"""
import argparse, collections, csv, fnmatch, glob, json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CONF = os.path.join(ROOT, "tools/progression/pressing.json")
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
RULE = os.path.join(DP, "exile_core/exile/recipe_rules/pressing.json")
OUT = os.path.join(DP, "exile_core/recipe/pressing")
DOC = os.path.join(ROOT, "docs/progression/pressing.md")
GRID = ("crafting_shaped", "crafting_shapeless", ":shaped", ":shapeless")
DEAD = {"cut", "merge", "hide"}
HEAT = {"cold": None, "wet": None, "hot": "heated", "superheated": "superheated"}


def load_index(idx):
    recipes, tags, blocks = {}, collections.defaultdict(set), set()
    for f in glob.glob(os.path.join(idx, "*.json")):
        try:
            d = json.load(open(f))
        except (OSError, ValueError):
            continue
        recipes.update(d.get("recipes") or {})
        for k, v in (d.get("tags") or {}).items():
            ns, path = k.split(":", 1)
            if path.startswith("item/"):
                add_tag(tags, ns + ":" + path[5:], v if isinstance(v, list) else v.get("values", []))
        for k in (d.get("lang") or {}):
            if k.startswith("block."):
                parts = k.split(".")
                if len(parts) == 3:
                    blocks.add(parts[1] + ":" + parts[2])
    for f in glob.glob(os.path.join(ROOT, "datapacks/*/data/*/tags/item/**/*.json"), recursive=True):
        ns = f.split("/data/")[1].split("/")[0]
        try:
            add_tag(tags, ns + ":" + f.split("/tags/item/")[1][:-5], json.load(open(f)).get("values", []))
        except (OSError, ValueError):
            pass
    return recipes, tags, blocks


def add_tag(tags, name, values):
    for e in values:
        e = e.get("id") if isinstance(e, dict) else e
        if isinstance(e, str):
            tags[name].add(e)


def expand(tags, name, seen=None):
    seen = seen if seen is not None else set()
    out = set()
    for e in tags.get(name, ()):
        if e.startswith("#"):
            if e[1:] not in seen:
                seen.add(e[1:])
                out |= expand(tags, e[1:], seen)
        else:
            out.add(e)
    return out


def slot(ing):
    """An ingredient as 'ns:item' or '#ns:tag', or None when it is several things or a custom type."""
    if isinstance(ing, list):
        if len(ing) != 1:
            return None
        ing = ing[0]
    if isinstance(ing, str):
        return ing
    if not isinstance(ing, dict) or "type" in ing:
        return None
    return ing.get("item") or ("#" + ing["tag"] if "tag" in ing else None)


def result(r):
    res = r.get("result")
    if isinstance(res, dict):
        return res.get("id") or res.get("item"), res.get("count", 1)
    return (res, 1) if isinstance(res, str) else (None, 0)


def grid(r):
    """(ingredient, count) for a uniform 2x2 or 3x3 grid, or for a one-slot recipe (count 1); else None."""
    t = r.get("type", "")
    if not t.endswith(GRID):
        return None
    if "shaped" in t.split(":")[-1] and "shapeless" not in t:
        rows = r.get("pattern", [])
        pat = "".join(rows).replace(" ", "")
        if not rows or len(set(pat)) != 1 or len(pat) not in (1, 4, 9):
            return None
        if len(pat) > 1 and len(rows) * max(len(x) for x in rows) != len(pat):
            return None
        return slot(r.get("key", {}).get(pat[0])), len(pat)
    ings = r.get("ingredients", [])
    if len(ings) not in (1, 4, 9) or len({json.dumps(i, sort_keys=True) for i in ings}) != 1:
        return None
    return slot(ings[0]), len(ings)


def ledger():
    exact, globs = {}, []
    for f in sorted(glob.glob(os.path.join(ROOT, "docs/progression/ledger/*.csv"))):
        with open(f, newline="") as fh:
            for row in csv.DictReader(fh):
                item, change = row.get("item") or "", row.get("change") or ""
                if "*" in item:
                    globs.append((item, change))
                elif item:
                    exact[item] = change
    def change(item):
        if item in exact:
            return exact[item]
        hits = [c for g, c in globs if fnmatch.fnmatch(item, g)]
        return hits[-1] if hits else ""
    return change


def find_packs(recipes, tags, blocks):
    storage = expand(tags, "c:storage_blocks")
    unpack = collections.defaultdict(set)
    packs = []
    for rid, r in recipes.items():
        if not isinstance(r, dict):
            continue
        g = grid(r)
        out, n = result(r)
        if not g or not g[0] or not out:
            continue
        if g[1] == 1:
            unpack[g[0]].add((out, n))
        elif n == 1:
            packs.append((rid, out, g[0], g[1]))
    found = []
    for rid, block, ing, n in packs:
        if block not in blocks:
            continue  # nugget to ingot and the like: not a block
        members = expand(tags, ing[1:]) if ing.startswith("#") else {ing}
        back = any(o == ing or o in members for o, c in unpack.get(block, ()) if c == n)
        if back or (n == 9 and block in storage):
            found.append(dict(recipe=rid, block=block, input=ing, count=n))
    return found


def tier(conf, block, ing):
    if block in conf.get("tier_of", {}):
        return conf["tier_of"][block], "pinned by hand"
    name = ing.lstrip("#").split(":", 1)[-1]
    for t in conf["tiers"]:
        if re.search(t["match"], name):
            return t["tier"], t["why"]
    return "cold", "bundled cold: press and basin"


def press_recipe(p, conf):
    ing = {"tag": p["input"][1:]} if p["input"].startswith("#") else {"item": p["input"]}
    ings = [dict(ing) for _ in range(p["count"])]
    if p["tier"] == "wet":
        ings.append({"type": "neoforge:single", "fluid": "minecraft:water", "amount": conf["wet_binder_mb"]})
    r = {"type": "create:compacting", "ingredients": ings, "results": [{"id": p["block"]}]}
    if HEAT[p["tier"]]:
        r["heat_requirement"] = HEAT[p["tier"]]
    mods = sorted({p["block"].split(":")[0]} | ({p["input"].split(":")[0]} if not p["input"].startswith("#") else set()))
    mods = [m for m in mods if m not in ("minecraft", "c")]
    if mods:
        r["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]
    return r


def press_recipes(live, recipes, conf):
    """For equivalent outputs, reuse the preferred grid's conditions and invert them for its fallback."""
    outputs = {block: press_recipe(p, conf) for block, p in live.items()}
    key = "neoforge:conditions"
    for preferred, fallback in conf.get("conditional_outputs", {}).items():
        if preferred not in live:
            continue  # A missing or retired block must not disable a live alternative.
        grid_id = live[preferred]["recipe"]
        conditions = recipes[grid_id].get(key)
        if not conditions:
            raise ValueError(f"Expected a conditional grid for {preferred}: {grid_id}")
        active = outputs[preferred].setdefault(key, [])
        active.extend(conditions)
        if fallback not in live:
            continue
        if any(live[preferred][k] != live[fallback][k] for k in ("input", "count", "tier")):
            raise ValueError(f"Press inputs or tiers differ for {preferred} and {fallback}")
        outputs[fallback].setdefault(key, []).append({
            "type": "neoforge:not", "value": {"type": "neoforge:and", "values": active}
        })
        live[fallback]["fallback_for"] = preferred
    return outputs


def plan(idx):
    conf = json.load(open(CONF))
    recipes, tags, blocks = load_index(idx)
    change = ledger()
    packs, files = [], {}
    for p in sorted(find_packs(recipes, tags, blocks), key=lambda p: p["recipe"]):
        if any(fnmatch.fnmatch(p["block"], g) for g in conf["not_goods"]):
            continue
        p["tier"], p["why"] = tier(conf, p["block"], p["input"])
        p["live"] = change(p["block"]) not in DEAD and (p["input"].startswith("#") or change(p["input"]) not in DEAD)
        packs.append(p)
    live = {}
    for p in packs:
        if p["live"]:
            live.setdefault(p["block"], p)  # one press recipe per block, from its first grid
    for block, recipe in press_recipes(live, recipes, conf).items():
        ns, path = block.split(":", 1)
        files[os.path.join(OUT, ns, path + ".json")] = recipe
    files[RULE] = {"_comment": "Generated by tools/progression/pressing.py: every packed block is pressed in a basin "
                               "(exile_core:pressing/*), so its 2x2 or 3x3 grid is off. Unpacking by hand stays.",
                   "remove": sorted({p["recipe"] for p in packs})}
    return packs, live, files


def doc(packs, live):
    order = ["cold", "wet", "hot", "superheated"]
    lines = ["# Pressing goods", "",
             "Generated by `tools/progression/pressing.py`; edit `tools/progression/pressing.json`, not this file.", "",
             "Every compressed block is made by a Mechanical Press over a Basin (`create:compacting`), tuned by what it "
             "packs. Unpacking by hand stays. Ian, 2026-12-11.", "",
             "| tier | the basin needs | blocks |", "|---|---|---|"]
    need = {"cold": "nothing: a powered press and a basin", "wet": "a water line (binder)",
            "hot": "a lit blaze burner (Heated)", "superheated": "a blaze burner on a blaze cake (Superheated)"}
    by = collections.Counter(p["tier"] for p in live.values())
    for t in order:
        lines.append(f"| {t} | {need[t]} | {by.get(t, 0)} |")
    lines += ["", f"{len(live)} pressed blocks; {len({p['recipe'] for p in packs})} grid recipes off "
                  f"({sum(1 for p in packs if not p['live'])} of them for cut, merged or hidden blocks).", ""]
    for t in order:
        rows = sorted((p for p in live.values() if p["tier"] == t), key=lambda p: p["block"])
        lines += [f"## {t.capitalize()} ({len(rows)})", "", "| block | from |", "|---|---|"]
        for p in rows:
            when = f" if `{p['fallback_for']}` is unavailable" if "fallback_for" in p else ""
            lines.append(f"| `{p['block']}` | {p['count']} `{p['input']}`{when} |")
        lines.append("")
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--index", default=os.path.join(ROOT, "pack-run/content-index"))
    ap.add_argument("--check", action="store_true", help="write nothing; fail when the committed files differ")
    a = ap.parse_args()
    if not glob.glob(os.path.join(a.index, "*.json")):
        print("index missing:", a.index)
        return 0
    packs, live, files = plan(a.index)
    text = {k: json.dumps(v, indent=2) + "\n" for k, v in files.items()}
    text[DOC] = doc(packs, live)
    stale = [k for k, v in text.items() if not os.path.exists(k) or open(k).read() != v]
    old = set(glob.glob(os.path.join(OUT, "*", "*.json"))) - set(text)
    if a.check:
        for k in stale + sorted(old):
            print("stale:", os.path.relpath(k, ROOT))
        return 1 if stale or old else 0
    for k in old:
        os.remove(k)
    for k in stale:
        os.makedirs(os.path.dirname(k), exist_ok=True)
        with open(k, "w") as fh:
            fh.write(text[k])
    tiers = collections.Counter(p["tier"] for p in live.values())
    print(f"{len(live)} pressed blocks {dict(tiers)}; {len(files[RULE]['remove'])} grids off; "
          f"{len(stale)} files written, {len(old)} removed")
    return 0


if __name__ == "__main__":
    sys.exit(main())
