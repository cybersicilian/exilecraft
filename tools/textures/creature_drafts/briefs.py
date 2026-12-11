#!/usr/bin/env python3
"""Write each remodel's two ChatGPT briefs from one table (docs/creatures.md), then draft them through Codex.

    python3 tools/textures/creature_drafts/briefs.py write            # <model>_prompt.txt, <model>_model_prompt.txt
    python3 tools/textures/creature_drafts/briefs.py status           # which drafts are done
    tools/textures/creature_drafts/draft.sh MODEL ...                 # Codex: concept sheet, then model and clips

``<model>_prompt.txt`` asks image generation for a concept sheet (``<model>_raw.png``, and extra sheets a model asks
for, such as the butterflies' wings) and carries on with ``<model>_model_prompt.txt``: the box model, its materials,
the ramps fitted to the sheet, its variants and its clips, with the checks it must pass. The rat's briefs were written
by hand before this table and stay as they are. Each critter's clips are its Naturalist states (Exile Core's
``remodel/Remodel`` rows name the same clips; ``ClipStates`` plays them from the mob's own animation-state fields).
"""
from __future__ import annotations

import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))

# name: look (the concept's creature), size (model pixels), bones (required hooks: name: parent and where),
# clips (name: what it shows; "free" clips may go below the ground), variants (name: how it differs), extra rules.
CRITTERS: dict[str, dict] = {
    "butterfly": {
        "look": "a butterfly, original design: a slim segmented body, two clubbed antennae, big flat wings, a forewing and a hindwing on each side drawn as one flat wing plane; on the sheet show it as a monarch",
        "size": "body 1 x 1 x 4; each wing plane about 5 wide and 6 long (forewing and hindwing in one), so the spread wingspan is about 11",
        "bones": {"root": "none, [0, 0, 0]", "body": "root, its middle about 1 px up", "head": "body, at its front",
                  "antenna_l, antenna_r": "head", "wing_l, wing_r": "body, at the body's side (the hinge)"},
        "clips": {"fly": "flapping (0.3 s), the wings beating from about 70 degrees up to 30 down, the body bobbing up and down with each beat", "idle": "landed (3 s): wings held together upright over the back, opening slowly flat and closing again, antennae twitching"},
        "variants": {"blue_morpho": "", "clouded_yellow": "", "jade_green_swallowtail": "", "monarch": "", "purple_emperor": "", "red_admiral": "", "swallowtail": ""},
        "extra": "Each wing is ONE cube of zero thickness (size [w, 0, d], a flat plane lying in x-z), the only cubes allowed a 0 size; its pattern is not painted from a ramp but pasted from a picture you draw, so give the wing bones the ramp butterfly_wing (any light grey is fine). Draw the pictures with image generation as a SECOND image, ./butterfly_wings_raw.png (landscape 1536x1024, flat magenta #FF00FF background): the left wing (forewing and hindwing together, seen from above, the body's side on the right edge) of each of the seven species in a row of four and a row of three, in this order: blue morpho, clouded yellow, jade green swallowtail, monarch, purple emperor, red admiral, swallowtail; each true to the real species' pattern, flat pixel-art colours, crisp, no outline glow. Then cut each wing out of that sheet with Python (PIL, by the magenta background) to ./butterfly_wing_<variant>.png, one per variant, each cropped to its wing. In butterfly.variants.json give every variant {\"decals\": {\"wing_l\": {\"image\": \"butterfly_wing_<variant>.png\"}, \"wing_r\": {\"image\": \"butterfly_wing_<variant>.png\", \"mirror\": true}}}.",
    },
    "caterpillar": {
        "look": "a fat, soft caterpillar, original design: seven round body segments in a row, each a little stepped box, bright green with a yellow stripe and black dots along the sides, a rounder head with two tiny dark eyes and short feelers, stubby legs under the front, fleshy prolegs under the rest",
        "size": "each segment about 2 x 2 x 1, the body about 8 long",
        "bones": {"root": "none, [0, 0, 0]", "head": "root, at the front", "segment_1 .. segment_6": "root, in a row behind the head, each pivot at its own centre (each its own bone under root, so a wave can run down them)"},
        "clips": {"crawl": "a looping wave (0.8 s) that lifts and shortens each segment in turn from tail to head, the head reaching forward", "idle": "resting (3 s), the head lifting and swaying slowly, a breath down the body"},
        "variants": {"caterpillar": ""},
        "extra": "",
    },
    "firefly": {
        "look": "a firefly beetle, original design: a dark brown-black elongated body with a red-orange shield behind the head, hard wing cases, thin wings beneath, two dark antennae, six thin legs, and a big pale yellow-green lantern on the last segments of the abdomen",
        "size": "body 2 x 2 x 5, wings 2 x 0 x 4 planes",
        "bones": {"root": "none, [0, 0, 0]", "body": "root", "head": "body", "antenna_l, antenna_r": "head", "elytron_l, elytron_r": "body (wing cases, hinged at the front)", "wing_l, wing_r": "body (zero-thickness planes under the cases)", "legs": "body", "lantern": "body (the glowing abdomen end)"},
        "clips": {"fly": "flying (0.25 s): wing cases lifted out to the sides, wings blurring fast, body tilted nose-up, legs dangling", "walk": "walking (0.6 s), the legs in tripods, antennae waving", "idle": "resting (3 s), cases closed, the lantern bone pulsing slightly bigger and smaller"},
        "variants": {"firefly": ""},
        "extra": "The lantern bone's material entry gets \"finish\": [\"glow\"] (it is lit by the game only while the firefly glows). Wing planes are cubes of zero thickness (size [w, 0, d]), the only cubes allowed a 0 size, ramp firefly_wing.",
    },
    "clam": {
        "look": "a clam, original design: two ridged, fan-shaped shells hinged at the back, closed most of the time, opening to show pale pink flesh and, sometimes, a pearl",
        "size": "closed about 6 wide, 3 tall, 5 deep",
        "bones": {"root": "none, [0, 0, 0]", "bottom_shell": "root", "top_shell": "root, pivot on the hinge at the back", "flesh": "bottom_shell", "pearl": "bottom_shell (a 1 x 1 x 1 pearl on the flesh; the game shows it only when the clam holds one)"},
        "clips": {"open": "plays once (0.6 s): the top shell swings up about 50 degrees from closed, easing, a little bounce at the end", "close": "plays once (0.4 s): the top shell snaps shut from open", "idleOpen": "loop (3 s): open, the top shell breathing a few degrees, the flesh pulsing", "idleClosed": "loop (4 s): closed, a slight shiver now and then"},
        "variants": {"brown": "brown-grey shells", "white": "pale cream-white shells"},
        "extra": "",
    },
    "starfish": {
        "look": "a starfish, original design: five arms from a raised centre, each arm two or three stepped boxes tapering to the tip, tiny bumps along the top",
        "size": "about 9 across, 1 to 2 tall",
        "bones": {"root": "none, [0, 0, 0]", "centre": "root", "arm_1 .. arm_5": "centre, each at its root (pivot where it meets the centre); the five arms point at 0, 72, 144, 216, 288 degrees: model each along its own direction with boxes on the grid (steps, not rotated cubes), or as rest rotations of the arm bones about y"},
        "clips": {"idle": "loop (4 s): the arm tips curl up a few degrees and settle, one after another round the star"},
        "variants": {"orange": "orange", "red": "deep red", "blue": "royal blue", "purple": "violet"},
        "extra": "",
    },
    "ant": {
        "look": "a big red-brown ant, original design: head with mandibles and elbowed antennae, a narrow thorax, a waist node, a round shiny gaster, six thin jointed legs",
        "size": "about 2 wide, 2 tall, 7 long",
        "bones": {"root": "none, [0, 0, 0]", "thorax": "root", "head": "thorax", "antenna_l, antenna_r": "head", "mandibles": "head", "gaster": "thorax (behind the waist)", "leg_front_l, leg_mid_l, leg_hind_l and their _r twins": "thorax, at the hips"},
        "clips": {"walk": "a fast alternating-tripod walk (0.3 s), antennae sweeping, gaster bobbing", "idle": "loop (3 s): antennae tapping the ground, mandibles working, a leg cleaning an antenna"},
        "variants": {"ant": ""},
        "extra": "",
    },
    "mole": {
        "look": "a mole, original design: a velvety dark grey cylinder of a body, no visible neck, a pink pointed snout with a star of fleshy rays at its tip, tiny eyes hidden in the fur, short tail, huge pink spade-like front paws turned outward with long claws",
        "size": "body 4 wide, 3 tall, 7 long, front paws 3 wide",
        "bones": {"root": "none, [0, 0, 0]", "body": "root", "head": "body", "snout": "head", "paw_l, paw_r": "body (the digging hands)", "foot_l, foot_r": "body", "tail": "body"},
        "clips": {"digDown": "plays once (1 s): nose down, the paws scooping, the whole mole sinking into the ground until hidden (free: may go below y = 0)", "underground": "loop (1 s): below the ground, only the snout tip and paw claws breaking the surface, wiggling (free)", "spawn": "plays once (0.8 s): bursting up out of the ground and shaking off (free)", "peek": "plays once (1.5 s): from below, the snout pokes up, sniffs left and right, sinks back (free)", "digUp": "plays once (1 s): climbing out of the ground onto it (free)", "walk": "a shuffling walk (0.6 s), paws rowing", "idle": "loop (3 s): sniffing, the snout's rays flicking"},
        "variants": {"mole": ""},
        "extra": "",
    },
    "hedgehog": {
        "look": "a hedgehog, original design: a round body, a coat of spines as layered, stepped boxes (light tips, dark bases) over the back and head, a pointed brown face with a black nose and bead eyes, small round ears, short legs",
        "size": "about 5 wide, 4 tall, 7 long",
        "bones": {"root": "none, [0, 0, 0]", "body": "root, at its middle (the whole ball spins about it when rolled)", "head": "body", "spines": "body", "leg_front_l, leg_front_r, leg_hind_l, leg_hind_r": "body", "dye_hat": "head (a little top hat, ramp fur_tint, the game shows it only when the hedgehog is dyed and tints it)"},
        "clips": {"hide": "plays once and holds (0.8 s): curling into a tight spiky ball, head and legs tucked in", "unhide": "plays once (0.8 s): uncurling from the ball", "rollGround": "loop (0.5 s): curled, rolling forward along the ground", "rollAir": "loop (0.4 s): curled, spinning fast through the air (free)", "sit": "loop (3 s): sitting back on its haunches", "walk": "a quick trot (0.4 s), the spines bouncing", "idleEvent": "plays once (2 s): a snuffle, nose to the ground, then up", "idle": "loop (3 s): breathing, nose twitching"},
        "variants": {"brown": "brown spines", "dark": "dark grey-brown", "white": "white and cream (blonde)"},
        "extra": "",
    },
    "lizard": {
        "look": "a small lizard, original design, on the sheet a green lizard: a flat low body, splayed legs with long toes, a wedge head with a pale throat, a long tapering tail; also draw a bearded dragon with its spiky beard and a leopard gecko with its spots as smaller extras on the same sheet",
        "size": "body 3 wide, 2 tall, 7 long; tail 8 long",
        "bones": {"root": "none, [0, 0, 0]", "body": "root", "head": "body", "only_beardie_beard": "head (the bearded dragon's spiky beard and head spines; the game shows it only on that variant)", "leg_front_l, leg_front_r, leg_hind_l, leg_hind_r": "body", "tail": "body (the whole tail, segments under it as tail_2, tail_3; the game hides it when the lizard has dropped it)", "dye_hat": "head (a little top hat, ramp fur_tint, shown only when dyed and tinted)"},
        "clips": {"walk": "a scuttling walk (0.4 s), the body and tail swinging side to side in an S", "sit": "loop (3 s): head raised on straight forelegs, doing push-ups now and then", "idle": "loop (4 s): still, throat pulsing, a head tilt"},
        "variants": {"green": "bright green", "brown": "sandy brown with darker bands", "beardie": "bearded dragon: sandy tan, spiny beard", "leopard_gecko": "leopard gecko: pale yellow with dark spots, plump banded tail"},
        "extra": "ALSO model the dropped tail as a second model, lizard_tail.geo.json (identifier geometry.exile_core.lizard_tail): the same tail cubes as the lizard's, laid along +z from the origin, bones root and tail_1..tail_3, its own lizard_tail.materials.json, lizard_tail.variants.json (same variants and swaps) and lizard_tail.animation.json with clips flop (loop, 0.3 s: thrashing side to side on the ground) and idle (loop, 2 s: twitching weaker).",
    },
    # Our own sky critters (#2703, docs/sky-life.md): Exile Wilderness's placeholder renderer draws them until these
    # are drafted and given rows in Remodel.ALL (clips: skyjelly "lift", "idle"; sky_moth "idle").
    "skyjelly": {
        "look": "a small floating jellyfish of the sky, original design: a round translucent bell of pale blue-violet with a warm pale glow inside it like a gas bladder, a frilled rim, and four long fine trailing threads; light and airy, no face",
        "size": "bell 6 wide, 4 tall; threads 5 to 7 long; floats with the threads' tips at y = 0",
        "bones": {"root": "none, [0, 0, 0]", "bell": "root", "bladder": "bell (the glowing gas heart inside)", "rim": "bell (the frilled lower edge)", "thread_1 .. thread_4": "bell, each at its root under the rim"},
        "clips": {"lift": "loop (1 s): rising on an updraft, the bell squeezed tall and narrow, the threads streaming straight down", "idle": "loop (3 s): drifting, the bell pulsing wider and flatter then back, the threads swaying out of step"},
        "variants": {"skyjelly": ""},
        "extra": "A flying model: its clips are free of the ground check. The bell and threads use translucent ramps (alpha in the ramp shades is fine); the bladder bone's material gets \"finish\": [\"glow\"] (the game lights it always). Thread planes are zero-thickness cubes (size [1, h, 0]), the only cubes allowed a 0 size.",
    },
    "sky_moth": {
        "look": "a pale moth of the high islands, original design: a furry cream-white body, broad rounded cream wings with faint grey-silver bands and a small dark eye-spot on each hind wing, feathered antennae, six thin legs tucked under",
        "size": "body 2 x 2 x 4; each wing pair about 5 x 0 x 5 planes; antennae 3 long",
        "bones": {"root": "none, [0, 0, 0]", "body": "root", "head": "body", "antenna_l, antenna_r": "head", "wing_l, wing_r": "body (zero-thickness planes, hinged along the body's sides)", "legs": "body"},
        "clips": {"idle": "loop (0.3 s): flying, the wings beating fast through a wide arc, the body bobbing a little, antennae swept back"},
        "variants": {"sky_moth": ""},
        "extra": "A flying model: its clip is free of the ground check. Wing planes are cubes of zero thickness (size [w, 0, d]), the only cubes allowed a 0 size; the eye-spots are decals on the hind wings.",
    },
    # The gem critter (#1514, docs/gemstones.md): Exile Wilderness's CrystalbackRenderer draws a placeholder until this
    # is drafted. One model for every gem: the crystal bone's skin is greys, tinted the gem's colour in game.
    "crystalback": {
        "look": "a small pale cave shrew, original design: soft off-white fur, a long pink twitching snout, tiny dark eyes, pink feet and a thin pink tail; on its back a cluster of three or four faceted crystal spikes growing out of the fur, the middle one tallest, leaning back",
        "size": "body 4 x 3 x 6; head 3 x 3 x 3 with a 1 x 1 x 2 snout; tail 4 long; crystal cluster up to 5 tall",
        "bones": {"root": "none, [0, 0, 0]", "body": "root", "head": "body", "snout": "head", "tail": "body", "crystal": "body (the spikes; its skin is greys only, the game tints it)", "leg_fl, leg_fr, leg_bl, leg_br": "root"},
        "clips": {"idle": "loop (2 s): standing, the snout sniffing in quick twitches, the tail swaying", "walk": "loop (0.5 s): a quick scurry, legs in diagonal pairs, body low"},
        "variants": {"crystalback": ""},
        "extra": "The crystal bone's material is a grey ramp the game multiplies by the gem's colour, and gets \"finish\": [\"glow\"] faintly; keep the fur pale so no gem's tint clashes with it.",
    },
}

