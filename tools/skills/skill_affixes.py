#!/usr/bin/env python3
"""Apotheosis skill affixes (#3425): skill levels, live skill stats, and system hooks.

Writes three affix groups under data/exile_tinkers/affixes/ plus Title Case names in en_us.json:
- skill_level/: 112 affixes (31 core including chemistry, 12 superskills, 69 practical odd skills), granting
  exile_core:skill_level.<skill>. Gunnery and Gunsmithing include apotheosis:bow (for firearms).
- skill_stat/: 105 live non-pending skill stat affixes granting exile_core:skill_stat.<skill>.<stat>.
- skill_hook/: 7 system hook affixes granting exile_core:skill_hook.<hook>.

    python3 tools/skills/skill_affixes.py           # writes the affix files and the lang lines
    python3 tools/skills/skill_affixes.py --check   # fails if any file or name would change
"""

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKILLS_DIR = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile/skills"
PASSIVES_JSON = ROOT / "tools/skills/passives.json"
AFFIX_ROOT = ROOT / "mods/exile-tinkers/src/main/resources/data/exile_tinkers/affixes"
LEVEL_DIR = AFFIX_ROOT / "skill_level"
STAT_DIR = AFFIX_ROOT / "skill_stat"
HOOK_DIR = AFFIX_ROOT / "skill_hook"
LANG = ROOT / "mods/exile-tinkers/src/main/resources/assets/exile_tinkers/lang/en_us.json"

ACC = "exile_tinkers:accessory"
A = "apotheosis:"
RARITIES = ("common", "uncommon", "rare", "epic", "mythic")

# ---- 1. Skill Level Affixes (112 = 31 Core + 12 Super + 69 Odd) -------------------------------------------------

CORE_SKILLS = {
    # Settle (10)
    "mining": ([A + "breaker"], "Prospector's", "of the Deep Seam"),
    "logging": ([A + "breaker"], "Woodsman's", "of the Felled Oak"),
    "farming": ([A + "breaker", ACC], "Harvester's", "of the Long Furrow"),
    "husbandry": ([A + "shears", ACC], "Herder's", "of the Fold"),
    "foraging": ([A + "helmet", ACC], "Gatherer's", "of the Hedgerow"),
    "hunting": ([A + "bow", A + "melee_weapon"], "Stalker's", "of the Chase"),
    "fishing": ([A + "trident", ACC], "Angler's", "of the Still Pond"),
    "exploration": ([A + "boots", A + "helmet", ACC], "Wayfarer's", "of Far Roads"),
    "trade": ([ACC], "Haggler's", "of the Open Market"),
    "agility": ([A + "boots", A + "leggings"], "Nimble", "of the Cat"),
    # Make (11, including chemistry)
    "smithing": ([ACC], "Smith's", "of the Anvil"),
    "gunsmithing": ([A + "bow", ACC], "Gunwright's", "of the Rifled Bore"),
    "engineering": ([ACC], "Engineer's", "of the Gear Train"),
    "arcana": ([A + "helmet", ACC], "Arcanist's", "of Hidden Lore"),
    "enchanting": ([ACC], "Enchanter's", "of the Bound Word"),
    "alchemy": ([ACC], "Alchemist's", "of the Alembic"),
    "chemistry": ([A + "helmet", ACC], "Chemist's", "of the Retort"),
    "cooking": ([ACC], "Cook's", "of the Hearth"),
    "construction": ([ACC], "Builder's", "of the Plumb Line"),
    "tailoring": ([A + "shears", ACC], "Tailor's", "of the Fine Stitch"),
    "gemcutting": ([ACC], "Lapidary's", "of the Facet"),
    # Fight (10)
    "warrior": ([A + "melee_weapon", A + "chestplate"], "Warrior's", "of the Line"),
    "sentinel": ([A + "shield", A + "chestplate", A + "leggings"], "Bulwark", "of the Wall"),
    "archery": ([A + "bow", A + "helmet"], "Fletcher's", "of the True Shot"),
    "gunnery": ([A + "bow", A + "helmet", ACC], "Gunner's", "of the Steady Aim"),
    "channeling": ([A + "helmet", ACC], "Channeler's", "of the Current"),
    "warding": ([A + "chestplate", ACC], "Warded", "of the Circle"),
    "summoning": ([ACC], "Summoner's", "of the Called"),
    "performance": ([ACC], "Showman's", "of the Encore"),
    "throwing": ([A + "trident", A + "melee_weapon"], "Thrower's", "of the Long Arc"),
    "siegecraft": ([ACC], "Sapper's", "of the Breach"),
}

