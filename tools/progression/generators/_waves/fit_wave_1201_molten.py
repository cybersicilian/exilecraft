#!/usr/bin/env python3
"""Fit Create: Molten Metals (the NeoForge port, `molten_metals`) in as Create's melt and pour for every metal. Re-runnable.

    python3 -I tools/progression/generators/_waves/fit_wave_1201_molten.py --index DIR --mods DIR --jar MOLTEN_JAR

DIR (--index) is the content index (tools/progression/index_pack.sh, pack-run/content-index); --mods is the folder of
installed jars (pack-run/client/mods: Tinkers' and Big Cannons' fluid textures give each metal its colour); --jar is
the molten_metals jar (its item list). Writes the recipes, the recipe rules, the materials ledger rows, the materials
matrix entry, the filled mold's model and overlay texture, and fit_wave_1201_molten.json beside this file (every file
written, and the coverage table).

The calls are in docs/progression/design-calls-mod-wave-1201-d.md. In short:
  - One molten fluid per metal: Tinkers' (or Big Cannons' where Tinkers has none). Every recipe of the port's own is
    removed and its fourteen fluids, 28 per-metal filled molds, ceramic molds and slag are cut. The melt reads
    #c:ingots|nuggets|storage_blocks/<metal> at Tinkers' units (90, 10, 810 mB); the pour reads #c:molten_<metal>.
  - Melt: Create's mixer over a heated basin, superheated from Act 4 (the heat ladder: steel melts superheated, as
    Big Cannons' basin melt already does). Ingots, nuggets and blocks only: raw ore stays the crusher's and the
    smeltery's (ore doubling is theirs).
  - Alloy (Ian, 2026-12-01: fluid alloying allowed, gated by act): every Tinkers alloy the pack keeps is also a Create
    mixer recipe at Tinkers' ratios, using solids beyond two fluids. Its heat is chosen so it never opens before the alloy's act:
    heated (Act 1) when the alloy is below Act 4 and its inputs already arrive at its act, else superheated (Act 4);
    an alloy whose inputs and superheat still come before its act gets no Create recipe (the smeltery's Keeper's
    Crucible, #930, gates the smeltery's own alloying at Act 4). In Create, Act 5 and later fluid alloys also
    need the crucible touching the basin. Remelting solid stock still takes only heat.
  - Pour: a spout fills the port's iron ingot mold with 90 mB; the mold becomes Exile Tinkers' one filled ingot mold
    (exile_tinkers:filled_ingot_mold, the fluid in a component, tinted by dyed_color); fan splashing quenches it into
    the ingot and the mold comes back; an item drain empties it again.
  - Coverage: every metal with a #c:molten_<metal> tag (or a Tinkers ingot cast), a #c:ingots tag and a molten fluid
    the ledgers keep, Exile Tinkers' own molten metals among them (#1494, #1519). A metal with no kept molten fluid is
    listed in the report with the reason. In-world checks: #1493.
  - Tinkers' recipes are read as the pack runs them: the jar's, then the pack datapack's overrides of the same ids
    (brass at 2:1, cinderslime with cobalt) and Exile Tinkers' own smeltery alloys (titanium alloy, #1519).
"""
import csv, glob, io, json, os, sys, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import fit_wave_1129d as w  # noqa: E402

NS, ET = "molten_metals", "exile_tinkers"
REPORT = os.path.join(HERE, "fit_wave_1201_molten.json")
ET_RES = os.path.join(w.ROOT, "mods/exile-tinkers/src/main/resources/assets/exile_tinkers")
AU = os.path.join(w.ROOT, "pack/config/almostunified/unification/materials.json")
MOLD, FILLED = f"{NS}:ingot_mold", f"{ET}:filled_ingot_mold"
INGOT, NUGGET, BLOCK = 90, 10, 810  # Tinkers' units (rule 7: one unit per fluid)
SUPERHEAT_ACT = 4  # Blazing heat opens Act 4 (create-core ledger; Big Cannons' steel melt)
# Metals whose fluid is not Tinkers': Big Cannons' cast iron (Tinkers' pig iron merged into it) and nethersteel.
EXTRA = {"cast_iron": 1, "nethersteel": 5}
# Oritech's molten metals share one texture tinted in code (mods/oritech FluidContent.java): their tints.
TINTS = {"oritech:still_molten_adamant": 0x66A0CB, "oritech:still_molten_duratium": 0x412D5C,
         "oritech:still_molten_energite": 0xE04CFF, "oritech:still_molten_biosteel": 0x25582D}
