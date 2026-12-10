"""Monster Expansion's five armour sets as Tinkers prefabs (#1470; rule 6, prefabs and legendaries #1007).

Same shape as gen_immersive_armors_prefabs.py, whose helpers this reuses: each piece is Tinkers plate armour of one
fixed design (prefab/Prefabs.SETS registers the items, `monster(<set>)`: pieces named as Monster Expansion's own items,
each wearing that item's model as its look, Tinkers' plate armour when the mod is absent), with 2 defense and 1 upgrade
slot. It is built on the assembly bench from a prefab plan: plating and maille, plus fittings carved from the monster
(plates, hides, membranes, horns, tails), which carry its act.

The set bonus stays Monster Expansion's own code (event/<Set>SetBonusEvents): it holds while every armour slot wears a
piece of the tag `monsterexpansion:armor_sets/<set>`, which the Monster Expansion pieces and these prefabs both join
(item/armor/MonsterArmorSets). Each piece is born with a trait of the bonus's name (a data modifier with no modules),
so the Tinkers tooltip says what the set does. Upstream's `armor_data` element resistances are copied to the prefab
ids, so ice and fire land on a prefab as on the Foundry's piece.

Writes tool definitions, prefab plans, item and armour models, tags, traits and armor_data; needs no jar (the divine
set is the template). Lang lines go into en_us.json with `--lang FILE` (only keys it lacks).
    python3 mods/exile-tinkers/tools/gen_monster_expansion_prefabs.py mods/exile-tinkers/src/main/resources
    python3 mods/exile-tinkers/tools/gen_monster_expansion_prefabs.py --lang <en_us.json>
The weapons (Horn of the Shattercry, Charcraw, Spire Shell Bulwark, Rimescourge, Duskrend) are not prefabs yet: their
verbs are use-and-release item code with GeckoLib renderers, still made at the Foundry (#1470 stays open for them).
"""
import json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_immersive_armors_prefabs import SLOTS, define, join_tags, parts, read, w  # noqa: E402

ME = "monsterexpansion"
ME_ARMOR_DATA = "mods/monster-expansion/src/main/resources/data/monsterexpansion/armor_data/monsterexpansion_armor.json"


def me(*items):
    return [{"item": f"{ME}:{i}"} for i in items]


# set -> (born trait, act, skill, fittings by slot, lang title)
SETS = {
    "skrythe": ("skrythe_might", 2, "smithing", {
        "helmet": me("skrythe_armorplate", "skrythe_armorplate", "skrythe_frill"),
        "chestplate": me("skrythe_armorplate", "skrythe_wing_membrane", "skrythe_wing_membrane"),
        "leggings": me("skrythe_armorplate", "skrythe_armorplate", "skrythe_tail"),
        "boots": me("skrythe_armorplate", "skrythe_armorplate")}, "Skrythe"),
    "ignathos": ("ignathos_precision", 3, "tailoring", {
        "helmet": me("ignathos_hide", "ignathos_feather", "ignathos_beak"),
        "chestplate": me("ignathos_hide", "ignathos_hide", "ignathos_talon"),
        "leggings": me("ignathos_hide", "ignathos_feather", "ignathos_tail"),
        "boots": me("ignathos_hide", "ignathos_talon")}, "Ignathos"),
    "rakoth": ("rakoth_mass", 4, "smithing", {
        "helmet": me("rakoth_carapace", "sedimentary_scarp_shell", "rakoth_horn"),
        "chestplate": me("rakoth_carapace", "rakoth_underplate", "sedimentary_scarp_shell"),
        "leggings": me("rakoth_underplate", "rakoth_carapace", "rakoth_tail"),
        "boots": me("rakoth_carapace", "rakoth_carapace")}, "Rakoth"),
    "leivekilth": ("leivekilth_frost", 5, "smithing", {
        "helmet": me("leivekilth_armorplate", "hoarfrost_shard", "hoarfrost_shard"),
        "chestplate": me("leivekilth_armorplate", "leivekilth_rimepelt", "hoarfrost_shard"),
        "leggings": me("leivekilth_armorplate", "leivekilth_rimepelt", "leivekilth_tail"),
        "boots": me("leivekilth_armorplate", "leivekilth_rimepelt")}, "Leivekilth"),
    "rhyza": ("rhyza_cloak", 8, "tailoring", {
        "helmet": me("rhyza_fur", "rhyza_fur", "rhyza_scale"),
        "chestplate": me("rhyza_scale", "rhyza_fur", "rhyza_carapace"),
        "leggings": me("rhyza_fur", "rhyza_scale", "rhyza_tail"),
        "boots": me("rhyza_scale", "rhyza_claw")}, "Rhyza"),
}
# Rolled material tiers (plating, maille) by act, for creative and loot rolls.
TIERS = {2: (1, 2), 3: (1, 2), 4: (2, 3), 5: (2, 3), 8: (3, 4)}

