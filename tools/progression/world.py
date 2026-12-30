#!/usr/bin/env python3
"""The pack's effective recipe world, shared by the progression checkers (check_holes.py, check_weave.py).

load(idxdir) reads every jar's content index (index_jars.py), our mods' items and tags, the data pack's tags and
recipes (disabled ones removed, replaced ones swapped in, then re-pointed as Exile Core does at load: cut parts swapped
and ingredient roles applied, ingredient_rewrite.py) and the ledger, and returns a World:
  items (registered: item models, block states, our registrations; a lang name alone is not an item, #1624),
  entity_loot (provider death tables before pack overrides), item_models (item evidence without blockstate-only ids), tags, recipes (as the game plays them), touched (recipes the data pack adds or replaces), disabled, mods
  (loaded mod ids), original (rewritten recipes as their files have them), rewrites (ingredient_rewrite.Entry list),
  roles,
  fluid_transfer and fluid_effects (Mantle's item-fluid transfers and Tinkers' fluid effects by id, ours over the
  jars'), touched_transfer (the data pack's transfers),
  resolve(tag) -> item ids, last (id -> its winning ledger row), cut (id -> family), nsfam (namespace -> family),
  enabled(recipe) -> True when every load condition is known to hold; possible(recipe) -> True unless one is known to fail.
"""
import glob, json, os, re, tomllib
from collections import defaultdict
from types import SimpleNamespace
import build
import ingredient_rewrite
import recipe_rules

ROOT = build.ROOT
DP = os.path.join(ROOT, "datapacks/exile-progression/data")
ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9_/.-]+")


def rid_from(path, base, kind):
    rel = os.path.relpath(path, base).split(os.sep)
    ns = rel[0]
    k = kind.split("/")
    return ns + ":" + "/".join(rel[1 + len(k):])[:-5]


def our_resources():
    """Source builds, including multi-loader subprojects and versioned roots such as Tide's (index_pack.sh)."""
    with open(os.path.join(ROOT, "pack", "pack.toml"), "rb") as pack:
        version = tomllib.load(pack)["versions"]["minecraft"]
    roots = ("main/resources", "generated/resources", f"main/resources-{version}",
             f"generated-{version}/resources", f"generated-{version}/neoforge-resources")
    return sorted(p for depth in ("*", "*/*") for root in roots
                  for p in glob.glob(os.path.join(ROOT, "mods", depth, "src", root)))


def _entry(x):
    """A tag entry as an id or #tag: the bare string or its "id", with minecraft's namespace when it names none
    (Chipped writes "andesite")."""
    v = x if isinstance(x, str) else x.get("id", "")
    if v and ":" not in v:
        v = ("#minecraft:" + v[1:]) if v.startswith("#") else "minecraft:" + v
    return v


def unified_tags(resolve):
    """The item tags Almost Unified unifies (pack/config/almostunified): its tag patterns over its materials, and the
    tags it substitutes into them. An item in one is rewritten to the preferred member in every recipe, so a `merge`
    row there needs no swap and no removal."""
    base = os.path.join(ROOT, "pack/config/almostunified")
    try:
        au = json.load(open(os.path.join(base, "unification/materials.json"), encoding="utf-8"))
        mats = json.load(open(os.path.join(base, "placeholders.json"), encoding="utf-8")).get("material", [])
        subs = json.load(open(os.path.join(base, "tags.json"), encoding="utf-8")).get("tag_substitutions", {})
    except (OSError, ValueError):
        return set()
    names = {t.replace("{material}", m) for t in au.get("tags", []) for m in mats} | {s for ss in subs.values() for s in ss}
    out = set()
    for t in names:
        ns, path = t.split(":", 1)
        out |= resolve(f"{ns}:item/{path}")
    return out - set(au.get("ignored_items", []))