PREFER = ("tconstruct:", ET + ":", "createbigcannons:", "oritech:")  # whose fluid a melt makes, when a tag holds several
MERGED = {"pig_iron"}  # Tinkers' pig iron is cast iron now (gear ledger)
# Acts of the port's own six ingots, which merge into the pack's (wave 1201-d coverage table).
PORT_INGOT_ACT = {"tin": 1, "lead": 2, "silver": 2, "electrum": 2, "bronze": 3, "steel": 4}

# The port's fluids for metals the pack doesn't have (Etcetera's bismuth, Caverns & Chasms' necromium). Its mercury
# recipes name a fluid it never registers; they go with the rest.
PORT_FLUIDS = {"bismuth": None, "necromium": None}
# Metals whose molten form is not 90 mB an ingot stay the smeltery's: no Create melt or mold pour (#1519).
SMELTERY_ONLY = {"fiery": "its molten form is Tinkers' fiery liquid (#c:molten_fiery): 250 mB cast over an iron ingot, "
                          "melting back into both, and the casting table is its one way (twilight ledger); no 90 mB pour"}
# Where the pack overrides or adds Tinkers recipes: {namespace: recipe folder}.
TC_DATA = {"tconstruct": os.path.join(w.DP, "tconstruct/recipe"),
           ET: os.path.join(w.ROOT, "mods/exile-tinkers/src/main/resources/data/exile_tinkers/recipe")}
COND = lambda *mods: [{"type": "neoforge:mod_loaded", "modid": m}  # noqa: E731
                      for m in dict.fromkeys((NS, ET, "create") + mods)]


def not_empty(tag):
    return {"type": "neoforge:not", "value": {"type": "neoforge:tag_empty", "tag": tag}}


# ------------------------------------------------------------------------------------------------------------- inputs
def load_tags(idx):
    """Every tag the pack defines: the index's jars, then our datapacks' and mods' `c:` tags."""
    tags = {}
    for f in glob.glob(os.path.join(idx, "*.json")):
        try:
            d = json.load(open(f, encoding="utf-8"))
        except (ValueError, UnicodeDecodeError):
            continue
        for k, v in (d.get("tags") or {}).items() if isinstance(d, dict) else ():
            tags.setdefault(k, set()).update(x if isinstance(x, str) else x.get("id", "") for x in v)
    for f in glob.glob(os.path.join(w.ROOT, "*/**/data/c/tags/*/**/*.json"), recursive=True):
        kind, path = f.split("/data/c/tags/")[1][:-5].split("/", 1)
        vals = json.load(open(f, encoding="utf-8")).get("values", [])
        tags.setdefault(f"c:{kind}/{path}", set()).update(v if isinstance(v, str) else v.get("id", "") for v in vals)
    return tags


def ledger_fluids(molten_only=True):
    """Every molten fluid row in the ledgers (every fluid row, molten or not, with molten_only False):
    {fluid id: (act, change)} (rows name a fluid with a variant suffix)."""
    out = {}
    for f in sorted(glob.glob(os.path.join(w.LEDGER, "*.csv"))):
        for r in csv.DictReader(open(f, encoding="utf-8")):
            it = r["item"]
            if ("molten_" not in it if molten_only else r["kind"] != "fluid") or it.startswith(("recipe:", NS + ":")):
                continue
            for suffix in ("_[bf]*", "_*", "*", "_block", "_bucket", ""):
                if it.endswith(suffix):
                    out.setdefault(it[: len(it) - len(suffix)], (r["act"], r["change"]))
                    break
    return out


def canonical(members, tag):
    """Almost Unified's pick for a tag: its override, else the first mod in mod_priorities."""
    au = json.load(open(AU, encoding="utf-8"))
    items = sorted(m for m in members if m and not m.startswith("#"))
    if len(items) == 1:
        return items[0]  # one item: nothing to unify (the pack's own metals: Frontier's, Wilderness')
    want = au.get("priority_overrides", {}).get(tag)
    for mod in ([want] if want else []) + au["mod_priorities"]:
        hit = [i for i in items if i.split(":")[0] == mod]
        if hit:
            return hit[0]
    sys.exit(f"no canonical item for #{tag} among {items}")


