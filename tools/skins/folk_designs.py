"""The pack's townsfolk: one outfit per Commons profession, three for common folk, the travellers' outfits for
Exile Legends, and the five Frontier specialists as finished skins. Compositions of garments.py pieces."""
from __future__ import annotations

from garments import (apron, belt, boots, checks, cloak, coat, dungarees, gloves, goggles, grime, hat, quilt, scarf,
                      shirt, skirt, spectacles, strap, stripes, trousers, vest)
from skin_kit import BODY, JACKET, LEGS, Layer


def commoner_linen(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="open")
    belt(L, "leather", buckle="iron")
    boots(L, "dark_leather", s + 2)


def commoner_tunic(L: Layer, s: int):
    trousers(L, "wool", s)
    shirt(L, "green", s + 1, sleeves="long", collar="round")
    skirt(L, "green", s + 1, 3)
    belt(L, "leather", row=9, buckle="brass")
    boots(L, "leather", s + 2, height=4, cuff="dark_leather")


def commoner_smock(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "madder", s + 1, sleeves="short", collar="v")
    skirt(L, "madder", s + 1, 7, trim="cream")
    boots(L, "dark_leather", s + 2, height=2)
    vest(L, "cream", s + 3, to=6, closed=True)


def commoner_jerkin(L: Layer, s: int):
    trousers(L, "moss", s)
    shirt(L, "linen", s + 1, sleeves="long", collar="open")
    vest(L, "leather", s + 2, to=9, closed=True)
    boots(L, "dark_leather", s + 3, height=3)


def commoner_dress(L: Layer, s: int):
    trousers(L, "wool", s)
    shirt(L, "blue", s + 1, sleeves="long", collar="v", sleeve_mat="cream")
    skirt(L, "blue", s + 1, 10)
    apron(L, "cream", s + 2, top=4, to=7, bib=False)
    boots(L, "dark_leather", s + 3, height=2)


def commoner_kirtle(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "moss", s + 1, sleeves="rolled", collar="round", sleeve_mat="linen")
    skirt(L, "moss", s + 1, 9, trim="ochre")
    belt(L, "rope", row=7, buckle=None)
    boots(L, "leather", s + 2, height=2)


def farmer(L: Layer, s: int):
    shirt(L, "oat", s, sleeves="rolled", collar="open")
    dungarees(L, "moss", s + 1)
    boots(L, "brown", s + 2, height=4)
    grime(L, s + 3, boxes=LEGS)
    hat(L, "brimmed", "straw", s + 4, band="red")


def herder(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="long")
    vest(L, "cream", s + 2, to=9)
    belt(L, "rope", buckle=None)
    boots(L, "leather", s + 3, height=4)
    hat(L, "kerchief", "red", s + 4)


def fisher(L: Layer, s: int):
    trousers(L, "navy", s)
    shirt(L, "white", s + 1, sleeves="long")
    stripes(L, BODY, "navy", 2, every=2)
    coat(L, "oilskin", s + 2, skirts=4)
    boots(L, "soot", s + 3, height=6)
    hat(L, "brimmed", "oilskin", s + 4)


def cook(L: Layer, s: int):
    trousers(L, "slate", s)
    checks(L, LEGS[0], "white", 2)
    checks(L, LEGS[1], "white", 2)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round", buttons="iron")
    apron(L, "white", s + 2, top=3, to=7)
    boots(L, "dark_leather", s + 3, height=2)
    hat(L, "toque", "white", s + 4)


def miner(L: Layer, s: int):
    trousers(L, "slate", s, knees=True)
    shirt(L, "wool", s + 1, sleeves="rolled")
    vest(L, "leather", s + 2, to=8)
    belt(L, "dark_leather", pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 3, height=4)
    grime(L, s + 4, amount=10)
    hat(L, "helmet", "iron", s + 5)


def smith(L: Layer, s: int):
    trousers(L, "soot", s)
    shirt(L, "slate", s + 1, sleeves="none", collar="v")
    apron(L, "leather", s + 2, top=1, to=8, pocket=False)
    gloves(L, "dark_leather", s + 3, rows=4)
    boots(L, "dark_leather", s + 4, height=3)
    grime(L, s + 5, boxes=LEGS)


def mechanic(L: Layer, s: int):
    shirt(L, "linen", s, sleeves="rolled")
    dungarees(L, "blue", s + 1)
    belt(L, "dark_leather", pouches="leather", buckle="brass")
    gloves(L, "leather", s + 2, rows=2)
    boots(L, "dark_leather", s + 3, height=3)
    goggles(L, row=2)


