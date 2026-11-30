"""Which loot tables belong to structure_loot.py (#726), shared by it and by the older per-family writers.

structure_loot.py is the one writer of structure chest, barrel, archaeology, pot and spawner loot: it grades each by
the ring or dimension it stands in. The family generators that used to write those tables at one act (Trek, Lost
Castle and Ribbits, Alex's Caves, Twilight Forest, the Aether, vanilla) now ask skip() first and leave them alone, so
rerunning one can't undo the grading. Their mob, block and gameplay tables are still theirs.
"""
import re

INJECT_RE = re.compile(r"(^|/)(inject|injected)(/|$)")
SKIPPED = []


def is_structure_table(path, tbl):
    """Chests, barrels, pots and brushable blocks: the containers a structure is built with."""
    typ = tbl.get("type", "") if isinstance(tbl, dict) else ""
    head = path.split("/", 1)[0]
    if INJECT_RE.search(path):  # a pool another mod adds to a vanilla table: a mob's or a block's isn't a structure's
        return re.search(r"(^|/)(entities|gameplay|blocks)(/|$)", path) is None
    return ("chest" in typ or "archaeology" in typ or head in ("chests", "chest", "archaeology", "archaelogy", "pots",
                                                               "barrels", "spawners", "spawner_projectile"))


def skip(table_id, tbl=None):
    """True (and remembered) when structure_loot.py owns this table: 'ns:path' or a bare path."""
    path = table_id.split(":", 1)[-1]
    if is_structure_table(path, tbl or {}):
        SKIPPED.append(table_id)
        return True
    return False


def report(who):
    """One line saying what a family writer left to structure_loot.py."""
    if SKIPPED:
        print(f"{who}: {len(SKIPPED)} structure tables left to tools/progression/structure_loot.py (#726)")
