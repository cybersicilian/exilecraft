"""The purpose audit's block, mob and structure passes (check_purpose.py builds the Ctx and writes the report).

Each pass returns {id: finding}, a finding being a dict with at least id, why, row (the winning ledger row or {}) and
detail (what the audit saw). Passes read only the Ctx, so another checker can reuse them.

  blocks      a recipe type the pack still ships but whose every recipe is removed or impossible ("dead type"), with
              the machine blocks of its namespace whose names match it ("machine with no recipes"); a type is settled,
              and left out, when ledger `recipe:` rows cut, hide or merge every one of its recipes, or every machine
              matched to it is cut or hidden
  mobs        a live mob (spawn egg, loot table, bestiary page or ledger row) with no useful drop and no boss,
              bestiary, taming, system or verb job; a mob whose ledger gate says "spawn removed" is not in the world
              (a duplicate animal kept for its page) and is left out
  structures  a live structure whose chest loot (named in its pieces' NBT, followed through its jigsaw pools, or by a
              chest table named after it, or appended by its pools' processor lists) holds only cut or flagged items
              ("hollow loot"), or with no loot, spawner,
              map target, data reference or ledger job at all ("scenery"; "unseen" when the audit can't see inside:
              no NBT piece is found because the mod builds it in code, or its pools name pieces the index lists but
              no jar read holds, which are Minecraft's own and a jar inside a jar)

A ledger row whose notes start with `verb:` names a verified job (check_purpose.verb_of); every pass skips it.
"""
import fnmatch, glob, json, os, re
from collections import defaultdict
from dataclasses import dataclass, field
from types import SimpleNamespace
import world

HIDDEN = ("cut", "hide", "merge")
VERB = re.compile(r"^\s*verb:\s*(.+)", re.I | re.S)


def verb_of(row):
    """The verified verb a ledger row names (notes starting `verb:`), else ''."""
    m = VERB.match((row or {}).get("notes", ""))
    return m.group(1).split(";")[0].strip() if m else ""


def live(row):
    return not row or row.get("change") not in HIDDEN


class Prefixed:
    """Ledger rows for one prefix (mob:, structure:) by id; the later row wins, as build.py reads an item column."""
    def __init__(self, rows, prefix):
        self.exact, self.globs = {}, []
        for n, r in enumerate(rows):
            if r["item"].startswith(prefix):
                key = r["item"][len(prefix):]
                if "*" in key or "?" in key:
                    self.globs.append((n, key, r))
                else:
                    self.exact[key] = (n, r)

    def row(self, i):
        best = self.exact.get(i, (-1, None))
        for n, pat, r in self.globs:
            if n > best[0] and fnmatch.fnmatchcase(i, pat):
                best = (n, r)
        return best[1] or {}


@dataclass
class Ctx:
    """What the item pass already knows, shared with the other passes."""
    w: SimpleNamespace                       # world.load(): items, recipes, disabled, last, idx, tags, mods
    rows: list                               # build.read_rows()
    blocks: set                              # block ids: the index's blocks and lang `block.` names
    tables: dict                             # loot table id -> json, the data pack's overrides applied
    raw: dict                                # every recipe as the jars ship it, before our removals
    items: set                               # live items (named, not cut, hidden or merged)
    flags: dict                              # item id -> finding (no purpose)
    refs: dict                               # id -> data kinds that name it (check_purpose.data_refs)
    structures: dict = field(default_factory=dict)  # structure id -> worldgen json
    pools: dict = field(default_factory=dict)       # template pool id -> json
    pieces: dict = field(default_factory=dict)      # structure piece (nbt) id -> namespaced strings inside it
    unread: set = field(default_factory=set)        # pieces the index lists that no jar read holds: contents unknown
    processors: dict = field(default_factory=dict)  # processor list id -> json (a rule's append_loot adds loot)

    def useful(self, i):
        """A drop or chest item that does something: kept, and not flagged by the item pass."""
        return i in self.w.items and live(self.w.last.get(i)) and i not in self.flags

    def table_items(self, tid, seen=None):
        """Items a table can drop, following the tables it rolls (Twilight's rising zombie rolls the zombie's, #1237)."""
        seen = seen if seen is not None else set()
        seen.add(tid)
        out = set()
        table = self.tables.get(tid, {})
        for m in world.ID.findall(json.dumps(table)):
            if m in self.w.items:
                out.add(m)
            elif m in self.tables and m not in seen:
                out |= self.table_items(m, seen)
        for e in entries(table):
            if e.get("type") == "minecraft:tag" and isinstance(e.get("name"), str):
                out |= self.w.resolve(world.tag_key(e["name"]))      # a tag entry drops any item of the tag
            elif e.get("type") == COINS:
                out |= {i for i in self.w.items if BEAD.match(i)}     # the coin entry pays in the gem beads (#1500)
        return out


