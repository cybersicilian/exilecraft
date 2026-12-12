"""The art queue: every piece of art the pack still owes, in drawing order (docs/systems/art.md).

    python3 tools/textures/art_queue.py           # write docs/art/queue.md
    python3 tools/textures/art_queue.py --check   # exit 1 if queue.md is stale or an art row or issue has no entry

docs/art/queue.json holds the entries by hand (wave, issues, pipeline, image calls, prompt, owner, status). This
script joins them with what asks for art elsewhere, so nothing is dropped:
- docs/progression/plan-100.csv rows whose Who starts with "Art", and the "Art pipeline" system's rows;
- the art lines of docs/systems/*.md (a table row or bullet that says art or sprite and names an issue);
- prompts staged in a draft folder with no drawing yet (<name>_prompt.txt without <name>_raw.png);
- tools/textures/missing_art.py's gaps that no staged sheet's cells list covers.
A row or issue that no entry claims (by issue number, or by a "match" phrase in the row's task) fails --check; an
issue that is not art work goes in the "ignore" map with the reason.
"""
from __future__ import annotations

import argparse
import csv
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
QUEUE = ROOT / "docs/art/queue.json"
OUT = ROOT / "docs/art/queue.md"
PLAN = ROOT / "docs/progression/plan-100.csv"
SYSTEMS = ROOT / "docs/systems"
DRAFT_DIRS = ("tools/textures/item_drafts", "tools/textures/block_drafts", "tools/skills/icons/whole_drafts/perks")
ISSUE = re.compile(r"#(\d{3,5})\b")
SEGMENT = re.compile(r";|\. |\), ")
ARTY = re.compile(r"\bart\b|\bsprites?\b|\bArt\b", re.I)
WAVES = {0: "Checks and calls (no drawing)", 1: "Item icon sheets", 2: "Block faces and texture sheets",
         3: "Formed models (cuboids on wave 2's sheets)", 4: "Creatures, skins and townsfolk",
         5: "Boss art, every skin layer 1024x1024 (#2725 ruled)", 6: "Large runs: parts library, scenes, music",
         9: "Not ours or already done"}
URL = "https://github.com/cybersicilian/exilecraft/issues/"

Entry = dict  # one queue.json entry: id, wave, issues, title, pipeline, draws, owner, status, optional match/prompts/cells/after (prompts and cells are lists of paths)


def plan_rows() -> list[dict[str, str]]:
    """Art rows; a task with an unquoted comma spills into extra fields, so Issue is the last field."""
    with PLAN.open() as f:
        rows = list(csv.reader(f))[1:]
    out = [{"Item": r[1], "Who": r[3], "Task": ",".join(r[4:-1]), "Issue": r[-1]} for r in rows if len(r) >= 6]
    return [r for r in out if r["Who"].startswith("Art") or r["Item"] == "Art pipeline"]


def claim(entries: list[Entry], issue: str, task: str) -> Entry | None:
    num = int(issue.lstrip("#")) if issue.strip().lstrip("#").isdigit() else None
    for e in entries:
        if num is not None and num in e["issues"]:
            return e
        if any(m.lower() in task.lower() for m in e.get("match", [])):
            return e
    return None


def system_issues() -> dict[int, list[str]]:
    """Issues named on an art line of a system doc, with the docs that name them."""
    found: dict[int, list[str]] = {}
    for doc in sorted(SYSTEMS.glob("*.md")):
        if doc.stem == "art":
            continue
        for line in doc.read_text().splitlines():
            text = line.replace("Resonant Art", "")
            if not ARTY.search(text) or not (text.startswith("|") or text.lstrip().startswith("-")):
                continue
            cell = text.split("|")[-2] if text.startswith("|") and text.count("|") >= 3 else text
            if not ARTY.search(cell):
                continue
            for part in SEGMENT.split(cell):  # only the clause that says art, not the row's other issues
                if ARTY.search(part):
                    for n in ISSUE.findall(part):
                        found.setdefault(int(n), []).append(doc.stem)
    return found


def staged() -> list[str]:
    out = []
    for d in DRAFT_DIRS:
        for p in sorted((ROOT / d).glob("*_prompt.txt")):
            name = p.name[: -len("_prompt.txt")]
            if not any((p.parent / f"{name}{tail}").exists() for tail in ("_raw.png", ".png")):
                out.append(f"{d}/{name}")
    return out


def gaps(entries: list[Entry]) -> list[str]:
    """missing_art.py's gaps that no entry's cells list will draw."""
    run = subprocess.run([sys.executable, str(ROOT / "tools/textures/missing_art.py")], cwd=ROOT,
                         capture_output=True, text=True)
    covered = {c[0] for e in entries for f in e.get("cells", []) for c in json.loads((ROOT / f).read_text())}
    out = []
    for line in run.stdout.splitlines():
        kind, _, rest = line.partition(": ")
        name = rest.split()[0] if rest else ""
        if kind == "no model":
            ns, item = name.split(":")
            name = f"{ns}:item/{item}"
        if name and name not in covered:
            out.append(line)
    return out


def issue_links(nums: list[int]) -> str:
    return ", ".join(f"[#{n}]({URL}{n})" for n in nums) or "-"


