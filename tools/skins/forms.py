"""What marks each species' body (docs/characters.md, Species bodies): its build (how many times a human's the head, body,
arms and legs are across, long and deep), the parts it is born with, and the slots it has nothing in. A build keeps about
a human's height; a species' own scale (Smallfolk, Torfolk) is in species.json."""
from __future__ import annotations

import json

from bake import ROOT

SPECIES = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/characters/species.json"

ONE = (1, 1, 1)
HAIR = ["hair", "beard"]
# Tails that are a whole lower body; Legless.java draws no legs under them.
LOWER = ("coil", "mantle")


def _form(head=ONE, body=ONE, arms=ONE, legs=ONE, bare=(), legless=False, glow="", trail="", grows="", **features):
    """legless: the body ends in a LOWER tail, drawn from the waist to the ground, and the game draws no legs (Legless.java).
    What changes in play (#1744, Form.java): glow, a faint "#rrggbb" added over the body at full light; trail, a particle it
    gives off as it goes (SpeciesTrails.java); grows, a slot whose boxes swell a step at each turning of its blood."""
    changes = {k: v for k, v in (("glow", glow), ("trail", trail), ("grows", grows)) if v}
    return {"build": {"head": head, "body": body, "arms": arms, "legs": legs}, "features": features, "bare": list(bare),
            **changes, "legless": legless}


def _cube(n):
    return (n, n, n)


FORMS = {
    "smallfolk": _form(_cube(1.3), (1, .92, 1), (.95, .9, .95), (1, .83, 1)),
    "wrought": _form(_cube(.95), (1.15, 1.05, 1.2), (1.15, 1, 1.15), (1.1, .96, 1.1), HAIR, face="grille", back="boiler", hide="rivets"),
    "mosskin": _form(_cube(1.05), (1.05, 1.02, 1.15), (.9, 1.08, .9), (.95, .97, .95), horns="sprouts", back="moss", hide="lichen"),
    "tidekin": _form((.95, 1, 1), (.95, 1, .9), (.9, 1.05, .9), (.95, 1, .95), ears="fin", hide="gills", back="fin"),
    "starborn": _form((.9, 1.02, .9), (.85, .98, .8), (.8, 1.12, .8), (.8, 1.02, .8), ears="long", hide="constellation", glow="#30385a"),
    "duskfolk": _form(_cube(1.08), (.9, .97, .9), (.85, 1.05, .85), (.85, .96, .85), ears="bat", hide="dapples"),
    "cinderborn": _form(_cube(.95), (1.1, 1, 1.1), (1.1, 1.05, 1.1), (.95, 1, .95), horns="embers", hide="cracks"),
    "graven": _form(_cube(.9), (1.25, 1.08, 1.2), (1.3, 1.1, 1.3), (1.2, .92, 1.2), HAIR, hide="plates", back="moss"),
    "shardborn": _form((.9, 1.05, .9), (.9, 1, .85), (.85, 1.1, .85), (.85, .97, .85), HAIR, horns="crystal", hide="facets", back="crystals"),
    "deep_one": _form((1.2, 1.1, 1.2), (1.15, 1.1, 1.2), (1.1, 1.15, 1.1), (1.05, .9, 1.05), HAIR, ears="fin", face="tendrils", hide="scales", back="spines"),
    "kobold": _form((1.15, 1.1, 1.15), (.85, 1, .85), (.8, 1.05, .8), (.85, .93, .9), HAIR, horns="stubs", face="long_muzzle", hide="belly", tail="lizard"),
    "umvuthana": _form(_cube(1.25), (.9, .9, .9), (.8, 1, .8), (.8, .9, .8), ears="tufted", hide="mask"),
    "piglin": _form((1.15, 1.05, 1.1), (1.15, 1, 1.2), (1.1, 1, 1.1), (1.05, .95, 1.05), HAIR, ears="pig", face="snout", tail="pig"),
    "endling": _form(_cube(.9), (.75, .95, .75), (.65, 1.35, .65), (.65, 1.1, .65), HAIR, face="many_eyes", hide="wisps", horns="curved"),
    "illager": _form((1, 1.12, 1), (1, .98, 1), ONE, (1, .95, 1), face="long_nose"),
    "grimalkin": _form(_cube(1.05), (.88, .98, .85), (.82, 1, .82), (.85, 1, .85), ears="cat", face="whiskers", tail="cat", hide="stripes"),
    "aerieborn": _form(_cube(.98), (1.05, 1, 1.15), (.85, 1.05, .85), (.75, .98, .75), HAIR, ears="tufted", face="beak", hide="feathers", tail="feathers", back="wings"),
    "marshling": _form((1.25, .95, 1.15), (1.1, .9, 1.15), (.8, 1.1, .8), (.9, 1.08, .9), HAIR, face="gape", hide="spots"),
    "aurochs": _form((1.15, 1.1, 1.15), (1.3, 1.05, 1.2), (1.25, 1.05, 1.2), (1.05, .88, 1.05), horns="bull", ears="cow", face="snout", tail="cow"),
    "coilkin": _form((.9, .95, 1.05), (.9, 1.15, .85), (.8, 1.1, .8), (.9, .87, 1), HAIR, legless=True, face="muzzle", hide="diamonds", tail="coil"),
    "drakekin": _form((1.05, 1, 1.15), (1.15, 1, 1.15), (1.1, 1.05, 1.1), (1.1, .95, 1.1), HAIR, horns="swept", face="long_muzzle", hide="plates", tail="lizard", back="spines"),
    "mantlefolk": _form((1.25, 1.3, 1.3), (.95, .9, .9), (.8, 1.15, .8), (.9, .9, .9), HAIR, legless=True, face="tendrils", hide="suckers", back="tentacles", tail="mantle"),
    "crustfolk": _form((1.2, 1, 1.15), (1.35, 1, 1.3), (1.3, 1, 1.3), (1.15, .95, 1.15), HAIR, horns="antennae", face="mandibles", hide="plates", back="shell"),
    "myrmid": _form((1.1, 1.05, 1.1), (.8, .95, .8), (.7, 1.15, .7), (.7, 1.03, .7), HAIR, horns="antennae", face="mandibles", hide="bands", back="shell"),
    "barrowkin": _form(ONE, (.85, 1, .75), (.7, 1.05, .7), (.75, 1, .75), HAIR, hide="bands", back="wrappings"),
    "gravewoken": _form(ONE, (.92, .98, .85), (.8, 1.2, .8), (.85, 1, .85), ears="bat", face="fangs", glow="#363c36"),
    "smokeborn": _form(_cube(.98), (.95, 1.02, .9), (.85, 1.1, .85), (.7, .98, .7), horns="embers", hide="wisps", trail="minecraft:smoke"),
    "fellborn": _form(ONE, (1.08, 1, 1.05), (1.05, 1.1, 1.05), ONE, horns="curved", hide="runes", tail="imp", grows="horns"),
    "fenhulk": _form(_cube(.9), (1.35, 1.1, 1.2), (1.3, 1.25, 1.25), (1.15, .88, 1.15), ears="floppy", face="tusks", hide="warts", back="mushrooms"),
    "torfolk": _form(_cube(.82), (1.2, 1.1, 1.15), (1.2, 1.1, 1.2), (1.15, 1, 1.15), horns="antlers", hide="tufts"),
    "scentfolk": _form((1, 1, 1.1), (1, 1, 1.1), (.9, 1.05, .9), (.92, .97, 1), HAIR, ears="jackal", face="long_muzzle", tail="bushy"),
    "runehand": _form(_cube(1.2), (1.25, .98, 1.2), (1.25, .98, 1.25), (1.2, .86, 1.2), hide="runes"),
    "shellback": _form((1.05, 1, 1.05), (1.25, .95, 1.3), (1.05, 1, 1.05), (1.1, .95, 1.1), HAIR, face="beak", hide="plates", back="shell"),
    "sporeling": _form((1.2, 1.05, 1.2), (.9, 1, .85), (.8, 1.05, .8), (.85, 1, .85), HAIR, face="gape", hide="dapples", back="mushrooms"),
    "floekin": _form((1.05, 1, 1.05), (1.2, 1, 1.15), (.8, 1, .8), (.85, .9, .9), HAIR, face="beak", hide="belly", tail="feathers"),
    "capran": _form((1, 1.05, 1.1), ONE, (.9, 1.05, .9), (.9, 1, .9), ears="floppy", horns="ram", face="muzzle", hide="tufts"),
    "ursan": _form((1.15, 1.05, 1.15), (1.3, 1.05, 1.2), (1.25, 1.05, 1.2), (1.15, .9, 1.15), ears="round", face="snout", hide="tufts"),
    "gnawling": _form((1.05, 1, 1.1), (.85, 1, .85), (.8, 1.05, .8), (.8, 1, .8), ears="round", face="long_muzzle", tail="serpent", hide="belly"),
    "possumkin": _form((1.05, 1, 1.1), (.9, 1, .9), (.85, 1, .85), (.85, .97, .85), ears="round", face="long_muzzle", tail="serpent", hide="mask"),
    "ringtail": _form((1.08, 1, 1.08), (.9, 1, .9), (.85, 1, .85), (.85, .97, .85), ears="round", face="muzzle", tail="bushy", hide="mask"),
}