COINS = "exile_commons:coins"
BEAD = re.compile(r"exile_commons:[a-z]+_bead$")


def entries(o):
    """Every loot entry (a dict with a `type`) in a loot table, at any depth."""
    if isinstance(o, dict):
        if isinstance(o.get("type"), str):
            yield o
        for v in o.values():
            yield from entries(v)
    elif isinstance(o, list):
        for v in o:
            yield from entries(v)


def tokens(name):
    return [t for t in re.split(r"[_/.-]+", name) if t]


GENERIC = {"recipe", "recipes", "crafting", "shaped", "shapeless", "special", "block", "blocks", "item", "items", "type",
           "simple", "basic", "advanced", "custom", "new", "the", "of", "and", "with", "from", "to", "in", "on", "tier",
           "chests", "chest", "structure", "structures", "overworld", "nether", "end", "common", "rare", "loot", "default"}


def stem(t):
    for suf in ("ation", "ing", "ery", "ers", "er", "or", "ion", "es", "s"):
        if t.endswith(suf) and len(t) - len(suf) >= 4:
            return t[:-len(suf)]
    return t


def stems(name):
    return {stem(t) for t in tokens(name) if t not in GENERIC and len(t) >= 4}


CRAFTING = re.compile(r"crafting|shaped|shapeless|special|duplication|coloring|transform|attach|_add_|_remove_|upgrade")
STATION = re.compile(r"(table|bench|station|furnace|oven|press(?!ure)|altar|crafter|mill|machine|forge|kiln|grinder|crusher|"
                     r"infuser|smelter|assembl|anvil|cauldron|still|crucible|basin|mixer|kettle|pan$|pot$|stove|grill|"
                     r"roaster|trap$|foundry|caster|reactor|centrifuge|extractor|pedestal|apparatus|enchanter|loom|keg|"
                     r"barrel|fermenter|distiller|juicer|chamber|generator|engine|pool$|shipyard|"
                     r"excavator|drill|condenser|electrolyzer|refinery|tank$|vat$|press$|bowl$|board$|generator_block|machine_block)")


# ---- blocks ---------------------------------------------------------------------------------------------------------

def blocks(c):
    """Recipe types with no live recipe left, and the machine blocks named after them. A type the ledger already
    settled is left out: `recipe:` rows cut, hide or merge every one of its recipes, or its machines are all cut or
    hidden (#1545)."""
    recipe_led = Prefixed(c.rows, "recipe:")
    total, alive = defaultdict(set), defaultdict(set)
    for rid, j in list(c.raw.items()) + list(c.w.recipes.items()):
        t = j.get("type") if isinstance(j, dict) else None
        if not isinstance(t, str) or ":" not in t:
            continue
        total[t].add(rid)
        if rid in c.w.recipes and rid not in c.w.disabled and c.w.possible(c.w.recipes[rid]):
            alive[t].add(rid)
    by_ns = defaultdict(list)
    for b in c.blocks:
        ns, name = b.split(":", 1)
        by_ns[ns].append(name)
    out = {}
    for t, rids in sorted(total.items()):
        ns, path = t.split(":", 1)
        if alive.get(t) or ns not in c.w.mods or ns == "minecraft":
            continue
        if all(recipe_led.row(r).get("change") in HIDDEN for r in rids):
            continue  # the ledger cut (hid, merged) each recipe by its own row or a glob: settled
        want = set() if CRAFTING.search(path) else stems(path)
        matched = sorted(f"{ns}:{b}" for b in by_ns.get(ns, ()) if STATION.search(b) and want & stems(b))
        if matched and not any(live(c.w.last.get(m)) for m in matched):
            continue  # its machines are cut or hidden: the type goes with them
        machines = [m for m in matched if live(c.w.last.get(m)) and not verb_of(c.w.last.get(m))]
        why = "machine" if machines else "dead-type"
        out[t] = dict(id=t, why=why, row=c.w.last.get(machines[0], {}) if machines else {},
                      detail=f"{len(rids)} recipes, all removed" + (": " + ", ".join(machines[:4]) if machines else ""))
    return out


