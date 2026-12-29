"""Semantic components shared by field procedures, references and the trial register."""
from __future__ import annotations

import re
from collections.abc import Callable, Iterable

from views import esc, slugify

HOME = "field-guide"
LOG = "field-trials"
ARCHIVE = "field-results"
SECTIONS = "field-section-"
SKILLS = "field-skill-reference"
BASE = "field/"
STEP_NAMES = ("First Attempt", "Character or Conditions", "Player Technique")
EDITION = ("Nightly .8", "Nightly .7", "BC27")
CHECK = {
    "clear": ("✓", "Direct Checks Passed"),
    "repeat": ("!", "Retest"),
    "open": ("○", "Needs a Direct Check"),
    "rules": ("◇", "Rule Checks"),
    "review": ("△", "Needs a Live Test"),
}


def link(slug: str, text: str, anchor: str = "", cls: str = "") -> str:
    suffix = "#" + esc(anchor) if anchor else ""
    attr = f' class="{esc(cls)}"' if cls else ""
    return f'<a href="{esc(slug)}.html{suffix}"{attr}>{esc(text)}</a>'


def heading(text: str) -> str:
    # Source column names can include units and game abbreviations.
    text = str(text)
    if text.isupper() and len(text) > 6:
        text = text.lower()
    def word(m):
        token = m.group()
        if m.start() and token in ("the", "by", "or", "and", "with", "of", "to", "for", "in", "a", "at", "on"):
            return token
        return token[0].upper() + token[1:] if token.islower() else token
    return re.sub(r"[A-Za-z][A-Za-z’'-]*", word, text)


def sprite(name: str, size: int = 28, alt: str = "") -> str:
    return (f'<img class="fg-pixel" width="{size}" height="{size}" src="{BASE}{esc(name)}" '
            f'alt="{esc(alt)}" loading="lazy" decoding="async">') if name else ""


def art(fig: dict, first: bool = False) -> str:
    name, width, height = fig["img"]
    src = BASE + esc(name)
    eager = 'fetchpriority="high"' if first else 'loading="lazy"'
    label = fig.get("source", "")
    caption = esc(fig.get("caption", ""))
    if label:
        caption = f'<strong>{esc(label)}</strong> {caption}'
    return (f'<figure class="fg-figure"><a data-enlarge href="{src}" aria-label="Enlarge {esc(fig["alt"])}">'
            f'<img width="{int(width)}" height="{int(height)}" src="{src}" alt="{esc(fig["alt"])}" '
            f'{eager} decoding="async"><span aria-hidden="true">⤢</span></a>'
            f'<figcaption>{caption}</figcaption></figure>')


def gallery(figs: list[dict], lead: bool = False) -> str:
    items = "".join(art(f, lead and i == 0) for i, f in enumerate(figs))
    return f'<div class="fg-art" data-size="{len(figs)}">{items}</div>' if items else ""


def paragraphs(lines: Iterable[str]) -> str:
    return "".join(f"<p>{esc(line)}</p>" for line in lines if line)


def facts(rows: Iterable[list]) -> str:
    pairs = "".join(f'<div><dt>{esc(heading(k))}</dt><dd>{esc(v)}</dd></div>' for k, v in rows)
    return f'<dl class="fg-facts">{pairs}</dl>' if pairs else ""


def table(rows: list, caption: str = "", cell: Callable | None = None, can_filter: bool = False) -> str:
    if not rows:
        return ""
    head, *body = rows
    # Only the caller's formatter returns markup. All source strings are plain text.
    def row(values):
        if len(values) != len(head):
            raise ValueError(f"Field Guide table has uneven columns in {caption} {values!r}")
        return "<tr>" + "".join(f"<td>{cell(i, value) if cell else esc(value)}</td>"
                                 for i, value in enumerate(values)) + "</tr>"
    header = "".join(f'<th scope="col">{esc(heading(item))}</th>' for item in head)
    content = "".join(map(row, body))
    attr = " data-grid" if can_filter else ""
    label = esc(caption or "Reference")
    return (f'<div class="tw fg-tw" tabindex="0" role="region" aria-label="{label}">'
            f'<table class="wt fg-table"{attr}><thead><tr>{header}</tr></thead><tbody>{content}</tbody></table></div>')


def steps(items: list[str]) -> str:
    parts = "".join(f"<li>{esc(item)}</li>" for item in items)
    return f'<ol class="fg-steps">{parts}</ol>' if parts else ""


def flow(row: dict) -> str:
    items = []
    for i, (image, label, note) in enumerate(row.get("flow", [])):
        sep = "or" if i == row.get("choice") else "→"
        joint = ('<span class="fg-joint fg-choice">or</span>' if sep == "or" else '<span class="fg-joint">→</span>') if i else ""
        items.append(f'<li>{joint}{sprite(image, 34)}<div><b>{esc(heading(label))}</b><small>{esc(note)}</small></div></li>')
    return '<ol class="fg-flow" aria-label="Sequence">' + "".join(items) + "</ol>" if items else ""