def render() -> tuple[str, list[str]]:
    data = json.loads(QUEUE.read_text())
    entries: list[Entry] = data["entries"]
    ignore = {int(k) for k in data["ignore"] if k.isdigit()}
    problems: list[str] = []
    rows_by: dict[str, list[str]] = {}
    for r in plan_rows():
        e = claim(entries, r["Issue"], r["Task"])
        if e is None:
            problems.append(f"plan-100 row has no queue entry: {r['Item']} / {r['Task']} {r['Issue']}")
        else:
            rows_by.setdefault(e["id"], []).append(r["Item"].split(" (")[0].split(",")[0])
    claimed = {n for e in entries for n in e["issues"]}
    docs_by: dict[str, list[str]] = {}
    for n, docs in sorted(system_issues().items()):
        if n in ignore:
            continue
        if n not in claimed:
            problems.append(f"#{n} is named on an art line of docs/systems/{', '.join(docs)}.md but has no queue entry")
            continue
        e = next(e for e in entries if n in e["issues"])
        docs_by.setdefault(e["id"], []).extend(d for d in docs if d not in docs_by.get(e["id"], []))
    ordered = sorted(entries, key=lambda e: e["wave"])
    total = sum(e["draws"] for e in entries if e["wave"] < 9)
    lines = [
        "# The art queue",
        "",
        "Generated by `tools/textures/art_queue.py` from `docs/art/queue.json`; edit the JSON, then rerun "
        "(`--check` in CI terms). Lane doc: [docs/systems/art.md](../systems/art.md). Style: "
        "[docs/sprite-style.md](../sprite-style.md).",
        "",
        "The drawing quota (Codex image_gen and PixelLab) resets **2026-12-15**. Nothing here is drawn before then. "
        f"Estimated image calls in waves 0-6: **{total}** (the artifact parts library alone is 357; spread it).",
        "",
        "## On 2026-12-15",
        "",
        "1. Draw the staged item sheets (Codex, command sandbox off): "
        "`tools/textures/item_drafts/draft.sh " + " ".join(dict.fromkeys(
            Path(p).name[: -len("_prompt.txt")] for e in ordered for p in e.get("prompts", [])
            if p.startswith("tools/textures/item_drafts/"))) + "`; the block sheets: `tools/textures/block_drafts/draft.sh " + " ".join(dict.fromkeys(
            Path(p).name[: -len("_prompt.txt")] for e in ordered for p in e.get("prompts", [])
            if p.startswith("tools/textures/block_drafts/"))) + "`; the perk sheets: "
        "`python3 tools/skills/icons/perk_sheets.py draw` (it draws only sheets with no draft).",
        "2. Bind and fit each: `python3 tools/textures/item_drafts_bind.py NAME 5 tools/textures/item_drafts/NAME_cells.json`, "
        "then `python3 tools/textures/item_drafts.py` and `--sheet /tmp/NAME.png` to look before and after at 1x. "
        "Block sheets: `python3 tools/textures/block_faces.py --bind $(cat tools/textures/block_drafts/NAME_bind.txt)`, then "
        "`python3 tools/textures/block_faces.py` and `--sheet`. "
        "Perks: `python3 tools/textures/whole_icons.py tools/skills/icons/whole_drafts/perks tools/skills/icons/whole`, "
        "then `python3 tools/skills/skill_icons.py && python3 tools/skills/skill_icons.py --check` (a later sheet's "
        "drawing replaces an earlier one's, so perks_42 and perks_43 supersede the 44 rewritten perks' old cells).",
        "3. Point each stand-in model at its new texture (room glyphs and trophy parts need no model: RoomGlyphs and Tinkers find them by path), rerun `tools/textures/missing_art.py` (it should lose those lines), "
        "land, and set the entry's status here.",
        "4. Then work down the waves: write the next prompt, draw, fit, look. A set is redrawn whole or left alone.",
        "",
        "Pipelines:",
        "",
    ]
    lines += [f"- **{k}**: {v}" for k, v in data["pipelines"].items()]
    for wave in sorted({e["wave"] for e in entries}):
        lines += ["", f"## Wave {wave}: {WAVES.get(wave, '')}", "",
                  "| # | Entry | Issues | Pipeline | Calls | Prompt | Owner | Status | Asked by |",
                  "|---|-------|--------|----------|-------|--------|-------|--------|----------|"]
        for i, e in enumerate([e for e in ordered if e["wave"] == wave], 1):
            prompt = ", ".join(f"`{Path(p).name}`" for p in e.get("prompts", [])) or "-"
            asked = sorted(set(rows_by.get(e["id"], []))) + [f"systems/{d}" for d in docs_by.get(e["id"], [])]
            status = e["status"] + (f". After: {e['after']}" if e.get("after") else "")
            lines.append(f"| {wave}.{i} | {e['title']} | {issue_links(e['issues'])} | {e['pipeline']} | {e['draws']} "
                         f"| {prompt} | {e['owner']} | {status} | {'; '.join(asked) or '-'} |")
    lines += ["", "## Staged prompts with no drawing yet", ""]
    lines += [f"- `{s}_prompt.txt`" for s in staged()] or ["- none"]
    left = gaps(entries)
    lines += ["", "## Stand-ins no staged sheet covers (tools/textures/missing_art.py)", ""]
    lines += [f"- {g}" for g in left] or ["- none: every gap is on a staged sheet"]
    if problems:
        lines += ["", "## Unqueued (fix queue.json)", ""] + [f"- {p}" for p in problems]
    return "\n".join(lines) + "\n", problems


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    text, problems = render()
    if args.check:
        stale = not OUT.exists() or OUT.read_text() != text
        for p in problems:
            print(p)
        if stale:
            print("docs/art/queue.md is stale: rerun tools/textures/art_queue.py")
        sys.exit(1 if problems or stale else 0)
    OUT.write_text(text)
    print(f"wrote {OUT.relative_to(ROOT)}; {len(problems)} unqueued")


if __name__ == "__main__":
    main()
