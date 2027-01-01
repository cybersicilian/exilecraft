"""Generate the forge wheel, native casting recipes, registrations and fittings together.

Run from the repo root with python3 -B mods/exile-tinkers/tools/gen_workshop_casts.py [--write].
By default verifies every generated file against the source tree.
"""
import argparse
import csv
import io
import json
import zipfile
from collections import defaultdict
from pathlib import Path

from PIL import Image
from casting_catalog import CAST_ONLY, EQUIPMENT, EXISTING, FITTINGS, GEARS, ICONS, SHAPES
from stock_patterns import HAND, PATTERNS, STOCK, plate_shield
from gen_molten import time
from tinkers_sprites import jar, rows

ROOT = Path(__file__).resolve().parents[3]
MOD = Path("mods/exile-tinkers/src/main")
JAVA = MOD / "java/com/cybersicilian/exile_tinkers/forge"
RES = MOD / "resources"
DATA = RES / "data/exile_tinkers"
ASSETS = RES / "assets/exile_tinkers"
FORGE = DATA / "exile/forging"
DP = Path("datapacks/exile-progression/data")
E = "exile_tinkers:"
T = "tconstruct:"


def read(path: Path) -> dict:
    return json.loads((ROOT / path).read_text())


def sprite(pattern: list[str], ramp: list[str], mold: bool) -> bytes:
    """Stamp one silhouette into a cast or a piece of rough stock at inventory resolution."""
    image = Image.new("RGBA", (16, 16))
    pixels = {(x, y) for y, row in enumerate(pattern) for x, c in enumerate(row) if c == "#"}
    if mold:
        pixels = {(2 + x * 11 // 15, 2 + y * 11 // 15) for x, y in pixels}
    for y in range(16):
        for x in range(16):
            if mold:
                if x in (0, 15) and y in (0, 15):
                    continue
                shade = (0 if x in (0, 15) or y in (0, 15) else
                         1 if (x, y) in pixels else 6 if min(x,y) == 1 else
                         2 if max(x,y) == 14 else 5 if (x-1,y-1) in pixels else 4)
            elif (x, y) in pixels:
                shade = (0 if (x+1, y) not in pixels or (x, y+1) not in pixels else
                         1 if (x-1, y) not in pixels or (x, y-1) not in pixels else
                         6 if (x-2, y) not in pixels or (x, y-2) not in pixels else
                         4 if x+y < 16 else 3)
            else:
                continue
            image.putpixel((x, y), (*bytes.fromhex(ramp[round(shade * (len(ramp)-1) / 6)]), 255))
    stream = io.BytesIO()
    image.save(stream, format="PNG")
    return stream.getvalue()


def silhouette(key: str) -> list[str]:
    return expand(ICONS[key])


def expand(pixels: str) -> list[str]:
    return ["."*16] + ["." + "".join(c*2 for c in row) + "."
                       for row in pixels.split("/") for _ in range(2)] + ["."*16]


def generate() -> dict[Path, bytes]:
    files = {}
    tags = defaultdict(list)
    registrations = []
    names = {}
    ledger = []
    ramps = read(Path("tools/textures/palette.json"))["ramps"]
    metals = {p.stem: read(p) for p in sorted((ROOT/FORGE/"metals").glob("*.json"))}
    spec = read(Path("tools/progression/generators/_waves/fit_wave_1201_molten.json"))
    fluids = {m["metal"]: m for m in spec["covered"]}

    def emit(path: Path, value: dict) -> None:
        files[path] = (json.dumps(value, indent=2, ensure_ascii=False) + "\n").encode()

    def recipe(path: str, value: dict) -> None:
        emit(DATA/"recipe"/(path+".json"), value)

    def item(name: str, title: str, pattern: list[str], ramp: str, gate: str, act: int, mold=False) -> None:
        names["item.exile_tinkers."+name] = title
        files[ASSETS/f"textures/item/casting/{name}.png"] = sprite(pattern, ramps[ramp], mold)
        emit(ASSETS/f"models/item/{name}.json", {"parent": "minecraft:item/generated",
                                                "textures": {"layer0": E+"item/casting/"+name}})
        if mold:
            station = "exile:workbench" if name.endswith(("_precision_cast", "_refractory_cast", "_oversize_cast")) else T+"seared_table"
        elif name.startswith("fitted_"):
            station = "exile_core:bench_vise" if name[7:] in hand else "exile_core:machine_shop"
        else:
            station = T+"seared_table" if name in {f"rough_{m}_gear" for m in CAST_ONLY} else "exile:forge"
        skill = "engineering" if station in ("exile_core:machine_shop", "exile:workbench") else "smithing"
        ledger.append(["exile_tinkers", E+name, title, "item", act, gate, station, skill, "", "keep", "none", "",
                       "Unified casting #3860. " + gate])

    def outline(name: str, result: str, units: int, pattern: list[str], order: int, origin=None) -> None:
        if not origin:
            origin = min(([x,y] for y,line in enumerate(pattern) for x,c in enumerate(line) if c == "#"),
                         key=lambda p: (p[0]-7)**2+(p[1]-7)**2)
        emit(FORGE/f"parts/{name}.json", {"result": result, "ingots": units, "root": origin,
                                          "order": order, "pattern": pattern})

    hand = HAND | {p.name for p in PATTERNS if p.hand}
    emit(RES/"data/exile_core/tags/item/metal_stock/hand_filing.json", {"values": [E+"rough_"+n for n in sorted(hand)]})

    def stock(name: str, pattern: list[str], units: int, cuts: dict[str, tuple[str, int]], order: int) -> None:
        if name.removeprefix("rough_") in hand:
            finish = "File at the Bench Vise or finish in the Machine Shop."
        else:
            finish = "Finish in the Machine Shop."
        entries = ", ".join(f'"{metals[m]["material"]}", new Cut("{target}", {count})'
                            for m, (target, count) in cuts.items())
        registrations.append(f'items.register("{name}", () -> new WorkshopBlank(Map.of({entries})));')
        outline(name, E+name, units, pattern, order)
        item(name, name.replace("_"," ").title(), pattern, next(iter(cuts)) if len(cuts)==1 else "steel",
             f"Forge {units} ingot{'s' if units != 1 else ''} of {' or '.join(cuts)}. {finish}", min(fluids[m]["act"] for m in cuts))

    # Native equipment already has casts. Give its metal variants the same path from ingots.
    with zipfile.ZipFile(jar()) as z:
        for index, (name,(units,x,y)) in enumerate(EQUIPMENT.items()):
            pattern = rows(z, name)
            if name == "boots_plating":
                pattern[5] = pattern[5][:7]+"##"+pattern[5][9:]
            outline(name, T+name, units, pattern, 200+index, [x,y])

    def casts(name: str, result: str, pattern: list[str], units: int, tier: str) -> None:
        base = name+"_cast"
        title = name.replace("_"," ").title()
        pattern_item = {"type": T+"material", "match": {"item": result}}
        def register(key: str, color: str, label: str, act: int, gate: str) -> None:
            registrations.append(f'items.registerSimpleItem("{key}");')
            item(key, title+" "+label, pattern, color, gate, act, True)

        register(base, "gold", "Cast", 2, "Pour one gold ingot over a spare part")
        recipe("smeltery/casts/"+base, {"type": T+"casting_table", "cast": pattern_item, "cast_consumed": True,
               "cooling_time": 57, "fluid": {"amount": 90, "tag":"c:molten_gold"}, "result": E+base, "switch_slots": True})
        tags["gold"].append(E+base)
        tags["multi_use"].append(E+base)
        variants = []
        if tier == "ordinary":
            sand = name+"_sand_cast"
            register(sand,"parchment","Sand Cast",1,"Press a part into sand or red sand")
            for material in ("sand", "red_sand"):
                recipe(f"smeltery/casts/{name}_{material}_cast", {"type": T+"molding_table",
                       "material":{"tag": T+"casts/"+material}, "pattern":pattern_item, "result":E+sand})
            tags["sand"].append(E+sand)
            tags["single_use"].append(E+sand)
            variants.extend([(sand,True),(base,False)])
        else:
            key = name+"_"+tier+"_cast"
            precision = tier == "precision"
            register(key,"brass" if precision else "steel",tier.title()+" Cast",2 if precision else 4,
                     "Fit the gold pattern with a Precision Mechanism" if precision else "Line the gold pattern with scorched bricks")
            recipe("smeltery/casts/"+key, {"type":"minecraft:crafting_shaped","category":"misc",
                   "pattern":["P","C"] if precision else [" P ","PCP"," P "],
                   "key":{"C":{"item":E+base},"P":{"item":"create:precision_mechanism" if precision else T+"scorched_bricks"}},
                   "result":{"id":E+key}})
            tags["multi_use"].append(E+key)
            variants.append((key,False))
            if tier=="oversize":
                tags["oversize"].append(E+key)
        if name in EXISTING:
            # Newly meltable hot alloys require a lined pattern, even when the geometry is fine.
            key = name+"_refractory_cast"
            register(key,"blackened_iron","Refractory Cast",4,"Line the reusable cast with scorched bricks")
            recipe("smeltery/casts/"+key, {"type":"minecraft:crafting_shaped","category":"misc",
                   "pattern":[" P ","PCP"," P "],"key":{"C":{"item":E+variants[-1][0]},"P":{"item":T+"scorched_bricks"}},
                   "result":{"id":E+key}})
            tags["multi_use"].append(E+key)
            tags["lined"].append(E+key)
            variants.append((key,False))
        for key, consumed in variants:
            recipe("tools/parts/casting/"+key, {"type":T+("basin" if tier=="oversize" else "table")+"_casting_material",
                   "cast":{"item": E+key}, **({"cast_consumed":True} if consumed else {}), "item_cost":units, "result":result})
            tags["requires_forge"].append(E+key)

    for name,tier in EXISTING.items():
        row = read(FORGE/f"parts/{name}.json")
        casts(name,row["result"],row["pattern"],row["ingots"],tier)

    for index, shape in enumerate(SHAPES):
        pattern = silhouette(shape.icon)
        name = shape.name
        output = shape.output
        if shape.assembly:
            output = E+"fitted_"+name
            bill, target, n = shape.assembly
            parts = {k: (output if k=="X" else FITTINGS[k]) for k in sorted(set(bill)-set("/ "))}
            key = {k: ({"tag":v[1:]} if v.startswith("#") else {"item":v}) for k,v in parts.items()}
            pattern_rows = bill.split("/")
            wide = max(len(pattern_rows),len(pattern_rows[0]))>3
            recipe("fitting/"+name, {"type":"exile_core:shaped" if wide else "minecraft:crafting_shaped",
                   "category":"misc","pattern":pattern_rows,"key":key,"result":{"id":target,"count":n}})
            registrations.append(f'items.registerSimpleItem("fitted_{name}");')
            by_hand = name in hand
            item("fitted_"+name,"Fitted "+name.replace("_"," ").title(),pattern,"brass" if shape.metal=="copper" else "steel",
                 ("File or machine " if by_hand else "Machine ")+"the rough part for "+target,
                 fluids[shape.metal]["act"] if by_hand else 4)
        blank = "rough_"+name
        stock(blank,pattern,shape.units,STOCK.get(name, {shape.metal:(output,shape.count)}),300+index)
        casts(name,E+blank,pattern,shape.units,shape.tier)

    # These parts are drawn from stock. No new pour or mold is required.
    for index, part in enumerate(PATTERNS):
        name = part.name
        pattern = expand(part.pixels)
        stock("rough_"+name, pattern, part.units, part.cuts, 400+index)
        if not any(output.startswith(E+"fitted_") for output, count in part.cuts.values()):
            continue
        fitted = "fitted_"+name
        metal = next(iter(part.cuts))
        registrations.append(f'items.registerSimpleItem("{fitted}");')
        act = max(fluids[metal]["act"], 1 if part.hand else 4)
        gate = ("File at the Bench Vise or machine " if part.hand else "Machine ") + "the rough " + name.replace("_"," ")
        item(fitted, fitted.replace("_"," ").title(), pattern, metal, gate, act)
        if part.assembly is None:
            assert name == "shield_boss"
            recipe("fitting/"+name, plate_shield())
            continue
        bill, inputs, target, count = part.assembly
        key = {k: ({"tag":v[1:]} if v.startswith("#") else {"item":v}) for k,v in inputs.items()}
        key["X"] = {"item": E+fitted}
        lines = bill.split("/")
        wide = max(len(lines),len(lines[0])) > 3
        recipe("fitting/"+name, {"type":"exile_core:shaped" if wide else "minecraft:crafting_shaped",
               "category":"misc", "pattern":lines, "key":key, "result":{"id":target,"count":count}})

    # Retain the pack's existing gear casts. One material recipe owns all forgeable gears.
    stock("rough_gear",silhouette("gear"),4,{m:("exile_core:"+m+"_gear",1) for m in GEARS},290)
    for metal in CAST_ONLY:
        name = "rough_"+metal+"_gear"
        registrations.append(f'items.register("{name}", () -> new WorkshopBlank.CastOnly(new Cut("exile_core:{metal}_gear", 1)));')
        item(name,name.replace("_"," ").title(),silhouette("gear"),metal,"Cast four ingots on the table and machine the blank",fluids[metal]["act"])
    for kind,use in (("gold","multi_use"),("sand","single_use")):
        base = {"cast":{"tag":T+"casts/"+use+"/gear"},**({"cast_consumed":True} if kind=="sand" else {})}
        recipe("tools/parts/casting/gear_"+kind+"_cast",{"type":T+"table_casting_material",**base,
               "item_cost":4,"result":E+"rough_gear"})
        for metal in GEARS + CAST_ONLY:
            target = DP/f"tconstruct/recipe/smeltery/casting/metal/{metal}/gear_{kind}_cast.json"
            if metal in GEARS:
                emit(target,{"neoforge:conditions":[{"type":"neoforge:false"}]})
            else:
                emit(target,{"type":T+"casting_table",**base,"fluid":{"tag":"c:molten_"+metal,"amount":360},
                     "cooling_time":time({"tin":225,"gold":700,"zinc":420,"cast_iron":800}[metal],360),"result":E+"rough_"+metal+"_gear"})

    # Existing Tinkers equipment keeps its native gold and sand recipes for conventional melts.
    # A lining upgrades the matching gold cast without adding a second shape or metal recipe.
    protected = []
    for path in sorted((ROOT/FORGE/"parts").glob("*.json")):
        row = read(path)
        if row["result"] in protected or row.get("profile") or path.stem in EXISTING or path.stem.startswith("rough_"):
            continue
        if path.stem != row["result"].split(":")[1]:
            continue
        protected.append(row["result"])
    for result in sorted(set(protected) | {T+n for n in EQUIPMENT}):
        name = result.split(":")[1]
        row = (json.loads(files[FORGE/f"parts/{name}.json"]) if name in EQUIPMENT else read(FORGE/f"parts/{name}.json"))
        key = name+"_refractory_cast"
        registrations.append(f'items.registerSimpleItem("{key}");')
        item(key,name.replace("_"," ").title()+" Refractory Cast",row["pattern"],"steel",
             "Line the matching gold cast with scorched bricks",4,True)
        recipe("smeltery/casts/"+key, {"type":"minecraft:crafting_shaped","category":"misc",
               "pattern":[" P ","PCP"," P "],"key":{"C":{"item":result+"_cast"},"P":{"item":T+"scorched_bricks"}},
               "result":{"id":E+key}})
        recipe("tools/parts/casting/"+key,{"type":T+"table_casting_material","cast":{"item":E+key},
               "item_cost":8 if name in ("hammer_head","broad_axe_head","broad_blade") else row["ingots"],"result":result})
        tags["multi_use"].append(E+key)
        tags["lined"].append(E+key)
        tags["requires_forge"].append(E+key)
    for tag, values in tags.items():
        ns = "exile_tinkers" if tag in ("oversize","requires_forge","lined") else "tconstruct"
        emit(RES/f"data/{ns}/tags/item/casts/{tag}.json", {"replace":False, "values":sorted(values + (
             [E+"gun_barrel"+("_sand" if tag in ("single_use","sand") else "")+"_cast"] if ns=="tconstruct" else []))})

    # Fill only gaps. Keep the pack's existing fluid identity, conditional availability and heat ladder.
    for name,temp in {"nethersteel":1500,"adamant":1500,"energite":1500,"duratium":1500}.items():
        m = fluids[name]
        cond = read(DP/f"molten_metals/recipe/melting/{name}_from_ingot.json")["neoforge:conditions"]
        for kind,use in (("gold","multi_use"),("sand","single_use")):
            recipe(f"smeltery/casting/{name}/ingot_{kind}_cast",{"type":T+"casting_table","neoforge:conditions":cond,
                   "cast":{"tag":T+"casts/"+use+"/ingot"},**({"cast_consumed":True} if kind=="sand" else {}),
                   "fluid":{"amount":90,"fluid":m["fluid"]},"cooling_time":time(temp,90),"result":m["ingot"]})

    hot = []
    for name, row in metals.items():
        metal = row["tag"].split("/")[-1]
        if not row["material"].startswith(E):
            continue
        path = DATA/f"recipe/smeltery/melting/{metal}/ingot.json"
        if (ROOT/path).exists():
            # Some alloys are only melted from solid stock in the smeltery. Preserve those gates.
            melt = read(path)
            temp = melt["temperature"]
            fluid = read(RES/f"data/c/tags/fluid/molten_{metal}.json")["values"][0]
            conditions = melt["neoforge:conditions"]
            assert melt["result"] == {"amount": 90, "tag": "c:molten_"+metal}
        elif metal in fluids:
            temp = row["work_temp"]
            fluid = fluids[metal]["fluid"]
            conditions = read(DP/f"molten_metals/recipe/melting/{metal}_from_ingot.json")["neoforge:conditions"]
        else:
            continue
        if row["anvil"] >= 2:
            hot.append({"id":fluid,"required":False})
        recipe("tools/materials/casting/"+name, {"type":T+"material_fluid","output":row["material"],
               "neoforge:conditions":conditions,"fluid":{"amount":90,"fluid":fluid},"temperature":temp})

    emit(DATA/"tags/fluid/lined_casts.json", {"values":hot})
    emit(DATA/"tags/item/forge_outlines.json", {"values":sorted(set(protected) | {T+n for n in EQUIPMENT})})
    language = ASSETS/"lang/en_us.json"
    lang = read(language)
    lang.update(names)
    emit(language,lang)
    path = Path("docs/progression/ledger/gear.csv")
    stream = io.StringIO()
    stream.write("".join(line for line in (ROOT/path).read_text().splitlines(True) if "Unified casting #3860." not in line))
    csv.writer(stream,lineterminator="\n").writerows(ledger)
    files[path] = stream.getvalue().encode()
    template = (Path(__file__).parent/"WorkshopShapes.java.in").read_text()
    files[JAVA/"WorkshopShapes.java"] = template.replace("// METALS", ",\n            ".join(f'"{x["material"]}"' for x in metals.values())).replace("// REGISTRATIONS", "\n        ".join(registrations)).encode()
    return files


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--write",action="store_true")
    args = parser.parse_args()
    changes = []
    outputs = generate()
    for path, data in outputs.items():
        target = ROOT/path
        if target.exists() and target.read_bytes()==data:
            continue
        changes.append(str(path))
        if args.write:
            target.parent.mkdir(parents=True,exist_ok=True)
            target.write_bytes(data)
    if changes and not args.write:
        raise SystemExit("Regenerate casting files: "+", ".join(changes[:8]))
    print(f"{len(outputs)} casting files checked, {len(changes)} changes")


if __name__=="__main__":
    main()
