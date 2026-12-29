#!/usr/bin/env python3
"""Generate the Systema (every mob's and plant's scientific name) from three tables.

  genera.csv   genus,kingdom,class,order,family     (animals, plants and fungi share one tree)
  species.csv  entity,taxon,forms   (forms: suffixes of entities that share the taxon, e.g. a butterfly's
                                     "_caterpillar _chrysalis _egg")
  flora.csv    ids,name,kind,taxon,found (the herbarium: every item or block of one plant, its common name, kind and
                                     where it grows)
  peoples.csv  species,taxon        (every playable species in Exile Core's characters/species.json: a townsperson
                                     or player shows their species' name, not their entity type's)

Writes Exile Core's data/exile_core/exile/taxonomy/genera.json, species/<namespace>.json and
flora/<namespace>.json, which libs/exile-rules' Systema reads (its tests check the shipped tree), and
assets/exile_core/systema.json, the client's copy of every name for the Latin line under an item's name
(TaxonTooltips: a plant's items, and a creature's spawn egg, bucket or own item) and of every creature genus's
lineage, for the bestiary's tree. Usage:

  python3 tools/bestiary/gen_systema.py              write the JSON
  python3 tools/bestiary/gen_systema.py --check      exit 1 if the JSON is stale
  python3 tools/bestiary/held.py                     the pages held until their creatures exist: a held creature
                                                     keeps its row in species.csv, and no name is written for it
  python3 tools/bestiary/gen_systema.py --coverage pack-run/server/mods [more dirs or jars] [--log latest.log]
                                                     check names and playable pages against every
                                                     entity with a spawn egg, plus (with --log, a pack boot's
                                                     log) every non-MISC entity type the game registered,
                                                     which catches creatures that have no spawn egg
  python3 tools/bestiary/plant_names.py pack-run/server/mods
                                                     the same for trees: every sapling, log, leaves and Dynamic Trees
                                                     branch or seed that would show no Latin name (Ian, 2026-12-04:
                                                     "Trees need their systema names")
"""
import csv
import json
import re
import sys
import zipfile
from collections import defaultdict
from pathlib import Path

