#!/usr/bin/env python3
"""The combat yardstick: the on-band player of each act, and each mob role's budget in raw numbers.

Usage: python3 tools/progression/yardstick.py [--check]
Writes docs/progression/balance/yardstick.json and yardstick.md (plan: docs/progression/balance.md, #2255).
--check only compares the files on disk with a fresh run and exits 1 when they differ.

The player side is read from data, never typed in:
- weapons and armour: Tinkers' material stats (the Neo Tinkers jar's, recorded in jar_values.json, under the pack's
  overrides in mods/exile-tinkers), for every material the role table (material-roles.md) opens by that act;
- the sword's definition (base attack 3, speed 1.6, two half-scale handles) and plate armour's plating stats;
- the act's default skill level (README § Acts) and the Warrior and Sentinel bonuses at it (skills/<skill>.json);
- resistance pips of the act's best armour material (exile_tinkers material_resists).
It also writes the target road (Ian, 2026-12-06: progression spans and increases over tiers, like Terraria's): Act 0's
kit grown by budgets.json's target factors, each act's gap, and the budgets against that target.
The owed columns (#2480: modifiers and affixes, ranged, magic, summoning, healing, hearts, later gear) are
yardstick_owed.py's, each act's row under "owed"; the target table sets the all-in kit against the road too.
Still not counted is listed in the output's "still_owed".
"""
import glob, json, os, re, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import yardstick_owed  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
DOC = os.path.join(ROOT, "docs/progression")
OUT = os.path.join(DOC, "balance")
TINKERS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data")
FRONTIER = os.path.join(ROOT, "mods/exile-frontier/src/main/java")
SKILLS = os.path.join(ROOT, "mods/exile-core/src/main/resources/data/exile_core/exile/skills")
ACTS = range(11)
ARMOUR_SLOTS = ("helmet", "chestplate", "leggings", "boots")
STILL_OWED = ["spells other than the reference bolt, and schools' damage types", "Apotheosis gems and enchanting",
              "trophy parts' and Artefacts' verbs (their damage is a verb, not a number)",
              "Paraglider's Heart Containers (up to 10 more hearts from Spirit Orbs; their pacing by act is open, #2482)"]


def material_stats(files):
    """Material id (no namespace) -> its stats by part, from the recorded Tinkers files (yardstick_owed.tinkers_source).
    Tinkers merges stats files across packs (a merging loader), so the pack's files add parts to the jar's (the
    spellcraft shaft and vessel binding) rather than replace them."""
    out = {}
    for name in sorted(files):
        m = yardstick_owed.STATS_FILE.match(name)
        if m:
            out[m.group(2)] = {k.split(":")[1]: v for k, v in files[name]["stats"].items()}
    for path in glob.glob(os.path.join(TINKERS, "*/tinkering/materials/stats/*.json")):
        stats = json.load(open(path, encoding="utf-8"))["stats"]
        out.setdefault(os.path.basename(path)[:-5], {}).update({k.split(":")[1]: v for k, v in stats.items()})
    base = next(m["stats"] for m in files[yardstick_owed.SWORD]["modules"] if m["type"] == "tconstruct:base_stats")
    return out, base


def role_table_acts(cfg, known):
    """Tinkers material -> the act the role table (and the config's extras) opens it in."""
    acts = {}
    for line in open(os.path.join(DOC, "material-roles.md"), encoding="utf-8"):
        m = re.match(r"\| ([^|]+?) \| (\d+) \|", line)
        if not m:
            continue
        name = re.sub(r"\(.*?\)", "", m.group(1)).strip().lower()
        key = cfg["aliases"].get(name) or name.replace(" ", "_").split(",")[0].split("_each")[0]
        if key in known:
            acts[key] = min(acts.get(key, 99), int(m.group(2)))
    for act, names in cfg["extra"].items():
        for n in names:
            acts[n] = min(acts.get(n, 99), int(act))
    return acts


def act_skill_levels():
    text = open(os.path.join(DOC, "README.md"), encoding="utf-8").read().split("## Acts", 1)[1].split("\n## ", 1)[0]
    return {int(m.group(1)): int(m.group(2)) for m in re.finditer(r"^\|\s*(\d+)\s*\|.*\|\s*(\d+)\s*\|\s*$", text, re.M)}


