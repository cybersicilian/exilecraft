"""Inline GUI art uses the same texture keys and hashed image files as article icons."""
from __future__ import annotations

import re
from html import escape, unescape
from typing import Callable, TYPE_CHECKING

if TYPE_CHECKING:
    from views import Site

TOKEN = re.compile(r'<span data-symbol="([a-z0-9_.:/-]+)"></span>')


def gui(path: str) -> dict[str, str]:
    return {"i": "exile_core:gui/sprites/" + path}


def mark(path: str) -> str:
    """Generate a decorative symbol beside its visible name, before the icon cache is built."""
    return f'<span data-symbol="{escape(gui(path)["i"])}"></span>'


def resolve(text: str, icon: Callable[[dict[str, str]], str | None]) -> str:
    if "data-symbol=" not in text:
        return text

    def image(match: re.Match) -> str:
        name = icon({"i": match[1]})
        if not name:
            return ""
        return f'<img class="symbol" width="16" height="16" src="icons/{name}" alt="" loading="lazy" decoding="async">'

    return TOKEN.sub(image, text)


def heading_icons(site: Site, body: str) -> str:
    """Match the Field Guide's headings by skill and perk. Ignore emphasis and any links around the names."""
    prefix = gui("ledger/skill/")["i"]
    skills = {p["t"]: p for p in site.cats.get("Skills", [])}
    owner = None

    def label(match: re.Match) -> str:
        nonlocal owner
        tag, content = match.groups()
        name = unescape(re.sub("<[^>]*>", "", content)).partition(" · ")[0]
        if tag == "summary":
            owner = skills.get(name)
        if not owner or ('<a href="' in content and not content.startswith(f'<a href="{site.href(owner["s"])}')):
            return match[0]
        spec = owner.get("sp") or {}
        key = spec.get("i", "")
        if tag == "h3":
            perk = owner.get("perk_art", {}).get(name)
            if not key.startswith(prefix) or not perk:
                return match[0]
            spec = gui(f"perk/{key.removeprefix(prefix)}/{perk}")
        icon = site.icon(spec)
        if not icon:
            return match[0]
        return f'<{tag} data-pic="{escape(icon.removesuffix(".png"))}">{content}</{tag}>'

    return re.sub(r"<(summary|h3)>(.*?)</\1>", label, body, flags=re.S)
