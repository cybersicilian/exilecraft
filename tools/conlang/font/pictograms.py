"""Pictograms: the drawn meanings logographic and partly pictographic scripts are built from.

Each pictogram is a picture of one thing (a sun, a tree, a hand) on the glyph lattice (x 0..4, y 0..6, row 6 on the
baseline), drawn simply enough to read at 5 x 7 pixels: long parallel strokes stay two lattice steps apart. Each has

- **anchors**, English words that say what it pictures; a word's meaning is the pictogram whose anchors its English
  gloss is nearest (the nano embedding, `embed/semantics.py`; without it, an exact anchor or a fixed fallback);
- a **place**, where it sits when it is the meaning half of a compound, as radicals do in Chinese: `left` (a narrow
  column), `top` (a lid), `under` (a foot) or `around` (a frame with room inside, `inner` its lattice box).

`meanings(gloss)` ranks every pictogram for a gloss. The catalogue is general: nothing in it is one language's."""
from __future__ import annotations

from dataclasses import dataclass
from functools import lru_cache

from glyphs import Skel

PICTURED = 0.62    # a gloss this near a pictogram's anchors is a picture of it (logosyllabic `pictured` words)
BARE = 0.80        # this near (or an anchor itself), the word may be written by the bare pictogram


@dataclass(frozen=True)
class Pictogram:
    name: str
    skel: tuple
    place: str
    anchors: tuple[str, ...]
    inner: tuple[float, float, float, float] = (1, 1, 3, 5)   # an `around` frame's room, in lattice units

    @property
    def strokes(self) -> Skel:
        return [list(s) for s in self.skel]


def _p(name: str, place: str, anchors: str, *strokes, inner=(1, 1, 3, 5)) -> Pictogram:
    return Pictogram(name, tuple(tuple(s) for s in strokes), place, tuple(anchors.split()), inner)


OCT = [(1, 1), (3, 1), (4, 2), (4, 4), (3, 5), (1, 5), (0, 4), (0, 2), (1, 1)]   # a ring