def bonus(skill, stat, level):
    for b in json.load(open(os.path.join(SKILLS, f"{skill}.json"), encoding="utf-8")).get("bonuses", []):
        if b["stat"] == stat:
            return b["at99"] * min(level, 99) / 99
    raise KeyError(f"{skill}: no bonus {stat}")


def after_armour(raw, armour, toughness):
    """Vanilla's armour formula: the damage that lands."""
    cut = min(20.0, max(armour / 5.0, armour - 4.0 * raw / (toughness + 8.0))) / 25.0
    return raw * (1.0 - cut)


def raw_for(landed, armour, toughness, cut=0.0):
    """The raw hit that lands as `landed` after armour and a further share `cut` (bisection; the formula rises in raw)."""
    lo, hi = 0.0, landed * 50 + 10
    for _ in range(80):
        mid = (lo + hi) / 2
        if after_armour(mid, armour, toughness) * (1 - cut) < landed:
            lo = mid
        else:
            hi = mid
    return hi


def plate_set(stats, open_ids, scale, ref_hit):
    """The armour material whose full set lets the least of a reference hit land: (armor, toughness, material)."""
    best_set = (0.0, 0.0, None)
    for mid in sorted(open_ids):
        parts = [stats[mid].get(f"plating_{s}") for s in ARMOUR_SLOTS]
        if not all(parts):
            continue
        armour = sum(p.get("armor", 0.0) for p in parts) * scale
        tough = sum(p.get("toughness", 0.0) for p in parts) * scale
        if after_armour(ref_hit, armour, tough) < after_armour(ref_hit, best_set[0], best_set[1]):
            best_set = (armour, tough, mid)
    return best_set


def best(stats, open_ids, part, key, scale=1.0):
    pool = [(s[part].get(key, 0.0) * scale, mid) for mid, s in stats.items() if mid in open_ids and part in s]
    return max(pool) if pool else (0.0, None)


def kit(act, stats, opened, sword, cfg, levels, resists):
    open_ids = {m for m, a in opened.items() if a <= act}
    head, head_mat = best(stats, open_ids, "head", "melee_attack")
    handle_dmg, handle_mat = best(stats, open_ids, "handle", "melee_damage")
    handle_spd = stats[handle_mat]["handle"].get("melee_speed", 0.0) if handle_mat else 0.0
    level = levels[act]
    warrior_dmg, warrior_spd = bonus("warrior", "warrior.damage", level), bonus("warrior", "warrior.attack_speed", level)
    hit = (cfg["player_base_attack"] + (sword["tconstruct:attack_damage"] + head) * (1 + handle_dmg)) * (1 + warrior_dmg)
    speed = sword["tconstruct:attack_speed"] * (1 + handle_spd) * (1 + warrior_spd)
    scale = 0.75 if act in cfg["travelers_acts"] else 1.0
    armour, tough, armour_mat = plate_set(stats, open_ids, scale, cfg["reference_hit"])
    pips = resists.get(f"tconstruct:{armour_mat}") or resists.get(f"exile_tinkers:{armour_mat}") or {}
    return {
        "act": act, "skill_level": level,
        "melee": {"head": head_mat, "handle": handle_mat, "hit": round(hit, 2), "speed": round(speed, 3),
                  "dps": round(hit * speed, 2)},
        "armour": {"material": armour_mat, "armor": armour, "toughness": tough,
                   "sentinel_cut": round(bonus("sentinel", "sentinel.armor_efficiency", level), 3)},
        "resists": pips,
        "health": cfg["base_health"],
    }


