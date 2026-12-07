"""The yardstick's owed columns (#2480): what the plain sword and plate leave out, per act.

Read by tools/progression/yardstick.py. Each column is worked from data where the data exists, and from the act's
usual picks (budgets.json "owed") where a choice is the player's:
- modifiers and affixes: Tinkers' modifier stat boosts (the Neo Tinkers jar) at the act's usual levels, and Apotheosis
  affixes at the act's most likely rarity for its world tier;
- ranged: a Tinkers longbow of the act's best limb, and the best gun plan open (Iron's Artifice and Create
  Gunsmithing numbers, recorded in budgets.json "guns");
- magic: the act's reference bolt at its spell level (Iron's Spells numbers, recorded) with Channeling;
- summoning: the act's usual construct from Modular Golems' material stats, with Summoning;
- healing per minute: food, the Mending flask (Exile Core's alchemy roster) and the Warding heal;
- hearts: species and implant data, hearty accessory affixes and the Vigor flask;
- later gear: prefab plans opening each act and the named metals that are not Tinkers materials yet.
Apotheosis and Modular Golems values come from jar_values.json beside budgets.json, so the check gives the same answer
on every machine (#2623). `python3 tools/progression/yardstick_owed.py --record` rewrites that file from the jars in
pack-run/server/mods (budgets.json "apotheosis_jar", "modulargolems_jar"): only the rarity weights, the affixes the
picks name and the golem materials' stats. A value missing there is left out (None) rather than guessed.
"""
import glob, json, math, os, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
TINKERS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data")
RARITIES = ("common", "uncommon", "rare", "epic", "mythic")
JAR_VALUES = os.path.join(ROOT, "docs/progression/balance/jar_values.json")


def jar(pattern):
    hits = sorted(glob.glob(os.path.join(ROOT, pattern)))
    return hits[-1] if hits else None


def zjson(path, name):
    """A JSON file from a jar, or from recorded files (a dict of name -> JSON, jar_values.json's)."""
    if not path:
        return None
    if isinstance(path, dict):
        return path.get(name)
    with zipfile.ZipFile(path) as z:
        return json.loads(z.read(name)) if name in z.namelist() else None


def rarity_for(apoth, tier):
    """The most likely rarity for a world tier and how many stat affixes it rolls (rarities/*.json)."""
    best = (None, -1, 0)
    for r in RARITIES:
        d = zjson(apoth, f"data/apotheosis/rarities/{r}.json")
        if not d:
            continue
        w = d["weights"].get(tier, {}).get("weight", 0)
        stats = sum(1 for rule in d["rules"] if rule.get("affix_type") == "stat")
        if w > best[1]:
            best = (r, w, stats)
    return best[0], best[2]


def affix(apoth, affix_id, rarity):
    """An affix's mean value at a rarity, or None where it does not roll (the pack's own affixes first)."""
    ns, path = affix_id.split(":")
    own = os.path.join(TINKERS, ns, "affixes", path + ".json")
    d = json.load(open(own, encoding="utf-8")) if os.path.exists(own) else zjson(apoth, f"data/{ns}/affixes/{path}.json")
    v = d and d["values"].get(f"apotheosis:{rarity}")
    return None if not v else (v["min"] + v["max"]) / 2


def picks(by_act, act):
    """The usual pick in force at an act: the entry for the latest act at or before it."""
    keys = [int(k) for k in by_act if not k.startswith("_") and int(k) <= act]
    return by_act[str(max(keys))] if keys else None


