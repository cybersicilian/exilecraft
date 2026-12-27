#!/usr/bin/env python3
"""Build the Artificer's Compendium: the design document as a book-style encyclopedia.

Reads book.json and the Markdown exports of the design document's tabs in src/,
and writes one self-contained HTML page to dist/encyclopedia.html.

    python3 tools/encyclopedia/build.py            # build
    python3 tools/encyclopedia/build.py --check    # build and print a short report
    python3 tools/encyclopedia/build.py --reference  # keep skill and perk names (the design document's text)

No third-party packages. See README.md for how to refresh src/ from the document.
"""
from __future__ import annotations

import argparse
import base64
import datetime as dt
import html
import json
import re
import sys
from pathlib import Path

import player

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "lang"))
from power_terms import prose  # noqa: E402

HERE = Path(__file__).resolve().parent


# ---------------------------------------------------------------- inline Markdown

_ESC = "\u0000{}\u0000"


def latex_to_html(src: str) -> str:
    """Turn the small amount of LaTeX the document uses into readable HTML."""
    s = src.strip()
    s = re.sub(r"\\text\{([^}]*)\}", r"\1", s)
    s = re.sub(r"\\operatorname\{([^}]*)\}", r"\1", s)
    s = s.replace("\\left", "").replace("\\right", "")
    s = s.replace("\\times", "×").replace("\\cdot", "·").replace("\\,", " ").replace("\\ ", " ")
    s = re.sub(r"\\frac\{([^}]*)\}\{([^}]*)\}", r"\1 / \2", s)
    s = html.escape(s, quote=False)
    s = re.sub(r"\^\{([^}]*)\}", r"<sup>\1</sup>", s)
    s = re.sub(r"\s+", " ", s)
    return s


class Inline:
    def __init__(self, chapter_links: dict[str, str]):
        # "the Materials tab" -> link to that chapter
        names = sorted(chapter_links, key=len, reverse=True)
        self.chapter_links = chapter_links
        self.tab_re = re.compile(
            r"\b(the )?(" + "|".join(re.escape(html.escape(n, quote=False)) for n in names) + r") tab\b"
        ) if names else None

    def __call__(self, s: str) -> str:
        s = html.unescape(s)
        saved: list[str] = []

        def keep(text: str) -> str:
            saved.append(text)
            return _ESC.format(len(saved) - 1)

        s = re.sub(r"\\([\\`*_\[\]{}()#+\-.!|>~ ])", lambda m: keep(html.escape(m.group(1), quote=False)), s)
        s = re.sub(r"`([^`]+)`", lambda m: keep("<code>" + html.escape(m.group(1), quote=False) + "</code>"), s)

        def link(m: re.Match) -> str:
            text, url = m.group(1), m.group(2).strip()
            inner = self._emph(html.escape(text, quote=False))
            if url.startswith("#"):
                return keep(f'<span class="ref">{inner}</span>')
            if not re.match(r"^https?://", url):
                return keep(inner)
            return keep(f'<a class="ext" href="{html.escape(url)}" target="_blank" rel="noopener">{inner}</a>')

        s = re.sub(r"\[([^\]]+)\]\(([^)\s]+)\)", link, s)
        s = html.escape(s, quote=False)
        s = self._emph(s)
        if self.tab_re:
            def xref(m: re.Match) -> str:
                name = html.unescape(m.group(2))
                cid = self.chapter_links.get(name)
                if not cid:
                    return m.group(0)
                return f'{m.group(1) or ""}<a class="xref" href="#{cid}" data-go="{cid}">{m.group(2)}</a> tab'
            s = self.tab_re.sub(xref, s)
        for _ in range(3):
            s = re.sub("\u0000(\\d+)\u0000", lambda m: saved[int(m.group(1))], s)
        return s

    @staticmethod
    def _emph(s: str) -> str:
        s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
        s = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"<em>\1</em>", s)
        s = re.sub(r"(?<![\w_])_(?!\s)(.+?)(?<!\s)_(?![\w_])", r"<em>\1</em>", s)
        return s


def plain(html_text: str) -> str:
    return html.unescape(re.sub(r"<[^>]+>", "", html_text)).strip()


# ---------------------------------------------------------------- block Markdown

LIST_RE = re.compile(r"^(\s*)([-*+]|\d+[.)])\s+(.*)$")
TABLE_SEP_RE = re.compile(r"^\s*\|?\s*:?-{3,}")
EMBED_RE = re.compile(r"^\[embedded content:\s*(.*?)\\?\]\s*$")
# Drawn plates for the design document's embedded diagrams, keyed by the placeholder's title (book.json "diagrams").
DIAGRAMS: dict = {}