def budgets(row, cfg):
    act, health = row["act"], row["health"]
    grow = cfg["rise_per_act"] ** act
    hit, dps = row["melee"]["hit"], row["melee"]["dps"]
    armour, tough = row["armour"]["armor"], row["armour"]["toughness"]
    out = {}
    for role, r in cfg["roles"].items():
        share = [min(s * grow, r["cap"]) for s in r["share"]]
        # what the cap takes off the share goes into hits, so the role's threat still rises by grow^2
        hits = [h * grow * (s * grow / min(s * grow, r["cap"])) for h, s in zip(r["hits"], r["share"])]
        out[role] = {"health": [round(h * hit, 1) for h in hits], "hits": [round(h, 1) for h in hits],
                     "share": [round(s, 3) for s in share],
                     "raw_damage": [round(raw_for(s * health, armour, tough), 2) for s in share]}
    for fight, f in cfg["fights"].items():
        out[fight] = {"health_solo": [round(s * f["uptime"] * dps * grow) for s in f["seconds"]],
                      "big_share": [min(round(s * grow, 3), 0.9) for s in f["big_share"]],
                      "big_raw_damage": [round(raw_for(min(s * grow, 0.9) * health, armour, tough), 2)
                                         for s in f["big_share"]]}
    return out


def effective_health(row, ref_hit):
    """Health over the share of a reference hit that lands: how much raw damage the on-band player soaks."""
    a = row["armour"]
    return row["health"] * ref_hit / after_armour(ref_hit, a["armor"], a["toughness"])


def all_in(row, ref_hit):
    """The owed kit: the best single source of damage (melee with its picks, ranged or magic) plus constructs, and the
    effective health of the owed hearts behind the act's armour."""
    o = row["owed"]
    dps = max(o["melee"]["dps"], o["ranged"]["dps"], o["magic"]["dps"]) + o["summoning"]["dps"]
    a = row["armour"]
    return dps, o["hearts"]["health"] * ref_hit / after_armour(ref_hit, a["armor"], a["toughness"])


def target(rows, cfg):
    """The Terraria-shaped road (Ian, 2026-12-06): Act 0's kit grown by the target factors, the gap today's kit leaves,
    and each role's budget against the target player."""
    t, ref, grow_r = cfg["target"], cfg["reference_hit"], cfg["rise_per_act"]
    hit0, dps0, ehp0 = rows[0]["melee"]["hit"], rows[0]["melee"]["dps"], effective_health(rows[0], ref)
    out = []
    for r in rows:
        act = r["act"]
        hit, dps = hit0 * t["damage_per_act"] ** act, dps0 * t["damage_per_act"] ** act
        ehp, grow = ehp0 * t["effective_health_per_act"] ** act, grow_r ** act
        roles = {}
        for role, b in cfg["roles"].items():
            share = [min(x * grow, b["cap"]) for x in b["share"]]
            hits = [h * grow * (x * grow / min(x * grow, b["cap"])) for h, x in zip(b["hits"], b["share"])]
            roles[role] = {"health": [round(h * hit, 1) for h in hits],
                           "raw_damage": [round(x * ehp, 1) for x in share]}
        for fight, f in cfg["fights"].items():
            roles[fight] = {"health_solo": [round(sec * f["uptime"] * dps * grow) for sec in f["seconds"]]}
        out.append({"act": act, "dps": round(dps, 1), "effective_health": round(ehp, 1),
                    "dps_now": r["melee"]["dps"], "effective_health_now": round(effective_health(r, ref), 1),
                    "damage_gap": round(r["melee"]["dps"] / dps, 2),
                    "health_gap": round(effective_health(r, ref) / ehp, 2),
                    "dps_all_in": round(all_in(r, ref)[0], 1), "damage_gap_all_in": round(all_in(r, ref)[0] / dps, 2),
                    "health_gap_all_in": round(all_in(r, ref)[1] / ehp, 2),
                    # each class alone against the road, as Terraria's classes each reach it (#2482)
                    "damage_gap_melee": round(r["owed"]["melee"]["dps"] / dps, 2),
                    "damage_gap_bow": round((r["owed"]["ranged"]["bow"] or {}).get("dps", 0.0) / dps, 2),
                    "damage_gap_crossbow": round((r["owed"]["ranged"].get("crossbow") or {}).get("dps", 0.0) / dps, 2),
                    "crossbow_shot_over_bow": round((r["owed"]["ranged"].get("crossbow") or {}).get("hit", 0.0)
                                                    / max(0.01, (r["owed"]["ranged"]["bow"] or {}).get("hit", 0.0)), 2),
                    "damage_gap_magic": round(r["owed"]["magic"]["dps"] / dps, 2),
                    "budgets": roles})
    return out


