"""Each boss's hands, for ``geo_hands.posed`` (Ian, 2026-12-09: "things like dread lich and vohr and kaplan need
attention paid to their hand posing").

``SPECS[model]`` names the model's hands, the pose each takes when a clip says nothing, what each clip does with each
hand over time, and the props held. ``posed(model, geo, clips, hide, skip)`` is the hook ``bosses.py`` and
``bake_clips.py`` call after ``unclip``: a model without a spec passes through untouched. Closing a fist and turning a
wrist onto a haft moves the prop off the path ``unclip`` cleared (Vohr's scythe fittings into her arm, #2161), so the
clips are cleared once more after the hands are posed, with the fingers and what they hold left as posed
(``carried``): the wrist and the joints above it turn instead, carrying fist and prop together. Times are the clip's seconds; poses are
``geo_hands.POSES`` names (rest, grip, fist, claw, splay, cup, point, clench), eased from one key to the next.
"""
from __future__ import annotations

from geo_grip import Prop
from geo_hands import Follow, Hand, Hold, Spec, posed as hands_posed
from geo_unclip import unclip
from glove import hand as glove_hand


def bone_hand(side: str) -> Hand:
    """A skeleton's hand (the Dread Lich's, Anu's): four fingers and a thumb, each split at the middle joint by
    ``geo_hands.split``, hanging from a palm whose fingers close toward its front (-z) and fan about z."""
    s = 1 if side == "r" else -1
    return Hand(f"hand_{side}", tuple((f"finger_{i}_{side}", f"finger_{i}_tip_{side}") for i in range(4)),
                (f"thumb_{side}", f"thumb_tip_{side}"), (-1.0, 0.0, 0.0), (0.0, 0.0, float(s)), (-0.7, 0.0, 0.7 * s))


# The Dread Lich (plan 28): the staff never leaves his right fist; his left hand does the work of each spell.
LICH = Spec(
    hands=[bone_hand("r"), bone_hand("l")],
    default={"hand_r": "grip", "hand_l": "rest"},
    holds={"hand_r": Hold(Prop("staff", (-11.0, 0.0, -1.0), (0.0, 1.0, 0.0), (0.0, 0.0, -1.0)))},
    tracks={
        # The idle: the free claw flexes slowly, as if counting.
        "idle": {"hand_l": [(0.0, "rest"), (1.5, "claw"), (3.0, "rest")]},
        "rise": {"hand_l": [(0.0, "claw"), (2.8, "claw"), (4.0, "rest")],
                 "hand_r": [(0.0, "clench"), (2.8, "grip")]},
        "skull_windup": {"hand_l": [(0.0, "rest"), (0.85, "claw"), (1.0, "splay"), (1.5, "rest")]},
        "chill": {"hand_l": [(0.0, "rest"), (0.9, "claw"), (1.2, "splay"), (1.6, "splay"), (1.8, "rest")]},
        # Palm up to call them, then the grasp as the staff strikes the floor.
        "raise": {"hand_l": [(0.0, "rest"), (0.9, "cup"), (1.3, "claw"), (1.8, "rest")]},
        "ossuary": {"hand_l": [(0.0, "rest"), (1.0, "splay"), (1.5, "fist"), (2.0, "rest")]},
        "wail": {"hand_l": [(0.0, "rest"), (0.9, "claw"), (1.4, "splay"), (2.0, "rest")]},
        "dissolve": {"hand_l": [(0.0, "rest"), (0.6, "splay"), (1.5, "splay")]},
        "reform": {"hand_l": [(0.0, "claw"), (1.4, "claw"), (2.0, "rest")]},
        "unmade": {"hand_l": [(0.0, "claw"), (0.9, "claw"), (1.5, "rest")]},
        # The register lies open on his left palm while he reads the names.
        "rollcall": {"hand_l": [(0.0, "rest"), (0.8, "cup"), (12.4, "cup"), (13.0, "rest")]},
        "entomb": {"hand_l": [(0.0, "rest"), (0.6, "claw"), (1.0, "clench"), (1.6, "rest")]},
        "stagger": {"hand_l": [(0.0, "rest"), (0.15, "splay"), (0.45, "claw"), (1.2, "rest")],
                    "hand_r": [(0.0, "grip"), (0.15, "clench"), (0.6, "grip")]},
        "death": {"hand_l": [(0.0, "rest"), (1.2, "claw"), (2.4, "splay"), (5.0, "rest")],
                  "hand_r": [(0.0, "grip"), (1.2, "clench"), (2.4, "grip")]},
    })