import gen_cabinet
import held

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
OUT = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/taxonomy"
TOOLTIPS = ROOT / "mods/exile-core/src/main/resources/assets/exile_core/systema.json"
SPECIES = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/characters/species.json"
NAME = re.compile(r"[A-Z][a-z]+ [a-z]+(-[a-z]+)?( [a-z]+(-[a-z]+)?)?")
# Entities with a spawn egg, or a creature's mob category, that are not creatures: the coverage check skips them.
# Ian (2026-12-01): every creature gets a name, not every entity.
NOT_MOBS = {
    "burnt:falling_slab": "falling debris",
    "burnt:spark": "a fire particle",
    "fossilslegacy:egg": "an egg before it hatches",
    "iceandfire:stone_statue": "a petrified creature",
    "avaritia:black_hole_debris": "debris from the Endest Pearl",
    "draconicevolution:guardian_crystal": "a crystal on Chaos Island",
    "vampirism:dummy_creature": "placeholder for a conversion",
    "vampirism:vampire_hunter": "the egg translation for vampirism:hunter",
    "create_addon:sit": "a seat",
    "create_addon:potato_entity": "a seat",
    "naturalist:lizard_tail": "a lizard's shed tail",
    "superbwarfare:target": "a shooting target",
    "superbwarfare:dps_generator": "a damage-test dummy",
    "superbwarfare:steel_coil": "a rolling steel coil",
    "goety:quick_growing_vine": "a spell-grown vine wall",
    "goety:quick_growing_kelp": "a spell-grown kelp wall",
    "goety:obsidian_monolith": "a summoned obsidian pillar",
    "goety:glacial_wall": "a summoned ice wall",
    "goety:totemic_wall": "a summoned totem wall",
    "goety:totemic_bomb": "a summoned totem that explodes",
    "goety:spider_egg": "a Brood Mother's egg on a fuse",
    "celestisynth:star_monolith": "a standing stone",
    "goety:extra_servant": "a datapack shell that wears another mob",
    # Ledger mob rows that are not creatures of their own (the ledger check below skips them).
    "ars_nouveau:dummy": "a decoy dummy",
    "botania:mana_burst": "a spell's bolt",
    "botania:thrown_item": "a thrown item",
    "botania:manastorm_epicenter": "a storm's centre",
    "botania:mana_pool_minecart": "a cart",
    "botania:ender_essence_flask": "a thrown flask",
    "botania:diluted_ender_essence_cloud": "a cloud",
    "botania:pure_ender_essence_cloud": "a cloud",
    "botania:gaia_trap": "a boss's trap",
    "minetorio:fire_spit": "a biter's projectile",
    "minetorio:plasma_blob": "a biter's projectile",
    "minetorio:queen_barb": "a biter's projectile",
    "celestech:drone_bolt": "a drone's round",
    "monsterexpansion:sound_mine": "a mine",
    "dynamictrees:falling_tree": "a falling tree",
    "irons_spellbooks:dead_king_soul": "an effect the Dead King leaves as he dies",
    "apotheosis:invaders": "a spawning rule, not an entity",
    "apotheosis:treasure_goblin": "a ledger row for world-tier loot, not an entity type",
    "irons_artifice:drowned_pirate": "no such entity type in the pinned jar",
    "neovitae:foreman": "an empowered Daemonium Doloris, not its own type",
    "butterflies:lepidopterist": "a villager profession",
    "integrated_aether:keeper_of_winds": "a named Bogged",
    "integrated_aether:keeper_of_tides": "a named Bogged",
    "integrated_aether:keeper_of_suns": "a named Bogged",
    "integrated_aether:keeper_of_meridian": "a named Bogged",
    "incendium:hovering_inferno": "a named blaze (Incendium is a datapack)",
}
# Creatures the ledger keeps that have a name but, on purpose, no bestiary page (docs/bestiary.md, "Left out on purpose").
PAGELESS = {
    "exile_frontier:resident": "old Town Folk egg translation, replaced by exile_commons:townsperson",
    "twilightforest:loyal_zombie": "the zombie scepter is cut",
    "werewolves:werewolf_minion": "minions are disabled with the other faction minions",
    "goety:preacher": "raids are off (#1766)",
    "goety:trampler": "raids are off (#1766)",
    "goety:trampler_servant": "the trampler is cut (#1766)",
    "goety:mossy_necromancer": "unused hostile variant (#1766)",
    "goety:mossy_necromancer_servant": "unused servant variant (#1766)",
    "goety:skeleton_villager_servant": "unused servant variant (#1766)",
    "gravestone:player_ghost": "off in the pack's config (spawn_ghost=false)",
    "twilightforest:adherent": "nothing in the pack spawns it",
    "twilightforest:plateau_boss": "a placeholder Twilight Forest never fills",
    "minecraft:zombie_horse": "unused in survival",
    # #2723, read from the jars and our port: nothing in the pack spawns these
    "ntgl:brahmin": "NTGL's library example (com.nukateam.example): registered, but no spawn egg, spawn rule or spawner",
    "ntgl:raider": "NTGL's library example (com.nukateam.example): registered, but no spawn egg, spawn rule or spawner",
    "irons_artifice:gunslinger": "no spawn egg, raid wave or spawn rule in its jar; the Illificer is the mod's gunner",
    "ars_nouveau:lily": "an Ars Nouveau Patreon supporter's dog, summoned from the Worn Notebook's settings, hurt only by players",
    "ars_nouveau:nook": "an Ars Nouveau Patreon supporter's dog, summoned from the Worn Notebook's settings, hurt only by players",
}
LEDGERS = ROOT / "docs/progression/ledger"
# Exile Core's bestiary logs every non-MISC entity type without a page in one line at each reload.
LIVING_LINE = re.compile(r"Bestiary: \d+ living entity types have no page:(.*)")