def boss_health(cls):
    for path in glob.glob(os.path.join(FRONTIER, "**", f"{cls}.java"), recursive=True):
        m = re.search(r"MAX_HEALTH\s*[,=]\s*([0-9.]+)", open(path, encoding="utf-8").read())
        if m:
            return float(m.group(1))
    return None


def boss_check(cfg, rows):
    """Each Frontier boss's solo health against its act's boss window: low, ok or high."""
    out = []
    side = cfg.get("side_bosses", {})
    for cls, act in list(cfg["bosses"].items()) + list(side.items()):
        health, window = boss_health(cls), rows[act]["budgets"]["boss"]["health_solo"]
        if health is None:  # the table says "not found"; say it where a run shows it too (audit 2026-12-16)
            print(f"yardstick: no MAX_HEALTH for {cls} under exile-frontier", file=sys.stderr)
        verdict = None if health is None else "low" if health < window[0] else "high" if health > window[1] else "ok"
        out.append({"boss": cls.removesuffix("Entity") + (" (side)" if cls in side else ""), "act": act, "health": health, "window": window,
                    "share_of_low": None if health is None else round(health / window[0], 2), "verdict": verdict})
    return out


def build():
    cfg = json.load(open(os.path.join(OUT, "budgets.json"), encoding="utf-8"))
    tinkers, tinkers_read = yardstick_owed.tinkers_source(cfg["owed"])
    stats, sword = material_stats(tinkers)
    opened = role_table_acts(cfg, stats)
    levels = act_skill_levels()
    resists = json.load(open(os.path.join(TINKERS, "exile_tinkers/exile_tinkers/material_resists/pack.json"), encoding="utf-8"))
    rows = []
    for act in ACTS:
        row = kit(act, stats, opened, sword, cfg, levels, resists)
        row["budgets"] = budgets(row, cfg)
        rows.append(row)
    owed, later, read = yardstick_owed.columns(rows, stats, opened, sword, cfg, levels, bonus, tinkers)
    read["tinkers"] = tinkers_read
    for row, o in zip(rows, owed):
        row["owed"] = o
    road = target(rows, cfg)
    on_road = set(cfg.get("mobs_on_road", []))
    for row, t in zip(rows, road):
        # An act whose gear has reached its row (Ian, 2026-12-15): its mobs and bosses take the road's health, so a
        # fight lasts the role's hits against the kit the player really swings. Damage stays set against the armour
        # the act really has, which the road's own damage column would undershoot.
        row["on_road"] = row["act"] in on_road
        if row["on_road"]:
            for role, b in t["budgets"].items():
                key = "health_solo" if "health_solo" in b else "health"
                row["budgets"][role][key] = b[key]
    return {"_note": "Generated by tools/progression/yardstick.py; do not edit. Inputs: budgets.json.",
            "jars_read": read, "still_owed": STILL_OWED, "later_gear": later, "acts": rows,
            "target": road, "gates": gates(cfg, road, rows), "bosses": boss_check(cfg, rows)}


def gates(cfg, road, rows):
    """Ian's Q3 (2026-12-16): over the acts named, the bow alone reaches bow_min of the road, the reference spell
    magic_min from the act it opens, and the fully stacked kit stays under all_in_max. From the act it opens, the
    crossbow reaches crossbow_min, stays under the bow, and hits at least crossbow_shot_min times the bow's shot (Ian,
    2026-12-17). Misses are listed, not fatal."""
    g = cfg["gates"]
    lo, hi = g["acts"]
    misses = []
    for t, r in zip(road, rows):
        if not lo <= t["act"] <= hi:
            continue
        checks = [("bow alone", t["damage_gap_bow"], g["bow_min"], ">=")]
        if r["owed"]["magic"]["spell_level"]:
            checks.append(("spell alone", t["damage_gap_magic"], g["magic_min"], ">="))
        if r["owed"]["ranged"].get("crossbow"):
            checks += [("crossbow alone", t["damage_gap_crossbow"], g["crossbow_min"], ">="),
                       ("crossbow under the bow", t["damage_gap_crossbow"], t["damage_gap_bow"], "<"),
                       ("crossbow shot over the bow's", t["crossbow_shot_over_bow"], g["crossbow_shot_min"], ">=")]
        checks.append(("stacked kit", t["damage_gap_all_in"], g["all_in_max"], "<="))
        for name, value, want, op in checks:
            if {">=": value < want, "<=": value > want, "<": value >= want}[op]:
                misses.append({"act": t["act"], "gate": name, "value": value, "want": f"{op} {want:g}"})
    return {**{k: v for k, v in g.items() if not k.startswith("_")}, "misses": misses}