def load(idxdir, *, fit_recipes=None):
    """Optional pack transforms run between the recipe ID and the parsed-output cuts, before ingredient swaps."""
    items, tags, recipes = set(), defaultdict(set), {}
    item_models = set()
    entity_loot = {}
    named = set()   # ids only a lang key names: a name is no registration (a phantom molten_uranium, #1624)
    transfer, effects = {}, {}   # Mantle's fluid transfers and Tinkers' fluid effects (index_jars.py, #1624)
    def walk(d):
        item_models.update(d.get("items", []))
        entity_loot.update((k, v) for k, v in d.get("loot_tables", {}).items() if ":entities/" in k)
        for i in d.get("items", []) + d.get("blocks", []):
            items.add(i)
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                named.add(p[1] + ":" + p[2])
        for t, v in d.get("tags", {}).items():
            tags[t] |= set(_entry(x) for x in v)
        for r, j in d.get("recipes", {}).items():
            recipes[r] = j
        transfer.update(d.get("fluid_transfer", {}))
        effects.update(d.get("fluid_effects", {}))
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    # our own mods' resources (index files *_src_main_resources.json) load last: their recipes override the jars' (#936)
    for f in sorted(glob.glob(os.path.join(idxdir, "*.json")), key=lambda f: (f.endswith("_src_main_resources.json"), f)):
        try:
            walk(json.load(open(f)))
        except Exception:
            pass
    idx = build.load_index(idxdir)
    # our mods: item models and block states, so a mod the index doesn't hold yet (a fork, #1348) still counts; their
    # names are only names, as a jar's are
    for root in our_resources():
        for p in glob.glob(os.path.join(root, "assets/*/models/item/*.json")):
            item = p.split(os.sep)[-4] + ":" + os.path.basename(p)[:-5]
            item_models.add(item)
            items.add(item)
        for p in glob.glob(os.path.join(root, "assets/*/blockstates/*.json")):
            items.add(p.split(os.sep)[-3] + ":" + os.path.basename(p)[:-5])
        for p in glob.glob(os.path.join(root, "assets/*/lang/en_us.json")):
            try:
                keys = json.load(open(p, encoding="utf-8"))
            except Exception:
                continue
            for k in keys:
                q = k.split(".")
                if q[0] in ("item", "block") and len(q) == 3:
                    named.add(q[1] + ":" + q[2])
    # load_index counts lang names as ids: only those a model, block state or registration backs stay (a jar with no
    # names, vanilla's server jar, gave its ids from its data, which stand)
    for ids in idx["ids"].values():
        items |= ids - named
    for java in glob.glob(os.path.join(ROOT, "mods/*/src/main/java/**/*.java"), recursive=True):
        txt = open(java, errors="replace").read()
        m = re.search(r'MODID\s*=\s*"([a-z_]+)"', txt)
        for name in re.findall(r'register(?:Simple)?(?:Item|Block)\("([a-z0-9_]+)"', txt):
            for ns in ("exile_core", "exile_frontier", "exile_commons", "exile_tinkers", "exile_wilderness"):
                if ns.replace("_", "-") in java:
                    items.add(ns + ":" + name)
    # the generated exile-tags pack is loaded in game like the data pack; then our mods
    tagroots = [DP, os.path.join(ROOT, "datapacks/exile-tags/data")] + glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data"))
    removed = defaultdict(set)   # a tag file's `remove` entries, applied after every `values` is in
    for base in tagroots:
        for p in glob.glob(os.path.join(base, "*/tags/item/**/*.json"), recursive=True) + glob.glob(os.path.join(base, "*/tags/items/**/*.json"), recursive=True):
            rel = os.path.relpath(p, base).split(os.sep)
            t = rel[0] + ":item/" + "/".join(rel[3:])[:-5]
            try:
                j = json.load(open(p))
            except Exception:
                continue
            vals = set(_entry(x) for x in j.get("values", []))
            removed[t] |= set(_entry(x) for x in j.get("remove", []))
            if j.get("replace"):
                tags[t] = vals
            else:
                tags[t] |= vals
        # our fluid tags too: a recipe that asks for #c:molten_adamant is no hole when our data pack or Exile Tinkers
        # fills the tag (only the jars' fluid tags were read, so every pour into our own molten metals read as empty)
        for p in glob.glob(os.path.join(base, "*/tags/fluid/**/*.json"), recursive=True) + glob.glob(os.path.join(base, "*/tags/fluids/**/*.json"), recursive=True):
            rel = os.path.relpath(p, base).split(os.sep)
            t = rel[0] + ":fluid/" + "/".join(rel[3:])[:-5]
            try:
                j = json.load(open(p))
            except Exception:
                continue
            vals = set(x if isinstance(x, str) else x.get("id", "") for x in j.get("values", []))
            if j.get("replace"):
                tags[t] = vals
            else:
                tags[t] |= vals
    for t, gone in removed.items():
        tags[t] -= gone
    # data pack recipes
    touched, disabled = {}, set()
    for p in glob.glob(os.path.join(DP, "*/recipe/**/*.json"), recursive=True):
        r = rid_from(p, DP, "recipe")
        try:
            j = json.load(open(p))
        except Exception:
            continue
        conds = j.get("neoforge:conditions", [])
        if any(c.get("type") == "neoforge:false" for c in conds if isinstance(c, dict)):
            disabled.add(r)
            recipes.pop(r, None)
        else:
            recipes[r] = j
            touched[r] = j
    # our fluid transfers and fluid effects over the jars' (a data pack file replaces the jar's at its id); a transfer
    # makes and takes items as a recipe does, so the data pack's count as touched (check_holes.py)
    touched_transfer = {}
    for base in [DP] + glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data")):
        for kind, into in (("mantle/fluid_transfer", transfer), ("tinkering/fluid_effects", effects)):
            for p in glob.glob(os.path.join(base, f"*/{kind}/**/*.json"), recursive=True):
                try:
                    j = json.load(open(p))
                except Exception:
                    continue
                into[rid_from(p, base, kind)] = j
                if base == DP and into is transfer:
                    touched_transfer[rid_from(p, base, kind)] = j
    rules = recipe_rules.load()
    # removed by a rule, whether or not the index knows the recipe; a keep wins, as it does in Core's RecipeRules
    disabled |= {r for r in rules.remove.exact if not rules.keep.matches(r)}
    if fit_recipes is not None:
        for r in list(recipes):
            if rules.removes_by_id(r) or recipe_rules.is_removal(recipes[r]) or not isinstance(recipes[r], dict):
                disabled.add(r)
                recipes.pop(r)
                touched.pop(r, None)
        fit_recipes(recipes, items)
        for r in list(touched):
            if r in recipes:
                touched[r] = recipes[r]
            else:
                touched.pop(r)
                disabled.add(r)
    for r in rules.drop(recipes):
        disabled.add(r)
        touched.pop(r, None)

    def resolve(tag, seen=None):
        seen = seen or set()
        if tag in seen:
            return set()
        seen.add(tag)
        out = set()
        for v in tags.get(tag, ()):
            if v.startswith("#"):
                ns, path = v[1:].split(":", 1)
                out |= resolve(f"{ns}:item/{path}", seen)
            elif v in items:
                out.add(v)
        return out

    # Core's load-time rewrite: cut parts swapped, ingredient roles applied (ingredient_rewrite.py, #1675). `original`
    # keeps each rewritten recipe as its file has it; `rewrites` lists every slot matched (check_roles.py reads it).
    rewriter = ingredient_rewrite.Rewriter(items, lambda t: resolve(tag_key(t)), OUT_KEYS, IN_KEYS)
    original, rewrites = rewriter.all(recipes)
    for r in original:
        if r in touched:
            touched[r] = recipes[r]

    # cut items from the ledger
    rows, _ = build.read_rows()
    retired_mobs = {r["item"][4:] for r in rows if r["item"].startswith("mob:") and
                    (r["change"] in {"cut", "merge", "hide"} or (r["change"] == "worldgen" and r.get("replaced_by")))}
    # later rows win for the same id, as in build.py (a precise keep row after a cut glob keeps the id)
    last = {}
    for r in rows:
        for i in build.expand(r["item"], idx):
            last[i] = r
    cut = {i: r["_family"] for i, r in last.items() if r["change"] == "cut"}
    nsfam = {ns: f for f, nss in build.families_from_readme().items() for ns in nss}

    mods = set()
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            d = json.load(open(f))
        except Exception:
            continue
        def mw(d):
            for m in d.get("mods", []):
                if m.get("id"):
                    mods.add(m["id"])
            if not d.get("mods"):  # a source folder of ours (no mods.toml): its registered namespaces are its mods
                mods.update(i.split(":")[0] for i in d.get("items", []) + d.get("blocks", []) if ":" in i)
            for sub in d.get("jarjar", {}).values():
                mw(sub)
        mw(d)
    mods |= {"minecraft", "neoforge", "exile_core", "exile_frontier", "exile_commons", "exile_tinkers", "exile_wilderness"}

    def cond_ok(c):
        """True, False, or None (unknown: a mod's own condition, e.g. a Quark module flag)."""
        if not isinstance(c, dict):
            return None
        t = c.get("type", "")
        if t in ("neoforge:mod_loaded", "forge:mod_loaded"):
            return c.get("modid") in mods
        if t in ("neoforge:not", "forge:not"):
            v = cond_ok(c.get("value"))
            return None if v is None else not v
        if t in ("neoforge:and", "forge:and"):
            vs = [cond_ok(x) for x in c.get("values", [])]
            return False if False in vs else (None if None in vs else True)
        if t in ("neoforge:or", "forge:or"):
            vs = [cond_ok(x) for x in c.get("values", [])]
            return True if True in vs else (None if None in vs else False)
        if t in ("neoforge:true",):
            return True
        if t in ("neoforge:false",):
            return False
        if t in ("neoforge:tag_empty",):
            return None
        return None


    def enabled(j):
        if not isinstance(j, dict):  # a recipe file that parses to null or a list never loads (Pam's, #3070)
            return False
        conds = j.get("neoforge:conditions") or j.get("conditions") or []
        vs = [cond_ok(c) for c in conds] if isinstance(conds, list) else []
        return not (False in vs or None in vs)

    def possible(j):
        """True unless a condition is known to fail: a mod's own feature flag (Copycats+, Supplementaries) counts."""
        if not isinstance(j, dict):
            return False
        conds = j.get("neoforge:conditions") or j.get("conditions") or []
        return not (isinstance(conds, list) and False in [cond_ok(c) for c in conds])

    merged = {i: r for i, r in last.items() if r["change"] == "merge"}
    return SimpleNamespace(items=items, item_models=item_models, entity_loot=entity_loot,
                           retired_mobs=retired_mobs, tags=tags, recipes=recipes, touched=touched, disabled=disabled, mods=mods,
                           fluid_transfer=transfer, touched_transfer=touched_transfer, fluid_effects=effects,
                           original=original, rewrites=rewrites, roles=rewriter.roles, resolve=resolve, last=last, cut=cut, nsfam=nsfam, idx=idx, enabled=enabled,
                           possible=possible, merged=merged, unified=unified_tags(resolve))


