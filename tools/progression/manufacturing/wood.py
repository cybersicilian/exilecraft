"""Trace the actual items behind captured Moonlight wood-type ingredients."""

# Entry-set prefixes used by the installed Every Compat modules. Only a registered
# candidate is usable. Never turn an unknown species into the original oak input.
MODULES = {
    "create": "c", "mcwbridges": "mcb", "mcwdoors": "mcd", "mcwfurnitures": "mcfur",
    "mcwstairs": "mws", "mcwtrpdoors": "mct", "quark": "q",
}

# Moonlight HardcodedBlockTypes, Cultural Delights' MoonlightCompat and
# Create Diesel Generators' EveryCompatCompat declare these nonstandard children.
CHILDREN = {
    "createdieselgenerators:chip_wood": {"planks": "chip_wood_block", "log": "chip_wood_beam"},
    "ars_nouveau:archwood": {"log": "blue_archwood_log", "stripped_log": "stripped_blue_archwood_log"},
    "deeperdarker:bloom": {"log": "blooming_stem", "stripped_log": "stripped_blooming_stem"},
    "culturaldelights:beanstalk": {"log": "beanstalk", "stripped_log": "stripped_beanstalk"},
    "undergarden:ancient_root": {"log": "ancient_root"},
    "burnt:smoldering_bamboo": {"log": "smoldering_bamboo_block"},
}


def resolve(slot, items):
    """Preserve unknown swaps. Tags and inserts that have no source wood stay intact."""
    if not isinstance(slot, dict) or slot.get("type") != "moonlight:block_type_swap":
        return slot
    if slot.get("block_type", "minecraft:wood_type") != "minecraft:wood_type":
        return slot
    source = slot.get("ingredient")
    if not isinstance(source, dict):
        return slot
    if "tag" in source:
        return source
    old = slot.get("from", "").partition(":")[2]
    target = slot.get("to", "")
    namespace, _, wood = target.partition(":")
    mod, _, path = source.get("item", "").partition(":")
    if not old or not namespace or not wood or not path:
        return slot

    # A prefix can identify a finish or a mounting, e.g. stripped oak or an oak rope bridge.
    prefix = next((p for p in ("", "stripped_", "rope_") if path.startswith(p + old + "_")), None)
    if prefix is None:
        return source
    suffix = path[len(prefix + old + "_"):]
    replacement = f"{prefix}{wood}_{suffix}"
    if mod == "minecraft":
        role = prefix + suffix
        child = CHILDREN.get(target, {}).get(role)
        if child:
            replacement = child
        elif suffix == "log" and f"{namespace}:{replacement}" not in items:
            replacement = f"{prefix}{wood}_stem"
        elif role == "slab" and f"{namespace}:{replacement}" not in items:
            replacement = f"{wood}_planks_slab"
        candidate = f"{namespace}:{replacement}"
    elif mod in MODULES:
        candidate = f"everycomp:{MODULES[mod]}/{namespace}/{replacement}"
    else:
        return slot
    return {"item": candidate} if candidate in items else slot