def pips(p):
    return ", ".join(f"{k} {'+' * v if v > 0 else '−' * -v}" for k, v in sorted(p.items())) or "none"


def span(v, fmt="{:g}"):
    return f"{fmt.format(v[0])}-{fmt.format(v[1])}"


def table(data):
    acts = data["acts"]
    lines = ["# The combat yardstick", "",
             "Generated by `tools/progression/yardstick.py` from Tinkers' material stats, the role table, the act skill levels",
             "and `budgets.json`. Do not edit: change the data. Plan: [../balance.md](../balance.md).", "",
             "## The on-band player", "",
             "| Act | Skill | Sword (head / handle) | Hit | Swings/s | DPS | Armour (material) | Toughness | Landed of a 10-damage hit | Pips |",
             "|---|---|---|---|---|---|---|---|---|---|"]
    for r in acts:
        m, a = r["melee"], r["armour"]
        landed = after_armour(10.0, a["armor"], a["toughness"])
        lines.append(f"| {r['act']} | {r['skill_level']} | {m['head']} / {m['handle']} | {m['hit']:.1f} | {m['speed']:.2f} | "
                     f"{m['dps']:.1f} | {a['armor']:g} ({a['material']}) | {a['toughness']:g} | {landed:.1f} | {pips(r['resists'])} |")
    lines += ["", "## Budgets in raw numbers", "",
              "A mob's max health and its raw attack damage (before the player's armour) for each role, so that on band it",
              "takes the role's hits and lands the role's share of 20 health. Ranges are the role window's low-high.",
              "A starred act is on the road (`budgets.json` \"mobs_on_road\"): its health columns are the target's below,",
              "its damage still set against the armour the act really has.", "",
              "| Act | Swarm health / dmg | Common health / dmg | Skirmisher health / dmg | Bruiser health / dmg | Mid-boss health (solo) | Boss health (solo) |",
              "|---|---|---|---|---|---|---|"]
    for r in acts:
        b = r["budgets"]
        cells = [f"{span(b[k]['health'], '{:.0f}')} / {span(b[k]['raw_damage'], '{:.1f}')}" for k in ("swarm", "common", "skirmisher", "bruiser")]
        lines.append(f"| {r['act']}{'*' if r.get('on_road') else ''} | " + " | ".join(cells) +
                     f" | {span(b['mid_boss']['health_solo'], '{:.0f}')} | {span(b['boss']['health_solo'], '{:.0f}')} |")
    lines += ["", "## The target: a Terraria-shaped road", "",
              "Ian, 2026-12-06: content and progression span and increase over tiers, much like Terraria's. The target player",
              "is Act 0's kit grown by `budgets.json`'s target factors; the gap is today's kit over the target (1.00 is on the",
              "road, 0.50 means the act's gear owes twice the figure). Budgets below are against the target player: mobs and",
              "bosses move to them as each act's gear reaches its row.", "",
              "| Act | DPS now / target | Gap | Effective health now / target | Gap | Common health / dmg (target) | Bruiser health / dmg (target) | Boss health solo (target) |",
              "|---|---|---|---|---|---|---|---|"]
    for t in data["target"]:
        b = t["budgets"]
        lines.append(f"| {t['act']} | {t['dps_now']:.1f} / {t['dps']:.1f} | {t['damage_gap']:.2f} | "
                     f"{t['effective_health_now']:.0f} / {t['effective_health']:.0f} | {t['health_gap']:.2f} | "
                     f"{span(b['common']['health'], '{:.0f}')} / {span(b['common']['raw_damage'], '{:.1f}')} | "
                     f"{span(b['bruiser']['health'], '{:.0f}')} / {span(b['bruiser']['raw_damage'], '{:.1f}')} | "
                     f"{span(b['boss']['health_solo'], '{:.0f}')} |")
    lines += ["", "## Bosses against their window", "",
              "Solo max health from each boss's entity class (party scaling multiplies it in play). A flag is a question for",
              "the boss's trial, not a verdict: weak spots, part breaks and modifiers raise real damage above the plain sword.", "",
              "| Boss | Act | Health | Window today (solo) | Of the low end | Verdict | Target window (solo) |",
              "|---|---|---|---|---|---|---|"]
    for b in data["bosses"]:
        aim = span(data["target"][b["act"]]["budgets"]["boss"]["health_solo"], "{:.0f}")
        lines.append(f"| {b['boss']} | {b['act']} | {b['health']:g} | {span(b['window'], '{:.0f}')} | "
                     f"{b['share_of_low']:.2f} | {b['verdict']} | {aim} |" if b["health"] else f"| {b['boss']} | {b['act']} | not found | | | | {aim} |")
    lines += ["", "## Summoner estimate", "",
              "At each act's low-end boss health, using the best modeled class plus its usual constructs,",
              "both at the boss window's 40% uptime. This is arithmetic, not a fight test: golem access,",
              "survival, weak points and boss damage reductions can change the result.", "",
              "| Act | Constructs DPS | All-in DPS / road | Estimated seconds |",
              "|---|---|---|---|"]
    for r, t in zip(data["acts"], data["target"]):
        if r["act"] < 5:
            continue
        hp = t["budgets"]["boss"]["health_solo"][0]
        dps = t["dps_all_in"]
        lines.append(f"| {r['act']} | {r['owed']['summoning']['dps']:.1f} | {dps:.1f} / {t['dps']:.1f} | {hp / (dps * 0.4):.0f} |")
    lines += ["", "Vanilla for comparison: a zombie has 20 health and hits for 3 (Normal); an iron golem 100 and 7-21."]
    lines += owed_table(data) + ["", "## Not counted yet", ""] + [f"- {o}" for o in data["still_owed"]]
    return "\n".join(lines) + "\n"


