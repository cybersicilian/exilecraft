#!/usr/bin/env python3
"""Wire the wild-and-hostile mods into the pack's systems, from fauna_table.py (and fauna_wave3.py, which it merges).

    python3 tools/progression/generators/fauna/gen_fauna.py --index DIR [--check]

DIR is a content index of the mods' jars (tools/progression/index_jars.py). Writes:
  - docs/progression/ledger/fauna.csv                        every mob, item call, enchantment and recipe cut
  - datapacks/exile-progression/data/<ns>/recipe/...         recipes of cut items, RECIPES and RECIPE_CUTS, switched off
  - datapacks/exile-progression/data/<path>                  OVERRIDES: whole files the family replaces
  - datapacks/exile-progression/data/<ns>/loot_table/...     mob loot with the cut items taken out
  - datapacks/exile-progression/data/naturalist/neoforge/biome_modifier/exile_fauna_dedupe.json
  - datapacks/exile-progression/data/exile_core/tags/item/hides.json   pelts for the hides tag
  - datapacks/exile-progression/data/tconstruct/recipe/tools/modifiers/fauna/*.json   armour verbs as modifiers
  - mods/exile-core/.../exile/foods/<ns>.json                calories and nutrients
  - mods/exile-core/.../exile/alchemy_ingredients/roster.json  real fauna reagents in front of the placeholders
  - mods/exile-core/.../data/<ns>/exile/bestiary/<mob>.json  a page per mob (lines: hostile_book.py, book_lines.py)
  - mods/exile-core/.../tags/item/vanity_only.json          hats and hoods worn only in vanity slots
  - tools/guides/critters.json                               jar and cage critters (then run gen_bug_bible.py)
--check writes nothing and exits 1 if any output would change.
"""
# RETIRED (2026-11-30, #1293): docs/progression/ledger/fauna.csv is kept by hand now. A run on 30 Nov changed fauna.csv (29+/29-) and the alchemy roster.
# Kept as a record of how the output was first made; --force-overwrite runs it anyway (then read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/fauna.csv"), "generators/fauna/gen_fauna.py")
import argparse, csv, fnmatch, glob, io, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "../.."))
import recipe_rules  # noqa: E402  (tools/progression: the rules Core applies)
from rings import RINGS, Rings, load_index_biomes, ring_of_act  # noqa: E402  (a habitat's nearest ring, #1087)
from ledger_rows import merge  # noqa: E402  (#625: the ledger is merged in place, not rewritten)
import scrub_gear_loot  # noqa: E402  (vanilla gear in loot is rebuilt as Tinkers, not stripped, #843)
from fauna_table import (ALCHEMY, CRITTERS, CRITTERS_GONE, DEDUPE, ENCHANTMENTS, FOODS, HIDES, ITEMS,  # noqa: E402
                         LOOT_SWAP, LOOT_SWAP_NAMESPACES, MIDBOSSES, MOBS, OVERHAUL_ACTS, OVERHAUL_EXTRA, OVERRIDES,
                         PLACES, RECIPE_CUTS, RECIPES, RING_FLOORS, TINKERS, VANITY)
from hostile_book import BOOK as LINES  # noqa: E402  (the lines' text goes into lang via book_lines.py)
from book import BOOK as WAVE_ONE_LINES  # noqa: E402  (wave 1's species: Naturalist, Critters and Companions, ...)

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../.."))
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data")
NAMESPACES = ["alexsmobs", "naturalist", "friendsandfoes", "enderzoology", "endermanoverhaul", "creeperoverhaul",
              "variantsandventures", "spawn", "species", "mobs_of_mythology"]
OFF = {"neoforge:conditions": [{"type": "neoforge:false"}]}
RULES = recipe_rules.load()
MECH = {"keep": "none", "hide": "datapack", "cut": "datapack", "hook": "core-hook", "worldgen": "datapack", "loot": "datapack"}
CHECK = False
# Naturalist species switched off by biome blacklist keep only the table's habitat (their page stays for eggs and kin)
from species import NATURALIST_OFF  # noqa: E402
NO_SPAWN = {"naturalist:" + p for p in NATURALIST_OFF}
SPAWN_HABITAT = {e: s["habitat"] for e, s in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)),
                                                                          "spawns.json"))).items() if s.get("habitat")}