def seal(row: dict) -> str:
    if not row.get("seal"):
        return ""
    strips = []
    for title, cells in (("Far", row["seal"][:3]), ("Near", row["seal"][3:])):
        slots = "".join(f'<td>{sprite(img, 30)}<span>{esc(name)}</span></td>' for img, name in cells)
        strips.append(f'<tr><th scope="row">{title}</th>{slots}</tr>')
    return ('<table class="fg-seal"><caption>Six Wells · Face the Basin</caption>'
            f'<tbody>{"".join(strips)}</tbody></table><p class="fg-cost">{esc("  ·  ".join(row["supplies"]))}</p>')


def prose(lines: list[str]) -> str:
    # Descriptive headings in the diagram keys share the line order of their marks.
    out = []
    for n, line in enumerate(lines):
        short = n + 1 < len(lines) and len(line) < 40 and len(lines[n + 1]) > 36 and not line.endswith((".", "!", "?"))
        out.append(f'<h4>{esc(heading(line))}</h4>' if short else f'<p>{esc(line)}</p>')
    return "".join(out)


def part_content(data: dict) -> str:
    intro = paragraphs([data.get("intro", "")])
    figures = gallery(data.get("figures", []))
    body = (steps(data.get("steps", [])) + prose(data.get("text", [])) +
            table(data.get("table", []), data.get("heading", "")) + facts(data.get("facts", [])))
    note = f'<p class="fg-cue">{esc(data["note"])}</p>' if data.get("note") else ""
    if body and len(data.get("figures", [])) == 1 and not data.get("layer") and not data.get("wide"):
        body = f'<div class="fg-split">{figures}<div>{body}</div></div>'
    else:
        body = figures + body
    return intro + body + note


def part(data: dict, anchor: str, level: str = "h2") -> str:
    return (f'<section class="fg-part" id="{esc(anchor)}"><{level}><a href="#{esc(anchor)}">'
            f'{esc(data["heading"])}</a></{level}>{part_content(data)}</section>')


def stations(data: list[dict]) -> str:
    if not data:
        return ""
    rows = []
    floors = [p for p in data if p.get("layer")]
    for item in data:
        if not item.get("layer"):
            rows.append(part(item, slugify(item["heading"])))
            continue
        if item is not floors[0]:
            continue
        jumps, layers = [], []
        for idx, layer in enumerate(floors):
            key = f'layer-{layer["layer"]}'
            label = esc(layer["heading"])
            jumps.append(f'<a href="#{key}">{label}</a>')
            layers.append(f'<details class="fg-floor" id="{key}"{" open" if idx == 0 else ""}>'
                          f'<summary>{label}</summary>{part_content(layer)}</details>')
        rows.extend(['<h2 id="layers">Layer Plans</h2>', '<nav class="fg-links" aria-label="Select a layer">',
                     *jumps, '</nav>', *layers])
    return "".join(rows)


def filters(placeholder: str, editions: bool = False, journal: bool = False) -> str:
    select = ""
    if editions:
        versions = "".join(f'<option>{name}</option>' for name in EDITION)
        select = (f'<select data-edition aria-label="Edition"><option value="">All Editions</option>{versions}</select>')
    if journal:
        select += ('<select data-state aria-label="Your trial entries"><option value="">All Notes</option>'
                   '<option value="none">Empty</option><option value="partial">Started</option>'
                   '<option value="complete">Complete</option></select>')
    return (f'<div class="fg-filter" data-tools hidden><input type="search" aria-label="{esc(placeholder)}" '
            f'placeholder="{esc(placeholder)}" data-query autocomplete="off">{select}'
            '<button data-reset type="button">Reset</button><output data-count aria-live="polite"></output></div>'
            '<p class="fg-empty" data-empty hidden>No matches. Try a shorter name or reset the filters.</p>')


def check(state: str) -> str:
    symbol, title = CHECK[state]
    return f'<span class="fg-status fg-{esc(state)}"><b aria-hidden="true">{symbol}</b> {title}</span>'


def trial_form(row: dict) -> str:
    fields = [("setup", "Starting Conditions", "Record your build, equipment, effects, location and skill levels.")]
    fields += [(key, label, prompt) for key, label, prompt in zip(("a", "b", "c"), STEP_NAMES, row["practice"])]
    fields.append(("result", "Outcome", "Record what happened, what blocked you or which single change helped."))
    body = []
    for key, name, prompt in fields:
        prefix = f'<span class="fg-letter">{key.upper()}</span>' if len(key) == 1 else ""
        body.append(f'<label>{prefix}<strong>{name}</strong><span>{esc(prompt)}</span>'
                    f'<textarea name="{key}" rows="2" maxlength="4000" autocomplete="off"></textarea></label>')
    return (f'<section class="fg-trial" id="practice" data-log="{esc(row["slug"])}"><h2>Try It Yourself</h2>'
            '<p>Change one thing at a time. Keep the same starting materials for each attempt.</p>'
            '<noscript>Keep your own notes. Saving in this browser needs JavaScript.</noscript>'
            f'<div class="fg-sheet">{"".join(body)}</div><div class="fg-save" data-enhance hidden>'
            '<span role="status" data-saved>Notes stay in this browser.</span>'
            f'{link(LOG,"All Trial Notes")}<button type="button" data-download>Export This Trial</button>'
            '<button type="button" data-clear>Clear</button></div></section>')


def command(text: str) -> str:
    if text.startswith("/function "):
        return (f'<div class="fg-command"><code>{esc(text)}</code>'
                '<button type="button" data-copy hidden>Copy</button></div>')
    return paragraphs([text])