def jester_hand(side: str) -> Hand:
    """Vohr's long white hand: four fingers in a row front to back (knuckle, middle joint, gold talon), the palm facing
    her body, so they close inward about z; the thumb, on the palm's front edge, folds across it and back."""
    s = 1 if side == "left" else -1
    return Hand(f"{side}_hand", tuple((f"{side}_finger_{i}", f"{side}_finger_{i}_tip") for i in range(4)),
                (f"{side}_thumb",), (0.0, 0.0, float(s)), (1.0, 0.0, 0.0), (0.7, 0.0, 0.7 * s))


# Vohr Ym Terat (plan 23): the scythe's haft runs through her right fist; her left hand is the showman's, flourishing
# every cue, the held spike closing it.
VOHR = Spec(
    hands=[jester_hand("right"), jester_hand("left")],
    default={"right_hand": "grip", "left_hand": "rest"},
    holds={"right_hand": Hold(Prop("scythe", (-9.5, 2.0, 0.0), (0.0, 1.0, 0.0), (-1.0, 0.0, 0.0))),
           "left_hand": Hold(Prop("held_spike", (9.5, 20.0, -1.0), (0.0, 1.0, 0.0), (0.0, 0.0, -1.0)), only=("pierce",))},
    # Her clips key the old one-piece talons' curl (``left_claws``): the new fingers take the shape it meant.
    follow={"left_hand": Follow("left_claws")},
    tracks={
        # Pierce: the claw reaches up to the spire, the fist draws the spike, the hand flies open on the throw,
        # beckons it back, snaps shut on it at 2.6 s and drives it home.
        "pierce": {"left_hand": [(0.0, "rest"), (0.45, "claw"), (0.6, "fist"), (1.2, "fist"), (1.3, "splay"),
                                 (1.95, "claw"), (2.15, "cup"), (2.35, "claw"), (2.5, "claw"), (2.6, "fist"),
                                 (3.1, "fist"), (3.4, "rest")]},
    })