STALE = []
OWNED = []  # recipe and loot files written this run (see prune and written.txt)


def emit(path, text):
    """Write text to path, or in --check mode note that it would change."""
    old = open(path, encoding="utf-8").read() if os.path.exists(path) else None
    if old == text:
        return
    if CHECK:
        STALE.append(os.path.relpath(path, ROOT))
        return
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, "w", encoding="utf-8").write(text)


def js(o):
    return json.dumps(o, indent=2, ensure_ascii=False) + "\n"


def load_index(d):
    idx = {"items": set(), "lang": {}, "recipes": {}, "loot": {}, "worldgen": {}}
    for f in glob.glob(os.path.join(d, "*.json")):
        j = json.load(open(f))
        if not any(i.split(":")[0] in NAMESPACES for i in j.get("items", []) + j.get("blocks", [])):
            continue
        idx["items"] |= set(j.get("items", [])) | set(j.get("blocks", []))
        idx["lang"].update(j.get("lang", {}))
        idx["recipes"].update(j.get("recipes", {}))
        idx["loot"].update(j.get("loot_tables", {}))
        idx["worldgen"].update(j.get("worldgen", {}))
    return idx


def systema():
    gen = {r["genus"]: [r["kingdom"], r["class"], r["order"], r["family"]]
           for r in csv.DictReader(open(os.path.join(ROOT, "tools/bestiary/genera.csv")))}
    sp = {r["entity"]: r["taxon"] for r in csv.DictReader(open(os.path.join(ROOT, "tools/bestiary/species.csv")))}
    return gen, sp


def mobs(idx):
    """entity -> (act, kind, habitats)."""
    out = {}
    for ns, block in MOBS.items():
        for line in block.strip().splitlines():
            path, act, kind, hab = line.split()
            out[f"{ns}:{path}"] = (int(act), kind, hab.split(","))
    for key, bm in idx["worldgen"].items():
        if "biome_modifier" not in key or bm.get("type") != "neoforge:add_spawns":
            continue
        spawners = bm["spawners"] if isinstance(bm["spawners"], list) else [bm["spawners"]]
        biomes = bm["biomes"] if isinstance(bm["biomes"], list) else [bm["biomes"]]
        for s in spawners:
            e = s["type"]
            if e.split(":")[0] not in ("creeperoverhaul", "endermanoverhaul"):
                continue
            # the biome word only: "end" would match every "enderman" (#1087: all twenty sat at Act 8)
            where = e.split(":")[1].replace("enderman", "").replace("creeper", "")
            act = next((a for word, a in OVERHAUL_ACTS if word in where), 1)
            prev = out.get(e, (act, "m", []))[2]
            out[e] = (act, "m", sorted(set(prev) | set(biomes)))
    for e, (act, hab) in OVERHAUL_EXTRA.items():
        out[e] = (act, "m", hab)
    return out


def floor_acts(table, rings):
    """entity -> the act a creature can be met no earlier than (#1087: spread wild creatures by where they spawn): its
    habitat's nearest ring (a jungle animal is met in the Frontier, Act 3), or its RING_FLOORS act."""
    return {e: max(rings.first_act(hab), RING_FLOORS.get(e, 0)) for e, (_, _, hab) in table.items()}


def raise_acts(table, floors):
    return {e: (max(act, floors[e]), kind, hab) for e, (act, kind, hab) in table.items()}


def floor_row(row, act):
    """A hand row (fauna_rows.csv) raised to a creature's floor act, its level band following."""
    old = int(row["act"]) if str(row.get("act", "")).isdigit() else None
    if old is None or old >= act:
        return row
    gate = re.sub(rf"\blevel band {min(999, max(1, old * 100))}\b", f"level band {min(999, max(1, act * 100))}", row.get("gate", ""))
    return dict(row, act=str(act), gate=gate)


