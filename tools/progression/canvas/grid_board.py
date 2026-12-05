"""A grid laid out on a whiteboard, and what a person changed on it since.

General, with no Exilecraft or Composite names in it: a `Grid` is columns and rows with a short text in each cell; it
becomes board items in the column layout Composite's Office boards use (`column` per item, stacked in order), and a
board's items read back against the grid say what was sketched: a new note, a note moved to another cell, a note
reworded, a note taken off, a connector drawn, a freehand stroke.

The column layout (Office's `addBoardItems`): an item in column c, the n-th in that column, sits at
x = X0 + c * DX, y = Y0 + n * DY, 200 by 120. Every column here carries every row, so row n is the same row in every
column and a position reads back as a (column, row) cell.
"""
from __future__ import annotations

from dataclasses import dataclass, field
from typing import Iterable, Literal, TypedDict

X0, DX, Y0, DY = 80.0, 240.0, 80.0, 140.0
NOTE_CHARS = 260  # a 200 x 120 sticky shows about this much


class BoardItemIn(TypedDict, total=False):
    """An item to add, as Office's board_add takes it."""
    kind: Literal["sticky", "text", "shape"]
    text: str
    column: int


class BoardItem(TypedDict, total=False):
    """An item as a board reads back (Office's board_items): every kind has an id; boxes have a place."""
    id: str
    kind: str
    text: str
    x: float
    y: float
    width: float
    height: float
    color: str
    points: list
    start: dict
    end: dict


@dataclass(frozen=True)
class Cell:
    """One cell: its key (stable across layouts), its column and row, and what it says on the board."""
    key: str
    column: int
    row: int
    text: str
    kind: Literal["sticky", "text"] = "sticky"


@dataclass
class Grid:
    """Named columns and rows; a cell for every (column, row), filled with `blank` where nothing was given."""
    columns: list[str]
    rows: list[str]
    cells: dict[tuple[int, int], Cell] = field(default_factory=dict)
    blank: str = "·"

    def put(self, key: str, column: int, row: int, text: str, kind: Literal["sticky", "text"] = "sticky") -> None:
        if not (0 <= column < len(self.columns) and 0 <= row < len(self.rows)):
            raise ValueError(f"{key}: cell ({column}, {row}) is outside the grid")
        self.cells[(column, row)] = Cell(key, column, row, clip(text), kind)

    def filled(self) -> list[Cell]:
        """Every cell in column-then-row order, blanks included, so each column stacks its rows in order."""
        out = []
        for c in range(len(self.columns)):
            for r in range(len(self.rows)):
                out.append(self.cells.get((c, r)) or Cell(f"blank:{c}:{r}", c, r, self.blank))
        return out

    def items(self) -> list[BoardItemIn]:
        return [{"kind": cell.kind, "text": cell.text, "column": cell.column} for cell in self.filled()]


def clip(text: str, limit: int = NOTE_CHARS) -> str:
    text = " ".join(text.split())
    return text if len(text) <= limit else text[: limit - 1].rstrip() + "…"


def place(column: int, row: int) -> tuple[float, float]:
    return X0 + column * DX, Y0 + row * DY


def locate(x: float, y: float) -> tuple[int, int]:
    """The cell a point falls in: the nearest column and row (a note dropped between two cells reads as the nearer)."""
    return round((x - X0) / DX), round((y - Y0) / DY)


def bind(grid: Grid, items: Iterable[BoardItem]) -> dict[str, str]:
    """Match a freshly published board's items to the grid's cells by place: cell key -> item id."""
    by_place = {locate(i["x"], i["y"]): i["id"] for i in items if "x" in i and i.get("kind") in ("sticky", "text")}
    return {cell.key: by_place[(cell.column, cell.row)] for cell in grid.filled() if (cell.column, cell.row) in by_place}


Change = Literal["add", "move", "edit", "remove", "link", "sketch"]


class Proposal(TypedDict, total=False):
    change: Change
    item: str
    key: str            # the bound cell, for move, edit and remove
    column: str         # where it now sits (add, move, sketch, edit)
    row: str
    was_column: str     # where it was (move)
    was_row: str
    text: str
    was_text: str
    from_text: str      # a connector's two ends (link)
    to_text: str


def diff(grid: Grid, bound: dict[str, str], items: list[BoardItem]) -> list[Proposal]:
    """What changed on the board since it was published: each change a proposal for whoever carries the grid."""
    cells = {cell.key: cell for cell in grid.filled()}
    key_of = {item_id: key for key, item_id in bound.items()}
    by_id = {i["id"]: i for i in items}

    def where(i: BoardItem) -> tuple[str, str]:
        c, r = locate(i["x"], i["y"])
        col = grid.columns[c] if 0 <= c < len(grid.columns) else f"beyond column {c}"
        row = grid.rows[r] if 0 <= r < len(grid.rows) else f"beyond row {r}"
        return col, row

    out: list[Proposal] = []
    for i in items:
        kind = i.get("kind")
        if kind in ("sticky", "text", "shape") and "x" in i:
            col, row = where(i)
            key = key_of.get(i["id"])
            if key is None:
                if (i.get("text") or "").strip() or kind == "shape":
                    out.append({"change": "add", "item": i["id"], "column": col, "row": row, "text": i.get("text", "")})
                continue
            cell = cells[key]
            now = locate(i["x"], i["y"])
            if now != (cell.column, cell.row):
                out.append({"change": "move", "item": i["id"], "key": key, "column": col, "row": row,
                            "was_column": grid.columns[cell.column], "was_row": grid.rows[cell.row], "text": i.get("text", "")})
            if " ".join((i.get("text") or "").split()) != cell.text:
                out.append({"change": "edit", "item": i["id"], "key": key, "column": col, "row": row,
                            "text": i.get("text", ""), "was_text": cell.text})
        elif kind == "connector":
            ends = [by_id.get(_end_id(i.get(side))) for side in ("from", "to")]
            out.append({"change": "link", "item": i["id"],
                        "from_text": (ends[0] or {}).get("text", "a point"), "to_text": (ends[1] or {}).get("text", "a point")})
        elif kind == "freehand" and "x" in i:
            # A stroke's points are normalised inside its box; the box's middle says where it was drawn.
            col, row = where({"x": i["x"] + i.get("width", 0) / 2 - 100, "y": i["y"] + i.get("height", 0) / 2 - 60})  # type: ignore[typeddict-item]
            out.append({"change": "sketch", "item": i["id"], "column": col, "row": row})
    present = set(by_id)
    for key, item_id in bound.items():
        if item_id not in present and not key.startswith("blank:"):
            cell = cells.get(key)
            if cell:
                out.append({"change": "remove", "item": item_id, "key": key, "column": grid.columns[cell.column],
                            "row": grid.rows[cell.row], "was_text": cell.text})
    return out


def _end_id(end: object) -> str | None:
    """A connector end names an item ({"item": id}) or is a point."""
    if isinstance(end, dict):
        for k in ("item", "id", "itemId"):
            if isinstance(end.get(k), str):
                return end[k]
    return None
