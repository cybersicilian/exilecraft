#!/usr/bin/env python3
"""Check the gem roster: every socket gem is a mineral (docs/gemstones.md; Ian, 2026-12-01).

    python3 tools/progression/check_gems.py            (check, then write docs/progression/gems.md)
    python3 tools/progression/check_gems.py --check    (check, and fail when gems.md is stale)

Reads docs/progression/gems.json. Needs no content index. Exits 1 on a malformed entry, a broken rule or a stale
gems.md.

Schema, one entry of "gems":
    id       slug, unique
    name     English name (the gem's lang name; purity words go in front: "Flawless Ruby")
    family   mineral family (FAMILIES); spell gems are all quartz (they ring Resonance, set in electrum)
    formula  chemical formula as plain text (feeds the makeup, tools/wiki/makeup.json)
    colour   six hex digits: the palette seed for the rough and cut sprites
    kind     combat (Apotheosis bonuses) or spell (Iron's spell attributes; set in electrum only)
    gem      the Apotheosis gem id: a mapped kind keeps its own id (apotheosis:core/warlord), a new one is
             exile_tinkers:<family>/<id>
    act      0 to 10: the act its home opens (mob and boss drops follow Apotheosis's world tiers as before)
    home     where it forms, in words (biome, ring, rock, depth, dimension)
    rough    items the lapidary wheel takes as its rough (bulk, specimen or block); empty = only the uncut gem
    cut      facet (pattern by purity), cabochon (domes at every purity) or whole (set as found, no cut)
    verb     its one signature bonus, a short name, unique across the roster (rule 2: verbs, not numbers)
    does     what the verb does, in a line
    bonus    existing (Apotheosis's own data, renamed), data (new gem data with Apotheosis's bonus types) or hook
             (needs a custom gem bonus type in Exile Tinkers)
    also     optional: the mineral's other jobs (material roles)
    grown    required when there is an `also` (Ian, 2026-12-01: a gem with a job besides its socket can be made):
             how (the real process), at (the station), act, from (the feed), makes (the item it yields), and
             existing: true when the pack already makes it. A new lab road opens at Act 7 or later (rule 5).
             Grown stones are the same items as found ones and cut like any stone.
    pocket   optional: its gem pocket (#1513), a lit vug where it turns up most: biome (a biome or #tag), in (#tag
             of the home's rock), y ([low, high]), lining (a crystal block; none = the home's own stone) and ring
             (from this ring outward). Written into worldgen by mods/exile-wilderness/tools/gen_gem_pockets.py.
"""
import json, os, re, sys
from collections import Counter, defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ROSTER = os.path.join(ROOT, "docs/progression/gems.json")
REPORT = os.path.join(ROOT, "docs/progression/gems.md")
# Apotheosis's own gems wear their mineral's name and formula (#1510): Exile Tinkers' lang override, makeup minerals.
GEM_LANG = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/assets/apotheosis/lang/en_us.json")
MAKEUP = os.path.join(ROOT, "tools/wiki/makeup.json")
# Gem staves (#1515): each school spell gem picks its school's bolt; the stat spell gems pick none.
STAFF_SPELLS = os.path.join(ROOT, "mods/exile-tinkers/src/main/resources/data/exile_tinkers/exile_tinkers/gem_staff_spells/irons.json")
PURITIES = ["cracked", "chipped", "flawed", "normal", "flawless", "perfect"]
# The crystalbacks' homes (#1514): one row per roster gem that has a critter, its crystal in the roster's colour.
CRITTERS = os.path.join(ROOT, "mods/exile-wilderness/src/main/resources/data/exile_wilderness/exile/gem_critters/gems.json")

FAMILIES = {
    "corundum": "Al2O3, coloured by traces: Quark's nine corundum colours, one per climate",
    "beryl": "Be3Al2Si6O18: emerald and its sisters, mountain stone",
    "garnet": "the garnet group: one formula shape, four metals",
    "feldspar": "feldspars with a play of light",
    "quartz": "quartz and chalcedony; every spell gem is one",
    "opal": "hydrated silica with play of colour",
    "carbon": "carbon and its carbide",
    "chrysoberyl": "BeAl2O4",
    "copper": "copper's secondary minerals",
    "manganese": "manganese's pinks and purples",
    "evaporite": "minerals left by drying brine",
    "iron": "iron oxide and sulfide",
    "glass": "natural glasses: volcanic, impact and lightning",
    "organic": "gems grown by living things",
    "single": "minerals with no sister in the roster",
}
# Apotheosis 8.9's own gems (checked in the 1.21.1 jar): each must become exactly one mineral.
MAPPED = {f"apotheosis:{g}" for g in (
    "core/ballast core/brawlers core/breach core/combatant core/guardian core/lightning core/lunar core/samurai "
    "core/slipstream core/solar core/splendor core/tyrannical core/warlord overworld/earth overworld/royalty "
    "overworld/verdant_ruin the_end/endersurge the_end/mageslayer the_nether/blood_lord the_nether/inferno "
    "the_nether/molten_breach twilight/forest twilight/queen").split()}
