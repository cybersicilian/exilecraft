#!/usr/bin/env python3
"""Coins in loot tables by worth, never by act (Ian, 2026-12-01: "coins should not be directly tied to the act").

    python3 tools/progression/coin_worth.py [--check] [PATH ...]

A loot entry that names one coin (`exile_commons:garnet_bead` ... `diamond_bead`) with a count becomes an
`exile_commons:coins` entry worth the same in copper (Exile Commons' CoinLoot), which pays the fewest coins for the
amount it rolls. The amounts stay what each table paid; only the coin kinds come loose from the acts, so a hoard
worth 10,000 copper holds a gold coin at any act and a late chest can pay in silver and copper.

An emerald, which is a gem and never money, becomes coins at 100 copper an emerald (900 a block) at every act, the
rate merchants pay (Ian, 2026-12-01), except in a block's own drops.

Weight, quality, conditions and other functions are kept. An entry whose count can't be scaled (a binomial, an
`add`, a conditional set_count) is left as it is and reported. Coin piles' own block tables stay item drops: a pile
is one kind of coin, and so is a Create Deco coin stack (merged into the piles, #3459). With no PATH it rewrites every loot table in datapacks/exile-progression, our mods' resources
and the structure-loot bases; fixup_datapack.py runs it after every regeneration. --check writes nothing and exits 1
when an entry is left to convert.
"""
import glob, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WORTH = {"exile_commons:garnet_bead": 1, "exile_commons:topaz_bead": 100, "exile_commons:sapphire_bead": 10_000,
         "exile_commons:diamond_bead": 1_000_000}
# An emerald is a gem, never money (README rule 8): in loot it pays what a merchant pays for one, 100 copper, at every
# act (Ian, 2026-12-01: "100 copper everywhere"; exile/merchant_coins/vanilla.json). Not in block tables: ore drops.
EMERALDS = {"minecraft:emerald": 100, "minecraft:emerald_block": 900, "minecraft:emerald_ore": 100,
            "minecraft:deepslate_emerald_ore": 100}
ENTRY = "exile_commons:coins"
KEEP = ("_bead_pile.json", "_coinstack.json")  # a pile's (or coin stack's) block table drops that pile's own beads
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


def money(lo, hi=None, weight=None):
    """A coins entry worth lo..hi copper (hi defaults to lo)."""
    hi = lo if hi is None else hi
    out = {"type": ENTRY, "value": lo if lo == hi else {"type": "minecraft:uniform", "min": lo, "max": hi}}
    if weight is not None:
        out["weight"] = weight
    return out


def worth(entry, rates=None):
    """The coins entry an item entry is worth, or None when it isn't a coin (or, with rates, an item rates prices) or
    can't be converted."""
    rates = WORTH if rates is None else rates
    name = entry.get("name")
    if entry.get("type") not in ("minecraft:item", "item") or not isinstance(name, str) or name not in rates:
        return None
    counts = [f for f in entry.get("functions", []) if f.get("function") in ("minecraft:set_count", "set_count")]
    if len(counts) > 1 or any(f.get("add") or f.get("conditions") for f in counts):
        return None
    value = scaled(counts[0]["count"] if counts else 1, rates[name])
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


def emerald(entry):
    """An emerald (or block or ore) entry as coins at 100 copper an emerald, or None."""
    return worth(entry, EMERALDS)


def convert(o, left=None, emeralds=True):
    """Rewrites coin entries (and, unless emeralds is False, emerald entries) in a loot table in place; returns how many
    changed. Ones it can't convert go in left."""
    rates = {**WORTH, **EMERALDS} if emeralds else WORTH
    n = 0
    if isinstance(o, dict):
        for k, v in o.items():
            if isinstance(v, list):
                for i, e in enumerate(v):
                    if isinstance(e, dict) and isinstance(e.get("name"), str) and e.get("name") in rates:
                        w = worth(e, rates)
                        if w is not None:
                            v[i] = w; n += 1
                            continue
                        if left is not None:
                            left.append(e)
                    n += convert(e, left, emeralds)
            else:
                n += convert(v, left, emeralds)
    elif isinstance(o, list):
        for e in o:
            n += convert(e, left, emeralds)
    return n


def chest_pools(act):
    """A structure chest's money by its place's act, by worth: copper always, a purse worth a silver or more from Act 2,
    a gold coin's worth from 5, a diamond chip's at 8. The amounts grow with the place; the coins follow the amount."""
    lo, hi = {0: (2, 6), 1: (4, 12), 2: (6, 20), 3: (10, 30), 4: (15, 40), 5: (20, 60), 6: (25, 70), 7: (30, 80),
              8: (40, 90)}[min(act, 8)]

    def pool(rate, a, b, chance=None):
        p = {"rolls": 1, "entries": [money(a * rate, b * rate)], "name": "exile_coins"}
        if chance:
            p["conditions"] = [{"condition": "minecraft:random_chance", "chance": round(chance, 2)}]
        return p
    ps = [pool(1, lo, hi)]
    if act >= 2:
        ps.append(pool(100, 1, 1 + act // 2, min(0.2 + 0.1 * act, 0.8)))
    if act >= 5:
        ps.append(pool(10_000, 1, 1 + (act - 5) // 2, 0.1 + 0.05 * (act - 5)))
    if act >= 8:
        ps.append(pool(1_000_000, 1, 1, 0.1))
    return ps


def in_blocks(path):
    """A block's own drops (an emerald ore drops its emerald), where emeralds stay."""
    return "/loot_table/blocks/" in path.replace(os.sep, "/")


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
        n = convert(tbl, left, emeralds=not in_blocks(p))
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
