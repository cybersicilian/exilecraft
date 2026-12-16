#!/usr/bin/env python3
"""Process audit: is every diegetic process whole?

Reads the process registry (mods/*/src/main/resources/assets/*/exile_processes/*.json, docs/process-registry.md) and checks
each process against the code and data:

  skill    the skill it trains has a skill file (data/*/exile/skills)
  blocks   every block id it names is registered (a blockstate file, or another mod's id taken on trust)
  card     its how-to card exists: a hint whose text key matches, with English for it
  steps    its name, goal and every step have English (exile_core.process.<id>, .goal, .step.<n>)
  icons    its icons list names one icon per step (a length that differs from steps is a fault; none is a gap)
  kit      the diegetics kit it names exists (tools/diegetics/pack)
  tests    every GameTest it names exists in some mod
  feeds    every process it feeds is in the registry
  block    the card its own block stands on first look shows its steps: every look or place card whose match names
           one of its blocks by id is its hint or in its "cards" (another process may own it)
  lit      each step its block can say is next lights one of its steps (a gap when the map is missing)
  hub      it names its command centre (tools/diegetics/hubs.json, docs/process-command-centers.md), or says
           why it stands alone; each hub's Cooking for Blockheads checks are tabled

Writes docs/process-audit.md (the matrix) and docs/process-checklist.md (what to do in game, kit by kit, and what
you should see). Exit code 1 when a process has a hard fault (unknown block of ours, missing words, unknown kit,
test or feed); a missing card or test is a gap, reported but not a fault.

    python3 tools/diegetics/audit.py            # write both docs, print the summary
    python3 tools/diegetics/audit.py --check    # print only; exit 1 on a fault
"""
from __future__ import annotations

import fnmatch
import json
import pathlib
import re
import sys
from dataclasses import dataclass, field

ROOT = pathlib.Path(__file__).resolve().parents[2]
OURS = ("exile_core", "exile_tinkers", "exile_commons", "exile_legends", "exile_genomics", "exile_wilderness",
        "exile_command", "exile_frontier", "exile_compat")
KITS = ROOT / "tools/diegetics/pack/data/diegetics/function"
HUBS = ROOT / "tools/diegetics/hubs.json"
CHECKS = ("manual", "pick", "moves", "timing", "stages")
ACT_NAMES = {0: "Act 0", 1: "Act 1", 2: "Act 2", 3: "Act 3", 9: "Act 9"}


@dataclass
class Process:
    id: str
    family: str
    act: int
    skill: str
    blocks: list[str]
    hint: str | None
    kit: str | None
    feeds: list[str]
    steps: int
    tests: list[str]
    hub: str | None = None
    standalone: str | None = None
    icons: list[str] | None = None
    cards: list[str] = field(default_factory=list)
    lit: dict[str, int] | None = None
    faults: list[str] = field(default_factory=list)
    gaps: list[str] = field(default_factory=list)
    marks: dict[str, str] = field(default_factory=dict)


def load_registry() -> list[Process]:
    out = []
    for f in sorted(ROOT.glob("mods/*/src/main/resources/assets/*/exile_processes/*.json")):
        doc = json.loads(f.read_text())
        for pid, e in doc["processes"].items():
            out.append(Process(pid, doc["family"], e["act"], e.get("skill", ""), e.get("blocks", []), e.get("hint"),
                               e.get("kit"), e.get("feeds", []), e["steps"], e.get("tests", []), e.get("hub"),
                               e.get("standalone"), e.get("icons"), e.get("cards", []), e.get("lit")))
    return out


def load_hubs() -> dict[str, dict]:
    return json.loads(HUBS.read_text())["hubs"] if HUBS.exists() else {}


def hub_short(h: dict) -> str:
    """A hub's checks in one cell: the ones it fails or half meets, or 'meets the bar'."""
    short = [f"{c} {h['checks'][c]}" for c in CHECKS if h["checks"].get(c) in ("no", "part")]
    return ", ".join(short) or "meets the bar"


def load_lang() -> dict[str, str]:
    lang: dict[str, str] = {}
    for f in ROOT.glob("mods/*/src/main/resources/assets/*/lang/en_us.json"):
        lang.update(json.loads(f.read_text()))
    return lang


def load_blocks() -> set[str]:
    ids = set()
    for d in ROOT.glob("mods/*/src/main/resources/assets/*/blockstates"):
        ns = d.parent.name
        ids.update(f"{ns}:{p.stem}" for p in d.glob("*.json"))
    return ids


def load_hint_texts() -> set[str]:
    texts = set()
    for f in ROOT.glob("mods/*/src/main/resources/data/*/exile/hints/*.json"):
        for v in json.loads(f.read_text()).values():
            if isinstance(v, dict) and "text" in v:
                texts.add(v["text"])
    return texts


