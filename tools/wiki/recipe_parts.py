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
from tag_names import tag_label


TAG = re.compile(r"(?<![\w/])#([a-z0-9_.-]+:[a-z0-9_./-]*[a-z0-9_-])")
RESOURCE = re.compile(r"(?<![\w#:/.-])([a-z][a-z0-9_.-]*:[a-z0-9_./-]*[a-z0-9_-])(?![\w/-])")
# Only transform visible copy. Consume complete links and controls even when
# they contain nested text or an icon. Keep literal examples and metadata intact.
# Advancement descriptions already have links for their own page. Other
# templates, including element panels, need the enclosing page's normal pass.
LINKED_PREVIEW = r'<template id="about-[^"]+">.*?</template>'
TEXT = re.compile(
    LINKED_PREVIEW
    + r"|<!--.*?-->|<(a|button|code|pre|script|style|svg|select|label|textarea|h[1-6]|nav)\b[^>]*>.*?</\1>"
    # A perk name can be a station name. Its instructions still take links.
    r'|<div id="perk-[^"]+"><strong>[^<]*</strong>'
    r"|<[^>]*>|[^<]+", re.S | re.I)


def map_text(markup: str, transform: Callable[[str], str]) -> str:
    return TEXT.sub(lambda m: m[0] if m[0].startswith("<") else transform(m[0]), markup)


def choices(slot: dict) -> bool:
    return bool(slot.get("tag") or slot.get("tags") or slot.get("ft") or
                len(slot.get("o") or []) > 1 or len(slot.get("fo") or []) > 1)


