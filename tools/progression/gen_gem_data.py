#!/usr/bin/env python3
"""Write the new gems' Apotheosis data from the roster (#1509).

    python3 tools/progression/gen_gem_data.py           (write)
    python3 tools/progression/gen_gem_data.py --check   (fail when a file is missing, stale or stray)

Reads docs/progression/gems.json (who: id, gem id, act, name) and docs/progression/gem_bonuses.json (what: each
gem's bonus at perfect purity). For every gem whose bonus is `data` or `hook` it writes:

- data/exile_tinkers/gems/<family>/<id>.json (spell gems gems/spell/<id>.json): one bonus, weights on the world
  tiers from the gem's act on, a dimension constraint where its home is one, min purity flawed from Act 7;
- the gem's lang name (item.apotheosis.gem.<gem id>) in the Apotheosis gem-name file beside the renamed ones;
- for spell gems, the item model at apotheosis:item/gems/spell/<id> (Apotheosis looks gem models up by the gem id's
  path in its own namespace) on Iron's own gem art, which Iron's ships without data.

Values are rule 10 defaults: the perfect value from gem_bonuses.json, lower purities a LADDER share of it.
"""
import json, math, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ROSTER = os.path.join(ROOT, "docs/progression/gems.json")
SPECS = os.path.join(ROOT, "docs/progression/gem_bonuses.json")
RES = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources")
GEMS_DIR = os.path.join(RES, "data/exile_tinkers/gems")
LANG = os.path.join(RES, "assets/apotheosis/lang/en_us.json")
MODELS = os.path.join(RES, "assets/apotheosis/models/item/gems")
OWNED = ("spell",)  # model folders this script owns; combat gems' sprites are #1508

PURITIES = ("cracked", "chipped", "flawed", "normal", "flawless", "perfect")
LADDER = dict(zip(PURITIES, (0.2, 0.35, 0.5, 0.65, 0.8, 1.0)))  # share of the perfect value
LATE_ACT = 7  # from here a gem drops flawed and up, like Apotheosis's dimension gems
# Apotheosis world tiers by act: WorldTiers.forAct (Haven 0-1, Frontier 2-3, Ascent 4-5, Summit 6-8, Pinnacle 9+).
TIERS = (("haven", 0), ("frontier", 2), ("ascent", 4), ("summit", 6), ("pinnacle", 9))
WEIGHT = {"weight": 25, "quality": 1.0}  # a quarter of a core gem's 100: fights are one road of several
CLASSES = {
    "armor": {"key": "armor", "types": [f"apotheosis:{s}" for s in ("helmet", "chestplate", "leggings", "boots")]},
    "melee": {"key": "light_weapon", "types": ["apotheosis:melee_weapon", "apotheosis:trident"]},
    "weapons": {"key": "weapons", "types": ["apotheosis:melee_weapon", "apotheosis:trident", "apotheosis:bow"]},
    "tools": "apotheosis:breaker",
    "shield": "apotheosis:shield",
    "helmet": "apotheosis:helmet",
    "chestplate": "apotheosis:chestplate",
    "leggings": "apotheosis:leggings",
    "boots": "apotheosis:boots",
    "accessory": "exile_tinkers:accessory",  # worn jewels (#684)
}
# A spell gem's accessory bonus also sets in a gem staff (#1515, held: jewel/GemStaffCategory); it counts only in
# electrum (ResonantBonus). Combat gems' accessory bonuses stay jewels-only.
SPELL_CLASS = {"key": "spell", "types": ["exile_tinkers:accessory", "exile_tinkers:gem_staff"]}
APOTHEOSIS_TYPES = ("attribute", "multi_attribute", "enchantment", "mob_effect")
HOOKS = ("effect_ward", "worn_effect", "by_daylight", "sight", "aura", "calm", "mount_ward", "storm_call", "skill_xp")
EFFECT_TARGETS = ("attack_self", "attack_target", "hurt_self", "hurt_attacker", "break_self", "arrow_self",
                  "arrow_target", "block_self", "block_attacker", "projectile_self")


def tiers(act):
    first = max(i for i, (_, a) in enumerate(TIERS) if act >= a)
    return {name: dict(WEIGHT) for name, _ in TIERS[first:]}


def ladder(purities, f):
    return {p: f(LADDER[p]) for p in purities}


def num(x):
    return round(x, 4) if x != int(x) else int(x)