# Input and output keys across the pack's recipe types: vanilla, Create and most mods use the first; Ars' apparatus
# (pedestalItems, reagent), Botania (input, catalysts), Neo Vitae (input, baseinput, addedinput), smithing (base,
# addition, template), casting (cast) and CelesTech, whose keys are Spanish (entradas, salidas).
OUT_KEYS = ("result", "results", "output", "outputs", "salidas", "chance_outputs",
            "salida", "resultado")  # CelesTech: the fabricator's and the foundry and shipyard's result
IN_KEYS = ("key", "ingredients", "ingredient", "inputs", "input", "entradas", "pedestalItems", "reagent", "catalysts",
           "baseinput", "addedinput", "transformInput", "gemInput", "base", "addition", "template", "cast", "material",
           "activation_item",  # a Goety ritual takes its activation item
           "offerings", "center")  # Hexalia's ritual table: what is offered round the centre item


def tag_key(tag):
    ns, path = tag.split(":", 1) if ":" in tag else ("minecraft", tag)
    return f"{ns}:item/{path}"


def recipe_io(j, world):
    """(outputs, inputs) of a recipe. outputs: item ids. inputs: (label, ids), label an id or '#tag'."""
    outs, ins = [], []
    def rec(o, key=None):
        if isinstance(o, dict):
            if key in OUT_KEYS:
                for k in ("item", "id"):
                    if isinstance(o.get(k), str) and ID.fullmatch(o[k]):
                        outs.append(o[k])
            elif key is not None:
                if isinstance(o.get("tag"), str):
                    ins.append(("#" + o["tag"], world.resolve(tag_key(o["tag"]))))
                for k in ("item", "id"):
                    if isinstance(o.get(k), str) and ID.fullmatch(o[k]):
                        ins.append((o[k], {o[k]}))
            for k, v in o.items():
                if k in ("neoforge:conditions", "conditions", "type"):
                    continue
                if k in ("item", "id") and isinstance(v, str):
                    continue  # read above: walking into it again counted {"result": {"id": x}} twice
                rec(v, k if k in OUT_KEYS + IN_KEYS else key)
        elif isinstance(o, list):
            for v in o:
                rec(v, key)
        elif isinstance(o, str) and key in ("result", "output") and ID.fullmatch(o):
            outs.append(o)
        elif isinstance(o, str) and key == "inputs":
            # Superb Warfare's vehicle assembling lists its inputs as strings: "5 minecraft:iron_ingot", "#minecraft:boats"
            name = re.sub(r"^\d+\s+", "", o)
            if name.startswith("#") and ID.fullmatch(name[1:]):
                ins.append((name, world.resolve(tag_key(name[1:]))))
            elif ID.fullmatch(name):
                ins.append((name, {name}))
    rec(j)
    return outs, ins
