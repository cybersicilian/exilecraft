#!/usr/bin/env python3
"""Write docs/progression/ledger/botania.csv (Botania 1.21.1-457-SNAPSHOT), following docs/progression/magic-roots.md.

Run: python3 -I tools/progression/generators/botania/botania_ledger.py [--check]
This file is the source of botania.csv: edit a row here and regenerate, never the CSV alone. --check writes nothing and
fails when the CSV has drifted from it (#1293).
Rows are listed broad-to-narrow: build.py lets a later row win for the same id, so globs come first and the exceptions
after them. botania_gen.py imports ROWS to know which ids are cut.
"""
# RETIRED (2026-12-11, #1293, #3390): docs/progression/ledger/botania.csv is kept by hand now. Since 7 Dec several lanes edited it directly
# (verb notes, hook flips, the Demon Realm tablets, held sigils, crop mutations) and none folded the edit back here, so
# check_folded.sh failed. Kept as a record of how the rows were first made; --force-overwrite runs it anyway (read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/botania.csv"), "generators/botania/botania_ledger.py")
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
sys.path.insert(0, os.path.join(REPO, "tools/progression"))
from ledger_rows import emit, render  # noqa: E402
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
import hook_issues  # noqa: E402
OUT = os.path.join(REPO, "docs/progression/ledger/botania.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
B = "botania"
ROWS = []

POOL = "botania:mana_pool"
APP = "ars_nouveau:enchanting_apparatus"
APO = "botania:petal_apothecary"
TGEAR = "Tinkers tools, weapons and armour (gear family); the metal stays as a material"
BRIDGE = "Resonance Bridge: Botania mana items draw on Iron's body bar (#382); cut this item then"
APPMOVE = "Ars enchanting apparatus (recipes moved to data/botania/recipe/apparatus/, magic-roots.md Shape)"
RES = "#c:dusts/resonium"


def r(item, name, kind, act, gate, change, station="", skill="", level="", mech="datapack", rep="", notes=""):
    if change == "cut":
        act_s, lv = "-", ""
    else:
        act_s = str(act)
        lv = str(level) if level != "" else (str(LV[act]) if skill else "")
    if not item.startswith(("#", B + ":", "mob:", "structure:", "loot:", "recipe:", "mechanic:", "config:", "biome:")):
        item = f"{B}:{item}"
    ROWS.append(dict(mod=B, item=item, name=name, kind=kind, act=act_s, gate=gate or "removed", station=station,
                     skill=skill, level=lv, change=change, mechanism=mech, replaced_by=rep, notes=notes))


def cut(item, name, kind, rep, notes="", mech="datapack"):
    r(item, name, kind, "-", "removed", "cut", mech=mech, rep=rep, notes=notes)


def hide(item, name, kind, act, gate, notes, mech="datapack"):
    r(item, name, kind, act, gate, "hide", mech=mech, notes=notes)


# ============================================================ mechanics
r("mechanic:mana_is_resonance", "Botania mana is Resonance (100 mana = 1 R)", "mechanic", 3, "the first mana pool (Resonium)",
  "hook", skill="arcana", mech="core-hook", rep="Resonance Bridge fluid faces: pools expose Liquid Resonance to Create pipes (#382)",
  notes="Lang override renames pool and spreader to Resonance pool and spreader (#32)")
r("mechanic:mana_items_on_body_bar", "Mana requests draw on the body bar", "mechanic", 3, "Resonance Bridge", "keep",
  mech="core-hook", notes="Exile Core ManaItemsBodyBar (#383): a player's mana requests (rods, rings, tools) come off Iron's bar at "
  "100 mana = 1 R before Botania's mana items; the tablet, bands and mirror are cut")
r("mechanic:garden_flower_xp", "Planting, harvesting and first run of garden flowers", "mechanic", 3, "-", "hook",
  skill="farming", mech="core-hook", rep="Resonance Bridge XP adapter: Farming for planting and harvesting, Arcana once on a generating flower's first run (#99)")
r("mechanic:endoflame_pollution", "Endoflame burning adds pollution", "mechanic", 3, "-", "hook", mech="core-hook",
  rep="Exile Core pollution counts Endoflame burns like a furnace (#382)", notes="Endoflame is a finite-world fuel sink")
r("mechanic:generating_flowers", "Generating flowers (five kept)", "mechanic", 3, "petal apothecary", "keep", skill="farming",
  mech="none", notes="Endoflame (fuel), Hydroangeas (water), Munchdew (leaves), Gourmaryllis (food) Act 3; Thermalily (lava) Act 4. Every other one cut")
r("mechanic:mana_bursts", "Mana spreaders and bursts: the one wireless carrier", "mechanic", 3, "mana spreader (Resonium)", "keep",
  mech="none", notes="magic-roots.md Hold: sparks and corporea are cut, spreaders stay")
r("mechanic:mana_pool_infusion", "Mana pool infusion: the one single-item infuser", "mechanic", 3, "mana pool (Resonium)", "keep",
  station=POOL, skill="arcana", mech="none", notes="Receives Ars imbuement and Neo Vitae altar crafting (their auditors' folders)")
r("mechanic:runic_altar_crafting", "Runic altar crafting", "mechanic", "-", "", "cut", rep=APPMOVE, notes="Rune grammar and altar maths cut; runes are apparatus recipes")
r("mechanic:elven_trade", "Alfheim portal and elven trade", "mechanic", "-", "", "cut", rep=APPMOVE,
  notes="Elementium, pixie dust, dragonstone, alfglass, dreamwood, elven quartz on the apparatus with a terrasteel nugget (Act 6)")
r("mechanic:terra_plate", "Terrestrial agglomeration plate", "mechanic", "-", "", "cut", rep=APPMOVE, notes="Terrasteel on the apparatus, 5000 Source (= 500000 mana)")
r("mechanic:sparks", "Mana sparks, augments and pool-to-pool links", "mechanic", "-", "", "cut", rep="Mana spreaders (the one wireless carrier) and Create pipes (pools have a Liquid Resonance face, #384)")
r("mechanic:corporea", "Corporea item network", "mechanic", "-", "", "cut", rep="AE2 (Act 7) and Create logistics (Act 4)", notes="AE2 owns item networks")
r("mechanic:brewing", "Botanical brewing, vials, flasks, incense", "mechanic", "-", "", "cut", rep="exile_core:cauldron (Exile Core owns alchemy, #63)")
r("mechanic:mana_enchanter", "Mana enchanter", "mechanic", "-", "", "cut", mech="config", rep="Apothic Enchanting (one enchanting system)",
  notes="botania-common.toml manaEnchanter = false")
r("mechanic:relics", "Relics and the Dice of Fate", "mechanic", "-", "", "cut", mech="config", rep="Gaia Guardian's other rewards (gaia spirit, materials)",
  notes="botania-common.toml relics = false; Dice of Fate taken out of the hard Gaia reward")
r("mechanic:ender_pickpocket", "Hand of Ender opens other players' ender chests", "mechanic", "-", "", "cut", mech="config",
  rep="Hand of Ender on your own ender chest", notes="enderPickpocket = false")
r("mechanic:gaia_ritual", "Gaia ritual: beacon, eight gaia pylons, terrasteel", "mechanic", 8, "gaia pylons need platinum (Act 8); the beacon a Nether Star (Act 7)",
  "gate", skill="arcana", notes="Summons the Gaia Guardian")
r("mechanic:orechid_ore", "Orechid and Orechid Ignem turn stone into ore", "mechanic", 8, "platinum in the flower recipe", "gate",
  notes="Endless ore waits for Act 8 (rule 7). Emerald ore is back in the flower's list")
r("mechanic:loonium_loot", "Loonium spawns structure mobs carrying that structure's loot", "mechanic", 8, "platinum in the flower recipe",
  "gate", notes="A loot engine: Act 8. Loonium tables and configs kept")
r("mechanic:conjuration", "Conjuration catalyst doubles items in a pool", "mechanic", 7, "a Nether Star in the catalyst", "gate",
  skill="arcana", notes="Infinite source: Act 7. Coal, redstone, quartz and glowstone doubling removed (no endless ore before Act 8)")
r("mechanic:alchemy_catalyst", "Alchemy catalyst transmutes in a pool", "mechanic", 3, "mana pearl, mana pool", "gate", skill="arcana",
  notes="Kept: petite flowers, block deconstruction, flower and froglight cycles, shrubs, vines. Cut: conversions that make a rationed resource")
r("mechanic:garden_of_glass", "Garden of Glass skyblock world type", "mechanic", "-", "", "cut", mech="none",
  rep="the pack's world (act rings around the Foundry, #106)", notes="Not installed; its recipes are conditioned off already")
r("mechanic:lexicon_multiblocks", "Patchouli multiblock templates (alfheim_portal, enchanter, gaia_ritual, gog_island, terra_plate)",
  "mechanic", 3, "-", "keep", mech="none", notes="Lexicon previews, not worldgen; the cut ones show for cut blocks until the Ledger replaces the lexicon")

# ============================================================ configs
r("config:botania-common.manaEnchanter", "Mana enchanter off", "config", 0, "-", "config", mech="config", notes="pack/config/botania-common.toml")
r("config:botania-common.relics", "Relic system off", "config", 0, "-", "config", mech="config", notes="pack/config/botania-common.toml")
r("config:botania-common.enderPickpocket", "No ender chest pickpocketing", "config", 0, "-", "config", mech="config", notes="pack/config/botania-common.toml")

# ============================================================ worldgen and natural blocks
r("biome:botania:add_mystical_flowers", "Mystical flower patches", "mechanic", 0, "found in the wild", "keep", mech="none",
  notes="16 colours; the garden's petal source. Biome list #botania:mystical_flower_spawnlist")
r("biome:botania:add_shimmering_mushrooms", "Shimmering mushrooms underground", "mechanic", 0, "found in caves", "keep", mech="none")
r("*_mystical_flower", "Mystical flowers (16, short and tall)", "block", 0, "found in the wild; floral fertilizer", "keep", skill="farming")
r("*_mystical_petal", "Mystical petals (16)", "item", 0, "a mystical flower broken by hand", "keep", notes="Petals also craft into vanilla dye")
r("*_petal_block", "Petal blocks (16)", "block", 0, "nine petals", "keep", skill="construction")
r("*_buried_petal", "Buried petals (technical)", "block", 0, "-", "hide", notes="Placed by the garden, never an item in play")
r("*_shimmering_mushroom", "Shimmering mushrooms (16)", "block", 0, "caves; a mushroom and dye", "keep")
r("potted_*", "Potted Botania flowers", "block", 3, "the flower in a flower pot", "keep", mech="none", notes="Follows its flower; cut flowers' pots never form")
r("potted_*_mystical_flower", "Potted mystical flowers", "block", 0, "a mystical flower in a pot", "keep", mech="none")
r("potted_*_shimmering_mushroom", "Potted shimmering mushrooms", "block", 0, "a shimmering mushroom in a pot", "keep", mech="none")
r("*_glimmering_flower", "Glimmering flowers (16)", "block", 1, "a luminant (glow ink, Act 1) on a mystical flower", "keep")
r("potted_*_glimmering_flower", "Potted glimmering flowers", "block", 1, "a glimmering flower in a pot", "keep", mech="none")
r("*_floating_flower", "Floating flowers (16)", "block", 3, "glimmering flower, dirt, pasture seeds (Act 3)", "keep", skill="construction")
r("floral_fertilizer", "Floral Fertilizer", "item", 0, "bone meal and dyes", "keep", skill="farming")
r("living_root", "Living Root", "item", 3, "-", "hide", notes="Garden of Glass drop; no recipe or loot outside it")
r("living_roots", "Living Roots", "block", 3, "-", "hide", notes="Garden of Glass block")
r("pebble", "Pebble", "item", 0, "-", "hide", notes="Garden of Glass item; no recipe")

# ============================================================ stone and wood sets
r("*livingrock*", "Livingrock and its building set", "block", 3, "Pure Daisy on stone", "keep", skill="construction")
r("*livingwood*", "Livingwood and its building set", "block", 3, "Pure Daisy on a log", "keep", skill="construction")
r("glimmering_*livingwood*", "Glimmering livingwood", "block", 3, "livingwood (Act 3) and a luminant", "keep", skill="construction")
r("*dreamwood*", "Dreamwood and its building set", "block", 6, "livingwood logs on the apparatus with a terrasteel nugget", "keep", skill="construction")
r("*shimmerwood*", "Shimmerwood planks set", "block", 6, "dreamwood planks and bifrost", "keep", skill="construction")
r("*shimmerrock*", "Shimmerrock set", "block", 6, "livingrock and bifrost", "keep", skill="construction")
for stone in ["cataclasite", "fuchsite", "gneiss", "lunite", "mycelite", "talc", "rosy_talc", "solite"]:
    r(f"*{stone}*", f"Metamorphic {stone.replace('_', ' ')} set", "block", 4, "Marimorphosis turns stone into it (earth and fire runes, Act 4)", "keep",
      skill="construction", notes="Chipped is the decor-variant mod; these are a stone of their own, made by a flower")
r("*_pavement*", "Livingrock pavement (6 colours)", "block", 3, "livingrock, cobblestone, gravel, dye", "keep", skill="construction")
r("azulejo_*", "Azulejo tiles (16)", "block", 4, "blue dye and a quartz block (Act 4)", "keep", skill="construction")
for q, act, gate in [("mana", 4, "quartz in a mana pool"), ("blaze", 4, "quartz and blaze powder"), ("lavender", 4, "quartz and a pink flower"),
                     ("red", 4, "quartz and redstone"), ("sunny", 4, "quartz and a sunflower"), ("smokey", 4, "quartz and coal"),
                     ("elven", 6, "quartz on the apparatus with a terrasteel nugget")]:
    r(f"*{q}_quartz*", f"{q.capitalize()} quartz and its blocks", "block", act, gate, "keep", skill="construction")
r("managlass", "Managlass", "block", 3, "glass in a mana pool", "keep", station=POOL)
r("managlass_pane", "Managlass Pane", "block", 3, "managlass", "keep")
r("alfglass", "Alfglass", "block", 6, "managlass on the apparatus with a terrasteel nugget", "recipe", station=APP, skill="arcana")
r("alfglass_pane", "Alfglass Pane", "block", 6, "alfglass", "keep")
r("bifrost", "Bifrost block", "block", 6, "alfglass and pixie dust", "recipe", notes="Was rod of the Bifrost + alfglass; the rod is cut")
r("bifrost_pane", "Bifrost Pane", "block", 6, "bifrost", "keep")
r("bifrost_bridge", "Bifrost Bridge (temporary)", "block", 6, "-", "hide", notes="Made only by the cut rod of the Bifrost")
r("starfield_creator", "Starfield Creator", "block", 6, "elementium, pixie dust, obsidian", "keep", skill="construction")
r("tiny_planet", "Tiny Planet", "item", 3, "livingrock, stone, mana pearl", "keep")
r("tiny_planet_block", "Tiny Planet block", "block", 3, "a tiny planet", "keep")
r("abstruse_platform", "Abstruse Platform", "block", 3, "framed livingwood and a mana pearl", "keep", skill="construction")
r("spectral_platform", "Spectral Platform", "block", 6, "framed dreamwood and pixie dust", "keep", skill="construction")
r("spectral_rail", "Spectral Rail", "block", 6, "a rail and a spectral platform", "keep")
r("water_bowl", "Bowl of Water", "item", 0, "a bowl dipped in water", "keep", mech="none")
r("infrangible_platform", "Infrangible Platform", "block", 3, "-", "hide", notes="Creative only")
r("fake_air", "Fake air (technical)", "block", 0, "-", "hide", notes="Technical")
r("mana_flame", "Mana Flash (technical light)", "block", 0, "-", "hide", notes="Technical")
r("solid_vine", "Solid vine (technical)", "block", 0, "-", "hide", notes="Technical")
r("cellular_block", "Cellular Block", "block", 0, "-", "hide", notes="Only the cut Dandelifeon makes it")
r("*corporea*", "Corporea network and corporea building blocks", "block", "-", "", "cut",
  rep="AE2 (Act 7) and Create logistics (Act 4); livingrock bricks for the look", notes="AE2 owns item networks (magic-roots.md Hold). The decor needs a corporea spark")

# ============================================================ the garden: apothecary, daisy, pools, spreaders
r("petal_apothecary", "Petal Apothecary", "block", 3, "cobblestone, petals, Resonium (Act 3)", "recipe", station="exile:arcana_bench",
  skill="arcana", notes="Grows garden flowers from petals; making flowers in it trains Arcana")
r("*_petal_apothecary", "Petal apothecary stone variants", "block", 3, "its stone, petals, Resonium", "recipe", skill="arcana",
  notes="Metamorphic variants wait for their stone (Act 4)")
# #2512: ids this glob places whose materials open later (act_audit.py --globs)
r('botania:blackstone_petal_apothecary', 'Blackstone Petal Apothecary', 'block', 4, 'its stone, petals, Resonium', 'recipe', skill='arcana', level='22', mech='datapack', notes='Split from botania:*_petal_apothecary: its materials open at Act 4 (#2512)')
r('botania:nether_brick_petal_apothecary', 'Nether Brick Petal Apothecary', 'block', 4, 'its stone, petals, Resonium', 'recipe', skill='arcana', level='22', mech='datapack', notes='Split from botania:*_petal_apothecary: its materials open at Act 4 (#2512)')
r('botania:red_nether_brick_petal_apothecary', 'Red Nether Brick Petal Apothecary', 'block', 4, 'its stone, petals, Resonium', 'recipe', skill='arcana', level='22', mech='datapack', notes='Split from botania:*_petal_apothecary: its materials open at Act 4 (#2512)')
for stone in ["cataclasite", "fuchsite", "gneiss", "lunite", "mycelite", "rosy_talc", "solite", "talc"]:
    r(f"{stone}_petal_apothecary", f"{stone.replace('_', ' ').capitalize()} petal apothecary", "block", 4, f"{stone.replace('_', ' ')} (Act 4), petals, Resonium",
      "recipe", skill="arcana")
r("pure_daisy", "Pure Daisy", "block", 3, "four white petals in the apothecary", "keep", station=APO, skill="farming",
  notes="Livingrock, livingwood; also End stone to pure ender essence. Floating and potted forms follow")
r("*pure_daisy*", "Pure Daisy (floating, potted)", "block", 3, "the Pure Daisy", "keep")
r("*_mana_pool", "Mana pools and dyed pools", "block", 3, "livingrock and Resonium (Act 3)", "recipe", station="exile:arcana_bench",
  skill="arcana", notes="The first piece that holds charge takes Resonium (rule 2); dyed pools are a pool and a petal")
r("mana_pool", "Mana Pool", "block", 3, "livingrock and Resonium (Act 3)", "recipe", station="exile:arcana_bench", skill="arcana",
  notes="The one single-item infuser (magic-roots.md Shape)")
r("*diluted_mana_pool", "Diluted Mana Pool", "block", 3, "livingrock slabs and Resonium", "recipe", skill="arcana")
r("*fabulous_mana_pool", "Fabulous Mana Pool", "block", 6, "shimmerrock or bifrost (Act 6)", "keep", skill="arcana", notes="Same pool, rainbow look")
r("*creative_mana_pool", "Creative mana pools", "block", 0, "-", "hide", notes="Creative only")
r("mana_pool_minecart", "Minecart with Mana Pool", "item", 3, "a mana pool and a minecart", "keep")
r("mana_pump", "Mana Pump", "block", 4, "livingrock, manasteel", "keep", notes="Fills and empties a pool minecart")
r("*mana_spreader", "Mana spreaders (and wool-covered ones)", "block", 3, "livingwood, copper, petal, Resonium (Act 3)", "recipe",
  station="exile:arcana_bench", skill="arcana", notes="The one wireless Resonance carrier")
r("*pulse_mana_spreader", "Pulse Mana Spreader", "block", 3, "a mana spreader and redstone", "keep", skill="arcana")
r("*elven_mana_spreader", "Elven Mana Spreader", "block", 6, "dreamwood and elementium", "keep", skill="arcana",
  notes="verb: the mana spreader's Act 6 grade: more mana a burst, faster and farther; Ian, 2026-12-01, by card: spreader tiers stay")
r("*gaia_mana_spreader", "Gaia Mana Spreader", "block", 8, "an elven spreader, dragonstone, gaia spirit", "keep", skill="arcana",
  notes="verb: the mana spreader's Act 8 grade, past the Gaia Guardian; Ian, 2026-12-01, by card: spreader tiers stay")
r("spreader_turntable", "Spreader Turntable", "block", 3, "livingwood and a sticky piston", "keep")
r("mana_detector", "Mana Detector", "block", 3, "livingrock, redstone, target", "keep")
r("mana_void", "Mana Void", "block", 4, "livingrock and obsidian (Act 4)", "keep")
r("mana_splitter", "Mana Splitter", "block", 4, "livingrock and manasteel", "keep")
r("mana_prism", "Mana Prism", "block", 6, "glass, prismarine, spectral platform", "keep")
r("hovering_hourglass", "Hovering Hourglass", "block", 4, "gold, managlass, manasteel", "keep")
r("animated_torch", "Animated Torch", "block", 3, "mana powder and a redstone torch", "keep")
r("ender_overseer", "Ender Overseer", "block", 4, "ender eyes, obsidian, redstone", "keep")
r("alchemy_catalyst", "Alchemy Catalyst", "block", 3, "livingrock, gold, mana pearl, cauldron", "recipe", skill="arcana",
  notes="Brewing stand (cut in the pack) swapped for a cauldron")
r("conjuration_catalyst", "Conjuration Catalyst", "block", 7, "alchemy catalyst, elementium, pixie dust, a Nether Star (Act 7)", "recipe",
  skill="arcana", notes="Item doubling is an infinite source (rule 7)")
r("mana_fluxfield", "Mana Fluxfield", "block", "-", "", "cut", rep="Crafts and Additions generators (Act 3) and Create rotation",
  notes="Resonance to FE would be a second power system; Resonance converts to other forms only through the Bridge (#382)")
r("manatide_bellows", "Manatide Bellows", "block", "-", "", "cut", rep="Mana spreaders (transfer) and the fuel table (furnaces)", notes="Faster numbers only")
r("mana_enchanter", "Mana Enchanter", "block", "-", "", "cut", mech="config", rep="Apothic Enchanting", notes="manaEnchanter = false")
r("runic_altar", "Runic Altar", "block", "-", "", "cut", rep=APPMOVE, notes="Runes are apparatus recipes, reagent livingrock")
r("terrestrial_agglomeration_plate", "Terrestrial Agglomeration Plate", "block", "-", "", "cut", rep=APPMOVE)
r("elven_gateway_core", "Elven Gateway Core", "block", "-", "", "cut", rep=APPMOVE, notes="No Alfheim portal")
r("natura_pylon", "Natura Pylon", "block", "-", "", "cut", rep=APPMOVE, notes="Only the Alfheim portal used it")
r("mana_pylon", "Mana Pylon", "block", 6, "gold, manasteel, mana diamond (Act 6)", "keep", notes="Kept as the gaia pylon's core")
r("gaia_pylon", "Gaia Pylon", "block", 8, "mana pylon, elementium, pixie dust, gold (platinum left: catalysts only, C10d, #404)", "recipe",
  skill="arcana", notes="Eight make the Gaia ritual")
r("botanical_brewery", "Botanical Brewery", "block", "-", "", "cut", rep="exile_core:cauldron (#63)", notes="Exile Core owns alchemy")
r("incense_plate", "Incense Plate", "block", "-", "", "cut", rep="exile_core:cauldron (#63)", notes="Burns brews")
r("crafty_crate", "Crafty Crate", "block", "-", "", "cut", rep="create:mechanical_crafter", notes="Autocrafting is Create's and AE2's")
r("open_crate", "Open Crate", "block", "-", "", "cut", rep="Create chutes and funnels")
r("force_relay", "Force Relay", "block", "-", "", "cut", rep="Create contraptions (mechanical piston)")
r("*luminizer*", "Luminizers (light-beam transport)", "block", "-", "", "cut", rep="Vehicles family travel; flight waits for Act 9",
  notes="Riding a light beam is flight")
r("red_string", "Red String", "item", "-", "", "cut", rep="Create logistics and AE2 interfaces")
r("red_stringed_*", "Red-stringed blocks", "block", "-", "", "cut", rep="Create logistics and AE2 interfaces", notes="Remote proxies are item networking")
r("livingwood_avatar", "Livingwood Avatar", "block", "-", "", "cut", rep="Ars Nouveau glyphs (rods are cut)", notes="Only held rods")
r("fel_pumpkin", "Fel Pumpkin", "block", "-", "", "cut", rep="Nether blazes (Act 4)", notes="An overworld blaze source before the Nether")
r("cocoon_of_caprice", "Cocoon of Caprice", "block", "-", "", "cut", rep="Breeding (husbandry, Farming)", notes="Free mobs from string: a mob farm in a box")
r("teru_teru_bozu", "Teru Teru Bozu", "block", 3, "manaweave cloth, sunflower", "keep", notes="Clears rain; Serene Seasons still sets the season")
r("cacophonium_block", "Cacophonium Block", "block", 3, "a cacophonium on a note block", "keep")
r("eye_of_the_ancients", "Eye of the Ancients", "block", 4, "manasteel, livingrock, ender eye", "keep", notes="Counts animals nearby: a husbandry readout")
r("tiny_potato", "Tiny Potato", "block", 1, "a potato and a stoneling's heart of diamond (Act 1), or a potato in a mana pool (Act 3)", "keep",
  station="exile:workbench", notes="The pack's one tiny potato (#1403, rule 1): Quark's is merged into it, and Quark's heart recipe "
  "(quark:oddities/crafting/tiny_potato_heart) makes this one, so it is first reached at Act 1")
r("gaia_head", "Gaia Head", "block", 8, "Gaia Guardian drop", "keep")
r("gaiahead", "Gaia head (legacy id)", "block", 8, "-", "hide", notes="Name-only legacy id in the lang file")
r("gaia_wall_head", "Gaia Head (wall)", "block", 8, "Gaia Guardian drop", "keep", mech="none")
r("manastorm_charge", "Manastorm Charge", "block", 8, "TNT, livingwood, gaia spirit", "keep", notes="A large mana explosion")
r("blaze_mesh", "Blazing Mesh", "block", 4, "nine blaze rods", "keep", notes="Pure Daisy makes obsidian from it; 24000-tick fuel in Botania's data map (fuel-table owner to confirm)")
for g in ["dry", "golden", "vivid", "scorched", "infused", "mutated"]:
    r(f"{g}_grass", f"{g.capitalize()} grass", "block", 3, f"{g} pasture seeds on grass", "keep", skill="farming")

# ============================================================ special flowers (each glob covers petite, floating, potted)
FLOWERS = [
    # generating: five kept
    ("endoflame", "Endoflame", 3, "keep", "brown, red, light gray petals", "", "Burns fuel from the one fuel table; pollution hook"),
    ("hydroangeas", "Hydroangeas", 3, "keep", "blue and cyan petals", "", "Drinks water source blocks: a finite-world sink"),
    ("munchdew", "Munchdew", 3, "recipe", "lime, red, green petals and Resonium (was a gluttony rune)", "", "Eats leaves"),
    ("gourmaryllis", "Gourmaryllis", 3, "recipe", "light gray, yellow, red petals and Resonium (was fire and summer runes)", "", "Eats food"),
    ("thermalily", "Thermalily", 4, "keep", "earth and fire runes (Act 4)", "", "Drinks lava (lava is finite)"),
    # functional: kept, each with a job of its own
    ("hopperhock", "Hopperhock", 3, "recipe", "gray petals, redstone root, Resonium (was an air rune)", "", "Collects items into inventories (rule 9)"),
    ("rannuncarpus", "Rannuncarpus", 3, "recipe", "orange and yellow petals, redstone root, Resonium (was an earth rune)", "", "Places items as blocks over an area (rule 9)"),
    ("agricarnation", "Agricarnation", 4, "keep", "spring rune (Act 4)", "", "Grows crops; replaces Ars' Whirlisprig. Should respect Serene Seasons and soil"),
    ("jaded_amaranthus", "Jaded Amaranthus", 4, "keep", "spring rune (Act 4)", "", "Grows mystical flowers: the garden's own petal supply"),
    ("clayconia", "Clayconia", 4, "keep", "earth rune (Act 4)", "", "Sand to clay"),
    ("marimorphosis", "Marimorphosis", 4, "keep", "earth and fire runes (Act 4)", "", "Makes the eight metamorphic stones"),
    ("bergamute", "Bergamute", 3, "keep", "orange and green petals, redstone root", "", "Mutes sound near it"),
    ("manastar", "Manastar", 3, "keep", "light blue, green, red, cyan petals", "", "Shows whether nearby pools gain or lose mana"),
    ("jiyuulia", "Jiyuulia", 4, "keep", "water and air runes (Act 4)", "", "Pushes hostile mobs away: a safe garden"),
    ("orechid", "Orechid", 8, "recipe", "pride and greed runes, pixie dust, platinum (Act 8)", "", "Stone to vanilla ore: endless ore at Act 8 (rule 7)"),
    ("orechid_ignem", "Orechid Ignem", 8, "recipe", "pride and greed runes, pixie dust, platinum (Act 8)", "", "Netherrack to Nether ore"),
    ("loonium", "Loonium", 8, "recipe", "sloth, gluttony, envy runes, pixie dust, platinum (Act 8)", "", "A loot engine (rule 7)"),
]
for key, name, act, ch, gate, _r, note in FLOWERS:
    r(f"*{key}*", f"{name} (with petite, floating, potted)", "block", act, gate, ch, station=APO, skill="farming", notes=note)
CUT_FLOWERS = [
    ("entropinnyum", "Entropinnyum", "generating flower: TNT"), ("kekimurus", "Kekimurus", "generating flower: cake"),
    ("narslimmus", "Narslimmus", "generating flower: slimes"), ("rafflowsia", "Rafflowsia", "generating flower: other flowers"),
    ("rosa_arcana", "Rosa Arcana", "generating flower: XP (no vanilla XP in the pack)"), ("shulk_me_not", "Shulk Me Not", "generating flower: shulkers"),
    ("spectrolus", "Spectrolus", "generating flower: wool"), ("dandelifeon", "Dandelifeon", "generating flower: an endgame engine"),
]
for key, name, why in CUT_FLOWERS:
    cut(f"*{key}*", f"{name} (with floating, potted)", "block", "The five kept generating flowers (Endoflame, Hydroangeas, Munchdew, Gourmaryllis, Thermalily)",
        notes=f"{why}; magic-roots.md Draw keeps five")
CUT_FUNC = [
    ("bellethorne", "Bellethorne", "Iron's Spells and Tinkers weapons", "A mob grinder before Act 7 (rule 5)"),
    ("dreadthorne", "Dreadthorne", "Hand butchery (husbandry)", "Animal grinder"),
    ("bubbell", "Bubbell", "Iron's and Ars' water-breathing spells", "Gimmick"),
    ("daffomill", "Daffomill", "Create encased fan", "A machine moves items"),
    ("exoflame", "Exoflame", "The fuel table and the heat ladder", "Free furnace heat from mana"),
    ("fallen_kanade", "Fallen Kanade", "Iron's holy school (healing)", "Regeneration is a number"),
    ("heisei_dream", "Heisei Dream", "Iron's Spells", "Mobs fight each other: gimmick"),
    ("hyacidus", "Hyacidus", "Iron's Spells", "Poisons mobs: gimmick"),
    ("labellia", "Labellia", "Name tags by hand", "Gimmick"),
    ("medumone", "Medumone", "Iron's ice school (slowing)", "Gimmick"),
    ("pollidisiac", "Pollidisiac", "Breeding by hand (husbandry, Farming)", "Automatic breeding bypasses husbandry"),
    ("solegnolia", "Solegnolia", "Nothing needed: Botania's magnets are cut", "Only blocks Botania's magnets"),
    ("spectranthemum", "Spectranthemum", "Create logistics", "Item teleport is item networking"),
    ("tangleberrie", "Tangleberrie", "Leads and pens", "Gimmick"),
    ("tigerseye", "Tigerseye", "Jiyuulia (repels all hostiles)", "A creeper-only Jiyuulia"),
    ("vinculotus", "Vinculotus", "Jiyuulia", "Enderman-only gimmick"),
]
for key, name, rep, why in CUT_FUNC:
    cut(f"*{key}*", f"{name} (with petite, floating, potted)", "block", rep, notes=why)
r("*_motif", "Daybloom, Nightshade and Hydroangeas motifs (decor)", "block", 3, "petals in the apothecary", "keep", station=APO, skill="farming",
  notes="Decorative flowers with no function")

# ============================================================ materials
r("mana_powder", "Mana Powder", "item", 3, "dye or a mana dust source in a pool", "keep", station=POOL)
r("mana_string", "Mana String", "item", 3, "string in a pool", "keep", station=POOL)
r("mana_pearl", "Mana Pearl", "item", 3, "an ender pearl in a pool", "keep", station=POOL)
r("mana_quartz", "Mana Quartz", "item", 4, "Nether quartz in a pool", "keep", station=POOL)
r("manasteel_ingot", "Manasteel Ingot", "item", 4, "steel (Act 4) in a mana pool", "recipe", station=POOL, skill="arcana",
  notes="Was iron; steel puts it at Act 4. Metal kept as a material (rule 5). Exile Tinkers material exile_tinkers:manasteel, trait Manaborne: wear paid from carried mana (#766)")
r("manasteel_nugget", "Manasteel Nugget", "item", 4, "manasteel", "keep")
r("manasteel_block", "Block of Manasteel", "block", 4, "a steel block in a pool, or nine ingots", "recipe", station=POOL)
r("mana_diamond", "Mana Diamond", "item", 6, "a diamond (Act 6) in a pool", "keep", station=POOL)
r("mana_diamond_block", "Block of Mana Diamond", "block", 6, "a diamond block in a pool", "keep", station=POOL)
r("terrasteel_ingot", "Terrasteel Ingot", "item", 6, "manasteel, mana pearl, mana diamond on the apparatus (5000 Source)", "recipe", station=APP, skill="arcana",
  notes="Exile Tinkers material exile_tinkers:terrasteel, trait Terra Beam: a full swing sends the Terra Blade's beam (#766)")
r("terrasteel_nugget", "Terrasteel Nugget", "item", 6, "terrasteel", "keep")
r("terrasteel_block", "Block of Terrasteel", "block", 6, "nine ingots", "keep")
r("elementium_ingot", "Elementium Ingot", "item", 6, "two manasteel and a terrasteel nugget on the apparatus", "recipe", station=APP, skill="arcana",
  notes="Exile Tinkers material exile_tinkers:elementium, trait Pixie Kin: held, raises Botania's pixie chance (#766)")
r("elementium_nugget", "Elementium Nugget", "item", 6, "elementium", "keep")
r("elementium_block", "Block of Elementium", "block", 6, "nine ingots", "keep")
r("pixie_dust", "Pixie Dust", "item", 6, "a mana pearl and a terrasteel nugget on the apparatus", "recipe", station=APP, skill="arcana")
r("dragonstone", "Dragonstone", "item", 6, "a mana diamond and a terrasteel nugget on the apparatus", "recipe", station=APP, skill="arcana")
r("dragonstone_block", "Block of Dragonstone", "block", 6, "nine dragonstone", "keep")
r("gaia_spirit", "Gaia Spirit", "item", 8, "Gaia Guardian drop", "keep")
r("gaia_ingot", "Gaia Spirit Ingot", "item", 8, "terrasteel and gaia spirits", "keep")
r("redstone_root", "Redstone Root", "item", 1, "redstone and a fern or grass", "keep")
r("pure_ender_essence", "Pure Ender Essence", "item", 8, "Pure Daisy on End stone, caught in an alfglass flask", "keep")
r("diluted_ender_essence", "Diluted Ender Essence", "item", 8, "ender essence outside the End", "keep", notes="Its Soulscribe source is cut")
r("alfglass_flask", "Alfglass Flask", "item", 6, "alfglass", "keep", notes="Kept to catch ender essence clouds; its brews are cut")
r("black_lotus", "Black Lotus", "item", 0, "chest loot", "keep", notes="Dissolves into a pool: stored mana, used from Act 3")
r("blacker_lotus", "Blacker Lotus", "item", 8, "Gaia Guardian (hard)", "keep")
r("rune_of_*", "Runes", "item", 4, "the enchanting apparatus, reagent livingrock (Act 4)", "recipe", station=APP, skill="arcana",
  notes="Fire needs Nether brick; catalysts dropped")
for sin in ["envy", "gluttony", "greed", "lust", "pride", "sloth", "wrath"]:
    r(f"rune_of_{sin}", f"Rune of {sin.capitalize()}", "item", 6, "two mana diamonds and mana quartz on the apparatus (Act 6)", "recipe",
      station=APP, skill="arcana")

# ============================================================ tools that stay
r("lexica_botania", "Lexica Botania", "item", 0, "a book and a sapling", "hook", mech="core-hook", rep="The Ledger (#45)",
  notes="Guide books stay until the Ledger holds them (rule 11)")
cut("lexica_botania_elven", "Elven Lexica Botania", "item", "lexica_botania", notes="Made only by the elven trade")
r("wand_of_the_forest*", "Wand of the Forest", "item", 3, "livingwood twigs and petals", "keep", skill="arcana", notes="Binds flowers and spreaders")
r("wand_of_the_elven_forest*", "Wand of the Elven Forest", "item", 6, "dreamwood twigs and petals", "keep")
r("floral_obedience_stick", "Floral Obedience Stick", "item", 4, "manasteel and twigs", "keep",
  notes="verb: used: binds flowers to the nearest spreader or pool (code); Rebinds flowers in bulk")
r("flower_pouch", "Flower Pouch", "item", 3, "wool and petals", "keep")
r("petal_pouch", "Petal Pouch", "item", 3, "a flower pouch and mana powder", "keep")
r("pasture_seeds", "Pasture Seeds", "item", 3, "grass in a pool", "keep", station=POOL, skill="farming")
r("*_pasture_seeds", "Grass seed variants", "item", 3, "pasture seeds and a catalyst item", "keep", skill="farming")
r("boreal_seeds", "Boreal Seeds", "item", 3, "a dead bush in a pool", "keep", station=POOL)
r("infestation_spores", "Infestation Spores", "item", 3, "a mushroom in a pool", "keep", station=POOL,
  notes="verb: sown: turns the dirt or grass it is used on, and the patch around it, to mycelium (GrassSeedsItem)")
r("mana_in_a_bottle*", "Mana in a Bottle", "item", 3, "a glass bottle in a pool", "keep", station=POOL, notes="A random-effect drink")
r("biscuit_of_totality", "Biscuit of Totality", "item", 3, "a cookie in a pool", "keep", station=POOL)
r("phantom_ink", "Phantom Ink", "item", 3, "a mana pearl and dye", "keep", notes="verb: applied: hides a block's face (code)")
r("cosmetic_*", "Cosmetic overrides (31)", "item", 3, "petals and mana string", "keep", notes="Looks only, attach to accessories")
r("manaseer_monocle", "Manaseer Monocle", "item", 4, "managlass, manasteel, gold", "keep", notes="Shows mana in blocks")
r("the_spectator", "The Spectator", "item", 4, "iron, an ender eye, amethyst (was emerald)", "recipe", notes="Finds items in nearby containers; paced: material-acts-2")
r("trinket_case*", "Trinket Case", "item", 4, "manasteel, a chest, gold", "keep", notes="Opens the trinket slots")
r("ring_of_correction", "Ring of Correction", "item", 4, "manasteel and clay", "keep", notes="Swaps to the right tool")
r("cirrus_amulet", "Cirrus Amulet", "item", 4, "manasteel, air and autumn runes", "keep", skill="agility", notes="Double jump")
r("benevolent_goddess_charm", "Benevolent Goddess' Charm", "item", 6, "water and spring runes, mana diamond", "keep", notes="Explosions near you spare blocks")
r("third_eye", "Third Eye", "item", 6, "mana diamond, ender eye, earth rune", "keep", notes="Outlines mobs around you")
r("hand_of_ender", "Hand of Ender", "item", 4, "an ender chest and a mana pearl", "keep", notes="Opens your ender chest anywhere; pickpocket off")
r("worldshapers_sextant", "Worldshaper's Sextant", "item", 4, "manasteel and twigs", "keep", skill="construction", notes="Draws circles to build by")
r("slime_in_a_bottle*", "Slime in a Bottle", "item", 6, "elementium, alfglass, slime ball", "keep", notes="Slime chunk detector")
r("extrapolated_bucket", "Extrapolated Bucket", "item", 8, "elementium and ender essence", "keep", notes="Unverified: the jar has no description; in #c:buckets/extrapolating; paced: material-acts-2")
r("cacophonium", "Cacophonium", "item", 3, "copper and a note block", "keep")
r("mana_lens", "Mana Lens", "item", 4, "manasteel and glass", "keep", notes="Lenses shape the carrier's bursts")
for k, nm, a, g in [("velocity", "Velocity", 4, "air rune"), ("potency", "Potency", 4, "fire rune"), ("resistance", "Resistance", 4, "earth rune"),
                    ("efficiency", "Efficiency", 4, "water rune"), ("bounce", "Bounce", 4, "summer rune"), ("gravity", "Gravity", 4, "winter rune"),
                    ("magnetizing", "Magnetizing", 4, "iron and gold"), ("phantom", "Phantom", 4, "abstruse platform"),
                    ("redirective", "Redirective", 6, "elementium"), ("warp", "Warp", 6, "pixie dust"), ("tripwire", "Tripwire", 6, "elementium"),
                    ("flare", "Flare", 6, "alfglass and elementium")]:
    r(f"{k}_lens", f"Lens: {nm}", "item", a, f"a mana lens and {g}", "keep", notes="Changes how a burst carries")
for k, nm, why in [("bore", "Bore", "Create drills mine"), ("weight", "Weight", "Create and gravity"), ("damaging", "Damaging", "Iron's Spells"),
                   ("entropic", "Entropic", "TNT"), ("kindle", "Kindle", "flint and steel"), ("flash", "Flash", "lamps"),
                   ("force", "Force", "Create contraptions"), ("influence", "Influence", "Create encased fan"),
                   ("messenger", "Messenger", "signs and books"), ("paintslinger", "Paintslinger", "dyeing by hand"),
                   ("celebratory", "Celebratory", "fireworks")]:
    cut(f"{k}_lens", f"Lens: {nm}", "item", why, notes="A lens that makes the carrier a tool (magic-roots.md: one job per verb)")
r("storm_lens", "Lens: Storm", "item", 8, "-", "hide", notes="No recipe; used by the manastorm")
r("composite_lens", "Composite lens (two glued lenses)", "item", 6, "two lenses and a slime ball or honey bottle (#botania:lens_glue)", "keep", mech="none")
cut("lens_clip", "Lens Clip", "item", TGEAR, notes="Only ever fitted to the cut Mana Blaster (ManaBlasterClipRecipe); lenses are glued with slime or honey, not this (#1403)")
r("livingwood_twig", "Livingwood Twig", "item", 3, "livingwood", "keep")
r("dreamwood_twig", "Dreamwood Twig", "item", 6, "dreamwood", "keep")
r("flugel_tiara", "Flügel Tiara", "item", 9, "gaia spirits, prometheum (Act 9), feathers, pure ender essence", "recipe", skill="agility",
  notes="Flight waits for Act 9 (rule 6)")
r("the_pinkinator", "The Pinkinator", "item", 8, "hard Gaia drop", "keep", notes="Turns a Wither pink")
r("scathed_music_disc_*", "Gaia music discs", "item", 8, "Gaia Guardian drop", "keep")
r("botania_banner_pattern", "Botania banner pattern", "item", 6, "paper, lexicon, tiny potato, terrasteel", "keep")
r("materials_banner_pattern", "Materials banner pattern", "item", 3, "paper, fish, mystical flower, sapling", "keep")
r("tools_banner_pattern", "Tools banner pattern", "item", 4, "paper and manasteel (was a manasteel tool)", "recipe")
cut("spark_augments_banner_pattern", "Spark augments banner pattern", "item", "Other Botania banner patterns", notes="Needs a cut spark augment")

# ============================================================ cuts: mana-holding stand-ins (the body bar pays, #383)
for k, nm, a, g in [("mana_tablet", "Mana Tablet", 3, "livingrock and a mana gem"), ("band_of_mana", "Band of Mana", 4, "manasteel and a mana tablet"),
                    ("greater_band_of_mana", "Greater Band of Mana", 6, "terrasteel and a band of mana"),
                    ("mana_mirror", "Mana Mirror", 6, "terrasteel, a mana tablet, livingrock")]:
    cut(k, nm, "item", "the body's one bar (Exile Core ManaItemsBodyBar, #383)", notes="A second Resonance store in the pack (#383)")

# ============================================================ cuts: gear (rule 5)
for metal in ["manasteel", "elementium"]:
    for p in ["axe", "hoe", "pickaxe", "shovel", "sword", "shears", "helmet", "chestplate", "leggings", "boots"]:
        cut(f"{metal}_{p}", f"{metal.capitalize()} {p}", "item", TGEAR, notes="Gear is Tinkers (rule 5)")
for p in ["helmet", "chestplate", "leggings", "boots"]:
    cut(f"terrasteel_{p}", f"Terrasteel {p}", "item", TGEAR, notes="Gear is Tinkers")
cut("santaweave_*", "Santaweave robes (holiday names)", "item", TGEAR, notes="Gear is Tinkers")
cut("manaweave_*", "Manaweave robes (and holiday)", "item", TGEAR, notes="Gear is Tinkers")
r("manaweave_cloth", "Manaweave Cloth", "item", 3, "mana string", "keep", station="exile:loom", skill="tailoring")
for k, nm in [("terra_blade", "Terra Blade"), ("terra_shatterer*", "Terra Shatterer"), ("terra_truncator*", "Terra Truncator"),
              ("livingwood_bow*", "Livingwood Bow"), ("crystal_bow*", "Crystal Bow"), ("thorn_chakram", "Thorn Chakram"),
              ("flare_chakram", "Flare Chakram"), ("starcaller", "Starcaller"), ("thundercaller", "Thundercaller"),
              ("mana_blaster*", "Mana Blaster"), ("vitreous_pickaxe", "Vitreous Pickaxe"), ("soulscribe", "Soulscribe"),
              ("livingwood_slingshot", "Livingwood Slingshot"), ("will_of_*", "Ancient wills (terrasteel helm)")]:
    cut(k, nm, "item", TGEAR, notes="Gear is Tinkers (rule 5)")
cut("vine_ball", "Vine Ball", "item", "Vines", notes="Ammunition for the cut slingshot and the cut viruses")
cut("stone_of_temperance*", "Stone of Temperance", "item", "Nothing needed: terrasteel tools are cut", notes="Limits the cut terra tools")

# ============================================================ cuts: rods (their verbs are Ars glyphs)
cut("rod_of_the_*", "Rods (14)", "item", "Ars Nouveau glyphs (utility) and Iron's Spells (combat)", notes="magic-roots.md Cast")

# ============================================================ cuts: sparks, corporea, brewing
cut("mana_spark", "Mana Spark", "item", "Mana spreaders", notes="Sparks duplicate the carrier")
cut("spark_augment_*", "Spark augments", "item", "Mana spreaders")
cut("spark_tinkerer", "Spark Tinkerer", "block", "Mana spreaders")
cut("*corporea*", "Corporea sparks and blocks", "item", "AE2 (Act 7) and Create logistics (Act 4)", notes="AE2 owns item networks")
cut("brew_vial*", "Brew vials", "item", "exile_core:cauldron draughts (#63)")
cut("brew_flask*", "Brew flasks", "item", "exile_core:cauldron draughts (#63)")
cut("managlass_vial", "Managlass Vial", "item", "exile_core:cauldron (#63)", notes="A brew container only")
cut("incense_stick", "Incense Stick", "item", "exile_core:cauldron (#63)")
cut("tainted_blood_pendant", "Tainted Blood Pendant", "item", "exile_core:cauldron draughts (#63)", notes="Holds a brew")

# ============================================================ cuts: accessories (numbers, or another mod's verb)
for k, nm, rep, why in [
        ("band_of_aura", "Band of Aura", "Iron's mana regeneration from Core stats", "Mana regen is a number"),
        ("greater_band_of_aura", "Greater Band of Aura", "Iron's mana regeneration from Core stats", "Number"),
        ("ring_of_magnetization*", "Ring of Magnetization", "Neo Vitae's Sigil of Magnetism (held toggle)", "Another mod owns the verb"),
        ("greater_ring_of_magnetization*", "Greater Ring of Magnetization", "Neo Vitae's Sigil of Magnetism", "Number"),
        ("ring_of_far_reach", "Ring of Far Reach", "Tinkers reach modifiers (gear)", "Number"),
        ("ring_of_chordata", "Ring of Chordata", "Agility and swimming", "Number"),
        ("ring_of_the_mantle", "Ring of the Mantle", "Tinkers haste modifiers", "Number"),
        ("ring_of_dexterous_motion", "Ring of Dexterous Motion", "ParCool dodge and roll", "Another mod owns the verb"),
        ("pyroclast_pendant", "Pyroclast Pendant", "Neo Vitae's fire-ward sigil", "Another mod owns the verb"),
        ("crimson_pendant", "Crimson Pendant", "Neo Vitae's fire-ward sigil", "Another mod owns the verb"),
        ("snowflake_pendant", "Snowflake Pendant", "Neo Vitae's water-walking sigil", "Another mod owns the verb"),
        ("nimbus_amulet", "Nimbus Amulet", "Cirrus Amulet", "Triple jump is a number on the double jump"),
        ("invisibility_cloak", "Invisibility Cloak", "Iron's invisibility spell", "Another mod owns the verb"),
        ("cloak_of_virtue", "Cloak of Virtue", "Tinkers armour traits", "Damage numbers"),
        ("cloak_of_sin", "Cloak of Sin", "Tinkers armour traits", "Damage numbers"),
        ("cloak_of_balance", "Cloak of Balance", "Tinkers armour traits", "Damage numbers"),
        ("sojournors_sash", "Sojourner's Sash", "ParCool and Agility", "Speed is a number"),
        ("globetrotters_sash", "Globetrotter's Sash", "ParCool and Agility", "Number"),
        ("planestriders_sash", "Planestrider's Sash", "ParCool and Agility", "Number"),
        ("tectonic_girdle", "Tectonic Girdle", "Tinkers knockback resistance", "Number"),
        ("charm_of_the_diva", "Charm of the Diva", "Iron's Spells", "Gimmick"),
        ("great_fairy_ring", "Great Fairy Ring", "Iron's summons", "Summoning is Iron's"),
        ("black_hole_talisman*", "Black Hole Talisman", "Storage Drawers (Act 3)", "Storage is the storage family's"),
        ("resolute_ivy", "Resolute Ivy", "Gravestone (gear family)", "Another mod owns keeping items on death"),
        ("assembly_halo", "Assembly Halo", "Crafting table and the backpack crafting upgrade", "A crafting menu in hand"),
        ("manufactory_halo*", "Manufactory Halo", "create:mechanical_crafter", "Autocrafting"),
        ("spellbinding_cloth", "Spellbinding Cloth", "CEI mechanical grindstone (disenchanting)", "A second disenchanter"),
        ("worldshapers_astrolabe", "Worldshaper's Astrolabe", "Ars Nouveau place glyphs", "Placing in shapes is Ars'"),
        ("shard_of_laputa", "Shard of Laputa", "Ars Nouveau and Create contraptions", "Raising terrain is world-shaping"),
        ("world_seed", "World Seed", "Walking, vehicles", "A jump to spawn breaks the act rings"),
        ("horn_of_the_*", "Horns (wild, canopy, covering)", "Ars Nouveau break and harvest glyphs", "World-shaping verbs are Ars'"),
        ("drum_of_the_*", "Drums (wild, canopy, gathering)", "Ars Nouveau glyphs; Create deployers", "With the horns"),
        ("vuvuzela*", "Vuvuzela", "Nothing needed", "Novelty"),
        ("necrodermal_virus", "Necrodermal Virus", "Nothing needed", "Novelty"),
        ("nullodermal_virus", "Nullodermal Virus", "Nothing needed", "Novelty"),
        ("life_aggregator*", "Life Aggregator", "Spawners stay where they are (Apothic spawners are cut)", "Moving spawners makes mob farms"),
        ("life_imbuer", "Life Imbuer", "Spawners stay where they are", "Runs spawners from mana"),
        ("crafting_pattern_*", "Crafty crate patterns", "create:mechanical_crafter", "With the crafty crate"),
        ("crafting_placeholder", "Crafting Placeholder", "create:mechanical_crafter", "With the crafty crate")]:
    cut(k, nm, "item", rep, notes=why)
for k, nm in [("ring_of_odin", "Ring of Odin"), ("ring_of_thor", "Ring of Thor"), ("ring_of_loki", "Ring of Loki"),
              ("key_of_the_kings_law", "Key of the King's Law"), ("eye_of_the_flugel", "Eye of the Flügel"),
              ("the_fruit_of_grisaia", "The Fruit of Grisaia"), ("dice_of_fate", "Dice of Fate")]:
    cut(k, nm, "item", "Gaia Guardian's other rewards", notes="Relic system off (config relics = false)", mech="config")
for k in ["dasboot", "dammitreddit", "elucidator", "totalbiscuit"]:
    r(k, "Easter-egg item (no name, no recipe)", "item", 3, "-", "hide", notes="No recipe or loot")

# ============================================================ mobs, loot, structures
r("mob:botania:gaia_guardian", "Gaia Guardian", "boss", 8, "the Gaia ritual (gaia pylons with platinum, a beacon)", "gate", skill="channeling",
  notes="Normal and hard (Gaia II, a gaia ingot). Spawned mobs drop no equipment (config data)")
r("mob:botania:pixie", "Pixie", "mob", 8, "the Gaia Guardian's fight", "keep", mech="none", notes="Its fairy-ring source is cut")
r("mob:botania:pink_wither", "Pink Wither", "mob", 8, "The Pinkinator on a Wither", "keep", mech="none",
  notes="verb: made, not met: the Pinkinator (hard Gaia drop) turns a summoned Wither into this harmless pink one, a keepsake that drops nothing")
for e in ["mana_burst", "thrown_item", "manastorm_epicenter", "mana_pool_minecart", "ender_essence_flask", "diluted_ender_essence_cloud",
          "pure_ender_essence_cloud", "gaia_trap"]:
    r(f"mob:botania:{e}", f"{e} (entity)", "mob", 3 if e in ("mana_burst", "thrown_item", "mana_pool_minecart") else 8, "its item", "keep", mech="none")
for e, src in [("mana_spark", "sparks"), ("corporea_spark", "corporea"), ("falling_star", "starcaller"), ("flame_ring", "rod of the Hells"),
               ("magic_missile", "rod of the Unstable Reservoir"), ("thorn_chakram", "chakrams"), ("treasury_weapon", "King's Law"),
               ("vine_ball", "slingshot"), ("luminizer_beam", "luminizers")]:
    cut(f"mob:botania:{e}", f"{e} (entity)", "mob", "Its item is cut", notes=f"Made only by the cut {src}")
r("loot:botania:injected/minecraft/chests/simple_dungeon", "Dungeon chest injection", "loot", 0, "-", "loot",
  notes="Manasteel ingot out (Act 4 metal in Act 0 loot); lexicon, mana in a bottle, black lotus stay")
r("loot:botania:injected/minecraft/chests/*", "Other chest injections (black lotus, stronghold manasteel)", "loot", 0, "-", "keep", mech="none")
r("loot:botania:injected/minecraft/entities/*", "Mob head drops", "loot", 0, "-", "keep", mech="none", notes="Fire only for the elementium axe, which is cut")
r("loot:botania:gaia_guardian/reward_hard", "Hard Gaia reward", "loot", 8, "-", "loot", notes="Ancient wills and the Dice of Fate out")
r("loot:botania:gaia_guardian/*", "Gaia rewards", "loot", 8, "-", "keep", mech="none")
r("loot:botania:equipment/gaia/hard/wither_skeleton", "Gaia II wither skeleton weapon", "loot", 8, "-", "loot", notes="Elementium sword to a stone sword; no drop")
r("loot:botania:dice_of_fate/*", "Dice of Fate rolls", "loot", "-", "", "cut", mech="config", rep="Gaia Guardian rewards", notes="Relics off")
r("loot:botania:loonium/*", "Loonium structure loot", "loot", 8, "the Loonium", "keep", mech="none", notes="Points at structure loot the owning families sanitize")
r("loot:botania:equipment/loonium/*", "Loonium mob equipment", "loot", 8, "the Loonium", "keep", mech="none",
  notes="Vanilla gear on spawned mobs; unverified whether they drop it")
r("loot:botania:entities/*", "Gaia Guardian head, fel blaze", "loot", 8, "-", "keep", mech="none")
r("structure:botania:gaia_ritual", "Gaia ritual template", "structure", 8, "-", "keep", mech="none", notes="Lexicon preview only")

# ============================================================ recipe families
r("recipe:botania:petal_apothecary/*", "Petal apothecary recipes", "recipe", 3, "the apothecary", "gate", station=APO, skill="arcana",
  notes="Cut flowers' recipes off; Munchdew, Gourmaryllis, Hopperhock, Rannuncarpus rewritten to Act 3; Orechids and Loonium take platinum")
r("recipe:botania:mana_infusion/*", "Mana pool infusion", "recipe", 3, "a mana pool", "keep", station=POOL, skill="arcana")
r("recipe:botania:mana_infusion/alchemy/*", "Alchemy catalyst transmutations", "recipe", 3, "a pool on an alchemy catalyst", "gate", station=POOL, skill="arcana",
  notes="Off: ghast tear to pearl, flint/gunpowder, redstone/glowstone, blaze rod to wart, chorus, name tag, leather, sand, stone, crop, sapling, log, fish, berry, fungus cycles")
r("recipe:botania:mana_infusion/conjuration/*", "Conjuration doubling", "recipe", 7, "a pool on a conjuration catalyst", "gate", station=POOL, skill="arcana",
  notes="Coal, redstone, quartz, glowstone off")
r("recipe:botania:pure_daisy/*", "Pure Daisy conversions", "recipe", 3, "the Pure Daisy", "keep", mech="none")
r("recipe:botania:marimorphosis/*", "Marimorphosis stones", "recipe", 4, "the Marimorphosis", "keep", mech="none")
r("recipe:botania:orechid/*", "Orechid ores", "recipe", 8, "the Orechid", "gate", notes="")
r("recipe:botania:orechid_ignem/*", "Orechid Ignem ores", "recipe", 8, "the Orechid Ignem", "keep", mech="none")
r("recipe:botania:apparatus/*", "Botania recipes on the enchanting apparatus", "recipe", 4, "Ars enchanting apparatus", "recipe", station=APP,
  skill="arcana", notes="Runes (Act 4, sins Act 6), terrasteel and the elven materials (Act 6); need botania and ars_nouveau loaded")
r("recipe:botania:runic_altar/*", "Runic altar recipes", "recipe", "-", "", "cut", rep=APPMOVE)
r("recipe:botania:elven_trade/*", "Elven trades", "recipe", "-", "", "cut", rep=APPMOVE)
r("recipe:botania:terrestrial_agglomeration_plate/*", "Terra plate recipe", "recipe", "-", "", "cut", rep=APPMOVE)
r("recipe:botania:brew/*", "Brews", "recipe", "-", "", "cut", rep="exile_core:cauldron (#63)")
r("recipe:botania:dye_*", "Petal to dye", "recipe", 0, "a petal", "keep", mech="none", notes="A plant dye like any flower's")


if __name__ == "__main__":
    sys.exit(emit(OUT, hook_issues.tag_text(render(COLS, ROWS), OUT), f"botania_ledger.py ({len(ROWS)} rows)"))