CATALOGUE: tuple[Pictogram, ...] = (
    _p("person", "left", "person man woman people folk human someone stranger",
       [(2, 0)], [(2, 2), (2, 4)], [(0, 3), (4, 3)], [(2, 4), (0, 6)], [(2, 4), (4, 6)]),
    _p("child", "left", "child son daughter baby young born kin brother sister",
       [(0, 0), (4, 0), (2, 2)], [(2, 2), (2, 6), (1, 6)], [(0, 3), (4, 3)]),
    _p("eye", "left", "eye see look watch sight seek find",
       [(0, 3), (2, 1), (4, 3), (2, 5), (0, 3)], [(2, 3)]),
    _p("mouth", "left", "mouth say speak word tell voice call name sing song",
       [(0, 2), (4, 2), (4, 5), (0, 5), (0, 2)]),
    _p("hand", "left", "hand hold take give grasp carry keep",
       [(2, 6), (2, 3)], [(2, 3), (0, 0)], [(2, 3), (2, 0)], [(2, 3), (4, 0)]),
    _p("foot", "under", "foot walk go run come step stand travel",
       [(1, 0), (1, 6), (4, 6)], [(4, 4)]),
    _p("heart", "left", "heart love feel think want fear hope mind",
       [(2, 6), (0, 3), (0, 1), (1, 0), (2, 1), (3, 0), (4, 1), (4, 3), (2, 6)]),
    _p("sun", "left", "sun day light bright morning dawn summer",
       OCT, [(2, 3)]),
    _p("moon", "left", "moon night month dark evening shadow",
       [(4, 0), (1, 0), (0, 2), (0, 4), (1, 6), (4, 6)], [(2, 2), (2, 4)]),
    _p("star", "top", "star heaven fate spark wish omen",
       [(2, 0), (2, 6)], [(0, 1), (4, 5)], [(0, 5), (4, 1)]),
    _p("rain", "top", "rain cloud storm weather wind sky",
       [(0, 3), (1, 1), (3, 1), (4, 3), (0, 3)], [(1, 5)], [(3, 5)]),
    _p("water", "left", "water river sea lake drink flow wet wave stream",
       [(0, 1), (1, 0), (2, 1), (3, 0), (4, 1)], [(0, 4), (1, 3), (2, 4), (3, 3), (4, 4)],
       [(0, 6), (1, 5), (2, 6), (3, 5), (4, 6)]),
    _p("fire", "under", "fire flame burn heat hot blaze smoke ember",
       [(0, 3), (0, 6), (4, 6), (4, 3)], [(2, 0), (1, 2), (2, 4), (3, 2), (2, 0)]),
    _p("mountain", "top", "mountain hill peak high cliff rise climb",
       [(0, 6), (4, 6)], [(0, 6), (0, 3)], [(2, 6), (2, 0)], [(4, 6), (4, 3)]),
    _p("stone", "left", "stone rock hard cave quarry boulder",
       [(0, 6), (1, 3), (3, 2), (4, 4), (4, 6), (0, 6)]),
    _p("field", "under", "field earth land ground farm soil world",
       [(0, 1), (4, 1), (4, 5), (0, 5), (0, 1)], [(2, 1), (2, 5)], [(0, 3), (4, 3)]),
    _p("tree", "left", "tree wood oak forest branch timber log elm root",
       [(2, 0), (2, 6)], [(0, 2), (4, 2)], [(2, 4), (0, 6)], [(2, 4), (4, 6)]),
    _p("plant", "top", "plant grass leaf herb flower seed grow green bloom",
       [(2, 6), (2, 2)], [(2, 4), (0, 2)], [(2, 4), (4, 2)], [(0, 6), (4, 6)]),
    _p("grain", "left", "grain bread food eat wheat harvest meal",
       [(2, 6), (2, 0)], [(0, 0), (1, 1)], [(4, 0), (3, 1)], [(0, 2), (1, 3)], [(4, 2), (3, 3)]),
    _p("beast", "left", "beast animal wolf dog horse cattle ox deer hunt",
       [(0, 0), (0, 2), (4, 2), (4, 0)], [(1, 2), (1, 6)], [(3, 2), (3, 6)]),
    _p("bird", "left", "bird fly wing feather crow eagle",
       [(0, 1), (2, 3), (4, 1)], [(2, 3), (2, 6)], [(0, 6), (4, 6)]),
    _p("fish", "left", "fish swim catch net",
       [(2, 0), (4, 2), (2, 4), (0, 2), (2, 0)], [(2, 4), (0, 6)], [(2, 4), (4, 6)]),
    _p("serpent", "left", "snake serpent worm dragon poison twist",
       [(4, 0), (0, 0), (0, 3), (4, 3), (4, 6), (0, 6)]),
    _p("house", "around", "house home hall room dwell live roof building inn",
       [(0, 6), (0, 2), (2, 0), (4, 2), (4, 6)], inner=(1, 2.5, 3, 6)),
    _p("gate", "around", "gate door open enter pass way",
       [(0, 6), (0, 0), (4, 0), (4, 6)], [(1, 1), (3, 1)], inner=(1, 2, 3, 6)),
    _p("wall", "around", "wall fort city town realm kingdom border keep",
       [(0, 0), (4, 0), (4, 6), (0, 6), (0, 0)]),
    _p("road", "under", "road path track journey street bridge",
       [(1, 0), (0, 6)], [(3, 0), (4, 6)], [(1, 3), (3, 3)]),
    _p("boat", "left", "boat ship sail row oar",
       [(0, 3), (1, 5), (3, 5), (4, 3), (0, 3)], [(2, 3), (2, 0)]),
    _p("blade", "left", "sword blade knife cut war fight kill battle",
       [(2, 0), (2, 6)], [(0, 4), (4, 4)], [(1, 1), (2, 0), (3, 1)]),
    _p("hammer", "left", "hammer axe tool strike smith build make craft forge",
       [(0, 0), (4, 0), (4, 2), (0, 2), (0, 0)], [(2, 2), (2, 6)]),
    _p("arrow", "left", "arrow bow shoot spear aim",
       [(2, 6), (2, 0)], [(0, 2), (2, 0), (4, 2)], [(0, 6), (2, 4), (4, 6)]),
    _p("shield", "left", "shield guard protect defend armour safe",
       [(0, 0), (4, 0), (4, 3), (2, 6), (0, 3), (0, 0)], [(2, 0), (2, 6)]),
    _p("vessel", "under", "pot cup jar vessel bowl brew pour wine ale potion",
       [(1, 0), (3, 0)], [(1, 0), (0, 2), (0, 5), (1, 6), (3, 6), (4, 5), (4, 2), (3, 0)]),
    _p("metal", "left", "metal iron gold silver copper bronze ore coin",
       [(0, 2), (2, 0), (4, 2), (0, 2)], [(0, 4), (4, 4)], [(2, 2), (2, 6)], [(0, 6), (4, 6)]),
    _p("thread", "left", "cloth thread weave rope tie sew cloak",
       [(3, 0), (1, 2), (3, 3), (1, 5)], [(2, 5), (2, 6)]),
    _p("crown", "top", "king queen crown lord rule prince princess throne chief",
       [(0, 6), (0, 1), (1, 3), (2, 0), (3, 3), (4, 1), (4, 6), (0, 6)]),
    _p("spirit", "left", "god spirit ghost holy pray soul magic curse dream",
       [(0, 0), (4, 0)], [(0, 2), (4, 2)], [(2, 2), (2, 6)], [(1, 4), (0, 6)], [(3, 4), (4, 6)]),
    _p("bone", "left", "death die dead bone grave skull tomb",
       [(0, 1), (1, 1), (1, 0)], [(1, 1), (3, 5)], [(3, 6), (3, 5), (4, 5)]),
    _p("great", "top", "great big large mighty much tall wide strong",
       [(0, 2), (4, 2)], [(2, 0), (2, 3)], [(2, 3), (0, 6)], [(2, 3), (4, 6)]),
    _p("small", "top", "small little few thin short",
       [(2, 0), (2, 6)], [(0, 3)], [(4, 3)]),
    _p("up", "top", "up above on upon over top",
       [(2, 0), (2, 6)], [(2, 3), (4, 3)], [(0, 6), (4, 6)]),
    _p("down", "under", "down under below low beneath fall deep",
       [(0, 0), (4, 0)], [(2, 0), (2, 6)], [(2, 3), (4, 3)]),
    _p("time", "left", "time old age year long ancient wait hour",
       [(0, 0), (4, 0), (0, 6), (4, 6), (0, 0)]),
)
BY_NAME = {p.name: p for p in CATALOGUE}

