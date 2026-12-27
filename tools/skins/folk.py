"""How people nobody built look and dress (docs/townsfolk-and-merchants.md, Looks): the tables the game casts them from
(Commons' look/Looks.java), the outfits they alone wear, and the specialists' own looks. Their bodies, hair and features
are the sleepers' kit (sleepers.py); what they wear over an outfit is the sleepers' clothes (clothes.py) and the trades'
own headgear (folk_gear.py)."""
from __future__ import annotations

import json
from dataclasses import dataclass, field
from functools import cache
from pathlib import Path

from PIL import Image

import folk_designs as D
from bake import COMMONS, FRONTIER, LEGENDS, ROOT, SEED, SEXES, body_image, png
from clothes import BARE_CROWN, CLOTHES, KINDS, SECONDS, SLIM, _split, worn
from folk_gear import GEAR, gear, texture
from garments import HAIR_COLOURS, RAMPS
from skin_kit import Layer, build
from sleepers import outfit

WIKI_FACES = ROOT / "tools/wiki/faces"  # a flattened skin each, for the wiki's portraits
BOTH = D.BOTH

# ---------------------------------------------------------------- casting: weights are (female, male)

TONES = {"porcelain": 2, "fair": 4, "rosy": 3, "light": 5, "honey": 4, "tan": 5, "olive": 5, "sienna": 4, "brown": 5,
         "umber_brown": 4, "deep": 4, "jet": 2}
EYES = {"brown": 10, "hazel": 4, "blue": 3, "green": 3, "grey": 2, "amber": 2, "black": 2}

HAIR = {"cropped": (1, 30), "parted": (8, 24), "bob": (24, 0), "long": (24, 5), "tied": (20, 8), "curly": (20, 16),
        "braid": (22, 0), "bun": (18, 0), "receding": (0, 14), "buzzed": (1, 14), "widows_peak": (0, 12), "slicked": (2, 12),
        "fringe": (16, 6), "bowl": (3, 8), "swept": (10, 18), "undercut": (1, 5), "pompadour": (0, 2), "mohawk": (1, 1),
        "topknot": (2, 5), "ponytail": (20, 4), "pigtails": (8, 0), "twin_braids": (12, 1), "crown_braid": (12, 0),
        "mullet": (1, 5), "shag": (8, 14), "wild": (4, 6), "afro": (10, 10), "dreads": (7, 7), "cornrows": (8, 6),
        "waves": (20, 5), "straight": (18, 4), "side_shave": (2, 2), "half_up": (16, 2), "tonsure": (0, 2)}
NATURAL = {**{c: 10 * w for c, (_, w) in HAIR_COLOURS.items()}, "platinum": 4, "strawberry": 5, "mahogany": 8,
           "silver": 6, "ash": 8}
BEARDS = {"stubble": 12, "moustache": 8, "goatee": 6, "chin_strip": 3, "chinstrap": 3, "short": 14, "full": 14,
          "walrus": 5, "handlebar": 3, "sideburns": 5, "mutton_chops": 4, "long": 5, "braided": 2, "forked": 2}
MAKEUP = {"lips": 6, "full_lips": 3, "eye_shadow": 2, "blush": 5, "shadow_and_lips": 1}
MARKS = {"freckles": 10, "moles": 6, "weathered": 4, "patches": 1}
SCARS = {"cheek": 4, "brow": 4, "lip": 3, "nose": 3, "chin": 3, "claw": 1, "burn": 2, "throat": 1, "arm": 4}
TATTOOS = {"arm_bands": 4, "wrist_bands": 5, "sleeve": 2, "knotwork": 3, "serpent": 1, "glyphs": 1}

