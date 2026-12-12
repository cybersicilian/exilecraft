#!/usr/bin/env python3
"""Audit: every block entity in our mods keeps its state on the item, or says why not.

Ian's rule (29 Nov 2026): a block that holds state or upgrades drops itself when broken, creative included, and
keeps that state on the item. Exile Core's KeepsState interface does that for any block entity implementing it
(see mods/exile-core/.../keep/KeptState.java). This check reads the Java sources and fails when a concrete block
entity class neither implements KeepsState (directly or through one of our own superclasses) nor carries
@KeepsState.Exempt("reason").

Run: python3 tools/pack-audit/keeps_state.py   (exit 1 lists the offenders)
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
# Mods that do not depend on Exile Core cannot use the annotation; their block entities are exempted here, with why.
EXEMPT = {
    "RampBlockEntity": "Exile Ramps has no Core dependency; its material already travels on the item through its own "
                       "data components, and the unit is where the ramp was placed",
    "FishDisplayBlockEntity": "the Tide fork (a third-party mod) has no Core dependency; the displayed fish drops",
    # Manifold, Satiscraftory and Monster Expansion (forks and a port, #1701) have no Core dependency either.
    "BeltBlockEntity": "Manifold: a belt segment is a piece of its lane; the items ride the lane, and demolishing it "
                       "refunds its share of what the lane cost",
    "GridInterfaceBlockEntity": "Manifold: its FE store belongs to the factory network (adapter.ForeignLines), not "
                                "the block, so nothing on it travels",
    "MultiblockFillerBlockEntity": "Manifold: a multiblock's filler only points at its controller",
    "PowerPoleBlockEntity": "Satiscraftory: its cables are links to the poles around it, meaningless anywhere else",
    "ResourceNodeBlockEntity": "Satiscraftory: a node is a fixture of the spot; hidden and no longer generated (#1271)",
    # HBM NTM's port has no Core dependency either.
    "ColumnBlockEntity": "HBM NTM: an RBMK column is a piece of its formed reactor, as upstream "
                         "has it",
    "DisplayBlockEntity": "HBM NTM: a gauge or keypad only shows what it reads from the reactor; it keeps nothing",
    "NukeDevice": "HBM NTM: an armed or loaded device is a bomb in place; its core drops when broken, the countdown does not travel",
    "EntityMarkerBlockEntity": "Monster Expansion: an unbreakable worldgen marker that becomes its monster; hidden",
}
CLASS = re.compile(r"^(?:@\S+\s+)*public\s+(abstract\s+)?(?:final\s+)?class\s+(\w+)\s+extends\s+(\w+)(?:<[^>]*>)?"
                   r"(?:\s+implements\s+([^{]+))?\s*\{", re.M)


def scan(root=ROOT):
    classes = {}
    for path in (root / "mods").glob("*/src/main/java/**/*.java"):
        if ".claude" in path.relative_to(root).parts:   # the repo's own path may sit in an agent worktree
            continue
        text = path.read_text(encoding="utf-8")
        for m in CLASS.finditer(text):
            abstract, name, parent, impl = m.groups()
            classes[name] = {
                "path": path.relative_to(root),
                "abstract": bool(abstract),
                "parent": parent,
                "keeps": bool(impl and re.search(r"\bKeepsState\b", impl)),
                "exempt": name in EXEMPT or "@KeepsState.Exempt(" in text[max(0, m.start() - 400):m.start()],
            }
    return classes


def is_block_entity(name, classes, seen=()):
    c = classes.get(name)
    if c is None:
        return name == "BlockEntity"
    if name in seen:
        return False
    return c["parent"] == "BlockEntity" or is_block_entity(c["parent"], classes, seen + (name,))


def keeps(name, classes):
    c = classes.get(name)
    while c is not None:
        if c["keeps"] or c["exempt"]:
            return True
        c = classes.get(c["parent"])
    return False


def offenders(classes):
    return sorted(str(c["path"]) for n, c in classes.items()
                  if not c["abstract"] and is_block_entity(n, classes) and not keeps(n, classes))


def main():
    classes = scan()
    bad = offenders(classes)
    total = sum(1 for n, c in classes.items() if not c["abstract"] and is_block_entity(n, classes))
    if bad:
        print(f"{len(bad)} of {total} block entities neither implement KeepsState nor say why (@KeepsState.Exempt):")
        for p in bad:
            print("  " + p)
        return 1
    print(f"All {total} block entities keep their state on the item or are exempt with a reason.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
