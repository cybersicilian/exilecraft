"""Hexalia's herbs on the Alchemy map (wave 1201-c, Ian 1 Dec 2026: Hexalia, "extend, of course").

Imported by gen_alchemy.py after alchemy_more.py. Hexalia's small cauldron is cut (one brewing job: the Alchemy
bench), so its brews' effects move here, keyed by the herbs that made them, beside new brews only its herbs reach.
Its herbs are real species with their own paths, and they open roads to brews that already exist (rule 13).
Every effect here works as soon as the data loads: Hexalia's own mob effects, vanilla effects and attributes.
Calls: docs/progression/design-calls-mod-wave-1201-c.md, "Hexalia".

Not brought over, each because a brew already does it (rule 2): Bloodlust (Brawn and Leech), Siphon (Quarry's and
Magnet draughts), Spikeskin (Bramble and Iron flasks), Homestead (the Homing draught, Act 9), Overfed (Core's
calories), Stunned (the Dread curse), and Mender's salve (the Mending and Life flasks).
"""

# id: (items, legs, element, display name). Hexalia's herb and its mortar product are one ingredient: the bench grinds.
INGREDIENTS = {
    "mandrake": (["hexalia:mandrake"], [(0.5, -1.5), (1, -0.5)], None, "Mandrake"),
    "sunfire_tomato": (["hexalia:sunfire_tomato"], [(2, 0.5), (0.5, 0.5)], None, "Sunfire tomato"),
    "chillberries": (["hexalia:chillberries"], [(-1, 1.5), (-0.5, 0)], None, "Chillberries"),
    "galeberries": (["hexalia:galeberries"], [(0.5, 2), (0.5, 0.5)], None, "Galeberries"),
    "rabbage": (["hexalia:rabbage"], [(0.5, 1), (0.5, -1)], None, "Rabbage"),
    "witchweed": (["hexalia:witchweed"], [(-0.5, -2), (-0.5, 0)], None, "Witchweed"),
    "spirit_bloom": (["hexalia:spirit_powder", "hexalia:spirit_bloom"], [(-1.5, 1), (-0.5, 1)], None, "Spirit bloom"),
    "ghost_fern": (["hexalia:ghost_powder", "hexalia:ghost_fern"], [(-2, -0.5), (0, -0.5)], None, "Ghost fern"),
    "dreamshroom": (["hexalia:dream_paste", "hexalia:dreamshroom"], [(1, 2.5)], None, "Dreamshroom"),
    "siren_kelp": (["hexalia:siren_paste", "hexalia:siren_kelp"], [(-1.5, 2), (-0.5, 0.5)], None, "Siren kelp"),
    "lotus": (["hexalia:lotus_blossom", "hexalia:lotus_flower"], [(0, 2.5), (-0.5, 0)], None, "Lotus"),
    "tree_resin": (["hexalia:tree_resin"], [(-0.5, -0.5), (-0.5, -0.5)], None, "Tree resin"),
    "celestial_crystal": (["hexalia:celestial_crystal"], [(0.5, 1.5), (1, 1)], None, "Celestial crystal"),
}

D, F, C = "draught", "flask", "coating"


def att(id_, amount, op="add_value"):
    return dict(id=id_, amount=amount, operation=op)


def add(eff_, ing, taken):
    """taken: the brews already on the roster; an id here may never reuse one."""
    clash = set(INGREDIENTS) & set(ing)
    assert not clash, ("ingredient ids already taken", clash)
    ing.update(INGREDIENTS)

    def eff(id_, *a, **k):
        assert id_ not in taken, ("brew id already taken", id_)
        eff_(id_, *a, **k)

    flask = dict(seconds=20, charges=3)
    G = dict(base="gravewater")

    # -- Hexalia's small-cauldron brews, now on the map (their own mob effects)
    eff("arachnid_draught", D, 1, ["ghost_fern", "tree_resin"], "Arachnid draught",
        "Climb walls like a spider; cobwebs don't hold you and poison can't touch you, but water weakens it",
        seconds=240, mob_effect="hexalia:arachnid_grace")
    eff("daybloom_draught", D, 1, ["sunfire_tomato", "spirit_bloom"], "Daybloom draught",
        "In daylight you heal and run faster; darkness hurts you", seconds=480, mob_effect="hexalia:daybloom")
    eff("gravebloom_draught", D, 2, ["witchweed", "spirit_bloom"], "Gravebloom draught",
        "Hostiles you kill burst the ground around them into moss and wild herbs", seconds=300,
        mob_effect="hexalia:gravebloom")
    eff("hollow_silence_draught", D, 4, ["ghost_fern", "chillberries"], "Hollow silence draught",
        "Sculk and the Warden can't hear you; now and then your sight clouds", seconds=300,
        mob_effect="hexalia:hollow_silence")
    eff("slimewalker_draught", D, 1, ["chillberries", "tree_resin"], "Slimewalker draught",
        "Land from any height in a bounce, unhurt; slow on the ground", seconds=240, mob_effect="hexalia:slimewalker")
    eff("briarward", F, 3, ["rabbage", "tree_resin"], "Briarward flask",
        "Shrug off spells as well as blows, and stop bleeding (Hexalia's brambleguard salve)",
        mob_effect="hexalia:brambleguard", **flask)

    # -- new verbs only Hexalia's herbs reach
    eff("siren_draught", D, 2, ["siren_kelp", "kelp"], "Siren's draught", "Mine underwater at full speed",
        seconds=300, attribute=att("minecraft:player.submerged_mining_speed", 0.8), base="brine")
    eff("bracing_draught", D, 3, ["rabbage", "mandrake"], "Bracing draught", "Blasts don't throw you",
        seconds=300, attribute=att("minecraft:generic.explosion_knockback_resistance", 1.0))
    eff("reaper", F, 3, ["mandrake", "cactus"], "Reaper flask", "Every foe your sweep touches takes your full hit",
        attribute=att("minecraft:player.sweeping_damage_ratio", 1.0), **flask)
    eff("witchlight_curse", D, 5, ["celestial_crystal", "gravebell"], "Witchlight curse",
        "Thrown: struck creatures glow through walls", seconds=30, mob_effect="minecraft:glowing", **G)
    eff("thorn_oil", C, 2, ["witchweed", "cactus"], "Thorn oil",
        "Hits make foes bleed: the undead and the poison-proof bleed too", hits=20,
        on_hit=dict(mob_effect="hexalia:bleeding", seconds=6))
    # lotus and dreamshroom key nothing of their own: they are roads to the calm and mind brews (Hush, Scholar's)