# slot -> (how often it is filled, parts, colours); a slot not here is filled as a sleeper's rolled look fills it
SLOTS: dict[str, tuple[tuple[int, int], dict, dict]] = {
    "hair": ((98, 95), HAIR, NATURAL),
    "beard": ((0, 45), BEARDS, {}),
    "ears": ((0, 0), {}, {}),
    "makeup": ((22, 1), MAKEUP, {"rose": 5, "madder": 4, "plum": 2, "umber": 3}),
    "hide": ((35, 35), MARKS, {}),
    "scar": ((5, 12), SCARS, {}),
    "tattoo": ((4, 8), TATTOOS, {"soot": 4, "woad": 4, "umber": 3, "madder": 1}),
    "paint": ((0, 0), {}, {}),
    "odd_eye": ((1, 1), {}, {}),
    "outfit": ((0, 0), {}, {}),  # their role gives them one
}
# what children don't have: a slot, a part of one (slot/part) or a colour of one (slot#colour)
GROWN = ["physique", "beard", "makeup", "scar", "tattoo", "hair/receding", "hair/tonsure", "hide/weathered", "hair#grey",
         "hair#white", "hair#silver"]

# ---------------------------------------------------------------- what is worn over an outfit

FOLK_SLOT = {"face": "head", "neck": "chest", "hands": "chest", "waist": "legs"}


@dataclass(frozen=True)
class W:
    """Something worn: one of the clothes in a colour (a garment material), or a trade's gear; "" is nothing."""
    what: str = ""
    colour: str = ""
    weight: tuple[int, int] = BOTH

    def place(self) -> str:
        """The townsfolk look slot it is worn in: their kit has the four body slots, so the newer places fold into them."""
        place = CLOTHES[self.what].place if self.what in CLOTHES else "head"
        return FOLK_SLOT.get(place, place)


def natural(colour: str) -> str:
    """The tint that lands cloth on a garment material: its lightest shade, for cloth's grey is light. A colour
    written "#rrggbb" is the tint itself (a traveller's own cloth, off the garment ramps)."""
    return colour if colour.startswith("#") else "#" + RAMPS[colour][5]


@cache
def parts_of(ident: str) -> tuple[bool, bool, bool]:
    """Whether a garment has cloth, a second cloth and trim (clothes.KINDS)."""
    return tuple(bool(img.getbbox()) for img in _split(worn(ident, "wide")[0]))


def garb(w: W) -> dict:
    if not w.what:
        return weighed(w.weight)
    if w.what in GEAR:
        return {"shape": f"exile_commons:gear/{w.what}", **({"covers": True} if GEAR[w.what].covers else {}),
                "layers": [{"texture": texture(w.what)}], **weighed(w.weight)}
    layers = []
    for has, suffix in zip(parts_of(w.what), KINDS):
        if has:
            path = f"exile_core:textures/entity/clothes/{w.what}{suffix}"
            tint = natural(w.colour) if not suffix and w.colour else "#" + SECONDS[w.what][0] if suffix == "_second" else None
            layers.append({"texture": path + ".png", **({"slim": path + "_slim.png"} if CLOTHES[w.what].place in SLIM else {}),
                           **({"tint": tint} if tint else {})})
    covers = w.place() == "head" and w.what not in BARE_CROWN
    return {"shape": f"exile_core:clothes/{w.what}", **({"covers": True} if covers else {}), "layers": layers, **weighed(w.weight)}


def weighed(pair: tuple[int, int]) -> dict[str, int]:
    return {} if pair == BOTH else {"weight": pair[0]} if pair[0] == pair[1] else dict(zip(SEXES, pair))


def wears(*things: W) -> dict[str, list[dict]]:
    out: dict[str, list[dict]] = {}
    for w in things:
        out.setdefault(w.place(), []).append(garb(w))
    return out


_COMMON = [
    *[W("cap", c, (1, 4)) for c in ("wool", "brown", "moss", "slate")],
    *[W("kerchief", c, (4, 1)) for c in ("red", "blue", "ochre", "moss")],
    *[W("headscarf", c, (4, 0)) for c in ("linen", "madder", "teal")],
    *[W("wool_hat", c, (1, 2)) for c in ("navy", "madder")],
    *[W("wide_brim", c, (2, 2)) for c in ("straw", "brown")],
    W("headband", "ochre", (3, 1)), W("beret", "plum", (2, 1)), W("eyepatch", "", (1, 1)), W("spectacles", "", (2, 2)),
    *[W("shawl", c, (4, 0)) for c in ("madder", "slate", "ochre", "moss")],
    *[W("scarf", c, (2, 3)) for c in ("red", "blue", "wool")],
    *[W("waistcoat", c, (1, 5)) for c in ("brown", "slate", "moss")],
    W("jerkin", "leather", (1, 3)), W("poncho", "ochre", (1, 1)),
]
# how often common folk go without: nothing in the place, against the weights above
_BARE = {"head": (34, 34), "chest": (30, 30)}

