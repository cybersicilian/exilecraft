"""The working blocks' models, set 1 (#1838): defence, ammunition and power, drawn facing north (see works_models.py)."""
from __future__ import annotations

from works_kit import Element, Works, box, corners, mirror, turn_half


def tripod(wood: str, shoe: str, ring: str) -> list[Element]:
    """Four splayed legs on iron shoes, a hub and a banded turntable, up to 8 texels."""
    return [*corners([box(0, 0, 0, 3, 2, 3, shoe), box(0.5, 2, 0.5, 3.5, 4, 3.5, wood), box(2, 3, 2, 5, 6, 5, wood)]),
            box(5, 2, 5, 11, 6, 11, wood), box(2, 4, 7, 14, 5, 9, wood), box(7, 4, 2, 9, 5, 14, wood), box(2, 6, 2, 14, 8, 14, ring),
            *corners([box(1.5, 6.5, 4, 2, 7.5, 5, "brass"), box(4, 6.5, 1.5, 5, 7.5, 2, "brass")])]


def arrow_turret() -> Works:
    limb = [box(0, 11.5, 1.5, 7, 12.5, 3, "timber", ("y", 22.5, (7.0, 12.0, 2.0))), box(0, 11, 3.5, 1, 13, 5.5, "bar")]
    shield = [box(1.5, 10, 5, 6.5, 15, 5.5, "plate")]
    return Works(
        still=tripod("post", "bar", "timber"),
        parts={"mount": [box(5, 8, 5, 11, 9, 11, "plate"), box(5, 9, 6, 6.5, 13, 10, "timber"), box(9.5, 9, 6, 11, 13, 10, "timber")],
               "bow": [box(7, 11, 0, 9, 13, 15, "post", north="end", south="end"), *limb, *mirror(limb), *shield, *mirror(shield),
                       box(6.5, 10.5, 13, 9.5, 13.5, 15, "bar"), box(7.5, 13, 5, 8.5, 13.25, 13, "brass")],
               "string": [box(1, 11.75, 5, 15, 12.25, 5.5, "linen")],
               "bolt": [box(7.5, 13, 1, 8.5, 14, 11, "post"), box(7.25, 12.75, -1, 8.75, 14.25, 1, "plate"), box(7.75, 14, 9, 8.25, 15, 11, "linen")]})


def coin_turret() -> Works:
    walls = [box(4, 15, 10, 5, 18, 15, "copper"), box(5, 15, 14, 11, 18, 15, "copper"), box(5, 15, 10, 11, 18, 11, "copper"),
             box(11, 15, 10, 12, 18, 15, "copper"), box(5, 15, 11, 11, 16, 14, "bar")]
    return Works(
        still=tripod("copper", "bar", "copper"),
        parts={"mount": [box(4, 8, 4, 12, 9, 12, "brass"), box(4, 9, 6, 6, 14, 10, "copper"), box(10, 9, 6, 12, 14, 10, "copper"),
                         box(6, 9, 11, 10, 15, 14, "copper"), *walls],
               "heap": [box(5, 15, 11, 8, 17, 13, "red"), box(8, 15, 11, 11, 17.5, 14, "brass"), box(5.5, 15, 12.5, 8, 18, 14, "brass")],
               "barrel": [box(6, 10, -1, 10, 14, 10, "brass"), box(5.5, 9.5, -2, 10.5, 14.5, 0, "brass", north=("bar", [5, 5, 10, 10])),
                          box(5.5, 9.5, 6, 10.5, 14.5, 7, "copper"), box(7, 11, 10, 9, 13, 12, "brass")]})


def musket_turret() -> Works:
    """The arrow turret's tripod and cheeks with a musket laid in them (#478): a stock behind, the barrel out past the front."""
    return Works(
        still=tripod("post", "bar", "timber"),
        parts={"mount": [box(5, 8, 5, 11, 9, 11, "plate"), box(5, 9, 6, 6.5, 13, 10, "timber"), box(9.5, 9, 6, 11, 13, 10, "timber")],
               "barrel": [box(7, 10.5, 8, 9, 13, 15, "post", south="end"), box(7.5, 10, 13, 8.5, 10.5, 15, "bar"),
                          box(7.25, 11.25, -3, 8.75, 12.75, 8, "bar"),
                          box(7, 11, -3.5, 9, 13, -2.5, "brass"), box(7, 11, 3, 9, 13, 4, "brass"),
                          box(8.75, 11, 7, 9.25, 12.5, 10, "brass"), box(8.5, 12.5, 8.5, 9, 14, 9.5, "bar"),
                          box(7.75, 12.75, -2.5, 8.25, 13.5, -1.5, "brass")]})


