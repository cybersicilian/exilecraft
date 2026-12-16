#!/usr/bin/env python3
"""Money in loot tables: finds pay by worth, mobs pay from one hook, bosses name their beads.

    python3 tools/progression/coin_worth.py [--check] [PATH ...]

Finds (chests, pots, digs, gifts and the like; Ian, 2026-12-01: "coins should not be directly tied to the act"): a
loot entry that names one coin (`exile_commons:garnet_bead` ... `diamond_bead`) with a count becomes an
`exile_commons:coins` entry worth the same in copper (Exile Commons' CoinLoot), which pays the fewest coins for the
amount it rolls. The amounts stay what each table paid; only the coin kinds come loose from the acts, so a hoard
worth 10,000 garnets holds a sapphire bead at any act and a late chest can pay in topaz and garnets.

An emerald, which is a gem and never money, becomes coins at 100 copper an emerald (900 a block) at every act, the
rate merchants pay (Ian, 2026-12-01), except in a block's own drops.

Weight, quality, conditions and other functions are kept. An entry whose count can't be scaled (a binomial, an
`add`, a conditional set_count) is left as it is and reported. Coin piles' own block tables stay item drops: a pile
is one kind of coin, and so is a Create Deco coin stack (merged into the piles, #3459).

Mobs (a table under `loot_table/entities/`; Ian, 2026-12-14: "every mob should have a bead reward like terraria's
coin rewards", #3487): no mob's loot table carries its money. Every hostile mob a player kills is paid by Exile
Commons' one hook (CoinDrops, the table `exile/bead_drops/drops.json`, the rules BeadDrops), so a mob table's money
entry (a by-worth `exile_commons:coins`, a bead, an emerald) is taken out, or the mob would be paid twice. Where
other entries share its pool it leaves an empty entry of its weight, so their odds stay; a pool it was alone in goes.

Bosses (Ian, 2026-12-13: "beads are correct", then "Yep, we ditched coins. We're on beads"; there are no gold or
platinum coin sizes, #3485): a boss's reward is a count of whole beads, named in its own table, and the hook leaves
it alone. Who pays its own beads is the entity tag `#exile_commons:pays_own_beads` (own()), which holds every `boss`
mob row of docs/progression/ledger/bosses.csv, any mod's, and the hunt's monsters. In such a table a by-worth entry
becomes the beads it was worth (60,000 to 100,000 copper is 6 to 10 sapphire beads), an emerald a topaz bead, and
bead entries stay. The boss tables of our own mods (boss_tables()) are never rewritten, only checked.

With no PATH it rewrites every loot table in datapacks/exile-progression, our mods' resources and the
structure-loot bases; fixup_datapack.py runs it after every regeneration. --check writes nothing and exits 1 when an
entry is left to convert: a mob table that pays by worth or names beads it has no right to, a boss that pays by
worth, a ledger boss missing from the tag, or a bead drop table that differs from the rules' built-in one.
"""
import glob, json, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WORTH = {"exile_commons:garnet_bead": 1, "exile_commons:topaz_bead": 100, "exile_commons:sapphire_bead": 10_000,
         "exile_commons:diamond_bead": 1_000_000}
# An emerald is a gem, never money (README rule 8): in loot it pays what a merchant pays for one, 100 copper, at every
# act (Ian, 2026-12-01: "100 copper everywhere"; exile/merchant_coins/vanilla.json). Not in block tables: ore drops.
EMERALDS = {"minecraft:emerald": 100, "minecraft:emerald_block": 900, "minecraft:emerald_ore": 100,
            "minecraft:deepslate_emerald_ore": 100}
ENTRY = "exile_commons:coins"
# A boss's reward is a count of whole beads, named in its own table (Ian, 2026-12-13, #3485): never rolled as a worth,
# which would pay a Warden's 10 to 16 diamond beads as some odd sum of all four.
# These four must exist and pay beads; the ledger adds every other boss of ours (boss_tables), which may pay none.
BOSS_REWARDS = tuple("exile_frontier/loot_table/entities/" + n + ".json"
                     for n in ("warden", "the_wither", "ender_dragon", "keeper_reward"))
# Fights the ledger does not list as a `boss` mob row but whose tables are a boss's reward: the three Echoes, and the
# Foundry Keeper's vault, which holds each fighter's share of its reward (#1482).
BOSS_EXTRA = tuple("exile_frontier/loot_table/entities/" + n + ".json"
                   for n in ("remembered_fall", "broken_chord", "first_voice")) + (
    "exile_frontier/loot_table/vaults/foundry_keeper.json",)