def builder(L: Layer, s: int):
    trousers(L, "brown", s, knees=True)
    shirt(L, "ochre", s + 1, sleeves="rolled", collar="open")
    belt(L, "leather", pouches="dark_leather")
    boots(L, "leather", s + 2, height=4)
    hat(L, "cap", "wool", s + 3)


def scribe(L: Layer, s: int):
    trousers(L, "navy", s)
    shirt(L, "navy", s + 1, sleeves="long", collar="round")
    skirt(L, "navy", s + 1, 10, trim="brass")
    belt(L, "plum", row=7, buckle=None)
    for i, leg in enumerate(LEGS):
        L.row(leg, 9, "brass", 2)
    hat(L, "skullcap", "plum", s + 2)


# ---- the vanilla villager trades, absorbed as Commons professions

def shepherd(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="round")
    skirt(L, "cream", s + 1, 3)
    belt(L, "rope", row=9, buckle=None)
    scarf(L, "moss", s + 2, tail=3)
    boots(L, "leather", s + 3, height=3)
    hat(L, "brimmed", "straw", s + 4)


def butcher(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round")
    apron(L, "white", s + 2, top=2, to=7, pocket=False)
    stripes(L, JACKET, "red", 2, every=2)
    boots(L, "dark_leather", s + 3, height=3)
    hat(L, "kerchief", "white", s + 4)


def tailor(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "teal", s + 1, sleeves="rolled", collar="v")
    apron(L, "leather", s + 2, top=3, to=6, pocket=True)
    belt(L, "dark_leather", row=8, pouches="leather")
    boots(L, "leather", s + 3, height=3)


def cartographer(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="long", collar="round")
    coat(L, "teal", s + 2, skirts=6, trim="brass")
    strap(L, "leather", bag="brass")
    boots(L, "dark_leather", s + 3, height=4)
    hat(L, "brimmed", "brown", s + 4, band="teal")


def cleric(L: Layer, s: int):
    trousers(L, "plum", s)
    shirt(L, "plum", s + 1, sleeves="long", collar="round")
    skirt(L, "plum", s + 1, 11, trim="ochre")
    scarf(L, "ochre", s + 2, tail=9)
    belt(L, "ochre", row=7, buckle=None)
    hat(L, "skullcap", "madder", s + 3)


def fletcher(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="rolled")
    vest(L, "green", s + 2, to=8, closed=True)
    strap(L, "leather")
    boots(L, "leather", s + 3, height=4)
    hat(L, "cap", "moss", s + 4)
    L.back(JACKET, 1, 0, "white", 4)  # fletching over the shoulder
    L.back(JACKET, 2, 0, "white", 3)


def toolsmith(L: Layer, s: int):
    trousers(L, "soot", s)
    shirt(L, "slate", s + 1, sleeves="rolled", collar="open")
    apron(L, "dark_leather", s + 2, top=7, to=6, bib=False)
    belt(L, "leather", row=7, pouches="leather", buckle="iron")
    gloves(L, "leather", s + 3, rows=2)
    boots(L, "dark_leather", s + 4, height=3)


def armorer(L: Layer, s: int):
    trousers(L, "soot", s)
    shirt(L, "brown", s + 1, sleeves="rolled")
    vest(L, "iron", s + 2, to=8, closed=True)
    checks(L, JACKET, "iron", 3)
    gloves(L, "dark_leather", s + 3, rows=4)
    boots(L, "dark_leather", s + 4, height=4)
    goggles(L, row=3)


def weaponsmith(L: Layer, s: int):
    trousers(L, "soot", s)
    shirt(L, "red", s + 1, sleeves="none", collar="v")
    apron(L, "dark_leather", s + 2, top=1, to=8, pocket=False)
    gloves(L, "dark_leather", s + 3, rows=5)
    boots(L, "dark_leather", s + 4, height=3)


def mason(L: Layer, s: int):
    trousers(L, "wool", s, knees=True)
    shirt(L, "oat", s + 1, sleeves="rolled", collar="open")
    belt(L, "leather", row=8, pouches="dark_leather", buckle="iron")
    boots(L, "dark_leather", s + 2, height=4)
    grime(L, s + 3, amount=12)
    hat(L, "cap", "slate", s + 4)


# ---- trades that make what the town market had nobody to make (2026-12-01)

def woodcutter(L: Layer, s: int):
    trousers(L, "brown", s, knees=True)
    shirt(L, "red", s + 1, sleeves="rolled", collar="open")
    checks(L, BODY, "soot", 2)  # a felling plaid
    belt(L, "dark_leather", row=8, buckle="iron")
    gloves(L, "leather", s + 2, rows=3)
    boots(L, "dark_leather", s + 3, height=5)
    hat(L, "cap", "moss", s + 4)


def gardener(L: Layer, s: int):
    trousers(L, "moss", s, knees=True)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="round")
    apron(L, "green", s + 2, top=4, to=7, bib=False, pocket=True)
    gloves(L, "leather", s + 3, rows=2)
    boots(L, "brown", s + 4, height=3)
    grime(L, s + 5, boxes=LEGS)
    hat(L, "kerchief", "moss", s + 6)


