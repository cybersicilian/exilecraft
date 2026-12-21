"""The pack's outfits: one per Commons profession, six for common folk, the travellers' for Exile Legends and one for
each of Frontier's specialists. Compositions of garments.py pieces, from the neck down; hats, goggles and scarves are
worn over them as boxes (folk.py)."""
from __future__ import annotations

from garments import (apron, belt, boots, checks, cloak, coat, dungarees, gloves, grime, quilt, scarf, shirt, skirt,
                      strap, stripes, trousers, vest)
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


def herder(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="long")
    vest(L, "cream", s + 2, to=9)
    belt(L, "rope", buckle=None)
    boots(L, "leather", s + 3, height=4)


def fisher(L: Layer, s: int):
    trousers(L, "navy", s)
    shirt(L, "white", s + 1, sleeves="long")
    stripes(L, BODY, "navy", 2, every=2)
    coat(L, "oilskin", s + 2, skirts=4)
    boots(L, "soot", s + 3, height=6)


def cook(L: Layer, s: int):
    trousers(L, "slate", s)
    checks(L, LEGS[0], "white", 2)
    checks(L, LEGS[1], "white", 2)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round", buttons="iron")
    apron(L, "white", s + 2, top=3, to=7)
    boots(L, "dark_leather", s + 3, height=2)


def miner(L: Layer, s: int):
    trousers(L, "slate", s, knees=True)
    shirt(L, "wool", s + 1, sleeves="rolled")
    vest(L, "leather", s + 2, to=8)
    belt(L, "dark_leather", pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 3, height=4)
    grime(L, s + 4, amount=10)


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


def builder(L: Layer, s: int):
    trousers(L, "brown", s, knees=True)
    shirt(L, "ochre", s + 1, sleeves="rolled", collar="open")
    belt(L, "leather", pouches="dark_leather")
    boots(L, "leather", s + 2, height=4)


def scribe(L: Layer, s: int):
    trousers(L, "navy", s)
    shirt(L, "navy", s + 1, sleeves="long", collar="round")
    skirt(L, "navy", s + 1, 10, trim="brass")
    belt(L, "plum", row=7, buckle=None)
    for i, leg in enumerate(LEGS):
        L.row(leg, 9, "brass", 2)


# ---- the vanilla villager trades, absorbed as Commons professions

def shepherd(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="round")
    skirt(L, "cream", s + 1, 3)
    belt(L, "rope", row=9, buckle=None)
    boots(L, "leather", s + 3, height=3)


def butcher(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round")
    apron(L, "white", s + 2, top=2, to=7, pocket=False)
    stripes(L, JACKET, "red", 2, every=2)
    boots(L, "dark_leather", s + 3, height=3)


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


def cleric(L: Layer, s: int):
    trousers(L, "plum", s)
    shirt(L, "plum", s + 1, sleeves="long", collar="round")
    skirt(L, "plum", s + 1, 11, trim="ochre")
    scarf(L, "ochre", s + 2, tail=9)
    belt(L, "ochre", row=7, buckle=None)


def fletcher(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="rolled")
    vest(L, "green", s + 2, to=8, closed=True)
    strap(L, "leather")
    boots(L, "leather", s + 3, height=4)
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


# ---- trades that make what the town market had nobody to make (2026-12-01)

def woodcutter(L: Layer, s: int):
    trousers(L, "brown", s, knees=True)
    shirt(L, "red", s + 1, sleeves="rolled", collar="open")
    checks(L, BODY, "soot", 2)  # a felling plaid
    belt(L, "dark_leather", row=8, buckle="iron")
    gloves(L, "leather", s + 2, rows=3)
    boots(L, "dark_leather", s + 3, height=5)


def gardener(L: Layer, s: int):
    trousers(L, "moss", s, knees=True)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="round")
    apron(L, "green", s + 2, top=4, to=7, bib=False, pocket=True)
    gloves(L, "leather", s + 3, rows=2)
    boots(L, "brown", s + 4, height=3)
    grime(L, s + 5, boxes=LEGS)