SPELL_COUNT = 13  # Iron's schools and stats: fire ice lightning ender nature blood holy evocation, cast time,
                  # cooldown, max mana, spell resist, summon damage
CUTS = ("facet", "cabochon", "whole")
BONUS = ("existing", "data", "hook")
GROWN = ("how", "at", "act", "from", "makes")
GROWN_FLOOR = 7  # rule 5: no infinite resource before Act 7
REQUIRED = ("id", "name", "family", "formula", "colour", "kind", "gem", "act", "home", "rough", "cut", "verb",
            "does", "bonus")


def check(gems):
    errs = []
    for key in ("id", "gem", "name"):
        for v, n in Counter(g.get(key) for g in gems).items():
            if n > 1:
                errs.append(f"{key} {v!r} is used {n} times")
    for v, n in Counter(g.get("verb", "").lower() for g in gems).items():
        if n > 1:
            errs.append(f"verb {v!r} is used {n} times: each gem brings its own verb (rule 2)")
    for g in gems:
        gid = g.get("id", "?")
        errs += [f"{gid}: missing {k}" for k in REQUIRED if k not in g]
        if g.get("family") not in FAMILIES:
            errs.append(f"{gid}: unknown family {g.get('family')!r}")
        if g.get("kind") not in ("combat", "spell"):
            errs.append(f"{gid}: kind must be combat or spell")
        if g.get("kind") == "spell" and g.get("family") != "quartz":
            errs.append(f"{gid}: spell gems are quartz")
        if not isinstance(g.get("act"), int) or not 0 <= g["act"] <= 10:
            errs.append(f"{gid}: act must be 0 to 10")
        if not re.fullmatch(r"[0-9A-Fa-f]{6}", str(g.get("colour", ""))):
            errs.append(f"{gid}: colour must be six hex digits")
        if g.get("cut") not in CUTS:
            errs.append(f"{gid}: cut must be one of {CUTS}")
        if not isinstance(g.get("rough"), list):
            errs.append(f"{gid}: rough must be a list")
        b, gem = g.get("bonus"), str(g.get("gem", ""))
        if b not in BONUS:
            errs.append(f"{gid}: bonus must be one of {BONUS}")
        elif b == "existing" and gem not in MAPPED:
            errs.append(f"{gid}: an existing bonus needs one of Apotheosis's own gem ids, not {gem}")
        elif b != "existing" and not gem.startswith(f"exile_tinkers:{g.get('family')}/") \
                and not gem.startswith("exile_tinkers:spell/"):
            errs.append(f"{gid}: a new gem's id is exile_tinkers:<family>/<id> (spell gems exile_tinkers:spell/<id>)")
        errs += grown_errors(gid, g) + pocket_errors(gid, g)
    used = {g.get("gem") for g in gems}
    errs += [f"Apotheosis gem {m} has no mineral" for m in sorted(MAPPED - used)]
    spells = sum(1 for g in gems if g.get("kind") == "spell")
    if spells != SPELL_COUNT:
        errs.append(f"{spells} spell gems; Iron's schools and stats need {SPELL_COUNT}")
    return errs


def renamed_errors(gems):
    """Each of Apotheosis's own gems is named for its mineral and shows its formula (#1510)."""
    lang = json.load(open(GEM_LANG, encoding="utf-8")) if os.path.exists(GEM_LANG) else {}
    minerals = json.load(open(MAKEUP, encoding="utf-8")).get("minerals", {})
    errs = []
    for g in gems:
        gem = g.get("gem", "")
        if gem not in MAPPED:
            continue
        if lang.get(f"item.apotheosis.gem.{gem}") != g["name"]:
            errs.append(f"{g['id']}: {GEM_LANG[len(ROOT) + 1:]} must name {gem} {g['name']!r}")
        if not str(minerals.get(gem, "")).startswith(g["name"] + " "):
            errs.append(f"{g['id']}: tools/wiki/makeup.json minerals needs {gem} as {g['name']!r} and its formula")
    return errs


