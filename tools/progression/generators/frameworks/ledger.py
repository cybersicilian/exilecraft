"""Writes docs/progression/ledger/frameworks.csv (the fluids, gases and dyeing frameworks; 16th auditor).

    python3 -I tools/progression/generators/frameworks/ledger.py [--check]

This file is the source of frameworks.csv: edit a row here and regenerate, never the CSV alone. --check writes nothing
and fails when the CSV has drifted from it (#1293).

Rows use `mechanic:` and `fluid:c:<substance>` names that no other family uses, plus one unowned id
(`ftblibrary:fluid_container`), so they never override another family's row (later files win in build.py).
Changes to ids other families own are requests in docs/progression/families/frameworks.md.
"""
# RETIRED (2026-12-11, #1293, #3390): docs/progression/ledger/frameworks.csv is kept by hand now. Lanes edited it directly (verb notes, act audits,
# Rule 1 merges) without folding the edit back here, so check_folded.sh failed. Kept as a record of how the rows were
# first made; --force-overwrite runs it anyway (read the diff).
import os as _gos, sys as _gsys  # noqa: E402
_gsys.path.insert(0, _gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../.."))
from ledger_rows import retire as _retire  # noqa: E402
if __name__ == "__main__":  # importing it for its tables stays allowed
    _retire(_gos.path.join(_gos.path.dirname(_gos.path.abspath(__file__)), "../../../..", "docs/progression/ledger/frameworks.csv"), "generators/frameworks/ledger.py")
import os, sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..", ".."))
sys.path.insert(0, os.path.join(ROOT, "tools/progression"))
from ledger_rows import emit, render  # noqa: E402
OUT = os.path.join(ROOT, "docs/progression/ledger/frameworks.csv")
COLS = ["mod", "item", "name", "kind", "act", "gate", "station", "skill", "level", "change", "mechanism", "replaced_by", "notes"]

R = []


def row(mod, item, name, kind, act, gate, change, mechanism="none", replaced_by="", notes="", station="", skill="", level=""):
    R.append(dict(mod=mod, item=item, name=name, kind=kind, act=str(act), gate=gate, station=station, skill=skill,
                  level=str(level), change=change, mechanism=mechanism, replaced_by=replaced_by, notes=notes))


F = "frameworks"
# ---- fluids: one framework --------------------------------------------------------------------------------------
row(F, "mechanic:fluid_framework", "One fluid framework", "mechanic", 0,
    "Create's basin and spout at Act 0; pipes, pumps, tanks, valves, drains and the hose pulley at Act 1", "keep",
    notes="Create owns fluid transport and storage for Acts 0-6. Look variants (Create Encased casings, Connected's fluid "
          "vessel, Copycats' pipes) are the same blocks; Mixed Casing is cut (create-core). Every other mod's pipes, tanks, pumps and valves are cut "
          "(TFMG, Oritech pipes, AE2 sky stone tank, FramedBlocks tank, Diesel oil barrel, Create Stats and Power Grid "
          "pumps, Light Bulb valves, CelesTech pipes and tanks by hook)")
row(F, "mechanic:fluid_late_tier", "Later fluid tiers", "mechanic", 3,
    "Each later tier adds a verb, not a second network", "keep",
    notes="Act 3: Crafts and Additions' electric pump (FE in place of rotation). Act 7: AE2 fluid cells (remote, "
          "networked storage) and Oritech's machine fluid addon (fluid ports on its multiblocks) and its pump on "
          "finite oil springs (R1). No Oritech pipe or tank (its portable tank is a request to late-tech)")
row(F, "mechanic:fluid_units", "Fluid units", "mechanic", 0,
    "1 bucket = 1,000 mB = 1 cubic metre; a bottle 250 mB; an ingot 90 mB, a nugget 10 mB, a block 810 mB", "hook",
    mechanism="core-hook",
    notes="Every recipe in the pack already counts in mB (NeoForge FluidStack). The UI kit shows mB on every tank, "
          "gauge and tooltip (#35); no mod's own unit reaches the player")
row(F, "mechanic:fluid_tags", "Recipes name c: fluid tags", "mechanic", 0,
    "Any recipe that takes a fluid two mods make names #c:<substance>, never a mod's fluid id", "retag",
    mechanism="datapack",
    notes="data/c/tags/fluid/ in exile-progression (replace:false, every entry required:false). Outputs stay ids: a "
          "recipe makes the canonical fluid. Beware #c:oil: it holds Petrolpark's sunflower (cooking) oil as well as "
          "crude, so crude-oil recipes name #c:crude_oil")
row(F, "mechanic:fluid_portable", "Carrying fluids", "mechanic", 0,
    "Bucket (Act 0); Diesel Generators' canister, the one portable can (Act 1); AE2 portable fluid cell (Act 7)",
    "keep", notes="Sophisticated Backpacks' tank upgrade is the backpack's own slot (storage). Oritech's portable tank "
                  "and Create Stuff Additions' tanks are cut or requested cut")
row(F, "mechanic:molten_metal_framework", "Molten metals", "mechanic", 1,
    "Tinkers' molten fluids, 90 mB an ingot; Create pipes and tanks carry them", "keep",
    notes="One molten fluid per metal: Tinkers' (gear). Create Metallurgy and TFMG molten metals are cut; Create Big "
          "Cannons' bronze, steel and cast iron merge into #c:molten_*; Oritech's adamant, biosteel, duratium and "
          "energite have no other source and get c: tags. Seared and scorched tanks, drains, faucets and channels "
          "are the smeltery's own parts, not a second network")
row(F, "mechanic:finite_fluids_framework", "Finite fluids", "mechanic", 0,
    "Every fluid source is finite before Act 7", "keep",
    notes="World generation owns the switches (create-server.toml hosePulleyBlockThreshold = -1; water and lava source "
          "conversion off in exile-world). Listed here so the framework is in one place")

# ---- gases: fluids in the same framework --------------------------------------------------------------------------
row(F, "mechanic:gas_framework", "Gases are fluids", "mechanic", 3,
    "First gases from electrolysis and the mixer at Act 3 (ChemLib hydrogen, oxygen, chlorine)", "retag",
    mechanism="datapack",
    notes="No mod in the roster has a separate gas registry (no Mekanism chemicals). ChemLib, CelesTech, Oritech (steam) "
          "and the cut TFMG and Creating Space all register gases as fluids. So a gas is a fluid in Create pipes and "
          "tanks, tagged #c:gaseous and #c:<gas>. CelesTech's gas pipes and gas tanks are cut by its fork (late-tech hook)")

# ---- painting and dyeing -------------------------------------------------------------------------------------------
row(F, "mechanic:dye_framework", "One colour framework", "mechanic", 0,
    "The 16 vanilla dyes; every colour is a crafted dyed variant", "keep",
    notes="Three scales, each covering every 16-colour set: by hand in the crafting grid or at a station (each mod's "
          "dye recipe); a batch in a cauldron of dyed water (Amendments, which reads those same recipes); in bulk "
          "with an encased fan through dye fluid (Garnished dye blowing, catalyst #c:dyes/<colour>). Chipped variants "
          "take their colour from the dyed base block. Dyeable items (#minecraft:dyeable) dye in the grid")
row(F, "mechanic:dye_fluid", "One dye fluid", "mechanic", 1,
    "Create: Dragons Plus dye, mixed in a basin from dye", "keep",
    notes="#c:dyes/<colour> fluid tags (Dragons Plus fills them). It is the fan-dyeing catalyst. Garnished's mastic "
          "resin stays a resin, not a second dye fluid (request to food)")
row(F, "mechanic:undye_framework", "Clearing colour", "mechanic", 1,
    "Supplementaries' soap in the grid (by hand); Create fan splashing (in bulk)", "keep",
    notes="Soap's clear recipe works on any dyed item. Soap used on a painted block clears its paint and coats "
          "(#1555); Supplementaries' own soap cleaning of placed blocks stays off")
row(F, "mechanic:in_world_painting", "Painting placed blocks", "mechanic", 0,
    "Paint: a dye, a binder and a bottle; a tint of the 16 colours on any placed block of any mod; soap clears it",
    "hook", mechanism="core-hook",
    notes="#1554 (coverage spike, first), #1555 (build); docs/dyes.md Paint. Terraria's paint, held to Ian's rule that "
          "painting covers every mod consistently: built only when every way a block is drawn takes the tint (vanilla "
          "and Sodium meshers, block entity renderers, Create's Flywheel parts). Plus the Glow and Ghost coats. The "
          "partial systems stay off: Amendments' dye_blocks, Supplementaries' soap block cleaning, Dragons Plus "
          "dye-fluid contact, Oritech's machine paints, Tom's paint kit")
row(F, "mechanic:extra_dye_colours", "Colours beyond the 16", "mechanic", "-", "Not offered: see replaced_by", "cut",
    mechanism="datapack", replaced_by="the 16 vanilla colours",
    notes="Dye Depot, Dyenamics and Arts and Crafts are not in the pack, yet Dragons Plus, Create Connected, Garnished "
          "and Create Framed register their colours. Hidden by each owning family (requests)")
row(F, "mechanic:ae2_cable_colours", "ME cable colours", "mechanic", 7,
    "AE2's colour applicator and paint balls", "keep",
    notes="Kept as the one functional colour: it splits ME channels between neighbouring cables. Not a decor paint")
# settled exempt from the three dye scales (#955)
row(F, "mechanic:dye_in_place", "Dyeing a placed sail or nixie tube", "mechanic", 1,
    "Create's sails and nixie tubes and Bits 'n' Bobs' nixie boards and large nixie tubes: dye used on the placed block", "keep",
    notes="Settled exempt (#955): these sets have one item (create:white_sail, the nixie tube) and their colours are block "
          "states with no item, so the grid, cauldron and fan have nothing to make. The mod's own right-click is the only "
          "route and touches only these blocks, so it is not paint (mechanic:in_world_painting). Their "
          "fan recipes stay removed (tools/progression/fixup_datapack.py)")
row(F, "mechanic:loom_dye_route", "Banner patterns at the loom", "mechanic", 0,
    "A banner and a dye at the loom add a coloured pattern", "keep", station="exile:loom", skill="tailoring", level=1,
    notes="Settled exempt (#955): the loom lays a pattern on a banner, it does not recolour an item, so the three scales "
          "don't apply. A banner's base colour is its dyed wool (grid, cauldron, fan). The vanilla loom folds into "
          "exile:loom (#20)")
row(F, "mechanic:cooking_dye_route", "Dye as a cooking ingredient", "mechanic", 0,
    "Food that takes a dye in its recipe: Garnished's coloured mastic resins (compacting), Farm & Charm's biscuit (stove)",
    "keep",
    notes="Settled exempt (#955): the dye is an ingredient the station consumes, the same as any other input, not a "
          "recolour of a made item. Garnished's 16 mastic resins are made only by compacting (their station: the "
          "grid-or-station scale); they are food and a resin, not decor, and stay out of the dye catalyst tags")

# ---- canonical fluids (one row per substance two or more mods make) --------------------------------------------------
def fluid(sub, act, gate, change, canon, notes):
    row(F, f"fluid:c:{sub}", sub.replace("_", " ").capitalize(), "fluid", act, gate, change,
        mechanism="datapack" if change == "retag" else "none", notes=f"Canonical: {canon}. {notes}")


fluid("crude_oil", 7, "Oritech pump on finite oil springs (R1)", "retag", "oritech:still_oil",
      "Diesel's crude merges (create-power); TFMG's is cut. Oritech's oil added to #c:crude_oil")
fluid("heavy_oil", 7, "Oritech refinery", "retag", "oritech:still_heavy_oil",
      "TFMG's is cut. Diesel's asphalt mixing names Oritech's id; tag added")
fluid("diesel", 7, "Oritech refinery", "keep", "oritech:still_diesel", "Diesel's and TFMG's merge or are cut (R1)")
fluid("ethanol", 1, "Fermented in a basin (Diesel Generators)", "retag", "createdieselgenerators:ethanol",
      "ChemLib's bucket merges into it (request to materials); Crafts and Additions' bioethanol, Biomass and Mad Lab's are cut. "
      "ChemLib's fluid added to #c:ethanol")
fluid("plantoil", 1, "Pressed seeds (Diesel Generators)", "retag", "createdieselgenerators:plant_oil",
      "Garnished's peanut oil merges (request to food) and joins #c:plantoil; CA seed oil cut; Petrolpark's sunflower oil hidden")
fluid("sulfuric_acid", 3, "ChemLib route (materials)", "retag", "chemlib:sulfuric_acid",
      "Oritech's merges (its refinery makes it as a by-product; request to late-tech); TFMG's and Mad Lab's are cut")
fluid("hydrogen", 3, "Electrolysis (materials)", "retag", "chemlib:hydrogen",
      "CelesTech's gas merges into ChemLib's in the fork (late-tech); TFMG, Broken Bad and Creating Space hydrogen are cut")
fluid("oxygen", 3, "Electrolysis (materials)", "retag", "chemlib:oxygen", "Broken Bad and Creating Space oxygen are cut")
fluid("helium", 9, "Asteroids and CelesTech (late-tech)", "retag", "chemlib:helium", "CelesTech's gas merges in the fork")
fluid("nitrogen", 7, "Air separation (materials)", "retag", "chemlib:nitrogen", "")
fluid("argon", 8, "CelesTech", "retag", "chemlib:argon",
      "ChemLib's is hidden today; request materials to offer it at Act 8, else CelesTech's stays the argon")
fluid("liquid_hydrogen", 8, "CelesTech condenser", "retag", "celestech:liquid_hydrogen",
      "The cryogenic liquids (hydrogen, helium, oxygen, nitrogen) are a second state the condenser makes, its verb; "
      "c:liquid_* tags added")
fluid("gaseous", 3, "Any gas", "retag", "the gases above",
      "Marks every gas for the UI kit and Exile Core hazards (venting, suffocation)")
fluid("honey", 0, "Bees and bottles", "keep", "create:honey", "Tinkers' honey merges (request to gear); both already in #c:honey")
fluid("potion", 3, "Mixed in a Create basin (alchemy tab)", "retag", "create:potion",
      "Tinkers' potion fluid merges if its casting accepts #c:potion (request to gear); create:potion added to #c:potion")
fluid("slime", 1, "Melted slime (Tinkers)", "retag", "tconstruct:earth_slime",
      "Create: Things and Misc's slime merges (request to create-core); added to #c:slime")
fluid("dragon_breath", 8, "The End", "keep", "create_dragons_plus:dragon_breath",
      "Garnished's merges (request to food); both already in #c:dragon_breath")
fluid("dyes", 1, "Mixed in a basin", "keep", "create_dragons_plus:<colour>_dye", "See mechanic:dye_fluid")
fluid("molten_metals", 1, "Tinkers smeltery and foundry", "retag", "tconstruct:molten_*",
      "c:molten_* added for Tinkers' amethyst, clay, glass, obsidian, quartz, diamond, debris, slimesteel, queen's "
      "slime, cinderslime, knightmetal, steeleaf and porcelain, and Oritech's adamant, biosteel, duratium, energite")
fluid("molten_cast_iron", 1, "Tinkers smeltery", "keep", "createbigcannons:molten_cast_iron",
      "The only cast iron fluid until gear renames Tinkers' pig iron (request to gear)")
fluid("steam", 7, "Oritech refinery and boiler addon", "keep", "oritech:still_steam",
      "Create's steam engine boils water in place and has no steam fluid")

# ---- an id nobody owns --------------------------------------------------------------------------------------------
row("ftblibrary", "ftblibrary:fluid_container", "Fluid container (FTB Library)", "item", 0,
    "Library technical item", "hide", mechanism="none", notes="FTB Library's internal fluid item; no recipe, never offered")
for mod, item, name in (("examplemod", "examplemod:example_item", "Example Item"),
                        ("examplemod", "examplemod:example_block", "Example Block"),
                        ("ftblibrary", "ftblibrary:icon_item", "Icon item (FTB Library)")):
    row(mod, item, name, "item", 0, "Dev or test item a jar ships; never offered", "hide", mechanism="datapack",
        notes="Purpose audit group 4 (#1135): no source, no use")

# ---- dyes from plants and animals; wearable dyes (docs/dyes.md, #1532) ------------------------------------------------
row(F, "mechanic:dyestuff_animals", "Dyes from animal drops", "mechanic", 0,
    "One animal part in the grid makes one dye, two at Create's millstone (docs/dyes.md)", "recipe", mechanism="datapack",
    notes="#1533: 15 routes written by tools/progression/gen_dyes.py (blood sac, starfish, pollen, propolis, slime, "
          "scute, prismarine crystals, hemolymph, urchin, coral, seashells, snail shell); every colour has a plant and "
          "an animal source")
row(F, "mechanic:dye_slots", "Dye slots", "mechanic", 0,
    "Five slots by the vanity column, one per worn row; a dye there colours what is drawn in the row and is never used up",
    "hook", mechanism="core-hook",
    notes="#1534 (slots), #1535 (drawing). Terraria's dye slots; takes a plain dye or a wearable dye")
row(F, "mechanic:wearable_dyes", "Wearable dyes", "mechanic", 0,
    "A look on what a player wears, never a block or item colour; plain colour stays the 16 vanilla dyes", "hook",
    mechanism="core-hook",
    notes="#1532: 64 mordanted (alum Bright, green vitriol Deep, tannin Aged, nacre Lustre), blends of 2-4 dyes, 48 "
          "effect dyes over 18 programs (docs/progression/dyes.json)")
row(F, "mechanic:block_mordants", "Mordants on placed blocks", "mechanic", 0,
    "Alum, green vitriol or tannin used on a placed block of the 16 colours shifts it within them", "keep",
    mechanism="core-hook", skill="dyeing",
    notes="#985: alum lifts, green vitriol saddens, tannin browns (vanity/dye/Mordanting); one mordant per block, "
          "pays Dyeing (act_xp exile_core:mordant); no fading of unmordanted cloth (design-calls-dyes.md 19)")
row(F, "exile_core:wearable_dye", "Wearable Dye", "item", 0,
    "A plain dye and a mordant, two to four dyes, or a rare plant or creature part, with a glass bottle", "hook",
    mechanism="core-hook", station="exile:workbench",
    notes="verb: put in a dye slot: colours what the player wears in that row; #1534: one item, kind in the "
          "exile_core:dye_kind component (synced datapack registry); effect kinds take the act of their source (0 to 8)")
row(F, "exile_wilderness:cochineal", "Cochineal", "item", 0,
    "A chance when Blooming Nature's prickly pear cactus is broken or harvested", "hook", mechanism="core-hook",
    notes="#1533: scale insects, the red dyestuff (carmine)")
row(F, "mechanic:rare_dye_plants", "Rare dye plants", "mechanic", 0,
    "Eighteen rare flowers, one per biome, from the Wake (Act 0) to the End (Act 8); each is the key to one or two "
    "effect dyes", "hook", mechanism="core-hook",
    notes="#1536: Exile Wilderness blocks, placed by the biome tags exile_wilderness:dye_plant/<id>; stand-in biomes "
          "until the planned pack biomes land")
row(F, "exile_core:paint", "Paint", "item", 0,
    "A dye (or a coat's source), a binder (egg, honeycomb or plant oil) and a glass bottle", "hook",
    mechanism="core-hook", station="exile:workbench",
    notes="verb: used on a block: paints it; #1555: one pot, colour or coat in the exile_core:paint component, 32 "
          "uses; sneak-use paints nine, a pot in the off hand paints what you place. Waits on the coverage spike #1554")


if __name__ == "__main__":
    sys.exit(emit(OUT, render(COLS, R), f"frameworks/ledger.py ({len(R)} rows)"))
