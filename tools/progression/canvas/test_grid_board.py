"""grid_board: a grid's items read back as the cells they were placed in, and a sketch read as proposals.

    python3 -m unittest discover -s tools/progression/canvas -p 'test_*.py'
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(__file__))
from grid_board import Grid, bind, diff, locate, place  # noqa: E402


def published(grid: Grid) -> list[dict]:
    """The board Office's column layout would draw: each column's items stacked in order."""
    out, n = [], {}
    for k, item in enumerate(grid.items()):
        c = item["column"]
        r = n.get(c, 0)
        n[c] = r + 1
        x, y = place(c, r)
        out.append({"id": f"i{k}", "kind": item["kind"], "x": x, "y": y, "width": 200, "height": 120, "text": item["text"]})
    return out


class GridBoardTest(unittest.TestCase):
    def setUp(self):
        self.g = Grid(["Rows", "Act 0", "Act 1"], ["Boss", "Make"])
        self.g.put("boss:0", 1, 0, "Wake")
        self.g.put("make:0", 1, 1, "Knap flint")
        self.g.put("make:1", 2, 1, "Press brass")
        self.items = published(self.g)
        self.bound = bind(self.g, self.items)

    def test_every_cell_binds(self):
        self.assertEqual(len(self.bound), 6)

    def test_untouched_board_proposes_nothing(self):
        self.assertEqual(diff(self.g, self.bound, self.items), [])

    def test_locate_rounds_to_the_nearer_cell(self):
        self.assertEqual(locate(*place(2, 1)), (2, 1))
        self.assertEqual(locate(place(2, 1)[0] + 90, place(2, 1)[1] - 60), (2, 1))

    def test_a_sketch_reads_as_proposals(self):
        items = [dict(i) for i in self.items]
        knap = next(i for i in items if i["id"] == self.bound["make:0"])
        knap["x"], knap["y"] = place(2, 1)                        # moved to Act 1
        brass = next(i for i in items if i["id"] == self.bound["make:1"])
        brass["text"] = "Press brass and bronze"                   # reworded
        items = [i for i in items if i["id"] != self.bound["boss:0"]]   # taken off
        x, y = place(2, 0)
        items.append({"id": "new", "kind": "sticky", "x": x + 30, "y": y + 10, "width": 200, "height": 120, "text": "A bell boss"})
        items.append({"id": "c", "kind": "connector", "from": {"item": "new"}, "to": {"item": brass["id"]}})
        got = {p["change"]: p for p in diff(self.g, self.bound, items)}
        self.assertEqual(set(got), {"move", "edit", "remove", "add", "link"})
        self.assertEqual((got["move"]["was_column"], got["move"]["column"]), ("Act 0", "Act 1"))
        self.assertEqual((got["add"]["column"], got["add"]["row"], got["add"]["text"]), ("Act 1", "Boss", "A bell boss"))
        self.assertEqual(got["remove"]["key"], "boss:0")
        self.assertEqual((got["link"]["from_text"], got["link"]["to_text"]), ("A bell boss", "Press brass and bronze"))


if __name__ == "__main__":
    unittest.main()
