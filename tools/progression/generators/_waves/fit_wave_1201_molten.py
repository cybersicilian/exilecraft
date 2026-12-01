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
    smeltery's (ore doubling is theirs), and no fluid alloying (alloys are the mixer's item recipes and the smeltery's
    Keeper's Crucible, #930).
  - Pour: a spout fills the port's iron ingot mold with 90 mB; the mold becomes Exile Tinkers' one filled ingot mold
    (exile_tinkers:filled_ingot_mold, the fluid in a component, tinted by dyed_color); fan splashing quenches it into
    the ingot and the mold comes back; an item drain empties it again.
  - Coverage: every metal with a #c:molten_<metal> tag (or a Tinkers ingot cast), a #c:ingots tag and a molten fluid
    the ledgers keep. A metal with no kept molten fluid (aluminium, tungsten, osmium, the ChemLib-only elements,
    Exile Tinkers' forged metals) is listed in the report, not covered (#1494). In-world checks: #1493.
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
PREFER = ("tconstruct:", "createbigcannons:", "oritech:")  # whose fluid a melt makes, when a tag holds several
MERGED = {"pig_iron"}  # Tinkers' pig iron is cast iron now (gear ledger)
# The port's fluids for metals the pack doesn't have (Etcetera's bismuth, Caverns & Chasms' necromium). Its mercury
# recipes name a fluid it never registers; they go with the rest.
PORT_FLUIDS = {"bismuth": None, "necromium": None}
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


def ledger_fluids():
    """Every molten fluid row in the ledgers: {fluid id: (act, change)} (rows name a fluid with a variant suffix)."""
    out = {}
    for f in sorted(glob.glob(os.path.join(w.LEDGER, "*.csv"))):
        for r in csv.DictReader(open(f, encoding="utf-8")):
            it = r["item"]
            if "molten_" not in it or it.startswith(("recipe:", NS + ":")):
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


def still_texture(z, fluid):
    ns, path = fluid.split(":")
    if ns == "tconstruct":
        tex = json.loads(z.read(f"assets/tconstruct/mantle/fluid_texture/{path}.json"))["still"]
        tns, tpath = tex.split(":")
        return f"assets/{tns}/textures/{tpath}.png"
    return f"assets/{ns}/textures/fluid/{path}_still.png"


# ------------------------------------------------------------------------------------------------------------- metals
def metals(idx, tags, mods):
    """Every metal the pack melts: a kept molten fluid and a #c:ingots tag. Returns (covered, uncovered)."""
    tc = json.load(open(os.path.join(idx, next(f for f in os.listdir(idx) if f.startswith("NeoTinkers"))),
                       encoding="utf-8"))["recipes"]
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
                        "rgb": TINTS.get(fluid) or colour(z, still_texture(z, fluid))})
    return sorted(covered, key=lambda c: (c["act"], c["metal"])), uncovered


# ------------------------------------------------------------------------------------------------------------ recipes
def rp(path):
    return os.path.join(w.DP, NS, "recipe", path + ".json")


def write_recipes(cov):
    for c in cov:
        m, fluid, mod = c["metal"], c["fluid"], c["fluid"].split(":")[0]
        heat = "superheated" if c["act"] >= SUPERHEAT_ACT else "heated"
        forms = [("ingot", "ingots", INGOT)] + [("nugget", "nuggets", NUGGET)] * c["nugget"] + \
            [("block", "storage_blocks", BLOCK)] * c["block"]
        for form, tag, mb in forms:
            w.write(rp(f"melting/{m}_from_{form}"), {
                "type": "create:mixing", "heat_requirement": heat, "ingredients": [{"tag": f"c:{tag}/{m}"}],
                "results": [{"id": fluid, "amount": mb}],
                "neoforge:conditions": COND(mod) + [not_empty(f"c:{tag}/{m}")]})
        held = {f"{ET}:mold_fluid": fluid}
        w.write(rp(f"pouring/{m}"), {
            "type": "create:filling",
            "ingredients": [{"item": MOLD}, {"type": "neoforge:tag", "tag": c["tag"], "amount": INGOT}],
            "results": [{"id": FILLED, "components": {
                **held, "minecraft:dyed_color": {"rgb": c["rgb"], "show_in_tooltip": False}}}],
            "neoforge:conditions": COND(mod)})
        filled = {"type": "neoforge:components", "items": FILLED, "components": held}
        w.write(rp(f"quenching/{m}"), {
            "type": "create:splashing", "ingredients": [filled],
            "results": [{"id": c["ingot"]}, {"id": MOLD}],
            "neoforge:conditions": COND(mod, c["ingot"].split(":")[0])})
        w.write(rp(f"draining/{m}"), {
            "type": "create:emptying", "ingredients": [filled],
            "results": [{"id": MOLD}, {"id": fluid, "amount": INGOT}], "neoforge:conditions": COND(mod)})
    # rule 7: tags, not another mod's items
    w.write(rp("ingot_mold"), {
        "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["X X", "SSS"],
        "key": {"X": {"tag": "c:ingots/iron"}, "S": {"tag": "c:plates/iron"}},
        "result": {"count": 1, "id": MOLD}, "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": NS}]})
    # the port's own recipes all go: its fluids, molds, slag and fluid alloying (our ids above don't match these)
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
    lang = json.loads(jar.read("assets/molten_metals/lang/en_us.json"))
    out = {}
    for k, v in lang.items():
        kind, ns, path = (k.split(".", 2) + ["", ""])[:3]
        if ns == NS and kind in ("item", "block", "fluid"):
            out[path] = (v, kind) if kind == "fluid" or path not in out else out[path]  # a fluid's block is the fluid
    return out