def write_ring_floors():
    """exile_wilderness:ring_floor/<ring>: RING_FLOORS by the ring of each creature's act (wake needs none)."""
    by = {}
    for e, act in RING_FLOORS.items():
        by.setdefault(ring_of_act(act), []).append(e)
    for i, r in enumerate(RINGS["rings"][1:], start=1):
        emit(os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/tags/entity_type/ring_floor",
                          r["name"] + ".json"),
             js({"_comment": f"Generated by tools/progression/generators/fauna/gen_fauna.py from fauna_table.RING_FLOORS "
                             f"(#1087): these spawn naturally only from the {r['name']} ring outward (Exile Wilderness "
                             f"RingFloors). Do not edit.",
                 "replace": False, "values": [{"id": e, "required": False} for e in sorted(by.get(i, []))]}))


CLIMATE_COLD = ("glacial", "nival", "boreal", "frigid", "glacies", "hiemal", "gelid")
CLIMATE_HOT = ("desert", "aren", "arid", "ignifl", "infern", "ignis", "torrid")


def weaknesses(entity, taxon, lineage, habitat):
    """Damage kinds from the Systema: kingdom and class first, then the climate in the names."""
    w, r = [], []
    kingdom, klass = lineage[0], lineage[1]
    genus = taxon.split()[0]
    if kingdom == "Necrota":
        w.append("fire")
        if genus.startswith("Oss"):
            w.append("blunt")
    elif kingdom == "Vacua":
        w.append("blades"); r.append("ranged")
    elif kingdom == "Inferna":
        w.append("cold"); r.append("fire")
    elif kingdom in ("Plantae", "Fungi"):
        w.append("fire")
    elif kingdom == "Machinae":
        w.append("blunt"); r.append("blades")
    elif kingdom == "Automata":
        # A surge overwinds the works (Ian, 2026-12-13: their own kingdom; 2026-12-14: the clockwork class Artificia
        # moved here from Machinae). No Artificia mob is in this generator's table, so no written page changes.
        w.append("lightning"); r.append("blades")
    elif kingdom == "Fae":
        w.append("blades")  # cold iron
    elif kingdom == "Animalia":
        if klass in ("Insecta", "Arachnida", "Malacostraca"):
            w.append("blunt")
        elif klass == "Reptilia":
            w.append("cold")
        elif klass == "Draconia":
            w.append("cold"); r.append("fire")
        elif klass == "Aves":
            w.append("ranged")
        elif klass in ("Actinopterygii", "Chondrichthyes"):
            w.append("lightning")
    words = " ".join(taxon.split()[1:]).lower()
    if any(c in words for c in CLIMATE_COLD):
        w.append("fire"); r.append("cold")
    if any(c in words for c in CLIMATE_HOT):
        w.append("cold"); r.append("fire")
    if any(h.startswith("minecraft:") and any(n in h for n in ("nether", "crimson", "warped", "basalt", "soul"))
           for h in habitat):
        r.append("fire")
    r = sorted(set(r))
    w = sorted(set(w) - set(r))
    return w, r


def name(idx, kind, ident):
    ns, p = ident.split(":", 1)
    return idx["lang"].get(f"{kind}.{ns}.{p}") or idx["lang"].get(f"item.{ns}.{p}") or idx["lang"].get(f"block.{ns}.{p}") or ""


def habitat_words(hab):
    return ", ".join(h.lstrip("#").split(":")[1].replace("is_", "").replace("_", " ") for h in hab)


def expand(idx, pattern):
    return sorted(i for i in idx["items"] if fnmatch.fnmatchcase(i, pattern))


def item_rows(idx):
    """Ledger rows for items, and the final call per concrete id (later rows win)."""
    rows, final = [], {}
    for pat, change, act, gate, rep, notes in ITEMS:
        ns = pat.split(":")[0]
        if change == "hide" and act == "-":
            act = 0
        if change == "cut" and not rep:
            rep = "Tinkers armour and tools (gear family)" if gate.startswith("Gear rule") else "nothing: the verb leaves the pack"
        kind = "block" if "block." + pat.replace(":", ".", 1) in idx["lang"] else "item"
        rows.append([ns, pat, "" if "*" in pat else name(idx, "item", pat), kind, act, gate, "", "", "", change,
                     MECH[change], rep, notes])
        for i in expand(idx, pat):
            final[i] = change
    return rows, final


