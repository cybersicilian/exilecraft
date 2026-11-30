"""The pack's Acts, read from their one declaration: the Acts table in docs/progression/README.md (§ Acts).

Each Act has a number (0 to 10), a name and an Age that names its technology (Ian, 2026-11-30): "Act 4: Foundry
Keeper, the Steel Age". Tools that list Acts (the progression map, the wiki, the Compendium's diagrams, the ladder
report) read them here instead of restating them. In game the same names are lang keys `exile_core.act.<n>` and
`exile_core.act.<n>.age` (Exile Core's en_us.json); `python3 tools/progression/acts.py --check` fails when the Ages
there drift from this table.

    python3 tools/progression/acts.py            (print the Acts)
    python3 tools/progression/acts.py --check    (the lang file's Ages match the table)
"""
from __future__ import annotations

import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
README = ROOT / "docs" / "progression" / "README.md"
LANG = ROOT / "mods" / "exile-core" / "src" / "main" / "resources" / "assets" / "exile_core" / "lang" / "en_us.json"


@dataclass(frozen=True)
class Act:
    act: int
    name: str
    age: str
    row: dict[str, str]  # every column of the README row, by header

    @property
    def title(self) -> str:
        """The display form: "Act 4: Foundry Keeper, the Steel Age"."""
        return f"Act {self.act}: {self.name}, the {self.age}"

    @property
    def short_name(self) -> str:
        """The name without a parenthetical or a leading "The" on a long name, for tight labels ("Ender Dragon")."""
        n = re.sub(r"\s*\([^)]*\)", "", self.name).strip()
        return n[4:] if n.startswith("The ") and len(n.split()) > 2 else n


def _cells(line: str) -> list[str]:
    return [c.strip() for c in line.strip().strip("|").split("|")]


def acts(readme: Path = README) -> list[Act]:
    """The Acts table's rows, in order. Fails loudly when the table or its Age column is missing."""
    lines = readme.read_text(encoding="utf-8").splitlines()
    for i, line in enumerate(lines):
        if line.startswith("| Act | Name |"):
            head = _cells(line)
            if "Age" not in head:
                raise SystemExit(f"{readme}: the Acts table has no Age column")
            out = []
            for row in lines[i + 2:]:
                if not row.startswith("|"):
                    break
                r = dict(zip(head, _cells(row)))
                out.append(Act(int(r["Act"]), r["Name"], r["Age"], r))
            return out
    raise SystemExit(f"{readme}: no Acts table (a header starting '| Act | Name |')")


def check_lang(lang: Path = LANG) -> list[str]:
    keys = json.loads(lang.read_text(encoding="utf-8"))
    problems = []
    for a in acts():
        got = keys.get(f"exile_core.act.{a.act}.age")
        if got != a.age:
            problems.append(f"{lang.name}: exile_core.act.{a.act}.age is {got!r}, the Acts table says {a.age!r}")
    return problems


if __name__ == "__main__":
    if "--check" in sys.argv[1:]:
        p = check_lang()
        print("\n".join(p) or f"{len(acts())} Acts; lang Ages match")
        sys.exit(1 if p else 0)
    for a in acts():
        print(a.title)