SUPER_SKILLS = {
    "architect": ([A + "breaker", ACC], "Masterwork", "of the Grand Plan"),
    "artisan": ([ACC], "Artisan's", "of the Guild"),
    "collector": ([ACC], "Curator's", "of the Vault"),
    "combat": ([A + "melee_weapon", A + "bow", A + "chestplate"], "Champion's", "of the Fray"),
    "criminal": ([A + "boots", ACC], "Cutpurse's", "of the Shadow"),
    "industrialist": ([A + "breaker", ACC], "Foundryman's", "of the Gearworks"),
    "magic": ([A + "helmet", ACC], "Magister's", "of the Ley"),
    "naturalist": ([A + "helmet", ACC], "Naturalist's", "of the Wilds"),
    "scholar": ([A + "helmet", ACC], "Scholarly", "of the Archive"),
    "socialite": ([ACC], "Diplomat's", "of the Parlor"),
    "survivor": ([A + "chestplate", A + "leggings", ACC], "Hardened", "of Survival"),
    "wayfarer": ([A + "boots", ACC], "Pathfinder's", "of Distant Lands"),
}

ODD_SKILLS = {
    "afterglow": ([A + "chestplate", A + "helmet"], "Lead-Lined", "of the Half-Life"),
    "antivenom": ([A + "chestplate", ACC], "Antivenom", "of the Clean Vein"),
    "arson": ([A + "melee_weapon", ACC], "Pyromancer's", "of the Torch"),
    "bartering": ([A + "boots", ACC], "Pact-Bound", "of Gold Tribute"),
    "bomb_squad": ([A + "chestplate", A + "shield"], "Blastproof", "of the Defused Fuse"),
    "bounty_hunting": ([A + "melee_weapon", A + "bow"], "Bounty-Seeker's", "of the Warrant"),
    "bravery": ([A + "chestplate", ACC], "Stalwart", "of the Bold Heart"),
    "bribery": ([ACC], "Gilded-Tongue", "of the Quiet Garnet"),
    "burglary": ([A + "boots", ACC], "Prowler's", "of the Dark Hall"),
    "bushcraft": ([A + "boots", ACC], "Woodlander's", "of the Campfire"),
    "coaching": ([A + "helmet", ACC], "Captain's", "of the Rally"),
    "commanding": ([A + "helmet", A + "chestplate"], "Commander's", "of the Banner"),
    "corrosion": ([A + "chestplate", A + "boots"], "Acid-Etched", "of Neutralization"),
    "cursed": ([A + "melee_weapon", A + "helmet"], "Hexed", "of Turned Spite"),
    "deep_breaths": ([A + "helmet"], "Filtered", "of Clear Air"),
    "digging": ([A + "breaker"], "Digger's", "of the Loam"),
    "disguise": ([A + "helmet", ACC], "Veiled", "of False Faces"),
    "dodging": ([A + "boots", A + "leggings"], "Slippery", "of the Evader"),
    "dyeing": ([A + "shears", ACC], "Dyer's", "of Bright Vat"),
    "eating": ([ACC], "Gourmand's", "of the Full Plate"),
    "emberskin": ([A + "chestplate", A + "leggings"], "Fireproof", "of Cold Cinders"),
    "falling": ([A + "boots"], "Feather-Foot", "of Soft Landings"),
    "fencing": ([ACC], "Broker's", "of Stolen Goods"),
    "firemaking": ([ACC], "Tinderer's", "of Dry Kindling"),
    "gardening": ([A + "shears", ACC], "Gardener's", "of the Trellis"),
    "gliding": ([A + "chestplate", A + "boots"], "Thermal", "of the Updraft"),
    "grave_robbing": ([A + "breaker", ACC], "Tomb-Delver's", "of the Barrow"),
    "grounding": ([A + "chestplate", A + "boots"], "Grounded", "of the Lightning Rod"),
    "history": ([A + "helmet", ACC], "Chronicler's", "of Old Stones"),
    "improvised_armour": ([A + "chestplate", A + "leggings"], "Scrappy", "of Pieced Mail"),
    "improvised_weapons": ([A + "breaker", ACC], "Brawler's", "of Any Tool"),
    "intimidation": ([A + "helmet", ACC], "Dread", "of the Grim Brow"),
    "jumping": ([A + "boots"], "Spring-Heeled", "of the Leap"),
    "last_legs": ([A + "chestplate", A + "shield"], "Tenacious", "of the Last Breath"),
    "lich": ([A + "helmet", ACC], "Phylactery", "of Cold Bone"),
    "linguistics": ([A + "helmet", ACC], "Polyglot's", "of Known Tongues"),
    "lockpicking": ([ACC], "Picklock's", "of the Tumbler"),
    "looting": ([A + "melee_weapon", ACC], "Looter's", "of Deep Pockets"),
    "lying": ([ACC], "Silver-Tongued", "of the Alibi"),
    "navigation": ([A + "helmet", ACC], "Navigator's", "of the Compass Rose"),
    "observation": ([A + "helmet", ACC], "Observant", "of the Keen Eye"),
    "overachiever": ([ACC], "Prodigal", "of Endless Study"),
    "pest_control": ([A + "melee_weapon", A + "bow"], "Vermin-Bane", "of Clean Cellars"),
    "pickpocketing": ([A + "boots", ACC], "Nimble-Fingered", "of Empty Pockets"),
    "plundering": ([A + "boots", ACC], "Plunderer's", "of Full Sacks"),
    "precision": ([A + "melee_weapon", A + "bow"], "Precise", "of the Hairline"),
    "pyrotechnics": ([A + "bow", ACC], "Fireworker's", "of Black Powder"),
    "reading": ([A + "helmet", ACC], "Keen-Sighted", "of Far Script"),
    "recovery": ([A + "chestplate", ACC], "Mending", "of Quick Blood"),
    "resilience": ([A + "chestplate", A + "shield"], "Enduring", "of Thick Hide"),
    "riding": ([A + "boots", A + "leggings"], "Rider's", "of the Spur"),
    "rotproof": ([A + "chestplate", ACC], "Undecaying", "of Salt Preservation"),
    "rummaging": ([ACC], "Scavenger's", "of Hidden Corners"),
    "running_away": ([A + "boots"], "Fleet-Footed", "of the Retreat"),
    "self_awareness": ([A + "leggings", ACC], "Centered", "of Second Wind"),
    "shivering": ([A + "chestplate", A + "boots"], "Frost-Ward", "of Warm Wool"),
    "smuggling": ([A + "boots", ACC], "Smuggler's", "of the False Bottom"),
    "sneaking": ([A + "boots", A + "leggings"], "Silent", "of Soft Tread"),
    "social": ([ACC], "Fellowship", "of Shared Counsel"),
    "spellshock": ([A + "chestplate", A + "helmet"], "Spell-Grounded", "of the Null Ward"),
    "spelunking": ([A + "helmet", A + "boots"], "Spelunker's", "of Dark Caves"),
    "sprinting": ([A + "boots"], "Sprinter's", "of Endless Stride"),
    "storm_chasing": ([A + "boots", A + "helmet"], "Storm-Chasing", "of the Squall"),
    "swimming": ([A + "boots", A + "leggings"], "Finned", "of Strong Tide"),
    "trapfinding": ([A + "boots", A + "helmet"], "Trap-Wise", "of the Hair Trigger"),
    "under_pressure": ([A + "chestplate", A + "helmet"], "Deep-Diving", "of Heavy Depth"),
    "vampire": ([A + "melee_weapon", ACC], "Crimson", "of the Bite"),
    "watchkeeping": ([A + "helmet", A + "bow"], "Watchman's", "of Night Sight"),
    "werewolf": ([A + "melee_weapon", A + "leggings"], "Feral", "of the Full Moon"),
}