def mob_rows(idx, table, gen, sp):
    """One row per mob. Every mob in the table gets its bestiary page from write_data, so the rows are keep (#19 done)."""
    rows = []
    for e in sorted(table):
        act, kind, hab = table[e]
        ns = e.split(":")[0]
        taxon = sp.get(e, "")
        lk = "boss" if kind == "b" else "mob"
        gate = f"Found in {habitat_words(hab)}; level band {min(999, max(1, act * 100))}"
        if e in MIDBOSSES:
            where, drops = MIDBOSSES[e]
            rows.append([ns, "mob:" + e, name(idx, "entity", e), "miniboss", act,
                         f"{where}; level band {min(999, max(1, act * 100))}", "", "", "", "keep", "none",
                         "", f"Mid-boss. {drops}. Scientific name {taxon}"])
        elif e in DEDUPE:
            rows.append([ns, "mob:" + e, name(idx, "entity", e), lk, act, gate + " (spawn removed)", "", "", "",
                         "worldgen", "datapack", DEDUPE[e], f"Duplicate animal; {taxon}. Page kept for eggs and kin"])
        else:
            rows.append([ns, "mob:" + e, name(idx, "entity", e), lk, act, gate, "", "", "", "keep", "none",
                         "", f"Scientific name {taxon}"])
    for ns, ench, rep in ENCHANTMENTS:
        rows.append([ns, f"enchantment:{ns}:{ench}", "", "enchantment", "-",
                     "Not on any table, trade or loot: the vanilla family's enchantment tags leave it out", "", "", "",
                     "cut", "datapack", rep or "nothing: no Tinkers counterpart", ""])
    for ns, path, label, rep, why in RECIPES:
        rows.append([ns, f"recipe:{ns}:{path}", label, "recipe", "-", "Recipe removed", "", "", "", "cut", "datapack",
                     rep, why])
    return rows


def extra_rows():
    """Ledger rows for single recipe cuts, places and whole-file overrides (no item to expand)."""
    rows = []
    for rid, rep, why in RECIPE_CUTS:
        ns, p = rid.split(":", 1)
        rows.append([ns, "recipe:" + rid, p.replace("_", " ").capitalize(), "recipe", "-", "Recipe removed", "", "", "",
                     "cut", "datapack", rep, why])
    for ident, kind, act, gate, notes in PLACES:
        rows.append([ident.split(":")[1], ident, "", kind, act, gate, "", "", "", "keep", "none", "", notes])
    for ident, kind, act, gate, change, rep, notes, _files in OVERRIDES:
        rows.append([ident.split(":")[1], ident, "", kind, act, gate, "", "", "", change, "datapack", rep, notes])
    return rows


EXTRA_ROWS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fauna_rows.csv")


def write_ledger(rows, floors):
    """The generated rows, overridden by fauna_rows.csv (the hand rows: wave 1's gen.py rows, the Species weave pass,
    #644's settlements; a hand row wins over the table's, #625), merged into the ledger in place (ledger_rows.merge):
    other mods' rows (the trough) and the file's order stay as they are, and a row of a mod this generator writes is
    dropped only when nothing makes it any more."""
    path = os.path.join(ROOT, "docs/progression/ledger/fauna.csv")
    cols = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism",
            "replaced_by", "notes"]
    out = {r[1]: dict(zip(cols, r)) for r in rows}
    with open(EXTRA_ROWS, newline="", encoding="utf-8") as f:
        out.update({r["item"]: r for r in csv.DictReader(f) if r.get("item")})
    for item, row in out.items():  # a hand row of a creature still meets its floor
        if isinstance(row, dict) and item.startswith("mob:") and item[4:] in floors:
            out[item] = floor_row(row, floors[item[4:]])
    owned = {r["mod"] for r in out.values()}
    raw = open(path, encoding="utf-8", newline="").read() if os.path.exists(path) else ",".join(cols) + "\n"
    text, _ = merge(raw, list(out.values()), owned=lambda r: r["mod"] in owned)
    emit(path, text)