LEDGER = "docs/progression/ledger/bosses.csv"
# Who pays its own beads (the hook skips these, with #c:bosses): every ledger boss and the hunt's monsters.
OWN_TAG = "mods/exile-commons/src/main/resources/data/exile_commons/tags/entity_type/pays_own_beads.json"
# The hook's table and the rules' built-in copy of it, which must agree.
DROPS = "mods/exile-commons/src/main/resources/data/exile_commons/exile/bead_drops/drops.json"
RULES = "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/economy/BeadDrops.java"
# Tables under entities/ that are no creature's death: the Questing Ram's reward for its wool is a find.
NOT_MOBS = ("twilightforest/loot_table/entities/questing_ram_reward_blocks.json",)
BEADS = sorted(WORTH.items(), key=lambda kv: -kv[1])


def boss_tables():
    """The loot tables that are a boss's own reward in our mods, as path suffixes: BOSS_REWARDS, BOSS_EXTRA and every
    `boss` row of the ledger whose mob is ours (`mob:exile_<mod>:<name>`). Ian, 2026-12-13: every one pays in beads."""
    import csv
    out = list(BOSS_REWARDS + BOSS_EXTRA)
    try:
        with open(os.path.join(ROOT, LEDGER), encoding="utf-8", newline="") as f:
            for row in csv.reader(f):
                if len(row) > 3 and row[3] == "boss" and row[1].startswith("mob:exile_"):
                    _, ns, name = row[1].split(":", 2)
                    suffix = f"{ns}/loot_table/entities/{name}.json"
                    if suffix not in out:
                        out.append(suffix)
    except OSError:
        pass
    return tuple(out)


# a pile's (or coin stack's) block table drops that pile's own beads; a boss's reward table names its beads
KEEP = ("_bead_pile.json", "_coinstack.json") + boss_tables()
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


def ledger_bosses():
    """Every `boss` mob row of the ledger, any mod's, as entity ids."""
    import csv
    out = []
    try:
        with open(os.path.join(ROOT, LEDGER), encoding="utf-8", newline="") as f:
            for row in csv.reader(f):
                if len(row) > 3 and row[3] == "boss" and row[1].startswith("mob:"):
                    out.append(row[1][len("mob:"):])
    except OSError:
        pass
    return out


def own():
    """The entity ids whose own loot table pays their beads: #exile_commons:pays_own_beads and the ledger's bosses."""
    out = set(ledger_bosses())
    try:
        for v in json.load(open(os.path.join(ROOT, OWN_TAG), encoding="utf-8")).get("values", []):
            v = v if isinstance(v, str) else v.get("id", "")
            if v and not v.startswith("#"):
                out.add(v)
    except (OSError, ValueError):
        pass
    return out


def mob_id(path):
    """The creature a loot table path is the death of (`<ns>:<name>`), or None when it is no mob's table."""
    p = path.replace(os.sep, "/")
    if "/loot_table/entities/" not in p or p.endswith(NOT_MOBS):
        return None
    ns = p.split("/loot_table/entities/")[0].rsplit("/", 1)[-1]
    return ns + ":" + p.split("/loot_table/entities/")[1][:-len(".json")]


def bounds(value):
    """(lo, hi) of a constant or uniform number provider in whole numbers, or None."""
    if isinstance(value, dict) and value.get("type", "minecraft:uniform" if "min" in value else None) in (
            "minecraft:constant", "constant"):
        value = value.get("value")
    if isinstance(value, (int, float)):
        lo = hi = value
    elif isinstance(value, dict) and value.get("type", "minecraft:uniform") in ("minecraft:uniform", "uniform"):
        lo, hi = value.get("min"), value.get("max")
    else:
        return None
    if not all(isinstance(n, (int, float)) and n == int(n) and n >= 0 for n in (lo, hi)) or hi < lo or hi == 0:
        return None
    return int(lo), int(hi)