# The butterflies' second sheet, for a draft whose first run stopped before it (2026-12-08: the concept brief then said
# "once", and Codex asked before drawing a second image).
WINGS = """Use your built-in image generation tool (image_gen) to make ONE landscape 1536x1024 PNG and copy it to ./butterfly_wings_raw.png in the current directory. Do not write code to draw it.

A sheet of butterfly wings for a Minecraft modpack, flat pixel art in vanilla Minecraft's style (crisp square pixels, few colours, no gradients, no blur, no outline glow). Seven LEFT wings, each the forewing and hindwing together as one shape seen from above, the body's side on the wing's right edge, all the same size, in a row of four and a row of three with wide gaps, in this order: blue morpho (iridescent electric blue, black border), clouded yellow (sulphur yellow, black margin, a dark spot), jade green swallowtail (black with a broad jade-green band and a tail), monarch (orange with black veins and white-dotted black border), purple emperor (dark brown with a white band and a purple sheen), red admiral (black with a red-orange band and white spots near the tip), swallowtail (pale yellow with black veins and bars, blue and red spots, a tail on the hindwing). Each true to the real species' pattern. Flat pure magenta #FF00FF background everywhere; no text, labels or shadow.

Then run python3 butterfly_build.py (no flags): it cuts each wing out of the sheet to ./butterfly_wing_<variant>.png and checks them. If its cutting does not find seven wings in that order, fix its cutting (not the sheet's order) until it does. Edit nothing else.
"""