def load_block_cards() -> list[tuple[str, list[str]]]:
    """Every card a block stands on first look or when placed: its text key and the block ids or globs it matches."""
    out = []
    for f in ROOT.glob("mods/*/src/main/resources/data/*/exile/hints/*.json"):
        for v in json.loads(f.read_text()).values():
            if isinstance(v, dict) and v.get("trigger") in ("look", "place") and v.get("tooltip"):
                out.append((v["text"], [m for m in v["match"].split("|") if m != "*" and not m.startswith(("#", "formed:", "place:"))]))
    return out


def plain_cards(procs: list[Process]) -> dict[str, list[str]]:
    """Process id to the cards its own blocks stand that no process owns, so they show a paragraph and light no step."""
    owned = {t for p in procs for t in [p.hint, *p.cards]}
    out: dict[str, list[str]] = {}
    for text, matches in load_block_cards():
        if text in owned:
            continue
        for p in procs:
            if any(fnmatch.fnmatch(m, b) or fnmatch.fnmatch(b, m) for b in p.blocks for m in matches):
                out.setdefault(p.id, []).append(text)
    return out


def load_tests() -> set[str]:
    return {p.stem for p in ROOT.glob("mods/*/src/**/*GameTest*.java")}


def load_skills() -> set[str]:
    return {p.stem for p in ROOT.glob("mods/*/src/main/resources/data/*/exile/skills/*.json")}


def block_ok(pattern: str, blocks: set[str]) -> bool:
    if pattern.startswith("#"):
        return True   # a tag: resolved in game
    ns = pattern.split(":", 1)[0]
    if "*" in pattern:
        return any(fnmatch.fnmatch(b, pattern) for b in blocks) or ns not in OURS
    return pattern in blocks or ns not in OURS


def audit(procs: list[Process]) -> None:
    lang, blocks, hints, tests, skills = load_lang(), load_blocks(), load_hint_texts(), load_tests(), load_skills()
    hubs = load_hubs()
    kits = {p.stem for p in KITS.glob("*.mcfunction")} | {"process/" + p.stem for p in (KITS / "process").glob("*.mcfunction")}
    plain = plain_cards(procs)
    ids = {p.id for p in procs}
    for p in procs:
        if p.skill and p.skill not in skills: p.faults.append(f"unknown skill {p.skill}")
        bad = [b for b in p.blocks if not block_ok(b, blocks)]
        if bad: p.faults.append("unknown block " + ", ".join(bad))
        p.marks["blocks"] = "no" if bad else ("—" if not p.blocks else "yes")
        if not p.hint:
            p.gaps.append("no how-to card")
            p.marks["card"] = "—"
        elif p.hint not in hints or p.hint not in lang:
            p.faults.append(f"card {p.hint} has no hint or no English")
            p.marks["card"] = "no"
        else:
            p.marks["card"] = "yes"
        if p.id in plain: p.faults.append("its block's card lists no steps: " + ", ".join(plain[p.id]) + ' (add it to "cards")')
        lost = [k for k in p.cards if k not in hints or k not in lang]
        if lost: p.faults.append("unknown card " + ", ".join(lost))
        beyond = [k for k, n in (p.lit or {}).items() if not 1 <= n <= p.steps]
        if beyond: p.faults.append("lit past its steps: " + ", ".join(beyond))
        if p.blocks and not p.lit: p.gaps.append("lights no step")
        key = "exile_core.process." + p.id
        missing = [k for k in [key, key + ".goal"] + [f"{key}.step.{i}" for i in range(1, p.steps + 1)] if k not in lang]
        if missing: p.faults.append("no English for " + ", ".join(missing))
        p.marks["steps"] = "no" if missing else str(p.steps)
        if p.icons is None:
            p.gaps.append("no step icons")
        elif len(p.icons) != p.steps:
            p.faults.append(f"{len(p.icons)} icons for {p.steps} steps")
        if p.kit and p.kit not in kits: p.faults.append(f"unknown kit {p.kit}")
        p.marks["kit"] = p.kit or "—"
        if not p.kit: p.gaps.append("no test kit")
        unknown = [t for t in p.tests if t not in tests]
        if unknown: p.faults.append("unknown GameTest " + ", ".join(unknown))
        if not p.tests: p.gaps.append("no GameTest")
        p.marks["tests"] = str(len(p.tests) - len(unknown)) if p.tests else "—"
        loose = [f for f in p.feeds if f not in ids]
        if loose: p.faults.append("feeds unknown " + ", ".join(loose))
        if not p.hub:
            p.gaps.append("no command centre named")
            p.marks["hub"] = "—"
        elif p.hub == "none":
            if not p.standalone: p.faults.append("hub none without a standalone reason")
            p.marks["hub"] = "stands alone"
        elif p.hub not in hubs:
            p.faults.append(f"unknown hub {p.hub}")
            p.marks["hub"] = "no"
        else:
            h = hubs[p.hub]
            p.marks["hub"] = p.hub + (f" (#{h['issue']})" if h.get("issue") else "")
            if hub_short(h) != "meets the bar": p.gaps.append("hub short: " + hub_short(h))