def rows_for(cov, jar):
    items, rows = port_items(jar), []
    gate = dict(station="exile:workbench", skill="engineering", level=5)
    rows.append(w.row(NS, MOLD, "Ingot Mold", "block", 1, "Engineering 5; two iron ingots over three iron sheets",
                      **gate, change="recipe", mech="datapack", notes="Keep. Verb: Create's ingot pour, for every "
                      "metal the pack melts: a spout fills it with 90 mB of #c:molten_<metal>, a fan's splashing "
                      "quenches it into the ingot and the mold comes back (an item drain pours it out again). It casts "
                      "ingots only, so the gold casts (Act 2) keep every part shape. Recipe reads #c: tags (rule 7)"))
    rows.append(w.row(ET, FILLED, "Filled Ingot Mold", "item", 1, "A spout fills an ingot mold with 90 mB of a molten "
                      "metal", station="create:spout", change="keep", mech="code", notes="Keep: the one filled mold "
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
            rows.append(w.cut_row(NS, i, name, kind, "", "slag is cut pack-wide (frameworks); nothing here melts raw "
                                  "ore, so nothing makes it"))
        elif path.endswith("_ingot"):
            m = path[: -len("_ingot")]
            rows.append(w.row(NS, i, name, kind, "-", "Merged", change="merge", mech="datapack", rb=f"#c:ingots/{m}",
                              notes="Almost Unified picks the one item (molten_metals is in no priority list)"))
    for path, (name, kind) in sorted(items.items()):
        if kind != "fluid":
            continue
        metal = path.removeprefix("molten_")
        rb = PORT_FLUIDS.get(metal, f"#c:molten_{metal} (Tinkers' {name.lower()})")
        why = (f"one molten fluid per metal: Tinkers' at 90 mB an ingot (the port's is 144); every recipe that made "
               f"it is removed") if rb else f"{name}: a metal the pack doesn't have; every recipe that made it is removed"
        rows.append(w.cut_row(NS, f"{NS}:{path}", name, "fluid", rb or "", why))
        rows.append(w.cut_row(NS, f"{NS}:{path}_bucket", f"{name} Bucket", "item", rb or "", why))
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


def write_matrix(cov):
    w.write_matrix("materials", NS, {"name": "Create: Molten Metals (NeoForge port)", "subsystems": {"pour": w.sub(
        "Create's melt and pour", "make", 1,
        f"Every metal the pack melts ({len(cov)}) melts in a heated mixer (superheated from Act 4) into Tinkers' own "
        "fluid at Tinkers' 90 mB an ingot, and pours from a spout into an iron ingot mold that a fan quenches: the "
        "smeltery's job, done on a belt.",
        [w.take("tconstruct:smeltery", "fluid", "the one molten fluid per metal (#c:molten_*), and its units"),
         w.take("create:processing", "gate", "the heated mixer, the spout, the fan's splashing and the item drain"),
         w.take("createbigcannons:artillery", "fluid", "molten cast iron and nethersteel, which Tinkers has no fluid for",
                optional=True),
         w.take("oritech:machines", "fluid", "molten adamant, energite and duratium (Act 7-8)", optional=True)],
        leaf="make: ingots; its molten fluids feed Tinkers' casting and Big Cannons' casts")}})


def main(argv):
    if not all(a in argv for a in ("--index", "--mods", "--jar")):
        print(__doc__.strip().splitlines()[2].strip()); return 2
    arg = lambda k: argv[argv.index(k) + 1]  # noqa: E731
    jar = zipfile.ZipFile(arg("--jar"))
    w.WRITTEN.clear()
    cov, unc = metals(arg("--index"), load_tags(arg("--index")), arg("--mods"))
    write_recipes(cov)
    write_assets(jar)
    write_ledger(rows_for(cov, jar))
    write_matrix(cov)
    json.dump({"covered": cov, "uncovered": unc, "written": sorted(set(w.WRITTEN))}, open(REPORT, "w"), indent=1)
    print(json.dumps({"covered": len(cov), "uncovered": len(unc)}), "report", os.path.relpath(REPORT, w.ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