class Chapter:
    def __init__(self, conf: dict, text: str, inline: Inline, ids: "IdMaker"):
        self.conf = conf
        self.id = conf["id"]
        self.inline = inline
        self.ids = ids
        self.sections: list[dict] = []
        self.terms: list[tuple[str, str]] = []  # (term html-free, anchor id)
        self.html = self.render(text)

    # -- helpers
    def anchor(self) -> str:
        return self.ids.next(self.id)

    def add_term(self, term: str, aid: str) -> None:
        self.terms.append((term, aid))

    def render(self, text: str) -> str:
        lines = html.unescape(text).replace("\r\n", "\n").split("\n")
        out: list[str] = []
        i, n = 0, len(lines)
        started = False
        while i < n:
            line = lines[i]
            st = line.strip()
            if not st:
                i += 1
                continue
            # Drop the document title and byline at the head of a tab.
            if not started and (re.match(r"^#\s", st) or re.match(r"^[A-Z][a-z]{2} \d{1,2}, \d{4} · ", st)):
                i += 1
                continue
            started = True
            if st.startswith("```"):
                lang = st[3:].strip().lower()
                body = []
                i += 1
                while i < n and not lines[i].strip().startswith("```"):
                    body.append(lines[i])
                    i += 1
                i += 1
                if lang in ("latex", "tex", "math"):
                    out.append(f'<p class="formula">{latex_to_html(" ".join(body))}</p>')
                else:
                    out.append("<pre>" + html.escape("\n".join(body), quote=False) + "</pre>")
                continue
            m = re.match(r"^(#{1,6})\s+(.*)$", st)
            if m:
                level = max(2, len(m.group(1)))
                level = min(level, 4)
                text_html = self.inline(m.group(2).strip())
                aid = self.anchor()
                if level in (2, 3):
                    self.sections.append({"id": aid, "title": plain(text_html), "lvl": level})
                self.add_term(plain(text_html), aid)
                out.append(f'<h{level} id="{aid}">{text_html}</h{level}>')
                i += 1
                continue
            em = EMBED_RE.match(st)
            if em:
                cap = em.group(1).replace("\\", "")
                title, _, rest = cap.partition("·")
                drawn = DIAGRAMS.get(title.strip().lower())
                if drawn:  # a plate drawn for this placeholder (book.json "diagrams", #69)
                    out.append(
                        f'<figure class="figure-plate">{(HERE / drawn["file"]).read_text(encoding="utf-8").strip()}'
                        f'<figcaption><span class="fig-title">Figure: {html.escape(title.strip().capitalize())}</span>'
                        f'<span class="fig-sub">{html.escape(drawn.get("sub", rest.strip()))}</span></figcaption></figure>'
                    )
                    i += 1
                    continue
                out.append(
                    '<figure class="figure-note"><div class="fig-mark" aria-hidden="true"></div>'
                    f'<figcaption><span class="fig-title">Figure: {html.escape(title.strip().capitalize())}</span>'
                    f'<span class="fig-sub">{html.escape(rest.strip())}</span>'
                    '<span class="fig-where">The live diagram is in the design document.</span></figcaption></figure>'
                )
                i += 1
                continue
            if st.startswith("|") and i + 1 < n and TABLE_SEP_RE.match(lines[i + 1]):
                rows = [st]
                i += 2
                while i < n and lines[i].strip().startswith("|"):
                    rows.append(lines[i].strip())
                    i += 1
                out.append(self.table(rows))
                continue
            if LIST_RE.match(line):
                block = []
                while i < n and (lines[i].strip() == "" or LIST_RE.match(lines[i]) or lines[i].startswith("  ")):
                    if lines[i].strip() == "":
                        # a blank line ends the list unless another item follows
                        j = i + 1
                        if j < n and LIST_RE.match(lines[j]):
                            i += 1
                            continue
                        break
                    block.append(lines[i])
                    i += 1
                out.append(self.list_html(block))
                continue
            para = [st]
            i += 1
            while i < n and lines[i].strip() and not (
                lines[i].strip().startswith(("#", "|", "```")) or LIST_RE.match(lines[i])
            ):
                para.append(lines[i].strip())
                i += 1
            out.append(f"<p>{self.inline(' '.join(para))}</p>")
        return "\n".join(out)

    def list_html(self, lines: list[str]) -> str:
        items: list[tuple[int, str, str]] = []  # indent, marker, text
        for ln in lines:
            m = LIST_RE.match(ln)
            if m:
                items.append((len(m.group(1).expandtabs(4)), m.group(2), m.group(3)))
            elif items:
                ind, mk, tx = items[-1]
                items[-1] = (ind, mk, tx + " " + ln.strip())

        def build(start: int, indent: int) -> tuple[str, int]:
            ordered = items[start][1][0].isdigit()
            tag = "ol" if ordered else "ul"
            attrs = ""
            if ordered:
                first = int(re.match(r"\d+", items[start][1]).group(0))
                if first != 1:
                    attrs = f' start="{first}"'
            parts: list[str] = []
            k = start
            while k < len(items) and items[k][0] >= indent:
                ind, mk, tx = items[k]
                if ind > indent:
                    sub, k = build(k, ind)
                    if parts:
                        parts[-1] = parts[-1][:-5] + sub + "</li>"
                    continue
                cls = ""
                box = re.match(r"^\[( |x|X)\]\s+(.*)$", tx)
                if box:
                    done = box.group(1).lower() == "x"
                    tx = box.group(2)
                    cls = ' class="task done"' if done else ' class="task"'
                parts.append(f"<li{cls}>{self.inline(tx)}</li>")
                k += 1
            return f"<{tag}{attrs}>" + "".join(parts) + f"</{tag}>", k

        html_out, k = build(0, items[0][0]) if items else ("", 0)
        rest = ""
        while k < len(items):
            more, k = build(k, items[k][0])
            rest += more
        return html_out + rest

    def table(self, rows: list[str]) -> str:
        def cells(r: str) -> list[str]:
            r = r.strip()
            if r.startswith("|"):
                r = r[1:]
            if r.endswith("|") and not r.endswith("\\|"):
                r = r[:-1]
            return [c.strip() for c in re.split(r"(?<!\\)\|", r)]

        head = cells(rows[0])
        body = [cells(r) for r in rows[1:]]
        ncol = len(head)
        perk_table = any("capstone" in h.lower() for h in head)
        cls = "wide" if ncol >= 6 else ("mid" if ncol >= 4 else "")
        out = [f'<table class="{cls}" data-cols="{ncol}"><thead><tr>']
        out += [f"<th>{self.inline(h)}</th>" for h in head]
        out.append("</tr></thead><tbody>")
        for row in body:
            row = (row + [""] * ncol)[:ncol]
            first = self.inline(row[0])
            aid = self.anchor()
            term = plain(first)
            if index_worthy(term):
                self.add_term(term, aid)
            if perk_table:
                for c in row[1:]:
                    pm = re.match(r"^([A-Z][\w'’+\- ]{2,28}?)(?:\+)?:\s", plain(self.inline(c)))
                    if pm:
                        self.add_term(pm.group(1).strip(), aid)
            out.append(f'<tr id="{aid}">' + "".join(f"<td>{self.inline(c)}</td>" for c in row) + "</tr>")
        out.append("</tbody></table>")
        return "".join(out)


