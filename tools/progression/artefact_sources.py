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

RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources")
PLANS = os.path.join(RES, "data/exile_tinkers/exile_tinkers/prefab_plans")
LOOT = os.path.join(RES, "data/exile_tinkers/loot_table/artefacts")
MODIFIERS = os.path.join(RES, "data/exile_tinkers/loot_modifiers/artefacts")
GLM = os.path.join(RES, "data/neoforge/loot_modifiers/global_loot_modifiers.json")
OUR_DEFS = os.path.join(RES, "data/exile_tinkers/tinkering/tool_definitions")
GEAR = os.path.join(ROOT, "docs/progression/ledger/gear.csv")
T = "tconstruct:"
# Tinkers' own forms' parts, in their tool definitions' order (Neo Tinkers 3.12.1 jar, read 2026-12-07); the
# Exile Tinkers forms are read from OUR_DEFS.
TINKERS_PARTS = {
    "sword": ["small_blade", "tool_handle", "tool_handle"],
    "dagger": ["small_blade", "tool_handle"],
    "hand_axe": ["small_axe_head", "tool_handle", "tool_binding"],
    "broad_axe": ["broad_axe_head", "tough_handle", "pick_head", "tough_binding"],
    "cleaver": ["broad_blade", "tough_handle", "tough_handle", "large_plate"],
    "scythe": ["broad_blade", "tough_handle", "tough_binding", "tough_handle"],
    "sledge_hammer": ["hammer_head", "tough_handle", "large_plate", "large_plate"],
    "longbow": ["bow_limb", "bow_limb", "bow_grip", "bowstring"],
    "crossbow": ["bow_limb", "bow_grip", "bowstring"],
}
SKILL = {"magic": "arcana"}   # else smithing, as the other prefabs
# Random part materials of a found Artefact, by act: Tinkers tiers.
TIERS = ((1, 1, 1), (3, 1, 2), (6, 2, 3), (10, 3, 4))   # (up to act, min, max)
GONE = {"cut", "merge", "hide"}


def parts(form):
    """The form's parts as item ids, in its tool definition's order."""
    if form in TINKERS_PARTS:
        return [T + p for p in TINKERS_PARTS[form]]
    with open(os.path.join(OUR_DEFS, form + ".json")) as f:
        modules = json.load(f)["modules"]
    stats = next(m for m in modules if m["type"] == "tconstruct:part_stats")["parts"]
    return [p if isinstance(p, str) else p["item"] for p in stats]


def item(ns, e):
    return f"{ns}:{e['id']}"


def plan(src, e):
    return {"output": item(src["namespace"], e), "act": e["act"], "skill": SKILL.get(e["archetype"], "smithing"),
            "parts": parts(e["form"]), "fittings": [{"item": i} for i in src["fittings"][e["id"]]]}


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
    """The shared modifier list: every entry not ours kept in order, ours (`<ns>:artefacts/...`) after them."""
    with open(GLM) as f:
        glm = json.load(f)
    keep = [e for e in glm.get("entries", []) if not e.startswith("exile_tinkers:artefacts/")]
    return dump({"replace": glm.get("replace", False), "entries": keep + list(names)})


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
        laid = ", ".join(i.split(":", 1)[1].replace("_", " ") for i in src["fittings"][e["id"]])
        return f"Artefact, once per server: {e['form'].replace('_', ' ')} parts with {laid} on the assembly bench"
    if e["source"] == "find":
        return f"Artefact, once per server: found from {e['where']}"
    return f"Artefact, once per server: Rhev's Emporium, {price} copper"


def ledger_rows(src, es, price):
    ns = src["namespace"]
    return [{"mod": ns, "item": item(ns, e), "name": e["name"], "kind": "item", "act": str(e["act"]),
             "gate": gate(src, e, price(src, e["act"])),
             "station": "exile_tinkers:assembly" if e["source"] == "craft" else "",
             "skill": SKILL.get(e["archetype"], "smithing") if e["source"] == "craft" else "",
             "level": "1" if e["source"] == "craft" else "", "change": "hook", "mechanism": "core-hook",
             "notes": f"Artefact (#2486, {e['archetype']}, {e['source']}; sources #2510): a Tinkers "
                      f"{e['form'].replace('_', ' ')} born with its verb: {e['verb']} The item is #2509; until it is "
                      "registered its spec, plan and loot table are skipped"} for e in es]


def ledger_text(src, es, price):
    with open(GEAR, "rb") as f:
        raw = f.read().decode("utf-8")
    text, counts = merge(raw, ledger_rows(src, es, price))
    return raw, text, counts


def validate(src, es):
    from ids import Ids
    errs = []
    known = Ids.load()
    fit = {k: v for k, v in src.get("fittings", {}).items() if not k.startswith("_")}
    crafted = {e["id"]: e for e in es if e["source"] == "craft"}
    for aid in sorted(set(fit) - set(crafted)):
        errs.append(f"fittings for {aid}, which isn't a crafted Artefact")
    seen = {}
    for name in sorted(os.listdir(PLANS)):   # the other prefabs: an Artefact's plan must not match one of theirs
        if name.endswith(".json") and name[:-5] not in crafted:
            with open(os.path.join(PLANS, name)) as f:
                other = json.load(f)
            laid = [x.get("item", "#" + x.get("tag", "")) if isinstance(x, dict) else json.dumps(x, sort_keys=True)
                    for x in other.get("fittings", [])]
            seen[(tuple(sorted(other["parts"])), tuple(sorted(laid)))] = name[:-5]
    for aid, e in crafted.items():
        laid = fit.get(aid)
        if not laid or not 1 <= len(laid) <= 4:
            errs.append(f"{aid}: give it 1 to 4 fittings")
            continue
        for i in laid:
            row = known.look("item", i)
            if row is None:
                errs.append(f"{aid}: fitting {i} is no id the ledger or our mods know")
            elif row.change in GONE:
                errs.append(f"{aid}: fitting {i} is {row.change} in the ledger ({row.where})")
            elif row.act is not None and row.act > e["act"]:
                errs.append(f"{aid}: fitting {i} is Act {row.act}, after the Artefact's Act {e['act']}")
        key = (tuple(sorted(parts(e["form"]))), tuple(sorted(laid)))
        if key in seen:
            errs.append(f"{aid}: same parts and fittings as {seen[key]}")
        seen[key] = aid
    for a in src["acts"]:
        if not a.get("tables"):
            errs.append(f"act {a['act']}: no loot tables for its finds")
    return errs
