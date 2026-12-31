"""Compare repeatable material conversions in whole batches. Times are per-player cooldowns."""
from collections import Counter
from fractions import Fraction


def material_runs(bill, depth, rows):
    """Aggregate demand before rounding. Exclude prerequisites and reusable equipment."""
    demand = Counter(bill)
    made, surplus = {}, {}
    for item in sorted(depth, key=depth.get, reverse=True):
        if not demand.get(item):
            continue
        recipe = rows.get(item, {})
        if not recipe.get("cells"):
            continue
        units = demand.pop(item)
        batch = recipe["count"]
        runs = made[item] = (units + batch - 1) // batch
        if runs * batch > units:
            surplus[item] = runs * batch - units
        for key, count in recipe["cells"].items():
            demand[key] += count * runs
    return dict(runs=made, surplus=surplus, leaves=dict(demand))


def rates(routes):
    out = {}
    for key, row in routes.items():
        result = row.get("product", {})
        amount = result.get("count", row.get("fe", row.get("durability", row.get("seconds"))))
        out[key] = dict(kind=row["kind"], act=row["act"], steps=len(row["steps"]),
                        feed=row["feed"], extra=row["extra"], ticks=row["ticks"],
                        output=result.get("item", row["kind"]), units=amount,
                        batches_per_minute=1200 / row["ticks"],
                        units_per_minute=1200 * amount / row["ticks"] if row["kind"] in {"PRODUCT","REPAIR","CHARGE"} else None)
    return out


def validate(routes, rows):
    def cost(key):
        r = routes[key]
        return Fraction(r["feed"]["count"], r["product"]["count"])

    def demand(ok, label):
        if not ok:
            raise ValueError("production conversion " + label)

    coil = rows["oritech:magnetic_coil"]
    wind = routes["starfire/conductor_weaving"]
    reclaim = routes["starfire/wind_back_conductors"]
    spindle = routes["void/spindle_reclamation"]
    spool = "createaddition:copper_spool"
    demand(spindle["feed"]["item"] == "oritech:magnetic_coil" and spindle["product"]["item"] == spool
           and cost("void/spindle_reclamation") >= Fraction(coil["count"], coil["cells"][spool]), "spools")
    demand(wind["feed"]["item"] == "exile_frontier:fulgurium_ingot"
           and wind["product"]["item"] == reclaim["feed"]["item"] == "exile_frontier:fulgurium_wire"
           and reclaim["product"]["item"] == "exile_core:fulgurium_dust"
           and cost("starfire/conductor_weaving") * cost("starfire/wind_back_conductors") > 1, "conductors")
    early, late = "void/feedwater_reclaim", "orbital/orbital_cold_storage"
    for key in [early, late]:
        demand(routes[key]["feed"]["item"] == "minecraft:ice"
               and routes[key]["product"]["item"] == "minecraft:packed_ice", key)
    demand(rows["minecraft:packed_ice"]["cells"]["minecraft:ice"] > cost(early) > cost(late) > 1
           and routes[early]["act"] < routes[late]["act"], "cold storage")
    for key, recipe in routes.items():
        if not key.startswith("tuning/"):
            continue
        bench = rows[recipe["product"]["item"]]
        demand(bench["count"] == recipe["product"]["count"] == 1
               and recipe["feed"]["count"] == bench["cells"][recipe["feed"]["item"]] == 1
               and recipe["extra"]["count"] + 1 == bench["cells"][recipe["extra"]["item"]] == 4, key)


def quotes(examples, depth, rows):
    import installation_stock as stock
    bills = {name: example["bill"] for name, example in examples.items()}
    for host, plan in stock.LOADERS.items():
        for tier in plan["tiers"]:
            bills[f"{host} T{tier}"] = stock.loader_bill(host, tier)
    return {key: dict(bill=items, **material_runs(items, depth, rows)) for key, items in bills.items()}


def _require(ok, key):
    if not ok:
        raise ValueError(f"Review production balance for {key}")


def check_access(routes, acts):
    """An alternative is enough. Unknown registry paths do not prove a station is late."""
    for key, row in routes.items():
        for choices in row["steps"]:
            _require(min(acts.get(item, 0) for item in choices) <= row["act"], key)
        for field in ("feed", "extra", "product"):
            if field in row:
                _require(acts.get(row[field]["item"], 0) <= row["act"], key)


