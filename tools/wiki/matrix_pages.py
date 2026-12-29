"""The compatibility matrix (docs/progression/matrix/*.json) as sections on the wiki's mod pages.

The public table explains features, acts and uses, with direct links to related mods.
Reference pages retain the full inputs, outputs, skill gates, gaps and exclusions.
"""
from __future__ import annotations

import json
from collections import defaultdict
from pathlib import Path

from views import esc
from player_sources import Copy, english
from player_tables import table

ROOT = Path(__file__).resolve().parents[2]
MATRIX = ROOT / "docs" / "progression" / "matrix"

Sections = dict[str, list[tuple[str, str]]]


def _load() -> list[dict]:
    return [json.loads(f.read_text(encoding="utf-8")) for f in sorted(MATRIX.glob("*.json"))]


def player_sections(data: dict, families: list[dict]) -> Sections:
    """Keep only links to known related pages, never raw subsystem keys."""
    mods = {p["m"]: p for p in data["pages"] if p["k"] == "mod" and p.get("m")}
    copy = Copy(english())
    out = defaultdict(list)
    for family in families:
        for ns, mod in family["mods"].items():
            if ns not in mods:
                continue
            rows = []
            for entry in mod["subsystems"].values():
                name = copy.clean(entry["name"])
                if not name:
                    continue
                role = copy.instructions(entry["role"])
                links = {}
                for need in entry.get("takes", []):
                    other = need["from"].partition(":")[0]
                    if other == ns or other not in mods or need["from"] == "exile_core:skills":
                        continue
                    page = mods[other]
                    links[other] = f"<a href='#{page['s']}'>{esc(page['t'])}</a>"
                rows.append((esc(name), esc(entry["act"]), esc(role) or "—", "<br>".join(links.values()) or "—"))
            if body := table(("Feature", "Act", "What It Does", "Related Mods"), rows):
                out[mods[ns]["s"]].append(("What It Adds", body))
    return dict(out)


def sections(data: dict) -> Sections:
    mod_slug = {p["m"]: p["s"] for p in data["pages"] if p["k"] == "mod" and p.get("m")}
    families = _load()
    if not data["meta"].get("reference"):
        return player_sections(data, families)

    names: dict[str, str] = {}  # "ns:sub" -> subsystem name
    feeds: dict[str, list[tuple[str, str, str]]] = defaultdict(list)  # "ns:sub" -> [(consumer, via, what)]
    for fam in families:
        for ns, m in fam["mods"].items():
            for sk, s in m["subsystems"].items():
                names[f"{ns}:{sk}"] = s["name"]
                for t in s.get("takes", []):
                    feeds[t["from"]].append((f"{ns}:{sk}", t.get("via", ""), t.get("what", "")))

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
                takes = [(t["from"], t.get("via", ""), t.get("what", "")) for t in s.get("takes", [])]
                fed = links(feeds.get(key, []))
                if fed == "—" and s.get("leaf"):
                    fed = f"<i>{esc(s['leaf'])}</i>"
                note = f"<br><i>Gap: {esc(s['gap'])}</i>" if isinstance(s.get("gap"), str) else ""
                role = s["role"]
                body.append(f"<tr><td>{esc(s['name'])}</td><td>{esc(s['pillar'])}</td><td>{s['act']}</td>"
                            f"<td>{esc(role)}{note}</td><td>{links(takes)}</td><td>{fed}</td></tr>")
            body.append("</tbody></table></div>")
            out[slug].append(("Place in the pack", "".join(body)))
        for ns, why in (fam.get("excluded") or {}).items():
            if ns in mod_slug:
                out[mod_slug[ns]].append(("Cut from the pack", f"<p>{esc(why)}</p>"))
    return dict(out)