def result_id(r):
    res = r.get("result") or r.get("output")
    if isinstance(res, str):
        return res
    if isinstance(res, dict):
        return res.get("id") or res.get("item")
    return None


def switch_off(rid):
    """A removal file for recipe rid, unless recipe_rules.py fold already moved it into a rule (then nothing to write)."""
    ns, p = rid.split(":", 1)
    path = os.path.join(DP, ns, "recipe", p + ".json")
    if RULES.removes_by_id(rid) and not os.path.exists(path):
        return
    OWNED.append(path)
    emit(path, js(OFF))


def write_recipes(idx, final):
    gone = {i for i, c in final.items() if c in ("cut", "hide")}
    rids = [rid for rid, r in sorted(idx["recipes"].items()) if isinstance(r, dict) and result_id(r) in gone]
    rids += [rid for rid, _rep, _why in RECIPE_CUTS] + [f"{ns}:{path}" for ns, path, *_ in RECIPES]
    for rid in rids:
        switch_off(rid)
    return len(rids)


def swap_loot(o):
    """Swap or drop LOOT_SWAP items anywhere in a loot table (entries, groups' children). Returns (new, changed)."""
    if isinstance(o, list):
        out, changed = [], False
        for e in o:
            if isinstance(e, dict) and e.get("type") == "minecraft:item" and e.get("name") in LOOT_SWAP:
                changed = True
                if LOOT_SWAP[e["name"]] is None:
                    continue
                e = coins_for(e) if e["name"] == "minecraft:emerald" else dict(e, name=LOOT_SWAP[e["name"]])
            e, c = swap_loot(e)
            out.append(e)
            changed |= c
        return out, changed
    if isinstance(o, dict):
        out, changed = {}, False
        for k, v in o.items():
            out[k], c = swap_loot(v)
            changed |= c
        return out, changed
    return o, False


def coins_for(e):
    """An emerald entry as copper coins, ten to the emerald (rule 8: no emeralds; the vanilla family's rate)."""
    def ten(c):
        return c * 10 if isinstance(c, (int, float)) else {k: v * 10 if k in ("min", "max") else v for k, v in c.items()}
    fs = [dict(f, count=ten(f["count"])) if f.get("function", "").endswith("set_count") and "count" in f else f
          for f in e.get("functions", [])]
    if not any(f.get("function", "").endswith("set_count") for f in fs):
        fs.insert(0, {"function": "minecraft:set_count", "count": 10})
    return dict(e, name="exile_commons:garnet_bead", functions=fs)


def strip_loot(o, gone):
    """Remove entries naming a gone item, pay emeralds in coins; drop pools left empty. Returns (new, changed)."""
    changed = False
    pools = []
    for pool in o.get("pools", []):
        entries = [coins_for(e) if e.get("name") == "minecraft:emerald" else e
                   for e in pool.get("entries", []) if e.get("name") not in gone]
        if len(entries) != len(pool.get("entries", [])) or entries != [e for e in pool.get("entries", []) if e.get("name") not in gone]:
            changed = True
        if entries:
            pools.append(dict(pool, entries=entries))
    return dict(o, pools=pools), changed


# tools/progression/structure_loot.py owns every chest, archaeology and pot table it has written (its _comment starts
# with this mark): it already takes out gear, emeralds and XP by act, so this generator never writes or prunes them.
STRUCTURE_LOOT = "Structure loot (tools/progression/structure_loot.py)"


def structure_owned(path):
    try:
        return json.load(open(path, encoding="utf-8")).get("_comment", "").startswith(STRUCTURE_LOOT)
    except (OSError, ValueError, AttributeError):
        return False


