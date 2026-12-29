"""Celestisynth's eight weapons as Tinkers prefabs (#1454; rule 6, prefabs and legendaries #1007).

Same shape as Monster Expansion's weapons (gen_monster_expansion_prefabs.py, whose helpers this reuses): each weapon
is a prefab of kind LENT (prefab/LentItem; Rainfall Serenity LENT_BOW, prefab/LentBowItem, since a bow must be a
launcher to draw arrows): a Tinkers weapon built from one of our own prefab definitions (WEAPONS' template: its parts
and stats, 2 upgrade slots), drawn by Celestisynth's own GeckoLib renderer and lending its use, held tick and on-hit
effect to Celestisynth's item, whose skills stay upstream's code. The weapon joins `celestisynth:wielded_as/<weapon>`
(Celestisynth's api/item/CSWeapons), so the held passives, mid-skill locks and dual-wield checks see it as theirs. Its
model is a copy of Celestisynth's (builtin/entity with its display transforms) and its Better Combat attributes are
copied to its id; a born trait names the skill set. Plans take a celestial core, a supernal netherite ingot and the
weapon's own key material (docs/progression/families/celestial.md, act ladder), at the act of the key's place.

    python3 mods/exile-tinkers/tools/gen_celestisynth_prefabs.py mods/exile-tinkers/src/main/resources
    python3 mods/exile-tinkers/tools/gen_celestisynth_prefabs.py --lang <en_us.json>
    python3 mods/exile-tinkers/tools/gen_celestisynth_prefabs.py --ledger <gear.csv>
    python3 mods/exile-tinkers/tools/gen_celestisynth_prefabs.py --join <tag.json>   (one tag file, for land --compose)
"""
import csv, glob, io, json, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_immersive_armors_prefabs import parts, read, w  # noqa: E402
import gen_monster_expansion_prefabs as me  # noqa: E402

CS = "celestisynth"
CS_RESOURCES = "mods/celestisynth/src/main/resources"
# Rolled material tiers by act, for creative and loot rolls.
me.TIERS.update({5: (2, 3), 6: (2, 3), 7: (3, 4), 8: (3, 4)})


def cs(*items):
    return [{"item": f"{CS}:{i}"} for i in items]


BASE = cs("celestial_core", "supernal_netherite_ingot")

# weapon -> (template prefab definition, act, key fittings, lang title, trait title, trait flavour, what it does)
WEAPONS = {
    "solaris": ("dragonbone_sword", 5, cs("solar_crystal"), "Solaris",
                "Solar arts", "A trail of the sun's own fire",
                "Use: a spinning slash, then a soul dash that leaves a burning trail. Held, in either hand: fire "
                "can't hurt you."),
    "aquaflora": ("ghost_sword", 5, [{"item": "minecraft:pearlescent_froglight"}, {"tag": "minecraft:small_flowers"}],
                  "Aquaflora", "Bloom arts", "Every cut a flower",
                  "Use: blooms that pierce and bash what stands in them, a slashing frenzy, and a blink that "
                  "assassinates a marked foe. A pair, one in each hand, cuts with petals."),
    "frostbound": ("shriekers_scythe", 5, cs("wintereis_shard", "wintereis_shard"), "Frostbound",
                   "Cryogenesis", "Winter in a single reap",
                   "Use: a triple slash; held long, Cryogenesis freezes the ground and everything on it around you."),
    "crescentia": ("briar_sickle", 6, cs("lunar_scrap", "lunar_scrap"), "Crescentia",
                   "Lunar arts", "The moon pulls everything along",
                   "Use: a barrage of crescent cuts, and the Eye of the Dragon, a shot that drags foes along its "
                   "path. Held, in either hand: you take less harm."),
    "breezebreaker": ("hippogryph_sword", 6, cs("zephyr_deposit"), "Breezebreaker",
                      "Galestorm", "The wind keeps you aloft",
                      "Use: wind slashes, a whirling galestorm and attacks from a jump. Held: you leap high and "
                      "never take fall damage."),
    "keres": ("dread_knight_sword", 7, cs("crimson_piece", "crimson_piece"), "Keres",
              "Crimson arts", "It wants what it cuts",
              "Use: rend, a charging cleave and a smash that hurls you down onto your foe."),
    "rainfall_serenity": ("dragonbone_bow", 7, cs("starstruck_scrap", "starstruck_feather", "lunar_scrap"),
                          "Rainfall Serenity", "Rainfall", "A beam where an arrow was",
                          "Draw to loose piercing beams of light; sneak-use to vanish for a moment. Dropped on the "
                          "ground it stands up as a turret that fires for you, and falls back into the bow."),
    "poltergeist": ("dragonbone_axe", 8, cs("eyebomination", "eyebomination"), "Poltergeist",
                    "Cosmic steel", "It hits the world, not the foe",
                    "Use: a massive smash that bursts across the ground, then a leap back out of reach."),
}


def trait(name):
    return f"celestial_{name}"


def lang():
    out = {}
    for name, (_, _, _, title, ttitle, flavour, desc) in WEAPONS.items():
        out[f"item.exile_tinkers.{name}"] = title
        out[f"item.exile_tinkers.{name}.description"] = f"Forged around a celestial core. {desc}"
        out[f"modifier.exile_tinkers.{trait(name)}"] = ttitle
        out[f"modifier.exile_tinkers.{trait(name)}.flavor"] = flavour
        out[f"modifier.exile_tinkers.{trait(name)}.description"] = desc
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