def hunter(L: Layer, s: int):
    trousers(L, "leather", s)
    shirt(L, "moss", s + 1, sleeves="long", collar="round")
    vest(L, "brown", s + 2, to=9)  # a buckskin jerkin, worn open
    strap(L, "dark_leather")  # the quiver's
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 3, height=6)
    hat(L, "hood", "green", s + 4)


def salter(L: Layer, s: int):
    trousers(L, "wool", s)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round")
    apron(L, "linen", s + 2, top=2, to=8, pocket=False)
    boots(L, "soot", s + 3, height=6)  # waders for the pans
    hat(L, "kerchief", "blue", s + 4)


def dyer(L: Layer, s: int):
    trousers(L, "navy", s)
    shirt(L, "cream", s + 1, sleeves="rolled", collar="v")
    apron(L, "leather", s + 2, top=3, to=8, pocket=False)
    gloves(L, "plum", s + 3, rows=4)  # hands stained to the wrist
    boots(L, "dark_leather", s + 4, height=3)
    hat(L, "kerchief", "madder", s + 5)


def glassblower(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "teal", s + 1, sleeves="rolled", collar="open")
    apron(L, "leather", s + 2, top=1, to=8, pocket=False)
    gloves(L, "dark_leather", s + 3, rows=3)
    boots(L, "dark_leather", s + 4, height=3)
    goggles(L, row=2)


def brewer(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "oat", s + 1, sleeves="rolled", collar="round")
    vest(L, "moss", s + 2, to=7, closed=True)
    apron(L, "cream", s + 3, top=6, to=10, bib=False, pocket=False)
    boots(L, "leather", s + 4, height=3)
    hat(L, "cap", "brown", s + 5)


# ---- the town watch

def guard(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="round")
    quilt(L, BODY)
    apron(L, "red", s + 2, top=0, to=7, bib=True, pocket=False)  # the town's tabard
    belt(L, "dark_leather", row=8, buckle="iron")
    gloves(L, "leather", s + 3, rows=3)
    boots(L, "dark_leather", s + 4, height=5)
    hat(L, "kettle", "iron", s + 5)


def guard_mail(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "iron", s + 1, sleeves="long", collar="round")
    checks(L, BODY, "iron", 2)
    apron(L, "red", s + 2, top=0, to=6, bib=True, pocket=False)
    belt(L, "dark_leather", row=8, buckle="brass")
    boots(L, "dark_leather", s + 3, height=5)
    hat(L, "kettle", "iron", s + 4)


# ---- travellers (Exile Legends)

def merchant(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="v")
    coat(L, "madder", s + 2, skirts=7, trim="ochre")
    belt(L, "dark_leather", row=7)
    strap(L, "leather", bag="leather")
    boots(L, "dark_leather", s + 3, height=5, cuff="leather")
    hat(L, "brimmed", "dark_leather", s + 4, band="ochre")


def refugee(L: Layer, s: int):
    trousers(L, "wool", s, knees=True)
    shirt(L, "oat", s + 1, sleeves="rolled")
    cloak(L, "brown", s + 2, skirts=7)
    belt(L, "rope", buckle=None)
    boots(L, "leather", s + 3, height=2)
    grime(L, s + 4, amount=8)


def pilgrim(L: Layer, s: int):
    trousers(L, "cream", s)
    shirt(L, "cream", s + 1, sleeves="long")
    skirt(L, "cream", s + 1, 9)
    cloak(L, "wool", s + 2, skirts=9)
    belt(L, "rope", row=8, buckle=None)
    boots(L, "leather", s + 3, height=2)


# ---- Frontier's specialists (finished skins)

