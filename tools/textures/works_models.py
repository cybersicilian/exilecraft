"""The working blocks' models, set 1 (#1838), drawn facing north; the parts that move are models of their own.

Town: charter, town ledger, market stall, trade post. Kitchen and stores: cook's table, work crate, storehouse controller.
The hinges and what moves them are in Java beside each block (exile_core part/client/Moving).
"""
from __future__ import annotations

from works_kit import Element, Works, box, corners, mirror

SLOPE = -22.5  # about x: low at the front, high at the back


def charter() -> Works:
    tilt = ("x", SLOPE, (8.0, 11.0, 8.0))
    side = [box(1, 0, 2, 3, 2, 14, "post", north="end", south="end"),
            box(1, 2, 3, 3, 8, 5, "post"), box(1, 2, 11, 3, 13, 13, "post"),
            box(1, 4, 5, 3, 6, 11, "post")]
    cap = [box(-0.25, 9.75, 0.75, 1.5, 12.5, 2.5, "brass", tilt), box(-0.25, 9.75, 13.5, 1.5, 12.5, 15.25, "brass", tilt)]
    return Works(still=[*side, *mirror(side), *cap, *mirror(cap),
                        box(3, 4, 11, 13, 6, 12, "post"),
                        box(0, 10, 1, 16, 12, 15, "timber", tilt),
                        box(1, 12, 1, 15, 12.25, 15, "parchment", tilt, omit="down", up=("charter", [14, 14, 0, 0])),
                        box(10, 4, 2, 11, 9, 2.5, "crimson"), box(12, 5, 2, 13, 9, 2.5, "crimson")],
                 particle="timber")


def town_ledger() -> Works:
    tilt = ("x", SLOPE, (8.0, 10.0, 8.0))
    # the carcass stands on the floor itself (Ian, 2026-12-11: on corner nubs it read as floating)
    plinth = box(0.5, 0, 1.5, 15.5, 1, 14.5, "post")
    strap = [box(0.75, 1, 1.75, 2, 10, 3, "bar"), box(0.75, 1, 13, 2, 12, 14.25, "bar")]
    cap = [box(-0.25, 9.75, 0.75, 1.5, 12.25, 2.5, "brass", tilt)]
    return Works(
        still=[plinth, box(1, 1, 2, 15, 9, 14, "timber"), box(1, 9, 8, 15, 13, 14, "timber"),
               box(1, 9, 4, 15, 11, 8, "timber"), *strap, *mirror(strap),
               box(0, 10, 1, 16, 12, 14, "timber", tilt), *cap, *mirror(cap),
               box(0, 13, 13, 16, 14, 16, "post", west="end", east="end"),
               box(1, 0, 14, 15, 13, 15, "timber"),
               box(2, 12, 2, 14, 13, 12, "red", tilt, up=("book", [12, 10, 0, 0])),
               box(12, 14, 13.5, 14, 16, 15.5, "bar", up=("plate", [7, 7, 9, 9])),
               box(12.5, 15, 14, 13.5, 19, 14.5, "linen", ("z", 22.5, (13.0, 15.0, 14.5)))],
        parts={"drawer": [box(3, 3, 1, 13, 8, 11, "timber", north=("drawer", [0, 0, 10, 5]))],
               "page": [box(8, 13, 3, 13, 13.25, 11, "parchment", tilt)]})