# ---- mobs -----------------------------------------------------------------------------------------------------------

MOB_JOB = re.compile(r"\b(boss|tam(e|ed|ing)|mount|rid(e|den|ing)|pets?|companion|breed|husbandry|bucket|catch|"
                     r"collect|terrarium|milk|shear|trade[sr]?|merchant|ecology|pollinat\w*|guard|worker|familiar|"
                     r"summon\w*|quest|lore|farm\w*|livestock|wandering|baker|villager|vendor|hunt\w*|bait|egg|feather|wool|hide|leather|meat)\b", re.I)


def mob_jobs(c, e, row):
    """The jobs a mob has: drop, boss, bestiary, tame, system (a data file), ledger, verb."""
    jobs, refs = {}, c.refs.get(e, set())
    if verb_of(row):
        jobs["verb"] = verb_of(row)
    if any(k.endswith("/exile/bestiary") for k in refs):
        jobs["bestiary"] = ""
    if any("boss" in k for k in refs) or any(e in c.w.tags.get(t, ()) for t in c.w.tags if "boss" in t and "entity_type/" in t):
        jobs["boss"] = ""
    strong = sorted(k for k in refs if not re.search(r"/exile/(bestiary|taxonomy)|biome_modifier|/exile/mob_levels", k))
    if strong:
        jobs["system"] = ", ".join(strong[:2])
    ns, name = e.split(":", 1)
    if {f"{ns}:{name}_bucket", f"{ns}:bucket_of_{name}", f"{ns}:{name}_net", f"{ns}:caught_{name}"} & c.w.items:
        jobs["tame"] = "bucket"
    text = " ".join([name.replace("_", " ")] + [row.get(k, "") for k in ("name", "gate", "notes", "replaced_by")])
    m = MOB_JOB.search(text)
    if m:
        jobs["ledger"] = m.group(0).lower()
    return jobs


NOT_MOB = re.compile(r"(arrow|bolt|ball|beam|cloud|gas$|burst|thrown|falling|boat|cart$|^sit$|seat|trap$|flask|bullet|"
                     r"shell|missile|projectile|spell|cyclone|wave$|potion|effect|orb$|_item$|_part$|_body$|_tail$|"
                     r"corpse|stand$|target$|epicenter|delayed|bubble|cushion|marker|display|vortex|blast|spike|"
                     r"fireball|breath|pool$|rain|thorn|shard|grenade|bomb|mine$|totem|lightning|portal|beam|hook$|"
                     r"_head$|swarm|(^|_)spit($|_)|web$|net$|smoke|explosion|flame|laser|rocket|drone_|wisp|ghost$|"
                     # a damage dummy, and two stale lang keys with no registered entity (#1238)
                     r"dps_generator|^potato_entity$|^space_moss_bug$)")
SUMMON = re.compile(r"(servant|minion|summon|familiar|bound_|loyal_|ally|companion|clone|doppelganger|resident)")


SPAWN_REMOVED = re.compile(r"spawn removed", re.I)


def in_world(row):
    """A mob row that is live and still spawns: a gate saying "spawn removed" marks a duplicate animal whose spawns are
    gone and whose bestiary page is kept for eggs and kin (fauna.csv), so it needs no drop or job (#1545)."""
    return live(row) and not SPAWN_REMOVED.search((row or {}).get("gate", ""))


# A mob needs a drop or a job in the world (Ian, 30 Nov 2026, #1192): a boss, a mount, worker, trader or pollinator,
# a summon, a bucket, a system that names it, or a `verb:`. A bestiary page alone is not a job.
NOT_A_JOB = {"bestiary"}


# Drops a global loot modifier (code, so no loot table shows it) gives every member of one of our entity tags:
# tag -> item. Pelts (#1236): hunt/pelt/PeltModifier drops exile_core:pelt from #exile_core:pelted.
TAG_DROPS = {"exile_core:pelted": "exile_core:pelt"}


def tag_drops():
    """Entity id -> the items TAG_DROPS gives it, read from our mods' entity_type tags."""
    out, root = defaultdict(set), os.path.join(os.path.dirname(os.path.abspath(__file__)), "../..")
    for tag, item in TAG_DROPS.items():
        ns, path = tag.split(":", 1)
        for f in glob.glob(os.path.join(root, f"mods/*/src/main/resources/data/{ns}/tags/entity_type/{path}.json")):
            for v in json.load(open(f)).get("values", []):
                out[v if isinstance(v, str) else v.get("id", "")].add(item)
    return out


