"""The Artefacts' sources as data (#2510), written by `artefacts.py --emit` and checked by its --check.

- Craft: a prefab plan per crafted Artefact, `data/exile_tinkers/exile_tinkers/prefab_plans/<id>.json` (plan id =
  Artefact id, as its spec names it). Parts follow the form's tool definition; fittings are the source's `fittings`.
- Find: a loot table per found Artefact, `data/exile_tinkers/loot_table/artefacts/<id>.json`, which loads only once
  its item is registered (`neoforge:item_exists`), so a missing item drops one table, never a boss's. Each act's
  finds share `artefacts/act_<n>` (one roll, one of them), hooked onto the act's `tables` by `neoforge:add_table`
  modifiers (`chance` per roll where the act gives one). A rolled Artefact that already exists yields nothing
  (`exile_core:artefact`).
- Buy: nothing here; Rhev's Emporium reads the specs.
- Ledger: a `gear.csv` row for each of the Artefacts, upserted in place (`ledger_rows.merge`).
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(ROOT, "tools", "advancements"))
from ledger_rows import merge  # noqa: E402
from artefact_items import form_definition, item_tags  # noqa: E402
from check_duplicate_recipes import Tags, ingredient, match_multiset, overlaps  # noqa: E402
from resource_entries import merge_entries  # noqa: E402

RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources")
PLANS = os.path.join(RES, "data/exile_tinkers/exile_tinkers/prefab_plans")
LOOT = os.path.join(RES, "data/exile_tinkers/loot_table/artefacts")
MODIFIERS = os.path.join(RES, "data/exile_tinkers/loot_modifiers/artefacts")
GLM = os.path.join(RES, "data/neoforge/loot_modifiers/global_loot_modifiers.json")
GEAR = os.path.join(ROOT, "docs/progression/ledger/gear.csv")
T = "tconstruct:"
# The parts of Tinkers' forms we don't override, in their tool definitions' order (Neo Tinkers 3.12.1 jar, read
# 2026-12-07): only the fallback when the jar isn't cached; parts() reads the definition the pack loads.
TINKERS_PARTS = {
    "sword": ["small_blade", "tool_handle", "tool_handle"],
    "dagger": ["small_blade", "tool_handle"],
    "hand_axe": ["small_axe_head", "tool_handle", "tool_binding"],
    "longbow": ["bow_limb", "bow_limb", "bow_grip", "bowstring"],
    "crossbow": ["bow_limb", "bow_grip", "bowstring"],
}
SKILL = {"magic": "arcana"}   # else smithing, as the other prefabs
# Random part materials of a found Artefact, by act: Tinkers tiers.
TIERS = ((1, 1, 1), (3, 1, 2), (6, 2, 3), (10, 3, 4))   # (up to act, min, max)
GONE = {"cut", "merge", "hide"}


def parts(form):
    """The form's parts as item ids, in the order of its tool definition as the pack loads it (#2509: Exile Tinkers'
    overrides of Tinkers' forms merge the tough handle into the tool handle, #209)."""
    definition = form_definition(form)
    if definition is None:   # a Tinkers form with Neo Tinkers' jar not cached here
        return [T + p for p in TINKERS_PARTS[form]]
    modules = definition["modules"]
    stats = next(m for m in modules if m["type"] == "tconstruct:part_stats")["parts"]
    return [p if isinstance(p, str) else p["item"] for p in stats]


def item(ns, e):
    return f"{ns}:{e['id']}"


def choices(slot):
    """Each fitting slot takes one item. A list is a choice within that slot."""
    return slot if isinstance(slot, list) else [slot]


def fitting(slot):
    options = [{"item": i} for i in choices(slot)]
    return options if isinstance(slot, list) else options[0]


def fitting_text(src, e):
    names = src.get("fitting_names", {})

    def label(ident):
        return names.get(ident, ident.split(":", 1)[-1].replace("_", " "))

    slots = src["fittings"][e["id"]]
    labels = [" or ".join(map(label, choices(slot))) for slot in slots]
    if len(labels) > 1 and len(choices(slots[-1])) > 1:
        return ", ".join(labels[:-1]) + " and either " + labels[-1]
    return ", ".join(labels)


def plan(src, e):
    return {"output": item(src["namespace"], e), "act": e["act"], "skill": SKILL.get(e["archetype"], "smithing"),
            "parts": parts(e["form"]), "fittings": [fitting(slot) for slot in src["fittings"][e["id"]]]}


def tier(act):
    lo, hi = next((lo, hi) for top, lo, hi in TIERS if act <= top)
    return {"min": lo, "max": hi}


def find_table(src, e):
    ns, it = src["namespace"], item(src["namespace"], e)
    return {"neoforge:conditions": [{"type": "neoforge:item_exists", "item": it}],
            "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": it, "functions": [
                {"function": "tconstruct:add_tool_data",
                 "materials": [{"type": "tconstruct:random", "tier": tier(e["act"])} for _ in parts(e["form"])]},
                {"function": f"{ns}:legendary_grade"},
                {"function": "exile_core:artefact", "artefact": it}]}]}]}


def act_table(src, finds):
    ns = src["namespace"]
    return {"pools": [{"rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": f"{ns}:artefacts/{e['id']}"}
                                                for e in finds]}]}


def modifier_name(table):
    return table.replace(":", "__").replace("/", "__")


def modifier(src, act, table):
    conds = [{"condition": "neoforge:loot_table_id", "loot_table_id": table}]
    if "chance" in act:
        conds.append({"condition": "minecraft:random_chance", "chance": act["chance"]})
    return {"type": "neoforge:add_table", "table": f"{src['namespace']}:artefacts/act_{act['act']}", "conditions": conds}


def dump(obj):
    return json.dumps(obj, indent=2) + "\n"


