"""Ingredient predicates, reusable tools and production outside the ordinary recipe directory."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EXILE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"


def alternatives(parts: list[dict], *, intersect: bool = False) -> dict | None:
    """Retain the separate tag names as well as the set accepted by this slot."""
    if not parts:
        return None
    opts, tags, direct = {}, {}, {}
    for s in parts:
        opts.update(dict.fromkeys(s.get("o", [])))
        if s.get("tag"):
            tags.update(dict.fromkeys(s.get("tags", [s["tag"]])))
            direct.update(dict.fromkeys(s.get("direct", [])))
        else:
            direct.update(dict.fromkeys(s.get("o", [])))
    if intersect:
        same = set(opts).intersection(*(set(s.get("o", ())) for s in parts))
        opts = {key: None for key in opts if key in same}
    slot = {"o": list(opts)}
    if tags:
        slot["tag"] = next(iter(tags))
        if len(tags) > 1:
            slot["tags"] = list(tags)
        if direct:
            slot["direct"] = list(direct)
        if intersect:
            slot["all"] = True
    return slot if tags or opts else None


def fluid_slot(source: dict, members) -> dict | None:
    if isinstance(source.get("ingredient"), dict):
        source = {**source, **source["ingredient"]}
    label = source.get("fluid_tag") or source.get("tag")
    name = source.get("name") or source.get("fluid") or source.get("id")
    if isinstance(name, str) and name.startswith("#"):
        label = name[1:]
    if label:
        label = label.lstrip("#")
        values = members(label, "fluid")
        s = {"fl": values[0] if values else "#" + label, "ft": label, "fo": values}
    elif isinstance(name, str):
        s = {"fl": name if ":" in name else "minecraft:" + name}
    else:
        return None
    if source.get("amount"):
        s["n"] = source["amount"]
    return s


def extra_inputs(row: dict, parse, members):
    """Additional slots in casting and cutting. Reusable moulds and tools are stock, not per-run inputs."""
    kind = row["type"]
    casting = kind.startswith("tconstruct:casting")
    if isinstance(row.get("base_fluid"), dict) and (slot := fluid_slot(row["base_fluid"], members)):
        yield slot
    if kind in ("farmersdelight:cooking", "farmers_spell:alchemist_cooking") and (dishes := parse(row.get("container"))):
        dishes["n"] = dishes.get("n", 1) * row["result"].get("count", 1)
        yield dishes
    if kind == "draconicevolution:fusion_crafting" and (catalyst := parse(row.get("catalyst"))):
        yield catalyst
    if kind == "botania:mana_infusion" and (block := (row.get("catalyst") or {}).get("block")):
        yield {"o": [block], "tool": True}
    if kind == "barbequesdelight:skewering":
        if side := parse(row.get("side")):
            side["n"] = row.get("sideCount", 1)
            yield side
        if stick := parse(row.get("tool")):
            yield stick
    if isinstance(row.get("fluid"), dict) and (slot := fluid_slot(row["fluid"], members)):
        yield slot
    if casting and row.get("cast") and (slot := parse(row["cast"])):
        if not row.get("cast_consumed"):
            slot["tool"] = True
        yield slot
    if row["type"] == "farmersdelight:cutting" and (slot := parse(row.get("tool"))):
        slot["tool"] = True
        yield slot


def apply_slot_roles(row: dict, name: str, value, slot: dict) -> None:
    if row["type"] == "barbequesdelight:skewering" and name == "ingredient":
        slot["n"] = row.get("ingredientCount", 1)
    if isinstance(value, dict) and value.get("consume") is False:
        slot["tool"] = True


def component_key(components: dict) -> str:
    # Key both the supplying output and the matching predicate by the same
    # component. Ignore cosmetic colour data on the output.
    if "exile_core:salted" in components:
        return "exile_core:salted"
    for key in ("exile_tinkers:mold_fluid", "complicated_bees:comb_type"):
        if isinstance(value := components.get(key), str):
            return value
    return ""


def salt_bills(recipes, members, registered):
    """Specialize SaltRecipe for required salted intermediates, preserving the base stack.

    An unmodified cut is not a product of salting. Only add a path if a
    downstream recipe requires the component, as in hide and pelt curing.
    """
    salt = "c:dusts/salt"
    choices = members(salt)
    pan = "chemlib:sodium_chloride_dust"
    extra = [pan if registered(pan) else "exile_core:sea_salt", "exile_core:rock_salt"]
    sources = [{"tag": salt, "o": choices}] if choices else []
    sources.extend({"o": [rid]} for rid in extra if rid not in choices)
    ingredient = alternatives(sources)
    saltable = {"minecraft:rotten_flesh", "exile_core:pelt", *members("c:foods/raw_fish"), *members("c:foods/raw_meat")}
    needed = {item for row in recipes for slot in row["in"] if slot.get("variant") == "exile_core:salted"
              for item in slot.get("o", [])}
    for item in sorted(needed & saltable):
        yield {"id": "exile_core:pelt_salting/" + item.replace(":", "/"), "ty": "exile_core:pelt_salting",
               "m": "exile_core", "bench": "exile_core:crafting_stump", "st": "Crafting Stump",
               "in": [{"o": [item]}, ingredient], "out": [{"o": [item], "variant": "exile_core:salted"}]}


def source_recipes(root: Path = EXILE):
    """The same data-driven handwork, clay, workshop and kiln bills as the pack's stations."""
    def records(folder):
        for path in sorted((root / folder).rglob("*.json")):
            yield path.stem, json.loads(path.read_text(encoding="utf-8"))

    for name, row in records("clay_forming"):
        cells = sum(line.count("#") for layer in row["layers"] for line in layer)
        yield ("forming/" + name, "Clay Forming", [{"item": "minecraft:clay_ball", "count": (cells + 15) // 16}],
               [{"item": row["result"], "count": row.get("count", 1)}], None)
    for name, rows in records("kiln_firing"):
        for row in rows["entries"]:
            yield ("kiln/" + name + "/" + row["input"].lstrip("#"), "Kiln", [row["input"]],
                   [{"item": row["result"], "count": row.get("count", 1)}], row.get("ticks"))
    for name, rows in records("crucible_melting"):
        for row in rows["entries"]:
            yield ("crucible/" + name + "/" + row["input"].lstrip("#"), "Crucible", [row["input"]],
                   [{"fluid": row["fluid"], "amount": row["amount"]}], row.get("ticks"))
    for name, rows in records("mould_casting"):
        for row in rows["entries"]:
            yield ("mould/" + name + "/" + row["mould"] + "/" + row["fluid"].lstrip("#"), "Casting",
                   [{"fluid": row["fluid"], "amount": row["amount"]}, {"item": row["mould"], "tool": True}],
                   [row["result"]], row.get("cool_ticks"))
    for _, rows in records("handwork"):
        for name, row in rows.items():
            if not name.startswith("_") and isinstance(row, dict) and row.get("output"):
                yield ("prep/" + name, "Prep Table", [row["input"], {"tag": row["tool"], "tool": True}],
                       [row["output"]], None)
    for _, rows in records("workshop_recipes"):
        for name, row in rows.items():
            if not name.startswith("_") and isinstance(row, dict) and row.get("result", {}).get("item"):
                yield ("workshop/" + name, "Laboratory", row["ingredients"],
                       [row["result"], *row.get("byproducts", [])], f"{row['seconds']} s" if row.get("seconds") else None)


def station_bills(parse, root: Path = EXILE):
    for key, station, inputs, outputs, time in source_recipes(root):
        ins, outs = [parse(x) for x in inputs], [parse(x) for x in outputs]
        if not ins or not all(ins + outs):
            continue
        for part, slot in zip(inputs, ins):
            if isinstance(part, dict) and part.get("tool"):
                slot["tool"] = True
        yield {"id": "station:" + key, "st": station, "ty": "exile_core:" + key.split("/")[0],
               "m": "exile_core", "in": ins, "out": outs, **({"time": time} if time else {})}


def tool_parts(data: dict) -> list[str]:
    """A tool_building recipe stores the bill on its tool definition, not in the recipe."""
    for module in data.get("modules", []):
        if module.get("type") == "tconstruct:part_stats":
            parts = module.get("parts", [])
            if parts and all(isinstance(part, str) for part in parts):
                return parts
    return []


# These standard NeoTinkers forms have wood head, handle, binding, limb, grip
# or arrow-shaft stats. Don't infer a wooden bowstring or metal armour.
WOOD_PARTS = frozenset("tconstruct:" + name for name in (
    "adze_head", "arrow_shaft", "bow_grip", "bow_limb", "broad_axe_head", "broad_blade",
    "hammer_head", "pick_head", "small_axe_head", "small_blade", "tool_binding", "tool_handle", "tough_binding",
))


def tool_bills(rows: dict, definitions: dict) -> None:
    """Expose actual assembly bills and one concrete, craftable Part Builder route.

    Cast parts and other station routes keep their own separate recipes. Derive
    the plank cost and exclusions from the active material after pack rewrites.
    """
    wood = rows.get("tconstruct:tools/materials/wood/planks/default", {})
    for row in rows.values():
        if row.get("ingredients"):
            continue
        if row.get("type") == "tconstruct:tool_building":
            result = row.get("result")
            if isinstance(result, str) and definitions.get(result):
                row["ingredients"] = definitions[result]
        if (row.get("type") == "tconstruct:part_builder" and row.get("pattern") in WOOD_PARTS
                and row.get("pattern_item") and wood.get("material") == "tconstruct:wood" and wood.get("ingredient")):
            material = {"ingredient": wood["ingredient"], "count": row["cost"] * wood["needed"] // wood["value"]}
            row["ingredients"] = [row["pattern_item"], material]
