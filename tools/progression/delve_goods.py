#!/usr/bin/env python3
"""Delve goods tables (#2329, docs/emergent-dungeons.md): the items a delve's planned goods become.

    python3 tools/progression/delve_goods.py [--check]

Exile Legends' DelveGoods turns each planned good (story/delve/Goods: kind, people, grade) into the loot table
exile_legends:delve/goods/<kind>[/<people>]/act_<n>, the nearest at or below the good's grade, then the kind's table
with no act; relics fall back to gear. The roll is seeded by the site and the good, so a delve always holds the same
things: which items a kind is made of is data here, and whether there is anything is the history's.

Rules kept (docs/progression/README.md): no vanilla gear (arms are Tinkers builds of the act's materials, as
scrub_gear_loot.py builds them), no money or XP (keepsakes are personal effects), every item in
the progression ledger and not cut. A people's own tables (delve/goods/gear/<people>/act_<n>.json) may be added by
hand beside these; this script writes only the shared ones and leaves other files alone.
"""
import json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "mods/exile-legends/src/main/resources/data/exile_legends/loot_table/delve/goods")

# Head metals by the act they open at (the ladder the structure loot uses: wake 0, settling 2, frontier 4,
# hardlands 5, outlands 7). Handles are wood. Only Tinkers' own materials, so every head is valid on every arm.
METALS = {0: ["rock", "flint", "bone"], 1: ["copper"], 2: ["iron", "pig_iron"], 4: ["amethyst_bronze", "slimesteel"],
          5: ["cobalt", "hepatizon"], 7: ["manyullyn", "queens_slime"]}
ARMS = ["sword", "hand_axe"]   # a war dead's arms; both MWW (head, then two wood parts)
KEEPSAKES = ["minecraft:heart_pottery_sherd", "minecraft:friend_pottery_sherd", "minecraft:mourner_pottery_sherd",
             "minecraft:heartbreak_pottery_sherd", "minecraft:skull_pottery_sherd", "minecraft:candle"]
# Only blades use grade-specific tool builds. Other regalia are the assembled heirloom item.
REGALIA = ("crown", "ring", "relic", "banner")
MEMENTOS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "delve_keepsakes.json")


def tool(name, metal, graded=False):
    fns = [{"function": "tconstruct:add_tool_data", "materials": [
        {"type": "tconstruct:fixed", "material": f"tconstruct:{m}"} for m in (metal, "wood", "wood")]}]
    if graded:
        fns.append({"function": "exile_tinkers:legendary_grade"})
    return {"type": "minecraft:item", "name": f"tconstruct:{name}", "functions": fns}


def item(name):
    return {"type": "minecraft:item", "name": name}


def table(entries, needs=()):
    t = {}
    if needs:
        t["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": m} for m in needs]
    t |= {"type": "minecraft:chest", "pools": [{"rolls": 1, "bonus_rolls": 0.0, "entries": entries}]}
    return t


def keepsakes(catalog):
    """One roll per planned keepsake. A missing optional supplier leaves the original memento.
    Director.Config.inPlay spans five rings through grade 8.
    Grade zero uses candles as a base because archaeology opens in Act 1.
    """
    if set(catalog) != {str(a) for a in range(9)}:
        raise ValueError("Expected one keepsake selection for each grave grade (0–8)")
    for act, names in catalog.items():
        if not names or len(names) > len(KEEPSAKES) or len(names) != len(set(names)):
            raise ValueError(f"Invalid keepsake choices at Act {act}")
        choices = KEEPSAKES if int(act) else ["minecraft:candle"] * len(KEEPSAKES)
        entries = [item(i) for i in choices]
        for entry, name in zip(entries, names):
            entry["functions"] = [{"function": "exile_core:field_supply", "item": name, "limit": 1}]
        yield "keepsake/act_" + act, table(entries)


def tables():
    out = {}
    for act, metals in METALS.items():
        out[f"gear/act_{act}"] = table([tool(a, m) for a in ARMS for m in metals], ("tconstruct",))
        out[f"heirloom/blade/act_{act}"] = table([tool("sword", m, True) for m in metals],
                                                 ("tconstruct", "exile_tinkers"))
    out["keepsake"] = table([item(k) for k in KEEPSAKES])
    with open(MEMENTOS, encoding="utf-8") as book:
        out.update(keepsakes(json.load(book)))
    for form in (*REGALIA, ""):
        out["heirloom/" + form if form else "heirloom"] = table([item("exile_legends:heirloom")])
    return out


def main(check):
    stale = []
    for path, t in tables().items():
        f = os.path.join(OUT, path + ".json")
        text = json.dumps(t, indent=2) + "\n"
        old = open(f, encoding="utf-8").read() if os.path.exists(f) else None
        if old == text:
            continue
        stale.append(path)
        if not check:
            os.makedirs(os.path.dirname(f), exist_ok=True)
            with open(f, "w", encoding="utf-8") as fh:
                fh.write(text)
    if check and stale:
        print("stale delve goods tables:", ", ".join(stale))
        return 1
    print(f"delve goods: {len(tables())} tables, {len(stale)} {'stale' if check else 'written'}")
    return 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