# role -> what it wears, two of a place being alternatives; the rest go bare-headed, or in their village's accent
WEARS: dict[str, list[W]] = {
    "": _COMMON,
    "farmer": [W("wide_brim", "straw")], "herder": [W("kerchief", "red")], "fisher": [W("wide_brim", "oilskin")],
    "cook": [W("toque")], "miner": [W("lamp_helmet")], "mechanic": [W("goggles")], "builder": [W("cap", "wool")],
    "scribe": [W("skullcap", "plum")], "shepherd": [W("wide_brim", "straw"), W("scarf", "moss")],
    "butcher": [W("kerchief", "white")], "cartographer": [W("wide_brim", "brown")], "cleric": [W("skullcap", "madder")],
    "fletcher": [W("cap", "moss")], "armorer": [W("goggles")], "mason": [W("cap", "slate")], "woodcutter": [W("cap", "moss")],
    "gardener": [W("kerchief", "moss")], "hunter": [W("hood", "green")], "salter": [W("kerchief", "blue")],
    "dyer": [W("kerchief", "madder")], "glassblower": [W("goggles")], "brewer": [W("cap", "brown")], "guard": [W("kettle")],
    "collier": [W("cap", "soot")], "bookbinder": [W("spectacles")],
}
TRAVELLER_WEARS = {"merchant": [W("wide_brim", "dark_leather")], "refugee": [W("hood", "brown")], "pilgrim": [W("hood", "wool")],
                   "bounty_hunter": [W("kettle")],
                   # the story's people (Exile Legends): each known by a hat in a cloth of its own
                   "magpie": [W("hood", "#2c303a")], "former_self": [W("hood", "#6a828a")],
                   "noble": [W("feathered_cap", "#5a2338")], "courtier": [W("beret", "#2f4a6a")],
                   "envoy": [W("bicorne", "#2c3e5c")], "courier": [W("flat_cap", "#6a5a3a")],
                   "mourner": [W("veil", "#22201f")], "guard": [W("coif", "#8a8a86")], "exile": [W("hood", "#5c5446")]}

# village type -> what its people wear where their role leaves them bare; plains and swamp villages have none
ACCENTS = {"desert": [W("headscarf", "cream")], "snow": [W("fur_mantle", "white")], "taiga": [W("fur_mantle", "brown")],
           "savanna": [W("wide_brim", "straw")], "jungle": [W("wide_brim", "straw")]}

# ---------------------------------------------------------------- Frontier's specialists


@dataclass(frozen=True)
class Person:
    female: bool
    tone: str
    eyes: str
    hair: tuple[str, str] | None  # style, colour; None for people with no hair (the piglin)
    picks: dict = field(default_factory=dict)  # slot -> part or (part, colour)
    wears: tuple[W, ...] = ()
    dress: str = ""  # an outfit of another specialist's, for people without one of their own


