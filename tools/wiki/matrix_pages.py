"""The compatibility matrix (docs/progression/matrix/*.json) as sections on the wiki's mod pages.

Each mod page gets a "Place in the pack" table: its subsystems with pillar, act and role, what each takes from the
rest of the pack and what it feeds (the inverse of every other subsystem's takes). A mod whose content was cut says
why. The matrix itself is checked by tools/progression/check_matrix.py; this only reads it. The player build (not
--reference) keeps a skill gate's link but not its text, which names the skill and level (discovery-first, #741).
"""
from __future__ import annotations

import json
from collections import defaultdict
from pathlib import Path

from views import esc

ROOT = Path(__file__).resolve().parents[2]
MATRIX = ROOT / "docs" / "progression" / "matrix"

Sections = dict[str, list[tuple[str, str]]]


def _load() -> list[dict]:
    return [json.loads(f.read_text(encoding="utf-8")) for f in sorted(MATRIX.glob("*.json"))]


def sections(data: dict) -> Sections:
    mod_slug = {p["m"]: p["s"] for p in data["pages"] if p["k"] == "mod" and p.get("m")}
    families = _load()
    quiet = set() if data["meta"].get("reference") else {"exile_core:skills"}  # links whose 'what' names a skill

    def what(t: dict) -> str:
        return "" if t.get("from") in quiet else t.get("what", "")

    names: dict[str, str] = {}  # "ns:sub" -> subsystem name
    feeds: dict[str, list[tuple[str, str, str]]] = defaultdict(list)  # "ns:sub" -> [(consumer, via, what)]
    for fam in families:
        for ns, m in fam["mods"].items():
            for sk, s in m["subsystems"].items():
                names[f"{ns}:{sk}"] = s["name"]
                for t in s.get("takes", []):
                    feeds[t["from"]].append((f"{ns}:{sk}", t.get("via", ""), what(t)))

    def ref(key: str) -> str:
        ns = key.split(":", 1)[0]
        label = esc(names.get(key, key))
        slug = mod_slug.get(ns)
        return f"<a href='#{slug}'>{label}</a>" if slug else label

    def links(rows: list[tuple[str, str, str]]) -> str:
        return "<br>".join(f"{ref(k)} <span class='chance'>{esc(via)}</span>{' — ' + esc(what) if what else ''}"
                           for k, via, what in rows) or "—"

    out: Sections = defaultdict(list)
    for fam in families:
        for ns, m in fam["mods"].items():
            slug = mod_slug.get(ns)
            if not slug:
                continue
            body = ["<div class='tw'><table class='wt'><thead><tr><th>Subsystem</th><th>Pillar</th><th>Act</th>"
                    "<th>Role</th><th>Takes</th><th>Feeds</th></tr></thead><tbody>"]
            for sk, s in m["subsystems"].items():
                key = f"{ns}:{sk}"
                takes = [(t["from"], t.get("via", ""), what(t)) for t in s.get("takes", [])]
                fed = links(feeds.get(key, []))
                if fed == "—" and s.get("leaf"):
                    fed = f"<i>{esc(s['leaf'])}</i>"
                note = f"<br><i>Gap: {esc(s['gap'])}</i>" if isinstance(s.get("gap"), str) else ""
                body.append(f"<tr><td>{esc(s['name'])}</td><td>{esc(s['pillar'])}</td><td>{s['act']}</td>"
                            f"<td>{esc(s['role'])}{note}</td><td>{links(takes)}</td><td>{fed}</td></tr>")
            body.append("</tbody></table></div>")
            out[slug].append(("Place in the pack", "".join(body)))
        for ns, why in (fam.get("excluded") or {}).items():
            if ns in mod_slug:
                out[mod_slug[ns]].append(("Cut from the pack", f"<p>{esc(why)}</p>"))
    return dict(out)
