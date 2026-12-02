#!/usr/bin/env python3
"""Find content that is in the pack but has no purpose: items, blocks, mobs and structures with no job.

    python3 tools/progression/check_purpose.py [--index DIR] [--run PACK_RUN] [--out FILE] [--json FILE] [--flags FILE]

With --out it also writes purpose_flags.json beside this file (or --flags FILE): each flagged item's why and ledger
change. scrub_purposeless_loot.py and structure_loot.py read it, so loot never rolls an item with no purpose.

An item is live when the ledger doesn't cut, hide or merge it and a mod names it as an item (an `item.` lang entry, so
model-only variants such as `minecraft:clock_07` don't count). Blocks (and `block.` names) are left out of the item
pass: a placed block is its own use; the block pass asks whether a machine has anything left to do.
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
  orphan       nothing makes, drops or uses it (a vanilla id here is a stale lang key, so it is skipped)
The name heuristics (KIND, FOOD) are deliberately generous: a flag is a lead to check, not a verdict. The report groups
item flags by why, then lists the block, mob and structure passes. Settle each as keep (name its verb), merge, gate,
hide or cut, per docs/progression/README.md "Rules every family follows".

A ledger row whose notes start with `verb:` names a verified job the data can't show (a hat from a hat bag, a chip the
implant table reads); the audit counts it as verified and skips it. purpose_passes.py adds blocks (recipe types with
nothing left, and their machines), mobs (no useful drop and no job in the world; a bestiary page alone is not one) and structures (hollow loot, scenery, or built in
code). The passes read the jars in --run (default $PACK_RUN; data json and structure NBT) and take a couple of minutes.
The index lists a structure piece's id, not what is in it, so without the jars every structure would read as built in
code and every use a jar's data shows would be missed: the audit stops instead (#1403). A git worktree has no pack-run
of its own, so there the main checkout's is read.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import glob, gzip, json, re, zipfile
from collections import defaultdict
from repo_paths import CONTENT_INDEX, PACK_RUN, REPO
import build, world
import purpose_passes as passes

USE_TAG = re.compile(
    r"(c:item/(foods|tools|armors|buckets|seeds|crops|ranged|shields|potions|drinks|spawn_eggs|music_discs|"
    r"tools/fishing_rod)|enchantable/|curios:item/|accessories:item/|tconstruct:item/modifiable|"
    r"minecraft:item/(swords|axes|pickaxes|shovels|hoes|head_armor|chest_armor|leg_armor|foot_armor|arrows|boats|"
    r"chest_boats|decorated_pot_sherds|trim_templates|trim_materials|bookshelf_books|lectern_books|"
    r"beacon_payment_items|piglin_loved))")
# Data files that name an id without giving it a use.
WEAK_REF = re.compile(r"^(exile_core/exile/progression|exile_core/exile/recipe_rules|[a-z_]+/exile/bestiary|"
                      r"exile_core/exile/taxonomy|[a-z_]+/(neo)?forge/biome_modifier|"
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


RUN = [PACK_RUN]  # the installed pack whose jars are read; main() sets it from --run
INDEXED = set()   # the jar names the --index lists; empty means every jar in the pack-run is read


def default_run():
    """$PACK_RUN, else pack-run at the root; a git worktree has no pack-run of its own, so the main checkout's."""
    dotgit = os.path.join(REPO, ".git")
    if not os.environ.get("PACK_RUN") and not os.path.isdir(PACK_RUN) and os.path.isfile(dotgit):
        main = open(dotgit).read().split("gitdir:", 1)[-1].strip().split("/.git/", 1)[0]  # <main>/.git/worktrees/<name>
        return os.path.join(main, "pack-run")
    return PACK_RUN


def indexed(idxdir):
    """The jar names the content index lists (index.tsv's first column); empty without one."""
    tsv = os.path.join(idxdir, "index.tsv")
    return {line.split("\t", 1)[0] for line in open(tsv).read().splitlines()[1:] if line} if os.path.isfile(tsv) else set()


def pack_jars():
    """The installed jars the index lists, one per file name (client first, then server). A pack-run keeps jars of
    mods that left the pack (#1250); their data would give a live id a use it no longer has."""
    seen = {}
    for jar in sorted(glob.glob(os.path.join(RUN[0], "client/mods/*.jar"))) + sorted(glob.glob(os.path.join(RUN[0], "server/mods/*.jar"))):
        if not INDEXED or os.path.basename(jar) in INDEXED:
            seen.setdefault(os.path.basename(jar), jar)
    return list(seen.values())