# Anu (plan 27): no prop in either hand; his wrapped hands shape each move: cupped to weigh and to scoop the heart back,
# splayed as the sun bolt gathers and as the ash rings go out, clawed as the pan buckles him, gripping the beam's arms
# when he lifts it over his head to swap the pans.
ANU = Spec(
    hands=[bone_hand("r"), bone_hand("l")],
    default={"hand_r": "rest", "hand_l": "rest"},
    tracks={
        "idle": {"hand_l": [(0.0, "rest"), (1.5, "cup"), (3.0, "rest")]},
        "rise": {"hand_l": [(0.0, "claw"), (3.6, "claw"), (5.0, "rest")],
                 "hand_r": [(0.0, "claw"), (3.6, "claw"), (5.0, "rest")]},
        "bolt_windup": {"hand_l": [(0.0, "rest"), (0.8, "splay"), (1.0, "splay"), (1.5, "rest")],
                        "hand_r": [(0.0, "rest"), (0.8, "splay"), (1.0, "splay"), (1.5, "rest")]},
        "gore": {"hand_l": [(0.0, "rest"), (0.6, "fist"), (1.0, "fist"), (1.4, "rest")],
                 "hand_r": [(0.0, "rest"), (0.6, "fist"), (1.0, "fist"), (1.4, "rest")]},
        "sweep_l": {"hand_l": [(0.0, "rest"), (0.9, "claw"), (1.1, "splay"), (1.8, "rest")]},
        "sweep_r": {"hand_r": [(0.0, "rest"), (0.9, "claw"), (1.1, "splay"), (1.8, "rest")]},
        "ash": {"hand_l": [(0.0, "rest"), (0.9, "cup"), (1.2, "splay"), (1.9, "splay"), (2.4, "rest")],
                "hand_r": [(0.0, "rest"), (0.9, "cup"), (1.2, "splay"), (1.9, "splay"), (2.4, "rest")]},
        # The feather set on a player: the hand held out, palm down, then open.
        "weigh": {"hand_r": [(0.0, "rest"), (0.4, "cup"), (0.5, "point"), (1.0, "point"), (1.4, "rest")]},
        "swap": {"hand_l": [(0.0, "rest"), (0.4, "grip"), (1.1, "grip"), (1.5, "rest")],
                 "hand_r": [(0.0, "rest"), (0.4, "grip"), (1.1, "grip"), (1.5, "rest")]},
        "ground": {"hand_l": [(0.0, "rest"), (0.6, "splay"), (0.9, "claw")],
                   "hand_r": [(0.0, "rest"), (0.6, "splay"), (0.9, "claw")]},
        "ground_feather": {"hand_l": [(0.0, "rest"), (0.5, "splay"), (0.8, "claw")],
                           "hand_r": [(0.0, "rest"), (0.5, "splay"), (0.8, "claw")]},
        "spill": {"hand_l": [(0.0, "claw"), (0.4, "claw"), (1.0, "splay")],
                  "hand_r": [(0.0, "claw"), (0.4, "claw"), (1.0, "splay")]},
        "regather": {"hand_l": [(0.0, "splay"), (0.8, "cup"), (1.3, "cup"), (2.0, "rest")],
                     "hand_r": [(0.0, "splay"), (0.8, "cup"), (1.3, "cup"), (2.0, "rest")]},
        "last_weighing": {"hand_l": [(0.0, "rest"), (1.2, "splay")], "hand_r": [(0.0, "rest"), (1.2, "splay")]},
        "stagger": {"hand_l": [(0.0, "rest"), (0.15, "splay"), (0.45, "claw"), (1.2, "rest")],
                    "hand_r": [(0.0, "rest"), (0.15, "splay"), (0.45, "claw"), (1.2, "rest")]},
        "death": {"hand_l": [(0.0, "rest"), (2.0, "claw"), (4.0, "splay"), (6.0, "rest")],
                  "hand_r": [(0.0, "rest"), (2.0, "claw"), (4.0, "splay"), (6.0, "rest")]},
    })

# The Dread Queen (plan 29): the staff in her left fist and the sword in her right, through every clip.
QUEEN = Spec(
    hands=[glove_hand("hand_l", 1), glove_hand("hand_r", -1)],
    default={"hand_l": "grip", "hand_r": "grip"},
    holds={"hand_l": Hold(Prop("staff", (11.25, 0.0, -8.75), (0.0, 1.0, 0.0), (0.0, 0.0, -1.0))),
           "hand_r": Hold(Prop("sword", (-7.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, -1.0)))},
    tracks={
        "death": {"hand_l": [(0.0, "grip"), (1.0, "clench"), (2.2, "grip")],
                  "hand_r": [(0.0, "grip"), (1.0, "clench"), (2.2, "grip")]},
    })