def signature(slot: dict) -> tuple:
    """Repeated squares can share one counted ingredient in the recipe."""
    return (tuple(keys(slot)), slot.get("ft"), slot.get("tag"), tuple(slot.get("tags", ())), bool(slot.get("all")))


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
            tags = [(name, indices(ids), tag_label(name)) for name, ids in (self.index.tags[n] for n in names)]
            items = []
            for j in local:
                item = self.index.items[j][:4]
                hidden = self.index.hidden_item(j)
                if address := self.index.rows.get(j):
                    item += (hidden, address)
                elif hidden:
                    item += (True,)
                items.append(item)
            self.save(i, [items, allowed, tags, intersect])
        return self.bundles[i][0]

    def save(self, token, rows) -> None:
        data = json.dumps(rows, ensure_ascii=False, separators=(",", ":"))
        self.bundles[token] = hashlib.sha256(data.encode()).hexdigest()[:16], data

    def reference(self, name: str) -> str:
        if name in self.site.w.get("text_fluids", {}):
            members = self.site.w["text_fluids"][name]
            return self.controls({"ft": name, "fo": members, "fl": members[0] if members else "#" + name})
        registry = self.site.w.get("reference_tags", {}).get(name)
        if not registry:
            return self.site.tag_link(name)
        kind, members = registry
        if name not in self.bundles:
            rows = []
            for rid in members:
                page = (self.site.entities if kind == "mob" else self.site.by_id).get(rid)
                kinds = {"mob", "boss", "npc"} if kind == "mob" else {kind}
                if not page or page["k"] not in kinds:
                    page = {}
                title = page.get("t") or rid.partition(":")[2].replace("_", " ").title()
                rows.append((rid, title, self.site.icon(page.get("sp")) or "", page.get("s", "")))
            rows.sort(key=lambda row: (row[1].casefold(), row[0]))
            ids = list(range(len(rows)))
            self.save(name, [rows, ids, [(name, ids, tag_label(name, kind))], 0, kind])
        key = self.bundles[name][0]
        return (f'<button type="button" class="tag-open" data-choices="{key}" data-tag="{escape(name)}" '
                f'aria-label="{escape(tag_label(name, kind))} · #{escape(name)} ({len(members)})" aria-haspopup="dialog">'
                f'<strong>{escape(tag_label(name, kind))}</strong><span class="tag-size">{len(members):,}</span></button>')

    def named(self, text: str, pattern: re.Pattern, tag: str, quantities: dict[str, int]) -> str:
        """A guide may use a common name for the exact tag accepted by its recipe."""
        if not (members := self.site.w.get("tags", {}).get(tag)):
            return text

        def render(match):
            count = (match.groupdict().get("count") or "1").lower()
            quantity = int(count) if count.isdigit() else quantities[count]
            return self.controls({"tag": tag, "o": members, "n": quantity})

        return pattern.sub(render, text)

    def prose(self, markup: str, *, known_only=False) -> str:
        if ":" not in markup:
            return markup
        bare = self.site.w.get("bare_tags", ())
        def convert(value):
            if ":" not in value:
                return value
            if bare:
                value = RESOURCE.sub(lambda m: "#" + m[1] if m[1] in bare else m[0], value)
            def render(match):
                key = match[1]
                if known_only and not any(key in self.site.w.get(pool, {}) for pool in ("tags", "text_fluids", "reference_tags")):
                    return match[0]
                return self.reference(key)
            return TAG.sub(render, value)
        return map_text(markup, convert)

    def write(self, out: Path) -> None:
        # External scripts also work in a downloaded, file:// copy of the wiki.
        root = out / "ingredients"
        root.mkdir(exist_ok=True)
        for key, data in self.bundles.values():
            (root / (key + ".js")).write_text(f'window.recipeMembers("{key}",{data});\n', encoding="utf-8")

    def examples(self, slot: dict) -> list[str]:
        members = slot.get("o") or []
        if not self.index.hidden or len(members) < 2:
            return members
        return [item for item in members if item not in self.index.hidden] or members

    def controls(self, slot: dict, pos: int | None = None, square: str = "") -> str:
        i = self.index.input(slot)[0]
        allowed, names, intersect = self.index.slots[i]
        tags = [(t.lstrip("~"), ids) for t, ids in (self.index.tags[n] for n in names)]
        attrs = f'data-choices="{self.bundle(i)}" aria-haspopup="dialog"'
        if pos is not None:
            attrs += f' data-pos="{pos}"'
        quantity = slot.get("n", 1)
        qty = f'{quantity} mB ' if slot.get("fl") and slot.get("n") else f'{quantity} × ' if quantity != 1 else ""
        if qty:
            attrs += f' data-amount="{escape(qty.rstrip())}"'
        if square:
            text = (" and " if intersect else " or ").join(f"{tag_label(name)} · #{name}" for name, _ in tags)
            text = text or f"{len(allowed)} ingredient choices"
            tag = f' data-tag="{escape(tags[0][0])}"' if len(tags) == 1 else " data-tags" if tags else ""
            cycle = self.site.cycle(self.examples(slot))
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

    def item(self, slot: dict, *, target=None, grid=False, big=False, pos=None) -> str:
        site = self.site
        fluid = slot.get("fl")
        key = fluid or next(iter(self.examples(slot)), "")
        info = site.info("~" + key if fluid else key)
        name = label(info["t"])
        if name.islower() and key not in site.by_id and not site.w["items"].get(key, {}).get("t"):
            name = name.title()
        if not key:
            name = tag_label(slot.get("tag", "")) or "Unknown Input"
        if variant := slot.get("variant"):
            name += " (" + variant.partition(":")[2].replace("_", " ").title() + ")"
        sp = info["sp"]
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
        if not target:
            target = site.item_url("~" + key if fluid else key, info)
        if target:
            return f'<a {attrs} href="{escape(target)}">{inner}</a>'
        focus = ' tabindex="0"' if grid else ""
        return f'<span {attrs}{focus}>{inner}</span>'

    def parts(self, inputs: list) -> str:
        parts = [self.controls(s, i) if choices(s) else self.item(s) for i, s in enumerate(inputs)]
        return '<span class="recipe-parts">' + " ".join(f"<span>{part}</span>" for part in parts) + "</span>"