def jar_named(mods, prefix):
    hits = sorted(f for f in os.listdir(mods) if f.startswith(prefix) and f.endswith(".jar"))
    if not hits:
        sys.exit(f"no {prefix}*.jar in {mods}")
    return zipfile.ZipFile(os.path.join(mods, hits[-1]))


def colour(z, png):
    """The average colour of a fluid's still texture (all frames), as 0xRRGGBB."""
    from PIL import Image
    img = Image.open(io.BytesIO(z.read(png))).convert("RGBA")
    raw = img.tobytes()
    px = [raw[i:i + 4] for i in range(0, len(raw), 4) if raw[i + 3] > 0]
    return sum((sum(p[i] for p in px) // len(px)) << (16 - 8 * i) for i in range(3))


def et_tint(fluid):
    """Exile Tinkers' molten metals tint Tinkers' grey molten texture: the colour is in their fluid texture file."""
    tex = json.load(open(os.path.join(ET_RES, "mantle/fluid_texture", fluid.split(":")[1] + ".json"), encoding="utf-8"))
    return int(tex["color"][2:], 16)


def still_texture(z, fluid):
    ns, path = fluid.split(":")
    if ns == "tconstruct":
        tex = json.loads(z.read(f"assets/tconstruct/mantle/fluid_texture/{path}.json"))["still"]
        tns, tpath = tex.split(":")
        return f"assets/{tns}/textures/{tpath}.png"
    return f"assets/{ns}/textures/fluid/{path}_still.png"


def tinkers_recipes(idx):
    """Tinkers' recipes as the pack runs them: the jar's (content index), overlaid by the pack's files of the same ids
    and Exile Tinkers' own; a file disabled by a neoforge:false condition removes its recipe."""
    tc = dict(json.load(open(os.path.join(idx, next(f for f in os.listdir(idx) if f.startswith("NeoTinkers"))),
                             encoding="utf-8"))["recipes"])
    for ns, base in TC_DATA.items():
        for f in sorted(glob.glob(os.path.join(base, "**/*.json"), recursive=True)):
            rid, r = f"{ns}:{os.path.relpath(f, base)[:-5]}", json.load(open(f, encoding="utf-8"))
            if any(c.get("type") == "neoforge:false" for c in r.get("neoforge:conditions", [])):
                tc.pop(rid, None)
            else:
                tc[rid] = r
    return tc


# ------------------------------------------------------------------------------------------------------------- metals
def metals(idx, tags, mods):
    """Every metal the pack melts: a kept molten fluid and a #c:ingots tag. Returns (covered, uncovered)."""
    tc = tinkers_recipes(idx)
    tinkers = {k.split("/")[3] for k in tc if k.startswith("tconstruct:smeltery/casting/metal/")
               and k.endswith("/ingot_sand_cast")}
    names = tinkers | set(EXTRA) | {k[len("c:fluid/molten_"):] for k in tags if k.startswith("c:fluid/molten_")}
    rows, zips = ledger_fluids(), {"tconstruct": jar_named(mods, "NeoTinkers"),
                                   "createbigcannons": jar_named(mods, "createbigcannons")}
    covered, uncovered = [], []
    for m in sorted(names - MERGED):
        ingots = tags.get(f"c:item/ingots/{m}", set())
        if not ingots and m not in tinkers:
            continue  # glass, clay, gems, slime: not a metal
        if m in SMELTERY_ONLY:
            uncovered.append({"metal": m, "why": SMELTERY_ONLY[m]})
            continue
        fl = sorted(x for x in tags.get(f"c:fluid/molten_{m}", ()) if not x.startswith("#")) + sorted(
            y for x in tags.get(f"c:fluid/molten_{m}", ()) if x.startswith("#")
            for y in tags.get(x[1:].replace(":", ":fluid/", 1), ()))
        fl = [f for f in fl if f and "flowing" not in f]
        fluid = next((f for p in PREFER for f in fl if f.startswith(p)), fl[0] if fl else None)
        act, change = rows.get(fluid, (str(EXTRA.get(m, "")), "keep" if m in EXTRA else ""))
        if not fluid or change not in ("keep", "merge") or not ingots:
            why = "no molten fluid" if not fluid else f"its molten fluid {fluid} is {change} in the ledger" \
                if change in ("hide", "cut", "merge") else "no ingot in the pack" if not ingots else \
                f"its molten fluid {fluid} has no ledger row"
            uncovered.append({"metal": m, "why": why})
            continue
        z = zips.get(fluid.split(":")[0])
        covered.append({"metal": m, "act": int(act), "fluid": fluid, "tag": f"c:molten_{m}",
                        "ingot": canonical(ingots, f"c:ingots/{m}"),
                        "nugget": bool(tags.get(f"c:item/nuggets/{m}")),
                        "block": bool(tags.get(f"c:item/storage_blocks/{m}")),
                        "rgb": TINTS.get(fluid) or (et_tint(fluid) if fluid.startswith(ET + ":")
                                                    else colour(z, still_texture(z, fluid)))})
    return sorted(covered, key=lambda c: (c["act"], c["metal"])), uncovered


# ------------------------------------------------------------------------------------------------------------- alloys
def fluids_of(tags, tag, seen=()):
    """The fluids in a fluid tag (nested tags followed)."""
    ns, path = tag.split(":", 1)
    out = []
    for x in sorted(tags.get(f"{ns}:fluid/{path}", ())):
        if x.startswith("#") and x[1:] not in seen:
            out += fluids_of(tags, x[1:], seen + (tag,))
        elif x and "flowing" not in x:
            out.append(x)
    return out


def alloys(idx, tags, cov):
    """Every Tinkers alloy the pack keeps whose result is a covered metal, as a Create mixer alloy gated by act.

    The alloy's act is its result's (the coverage table). An input's act is the earliest act any kept fluid in its
    tag has in the ledgers. Heated (Act 1) if the alloy is below Act 4 and its inputs arrive no earlier than it;
    else superheated (Act 4); if the inputs and superheat both still come before the alloy's act, no Create recipe.
    Returns (made, skipped)."""
    tc = tinkers_recipes(idx)
    removed = set(json.load(open(os.path.join(w.DP, "exile_core/exile/recipe_rules/progression/tconstruct.json"),
                                 encoding="utf-8"))["remove"])
    rows, by_fluid, by_tag = ledger_fluids(molten_only=False),{c["fluid"]: c for c in cov}, {c["tag"]: c for c in cov}
    made, skipped = [], []
    for rid, r in sorted(tc.items()):
        if r.get("type") != "tconstruct:alloy" or rid in removed:
            continue
        res = r["result"]
        metal = by_tag.get(res.get("tag")) or by_fluid.get(res.get("fluid"))
        if not metal:
            continue  # obsidian and other non-metal results: the smeltery's alone
        ins, acts = [], []
        for i in r["inputs"]:
            # a Tinkers fluid tag the index doesn't list is named for its fluid (tconstruct:ichor, c:magma)
            fl = (fluids_of(tags, i["tag"]) or [i["tag"], "tconstruct:" + i["tag"].split(":")[1]]) if "tag" in i \
                else [i["fluid"]]
            kept = [int(rows[f][0]) for f in fl if rows.get(f, ("", ""))[1] in ("keep", "merge")
                    and rows[f][0].isdigit()] + ([by_tag[i["tag"]]["act"]] if i.get("tag") in by_tag else [])
            if not kept:
                skipped.append({"alloy": metal["metal"], "recipe": rid, "why": f"no kept fluid for {i}"})
                break
            acts.append(min(kept))
            ins.append({"type": "neoforge:tag", "tag": i["tag"], "amount": i["amount"]} if "tag" in i else
                       {"type": "neoforge:single", "fluid": i["fluid"], "amount": i["amount"]})
        else:
            act, inputs_at = metal["act"], max(acts)
            heated = act < SUPERHEAT_ACT and inputs_at >= act
            opens = max(inputs_at, 1 if heated else SUPERHEAT_ACT)
            if opens < act:
                skipped.append({"alloy": metal["metal"], "recipe": rid, "why": f"its inputs and superheat both "
                                f"come by Act {opens}, before its Act {act}: the smeltery's alone (Keeper's Crucible)"})
                continue
            mods = {metal["fluid"].split(":")[0]} | {x["fluid"].split(":")[0] for x in ins if "fluid" in x}
            made.append({"alloy": metal["metal"], "recipe": rid, "act": act, "opens": opens,
                         "heat": "heated" if heated else "superheated", "inputs": ins,
                         "result": {"id": metal["fluid"], "amount": res["amount"]}, "mods": sorted(mods)})
    return made, skipped


def basin_inputs(a):
    # Create accepts two fluid inputs. Use the matching solid volume for the rest (#3638).
    solids = {
        ("cinderslime", "tconstruct:scorched_stone", 250): {"item": "tconstruct:scorched_brick"},
        ("cinderslime", "c:molten_cobalt", 10): {"tag": "c:nuggets/cobalt"},
        ("hepatizon", "tconstruct:molten_quartz", 100): {"tag": "c:gems/quartz"},
        ("queens_slime", "c:magma", 250): {"item": "minecraft:magma_cream"},
        ("slimesteel", "tconstruct:seared_stone", 250): {"item": "tconstruct:seared_brick"},
    }
    return [solids.get((a["alloy"], x.get("tag"), x.get("amount")), x) for x in a["inputs"]]


def keeper_tag(made):
    return {"values": [{"id": a["result"]["id"], "required": False} for a in made if a["act"] >= 5]}


def alloy_gate(a):
    labels = []
    for x in basin_inputs(a):
        label = "#" + x["tag"] if "tag" in x else x.get("item") or x["fluid"]
        labels.append(f"{x['amount']} mB {label}" if "amount" in x else label)
    where = " beside the Keeper's Crucible" if a["act"] >= 5 else ""
    return f"{a['heat'].title()} mixer{where}: {' + '.join(labels)} to {a['result']['amount']} mB {a['result']['id']}"


def write_alloys(made):
    w.write(os.path.join(w.DP, "exile_core", "tags", "fluid", "keeper_alloys.json"), keeper_tag(made))
    for a in made:
        w.write(rp(f"alloying/{a['alloy']}"), {
            "type": "create:mixing", "heat_requirement": a["heat"], "ingredients": basin_inputs(a),
            "results": [a["result"]], "neoforge:conditions": COND(*a["mods"])})


# ------------------------------------------------------------------------------------------------------------ recipes
def rp(path):
    return os.path.join(w.DP, NS, "recipe", path + ".json")


def write_recipes(cov):
    for c in cov:
        m, fluid, mod = c["metal"], c["fluid"], c["fluid"].split(":")[0]
        # These fluids are registered by Oritech only with Productive Metalworks.
        available = ([{"type": "neoforge:item_exists", "item": fluid + "_bucket"}]
                     if fluid in {"oritech:still_molten_" + name for name in ("adamant", "duratium", "energite")} else [])
        heat = "superheated" if c["act"] >= SUPERHEAT_ACT else "heated"
        forms = [("ingot", "ingots", INGOT)] + [("nugget", "nuggets", NUGGET)] * c["nugget"] + \
            [("block", "storage_blocks", BLOCK)] * c["block"]
        for form, tag, mb in forms:
            w.write(rp(f"melting/{m}_from_{form}"), {
                "type": "create:mixing", "heat_requirement": heat, "ingredients": [{"tag": f"c:{tag}/{m}"}],
                "results": [{"id": fluid, "amount": mb}],
                "neoforge:conditions": COND(mod) + available + [not_empty(f"c:{tag}/{m}")]})
        held = {f"{ET}:mold_fluid": fluid}
        w.write(rp(f"pouring/{m}"), {
            "type": "create:filling",
            "ingredients": [{"item": MOLD}, {"type": "neoforge:tag", "tag": c["tag"], "amount": INGOT}],
            "results": [{"id": FILLED, "components": {
                **held, "minecraft:dyed_color": {"rgb": c["rgb"], "show_in_tooltip": False}}}],
            "neoforge:conditions": COND(mod) + available})
        filled = {"type": "neoforge:components", "items": FILLED, "components": held}
        w.write(rp(f"quenching/{m}"), {
            "type": "create:splashing", "ingredients": [filled],
            "results": [{"id": c["ingot"]}, {"id": MOLD}],
            "neoforge:conditions": COND(mod, c["ingot"].split(":")[0]) + available})
        w.write(rp(f"draining/{m}"), {
            "type": "create:emptying", "ingredients": [filled],
            "results": [{"id": MOLD}, {"id": fluid, "amount": INGOT}], "neoforge:conditions": COND(mod) + available})
    # rule 7: tags, not another mod's items
    w.write(rp("ingot_mold"), {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["X X", "SSS"],
        "key": {"X": {"tag": "c:ingots/iron"}, "S": {"tag": "c:plates/iron"}},
        "result": {"count": 1, "id": MOLD}, "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": NS}]})
    # the port's own recipes all go: its fluids, molds, slag, and its alloying on its own 144 mB fluids (ours, on
    # Tinkers' fluids, are alloying/*; our ids above don't match these)
    w.write_rules(NS, remove=[f"{NS}:{p}" for p in ("mixing/*", "filling/*", "splashing/*", "emptying/*",
                                                     "crushing/*", "slag_*", "ceramic_ingot_mold",
                                                     "unfired_ceramic_ingot_mold")])


