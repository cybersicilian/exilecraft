#!/usr/bin/env python3
"""Coins in loot tables by worth, never by act (Ian, 2026-12-01: "coins should not be directly tied to the act").

    python3 tools/progression/coin_worth.py [--check] [PATH ...]

A loot entry that names one coin (`exile_commons:copper_coin` ... `diamond_chip`) with a count becomes an
`exile_commons:coins` entry worth the same in copper (Exile Commons' CoinLoot), which pays the fewest coins for the
amount it rolls. The amounts stay what each table paid; only the coin kinds come loose from the acts, so a hoard
worth 10,000 copper holds a gold coin at any act and a late chest can pay in silver and copper.

Weight, quality, conditions and other functions are kept. An entry whose count can't be scaled (a binomial, an
`add`, a conditional set_count) is left as it is and reported. Coin piles' own block tables stay item drops: a pile
is one kind of coin. With no PATH it rewrites every loot table in datapacks/exile-progression, our mods' resources
and the structure-loot bases; fixup_datapack.py runs it after every regeneration. --check writes nothing and exits 1
when an entry is left to convert.
"""
import glob, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WORTH = {"exile_commons:copper_coin": 1, "exile_commons:silver_coin": 100, "exile_commons:gold_coin": 10_000,
         "exile_commons:diamond_chip": 1_000_000}
ENTRY = "exile_commons:coins"
KEEP = ("_coin_pile.json",)  # a pile's block table drops that pile's own coins
GLOBS = ["datapacks/exile-progression/data/*/loot_table/**/*.json", "mods/*/src/main/resources/data/*/loot_table/**/*.json",
         "tools/progression/structure_loot_bases/**/*.json", "tools/progression/generators/bosses/structures/**/*.json",
         "tools/progression/generators/magic/boss_pools.json"]


def scaled(n, k):
    """A number provider times k, or None when it can't be scaled exactly."""
    if isinstance(n, (int, float)):
        return round(n * k)
    if not isinstance(n, dict):
        return None
    t = n.get("type", "minecraft:uniform" if "min" in n else None)
    if t in ("minecraft:constant", "constant") and isinstance(n.get("value"), (int, float)):
        return round(n["value"] * k)
    if t in ("minecraft:uniform", "uniform"):
        lo, hi = scaled(n.get("min"), k), scaled(n.get("max"), k)
        if lo is None or hi is None:
            return None
        return lo if lo == hi else {"type": "minecraft:uniform", "min": lo, "max": hi}
    return None


def worth(entry):
    """The coins entry an item entry is worth, or None when it isn't a coin or can't be converted."""
    name = entry.get("name")
    if entry.get("type") not in ("minecraft:item", "item") or not isinstance(name, str) or name not in WORTH:
        return None
    counts = [f for f in entry.get("functions", []) if f.get("function") in ("minecraft:set_count", "set_count")]
    if len(counts) > 1 or any(f.get("add") or f.get("conditions") for f in counts):
        return None
    value = scaled(counts[0]["count"] if counts else 1, WORTH[name])
    if value is None:
        return None
    out = {"type": ENTRY, "value": value}
    for k, v in entry.items():
        if k not in ("type", "name", "functions"):
            out[k] = v
    rest = [f for f in entry.get("functions", []) if f not in counts]
    if rest:
        out["functions"] = rest
    return out


def convert(o, left=None):
    """Rewrites coin entries in a loot table in place; returns how many changed. Ones it can't convert go in left."""
    n = 0
    if isinstance(o, dict):
        for k, v in o.items():
            if isinstance(v, list):
                for i, e in enumerate(v):
                    if isinstance(e, dict) and isinstance(e.get("name"), str) and e.get("name") in WORTH:
                        w = worth(e)
                        if w is not None:
                            v[i] = w; n += 1
                            continue
                        if left is not None:
                            left.append(e)
                    n += convert(e, left)
            else:
                n += convert(v, left)
    elif isinstance(o, list):
        for e in o:
            n += convert(e, left)
    return n


def dumped(tbl, text):
    """The table in the file's own style: indented or on one line, escaped or not, with or without a last newline."""
    out = json.dumps(tbl, indent=2 if "\n" in text.rstrip("\n") else None, ensure_ascii="\\u" in text)
    return out + ("\n" if text.endswith("\n") else "")


def paths(args):
    if args:
        return args
    out = []
    for g in GLOBS:
        out += glob.glob(os.path.join(ROOT, g), recursive=True)
    return sorted(p for p in out if not p.endswith(KEEP))


def main(argv):
    check = "--check" in argv
    files, entries, stuck = 0, 0, []
    for p in paths([a for a in argv if a != "--check"]):
        try:
            text = open(p, encoding="utf-8").read()
            tbl = json.loads(text)
        except Exception:
            continue
        left = []
        n = convert(tbl, left)
        stuck += [(p, e) for e in left]
        if n:
            files += 1; entries += n
            if not check:
                open(p, "w", encoding="utf-8").write(dumped(tbl, text))
    for p, e in stuck:
        print(f"left as a coin item (count can't be scaled): {os.path.relpath(p, ROOT)}: {json.dumps(e)}")
    verb = "would convert" if check else "converted"
    print(f"{verb} {entries} coin entries in {files} files")
    return 1 if check and entries else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