# signs that are not pictures of a meaning: they mark what is spelled by sound
NAME_OPEN: Skel = [[(2, 0), (1, 0), (0, 1), (0, 5), (1, 6), (2, 6)]]      # a cartouche's left end, before a name
NAME_CLOSE: Skel = [[(0, 0), (1, 0), (2, 1), (2, 5), (1, 6), (0, 6)], [(3, 2), (3, 4)]]   # its right end, tied
NAME_MARK: Skel = [[(0, 1), (2, 0), (4, 1), (4, 5), (2, 6), (0, 5), (0, 1)], [(2, 2), (2, 4)]]   # "a name"


def _sim(a: str, b: str) -> float:
    if a == b:
        return 1.0
    try:
        from semantics import available, similarity
    except ImportError:
        return 0.0
    return similarity(a, b) if available() else 0.0


@lru_cache(maxsize=4096)
def meanings(gloss: str) -> tuple[tuple[str, float], ...]:
    """Every pictogram for an English gloss, nearest first, with its nearness (the best of its anchors).
    Ties (no embedding, no anchor) fall back to a fixed order, so the same gloss always ranks the same."""
    g = gloss.lower().strip()
    scored = [(p.name, max(_sim(g, a) for a in p.anchors)) for p in CATALOGUE]
    return tuple(sorted(scored, key=lambda t: (-round(t[1], 4), t[0])))


def best(gloss: str) -> tuple[str, float]:
    return meanings(gloss)[0]