def beads(entry):
    """A by-worth entry as the bead item entry it was worth: the biggest bead that counts both ends in whole beads
    (60,000 to 100,000 copper is 6 to 10 sapphire beads). None when it isn't by-worth or doesn't come out whole."""
    if entry.get("type") != ENTRY:
        return None
    b = bounds(entry.get("value"))
    if b is None:
        return None
    lo, hi = b
    for name, each in BEADS:
        if lo % each == 0 and hi % each == 0 and (lo >= each or lo == 0):
            lo, hi = lo // each, hi // each
            count = lo if lo == hi else {"type": "minecraft:uniform", "min": lo, "max": hi}
            out = {"type": "minecraft:item", "name": name}
            out.update({k: v for k, v in entry.items() if k not in ("type", "value", "functions")})
            fs = ([] if count == 1 else [{"function": "minecraft:set_count", "count": count}]) + entry.get("functions", [])
            if fs:
                out["functions"] = fs
            return out
    return None


def is_money(entry, emeralds=True):
    """A loot entry that is money: by-worth coins, a bead, or (unless emeralds is False) an emerald."""
    if not isinstance(entry, dict):
        return False
    if entry.get("type") == ENTRY:
        return True
    name = entry.get("name")
    return entry.get("type") in ("minecraft:item", "item") and isinstance(name, str) and (
        name in WORTH or (emeralds and name in EMERALDS))


def strip_money(tbl):
    """Takes every money entry out of a mob's table (the bead drop hook pays the mob); returns how many went. Where
    other entries share the pool or group, an empty entry of the same weight stands in, so their odds stay; a pool
    left with nothing to roll goes."""
    n = 0

    def clean(entries):
        nonlocal n
        out = []
        for e in entries:
            if is_money(e):
                n += 1
                out.append(None)
                continue
            if isinstance(e, dict) and isinstance(e.get("children"), list):
                e["children"] = [c for c in clean(e["children"]) if c is not None]
                if not e["children"]:
                    out.append(None)
                    continue
            out.append(e)
        if all(e is None for e in out):
            return []
        kept = []
        for was, e in zip(entries, out):
            if e is not None:
                kept.append(e)
            elif isinstance(was, dict) and is_money(was):
                kept.append({"type": "minecraft:empty", **({"weight": was["weight"]} if "weight" in was else {})})
        return kept

    if isinstance(tbl, dict) and isinstance(tbl.get("pools"), list):
        pools = []
        for pool in tbl["pools"]:
            if isinstance(pool, dict) and isinstance(pool.get("entries"), list):
                before = n
                pool["entries"] = clean(pool["entries"])
                if n > before and not pool["entries"]:
                    continue
            pools.append(pool)
        tbl["pools"] = pools
    return n


def own_beads(o, left=None):
    """In a table that pays its own beads (a boss's), every by-worth entry becomes the beads it was worth and an
    emerald a topaz bead; bead entries stay. Returns how many changed; ones that don't come out whole go in left."""
    n = 0
    if isinstance(o, dict):
        for v in o.values():
            if isinstance(v, list):
                for i, e in enumerate(v):
                    if isinstance(e, dict) and (e.get("type") == ENTRY or e.get("name") in EMERALDS and is_money(e)):
                        b = beads(e if e.get("type") == ENTRY else (worth(e, EMERALDS) or {}))
                        if b is not None:
                            v[i] = b; n += 1
                            continue
                        if left is not None:
                            left.append(e)
                    n += own_beads(e, left)
            else:
                n += own_beads(v, left)
    elif isinstance(o, list):
        for e in o:
            n += own_beads(e, left)
    return n


def rewrite(tbl, path, left=None, owners=None):
    """Puts one loot table's money right, in place, by what the table is: a boss's (or any creature's that pays its
    own beads) names beads, any other mob's holds no money, and a find pays by worth. Returns how many entries
    changed. The generators' pool file (boss_pools.json) is boss pools keyed by table id."""
    owners = own() if owners is None else owners
    if path.replace(os.sep, "/").endswith(("/boss_pools.json",) + KEEP):
        return own_beads(tbl, left)   # a boss's reward (the Keeper's vault too) or a pile's own drops, named by path
    mob = mob_id(path)
    if mob is None:
        return convert(tbl, left, emeralds=not in_blocks(path))
    return own_beads(tbl, left) if mob in owners else strip_money(tbl)