def ledger_rows():
    """gear.csv rows: each prefab kept, each Celestisynth weapon hidden and replaced by it."""
    rows = []
    for name, (_, act, key, title, _, _, desc) in WEAPONS.items():
        rows.append(["exile_tinkers", f"exile_tinkers:{name}", title, "item", str(act),
                     "Prefab (#1454): Tinkers parts, a celestial core, supernal netherite and its key on the "
                     "assembly bench", "exile_tinkers:assembly", "smithing", str(act * 5), "keep", "none", "",
                     f"verb: {desc} (lent from Celestisynth's item, prefab/LentItem); a Tinkers weapon, modifiable "
                     f"and graded; draws Celestisynth's model"])
        rows.append([CS, f"{CS}:{name}", title, "item", str(act), "Not crafted: the prefab replaces it", "", "", "",
                     "hide", "datapack", f"exile_tinkers:{name}",
                     f"Prefab (#1454, built): it lends its use to this item, so the skills are still upstream's "
                     f"code; {CS}:wielded_as/{name}"])
    return rows


def merge_ledger(path):
    """Append the rows `path` lacks (by item id), leaving every other line as it is."""
    with open(path, newline="") as f:
        text = f.read()
    have = {r[1] for r in csv.reader(io.StringIO(text)) if len(r) > 1}
    out = io.StringIO()
    wr = csv.writer(out, lineterminator="\n")
    for r in ledger_rows():
        if r[1] not in have:
            wr.writerow(r)
    if out.getvalue():
        with open(path, "a", newline="") as f:
            if not text.endswith("\n"):
                f.write("\n")
            f.write(out.getvalue())


def leave_artefact_tags(root, item):
    """A prefab is not an Artefact form: take it back out of exile_tinkers:artefacts/* (its template may be one)."""
    for p in glob.glob(os.path.join(root, "data/exile_tinkers/tags/item/artefacts/**/*.json"), recursive=True):
        d = read(p)
        if item in d.get("values", []):
            d["values"].remove(item)
            with open(p, "w") as f:
                json.dump(d, f, indent=2)
                f.write("\n")


def main(root, tags=True):
    repo = os.path.abspath(os.path.join(root, "../../../../.."))
    cs_res = os.path.join(repo, CS_RESOURCES)
    for name, (template, act, key, *_rest) in WEAPONS.items():
        d = me.weapon_definition(read(os.path.join(root, f"data/exile_tinkers/tinkering/tool_definitions/{template}.json")),
                                 trait(name), act)
        w(root, f"data/exile_tinkers/tinkering/tool_definitions/{name}.json", d)
        w(root, f"data/exile_tinkers/tinkering/modifiers/{trait(name)}.json",
          {"level_display": "tconstruct:single_level", "modules": []})
        w(root, f"data/exile_tinkers/exile_tinkers/prefab_plans/{name}.json",
          {"output": f"exile_tinkers:{name}", "act": act, "skill": "smithing", "parts": parts(d),
           "fittings": BASE + key})
        w(root, f"assets/exile_tinkers/models/item/{name}.json",
          read(os.path.join(cs_res, f"assets/{CS}/models/item/{name}.json")))
        attrs = os.path.join(cs_res, f"data/{CS}/weapon_attributes/{name}.json")
        if os.path.exists(attrs):
            w(root, f"data/exile_tinkers/weapon_attributes/{name}.json", read(attrs))
        if tags:
            leave_artefact_tags(root, f"exile_tinkers:{name}")
        w(root, f"data/{CS}/tags/item/wielded_as/{name}.json", {"replace": False, "values": [f"exile_tinkers:{name}"]})

    if tags:
        for path in glob.glob(os.path.join(root, "data/*/tags/item/**/*.json"), recursive=True):
            join_file(path)


# Shrieker's Scythe joins tool tags through its form. Inherit the uses without minting a unique drop.
FORM_TAGS = {"shriekers_scythe": "#exile_tinkers:artefacts/scythe"}


def join_file(path):
    """Join one tag file as main() would (for land.py --compose on a tag file other lanes also edit)."""
    normalized = path.replace(os.sep, "/")
    if "/artefacts/" in normalized or os.path.basename(path) == "artefacts.json":
        return
    d = read(path)
    values = d.get("values", [])
    ids = [v if isinstance(v, str) else v.get("id") for v in values]
    changed = False
    for name, (template, *_rest) in WEAPONS.items():
        matches = f"exile_tinkers:{template}" in ids or FORM_TAGS.get(template) in ids
        if matches and f"exile_tinkers:{name}" not in ids:
            values.append(f"exile_tinkers:{name}")
            changed = True
    if changed:
        with open(path, "w") as f:
            json.dump(d, f, indent=2)
            f.write("\n")


if __name__ == "__main__":
    if sys.argv[1] == "--names":
        print(list(WEAPONS))
    elif sys.argv[1] == "--lang":
        merge_lang(sys.argv[2])
    elif sys.argv[1] == "--ledger":
        merge_ledger(sys.argv[2])
    elif sys.argv[1] == "--join":
        join_file(sys.argv[2])
    elif sys.argv[1] == "--no-tags":
        main(sys.argv[2], tags=False)
    else:
        main(sys.argv[1])
