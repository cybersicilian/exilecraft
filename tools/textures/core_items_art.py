"""The legend helpers the ASCII item sprites share (core_items.py, frontier_items.py, wild_items.py)."""
from __future__ import annotations

Legend = dict[str, tuple[str, int]]


def pal(material: str, chars: str) -> Legend:
    """Map chars[i] -> (material, shade i)."""
    return {c: (material, i) for i, c in enumerate(chars) if c != "_"}


DIGITS = "0123456"