# The Archon (plan 22): the Long Fork in his right fist; his left hand counts: it points at the pods, closes on the
# Take, opens on the Put back, draws the seal with one finger and bears him up on spread
# fingertips when he kneels (gait.py plants the hand with its fingers straight).
_LEAN = {"left_hand": [(0.0, "splay")]}
ARCHON = Spec(
    hands=[glove_hand("left_hand", 1), glove_hand("right_hand", -1)],
    default={"left_hand": "rest", "right_hand": "grip"},
    # Hanging at his side the fork stands square to his fist's tube, so the wrist is cocked forward a full right angle.
    holds={"right_hand": Hold(Prop("fork", (-8.0, 0.0, -3.0), (0.0, 1.0, 0.0), (0.0, 0.0, -1.0)), reach=100.0, way=-1.0)},
    tracks={
        "idle": {"left_hand": [(0.0, "rest"), (1.5, "cup"), (3.0, "rest")]},
        "vent_call": {"left_hand": [(0.0, "rest"), (0.35, "point"), (0.7, "point"), (1.0, "rest")]},
        "take": {"left_hand": [(0.0, "rest"), (0.3, "splay"), (0.4, "fist"), (0.65, "fist"), (0.9, "rest")]},
        "put_back": {"left_hand": [(0.0, "fist"), (0.33, "fist"), (0.45, "splay"), (0.65, "splay"), (0.9, "rest")]},
        "seal_draw": {"left_hand": [(0.0, "rest"), (0.2, "point"), (1.3, "point"), (1.7, "rest")]},
        "long_step": {"left_hand": [(0.0, "rest"), (0.7, "claw"), (1.2, "splay"), (1.5, "fist"), (2.0, "rest")]},
        "flinch": {"left_hand": [(0.0, "rest"), (0.12, "splay"), (0.5, "claw"), (0.9, "rest")]},
        "counted_out": {"left_hand": [(0.0, "rest"), (0.4, "splay"), (2.6, "claw"), (2.8, "clench"), (3.2, "fist")]},
        "finisher_mark": {"left_hand": [(0.0, "rest"), (0.4, "splay")]},
        "finisher_seize": {"left_hand": [(0.0, "splay"), (0.6, "claw")]},
        "finisher_kill": {"left_hand": [(0.0, "claw"), (1.6, "claw"), (1.8, "clench"), (2.2, "fist")]},
        "finisher_break": {"left_hand": [(0.0, "fist"), (0.15, "splay"), (0.6, "splay"), (0.9, "rest")]},
        "death": {"left_hand": [(0.0, "rest"), (1.2, "claw"), (3.0, "rest")]},
        **{clip: _LEAN for clip in ("brace_left", "brace_right", "crutch_left", "crutch_right")},
    })

# Kaplan is not here: his clips key every joint of his hands themselves (boss_drafts/kaplan_limbs.py).
SPECS: dict[str, Spec] = {"dread_lich": LICH, "vohr_ym_terat": VOHR, "anu": ANU, "dread_queen": QUEEN,
                          "archon": ARCHON}

# Models whose hands are drawn round what they hold (``glove.py``): the fingers cross the haft until they are posed, so
# their clips are cleared of self-collision once, after the hands, and not before as well.
POSED_FIRST = {"dread_queen", "archon"}


def carried(model: str, geo: dict) -> set[str]:
    """The bones a model's hands close and carry: everything under each palm (fingers, a held prop and its parts) and
    the joints ``links`` flex. The palm itself is not among them: turning the wrist keeps the fist shut on its prop."""
    spec = SPECS.get(model)
    if spec is None:
        return set()
    children: dict[str, list[str]] = {}
    for bone in geo["bones"]:
        children.setdefault(bone.get("parent"), []).append(bone["name"])
    out = set(spec.links)
    for hand in spec.hands:
        todo = list(children.get(hand.palm, []))
        while todo:
            name = todo.pop()
            out.add(name)
            todo.extend(children.get(name, []))
    return out


def posed(model: str, geo: dict, clips: dict, hide: set[str] | None = None, skip: set[str] = frozenset(),
          pins: dict[str, set[str]] | None = None) -> dict:
    """``clips`` with the model's hands posed; given ``hide`` (``geo_unclip.still``), ``skip`` (the clips left as
    drafted) and ``pins`` (clip: the bones it plants), turned clear of itself again with the hands' work kept (see the
    module)."""
    spec = SPECS.get(model)
    if not spec:
        return clips
    out = hands_posed(geo, clips, spec)
    if hide is not None:
        out, _ = unclip(geo, out, hide, skip, keep=carried(model, geo), pins=pins)
    return out
