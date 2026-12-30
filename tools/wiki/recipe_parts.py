"""Small, content-addressed ingredient lists shared by all uses of a slot.

A grid square represents a predicate, even when there's just one match. Preserve
the complete tags and the recipe's accepted subset separately, as in the graph.
"""
from __future__ import annotations

import hashlib
import json
import re
from html import escape
from pathlib import Path
from typing import Callable

from recipe_chain import RecipeIndex, keys, label


TAG = re.compile(r"(?<![\w/])#([a-z0-9_.-]+:[a-z0-9_./-]*[a-z0-9_-])")
# Only transform visible copy. Consume complete links and controls even when
# they contain nested text or an icon. Keep literal examples and metadata intact.
TEXT = re.compile(
    r"<!--.*?-->|<(a|button|code|pre|script|style|svg|select|label|textarea|h[1-6]|nav)\b[^>]*>.*?</\1>"
    r"|<[^>]*>|[^<]+", re.S | re.I)


def map_text(markup: str, transform: Callable[[str], str]) -> str:
    return TEXT.sub(lambda m: m[0] if m[0].startswith("<") else transform(m[0]), markup)


def choices(slot: dict) -> bool:
    return bool(slot.get("tag") or slot.get("tags") or slot.get("ft") or
                len(slot.get("o") or []) > 1 or len(slot.get("fo") or []) > 1)


def signature(slot: dict) -> tuple:
    """Repeated squares can share one counted ingredient in the recipe."""
    return (tuple(keys(slot)), slot.get("ft"), slot.get("tag"), tuple(slot.get("tags", ())), bool(slot.get("all")))


def tag_label(tag: str) -> str:
    parts = tag.partition(":")[2].split("/")
    if parts[0] in ("tools", "foods", "crops") and len(parts) > 1:
        parts = parts[1:]
    return " ".join(reversed(parts)).replace("_", " ").title() or tag