def values(spec, purities):
    if "flat" in spec:
        return ladder(purities, lambda s: spec["flat"])
    if "level" in spec:
        return ladder(purities, lambda s: max(1, math.ceil(spec["level"] * s - 1e-9)))
    if "amplifier" in spec:  # a hook whose value is an effect amplifier: grows to the peak at the top
        return ladder(purities, lambda s: math.floor(spec["amplifier"] * s + 1e-9))
    if "effect" in spec:
        e = spec["effect"]
        return ladder(purities, lambda s: {"duration": max(20, round(e["duration"] * s)), "amplifier": e["amplifier"],
                                           "cooldown": e["cooldown"]})
    return ladder(purities, lambda s: num(spec["peak"] * s))


def bonus(spec, purities, kind=None):
    t = spec["type"]
    cls = SPELL_CLASS if kind == "spell" and spec["class"] == "accessory" else CLASSES[spec["class"]]
    b = {"type": t if ":" in t else ("exile_tinkers:resonant" if t == "resonant" else f"apotheosis:{t}"),
         "gem_class": cls}
    if t in ("attribute", "resonant"):
        b.update(attribute=spec["attribute"], operation=spec["operation"])
    elif t == "multi_attribute":
        b["desc"] = "bonus.apotheosis:multi_attr.desc.and"
        b["modifiers"] = [{"attribute": m["attribute"], "operation": m["operation"], "values": values(m, purities)}
                          for m in spec["modifiers"]]
        return b
    elif t == "enchantment":
        b.update(enchantment=spec["enchantment"], mode="single")
    elif t == "mob_effect":
        b.update(mob_effect=spec["mob_effect"], target=spec["target"])
    else:
        b.update(spec.get("fields", {}))
    b["values"] = values(spec, purities)
    return b


def gem_json(g, spec):
    late = g["act"] >= LATE_ACT
    purities = PURITIES[PURITIES.index("flawed"):] if late else PURITIES
    out = {}
    mods = [m for m in (spec.get("requires"), "irons_spellbooks" if g["kind"] == "spell" else None) if m]
    if mods:
        out["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": m} for m in mods]
    out["type"] = "apotheosis:gem"
    if spec.get("dimensions"):
        out["constraints"] = {"dimensions": spec["dimensions"]}
    if late:
        out["min_purity"] = "flawed"
    out["weights"] = tiers(g["act"])
    bonuses = [bonus(spec, purities, g["kind"])]
    for ex in spec.get("extra_bonuses", []):
        bonuses.append(bonus(ex, purities, g["kind"]))
    out["bonuses"] = bonuses
    return out


def _class_types(cls_name):
    c = CLASSES.get(cls_name)
    if isinstance(c, dict):
        return set(c.get("types", []))
    return {c} if c else set()


def _validate_extra(gid, kind, primary_cls, idx, ex):
    errs = []
    t = ex.get("type", "")
    cls = ex.get("class")
    if cls not in CLASSES:
        errs.append(f"{gid} extra_bonuses[{idx}]: unknown class {cls!r}")
    elif _class_types(cls) & _class_types(primary_cls):
        errs.append(f"{gid} extra_bonuses[{idx}]: class {cls!r} overlaps primary {primary_cls!r}")
    if t not in APOTHEOSIS_TYPES + ("resonant",):
        errs.append(f"{gid} extra_bonuses[{idx}]: must use Apotheosis bonus types or resonant")
    if kind == "spell" and t != "resonant":
        errs.append(f"{gid} extra_bonuses[{idx}]: spell gem extras must stay resonant (electrum-gated)")
    if t == "mob_effect" and ex.get("target") not in EFFECT_TARGETS:
        errs.append(f"{gid} extra_bonuses[{idx}]: mob effect target must be one of {EFFECT_TARGETS}")
    keys = [k for k in ("peak", "level", "effect", "flat", "amplifier", "modifiers") if k in ex]
    if len(keys) != 1:
        errs.append(f"{gid} extra_bonuses[{idx}]: give exactly one of peak, level, effect, flat, amplifier or modifiers")
    return errs


