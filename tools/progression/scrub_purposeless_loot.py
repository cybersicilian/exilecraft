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

Every other mod's cuts and merges leave loot the same way (rule 9, #1640): a merged item becomes its replacement and a
cut one goes, unless loot_heirs.json names the kept item that takes its place in loot (a snail's goo is a slime ball).
A merge into an item of a later act (the gold backpack into the diamond one) is a grade up: outside block tables that
entry goes too, as in gen_loot.py's LOOT_MERGE_MODS.
A hidden mod item may still drop. The block table of a mod's cut block is left alone (the block reaches no hand). A
table of one of our own mods is never overridden: the tool names its source file, which is where it is fixed.
"""
import functools, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, "tools/pack-audit"))
import no_vanilla_gear as audit  # noqa: E402
import build  # noqa: E402
from repo_paths import CONTENT_INDEX, PACK_RUN  # noqa: E402

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
FLAGS = os.path.join(HERE, "purpose_flags.json")
FILLER = os.path.join(HERE, "loot_filler.json")
FOUND = ("chest", "archaeology", "archaelogy", "pot", "barrel", "crate", "supply", "treasure", "vault")
SKIP_TYPES = {"minecraft:block", "minecraft:equipment"}
HEIRS = os.path.join(HERE, "loot_heirs.json")
# Namespaces whose hidden ids leave every loot table too, and whose cut blocks break into nothing. Cut and merged ids
# of every namespace leave loot.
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


def heirs(path: str = HEIRS) -> dict:
    """Cut or merged id -> the kept item that takes its place in loot, or "" for one that only goes (loot_heirs.json)."""
    if not os.path.exists(path):
        return {}
    with open(path, encoding="utf-8") as f:
        return json.load(f)["heirs"]


@functools.lru_cache(maxsize=None)
def heir_components(path: str = HEIRS) -> dict:
    """Cut id -> the data components its heir is given in loot, for an heir that is one item of many by its components
    (a draught is exile_core:draught with its brew; loot_heirs.json "components", #2613)."""
    if not os.path.exists(path):
        return {}
    with open(path, encoding="utf-8") as f:
        return json.load(f).get("components", {})


def ledger_out(index: str = CONTENT_INDEX):
    """(drop, rename, cut, unsettled, grade_up): ids the ledger takes out of loot, merged (or inherited) ones -> their
    replacement, every cut id, merged ids whose replacement is neither an item nor a tag and that loot_heirs.json
    doesn't settle, and merged ids whose replacement is of a later act (a grade up: as loot they go, see main). The last row for an id wins, as in build.py; globs need the content index (without it, nothing is
    returned)."""
    idx = build.load_index(index)
    if idx is None:
        print(f"no content index at {index}: ledger cuts not scrubbed", file=sys.stderr)
        return set(), {}, set(), set(), set()
    per = {}
    for r in build.read_rows()[0]:
        for i in build.expand(r["item"], idx):
            per[i] = r
    heir = heirs()
    drop, rename, cut, unsettled, grade_up = set(), {}, set(), set(), set()
    for i, r in per.items():
        change, vanilla = r["change"], i.split(":", 1)[0] in LEDGER_OUT_NAMESPACES
        if change == "cut":
            cut.add(i)
        if i in LOOT_KEEPS or i.endswith("_spawn_egg") or audit.GEAR.match(i) \
                or change not in (("cut", "hide", "merge") if vanilla else ("cut", "merge")):
            continue
        to = heir.get(i)
        if to is None and change == "merge":
            to = r.get("replaced_by") or ""
            if to.startswith("#") and not vanilla:
                continue   # merged into a tag: Almost Unified's material, which it swaps in loot itself
            if not build.VALID_ID.fullmatch(to):
                to = ""
                if not vanilla:
                    unsettled.add(i)
        for _ in range(4):   # a replacement that was merged on in turn
            nxt = per.get(to, {})
            if nxt.get("change") != "merge" or not build.VALID_ID.fullmatch(heir.get(to) or nxt.get("replaced_by") or ""):
                break
            to = heir.get(to) or nxt["replaced_by"]
        if to and per.get(to, {}).get("change") not in ("cut", "merge"):
            rename[i] = to
            if not vanilla and i not in heir and _act(per.get(to)) > _act(r):
                grade_up.add(i)
        else:
            drop.add(i)
    return drop, rename, cut, unsettled, grade_up


def _act(row) -> int:
    act = (row or {}).get("act") or ""
    return int(act) if act.isdigit() else 0


def _names(o):
    """Every item id an item entry of a table names."""
    if isinstance(o, list):
        for x in o:
            yield from _names(x)
    elif isinstance(o, dict):
        if o.get("type") in ("minecraft:item", "item") and isinstance(o.get("name"), str):
            yield o["name"]
        for v in o.values():
            yield from _names(v)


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
    given = heir_components() if rename else {}
    if isinstance(o, list):
        out, n = [], 0
        for x in o:
            if isinstance(x, dict) and x.get("type") in ("minecraft:item", "item"):
                if x.get("name") in drop or (potions and brewed(x)):
                    n += 1
                    continue
                if x.get("name") in rename:
                    y = {**x, "name": rename[x["name"]]}
                    if x["name"] in given:
                        y["functions"] = [*x.get("functions", []),
                                          {"function": "minecraft:set_components", "components": given[x["name"]]}]
                    out.append(y)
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


def rules(index: str = CONTENT_INDEX):
    """(settle, ledger): settle(tid, table) -> (the table as this pass leaves it, entries changed), and the ledger_out
    tuple it reads. structure_loot.py runs settle on what it builds, so a rebuilt table is already what this pass leaves."""
    drop, junk = purposeless(), filler()
    if not drop:
        print(f"no purpose flags ({os.path.relpath(FLAGS, ROOT)}): run check_purpose.py first", file=sys.stderr)
    ledger = out, rename, cut, _, grade_up = ledger_out(index)
    vanilla_out = {i for i in out if i.split(":", 1)[0] in LEDGER_OUT_NAMESPACES}
    vanilla_rename = {i: to for i, to in rename.items() if i.split(":", 1)[0] in LEDGER_OUT_NAMESPACES}
    same_grade = {i: to for i, to in rename.items() if i not in grade_up}

    def settle(tid, table):
        ns, path = tid.split(":", 1)
        if table.get("type") == "minecraft:block" or "/blocks/" in f"/{path}":
            # a block breaking is not loot, but a cut block never drops itself; a mod's cut block is left as it is
            own_cut = ns not in LEDGER_OUT_NAMESPACES and f"{ns}:{path.split('/')[-1]}" in cut
            return scrub(table, vanilla_out if own_cut else out, vanilla_rename if own_cut else rename)
        # a merge into a later act's item would raise what a chest or a mob is worth: that entry goes instead
        return scrub(table, drop | out | grade_up | (junk if is_found(tid, table) else set()), same_grade, potions=True)

    return settle, ledger


def main(argv):
    run = argv[argv.index("--run") + 1] if "--run" in argv else PACK_RUN
    index = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    settle, (_, _, _, unsettled, _) = rules(index)
    written, ours, bad = [], [], set()
    for tid, table in sorted(audit.loot_tables(run, index).items()):
        if audit.disabled(table) or table.get("type") == "minecraft:equipment":
            continue
        ns, path = tid.split(":", 1)
        new, n = settle(tid, table)
        if not n:
            continue
        bad |= unsettled & set(_names(table))
        if tid in audit.OUR_TABLES:
            ours.append(f"{tid}: {n} (ours: fix {audit.OUR_TABLES[tid]})")
            continue
        written.append(f"{tid}: {n}")
        if "--check" not in argv:
            p = os.path.join(DP, ns, "loot_table", path + ".json")
            os.makedirs(os.path.dirname(p), exist_ok=True)
            with open(p, "w", encoding="utf-8") as f:
                json.dump(new, f, indent=2)
                f.write("\n")
    for line in ours:
        print(line)
    for i in sorted(bad):
        print(f"{i}: merged into no single item; name its heir (or \"\") in {os.path.relpath(HEIRS, ROOT)}")
    print("\n".join(written) if written else "OK: no loot table rolls an item with no purpose or one the ledger takes out")
    print(f"{len(written)} tables {'would change' if '--check' in argv else 'written'}", file=sys.stderr)
    return 1 if ours or bad or (written and "--check" in argv) else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
