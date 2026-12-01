#!/usr/bin/env python3
"""Loot that has no purpose goes away (Ian, 2026-12-01): no chest, archaeology, mob or gameplay table rolls an item the
purpose audit finds no job for.

    python3 tools/progression/scrub_purposeless_loot.py [--run PACK_RUN] [--index DIR] [--check]

A post-pass like scrub_gear_loot.py, run after the family generators (regen.sh runs it). The list is
purpose_flags.json beside this file, written by check_purpose.py: every live item nothing uses (no recipe takes it, no
use tag, no system reads it, no `verb:` ledger note). An item whose ledger row is an explicit `keep` stays (someone
settled it; give the row a `verb:` note and the audit stops flagging it). Container tables (chests, barrels,
archaeology, pots, supply crates) also lose found-loot filler, loot_filler.json: things the world hands out anywhere
(cobblestone, sand, cobwebs, poppies, rotten flesh), so finding them advances nothing. Every other flagged item's entries are
removed from the effective loot tables (the pack-run jars' tables with the data pack's over them), so the pool's other
entries take its share; a pool left with no entries goes, and a table left with no pools is written empty.

Left alone: block tables (a block breaking is not loot) and mob-equipment tables (`minecraft:equipment`).
structure_loot.py applies the same list through gen_loot's rules, so a rebuild of the structure tables agrees.

Vanilla content the ledger takes out goes too, from every table (ledger_out; needs the content index): an item a
`minecraft` row cuts or hides is removed, and a merged one becomes its replacement (a found cauldron is Exile Core's).
Block tables included, so a cut block the world placed (a jungle temple's sticky piston, a trial chamber's crafter or
copper bulb, a village crafting table) breaks into nothing and never reaches a hand. A brewed vanilla potion (any
`minecraft:potion` but water and the bases) goes as well: brewing is Exile Core alchemy. Left to drop: vanilla gear
(scrub_gear_loot.py rebuilds it as Tinkers gear first), arrows (skeletons' ammo, which Tinkers bows fire) and spawn eggs.
"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, "tools/pack-audit"))
import no_vanilla_gear as audit  # noqa: E402
import build  # noqa: E402
from repo_paths import CONTENT_INDEX  # noqa: E402

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
FLAGS = os.path.join(HERE, "purpose_flags.json")
FILLER = os.path.join(HERE, "loot_filler.json")
FOUND = ("chest", "archaeology", "archaelogy", "pot", "barrel", "crate", "supply", "treasure", "vault")
SKIP_TYPES = {"minecraft:block", "minecraft:equipment"}
# Namespaces whose cut and hidden ids leave every loot table (other families scrub their own mods' cuts).
LEDGER_OUT_NAMESPACES = {"minecraft"}
# Hidden ids that may still drop: ammo (the gear ledger: skeletons' arrows fire from Tinkers bows).
LOOT_KEEPS = {"minecraft:arrow", "minecraft:tipped_arrow", "minecraft:spectral_arrow"}
UNBREWED = {"minecraft:water", "minecraft:mundane", "minecraft:thick", "minecraft:awkward"}


def purposeless(path: str = FLAGS) -> set:
    """The item ids loot may not roll: flagged by the purpose audit and not an explicit ledger keep."""
    if not os.path.exists(path):
        return set()
    with open(path, encoding="utf-8") as f:
        return {i for i, f_ in json.load(f).items() if f_.get("change") != "keep"}


def filler(path: str = FILLER) -> set:
    """Found-loot filler: ids the world hands out anywhere, cut from container tables only (loot_filler.json)."""
    if not os.path.exists(path):
        return set()
    with open(path, encoding="utf-8") as f:
        return set(json.load(f)["items"])


def ledger_out(index: str = CONTENT_INDEX):
    """(drop, rename): the LEDGER_OUT_NAMESPACES ids the ledger cuts or hides, and merged ones -> their replacement.
    The last row for an id wins, as in build.py; globs need the content index (without it, nothing is returned)."""
    idx = build.load_index(index)
    if idx is None:
        print(f"no content index at {index}: vanilla cuts not scrubbed", file=sys.stderr)
        return set(), {}
    per = {}
    for r in build.read_rows()[0]:
        for i in build.expand(r["item"], idx):
            per[i] = r
    drop, rename = set(), {}
    for i, r in per.items():
        if i.split(":", 1)[0] not in LEDGER_OUT_NAMESPACES or i in LOOT_KEEPS or i.endswith("_spawn_egg") \
                or audit.GEAR.match(i) or r["change"] not in ("cut", "hide", "merge"):
            continue
        if r["change"] == "merge" and build.VALID_ID.fullmatch(r.get("replaced_by") or ""):
            rename[i] = r["replaced_by"]
        else:
            drop.add(i)
    return drop, rename


def brewed(entry: dict) -> bool:
    """A vanilla potion entry that rolls a brewed potion, not water or a base."""
    if entry.get("name") != "minecraft:potion":
        return False
    for fn in entry.get("functions") or []:
        kind = str(fn.get("function", "")).removeprefix("minecraft:")
        if kind == "set_potion":
            potion = fn.get("id")
        elif kind == "set_components":
            comps = fn.get("components") or {}
            c = comps.get("minecraft:potion_contents", comps.get("potion_contents"))
            potion = c if isinstance(c, str) else (c or {}).get("potion")
        else:
            continue
        if potion and (potion if ":" in potion else "minecraft:" + potion) not in UNBREWED:
            return True
    return False


def is_found(tid: str, table: dict) -> bool:
    """A container's table (chest, barrel, archaeology, pot, supply crate), not a mob's or a gameplay one."""
    path = tid.split(":", 1)[1]
    return table.get("type") in ("minecraft:chest", "minecraft:archaeology") or \
        (not path.startswith(("entities/", "entity/")) and any(k in path for k in FOUND))


def scrub(o, drop: set, rename: dict = None, potions: bool = False):
    """A copy of `o` without item entries naming a dropped id (or, with `potions`, rolling a brewed potion), and with
    renamed ids replaced; returns (copy, number changed)."""
    rename = rename or {}
    if isinstance(o, list):
        out, n = [], 0
        for x in o:
            if isinstance(x, dict) and x.get("type") in ("minecraft:item", "item"):
                if x.get("name") in drop or (potions and brewed(x)):
                    n += 1
                    continue
                if x.get("name") in rename:
                    out.append({**x, "name": rename[x["name"]]})
                    n += 1
                    continue
            y, k = scrub(x, drop, rename, potions)
            out.append(y)
            n += k
        return out, n
    if not isinstance(o, dict):
        return o, 0
    changed, total = {}, 0
    for k, v in o.items():
        changed[k], n = scrub(v, drop, rename, potions)
        total += n
    if total and isinstance(changed.get("pools"), list):  # a pool with nothing left to roll goes
        changed["pools"] = [p for p in changed["pools"] if not isinstance(p, dict) or p.get("entries") != []]
    if total and changed.get("type") in ("minecraft:alternatives", "minecraft:group", "minecraft:sequence") \
            and changed.get("children") == []:
        changed = {"type": "minecraft:empty"}
    return changed, total


def main(argv):
    run = argv[argv.index("--run") + 1] if "--run" in argv else os.path.join(ROOT, "pack-run")
    index = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    drop, junk = purposeless(), filler()
    if not drop:
        print(f"no purpose flags ({os.path.relpath(FLAGS, ROOT)}): run check_purpose.py first", file=sys.stderr)
    out, rename = ledger_out(index)
    written = []
    for tid, table in sorted(audit.loot_tables(run).items()):
        if audit.disabled(table) or table.get("type") == "minecraft:equipment":
            continue
        if table.get("type") == "minecraft:block" or "/blocks/" in f"/{tid.split(':', 1)[1]}":
            new, n = scrub(table, out, rename)  # a block breaking is not loot, but a cut block never drops itself
        else:
            new, n = scrub(table, drop | out | (junk if is_found(tid, table) else set()), rename, potions=True)
        if not n:
            continue
        ns, path = tid.split(":", 1)
        written.append(f"{tid}: {n}")
        if "--check" not in argv:
            p = os.path.join(DP, ns, "loot_table", path + ".json")
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w", encoding="utf-8") as f:
                json.dump(new, f, indent=2)
                f.write("\n")
    print("\n".join(written) if written else "OK: no loot table rolls an item with no purpose or a vanilla cut")
    print(f"{len(written)} tables {'would change' if '--check' in argv else 'written'}", file=sys.stderr)
    return 1 if written and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
