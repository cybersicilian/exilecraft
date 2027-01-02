#!/usr/bin/env python3
"""Writes Exile Core's niche skill tables (#836, #894, #903, #904, #905, #1501) from docs/progression/skills-niche*.md.

Each "### Name" section with a "- **Line:**" bullet becomes data/exile_core/exile/skills/<id>.json in the Odd jobs
area: the discovery line, what trains it, milestones in rising order (1 to 99), one branch of five perks, or seven on the full ladder (ladder.py)
and the flat bonuses at 99. A "- **Character level:** no" bullet makes a bonus skill ("character_level": false, left out
of level 999; skills-niche-11.md). The skill id is the name in snake case. Stat ids are <skill>.<first words of the bonus>,
unless STATS names them; a "−N%" bonus is written as "less ..." with a positive figure, as the core files do.
"Trained by" in the docs is a design note; what the Ledger prints comes from player_text.json (player_text.py).
A file's "ponder" block (the scene of a skill no station trains, read by tools/diegetics/gen_skill_ponder.py, #3238)
is written by hand in the skill file itself and is kept as it stands.

    python3 tools/skills/gen_skills_niche.py            # writes
    python3 tools/skills/gen_skills_niche.py --check    # fails if the files would change
"""

import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from gen_skills_30 import dump, figure, snake  # noqa: E402  (shared helpers)
from player_text import apply, guide  # noqa: E402
from importance import ranked  # noqa: E402
from ladder import levels_for, relevel  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
DOCS = [ROOT / "docs/progression" / f for f in
        ("skills-niche.md", "skills-niche-2.md", "skills-niche-3.md", "skills-niche-4.md", "skills-niche-5.md",
         "skills-niche-6.md", "skills-niche-8.md", "skills-niche-9.md", "skills-niche-10.md", "skills-niche-11.md",
         "skills-niche-12.md", "skills-niche-observation.md",
         "skills-niche-13.md")]
OUT = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"
MILESTONE = re.compile(r"(?:^|(?<=\. ))([0-9]+) (?=[A-Z])")
STAT_WORDS = 3
FEWER = {"sneezes", "batches_spoiled"}
WORDING = {"less wages": "lower wages", "less inn and tavern prices": "lower inn and tavern prices",
           "from salt licks": "benefit from salt licks"}
STOP = {"a", "an", "and", "the", "of", "from", "to", "in", "on", "at", "for", "by", "per", "with", "while", "you", "your",
        "less", "more", "when", "that", "is", "are", "it", "its"}


def sections(md):
    """(name, body) for every ### section that is a skill (has a Line bullet)."""
    out = []
    for m in re.finditer(r"^### (.+?)\n(.*?)(?=^#{2,3} |\Z)", md, re.S | re.M):
        if "- **Line:**" in m.group(2):
            out.append((m.group(1).strip(), m.group(2)))
    return out


def bullet(body, label):
    m = re.search(r"^- \*\*" + re.escape(label) + r"[:,]?\*?\*?(.*?)(?=^- \*\*|\Z)", body, re.S | re.M)
    if not m:
        raise SystemExit(f"no {label} bullet")
    return " ".join(m.group(1).replace("**", "").split()).lstrip(":, ").strip()


def unlocks(text, name):
    """A skill can start with an ordinary action. Only real benefits belong at later levels."""
    starts = [(int(m[1]), m.start(), m.end()) for m in MILESTONE.finditer(text)]
    levels = [level for level, _, _ in starts]
    if not starts or starts[0][1] != 0 or levels != sorted(set(levels)) or not 1 <= levels[0] <= levels[-1] <= 99:
        raise SystemExit(f"{name}: use increasing milestone levels from 1 to 99")
    out = []
    for i, (lvl, _, body_start) in enumerate(starts):
        end = starts[i + 1][1] if i + 1 < len(starts) else len(text)
        out.append({"level": lvl, "text": text[body_start:end].strip().rstrip(".")})
    return out


