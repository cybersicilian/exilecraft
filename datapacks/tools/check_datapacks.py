"""Checks the pack's data packs without starting Minecraft.

  python3 datapacks/tools/check_datapacks.py

Fails (exit 1) when: a JSON file doesn't parse; a placed feature or biome modifier names a feature that doesn't
exist (unless it is switched off with a count of 0, or it is the mod's own feature named by an override of that mod's
own biome modifier, which the checker can't see in the jar); an ore block (not a stone blob) is placed by more than one feature; a vanilla Overworld or Nether ore feature isn't removed in its dimension; or
ore_table.json disagrees with the features (regenerate with gen_ores.py); or a rich deposit is not held to the Frontier
ring or beyond (#1271); or one of our recipes makes an item the
ledger cuts (its result is in a recipe rule's remove_outputs, such as the generated ledger_cuts.json, #922).
"""
import json, pathlib, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
VANILLA_OVERWORLD_ORES = {
    "ore_coal_upper", "ore_coal_lower", "ore_iron_upper", "ore_iron_middle", "ore_iron_small", "ore_gold",
    "ore_gold_lower", "ore_gold_extra", "ore_redstone", "ore_redstone_lower", "ore_diamond", "ore_diamond_medium",
    "ore_diamond_large", "ore_diamond_buried", "ore_lapis", "ore_lapis_buried", "ore_copper", "ore_copper_large",
    "ore_emerald",
}
VANILLA_NETHER_ORES = {"ore_gold_nether", "ore_quartz_nether", "ore_gold_deltas", "ore_quartz_deltas",
                       "ore_ancient_debris_large", "ore_debris_small"}
errors = []

def load(p):
    try:
        return json.loads(p.read_text())
    except Exception as e:
        errors.append(f"{p.relative_to(ROOT)}: does not parse: {e}")
        return None

def rid(p, kind):
    # data/<ns>/<kind>/<path>.json -> ns:path
    parts = p.relative_to(ROOT).parts
    i = parts.index("data")
    ns = parts[i + 1]
    k = len(kind.split("/"))
    return f"{ns}:{'/'.join(parts[i + 2 + k:])[:-5]}"

docs = {}
for p in ROOT.glob("*/data/**/*.json"):
    docs[p] = load(p)
for p in ROOT.glob("*/pack.mcmeta"):
    load(p)

configured = {rid(p, "worldgen/configured_feature"): d for p, d in docs.items() if "worldgen/configured_feature" in p.as_posix()}
placed = {rid(p, "worldgen/placed_feature"): d for p, d in docs.items() if "worldgen/placed_feature" in p.as_posix()}

def switched_off(d):
    """A placed feature that places nothing (a count of 0) only turns a mod's own feature off, so it may name it."""
    return any(p.get("type") == "minecraft:count" and p.get("count") == 0 for p in d.get("placement", []))

for name, d in placed.items():
    if d and d.get("feature") not in configured and not str(d.get("feature", "")).startswith("minecraft:") \
            and not switched_off(d):
        errors.append(f"placed feature {name} names missing configured feature {d.get('feature')}")

ore_blocks = {}
feature_blocks = {}
def placed_blocks(d):
    """The blocks an ore feature places: minecraft:ore's targets, or a mod patch type's block ids (config keys ending
    in "Id", as Oritech's uranium_patch names its ore and crystal)."""
    if not d:
        return []
    if d.get("type") == "minecraft:ore":
        return [t["state"]["Name"] for t in d["config"]["targets"]]
    if not str(d.get("type", "")).startswith("minecraft:"):
        return [v for k, v in d.get("config", {}).items() if k.endswith("Id") and isinstance(v, str) and ":" in v]
    return []

# Stone blobs (ore_table.json "stones") are rock, not ore: one may be laid by several features, one per climate, as wet
# stone is everywhere and again in wet ground (#2940). Ores keep one feature each.
_table = ROOT / "exile-ores/data/exile_ores/ore_table.json"
stone_blocks = {row["block"] for row in json.loads(_table.read_text()).get("stones", [])} if _table.exists() else set()
for name, d in configured.items():
    for b in placed_blocks(d):
        if b in ore_blocks and b not in stone_blocks:
            errors.append(f"{b} is placed by both {ore_blocks[b]} and {name}")
        ore_blocks[b] = name
        feature_blocks.setdefault(name, set()).add(b)

ours = {name.split(":", 1)[0] for name in placed}  # namespaces whose features our data packs define
removed = {"#minecraft:is_overworld": set(), "#minecraft:is_nether": set()}
nether_added = set()
for p, d in docs.items():
    if not d or "neoforge/biome_modifier" not in p.as_posix():
        continue
    t = d.get("type")
    feats = d.get("features", [])
    feats = [feats] if isinstance(feats, str) else feats
    if t == "neoforge:remove_features":
        biomes = d.get("biomes", [])
        biomes = [biomes] if isinstance(biomes, str) else biomes
        for biome in removed.keys() & set(biomes):
            removed[biome] |= {f.split(":", 1)[1] for f in feats if f.startswith("minecraft:")}
    if t == "neoforge:add_features":
        ns = p.relative_to(ROOT).parts[p.relative_to(ROOT).parts.index("data") + 1]
        biomes = d.get("biomes", [])
        biomes = [biomes] if isinstance(biomes, str) else biomes
        if "#minecraft:is_nether" in biomes:
            nether_added.update(feats)
        for f in feats:
            if not f.startswith("#") and f not in placed and not (f.startswith(ns + ":") and ns not in ours):
                errors.append(f"{p.relative_to(ROOT)} adds missing placed feature {f}")