def ground(species: str) -> float:
    """How far below the neck, in the body bone's own unscaled pixels, a species' soles are: where a legless tail meets the ground."""
    b = FORMS[species]["build"]
    hips = 24 - 12 * b["legs"][1]
    return (24 - (hips - 12 * b["body"][1])) / b["body"][1]


def forms(parts: list[dict]) -> list[dict]:
    """The look kit's table: a species that is not in it (the Human) has a human's build and no parts of its own."""
    playable = {s["id"] for s in json.loads(SPECIES.read_text(encoding="utf-8"))["species"]} - {"human"}
    if playable != set(FORMS):
        raise SystemExit(f"forms.py: no form, or no such species: {sorted(playable ^ set(FORMS))}")
    worn = {(p["slot"], p["id"]): p.get("species") or None for p in parts}
    for who, form in FORMS.items():
        for slot, part in form["features"].items():
            if (slot, part) not in worn or worn[slot, part] is not None and who not in worn[slot, part]:
                raise SystemExit(f"forms.py: {who} can't wear {slot} {part}")
        verbs = set(next(s for s in json.loads(SPECIES.read_text(encoding="utf-8"))["species"] if s["id"] == who)["effects"].get("verbs", []))
        if form["legless"] != (form["features"].get("tail") in LOWER):
            raise SystemExit(f"forms.py: {who} is legless only with a LOWER tail, and has one only if legless")
        if form["legless"] and not {"bare_legs", "bare_feet"} <= verbs:
            raise SystemExit(f"forms.py: {who} has no legs, so it takes no leggings or boots (bare_legs, bare_feet)")
        if form.get("grows") and form["grows"] not in form["features"]:
            raise SystemExit(f"forms.py: {who} grows {form['grows']}, a slot it is born with nothing in")
        b = form["build"]
        tall = 12 * b["legs"][1] + 12 * b["body"][1] + 8 * b["head"][1]
        if not 30.5 <= tall <= 33:   # a human's 32, so the eyes and the hitbox fit
            raise SystemExit(f"forms.py: {who} is {tall:.1f} pixels tall")
    return [{"species": s, **{k: v for k, v in f.items() if k != "legless"}} for s, f in FORMS.items()]