def jar_entries(want):
    """(path inside the jar, bytes) for every entry `want(path)` accepts, across the installed jars."""
    for jar in pack_jars():
        try:
            z = zipfile.ZipFile(jar)
        except (OSError, zipfile.BadZipFile):
            continue
        for n in z.namelist():
            if want(n):
                yield n, z.read(n)


def scan_jsons():
    """(path inside a data root, text) for every data json in the installed jars and our data roots."""
    for n, b in jar_entries(lambda n: n.startswith("data/") and n.endswith(".json")):
        yield n, b.decode("utf-8", "replace")
    for root in [os.path.join(REPO, "datapacks")] + glob.glob(os.path.join(REPO, "mods/*/src/main/resources")):
        for p in glob.glob(os.path.join(root, "**/data/**/*.json"), recursive=True):
            yield p[p.index("/data/") + 1:], open(p, errors="replace").read()


NBT = re.compile(r"^data/([a-z0-9_.-]+)/structures?/(.+)\.nbt$")


def nbt_ids(b):
    """The namespaced strings in a structure's NBT. A string sits behind its two-byte length, and a length of 45, 46,
    48-57, 95 or 97-122 is itself a character an id may hold ('.', '2', 'a'), so the match starts one byte early: that
    byte is dropped. Left in, a jigsaw's 46-character pool read as '.minecraft:illager_mansion/...' and the manor
    behind it was never followed (#1403)."""
    out = set()
    for m in re.finditer(rb"[a-z0-9_.-]+:[a-z0-9_/.-]+", b):
        s = m.group()
        if s[0] == len(s) - 1 and b[m.start() - 1:m.start()] == b"\x00":
            s = s[1:]
        out.add(s.decode())
    return out


def structure_pieces():
    """Structure piece id (ns:path) -> the namespaced strings inside it: loot tables, jigsaw pools, spawner mobs."""
    out = {}
    ours = [(p[p.index("/data/") + 1:], open(p, "rb").read()) for p in
            glob.glob(os.path.join(REPO, "mods/*/src/main/resources/data/*/structure*/**/*.nbt"), recursive=True)]
    for n, b in list(jar_entries(NBT.match)) + ours:
        m = NBT.match(n)
        try:
            b = gzip.decompress(b)
        except (OSError, EOFError):
            pass
        out[m.group(1) + ":" + m.group(2)] = nbt_ids(b)
    return out


def data_refs(ids):
    """id -> data kinds that name it (namespace/folder, one level deeper for exile data)."""
    refs, idre = defaultdict(set), re.compile(r'"#?([a-z0-9_.-]+:[a-z0-9_/.-]+)"')
    for name, text in scan_jsons():
        if SKIP_DATA.search("/" + name):
            continue
        parts = name.split("/")
        kind = "/".join(parts[1:4] if parts[2:3] and parts[2] in ("exile", "neoforge", "forge") else parts[1:3])
        for m in idre.findall(text):
            if m in ids:
                refs[m].add(kind)
    return refs


def our_data(kind):
    """(id, json) for every `kind` file in our data packs and mods, e.g. kind 'loot_table' or 'worldgen/structure'."""
    roots = glob.glob(os.path.join(REPO, "datapacks/*/data")) + glob.glob(os.path.join(REPO, "mods/*/src/main/resources/data"))
    for root in roots:
        for p in glob.glob(os.path.join(root, f"*/{kind}/**/*.json"), recursive=True):
            rel = os.path.relpath(p, root).split(os.sep)
            try:
                yield rel[0] + ":" + "/".join(rel[1 + len(kind.split("/")):])[:-5], json.load(open(p))
            except (OSError, ValueError):
                pass