STOP_TERMS = {
    "none", "yes", "no", "before", "now", "what", "other", "all", "any", "everything", "nothing",
    "step", "act", "tier", "role", "notes", "source", "where", "who", "when",
}


def index_worthy(term: str) -> bool:
    t = term.strip()
    if len(t) < 3 or len(t) > 48:
        return False
    if re.match(r"^[\d\W]", t):
        return False
    if t.lower() in STOP_TERMS:
        return False
    if t.count(" ") > 6:
        return False
    return True


class IdMaker:
    def __init__(self):
        self.n = 0

    def next(self, prefix: str) -> str:
        self.n += 1
        return f"{prefix}-{self.n}"


def sort_key(term: str) -> str:
    t = term.lower()
    t = re.sub(r"^(the|a|an)\s+", "", t)
    t = re.sub(r"^[^a-z0-9]+", "", t)
    return t


def build_index(chapters: list[Chapter]) -> list[dict]:
    merged: dict[str, dict] = {}
    for ch in chapters:
        for term, aid in ch.terms:
            term = term.rstrip(".:").strip()
            if not term:
                continue
            key = term.lower()
            ent = merged.setdefault(key, {"t": term, "r": []})
            if aid not in ent["r"]:
                ent["r"].append(aid)
    entries = sorted(merged.values(), key=lambda e: (sort_key(e["t"]), e["t"]))
    return entries


# ---------------------------------------------------------------- main