LEVEL_VALUES = {
    "common": (1, 1),
    "uncommon": (1, 2),
    "rare": (2, 3),
    "epic": (3, 5),
    "mythic": (4, 8),
}

# ---- 2. Live Skill Stat Affixes (105 = 56 Core + 12 Super + 37 Odd) ----------------------------------------------

STAT_AFFIXES = {
    # Fight Core (17)
    "archery.damage": ([A + "bow"], "Deadeye", "of Piercing Bolts", 8),
    "archery.draw_speed": ([A + "bow"], "Quick-Strung", "of Fast Draw", 8),
    "channeling.spell_damage": ([A + "helmet", ACC], "Spell-Surging", "of High Arcane", 8),
    "channeling.cast_speed": ([A + "helmet", ACC], "Quick-Chanted", "of Rapid Ink", 8),
    "gunnery.damage": ([A + "bow"], "High-Caliber", "of Heavy Shot", 8),
    "gunnery.velocity": ([A + "bow"], "Rifled", "of High Velocity", 8),
    "sentinel.armor_efficiency": ([A + "chestplate", A + "leggings"], "Plated", "of Fitted Steel", 8),
    "sentinel.block": ([A + "shield"], "Unbreaking", "of Solid Guard", 8),
    "siegecraft.charge_strength": ([A + "chestplate", ACC], "Breaching", "of the Battering Ram", 6),
    "summoning.construct_damage": ([ACC], "Empowered", "of Fierce Constructs", 7),
    "summoning.construct_hold": ([ACC], "Bound", "of Firm Summons", 7),
    "throwing.damage": ([A + "trident", A + "melee_weapon"], "Hurled", "of Heavy Throws", 7),
    "throwing.range": ([A + "trident", ACC], "Far-Flung", "of Distant Flight", 7),
    "warding.healing": ([A + "chestplate", ACC], "Blessed", "of Golden Light", 7),
    "warding.ward_strength": ([A + "shield", ACC], "Sanctified", "of Shared Shelter", 6),
    "warrior.damage": ([A + "melee_weapon"], "Rending", "of Sharp Steel", 8),
    "warrior.attack_speed": ([A + "melee_weapon"], "Swift-Struck", "of Quick Blows", 8),
    # Make Core (17)
    "alchemy.brew_strength": ([ACC], "Distilled", "of Potent Draughts", 5),
    "alchemy.catch_radius": ([ACC], "Measured", "of Wide Nodes", 5),
    "arcana.resonance_output": ([ACC], "Resonating", "of Charged Coils", 5),
    "arcana.crystal_yield": ([A + "breaker", ACC], "Crystalline", "of Clean Cleave", 5),
    "chemistry.recovery": ([ACC], "Reclaimed", "of Closed Stills", 5),
    "construction.furniture_value": ([ACC], "Joiner's", "of Fine Trim", 5),
    "construction.material": ([A + "breaker", ACC], "Thrifty", "of Saved Timber", 5),
    "construction.reach": ([A + "chestplate", ACC], "Long-Armed", "of High Scaffolds", 5),
    "cooking.quality": ([ACC], "Seasoned", "of the Simmer", 5),
    "cooking.waste": ([ACC], "Frugal", "of the Clean Pan", 5),
    "enchanting.cost": ([A + "helmet", ACC], "Runic", "of Light Cost", 5),
    "engineering.machine_speed": ([ACC], "Oiled", "of High Torque", 5),
    "engineering.spare_parts": ([ACC], "Tinker's", "of Spared Gears", 5),
    "smithing.quality": ([ACC], "Tempered", "of True Grain", 5),
    "smithing.heat_retention": ([ACC], "Heat-Holding", "of Slow Coals", 5),
    "tailoring.dye": ([A + "shears", ACC], "Fast-Dyed", "of Rich Pigment", 5),
    "tailoring.thread": ([A + "shears", ACC], "Strong-Spun", "of Spared Thread", 5),
    # Settle Core (22)
    "agility.move_speed": ([A + "boots"], "Wind-Touched", "of Swift Footing", 7),
    "agility.stamina_cost": ([A + "boots", A + "leggings"], "Easy-Moving", "of Light Step", 7),
    "agility.safe_fall": ([A + "boots"], "Cat-Footed", "of High Drops", 6),
    "agility.step_height": ([A + "boots"], "High-Stepping", "of Easy Ridges", 5),
    "exploration.bestiary": ([A + "helmet", ACC], "Cataloger's", "of Quick Notes", 5),
    "exploration.boss_spoils": ([A + "melee_weapon", ACC], "Trophy-Taking", "of Rich Spoils", 5),
    "farming.yield": ([A + "breaker", ACC], "Bountiful", "of Full Sheaves", 6),
    "farming.replant": ([A + "breaker", ACC], "Sowing", "of Kept Seed", 5),
    "fishing.power": ([A + "trident", ACC], "Deep-Hooked", "of Tight Lines", 6),
    "fishing.bite_speed": ([A + "trident", ACC], "Luring", "of Quick Bites", 6),
    "foraging.yield": ([A + "helmet", ACC], "Meadow-Combing", "of Full Baskets", 5),
    "hunting.yield": ([A + "bow", A + "melee_weapon"], "Clean-Skinning", "of Full Pelts", 6),
    "hunting.notice": ([A + "boots", ACC], "Quiet-Treading", "of Downwind Stalk", 5),
    "husbandry.yield": ([A + "shears", ACC], "Rich-Shearing", "of Thick Fleece", 5),
    "husbandry.breeding": ([ACC], "Fertile", "of Twin Births", 5),
    "logging.fell_speed": ([A + "breaker"], "Keen-Edged", "of Deep Notches", 7),
    "logging.logs": ([A + "breaker"], "Heartwood", "of Extra Logs", 6),
    "mining.dig_speed": ([A + "breaker"], "Vein-Cutting", "of Fast Picks", 7),
    "mining.hand_ore": ([A + "breaker"], "Ore-Divining", "of Rich Veins", 6),
    "mining.underwater": ([A + "helmet", A + "breaker"], "Current-Braced", "of Flooded Drifts", 5),
    "trade.prices": ([ACC], "Bargaining", "of Fair Trade", 5),
    "trade.relationships": ([ACC], "Trusted", "of Good Standing", 5),
    # Super (12)
    "architect.learning": ([ACC], "Studious", "of Fine Drafting", 4),
    "artisan.learning": ([ACC], "Apprenticed", "of Craft Mastery", 4),
    "collector.learning": ([ACC], "Acquisitive", "of Rare Finds", 4),
    "combat.learning": ([A + "melee_weapon", ACC], "Battle-Proven", "of Martial Drills", 4),
    "criminal.learning": ([A + "boots", ACC], "Guileful", "of Night Lessons", 4),
    "industrialist.learning": ([ACC], "Methodical", "of Factory Tempo", 4),
    "magic.learning": ([A + "helmet", ACC], "Apt", "of Deep Study", 4),
    "naturalist.learning": ([ACC], "Field-Learned", "of Living Lore", 4),
    "scholar.learning": ([A + "helmet", ACC], "Erudite", "of Many Tomes", 4),
    "socialite.learning": ([ACC], "Charming", "of Quick Rapport", 4),
    "survivor.learning": ([A + "chestplate", ACC], "Weather-Beaten", "of Hard Lessons", 4),
    "wayfarer.learning": ([A + "boots", ACC], "Far-Travelled", "of Open Trails", 4),
    # Practical Odd (37)
    "emberskin.fire_harm": ([A + "chestplate", A + "leggings"], "Flame-Ward", "of Cool Skin", 5),
    "shivering.chill_gained": ([A + "chestplate", A + "boots"], "Fur-Lined", "of Warm Marrow", 5),
    "grounding.lightning_harm": ([A + "chestplate", A + "boots"], "Insulated", "of Drawn Charge", 5),
    "antivenom.poison_harm": ([A + "chestplate", ACC], "Mithridatic", "of Sweet Blood", 5),
    "corrosion.acid_harm": ([A + "chestplate", A + "boots"], "Vitriol-Proof", "of Waxed Mail", 5),
    "rotproof.decay_harm": ([A + "chestplate", ACC], "Incorruptible", "of Whole Flesh", 5),
    "spellshock.arcane_harm": ([A + "chestplate", A + "helmet"], "Dispelling", "of Thick Wards", 5),
    "deep_breaths.foul_air_harm": ([A + "helmet"], "Deep-Lunged", "of Pure Draughts", 5),
    "afterglow.radiation_harm": ([A + "chestplate", A + "helmet"], "Dense-Plated", "of Heavy Shielding", 5),
    "under_pressure.pressure_harm": ([A + "chestplate", A + "helmet"], "Pressure-Sealed", "of Brass Rivets", 5),
    "resilience.harm": ([A + "chestplate", A + "shield"], "Iron-Hided", "of Blunted Blows", 6),
    "recovery.healing": ([A + "chestplate", ACC], "Vitalizing", "of Mended Flesh", 6),
    "dodging.dodge_window": ([A + "boots", A + "leggings"], "Blur-Timed", "of Clean Evasion", 5),
    "dodging.stamina_dodge": ([A + "boots"], "Light-Rolling", "of Easy Rolls", 5),
    "sprinting.stamina_spent_sprinting": ([A + "boots"], "Long-Winded", "of Untiring Legs", 5),
    "swimming.swim_speed": ([A + "boots", A + "leggings"], "Current-Cutting", "of Webbed Stride", 5),
    "swimming.breath": ([A + "helmet"], "Lung-Full", "of Long Dives", 5),
    "falling.fall_damage": ([A + "boots"], "Cushioned", "of Light Impact", 5),
    "falling.safe_fall": ([A + "boots"], "Cloud-Stepping", "of Sheer Drops", 5),
    "jumping.jump_height": ([A + "boots"], "High-Vaulting", "of the Stag", 5),
    "gliding.glide_distance": ([A + "chestplate", A + "boots"], "Soaring", "of Wide Wings", 5),
    "precision.critical_hit_damage": ([A + "melee_weapon", A + "bow"], "Lethal", "of the Vital Mark", 6),
    "bravery.underdog": ([A + "melee_weapon", ACC], "Giant-Slayer's", "of Unflinching Nerve", 5),
    "last_legs.damage_resistance_under": ([A + "chestplate", A + "shield"], "Cornered", "of Last Defiance", 5),
    "sneaking.sight_range_hostiles": ([A + "boots", A + "leggings"], "Shadow-Cloaked", "of Silent Approach", 5),
    "riding.mount_speed": ([A + "boots", A + "leggings"], "Spurred", "of Swift Steeds", 5),
    "digging.shovel_speed": ([A + "breaker"], "Trench-Cutting", "of Clean Spades", 5),
    "digging.finds": ([A + "breaker", ACC], "Relic-Turning", "of Sifted Sand", 5),
    "bounty_hunting.damage_named_foes": ([A + "melee_weapon", A + "bow"], "Marked-Foe", "of the Bounty", 5),
    "bomb_squad.explosion_damage": ([A + "chestplate", A + "shield"], "Shock-Damped", "of Sound Plates", 5),
    "trapfinding.trap_damage": ([A + "boots", A + "leggings"], "Snare-Turning", "of Wary Eyes", 5),
    "coaching.rally": ([A + "helmet", ACC], "Inspiring", "of Joined Blades", 5),
    "coaching.second_wind": ([A + "helmet", ACC], "Heartening", "of Shared Breath", 5),
    "commanding.harm_dealt_units": ([A + "helmet", A + "chestplate"], "Warlord's", "of Keen Orders", 5),
    "looting.pocket_rolls": ([ACC], "Quick-Rifling", "of Double Takes", 4),
    "lockpicking.steady_hand": ([ACC], "Hair-Pin", "of Steady Wrists", 4),
    "self_awareness.stamina_regained": ([ACC], "Recovered", "of Deep Reserves", 5),
}