def index_extras(idxdir):
    """Item names (lang `item.`), blocks (index blocks and lang `block.`), loot tables (id -> json, our data's
    overrides applied), worldgen {"structure", "template_pool"} (id -> json, ours applied), every recipe as the
    jars ship it, and the structure pieces the index lists (`structures_nbt`: ids only)."""
    named, blocks, tables, raw, listed = set(), set(), {}, {}, set()
    wg = {"structure": {}, "template_pool": {}}
    langs = []  # (kind, id) from every jar's lang, kept once mod ids are known
    mod_ids = {"minecraft"}
    def walk(d):
        blocks.update(d.get("blocks", []))
        mod_ids.update(m.get("id", "") for m in d.get("mods", []))
        # Our source folders' entries carry no mods.toml, so their registered ids' namespaces stand in for mod ids
        mod_ids.update(i.split(":")[0] for i in d.get("items", []) + d.get("blocks", []) if ":" in i)
        for k in d.get("lang", {}):
            p = k.split(".")
            if p[0] in ("item", "block") and len(p) == 3:
                langs.append((p[0], p[1] + ":" + p[2]))
        tables.update(d.get("loot_tables", {}))
        for k, v in d.get("worldgen", {}).items():
            kind = k.split(":", 1)[-1].split("/", 1)[0]
            if kind in wg and isinstance(v, dict):
                wg[kind][k[len("worldgen/"):].replace(f":{kind}/", ":", 1)] = v
        raw.update(d.get("recipes", {}))
        listed.update(d.get("structures_nbt", []))
        for sub in d.get("jarjar", {}).values():
            walk(sub)
    for f in glob.glob(os.path.join(idxdir, "*.json")):
        try:
            walk(json.load(open(f)))
        except (OSError, ValueError):
            pass
    for kind, i in langs:  # a lang key outside any mod's namespace is a tooltip (item.modifiers.head), not an item
        if i.split(":")[0] in mod_ids:
            (named if kind == "item" else blocks).add(i)
    tables.update(our_data("loot_table"))
    for kind, d in wg.items():
        d.update((k, v) for k, v in our_data("worldgen/" + kind) if isinstance(v, dict))
    return named, blocks, tables, wg, raw, listed


def audit(idxdir):
    INDEXED.update(indexed(idxdir))
    if not pack_jars():
        sys.exit(f"check_purpose: no mod jars the index lists under {RUN[0]}/client/mods or server/mods. The structure, "
                 "mob and data passes read the jars: pass --run PACK_RUN (or set $PACK_RUN).")
    print(f"reading {len(pack_jars())} jars from {RUN[0]}", file=sys.stderr)
    w = world.load(idxdir)
    named, blocks, tables, wg, raw, listed = index_extras(idxdir)
    structs = wg["structure"]
    loot = defaultdict(set)
    for table, lt in tables.items():
        for m in world.ID.findall(json.dumps(lt)):
            loot[m].add(table)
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
    live = sorted(i for i in w.items if i in named and i not in blocks and LIVE(w.last.get(i)) and world.ID.fullmatch(i)
                  and i.count(":") == 1)
    ents = (w.idx or {}).get("entities", set())
    refs = data_refs(set(live) | ents | set(structs))
    flags, verified = {}, {}
    for i in live:
        name = i.split(":", 1)[1]
        if passes.verb_of(w.last.get(i)):
            verified[i] = passes.verb_of(w.last.get(i))
            continue
        strong = sorted(k for k in refs.get(i, ()) if not WEAK_REF.search(k))
        if used.get(i) or uses.get(i) or strong or KIND.search(name) or FOOD.search(name):
            continue
        tables_of = sorted(loot.get(i, ()))
        drops = [t for t in tables_of if "entities/" in t or "/entity/" in t]
        if lost.get(i):
            why = "lost-use"
        elif drops:
            why = "drop"
        elif tables_of:
            why = "found"
        elif made.get(i):
            why = "made"
        elif i.startswith("minecraft:"):
            continue  # a vanilla name nothing makes, drops or tags: a stale lang key (scute, pottery_shard_*)
        else:
            why = "orphan"
        row = w.last.get(i) or {}
        flags[i] = dict(id=i, why=why, family=row.get("_family", "") or w.nsfam.get(i.split(":")[0], ""),
                        act=row.get("act", ""), change=row.get("change", "(no row)"), notes=row.get("notes", ""),
                        lost=sorted(lost.get(i, ()))[:3], loot=tables_of[:4], made=sorted(made.get(i, ()))[:2])
    pieces = structure_pieces()
    ctx = passes.Ctx(w=w, rows=build.read_rows()[0], blocks=blocks, tables=tables, raw=raw, items=set(live),
                     flags=flags, refs=refs, structures=structs, pools=wg["template_pool"], pieces=pieces,
                     unread=listed - set(pieces))
    return dict(items=flags, verified=verified, blocks=passes.blocks(ctx), mobs=passes.mobs(ctx),
                structures=passes.structures(ctx))


WHY = {"lost-use": "Lost its use to a cut (its only consumers were removed)",
       "drop": "Mob drop nothing uses", "found": "Found in loot, nothing uses it",
       "made": "Made by a recipe, nothing uses it", "orphan": "Nothing makes, drops or uses it"}