class IngredientControls:
    def __init__(self, site):
        self.site = site
        self.index = RecipeIndex(site)
        self.bundles: dict[int | str, tuple[str, str]] = {}

    def bundle(self, i: int) -> str:
        """Send just this slot's members on first use. Include names in the cache key."""
        if i not in self.bundles:
            choices, names, intersect = self.index.slots[i]
            local: dict[int, int] = {}

            def indices(rows):
                return [local.setdefault(j, len(local)) for j in rows]

            allowed = indices(choices)
            tags = [(name, indices(ids)) for name, ids in (self.index.tags[n] for n in names)]
            items = [self.index.items[j][:4] for j in local]
            self.save(i, [items, allowed, tags, intersect])
        return self.bundles[i][0]

    def save(self, token, rows) -> None:
        data = json.dumps(rows, ensure_ascii=False, separators=(",", ":"))
        self.bundles[token] = hashlib.sha256(data.encode()).hexdigest()[:16], data

    def reference(self, name: str) -> str:
        registry = self.site.w.get("reference_tags", {}).get(name)
        if not registry:
            return self.site.tag_link(name)
        kind, members = registry
        if name not in self.bundles:
            rows = []
            for rid in members:
                page = self.site.by_id.get(rid)
                if not page or page["k"] != kind:
                    page = {}
                title = page.get("t") or rid.partition(":")[2].replace("_", " ").title()
                rows.append((rid, title, self.site.icon(page.get("sp")) or "", page.get("s", "")))
            rows.sort(key=lambda row: (row[1].casefold(), row[0]))
            ids = list(range(len(rows)))
            self.save(name, [rows, ids, [(name, ids)], 0, kind])
        key = self.bundles[name][0]
        return (f'<button type="button" class="tag-open" data-choices="{key}" data-tag="{escape(name)}" '
                f'aria-label="View #{escape(name)} ({len(members)})" aria-haspopup="dialog">'
                f'<strong>{escape(name)}</strong><span class="tag-size">{len(members):,}</span></button>')

    def prose(self, markup: str) -> str:
        if "#" not in markup:
            return markup

        return map_text(markup, lambda value: TAG.sub(lambda m: self.reference(m[1]), value))

    def write(self, out: Path) -> None:
        # External scripts also work in a downloaded, file:// copy of the wiki.
        root = out / "ingredients"
        root.mkdir(exist_ok=True)
        for key, data in self.bundles.values():
            (root / (key + ".js")).write_text(f'window.recipeMembers("{key}",{data});\n', encoding="utf-8")

    def controls(self, slot: dict, pos: int | None = None, square: str = "") -> str:
        i = self.index.input(slot)[0]
        allowed, names, intersect = self.index.slots[i]
        tags = [(t.lstrip("~"), ids) for t, ids in (self.index.tags[n] for n in names)]
        attrs = f'data-choices="{self.bundle(i)}" aria-haspopup="dialog"'
        if pos is not None:
            attrs += f' data-pos="{pos}"'
        quantity = slot.get("n", 1)
        qty = f'{quantity} mB ' if slot.get("fl") else f'{quantity} × ' if quantity != 1 else ""
        if qty:
            attrs += f' data-amount="{escape(qty.rstrip())}"'
        if square:
            text = (" and " if intersect else " or ").join("#" + name for name, _ in tags)
            text = text or f"{len(allowed)} ingredient choices"
            tag = f' data-tag="{escape(tags[0][0])}"' if len(tags) == 1 else " data-tags" if tags else ""
            cycle = self.site.cycle(slot.get("o", []))
            return (f'<button type="button" class="gs" {attrs}{tag}{cycle} '
                    f'aria-label="{escape(qty + text)}">{square}</button>')
        buttons = []
        for name, ids in tags:
            text = tag_label(name)
            buttons.append(f'<button type="button" class="tag-open" {attrs} data-tag="{escape(name)}" '
                           f'aria-label="{escape(qty + text)} · #{escape(name)} ({len(ids)})">'
                           f'<strong>{escape(text)}</strong><span class="tag-size">{len(ids):,}</span></button>')
        body = (" &amp; " if intersect else " / ").join(buttons)
        if not tags or set(allowed).difference(*(ids for _, ids in tags)):
            text = "All Choices" if tags else self.index.items[allowed[0]][1] if allowed else "No Matches"
            body += (" / " if body else "") + (
                f'<button type="button" class="tag-open choice-swap" {attrs}>{escape(text)}'
                f'<span class="tag-size">{len(allowed):,}</span></button>')
        if qty:
            body = f'<span class="part-qty">{escape(qty.rstrip())}</span> ' + body
        return body

    def item(self, slot: dict, *, result=False, grid=False, big=False, pos=None) -> str:
        site = self.site
        fluid = slot.get("fl")
        key = fluid or next(iter(slot.get("o") or []), "")
        info = site.info(key)
        name = label(site.w.get("fluids", {}).get(fluid, info["t"]) if fluid else info["t"])
        if name.islower() and key not in site.by_id and not site.w["items"].get(key, {}).get("t"):
            name = name.title()
        if not key:
            name = tag_label(slot.get("tag", "")) or "Unknown Input"
        if variant := slot.get("variant"):
            name += " (" + variant.partition(":")[2].replace("_", " ").title() + ")"
        sp = site.w.get("fluid_icons", {}).get(fluid) if fluid else info["sp"]
        n = slot.get("n")
        qty = f"{n} mB " if fluid and n else f"{n} × " if n and n != 1 else ""
        text = escape(qty + name)
        if grid:
            inner = site.slot(sp, name, info["k"], None if fluid else n, "big" if big else "")
            if choices(slot):
                return self.controls(slot, pos, inner)
            attrs = f'class="gs" aria-label="{text}"'
        else:
            if qty and not fluid:
                text = f'<b class="recipe-qty">{escape(str(n))}×</b> {escape(name)}'
            inner = site.slot(sp, name, info["k"]) + f"<span>{text}</span>"
            attrs = 'class="il part"'
        if result:
            return f'<span {attrs}>{inner}</span>'
        if info["s"] in site.by_slug:
            return f'<a {attrs} href="{site.href(info["s"])}">{inner}</a>'
        focus = ' tabindex="0"' if grid else ""
        return f'<span {attrs}{focus}>{inner}</span>'

    def parts(self, inputs: list) -> str:
        parts = [self.controls(s, i) if choices(s) else self.item(s) for i, s in enumerate(inputs)]
        return '<span class="recipe-parts">' + "".join(f"<span>{part}</span>" for part in parts) + "</span>"