def mobs(c):
    """Live mobs with no useful drop and no job but a bestiary page (see NOT_A_JOB)."""
    led = Prefixed(c.rows, "mob:")
    by_tag = tag_drops()
    ents = (c.w.idx or {}).get("entities", set())
    spawn_in = defaultdict(set)
    for sid, j in c.structures.items():
        for m in set(re.findall(r'"type":\s*"([a-z0-9_.-]+:[a-z0-9_/.-]+)"', json.dumps(j.get("spawn_overrides", {})))):
            spawn_in[m].add(sid)
    for pid, strings in c.pieces.items():
        for m in strings & ents:
            spawn_in[m].add(pid)
    out = {}
    for e in sorted(ents):
        ns, name = e.split(":", 1)
        table = f"{ns}:entities/{name}"
        exact = e in led.exact
        is_mob = (f"{e}_spawn_egg" in c.w.items or table in c.tables or exact
                  or any(k.endswith("/exile/bestiary") for k in c.refs.get(e, ())))
        row = led.row(e)
        if not is_mob or not in_world(row) or NOT_MOB.search(name) or SUMMON.search(name):
            continue
        drops = c.table_items(table) | {i for t in c.tables if t.startswith(table + "/") for i in c.table_items(t)} | by_tag.get(e, set())
        useful = sorted(i for i in drops if c.useful(i))
        jobs = mob_jobs(c, e, row)
        if useful or jobs.keys() - NOT_A_JOB:
            continue
        spawns = ("biome" if any("biome_modifier" in k for k in c.refs.get(e, ())) else "") or \
                 ("structure" if spawn_in.get(e) else "")
        detail = ", ".join(f"`{d}`" for d in sorted(drops)[:4]) or "drops nothing"
        if jobs:
            detail += "; has " + ", ".join(f"{k} ({v})" if v else k for k, v in sorted(jobs.items()))
        out[e] = dict(id=e, why="hollow-drops" if drops else "no-job", row=row, spawns=spawns or "-", detail=detail)
    return out


# ---- structures -----------------------------------------------------------------------------------------------------

STRUCT_JOB = re.compile(r"\b(boss|lore|gate[sd]?|key|portal|trader|village|quest|home|town|archaeolog\w*|vault|"
                        r"dungeon|arena|lair|shrine|altar|camp|merchant|spawner|loot|landmark)\b", re.I)


CONTAINER = re.compile(r":(\w*chest|barrel|\w*shulker_box|decorated_pot|dispenser|dropper|hopper|suspicious_\w+|"
                       r"(trial_)?spawner|vault|lectern|chiseled_bookshelf)$")


def reach(c, sid, j):
    """The structure's pieces: its jigsaw pools followed through the pieces' jigsaw blocks, else pieces named after it.
    A piece in c.unread counts (it exists) but can't be followed or looked into."""
    return walk_pools(c, sid, j)[0]


LOOT_TABLE = re.compile(r'"loot_table":\s*"#?([a-z0-9_.-]+:[a-z0-9_/.-]+)"')


def processor_loot(c, pools):
    """Loot tables the pools' processors append to the blocks they place (a rule processor's `append_loot`, as vanilla's
    trail ruins fill suspicious sand): named inline on a pool element or in a processor list it names (#1545)."""
    out = set()
    for p in pools:
        text = json.dumps(c.pools.get(p, {}).get("elements", []))
        out |= set(LOOT_TABLE.findall(text))
        for x in set(world.ID.findall(text)) & c.processors.keys():
            out |= set(LOOT_TABLE.findall(json.dumps(c.processors[x])))
    return out


def walk_pools(c, sid, j):
    """(pieces, pools followed) for reach() and processor_loot()."""
    todo = [v for v in re.findall(r'"start_pool":\s*"([^"]+)"', json.dumps(j))]
    seen, pieces = set(), set()
    while todo:
        p = todo.pop()
        if p in seen:
            continue
        seen.add(p)
        if p in c.pools:
            for loc in world.ID.findall(json.dumps(c.pools[p].get("elements", []))):
                if (loc in c.pieces or loc in c.unread) and loc not in pieces:
                    pieces.add(loc)
                    todo += [x for x in c.pieces.get(loc, ()) if x in c.pools]
    if not pieces:
        ns, path = sid.split(":", 1)
        leaf = path.rsplit("/", 1)[-1]
        pieces = {p for p in set(c.pieces) | c.unread
                  if p.startswith(ns + ":") and len(leaf) >= 4 and leaf in p.split(":", 1)[1]}
    return pieces, seen