# ---- 3. System Hook Affixes (7) ---------------------------------------------------------------------------------

HOOK_AFFIXES = {
    "stamina_on_hit": (
        [A + "melee_weapon", A + "trident"],
        "Invigorating",
        "of Relentless Strikes",
        1,
        {"common": (1, 2), "uncommon": (2, 3), "rare": (3, 5), "epic": (4, 7), "mythic": (6, 10)},
        8,
    ),
    "stamina_on_block": (
        [A + "shield"],
        "Braced",
        "of Guarded Wind",
        1,
        {"common": (2, 3), "uncommon": (3, 5), "rare": (5, 7), "epic": (7, 10), "mythic": (10, 15)},
        8,
    ),
    "stamina_on_kill": (
        [A + "melee_weapon", A + "bow", A + "trident"],
        "Second-Wind",
        "of Victory's Breath",
        1,
        {"common": (3, 5), "uncommon": (5, 8), "rare": (8, 12), "epic": (12, 18), "mythic": (15, 25)},
        8,
    ),
    "adrenaline_rate": (
        [A + "chestplate", A + "boots", ACC],
        "Adrenal",
        "of Rising Fever",
        0.01,
        {"common": (0.04, 0.07), "uncommon": (0.07, 0.11), "rare": (0.11, 0.16), "epic": (0.16, 0.22), "mythic": (0.22, 0.30)},
        8,
    ),
    "skill_xp_gain": (
        [A + "helmet", ACC],
        "Insightful",
        "of Swift Study",
        0.01,
        {"common": (0.03, 0.05), "uncommon": (0.05, 0.08), "rare": (0.08, 0.12), "epic": (0.12, 0.18), "mythic": (0.18, 0.25)},
        8,
    ),
    "wield_ease": (
        [A + "melee_weapon", A + "bow", A + "trident", A + "shield", ACC],
        "Balanced",
        "of Light Heft",
        1,
        {"common": (1, 2), "uncommon": (2, 4), "rare": (4, 6), "epic": (6, 9), "mythic": (8, 12)},
        8,
    ),
    "reach_ease": (
        [A + "breaker", A + "shears", ACC],
        "Deft",
        "of Sure Craft",
        1,
        {"common": (1, 2), "uncommon": (2, 4), "rare": (4, 6), "epic": (6, 9), "mythic": (8, 12)},
        8,
    ),
}