def data_uri(path: Path) -> str:
    mime = {".jpg": "image/jpeg", ".jpeg": "image/jpeg", ".png": "image/png", ".webp": "image/webp"}[path.suffix.lower()]
    return f"data:{mime};base64," + base64.b64encode(path.read_bytes()).decode()


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--book", default=str(HERE / "book.json"))
    ap.add_argument("--out", default=str(HERE / "dist" / "encyclopedia.html"))
    ap.add_argument("--check", action="store_true", help="print a report of what was built")
    ap.add_argument("--reference", action="store_true",
                    help="skip the player pass: keep the skill, perk and feat names (#741)")
    args = ap.parse_args()

    book = json.loads(Path(args.book).read_text())
    DIAGRAMS.update(book.get("diagrams", {}))
    src_dir = HERE / book.get("src", "src")

    confs = list(book["chapters"])
    known = {c["file"] for c in confs}
    # A tab that appeared in the document but is not in book.json still goes in, at the end.
    for extra in sorted(src_dir.glob("*.md")):
        if extra.name not in known:
            stem = extra.stem.replace("-", " ").capitalize()
            print(f"note: {extra.name} is not in book.json; adding it as a chapter called {stem!r}", file=sys.stderr)
            confs.append({"id": re.sub(r"[^a-z0-9]+", "-", extra.stem.lower()), "file": extra.name, "tab": stem, "title": stem})

    chapter_links = {c["tab"]: c["id"] for c in confs}
    inline = Inline(chapter_links)
    ids = IdMaker()
    chapters: list[Chapter] = []
    named = None if args.reference else player.mention_re()
    left: list[str] = []  # the player pass's misses and what is still named
    for c in confs:
        p = src_dir / c["file"]
        if not p.exists():
            print(f"warning: {p} is missing; skipping chapter {c['id']}", file=sys.stderr)
            continue
        text = p.read_text(encoding="utf-8")
        if named:
            text, miss = player.apply(book.get("player", {}), c["file"], text)
            left += [f"{c['file']}: no match for {m}" for m in miss]
            left += [f"{c['file']}:{n}: names {w!r}" for n, w in player.mentions(text, named)]
        chapters.append(Chapter(c, prose(text), inline, ids))

    plates = []
    for pl in book.get("plates", []):
        img = HERE / pl["image"]
        plates.append({k: v for k, v in pl.items() if k != "image"} | {"src": data_uri(img)})

    built = dt.date.today()
    data = {
        "meta": {k: v for k, v in book.items() if k not in ("chapters", "plates", "src", "player")}
        | {"built": built.isoformat(), "builtLong": f"{built.day} {built.strftime('%B %Y')}"},
        "chapters": [
            {
                "id": ch.id,
                "num": i + 1,
                "tab": ch.conf.get("tab", ch.conf["title"]),
                "title": ch.conf["title"],
                "subtitle": ch.conf.get("subtitle", ""),
                "sections": ch.sections,
                "html": ch.html,
            }
            for i, ch in enumerate(chapters)
        ],
        "plates": plates,
        "index": build_index(chapters),
    }
    payload = json.dumps(data, ensure_ascii=False, separators=(",", ":")).replace("</", "<\\/")
    # the template's /*@include FILE*/ lines take the partials beside it (book.css, book-*.js), inlined whole
    template = re.sub(r"^/\*@include ([\w.-]+)\*/\n", lambda m: (HERE / m.group(1)).read_text(encoding="utf-8"),
                      (HERE / "template.html").read_text(encoding="utf-8"), flags=re.M)
    if DIAGRAMS:  # the plates' styles, kept out of the template
        template = template.replace("</style>", (HERE / "plates" / "diagrams" / "diagrams.css").read_text(encoding="utf-8") + "</style>", 1)
    page = template.replace("/*__BOOK_DATA__*/{}", payload).replace("__BOOK_TITLE__", html.escape(book["title"]))
    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(page, encoding="utf-8")

    if args.check:
        print(f"wrote {out} ({out.stat().st_size / 1024:.0f} KB)")
        for ch in chapters:
            print(f"  {ch.id:24} {len(ch.html) / 1024:6.0f} KB  {len(ch.sections):3} sections  {len(ch.terms):4} index refs")
        print(f"  index: {len(data['index'])} entries; plates: {len(plates)}")
        print("reference build: skill and perk names kept" if args.reference else
              f"player build: {len(left)} skill or perk mentions or stale edits left")
        for line in left:
            print(f"  {line}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