PEOPLE: dict[str, Person] = {
    "mender": Person(True, "light", "green", ("braid", "auburn"), {"hide": "freckles", "face": "round"}),
    "mechanist": Person(False, "olive", "brown", ("cropped", "black"), {"beard": "full", "scar": "burn"}, (W("goggles"),)),
    "peddler": Person(False, "tan", "brown", ("receding", "grey"), {"beard": "full", "face": "smiling"}, (W("cap", "brown"),)),
    "wayfinder": Person(True, "brown", "brown", ("curly", "dark_brown"), {"face": "strong_jaw"}, (W("scarf", "ochre"),)),
    "archivist": Person(True, "fair", "blue", ("bun", "white"), {"face": "lined"}, (W("spectacles"),)),
    "builder": Person(False, "tan", "blue", ("cropped", "auburn"), {"beard": "full", "face": "broad_nose"}, (W("cap", "ochre"),)),
    "angler": Person(False, "rosy", "blue", ("shag", "silver"), {"beard": "mutton_chops", "hide": "weathered", "tattoo": ("wrist_bands", "woad")},
                     (W("wool_hat", "navy"),)),
    "arcanist": Person(True, "jet", "amber", ("afro", "black"), {"makeup": ("eye_shadow", "gold"), "tattoo": ("glyphs", "sky")},
                       (W("circlet"),)),
    "gunsmith": Person(True, "light", "grey", ("side_shave", "strawberry"), {"scar": "cheek", "tattoo": ("sleeve", "soot")},
                       (W("goggles"), W("bandolier"))),
    "herbalist": Person(True, "sienna", "hazel", ("twin_braids", "dark_brown"), {"hide": "freckles", "face": "smiling"},
                        (W("wide_brim", "straw"), W("shawl", "ochre"))),
    "hexer": Person(False, "porcelain", "black", ("slicked", "black"), {"beard": "goatee", "face": "hollow", "paint": ("chin_stripe", "soot")},
                    (W("hood", "plum"),)),
    "sapper": Person(False, "umber_brown", "brown", ("buzzed", "black"), {"beard": "handlebar", "scar": "brow"},
                     (W("kettle"), W("scarf", "red"))),
    "zoologist": Person(True, "honey", "green", ("ponytail", "chestnut"), {"hide": "weathered", "face": "round"}, (W("pith_helmet"),)),
    "realtor": Person(True, "olive", "green", ("bun", "dark_brown"), {"face": "smiling", "makeup": ("eye_shadow", "gold")},
                      (W("beret", "plum"), W("waistcoat", "navy")), dress="shopkeeper"),
    "delver": Person(False, "porcelain", "grey", ("cropped", "grey"), {"beard": "full", "scar": "brow"}, dress="miner"),
    # #13's four, in the outfit of the trade nearest theirs (female is the townsfolk file's "slim")
    "tinker_smith": Person(False, "tan", "grey", ("side_shave", "chestnut"), {"scar": "cheek"}, dress="gunsmith"),
    "verdant": Person(True, "sienna", "green", ("twin_braids", "dark_brown"), {"face": "smiling"}, dress="herbalist"),
    "gemcutter": Person(False, "umber_brown", "amber", ("bun", "black"), {"face": "lined"}, dress="miner"),
    "netmender": Person(True, "rosy", "blue", ("shag", "silver"), {"hide": "weathered"}, dress="angler"),
    # the invasions' two (#557) and the Cinder Host's freed captive (#2996), who has no hair
    "wallwright": Person(False, "brown", "grey", ("cropped", "grey"),
                         {"beard": "mutton_chops", "scar": "cheek", "face": "broad_nose"}),
    "hollowed_defector": Person(False, "fair", "black", ("slicked", "grey"), {"face": "hollow", "scar": "brow"}),
    "piglin_prisoner": Person(False, "bristle", "red", None,
                              {"ears": "pig", "face": "snout", "hide": "bristles", "scar": "burn"}, dress="refugee"),
    # Visiting trades share their craft's clothes, with individual features and work gear.
    "dyer": Person(True, "olive", "hazel", ("braid", "black"), {"hide": "freckles"}, (W("kerchief", "madder"),), dress="dyer"),
    "beekeeper": Person(True, "honey", "brown", ("bun", "auburn"), {"face": "round"}, (W("wide_brim", "straw"),), dress="gardener"),
    "sexton": Person(False, "deep", "grey", ("receding", "white"), {"face": "lined"}, (W("hood", "brown"),), dress="cleric"),
    "trapper": Person(False, "tan", "amber", ("shag", "black"), {"scar": "brow"}, (W("hood", "green"),), dress="hunter"),
    "apothecary": Person(True, "fair", "green", ("bob", "silver"), {"face": "lined"}, (W("spectacles"),), dress="herbalist"),
    "marshal": Person(False, "sienna", "black", ("cropped", "black"), {"beard": "short"}, (W("kettle"),), dress="guard_mail"),
    "stablemaster": Person(False, "rosy", "blue", ("tied", "auburn"), {"hide": "weathered"}, (W("cap", "moss"),), dress="herder"),
    "chronicler": Person(True, "brown", "amber", ("curly", "silver"), {"face": "round"}, (W("spectacles"),), dress="scribe"),
    "chirurgeon": Person(True, "porcelain", "grey", ("tied", "dark_brown"), {"scar": "cheek"}, (W("kerchief", "white"),), dress="mender"),
    "barber": Person(True, "umber_brown", "green", ("side_shave", "black"), {"face": "smiling"}, dress="shopkeeper"),
    "shipwright": Person(False, "olive", "brown", ("cropped", "grey"), {"hide": "weathered"}, (W("wool_hat", "navy"),), dress="woodcutter"),
    "prospector": Person(False, "light", "green", ("tied", "chestnut"), {"beard": "full"}, (W("lamp_helmet"),), dress="miner"),
    "cook": Person(False, "brown", "hazel", ("curly", "black"), {"face": "smiling"}, (W("kerchief", "white"),), dress="cook"),
    "potter": Person(False, "deep", "brown", ("buzzed", "grey"), {"scar": "burn"}, (W("cap", "slate"),), dress="mason"),
    "fossil_hunter": Person(False, "fair", "grey", ("parted", "dark_brown"), {"beard": "moustache"}, (W("pith_helmet"),), dress="zoologist"),
    "aeronaut": Person(True, "sienna", "blue", ("ponytail", "black"), {"face": "strong_jaw"}, (W("goggles"),), dress="mechanist"),
    "photographer": Person(True, "jet", "brown", ("waves", "silver"), {"face": "lined"}, (W("beret", "plum"),), dress="lens_grinder"),
    "brewer": Person(False, "honey", "hazel", ("receding", "chestnut"), {"beard": "mutton_chops"}, (W("cap", "brown"),), dress="brewer"),
    "clothier": Person(True, "rosy", "grey", ("crown_braid", "strawberry"), {"hide": "freckles"}, (W("shawl", "ochre"),), dress="tailor"),
    # Act 10 Reach residents (#3299, #3300, #3301, #3302)
    "lineman": Person(False, "olive", "blue", ("cropped", "silver"), {"beard": "short", "scar": "burn"}, (W("goggles"),)),
    "lens_grinder": Person(True, "fair", "amber", ("bun", "silver"), {"face": "lined"}, (W("spectacles"),)),
    "glassblower": Person(True, "tan", "amber", ("braid", "chestnut"), {"hide": "freckles", "scar": "burn"}, (W("goggles"),)),
    "horologist": Person(False, "honey", "grey", ("parted", "silver"), {"beard": "moustache", "face": "lined"}, (W("spectacles"),)),
}

