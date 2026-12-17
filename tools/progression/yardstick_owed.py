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
Apotheosis, Modular Golems and Neo Tinkers values come from jar_values.json beside budgets.json, so the check gives the
same answer on every machine and needs no jars (#2623). `python3 tools/progression/yardstick_owed.py --record` rewrites
that file from the jars in pack-run/server/mods (budgets.json "apotheosis_jar", "modulargolems_jar") and the Neo
Tinkers jar in the Gradle cache (mods/exile-tinkers/gradle.properties "neotinkers_file"): only the rarity weights, the
affixes the picks name, the golem materials' stats, Tinkers' material stats, the sword's base stats and the modifiers
the picks name. A section whose jar is missing keeps what was recorded before. An Apotheosis or golem value missing
there is left out (None) rather than guessed; the Tinkers record must match the pinned jar and hold every modifier the
picks name, or the yardstick reads the jar (and stops if it is absent).
"""
import glob, json, math, os, re, sys, zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CORE = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile")
TINKERS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data")
RARITIES = ("common", "uncommon", "rare", "epic", "mythic")
JAR_VALUES = os.path.join(ROOT, "docs/progression/balance/jar_values.json")
STATS_FILE = re.compile(r"data/(\w+)/tinkering/materials/stats/(\w+)\.json$")
SWORD = "data/tconstruct/tinkering/tool_definitions/sword.json"


def modifier_file(m):
    return f"data/tconstruct/tinkering/modifiers/{m}.json"


def tinkers_file_id():
    props = open(os.path.join(ROOT, "mods/exile-tinkers/gradle.properties"), encoding="utf-8").read()
    return re.search(r"^neotinkers_file=(\d+)", props, re.M).group(1)


def tinkers_jar():
    """The pinned Neo Tinkers jar in the Gradle cache, or None."""
    pattern = f"~/.gradle/caches/modules-2/files-2.1/curse.maven/neotinkers-*/{tinkers_file_id()}/*/*.jar"
    jars = [h for h in glob.glob(os.path.expanduser(pattern)) if not h.endswith("-sources.jar")]
    return jars[0] if jars else None


def tinkers_modifiers(o):
    """The Tinkers modifiers the picks name (budgets.json "owed"), and power, which the bow always reads."""
    names = {"power"}
    for key in ("melee_modifiers", "ranged_modifiers"):
        for act, mods in o[key].items():
            if not act.startswith("_"):
                names.update(mods)
    return sorted(names)


def tinkers_files(jar, o):
    """What the yardstick reads from the Neo Tinkers jar, as recorded files (name -> JSON): every material's stats,
    the sword's base stats and the modifiers the picks name (only each one's first module)."""
    files = {}
    with zipfile.ZipFile(jar) as z:
        names = set(z.namelist())
        for n in sorted(names):
            if STATS_FILE.match(n):
                files[n] = {"stats": json.loads(z.read(n))["stats"]}
        sword = json.loads(z.read(SWORD))
        files[SWORD] = {"modules": [m for m in sword["modules"] if m["type"] == "tconstruct:base_stats"]}
        for m in tinkers_modifiers(o):
            if modifier_file(m) in names:
                files[modifier_file(m)] = {"modules": json.loads(z.read(modifier_file(m)))["modules"][:1]}
    return files


def tinkers_source(o):
    """The Tinkers files and where they came from: the record when it matches the pinned jar and names every pick,
    else the jar itself; stops when neither will do."""
    rec = (json.load(open(JAR_VALUES, encoding="utf-8")) if os.path.exists(JAR_VALUES) else {}).get("tinkers", {})
    files = rec.get("files", {})
    wanted = [modifier_file(m) for m in tinkers_modifiers(o)]
    if rec.get("file") == tinkers_file_id() and all(w in files or w in rec.get("absent", []) for w in wanted):
        return files, rec.get("jar")
    jar = tinkers_jar()
    if not jar:
        sys.exit(f"jar_values.json's Tinkers record does not match neotinkers_file {tinkers_file_id()} or the picks, "
                 "and the jar is not in the Gradle cache: compile exile-tinkers once, then run "
                 "tools/progression/yardstick_owed.py --record")
    return tinkers_files(jar, o), os.path.basename(jar)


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


GUN_REF_ATTACK = 2.0  # libs/exile-rules gunsmithing/GunStats.REF_ATTACK


def picks(by_act, act):
    """The usual pick in force at an act: the entry for the latest act at or before it."""
    keys = [int(k) for k in by_act if not k.startswith("_") and int(k) <= act]
    return by_act[str(max(keys))] if keys else None


CROSSBOWS = "tconstruct:modifiable/ranged/crossbows"


def drawn(material, limbs=2, tags=()):
    """Projectile damage the Drawn trait puts on a launcher of `limbs` limbs of this material (#3565): its limb level,
    from our traits file, times each of the modifier's modules that applies to the tool (no tool filter, or a tag the
    tool has: crossbows get a second, #3565), once a limb. 0 where the material has no Drawn."""
    mod = os.path.join(TINKERS, "exile_tinkers/tinkering/modifiers/drawn.json")
    if not os.path.exists(mod):
        return 0.0
    each = sum(m.get("each_level", 0.0) for m in json.load(open(mod, encoding="utf-8"))["modules"]
               if "tool" not in m or m["tool"].get("tag") in tags)
    for path in glob.glob(os.path.join(TINKERS, f"*/tinkering/materials/traits/{material}.json")):
        limb = json.load(open(path, encoding="utf-8")).get("perStat", {}).get("tconstruct:limb", [])
        level = sum(t["level"] for t in limb if t.get("name") == "exile_tinkers:drawn")
        if level:
            return limbs * level * each
    return 0.0


def tool_multipliers(tinkers_jar, tool):
    """A Tinkers tool definition's multiply_stats, ours over the jar's (stat -> factor, without the namespace)."""
    ours = os.path.join(TINKERS, f"tconstruct/tinkering/tool_definitions/{tool}.json")
    data = (json.load(open(ours, encoding="utf-8")) if os.path.exists(ours)
            else zjson(tinkers_jar, f"data/tconstruct/tinkering/tool_definitions/{tool}.json")) or {"modules": []}
    out = {}
    for m in data["modules"]:
        if m.get("type") == "tconstruct:multiply_stats":
            out.update({k.split(":")[-1]: v for k, v in m["multipliers"].items()})
    return out


FOCI = os.path.join(ROOT, "mods/exile-core/src/main/java/com/cybersicilian/exile_core/compat/irons/focus/SpellFoci.java")


def focus(act):
    """The spell power the act's newest spell focus adds in the off hand (#3565), read from SpellFoci's tiers."""
    if not os.path.exists(FOCI):
        return 0.0
    tiers = [(int(a), float(p)) for a, p in re.findall(r'new Tier\("\w+", (\d+), ([0-9.]+)\)', open(FOCI, encoding="utf-8").read())]
    return max([p for a, p in tiers if a <= act] or [0.0])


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
    def launcher(limbs, tags, mult):
        """The best limb for a launcher of `limbs` limbs: Tinkers sets the arrow's base damage to the projectile damage
        stat ((2 + adds) x the definition's factor) and shoots it at 3 x velocity, loaded in 20 ticks over draw speed;
        a quarter second to nock (bow) or to bring it up and loose (crossbow)."""
        best = None
        for mid in sorted(open_ids):
            limb = stats[mid].get("limb")
            if not limb:
                continue
            vel = (1 + limb.get("velocity", 0.0)) * mult.get("velocity", 1.0)
            draw = max(0.1, 1 + limb.get("draw_speed", 0.0)) * mult.get("draw_speed", 1.0) * draw_mult
            hit = (2.0 + proj + drawn(mid, limbs, tags)) * mult.get("projectile_damage", 1.0) * 3.0 * vel * dmg_mult
            seconds = math.ceil(20 / draw) / 20 + 0.25
            if not best or hit / seconds > best["dps"]:
                best = {"limb": mid, "hit": round(hit, 2), "seconds": round(seconds, 2), "dps": round(hit / seconds, 2)}
        return best

    bow = launcher(2, (), tool_multipliers(tinkers_jar, "longbow"))
    crossbow = launcher(1, (CROSSBOWS,), tool_multipliers(tinkers_jar, "crossbow")) if act >= o.get("crossbow_from_act", 0) else None
    gun = None
    # A built gun's damage follows its barrel's head attack against iron's (libs/exile-rules GunStats: REF_ATTACK 2.0,
    # clamped to 0.5-2), so the act's best head is its usual barrel; a Plain grade adds nothing. A plan's "damage" is
    # the gun kind's own factor (Exile Tinkers GunPlans), which sets where the kind sits on its act's road.
    attack, barrel = max([(stats[m]["head"].get("melee_attack", 0.0), m) for m in open_ids if "head" in stats[m]]
                         or [(GUN_REF_ATTACK, None)])
    bore = min(2.0, max(0.5, (1 + attack) / (1 + GUN_REF_ATTACK)))
    plans = glob.glob(os.path.join(TINKERS, "exile_tinkers/exile_tinkers/gun_plans/*.json"))
    for p in sorted(plans):
        plan = json.load(open(p, encoding="utf-8"))
        g = o["guns"].get(plan["output"])
        if plan["act"] > act or not g:
            continue
        cycle = g["magazine"] * g["fire_delay_ticks"] + g["reload_ticks"]
        dps = g["magazine"] * g["damage"] / cycle * 20 * (1 + bonus("gunnery", "gunnery.damage", level)) * bore * plan.get("damage", 1.0)
        if not gun or dps > gun["dps"]:
            gun = {"gun": plan["output"], "dps": round(dps, 2), "barrel": barrel, "barrel_scale": round(bore, 3),
                   "plan_factor": plan.get("damage", 1.0)}
    unread = sorted(p for p in (json.load(open(x, encoding="utf-8"))["output"] for x in plans) if p not in o["guns"])
    best = max([x["dps"] for x in (bow, gun) if x] or [0.0])
    return {"bow": bow, "crossbow": crossbow, "gun": gun, "power": power, "affix": round(elven, 3) if elven else None, "dps": round(best, 2),
            "guns_not_read": unread}


def magic(act, cfg, bonus, level):
    m = cfg["owed"]["magic"]
    spell = picks(m["spell_level_by_act"], act) or 0
    if not spell:
        return {"spell_level": 0, "hit": 0.0, "dps": 0.0, "casts_per_bar": 0}
    power = m["base_power"] + m["power_per_level"] * (spell - 1)
    held = focus(act)   # Iron's spell power is 1 plus the focus's share, and multiplies the spell's damage
    hit = power * m["damage_per_power"] * (1 + held) * (1 + bonus("channeling", "channeling.spell_damage", level))
    cost = m["mana_cost"][0] + m["mana_cost"][1] * (spell - 1)
    return {"spell": m["reference_spell"], "spell_level": spell, "focus": held, "hit": round(hit, 2),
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
    """Reads what the yardstick needs from the Apotheosis, Modular Golems and Neo Tinkers jars into jar_values.json.
    A section whose jar is missing keeps what was recorded before."""
    o = json.load(open(os.path.join(ROOT, "docs/progression/balance/budgets.json"), encoding="utf-8"))["owed"]
    out = json.load(open(JAR_VALUES, encoding="utf-8")) if os.path.exists(JAR_VALUES) else {}
    out["_note"] = ("Written by tools/progression/yardstick_owed.py --record from the jars named here (#2623): the "
                    "values the yardstick reads from jars, so its check needs none. Do not edit; re-record when a jar "
                    "or a pick changes.")
    said = []
    apoth, golem_jar = jar(o["apotheosis_jar"]), jar(o["modulargolems_jar"])
    if apoth:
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
        out["apotheosis"] = {"jar": os.path.basename(apoth), "files": files}
        said.append(f"{len(files)} Apotheosis files")
    else:
        print(f"kept the Apotheosis record: no jar at {o['apotheosis_jar']}")
    if golem_jar:
        wanted = {c["material"] for c in o["constructs"].values() if isinstance(c, dict)}
        golems = {}
        with zipfile.ZipFile(golem_jar) as z:
            for n in sorted(z.namelist()):
                if "/modulargolems_config/materials/" in n and n.endswith(".json"):
                    over = os.path.join(ROOT, "datapacks/exile-progression", n)  # our data pack replaces the jar's file
                    d = json.load(open(over, encoding="utf-8")) if os.path.exists(over) else json.loads(z.read(n))
                    golems.update({k: v for k, v in d.get("stats", {}).items() if k in wanted})
        out["modulargolems"] = {"jar": os.path.basename(golem_jar), "stats": dict(sorted(golems.items()))}
        said.append(f"{len(golems)} golem materials")
    else:
        print(f"kept the Modular Golems record: no jar at {o['modulargolems_jar']}")
    tj = tinkers_jar()
    if tj:
        files = tinkers_files(tj, o)
        absent = [modifier_file(m) for m in tinkers_modifiers(o) if modifier_file(m) not in files]
        out["tinkers"] = {"jar": os.path.basename(tj), "file": tinkers_file_id(), "absent": absent, "files": files}
        said.append(f"{len(files)} Tinkers files")
    else:
        print(f"kept the Tinkers record: neotinkers_file {tinkers_file_id()} is not in the Gradle cache")
    order = ["_note", "apotheosis", "modulargolems", "tinkers"]
    out = {k: out[k] for k in order if k in out}
    with open(JAR_VALUES, "w", encoding="utf-8") as f:
        f.write(json.dumps(out, indent=2) + "\n")
    print(f"recorded {', '.join(said) or 'nothing'} into {os.path.relpath(JAR_VALUES, ROOT)}")


if __name__ == "__main__" and "--record" in sys.argv:
    record()
