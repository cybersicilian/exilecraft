#!/usr/bin/env python3
"""No vanilla gear in loot (README rule 6, #145, #841-#843): every cut vanilla tool, weapon or armour piece a loot
table can roll becomes the Tinkers build the gear ledger names as its replacement.

    python3 tools/progression/scrub_gear_loot.py [--run PACK_RUN] [--index CONTENT_INDEX] [--check]

A post-pass like fixup_datapack.py, run after the family generators (regen.sh runs it). It reads the effective loot
tables (the pack-run jars' tables with the data pack's over them, as tools/pack-audit/no_vanilla_gear.py does) and,
for each that rolls cut gear, writes the table at its own path in datapacks/exile-progression with every such entry
renamed to the ledger's `replaced_by` Tinkers tool (docs/progression/ledger/gear.csv) and given fixed materials by
the vanilla tier it stood for (TIER below; Tinkers' own tier ladder: diamond is cobalt, netherite manyullyn). Its
enchanting, damage and component functions go (Tinkers tools carry modifiers, not enchantments); counts, weights and
conditions stay. A table no longer rolling cut gear is left alone, so a second run writes nothing.

Kept on purpose: a mob-equipment table (`minecraft:equipment`, Botania's Loonium and Gaia) keeps its bows, crossbows
and tridents, because the mob's AI checks for the vanilla item (#145, gen_spawn_gear.py); Loonium sets every slot's
drop chance to 0, so the player never gets them. no_vanilla_gear.py allows exactly these (AI_RANGED).
"""
import csv, json, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, os.path.join(ROOT, "tools/pack-audit"))
import no_vanilla_gear as audit  # noqa: E402

DP = os.path.join(ROOT, "datapacks/exile-progression/data")
LEDGER = os.path.join(ROOT, "docs/progression/ledger/gear.csv")
# The vanilla tier a piece stood for -> its Tinkers metal (head, plating, maille).
TIER = {"wooden": "wood", "stone": "rock", "iron": "iron", "golden": "rose_gold", "diamond": "cobalt",
        "netherite": "manyullyn", "leather": "copper", "chainmail": "iron", "turtle": "iron"}
# Each replacement tool's parts in order, by role: M the tier's metal, W wood, S string, L leather, T turtle shell.
PARTS = {"sword": "MWW", "pickaxe": "MWW", "hand_axe": "MWW", "mattock": "MWM", "kama": "MWW",
         "longbow": "WWWS", "crossbow": "WWS", "javelin": "MWWW", "travelers_shield": "WL",
         "sledge_hammer": "MWMM"} | {f"plate_{p}": "MM" for p in ("helmet", "chestplate", "leggings", "boots")} \
    | {f"travelers_{p}": "ML" for p in ("helmet", "chestplate", "leggings", "boots")}
ROLE = {"W": "wood", "S": "string", "L": "leather"}
KEEP_FUNCTIONS = {"minecraft:set_count", "set_count"}


def replacements():
    """{vanilla id: Tinkers tool id} from the gear ledger (its first word: 'tconstruct:plate_helmet with ...')."""
    with open(LEDGER, newline="", encoding="utf-8") as f:
        return {r["item"]: r["replaced_by"].split()[0] for r in csv.DictReader(f)
                if audit.GEAR.match(r["item"]) and r["change"] == "cut" and r["replaced_by"].startswith("tconstruct:")}


def build(vanilla: str, tool: str) -> list:
    """The add_tool_data materials for a vanilla piece rebuilt as `tool`."""
    name = vanilla.split(":", 1)[1]
    metal = TIER.get(name.split("_")[0], "iron")
    roles = PARTS[tool.split(":", 1)[1]]
    mats = [metal if r == "M" else ROLE[r] for r in roles]
    if name == "turtle_helmet":
        mats[-1] = "turtle"  # turtle-shell maille: the helmet's water breathing comes from the turtle trait
    return [{"type": "tconstruct:fixed", "material": f"tconstruct:{m}"} for m in mats]


def scrub(o, swap, keep):
    """A copy of loot table `o` with every cut-gear item entry rebuilt; returns (copy, number changed)."""
    if isinstance(o, list):
        out = [scrub(x, swap, keep) for x in o]
        return [x for x, _ in out], sum(n for _, n in out)
    if not isinstance(o, dict):
        return o, 0
    name = o.get("name")
    if o.get("type") == "minecraft:item" and name in swap and name not in keep:
        fns = [f for f in o.get("functions", []) if f.get("function") in KEEP_FUNCTIONS]
        fns.append({"function": "tconstruct:add_tool_data", "materials": build(name, swap[name])})
        return {**o, "name": swap[name], "functions": fns}, 1
    changed, total = {}, 0
    for k, v in o.items():
        changed[k], n = scrub(v, swap, keep)
        total += n
    return changed, total


def kept(table: dict) -> set:
    return audit.AI_RANGED if table.get("type") == "minecraft:equipment" else set()


def main(argv):
    run = argv[argv.index("--run") + 1] if "--run" in argv else os.path.join(ROOT, "pack-run")
    index = argv[argv.index("--index") + 1] if "--index" in argv else audit._IDX   # jars of mods that left aren't read
    swap = replacements()
    written = []
    for tid, table in sorted(audit.loot_tables(run, index).items()):
        if audit.disabled(table):
            continue
        new, n = scrub(table, swap, kept(table))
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
    print("\n".join(written) if written else "OK: no loot table rolls cut vanilla gear")
    print(f"{len(written)} tables {'would change' if '--check' in argv else 'written'}", file=sys.stderr)
    return 1 if written and "--check" in argv else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
