"""Check specific stars, signatures, gas and heat for the first reachable stellar materials.

An item id alone loses the star component of a core or the heat source in a crucible.
The table uses the effective recipes and one working orbit per product. It does not
predict the sky, player aim, stellar lifetime, supply throughput or collapse rolls.
"""
from math import sqrt

# Surface temperature, radius, tier, signature. CalorAstro and TipoAstro, CelesTech 0.1.10.
STARS = {
    "estrella_fulgurante": (3000, 4, 1, "llamaradas"),
    "enana_naranja": (4500, 5.5, 2, None),
    "enana_blanca": (25000, 3, 2, None),
    "variable_cefeida": (6000, 10.5, 3, "pulsos"),
    "pulsar": (1000000, 2.5, 4, "neutrones"),
    "magnetar": (1000000, 3, 4, "campo"),
}
# Recipe, heat source, example distance, melting point, product, feed, count
ORBIT = (
    ("plasma_condensado", "estrella_fulgurante", 12, 1200, "condensed_plasma", "celestech:flare_plasma", 1),
    ("aleacion_solar", "enana_naranja", 8, 2600, "solar_alloy", "c:ingots/gold", 1),
    ("lente_moissanita", "enana_naranja", 8.5, 2500, "moissanite_lens", "minecraft:amethyst_shard", 2),
    ("aleacion_iridio", "enana_blanca", 14, 8000, "iridium_alloy", "minecraft:netherite_scrap", 1),
    ("diamante_estelar", "enana_blanca", 16, 7500, "stellar_diamond", "minecraft:coal_block", 1),
    ("barra_tecnecio", "variable_cefeida", 19, 3000, "technetium_rod", "c:dusts/redstone", 4),
    ("neutronio", "pulsar", 30, 200000, "neutronium", "celestech:stellar_matter", 2),
)
# Additional solids, then millibuckets of nebula gas, enriched gas, hydrogen, helium and deuterium.
CORES = {
    "estrella_fulgurante": ({"stardust": 2, "flare_plasma": 1}, (1000, 0, 2000, 0, 0)),
    "enana_naranja": ({"stardust": 3}, (2000, 0, 3000, 500, 0)),
    "enana_blanca": ({"degenerate_matter": 8}, (0, 0, 0, 500, 0)),
    "variable_cefeida": ({"stardust": 3, "pulsing_crystal": 1}, (0, 3000, 0, 2000, 0)),
    "estrella_azul": ({"stardust": 4}, (0, 4000, 0, 2000, 0)),
    "hipergigante": ({"stardust": 8, "condensed_stellar_wind": 1}, (0, 12000, 0, 4000, 2000)),
}
GASES = ("celestech:nebula_gas", "celestech:enriched_gas", "chemlib:hydrogen_fluid", "c:helium", "celestech:deuterium")


def heat_at(star, distance):
    surface, radius, tier, signature = STARS[star]
    if not radius + 1 <= distance <= 40:
        raise ValueError(f"invalid orbit for {star}")
    return surface * sqrt(radius / (2 * distance))


def check(raw):
    for name, star, distance, fusion, product, feed, count in ORBIT:
        rule = raw["celestech:fundicion/" + name]
        _, _, tier, signature = STARS[star]
        limit = 4000 if tier == 1 else (18000 if tier < 4 else float("inf"))
        if rule.get("firma") not in (None, signature) or rule["fusion"] != fusion:
            raise ValueError(f"review signature or heat for {name}")
        if rule.get("delicada"):
            limit = min(limit, 1.5 * fusion)
        if not fusion <= heat_at(star, distance) <= limit:
            raise ValueError(f"check orbit for {name}")
        if rule["resultado"] != {"id": "celestech:" + product, "count": 1}:
            raise ValueError(f"review output for {name}")
        first, *rest = rule["entradas"]
        extra = [{"count": 1, "item": "celestech:containment_glass"}] if product == "condensed_plasma" else []
        if first["count"] != count or rest != extra:
            raise ValueError(f"review quantity or secondary stock for {name}")
        if product == "neutronium":
            first = next(v for v in first["children"] if v["components"]["celestech:astro"] == "estrella_azul")
        if feed not in (first.get("item"), first.get("tag"), first.get("items")):
            raise ValueError(f"review charge for {name}")
    if heat_at("estrella_fulgurante", 5) >= 2600 or STARS["pulsar"][3] == STARS["magnetar"][3]:
        raise ValueError("review first solar alloy and neutron flux")
    for star, (stock, gases) in CORES.items():
        rule = raw["celestech:condensador/nucleo_" + star]
        first, *rest = rule["entradas"]
        mark = {"celestech:astro": star}
        result = rule["salidas"][0]["item"]
        if (first["items"] != "celestech:stellar_matter" or first["count"] != 1 or first["components"] != mark
                or result != {"components": mark, "count": 1, "id": "celestech:nebula_core"}):
            raise ValueError(f"broken component path for {star}")
        paid = {v["item"]: v["count"] for v in rest}
        actual = {v.get("tag", v.get("fluid")): v["amount"] for v in rule["fluidos_entrada"]}
        if (paid != {"celestech:" + k: n for k, n in stock.items()}
                or actual != {k: n for k, n in zip(GASES, gases, strict=True) if n}):
            raise ValueError(f"wrong solids or gases for {star}")