# specialists of other mods, by their full id, each written to that mod's exile_looks/residents.json; they wear a
# townsfolk outfit (dress), having none of their own
COMMAND = ROOT / "mods/exile-command/src/main/resources/assets/exile_command"
OTHERS: dict[str, tuple[Path, Person]] = {
    # a cavern town's Delve Guide (#2764): the miner's outfit under a lamp helmet, a madder scarf to tell them from miners
    "exile_command:delve_guide": (COMMAND, Person(False, "deep", "amber", ("tied", "black"), {"beard": "short", "hide": "weathered", "scar": "brow"},
                                                  (W("lamp_helmet"), W("scarf", "madder")), dress="miner")),
}


def everyone() -> dict[str, Person]:
    """Every specialist with a look of their own, by full id."""
    return {**{f"exile_frontier:{k}": p for k, p in PEOPLE.items()}, **{k: p for k, (_, p) in OTHERS.items()}}


def person_entry(p: Person, dress: str) -> dict:
    return {"look": look(p, dress), **({"wears": wears(*p.wears)} if p.wears else {})}


def look(p: Person, dress: str) -> dict:
    def pick(v) -> dict:
        return {"part": v} if isinstance(v, str) else {"part": v[0], "colour": v[1]}
    picks = {**({"hair": pick(p.hair)} if p.hair else {}), **{k: pick(v) for k, v in p.picks.items()}, "outfit": pick(dress)}
    return {"tone": p.tone, "eyes": p.eyes, "picks": picks}


