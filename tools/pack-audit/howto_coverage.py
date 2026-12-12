#!/usr/bin/env python3
"""Audit: every block of ours that is worked by hand has a how-to card (docs/feedback.md § "How a process is taught").

A block class that overrides `useWithoutItem` or `useItemOn` is worked by hand. Its registered id should be matched by
some hint in `exile/hints/*.json` (any trigger: `look`, `place`, a mod's own), or the H key has nothing to stand by it
and a new player has nothing to read. Blocks that need no card (a door that only opens, a plain container) go in
`EXEMPT` with their reason.

Only hints with `"tooltip": true` count. Hint `match` is `|`-separated: an id, `ns:*glob*`, `*`, or `#tag` (tags are not resolved here, so a tag match counts
only when the block is named in that tag's JSON in our sources).

Run: python3 tools/pack-audit/howto_coverage.py          (lists the gaps, exit 1 on any)
     python3 tools/pack-audit/howto_coverage.py --report (also lists covered blocks and classes it could not map)
"""
import fnmatch
import json
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]

USE = re.compile(r"\b(?:InteractionResult|ItemInteractionResult)\s+(?:useWithoutItem|useItemOn)\s*\(")
CLASS = re.compile(r"^(?:public\s+|final\s+|abstract\s+|sealed\s+)*class\s+(\w+)", re.M)
# `registerBlock("id", Foo::new` / `register("id", () -> new Foo(` / `register("id", p -> new Foo(`
REG = re.compile(r'register(?:Block)?\(\s*"([a-z0-9_/]+)"\s*,\s*(?:(\w+)::new|[^;]*?\bnew\s+(\w+)\s*\()', re.S)
MODID = re.compile(r'^mod_id\s*=\s*([a-z0-9_]+)', re.M)

# Blocks that need no card, each with its reason. Keys are `modid:id`.
EXEMPT: dict[str, str] = {
    "exile_core:basket": "an empty hand opens it like a chest",
    "exile_core:hide_sack": "an empty hand opens it like a chest",
    "exile_core:weapon_rack": "works like an item frame: use a piece to hang it, an empty hand to take it",
    "exile_core:armour_rack": "works like an item frame: use a piece to hang it, an empty hand to take it",
    "exile_core:dart_trap": "a structure's trap: a wall stone to the hand (useWithoutItem passes); its tell is the click before it fires",
    "exile_wilderness:ram_trap": "a structure's trap standing in for a piston (#1878): worked by redstone; the hand only disarms it with a wrench",
    "exile_wilderness:hooked_ram_trap": "a structure's trap standing in for a sticky piston (#1878): worked by redstone; the hand only disarms it with a wrench",
    "exile_wilderness:spill_trap": "a structure's trap standing in for a dropper (#1878): worked by redstone; the hand only disarms it or takes its load",
    "exile_wilderness:conjuring_frame": "a structure's trap standing in for a crafter (#1878): worked by redstone; a wand dispels it",
    "exile_core:set_down_brews": "the bottles themselves, set down by sneak-using a brew; picking one up is the only use",
}


def mod_id(module: pathlib.Path) -> str | None:
    props = module / "gradle.properties"
    found = MODID.search(props.read_text()) if props.exists() else None
    return found.group(1) if found else None


def worked_classes(module: pathlib.Path) -> set[str]:
    """Names of the module's classes that are worked by hand."""
    out = set()
    for path in (module / "src/main/java").rglob("*.java"):
        text = path.read_text(errors="ignore")
        if USE.search(text) and (c := CLASS.search(text)):
            out.add(c.group(1))
    return out


def registrations(module: pathlib.Path) -> dict[str, set[str]]:
    """Class name -> registered ids in this module."""
    out: dict[str, set[str]] = {}
    for path in (module / "src/main/java").rglob("*.java"):
        for m in REG.finditer(path.read_text(errors="ignore")):
            out.setdefault(m.group(2) or m.group(3), set()).add(m.group(1))
    return out


def hint_patterns(root: pathlib.Path) -> list[str]:
    pats = []
    for path in root.glob("mods/*/src/main/resources/data/*/exile/hints/*.json"):
        data = json.loads(path.read_text())
        for hint in data.values() if isinstance(data, dict) else data:
            # Only a card counts (`"tooltip": true`): a Diary-only line stands nowhere and H has nothing to call back.
            # A bare `*` fires for anything (a first-steps line), so it is no card for one block.
            if isinstance(hint, dict) and hint.get("tooltip") and isinstance(hint.get("match"), str):
                pats += [p for p in hint["match"].split("|") if p not in ("*", "*:*")]
    return pats


def tag_members(root: pathlib.Path, tag: str) -> set[str]:
    ns, _, name = tag.lstrip("#").partition(":")
    members = set()
    for kind in ("block", "item", "blocks", "items"):
        for path in root.glob(f"mods/*/src/main/resources/data/{ns}/tags/{kind}/{name}.json"):
            for v in json.loads(path.read_text()).get("values", []):
                members.add(v if isinstance(v, str) else v.get("id", ""))
    return members


def covered(block: str, pats: list[str], root: pathlib.Path) -> bool:
    for p in pats:
        if p.startswith("#"):
            if block in tag_members(root, p):
                return True
        elif p == block or fnmatch.fnmatchcase(block, p):
            return True
    return False


def audit(root: pathlib.Path = ROOT) -> tuple[list[str], list[str], list[str]]:
    """(gaps, covered, unmapped classes)."""
    pats = hint_patterns(root)
    gaps, ok, unmapped = [], [], []
    for module in sorted((root / "mods").glob("exile-*")):
        mid = mod_id(module)
        if not mid or not (module / "src/main/java").exists():
            continue
        regs = registrations(module)
        for cls in sorted(worked_classes(module)):
            ids = regs.get(cls)
            if not ids:
                unmapped.append(f"{mid}: {cls}")
                continue
            for i in sorted(ids):
                block = f"{mid}:{i}"
                if block in EXEMPT:
                    continue
                (ok if covered(block, pats, root) else gaps).append(f"{block}  ({cls})")
    return gaps, ok, unmapped


def main(argv: list[str]) -> int:
    gaps, ok, unmapped = audit()
    if "--report" in argv:
        print(f"covered ({len(ok)}):", *ok, sep="\n  ")
        print(f"unmapped classes ({len(unmapped)}): registered in a loop or another module", *unmapped, sep="\n  ")
    print(f"no how-to card ({len(gaps)}):", *gaps, sep="\n  ")
    return 1 if gaps else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