# (kind, why) -> heading, for the block, mob and structure passes
OTHER = {("blocks", "machine"): "Machines whose every recipe is removed",
         ("blocks", "dead-type"): "Recipe types with every recipe removed (no machine block matched by name)",
         ("mobs", "hollow-drops"): "Mobs that drop only flagged items (no other job)",
         ("mobs", "no-job"): "Mobs that drop nothing (no other job)",
         ("structures", "hollow-loot"): "Structures whose chest loot is all cut or flagged",
         ("structures", "unseen"): "Structures the audit can't see inside (built in code, or pieces it could not "
                                   "read), with no job the data shows (check each; mark `verb:`)",
         ("structures", "scenery"): "Structures with no loot, spawner, map, data or ledger job (scenery), by mod"}
NOTE = lambda r: (r or {}).get("notes", "").replace("|", "/").replace("\n", " ")[:120]


def report(res):
    flags = res["items"]
    out = ["# Content with no purpose", "",
           "Generated by `tools/progression/check_purpose.py`. Do not edit: settle each one in the ledger (keep with its verb, "
           "merge, gate, hide or cut) and rerun. A flag is a lead to check, not a verdict: the tool can't see uses that "
           "live only in a mod's code. When the use is real, start the ledger row's notes with `verb: <what it does>` "
           f"and the audit skips it ({len(res['verified'])} rows do today).", ""]
    counts = defaultdict(int)
    for f in flags.values():
        counts[f["why"]] += 1
    out += ["| Kind | Why | Count |", "| --- | --- | --- |"]
    out += [f"| item | {WHY[k]} | {counts[k]} |" for k in WHY if counts[k]]
    for (kind, why), head in OTHER.items():
        n = sum(1 for f in res[kind].values() if f["why"] == why)
        out += [f"| {kind[:-1]} | {head} | {n} |"] if n else []
    out.append("")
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
    for (kind, why), head in OTHER.items():
        rows = sorted((f for f in res[kind].values() if f["why"] == why), key=lambda f: f["id"])
        if not rows:
            continue
        if why in ("scenery", "dead-type"):
            by = defaultdict(list)
            for f in rows:
                by[f["id"].split(":")[0]].append(f["id"].split(":", 1)[1])
            out += [f"## {head} ({len(rows)})", "", "| Mod | Count | Ids |", "| --- | --- | --- |"]
            out += [f"| {ns} | {len(v)} | {', '.join(v[:12])}{' ...' if len(v) > 12 else ''} |"
                    for ns, v in sorted(by.items(), key=lambda kv: -len(kv[1]))] + [""]
            continue
        extra = " | Spawns" if kind == "mobs" else ""
        out += [f"## {head} ({len(rows)})", "", f"| Id | Family | Act | Ledger | What the audit saw{extra} | Ledger note |",
                "| --- | --- | --- | --- | ---" + (" | ---" if extra else "") + " | --- |"]
        for f in rows:
            r = f["row"]
            sp = f" | {f.get('spawns', '-')}" if extra else ""
            out.append(f"| `{f['id']}` | {r.get('_family', '-') or '-'} | {r.get('act', '-') or '-'} | "
                       f"{r.get('change', '(no row)') or '-'} | {f['detail']}{sp} | {NOTE(r)} |")
        out.append("")
    return "\n".join(out).rstrip("\n") + "\n"


def main(argv):
    idxdir = argv[argv.index("--index") + 1] if "--index" in argv else CONTENT_INDEX
    RUN[0] = argv[argv.index("--run") + 1] if "--run" in argv else default_run()
    res = audit(idxdir)
    text = report(res)
    if "--json" in argv:
        strip = lambda d: {k: {**v, "row": {c: v["row"].get(c, "") for c in ("_family", "act", "change", "notes")}}
                           for k, v in d.items()}
        json.dump(dict(items=res["items"], verified=res["verified"], blocks=strip(res["blocks"]),
                       mobs=strip(res["mobs"]), structures=strip(res["structures"])),
                  open(argv[argv.index("--json") + 1], "w"), indent=1)
    if "--out" in argv or "--flags" in argv:
        flags = argv[argv.index("--flags") + 1] if "--flags" in argv else os.path.join(os.path.dirname(__file__), "purpose_flags.json")
        with open(flags, "w") as f:
            json.dump({i: {"why": v["why"], "change": v["change"]} for i, v in sorted(res["items"].items())}, f, indent=1)
            f.write("\n")
    if "--out" in argv:
        open(argv[argv.index("--out") + 1], "w").write(text)
    else:
        sys.stdout.write(text)
    print(f"{len(res['items'])} items flagged ({len(res['verified'])} verified by verb:), {len(res['blocks'])} block "
          f"leads, {len(res['mobs'])} mobs, {len(res['structures'])} structures", file=sys.stderr)


if __name__ == "__main__":
    main(sys.argv[1:])
