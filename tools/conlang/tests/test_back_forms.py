"""English forms on the way back (#2195): python3 tools/conlang/tests/test_back_forms.py

The speller puts a lone owner in front ("the hall of the prince" -> "the prince's hall", "the kings' halls"), an owner's
owner goes in front of its own noun ("the hall of the north's king"), and an adjective nobody has read keeps its degree
("more <kurhol>")."""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "back"))
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from english_out import Out, possessives, render, spell, word  # noqa: E402

NOUN, OWNER, OTHER = (True, False), (True, True), (False, False)


def say(*ws: tuple[Out, tuple[bool, bool]]) -> str:
    return render([x for o in possessives([(o, *k) for o, k in ws]) for x in spell(o)])


def main() -> int:
    cases = {
        "The prince's hall was old.": say((Out("hall", art=True), NOUN), (Out("prince", prep="of", art=True), OWNER),
                                          (Out("be", "past"), OTHER), (Out("old"), OTHER), (Out("."), OTHER)),
        "The kings' halls were old.": say((Out("hall", "pl", art=True), NOUN),
                                          (Out("king", "pl", prep="of", art=True), OWNER),
                                          (Out("be", "past", "pl"), OTHER), (Out("old"), OTHER), (Out("."), OTHER)),
        "The children's great hall.": say((Out("great", art=True), OTHER), (Out("hall"), NOUN),
                                          (Out("child", "pl", prep="of", art=True), OWNER), (Out("."), OTHER)),
        "In Einhar's hall.": say((Out("hall", prep="in", art=True), NOUN), (Out("Einhar", prep="of"), OWNER),
                                 (Out("."), OTHER)),
        "The hall of the north's king.": say((Out("hall", art=True), NOUN),
                                                  (Out("king", prep="of", art=True), OWNER),
                                                  (Out("north", prep="of", art=True), OWNER), (Out("."), OTHER)),
        "A hall of a king.": say((Out("hall", indef=True), NOUN), (Out("king", prep="of", indef=True), OWNER),
                                 (Out("."), OTHER)),
        "more <kurhol>": word("<kurhol>", "cmp"),
        "most <kurhol>": word("<kurhol>", "sup"),
        "mightier": word("mighty", "cmp"),
    }
    bad = [f"{got!r}, want {want!r}" for want, got in cases.items() if got != want]
    print(f"{len(cases) - len(bad)}/{len(cases)} back forms", *bad, sep="\n  ")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