def staff_errors(gems):
    """Every spell gem whose verb is a school ("Fire school") picks a bolt on a gem staff, and only those (#1515)."""
    staff = json.load(open(STAFF_SPELLS, encoding="utf-8"))
    mapped, schools, levels = staff.get("gems", {}), staff.get("schools", {}), staff.get("levels", {})
    errs = []
    for g in gems:
        if g.get("kind") != "spell":
            continue
        school = g["verb"].endswith(" school")
        if school and g["gem"] not in mapped:
            errs.append(f"{g['id']}: a school gem needs a bolt in gem_staff_spells/irons.json")
        if not school and g["gem"] in mapped:
            errs.append(f"{g['id']}: a stat spell gem picks no bolt; drop it from gem_staff_spells/irons.json")
    spell_gems = {g["gem"] for g in gems if g.get("kind") == "spell"}
    errs += [f"gem_staff_spells: {gem} is not a spell gem in gems.json" for gem in mapped if gem not in spell_gems]
    errs += [f"gem_staff_spells: school {s} has no bolt" for s in set(mapped.values()) if s not in schools]
    errs += [f"gem_staff_spells: purity {p} has no level" for p in PURITIES if p not in levels]
    if [levels.get(p, 0) for p in PURITIES] != sorted(levels.get(p, 0) for p in PURITIES):
        errs.append("gem_staff_spells: a purer gem must cast at least the level of a lesser one")
    return errs


def data_errors(gems):
    """Each new gem has its bonus in gem_bonuses.json and its Apotheosis data written (#1509, gen_gem_data.py)."""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import gen_gem_data as gen
    specs = json.load(open(gen.SPECS, encoding="utf-8"))["gems"]
    errs = gen.errors(gems, specs)
    if errs:
        return errs
    files, names = gen.outputs(gems, specs)
    lang = json.load(open(gen.LANG, encoding="utf-8")) if os.path.exists(gen.LANG) else {}
    errs = [f"{os.path.relpath(p, ROOT)} is missing or stale" for p, t in files.items()
            if not os.path.exists(p) or open(p, encoding="utf-8").read() != t]
    errs += [f"{os.path.relpath(p, ROOT)} has no roster gem" for p in sorted(gen.owned_existing() - files.keys())]
    errs += [f"{gen.LANG[len(ROOT) + 1:]} lacks {k}" for k, v in names.items() if lang.get(k) != v]
    return errs + (["run tools/progression/gen_gem_data.py"] if errs else [])


def critter_errors(gems):
    """Every crystalback row names a roster gem, wears its colour, and has exactly one find: a rough or a gem."""
    if not os.path.exists(CRITTERS):
        return []
    roster = {g["id"]: g for g in gems}
    errs = []
    for gid, row in json.load(open(CRITTERS, encoding="utf-8")).items():
        if gid.startswith("_"):
            continue
        if gid not in roster:
            errs.append(f"gem critter {gid}: not a roster gem")
            continue
        if row.get("colour", "").upper() != roster[gid]["colour"].upper():
            errs.append(f"gem critter {gid}: colour {row.get('colour')} is not the roster's {roster[gid]['colour']}")
        if ("find" in row) == ("gem" in row):
            errs.append(f"gem critter {gid}: needs exactly one of find (a rough item) or gem (an Apotheosis gem)")
        if "in" not in row:
            errs.append(f"gem critter {gid}: no 'in' (the block it stands on)")
    return errs


def grown_errors(gid, g):
    """A gem with a job besides its socket can be made, by a real process, once the pack allows renewables."""
    r = g.get("grown")
    if r is None:
        return [f"{gid}: has a job ({g['also']}) but no grown road (Ian, 2026-12-01)"] if g.get("also") else []
    if not g.get("also"):
        return [f"{gid}: grown without a job: socket-only gems stay finds"]
    errs = [f"{gid}: grown needs {k}" for k in GROWN if k not in r]
    act = r.get("act")
    if not isinstance(act, int) or not 0 <= act <= 10:
        errs.append(f"{gid}: grown act must be 0 to 10")
    elif not r.get("existing") and act < GROWN_FLOOR:
        errs.append(f"{gid}: a new lab road opens at Act {GROWN_FLOOR} or later (rule 5), not Act {act}")
    return errs


RINGS = ("wake", "settling", "hardlands", "outlands")
POCKET_KEYS = {"biome", "in", "y", "lining", "ring"}


def pocket_errors(gid, g):
    """A gem pocket names its home's biome, rock and depth band (#1513)."""
    p = g.get("pocket")
    if p is None:
        return []
    errs = [f"{gid}: pocket has unknown key {k!r}" for k in sorted(set(p) - POCKET_KEYS)]
    errs += [f"{gid}: pocket needs {k}" for k in ("biome", "in", "y") if k not in p]
    if not str(p.get("in", "")).startswith("#"):
        errs.append(f"{gid}: pocket in must be a block #tag")
    y = p.get("y")
    if not (isinstance(y, list) and len(y) == 2 and all(isinstance(v, int) for v in y) and y[0] < y[1]):
        errs.append(f"{gid}: pocket y must be [low, high]")
    if "ring" in p and p["ring"] not in RINGS:
        errs.append(f"{gid}: pocket ring must be one of {RINGS}")
    return errs