def load():
    with open(HERE / "genera.csv", newline="") as f:
        genera = {r["genus"]: [r["kingdom"], r["class"], r["order"], r["family"]] for r in csv.DictReader(f)}
    species, problems = defaultdict(dict), []
    with open(HERE / "species.csv", newline="") as f:
        for r in csv.DictReader(f):
            ns, _, path = r["entity"].partition(":")
            taxon = r["taxon"].strip()
            if not NAME.fullmatch(taxon):
                problems.append(f"{r['entity']}: '{taxon}' is not 'Genus species [subspecies]'")
            elif taxon.split()[0] not in genera:
                problems.append(f"{r['entity']}: genus {taxon.split()[0]} is not in genera.csv")
            for p in [path] + [path + s for s in (r["forms"] or "").split()]:
                if p in species[ns]:
                    problems.append(f"{ns}:{p} is named twice")
                species[ns][p] = taxon
    return genera, species, problems


def load_flora(genera):
    """Item or block id -> taxon, by namespace, from flora.csv."""
    flora, problems = defaultdict(dict), []
    with open(HERE / "flora.csv", newline="") as f:
        for r in csv.DictReader(f):
            taxon = r["taxon"].strip()
            if not NAME.fullmatch(taxon):
                problems.append(f"{r['name']}: '{taxon}' is not 'Genus species [subspecies]'")
            elif taxon.split()[0] not in genera:
                problems.append(f"{r['name']}: genus {taxon.split()[0]} is not in genera.csv")
            for ident in r["ids"].split():
                ns, _, path = ident.partition(":")
                if path in flora[ns]:
                    problems.append(f"{ident} is named twice in flora.csv")
                flora[ns][path] = taxon
    return flora, problems


def load_peoples(genera):
    """Playable species id -> taxon from peoples.csv; every species in species.json must have one."""
    peoples, problems = {}, []
    with open(HERE / "peoples.csv", newline="") as f:
        for r in csv.DictReader(f):
            taxon = r["taxon"].strip()
            if not NAME.fullmatch(taxon):
                problems.append(f"{r['species']}: '{taxon}' is not 'Genus species [subspecies]'")
            elif taxon.split()[0] not in genera:
                problems.append(f"{r['species']}: genus {taxon.split()[0]} is not in genera.csv")
            if r["species"] in peoples:
                problems.append(f"species {r['species']} is named twice in peoples.csv")
            peoples[r["species"]] = taxon
    table = json.loads(SPECIES.read_text())["species"]
    ids = set(table) if isinstance(table, dict) else {s["id"] for s in table}
    problems += [f"species {i} has no name in peoples.csv" for i in sorted(ids - peoples.keys())]
    problems += [f"peoples.csv names {i}, which is not a species" for i in sorted(peoples.keys() - ids)]
    return peoples, problems


def shipped(species):
    """The names that ship: every creature's but those whose page is held (held.py), forms and all."""
    kept = held.entities()
    out = defaultdict(dict)
    with open(HERE / "species.csv", newline="") as f:
        gone = {r["entity"] + s for r in csv.DictReader(f) if r["entity"] in kept for s in [""] + (r["forms"] or "").split()}
    for ns, names in species.items():
        for p, t in names.items():
            if f"{ns}:{p}" not in gone:
                out[ns][p] = t
    return out


def render(genera, species, flora=None, peoples=None):
    species = shipped(species)
    files = {OUT / "genera.json": dict(sorted(genera.items()))}
    for ns, names in species.items():
        files[OUT / "species" / f"{ns}.json"] = dict(sorted(names.items()))
    for ns, names in (flora or {}).items():
        files[OUT / "flora" / f"{ns}.json"] = dict(sorted(names.items()))
    creatures = {t.split()[0] for names in species.values() for t in names.values()}
    creatures |= {t.split()[0] for t in (peoples or {}).values()}
    files[TOOLTIPS] = {
        "_about": "Generated by tools/bestiary/gen_systema.py from species.csv and flora.csv; do not edit.",
        "genera": dict(sorted((g, r) for g, r in genera.items() if g in creatures)),
        "entities": {f"{ns}:{p}": t for ns in sorted(species) for p, t in sorted(species[ns].items())},
        "items": {f"{ns}:{p}": t for ns in sorted(flora or {}) for p, t in sorted(flora[ns].items())},
        "peoples": dict(sorted((peoples or {}).items())),
    }
    return {p: json.dumps(v, indent=2, ensure_ascii=False) + "\n" for p, v in files.items()}


