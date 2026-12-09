"""The Suno fields for tracks in docs/music.md, ready to paste (rules 1 and 2, "How to use the prompts").

    python3 tools/music/prompts.py S03 F02 B06 [--json]

Each track's Title (`<ID> <title>`), Styles (its Style and its group's house tail), Exclude Styles (its Exclude and the
shared tail, each word once) and Lyrics (its Shape, or its kind's default Shape). docs/music.md stays the source of
truth: change a prompt there and print the fields again. cut.py reads the same entries for its style_sha.
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

DOC = Path(__file__).resolve().parents[2] / "docs" / "music.md"
SCORE = (", cohesive game soundtrack, warm natural recording, close-miked acoustic instruments, soft room reverb, "
         "wide gentle dynamics, no modern pop production, no sound effects")
FIGHT = ", cohesive game soundtrack, live orchestral recording, punchy but natural, no modern pop production, no risers, no sound effects"
BED = (", cohesive game soundtrack, ambient bed, no melody, no percussion, very slow evolution, very quiet, seamless, "
       "no sound effects")
EXCLUDE = ["EDM", "dubstep", "trap", "pop vocals", "lo-fi hip hop", "sound effects"]
SHAPES = {"ambient": "[Intro] [Theme] [Breakdown] [Theme] [Outro]",
          "boss": "[Intro: tell] [Phase 1] [Build] [Phase 2] [Break] [Phase 3] [End: hard stop]",
          "bed": "[Intro] [Drift] [Drift] [Outro]"}


def kind(track: str) -> str:
    group, n = track[0], int(track[1:])
    if group == "B" or (group == "T" and 4 <= n <= 7):
        return "boss"
    return "bed" if group == "A" else "ambient"


def entry(track: str) -> dict[str, str]:
    """The track's title, Style, Exclude and Shape as written in docs/music.md's prompts ("" when it has none)."""
    track = track.upper()
    text = DOC.read_text()
    m = re.search(rf"^\*\*{re.escape(track)} ([^*]+)\*\*[^\n]*\n((?:- [^\n]*\n?)+)", text, re.M)
    if not m:
        sys.exit(f"{track}: no prompt in docs/music.md")
    fields = dict(re.findall(r"^- (\w+): `([^`]*)`", m.group(2), re.M))
    return {"id": track, "title": m.group(1).strip(), "style": fields.get("Style", ""),
            "exclude": fields.get("Exclude", ""), "shape": fields.get("Shape", "")}


def suno(track: str) -> dict[str, str]:
    """The four Suno fields for the track."""
    e = entry(track)
    k = kind(e["id"])
    tail = {"boss": FIGHT, "bed": BED}.get(k, SCORE)
    words: list[str] = []
    for w in [w.strip() for w in e["exclude"].split(",") if w.strip()] + EXCLUDE:
        if w.lower() not in (x.lower() for x in words):
            words.append(w)
    return {"title": f"{e['id']} {e['title']}", "styles": e["style"] + tail, "exclude": ", ".join(words),
            "lyrics": e["shape"] or SHAPES[k]}


def main() -> None:
    tracks = [a for a in sys.argv[1:] if not a.startswith("--")]
    sheets = [suno(t) for t in tracks]
    if "--json" in sys.argv:
        print(json.dumps(sheets, indent=2))
        return
    for i, s in enumerate(sheets, 1):
        print(f"## Track {i} of {len(sheets)}: {s['title']}\nTITLE: {s['title']}\nSTYLES: {s['styles']}\n"
              f"EXCLUDE STYLES: {s['exclude']}\nLYRICS: {s['lyrics']}\n")


if __name__ == "__main__":
    main()