def hunter(L: Layer, s: int):
    trousers(L, "leather", s)
    shirt(L, "moss", s + 1, sleeves="long", collar="round")
    vest(L, "brown", s + 2, to=9)  # a buckskin jerkin, worn open
    strap(L, "dark_leather")  # the quiver's
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 3, height=6)


def salter(L: Layer, s: int):
    trousers(L, "wool", s)
    shirt(L, "white", s + 1, sleeves="rolled", collar="round")
    apron(L, "linen", s + 2, top=2, to=8, pocket=False)
    boots(L, "soot", s + 3, height=6)  # waders for the pans


def dyer(L: Layer, s: int):
    trousers(L, "navy", s)
    shirt(L, "cream", s + 1, sleeves="rolled", collar="v")
    apron(L, "leather", s + 2, top=3, to=8, pocket=False)
    gloves(L, "plum", s + 3, rows=4)  # hands stained to the wrist
    boots(L, "dark_leather", s + 4, height=3)


def glassblower(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "teal", s + 1, sleeves="rolled", collar="open")
    apron(L, "leather", s + 2, top=1, to=8, pocket=False)
    gloves(L, "dark_leather", s + 3, rows=3)
    boots(L, "dark_leather", s + 4, height=3)


def brewer(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "oat", s + 1, sleeves="rolled", collar="round")
    vest(L, "moss", s + 2, to=7, closed=True)
    apron(L, "cream", s + 3, top=6, to=10, bib=False, pocket=False)
    boots(L, "leather", s + 4, height=3)


def collier(L: Layer, s: int):
    """Sooted from the kiln: a long leather apron, black to the elbow."""
    trousers(L, "brown", s, knees=True)
    shirt(L, "oat", s + 1, sleeves="rolled", collar="open")
    apron(L, "dark_leather", s + 2, top=2, to=9, pocket=False)
    gloves(L, "soot", s + 3, rows=4)
    boots(L, "dark_leather", s + 4, height=4)
    grime(L, s + 5, amount=12)


def bookbinder(L: Layer, s: int):
    """A plum waistcoat over a clean shirt, and a short leather apron for the paste and thread."""
    trousers(L, "navy", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="round")
    vest(L, "plum", s + 2, to=7, closed=True)
    apron(L, "leather", s + 3, top=6, to=9, bib=False, pocket=True)
    boots(L, "dark_leather", s + 4, height=2)


# ---- the town watch

def guard(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="round")
    quilt(L, BODY)
    apron(L, "red", s + 2, top=0, to=7, bib=True, pocket=False)  # the town's tabard
    belt(L, "dark_leather", row=8, buckle="iron")
    gloves(L, "leather", s + 3, rows=3)
    boots(L, "dark_leather", s + 4, height=5)


def guard_mail(L: Layer, s: int):
    trousers(L, "slate", s)
    shirt(L, "iron", s + 1, sleeves="long", collar="round")
    checks(L, BODY, "iron", 2)
    apron(L, "red", s + 2, top=0, to=6, bib=True, pocket=False)
    belt(L, "dark_leather", row=8, buckle="brass")
    boots(L, "dark_leather", s + 3, height=5)


# ---- travellers (Exile Legends)

def merchant(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="v")
    coat(L, "madder", s + 2, skirts=7, trim="ochre")
    belt(L, "dark_leather", row=7)
    strap(L, "leather", bag="leather")
    boots(L, "dark_leather", s + 3, height=5, cuff="leather")


def refugee(L: Layer, s: int):
    trousers(L, "wool", s, knees=True)
    shirt(L, "oat", s + 1, sleeves="rolled")
    cloak(L, "brown", s + 2, skirts=7)
    belt(L, "rope", buckle=None)
    boots(L, "leather", s + 3, height=2)
    grime(L, s + 4, amount=8)