def fire_control() -> Works:
    bolts = [box(1.5, 1, 1.5, 2.5, 2, 2, "brass"), box(1.5, 5, 1.5, 2.5, 6, 2, "brass")]
    return Works(
        still=[box(0, 0, 1, 16, 1, 16, "bar"), box(1, 1, 2, 15, 7, 15, "plate"), *bolts, *mirror(bolts),
               box(0, 7, 1, 16, 8, 16, "bar"), box(1, 8, 9, 15, 15, 15, "plate"),
               box(1, 8, 8.5, 7, 14, 9, "brass", north=("gauge", [0, 0, 6, 6])),
               box(9, 8, 8.5, 15, 14, 9, "brass", north=("gauge", [0, 0, 6, 6])),
               box(6, 8, 2, 10, 8.5, 7, "brass"), box(0, 15, 8, 16, 16, 16, "bar")],
        parts={"lever": [box(7.5, 8, 4, 8.5, 12, 5, "plate"), box(7, 12, 3.5, 9, 14, 5.5, "red")],
               "needle_0": [box(3.75, 11, 8.25, 4.25, 13, 8.5, "red")],
               "needle_1": [box(11.75, 11, 8.25, 12.25, 13, 8.5, "red")],
               "sight": [box(7.5, 16, 11.5, 8.5, 17, 12.5, "brass"), box(5, 17, 11.5, 11, 18, 12.5, "brass"),
                         box(5, 22, 11.5, 11, 23, 12.5, "brass"), box(5, 18, 11.5, 6, 22, 12.5, "brass"),
                         box(10, 18, 11.5, 11, 22, 12.5, "brass"), box(6, 19.75, 11.75, 10, 20.25, 12.25, "bar"),
                         box(7.75, 18, 11.75, 8.25, 22, 12.25, "bar")]})


def arrow_rack() -> Works:
    end = [box(0, 0, 3, 2, 2, 13, "post", north="end", south="end"), box(0, 2, 6, 2, 13, 10, "post", up="end")]
    still = [*end, *mirror(end), box(2, 2, 5, 14, 4, 11, "timber"), box(2, 9, 9, 14, 11, 10, "timber")]
    for i in range(3):
        x = 2 + 4 * i
        still += [box(x, 4, 5, x + 4, 12, 9, "quiver", north=("quiver", [0, 0, 4, 8]), south=("quiver", [0, 0, 4, 8]),
                      west=("quiver", [0, 0, 4, 8]), east=("quiver", [0, 0, 4, 8]), up=("bar", [4, 4, 8, 8]))]
    return Works(still=still)


def ammo_crate() -> Works:
    cap = [box(0.75, 0, 2.75, 3, 2, 5, "brass"), box(0.75, 6, 2.75, 3, 8.25, 5, "brass"),
           box(0.75, 0, 11, 3, 2, 13.25, "brass"), box(0.75, 6, 11, 3, 8.25, 13.25, "brass")]
    handle = [box(0, 4, 6, 1, 6, 10, "bar")]
    return Works(
        still=[box(1, 0, 3, 15, 4, 13, "olive", up="olive"), box(1, 4, 3, 15, 8, 4, "olive"), box(1, 4, 12, 15, 8, 13, "olive"),
               box(1, 4, 4, 2, 8, 12, "olive"), box(14, 4, 4, 15, 8, 12, "olive"),
               box(2, 4, 4, 14, 5, 12, "timber", up=("cells", [0, 0, 12, 8])),
               *cap, *mirror(cap), *handle, *mirror(handle)],
        parts={"lid": [box(1, 8, 3, 15, 10, 13, "olive"), box(0.75, 8.25, 2.75, 3, 10.25, 5, "brass"),
                       box(13, 8.25, 2.75, 15.25, 10.25, 5, "brass"), box(7, 7, 2.5, 9, 9, 3, "brass")]})