def branch(text, name):
    head, _, rest = text.partition(":")
    bname = head.strip()
    parts = [p.strip() for p in rest.split(" · ")]
    if len(parts) not in (5, 7):
        raise SystemExit(f"{name}: branch has {len(parts)} nodes")
    nodes = []
    for lvl, part in zip(levels_for(len(parts)), parts):
        m = re.match(r"\d+ (.+?) \((.*)\)\.?$", part, re.S)
        if not m:
            raise SystemExit(f"{name}: can't read node {part!r}")
        nodes.append({"id": snake(m.group(1)), "name": m.group(1), "text": m.group(2), "level": lvl})
    return {"id": snake(bname), "name": bname, "nodes": nodes}


def bonuses(text, skill):
    out, seen = [], set()
    for part in [p.strip().rstrip(".") for p in text.split(";") if p.strip()]:
        value = figure(part) if re.search(r"\d", part) else 1   # a flag: "sorting is instant"
        less = part.startswith(("−", "-"))
        words = re.sub(r"^[+−-]?\s*\d+(?:\.\d+)?%?\s*", "", part)
        words = re.sub(r"\s*\d+(?:\.\d+)?%\s*", " ", words).strip()   # "wears 30% slower": the figure is the value
        label = (("fewer " if snake(words) in FEWER else "less ") + words) if less else words
        label = WORDING.get(label, label)
        stat = f"{skill}." + snake(" ".join([w for w in re.findall(r"[A-Za-z]+", words) if w.lower() not in STOP][:STAT_WORDS]))
        if stat in seen:
            raise SystemExit(f"{skill}: duplicate stat {stat}")
        seen.add(stat)
        out.append({"stat": stat, "at99": value, "text": label})
    return out


def skill_doc(name, body):
    sid = snake(name)
    if not re.fullmatch(r"[a-z][a-z0-9_]*", sid):
        raise SystemExit(f"bad id {sid}")
    br = bullet(body, "Branch")
    unl = unlocks(bullet(body, "Unlocks"), name)
    return sid, {
        "skill": sid,
        "area": "odd",
        "discovered": bullet(body, "Line").strip('"“”'),
        "trained_by": "",   # player_text.json
        "stations": "None",
        "root": {"name": name, "text": f"Free: names {name} as a skill you're working at and opens its branch"},
        "bonuses": bonuses(bullet(body, "Bonus"), sid),
        "unlocks": unl,
        "branches": [branch(br, name)],
        **({"character_level": False} if re.search(r"^- \*\*Character level:\*\* no\b", body, re.M) else {}),
    }


def build():
    files = {}
    for path in DOCS:
        for name, body in sections(path.read_text(encoding="utf-8")):
            sid, d = skill_doc(name, body)
            if sid in files:
                raise SystemExit(f"{sid} twice")
            files[sid] = ranked(apply(d))   # its importance (tools/skills/importance.json)
    return files


def with_ponder(path, d):
    """The table with the hand-written "ponder" block its file already holds, last as it is kept there."""
    if path.exists():
        ponder = json.loads(path.read_text(encoding="utf-8")).get("ponder")
        if ponder is not None:
            return {**d, "ponder": ponder}
    return d


def guided(d):
    """The table with each perk's guide laid on: relevel adds the ladder's new perks after apply ran (#2223)."""
    for br in d["branches"]:
        for n in br["nodes"]:
            guide(d["skill"], n)
    return d


def main():
    check = "--check" in sys.argv
    core = {p.stem for p in OUT.glob("*.json")
            if json.loads(p.read_text(encoding="utf-8")).get("area") != "odd"}
    files = build()
    clash = core & set(files)
    if clash:
        raise SystemExit(f"niche ids clash with core skills: {sorted(clash)}")
    writes = {OUT / f"{s}.json": dump(with_ponder(OUT / f"{s}.json", guided(relevel(d)))) for s, d in files.items()}
    stale = [p for p, t in writes.items() if not p.exists() or p.read_text(encoding="utf-8") != t]
    if check:
        if stale:
            raise SystemExit("out of date: " + ", ".join(p.name for p in stale))
        return
    for p, t in writes.items():
        p.write_text(t, encoding="utf-8")
    print(f"{len(files)} niche skills; {len(stale)} files changed", file=sys.stderr)


if __name__ == "__main__":
    main()