def bounty_hunter(L: Layer, s: int):
    """A hunter of people off the road (Ian, 2026-12-13: an outfit of their own): a long dark coat over a quilted
    jack, a bandolier, gloves and tall boots, road dust on all of it. Worn under the kettle helm (folk.TRAVELLER_WEARS)."""
    trousers(L, "slate", s)
    shirt(L, "wool", s + 1, sleeves="long", collar="round")
    quilt(L, BODY)
    coat(L, "dark_leather", s + 2, skirts=8, trim="iron")
    strap(L, "leather")  # the bandolier
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    gloves(L, "dark_leather", s + 3, rows=3)
    boots(L, "dark_leather", s + 4, height=6, cuff="leather")
    grime(L, s + 5, amount=5)


def pilgrim(L: Layer, s: int):
    trousers(L, "cream", s)
    shirt(L, "cream", s + 1, sleeves="long")
    skirt(L, "cream", s + 1, 9)
    cloak(L, "wool", s + 2, skirts=9)
    belt(L, "rope", row=8, buckle=None)
    boots(L, "leather", s + 3, height=2)


# ---- Frontier's specialists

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


def shopkeeper(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="round")
    vest(L, "red", s + 2, to=8, closed=True)
    belt(L, "dark_leather", row=9)
    boots(L, "dark_leather", s + 3, height=3)


def wayfinder(L: Layer, s: int):
    trousers(L, "brown", s)
    shirt(L, "linen", s + 1, sleeves="long")
    cloak(L, "green", s + 2, skirts=8)
    strap(L, "leather", bag="brass")
    boots(L, "leather", s + 3, height=5)


def archivist(L: Layer, s: int):
    trousers(L, "plum", s)
    shirt(L, "plum", s + 1, sleeves="long")
    skirt(L, "plum", s + 1, 11, trim="brass")
    coat(L, "navy", s + 2, skirts=10, trim="brass")


def master_builder(L: Layer, s: int):
    """Frontier's Builder (#486): a surveyor-builder, patched work trousers, a tool apron and a camera on a strap."""
    trousers(L, "slate", s, knees=True)
    shirt(L, "cream", s + 1, sleeves="rolled", collar="open")
    apron(L, "leather", s + 2, top=5, to=7, bib=False, pocket=True)
    belt(L, "dark_leather", row=8, pouches="leather")
    strap(L, "leather", bag="brass")
    boots(L, "dark_leather", s + 3, height=3)


def angler(L: Layer, s: int):
    """Waders and a knitted jumper."""
    shirt(L, "navy", s, sleeves="long", collar="round")
    stripes(L, BODY, "white", 2, every=3)
    dungarees(L, "moss", s + 1)
    boots(L, "soot", s + 2, height=6)
    belt(L, "rope", row=9, buckle=None)


def arcanist(L: Layer, s: int):
    """A long star-hemmed robe, its cuffs and hem in brass."""
    trousers(L, "navy", s)
    shirt(L, "teal", s + 1, sleeves="long", collar="v")
    skirt(L, "teal", s + 1, 11, trim="brass")
    belt(L, "plum", row=8, pouches="plum", buckle="brass")
    for leg in LEGS:
        L.row(leg, 9, "brass", 4)
    boots(L, "dark_leather", s + 3, height=2)


def gunsmith(L: Layer, s: int):
    trousers(L, "soot", s, knees=True)
    shirt(L, "madder", s + 1, sleeves="rolled", collar="open")
    vest(L, "dark_leather", s + 2, to=8, closed=True)
    gloves(L, "leather", s + 3, rows=4)
    belt(L, "leather", row=9, pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 4, height=5, cuff="iron")
    grime(L, s + 5, amount=6)


