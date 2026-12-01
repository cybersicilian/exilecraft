"""Shared writer for the pack's in-game books: a vanilla written book whose pages are translatable.

A book is a title, an author, a lore line and a list of (page title, page body). Each page becomes two lang lines,
<prefix>.<n>.title and <prefix>.<n>, and the book stack refers to them, so editing the text and rebuilding updates
books players already hold (the page count is fixed when a book is made).

Used by gen_survivalist_guide.py (a library shelf) and gen_bug_bible.py (a crafting result and a library shelf).
"""
import json
import sys
from dataclasses import dataclass
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
CORE_RES = REPO / "mods/exile-core/src/main/resources"
CORE_LANG = CORE_RES / "assets/exile_core/lang/en_us.json"

# A vanilla page fits about 14 lines of 19 characters.
PAGE_LIMIT = 230
TITLE_LIMIT = 32  # a written book's title is plain text, at most 32 characters
PAGE_COUNT_LIMIT = 100


@dataclass(frozen=True)
class Book:
    prefix: str  # lang key prefix, e.g. exile_core.guide.survivalist
    title: str
    author: str
    lore: str
    pages: list[tuple[str, str]]

    def lang_lines(self) -> dict[str, str]:
        if len(self.title) > TITLE_LIMIT:
            sys.exit(f"{self.prefix}: title is {len(self.title)} characters; at most {TITLE_LIMIT}")
        if len(self.pages) > PAGE_COUNT_LIMIT:
            sys.exit(f"{self.prefix}: {len(self.pages)} pages; a written book holds at most {PAGE_COUNT_LIMIT}")
        out: dict[str, str] = {}
        for n, (title, body) in enumerate(self.pages, 1):
            if len(body) > PAGE_LIMIT:
                sys.exit(f"{self.prefix} page {n} ({title}) is {len(body)} characters; keep it under {PAGE_LIMIT}")
            out[f"{self.prefix}.{n}.title"] = title
            out[f"{self.prefix}.{n}"] = body
        out[f"{self.prefix}.lore"] = self.lore
        return out

    def stack(self) -> dict:
        """The book as an item stack JSON (as library shelves, starter kits and recipe results take it)."""
        pages = []
        for n in range(1, len(self.pages) + 1):
            page = ["", {"translate": f"{self.prefix}.{n}.title", "bold": True}, "\n\n",
                    {"translate": f"{self.prefix}.{n}"}]
            pages.append(json.dumps(page, separators=(",", ":")))  # pages are components stored as JSON text
        return {
            "id": "minecraft:written_book",
            "count": 1,
            "components": {
                "minecraft:written_book_content": {
                    "title": self.title, "author": self.author, "generation": 0, "resolved": True, "pages": pages,
                },
                "minecraft:lore": [json.dumps({"translate": f"{self.prefix}.lore", "italic": True, "color": "gray"})],
            },
        }


def lang_with(book: Book, lang_path: Path = CORE_LANG) -> str:
    """The lang file's text with this book's lines replaced (stale lines under its prefix dropped)."""
    lang = json.loads(lang_path.read_text())
    lines = book.lang_lines()
    kept = {k: v for k, v in lang.items() if not (k.startswith(book.prefix + ".") and k not in lines)}
    kept.update(lines)
    return json.dumps(kept, indent=2, ensure_ascii=False) + "\n"


def to_json(data: object) -> str:
    return json.dumps(data, indent=2, ensure_ascii=False) + "\n"


def write_or_check(outputs: dict[Path, str], script: str) -> None:
    """Write each output, or with --check exit non-zero if any is stale."""
    if "--check" in sys.argv:
        stale = [p for p, text in outputs.items() if not p.exists() or p.read_text() != text]
        for p in stale:
            print(f"stale: {p.relative_to(REPO)}")
        print("up to date" if not stale else f"run {script}")
        sys.exit(1 if stale else 0)
    for p, text in outputs.items():
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)
        print(f"wrote {p.relative_to(REPO)}")