def matrix(procs: list[Process]) -> str:
    rows = ["# Process audit", "",
            "Generated by `python3 tools/diegetics/audit.py` from the process registry (docs/process-registry.md). Do not edit "
            "by hand: change the registry or the code and run it again.", "",
            f"{len(procs)} processes; {sum(1 for p in procs if p.faults)} with faults; "
            f"{sum(1 for p in procs if p.marks['card'] == '—')} without a how-to card; "
            f"{sum(1 for p in procs if not p.tests)} without a GameTest; "
            f"{sum(1 for p in procs if not p.kit)} without a test kit.", "",
            "| Process | Family | Act | Skill | Blocks | Card | Steps | Kit | GameTests | Hub | Faults and gaps |",
            "|---|---|---|---|---|---|---|---|---|---|---|"]
    for p in procs:
        notes = "; ".join(["**" + f + "**" for f in p.faults] + p.gaps)
        rows.append(f"| {p.id} | {p.family} | {p.act} | {p.skill or '—'} | {p.marks['blocks']} | {p.marks['card']} | "
                    f"{p.marks['steps']} | {p.marks['kit']} | {p.marks['tests']} | {p.marks['hub']} | {notes} |")
    hubs = load_hubs()
    if hubs:
        rows += ["", "## Command centres", "",
                 "Each hub against the Cooking for Blockheads bar (docs/process-command-centers.md): manual, pick, "
                 "moves, timing, stages. From `tools/diegetics/hubs.json`.", "",
                 "| Hub | Host | Act | Status | " + " | ".join(c.capitalize() for c in CHECKS) + " | Processes | Issue |",
                 "|---|---|---|---|" + "---|" * len(CHECKS) + "---|---|"]
        for hid, h in hubs.items():
            served = ", ".join(p.id for p in procs if p.hub == hid)
            issue = f"#{h['issue']}" if h.get("issue") else "—"
            rows.append(f"| {hid} | {h['host']} | {h['act']} | {h['status']} | " +
                        " | ".join(h["checks"].get(c, "?") for c in CHECKS) + f" | {served} | {issue} |")
    return "\n".join(rows) + "\n"


def checklist(procs: list[Process], lang: dict[str, str]) -> str:
    out = ["# Process playtest checklist", "",
           "Generated by `python3 tools/diegetics/audit.py` from the process registry. For each kit: run "
           "`/function diegetics:<kit>` (or `/function diegetics:help` and click), then work each process by its "
           "steps. Tick a step when the game did what it says; note anything else beside it. Every process should "
           "also: show its card the first time you look at its block (H stands it again), list its steps on that "
           "card, show its goal line on the block's tooltip, and be ticked met on the Ledger's Processes page.", ""]
    by_kit: dict[str, list[Process]] = {}
    for p in procs:
        by_kit.setdefault(p.kit or "(no kit: get the blocks by hand)", []).append(p)
    for kit in sorted(by_kit, key=lambda k: (k.startswith("("), k)):
        out += [f"## {kit}", ""]
        for p in by_kit[kit]:
            key = "exile_core.process." + p.id
            out.append(f"### {lang.get(key, p.id)}")
            out.append("")
            out.append(f"Goal: {lang.get(key + '.goal', '?')}")
            out.append("")
            for i in range(1, p.steps + 1):
                out.append(f"- [ ] {i}. {lang.get(f'{key}.step.{i}', '?')}")
            out.append("- [ ] Card stands on first look; steps listed; tooltip goal line; Ledger ticks it met")
            out.append("")
    return "\n".join(out)


def main() -> int:
    procs = load_registry()
    audit(procs)
    for p in procs:
        if p.faults: print(f"FAULT {p.id}: " + "; ".join(p.faults))
    gaps = {g: sum(1 for p in procs if g in p.gaps) for g in ("no how-to card", "no GameTest", "no test kit",
                                                             "no command centre named", "no step icons", "lights no step")}
    gaps["hub short of the bar"] = sum(1 for p in procs if any(g.startswith("hub short") for g in p.gaps))
    print(f"{len(procs)} processes; faults in {sum(1 for p in procs if p.faults)}; " +
          ", ".join(f"{n} {g}" for g, n in gaps.items()))
    if "--check" not in sys.argv:
        (ROOT / "docs/process-audit.md").write_text(matrix(procs))
        (ROOT / "docs/process-checklist.md").write_text(checklist(procs, load_lang()))
        print("wrote docs/process-audit.md and docs/process-checklist.md")
    return 1 if any(p.faults for p in procs) else 0


if __name__ == "__main__":
    sys.exit(main())