def gear_recovery(routes, pack):
    """Measure the same metal in ingot equivalents, using the best repeatable rod yield."""
    values = {}
    melt = "tconstruct:smeltery/melting/metal/"
    mills = {"iron": "createaddition:rolling/iron_ingot", "gold": "createaddition:rolling/gold_ingot",
             "steel": "exile_core:metal_family/rod/steel"}
    for metal, mill in mills.items():
        gear = "exile_core:" + metal + "_gear"
        recipe = pack.raw[melt + metal + "/gear"]
        unit = pack.raw[melt + metal + "/ingot"]["result"]
        _require(gear in pack.cell(recipe["ingredient"]) and recipe["result"]["tag"] == unit["tag"], gear)
        rod, = pack.raw[mill]["results"]
        _require(pack.raw[mill]["ingredients"] == [{"tag": "c:ingots/" + metal}]
                 and rod["id"] in pack.tags.items("c:rods/" + metal), mill)
        cost = Fraction(recipe["result"]["amount"], unit["amount"])
        for key, row in routes.items():
            if row.get("product", {}).get("item") != gear:
                continue
            supplied = 0
            for slot in (row["feed"], row["extra"]):
                item = slot["item"]
                if item == rod["id"]:
                    supplied += Fraction(slot["count"], rod["count"])
                elif any(item in pack.tags.items("c:" + form + "/" + metal) for form in ("ingots", "plates")):
                    supplied += slot["count"]
            recovered = cost * row["product"]["count"]
            _require(supplied == recovered, key)
            values[key] = dict(metal=metal, ingots=float(supplied), recovered=float(recovered))
    return values


def grinding(routes, pack):
    """Compare the full distribution, including guaranteed dust plus independent bonus rolls."""
    ores = {}
    for mineral, line in (("prismium", "prismatic_recovery"), ("tensium", "precision_tensium_grinding")):
        key = "starfire/" + line
        row = routes[key]
        raw, dust = row["feed"], row["product"]
        crush = pack.raw["exile_frontier:crushing/raw_" + mineral]
        _require(len(crush["ingredients"]) == 1 and raw["item"] in pack.cell(crush["ingredients"][0]), key)
        outputs = [v for v in crush["results"] if v["id"] == dust["item"]]
        mean = sum(Fraction(str(v.get("chance", 1))) * v.get("count", 1) for v in outputs)
        peak = sum(v.get("count", 1) for v in outputs)
        target = Fraction(dust["count"], raw["count"])
        _require(0 < mean < target < peak, key)
        ores[key] = dict(expected=float(mean * raw["count"]), maximum=peak * raw["count"], fixed=dust["count"])
    return ores


def compare_lines(routes, rows, pack):
    lens = rows["exile_core:lumen_lens"]
    for key in ("orbital/stellar_lens_reclaim", "starfire/optical_salvage"):
        route = routes[key]
        product = route["product"]
        bill = lens["cells"][product["item"]]
        _require(route["feed"]["item"] == "exile_core:lumen_lens"
                 and product["count"] * lens["count"] <= bill * route["feed"]["count"], key)
    for key, row in routes.items():
        if row.get("product", {}).get("item") == "exile_core:lumen_lens":
            tuned = next(t for t in routes.values() if t["kind"] == "PRODUCT"
                         and t["product"]["item"] == row["feed"]["item"])
            _require(tuned["extra"]["item"] == "exile_core:lumen_lens"
                     and row["product"]["count"] < tuned["extra"]["count"] * row["feed"]["count"], key)

    def output(key, item, product):
        r = routes[key]
        _require(r["product"]["item"] == product, key)
        amount, = [s["count"] for s in (r["feed"], r["extra"]) if s["item"] == item]
        return Fraction(r["product"]["count"], amount)

    shaft, alloy = "create:shaft", "create:andesite_alloy"
    saw = pack.raw["create:cutting/andesite_alloy"]
    _require(saw["ingredients"] == [{"item": alloy}] and saw["results"][0]["id"] == shaft, shaft)
    jig = output("workshops/joinery_jigs", alloy, shaft)
    haul = routes["workshops/haulage_shafts"]
    _require(jig == saw["results"][0]["count"], "joinery jigs")
    _require(haul["extra"]["item"] == "createaddition:iron_rod" and haul["feed"]["item"] == alloy
             and haul["product"]["item"] == shaft
             and haul["product"]["count"] == jig * haul["feed"]["count"] + haul["extra"]["count"], "haulage")
    pipe = rows["create:fluid_pipe"]
    _require(output("workshops/boiler_tubes", "create:copper_sheet", "create:fluid_pipe")
             > Fraction(pipe["count"], sum(pipe["cells"].values())), "boiler tubes")

    flint = "minecraft:flint"
    screen = output("workshops/millstone_screening", "minecraft:gravel", flint)
    press = output("silicon/powered_compaction", "minecraft:gravel", flint)
    _require(Fraction(1, 2) < screen < press == 1, "screening and compaction")
    for key in ("silicon/crystal_fines", "silicon/clean_carbon"):
        r = routes[key]
        _require(r["feed"]["count"] == r["product"]["count"] >= 8 * r["extra"]["count"], key)
    return dict(gear=gear_recovery(routes, pack), ore=grinding(routes, pack))
