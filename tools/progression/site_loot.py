#!/usr/bin/env python3
"""A built place's loot, from the whole pack: what each kind of room there holds, as groups of the items the progression
ledger keeps by that room's act.

    python3 tools/progression/site_loot.py [--index INDEX_DIR] [--check] [SITE ...]

Each SITE is tools/progression/site_loot/SITE.json (default: every one). It names a mod's data folder and:

  groups   what goes together: item ids or globs over the ledger (`include`, `exclude`), how many (`count`), and
           `window`, the acts below the table's own still worth finding (none: every act up to it)
  special  groups no plain item can be: loot entries written out (a rolled scroll, a rolled gem) and the mods they need
  tables   each chest table's `act` and pools: how many `rolls`, or the `chance` of one, over weighted groups. `coins`
           multiplies the act's money (coin_worth.chest_pools; default 1, 0 for none)

A group becomes an item tag of optional entries (an id no mod registers is skipped) and a nested table that rolls it,
so a missing mod never fails a chest; a special group is a nested table that loads only with its mods. The same rules
as structure_loot.py decide an item: no vanilla gear, emeralds or XP bottles, nothing cut, hidden, merged, of a later
act, or that the purpose audit finds no use for. structure_loot.py leaves our own mods' tables alone, so these are
written here. --check writes nothing and exits 1 when a file is missing or out of date.
"""
import fnmatch, glob, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import coin_worth  # noqa: E402
import structure_loot as S  # noqa: E402
from repo_paths import CONTENT_INDEX  # noqa: E402

G, ROOT = S.G, S.ROOT
SITES = os.path.join(HERE, "site_loot")
NEVER = G.EMERALD | {"experience_bottle", "air"}
COINS = S.COINS
# Ledger rows that are an item's model, not an item of its own.
MODEL = re.compile(r"/|_(gui|held|inventory|loading|filled|using|blocking|idle|bound|in_hand|dyed|broken|empty_map|"
                   r"pulling_\d+|holding_\d+|\d{2,3})$|_held_|^handheld$|^air$|spawn_egg|^template_")
UNROLLED = {"apotheosis:gem", "irons_spellbooks:scroll", "minecraft:potion", "minecraft:filled_map", "minecraft:written_book",
            "minecraft:enchanted_book", "minecraft:suspicious_stew", "irons_spellbooks:furled_map", "exile_core:draught",
            "exile_core:recipe_card", "exile_core:deck_card", "exile_core:head_mug"}


def usable(registered):
    """The items loot may hold: id -> act."""
    out = {}
    for i, (act, change) in G.LEDGER.items():
        ns, path = i.split(":", 1)
        if change in ("cut", "hide", "merge") or act < 0 or i in UNROLLED or i in COINS or (registered and i not in registered):
            continue
        if ns == "minecraft" and path in NEVER or MODEL.search(path) or G.is_gear(i) or i in G.NO_PURPOSE:
            continue
        out[i] = act
    return out


def members(group, act, items):
    lo = act - group["window"] if "window" in group else 0
    hits = {i for g in group["include"] for i in fnmatch.filter(items, g) if lo <= items[i] <= act}
    gone = {i for g in group.get("exclude", ()) for i in fnmatch.filter(hits, g)}
    return sorted(hits - gone)


def uniform(v):
    return v if isinstance(v, int) else v[0] if v[0] == v[1] else {"type": "minecraft:uniform", "min": v[0], "max": v[1]}


def build(site, items):
    """Every file of a site: path -> JSON, and each table's problems."""
    cfg = json.load(open(os.path.join(SITES, site + ".json"), encoding="utf-8"))
    ns = os.path.basename(cfg["data"])
    files, bad, used, found = {}, [], set(), set()

    def nested(name, act):
        used.add(name)
        if name in cfg["special"]:
            sp = cfg["special"][name]
            key = f"site/{site}/{name}"
            files[f"loot_table/{key}.json"] = {
                "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": m} for m in sp["needs"]],
                "type": "minecraft:chest", "pools": [{"rolls": 1, "entries": sp["entries"]}]}
            return f"{ns}:{key}"
        g = cfg["groups"][name]
        ids = members(g, act, items)
        if not ids:
            bad.append(f"{site}: group {name} has nothing at act {act}")
            return None
        found.update(ids)
        key = f"site/{site}/{name}_act{act}"
        files[f"tags/item/{key}.json"] = {"values": [{"id": i, "required": False} for i in ids]}
        entry = {"type": "minecraft:tag", "name": f"{ns}:{key}", "expand": True}
        if g.get("count", [1, 1]) != [1, 1]:
            entry["functions"] = [{"function": "minecraft:set_count", "count": uniform(g["count"])}]
        files[f"loot_table/{key}.json"] = {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [entry]}]}
        return f"{ns}:{key}"

    for table, t in cfg["tables"].items():
        pools = []
        for p in t["pools"]:
            entries = [{"type": "minecraft:loot_table", "value": key, "weight": w} for name, w in p["groups"].items()
                       if (key := nested(name, t["act"]))]
            pool = {"rolls": uniform(p.get("rolls", 1)), "entries": entries}
            if "chance" in p:
                pool["conditions"] = [{"condition": "minecraft:random_chance", "chance": p["chance"]}]
            pools.append(pool)
        k = t.get("coins", 1)
        for c in coin_worth.chest_pools(t["act"]) if k else []:
            for e in c["entries"]:
                e["value"] = coin_worth.scaled(e["value"], k)
            pools.append(c)
        files[f"loot_table/chests/{table}.json"] = {"type": "minecraft:chest", "pools": pools}
    for name in sorted(set(cfg["groups"]) - used):
        bad.append(f"{site}: group {name} is in no table")
    return os.path.join(ROOT, cfg["data"]), files, bad, found


def main(argv):
    check = "--check" in argv
    index = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    G.load_ledger(S.LEDGER)
    items = usable(set(S.registered(index)))
    sites = [a for n, a in enumerate(argv) if not a.startswith("--") and (n == 0 or argv[n - 1] != "--index")]
    status = 0
    for site in sites or sorted(os.path.basename(p)[:-5] for p in glob.glob(os.path.join(SITES, "*.json"))):
        data, files, bad, found = build(site, items)
        stale = []
        owned = [p for d in ("loot_table", "tags/item") for p in glob.glob(os.path.join(data, d, "site", site, "*.json"))]
        for p in owned:
            if os.path.relpath(p, data) not in files:
                stale.append(os.path.relpath(p, data))
                if not check:
                    os.remove(p)
        for rel, body in files.items():
            path, text = os.path.join(data, rel), json.dumps(body, indent=2) + "\n"
            if not os.path.exists(path) or open(path, encoding="utf-8").read() != text:
                stale.append(rel)
                if not check:
                    os.makedirs(os.path.dirname(path), exist_ok=True)
                    open(path, "w", encoding="utf-8").write(text)
        for b in bad + ([f"{site}: {r} is out of date" for r in stale] if check else []):
            print("FAIL", b)
        status |= bool(bad or (check and stale))
        print(f"{site}: {len(files)} files, {len(found)} different items from {len({i.split(':')[0] for i in found})} mods")
    return int(status)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
