"""A small gzip-NBT writer, the other half of templates.py's reader, and a structure-template (.nbt) builder on it.

No third-party packages. Python values map to tags by the `Tag` wrappers below or by type: dict -> compound,
str -> string, int -> int, float -> double, list of ints wrapped in `IntList` -> list of ints, other lists -> a list
of their first element's tag.

    write_template(path, size=(x, y, z), blocks=[((x, y, z), "minecraft:stone", {"facing": "north"}), ...])
"""
from __future__ import annotations

import gzip
import struct
from pathlib import Path
from typing import Iterable

DATA_VERSION = 3955  # Minecraft 1.21.1

Props = dict[str, str]
Placed = tuple[tuple[int, int, int], str, Props]


class IntList(list):
    """A list written as TAG_List of TAG_Int (template `size` and `pos`)."""


def _tag_of(value: object) -> int:
    if isinstance(value, dict):
        return 10
    if isinstance(value, str):
        return 8
    if isinstance(value, bool) or isinstance(value, int):
        return 3
    if isinstance(value, float):
        return 6
    if isinstance(value, list):
        return 9
    raise TypeError(f"no NBT tag for {type(value).__name__}")


def _str(out: list[bytes], s: str) -> None:
    raw = s.encode("utf-8")
    out.append(struct.pack(">H", len(raw)))
    out.append(raw)


def _payload(out: list[bytes], value: object) -> None:
    tag = _tag_of(value)
    if tag == 10:
        for key, inner in value.items():  # type: ignore[union-attr]
            out.append(bytes([_tag_of(inner)]))
            _str(out, key)
            _payload(out, inner)
        out.append(b"\x00")
    elif tag == 8:
        _str(out, value)  # type: ignore[arg-type]
    elif tag == 3:
        out.append(struct.pack(">i", int(value)))  # type: ignore[arg-type]
    elif tag == 6:
        out.append(struct.pack(">d", value))  # type: ignore[arg-type]
    else:
        items: list = value  # type: ignore[assignment]
        inner = 3 if isinstance(value, IntList) else (_tag_of(items[0]) if items else 0)
        out.append(bytes([inner]))
        out.append(struct.pack(">i", len(items)))
        for item in items:
            _payload(out, item)


def dump(root: dict, name: str = "") -> bytes:
    """A root compound as uncompressed NBT bytes."""
    out: list[bytes] = [b"\x0a"]
    _str(out, name)
    _payload(out, root)
    return b"".join(out)


def template(size: tuple[int, int, int], blocks: Iterable[Placed]) -> dict:
    """A structure template compound: a palette of distinct states and every block naming one."""
    palette: dict[tuple[str, tuple[tuple[str, str], ...]], int] = {}
    entries: list[dict] = []
    for pos, name, props in blocks:
        key = (name, tuple(sorted(props.items())))
        if key not in palette:
            palette[key] = len(palette)
        entries.append({"pos": IntList(pos), "state": palette[key]})
    states = []
    for (name, props), _ in sorted(palette.items(), key=lambda kv: kv[1]):
        state: dict = {"Name": name}
        if props:
            state["Properties"] = dict(props)
        states.append(state)
    return {"DataVersion": DATA_VERSION, "size": IntList(size), "palette": states, "blocks": entries,
            "entities": []}


def write_template(path: Path, size: tuple[int, int, int], blocks: Iterable[Placed]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(dump(template(size, blocks)), compresslevel=6))