def structure_loot(c, sid, pieces, appended=()):
    """Loot tables the pieces name, those its processor lists append (`appended`), and chest-like tables whose path
    names this structure (same namespace)."""
    hits = {x for p in pieces for x in c.pieces.get(p, ()) if x in c.tables or re.search(r":(chests|archaeology)/", x)}
    hits |= set(appended)
    ns, path = sid.split(":", 1)
    names = {p for p in path.split("/") if p not in GENERIC and len(p) >= 4}
    for t in c.tables:
        tns, tpath = t.split(":", 1)
        if tns != ns or tpath.startswith(("blocks/", "entities/")) or \
                not re.search(r"chest|archaeolog|structure|barrel|vault|reward", tpath):
            continue
        leaf = tpath.rsplit("/", 1)[-1]
        if any(n in tpath for n in names) or (len(leaf) >= 5 and leaf not in GENERIC and any(leaf in n for n in names)):
            hits.add(t)
    return sorted(hits)


def structures(c):
    """Live structures whose loot went hollow ("hollow-loot"), or with no job the data shows ("scenery", "unseen")."""
    led, mob_led = Prefixed(c.rows, "structure:"), Prefixed(c.rows, "mob:")
    ents = (c.w.idx or {}).get("entities", set())
    mapped = {s for t, v in c.w.tags.items() if "worldgen/structure/" in t and re.search(r"located|map|compass|explor", t)
              for s in v}
    out = {}
    for sid, j in sorted(c.structures.items()):
        row = led.row(sid)
        if not live(row) or verb_of(row):
            continue
        pieces, pools = walk_pools(c, sid, j)
        tables = structure_loot(c, sid, pieces, processor_loot(c, pools))
        known = [t for t in tables if t in c.tables]
        loot = set().union(*(c.table_items(t) for t in known)) if known else set()
        if any(c.useful(i) for i in loot) or len(known) < len(tables):  # a table we can't read: assume it holds loot
            continue
        mobs_in = set(re.findall(r'"type":\s*"([a-z0-9_.-]+:[a-z0-9_/.-]+)"', json.dumps(j.get("spawn_overrides", {}))))
        mobs_in |= {x for p in pieces for x in c.pieces.get(p, set()) & ents}
        spawns = sorted(m for m in mobs_in if in_world(mob_led.row(m)))
        refs = sorted(k for k in c.refs.get(sid, ()) if "/exile/" in k)
        # a mod-wide glob row ("chests use vanilla loot") says nothing about one log pile: only its own row counts
        text = " ".join(row.get(k, "") for k in ("name", "gate", "notes", "replaced_by")) if sid in led.exact else ""
        if known:
            out[sid] = dict(id=sid, why="hollow-loot", row=row, detail=", ".join(f"`{t}`" for t in known[:3]))
        elif not (spawns or refs or sid in mapped or STRUCT_JOB.search(text + " " + sid)):
            blind = pieces & c.unread
            if not pieces:  # the structure is built in code, so its chests and spawners are out of the audit's sight
                pool = re.search(r'"start_pool":\s*"([^"]+)"', json.dumps(j))
                detail = f"built in code ({j.get('type', '?')}): contents not visible" if not pool else \
                    f"jigsaw from `{pool.group(1)}`: " + ("its pieces are not in the index" if pool.group(1) in c.pools
                                                          else "the pool is not in the index")
            elif blind:
                detail = f"{len(blind)} of {len(pieces)} pieces not read (in the index, in no jar read)"
            else:
                # a container with no loot table is empty or hand-stocked: scenery, but named so it can be checked
                boxes = sorted({x for p in pieces for x in c.pieces[p] if CONTAINER.search(x)})
                detail = f"{len(pieces)} pieces, no chest loot, spawner, map or data job" + \
                    (f"; holds {', '.join(boxes[:4])} with no loot table" if boxes else "")
            out[sid] = dict(id=sid, why="unseen" if blind or not pieces else "scenery", row=row, detail=detail)
    return out