for biome, required in (("#minecraft:is_overworld", VANILLA_OVERWORLD_ORES),
                        ("#minecraft:is_nether", VANILLA_NETHER_ORES)):
    missing = required - removed[biome]
    if missing:
        errors.append(f"vanilla ore features still active in {biome}: {sorted(missing)}")

table = ROOT / "exile-ores/data/exile_ores/ore_table.json"
if table.exists():
    t = json.loads(table.read_text())
    nether_rows = [row for row in t["ores"] if row.get("dimension") == "the_nether"]
    if not nether_rows:
        errors.append("ore_table.json has no Nether ore rows")
    if not any(row.get("name") == "cobalt" for row in nether_rows):
        errors.append("ore_table.json has no Nether cobalt row")
    if {row.get("act") for row in nether_rows} != {4, 5}:
        errors.append("Nether ore rows must cover Acts 4 and 5")
    table_removed = set(t.get("removed_vanilla_features", []))
    if not {f"minecraft:{name}" for name in VANILLA_NETHER_ORES} <= table_removed:
        errors.append("ore_table.json Nether removals disagree with required vanilla features")
    for row in nether_rows:
        name = row["name"]
        feature = f"exile_ores:{name}"
        if row.get("act") not in (4, 5):
            errors.append(f"Nether ore {name} must specify Act 4 or 5")
        if feature not in nether_added:
            errors.append(f"Nether ore {name} has no Nether biome modifier")
        if feature not in placed or placed[feature].get("feature") != feature:
            errors.append(f"Nether ore {name} has no matching placed feature")
        if set(row["blocks"]) != feature_blocks.get(feature, set()):
            errors.append(f"Nether ore {name} blocks disagree with its configured feature")
    table_blocks = {b for row in t["ores"] for b in row["blocks"]} | {row["block"] for row in t.get("stones", [])}
    if table_blocks != set(ore_blocks):
        errors.append(f"ore_table.json and the features disagree: {sorted(table_blocks ^ set(ore_blocks))}")
    # Rich deposits (#1271) form only far out: the Frontier ring or beyond, never nearer spawn than the ore's own act
    # ring, and only of ores the table places, so a deposit is never the first sight of an ore.
    rings = ["wake", "settling", "frontier", "hardlands", "outlands"]
    ore_acts = {row["name"]: row["act"] for row in t["ores"]}
    for row in t.get("deposits", []):
        name = f"exile_ores:deposit_{row['name']}"
        pf, cf = placed.get(name), configured.get(name)
        if not pf or not cf or cf.get("type") != "exile_wilderness:deposit":
            errors.append(f"deposit {row['name']} has no exile_wilderness:deposit feature")
            continue
        held = [m.get("from") for m in pf.get("placement", []) if m.get("type") == "exile_wilderness:ring"]
        if len(held) != 1 or held[0] not in rings or rings.index(held[0]) < rings.index("frontier"):
            errors.append(f"deposit {row['name']} must be held to the Frontier ring or beyond, not {held}")
        elif held[0] != row["ring"]:
            errors.append(f"deposit {row['name']} ring disagrees with ore_table.json ({held[0]} vs {row['ring']})")
        blocks = {tg["state"]["Name"] for tg in cf["config"]["targets"]}
        if row["name"] in ore_acts and not blocks <= table_blocks:
            errors.append(f"deposit {row['name']} places ore the table doesn't: {sorted(blocks - table_blocks)}")
        if f"exile_ores:deposit_{row['name']}" not in {f for p_, d in docs.items() if d and "biome_modifier" in p_.as_posix()
                                                         for f in ([d.get("features")] if isinstance(d.get("features"), str) else d.get("features") or [])}:
            errors.append(f"deposit {row['name']} has no biome modifier")

# Our recipes never make a cut item (#922): Core would drop them at load by output (ledger_cuts.json, #607), so one
# here is a recipe that silently does nothing. Exact ids only; keep rules win, as in Core's RecipeRules.
def result_id(d):
    for k in ("result", "results", "output", "outputs"):
        v = d.get(k)
        v = v[0] if isinstance(v, list) and v else v
        if isinstance(v, str):
            return v
        if isinstance(v, dict):
            o = v.get("id") or v.get("item")
            return o if isinstance(o, str) else None
    return None

cut_outputs, kept = set(), set()
for p, d in docs.items():
    if isinstance(d, dict) and "/exile/recipe_rules/" in p.as_posix():
        cut_outputs |= {o for o in d.get("remove_outputs", []) if "*" not in o}
        kept |= set(d.get("keep", []))
for p, d in docs.items():
    if not isinstance(d, dict) or "/recipe/" not in p.as_posix() or "/exile/" in p.as_posix():
        continue
    if any(isinstance(c, dict) and c.get("type") == "neoforge:false" for c in d.get("neoforge:conditions") or []):
        continue
    out = result_id(d)
    if out in cut_outputs and rid(p, "recipe") not in kept:
        errors.append(f"{p.relative_to(ROOT)} makes {out}, which the ledger cuts")

if errors:
    print("\n".join(errors))
    sys.exit(1)
print(f"OK: {len(docs)} JSON files, {len(ore_blocks)} ore blocks each placed once, {sum(map(len, removed.values()))} dimension-scoped vanilla ore features removed")