def write_loot(idx, final):
    gone = {i for i, c in final.items() if c == "cut"}
    replaced = {f for *_row, files in OVERRIDES for f in files}
    swap = scrub_gear_loot.replacements()
    n = 0
    for tid, t in sorted(idx["loot"].items()):
        if not isinstance(t, dict) or tid.split(":")[0] not in NAMESPACES:
            continue
        ns, p = tid.split(":", 1)
        if f"{ns}/loot_table/{p}.json" in replaced or structure_owned(os.path.join(DP, ns, "loot_table", p + ".json")):
            continue
        t, rebuilt = scrub_gear_loot.scrub(t, swap, scrub_gear_loot.kept(t))
        new, changed = strip_loot(t, gone)
        changed |= bool(rebuilt)
        if ns in LOOT_SWAP_NAMESPACES:
            new, swapped = swap_loot(new)
            changed |= swapped
        if changed:
            OWNED.append(os.path.join(DP, ns, "loot_table", p + ".json"))
            emit(OWNED[-1], js(new))
            n += 1
    return n


def write_overrides():
    for *_row, files in OVERRIDES:
        for path, body in sorted(files.items()):
            OWNED.append(os.path.join(DP, path))
            emit(OWNED[-1], js(body))


MANIFEST = os.path.join(os.path.dirname(os.path.abspath(__file__)), "written.txt")


def prune():
    """Remove recipe and loot files an earlier run wrote that this run no longer calls for. Other families and
    sessions write into the same mod folders, so only files listed in written.txt (this generator's own) go."""
    before = set(open(MANIFEST).read().split()) if os.path.exists(MANIFEST) else set()
    now = {os.path.relpath(f, ROOT) for f in OWNED}
    gone = sorted(f for f in before - now if os.path.exists(os.path.join(ROOT, f))
                  and not structure_owned(os.path.join(ROOT, f)))
    for f in gone:
        if CHECK:
            STALE.append(f + " (would be removed)")
        else:
            os.remove(os.path.join(ROOT, f))
    emit(MANIFEST, "".join(f + "\n" for f in sorted(now)))
    return len(gone)


def write_vanity(idx):
    """Items the vanity rows name: the gear rule keeps them out of armour slots, in vanity slots (Exile Core)."""
    ids = sorted({i for pat, change, act, gate, rep, notes in ITEMS if gate == VANITY for i in expand(idx, pat)})
    emit(os.path.join(CORE, "exile_core/tags/item/vanity_only.json"), js({
        "_comment": "Cosmetics worn only in vanity slots: Exile Core's clothes and the fauna family's (tools/progression/generators/fauna).",
        "values": ["#exile_core:clothes"] + [{"id": i, "required": False} for i in ids]}))
    return len(ids)


