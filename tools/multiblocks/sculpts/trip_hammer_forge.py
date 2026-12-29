"""The trip-hammer forge, sculpted (#2550, the proof of the look kit's pipeline; docs/multiblock-look-and-panels.md).

Foundry era (Act 6), on the Foundry sheet. The frame (exile/multiblocks/trip_hammer_forge.json) is 3 wide, 3 high and
2 deep, the controller (the cam shaft) in the middle of the back row, the front to the south; the anvil stands in the
cell in front of the hearth and is a real block. Model texels are the controller cell's: x -16..32, y -16..32, back
row z 0..16, front row z 16..32 (left clear but for the hammer over the anvil).

The brief (in place of the concept sheet): a cast-iron gantry you read from across a valley as an A-frame, its two
posts braced by raking struts to the front and by knee braces under the top beam; a fulcrum beam in hazard paint
carrying the helve's pillow blocks; a cast hearth with its fire door and ember bed; a centrifugal blower on the
west with its duct into the hearth and its drive pulley; the cam wheel on the shaft, its tappet lifting the helve's
tail; a quench tank on the east; an air gauge on the west post. The hammer (the signature part) is a banded helve on
its pin boss with a tappet plate at the tail and a heavy head with its die, drawn level (striking).

Run through tools/multiblocks/sculpts/run.py (Blender builds it, the models are read back out of Blender).
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "blender"))
import sculpt as s  # noqa: E402

T = "exile_core:formed/foundry/"
PLATE, PANEL, CHEQUER, PORT = T + "steel_plate", T + "cast_iron_panel", T + "chequer_plate", T + "furnace_port"
FLANGE, HAZARD, PIPE, DIAL = T + "bolted_flange", T + "hazard_stripe", T + "pipe_run", T + "face_trip_hammer_forge"
WELD, HATCH = T + "rust_weld", T + "steel_hatch"

PIVOT = (8, 13.5, 9)


def _bed() -> list[s.Element]:
    """The cast bed the whole machine stands on, its front edge in hazard paint."""
    return s.box((-16, -16, 0), (32, -14, 16), {"up": CHEQUER, "south": HAZARD, "*": PLATE})


def _hearth() -> list[s.Element]:
    out = s.box((1, -14, 1), (15, -6, 15), {"up": None, "*": PANEL})
    out += s.box((4, -13, 15), (12, -7, 16), {"south": PORT, "north": None, "*": PLATE}, uv="centre")  # fire door
    out += s.box((2, -7, 2), (14, -6, 14), {"up": WELD, "*": None})  # the ash bed
    out += s.box((4, -6, 4), (12, -5.5, 12), {"up": PORT, "*": PORT}, uv="centre")  # the coals
    for frm, to in (((0, -6, 0), (16, -4, 2)), ((0, -6, 14), (16, -4, 16)), ((0, -6, 2), (2, -4, 14)),
                    ((14, -6, 2), (16, -4, 14))):
        out += s.box(frm, to, PLATE)  # the hearth's rim
    return out


def _blower() -> list[s.Element]:
    """A centrifugal blower (the encased fan's cell): its round housing, hub, duct to the hearth and drive pulley."""
    out = s.box((-14, -12, 3), (-2, -4, 13), {"south": PANEL, "north": PANEL, "*": PLATE})
    out += s.box((-12, -14, 3), (-4, -2, 13), {"south": PANEL, "north": PANEL, "*": PLATE})
    out += s.box((-11, -11, 13), (-5, -5, 14), {"south": FLANGE, "north": None, "*": PLATE}, uv="centre")  # hub
    out += s.box((-2, -11, 6), (1, -7, 10), {"west": None, "east": None, "*": PIPE})  # duct
    out += s.box((-1.5, -12, 5), (-0.5, -6, 11), {"west": FLANGE, "east": FLANGE, "*": PLATE}, uv="centre")  # collar
    out += s.box((-16, -11, 5), (-14, -5, 11), {"west": FLANGE, "east": None, "*": PLATE}, uv="centre")  # pulley
    return out


def _frame() -> list[s.Element]:
    west = s.box((-16, -14, 0), (-12, 28, 4), {"*": PLATE, "down": None, "up": None})
    # A raking strut from the post to a foot at the front: turned back about x, its foot on the bed.
    west += s.box((-15, -15, 6.5), (-12, 15, 9.5), PLATE, s.Turn("x", -22.5, (-13.5, 0, 8)))
    # A knee brace under the top beam.
    west += s.box((-13.5, 23, 1), (-2.5, 25, 4), PLATE, s.Turn("z", 45.0, (-8, 24, 2.5)))
    out = west + s.mirror_x(west, 8)
    out += s.box((-16, 28, 0), (32, 32, 5), {"up": CHEQUER, "west": FLANGE, "east": FLANGE, "*": PLATE})  # top beam
    out += s.box((-12, 8, 6), (28, 12, 12), {"south": HAZARD, "*": PLATE})  # the fulcrum beam
    for x0 in (3, 10):  # the helve's pillow blocks
        out += s.box((x0, 12, 7), (x0 + 3, 15.5, 11), {"west": FLANGE, "east": FLANGE, "*": PLATE}, uv="centre")
    out += s.box((-15, 1, 4), (-10, 6, 5), {"south": DIAL, "north": None, "*": PLATE}, uv="centre")  # air gauge
    return out


def _shaft() -> list[s.Element]:
    """The cam shaft (the controller) coming in from behind, its cam wheel and the tappet under the helve's tail."""
    out = s.box((6, 3, -2), (10, 7, 2), {"north": FLANGE, "south": None, "*": PIPE})
    out += s.box((3, 2, 2), (13, 8, 5), {"north": FLANGE, "south": FLANGE, "*": PLATE}, uv="centre")
    out += s.box((5, 0, 2), (11, 10, 5), {"north": FLANGE, "south": FLANGE, "*": PLATE}, uv="centre")
    out += s.box((6.5, 10, 2.5), (9.5, 12, 4.5), HATCH, uv="centre")
    return out


def _quench() -> list[s.Element]:
    out = s.box((18, -14, 2), (30, -7, 14), {"up": WELD, "*": PLATE})
    for frm, to in (((17.5, -7, 1.5), (30.5, -6, 2.5)), ((17.5, -7, 13.5), (30.5, -6, 14.5)),
                    ((17.5, -7, 2.5), (18.5, -6, 13.5)), ((29.5, -7, 2.5), (30.5, -6, 13.5))):
        out += s.box(frm, to, PLATE)
    return out


def body() -> list[s.Element]:
    return _bed() + _hearth() + _blower() + _frame() + _shaft() + _quench()


def arm() -> list[s.Element]:
    out = s.box((6.5, 12, 0), (9.5, 15, 27), {"north": FLANGE, "south": None, "*": PIPE})  # the helve
    for z in (4, 15, 19):
        out += s.box((6, 11.5, z), (10, 15.5, z + 1), PLATE)  # its bands
    out += s.box((5, 12.5, 8), (11, 14.5, 10), {"west": FLANGE, "east": FLANGE, "*": PLATE}, uv="centre")  # pin boss
    out += s.box((6, 11, 1), (10, 12, 5), HATCH, uv="centre")  # the tappet plate the cam lifts
    out += s.box((4.5, 4, 21), (11.5, 13, 28), {"up": CHEQUER, "*": HATCH})  # the head
    out += s.box((5.5, 2, 22), (10.5, 4, 27), {"down": CHEQUER, "*": PLATE})  # its die
    return out


BODY_NOTE = ("The trip-hammer forge's still body (#2299), sculpted (#2550: tools/multiblocks/sculpts/"
             "trip_hammer_forge.py, run through Blender; edit the sculpt, not this file). Drawn by the master at the "
             "controller cell (the cam shaft, 0,0,0) over the 3 wide, 2 deep, 3 high frame, front to the south: a "
             "cast-iron A-frame gantry, the hazard-painted fulcrum beam with the helve's pillow blocks, the cast hearth, "
             "the blower on the west, the cam wheel, a quench tank on the east. The anvil in front of the hearth is a "
             "real block. The moving hammer is trip_hammer_forge_arm.")
ARM_NOTE = ("The trip hammer's arm (#2299), sculpted (#2550; edit tools/multiblocks/sculpts/trip_hammer_forge.py): the "
            "banded helve on its pin boss over the fulcrum beam, the head and die over the workpiece on the anvil. "
            "Drawn level it is down, striking. The renderer turns it about the X axis through the pin, (8, 13.5, 9) "
            "in pixels, by the form block's swing (head up), before the machine's own quarter turns.")

# Model id -> (elements, particle, comment); the look's poses (model id -> turn, or None).
MODELS = {"formed/trip_hammer_forge": (body, PANEL, BODY_NOTE),
          "formed/trip_hammer_forge_arm": (arm, PIPE, ARM_NOTE)}
POSES = {"formed/trip_hammer_forge": None, "formed/trip_hammer_forge_arm": ("x", -20.0, PIVOT)}
MACHINE = "trip_hammer_forge"