def glm_text(names):
    """Keep the Artefact rolls in place among the other global loot modifiers."""
    return merge_entries(GLM, "entries", "exile_tinkers:artefacts/", names, ordered=True)


def files(src, es):
    """Every data file this writes, as {path: text}, and the set of directories it owns outright."""
    out = {}
    for e in es:
        if e["source"] == "craft":
            out[os.path.join(PLANS, e["id"] + ".json")] = dump(plan(src, e))
        elif e["source"] == "find":
            out[os.path.join(LOOT, e["id"] + ".json")] = dump(find_table(src, e))
    names = []
    for a in src["acts"]:
        finds = [e for e in es if e["act"] == a["act"] and e["source"] == "find"]
        out[os.path.join(LOOT, f"act_{a['act']}.json")] = dump(act_table(src, finds))
        for table in a["tables"]:
            name = f"act_{a['act']}/{modifier_name(table)}"
            out[os.path.join(MODIFIERS, name + ".json")] = dump(modifier(src, a, table))
            names.append(f"exile_tinkers:artefacts/{name}")
    out[GLM] = glm_text(names)
    return out


def owned_stray(written):
    """Files under the directories this owns outright (loot tables, modifiers) that it no longer writes."""
    stray = []
    for root in (LOOT, MODIFIERS):
        for d, _, fs in os.walk(root):
            stray += [os.path.join(d, f) for f in fs if f.endswith(".json") and os.path.join(d, f) not in written]
    return stray


def gate(src, e, price):
    if e["source"] == "craft":
        laid = fitting_text(src, e)
        gate = f"Artefact, once per server: {e['form'].replace('_', ' ')} parts with {laid}"
        # Give the choice the whole gate column. The station has its own column in the Ledger.
        if any(isinstance(slot, list) for slot in src["fittings"][e["id"]]):
            return gate
        return gate + " on the assembly bench"
    if e["source"] == "find":
        return f"Artefact, once per server: found from {e['where']}"
    return f"Artefact, once per server: Rhev's Emporium, {price} garnet beads"


def ledger_rows(src, es, price):
    ns = src["namespace"]
    return [{"mod": ns, "item": item(ns, e), "name": e["name"], "kind": "item", "act": str(e["act"]),
             "gate": gate(src, e, price(src, e["act"])),
             "station": "exile_tinkers:assembly" if e["source"] == "craft" else "",
             "skill": SKILL.get(e["archetype"], "smithing") if e["source"] == "craft" else "",
             "level": "1" if e["source"] == "craft" else "", "change": "keep", "mechanism": "core-hook",
             "notes": f"Artefact (#2486, {e['archetype']}, {e['source']}; sources #2510): a Tinkers "
                      f"{e['form'].replace('_', ' ')} born with its verb: {e['verb']} Registered by "
                      "artefact/ArtefactItems (#2509), its verb a born trait (#2585-#2587)"} for e in es]


def ledger_text(src, es, price):
    with open(GEAR, "rb") as f:
        raw = f.read().decode("utf-8")
    text, counts = merge(raw, ledger_rows(src, es, price))
    return raw, text, counts


def check_fittings(aid, slots, act, known):
    """Every option must exist, and each slot needs at least one option by the plan's act."""
    errors = []
    if not isinstance(slots, list) or not 1 <= len(slots) <= 4:
        return [f"{aid}: give it 1 to 4 fittings"]
    for slot in slots:
        ids = choices(slot)
        if not ids or not all(isinstance(i, str) and i for i in ids) or len(ids) != len(set(ids)):
            errors.append(f"{aid}: invalid or duplicate fitting choices {slot}")
            continue
        available = False
        for ident in ids:
            row = known.look("item", ident)
            if row is None:
                errors.append(f"{aid}: fitting {ident} is no id the ledger or our mods know")
            elif row.change in GONE:
                errors.append(f"{aid}: fitting {ident} is {row.change} in the ledger ({row.where})")
            elif row.act is None or row.act <= act:
                available = True
        if not available:
            errors.append(f"{aid}: no available fitting for {slot} by Act {act}")
    return errors


def remember_plan(seen, tags, name, spec):
    """Index matching part multisets. One shared choice in every fitting can shadow another bench plan."""
    group = seen.setdefault(tuple(sorted(spec["parts"])), [])
    slots = [ingredient(v, tags) or frozenset() for v in spec.get("fittings", [])]
    conflict = next((other for other, existing in group if match_multiset(existing, slots, overlaps)), None)
    group.append((name, slots))
    return conflict


def validate(src, es, tags=None):
    from ids import Ids
    errs = []
    known = Ids.load()
    fit = {k: v for k, v in src.get("fittings", {}).items() if not k.startswith("_")}
    crafted = {e["id"]: e for e in es if e["source"] == "craft"}
    for aid in sorted(set(fit) - set(crafted)):
        errs.append(f"fittings for {aid}, which isn't a crafted Artefact")
    resolved = Tags(item_tags() if tags is None else tags)
    seen = {}
    for name in sorted(os.listdir(PLANS)):
        if name.endswith(".json") and name[:-5] not in crafted:
            with open(os.path.join(PLANS, name)) as f:
                remember_plan(seen, resolved, name[:-5], json.load(f))
    for aid, e in crafted.items():
        invalid = check_fittings(aid, fit.get(aid), e["act"], known)
        if invalid:
            errs.extend(invalid)
            continue
        conflict = remember_plan(seen, resolved, aid, plan(src, e))
        if conflict:
            errs.append(f"{aid}: same parts and overlapping fittings as {conflict}")
    for a in src["acts"]:
        if not a.get("tables"):
            errs.append(f"act {a['act']}: no loot tables for its finds")
    return errs