def market_stall() -> Works:
    still: list[Element] = [
        box(0, 0, 8, 16, 14, 16, "timber"), box(0, 14, 7, 16, 16, 16, "board"),
        box(0, 0, 4, 16, 9, 8, "timber"), box(0, 0, 0, 16, 4, 4, "timber"),
        # two steps of trays, four to a step
        box(0, 9, 4, 16, 10, 5, "wicker"), box(0, 4, 0, 16, 5, 1, "wicker"),
    ]
    for x in (0, 5, 10, 15):
        still += [box(x, 9, 5, x + 1, 10, 7, "wicker"), box(x, 4, 1, x + 1, 5, 4, "wicker")]
    posts = [box(0, 16, 14, 2, 31, 16, "post"), box(0, 5, 2, 1, 16, 3, "post"), box(0, 16, 2, 1, 26, 3, "post")]
    roof = ("x", SLOPE, (8.0, 28.0, 8.0))
    awning: list[Element] = []
    for i in range(4):
        tex = "crimson" if i % 2 == 0 else "linen"
        awning += [box(4 * i, 27, 0, 4 * i + 4, 28.5, 8, tex, roof), box(4 * i, 27, 8, 4 * i + 4, 28.5, 16, tex, roof),
                   box(4 * i, 24.5 - i % 2, 0, 4 * i + 4, 27, 1, tex, roof)]
    return Works(still=[*still, *posts, *mirror(posts), *awning],
                 parts={"blind": [box(1, 16, 2.25, 15, 26, 2.75, "linen")]})


def trays(tex: str) -> list[Element]:
    """The two steps of a stall's trays, where MarketStallBlock's parts are."""
    out = [box(0, 9, 4, 16, 10, 5, tex), box(0, 4, 0, 16, 5, 1, tex)]
    for x in (0, 5, 10, 15):
        out += [box(x, 9, 5, x + 1, 10, 7, tex), box(x, 4, 1, x + 1, 5, 4, tex)]
    return out


def cellar_counter() -> Works:
    """The least of a trader's shops: boards over two barrels, three trays on them, a candle."""
    def barrel(x: float) -> list[Element]:
        return [box(x, 0, 4, x + 6, 10, 12, "timber", up="end"),
                box(x - 0.25, 2, 3.75, x + 6.25, 3, 12.25, "bar"), box(x - 0.25, 7, 3.75, x + 6.25, 8, 12.25, "bar")]
    rims = [box(0.5, 11, 3, 15.5, 12, 3.75, "wicker"), box(0.5, 11, 8.25, 15.5, 12, 9, "wicker")]
    rims += [box(x, 11, 3.75, x + 0.75, 12, 8.25, "wicker") for x in (0.5, 5.25, 10, 14.75)]
    return Works(still=[*barrel(1.25), *barrel(8.75), box(0, 10, 1, 16, 11, 8, "board"), box(0, 10, 8.2, 16, 11, 15, "board"), *rims,
                        box(12.5, 11, 11.5, 14.5, 11.5, 13.5, "plate"), box(13, 11.5, 12, 14, 14, 13, "linen"),
                        box(2, 11, 11, 5, 11.5, 14, "parchment")], particle="board")


def shop_counter() -> Works:
    """Half of a shop: panelled walnut, brass-edged steps, a tiled roof on turned posts. Two stand side by side."""
    still: list[Element] = [
        box(0, 0, 8, 16, 14, 16, "walnut_panel"), box(0, 14, 7, 16, 16, 16, "board"), box(0, 15, 6.75, 16, 16, 7, "brass"),
        box(0, 0, 4, 16, 9, 8, "walnut_panel"), box(0, 0, 0, 16, 4, 4, "walnut_panel"), *trays("brass")]
    posts = [box(0, 16, 14, 1.5, 31, 16, "post"), box(0, 5, 2, 1, 16, 3, "post"), box(0, 16, 2, 1, 26, 3, "post")]
    roof = ("x", SLOPE, (8.0, 28.0, 8.0))
    tiles: list[Element] = []
    for i in range(4):  # courses of tile, each lapping the one in front
        tiles += [box(0, 27 + 0.4 * (i % 2), 4 * i, 16, 28.5 + 0.4 * (i % 2), 4 * i + 4, "red", roof)]
    tiles += [box(0, 25, 0, 16, 27, 0.75, "walnut_panel", roof), box(0, 24.5, -0.25, 16, 25, 1, "brass", roof)]
    shelf = [box(1.5, 22, 13, 14.5, 23, 16, "board"), box(3, 23, 13.5, 5, 26, 15.5, "ceramic"), box(6.5, 23, 13.5, 9, 25, 15.5, "book"),
             box(11, 23, 13.5, 13, 26.5, 15.5, "ceramic")]
    return Works(still=[*still, *posts, *mirror(posts), *tiles, *shelf],
                 parts={"blind": [box(1, 16, 2.25, 15, 26, 2.75, "olive")]}, particle="walnut_panel")