# ------------------------------------------------------------------------------------------------------- client assets
def write_assets(jar):
    """The filled mold's model (the port's mold box plus a tinted molten face) and its grayscale molten overlay."""
    from PIL import Image
    tex = "assets/molten_metals/textures/block/"
    empty = Image.open(io.BytesIO(jar.read(tex + "ingot_mold.png"))).convert("RGBA")
    full = Image.open(io.BytesIO(jar.read(tex + "molten_iron_ingot_mold.png"))).convert("RGBA")
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    cells = [(x, y) for y in range(16) for x in range(16) if empty.getpixel((x, y)) != full.getpixel((x, y))]
    lum = {xy: sum(a * b for a, b in zip(full.getpixel(xy)[:3], (299, 587, 114))) // 1000 for xy in cells}
    top = max(lum.values())
    for xy, v in lum.items():
        g = 128 + 127 * v // top  # keep the glow's shape, never darker than mid-grey under the tint
        out.putpixel(xy, (g, g, g, 255))
    path = os.path.join(ET_RES, "textures/item/mold_fill.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out.save(path)
    w.WRITTEN.append(os.path.relpath(path, w.ROOT))
    face = lambda uv, t, **k: {"uv": uv, "texture": t, **k}  # noqa: E731
    box = {"from": [5, 0, 3], "to": [11, 4, 13], "faces": {
        "north": face([10, 12, 16, 16], "#mold"), "east": face([0, 12, 10, 16], "#mold"),
        "south": face([10, 12, 16, 16], "#mold"), "west": face([0, 12, 10, 16], "#mold"),
        "up": face([0, 0, 10, 6], "#mold", rotation=90), "down": face([0, 6, 10, 12], "#mold", rotation=90)}}
    fill = {"from": [5, 4.01, 3], "to": [11, 4.01, 13],
            "faces": {"up": face([0, 0, 10, 6], "#fill", rotation=90, tintindex=0)}}
    w.write(os.path.join(ET_RES, "models/item/filled_ingot_mold.json"), {
        "parent": f"{NS}:block/mold",
        "textures": {"mold": f"{NS}:block/ingot_mold", "fill": f"{ET}:item/mold_fill", "particle": f"{NS}:block/ingot_mold"},
        "elements": [box, fill]})


# ------------------------------------------------------------------------------------------------------------- ledger
def port_items(jar):
    if jar is None:  # no jar at hand: the port's items as the last run wrote them into the ledger
        return {r["item"].split(":", 1)[1]: (r["name"], r["kind"]) for r in csv.DictReader(
            open(os.path.join(w.LEDGER, "materials.csv"), encoding="utf-8"))
            if r["mod"] == NS and r["item"].startswith(NS + ":") and r["item"] != MOLD}
    lang = json.loads(jar.read("assets/molten_metals/lang/en_us.json"))
    out = {}
    for k, v in lang.items():
        kind, ns, path = (k.split(".", 2) + ["", ""])[:3]
        if ns == NS and kind in ("item", "block", "fluid"):
            out[path] = (v, kind) if kind == "fluid" or path not in out else out[path]  # a fluid's block is the fluid
    return out


def rows_for(cov, made, jar):
    items, rows = port_items(jar), []
    gate = dict(station="exile:workbench", skill="engineering", level=5)
    rows.append(w.row(NS, MOLD, "Ingot Mold", "block", 1, "Engineering 5; two iron ingots over three iron sheets",
                      **gate, change="recipe", mech="datapack", notes="Keep. Verb: Create's ingot pour, for every "
                      "metal the pack melts: a spout fills it with 90 mB of #c:molten_<metal>, a fan's splashing "
                      "quenches it into the ingot and the mold comes back (an item drain pours it out again). It casts "
                      "ingots only, so the gold casts (Act 2) keep every part shape. Recipe reads #c: tags (rule 7)"))
    rows.append(w.row(ET, FILLED, "Filled Ingot Mold", "item", 1, "A spout fills an ingot mold with 90 mB of a molten "
                      "metal", station="create:spout", change="keep", mech="none", notes="Keep: the one filled mold "
                      "for every metal (the fluid it holds is a component, tinted by dyed_color); replaces the port's "
                      "28 per-metal filled molds, which covered its fourteen fluids only"))
    for c in cov:
        m, heat = c["metal"], "Superheated" if c["act"] >= SUPERHEAT_ACT else "Heated"
        forms = "ingot (90 mB)" + ", nugget (10)" * c["nugget"] + ", block (810)" * c["block"]
        rows.append(w.row(NS, f"recipe:{NS}:melting/{m}_*", f"Melting {m.replace('_', ' ')}", "recipe", c["act"],
                          f"{heat} mixer: {forms} to {c['fluid']}", station="create:mechanical_mixer",
                          change="recipe", mech="datapack", notes="Create's melt: Tinkers' fluid at Tinkers' units, "
                          "so a smeltery and a basin agree to the mB"))
        rows.append(w.row(NS, f"recipe:{NS}:pouring/{m}", f"Pouring {m.replace('_', ' ')}", "recipe", c["act"],
                          f"Spout: ingot mold + 90 mB #{c['tag']}; splashing quenches it into {c['ingot']}",
                          station="create:spout", change="recipe", mech="datapack",
                          notes="Create's pour; draining/" + m + " empties a filled mold back into the fluid"))
    for a in made:
        rows.append(w.row(NS, f"recipe:{NS}:alloying/{a['alloy']}", f"Alloying {a['alloy'].replace('_', ' ')}",
                          "recipe", a["opens"], alloy_gate(a), station="create:mechanical_mixer", change="recipe", mech="datapack",
                          notes=f"Tinkers' alloy {a['recipe']} on Create's mixer (Ian, 2026-12-01); its heat keeps it "
                          f"from opening before the alloy's Act {a['act']}"))
    for path, (name, kind) in sorted(items.items()):
        i = f"{NS}:{path}"
        if i == MOLD or kind == "fluid" or path.endswith("_bucket") or (path.startswith("molten_")
                                                                         and not path.endswith("ingot_mold")):
            continue  # the fluids, their blocks and buckets: below
        metal = path.removeprefix("molten_").split("_ingot_mold")[0].split("_ceramic")[0]
        if path.startswith("molten_") and path.endswith("ingot_mold"):
            rows.append(w.cut_row(NS, i, name, kind, FILLED, f"one filled mold for every metal (the fluid is a "
                                  f"component); the port's covered its own {metal} only"))
        elif "ceramic" in path:
            rows.append(w.cut_row(NS, i, name, kind, MOLD, "a mold that cracks one pour in five is the iron mold "
                                  "with a worse number (rule 2); clay's vessels stay the pit kiln's"))
        elif path.startswith("slag"):
            rows.append(w.row(NS, i, name, kind, 0, "Never made", change="hide", mech="datapack",
                              notes="slag is cut pack-wide (frameworks); nothing here melts raw ore, so nothing makes it"))
        elif path.endswith("_ingot"):
            m = path[: -len("_ingot")]
            rows.append(w.row(NS, i, name, kind, PORT_INGOT_ACT[m], "Merged", change="merge", mech="datapack", rb=f"#c:ingots/{m}",
                              notes="Almost Unified picks the one item (molten_metals is in no priority list)"))
    for path, (name, kind) in sorted(items.items()):
        if kind != "fluid":
            continue
        metal = path.removeprefix("molten_")
        rb = PORT_FLUIDS.get(metal, f"#c:molten_{metal} (Tinkers' {name.lower()})")
        why = (f"one molten fluid per metal: Tinkers' at 90 mB an ingot (the port's is 144); every recipe that made "
               f"it is removed") if rb else f"{name}: a metal the pack doesn't have; every recipe that made it is removed"
        for iid, nm, k in ((f"{NS}:{path}", name, "fluid"), (f"{NS}:{path}_bucket", f"{name} Bucket", "item")):
            # a metal the pack doesn't have has no owner: hidden, as Tinkers' own unused fluids are (gear ledger)
            rows.append(w.cut_row(NS, iid, nm, k, rb, why) if rb else
                        w.row(NS, iid, nm, k, 9, "A metal the pack doesn't have", change="hide", mech="datapack", notes=why))
    return rows


def write_ledger(rows):
    """materials.csv: drop the port's rows and our filled mold's, append these (other lines keep their bytes)."""
    path = os.path.join(w.LEDGER, "materials.csv")
    raw = open(path, newline="", encoding="utf-8").read()
    eol = "\r\n" if "\r\n" in raw else "\n"
    lines = raw.split(eol)
    header = next(csv.reader([lines[0]]))
    keep = [ln for ln in lines if ln and not ln.startswith((NS + ",", f"{ET},{FILLED},"))]
    buf = io.StringIO()
    csv.DictWriter(buf, header, lineterminator=eol).writerows(rows)
    open(path, "w", newline="", encoding="utf-8").write(eol.join(keep) + eol + buf.getvalue())
    w.WRITTEN.append(os.path.relpath(path, w.ROOT))


def write_matrix(cov, made):
    w.write_matrix("materials", NS, {"name": "Create: Molten Metals (NeoForge port)", "subsystems": {"pour": w.sub(
        "Create's melt and pour", "make", 1,
        f"Every metal the pack melts ({len(cov)}) melts in a heated mixer (superheated from Act 4) into Tinkers' own "
        "fluid at Tinkers' 90 mB an ingot, and pours from a spout into an iron ingot mold that a fan quenches: the "
        f"smeltery's job, done on a belt. The mixer makes {len(made)} alloys with up to two liquids and solid additions. Act 5 and later fluid alloys need a Keeper's Crucible against the basin.",
        [w.take("tconstruct:smeltery", "fluid", "the one molten fluid per metal (#c:molten_*), and its units"),
         w.take("create:processing", "gate", "the heated mixer, the spout, the fan's splashing and the item drain"),
         w.take("createbigcannons:artillery", "fluid", "molten cast iron and nethersteel, which Tinkers has no fluid for",
                optional=True),
         w.take("oritech:machines", "fluid", "molten adamant, energite and duratium (Act 7-8)", optional=True),
         w.take("exile_tinkers:molten", "fluid", "the pack metals' own molten fluids (exile_tinkers:molten_*), and the one filled mold a pour makes"),
         w.take("exile_frontier:bosses", "gate", "a Keeper's Crucible touching the basin for Act 5 and later fluid alloys")],
        leaf="make: ingots; its molten fluids feed Tinkers' casting and Big Cannons' casts")}})


def main(argv):
    if not all(a in argv for a in ("--index", "--mods", "--jar")):
        print(__doc__.strip().splitlines()[2].strip()); return 2
    arg = lambda k: argv[argv.index(k) + 1]  # noqa: E731
    # Without the jar (not installed), the mold art and the port's item rows stay as the last run wrote them.
    jar = zipfile.ZipFile(arg("--jar")) if os.path.exists(arg("--jar")) else None
    w.WRITTEN.clear()
    tags = load_tags(arg("--index"))
    cov, unc = metals(arg("--index"), tags, arg("--mods"))
    made, skipped = alloys(arg("--index"), tags, cov)
    write_recipes(cov)
    write_alloys(made)
    if jar:
        write_assets(jar)
    write_ledger(rows_for(cov, made, jar))
    write_matrix(cov, made)
    json.dump({"covered": cov, "uncovered": unc, "alloys": made, "alloys_skipped": skipped,
               "written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"covered": len(cov), "uncovered": len(unc), "alloys": len(made), "skipped": len(skipped)}),
          "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