LEVEL_SKILLS = {}
for s, spec in CORE_SKILLS.items():
    LEVEL_SKILLS[s] = (*spec, 8)
for s, spec in SUPER_SKILLS.items():
    LEVEL_SKILLS[s] = (*spec, 5)
for s, spec in ODD_SKILLS.items():
    LEVEL_SKILLS[s] = (*spec, 4)


def load_stat_table():
    pj = json.loads(PASSIVES_JSON.read_text(encoding="utf-8"))["skills"]
    pending = {r["stat"] for rs in pj.values() for r in rs if r.get("pending")}
    stats = {}
    for p in sorted(SKILLS_DIR.glob("*.json")):
        d = json.loads(p.read_text(encoding="utf-8"))
        for b in d.get("bonuses") or []:
            stats[b["stat"]] = (d["skill"], b["at99"])
    return stats, pending


def stat_values(at99):
    if at99 >= 10:
        scale = [0.05, 0.08, 0.10, 0.15, 0.15, 0.20, 0.20, 0.25, 0.25, 0.32]
        pairs = []
        for lo_f, hi_f in zip(scale[0::2], scale[1::2]):
            lo = max(1, round(at99 * lo_f))
            hi = max(lo, round(at99 * hi_f))
            pairs.append((lo, hi))
        return 1, dict(zip(RARITIES, pairs))
    if at99 >= 2:
        cap = max(2, int(round(at99)))
        if cap <= 2:
            pairs = [(1, 1), (1, 1), (1, 2), (1, 2), (2, 2)]
        else:
            pairs = [(1, 1), (1, 2), (1, 2), (2, 3), (2, 3)]
        return 1, dict(zip(RARITIES, pairs))
    fracs = [
        (0.04, 0.06),
        (0.06, 0.10),
        (0.10, 0.15),
        (0.15, 0.22),
        (0.22, 0.30),
    ]
    out = {}
    for r, (lo_f, hi_f) in zip(RARITIES, fracs):
        lo = max(0.01, round(at99 * lo_f, 2))
        hi = max(lo, round(at99 * hi_f, 2))
        out[r] = (lo, hi)
    return 0.01, out