CONCEPT = """Use your built-in image generation tool (image_gen) to make ONE landscape 1536x1024 PNG, then copy the generated file to ./{name}_raw.png in the current directory. Do not write code to draw it. (The model brief that follows may ask for one more sheet of its own, such as wing patterns: that one is allowed too.)

Concept sheet for a small Minecraft animal model, built only from axis-aligned boxes in vanilla Minecraft's own style (think of the vanilla fox, bee, frog and rabbit): crisp boxes, flat pixel-art texture at one texel per model pixel, few colours in clean clusters, lit from the top left, no smooth shapes, no gradients, no blur, nothing photoreal. Show the same creature at the same scale, standing on nothing: side view facing left (top left), front view (top right), three-quarter view from above and behind (bottom left), and one characteristic pose (bottom right). Flat pure magenta #FF00FF background everywhere, also between legs; no text, labels, grid, ground or shadow.

The creature: {look}. It replaces a plainer model in a modpack, so it must read clearly at its tiny size: a strong silhouette, a little more articulation and detail than vanilla, charming and true to the real animal, not cartoonish and not monstrous.

When the PNG is saved, carry on with ./{name}_model_prompt.txt in this folder, using the sheet you just made as the concept sheet.
"""

MODEL = """You are the 3D modeller and animator for a small animal in a NeoForge 1.21.1 modpack. It replaces another mod's plain {name} model, drawn by GeckoLib 4. You work in vanilla Minecraft's own style: every part is an axis-aligned box with whole-pixel sizes, box UV, one texel per model pixel. You produce the SHAPE as Bedrock geometry, a materials file, the colour ramps, the variants and the ANIMATIONS. Our tools repack the UVs and paint the texture from your materials, so you design shape, colour ramps and motion only. ./rat_model_prompt.txt, ./rat_build.py and the rat.* files in this folder are a finished example of exactly this job: read them first and follow their form.

Hard rules (the files are read by a tool and by the game; break one and they are rejected):
- Write in the current folder (tools/textures/creature_drafts/): {name}.geo.json, {name}.materials.json, {name}.ramps.json, {name}.variants.json, {name}.animation.json and the generator {name}_build.py that writes them all and runs the checks. Do not edit any other file (not palette.json, not the rat's), do not run Gradle, do not use git. Validate your JSON and run the checks before you stop.
- Geometry: {{"format_version": "1.12.0", "minecraft:geometry": [{{"description": {{"identifier": "geometry.exile_core.{name}", "texture_width": 64, "texture_height": 64, "visible_bounds_width": 2, "visible_bounds_height": 1.5, "visible_bounds_offset": [0, 0.5, 0]}}, "bones": [...]}}]}}. Y up, standing on y = 0, facing NORTH (-Z), its left is +X. Every cube: "origin" (min corner, absolute model pixels), "size" (whole pixels, never fractions; never 0 unless the rules below allow a flat plane), "uv": [0, 0]. No inflate, no mirror, no per-face UV, no per-cube rotation.
- Bones: "name", "pivot" (absolute model pixels, at the joint), "parent" (except root). Rest pose has no bone rotations unless the rules below say so. Every *_r bone mirrors its *_l twin exactly.
- Size (model pixels): {size}. Silhouette first, a little layering, nothing ornamental; judged at its size beside vanilla's own small animals. 8 to 45 cubes.
- Materials: {{BONE: {{"material": RAMP}}}} for every bone with cubes unless its parent's entry is right; "finish": ["glow"] lights a bone (only where the rules say). Eyes, noses and other small features are cubes of their own on bones of their own, standing proud by their depth, so the paint gets them right.
- Ramps ({name}.ramps.json): {{"{name}_<part>": ["rrggbb", ...]}}, 3 to 7 shades each, darkest first, every shade sampled from your concept sheet's own pixels (open it with PIL), named {name}_<part>. Besides your own you may use the shared ramps ink (eyes, darkest marks), bone, horn and fur_tint (a neutral grey: anything the game tints, such as a dye hat).
- Variants ({name}.variants.json): {{VARIANT: {{"swap": {{RAMP: OTHER_RAMP}}}}}} for every variant below (the first is the base, swap {{}}); add the ramps a swap needs to your ramps file. Variants: {variants}.

REQUIRED BONES (name: parent, where): {bones}

ANIMATIONS ({name}.animation.json, GeckoLib/Bedrock: {{"format_version": "1.8.0", "animations": {{"animation.{name}.<clip>": {{"loop": true, "animation_length": SECONDS, "bones": {{BONE: {{"rotation": {{"0.0": [x, y, z], ...}}, "position": {{...}}}}}}}}}}}}; degrees and model pixels, keyframe times in seconds as strings, at least every 0.05 s for a sampled cycle; a looping clip's last key equals its first). A clip that "plays once" has "loop": false (one that "holds" has "loop": "hold_on_last_frame") and starts from the rest pose. The game picks one clip at a time from the animal's state and blends between them; the head's look is added on top, so keep head keys small. Clips: {clips}

{extra}

Checks before you stop (in {name}_build.py, printed):
1. Every required bone exists with its parent; *_r twins mirror *_l exactly.
2. Cube sizes whole (0 only where allowed); cube count and the sheet total (sum of 2*w*d + 2*h*(w+d)).
3. At rest nothing below y = 0 and the feet (or body) touch it; print the extent.
4. With forward kinematics (rotations about pivots, Bedrock order z, y, x, child after parent) every clip sampled every 0.05 s keeps its lowest point within -0.5 .. 0.5, except clips marked free (below the ground) and flying ones (above it). Fix the clip, not the check.
5. Every clip names only existing bones; loops close; every variant's swap names ramps that exist in your ramps file or the shared ones above.
"""


def lines(d: dict, sep: str) -> str:
    return "; ".join(f"{k}{sep}{v}" if v else k for k, v in d.items())


def write() -> None:
    for name, c in CRITTERS.items():
        with open(os.path.join(HERE, f"{name}_prompt.txt"), "w") as f:
            f.write(CONCEPT.format(name=name, look=c["look"]))
        with open(os.path.join(HERE, f"{name}_model_prompt.txt"), "w") as f:
            f.write(MODEL.format(name=name, size=c["size"], bones=lines(c["bones"], ": "), clips=lines(c["clips"], ": "),
                                 variants=lines(c["variants"], ": "), extra=c["extra"]))
        print("wrote", name)
    with open(os.path.join(HERE, "butterfly_wings_prompt.txt"), "w") as f:
        f.write(WINGS)
    print("wrote butterfly_wings")


def status() -> None:
    for name in CRITTERS:
        have = [s for s in ("_raw.png", ".geo.json", ".animation.json", ".variants.json") if os.path.exists(os.path.join(HERE, name + s))]
        print(f"{name:12} {' '.join(have) or '-'}")


if __name__ == "__main__":
    {"write": write, "status": status}[sys.argv[1] if len(sys.argv) > 1 else "status"]()
