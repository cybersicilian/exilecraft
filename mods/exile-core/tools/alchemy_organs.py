"""Monster Expansion's five rare organs on the Alchemy map (#1473).

Imported by gen_alchemy.py after alchemy_reagents.py. Each large monster's rare organ keys one brew against that
monster's own trick, as an antivenom is made from the venom: the Skrythe's fold against its roar, the Ignathos's crop
against Flarevein, the Rakoth's core against the stun of its blows, the Leivekilth's gland against Frostvein (which
upstream leaves with no remedy), and the Rhyza's gleam core borrows its cloak. The four remedies are `wards`
(WardVerbs: the effect clears when drunk and can't take hold while the brew lasts); the cloak is Monster Expansion's
own `cloaked` effect, which hides armour and shadow too and makes creatures drop you as a target, where the Veil
draught's invisibility still shows armour.

The organs' roster entries are written to alchemy_ingredients/monsterexpansion.json (SIDE_FILE), not the main roster.
"""

# id: (items, legs, element, display name). Plan legs only: an organ is not a reagent, so it neither rises nor sinks.
INGREDIENTS = {
    "vocal_resonance_fold": (["monsterexpansion:vocal_resonance_fold"], [(-1, 1), (-2, 0)], None,
                             "Vocal resonance fold"),
    "catalytic_ignition_crop": (["monsterexpansion:catalytic_ignition_crop"], [(-2, -1), (-0.5, -1)], None,
                                "Catalytic ignition crop"),
    "bedrock_core": (["monsterexpansion:bedrock_core"], [(0.5, -1.5), (0, -1.5)], None, "Bedrock core"),
    "deepfreeze_gland": (["monsterexpansion:deepfreeze_gland"], [(-1.5, 2), (-0.5, 1)], None, "Deepfreeze gland"),
    "rhyza_gleam_core": (["monsterexpansion:rhyza_gleam_core"], [(1.5, 1.5), (1, 0)], None, "Rhyza gleam core"),
}
SIDE_FILE = "alchemy_ingredients/monsterexpansion.json"
COMMENT = ("Monster Expansion's rare organs on the Alchemy map (#1473), by mods/exile-core/tools/gen_alchemy.py "
           "(alchemy_organs.py): each keys one brew against its monster's own trick.")

D = "draught"
ME = "monsterexpansion:"


def add(eff_, ing, taken):
    """taken: the brews already on the roster; an id here may never reuse one."""
    clash = set(INGREDIENTS) & set(ing)
    assert not clash, ("ingredient ids already taken", clash)
    ing.update(INGREDIENTS)

    def eff(id_, *a, **k):
        assert id_ not in taken, ("brew id already taken", id_)
        eff_(id_, *a, **k)

    eff("stillear_draught", D, 2, ["vocal_resonance_fold", "meadowsweet"], "Stillear draught",
        "Roars don't daze you, and a daze you have lifts", seconds=300, wards=[ME + "discombobulated"])
    eff("flareward_draught", D, 3, ["catalytic_ignition_crop", "rainleaf"], "Flareward draught",
        "Flarevein clears and can't take hold", seconds=300, wards=[ME + "flarevein"])
    eff("stoneskin_draught", D, 4, ["bedrock_core", "armadillo_scute"], "Stoneskin draught",
        "Blow after blow doesn't stun you, and a stun you have lifts", seconds=300, wards=[ME + "stunned"])
    eff("frostward_draught", D, 5, ["deepfreeze_gland", "polar_bear_fat"], "Frostward draught",
        "Frostvein clears and can't take hold", seconds=300, wards=[ME + "frostvein"])
    eff("cloaking_draught", D, 8, ["rhyza_gleam_core", "nightlace"], "Cloaking draught",
        "Unseen, armour and shadow too; creatures lose you as a target", seconds=30,
        mob_effect=ME + "cloaked")
