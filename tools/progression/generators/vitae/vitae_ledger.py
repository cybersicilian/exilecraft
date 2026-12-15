#!/usr/bin/env python3
"""Write docs/progression/ledger/vitae.csv (Neo Vitae and Modonomicon) for the Resonant Art (docs/progression/magic-roots.md).

    python3 -I vitae_ledger.py [--check] [--index DIR]

This file is the source of vitae.csv: edit a row here and regenerate, never the CSV alone. --check writes nothing and
fails when the CSV has drifted from it (#1293).

With --index, every neovitae and modonomicon item and block is checked against the rows and the uncovered ones printed.
Later rows win over earlier ones for the same id (as in build.py), so specific rows follow the globs they refine.
"""
# RETIRED (2026-12-11, #1293, #3390): docs/progression/ledger/vitae.csv is kept by hand now. Since 7 Dec several lanes edited it directly
# (verb notes, hook flips, the Demon Realm tablets, held sigils, crop mutations) and none folded the edit back here, so
# check_folded.sh failed. Kept as a record of how the rows were first made; --force-overwrite runs it anyway (read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/vitae.csv"), "generators/vitae/vitae_ledger.py")
import os, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../.."))
OUT = os.path.join(ROOT, "docs/progression/ledger/vitae.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]
LV = {0: 1, 1: 5, 2: 10, 3: 15, 4: 22, 5: 30, 6: 38, 7: 46, 8: 55, 9: 65, 10: 75, 11: 85}
NV, MD = "neovitae", "modonomicon"
ALTAR, POOL, APP = "neovitae:ara_vitae", "botania:mana_pool", "ars_nouveau:enchanting_apparatus"
BRIDGE = "Resonance Bridge body bar: Iron's mana pool pays the drain (#382)"
APPR = "Ars' enchanting apparatus (the one assembly station, magic-roots.md Shape)"
BRAZIER = "Ars' ritual brazier and tablets (the one ritual system, #1528)"
TINK = "Tinkers tools and armour + modifiers (gear family)"
CREATE_LOG = "Create logistics (funnels, chutes, packagers) and AE2 at Act 7"
rows = []


def r(item, name, kind, act, gate, change, station="", skill="", level="", mech="datapack", rep="", notes="", mod=NV):
    cut = change == "cut"
    lv = "" if cut else (str(level) if level != "" else (str(LV[act]) if skill else ""))
    rows.append(dict(mod=mod, item=item, name=name, kind=kind, act="-" if cut else str(act), gate="removed" if cut else gate,
                     station="" if cut else station, skill="" if cut else skill, level=lv, change=change,
                     mechanism=mech, replaced_by=rep, notes=notes))


def cut(item, name, kind, rep, notes, mech="datapack"):
    r(item, name, kind, "-", "", "cut", mech=mech, rep=rep, notes=notes)


def n(p):
    return f"{NV}:{p}"


# ============================================================ mechanics
r("mechanic:blood_altar_generator", "Ara Vitae as a Resonance generator", "mechanic", 5,
  "cobalt and Resonium (Act 5); tiers 1-6 at Acts 5, 5, 6, 7, 8, 9", "hook", station=ALTAR, skill="arcana", mech="core-hook",
  rep="Resonance Bridge fluid face: the basin's Life Essence is Liquid Resonance at 1 R = 1 LE (#382)",
  notes="Blood in, Resonance out; size (tier) sets rate and tank. Its crafting moved to the mana pool; it keeps only blood-gated crafts")
r("mechanic:altar_tiers", "Altar tiers by act", "mechanic", 5,
  "tier 3 capstone: blood-stained glass (echo shard, 6); tier 4: bloodstone brick (certus, 7); tier 5: platinum block (8); tier 6: crystal cluster (prometheum, 9)",
  "retag", station=ALTAR, skill="arcana", notes="t5 capstone tag replaced with #c:storage_blocks/platinum; blank runes carry the size bonus (altar_rune_stats)")
r("mechanic:altar_rune_maths", "Specialised altar runes (speed, sacrifice, capacity, orb, charging...)", "mechanic", "-", "", "cut",
  rep="Blank runes: the altar's size sets rate and tank", notes="Rune-type altar maths cut (magic-roots.md Shape)")
r("mechanic:self_sacrifice", "Self-sacrifice (a bare altar draws blood from players nearby)", "mechanic", 5,
  "an Ara Vitae; the cut lands on an arm (First Aid)", "gate", station=ALTAR, skill="arcana",
  notes="Neo Vitae has no sacrificial dagger. data/neovitae/firstaid/damage_distributions/self_sacrifice.json sends neovitae:self_sacrifice to the arms")
r("mechanic:mob_sacrifice", "Mob blood (spikes beside the altar)", "mechanic", 5, "Ara Vitae; spikes", "keep",
  station=ALTAR, mech="none", notes="entity_sacrifice_value data map kept; the Well of Suffering went with the rituals")
ORBS = "Exile Core body bar: sigils pay from Iron's bar (SigilBodyBar, #383)"
r("mechanic:soul_network", "Soul network (Anima) and blood orbs", "mechanic", "-", "", "cut", rep=ORBS,
  notes="No orb fills a network (#767): a sigil the bar can't pay costs health, as an empty network always has. Altar-tier keys "
        "are the tier's own pieces (sands, blank rune, blood-stained glass, bloodstone brick, platinum); the two Demon Realm "
        "rituals cost no LP (ritual_stats)")
r("mechanic:sigils_held_toggles", "Sigils as held toggles", "mechanic", 5, "blood focus at the apparatus", "recipe", station=APP,
  skill="channeling", notes="Kept: divination, frost (water walking), magnetism, void, suppression. Activation should train Channeling (#99)")
r("mechanic:rituals", "Ritual stones, diviners and the ritual grammar", "mechanic", "-", "", "cut", rep=BRAZIER,
  notes="Every ritual but the two Demon Realm ones is unpayable (ritual_stats: activation 2147483647, crystal 2)")
r("mechanic:dungeon_rituals", "Breaching the Edge / Highway to Hell (Demon Realm entry)", "mechanic", 7,
  "master ritual stone (certus quartz); Highway needs Tenebrae stones (altar tier 4)", "hook", mech="core-hook", rep=BRAZIER,
  notes="Stand-in: the only two rituals left; cut the stones once an Ars ritual tablet opens the Demon Realm")
r("mechanic:imperfect_rituals", "Imperfect rituals (rain, resistance, zombie)", "mechanic", "-", "", "cut", rep=BRAZIER,
  notes="Imperfect ritual stone recipe off")
r("mechanic:spiritus", "Spiritus (Demon Will): chunk aura, gems, crystals, aspects", "mechanic", "-", "", "cut",
  rep="Life Essence as Resonance (one currency)", notes="A second blood currency (magic-roots.md Draw)")
r("mechanic:spawner_capture", "Capturing spawners with a Spiritus gem", "mechanic", "-", "", "cut", rep="none needed: spawners stay where they are",
  notes="Gone with the gems")
r("mechanic:sentient_equipment", "Sentient tools, armour, upgrades and downgrades; Lex Vitae", "mechanic", "-", "", "cut", rep=TINK,
  notes="Verbs for gear: ranged mining beam, tree felling, growth level, upgrade points")
r("mechanic:anointments", "Anointments (tool and weapon coatings)", "mechanic", "-", "", "cut",
  rep="Tinkers modifiers (silky, autosmelt, luck) and Exile Core coatings (#63)", notes="Mostly numbers; the verbs exist as Tinkers modifiers")
r("mechanic:alchemy_flasks", "Alchemy flasks and potion crafting", "mechanic", "-", "", "cut", rep="exile_core:flask at the alchemy bench (#63)",
  notes="One brewing system (Exile Core)")
r("mechanic:alchemy_arrays", "Alchemy arrays (crafting and effect arrays)", "mechanic", "-", "", "cut",
  rep="Ars spell glyphs (utility), Iron's spells, Create redstone", notes="Station cut; its crafts moved to the apparatus")
r("mechanic:routing", "Item routing nodes", "mechanic", "-", "", "cut", rep=CREATE_LOG, notes="Duplicates the carrier (magic-roots.md Hold)")
r("mechanic:ore_processing", "Ore fragments, gravel and dusts (Athanor)", "mechanic", "-", "", "cut", rep="Create crushing and washing (materials family)",
  notes="Second ore multiplier")
r("mechanic:tranquility", "Incense altar and tranquility", "mechanic", "-", "", "cut", rep="Altar tier sets the rate", notes="Rate maths")
r("mechanic:teleposition", "Teleposers and teleposition", "mechanic", "-", "", "cut", rep="Iron's ender school (Act 8) and Create contraptions",
  notes="Repeats a spell and a machine")
r("mechanic:blood_mending", "Blood mending (forge upgrade)", "mechanic", "-", "", "cut", rep="Tinkers repair", notes="Soul forge cut")
r("mechanic:sanguine_crafter", "Sanguine Crafter (autocrafting multiblock)", "mechanic", "-", "", "cut",
  rep="Create mechanical crafters; AE2 autocrafting (Act 7)", notes="Repeats a machine")
r("mechanic:loot_modifiers", "Smelting and voiding loot modifiers", "mechanic", 0, "inert: only fire with a cut anointment", "keep", mech="none",
  notes="global_loot_modifiers.json left alone")
r("mechanic:demon_realm", "The Demon Realm (Antechamber, Endless Realm)", "mechanic", 7, "the dungeon rituals (Act 7)", "loot",
  notes="Chests and demons lose cut items, gear and XP; emeralds become beads by worth")
r("mechanic:the_mines", "The Mines and the Foreman", "mechanic", 8, "Mine Entrance Key (platinum, Act 8)", "loot",
  notes="Deepest rewards; mine entrance keys removed from Act 7 chests; emeralds become beads by worth")
r("dimension:neovitae:dungeon", "Demon Realm dimension", "dimension", 7, "dungeon rituals", "keep", mech="none")
r("structure:neovitae:dungeon_rooms", "Demon Realm rooms, corridors and mines (placed by the dungeon)", "structure", 7,
  "dungeon rituals; the Mines need the Act 8 key", "keep", mech="none", notes="Not world generation: rooms are placed inside the dungeon dimension")
r("config:neovitae-server", "Neo Vitae server config", "config", 0, "-", "keep", mech="none",
  notes="No key changed: every lever is data (recipes, data maps, tags). sanguine_crafter and liquified_experience keys are moot")
r("recipe:neovitae:alchemytable/*", "Tabula Vitae recipes", "recipe", "-", "", "cut", rep=APPR, notes="Kept outputs re-made at the apparatus")
r("recipe:neovitae:array/*", "Alchemy array recipes", "recipe", "-", "", "cut", rep=APPR, notes="Sigils re-made at the apparatus")
r("recipe:neovitae:hellfire_forge/*", "Hellfire Forge recipes", "recipe", "-", "", "cut", rep=APPR, notes="Needed Spiritus")
r("recipe:neovitae:athanor/*", "Athanor recipes", "recipe", "-", "", "cut", rep="Create washing and crushing", notes="Station cut")
r("recipe:neovitae:flask/*", "Flask recipes", "recipe", "-", "", "cut", rep="exile_core:flask", notes="")
r("recipe:neovitae:meteor/*", "Meteor ritual recipes", "recipe", "-", "", "cut", rep="Botania's Orechid (Act 8)", notes="Endless ore; ritual cut")
r("recipe:neovitae:downgrade/*", "Sentient downgrades", "recipe", "-", "", "cut", rep=TINK, notes="")
r("recipe:neovitae:ara_vitae/*", "Altar crafting", "recipe", 5, "altar tier per recipe", "recipe", station=ALTAR, skill="arcana",
  notes="Kept on the altar (blood-gated): blood vial, Essentia bucket, Sands of Vitae, scribe tools, weak activation crystal. Slates, lantern, spikes, disc moved to the mana pool")
# one row per station, so each recipe's act is its station's (#1348)
r("recipe:neovitae:resonant/infusion/*", "Neo Vitae recipes at the mana pool", "recipe", 3, "mana pool (Act 3) plus act materials",
  "recipe", station=POOL, skill="arcana", notes="botania:mana_infusion, mod_loaded on both mods")
r("recipe:neovitae:resonant/apparatus/*", "Neo Vitae recipes at the enchanting apparatus", "recipe", 4,
  "enchanting apparatus (Act 4) plus act materials", "recipe", station=APP, skill="arcana",
  notes="ars_nouveau:enchanting_apparatus, mod_loaded on both mods")
r("recipe:neovitae:resonant/altar/*", "Neo Vitae recipes the pack adds to the altar", "recipe", 5, "altar tier per recipe",
  "recipe", station=ALTAR, skill="arcana", notes="The blood vial (ara_vitae_recipe), mod_loaded on Neo Vitae")
r("effect:neovitae:*", "Flask and array effects", "effect", "-", "", "cut", rep="exile_core:flask effects", notes="Only the flasks and arrays applied them")
r("fluid:neovitae:essentia_vitae", "Essentia Vitae (Life Essence)", "fluid", 5, "altar basin", "hook", mech="core-hook",
  rep="Liquid Resonance (the bridge's fluid face, #382)", notes="One fluid in the world")
r("fluid:neovitae:liquified_experience", "Liquified Experience", "fluid", "-", "", "cut", rep="Liquid Resonance (CEI fluid)", notes="No vanilla XP (rule 8)")
r("fluid:neovitae:animated_spiritus", "Animated Spiritus", "fluid", "-", "", "cut", rep="Liquid Resonance", notes="Spiritus cut")

# ============================================================ catch-all globs (refined below)
cut(n("*"), "Neo Vitae content not listed below", "item", "see the specific rows", "Catch-all: anything without its own row is cut")
r(n("variant/*"), "Item model variants", "item", 0, "model id", "hide", notes="model id")
r(n("lex_vitae/*"), "Lex Vitae models", "item", 0, "model id", "hide", notes="model id of a cut item")
r(n("*_spawn_egg"), "Spawn eggs", "item", 0, "creative only", "hide")

# ============================================================ the altar
r(n("ara_vitae"), "Ara Vitae", "block", 5, "cobalt and Resonium; Arcana 30", "recipe", station="exile:arcana_bench", skill="arcana",
  notes="Gold swapped for cobalt and a Resonium dust: the first piece that holds charge takes Resonium (rule 2)")
r(n("rune_blank"), "Blank Rune", "block", 5, "Sands of Vitae + slate; useful once the altar stands", "keep", station="exile:arcana_bench",
  skill="arcana", notes="The only rune: each one in an upgrade slot adds capacity and sacrifice yield (altar_rune_stats)")
r(n("rune_*"), "Specialised altar runes", "block", "-", "", "cut", rep="Blank runes (the altar's size)", notes="Rune maths (magic-roots.md)")
r(n("rune_blank"), "Blank Rune", "block", 5, "Sands of Vitae + slate", "keep", station="exile:arcana_bench", skill="arcana",
  notes="Re-stated after the rune_* cut")
r(n("sands_of_vitae"), "Sands of Vitae", "block", 5, "soul sand on the altar (blood-gated)", "keep", station=ALTAR, skill="arcana")
r(n("blood_stained_glass"), "Blood Stained Glass", "block", 6, "Sands of Vitae + echo shard at the apparatus (tier 3 capstone)", "recipe",
  station=APP, skill="arcana", notes="Smelting recipe off")
r(n("blood_stained_glass_pane"), "Blood Stained Glass Pane", "block", 6, "the glass", "keep", station="exile:workbench")
r(n("bloodstone"), "Polished Bloodstone", "block", 5, "Essentia bucket + stone", "keep", station="exile:masonry_table", notes="Decor")
r(n("bloodstone_brick"), "Bloodstone Brick", "block", 7, "deepslate + certus quartz (tier 4 capstone)", "recipe",
  station="exile:masonry_table", skill="construction", notes="Weak blood shard swapped for certus")
r(n("crystal_cluster"), "Crystal Cluster", "block", 9, "nether star, prometheum, sculk at the apparatus (tier 6 capstone)", "recipe",
  station=APP, skill="arcana")
r(n("crystal_cluster_brick"), "Crystal Cluster Brick", "block", 9, "a crystal cluster", "keep", station="exile:masonry_table")
# demonite and the hellforged ingot are cut (#430): the Demon Realm pays coins, keys and loot, not a metal
DEMON = "Fed only the cut Hellfire Forge and Spiritus; no other system takes it (#430)"
for g, nm, kind in [("hellforged_block", "Hellforged Block", "block"), ("ingot_hellforged", "Hellforged Ingot", "item"),
                    ("raw_demonite", "Raw Demonite", "item"), ("raw_demonite_block", "Raw Demonite Block", "block")]:
    cut(n(g), nm, kind, "none needed", DEMON)
r(n("prismatic_demonite"), "Prismatic Demonite Ore", "block", 8, "the Mines", "hide", mech="none",
  notes="Fed the Spiritus prismatic gem; left in the structures")
for o, nm in [("weak", "Novicius"), ("apprentice", "Discipulus"), ("magician", "Veneficus"), ("master", "Magus"),
              ("archmage", "Dominus"), ("transcendent", "Divinus")]:
    cut(n(f"blood_orb_{o}"), f"{nm} Orb of Vitae", "item", ORBS, "Filled the soul network; altar-tier keys moved to the tier's pieces (#767)")
r(n("essentia_vitae_bucket"), "Bucket of Essentia Vitae", "item", 5, "bucket on the altar", "hook", station=ALTAR, mech="core-hook",
  rep="Liquid Resonance bucket (#382)")
r(n("essentia_vitae_block"), "Essentia Vitae", "block", 5, "fluid block", "hide", mech="none", notes="fluid block")
r(n("spikes"), "Spikes", "block", 3, "iron bars in the mana pool", "recipe", station=POOL, notes="Mob blood for the altar")
r(n("blood_lantern"), "Blood Lantern", "block", 4, "soul lantern in the mana pool", "recipe", station=POOL,
  notes="Wards passive spawns: a verb no lamp has")
r(n("blood_sweat_and_tears"), "Music Disc (Blood, Sweat and Tears)", "item", 3, "creeper disc in the mana pool", "recipe", station=POOL,
  notes="verb: played: a music disc with its own jukebox song (#1134)")

# ============================================================ slates and sigils
r(n("tabula_rasa"), "Tabula Rasa (blank slate)", "item", 3, "deepslate in the mana pool", "recipe", station=POOL, skill="arcana")
r(n("tabula_robur"), "Tabula Robur", "item", 3, "Tabula Rasa in the mana pool", "recipe", station=POOL, skill="arcana")
r(n("tabula_animata"), "Tabula Animata", "item", 3, "Tabula Robur in the mana pool", "recipe", station=POOL, skill="arcana")
r(n("sigil_divination"), "Divination Sigil", "item", 5, "slate, redstone, a blood vial (blood focus)", "recipe", station=APP, skill="arcana",
  notes="Reads the altar and network; no drain")
r(n("sigil_frost"), "Sigil of the Frost Walker", "item", 5, "slate, ice, blood and ice foci", "recipe", station=APP, skill="arcana",
  notes="Held toggle: water walking (ice school)")
r(n("sigil_magnetism"), "Sigil of Magnetism", "item", 5, "slate, gold, iron, blood focus", "recipe", station=APP, skill="arcana", notes="Held toggle")
rows[-1].update(act="-", gate="none", station="", skill="", level="", change="cut", mechanism="datapack",
                replaced_by="sophisticatedbackpacks:magnet_upgrade",
                notes="Rule 1 (audit 2026-12-01): a held toggle that pulls items, the backpack magnet's verb; AE2's magnet card stays (it pulls into the network)")
r(n("sigil_void"), "Void Sigil", "item", 5, "slate, bucket, string, blood focus", "recipe", station=APP, skill="arcana")
rows[-1].update(act="-", change="cut", replaced_by="ars_nouveau:glyph_evaporate",  # keeps its old recipe columns (#432)
                notes="Rule 1 (#432): the Evaporate glyph voids fluids from Act 3")
r(n("sigil_suppression"), "Sigil of Suppression", "item", 7, "Evaporate glyph, certus quartz, blood focus", "recipe", station=APP,
  skill="arcana", notes="Held toggle: parts fluids around you. Takes the Evaporate glyph where the cut void sigil was (#432)")
r(n("spectral_block"), "Spectral Block", "block", 7, "placed by the suppression sigil", "hide", mech="none", notes="technical")
for s, nm, rep, why in [
        ("sigil_water", "Water Sigil", "Create pumps, the Act 7 endless well", "Repeats a machine; infinite water"),
        ("sigil_lava", "Lava Sigil", "Create pumps from a finite lava source", "Repeats a machine; infinite lava"),
        ("sigil_blood_light", "Sigil of the Blood Lamp", "Ars Light glyph; lamps", "Repeats a glyph"),
        ("sigil_green_grove", "Sigil of the Green Grove", "Ars Grow glyph; Botania Agricarnation", "Repeats a glyph"),
        ("sigil_phantom_bridge", "Sigil of the Phantom Bridge", "Ars Place glyph; scaffolding", "Repeats a glyph"),
        ("sigil_fast_miner", "Sigil of the Fast Miner", "Tinkers haste modifier", "A number"),
        ("sigil_holding", "Sigil of Holding", "Curios sigil slot; the inventory", "Repeats a machine"),
        ("sigil_air", "Air Sigil", "Ars Leap glyph", "Repeats a glyph"),
        ("sigil_bound_treasures", "Sigil of Bound Treasures", "AE2 wireless terminal (Act 7)", "Repeats a machine"),
        ("sigil_necromancy", "Sigil of Necromancy", "Iron's summons and our constructs", "Summoning is Iron's"),
        ("sigil_teleposition", "Sigil of Teleposition", "Iron's ender school (Act 8)", "Repeats a spell"),
        ("sigil_seer", "Seer's Sigil", "Divination Sigil", "A bigger readout (rule 2)"),
        ("sigil_damned", "Sigil of the Damned", "none needed", "Made from Spiritus gems")]:
    cut(n(s), nm, "item", rep, why)
cut(n("phantom_bridge"), "Phantom Bridge", "block", "Ars Place glyph", "Placed by a cut sigil")
cut(n("blood_light"), "Blood Light", "block", "Ars Light glyph", "Placed by a cut sigil")

# ============================================================ ritual stand-ins (Demon Realm entry)
for s, nm, kind, act, gate in [
        ("ritual_stone", "Ritual Stone", "block", 7, "obsidian, Tabula Robur, a blank rune"),
        ("master_ritual_stone", "Master Ritual Stone", "block", 7, "ritual stones, obsidian, certus quartz, blood-stained glass"),
        ("air_ritual_stone", "Air Ritual Stone", "block", 7, "inscribed ritual stone"),
        ("earth_ritual_stone", "Earth Ritual Stone", "block", 7, "inscribed ritual stone"),
        ("fire_ritual_stone", "Fire Ritual Stone", "block", 7, "inscribed ritual stone"),
        ("water_ritual_stone", "Water Ritual Stone", "block", 7, "inscribed ritual stone"),
        ("tenebrae_ritual_stone", "Tenebrae Ritual Stone", "block", 7, "inscribed ritual stone"),
        ("air_scribe_tool", "Inscription Tool: Air", "item", 6, "ghast tear on a tier 3 altar"),
        ("earth_scribe_tool", "Inscription Tool: Earth", "item", 6, "obsidian on a tier 3 altar"),
        ("fire_scribe_tool", "Inscription Tool: Fire", "item", 6, "magma cream on a tier 3 altar"),
        ("water_scribe_tool", "Inscription Tool: Water", "item", 6, "lapis block on a tier 3 altar"),
        ("tenebrae_scribe_tool", "Inscription Tool: Tenebrae", "item", 7, "coal block on a tier 4 altar"),
        ("ritual_diviner", "Ritual Diviner", "item", 6, "the four elemental tools"),
        ("activation_crystal_weak", "Weak Activation Crystal", "item", 6, "lava crystal on a tier 3 altar"),
        ("lava_crystal", "Lava Crystal", "item", 5, "glass, lava, obsidian, fire essence, Sands of Vitae"),
        ("inverted_master_ritual_stone", "Inverted Master Ritual Stone", "block", 7, "Demon Realm structure")]:
    r(n(s), nm, kind, act, gate, "hook", station=ALTAR if "scribe" in s or "crystal_weak" in s else "exile:arcana_bench",
      skill="arcana", mech="core-hook", rep=BRAZIER, notes="Stand-in for the two Demon Realm rituals only" + (
        ". Tracked: #2505.; paced: material-acts-2" if s == "lava_crystal" else ""))  # #2512: held back by its fire essence
cut(n("deus_ritual_stone"), "Deus Ritual Stone", "block", BRAZIER, "Deus rituals cut")
cut(n("imperfect_ritual_stone"), "Imperfect Ritual Stone", "block", BRAZIER, "Imperfect rituals cut")
for s, nm in [("ritual_diviner_tenebrae", "Ritual Diviner [Tenebrae]"), ("ritual_diviner_deus", "Ritual Diviner [Deus]"),
              ("ritual_reader", "Ritual Configurator"), ("ritual_ledger", "Ritual Ledger"), ("ritual_designer", "Ritual Designer"),
              ("activation_crystal_awakened", "Awakened Activation Crystal"), ("activation_crystal_divinus", "Divinus Activation Crystal"),
              ("deus_scribe_tool", "Inscription Tool: Deus")]:
    cut(n(s), nm, "item", BRAZIER, "Ritual grammar cut")
cut(n("ritual_anchor"), "Ritual Anchor", "block", BRAZIER, "Ritual grammar cut")
r(n("activation_crystal_creative"), "Creative Activation Crystal", "item", 0, "creative only", "hide")

# ============================================================ the Demon Realm
r(n("dungeon_*"), "Demon Realm stonework (bricks, tiles, pillars, slabs, stairs, walls; five aspects)", "block", 7,
  "mined in the Demon Realm; cut and crafted among themselves", "keep", station="exile:masonry_table",
  notes="Aspect variants were forged with Spiritus; that recipe is off, the blocks are in the rooms")
cut(n("dungeon_ore"), "Demonite Ore", "block", "none needed", DEMON + "; the ore stays in the Mines' walls and drops nothing")
for s, nm in [("dungeon_controller", "Dungeon Controller"), ("dungeon_seal", "Dungeon Seal"), ("dungeon_seal_inaccessible", "Spent Dungeon Seal"),
              ("dungeon_tester", "Dungeon Tester"), ("inversion_pillar", "Inversion Pillar"), ("inversion_pillar_cap", "Inversion Pillar Cap"),
              ("spatial_rift", "Spatial Rift"), ("spike_trap", "Spike Trap"), ("mimic", "Mimic")]:
    r(n(s), nm, "block", 7, "Demon Realm structure block", "hide", mech="none")
r(n("simple_key"), "Simple Dungeon Key", "item", 7, "iron and certus quartz at the apparatus; Antechamber chests", "recipe", station=APP)
r(n("standard_key"), "Standard Dungeon Key", "item", 7, "Demon Realm chests and spawners", "keep", mech="none")
r(n("mine_entrance_key"), "Mine Entrance Key", "item", 8, "simple key, echo shard, diamond, brass at the apparatus (C10d, #404)", "recipe",
  station=APP,
  notes="Removed from Act 7 chests: the Mines are Act 8")
r(n("mine_key"), "Mine Dungeon Key", "item", 8, "the Foreman; Mines spawners", "keep", mech="none")
r(n("boss_key"), "Boss Key", "item", 8, "the Mines", "keep", mech="none")
for e, nm, act in [("daemonium_animaris", "Daemonium Animaris", 7), ("daemonium_corrodis", "Daemonium Corrodis", 7),
                   ("daemonium_cruoris", "Daemonium Cruoris", 7), ("daemonium_doloris", "Daemonium Doloris (and the Foreman)", 7),
                   ("daemonium_fervidis", "Daemonium Fervidis", 7), ("daemonium_glaciaris", "Daemonium Glaciaris", 7),
                   ("daemonium_ignis", "Daemonium Ignis", 7), ("daemonium_pestis", "Daemonium Pestis", 7),
                   ("daemonium_rancoris", "Daemonium Rancoris", 7), ("daemonium_voraxis", "Daemonium Voraxis", 7),
                   ("slime_vitae", "Slime of Vitae", 7)]:
    r(f"mob:{NV}:{e}", nm, "mob", act, "Demon Realm", "loot", skill="blades",
      notes="Demon trophies and raw demonite (cut) removed from the drops; vanilla drops kept" if e != "slime_vitae" else
      "The jar ships it no loot table, so it dropped nothing: it now drops slime balls at its smallest size, as the "
      "vanilla slime it extends does (neovitae:entities/slime_vitae, #1403)")
r(f"mob:{NV}:foreman", "The Foreman (empowered Daemonium Doloris)", "boss", 8, "Mine Entrance Key (Act 8)", "loot",
  notes="Treasure: nether star and standard key; upgrade tome, hellforged ingot and parts removed")
for e, nm, rep in [("necromancy_summon", "Undead servants (all four)", "Iron's summons"), ("blood_light", "Blood Light", "Ars Light glyph"),
                   ("blood_shield", "Sanguine Ward", TINK), ("throwing_dagger", "Throwing daggers", TINK)]:
    cut(f"mob:{NV}:{e}", nm, "mob", rep, "Comes from cut content")
r(f"loot:{NV}:chests/simple_dungeon/*", "Antechamber chests", "loot", 7, "Demon Realm", "loot",
  notes="Tau, gear, XP and cut items out; emeralds to beads by worth")
r(f"loot:{NV}:chests/standard_dungeon/*", "Endless Realm chests", "loot", 7, "Demon Realm", "loot",
  notes="Also lose mine entrance keys (Act 8)")
r(f"loot:{NV}:chests/mines/*", "Mines chests", "loot", 8, "Mine Entrance Key", "loot", notes="Emeralds to beads by worth; no gear, elytra or XP")
r(f"loot:{NV}:chests/foreman/treasure", "Foreman treasure", "loot", 8, "the Foreman", "loot")
r(f"loot:{NV}:entities/*", "Demon drops", "loot", 7, "Demon Realm", "loot")

# ============================================================ cut families (explicit rows with reasons)
WILL = "Life Essence as Resonance (one currency; magic-roots.md Draw)"
for g, nm in [("raw_spiritus", "Raw Spiritus"), ("base_spiritus_soul_*", "Spiritus essences"), ("spiritus_*", "Spiritus gems, crystals, shards, catalysts, gauge"),
              ("prismatic_spiritus_gem", "Prismatic Spiritus Gem"), ("raw_crystal_shard", "Spiritus Crystal"), ("raw_spiritus_*", "Raw crystal cluster and catalyst"),
              ("vas_maleficum", "Spiritus Crucible"), ("crystallarium_maleficum", "Crystallarium Maleficum"), ("spira_infernalis", "Spiritus Conduit"),
              ("spirit_*", "Spirit accumulator and cache"), ("animated_spiritus*", "Animated Spiritus"), ("hellfire_forge", "Hellfire Forge"),
              ("*_charge", "Explosive charges"), ("demon_lantern", "Demon Lantern"), ("blight_whetstone", "Blight Whetstone"),
              ("deus_shard", "Deus Shard"), ("sanguine_deus_block", "Sanguine Deus Block")]:
    cut(n(g), nm, "item", WILL, "Runs on Spiritus (Demon Will), a second blood currency")
for g, nm in [("sentient_*", "Sentient tools and armour"), ("lex_vitae", "Lex Vitae"), ("lex_vitae_in_hand", "Lex Vitae model"),
              ("soul_sword_active", "Sentient sword model"), ("training_bracelet", "Sentient Training Bracelet"), ("upgrade_tome", "Upgrade Tome"),
              ("*throwing_dagger*", "Throwing daggers"), ("revenant_plate", "Revenant Plate"), ("revenant_plating", "Revenant Plating")]:
    cut(n(g), nm, "item", TINK, "Gear is Tinkers (rule 6); Spiritus harvest went with Spiritus")
cut(n("*_anointment*"), "Anointments (all tiers)", "item", "Tinkers modifiers (silky, autosmelt, luck, smite) and Exile Core coatings (#63)",
    "Coatings duplicated; most are numbers")
for g, nm in [("alchemy_flask*", "Alchemy flasks"), ("*_catalyst", "Flask catalysts"), ("*_filling_agent", "Filling agents")]:
    cut(n(g), nm, "item", "exile_core:flask (#63)", "One brewing system")
for g in ("amethyst", "coal", "copper", "diamond", "emerald", "gold", "iron", "lapis", "netherite_scrap", "quartz"):
    cut(n(f"{g}_*"), f"{g} fragments, gravel and dust", "item", "Create crushing (materials family)", "Second ore multiplier")
for g, nm in [("demonite_fragment", "Demonite Fragment"), ("demonite_gravel", "Demonite Gravel"), ("hellforged_dust", "Hellforged Dust"),
              ("corrupted_*", "Corrupted dust"), ("plant_oil", "Plant Oil")]:
    cut(n(g), nm, "item", "Create crushing; smelt raw demonite", "Athanor ore chain")
for g, nm in [("athanor", "Athanor"), ("*_cutting_fluid", "Cutting fluids"), ("*_hydration_cell", "Hydration cells"), ("*resonator", "Resonators"),
              ("*_reverter", "Reverters"), ("furnacecell_primitive", "Primitive Fuel Cell"), ("component_frame_parts", "Frame Parts")]:
    cut(n(g), nm, "item", "Create washing, crushing and mixing", "Athanor and its tools")
for g, nm in [("tabula_vitae", "Tabula Vitae (alchemy table)"), ("alchemy_array", "Alchemy Array"), ("arcane_scribe_tool", "Arcane Scribe Tool"),
              ("array_*", "Array items"), ("reagent_*", "Sigil reagents"), ("tabula_spiritus", "Tabula Spiritus"), ("tabula_aetherea", "Tabula Aetherea"),
              ("tabula_vial", "Tabula Vial"), ("tabula_ampoule", "Tabula Ampoule")]:
    cut(n(g), nm, "item", APPR, "Station cut; sigils are assembled from a slate and their ingredients directly")
for g, nm in [("*routing_node", "Routing nodes"), ("routing_conduit", "Routing Conduit"), ("node_router", "Node Router"), ("master_core*", "Routing upgrades"),
              ("alternator", "Dungeon Alternator")]:
    cut(n(g), nm, "item", CREATE_LOG + "; redstone clocks", "Duplicates the carrier")
for g, nm, rep in [("teleposer", "Teleposer", "Create contraptions; Iron's ender school"), ("*teleposer_focus", "Teleposer foci", "Iron's ender school"),
                   ("blood_pearl", "Blood Pearl", "ender pearl"), ("incense_altar", "Incense Altar", "Altar tier sets the rate"),
                   ("blood_tank", "Blood Tank", "Create fluid tanks"), ("vitae_link", "Vitae Link", "the mana pool (crafting) and pipes (bridge)"),
                   ("orb_filling_link", "Orb Vitae Link", "Resonance Bridge body bar"), ("*sanguine_casing", "Sanguine casings", "Create mechanical crafters"),
                   ("sanguine_crafter", "Sanguine Crafter", "Create mechanical crafters; AE2 at Act 7"),
                   ("experience_tome", "Tome of Peritia", "no vanilla XP (rule 8)"), ("liquified_experience_*", "Liquified Experience", "Liquid Resonance"),
                   ("ethereal_mimic", "Ethereal Mimic", "Framed Blocks / Copycats"), ("weak_blood_shard", "Weak Blood Shard", "certus quartz (tier 4 capstone)"),
                   ("*_tau", "Tau fruit", "dungeon chest loot"), ("tau_oil", "Tau Oil", "dungeon chest loot"),
                   ("hellforged_parts", "Hellforged Parts", "Blank runes (rune maths cut)"), ("hellforged_sanguine_casing", "Hellforged Sanguine Casing", "Create mechanical crafters"),
                   ("demonite_trim_ingot", "Hellforged Trim Ingot", "no vanilla armour to trim"),
                   ("vitae_morsel", "Vitae Morsel", "food family meals"), ("bottled_spite", "Bottled Spite", "none needed"),
                   ("cinder_heart_fragment", "Cinder Heart Fragment", "coins and chest loot"), ("permafrost_core", "Permafrost Core", "coins and chest loot"),
                   ("animus_mote", "Animus Mote", "coins and chest loot"), ("tainted_flesh", "Tainted Flesh", "coins and chest loot"),
                   ("gore_clotted_fang", "Gore-Clotted Fang", "coins and chest loot"), ("hollow_gut", "Hollow Gut", "coins and chest loot"),
                   ("venomgland_sac", "Venomgland Sac", "coins and chest loot"), ("ectoplasmic_residue", "Ectoplasmic Residue", "coins and chest loot"),
                   ("blight_marrow", "Blight Marrow", "coins and chest loot"), ("frozen_marrow_shard", "Frozen Marrow Shard", "coins and chest loot")]:
    cut(n(g), nm, "item", rep, "Fed only cut chains or repeats a machine")
r(n("sulfur"), "Sulfur", "item", 4, "merged", "merge", rep="#c:dusts/sulfur", notes="One item per element; its recipes are off")
r(n("saltpeter"), "Saltpeter", "item", 4, "merged", "merge", rep="#c:dusts/saltpeter", notes="One item per element; its recipes are off")
r(n("blood_battery"), "Blood Battery", "block", 0, "no recipe (creative)", "hide", mech="none")
r(n("test_energy_block"), "Test energy block", "block", 0, "debug", "hide", mech="none")

# ============================================================ decor, book
r(n("*_path"), "Paths (wood, stone, worn stone, obsidian)", "block", 0, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", "keep",
  station="exile:masonry_table", notes="Decor now that the incense altar is cut")
# #2512: ids this glob places whose materials open later (act_audit.py --globs)
r('neovitae:obsidian_brick_path', 'Obsidian Brick Path', 'block', 7, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 7 (#2512)')
r('neovitae:stone_brick_path', 'Stone Brick Path', 'block', 6, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 6 (#2512)')
r('neovitae:wood_brick_path', 'Wood Brick Path', 'block', 5, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 5 (#2512)')
r('neovitae:worn_stone_brick_path', 'Worn Stone Brick Path', 'block', 7, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 7 (#2512)')
r('neovitae:obsidian_tile_path', 'Obsidian Tile Path', 'block', 7, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 7 (#2512)')
r('neovitae:stone_tile_path', 'Stone Tile Path', 'block', 6, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 6 (#2512)')
r('neovitae:wood_tile_path', 'Wood Tile Path', 'block', 5, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 5 (#2512)')
r('neovitae:worn_stone_tile_path', 'Worn Stone Tile Path', 'block', 7, "planks or stone; brick paths take the altar tier's piece (blank rune, glass, bloodstone; obsidian takes bloodstone too, #1083)", 'keep', station='exile:masonry_table', mech='datapack', notes='Split from neovitae:*_path: its materials open at Act 7 (#2512)')
r(n("guide_book"), "Scriptura Vitae (guide book)", "item", 1, "book + redstone", "keep", station="exile:workbench", mech="none",
  notes="Guide books stay until the Ledger (#45); vitae_guide.py drops its pages on cut content (#1366); paced: material-acts-2")
r(n("guide_book_open"), "Scriptura Vitae (open model)", "item", 0, "model id", "hide")
r(n("book"), "Book model", "item", 0, "model id", "hide")
r("mechanic:guide_book_chapters", "Scriptura Vitae chapters on cut content", "mechanic", "-", "removed", "cut", mech="datapack",
  rep="The Ledger (#45)", notes="vitae_guide.py overrides the book: every entry, page and chapter on cut content goes (#1366)")

# ============================================================ Modonomicon
r("mechanic:modonomicon_books", "Modonomicon book engine", "mechanic", 0, "-", "keep", mech="none", mod=MD,
  notes="Library for Scriptura Vitae (and other datapack books)")
r(f"{MD}:*", "Modonomicon base books and leaflet", "item", 0, "no recipe: books come from the mods that use them", "hide", mech="none", mod=MD,
  notes="Generic book items; each mod's own book item is what players craft")

sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
from ledger_rows import emit, render  # noqa: E402
sys.path.insert(0, os.path.join(ROOT, "tools/progression/generators"))
import hook_issues  # noqa: E402
status = emit(OUT, hook_issues.tag_text(render(COLS, rows, "\n"), OUT), f"vitae_ledger.py ({len(rows)} rows)")
if status:
    sys.exit(status)

if "--index" in sys.argv:
    import build
    idx = build.load_index(sys.argv[sys.argv.index("--index") + 1])
    last = {}
    for row in rows:
        for i in build.expand(row["item"], idx):
            last[i] = row
    for ns in (NV, MD):
        miss = sorted(idx["ids"].get(ns, set()) - set(last))
        print(ns, len(idx["ids"].get(ns, set())), "ids,", len(miss), "uncovered", miss[:40])
    if "--dump" in sys.argv:
        for i in sorted(last):
            print(i, last[i]["change"], last[i]["act"])