TRAIT_LANG = {
    "skrythe_might": ("Skrythe's might", "Lands like a falling wyvern",
                      "With all four pieces: blows can't knock you back, a fall of up to 10 blocks does no harm, and a "
                      "longer one lands as a shockwave that hurts everything around you."),
    "ignathos_precision": ("Ignathos's precision", "Strikes from the edge of reach",
                           "With all four pieces: a block more reach, and a blow on a monster from 3.5 to 5 blocks "
                           "away deals 30% more, and half again its elemental damage."),
    "rakoth_mass": ("Rakoth's mass", "Hard to stop once moving",
                    "With all four pieces: you step up whole blocks, and after 2 seconds of sprinting, arrows and "
                    "other shots glance off you."),
    "leivekilth_frost": ("Leivekilth's frost", "Rime in its wake",
                         "With all four pieces: water freezes under your feet, and a blow that lands on you has a 1 in "
                         "5 chance to burst into ice that deals 30 to everything within 2 blocks."),
    "rhyza_cloak": ("Rhyza's cloak", "Gone in a flash",
                    "With all four pieces: a Rhyza's flash can't blind you, and a blow that leaves you under a quarter "
                    "of your health cloaks you for 30 seconds, once every 90 seconds."),
}


def materials(act):
    lo, hi = TIERS[act]
    return [{"type": "tconstruct:random", "tier": {"min": lo, "max": hi}}] * 2


def with_materials(definition, act):
    for m in definition["modules"]:
        if m["type"] == "tconstruct:default_materials":
            m["materials"] = materials(act)
    return definition


def lang():
    out = {}
    for name, (trait, _, _, _, title) in SETS.items():
        for slot in SLOTS:
            out[f"item.exile_tinkers.{name}_{slot}"] = f"{title} {slot.capitalize()}"
            out[f"item.exile_tinkers.{name}_{slot}.description"] = (
                f"Carved from a {title}. {TRAIT_LANG[trait][2]}")
    for trait, (title, flavor, desc) in TRAIT_LANG.items():
        out[f"modifier.exile_tinkers.{trait}"] = title
        out[f"modifier.exile_tinkers.{trait}.flavor"] = flavor
        out[f"modifier.exile_tinkers.{trait}.description"] = desc
    return out


def merge_lang(path):
    """Add the keys `path` lacks before its closing brace, leaving every other line as it is."""
    with open(path) as f:
        text = f.read()
    have = json.loads(text)
    new = [f"  {json.dumps(k)}: {json.dumps(v, ensure_ascii=False)}" for k, v in lang().items() if k not in have]
    if not new:
        return
    body = text.rstrip()
    assert body.endswith("}")
    body = body[:-1].rstrip()
    with open(path, "w") as f:
        f.write(body + ",\n" + ",\n".join(new) + "\n}\n")


def main(root):
    armour_model = read(os.path.join(root, "assets/exile_tinkers/tinkering/armor_models/divine.json"))
    repo = os.path.abspath(os.path.join(root, "../../../../.."))
    resistances = {e["item"]: e["resistances"] for e in read(os.path.join(repo, ME_ARMOR_DATA))}
    armor_data = []
    for name, (trait, act, skill, fittings, _) in SETS.items():
        w(root, f"assets/exile_tinkers/tinkering/armor_models/{name}.json", armour_model)
        w(root, f"data/exile_tinkers/tinkering/modifiers/{trait}.json",
          {"level_display": "tconstruct:single_level", "modules": []})
        tag = []
        for slot in SLOTS:
            piece = f"{name}_{slot}"
            d = with_materials(define(read(os.path.join(
                root, f"data/exile_tinkers/tinkering/tool_definitions/divine_{slot}.json")), [f"exile_tinkers:{trait}"]),
                act)
            w(root, f"data/exile_tinkers/tinkering/tool_definitions/{piece}.json", d)
            w(root, f"data/exile_tinkers/exile_tinkers/prefab_plans/{piece}.json",
              {"output": f"exile_tinkers:{piece}", "act": act, "skill": skill, "parts": parts(d),
               "fittings": fittings[slot]})
            w(root, f"assets/exile_tinkers/models/item/{piece}.json", {"parent": f"{ME}:item/{piece}"})
            join_tags(root, f"exile_tinkers:{piece}", f"exile_tinkers:divine_{slot}")
            tag.append(f"exile_tinkers:{piece}")
            if f"{ME}:{piece}" in resistances:
                armor_data.append({"item": f"exile_tinkers:{piece}", "resistances": resistances[f"{ME}:{piece}"]})
        # the set bonus's tag (Monster Expansion's item/armor/MonsterArmorSets): our pieces count as the set
        w(root, f"data/{ME}/tags/item/armor_sets/{name}.json", {"replace": False, "values": tag})
    w(root, "data/exile_tinkers/armor_data/monster_expansion_prefabs.json", armor_data)


if __name__ == "__main__":
    if sys.argv[1] == "--names":
        print(list(SETS))
    elif sys.argv[1] == "--lang":
        merge_lang(sys.argv[2])
    else:
        main(sys.argv[1])