def cell(s):
    return str(s).replace("|", "\\|")


def render(gems):
    acts = Counter(g["act"] for g in gems)
    bonus = Counter(g["bonus"] for g in gems)
    L = ["# Gem roster", "",
         "Generated by `tools/progression/check_gems.py` from [gems.json](gems.json); do not edit. The system is",
         "[docs/gemstones.md](../gemstones.md).", "",
         f"{len(gems)} gems: {sum(1 for g in gems if g['kind'] == 'combat')} combat, "
         f"{sum(1 for g in gems if g['kind'] == 'spell')} spell. "
         f"Bonuses: {bonus['existing']} Apotheosis's own (renamed), {bonus['data']} new data, "
         f"{bonus['hook']} need a custom bonus type.", "",
         "Gems by the act their home opens: " + ", ".join(f"Act {a}: {acts[a]}" for a in range(11)) + ".", ""]
    by_family = defaultdict(list)
    for g in gems:
        by_family[g["family"]].append(g)
    for fam, desc in FAMILIES.items():
        rows = sorted(by_family.get(fam, []), key=lambda g: (g["act"], g["name"]))
        if not rows:
            continue
        L += [f"## {fam.capitalize()}", "", f"_{desc}._", "",
              "| Gem | Act | Home | Rough | Cut | Verb | What it does | Bonus |",
              "| --- | --- | --- | --- | --- | --- | --- | --- |"]
        for g in rows:
            rough = ", ".join(f"`{r}`" for r in g["rough"]) or "uncut gem"
            what = g["does"] + (f". Also: {g['also']}" if g.get("also") else "")
            name = f"**{g['name']}**" + (" (spell)" if g["kind"] == "spell" else "")
            L.append(f"| {cell(name)} `{g['formula']}` | {g['act']} | {cell(g['home'])} | {rough} | {g['cut']} | "
                     f"{cell(g['verb'])} | {cell(what)} | {g['bonus']}: `{g['gem']}` |")
        L.append("")
    grown = sorted((g for g in gems if g.get("grown")), key=lambda g: (g["grown"]["act"], g["name"]))
    L += ["## Grown stones", "",
          "A gem with a job besides its socket can be made (Ian, 2026-12-01). New lab roads open at Act 7 or later",
          "(rule 5); grown stones are the same items as found ones and cut like any stone.", "",
          "| Gem | Its job | Grown by | At | From | Makes | Act |", "| --- | --- | --- | --- | --- | --- | --- |"]
    for g in grown:
        r = g["grown"]
        how = r["how"]
        L.append(f"| **{cell(g['name'])}** | {cell(g['also'])} | {cell(how)} | {cell(r['at'])} | {cell(r['from'])} | "
                 f"{cell(r['makes'])} | {r['act']} |")
    L.append("")
    pockets = sorted((g for g in gems if g.get("pocket")), key=lambda g: (g["act"], g["name"]))
    L += ["## Gem pockets", "",
          "A lit vug in the gem's home rock with crystal nests of it (#1513), written into Exile Wilderness's worldgen",
          "by `mods/exile-wilderness/tools/gen_gem_pockets.py`; a pocket whose gem the game lacks yet waits for it.", "",
          "| Gem | Act | Biome | Rock | Depth | Lining | Ring |", "| --- | --- | --- | --- | --- | --- | --- |"]
    for g in pockets:
        p = g["pocket"]
        L.append(f"| **{cell(g['name'])}** | {g['act']} | `{p['biome']}` | `{p['in']}` | y {p['y'][0]} to {p['y'][1]} | "
                 f"{('`' + p['lining'] + '`') if p.get('lining') else 'its own stone'} | {p.get('ring', 'any')} |")
    L.append("")
    return "\n".join(L)


def main(argv):
    gems = json.load(open(ROSTER, encoding="utf-8"))["gems"]
    errs = check(gems)
    errs += renamed_errors(gems) + data_errors(gems) if not errs else []
    errs += critter_errors(gems)
    errs += staff_errors(gems) if not errs else []
    text = render(gems) if not errs else ""
    if not errs and "--check" in argv:
        old = open(REPORT, encoding="utf-8").read() if os.path.exists(REPORT) else ""
        if old != text:
            errs.append("docs/progression/gems.md is stale: run tools/progression/check_gems.py")
    elif not errs:
        open(REPORT, "w", encoding="utf-8").write(text)
    for e in errs:
        print(e)
    print(f"{len(gems)} gems, {len(errs)} errors", file=sys.stderr)
    return 1 if errs else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
