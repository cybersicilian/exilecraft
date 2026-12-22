"""Role garments for the afflicted folk. Geometry and pixels share the look-kit UV allocator."""
from clothes_art import SOFT, _hatband, brim, crown_of


def capotain(L, S, s):
    crown_of(L, "cloth", s, 3)
    S.cube("head", (-4, -14, -4), (8, 7, 8), "cloth", s, grow=(0.15, 0, 0.15), **SOFT, paint=_hatband)
    brim(S, -7.2, 16, "cloth", s + 1)


def shoulder_cape(L, S, s):
    S.cube("body", (-5, -0.5, 2.8), (10, 7, 1), "cloth", s, pivot=(0, 0, 3), turn=(8, 0, 0), sway=2, **SOFT)
    S.cube("body", (-6, -0.5, -1), (2, 5, 4), "cloth", s + 1, **SOFT)
    S.cube("body", (4, -0.5, -1), (2, 5, 4), "cloth", s + 2, **SOFT)


def vampire_cloak(L, S, s):
    S.cube("body", (-5, -4, 2.8), (10, 5, 1), "cloth", s, **SOFT)
    S.cube("body", (-5, 0, 3), (10, 10, 1), "cloth", s + 1, pivot=(0, 0, 3), turn=(5, 0, 0), sway=3, **SOFT)
    S.cube("body", (-5, 10, 3.9), (10, 10, 1), "cloth", s + 4, pivot=(0, 0, 3), turn=(5, 0, 0), sway=3, **SOFT)
    S.cube("body", (-6, -3, 0), (1, 4, 3), "cloth", s + 2, **SOFT)
    S.cube("body", (5, -3, 0), (1, 4, 3), "cloth", s + 3, **SOFT)


GARMENTS = {"hunter_capotain": ("head", capotain), "hunter_cape": ("waist", shoulder_cape),
            "vampire_cloak": ("waist", vampire_cloak)}
