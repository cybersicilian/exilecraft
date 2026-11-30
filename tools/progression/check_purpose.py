#!/usr/bin/env python3
"""Find content that is in the pack but has no purpose: items nothing uses, and mobs whose drops are all such items.

    python3 tools/progression/check_purpose.py [--index DIR] [--out FILE] [--json FILE]

An item is live when the ledger doesn't cut, hide or merge it and a mod registers it under a name (a lang entry, so
model-only variants such as `minecraft:clock_07` don't count). Blocks are left out: a placed block is its own use.
A live item has a purpose when one of these holds:
  ingredient   an enabled recipe takes it, by id or by tag (world.recipe_io; rules and the data pack applied)
  use tag      it sits in a tag that means "used by holding, wearing, eating or slotting" (USE_TAG)
  system       a data file other than the ledger mirror, recipe rules, bestiary or loot names it: a Tinkers material,
               an Apotheosis gem, Core's foods or alchemy ingredients, a curio slot (jars in $PACK_RUN, our data)
  kind         its name says it is used in hand or worn (KIND: tools, upgrades, cards, foci, ammo, instruments...)
  food         its name says it is a dish (FOOD), so it is eaten
Everything else is flagged, with why:
  lost-use     an enabled source makes it and its only consumers are recipes the pack removed
  drop         a mob drops it and nothing uses it
  found        it is only found (chests, archaeology, gameplay loot) and nothing uses it
  made         a recipe makes it and nothing uses it
  orphan       nothing makes, drops or uses it
The name heuristics (KIND, FOOD) are deliberately generous: a flag is a lead to check, not a verdict. The report groups
flags by family and lists mobs whose every drop is flagged. Settle each as keep (name its verb), merge, gate, hide or
cut, per docs/progression/README.md "Rules every family follows".
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import glob, json, re, zipfile
from collections import defaultdict
from repo_paths import CONTENT_INDEX, PACK_RUN, REPO
import world

USE_TAG = re.compile(
    r"(c:item/(foods|tools|armors|buckets|seeds|crops|ranged|shields|potions|drinks|spawn_eggs|music_discs|"
    r"tools/fishing_rod)|enchantable/|curios:item/|accessories:item/|tconstruct:item/modifiable|"
    r"minecraft:item/(swords|axes|pickaxes|shovels|hoes|head_armor|chest_armor|leg_armor|foot_armor|arrows|boats|"
    r"chest_boats|decorated_pot_sherds|trim_templates|trim_materials|bookshelf_books|lectern_books|"
    r"beacon_payment_items|piglin_loved))")
# Data files that name an id without giving it a use.
WEAK_REF = re.compile(r"^(exile_core/exile/progression|exile_core/exile/recipe_rules|[a-z_]+/exile/bestiary|"
                      r"twilightforest/museumexhibits|[a-z_]+/loot_modifiers|legacy/|teallib/|incendium/predicate)")
SKIP_DATA = re.compile(r"/(advancements?|tags|loot_tables?|recipes?|worldgen|structures?|patchouli_books|modonomicon|"
                       r"guideme|lang)/")
KIND = re.compile(
    r"(bucket|spawn_egg|music_disc|_egg$|map$|_boat$|minecart|_boots$|leggings|seeds$|banner|lantern|lamp$|slab$|"
    r"stairs?$|ladder|hedge|carpet|_post$|chest$|log$|bricks?$|tiles?$|pillar|lattice|door$|candle|_head$|shard$|"
    r"tooltip|crop$|upgrade|_card$|card$|_cell|lens|focus|fuze|_modifier$|tire$|_cart$|plow|seed_drill|bobber|_line$|_hook$|wand|"
    r"staff|net$|glyph_|_stand$|frame|painting|bag$|pouch|backpack|bagpipe|didgeridoo|bass|handpan|lute|piano|drum|"
    r"triangle|trumpet|vielle|flute|maraca|whistle|camera|controller|detonator|drone|mine$|bomb|grenade|shell_|"
    r"rocket|missile|scope|stock$|bayonet|spear|flintlock|blunderbuss|injector|defibrillator|painkiller|bandage|"
    r"splint|helmet|hat$|jacket|pants|dress|shirt|vest|mask|crown|cloak|saddle|hood|lasso|lead$|armor$|umbrella|"
    r"grappling|wrench|screwdriver|hammer|pliers|chisel|brush|tape|quill|magnifying|sextant|dial|meter$|watch|"
    r"compass|altimeter|sign|flag|ticket|deed|die$|cannon|_kit$|designator|killer|scanner|diagram|schematic|"
    r"attachment|_tool$|analyzer|towline|track$|applicator|paint_ball|tunnel|monitor|emitter|bus$|terminal|"
    r"connector|plane$|eye_of_|_eye$|summon|plan$|shackles|soul_jar|tesseract|on_a_stick|ball$|torch|feed$|"
    r"fodder|fertilizer|repellent|photograph|film|projector|disk|pages|sealant|unseal|sherd|book|manual|"
    r"chronicle|bestiary|special$|hatdisplay|badge/|biome/|potion|lotus|ender_lead|web$|sigil_|_lid$|plate$|"
    r"bowl$|cloche|napkin|letter|note_paper|jar$|crucible|chip_bank|assembler|engine|silencer|packager|robo_bee|"
    r"coin$|link|cogwheel|breaker|fuse_|switch|din_rail|strip|afdd|key$|spool|nozzle|pencil|coil|print_|needle|"
    r"canvas|pells|decobrush|facade|tube_|pattern|ritual_|rune_of|mirror|ring_of|_flask|stencil|reset$|"
    r"breechblock|screw_lock|mechanism|tracer_tip|worm$|ladle|paddle|bellows|dummy|swapper|dope|puller|"
    r"detached_drawer|jukeboxcart|abacus|pignata|cacophonium|hand_of_ender|trinket_case|slime_in_a_bottle|"
    r"watering_can|hour_of_|phylactery|soulcaller|furled_map|manuscript|tincture|catalyst|holocoder|floater|"
    r"tablet|pinkinator|elokosa_paw|singularity|decompression|activation_crystal|ominous|transformation_powder|"
    r"moonworm_queen|pinecone|princess|queen$|zhuangzi|net_burnt|shuttle|deployer|spray|ammo_box|defuser)")
FOOD = re.compile(
    r"(soup|stew|pie$|bread|cake|cookie|juice|tea$|wine|beer|_ale$|mead|cooked|roast|fried|salad|sandwich|burger|"
    r"steak|fillet|slice|roll|sushi|jam$|jelly|candy|chocolate|muffin|tart$|pasta|noodle|rice|curry|kebab|skewer|"
    r"omelet|pancake|waffle|donut|milk|cheese|sorbet|delight|brew$|concoction|meal|treat|sweet|pastry|spread|"
    r"regale|surprise|dessert|truffle|mix$|muesli|malice|melody|pretzel|dumpling|dish|wrap|baklava|sundae|biscuit|"
    r"breakfast|pop_rocks|feast|slush|leg$|drink|ice_cream|ramune|polarice|raki|shawarma|sugar|bun$|pudding|"
    r"popcorn|chowder|brittle|broth|confit|platter|goulash|parfait|loaf|porridge|boil$|gumbo|risotto|bisque|"
    r"trifle|terrine|baked|custard|popsicle|shaved_ice|chicken|pork|alfredo|teriyaki|lasagne|ribs|potroast|"
    r"supreme|frittata|cheesy|salmon|casserole|peperonata|borscht|congee|mantou|samsa|beignet|coffee|tentacle|"
    r"pickle|cod$|squid|croissant|dough|herring|octopus|escargot|clams|marshmal|bibimbap|nut$|coconut|ambrosia|"
    r"honey|infusion|caramel|toast|crisp|mouss|gruel|spelunkie|sweet_tooth|sopa|plater|grilled|sauce|petal$)")
LIVE = lambda row: row is None or row.get("change") not in ("cut", "hide", "merge")


def scan_jsons():
    """(path inside a data root, text) for every data json in the installed jars and our data roots."""
    seen = set()
    for jar in sorted(glob.glob(os.path.join(PACK_RUN, "client/mods/*.jar")) + glob.glob(os.path.join(PACK_RUN, "server/mods/*.jar"))):
        if os.path.basename(jar) in seen:
            continue
        seen.add(os.path.basename(jar))
        try:
            z = zipfile.ZipFile(jar)
        except (OSError, zipfile.BadZipFile):
            continue
        for n in z.namelist():
            if n.startswith("data/") and n.endswith(".json"):
                yield n, z.read(n).decode("utf-8", "replace")
    for root in [os.path.join(REPO, "datapacks")] + glob.glob(os.path.join(REPO, "mods/*/src/main/resources")):
        for p in glob.glob(os.path.join(root, "**/data/**/*.json"), recursive=True):
            yield p[p.index("/data/") + 1:], open(p, errors="replace").read()


def data_refs(ids):
    """id -> data kinds that name it (namespace/folder, one level deeper for exile data)."""
    refs, idre = defaultdict(set), re.compile(r'"#?([a-z0-9_.-]+:[a-z0-9_/.-]+)"')
    for name, text in scan_jsons():
        if SKIP_DATA.search("/" + name):
            continue
        parts = name.split("/")
        kind = "/".join(parts[1:4] if "exile" in parts[2:3] else parts[1:3])
        for m in idre.findall(text):
            if m in ids:
                refs[m].add(kind)
    return refs


def index_extras(idxdir):
    """Named ids (lang), blocks, loot (id -> {table}), and every recipe as the jars ship it (before our removals)."""
    named, blocks, loot, raw = set(), set(), defaultdict(set), {}
    def walk(d):
        blocks.update(d.get("blocks", []))
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                named.add(p[1] + ":" + p[2])
        for table, lt in d.get("loot_tables", {}).items():
            for m in world.ID.findall(json.dumps(lt)):
                loot[m].add(table)
        raw.update(d.get("recipes", {}))
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            walk(json.load(open(f)))
        except (OSError, ValueError):
            pass
    return named, blocks, loot, raw


def audit(idxdir):
    w = world.load(idxdir)
    named, blocks, loot, raw = index_extras(idxdir)
    made, used, lost = defaultdict(set), defaultdict(set), defaultdict(set)
    for rid, j in w.recipes.items():
        if rid in w.disabled or not w.possible(j):
            continue
        outs, ins = world.recipe_io(j, w)
        for o in outs:
            made[o].add(rid)
        for _, ids in ins:
            for i in ids:
                used[i].add(rid)
    for rid in w.disabled:
        if rid in raw:
            for _, ids in world.recipe_io(raw[rid], w)[1]:
                for i in ids:
                    lost[i].add(rid)
    uses = defaultdict(set)
    for t in w.tags:
        if ":item/" in t and USE_TAG.search(t):
            for i in w.resolve(t):
                uses[i].add(t)
    live = sorted(i for i in w.items if i in named and i not in blocks and LIVE(w.last.get(i)))
    refs = data_refs(set(live))
    flags = {}
    for i in live:
        name = i.split(":", 1)[1]
        strong = sorted(k for k in refs.get(i, ()) if not WEAK_REF.search(k))
        if used.get(i) or uses.get(i) or strong or KIND.search(name) or FOOD.search(name):
            continue
        tables = sorted(loot.get(i, ()))
        drops = [t for t in tables if "entities/" in t or "/entity/" in t]
        if lost.get(i):
            why = "lost-use"
        elif drops:
            why = "drop"
        elif tables:
            why = "found"
        elif made.get(i):
            why = "made"
        else:
            why = "orphan"
        row = w.last.get(i) or {}
        flags[i] = dict(id=i, why=why, family=row.get("_family", "") or w.nsfam.get(i.split(":")[0], ""),
                        act=row.get("act", ""), change=row.get("change", "(no row)"), notes=row.get("notes", ""),
                        lost=sorted(lost.get(i, ()))[:3], loot=tables[:4], made=sorted(made.get(i, ()))[:2])
    # mobs whose every item drop is flagged
    mobs = defaultdict(set)
    for i, tables in loot.items():
        for t in tables:
            if ":entities/" in t:
                mobs[t].add(i)
    hollow = {t: sorted(x for x in d if x in flags) for t, d in mobs.items()
              if all(x in flags or x not in named for x in d) and any(x in flags for x in d)}
    return flags, hollow


WHY = {"lost-use": "Lost its use to a cut (its only consumers were removed)",
       "drop": "Mob drop nothing uses", "found": "Found in loot, nothing uses it",
       "made": "Made by a recipe, nothing uses it", "orphan": "Nothing makes, drops or uses it"}


def report(flags, hollow):
    out = ["# Content with no purpose", "",
           "Generated by `tools/progression/check_purpose.py`. Do not edit: settle each item in the ledger (keep with its verb, "
           "merge, gate, hide or cut) and rerun. A flag is a lead to check, not a verdict: the tool can't see uses that "
           "live only in a mod's code.", ""]
    counts = defaultdict(int)
    for f in flags.values():
        counts[f["why"]] += 1
    out += ["| Why | Items |", "| --- | --- |"] + [f"| {WHY[k]} | {counts[k]} |" for k in WHY if counts[k]] + [""]
    for why in WHY:
        rows = sorted((f for f in flags.values() if f["why"] == why), key=lambda f: (f["family"], f["id"]))
        if not rows:
            continue
        out += [f"## {WHY[why]} ({len(rows)})", "", "| Item | Family | Act | Ledger | Where from | Ledger note |",
                "| --- | --- | --- | --- | --- | --- |"]
        for f in rows:
            src = ", ".join(f["lost"] or f["loot"] or f["made"]) or "-"
            note = f["notes"].replace("|", "/")[:120]
            out.append(f"| `{f['id']}` | {f['family'] or '-'} | {f['act'] or '-'} | {f['change']} | {src} | {note} |")
        out.append("")
    out += [f"## Mobs whose every drop is flagged ({len(hollow)})", "",
            "They still fight or fill the world; what they drop has no use yet.", "", "| Loot table | Drops |", "| --- | --- |"]
    out += [f"| `{t}` | {', '.join(f'`{d}`' for d in ds)} |" for t, ds in sorted(hollow.items())]
    return "\n".join(out) + "\n"


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    flags, hollow = audit(idxdir)
    text = report(flags, hollow)
    if "--json" in argv:
        json.dump(dict(flags=flags, hollow=hollow), open(argv[argv.index("--json") + 1], "w"), indent=1)
    if "--out" in argv:
        open(argv[argv.index("--out") + 1], "w").write(text)
    else:
        sys.stdout.write(text)
    print(f"{len(flags)} items flagged, {len(hollow)} mobs drop only flagged items", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1:])