def make_affix(attribute, cats, weight, step, vals):
    return {
        "type": "apotheosis:attribute",
        "attribute": attribute,
        "categories": cats,
        "definition": {"affix_type": "stat", "exclusive_set": [], "weights": {"quality": 0.1, "weight": weight}},
        "operation": "add_value",
        "values": {A + r: {"min": lo, "max": hi, "step": step} for r, (lo, hi) in vals.items()},
    }


def lang_lines():
    out = {}
    for skill, (_, prefix, suffix, _) in LEVEL_SKILLS.items():
        key = f"affix.exile_tinkers:skill_level/{skill}"
        out[key] = prefix
        out[key + ".suffix"] = suffix
    for stat, (_, prefix, suffix, _) in STAT_AFFIXES.items():
        sk, name = stat.split(".", 1)
        key = f"affix.exile_tinkers:skill_stat/{sk}/{name}"
        out[key] = prefix
        out[key + ".suffix"] = suffix
    for hook, (_, prefix, suffix, _, _, _) in HOOK_AFFIXES.items():
        key = f"affix.exile_tinkers:skill_hook/{hook}"
        out[key] = prefix
        out[key + ".suffix"] = suffix
    return out


def validate_inputs(stats, pending):
    assert len(CORE_SKILLS) == 31, f"expected 31 core skills, got {len(CORE_SKILLS)}"
    assert len(SUPER_SKILLS) == 12, f"expected 12 superskills, got {len(SUPER_SKILLS)}"
    assert len(ODD_SKILLS) == 69, f"expected 69 odd skills, got {len(ODD_SKILLS)}"
    assert len(LEVEL_SKILLS) == 112, f"expected 112 skill_level entries, got {len(LEVEL_SKILLS)}"
    assert len(STAT_AFFIXES) == 105, f"expected 105 skill_stat entries, got {len(STAT_AFFIXES)}"
    assert len(HOOK_AFFIXES) == 7, f"expected 7 skill_hook entries, got {len(HOOK_AFFIXES)}"
    for sk in LEVEL_SKILLS:
        if not (SKILLS_DIR / f"{sk}.json").exists():
            raise SystemExit(f"skill_level references unknown skill: {sk}")
    for st in STAT_AFFIXES:
        if st not in stats:
            raise SystemExit(f"skill_stat references unknown stat: {st}")
        if st in pending:
            raise SystemExit(f"skill_stat references pending stat: {st}")