def emporium_counter() -> Works:
    """A third of an emporium: dressed stone and bronze, a crimson canopy with a gilt fringe, a lamp. Three stand side by side."""
    still: list[Element] = [
        box(0, 0, 8, 16, 14, 16, "stone"), box(0, 14, 6.75, 16, 16, 16, "surface_plate"), box(0, 14.5, 6.5, 16, 15.5, 6.75, "brass"),
        box(0, 0, 4, 16, 9, 8, "stone"), box(0, 0, 0, 16, 4, 4, "stone"), box(0, 0, -0.5, 16, 1, 0, "bronze"), *trays("brass")]
    posts = [box(0, 16, 13.5, 2, 31, 16, "bronze"), box(-0.25, 16, 13.25, 2.25, 17.5, 16, "brass"), box(-0.25, 29, 13.25, 2.25, 30.5, 16, "brass"),
             box(0, 5, 1.75, 1, 16, 2.75, "bronze"), box(0, 16, 1.75, 1, 27, 2.75, "bronze"), box(-0.1, 16, 1.5, 1.25, 17, 3, "brass")]
    roof = ("x", SLOPE, (8.0, 28.0, 8.0))
    canopy = [box(0, 27, 0, 16, 28.5, 8, "crimson", roof), box(0, 27, 8, 16, 28.5, 16, "crimson", roof),
              box(0, 28.5, 0, 16, 29, 1, "brass", roof), box(0, 28.5, 7.5, 16, 29, 8.5, "brass", roof)]
    canopy += [box(2 * i, 24 - 0.75 * (i % 2), 0, 2 * i + 2, 27, 0.75, "crimson" if i % 2 else "brass", roof) for i in range(8)]
    back = [box(2, 20, 14.5, 14, 29, 15.5, "walnut_panel"), box(2, 22, 13, 14, 22.75, 14.5, "brass"), box(4, 22.75, 13.25, 6, 26, 14.5, "ceramic"),
            box(10, 22.75, 13.25, 12, 25.5, 14.5, "copper"), box(7, 22, 8, 9, 25, 10, "pane"), box(7.5, 25, 8.5, 8.5, 29, 9.5, "bronze")]
    return Works(still=[*still, *posts, *mirror(posts), *canopy, *back],
                 parts={"blind": [box(1, 16, 2, 15, 26, 2.5, "crimson")]}, particle="stone")


def trade_post() -> Works:
    strap = [box(0.75, 0, 1.75, 3, 7, 3, "bar"), box(0.75, 0, 13, 3, 7, 14.25, "bar")]
    return Works(
        still=[box(1, 0, 2, 15, 7, 14, "timber"), *strap, *mirror(strap), box(0, 7, 1, 16, 9, 15, "board"),
               box(1, 9, 9, 6, 14, 14, "timber"), box(0.75, 9, 11, 6.25, 14.25, 12, "bar"),
               box(6, 9, 11, 10, 10, 15, "brass"), box(7.5, 10, 12.5, 8.5, 15, 13.5, "brass"),
               box(10, 9, 2, 15, 11, 4, "parchment", east="end", west="end"), box(12, 8.9, 1.9, 13, 11.1, 4.1, "crimson"),
               box(3, 9, 2, 8, 9.5, 7, "wicker"), box(10, 9, 5.5, 14, 9.5, 8.5, "brass")],
        parts={"beam": [box(2, 14.5, 12.5, 14, 15.5, 13.5, "brass")],
               "pan_goods": [box(0.5, 11, 11, 4.5, 11.5, 15, "brass"), box(2.25, 11.5, 12.75, 2.75, 14.5, 13.25, "bar")],
               "pan_coins": [box(11.5, 11, 11, 15.5, 11.5, 15, "brass"), box(13.25, 11.5, 12.75, 13.75, 14.5, 13.25, "bar")]})