def herbalist(L: Layer, s: int):
    trousers(L, "moss", s)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="round")
    skirt(L, "moss", s + 1, 9, trim="ochre")
    apron(L, "green", s + 2, top=3, to=7, pocket=True)
    strap(L, "rope", bag="straw")
    boots(L, "leather", s + 3, height=3)


def hexer(L: Layer, s: int):
    """Black to the ankle, with a plum edge."""
    trousers(L, "soot", s)
    shirt(L, "soot", s + 1, sleeves="long", collar="round")
    skirt(L, "soot", s + 1, 10, trim="plum")
    coat(L, "plum", s + 2, skirts=9, trim="iron")
    belt(L, "dark_leather", row=8, pouches="soot", buckle="iron")
    boots(L, "soot", s + 3, height=3)


def wallwright(L: Layer, s: int):
    """A captive mason's sturdy apron, patched knees and iron-fastened belt."""
    trousers(L, "brown", s, knees=True)
    shirt(L, "slate", s + 1, sleeves="rolled", collar="round")
    apron(L, "ochre", s + 2, top=3, to=9, pocket=True)
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 3, height=5)
    grime(L, s + 4, amount=6)


def hollowed_defector(L: Layer, s: int):
    """A former Hollowed soldier's worn, belted military coat."""
    trousers(L, "soot", s, knees=True)
    shirt(L, "slate", s + 1, sleeves="long", collar="open")
    coat(L, "moss", s + 2, skirts=7, trim="iron")
    strap(L, "dark_leather", bag="iron")
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    gloves(L, "dark_leather", s + 3, rows=3)
    boots(L, "soot", s + 4, height=5)


def sapper(L: Layer, s: int):
    """A quilted blasting jacket, scorched."""
    trousers(L, "oat", s, knees=True)
    shirt(L, "ochre", s + 1, sleeves="long", collar="round")
    quilt(L, BODY)
    vest(L, "leather", s + 2, to=9, closed=True)
    belt(L, "dark_leather", row=8, pouches="red", buckle="iron")
    gloves(L, "dark_leather", s + 3, rows=5)
    boots(L, "dark_leather", s + 4, height=5)
    grime(L, s + 5, amount=14)


def zoologist(L: Layer, s: int):
    """Field clothes, all pockets."""
    trousers(L, "oat", s, knees=True)
    shirt(L, "cream", s + 1, sleeves="rolled", collar="open")
    vest(L, "moss", s + 2, to=8)
    strap(L, "leather", bag="glass")
    belt(L, "leather", row=8, pouches="dark_leather")
    boots(L, "leather", s + 3, height=6)


def lineman(L: Layer, s: int):
    """Insulated storm-blue coat, heavy leather gloves, and copper belt clasp (#3299)."""
    trousers(L, "soot", s, knees=True)
    shirt(L, "navy", s + 1, sleeves="long", collar="round")
    coat(L, "slate", s + 2, skirts=8, trim="ochre")
    gloves(L, "dark_leather", s + 3, rows=5)
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 4, height=6, cuff="iron")


def lens_grinder(L: Layer, s: int):
    """Prismatic-white linen smock, tinted leather apron, and clean optical cuffs (#3300)."""
    trousers(L, "cream", s)
    shirt(L, "linen", s + 1, sleeves="rolled", collar="round")
    apron(L, "slate", s + 2, top=3, to=8, pocket=True)
    strap(L, "leather", bag="glass")
    belt(L, "leather", row=8, pouches="oat", buckle="iron")
    boots(L, "leather", s + 3, height=4)


def kiln_glassblower(L: Layer, s: int):
    """Heavy heat-shield apron over crimson shirt, long furnace gloves, and kiln soot (#3301)."""
    trousers(L, "soot", s, knees=True)
    shirt(L, "madder", s + 1, sleeves="rolled", collar="open")
    apron(L, "dark_leather", s + 2, top=1, to=9, pocket=True)
    gloves(L, "leather", s + 3, rows=5)
    belt(L, "dark_leather", row=8, pouches="leather", buckle="iron")
    boots(L, "dark_leather", s + 4, height=5)
    grime(L, s + 5, amount=8)


