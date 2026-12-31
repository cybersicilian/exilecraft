"""Native page turns, with a small, optional search index for long tables."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import Callable

from views import esc

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "lang"))
from power_terms import display, prose  # noqa: E402

PAGE_SIZE = 60
Write = Callable[[str, str, str], None]


def page_url(base: str, number: int) -> str:
    return f"{base}.html" if number == 1 else f"{base}--p{number}.html"


def pager(base: str, current: int, total: int, size: int, label: str, first: str = "", fragment: str = "") -> str:
    """Relative links keep page turns usable on Pages, in an offline copy and in new tabs."""
    last = (total + size - 1) // size

    def edge(step: int | str, word: str, symbol: str) -> str:
        if isinstance(step, str):
            if last < 4:
                return ""
            n = 1 if step == "first" else last
            rel = step
        else:
            n = current + step
            rel = "prev" if step < 0 else "next"
        href = (first if n == 1 and first else page_url(base, n)) + fragment
        link = (f'href="{href}" rel="{rel}"'
                if 1 <= n <= last and n != current else 'aria-disabled="true"')
        return f'<a {link} data-step="{step}" aria-label="{word} Page"><span aria-hidden="true">{symbol}</span></a>'

    start = (current - 1) * size + 1
    return (f'<nav class="pager" aria-label="{esc(label)}">{edge("first", "First", "«")}{edge(-1, "Previous", "←")}'
            f'<span class="range">{start:,}–{min(current * size, total):,} of {total:,}</span>'
            f'{edge(1, "Next", "→")}{edge("last", "Last", "»")}</nav>')


def write_rows(out: Path, base: str, rows: list[str]) -> str:
    name = base + ".json"
    (out / name).write_text(json.dumps([prose(row) for row in rows], ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    return name


def row_index(out: Path, base: str, columns: tuple[str, ...], rows: list[str], label: str) -> str:
    """Only requested after typing. Store links and short labels instead of repeated recipe grids."""
    return row_filter(columns, label, len(rows), write_rows(out, base, rows))


def row_filter(columns: tuple[str, ...], label: str, size: int, source: str = "") -> str:
    """A table filter. Leave source empty to search all the rows already on this page."""
    headings = "".join(f"<th>{esc(label)}</th>" for label in columns)
    return (f'<div class="scope" hidden><input type="search" autocomplete="off" '
            f'aria-label="Filter {esc(label)}" placeholder="Filter all {size:,} entries…">'
            '<button type="button" class="reset" hidden>Clear</button></div>'
            f'<div class="matches" data-rows="{esc(source)}" hidden><p role="status"></p>'
            f'<div class="tw"><table class="wt"><thead><tr>{headings}</tr></thead><tbody></tbody></table></div>'
            '<button type="button" class="more" hidden>Show More</button></div>')


def illustrate_rows(out: Path, references) -> None:
    """Apply the article resolver to rows fetched after filtering.

    Only the generic tables and the member lists start out as prose.
    Crafting, uses and process results already have ID-bound controls.
    """
    for suffix in ("--rows.json", "--members.json"):
        for file in out.glob("*" + suffix):
            slug = file.name.removesuffix(suffix)
            rows = json.loads(file.read_text(encoding="utf-8"))
            linked = [references(row, slug + ".html") for row in rows]
            if linked != rows:
                write_rows(out, file.stem, linked)


def table_pages(out: Path, base: str, body: str, field: bool = False):
    """Slice the generated, flat data table, preserving its own header, filters and surrounding article.

    The guide formatter escapes cell text. Only the directory or explicitly filterable
    reference grid is eligible, never nested tables or the Field Guide section overview.
    """
    marker = r'<table class="wt fg-table(?: fg-directory"|" data-grid)>' if field else r"<table class='wt'>"
    match = re.search(marker, body)
    if not match:
        yield body
        return
    start = body.rindex("<div ", 0, match.start())
    header, sep, rest = body[start:].partition("<tbody>")
    cells, end, suffix = rest.partition("</tbody></table></div>")
    if not sep or not end or "<table" in cells or not cells.endswith("</tr>"):
        raise ValueError(f"Unexpected table markup in {base}")
    rows = [s + "</tr>" for s in cells[:-5].split("</tr>")]
    if len(rows) <= PAGE_SIZE:
        yield body
        return
    prefix = body[:start]
    if field:
        name = write_rows(out, base + "--rows", rows)
        codes = re.findall(r' data-code="([^"]+)"', cells) if "data-journal" in body else []
        if "data-journal" in body and len(codes) != len(rows):
            raise ValueError("A trial row lacks a storage key")
        data = f' data-codes="{esc(" ".join(codes))}"' if codes else ""
        opener = f'<div class="slices" data-size="{PAGE_SIZE}" data-grid-src="{name}"{data}>'
    else:
        search = row_index(out, base + "--rows", ("Looking For", "Use"), rows, "equivalents")
        opener = f'<div class="lookup">{search}<div class="unfiltered">'
    fragment = "#directory" if "data-directory" in prefix else ""
    for start in range(0, len(rows), PAGE_SIZE):
        n = start // PAGE_SIZE + 1
        nav = pager(base, n, len(rows), PAGE_SIZE, "Table Pages", fragment=fragment)
        part = header + sep + "".join(rows[start:start + PAGE_SIZE]) + end
        article = prefix
        if n > 1 and fragment:
            article = article.replace("<details data-directory", "<details open data-directory")
        yield article + opener + nav + part + nav + ("</div>" if field else "</div></div>") + suffix