# ---------------------------------------------------------------- output

def outfit_image(name: str, slim: bool = False) -> Image.Image:
    special = {f.__name__: i for i, f in enumerate(D.SPECIALISTS.values())}
    L = Layer()
    with build("slim" if slim else "wide"):
        if name in special:
            list(D.SPECIALISTS.values())[special[name]](L, SEED + 900 + special[name] * 17)
        elif name in D.LATER_OUTFITS:
            D.LATER_OUTFITS[name](L, SEED + 300 + (len(D.OUTFITS) + list(D.LATER_OUTFITS).index(name)) * 13)
        else:
            D.OUTFITS[name](L, SEED + 300 + sorted(D.OUTFITS).index(name) * 13)
    return L.render(RAMPS)


def outfit_files(base: Path, names) -> dict[Path, bytes]:
    return {base / f"textures/entity/folk/outfit/{n}{'_slim' if slim else ''}.png": png(outfit_image(n, slim))
            for n in names for slim in (False, True)}


def casting() -> dict:
    def slot(chance, parts, colours) -> dict:
        out = weighed(chance) or {"weight": 1}
        if parts:
            out["parts"] = {k: weighed(v if isinstance(v, tuple) else (v, v)) for k, v in parts.items()}
        if colours:
            out["colours"] = colours
        return out
    return {"tones": TONES, "eyes": EYES, "slots": {k: slot(*v) for k, v in SLOTS.items()}, "grown": GROWN}


def role(entries, worn_: list[W]) -> dict:
    over = wears(*worn_)
    if worn_ is _COMMON:
        for place, pair in _BARE.items():
            over[place].insert(0, weighed(pair))
    return {"outfits": [{"part": n, **weighed(pair)} for n, pair in entries], **({"wears": over} if over else {})}


def js(data: dict) -> bytes:
    return (json.dumps(data, indent=1) + "\n").encode()


def local(name: str, ns: str) -> dict:
    """An outfit only these people wear: no sleeper is offered it."""
    return {**outfit(name, ns), "species": ["townsfolk"]}


def folk() -> dict[Path, bytes]:
    out = {**gear()}
    out.update(outfit_files(COMMONS, [n for entries in D.TOWNSFOLK.values() for n, _ in entries]))
    out.update(outfit_files(LEGENDS, sorted({n for entries in D.TRAVELLERS.values() for n, _ in entries})))
    out.update(outfit_files(FRONTIER, [f.__name__ for f in D.SPECIALISTS.values()]))
    out[COMMONS / "exile_looks/townsfolk.json"] = js({
        "casting": casting(),
        "roles": {k: role(v, WEARS.get(k, [])) for k, v in D.TOWNSFOLK.items()},
        "accents": {k: {"wears": wears(*v)} for k, v in ACCENTS.items()}})
    out[LEGENDS / "exile_looks/travellers.json"] = js({
        "roles": {k: role(v, TRAVELLER_WEARS.get(k, [])) for k, v in D.TRAVELLERS.items()}})
    out[COMMONS / "exile_appearance/townsfolk.json"] = js({"parts": [local(n, "exile_commons") for n, _ in D.TOWNSFOLK["guard"]]})
    out[FRONTIER / "exile_appearance/residents.json"] = js({
        "parts": [local(f.__name__, "exile_frontier") for f in D.SPECIALISTS.values()]})
    out[FRONTIER / "exile_looks/residents.json"] = js({"people": {
        f"exile_frontier:{k}": person_entry(p, p.dress or D.SPECIALISTS[k].__name__) for k, p in PEOPLE.items()}})
    for base in {b for b, _ in OTHERS.values()}:
        out[base / "exile_looks/residents.json"] = js({"people": {
            k: person_entry(p, p.dress) for k, (b, p) in OTHERS.items() if b == base}})
    return out