def chest_pools(act):
    """A structure chest's money by its place's act, by worth: garnets always, a purse worth a topaz bead or more from
    Act 2, a sapphire bead's worth from 5, a diamond bead's at 8. The amounts grow with the place; the coins follow the amount.
    The Wake (Act 0) and the Settling (Acts 1-2) pay about one kill a chest (Ian's Q6, 2026-12-16; they paid a third of one)."""
    lo, hi = {0: (4, 12), 1: (8, 24), 2: (8, 24), 3: (10, 30), 4: (15, 40), 5: (20, 60), 6: (25, 70), 7: (30, 80),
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


def boss_rewards():
    """What is wrong with the boss reward tables: none of our bosses' tables pays by worth, and the four in BOSS_REWARDS
    must exist and pay at least one bead by name (a boss with no money in its table is fine)."""
    out = []
    for suffix in boss_tables():
        found = glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data", suffix))
        if not found and suffix in BOSS_REWARDS:
            out.append(f"boss reward table missing: {suffix}")
        for p in found:
            text = open(p, encoding="utf-8").read()
            rel = os.path.relpath(p, ROOT)
            if '"' + ENTRY + '"' in text:
                out.append(f"boss reward pays by worth, not in beads: {rel}")
            if suffix in BOSS_REWARDS and not any('"' + bead + '"' in text for bead in WORTH):
                out.append(f"boss reward pays no beads: {rel}")
    return out


def mob_money():
    """What is wrong around the mobs' bead drops: a ledger boss the tag lacks (the hook would pay it on top of its
    table), and a shipped drop table that differs from the rules' built-in one."""
    out = []
    try:
        tag = {v if isinstance(v, str) else v.get("id") for v in
               json.load(open(os.path.join(ROOT, OWN_TAG), encoding="utf-8")).get("values", [])}
    except (OSError, ValueError):
        return [f"missing or unreadable: {OWN_TAG}"]
    for boss in ledger_bosses():
        if boss not in tag:
            out.append(f"a ledger boss is not in #exile_commons:pays_own_beads (the hook would pay it too): {boss}")
    try:
        drops = json.load(open(os.path.join(ROOT, DROPS), encoding="utf-8"))
        java = open(os.path.join(ROOT, RULES), encoding="utf-8").read()
    except (OSError, ValueError):
        return out + [f"missing or unreadable: {DROPS} or {RULES}"]
    default = re.search(r"DEFAULT = new Table\(\s*List\.of\(([^)]*)\),\s*Map\.of\(([^)]*)\),\s*"
                        r"new Unlisted\(([^)]*)\),\s*([^,]+),\s*([^)]+)\);", java)
    if not default:
        return out + [f"BeadDrops.DEFAULT not found in {RULES}"]

    def number(text):
        """A Java number literal, or one divided by another (1.0 / 3)."""
        parts = [float(t.strip().rstrip("L")) for t in text.split("/")]
        return parts[0] if len(parts) == 1 else parts[0] / parts[1]
    acts = [int(number(t)) for t in default.group(1).split(",")]
    pairs = [t.strip() for t in default.group(2).split(",")]
    roles = {pairs[i].strip('"'): float(number(pairs[i + 1])) for i in range(0, len(pairs), 2)}
    unlisted = [float(number(t)) for t in default.group(3).split(",")]
    elite, spread = float(number(default.group(4))), float(number(default.group(5)))
    u = drops.get("unlisted", {})
    same = (drops.get("acts") == acts and {k: float(v) for k, v in drops.get("roles", {}).items()} == roles
            and [float(u.get(k, -1)) for k in ("health_per_common", "min", "max")] == unlisted
            and float(drops.get("elite", -1)) == elite and abs(float(drops.get("spread", -1)) - spread) < 1e-9)
    if not same:
        out.append(f"the bead drop table differs from BeadDrops.DEFAULT: {DROPS}")
    return out


def main(argv):
    check = "--check" in argv
    files, entries, stuck = 0, 0, []
    owners = own()
    for p in paths([a for a in argv if a != "--check"]):
        try:
            text = open(p, encoding="utf-8").read()
            tbl = json.loads(text)
        except Exception:
            continue
        left = []
        n = rewrite(tbl, p, left, owners)
        stuck += [(p, e) for e in left]
        if n:
            files += 1; entries += n
            if not check:
                open(p, "w", encoding="utf-8").write(dumped(tbl, text))
    for p, e in stuck:
        print(f"left as it is (the amount can't be converted): {os.path.relpath(p, ROOT)}: {json.dumps(e)}")
    verb = "would convert" if check else "converted"
    print(f"{verb} {entries} money entries in {files} files")
    lost = boss_rewards() + mob_money() if check else []
    for line in lost:
        print(line)
    return 1 if check and (entries or lost or stuck) else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
