#!/usr/bin/env python3
"""Write docs/progression/ledger/ars.csv's Ars Nouveau rows from ars_data.py and the decisions below.

    python3 -I tools/progression/generators/ars/ars_ledger.py [--check] [--index <content-index dir>]

This file is the source of the ars_nouveau rows: edit a row here, then regenerate, never the CSV alone (#1292).
Other mods' lines in ars.csv (the Ars add-ons, written by generators/_waves/fit_wave3_mods_a.py) keep their bytes.
--check writes nothing and exits 1 when the file differs from what this would write.
With --index it also checks that every ars_nouveau item and block has a row (later rows win, as in build.py).
"""
# RETIRED (2026-12-11, #1293, #3390): docs/progression/ledger/ars.csv is kept by hand now. Since 7 Dec several lanes edited it directly
# (verb notes, hook flips, the Demon Realm tablets, held sigils, crop mutations) and none folded the edit back here, so
# check_folded.sh failed. Kept as a record of how the rows were first made; --force-overwrite runs it anyway (read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/ars.csv"), "generators/ars/ars_ledger.py")
import csv, difflib, io, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, ".."))
import hook_issues  # noqa: E402
from ars_data import AN, FIGHT, SUMMON, GLYPH_REP_OTHER, GLYPH_REPLACED, GLYPHS, LV, POOL, SCHOOL_ACT, glyph_act, glyph_item  # noqa: E402

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
OUT = os.path.join(REPO, "docs/progression/ledger/ars.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
rows = []

TARM = "Tinkers armor and modifiers (gear family)"
TWEP = "Tinkers weapons and modifiers (gear family)"
ALCH = "Exile Core alchemy and flasks (#63)"
BRIDGE = "Resonance Bridge (Exile Core, #382)"
GARDEN = "Botania generating flowers (the garden, magic-roots Draw)"
CARRIER = "Create fluid pipes and Botania mana spreaders (magic-roots Hold)"
LANDED = "Landed 2026-11-29 (#384, Exile Core compat/ars/SourceJars)"
SCRIBE, APP, BRAZ, POOLST = f"{AN}:scribes_table", f"{AN}:enchanting_apparatus", f"{AN}:ritual_brazier", "botania:mana_pool"


def r(item, name, kind, act, gate, change="keep", station="", skill="", mech="", rep="", notes="", level=""):
    if change == "cut":
        act_s, lv = "-", str(level)
    else:
        act_s = str(act)
        lv = str(level) if level != "" else (str(LV[act]) if skill else "")
    rows.append(dict(mod=AN, item=item if ":" in item else f"{AN}:{item}", name=name, kind=kind, act=act_s,
                     gate=gate or "removed", station=station, skill=skill, level=lv, change=change, mechanism=mech,
                     replaced_by=rep, notes=notes))


def cut(item, name, kind, rep, notes="", mech="datapack"):
    r(item, name, kind, "-", "Not offered: see replaced_by", "cut", mech=mech, rep=rep, notes=notes)


def hide(item, name, kind, act, gate, notes="", rep=""):
    r(item, name, kind, act, gate, "hide", mech="datapack", rep=rep, notes=notes)


def arc(item, name, act, gate, change="keep", station="", kind="item", notes="", mech=""):
    r(item, name, kind, act, gate, change, station, "arcana", mech or ("datapack" if change in ("recipe", "gate") else "none"), notes=notes)


# ====================================================================== mechanics
r("mechanic:composed_spells", "Ars spell book: forms, effects and augments", "mechanic", 3,
  "Novice book (Act 3); apprentice Act 5; archmage Act 8", "keep", skill="channeling", mech="none",
  notes="Composed spells, utility and damage (magic-roots Cast; docs/progression/spellcraft.md, #528); casting should "
        "train Channeling (#99, Resonance Bridge adapter 3)")
r("mechanic:ars_mana_bar", "Ars' own mana bar", "mechanic", 3, "the spell book", "hook", skill="channeling", mech="core-hook",
  rep=f"{BRIDGE} adapter 1: Ars' mana capability reads and writes Iron's pool",
  notes="Stand-in until the bridge: Ars keeps its own bar (base 100, book tiers add)")
r("mechanic:glyph_xp_cost", "Glyph cost at the scribe's table", "mechanic", 3, "Glyph recipes cost 27/55/160 XP points", "hook",
  station=SCRIBE, skill="arcana", mech="core-hook", rep="Resonance via XpBridge (#81)",
  notes="No vanilla XP: every kept glyph recipe has exp 0 now so it can be made; the hook puts a Resonance price back")
r("mechanic:source_in_jars", "Source in jars (Source = Resonance)", "mechanic", 3, "Source jar", "keep", mech="core-hook",
  rep=f"{BRIDGE} adapter 2: jars expose Liquid Resonance to Create pipes",
  notes="Sourcelinks, the imbuement chamber and relays are cut, so nothing fills a jar until the bridge. Kept apparatus "
        "recipes cost no Source; the rituals that drain Source while running wait for it (rows below); " + LANDED)
r("mechanic:school_reagents", "School glyphs take Iron's school reagent", "mechanic", 3,
  "irons_spellbooks:<school>_focus in the glyph recipe", "recipe", station=SCRIBE, skill="arcana", mech="datapack",
  notes="Fire: Ignite, Smelt, Firework. Ice: Freeze, Bubble, Conjure Water. Nature: Grow, Snare. Evocation: Gust, Wind "
        "Burst, Launch, Gravity, Wololo. Holy: Dispel. Ender: Blink, Ender Inventory, Intangible. Eldritch: Sense Magic, Rewind")
r("mechanic:arcana_xp", "Arcana XP for shaping", "mechanic", 3, "scribe's table, apparatus, ritual brazier, mana pool", "hook",
  skill="arcana", mech="core-hook", rep=f"{BRIDGE} adapter 3 (#99)")
cut("mechanic:ars_enchantments", "Ars enchantments: mana boost, mana regen, reactive", "mechanic",
    "Apothic Enchanting; the pool grows from gear traits, implants and Resonant Soul",
    "Apparatus enchanting recipes (96) and reactive_1 off. Vanilla family: drop them from #minecraft:non_treasure and #minecraft:tradeable")
cut("mechanic:dungeon_loot", "Ars dungeon loot modifier", "mechanic", "Act-appropriate structure loot",
    "Put source gems, critter shards, warp scrolls and caster tomes in Act 0 chests; never fires now (conditions can't match)")
cut("mechanic:warp_portals", "Warp portals", "mechanic", "irons_spellbooks:portal_frame (Act 8)", "enableWarpPortals = false", "config")
cut("mechanic:shady_wizard", "Shady wizard villager", "mechanic", "Exile Commons market", "Emerald trades; shadyVillagerEnabled = false", "config")
cut("mechanic:budding_conversion", "Amethyst golem turns amethyst blocks into budding amethyst", "mechanic",
    "amethyst geodes (finite)", "An endless amethyst source before Act 7")
cut("mechanic:summons", "Ars summons (wolves, steed, skeletons, vexes, decoy, animated blocks)", "mechanic", SUMMON)
r("mechanic:ars_nouveau:spell_entities", "Spell projectiles, orbits, lingers and walls", "mechanic", 3, "the spell that makes them", "keep", mech="none",
  notes="Technical entities: spell_proj, arcing/homing/follow_proj, orbit, linger, spike, bubble, spell_arrow, flying_item, an_lightning, enchanted_* blocks, scryer_camera, ritual, fangs")
r("mechanic:chimera_griefing", "Wilden Chimera dive bomb", "mechanic", 5, "the Chimera", "config", mech="config",
  notes="destructiveDiveBomb = false")

# ====================================================================== the book, guide and glyph station
arc("novice_spell_book", "Novice Spell Book", 3, "A book, two source gems, leather, gold and common ink (the tier is the ink; C10c, #404)",
    "recipe", "exile:arcana_bench",
    notes="Was a book and four iron tools (cut gear). Tier I glyphs. The worn-notebook alternate is off (one recipe)")
arc("apprentice_spell_book", "Apprentice Spell Book", 5,
    "Novice book, obsidian, two gold, epic ink, two source blocks, two blaze rods (tier from the ink; C10c, #404)",
    "recipe", "exile:arcana_bench", notes="Was diamonds and quartz blocks (diamonds are Act 6). Tier II glyphs")
arc("archmage_spell_book", "Archmage Spell Book", 8,
    "Apprentice book, the ender reagent, two gold, legendary ink, a nether star, a wilden tribute, two source blocks (C10c, #404)",
    "recipe", "exile:arcana_bench", notes="Was emeralds and a totem. Tier III glyphs")
hide("creative_spell_book", "Creative Spell Book", "item", 0, "Creative only")
cut("caster_tome", "Caster Tome", "item", "irons_spellbooks scrolls (the loot spells)", "Loot-only premade spells; spawnTomes = false, 50 tome recipes off")
r("worn_notebook", "Worn Notebook", "item", 3, "Lapis and a book", "keep", "exile:arcana_bench", mech="none",
  notes="Ars' guide stays until the Ledger holds it (#45). spawnBook = false: crafted when Ars opens")
arc("scribes_table", "Scribe's Table", 3, "Archwood, gold nuggets and a source gem", "recipe", "exile:carpentry_bench", kind="block",
    notes="Glyphs are crafted here. The source gem (Resonium) keeps it at Act 3")
arc("annotated_codex", "Annotated Codex", 3, "Blank parchment and leather", station=SCRIBE, notes="verb: used: copies glyphs between spellbooks (code); Copies glyph unlocks between players")
arc("blank_parchment", "Blank Parchment", 3, "Paper and magebloom fiber")
arc("spell_parchment", "Spell Parchment", 3, "Inscribed at the scribe's table", station=SCRIBE)
r("glyph", "Glyph (generic)", "item", 0, "Not obtainable: a model item", "hide", mech="datapack")
r("debug", "Debug", "item", 0, "Creative only", "hide", mech="datapack")

# ====================================================================== glyphs
for name, (tier, school, why, inputs, floor, note) in GLYPHS.items():
    item = glyph_item(name)
    label = name.replace("_", " ").title()
    if why:
        cut(item, f"Glyph: {label}", "item", GLYPH_REPLACED.get(why) or GLYPH_REP_OTHER[name],
            f"{why}. Recipe off, glyph disabled in config/ars_nouveau/glyph_{name}.toml" + (f"; {note}" if note else ""), "datapack")
        continue
    act = glyph_act(name)
    gate = f"Tier {'I' * tier} glyph (book, Act {[3, 5, 8][tier - 1]})"
    if school:
        gate += f"; {school} reagent (school opens Act {SCHOOL_ACT[school]})"
    if floor:
        gate += f"; Act {floor} material"
    ch = "recipe" if (inputs is not None or school) else "gate"
    r(item, f"Glyph: {label}", "item", act, gate, ch, SCRIBE, "arcana", "datapack",
      notes="exp 0 (XP cost becomes a hook)" + (f"; {note}" if note else ""))

# ====================================================================== Source: gem, jar, essences (the mana pool)
r("source_gem", "Source Gem", "item", 3, "Resonium infused in Botania's mana pool (5,000 mana)", "recipe", POOLST, "arcana", "datapack",
  notes="The first piece that holds charge (rule 2). Amethyst and lapis imbuement off")
r("source_gem_block", "Source Gem Block", "block", 3, "Four source gems", "keep", mech="none",
  notes="The amethyst-block imbuement is off")
r("source_jar", "Source Jar", "block", 3, "Glass, archwood slabs and a source gem", "recipe", "exile:workbench", "arcana", "datapack",
  notes="The Ars vessel (magic-roots Hold); filled through the bridge's fluid face (mechanic:source_in_jars)")
hide("creative_source_jar", "Creative Source Jar", "block", 0, "Creative only")
r("bucket_of_source", "Bucket of Source", "item", 3, "A Source jar", "keep", mech="core-hook",
  rep="Liquid Resonance (Resonance Bridge adapter 2, #382)", notes="Source as a fluid; becomes Liquid Resonance; " + LANDED)
# an essence that stands in for another material (ingredient roles, docs/progression/design-calls-ingredient-roles.md)
ROLE_NOTES = {"fire_essence": "; a fire reagent (#exile_core:fire_reagents): the magic road to what blaze powder heats (#1666)"}
for name, (inp, cat, mana, out, _) in POOL.items():
    if name.endswith("_essence"):
        act = 3
        r(out, name.replace("_", " ").title(), "item", act, f"A source gem infused over {cat} ({mana:,} mana)", "recipe", POOLST,
          "arcana", "datapack", notes="Was the imbuement chamber with three pedestal items (design call 1)" + ROLE_NOTES.get(name, ""))
cut("imbuement_chamber", "Imbuement Chamber", "block", POOLST, "Its recipes are mana pool infusions now (magic-roots Shape)")
for s in ("agronomic", "alchemical", "mycelial", "vitalic", "volcanic"):
    cut(f"{s}_sourcelink", f"{s.title()} Sourcelink", "block", GARDEN if s != "vitalic" else "neovitae blood altar",
        "Each turned a world event into Source; the garden and the blood altar own Draw")
for rl in ("relay", "relay_collector", "relay_deposit", "relay_splitter", "relay_warp", "brazier_relay"):
    cut(rl, rl.replace("_", " ").title(), "block", CARRIER, "Source relays duplicate the carrier")
cut("crystallizer", "Crystallizer", "block", POOLST, "Block only, no item or recipe (old Source machine)")
cut("summoning_crystal", "Summoning Crystal", "item", POOLST, "No recipe (old Source machine)")
cut("ritual", "Ritual block (legacy)", "block", BRAZ, "Block only; the brazier is the ritual block")

# ====================================================================== the apparatus (Act 4) and its parts
arc("enchanting_apparatus", "Enchanting Apparatus", 4, "Sourcestone, gold and a manasteel ingot", "recipe", "exile:arcana_bench", kind="block",
    notes="THE assembly station (magic-roots Shape): Botania's and Neo Vitae's multi-item recipes move onto it. Was a diamond (Act 6)")
arc("arcane_core", "Arcane Core", 4, "Sourcestone, gold, a source gem", kind="block", notes="The apparatus' base")
arc("arcane_pedestal", "Arcane Pedestal", 3, "Sourcestone, gold nuggets, a source gem", kind="block")
arc("arcane_platform", "Arcane Platform", 3, "A pedestal", kind="block")
arc("dominion_wand", "Dominion Wand", 4, "Apparatus: stick, two source gems, gold", station=APP, notes="Links jars, turrets and golems")
arc("ring_of_potential", "Ring of Potential", 3, "Iron nuggets and a source gem", notes="Base for the ring of jumping")
r("jump_ring", "Ring of Jumping", "item", "-", "Apparatus: ring of potential, wilden wings, air essence", "cut", APP, "arcana",
  "datapack", "botania:cirrus_amulet", "Rule 1 (#432): one double jump at Act 4, the Cirrus Amulet on the way to the Flugel Tiara",
  level=LV[4])
arc("enchanters_mirror", "Enchanter's Mirror", 4, "Apparatus: source block, glass, manipulation essence, archwood, gold", station=APP,
    notes="Casts its spell on the user")
arc("enchanters_eye", "Enchanter's Eye", 4, "Apparatus: scryer's crystal, blaze powder, ender pearls", station=APP)
arc("jar_of_light", "Jar of Light", 4, "Apparatus: glass bottle, glowstone, redstone lamps", station=APP, kind="block",
    notes="verb: placed: a jar of light (code)")
arc("decor_blossom", "Decor Blossom", 4, "Apparatus: spore blossom, conjuration essence", station=APP, kind="block")
arc("shapers_focus", "Focus of Block Shaping", 6, "Apparatus: manipulation essence, gold, piston, slime block, diamond (Act 6)", station=APP,
    notes="A verb focus: spells move blocks as falling blocks")
arc("scryers_crystal", "Scryer's Crystal", 4, "Eye of ender and a source gem", kind="block")
arc("scryers_oculus", "Scryer's Oculus", 6, "Apparatus: eye of ender, observer, spyglass, source block, diamond (Act 6)", station=APP, kind="block")
arc("scryer_scroll", "Scryer's Scroll", 6, "Bound at the oculus")
arc("spell_sensor", "Spell Sensor", 6, "Apparatus: sculk sensor (Act 6)", station=APP, kind="block")
arc("basic_spell_turret", "Basic Spell Turret", 3, "Source gem, gold, redstone block", kind="block",
    notes="Casts a touch spell on a signal; draws Source from jars (bridge)")
arc("rotating_spell_turret", "Rotating Spell Turret", 3, "A basic turret", kind="block")
arc("timer_spell_turret", "Timer Spell Turret", 4, "Apparatus: basic turret, clock", station=APP, kind="block")
arc("spell_turret", "Spell Turret", 4, "Apparatus: basic turret, source block, blaze rods", station=APP, kind="block")
arc("spell_prism", "Spell Prism", 4, "Gold, quartz block (Act 4), archwood", kind="block")
arc("void_prism", "Void Prism", 4, "Obsidian around a spell prism", kind="block")
arc("redstone_relay", "Redstone Relay", 3, "Source block, gold and redstone", kind="block",
    notes="Wireless redstone, not a Source relay; Terraria-style wiring (#22) may retire it")
arc("item_detector", "Item Detector", 2, "Glass, an observer, archwood planks", kind="block",
    notes="Redstone from an inventory's count; paced: material-acts-2")
r("recipe:ars_nouveau:spell_write", "Spell writing on the apparatus", "recipe", 4, "Apparatus", "keep", APP, "arcana", "none",
  notes="sourceCost 3000 (Ars' own, 3000 R): pipes fill jars (#384), restored by #509")
cut("recipe:ars_nouveau:*_armor_upgrade", "Armor upgrades", "recipe", TARM, "Ars armour is cut")

# ====================================================================== rituals (Act 5, the one ritual system)
r("ritual_*", "Ritual tablets", "item", 5, "Tablets crafted from archwood logs and reagents; cast at the brazier", "keep", BRAZ, "arcana", "none")
arc("ritual_brazier", "Ritual Brazier", 5, "Arcane pedestal, source block, three cobalt", "recipe", "exile:arcana_bench", kind="block",
    notes="The one ritual system (magic-roots Shape); Neo Vitae's ritual stones are cut")
for t, act, note in (("ritual_awakening", 5, "Archwood trees become weald walkers; budding amethyst becomes amethyst golems (a second golem route, design call 7)"),
                     ("ritual_cloudshaping", 5, "Weather"), ("ritual_moonfall", 5, "Night; the alternate recipe is off"),
                     ("ritual_sunrise", 5, "Day; the alternate recipe is off"), ("ritual_flowering", 5, "Flowers and grass"),
                     ("ritual_scrying", 5, "Sees an ore through blocks (10 scry recipes kept)"),
                     ("ritual_wilden_summon", 5, "Wildens, or the Wilden Chimera with a spike, horn and wing (Act 5 boss); the alternate recipe is off")):
    arc(t, t.replace("ritual_", "Ritual: ").replace("_", " "), act, "Tablet at the brazier", station=BRAZ, notes=note)
for t, note in (("ritual_restoration", "Heals nearby; drains Source while running"), ("ritual_sanctuary", "Denies hostile spawns; drains Source"),
                ("ritual_gravity", "Grounds flyers; drains Source")):
    r(t, t.replace("ritual_", "Ritual: "), "item", 5, "Tablet at the brazier; needs Source in jars", "hook", BRAZ, "arcana", "core-hook",
      rep=f"{BRIDGE} adapter 2 (Source in jars)", notes=note)
for t, note in (("ritual_animal_summon", "Animals from nothing"), ("ritual_conjure_island_desert", "Terrain from nothing"),
                ("ritual_conjure_island_plains", "Terrain from nothing"), ("ritual_forestation", "Grown trees from nothing"),
                ("ritual_fertility", "Breeds animals; drains Source (bridge)"), ("ritual_containment", "Puts a mob in a jar; drains Source (bridge)")):
    arc(t, t.replace("ritual_", "Ritual: "), 7, "Tablet with certus quartz (Act 7): an infinite ritual", "recipe", BRAZ,
        notes=note + ". Nothing infinite before Act 7")
arc("ritual_warping", "Ritual: warping", 8, "A warp scroll (Act 8)", station=BRAZ,
    notes="verb: performed at a brazier fed an inscribed warp scroll: sends every creature standing near to the scroll's place; "
          "the scroll alone carries only its reader (#1385)")
# Cut under the old rule 1, back as roads beside the Create machine (#1137); the cut rows below are what they were
RITUAL_ROADS = {
    "ritual_burrowing": ("Tablet at the brazier; a Tinkers pick head replaces the cut iron pickaxe in its recipe",
                         "a one-off rite at the brazier digs a shaft to bedrock; the Create drill is a contraption you build and run"),
    "ritual_harvest": ("Tablet at the brazier; a Tinkers small blade replaces the cut iron hoe in its recipe",
                       "a standing rite reaps and replants the crops around its brazier; the mechanical harvester rides a "
                       "contraption through the field"),
}
for t, rep, note in (("ritual_binding", "nothing (familiars are cut)", "Made familiars"),
                     ("ritual_burrowing", "create:mechanical_drill", "Digs shafts to bedrock: a machine's job"),
                     ("ritual_challenge", "vanilla raids (bad omen)", "Raids on demand for totems; needed an emerald block"),
                     ("ritual_disintegration", "Exile Core skill XP; Resonance", "Turns mobs into XP gems (no vanilla XP; a mob grinder)"),
                     ("ritual_flight", "botania:flugel_tiara (Act 9)", "Flight waits for Act 9"),
                     ("ritual_harvest", "create:mechanical_harvester", "Auto-harvest: a machine's job"),
                     ("ritual_overgrowth", "botania:agricarnation", "Bonemeals the area: repeats Grow and the Agricarnation")):
    if t in RITUAL_ROADS:
        arc(t, t.replace("ritual_", "Ritual: "), 5, RITUAL_ROADS[t][0], "recipe", BRAZ,
            notes="Restored as a road (README § Principles, #1137). Verb: " + RITUAL_ROADS[t][1])
        continue
    cut(t, t.replace("ritual_", "Ritual: "), "item", rep, note)
arc("runic_chalk", "Runic Chalk", 3, "Manipulation essence, bone meal, magebloom fiber", notes="Places rechargeable runes")
arc("rune", "Rune", 3, "Runic chalk or the Rune glyph", kind="block")

# ====================================================================== workers
arc("amethyst_golem_charm", "Amethyst Golem Charm", 3, "Amethyst blocks, gold and a source gem (gold: gilding, C10b, #404)", "recipe",
    "exile:arcana_bench", notes="Harvests amethyst clusters; its block-to-budding conversion is cut. Or the awakening ritual (Act 5)")
r("mob:ars_nouveau:amethyst_golem", "Amethyst Golem", "mob", 3, "Placed from its charm", "keep", mech="none",
  notes="verb: worker: tends budding amethyst (grows, harvests and stores its clusters)")
arc("drygmy_charm", "Drygmy Charm", 7, "Apparatus: drygmy shard, mob foods, certus quartz, source gems", "recipe", APP,
    notes="Mob drops without a kill: infinite, so Act 7. drygmyManaCost = 1000 (Ars' own; pipes fill jars, #509)")
r("drygmy_shard", "Drygmy Shard", "item", 7, "Given by a wild drygmy", "keep", mech="none")
r("mob:ars_nouveau:drygmy", "Drygmy", "mob", 7, "Wild in forests; works from its charm at Act 7", "keep", mech="none",
  notes="verb: worker: with the Drygmy Henge, gathers the drops of mobs penned nearby; Natural spawn kept (harmless critter); the charm is the gate")
r("drygmy_stone", "Drygmy Stone", "block", 7, "The drygmy's home block", "keep", mech="none")
r("recipe:ars_nouveau:resting_drygmy_painting", "Resting Drygmy painting (apparatus)", "recipe", 7, "Apparatus: painting and a drygmy shard", "keep", APP, mech="none")
# Workers cut under the old rule 1, back as roads beside Create's machines (#1137 the Starbuncle, #1155 the Wixie):
# charm gate, charm notes, mob gate, mob notes
WORKER_ROADS = {
    "starbuncle": ("Apparatus: a source gem and four gold (new recipe); a fallen starbuncle's shards remake it (Ars' recipe)",
                   "Restored as a road (README § Principles, #1137). Verb: bind a creature to carry items between the containers "
                   "you point it at; Create's logistics are belts, chutes and funnels you build. Gold is gilding (#404)",
                   "Placed from its charm",
                   "Worker restored (README § Principles, #1137). Natural spawns stay off (biome modifier none): the charm is the gate"),
    "wixie": ("Apparatus: wixie shards, a sapling, gold and a crafting stump (new recipe: the emerald and brewing stand dropped)",
              "Restored as a road (README § Principles, #1155). Verb: bind a creature to a cauldron that crafts the item on a "
              "signalled pedestal from the containers around it; Create's mechanical crafter is a grid you build and feed. It "
              "never brews (Exile Core WixieNoBrewMixin): effects are flasks (#63). Gold is gilding (#404)",
              "Placed from its charm on a cauldron",
              "Worker restored (README § Principles, #1155). Crafts, never brews: asked for a potion, its cauldron finds no "
              "recipe (Exile Core WixieNoBrewMixin)"),
}
for w, rep in (("starbuncle", "create logistics (funnels, chutes, packagers)"), ("whirlisprig", "botania:agricarnation"),
               ("wixie", "create:mechanical_crafter and Exile Core alchemy"), ("bookwyrm", "ae2 and storage drawers"),
               ("alakarkinos", "archaeology by hand")):
    if w in WORKER_ROADS:
        gate, verb, mob_gate, mob_note = WORKER_ROADS[w]
        arc(f"{w}_charm", f"{w.title()} Charm", 4, gate, "recipe", APP, notes=verb)
        r(f"mob:ars_nouveau:{w}", w.title(), "mob", 4, mob_gate, "keep", mech="none", notes=mob_note)
        continue
    cut(f"{w}_charm", f"{w.title()} Charm", "item", rep, "Worker cut (magic-roots Workers)" + ("; archaeology loot from sand would mint coins" if w == "alakarkinos" else ""))
    cut(f"mob:ars_nouveau:{w}", w.title(), "mob", rep, "Natural spawns off (biome modifier none)" if w in ("starbuncle", "whirlisprig", "alakarkinos") else "Worker cut")
# The restored workers' shards, home and filters (#1137, #1155): act, gate, notes, made at an arcana station
WORKER_PARTS = {
    "starbuncle_shards": (4, "Dropped by a fallen starbuncle", "Remake the starbuncle's charm at the apparatus (#1137)", False),
    "wixie_shards": (4, "Dispel a witch below half health (the Dispel glyph)", "Make the Wixie's charm at the apparatus (#1155)", False),
    "wixie_cauldron": (4, "A wixie charm used on a cauldron", "The Wixie's home: crafts from linked containers; brewing is off (#1155)",
                       False),
    "allow_scroll": (4, "Blank parchment and a chest", "A starbuncle's filter (#1137)", True),
    "deny_scroll": (4, "Blank parchment and cobblestone", "A starbuncle's filter (#1137)", True),
    "mimic_scroll": (4, "An allow scroll and a chest", "A starbuncle's filter that copies a container (#1137)", True),
}
for i, n, rep in (("starbuncle_shards", "Starbuncle Shards", "create logistics"), ("starbuncle_shades", "Starbuncle Shades", "nothing (cosmetic for a cut mob)"),
                  ("carbuncle_shades", "Carbuncle Shades", "nothing (cosmetic for a cut mob)"), ("starbuncle_plush", "Starbuncle Plush", "handcrafted furniture"),
                  ("starby_gift", "Starby Gift", "create logistics"), ("mob:ars_nouveau:gift_starby", "Gift Starbuncle", "create logistics"),
                  ("whirlisprig_shards", "Whirlisprig Shards", "botania:agricarnation"), ("whirlisprig_flower", "Whirlisprig Flower", "botania:agricarnation"),
                  ("wixie_shards", "Wixie Shards", "create:mechanical_crafter"), ("wixie_hat", "Wixie Hat", "nothing (cosmetic)"),
                  ("wixie_cauldron", "Wixie Cauldron", "create:mechanical_crafter and Exile Core alchemy"),
                  ("bookwyrm_lectern", "Bookwyrm Lectern", "ae2"), ("storage_lectern", "Storage Lectern", "ae2 (item networks, Act 7) and storage drawers"),
                  ("repository", "Repository", "storagedrawers and Create vaults"), ("repository_controller", "Repository Controller", "storagedrawers"),
                  ("alakarkinos_token", "Alakarkinos Token", "archaeology by hand"), ("alakarkinos_hat", "Alakarkinos Hat", "nothing (cosmetic)"),
                  ("allow_scroll", "Allow Scroll", "create filters"), ("deny_scroll", "Deny Scroll", "create filters"), ("mimic_scroll", "Mimic Scroll", "create filters"),
                  ("*_sbed", "Summon beds", "handcrafted furniture"), ("familiar_*", "Familiars", "Iron's summons and Exile constructs"),
                  ("mob:ars_nouveau:familiar_*", "Familiar mobs", "Iron's summons and Exile constructs")):
    if i in WORKER_PARTS:
        act, gate, notes, arcana = WORKER_PARTS[i]
        r(i, n, "item", act, gate, "keep", skill="arcana" if arcana else "", mech="none", notes=notes)
        continue
    cut(i, n, "mob" if i.startswith("mob:") else "item", rep, "Belongs to a cut worker, familiar or network")
cut("recipe:ars_nouveau:alakarkinos/*", "Alakarkinos sifting", "recipe", "archaeology by hand", "Coin route (coins can't be made)")

# ====================================================================== gear, accessories, potions (cut)
for g in ("arcanist", "battlemage", "sorcerer"):
    cut(f"{g}_*", f"{g.title()} robes", "item", TARM, "Gear is Tinkers (rule 5)")
for i, n in (("enchanters_sword", "Enchanter's Sword"), ("enchanters_shield", "Enchanter's Shield"), ("enchanters_fishing_rod", "Enchanter's Fishing Rod"),
             ("enchanters_gauntlet", "Enchanter's Gauntlet"), ("spell_bow", "Spell Bow"), ("spell_crossbow", "Spell Crossbow"), ("wand", "Wand"),
             ("shield_blocking", "Shield (model)"), ("amplify_arrow", "Amplify Arrow"), ("pierce_arrow", "Pierce Arrow"), ("split_arrow", "Split Arrow")):
    cut(i, n, "item", TWEP if i != "wand" else "the Ars spell book; Iron's foci", "Gear is Tinkers; verbs to the gear family (ars.md)")
cut("thread_*", "Armour threads", "item", TARM, "Perks for the cut robes")
cut("blank_thread", "Blank Thread", "item", TARM, "Base for the cut threads")
cut("alteration_table", "Alteration Table", "block", TARM, "Edits robe perks")
for i, n in (("amulet_of_mana_boost", "Amulet of Mana Boost"), ("amulet_of_mana_regen", "Amulet of Mana Regen"),
             ("ring_of_lesser_discount", "Ring of Lesser Discount"), ("ring_of_greater_discount", "Ring of Greater Discount"),
             ("lesser_discount_ring", "Lesser Discount Ring"), ("greater_discount_ring", "Greater Discount Ring"),
             ("ring_of_amplify", "Ring of Amplify"), ("ring_of_extend_time", "Ring of Extend Time"), ("summon_focus", "Summoner's Focus"),
             ("amulet_of_environment", "Amulet of Environment")):
    cut(i, n, "item", "Channeling's flat bonus; Iron's ward rings", "Number-only accessory (magic-roots Accessories)")
cut("dull_trinket", "Dull Trinket", "item", "Iron's ward rings", "Base for the cut amulets")
cut("mundane_belt", "Mundane Belt", "item", "nothing (its belts are cut)", "Base for the cut belts")
cut("belt_of_levitation", "Belt of Levitation", "item", "botania:flugel_tiara (Act 9)", "Hovering is flight; flight waits for Act 9")
cut("belt_of_unstable_gifts", "Belt of Unstable Gifts", "item", ALCH, "Random potion buffs; needed a brewing stand")
cut("alchemists_crown", "Alchemist's Crown", "item", ALCH, "Shows potion details; potions aren't brewed")
cut("void_jar", "Void Jar", "item", "sophisticatedbackpacks:void_upgrade", "Voids pickups: the backpack's void upgrade does it")
for i, n in (("potion_flask", "Enchanted Flask"), ("potion_flask_amplify", "Flask of Amplification"), ("potion_flask_extend_time", "Flask of Extension"),
             ("potion_jar", "Potion Jar"), ("potion_melder", "Potion Melder"), ("potion_diffuser", "Potion Diffuser"),
             ("splash_flask_cannon", "Splash Flask Cannon"), ("lingering_flask_cannon", "Lingering Flask Cannon")):
    cut(i, n, "block" if i in ("potion_jar", "potion_melder", "potion_diffuser") else "item", ALCH, "Brewed potions aren't made (no brewing stand)")
cut("experience_gem", "Experience Gem", "item", "Exile Core skill XP; Resonance", "No vanilla XP")
cut("greater_experience_gem", "Greater Experience Gem", "item", "Exile Core skill XP; Resonance", "No vanilla XP")

# ====================================================================== warp, scrying, pocket dimension
arc("warp_scroll", "Warp Scroll", 8, "Lapis, ender pearl, the ender reagent, parchment, source gems", "recipe", "exile:arcana_bench",
    notes="An ender verb (Act 8); one use. Copying it on the apparatus costs no Source")
cut("stable_warp_scroll", "Stable Warp Scroll", "item", f"{AN}:warp_scroll", "A reusable copy (a number); made the cut warp portals")
cut("portal", "Warp Portal", "block", "irons_spellbooks:portal_frame (Act 8)", "enableWarpPortals = false", "config")
cut("planarium", "Planarium", "block", "Iron's pocket dimension (Act 8)", "A second pocket dimension at Act 8 (design call 3)")
cut("dim_boundary", "Dimension Boundary", "block", "Iron's pocket dimension", "The planarium dimension's wall")
cut("dimension:ars_nouveau:jar", "Planarium dimension", "dimension", "Iron's pocket dimension", "Unreachable with the planarium cut")

# ====================================================================== the world: wood, plants, food, decor, mobs, structures
r("*archwood*", "Archwood wood set", "block", 0, "Archwood trees (archwood forests, rare mixes in forests); planks at the carpentry bench",
  "keep", "exile:carpentry_bench", "logging", "none", notes="A wood like any other; Every Compat completes the set")
# #2512: ids this glob places whose materials open later (act_audit.py --globs)
r('ars_nouveau:archwood_chest', 'Archwood Chest', 'block', 2, 'Archwood trees (archwood forests, rare mixes in forests); planks at the carpentry bench', 'keep', station='exile:carpentry_bench', skill='logging', level='10', mech='none', notes='Split from ars_nouveau:*archwood*: its materials open at Act 2 (#2512)')
r('ars_nouveau:archwood_grate', 'Archwood Grate', 'block', 1, 'Archwood trees (archwood forests, rare mixes in forests); planks at the carpentry bench', 'keep', station='exile:carpentry_bench', skill='logging', level='5', mech='none', notes='Split from ars_nouveau:*archwood*: its materials open at Act 1 (#2512)')
r('ars_nouveau:archwood_hanging_sign', 'Archwood Hanging Sign', 'block', 1, 'Archwood trees (archwood forests, rare mixes in forests); planks at the carpentry bench', 'keep', station='exile:carpentry_bench', skill='logging', level='5', mech='none', notes='Split from ars_nouveau:*archwood*: its materials open at Act 1 (#2512)')
arc("archwood_sconce", "Archwood Sconce", 3, "A source gem and archwood", kind="block")
r("biome:ars_nouveau:archwood_forest", "Archwood Forest", "biome", 0, "TerraBlender region, weight 2", "keep", mech="none",
  notes="World generation family places it in the act rings (#106)")
r("*sourcestone*", "Sourcestone family", "block", 3, "Stone around a source gem; variants by stonecutting", "keep",
  "exile:masonry_table", "construction", "none", notes="65 stonecutting recipes kept")
for i, n, act, g in (("sconce", "Sconce", 3, "Source gem, gold nuggets"), ("polished_sconce", "Polished Sconce", 3, "A sourcestone sconce"),
                     ("magelight_torch", "Magelight Torch", 3, "Gold nuggets, a source gem"), ("source_lamp", "Source Lamp", 4, "Source gem, blaze rod, redstone"),
                     ("gold_grate", "Gold Grate", 2, "Gold and iron bars"), ("mage_block", "Mage Block", 3, "A spell"),
                     ("light_block", "Light (spell)", 3, "The Light glyph"), ("magic_fire", "Mage Fire", 4, "Ignite with Sensitive"),
                     ("sky_block", "Sky Weave", 3, "Magebloom block, manipulation essence"),
                     ("falseweave", "Falseweave", 3, "Magebloom block, air essence"), ("ghostweave", "Ghostweave", 3, "Magebloom block, abjuration essence"),
                     ("mirrorweave", "Mirrorweave", 3, "Magebloom block, conjuration essence"), ("ars_stencil", "Ars banner stencil", 3, "Paper, abjuration essence")):
    r(i, n, "block" if i != "ars_stencil" else "item", act, g, "keep", "", "construction", "none")
for i, n in (("intangible_air", "Intangible air"), ("redstone_air", "Redstone air"), ("temporary_block", "Temporary block"),
             ("temporary_light_block", "Temporary light"), ("particle_block", "Particle block")):
    r(i, n, "block", 3, "Made by a spell (technical)", "keep", mech="none")
r("sourceberry_bush", "Sourceberry", "item", 0, "Wild bushes (common_source_berry biome modifier)", "keep", "", "farming", "none",
  notes="Food; also infused into magebloom seeds")
r("sourceberry_sack", "Sourceberry Sack", "block", 0, "Nine sourceberries", "keep", mech="none")
r("source_berry_roll", "Sourceberry Roll", "item", 0, "Wheat and a sourceberry", "keep", "exile:kitchen", "cooking", "none")
r("source_berry_pie", "Sourceberry Pie", "item", 3, "Egg, sugar, magebloom, sourceberries", "keep", "exile:kitchen", "cooking", "none")
r("*_pod", "Archwood fruit pods", "block", 0, "Grow on archwood trees", "keep", "", "farming", "none", notes="Dye and ritual reagents")
r("magebloom_crop", "Magebloom Seeds", "block", 3, "A sourceberry infused in the mana pool (2,000 mana)", "recipe", POOLST, "farming", "datapack",
  notes="Was the apparatus with four source gems")
r("potted_magebloom_crop", "Potted magebloom", "block", 3, "Magebloom in a pot", "keep", mech="none")
for i, n in (("magebloom", "Magebloom"), ("magebloom_fiber", "Magebloom Fiber"), ("magebloom_block", "Magebloom Block")):
    r(i, n, "block" if i == "magebloom_block" else "item", 3, "Magebloom crop", "keep", "", "farming", "none")
r("lava_lily", "Lava Lily", "item", 4, "Found on Nether lava", "keep", mech="none")
for d in ("aria_biblio", "firel_the_wild_hunt", "thistle_the_sound_of_glass"):
    r(f"music_disc_{d}", f"Music disc: {d.replace('_', ' ')}", "item", 5, "The Wilden Chimera (half the time)", "loot", mech="datapack",
      notes="Were dungeon loot")
r("blaze_fiber", "Blaze Fiber", "item", 0, "No recipe or loot (unused)", "hide", mech="datapack")
r("end_fiber", "End Fiber", "item", 0, "No recipe or loot (unused)", "hide", mech="datapack")
r("*_se", "Spawn eggs", "item", 0, "Creative only", "hide", mech="datapack")
for w, n, drop in (("hunter", "Wilden Hunter", "wilden_horn"), ("stalker", "Wilden Stalker", "wilden_wing"), ("guardian", "Wilden Defender", "wilden_spike")):
    r(f"mob:ars_nouveau:wilden_{w}", n, "mob", 3, "Wilden dens (Act 3)", "keep", mech="none", notes=f"Drops {drop}")
    r(drop, drop.replace("_", " ").title(), "item", 3, f"{n}s in wilden dens", "keep", mech="none")
r("mob:ars_nouveau:wilden_boss", "Wilden Chimera", "boss", 5, "Ritual of wilden summon with a spike, horn and wing (Act 5 brazier)",
  "loot", mech="datapack", notes="Loot: 6-10 sapphire beads, half the time a music disc. Bosses family: a core, trophy or Tinkers material")
r("wilden_tribute", "Wilden Tribute", "item", 5, "The Wilden Chimera", "keep", mech="none", notes="In the archmage book")
for s in ("guardian", "hunter", "stalker"):
    r(f"structure:ars_nouveau:{s}_wilden_den", f"Wilden den ({s})", "structure", 3, "Overworld (structure set wilden_den_set)", "keep",
      mech="none", notes="World generation places it in Act 3 land (#106)")
for wk in ("blazing", "cascading", "flourishing", "vexing"):
    r(f"mob:ars_nouveau:{wk}_weald_walker", f"{wk.title()} Weald Walker", "mob", 5, "Ritual of awakening on an archwood tree", "keep", mech="none",
      notes="verb: guard: woken by the Ritual of Awakening, guards its home and casts its school's spell")
r("mob:ars_nouveau:lily", "Lily", "mob", 5, "Ars Patreon supporters only: summoned from the Worn Notebook's settings", "keep", mech="none",
  notes="A supporter's cosmetic dog, hurt only by players; no bestiary page (PAGELESS, #2723)")
r("mob:ars_nouveau:nook", "Nook", "mob", 5, "Ars Patreon supporters only: summoned from the Worn Notebook's settings", "keep", mech="none",
  notes="A supporter's cosmetic dog, hurt only by players; no bestiary page (PAGELESS, #2723)")
r("loot:ars_nouveau:dispel_witch", "Dispelled witch", "loot", 3, "Dispel a witch below half health", "keep", mech="none",
  notes="Gives wixie shards for the Wixie's charm (#1155)")
cut("recipe:ars_nouveau:dispel_entity/blaze_powder", "Dispel a burning blaze", "recipe", "killing blazes", "Mob drops without a kill before Act 7")

# conversions kept and cut
cut("recipe:ars_nouveau:manipulation_essence_to_*", "Essence stone and soil cycling", "recipe", "Botania's alchemy catalyst", "Repeats the alchemy catalyst")
r("recipe:ars_nouveau:manipulation_essence_to_*_sapling", "Archwood sapling cycling", "recipe", 3, "Manipulation essence", "keep", mech="none")
cut("recipe:ars_nouveau:water_essence_to_bucket", "Water from essence", "recipe", "water sources (finite)", "Infinite water before Act 7")
cut("recipe:ars_nouveau:conjuration_essence_to_*", "End stone and soul sand from essence", "recipe", "the Nether and the End", "Their acts come first")
cut("recipe:ars_nouveau:fire_essence_to_*", "Magma and fire charges from essence", "recipe", "magma blocks; blaze powder", "Fire before Act 4")
r("recipe:ars_nouveau:water_essence_to_obsidian", "Obsidian from lava and water essence", "recipe", 3, "A lava bucket", "keep", mech="none",
  notes="Lava is finite")
r("recipe:ars_nouveau:air_essence_to_snow_bucket", "Powder snow from air essence", "recipe", 3, "A snow block", "keep", mech="none")
r("recipe:ars_nouveau:dye_*", "Dyeing spell books", "recipe", 3, "A dye", "keep", mech="none")

arc("dowsing_rod*", "Dowsing Rod", 3, "Archwood and gold", notes="Finds magic blocks nearby; the numbered ids are its wear models")
arc("mob_jar", "Containment Jar", 7, "Glass, archwood slabs and certus quartz", "recipe", "exile:workbench", kind="block",
    notes="A mob in a block is a mob farm in a box: Act 7")
r("blank_glyph", "Blank Glyph", "item", 3, "No recipe in 5.13.5 (legacy id)", "hide", mech="datapack")
r("inscription_table", "Inscription Table (Ars, legacy)", "item", 3, "No recipe in 5.13.5 (legacy id); not Iron's inscription table", "hide", mech="datapack")
cut("alteration_apparatus", "Alteration Apparatus", "item", TARM, "Legacy id of the robe-perk table")
cut("whelp_charm", "Whelp Charm", "item", "nothing (familiars are cut)", "Legacy familiar charm")
for m in ("summon_horse", "summon_skeleton", "summon_wolf", "ally_vex", "animated_block", "animated_head"):
    cut(f"mob:ars_nouveau:{m}", m.replace("_", " ").title(), "mob", SUMMON, "Made by a cut summon glyph")
r("mob:ars_nouveau:dummy", "Decoy dummy", "mob", 8, "Was the Summon Decoy glyph (cut); also the rewind and scryer helpers", "keep", mech="none")


def render():
    """The file as it should be: the header, Ars Nouveau's rows, then every other mod's lines with their bytes kept.

    The add-ons' rows (Ars Creo, Create Ars Compat, Not Enough Glyphs, Ars Additions) belong to
    tools/progression/generators/_waves/fit_wave3_mods_a.py, which replaces its own mods' lines the same way."""
    buf = io.StringIO()
    wr = csv.DictWriter(buf, fieldnames=COLS)  # \r\n, as every ledger file
    wr.writeheader()
    wr.writerows(rows)
    others = []
    if os.path.exists(OUT):
        raw = open(OUT, newline="", encoding="utf-8").read()
        others = [ln + "\n" for ln in raw.split("\n")[1:] if ln.strip() and ln.split(",", 1)[0] != AN]
    return hook_issues.tag_text(buf.getvalue() + "".join(others), OUT)


def main():
    text = render()
    if "--check" in sys.argv:
        cur = open(OUT, newline="", encoding="utf-8").read() if os.path.exists(OUT) else ""
        if cur == text:
            print(f"{os.path.relpath(OUT, REPO)} matches ars_ledger.py ({len(rows)} Ars Nouveau rows)")
            return 0
        want, have = text.split("\n"), cur.split("\n")
        diff = [ln for ln in difflib.unified_diff(have, want, "committed", "generated", n=0, lineterm="")][2:]
        print(f"{os.path.relpath(OUT, REPO)} differs from ars_ledger.py (line endings count): fold the edit into the "
              "generator, or regenerate")
        print("\n".join(ln.replace("\r", "\\r") for ln in diff[:40]))
        return 1
    with open(OUT, "w", newline="", encoding="utf-8") as f:
        f.write(text)
    print(f"wrote {len(rows)} rows to {OUT}")
    if "--index" in sys.argv:
        sys.path.insert(0, os.path.join(REPO, "tools/progression"))
        import build
        idx = build.load_index(sys.argv[sys.argv.index("--index") + 1])
        covered = set()
        for row in rows:
            covered |= set(build.expand(row["item"], idx))
        miss = sorted(idx["ids"][AN] - covered)
        print(f"{len(idx['ids'][AN]) - len(miss)}/{len(idx['ids'][AN])} ids covered; missing: {' '.join(miss)}")
        ents = sorted(e for e in idx["entities"] if e.startswith(AN + ":"))
        mobs = {row["item"][4:] for row in rows if row["item"].startswith("mob:")}
        print("entities without a mob row:", " ".join(e for e in ents if e not in mobs and not any(
            m.endswith("*") and e.startswith(m[:-1]) for m in mobs)))
    return 0


if __name__ == "__main__":
    sys.exit(main())