def mobs_in(paths):
    """Entity ids that have a spawn egg in the jars' en_us lang files, or a bestiary page in the jars."""
    found = set()
    jars = [j for p in map(Path, paths) for j in ([p] if p.suffix == ".jar" else sorted(p.glob("*.jar")))]
    for jar in jars:
        try:
            z = zipfile.ZipFile(jar)
        except zipfile.BadZipFile:
            continue
        for n in z.namelist():
            page = re.fullmatch(r"data/([^/]+)/exile/bestiary/(.+)\.json", n)
            if page:
                try:
                    found.add(json.loads(z.read(n)).get("entity") or f"{page.group(1)}:{page.group(2)}")
                except (ValueError, AttributeError):
                    found.add(f"{page.group(1)}:{page.group(2)}")
                continue
            if not re.fullmatch(r"assets/[^/]+/lang/en_us\.json", n):
                continue
            try:
                lang = json.loads(z.read(n).decode("utf-8", "ignore"))
            except ValueError:
                continue
            ents = {k[len("entity."):].replace(".", ":", 1) for k in lang if k.startswith("entity.") and k.count(".") == 2}
            for k in lang:
                m = re.fullmatch(r"item\.([^.]+)\.(?:spawn_egg_(.+)|(.+?)(?:_spawn_egg|_se))", k)
                if m:
                    e = f"{m.group(1)}:{m.group(2) or m.group(3)}"
                    if e in ents:
                        found.add(e)
    return found, {j.name for j in jars}


def living_in(logs):
    """Non-MISC entity types (the game's creatures) that a boot logged as having no bestiary page.

    Creatures with a page are left out of that line; mobs_in reads the pages from the jars instead."""
    found = set()
    for log in logs:
        for line in Path(log).read_text(errors="ignore").splitlines():
            m = LIVING_LINE.search(line)
            if m:
                found |= set(m.group(1).split())
    return found


def has_page(entity, named, pages):
    """Mirror Systema.page: a shared name alone is ambiguous when several pages bear it."""
    if entity in pages:
        return True
    same = [p for p in pages if named.get(p) == named[entity]]
    return len(same) == 1 or any(p.startswith("minecraft:") or p.split(":")[1] in entity.split(":")[1] for p in same)