def cooks_table() -> Works:
    legs = corners([box(1, 0, 1, 3, 11, 3, "post"), box(0.75, 9, 0.75, 3.25, 10, 3.25, "bar")])
    return Works(
        # the shelf under the top (#1863): the bottom board and a step behind it, as the grid benches' (StationKind
        # BENCH_SHELF); what is kept there is drawn where it stands, so no pots are baked onto it
        still=[*legs, box(1, 3, 1, 15, 4, 15, "timber"), box(2, 4, 8, 14, 6, 14, "timber", up=("shelf", [2, 8, 14, 14])), box(0, 11, 0, 16, 14, 16, "board"),
               box(5, 14, 3, 14, 15, 12, "timber"),
               box(0, 6, 7, 0.5, 11, 8, "bar"), box(-0.5, 4, 6.5, 1, 6, 8.5, "plate")],
        parts={"knife": [box(1, 14, 3, 1.5, 16, 8, "plate"), box(0.75, 15, 8, 1.75, 16, 12, "post")]})


def work_crate() -> Works:
    posts = corners([box(0, 0, 0, 2, 13, 2, "post", up="end")])
    handles = [box(-0.5, 8, 5, 0.5, 9, 11, "linen"), box(-0.5, 9, 5, 0.5, 11, 6, "linen"), box(-0.5, 9, 10, 0.5, 11, 11, "linen")]
    return Works(
        still=[box(1, 0, 1, 15, 13, 15, "timber"), *posts, *handles, *mirror(handles),
               box(1, 13, 1, 15, 15, 8, "timber"), box(4, 15, 2, 12, 16, 7, "board")],
        parts={"lid": [box(1, 13, 8, 15, 15, 15, "timber"), box(7, 14, 7.75, 9, 16, 9, "brass")],
               "mark_north": [box(4, 3, 0, 12, 11, 1, "timber", north=("arrow", [0, 0, 8, 8]))],
               "mark_south": [box(4, 3, 15, 12, 11, 16, "timber", south=("arrow", [0, 0, 8, 8]))]})


def storehouse_controller() -> Works:
    frame = [box(0, 8, 7, 1, 16, 8, "post")]
    rods = [box(2, 10 + 2 * i, 7.25, 10, 10.5 + 2 * i, 7.75, "plate") for i in range(3)]
    works = Works(
        still=[box(0, 0, 8, 16, 16, 16, "timber"), box(0, 0, 1, 16, 7, 8, "timber"), box(0, 7, 0, 16, 8, 8, "board"),
               *frame, *mirror(frame), box(1, 15, 7, 15, 16, 8, "post"),
               box(1, 9, 7, 2, 15, 8, "post"), box(10, 9, 7, 11, 15, 8, "post"), box(1, 8, 7, 11, 9, 8, "post"), *rods,
               box(11, 8, 7.5, 15, 15, 8, "timber", north=("keys", [1, 0, 5, 7]))],
        parts={"bell": [box(12, 8, 3, 15, 10, 6, "brass"), box(13, 10, 4, 14, 11, 5, "plate")]})
    for i in range(3):  # each rod's beads, pushed to the left as the stores fill
        works.parts[f"beads_{i}"] = [box(7.25 + j, 9.5 + 2 * i, 6.75, 8 + j, 11 + 2 * i, 8, "red" if j % 2 else "brass")
                                     for j in range(3)]
    works.variants["formed"] = [box(2 + 5 * i, 2, 0.5, 5 + 5 * i, 7, 1, "parchment", north=("tag", [0, 0, 3, 5])) for i in range(3)]
    return works


def models() -> dict[str, Works]:
    return {"charter": charter(), "town_ledger": town_ledger(), "market_stall": market_stall(),
            "cellar_counter": cellar_counter(), "shop_counter": shop_counter(), "emporium_counter": emporium_counter(), "trade_post": trade_post(),
            "cooks_table": cooks_table(), "work_crate": work_crate(), "storehouse_controller": storehouse_controller()}
