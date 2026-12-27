"""What the pack knows an id to be: its act and change from the progression ledger, or that one of our mods
registers it (its en_us.json names it). Used by check_ids.py; any other checker that names ids can use it.

    known = Ids.load()
    known.look("item", "minecraft:echo_shard")   # -> Row(act=6, change="keep", where="vanilla.csv:...") or None
    known.look("mob", "minecraft:warden")
"""
from functools import lru_cache
import fnmatch
import glob
import json
import os
import sys
from dataclasses import dataclass

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
sys.path.insert(0, os.path.join(ROOT, "tools", "progression"))
from build import read_rows  # noqa: E402  (the ledger's one reader)

# Ledger item-column prefixes per kind of id; a bare id is an item or block.
PREFIX = {"item": "", "mob": "mob:", "dimension": "dimension:", "structure": "structure:"}
LANG = {"item": ("item", "block"), "mob": ("entity",)}
VANILLA_DIMENSIONS = {"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"}
# Other mods' blocks known to have no item (their jars are not read here): a cauldron's filled states and the like.
# As an icon each loads its node with no display (the blood cauldron did, GameTest runs of 2026-12-14).
FOREIGN_BLOCK_ONLY = {"irons_spellbooks:blood_cauldron"}


@lru_cache(maxsize=1)
def own_modules():
    """Our mods' ids to their module folders (mods/*/gradle.properties `mod_id`)."""
    out = {}
    for p in glob.glob(f"{ROOT}/mods/*/gradle.properties"):
        for line in open(p, encoding="utf-8"):
            key, _, value = line.partition("=")
            if key.strip() == "mod_id":
                out[value.strip()] = os.path.dirname(p)
    return out


@lru_cache(maxsize=None)
def asset_dirs(ns):
    """Discover module asset roots once per checker process, not once per criterion."""
    module = own_modules().get(ns)
    if module is None:
        return ()
    return tuple(d for d in glob.glob(f"{module}/**/src/*/*/assets/{ns}", recursive=True) if "/build/" not in d)


@dataclass(frozen=True)
class Row:
    act: int | None   # None: our mod registers it but no ledger row places it
    change: str
    where: str


class Ids:
    def __init__(self, rows, ours):
        self.exact, self.globs = {}, []
        self.blocks = {r["item"] for r in rows if r.get("kind") == "block"}
        for r in rows:
            row = Row(int(r["act"]) if r["act"].isdigit() else None, r["change"], f'{r["_family"]}.csv:{r["_line"]}')
            (self.globs.append((r["item"], row)) if "*" in r["item"] else self.exact.setdefault(r["item"], row))
        self.globs.sort(key=lambda g: -len(g[0].replace("*", "")))  # most specific pattern first
        self.ours = ours

    @classmethod
    def load(cls):
        rows, _ = read_rows()
        ours = {k: set() for k in LANG}
        for p in glob.glob(f"{ROOT}/mods/*/src/main/resources/assets/*/lang/en_us.json"):
            for key in json.load(open(p)):
                parts = key.split(".")
                for kind, heads in LANG.items():
                    if len(parts) == 3 and parts[0] in heads:
                        ours[kind].add(f"{parts[1]}:{parts[2]}")
        return cls(rows, ours)

    def block_only(self, ident):
        """True for a block from a mod whose assets live in this repo (the ledger names it, or it has a blockstate) that
        has no item model: it has no item, so it can't be an icon or held (NeoForge loads an advancement with such an
        icon with no display)."""
        if ":" not in ident:
            return False
        ns, path = ident.split(":", 1)
        module = own_modules().get(ns)
        if module is None:
            return ident in FOREIGN_BLOCK_ONLY   # another mod's block: its item model is in its jar, unless listed
        dirs = asset_dirs(ns)
        if ident not in self.blocks and not any(os.path.exists(f"{d}/blockstates/{path}.json") for d in dirs):
            return False
        return not any(os.path.exists(f"{d}/models/item/{path}.json") or os.path.exists(f"{d}/items/{path}.json")
                       for d in dirs)

    def no_item(self, ident):
        """True for an id in one of our mods' namespaces that has no item model in this repo: a formed machine's id
        (exile/multiblocks/<name>.json), a block with no item, or a name nothing registers. As an icon it loads the
        node with no display (four formed machines did, found by the first GameTest run, 2026-12-14)."""
        if ":" not in ident or self.tree_seed(ident):
            return False
        ns, path = ident.split(":", 1)
        module = own_modules().get(ns)
        if module is None:
            return False
        dirs = asset_dirs(ns)
        return not any(os.path.exists(f"{d}/models/item/{path}.json") or os.path.exists(f"{d}/items/{path}.json")
                       for d in dirs)

    @staticmethod
    def tree_seed(ident):
        """True for a seed a Dynamic Trees species of ours registers (trees/<ns>/species/<name>.json makes <ns>:<name>_seed):
        it exists only when Dynamic Trees is loaded, though it carries our namespace."""
        ns, _, path = ident.partition(":")
        module = own_modules().get(ns)
        if module is None or not path.endswith("_seed"):
            return False
        return bool(glob.glob(f"{module}/src/*/resources/trees/{ns}/species/{path[:-5]}.json"))

    def look(self, kind, ident):
        """The ledger row for an id (exact, then the most specific glob), a bare Row if only our lang names it."""
        key = PREFIX.get(kind, "") + ident
        if key in self.exact:
            return self.exact[key]
        for pattern, row in self.globs:
            if fnmatch.fnmatchcase(key, pattern):
                return row
        if ident in self.ours.get(kind, ()) or (kind == "dimension" and ident in VANILLA_DIMENSIONS):
            return Row(None, "keep", "lang")
        return None

    def any_match(self, kind, pattern):
        """For a glob in a step: does a known exact id fit it, or does a ledger glob cover it?"""
        prefix = PREFIX.get(kind, "")
        pool = [k[len(prefix):] for k in self.exact if k.startswith(prefix)] + sorted(self.ours.get(kind, ()))
        if any(fnmatch.fnmatchcase(i, pattern) for i in pool):
            return True
        sample = prefix + pattern.replace("*", "x")  # one id the step's glob would accept
        return any(fnmatch.fnmatchcase(sample, g) for g, _ in self.globs)