def melee(act, row, stats, open_ids, sword, cfg, apoth, tinkers_jar, bonus, level):
    o = cfg["owed"]
    mods = picks(o["melee_modifiers"], act) or {}
    add = sum(lv * (zjson(tinkers_jar, f"data/tconstruct/tinkering/modifiers/{m}.json") or {"modules": [{}]})
              ["modules"][0].get("each_level", 0.0) for m, lv in mods.items())
    head = stats[row["melee"]["head"]]["head"]["melee_attack"] if row["melee"]["head"] else 0.0
    handle = stats[row["melee"]["handle"]]["handle"] if row["melee"]["handle"] else {}
    tool = (sword["tconstruct:attack_damage"] + head + add) * (1 + handle.get("melee_damage", 0.0))
    rarity, slots = rarity_for(apoth, o["world_tier_by_act"][act]) if apoth and act >= o["affixes_from_act"] else (None, 0)
    rolled = {}
    for a in o["melee_affixes"]:
        if len(rolled) >= slots:
            break
        v = affix(apoth, a, rarity)
        if v is not None:
            rolled[a.split("/")[-1]] = round(v, 3)
    flat, mult, speed_mult = rolled.get("violent", 0.0), rolled.get("murderous", 0.0), rolled.get("graceful", 0.0)
    hit = (cfg["player_base_attack"] + tool + flat) * (1 + mult) * (1 + bonus("warrior", "warrior.damage", level))
    speed = row["melee"]["speed"] * (1 + speed_mult)
    return {"modifiers": mods, "affix_rarity": rarity, "affixes": rolled, "hit": round(hit, 2),
            "speed": round(speed, 3), "dps": round(hit * speed, 2),
            "over_plain": round(hit * speed / row["melee"]["dps"], 2) if row["melee"]["dps"] else None}


def ranged(act, stats, open_ids, cfg, apoth, tinkers_jar, bonus, level):
    """A longbow of the act's best limb (velocity and draw speed added to 1, two limbs alike), firing plain arrows
    (base 2, speed 3 x velocity at full draw, 20 ticks over draw speed plus a quarter second to nock), with the act's
    power level and ranged affixes; and the best gun open by the gun plans."""
    o = cfg["owed"]
    power = (picks(o["ranged_modifiers"], act) or {}).get("power", 0)
    pm = (zjson(tinkers_jar, "data/tconstruct/tinkering/modifiers/power.json") or {"modules": [{}]})["modules"][0]
    proj = (pm.get("flat", 0.0) + pm.get("each_level", 0.0) * power) if power else 0.0
    rarity, slots = rarity_for(apoth, o["world_tier_by_act"][act]) if apoth and act >= o["affixes_from_act"] else (None, 0)
    elven = affix(apoth, o["ranged_affixes"][0], rarity) if apoth and slots else None
    dmg_mult = (1 + (elven or 0.0)) * (1 + bonus("archery", "archery.damage", level))
    draw_mult = 1 + bonus("archery", "archery.draw_speed", level)
    bow = None
    for mid in sorted(open_ids):
        limb = stats[mid].get("limb")
        if not limb:
            continue
        vel, draw = 1 + limb.get("velocity", 0.0), max(0.1, 1 + limb.get("draw_speed", 0.0)) * draw_mult
        hit = (2.0 + proj) * 3.0 * vel * dmg_mult
        seconds = math.ceil(20 / draw) / 20 + 0.25
        if not bow or hit / seconds > bow["dps"]:
            bow = {"limb": mid, "hit": round(hit, 2), "seconds": round(seconds, 2), "dps": round(hit / seconds, 2)}
    gun = None
    plans = glob.glob(os.path.join(TINKERS, "exile_tinkers/exile_tinkers/gun_plans/*.json"))
    for p in sorted(plans):
        plan = json.load(open(p, encoding="utf-8"))
        g = o["guns"].get(plan["output"])
        if plan["act"] > act or not g:
            continue
        cycle = g["magazine"] * g["fire_delay_ticks"] + g["reload_ticks"]
        dps = g["magazine"] * g["damage"] / cycle * 20 * (1 + bonus("gunnery", "gunnery.damage", level))
        if not gun or dps > gun["dps"]:
            gun = {"gun": plan["output"], "dps": round(dps, 2)}
    unread = sorted(p for p in (json.load(open(x, encoding="utf-8"))["output"] for x in plans) if p not in o["guns"])
    best = max([x["dps"] for x in (bow, gun) if x] or [0.0])
    return {"bow": bow, "gun": gun, "power": power, "affix": round(elven, 3) if elven else None, "dps": round(best, 2),
            "guns_not_read": unread}