def main(check):
    stats, pending = load_stat_table()
    validate_inputs(stats, pending)

    want = {}
    for skill, (cats, _, _, weight) in LEVEL_SKILLS.items():
        want[LEVEL_DIR / f"{skill}.json"] = json.dumps(
            make_affix(f"exile_core:skill_level.{skill}", cats, weight, 1, LEVEL_VALUES), indent=2
        ) + "\n"
    for stat, (cats, _, _, weight) in STAT_AFFIXES.items():
        sk, name = stat.split(".", 1)
        step, vals = stat_values(stats[stat][1])
        want[STAT_DIR / sk / f"{name}.json"] = json.dumps(
            make_affix(f"exile_core:skill_stat.{stat}", cats, weight, step, vals), indent=2
        ) + "\n"
    for hook, (cats, _, _, step, vals, weight) in HOOK_AFFIXES.items():
        want[HOOK_DIR / f"{hook}.json"] = json.dumps(
            make_affix(f"exile_core:skill_hook.{hook}", cats, weight, step, vals), indent=2
        ) + "\n"

    stale = []
    for path, text in want.items():
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            stale.append(path)
            if not check:
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding="utf-8")

    for d in (LEVEL_DIR, STAT_DIR, HOOK_DIR):
        if d.exists():
            for extra in d.rglob("*.json"):
                if extra not in want:
                    stale.append(extra)
                    if not check:
                        extra.unlink()

    lang = json.loads(LANG.read_text(encoding="utf-8"))
    desired = lang_lines()
    missing = {k: v for k, v in desired.items() if lang.get(k) != v}
    if missing:
        stale.append(LANG)
        if not check:
            for k in missing:
                if k in lang and lang[k] != missing[k]:
                    lang[k] = missing[k]
            text = LANG.read_text(encoding="utf-8").rstrip()
            assert text.endswith("}")
            new_keys = [k for k in missing if k not in lang]
            if any(k in lang for k in missing):
                # Re-serialize only changed keys if an existing key changed, preserving file order otherwise.
                merged = json.loads(text)
                for k, v in desired.items():
                    merged[k] = v
                LANG.write_text(json.dumps(merged, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
            else:
                body = text[:-1].rstrip()
                add = ",\n".join(f"  {json.dumps(k)}: {json.dumps(missing[k], ensure_ascii=False)}" for k in new_keys)
                LANG.write_text(body + ",\n" + add + "\n}\n", encoding="utf-8")

    if check and stale:
        for p in stale:
            print(f"stale: {p.relative_to(ROOT)}")
        return 1
    total = len(LEVEL_SKILLS) + len(STAT_AFFIXES) + len(HOOK_AFFIXES)
    print(
        f"{total} skill affixes ({len(LEVEL_SKILLS)} level, {len(STAT_AFFIXES)} stat, {len(HOOK_AFFIXES)} hook)"
        + (" up to date" if not stale else f", {len(stale)} files written")
    )
    return 0


if __name__ == "__main__":
    sys.exit(main("--check" in sys.argv))