def write_data(idx, table, gen, sp):
    emit(os.path.join(DP, "naturalist/neoforge/biome_modifier/exile_fauna_dedupe.json"), js({
        "_comment": "Fauna family: one spawn per animal two mods share (tools/progression/generators/fauna).",
        "type": "neoforge:remove_spawns", "biomes": "#minecraft:is_overworld", "entity_types": sorted(DEDUPE)}))
    emit(os.path.join(DP, "exile_core/tags/item/hides.json"), js({
        "_comment": "Fauna family: raw pelts of the wild-animal mods.", "replace": False,
        "values": [{"id": h, "required": False} for h in HIDES]}))
    for rid, recipe in TINKERS.items():
        emit(os.path.join(DP, "tconstruct/recipe/tools/modifiers/fauna", rid + ".json"), js(recipe))
    for ns, foods in FOODS.items():
        keys = ("calories", "carbs", "protein", "fat", "vitamins", "tier", "group", "poison")
        out = {}
        for item, vals in sorted(foods.items()):
            row = dict(zip(keys, vals[:8]))
            if not row["poison"]:
                del row["poison"]
            if len(vals) > 8:  # extra keys, e.g. {"variety": "cake_slice"}
                row.update(vals[8])
            out[f"{ns}:{item}"] = row
        emit(os.path.join(CORE, "exile_core/exile/foods", ns + ".json"), js(out))
    roster_path = os.path.join(CORE, "exile_core/exile/alchemy_ingredients/roster.json")
    roster = json.load(open(roster_path))
    for slot, real in ALCHEMY.items():
        items = roster["ingredients"][slot]["items"]
        roster["ingredients"][slot]["items"] = real + [i for i in items if i not in real]
    emit(roster_path, js(roster))
    for e in sorted(table):
        act, kind, hab = table[e]
        taxon = sp[e]
        w, r = weaknesses(e, taxon, gen[taxon.split()[0]], hab)
        ns, p = e.split(":", 1)
        # the table's habitat, then the spawn biomes spawns.py read from each wave 1 mod (spawns.json)
        page = {"entity": e, "kind": {"m": "monster", "c": "creature", "b": "boss"}[kind], "act": act,
                "level": min(999, max(1, act * 100)), "habitat": hab if e in NO_SPAWN else list(dict.fromkeys(hab + SPAWN_HABITAT.get(e, [])))}
        if e in DEDUPE and SPAWN_HABITAT.get(e):  # as the loop below does for pages the table doesn't write
            page["habitat"] = SPAWN_HABITAT[e]
        if f"{ns}:entities/{p}" in idx["loot"]:
            page["drops"] = f"{ns}:entities/{p}"
        if w:
            page["weaknesses"] = w
        if r:
            page["resistances"] = r
        if e in LINES or e in WAVE_ONE_LINES:
            page["lore"], page["behaviour"] = f"exile_core.bestiary.{ns}.{p}.lore", f"exile_core.bestiary.{ns}.{p}.behaviour"
        emit(os.path.join(CORE, ns, "exile/bestiary", p + ".json"), js(page))
    # A deduped animal's page is written by its own wave, not the table: its habitat follows spawns.json like every
    # other page here, so it doesn't keep a stale one (#1027). Its spawns are removed (exile_fauna_dedupe.json), and
    # the Ledger's WorldRange reads the world's real spawn lists, so it is never counted as one to find.
    for e in sorted(DEDUPE):
        ns, p = e.split(":", 1)
        path = os.path.join(CORE, ns, "exile/bestiary", p + ".json")
        if os.path.exists(path) and SPAWN_HABITAT.get(e):
            page = json.load(open(path))
            if page.get("habitat") != SPAWN_HABITAT[e]:
                page["habitat"] = SPAWN_HABITAT[e]
                emit(path, js(page))
    crit_path = os.path.join(ROOT, "tools/guides/critters.json")
    crit = json.load(open(crit_path))
    # A critter that leaves for its dedupe partner hands the partner its gilding.
    gilded = {DEDUPE[c["id"]].split()[0] for c in crit["critters"] if c["id"] in CRITTERS_GONE and c.get("gild")}
    crit["critters"] = [c for c in crit["critters"] if c["id"] not in CRITTERS_GONE]
    have = {c["id"] for c in crit["critters"]}
    for holder, ids in CRITTERS.items():
        for e in ids:
            if e not in have:
                where = habitat_words(table[e][2]) if e in table else "the wild"
                crit["critters"].append({"id": e, "name": name(idx, "entity", e), "holder": holder, "where": where})
                if e in gilded:
                    crit["critters"][-1]["gild"] = True
    emit(crit_path, js(crit))


def main():
    global CHECK
    ap = argparse.ArgumentParser()
    ap.add_argument("--index", required=True)
    ap.add_argument("--check", action="store_true")
    a = ap.parse_args()
    CHECK = a.check
    idx = load_index(a.index)
    gen, sp = systema()
    table = mobs(idx)
    floors = floor_acts(table, Rings(*load_index_biomes(a.index)))
    table = raise_acts(table, floors)
    missing = sorted(e for e in table if e not in sp)
    if missing:
        sys.exit("no scientific name in species.csv: " + ", ".join(missing))
    irows, final = item_rows(idx)
    write_ledger(irows + extra_rows() + mob_rows(idx, table, gen, sp), floors)
    write_ring_floors()
    nr, nl = write_recipes(idx, final), write_loot(idx, final)
    write_overrides()
    np_, nv = prune(), write_vanity(idx)
    write_data(idx, table, gen, sp)
    print(f"{len(table)} mobs, {len(irows)} item rows, {nr} recipes off, {nl} loot tables edited, "
          f"{np_} stale files removed, {nv} vanity-only items")
    if STALE:
        print("stale:\n  " + "\n  ".join(STALE))
        sys.exit(1)


if __name__ == "__main__":
    main()