def owed_table(data):
    """The owed columns (#2480) and the all-in kit against the road."""
    lines = ["", "## The owed columns (#2480)", "",
             "The plain sword above with the act's usual modifiers and affixes; a longbow of the best limb and the best gun",
             "open; the reference bolt; the usual constructs; healing per fighting minute; hearts. Usual picks are in",
             "`budgets.json` \"owed\"; jars read: " + ", ".join(f"{k} {v or 'missing'}" for k, v in data["jars_read"].items()) + ".", "",
             "| Act | Melee DPS (picks, affix rarity) | x plain | Bow DPS (limb) | Gun DPS | Bolt DPS (level) | Constructs DPS | Healing /min (food+brew+ward) | Health (with Vigor) |",
             "|---|---|---|---|---|---|---|---|---|"]
    for r in data["acts"]:
        o = r["owed"]
        m, rg, mg, sm, h, ht = o["melee"], o["ranged"], o["magic"], o["summoning"], o["healing"], o["hearts"]
        picks = ", ".join(f"{k} {v}" for k, v in m["modifiers"].items()) or "none"
        bow = f"{rg['bow']['dps']:.1f} ({rg['bow']['limb']})" if rg["bow"] else "none"
        gun = (f"{rg['gun']['dps']:.1f} ({rg['gun']['gun'].split(':')[1]}, {rg['gun']['barrel']} barrel "
               f"x{rg['gun']['barrel_scale']:.2f}, plan x{rg['gun']['plan_factor']:g})") if rg["gun"] else "none"
        lines.append(f"| {r['act']} | {m['dps']:.1f} ({picks}; {m['affix_rarity'] or 'no affixes'}) | {m['over_plain']:.2f} | {bow} | {gun} | "
                     f"{mg['dps']:.1f} ({mg['spell_level']}) | {sm['dps']:.1f} ({sm['construct'] or 'none'} x{sm['count']}) | "
                     f"{h['per_minute']:.0f} ({h['food']:.0f}+{h['brew']:.0f}+{h['warding']:.0f}) | {ht['health']:g} ({ht['health_with_flask']:g}) |")
    lines += ["", "Gap melee is the sword with its picks alone, gap bow the longbow alone, gap crossbow the crossbow alone: each "
              "class against the road (#2482).", "",
              "| Act | DPS all-in / target | Gap all-in | Gap plain | Gap melee | Gap bow | Gap crossbow | Health gap all-in | Health gap plain |",
              "|---|---|---|---|---|---|---|---|---|"]
    for t in data["target"]:
        lines.append(f"| {t['act']} | {t['dps_all_in']:.1f} / {t['dps']:.1f} | {t['damage_gap_all_in']:.2f} | {t['damage_gap']:.2f} | "
                     f"{t['damage_gap_melee']:.2f} | {t['damage_gap_bow']:.2f} | {t.get('damage_gap_crossbow', 0.0):.2f} | "
                     f"{t['health_gap_all_in']:.2f} | {t['health_gap']:.2f} |")
    lines += ["", "Bow and crossbow, a shot each and kept up (the crossbow from its act): the crossbow is the heavy, slow shot.", "",
              "| Act | Bow limb | Bow shot | Bow seconds | Crossbow limb | Crossbow shot | Over the bow's | Crossbow seconds |",
              "|---|---|---|---|---|---|---|---|"]
    for r, t in zip(data["acts"], data["target"]):
        b, c = r["owed"]["ranged"]["bow"], r["owed"]["ranged"].get("crossbow")
        if b and c:
            lines.append(f"| {r['act']} | {b['limb']} | {b['hit']:.1f} | {b['seconds']:g} | {c['limb']} | {c['hit']:.1f} | "
                         f"{t['crossbow_shot_over_bow']:.2f} | {c['seconds']:g} |")
    g = data["gates"]
    lines += ["", f"Gates (Ian's Q3, 2026-12-16), Acts {g['acts'][0]}-{g['acts'][1]}: the bow alone at least {g['bow_min']:g} of the road, "
              f"the reference spell at least {g['magic_min']:g} (from the act it opens), the fully stacked kit at most "
              f"{g['all_in_max']:g}. Arrow heads are counted and add no damage: every Tinkers arrow head's stats are empty, "
              "its material gives a trait (Jagged, Keen, Valiant...), not a number (#3516). From its act the crossbow "
              f"alone at least {g['crossbow_min']:g} of the road and under the bow, its shot at least {g['crossbow_shot_min']:g} "
              "times the bow's: the heavy, slow shot (Ian, 2026-12-17). The bow's limbs carry Drawn at "
              "their act + 1 (tools/materials/limb_draw.py) and the spell has the act's focus in the off hand "
              "(exile_core SpellFoci), Ian's picks for #3565 (2026-12-17).", ""]
    misses = g["misses"]
    lines += ([f"- Act {m['act']}: {m['gate']} {m['value']:.2f} (wants {m['want']})" for m in misses]
              or ["- every gate holds"])
    lg = data["later_gear"]
    lines += ["", "Later gear: prefab plans opening by act " + ", ".join(f"{k}: {v}" for k, v in lg["prefab_plans_by_act"].items()) +
              "; " + "; ".join(f"{k} {v if isinstance(v, str) else f'(Tinkers, Act {v})'}" for k, v in lg["metals"].items()) + "."]
    return lines


def main():
    data = build()
    text_json, text_md = json.dumps(data, indent=2) + "\n", table(data)
    paths = {os.path.join(OUT, "yardstick.json"): text_json, os.path.join(OUT, "yardstick.md"): text_md}
    if "--check" in sys.argv:
        stale = [p for p, t in paths.items() if not os.path.exists(p) or open(p, encoding="utf-8").read() != t]
        for p in stale:
            print(f"stale: {os.path.relpath(p, ROOT)} (run tools/progression/yardstick.py)")
        sys.exit(1 if stale else 0)
    for p, t in paths.items():
        with open(p, "w", encoding="utf-8") as f:
            f.write(t)
    print(text_md)


if __name__ == "__main__":
    main()
