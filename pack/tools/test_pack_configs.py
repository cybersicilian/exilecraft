"""Pinned pack configs: settings a fix depends on, checked so a later edit or regeneration can't drop them.

Each pin names a config file under pack/config, a key in it, the value the pack needs, and why. A pin also checks
that pack/index.toml lists the file with its current hash, so packwiz (export.sh's .mrpack, install-instance.sh's
sync) ships what is on disk. After editing a pinned file, run `packwiz refresh` in pack/ (or update its hash line).
Run: python3 -m unittest discover -s pack/tools -p test_pack_configs.py  (no game, no Gradle)
"""
import hashlib
import json
import re
import tomllib
import unittest
from pathlib import Path
from typing import NamedTuple

PACK = Path(__file__).resolve().parents[1]


class Pin(NamedTuple):
    file: str  # path under pack/, as index.toml names it
    key: str   # top-level key for JSON, or dotted table path for TOML
    value: object
    why: str


PINS = [
    Pin("config/accessories_compat.json5", "addPocketSlot", True,
        "Keep the three Curios accessory slots available for flasks and fused gear."),
    Pin("config/supplementaries-common.toml", "building.blackboard.enabled", True,
        "Draw in colour on the board or edit connected boards with an empty hand."),
    Pin("config/supplementaries-common.toml", "building.blackboard.colored_blackboard", True,
        "Draw in colour on the board or edit connected boards with an empty hand."),
    Pin("config/supplementaries-common.toml", "building.blackboard.interaction_mode", 'BOTH',
        "Draw in colour on the board or edit connected boards with an empty hand."),
    Pin("config/supplementaries-common.toml", "building.blackboard.connected_gui", True,
        "Draw in colour on the board or edit connected boards with an empty hand."),
    Pin("config/immersive_weathering-common.toml", "charring.fire_chars_wood", 0.0,
        "Burnt leaves the salvage. Weathering leaves soot and handles the kiln finish."),
    Pin("config/immersive_weathering-common.toml", "charring.soot_spawn", True,
        "Burnt leaves the salvage. Weathering leaves soot and handles the kiln finish."),
    Pin("config/betterfishtanks-common.toml", "general.requireFood",
        True,
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "mob.randomBagAllowModdedFish",
        False,
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "mob.allowGuardianCapture",
        False,
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "mob.allowWhaleCapture",
        False,
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "mob.allowDrownedCapture",
        False,
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "mob.blacklistedEntitiesByName",
        ['sand_tiger_shark', 'great_white_shark', 'shadow_shark', 'bull_shark', 'manta_ray', 'darkness_eater', 'abyss_angler', 'judgment_fish', 'vengeance'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "eggLoot.commonEggLoot",
        ['minecraft:bone_meal 1-2', 'minecraft:string 1-2'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "eggLoot.uncommonEggLoot",
        ['minecraft:dried_kelp 2-3', 'minecraft:ink_sac', 'minecraft:bone_meal 1-3'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "eggLoot.rareEggLoot",
        ['minecraft:cooked_cod 1-2', 'minecraft:cooked_salmon 1-2', 'minecraft:nautilus_shell', 'minecraft:ink_sac 1-2'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "eggLoot.epicEggLoot",
        ['minecraft:cooked_cod 1-3', 'minecraft:cooked_salmon 1-3', 'minecraft:nautilus_shell 1-2', 'minecraft:glow_ink_sac 1-2'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "eggLoot.exoticEggLoot",
        ['minecraft:nautilus_shell 1-2', 'minecraft:sea_pickle 1-2', 'minecraft:glow_ink_sac 1-2'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/betterfishtanks-common.toml", "eggLoot.legendaryEggLoot",
        ['minecraft:nautilus_shell 2-3', 'minecraft:glow_ink_sac 2-3', 'minecraft:sea_pickle 2-3'],
        "Keep wild catches and monument rewards out of aquarium rolls."),
    Pin("config/vinery-common.toml", "Wine.ageOnlyInStorage", True,
        "Keep cellar storage meaningful for vineyard ageing."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:dusts/bronze", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:dusts/steel", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:dusts/tin", "chemlib",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:dusts/zinc", "chemlib",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:gears/bronze", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:gears/copper", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:gears/iron", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:gears/steel", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:gears/tin", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:rods/steel", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/almostunified/unification/materials.json", "priority_overrides.c:wires/lead", "exile_core",
        "Keep metal family outputs aligned with the workshop and casting recipes."),
    Pin("config/artifacts/items.toml", "running_shoes.sprintingSpeedBonus", 0.15,
        "Keep ordinary sprinting below the bonuses from ice skates and snowshoes."),
    Pin("config/artifacts/items.toml", "running_shoes.sprintingStepHeightBonus", 0.5,
        "Let the runner take a full step."),
    Pin("config/artifacts/items.toml", "snowshoes.movementSpeedOnSnowBonus", 0.3,
        "Snowshoes reward a snowy route."),
    Pin("config/artifacts/items.toml", "snowshoes.allowWalkingOnPowderedSnow", True,
        "Snowshoes support a crossing on powder."),
    Pin("config/artifacts/items.toml", "steadfast_spikes.slipperinessReduction", 1.0,
        "Spikes give traction on ice. Skates give speed."),
    Pin("config/artifacts/items.toml", "bunny_hoppers.jumpStrengthBonus", 0.4,
        "Bunny Hoppers raise takeoff strength."),
    Pin("config/artifacts/items.toml", "bunny_hoppers.safeFallDistanceBonus", 0.0,
        "A single high jump fits the usual landing distance."),
    Pin("config/artifacts/items.toml", "bunny_hoppers.fallDamageMultiplier", 0.0,
        "The additive fall damage modifier stays neutral."),
    Pin("config/artifacts/items.toml", "cloud_in_a_bottle.enabled", True,
        "Bottled Gust adds the second jump."),
    Pin("config/artifacts/items.toml", "cloud_in_a_bottle.safeFallDistanceBonus", 2.0,
        "Allow a level landing after a sprinting second jump."),
    Pin("config/artifacts/items.toml", "cloud_in_a_bottle.fallDamageMultiplier", 1.0,
        "A midair jump accounts for the fall to that point."),
    Pin("config/create_hypertube-server.toml", "Travel Settings.speedMultiplier", 1.0,
        "Entrances use the normal RPM curve before the local limit."),
    Pin("config/create_hypertube-server.toml", "Stress Settings.entranceStressImpact", 4.0,
        "Entering a tube costs shaft capacity."),
    Pin("config/create_hypertube-server.toml", "Stress Settings.acceleratorStressImpact", 4.0,
        "A booster costs shaft capacity too."),
    Pin("config/createrailwaysnavigator-server.toml", "createrailwaysnavigator_server_config.general.display_lead_time", 1200,
        "One minute of departure notice at 20 TPS."),
    Pin("config/createrailwaysnavigator-server.toml", "createrailwaysnavigator_server_config.general.next_stop_announcement", 600,
        "Announce the next stop on approach."),
    Pin("config/createrailwaysnavigator-server.toml", "createrailwaysnavigator_server_config.general.show_untagged_stations", True,
        "New stations work before line grouping."),
    Pin("config/railways-server.toml", "realism.realisticTrains", True,
        "A locomotive without fuel is limited to a crawl."),
    Pin("config/railways-server.toml", "realism.realisticFuelTanks", True,
        "Reject water and other nonfuels at a railway fuel tank."),
    Pin("config/camping-common.toml", "Sleeping.enableSleepingBagRegeneration", False,
        "Field bedding gives warmth. Bed treatment requires a home."),
    Pin("config/camping-common.toml", "Sleeping.enableSleepingBagSpawn", False,
        "A bedroll leaves the permanent spawn alone."),
    Pin("config/camping-common.toml", "Sleeping.enableTentSleepNearMonsters", False,
        "A shelter keeps the normal danger check."),
    Pin("config/camping-common.toml", "Sleeping.tentSafeRange", 0,
        "Threats still spawn around camp."),
    Pin("config/camping-common.toml", "Grilling.enableGrilling", False,
        "Barbeques Delight owns grilling."),
    Pin("config/camping-common.toml", "Grilling.grilledFoodMultiplier", 1.0,
        "No additional food multiplier from the retired grill."),
    Pin("config/create_submarine-server.toml", "hullStrength.diverPressure", False,
        "The Deep and Fathom dose exposed divers through AreaExposure."),
    Pin("config/create_submarine-server.toml", "gameplay.disableImplosion", False,
        "Hull failure still matters."),
    Pin("config/create_submarine-server.toml", "hullStrength.pressureModel", 'HYBRID',
        "Hull material and geometry both matter."),
    Pin("config/create_submarine-server.toml", "mechanics.steelCableMaxLength", 1000,
        "Cable reach bounds tethered expeditions."),
    Pin("config/twilightforest-common.toml", "Portal Settings.portalUnlockedByAdvancement",
        "twilightforest:exile/keeper_slain", "Twilight pool previews and crossings use the Keeper advancement."),
    Pin("config/create_jetpack-common.toml", "heightAboveGroundLimit", 8, "Eight blocks of lift above a work surface."),
    Pin("config/copycats-common.toml", "features.copycat_shaft", True, "Keep distinct working parts."),
    Pin("config/copycats-common.toml", "features.copycat_cogwheel", True, "Keep distinct working parts."),
    Pin("config/copycats-common.toml", "features.copycat_large_cogwheel", True, "Keep distinct working parts."),
    Pin("config/copycats-common.toml", "features.copycat_fluid_pipe", True, "Keep distinct working parts."),
    Pin("config/copycats-common.toml", "features.copycat_ghost_block", True, "Keep distinct working parts."),
    Pin("config/create_connected-common.toml", "features.fluid_vessel", True, "Keep distinct working parts."),
    Pin("config/create_connected-common.toml", "features.shear_pin", True, "Keep distinct working parts."),
    Pin("config/create_connected-common.toml", "features.overstress_clutch", True, "Keep distinct working parts."),
    Pin("config/create_connected-common.toml", "features.freewheel_clutch", True, "Keep distinct working parts."),
    Pin("config/create_connected-common.toml", "features.brass_gearbox", False, "Avoid duplicate parts."),
    Pin("config/create_connected-common.toml", "feature_categories.copycats", False, "Avoid duplicate parts."),
    Pin("config/quark-common.toml", "tweaks.Double Door Opening", False, "Double Doors handles both leaves."),
    Pin("config/serilum/doubledoors.json", "Enable Double Doors.value", True, "Only open the matching pair."),
    Pin("config/serilum/doubledoors.json", "enableRecursiveOpening.value", False, "Only open the matching pair."),
    Pin("config/serilum/doubledoors.json", "recursiveOpeningMaxBlocksDistance.value", 1, "Only open the matching pair."),
    Pin("config/serilum/doubledoors.json", "enableDoors.value", True, "Only open the matching pair."),
    Pin("config/serilum/doubledoors.json", "enableFenceGates.value", True, "Only open the matching pair."),
    Pin("config/serilum/doubledoors.json", "enableTrapdoors.value", True, "Only open the matching pair."),
    Pin("config/serilum/doubledoors.json", "enableModIncompatibilityCheck.value", False, "Only open the matching pair."),
    Pin("config/createcobblestone-common.toml", "common.generatorsEnabled.cobblestoneGeneratorEnabled", True,
        "The generator supplies only stone and cobblestone."),
    Pin("config/createcobblestone-common.toml", "common.generatorsEnabled.stoneGeneratorEnabled", True,
        "The generator supplies only stone and cobblestone."),
    Pin("config/createcobblestone-common.toml", "common.generatorsEnabled.basaltGeneratorEnabled", False,
        "The generator supplies only stone and cobblestone."),
    Pin("config/createcobblestone-common.toml", "common.generatorsEnabled.limestoneGeneratorEnabled", False,
        "The generator supplies only stone and cobblestone."),
    Pin("config/createcobblestone-common.toml", "common.generatorsEnabled.scoriaGeneratorEnabled", False,
        "The generator supplies only stone and cobblestone."),
    Pin("config/create_dragons_plus-server.toml", "recipes.enableBulkSanding", True,
        "Preserve fan treatments and use dye blowing for colour."),
    Pin("config/create_dragons_plus-server.toml", "recipes.enableBulkFreezing", True,
        "Preserve fan treatments and use dye blowing for colour."),
    Pin("config/create_dragons_plus-server.toml", "recipes.enableBulkEnding", True,
        "Preserve fan treatments and use dye blowing for colour."),
    Pin("config/create_dragons_plus-server.toml", "recipes.enableBulkColoring", False,
        "Preserve fan treatments and use dye blowing for colour."),
    Pin("config/create_enchantment_industry-common.toml", "features.processing.processing/classic_blaze_enchanter", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.deployerKillDropXp", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.deployerMineDropXp", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.deployerCollectXp", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.deployerMendItem", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.crushingWheelKillDropXp", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.fluids.experienceVaporizeOnPlacement", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.fluids.enableEnchantedBookPrinting", False,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.enchantments.enchantmentMaxLevelExtension", 0,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    Pin("config/create_enchantment_industry-server.toml", "kinetics.processing.regularLightningStrikeTransformXpBlockChance", 0.0,
        "Use one Blaze Enchanter and Liquid Resonance. Keep skill experience separate."),
    *[Pin("config/create_mobile_packages-server.toml", key, value,
          "Robo Bee packages leave from a port that checks the distance to the recipient.")
      for key, value in (
          ("beeMaxDistance", 256), ("beeSpeed", 6), ("portToPort", True),
          ("allowRoboBeeSpawnPackageTransport", False),
      )],
    *[Pin("config/light_bulb_addon_create_crafts_and__addions-common.toml", key, value,
          "Keep circuit ratings in watts and preserve the eight-second overload window.")
      for key, value in (
          ("display.energyUnit", "WATT"), ("display.wattsPerFe", 2000.0), ("connectors.gridChunkLoading", False),
          ("fuse_box.fusesCanBlow", True), ("fuse_box.overloadTicks", 160), ("fuse_box.fuseTolerance", 25),
          ("fuses.fuse16A", 160), ("fuses.fuse32A", 320), ("fuses.fuse63A", 630), ("fuses.fuse125A", 1250),
          ("fuses.fuse250A", 2500), ("fuses.fuse500A", 5000), ("fuses.fuse10kW", 10000),
      )],
    *[Pin("config/createaddition-common.toml", key, value, "Keep motor and alternator losses at every shaft speed.")
      for key, value in (
          ("general.fe_at_max_rpm", 96), ("general.max_stress", 16384),
          ("electric_motor.motor_rpm_range", 256), ("electric_motor.motor_min_consumption", 8),
          ("alternator.generator_efficiency", 0.75),
      )],
    # Content routing (#3751). Use the table and key names the pinned mods actually write.
    Pin("config/aether-common.toml", "Gameplay.Gives player Aether Portal Frame item", False,
        "The Gale Orrery and Welkin crossing gate entry."),
    Pin("config/aether-common.toml", "Gameplay.Gives starting loot on entry", False,
        "No Book of Lore or retired parachutes on arrival."),
    Pin("config/aether-common.toml", "Gameplay.Show Patreon message", False,
        "No third-party prompts on arrival."),
    Pin("config/aether-common.toml", "Data Pack.Add Ruined Portals automatically", False,
        "Keep free frames out of the Overworld."),
    Pin("config/aether-common.toml", "Modpack.Enables Immersive Portals compatibility", False,
        "Travel must pass through the dimension lock."),
    Pin("config/aether-server.toml", "Gameplay.Debuff non-Aether tools", False,
        "Use the regular Tinkers mining progression."),
    Pin("config/aether-server.toml", "Gameplay.Ambrosium Shards are edible", False,
        "Ambrosium is an alchemy ingredient."),
    Pin("config/aether-server.toml", "Gameplay.Gummy Swets restore health", False,
        "Gummy Swets feed the player."),
    Pin("config/aether-server.toml", "Loot.Golden Feather in loot", False,
        "Keep the retired feather out of silver dungeons."),
    Pin("config/aether-server.toml", "Loot.Valkyrie Cape in loot", False,
        "Keep the retired cape out of silver dungeons."),
    Pin("config/aether-server.toml", "Modpack.Sets portal return dimension", 'exile_wilderness:welkin',
        "The return portal belongs in the Welkin above the clouds."),
    Pin("config/numismatics-common.toml", "coins.defaultCoin", 'SPROCKET',
        "Show prices in topaz with garnet change."),
    *[Pin("config/" + file, key, False,
          "Keep starter guides and tutorial prompts out of the first session.")
      for file, key in (
          ("goety/goety.toml", "General.starterWitchBook"),
          ("goety/goety.toml", "General.starterBook"),
          ("tide/tide_server.json", "journal.giveJournal"),
          ("amc.json", "general.giveBookOnStartup"),
          ("voltaic-common.toml", "common.dispenseGuidebook"),
          ("ars_nouveau-common.toml", "general.spawnBook"),
          ("celestech-server.toml", "guia.tabletaAlEntrar"),
          ("tconstruct-common.toml", "gameplay.shouldSpawnWithTinkersBook"),
          ("vampirism-server.toml", "server.internal.infoAboutGuideAPI"),
          ("foundation-common.toml", "Info Tooltips.showTutorials"),
      )],
    Pin("config/appleskin-client.toml", "client.showFoodValuesInTooltipAlways", False,
        "Show server serving calories by default."),
    Pin("config/appleskin-client.toml", "client.showFoodValuesInTooltip", True,
        "Retain Shift inspection of native properties."),
    Pin("config/via_romana.json", "fast_movement_speed", 0.0,
        "The road surface supplies the movement bonus."),
    Pin("config/fml.toml", "versionCheck", False, "The launcher owns mod updates, including NeoForge badges."),
    Pin("config/DistantHorizons.toml", "client.advanced.autoUpdater.enableSilentUpdates", False,
        "An individual mod must never replace its own JAR."),
    Pin("config/CSC/config.toml", "online.UpdateInfo", False, "CSC reminders belong with pack maintenance."),
    Pin("config/codxlib.json", "updateNotifications", False, "No player-join update messages."),
    Pin("config/aether-startup.toml", "Gui.Enables random trivia", False,
        "Keep third-party pro tips off Exilecraft loading screens."),
    Pin("config/create_submarine-client.toml", "client.disableStartupScreens", True, "No Deep Seas update UI."),
    Pin("config/serilum/collective.json", "enableUpdateChecker.value", False, "Skip Serilum update checks."),
    Pin("config/cropsloverain.toml", "general.use_rain_growth_speed", True, "Saplings, bamboo and sugar cane retain their open rain chance."),
    Pin("config/cropsloverain.toml", "individual.use_individual_speeds", True, "Saplings, bamboo and sugar cane retain their open rain chance."),
    Pin("config/cropsloverain.toml", "individual.bamboo_custom_speed", 10, "Saplings, bamboo and sugar cane retain their open rain chance."),
    Pin("config/cropsloverain.toml", "individual.cocoa_custom_speed", 0, "Rain advances banded crops through Core climate only."),
    Pin("config/cropsloverain.toml", "individual.crops_custom_speed", 0, "Rain advances banded crops through Core climate only."),
    Pin("config/cropsloverain.toml", "individual.sapling_custom_speed", 10, "Saplings, bamboo and sugar cane retain their open rain chance."),
    Pin("config/cropsloverain.toml", "individual.sugar_cane_custom_speed", 10, "Saplings, bamboo and sugar cane retain their open rain chance."),
    Pin("config/cropsloverain.toml", "individual.sweet_berry_custom_speed", 0, "Rain advances banded crops through Core climate only."),
    Pin("config/cropsloverain.toml", "individual.separate_stem_speed", True, "Rain advances banded crops through Core climate only."),
    Pin("config/cropsloverain.toml", "individual.melon_custom_speed", 0, "Rain advances banded crops through Core climate only."),
    Pin("config/cropsloverain.toml", "individual.pumpkin_custom_speed", 0, "Rain advances banded crops through Core climate only."),
    Pin("config/cropsloverain.toml", "debug.halt_regular_growth", False, "Keep ordinary growth enabled."),
    Pin("config/particular-common.toml", "general.enabledEffects.screenShake", False,
        "Perception handles explosion and creature shake with Bravery scaling."),
    Pin("config/particular-common.toml", "general.enabledEffects.updateNotice", False, "No mod changelog in chat."),
    Pin("config/presencefootsteps/updater.json", "enabled", False, "No Presence Footsteps update prompt."),
    Pin("config/additionalstructures-client.toml", "general.update-checker", False, "No spawn update chat."),
    Pin("config/defaultoptions/extra/config/iris.properties", "disableUpdateMessage", "true",
        "Iris must skip both beta and stable update checks."),
    Pin("config/seamless_loading_screen.json", "disableCamera", False,
        "Seamless Loading Screen cancels every mouse move while its join fade is unfinished; the creation sheet opens "
        "over 'Loading terrain' before the fade starts, so the mouse froze and clicks missed (2026-12-10, 23b88bc1)."),
    Pin("config/DistantHorizons.toml", "common.worldGenerator.generatorPlan", "CHUNKS_ONLY",
        "Use the real chunk generator where surface approximation is unsupported."),
    Pin("config/DistantHorizons.toml", "common.worldGenerator.chunkGeneratorMode", "FEATURES",
        "Include the trees and structures on previously unexplored land."),
    Pin("config/DistantHorizons.toml", "common.multiThreading.numberOfThreads", 2,
        "Leave CPU time for rendering and gameplay."),
    Pin("config/DistantHorizons.toml", "common.multiThreading.threadRunTimeRatio", "0.5",
        "Limit the two terrain workers to half duty."),
    Pin("config/DistantHorizons.toml", "client.advanced.autoUpdater.enableAutoUpdater", False,
        "The Exilecraft launcher supplies the matching DH version."),
    Pin("config/DistantHorizons.toml", "client.advanced.graphics.quality.lodChunkRenderDistanceRadius", 128,
        "Budget distant terrain on machines with limited memory."),
    Pin("config/DistantHorizons.toml", "client.advanced.graphics.quality.horizontalQuality", "LOW",
        "Keep the shipped terrain quality budget."),
    Pin("config/DistantHorizons.toml", "client.advanced.graphics.genericRendering.enableGenericRendering", False,
        "DH 3.4.1 builds no generic shader program on macOS and NPEs binding null on frame 1 (2026-12-11, 791271e65)."),
]


def index_hashes() -> dict[str, str]:
    text = (PACK / "index.toml").read_text()
    return dict(re.findall(r'\[\[files\]\]\nfile = "([^"]+)"\nhash = "([0-9a-f]{64})"', text))


def load_config(path: Path) -> dict:
    if path.suffix == ".toml":
        return tomllib.loads(path.read_text())
    if path.suffix == ".properties":
        return dict(line.split("=", 1) for line in path.read_text().splitlines()
                    if "=" in line and not line.startswith(("#", "!")))
    return json.loads(path.read_text())


class PinnedConfigs(unittest.TestCase):
    def test_motor_and_alternator_lose_power_under_load(self):
        # Crafts & Additions 1.7.2 truncates both FE rates. The motor can take fractional RPM.
        cfg = tomllib.loads((PACK / "config/createaddition-common.toml").read_text())
        rate = cfg["general"]["fe_at_max_rpm"] / 256
        stress = cfg["general"]["max_stress"] / 256
        minimum = cfg["electric_motor"]["motor_min_consumption"]
        efficiency = cfg["alternator"]["generator_efficiency"]
        # At draw m >= minimum, speed < (m + 1) / rate. Even the cheapest fractional
        # speed must cost more than its shaft work. 1 FE/t is 200 SU in this pack.
        self.assertGreater(minimum, 0)
        self.assertLess(stress * (minimum + 1), 200 * rate * minimum)
        self.assertLess(200 * rate * efficiency, stress)
        for rpm in range(1, cfg["electric_motor"]["motor_rpm_range"] + 1):
            draw = max(minimum, int(rate * rpm))
            output = int(rate * rpm * efficiency)
            self.assertLess(output, draw, f"{rpm} RPM")

    def test_protection_labels_match_the_meter(self):
        mod = "light_bulb_addon_create_crafts_and__addions"
        cfg = tomllib.loads((PACK / f"config/{mod}-common.toml").read_text())
        assets = PACK.parent / "mods/exile-core/src/main/resources/assets"
        lang = json.loads((assets / mod / "lang/en_us.json").read_text())
        for suffix in ("16A", "32A", "63A", "125A", "250A", "500A", "10kW"):
            kw = cfg["fuses"]["fuse" + suffix] * cfg["display"]["wattsPerFe"] / 1000
            unit = f"{kw:g} kW" if kw < 1000 else f"{kw / 1000:g} MW"
            parts = ["fuse"]
            if suffix != "10kW":
                parts.append("breaker")
            if suffix == "16A":
                parts.append("afdd")
            for part in parts:
                key = f"item.{mod}.{part}_{suffix.lower()}"
                self.assertTrue(lang[key].endswith(f"({unit})"), key)

    def test_values_hold(self):
        for pin in PINS:
            with self.subTest(file=pin.file, key=pin.key):
                cur = load_config(PACK / pin.file)
                for part in pin.key.split("."):
                    self.assertIsInstance(cur, dict, f"{pin.file} missing table before {part} in {pin.key}: {pin.why}")
                    self.assertIn(part, cur, f"{pin.file} lost {pin.key}: {pin.why}")
                    cur = cur[part]
                self.assertEqual(cur, pin.value, f"{pin.file} {pin.key} must be {pin.value!r}: {pin.why}")

    def test_index_ships_current_file(self):
        hashes = index_hashes()
        for pin in PINS:
            with self.subTest(file=pin.file):
                self.assertIn(pin.file, hashes, f"index.toml does not list {pin.file}; packwiz would not ship it")
                actual = hashlib.sha256((PACK / pin.file).read_bytes()).hexdigest()
                self.assertEqual(hashes[pin.file], actual,
                                 f"index.toml has a stale hash for {pin.file}; run `packwiz refresh` in pack/")


if __name__ == "__main__":
    unittest.main()
