"""The answers to the raider roles (#1907), drawn facing north (see works_models.py): barbed coping, the listening drum
and the bound chest. Exile Core's BarbedCopingBlock, ListeningDrumBlock and BoundChestBlock give their shapes."""
from __future__ import annotations

from works_kit import Element, Works, box, corners, mirror


def barbed_coping() -> Works:
    """A stone top course whose cap hangs a lip four texels out over its north face, iron barbs slanting down off it.
    The lip faces north: the block's FACING is the way it leans."""
    barbs: list[Element] = []
    for x in (1.5, 5.5, 9.5, 13.5):
        barbs.append(box(x, 9, -3.75, x + 1, 12, -2.75, "bar", ("x", -22.5, (x + 0.5, 12, -3.25))))
    return Works(
        still=[box(0, 0, 0, 16, 16, 16, "stone"), box(0, 12, -4, 16, 16, 0, "stone", omit="south"),
               box(0, 11.5, -4.25, 16, 12, -3.25, "bar"), *barbs],
        particle="stone")


def listening_drum() -> Works:
    """A squat drum on iron feet, banded and laced, with a hide skin. The skin and the peas on it shiver at a dig; the
    brass needle turns to point at it (Exile Core's CoreWorks.LISTENING_DRUM)."""
    def ring(y0: float, y1: float, out: float, tex: str) -> list[Element]:
        return [box(3 - out, y0, 2 - out, 13 + out, y1, 14 + out, tex), box(2 - out, y0, 3 - out, 3 - out, y1, 13 + out, tex),
                box(13 + out, y0, 3 - out, 14 + out, y1, 13 + out, tex)]
    lacing = [b for at in (4.5, 7.5, 10.5) for b in (box(at, 4, 1.75, at + 1, 7, 2, "linen"), box(at, 4, 14, at + 1, 7, 14.25, "linen"),
                                                       box(1.75, 4, at, 2, 7, at + 1, "linen"), box(14, 4, at, 14.25, 7, at + 1, "linen"))]
    return Works(
        still=[*corners([box(2.5, 0, 2.5, 4.5, 2, 4.5, "bar")]), *ring(2, 9, 0, "timber"), *ring(3, 4, 0.25, "bar"),
               *ring(7, 8, 0.25, "bar"), *lacing],
        parts={"skin": [box(3, 9, 3, 13, 9.5, 13, "parchment")],
               "peas": [box(4.5, 9.5, 9.5, 5.5, 10, 10.5, "linen"), box(10, 9.5, 5, 11, 10, 6, "linen"),
                        box(10.5, 9.5, 10, 11.5, 10, 11, "linen")],
               "needle": [box(7.5, 9.5, 7.5, 8.5, 11, 8.5, "brass"), box(7.75, 10.5, 4, 8.25, 11, 8, "brass"),
                          box(7.5, 10.25, 3, 8.5, 11.25, 4, "red")]},
        particle="timber")


def bound_chest() -> Works:
    """A dark timber chest banded in iron front, top and back, iron corner plates and a hasp with a brass lock."""
    strap = [box(3, 0, 1.5, 5, 9, 2, "bar"), box(3, 9, 1.5, 5, 12.75, 14.5, "bar"), box(3, 0, 14, 5, 9, 14.5, "bar")]
    return Works(
        still=[box(1, 0, 2, 15, 9, 14, "timber"), box(0.75, 9, 1.75, 15.25, 12.5, 14.25, "timber"), *strap, *mirror(strap),
               *corners([box(0.75, 0, 1.75, 2.5, 2, 3.5, "plate")]),
               box(7, 7, 1.25, 9, 11, 1.75, "plate"), box(7.25, 5, 0.75, 8.75, 7.5, 1.25, "brass")],
        particle="timber")


def models() -> dict[str, Works]:
    return {"barbed_coping": barbed_coping(), "listening_drum": listening_drum(), "bound_chest": bound_chest()}