def mender(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round")
    apron(L, "green", s + 2, top=2, to=6)
    belt(L, "leather", row=8, pouches="leather")
    boots(L, "dark_leather", s + 3, height=3)


def mechanist(L: Layer, s: int):
    trousers(L, "soot", s)
    shirt(L, "copper", s + 1, sleeves="rolled", collar="open")
    apron(L, "dark_leather", s + 2, top=2, to=7, pocket=True)
    gloves(L, "leather", s + 3, rows=3)
    boots(L, "dark_leather", s + 4, height=4, cuff="brass")
    goggles(L, row=2)


def shopkeeper(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="round")
    vest(L, "red", s + 2, to=8, closed=True)
    belt(L, "dark_leather", row=9)
    boots(L, "dark_leather", s + 3, height=3)
    hat(L, "cap", "brown", s + 4)


def wayfinder(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="long")
    cloak(L, "green", s + 2, hood=False, skirts=8)
    strap(L, "leather", bag="brass")
    scarf(L, "ochre", s + 3)
    boots(L, "leather", s + 4, height=5)


def archivist(L: Layer, s: int):
    trousers(L, "plum", s)
    shirt(L, "plum", s + 1, sleeves="long")
    skirt(L, "plum", s + 1, 11, trim="brass")
    coat(L, "navy", s + 2, skirts=10, trim="brass")
    spectacles(L)


# Weights are (female, male): how often each sex wears or grows it.
BOTH = (1, 1)

# profession id ("" is common folk) -> [(outfit, weights)], Commons
TOWNSFOLK = {
    "": [("commoner_linen", (0, 3)), ("commoner_tunic", (1, 3)), ("commoner_jerkin", (0, 3)),
         ("commoner_smock", (3, 0)), ("commoner_dress", (3, 0)), ("commoner_kirtle", (3, 1))],
    **{p: [(p, BOTH)] for p in ("farmer", "herder", "fisher", "cook", "miner", "smith", "mechanic", "builder",
                                "scribe", "shepherd", "butcher", "tailor", "cartographer", "cleric", "fletcher",
                                "toolsmith", "armorer", "weaponsmith", "mason", "woodcutter", "gardener", "hunter",
                                "salter", "dyer", "glassblower", "brewer")},
    "guard": [("guard", BOTH), ("guard_mail", BOTH)],
}
# role -> [(outfit, weights)], Legends
TRAVELLERS = {r: [(r, BOTH)] for r in ("merchant", "refugee", "pilgrim")}

OUTFITS = {f.__name__: f for f in (commoner_linen, commoner_tunic, commoner_jerkin, commoner_smock, commoner_dress,
                                   commoner_kirtle, farmer, herder, fisher, cook, miner, smith, mechanic, builder,
                                   scribe, shepherd, butcher, tailor, cartographer, cleric, fletcher, toolsmith, armorer,
                                   weaponsmith, mason, woodcutter, gardener, hunter, salter, dyer, glassblower,
                                   brewer, guard, guard_mail, merchant, refugee, pilgrim)}

HAIR_WEIGHTS = {"cropped": (0, 3), "parted": (1, 2), "bob": (3, 0), "long": (3, 1), "tied": (2, 1), "curly": (2, 2),
                "balding": (0, 1), "braid": (3, 0), "bun": (2, 0), "cropped_beard": (0, 3)}

def master_builder(L: Layer, s: int):
    """Frontier's Builder (#486): a surveyor-builder, patched work trousers, a tool apron and a camera on a strap."""
    trousers(L, "slate", s, knees=True)
    shirt(L, "cream", s + 1, sleeves="rolled", collar="open")
    apron(L, "leather", s + 2, top=5, to=7, bib=False, pocket=True)
    belt(L, "dark_leather", row=8, pouches="leather")
    strap(L, "leather", bag="brass")
    boots(L, "dark_leather", s + 3, height=3)
    hat(L, "cap", "ochre", s + 4)


# ---- village accents (#453): one piece over the outfit, by the vanilla village type a town was founded from

def headscarf(L: Layer, s: int):
    hat(L, "hood", "cream", s)


def fur_collar(L: Layer, s: int):
    scarf(L, "white", s, tail=0)


def dark_fur_collar(L: Layer, s: int):
    scarf(L, "brown", s, tail=0)


def straw_hat(L: Layer, s: int):
    hat(L, "brimmed", "straw", s, band="brown")


# village type -> [(accent, weights)]; plains and swamp villages wear none
ACCENTS = {"desert": [("headscarf", BOTH)], "snow": [("fur_collar", BOTH)], "taiga": [("dark_fur_collar", BOTH)],
           "savanna": [("straw_hat", BOTH)], "jungle": [("straw_hat", BOTH)]}
ACCENT_DESIGNS = {f.__name__: f for f in (headscarf, fur_collar, dark_fur_collar, straw_hat)}

# Frontier's specialists as finished skins: tone, eyes, hair style, hair colour, outfit, female (slim).
SPECIALISTS = {
    "mender": ("light", "green", "braid", "auburn", mender, True),
    "mechanist": ("olive", "brown", "cropped_beard", "black", mechanist, False),
    "peddler": ("tan", "brown", "balding", "grey", shopkeeper, False),
    "wayfinder": ("brown", "brown", "curly", "dark_brown", wayfinder, True),
    "archivist": ("fair", "blue", "bun", "white", archivist, True),
    "builder": ("tan", "blue", "cropped_beard", "auburn", master_builder, False),
}