def errors(gems, specs):
    errs = []
    new = {g["id"] for g in gems if g["bonus"] != "existing"}
    errs += [f"{i}: no bonus in gem_bonuses.json" for i in sorted(new - specs.keys())]
    errs += [f"{i}: in gem_bonuses.json but not a new gem in gems.json" for i in sorted(specs.keys() - new)]
    for g in gems:
        s = specs.get(g["id"])
        if s is None:
            continue
        t = s.get("type", "")
        hook = t.startswith("exile_tinkers:")
        if s.get("class") not in CLASSES:
            errs.append(f"{g['id']}: unknown class {s.get('class')!r}")
        if g["bonus"] == "hook" and not (hook and t.split(":")[1] in HOOKS):
            errs.append(f"{g['id']}: a hook gem names one of Exile Tinkers' hook types {HOOKS}")
        if g["bonus"] == "data" and t not in APOTHEOSIS_TYPES + ("resonant",):
            errs.append(f"{g['id']}: a data gem uses Apotheosis's own bonus types or resonant")
        if (g["kind"] == "spell") != (t == "resonant"):
            errs.append(f"{g['id']}: spell gems, and only they, are resonant (electrum only)")
        if (g["kind"] == "spell") != (s.get("class") == "accessory"):
            errs.append(f"{g['id']}: spell gems, and only they, set in jewels (accessory)")
        if t == "resonant" and not s.get("art"):
            errs.append(f"{g['id']}: a spell gem names Iron's gem art it wears")
        if t == "mob_effect" and s.get("target") not in EFFECT_TARGETS:
            errs.append(f"{g['id']}: mob effect target must be one of {EFFECT_TARGETS}")
        keys = [k for k in ("peak", "level", "effect", "flat", "amplifier", "modifiers") if k in s]
        if len(keys) != 1:
            errs.append(f"{g['id']}: give exactly one of peak, level, effect, flat, amplifier or modifiers")
        for idx, ex in enumerate(s.get("extra_bonuses", [])):
            errs += _validate_extra(g["id"], g["kind"], s.get("class"), idx, ex)
    return errs


def outputs(gems, specs):
    """Every file this script owns, path -> text; and the lang keys it owns."""
    files, lang = {}, {}
    for g in gems:
        spec = specs.get(g["id"])
        if spec is None:
            continue
        path = g["gem"].split(":", 1)[1]
        files[os.path.join(GEMS_DIR, path + ".json")] = json.dumps(gem_json(g, spec), indent=2) + "\n"
        lang[f"item.apotheosis.gem.{g['gem']}"] = g["name"]
        if spec.get("art"):
            model = {"parent": "item/generated", "textures": {"layer0": f"apotheosis:items/gems/{spec['art']}"}}
            files[os.path.join(MODELS, path + ".json")] = json.dumps(model, indent=2) + "\n"
    return files, lang


def owned_existing():
    dirs = [os.path.join(GEMS_DIR, d) for d in os.listdir(GEMS_DIR) if d != "test"] if os.path.isdir(GEMS_DIR) else []
    dirs += [os.path.join(MODELS, d) for d in OWNED]
    return {os.path.join(d, f) for d in dirs if os.path.isdir(d) for f in os.listdir(d) if f.endswith(".json")}


def main(argv):
    gems = json.load(open(ROSTER, encoding="utf-8"))["gems"]
    specs = json.load(open(SPECS, encoding="utf-8"))["gems"]
    errs = errors(gems, specs)
    if errs:
        print("\n".join(errs))
        return 1
    files, names = outputs(gems, specs)
    lang = json.load(open(LANG, encoding="utf-8")) if os.path.exists(LANG) else {}
    stray = sorted(owned_existing() - files.keys())
    stale = [p for p, t in files.items() if not os.path.exists(p) or open(p, encoding="utf-8").read() != t]
    lang_stale = any(lang.get(k) != v for k, v in names.items())
    if "--check" in argv:
        problems = [f"stale or missing: {os.path.relpath(p, ROOT)}" for p in stale]
        problems += [f"stray (no roster gem): {os.path.relpath(p, ROOT)}" for p in stray]
        problems += ["gem names missing from " + os.path.relpath(LANG, ROOT)] if lang_stale else []
        print("\n".join(problems) or f"{len(files)} gem files current")
        return 1 if problems else 0
    for p in stale:
        os.makedirs(os.path.dirname(p), exist_ok=True)
        open(p, "w", encoding="utf-8").write(files[p])
    for p in stray:
        os.remove(p)
    if lang_stale:
        lang.update(names)
        open(LANG, "w", encoding="utf-8").write(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")
    print(f"{len(files)} files ({len(stale)} written, {len(stray)} removed), {len(names)} names")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