def horologist(L: Layer, s: int):
    """Brass-buttoned waistcoat, tidy navy coat, and leather tool belt for Stillwork springs (#3302)."""
    trousers(L, "slate", s)
    shirt(L, "cream", s + 1, sleeves="long", collar="round")
    vest(L, "ochre", s + 2, to=8, closed=True)
    coat(L, "navy", s + 3, skirts=6, trim="ochre")
    belt(L, "leather", row=8, pouches="dark_leather", buckle="brass")
    boots(L, "dark_leather", s + 4, height=4)


# Weights are (female, male): how often each sex wears it.
BOTH = (1, 1)

# profession id ("" is common folk) -> [(outfit, weights)], Commons
TOWNSFOLK = {
    "": [("commoner_linen", (0, 3)), ("commoner_tunic", (1, 3)), ("commoner_jerkin", (0, 3)),
         ("commoner_smock", (3, 0)), ("commoner_dress", (3, 0)), ("commoner_kirtle", (3, 1))],
    **{p: [(p, BOTH)] for p in ("farmer", "herder", "fisher", "cook", "miner", "smith", "mechanic", "builder",
                                "scribe", "shepherd", "butcher", "tailor", "cartographer", "cleric", "fletcher",
                                "toolsmith", "armorer", "weaponsmith", "mason", "woodcutter", "gardener", "hunter",
                                "salter", "dyer", "glassblower", "brewer", "collier", "bookbinder")},
    "guard": [("guard", BOTH), ("guard_mail", BOTH)],
}
# role -> [(outfit, weights)], Legends
TRAVELLERS = {**{r: [(r, BOTH)] for r in ("merchant", "refugee", "pilgrim")},
              # an outfit of their own under the kettle helm (Ian, 2026-12-13, overruling #2235's refugee outfit; #1427)
              "bounty_hunter": [("bounty_hunter", BOTH)],
              # the story's people wear the three road outfits; their hats tell them apart (folk.TRAVELLER_WEARS)
              "magpie": [("refugee", BOTH)], "former_self": [("pilgrim", BOTH)], "noble": [("merchant", BOTH)],
              "courtier": [("merchant", BOTH)], "envoy": [("merchant", BOTH)], "courier": [("pilgrim", BOTH)],
              "mourner": [("pilgrim", BOTH)], "guard": [("refugee", BOTH)], "exile": [("refugee", BOTH)]}

OUTFITS = {f.__name__: f for f in (commoner_linen, commoner_tunic, commoner_jerkin, commoner_smock, commoner_dress,
                                   commoner_kirtle, farmer, herder, fisher, cook, miner, smith, mechanic, builder,
                                   scribe, shepherd, butcher, tailor, cartographer, cleric, fletcher, toolsmith, armorer,
                                   weaponsmith, mason, woodcutter, gardener, hunter, salter, dyer, glassblower,
                                   brewer, collier, bookbinder, guard, guard_mail, merchant, refugee, pilgrim)}
# Outfits added since: seeded after OUTFITS, so a new one leaves every older outfit's pixels as they were.
LATER_OUTFITS = {f.__name__: f for f in (bounty_hunter,)}

# specialist id -> outfit, Frontier
SPECIALISTS = {"mender": mender, "mechanist": mechanist, "peddler": shopkeeper, "wayfinder": wayfinder,
               "archivist": archivist, "builder": master_builder, "angler": angler, "arcanist": arcanist,
               "gunsmith": gunsmith, "herbalist": herbalist, "hexer": hexer, "sapper": sapper, "zoologist": zoologist,
               "lineman": lineman, "lens_grinder": lens_grinder, "glassblower": kiln_glassblower,
               "horologist": horologist, "wallwright": wallwright, "hollowed_defector": hollowed_defector}