def ledger_gaps(species, discovered=()):
    """What --check fails on, so a newly pinned mod's creatures can't go without (Ice and Fire's did, 2026-12-07):
    every creature a ledger keeps (a mob:, boss or miniboss row not cut or hidden) has a name and a page, or a named
    kin's page; every page has a name. Rows for our own mods' creatures that are not registered yet are skipped,
    and so are creatures whose page is held (held.py: Ian, 2026-12-13, pages wait until the creatures exist)."""
    waiting = held.entities()
    named = {f"{ns}:{p}": t for ns, names in species.items() for p, t in names.items()}
    ours, our_ns = set(), set()
    for lang in ROOT.glob("mods/*/src/main/resources/assets/*/lang/en_us.json"):
        our_ns.add(lang.parent.parent.name)
        try:
            keys = json.loads(lang.read_text())
        except ValueError:
            continue
        ours |= {k[len("entity."):].replace(".", ":", 1) for k in keys if k.startswith("entity.") and k.count(".") == 2}
    pages, gaps = set(), []
    for page in ROOT.glob("mods/*/src/main/resources/data/*/exile/bestiary/**/*.json"):
        try:
            entity = json.loads(page.read_text())["entity"]
        except (ValueError, KeyError, TypeError):
            gaps.append(f"invalid page: {page}")
            continue
        if entity in pages:
            gaps.append(f"duplicate page: {entity}")
        if not str(page).endswith("/data/" + entity.replace(":", "/exile/bestiary/") + ".json"):
            gaps.append(f"misfiled page: {page} names {entity}")
        pages.add(entity)
    gaps += [f"bestiary page {e} has no name in species.csv" for e in sorted(pages - named.keys())]
    gaps += held.problems()
    # Ian, 2026-12-13 (#3457): a page ships only once its creature exists. For our own mods that means a registered
    # entity type, read here as its entity.<namespace>.<path> lang line; a page ahead of its creature is held.
    # (our_ns is wider: we ship lang lines for other mods' creatures too, so only a mod's own namespace counts here)
    own = {d.name.replace("-", "_") for d in (ROOT / "mods").iterdir() if d.is_dir()} & our_ns
    gaps += [f"bestiary page {e} names an entity that is not registered: hold it (tools/bestiary/held.py hold {e})"
             for e in sorted(pages) if e.split(":")[0] in own and e not in ours]
    gaps += [f"held page {e} names a registered entity: release it (tools/bestiary/held.py release {e})"
             for e in sorted(waiting & ours)]
    # Include named forms and observations even when no individual ledger row exists (wildcard families).
    required = dict.fromkeys(named, "species.csv")
    required.update(dict.fromkeys(discovered, "pack"))
    for ledger in sorted(LEDGERS.glob("*.csv")):
        with open(ledger, newline="") as f:
            for r in csv.DictReader(f):
                item = r.get("item") or ""
                if (not item.startswith("mob:") or "*" in item or r.get("change") in ("cut", "hide")
                        or r.get("kind") not in ("mob", "boss", "miniboss")):
                    continue
                e = item[len("mob:"):]
                if e.startswith("apotheosis:invaders/") or (e.split(":")[0] in own and e not in ours):
                    continue  # world-tier rules and planned first-party types
                required[e] = ledger.name
    kept = gen_cabinet.verdicts()
    for e, source in sorted(required.items()):
        if e in NOT_MOBS or e in waiting or e in PAGELESS or not kept("mob:" + e):
            continue
        if e not in named:
            gaps.append(f"{e} ({source}) has no name in species.csv")
        elif not has_page(e, named, pages):
            gaps.append(f"{e} ({source}) has no unambiguous bestiary page")
    return gaps


def main(argv):
    genera, species, problems = load()
    flora, flora_problems = load_flora(genera)
    peoples, people_problems = load_peoples(genera)
    problems += flora_problems + people_problems
    for p in problems:
        print("problem:", p)
    files = render(genera, species, flora, peoples)
    if "--coverage" in argv:
        args = argv[argv.index("--coverage") + 1:]
        logs = [args[i + 1] for i, a in enumerate(args) if a == "--log"]
        mobs, _ = mobs_in([a for i, a in enumerate(args) if a != "--log" and (i == 0 or args[i - 1] != "--log")])
        living = living_in(logs)
        gaps = ledger_gaps(species, mobs | living)
        print(f"{len(mobs)} egg or page ids from jars, {len(living - mobs)} more from logs, {len(gaps)} gaps")
        for gap in gaps:
            print("missing:", gap)
        return 1 if gaps or problems else 0
    if "--check" in argv:
        gaps = ledger_gaps(species)
        for g in gaps:
            print("missing:", g)
        problems += gaps
        stale = [p for p, text in files.items() if not p.exists() or p.read_text() != text]
        extra = [p for d in ("species", "flora") if (OUT / d).exists() for p in (OUT / d).glob("*.json") if p not in files]
        for p in stale + extra:
            print("stale:", p.relative_to(ROOT))
        return 1 if stale or extra or problems else 0
    if problems:
        return 1
    for d in ("species", "flora"):
        (OUT / d).mkdir(parents=True, exist_ok=True)
        for p in (OUT / d).glob("*.json"):
            if p not in files:
                p.unlink()
    for p, text in files.items():
        p.write_text(text)
    print(f"wrote {len(genera)} genera, {sum(map(len, species.values()))} creature names in {len(species)} namespaces"
          f" and {sum(map(len, flora.values()))} plant ids in {len(flora)} namespaces")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
