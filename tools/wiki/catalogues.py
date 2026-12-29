"""Bounded, directly linkable tables. Every entry has a static route, even without JS.

HTML contains one slice. Local filters read the collection's compact index only on use.
A category can also serve an act or mod overview, after checking membership by slug.
"""
from __future__ import annotations

import json
from collections import Counter
from pathlib import Path

from views import BROWSE, TYPE, Page, Site, cat_slug, esc, initial, order_key
from paging import PAGE_SIZE, Write, display, page_url, pager, row_index
from recipe_pages import RecipePages


class Catalogues:
    def __init__(self, site: Site, write: Write, out: Path):
        self.site, self.write, self.out = site, write, out
        self.recipes = RecipePages(site, write, out)
        self.title = site.w["meta"].get("title", "Starfall Wiki")

    def publish(self, name: str, heading: str, body: str, n: int = 1) -> None:
        label = heading if n == 1 else f"{heading} · Page {n}"
        self.write(page_url(name, n), f"{label} · {self.title}", body)

    def index(self, base: str, pages: list[Page]) -> str:
        """List-only search data. Keep names localized just like the visible table."""
        rows = []
        for p in pages:
            icon = self.site.icon(p.get("sp")) or ""
            title, kind, mod = self.site.list_labels(p)
            rows.append([p["s"], display(title), p["k"], display(kind), p.get("a"), display(mod), icon])
        name = base + ".json"
        (self.out / name).write_text(json.dumps(rows, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        return name

    def controls(self, pages: list[Page]) -> str:
        kinds = sorted({p["k"] for p in pages}, key=lambda k: TYPE.get(k, k))
        acts = sorted({p["a"] for p in pages if p.get("a") is not None})
        fields = ['<input type="search" autocomplete="off" aria-label="Filter this list" placeholder="Filter by name, type or mod…">']
        if len(kinds) > 1:
            choices = "".join(f'<option value="{esc(k)}">{esc(self.site.category_label(TYPE.get(k, k)))}</option>' for k in kinds)
            fields.append(f'<select aria-label="Filter by type"><option value="">All Types</option>{choices}</select>')
        fields.append('<button type="button" class="reset" hidden>Clear</button>')
        if len(acts) > 1 or (acts and any(p.get("a") is None for p in pages)):
            buttons = ['<button type="button" class="chip on" data-a="" aria-pressed="true">All Acts</button>']
            buttons += [f'<button type="button" class="chip" data-a="{a}" aria-pressed="false">Act {a}</button>' for a in acts]
            fields.append(f'<div class="filters" role="group" aria-label="Filter by act">{"".join(buttons)}</div>')
        return '<div class="scope" hidden>' + "".join(fields) + '</div>'

    def pages(self, base: str, heading: str, prefix: str, entries: list[Page]) -> str:
        """Return the first page for the caller's existing URL and emit the rest."""
        # Sort and group on the player-facing title so, for example, Cinnabar
        # stays under C on the static page and when filtering in the browser.
        pages = sorted(({**p, "t": display(p["t"])} for p in entries), key=order_key)
        total = len(pages)
        source = self.index(base, pages)
        jumps = {}
        for i, entry in enumerate(pages):
            jumps.setdefault(initial(entry), i // PAGE_SIZE + 1)
        alphabet = "".join(f'<a href="{page_url(base, n)}#letter-{letter}" data-jump="{letter}">'
                           f'{"#" if letter == "other" else letter}</a>' for letter, n in jumps.items())
        # A column that repeats the same value thousands of times is a fact
        # about the list. Keep the full values in the filter index.
        fields = {"type": {self.site.sub(p) for p in pages},
                  "act": {p.get("a") for p in pages},
                  "mod": {self.site.list_labels(p)[2] for p in pages}}
        cols = tuple(key for key, values in fields.items() if len(values) > 1)
        common = []
        for key, values in fields.items():
            if key not in cols and (v := next(iter(values))) not in (None, ""):
                if key == "type" and TYPE.get(pages[0]["k"]) == heading:
                    continue
                label = f"Act {v}" if key == "act" else str(v)
                if label != heading:
                    common.append(esc(label))
        if common:
            prefix += '<p class="meta">' + ' · '.join(common) + '</p>'
        controls = self.controls(pages)
        first = ""
        for start in range(0, total, PAGE_SIZE):
            n = start // PAGE_SIZE + 1
            table = self.site.listing(pages[start:start + PAGE_SIZE], letters=True, cols=cols)
            html = (f'<article class="page catalogue" data-source="{source}" data-size="{PAGE_SIZE}" data-number="{n}" data-cols="{" ".join(cols)}">'
                    f'{prefix}{controls}<div class="list-nav">'
                    f'<nav class="alphabet" aria-label="Jump to Letter">{alphabet}</nav>'
                    f'{pager(base, n, total, PAGE_SIZE, "Catalogue Pages")}</div>'
                    '<p class="list-message" role="status"></p>'
                    f'{table}{pager(base, n, total, PAGE_SIZE, "More Catalogue Pages")}</article>')
            if n == 1:
                first = html
            else:
                self.publish(base, heading, html, n)
        return first

    def overview(self, p: Page, members: list[Page], category: str) -> str:
        """Keep a compact breakdown on long articles. Reuse only equivalent collections."""
        site = self.site
        name = cat_slug(category)
        expected = {q["s"] for q in members}
        actual = {q["s"] for q in site.cats.get(category, ())}
        total = len(actual)
        if expected != actual - {p["s"]}:
            total = len(members)
            name = "browse-" + p["s"]
            title = p["t"] + " Catalogue"
            prefix = site.crumbs(site.link(p["s"], p["t"])) + f'<h1>{esc(title)}</h1>'
            self.publish(name, title, self.pages(name, title, prefix, members))
        counts = Counter(q["k"] for q in members)
        links = []
        for kind in dict.fromkeys([*BROWSE, *counts]):
            if not counts[kind]:
                continue
            label = site.category_label(TYPE.get(kind, kind))
            path = site.href(name) + (f'?kind={kind}' if len(counts) > 1 or total != len(members) else '')
            links.append(f'<a href="{path}">{esc(label)} <span>{counts[kind]:,}</span></a>')
        return ('<h2>Catalogue</h2><nav class="breakdown" aria-label="Browse by Type">'
                f'<a href="{site.href(name)}">All Entries <span>{total:,}</span></a>'
                + "".join(links) + '</nav>')

    def related(self, p: Page, key: str, heading: str, members: list[Page]) -> str:
        """Preview the first few sources and keep every link in an alphabetical list."""
        title = p["t"] + " · " + heading
        base = "browse-" + p["s"] + "--" + key
        prefix = self.site.crumbs(self.site.link(p["s"], p["t"])) + f'<h1>{esc(title)}</h1>'
        self.publish(base, title, self.pages(base, title, prefix, members))
        sample = ", ".join(self.site.link(q["s"], q["t"]) for q in members[:4])
        return f'{sample} · {self.site.link(base, f"View All {len(members):,} →")}'

    def members(self, p: Page, rows: list[str]) -> str:
        """Group members sometimes have only a registry name, without a dedicated article."""
        base = p["s"] + "--members"
        columns = ("Member", "ID")
        search = row_index(self.out, base, columns, rows, "members") if len(rows) > PAGE_SIZE else ""
        first = ""
        for start in range(0, len(rows), PAGE_SIZE):
            n = start // PAGE_SIZE + 1
            table = ('<div class="tw"><table class="wt"><thead><tr><th>Member</th><th>ID</th></tr></thead>'
                     f'<tbody>{"".join(rows[start:start + PAGE_SIZE])}</tbody></table></div>')
            if not search:
                return table
            nav = pager(base, n, len(rows), PAGE_SIZE, "Member Pages", self.site.href(p["s"]), "#members")
            body = f'<div id="members" class="lookup">{search}<div class="unfiltered">{nav}{table}{nav}</div></div>'
            if n == 1:
                first = body
            else:
                title = p["t"] + " · Members"
                crumbs = self.site.crumbs(self.site.link(p["s"], p["t"]))
                self.publish(base, title, f'<article class="page">{crumbs}<h1>{esc(title)}</h1>{body}</article>', n)
        return first
