#!/usr/bin/env python3
"""Put the progression canvas on a Composite Office board, and read the board back.

Runs under the Composite engine that ships in Exo.app, which owns the journal database (a repository checkout of
Composite may be behind the database's format):

    EJ=/Applications/Exo.app/Contents/Resources/engine/bin/python3
    $EJ tools/progression/canvas/composite_bridge.py publish [--title T]   # a new board from layout.json
    $EJ tools/progression/canvas/composite_bridge.py publish --replace     # redraw board.json's board in place
    $EJ tools/progression/canvas/composite_bridge.py pull [OUT.json]       # the board's items as they are now

publish creates the board (folder Exilecraft/Design, project exilecraft), adds every cell of layout.json in Office's
column layout, reads the placed items back and binds each cell to its item id in docs/progression/canvas/board.json.
Plain publish makes a new board. --replace redraws the board board.json names, once its sketch is carried out: it keeps
the board as it stood as a named version first, then sets its items to the new layout and binds them again.
pull writes the items, flattened to {id, kind, x, y, width, height, text, ...}, to OUT.json (default
docs/progression/canvas/items.json), for progression_canvas.py diff.

Only this file knows Composite; the grid and the diff are grid_board.py and progression_canvas.py.
"""
from __future__ import annotations

import datetime
import json
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from grid_board import bind  # noqa: E402
from progression_canvas import OUT, grid_from_layout  # noqa: E402

from ejournal import config, office, office_engine  # noqa: E402  (Exo.app's engine)
from ejournal.db import connect  # noqa: E402

CLIENT = "agent:exilecraft-canvas"


def _items(con, doc_id: str) -> list[dict]:
    raw = office_engine.run("board_items", kind="board", updates=office._updates(con, doc_id))["items"]
    return [{"id": i["id"], **i.get("value", {})} for i in raw]


def publish(con, cfg, title: str, replace: str | None = None) -> dict:
    """A new board, or with `replace` (a board id) the same board redrawn after its sketch was carried out: the board
    as it stood is kept first as a named version, so a note nobody carried out can be read back from it."""
    grid = grid_from_layout(os.path.join(OUT, "layout.json"))
    if replace:
        stamp = datetime.datetime.now().strftime("%Y-%m-%d %H:%M")
        office.take_version(con, replace, "named", name=f"before redraw {stamp}", client=CLIENT)
        d = {"id": replace}
        office.edit(con, replace, "board_set_items", CLIENT, kinds=("board",), cfg=cfg, items=grid.items())
    else:
        d = office.create(con, "board", title, "Exilecraft/Design", "exilecraft", cfg=cfg)
        office.edit(con, d["id"], "board_add", CLIENT, kinds=("board",), cfg=cfg, items=grid.items())
    items = _items(con, d["id"])
    bound = bind(grid, items)
    state = {"id": d["id"], "title": title, "published": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
             "link": f"http://127.0.0.1:8765/open?route=office%2F{d['id']}", "cells": len(grid.filled()),
             "bound": bound}
    with open(os.path.join(OUT, "board.json"), "w", encoding="utf-8") as f:
        json.dump(state, f, indent=1)
        f.write("\n")
    return state


def main(argv: list[str]) -> int:
    cfg = config.load()
    con = connect(cfg.db_path)
    if argv and argv[0] == "publish":
        title = argv[argv.index("--title") + 1] if "--title" in argv else "Exilecraft: progression canvas"
        replace = None
        if "--replace" in argv:
            replace = json.load(open(os.path.join(OUT, "board.json"), encoding="utf-8"))["id"]
        s = publish(con, cfg, title, replace)
        print(f"published {s['id']}: {len(s['bound'])} of {s['cells']} cells bound; {s['link']}")
        return 0 if len(s["bound"]) == s["cells"] else 1
    if argv and argv[0] == "pull":
        state = json.load(open(os.path.join(OUT, "board.json"), encoding="utf-8"))
        out = argv[1] if len(argv) > 1 else os.path.join(OUT, "items.json")
        items = _items(con, state["id"])
        with open(out, "w", encoding="utf-8") as f:
            json.dump(items, f, indent=1, ensure_ascii=False)
            f.write("\n")
        print(f"{len(items)} item(s) from {state['id']} -> {out}")
        return 0
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