def munitions_rack() -> Works:
    post = [box(0, 2, 2, 2, 16, 4, "bar"), box(0, 2, 12, 2, 16, 14, "bar"), box(0, 14, 4, 2, 15, 12, "plate")]
    skid = [box(0, 0, 0, 16, 2, 5, "post", west="end", east="end"), box(0, 0, 11, 16, 2, 16, "post", west="end", east="end")]
    shelves: list[Element] = []
    for y in (2, 7, 12):
        shelves += [box(2, y, 2, 14, y + 1, 4, "plate"), box(2, y, 12, 14, y + 1, 14, "plate"),
                    box(5, y, 4, 6, y + 1, 12, "bar"), box(10, y, 4, 11, y + 1, 12, "bar")]
    return Works(still=[*skid, *post, *mirror(post), *shelves], particle="bar")


def breaker() -> Works:
    bolts = [box(2, 2, 4.75, 3, 3, 5, "brass"), box(2, 13, 4.75, 3, 14, 5, "brass")]
    return Works(
        still=[box(1, 1, 5, 15, 15, 16, "plate"), box(5, 15, 7, 11, 16, 13, "copper"), box(5, 0, 7, 11, 1, 13, "copper"),
               *bolts, *mirror(bolts), box(8, 3, 4, 14, 12, 5, "bar"),
               box(7.5, 3.5, 3.75, 14.5, 11.5, 4, "bar", north=("fuses", [0, 0, 7, 8])),
               box(3, 4, 4, 6, 11, 5, "brass"), box(6, 1, 4, 10, 3, 5, "copper")],
        parts={"handle": [box(4, 7.5, 2, 5, 8.5, 5, "bar"), box(4, 8, 2, 5, 13, 3, "plate"), box(3.5, 11, 1.5, 5.5, 14, 3.5, "red")]},
        particle="plate")


def electric_heater() -> Works:
    foot = corners([box(1, 0, 1, 4, 1, 4, "bar"), box(1, 10, 1, 3, 15, 3, "bar")])
    side = [box(0.75, 3, 3, 1, 7, 13, "plate", west=("grille", [0, 0, 10, 4]))]
    front = [box(3, 3, 0.75, 13, 7, 1, "plate", north=("grille", [0, 0, 10, 4]))]
    return Works(
        still=[*foot, box(1, 1, 1, 15, 10, 15, "copper"), *side, *mirror(side), *front, *[turn_half(f) for f in front],
               box(3, 10, 3, 13, 12, 4, "ceramic"), box(3, 10, 12, 13, 12, 13, "ceramic"), box(3, 10, 4, 4, 12, 12, "ceramic"),
               box(12, 10, 4, 13, 12, 12, "ceramic"),
               box(0, 15, 0, 16, 16, 2, "bar"), box(0, 15, 14, 16, 16, 16, "bar"), box(0, 15, 2, 2, 16, 14, "bar"),
               box(14, 15, 2, 16, 16, 14, "bar"), box(5, 15, 2, 6, 16, 14, "bar"), box(10, 15, 2, 11, 16, 14, "bar")],
        parts={"coil": [box(4, 10, 4, 12, 11, 12, "coil", up=("coil", [0, 0, 8, 8]), sides=("coil", [0, 0, 8, 1]), omit="down")]},
        particle="copper")


def vent_cap() -> Works:
    bolt = corners([box(1.5, 7, 1.5, 3.5, 8, 3.5, "brass"), box(1.5, 7, 6, 2.5, 8, 7, "brass")])
    return Works(
        still=[box(0, 0, 0, 16, 5, 16, "stone"), box(1, 5, 1, 15, 7, 15, "bar"), *bolt,
               box(3, 7, 3, 13, 11, 13, "plate"), box(4, 11, 4, 12, 13, 12, "plate"), box(5, 13, 5, 11, 14, 11, "bar"),
               box(6, 14, 6, 10, 16, 10, "copper"),
               box(5, 7.5, 2, 11, 13.5, 3, "brass", north=("gauge", [0, 0, 6, 6]))],
        parts={"needle": [box(7.75, 10.5, 1.75, 8.25, 12.5, 2, "red")],
               "flap": [box(13, 9, 6, 13.75, 12, 10, "bar"), box(13.75, 9.5, 7.5, 14.5, 10.5, 8.5, "brass")]},
        particle="plate")


def models() -> dict[str, Works]:
    return {"arrow_turret": arrow_turret(), "coin_turret": coin_turret(), "musket_turret": musket_turret(),
            "fire_control": fire_control(), "arrow_rack": arrow_rack(),
            "ammo_crate": ammo_crate(), "munitions_rack": munitions_rack(), "breaker": breaker(),
            "electric_heater": electric_heater(), "vent_cap": vent_cap()}