def magic(act, cfg, bonus, level):
    m = cfg["owed"]["magic"]
    spell = picks(m["spell_level_by_act"], act) or 0
    if not spell:
        return {"spell_level": 0, "hit": 0.0, "dps": 0.0, "casts_per_bar": 0}
    power = m["base_power"] + m["power_per_level"] * (spell - 1)
    hit = power * m["damage_per_power"] * (1 + bonus("channeling", "channeling.spell_damage", level))
    cost = m["mana_cost"][0] + m["mana_cost"][1] * (spell - 1)
    return {"spell": m["reference_spell"], "spell_level": spell, "hit": round(hit, 2),
            "dps": round(hit / m["cooldown_seconds"], 2), "casts_per_bar": int(m["mana_bar"] // cost)}


def summoning(act, cfg, golems, bonus, level):
    s = picks(cfg["owed"]["constructs"], act)
    if not s or not golems:
        return {"construct": None, "count": 0, "dps": 0.0}
    stats = golems.get(s["material"], {})
    attack = stats.get("modulargolems:attack", 0.0) * cfg["owed"]["golem_attack_share"][s["kind"]]
    dps = attack * s["count"] * (1 + bonus("summoning", "summoning.construct_damage", level))
    return {"construct": f"{s['kind']} ({s['material']})", "count": s["count"], "hit": round(attack, 2),
            "dps": round(dps, 2), "health": stats.get("modulargolems:max_health")}


def healing(act, cfg, roster, bonus, level):
    h = cfg["owed"]["healing"]
    food = picks(h["food_saturation_by_act"], act) or 0.0
    recovery = 1 + bonus("recovery", "recovery.healing", level)
    food_hpm = min(120.0, h["meals_per_minute"] * food / 1.5) * recovery
    mending = roster.get("mending", {})
    brew = 0.0
    if mending.get("act", 99) <= act:
        amp = picks(h["mending_amplifier_by_act"], act) or 0
        brew = mending["seconds"] * mending["charges"] * 20 / (50 >> amp) * recovery
    heal_level = picks(h["heal_level_by_act"], act) or 0
    ward = (h["heal_base"] + heal_level - 1) * (60 / h["heal_cooldown_seconds"]) if heal_level else 0.0
    ward *= 1 + bonus("warding", "warding.healing", level)
    return {"food": round(food_hpm, 1), "brew": round(brew, 1), "warding": round(ward, 1),
            "per_minute": round(food_hpm + brew + ward, 1)}


def hearts(act, cfg, roster, apoth):
    o, base = cfg["owed"], cfg["base_health"]
    species = json.load(open(os.path.join(CORE, "characters/species.json"), encoding="utf-8"))["species"]
    sp = max([m["amount"] for s in species for m in s["effects"].get("attributes", [])
              if m["attribute"] == "minecraft:generic.max_health" and m["operation"] == "add_value"] or [0.0])
    implants = 0.0
    for path in glob.glob(os.path.join(ROOT, "mods/*/src/main/resources/data/*/exile/implants/*.json")):
        for k, d in json.load(open(path, encoding="utf-8")).items():
            if not k.startswith("_") and d.get("act", 99) <= act:
                implants += sum(m["amount"] for m in d.get("modifiers", [])
                                if m["attribute"] == "minecraft:generic.max_health" and m["operation"] == "add_value")
    rarity = rarity_for(apoth, o["world_tier_by_act"][act])[0] if apoth else None
    each = affix(apoth, o["accessory_affix"], rarity) if rarity else None
    worn = picks(o["hearty_accessories_by_act"], act) or 0
    acc = (each or 0.0) * worn
    vigor = roster.get("vigor", {})
    plain = base + sp + implants + acc
    flask = plain * vigor["attribute"]["amount"] if vigor.get("act", 99) <= act else 0.0
    return {"base": base, "species": sp, "implants": implants, "accessories": round(acc, 1),
            "vigor_flask": round(flask, 1), "health": round(plain, 1), "health_with_flask": round(plain + flask, 1)}


def later_gear(stats, opened, cfg):
    """Prefab plans by act, and each named later metal: its act if it is a Tinkers material, else not yet."""
    by_act = {}
    for p in glob.glob(os.path.join(TINKERS, "exile_tinkers/exile_tinkers/prefab_plans/*.json")):
        a = json.load(open(p, encoding="utf-8")).get("act")
        if a is not None:
            by_act[a] = by_act.get(a, 0) + 1
    metals = {m: (opened.get(m) if m in stats else "not a Tinkers material yet") for m in cfg["owed"]["later_metals"]}
    return by_act, metals


def columns(rows, stats, opened, sword, cfg, levels, bonus, tinkers_jar):
    """The owed columns for every act's row, the later gear, and the jars read."""
    rec = json.load(open(JAR_VALUES, encoding="utf-8")) if os.path.exists(JAR_VALUES) else {}
    apoth = rec.get("apotheosis", {}).get("files") or None
    golems = rec.get("modulargolems", {}).get("stats", {})
    roster = json.load(open(os.path.join(CORE, "alchemy_effects/roster.json"), encoding="utf-8"))["effects"]
    out = []
    for row in rows:
        act, level = row["act"], levels[row["act"]]
        open_ids = {m for m, a in opened.items() if a <= act}
        out.append({"melee": melee(act, row, stats, open_ids, sword, cfg, apoth, tinkers_jar, bonus, level),
                    "ranged": ranged(act, stats, open_ids, cfg, apoth, tinkers_jar, bonus, level),
                    "magic": magic(act, cfg, bonus, level), "summoning": summoning(act, cfg, golems, bonus, level),
                    "healing": healing(act, cfg, roster, bonus, level), "hearts": hearts(act, cfg, roster, apoth)})
    prefabs, metals = later_gear(stats, opened, cfg)
    read = {"apotheosis": rec.get("apotheosis", {}).get("jar"), "modulargolems": rec.get("modulargolems", {}).get("jar")}
    return out, {"prefab_plans_by_act": {str(k): v for k, v in sorted(prefabs.items())}, "metals": metals}, read


def record():
    """Reads what the owed columns need from the Apotheosis and Modular Golems jars into jar_values.json."""
    o = json.load(open(os.path.join(ROOT, "docs/progression/balance/budgets.json"), encoding="utf-8"))["owed"]
    apoth, golem_jar = jar(o["apotheosis_jar"]), jar(o["modulargolems_jar"])
    if not apoth or not golem_jar:
        sys.exit(f"jars missing: {o['apotheosis_jar']} {apoth}, {o['modulargolems_jar']} {golem_jar}")
    files = {}
    for r in RARITIES:
        name = f"data/apotheosis/rarities/{r}.json"
        d = zjson(apoth, name)
        if d:
            files[name] = {"weights": d["weights"], "rules": [{"affix_type": x.get("affix_type")} for x in d["rules"]]}
    for a in o["melee_affixes"] + o["ranged_affixes"] + [o["accessory_affix"]]:
        ns, path = a.split(":")
        name = f"data/{ns}/affixes/{path}.json"
        d = zjson(apoth, name)
        if d:
            files[name] = {"values": d["values"]}
    wanted = {c["material"] for c in o["constructs"].values() if isinstance(c, dict)}
    golems = {}
    with zipfile.ZipFile(golem_jar) as z:
        for n in sorted(z.namelist()):
            if "/modulargolems_config/materials/" in n and n.endswith(".json"):
                golems.update({k: v for k, v in json.loads(z.read(n)).get("stats", {}).items() if k in wanted})
    out = {"_note": "Written by tools/progression/yardstick_owed.py --record from the jars named here (#2623): the "
                    "values the yardstick's owed columns read, so its check needs no jars. Do not edit; re-record "
                    "when a jar or a pick changes.",
           "apotheosis": {"jar": os.path.basename(apoth), "files": files},
           "modulargolems": {"jar": os.path.basename(golem_jar), "stats": dict(sorted(golems.items()))}}
    with open(JAR_VALUES, "w", encoding="utf-8") as f:
        f.write(json.dumps(out, indent=2) + "\n")
    print(f"recorded {len(files)} Apotheosis files and {len(golems)} golem materials into {os.path.relpath(JAR_VALUES, ROOT)}")


if __name__ == "__main__" and "--record" in sys.argv:
    record()
