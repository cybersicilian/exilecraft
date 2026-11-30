# Design calls from the progression ledger

> 2026-11-29: L_Ender's Cataclysm left the pack; calls about it below are void.

Every real choice the 15 family audits made that changes the game (not balance numbers). Each has the options, the
recommendation and the default already applied in the ledger and data pack. Change a default by editing that family's
ledger and generator. Collected from `families/*.md` on 2026-11-29; the family notes stay the source.

Ruled by Ian, 2026-11-29: **fission** is Oritech's uranium reactor. New Age's thorium reactor, fuel and thorium ore are cut (create-power ledger), and its heat pipe stays for the solar heating plate. This overrides the create-power and late-tech defaults below.
Rulings R1-R12 that settled cross-family conflicts are in `WAVE2.md`.

## bosses

1. **Reaches: dimensions or quadrants of the outer ring.** Settled by world generation (22df525): the Reaches are Act 10
   dimensions and the outer ring is the Outlands (Acts 7-9). Applied here: the Harbinger's factory is the Outlands' boss
   content; the four Reach gates may sit in its quadrants.
2. **Mowzie's boss gear: cut or keep as boss charms.** The ice crystal, Sol Visage, Earthrend Gauntlet and staves are each a
   unique verb. Options: (a) cut, carry each idea on as a Tinkers modifier (rule 6); (b) keep them as non-Tinkers boss
   trophies. Recommend (a). Default applied: cut, and the gear family is asked for the modifiers.
3. **Cataclysm accessories** (Belt of Beginner, Sticky Gloves, Blazing Grips, Berserker Soul Amulet, Ring of Grudged, Chain
   of Soul Binding, Vitality Ankh, Necklace of the Desert, Unbreakable Skull, Sandstorm in a Bottle, the Elokosa paws).
   They overlap the "our own accessories" plan. Options: (a) keep them as found accessories of their act in Curios slots;
   (b) cut them for ours. Recommend (a) until ours exist. Default applied: kept.
4. **Black steel and ancient metal.** Options: (a) merge into steel and bronze; (b) keep each as its own Tinkers material.
   Recommend (a): neither brings a verb. Default applied: merged (needs the materials family's tags).
5. **Terralith structures off.** #40 already says so; recorded here because it also drops Terralith's spires and glacial
   huts, which fit the look. Default applied: off; world generation may want a few back as our own ruins.

## computers

1. **Tool turtles take Tinkers tools.** CC makes its tool upgrades from vanilla diamond tools, which are cut (rule 6).
   **Decided (Ian, 29 Nov 2026): "work turtles; but genericized to tinkers tools".** Five pack upgrades (mining,
   felling, digging, farming, fighting) each take any Tinkers tool of that kind and keep the whole tool; a turtle hits
   with the tool's attack damage (TurtleToolDamageMixin). The crafting turtle stays cut with the crafting table
   (#170). #534
2. **The CC terminal is an allowed menu** (#38), like AE2's terminals; monitors are the in-world surface. Default applied.

## create-core

1. **Heated without a blaze.** Options: (a) a crafted coal-fired burner (empty burner + coal block); (b) a Core
   mixin that makes the lit (fire-only) burner count as Heated, fuelled. Recommend (a): data only, burns coal, and
   Superheated still needs a blaze cake from the Nether. Applied: (a).
2. **Experience nuggets.** Options: strip them; or turn them into a Resonance nugget. Recommend strip (Resonance is
   made by Arcana machines, not by crushing). Applied: stripped.
3. **Robo bees (Mobile Packages).** Options: cut with Oritech's drones; keep as local delivery. Recommend keep, capped
   to 256 blocks, at Act 4: physical, and trains stay the long-haul. Applied: keep, capped.
4. **Petrol's pneumatic tubes.** Options: cut (one item transport); keep as a Create-family carrier. Recommend cut.
   Applied: cut by config.
5. **The four striated stones.** Options: world generation places them as decor layers in the Act 1 ring (their
   crushing gives zinc, iron, gold and copper, so either keep that as an ore source in the ore table or strip it);
   or leave them unobtainable with their decor sets. Recommend placing them with metal crushing kept, owned by the
   ore table. Applied: left as is (rows at Act 1, no source).
6. **Create's table-cloth shops.** Options: keep (stock ticker shops, Act 4) beside Commons' shop counters; switch
   the shop use off; have Commons read them as counters. Recommend Commons reads them. Applied: kept.
7. **Gold gates the precision mechanism.** Arms, steam engines and speed controllers land at Act 2, not 1.
   Recommend keep (a new verb at the gold act). Applied: kept.
8. **Power Loader is cut, not budgeted (#72, 2026-11-29).** Ian: keep it only if needed. Options: the brass loader
   draws from a town or Outpost Deed chunk budget (a Commons hook into Power Loader); trains only; cut both. Applied:
   cut both. Create trains already run through unloaded chunks on the rail graph and their stations sit in kept towns
   or under deeds, and a loader on a contraption that never moves is a stationary loader. The jar can be dropped at
   the next manifest pass.

## create-power

1. **Drop three jars.** Power Grid, Better Motors and Create: Stats & Power have nothing left in play. Options: drop
   them from the roster, or keep them loaded with everything cut. Recommend dropping. Default applied: everything
   cut by data, jars still ship. (Advanced Electricity also can't be fetched by packwiz, #108; if it is dropped, CA
   still works alone, without fuses, pylons and lamps.)
2. **Wires after Act 7.** Options: CA overhead wire and the Oritech fork's cables are two carriers on one FE network
   (wire spans between buildings, cables inside them); or CA connectors stop being craftable once Oritech arrives.
   Recommend the first. Default applied: both stay, one network. Since #407 the cables inside buildings are the energy wires (Ender IO
   conduits, Act 3, `docs/wiring-conduits.md`), not Oritech's energy pipe, which is cut: CA overhead wire between
   buildings, energy wires inside them, one FE network.
3. **One combustion engine.** Options: Diesel Generators' engines (small, then modular) or TFMG's engine line. Recommend
   Diesel's (scales by building it longer, Create-native, burns any fuel by tag). Default applied: Diesel's kept at Act
   7; TFMG's cut by materials.
4. **Fission.** Options: New Age's thorium reactor (heat into Create boilers, stays on the rotation path), Oritech's
   uranium reactor (FE direct), or both as two fuels. Recommend New Age's at Act 8 and Oritech's cut or moved later.
   Default applied: New Age's kept at Act 8.
5. **Solar.** Options: New Age's solar heating plate (sunlight heats a boiler) or an FE panel (Advanced Electricity,
   Power Grid, Stats). Recommend the plate: it keeps sunlight lossy through the alternator. Default applied: the plate,
   at Act 7 with free power.

6. **One liquid-fuel generator at Act 7.** Options: Diesel's engine (rotation, works on contraptions, feeds the CA
   alternator) or Oritech's fuel generator (FE direct, burns oil, diesel, heavy oil, naphtha). Recommend Diesel's: it
   keeps fuel on the rotation path, so the alternator's loss applies. Default applied here: Diesel's kept; Oritech's
   generator left to late-tech (request 2).
7. **Oil refining (R1).** Oritech's refinery turns crude into heavy oil and heavy oil into diesel, so it is the one
   refinery; Diesel's distillation stays cut and gasoline is cut (Oritech makes none). Asphalt is Diesel's, bound with
   Oritech heavy oil.
8. **JEI beside EMI for Create Horse Power (#338, 2026-11-29).** Modrinth lists JEI as a required dependency of Create
   Horse Power; its `neoforge.mods.toml` requires only Create and it has no JEI plugin. JEI is in the pack anyway
   (`pack/ROSTER.md`, Core): EMI hides JEI's screens and reads its plugins, so ~30 JEI-only mods show in EMI. One mod
   per job holds: EMI is the one recipe viewer the player sees, and JEI is a plugin source, not a second viewer.
   Applied: no new mod, nothing to settle with Ian. The Horse Crank keeps its own verb among rotation sources: power
   with no water, wind or fuel, from a fed draft animal on a laid path (Act 1).

## decor

1. **One way to copy a block's look.** FramedBlocks, Copycats+ and Create's own copycat step and panel all do it
   (Create: Framed does not: it is coloured framed glass and cardboard). Options: (a) FramedBlocks for every
   decorative shape, made at the carpentry bench from planks (the design's "carpentry bench: frames"), and Copycats+
   kept only for what FramedBlocks can't do: copycat cogwheels, shaft and fluid pipes that still work as Create parts,
   and the walk-through ghost block; (b) Copycats+ only (Create's zinc look, Act 1), FramedBlocks cut, losing its
   slopes, corners and prisms; (c) Copycats+ first, FramedBlocks only for missing shapes (two items for one job in
   many shapes). Recommend and applied: (a).
2. **Dreams & Desires' superheated "seething" fan.** It turns crushed ore into 1.25 to 1.75 ingots: a second ore chain.
   Options: cut it (applied: one chain, Create's crush-wash-smelt then Oritech's later steps), or make it the Act 4
   Blazing tier of that one chain with the same yields as washing. Recommend cut.
3. **Interiors chairs beside Handcrafted chairs.** Kept because they are Create seats that ride contraptions and
   trains. Option: hide them and leave Create's plain seats for contraptions. Applied: keep.
4. **Macaw's Paths and Pavings beside Stoneworks' pavers and Chipped's stone variants (#594).** Eleven paving
   patterns per stone with path, slab and stairs forms, against one paver per stone. Options: keep both (different
   patterns), or hide Macaw's pavings for Stoneworks'. Applied: keep.
5. **Macaw's metal candle holders and chandeliers beside Supplementaries' candle holders and rope chandeliers (#594).**
   Applied: keep both, at the forge. Option: hide Macaw's.
6. **Macaw's one-way glass beside FramedBlocks' one-way window, and Macaw's street lamps and ceiling lights beside the
   Light Bulb addon's (#594).** Applied: keep. Options: hide Macaw's one-way glass and pane; hide Macaw's street lamps
   (the addon's run on Create power).
7. **Macaw's Holidays: seasonal or gated (#570).** Applied: gated like the rest, at the station of its material, by its
   inputs' act (most of it Act 0); nothing is limited to a season.

## fauna

1. **Quackling trades.** Duckling's quackling, a fisherman duck in swamps, trades in emeralds, which the pack cuts. Options: a general Core hook that turns any mod merchant's emerald trades into coins; cut the quackling. Default: keep it, with the hook pending (#640).

## food

1. **Knives become Tinkers daggers.** Options: keep FD knives as kitchen tools (not weapons); cut to the dagger. Recommend
   cut (rule 6; a dagger is the knife). Default applied: cut, dagger tagged as a knife. Needs the gear family's tag.
2. **Dough is Create's.** Options: keep FD hand dough (wheat + water, Act 0); merge into Create dough (flour, millstone).
   Recommend merge (one dough; the millstone is cheap and hand-cranked). Default: merged; Act 0 bread is vanilla's.
   R11 keeps both bread routes (Create dough and three wheat) for now as a call for Ian.
3. **Zultanite generator.** Options: keep extruding as a decor generator; replace with finite compacting. Recommend keep
   (it is Create's cobblestone generator for a dye palette) and strip every resource it could become. Default: kept.
4. **Garnished's Create cider and hot chocolate as automation of FD drinks.** Options: two recipes per drink (kitchen
   pot and Create mixer) or one. Recommend both (the mixer is the Act 3 rung of the same drink, like a press for a
   crafting recipe). Default: both, bottling into the FD item.
5. **Cafe effects.** Options: config minimum now and strip later; keep caffeine as a stamina verb. Default: duration 1
   and the strip hook; caffeine-as-stamina left for Core.

## gear

1. **Slime-island materials.** HANDOFF (28 Nov) says "Tinkers slime metals cut"; the newer Materials tab says the islands
   and their materials stay. Options: keep, or cut slimesteel, queen's slime and cinderslime. Recommend keep (the slime
   bosses tie into them). Applied: kept.
2. **Twilight metals.** The tab cuts every unlisted material, but the roster says Twilight's metals become Tinkers
   materials. Recommend keep the four. Applied: ironwood, steeleaf, knightmetal, fiery kept at Act 5.
3. **Feather.** Not on the tab, but arrows need fletching. Recommend keep (or list leather fletching). Applied: kept.
4. **Area tools beside Ultimine.** Options: cut the vein hammer only, or also the sledge and excavator (3x3).
   Recommend cut only the vein hammer: veining is Ultimine's, and 3x3 is a tool trait. Applied: vein hammer cut.
5. **Smeltery alloying at Act 1.** The tab opens the alloy tank at Act 4, but Create's mixer makes brass at Act 1.
   Options: lock alloying (hook 4), or let the smeltery alloy the same recipes from Act 1 as a second machine.
   Recommend lock. Applied: data unchanged, hook recorded.
6. **ParCool's own tree until the Agility hook.** Options: keep it (a second progression for a while), or unlock all
   moves now. Recommend keep. Applied: kept.
7. **Lure modifier input (wave 2).** Cheese is cut. Options: spider eyes, a raw fish, or cut Lure. Applied: 3 spider eyes.
8. **Ender-geode knightmetal (wave 2).** Options: cut the cluster, or keep it as late knightmetal. Applied: kept at Act 8.

## late-tech

1. **Which mod owns space.** (a) Cosmonautics owns crewed rockets, orbit and the Moon; CelesTech owns uncrewed missions,
   star power, implants and the Cannon; Creating Space is cut. (b) Creating Space owns rockets and three planets; cut
   Cosmonautics. (c) Cosmonautics rockets fly to Creating Space's planets (fork work in both). **Recommend and applied:
   (a)**, since it keeps one vehicle family and the map's "Orbit and the Moon".
2. **When Oritech opens.** Act 7 (Materials tab, Audit, the family brief) or the Multiblocks table's Act 3 pulverizer
   and foundry. **Applied: Act 7**; Acts 3-6 processing is Create's. The Multiblocks table should change.
3. **One Stellar Cannon.** CelesTech already ships a Stellar Cannon that breaks stars for matter. Make it ours (the fork
   adds firing the four keys) or build ours and rename CelesTech's. **Applied: one cannon, CelesTech's.**
4. **When implants start.** With Oritech's augments cut, nothing fills the design's Act 7 implants, and CelesTech's
   tier I recipes need stellar parts (Act 9). Keep Act 9, or rewrite tier I to Act 8 materials. **Applied: Act 9.**
5. **Breathing in vacuum.** CelesTech's hermetic seal implant or a Tinkers respirator helmet. **Applied: the implant**
   (Tinkers' respirator stays for toxins).
6. **Two endless-ore systems.** Oritech's deep drill (its recipe needs duratium, so Act 8) and Create: Ore Excavation
   (Hardmode). Keep both, make Oritech's nodes the Ore Excavation veins, or cut one. **Applied: both at Act 8**, with
   nodes free of surface ore; recommend one.
7. **The PEM electrolyzer.** CelesTech ships one (Act 8); the Materials tab planned one in the Oritech fork at Act 7.
   **Applied: CelesTech's is the PEM tier**; the fork need not build one.
8. **Fission: Oritech's uranium reactor or New Age's thorium reactor** (new in wave 2, with create-power).
   create-power recommends New Age's at Act 8 and Oritech's cut or moved later. The Materials tab and the Audit put
   Oritech's reactor at Act 8, and its uranium and particle accelerator hang on it. Options: (a) both, two fuels at Act
   8 (thorium heats boilers, uranium makes FE); (b) New Age only, cut Oritech's reactor and uranium; (c) Oritech's at
   Act 9. **Applied: (a), left as is**, so nothing is cut before the coordinator rules.
9. **Oritech's superconductor** (#407, open). With the energy pipe cut, the FE cables are the energy wires (Act 3,
   10,000 FE/t) and Oritech's superconductor (Act 8, 4,194,304 FE/t), which the accelerator ring, core 7, the particle
   collector and motor, the shrinker and the overcharged crystal also take as a part. Options: (a) keep it as Oritech's
   late cable; (b) make it a faster energy wire tier (a second conduit JSON per colour); (c) keep it only as a crafting
   part and give the late cable a new verb (rule 2 asks for a verb, not a number). **Applied: (a), left as is.**

## magic

1. **Spell levels.** Iron's spells have levels set by ink rarity, which is "a stronger copy" (the Magic tab says a later
   wand casts a different spell). Options: keep Iron's levels, gated by ink tier per act; or flatten every spell to one
   level and let ink tier decide which spells can be written. Recommend flattening once the spell id list exists.
   Default applied: levels kept, ink tiers on the act ladder, scroll merging off.
2. **Mithril.** Options: an Act 6 deep ore with a materials row; or cut and fold into silver now and Resonium later.
   Recommend cut (Resonium is already the root of Arcana). Default applied: cut, ore feature off, recipes to silver
   and platinum.
3. **Mechanical grindstone grinds mobs.** It disenchants into Liquid Resonance (a fair, finite loop) but also damages
   mobs, which is a mob grinder before Act 7. Options: Act 4 as is; Act 7; or a Core hook that stops grind damage on
   mobs before Act 7. Recommend the hook. Default applied: Act 4, no XP drops from kills.
4. **Iron's accessories as stand-ins.** Kept ward, visibility, expulsion and loot rings stand in for the Magic tab's verb
   accessories until ours exist; number rings are cut. Recommend reskinning the kept ones as Magic tab accessories rather
   than adding new items. Default applied: kept as is.
5. **Enchanted-book printing.** Off for the whole game (config is global). Option: allow from Act 7 through a hook.
   Default applied: off.
6. **The act-by-act pass** (2026-11-29, #368): early focus crystals, the school list, the Starmoss wand moved to
   Act 2, Ars Nouveau dropped from Act 6, a smaller completeness rule, the Hedge mage, Act 9 implants and Reach schools.
   Each is in [magic-by-act.md](magic-by-act.md). Default applied: none. These change the design document, so they
   wait for Ian.
7. **Mithril and pyrium in the congruency audit** (#545). Iron's mithril ore, raw mithril and pyrium ingot have no
   smelting, blasting or nugget/block recipes, which the audit flags against their `#c:` siblings. Options: (a) give
   them the shared paths by data (smelt raw mithril, storage blocks, pyrium nuggets); (b) classify them in the audit.
   Decided (b): mithril is cut (call 2), so adding paths would revive a cut material and a second silver; pyrium is the
   Echo of Tyros' loot-only trophy metal (materials: it stays an Iron's item and does not merge), and a nugget or block
   would only be a stat-free storage form with no verb (rule 11). Applied: two documented exceptions in
   `data/exile_core/exile/congruency/pack.json`. If pyrium ever gets a materials row, drop its exception and give it
   the paths.

Unverified: `priestHouseWeight = 0` (its allowed range isn't printed in the config); the effects of the kept loot-only
accessories (betrayer signet, wicked bone ring, lurker ring, warding amulet, resonance charm) are assumed to be verbs.

## ars, botania, vitae (the Resonant Art, #382)

The three families joined on 2026-11-29 under one design, [magic-roots.md](magic-roots.md). Each family's calls, with
the defaults applied, are in its notes:

- [ars.md](families/ars.md#design-calls-default-applied): infusion costs at one tenth of the fixed rate; six more
  glyphs cut; warp portals and the planarium cut; kept apparatus recipes and the Drygmy cost no Source until #384;
  the infinite rituals moved to Act 7.
- [botania.md](families/botania.md#design-calls-each-with-the-default-applied): rune catalysts dropped on the
  apparatus; a terrasteel nugget is the Act 6 elven gate; the kept functional flowers and lenses; the Cirrus Amulet
  kept.
- [vitae.md](families/vitae.md#design-calls-default-applied): the Demon Realm reached through two stand-in rituals
  until Ars' brazier can open it; altar tiers 4 and 5 take certus and platinum, not dungeon drops; slates in the pool
  from Act 3; the kept sigil list.

## materials

1. **Foundry overlap.**
   - Options:
     - (a) Tinkers smeltery and foundry plus the Create mixer as its Create tier.
     - (b) Create Metallurgy's foundry as the Create tier.
     - (c) Both.
   - Recommend (a): Metallurgy repeats both the melt-cast verb and the mixer's alloying, and brings a third steel and
     coke.
   - Default applied: Create Metallurgy cut wholesale.
2. **TFMG's scope.**
   - Options:
     - (a) Keep only concrete, coke, refractory, cast iron, lead, metal decor and smokestacks; cut oil, refining,
       engines, electricity and guns.
     - (b) Also keep the pumpjack and distillation tower as the Act 7 Create-tier oil line.
   - Recommend (a): Oritech owns oil at Act 7, Diesel owns engines, and Crafts & Additions owns electricity. (b) is the
     alternative if the Oritech fork drops oil.
   - Default applied: (a).
3. **Broken Bad and Mad Lab.**
   - Options:
     - (a) Cut every item and recipe, and drop both jars.
     - (b) Keep the reagents.
   - Recommend (a): ChemLib plus the Core flasks cover chemistry and effects.
   - Default applied: everything cut and every recipe removed.
   - The createbb jars: **4.1.0 survives** if either mod is kept, since Mad Lab is built for it. Remove 1.1.3 in either
     case.
4. **Chromatic Return.**
   - Options:
     - (a) Keep only refined radiance (Act 7) and shadow steel (Act 8), as Create's own items, made in the mixer.
     - (b) Cut entirely.
   - Recommend (a): they give Create's decor casings an act.
   - Default applied: (a).
5. **Aluminium act.**
   - Options:
     - (a) Act 9, from space ores.
     - (b) Act 5, from bauxite.
   - Recommend (a): the material table has no Earth bauxite, and the bauxite family is cut.
   - Default applied: Act 9.
6. **Cobalt ingot.**
   - Options:
     - (a) ChemLib's, by the one-element rule.
     - (b) Tinkers'.
   - Recommend (a). Tinkers recipes are unified by AU either way.
   - Default applied: ChemLib's ingot, with the ore and raw from Tinkers.
7. **Industrial iron.**
   - Options:
     - (a) Fold it into cast iron.
     - (b) Keep it separate.
   - Recommend (a): both are "iron, worked", and two would need two recipes.
   - Default applied: (a), by tag substitution.

## nature

1. **Redwood and Dynamic Trees.** Our redwoods grow 1x1 to 7x7 trunks from GregTech-style squares, and elders are
   hollow with rooms and loot. Dynamic Trees tops out at 3x3 trunks. Options: (a) young and mature redwoods become a
   Dynamic Trees species (1x1 and 3x3), great and elder stay ours as landmark trees, with Core's per-tree felling for
   them only; (b) all redwoods stay ours, felled by Exile Wilderness' own code (a second felling system); (c) all
   redwoods become Dynamic Trees (elders lose their size and rooms). Recommend (a). Default applied: nothing changed;
   redwood stays as Exile Wilderness has it, listed as a gap.
2. **Ore bees.** Cut outright now (default applied), or keep the species in the data and gate them at Act 7 as the
   design's "few Resonant bees" allow. Recommend cutting now and adding one Resonant line in the fork.
3. **The apiary's act gate.** Silver (Act 2, applied) as a stand-in for the Royal Comb. Recommend the Royal Comb once
   Frontier ships the Thrummother.
4. **The Lepidopterist's Book** (Bok's Banging Butterflies, #314). Rule 4 hides guide books, but this one is the bug
   collection log: it fills in as you catch and study species at the microscope. Options: (a) keep it as the log;
   (b) hide it and log species in the bestiary. Recommend (a), since it needs no new Ledger page. Default applied: kept.

## quark

1. **Quark's new stones without Quark's generation.** Options: (a) let Quark keep placing jasper, shale, permafrost and
   corundum as now; (b) switch it off and let world generation place them in the rings; (c) cut them. Recommend (b):
   world generation owns where stone goes and can put jasper in the arid ring and shale under cold villages. Default
   applied: (b), with hook rows; until world generation acts they are unobtainable in survival.
2. **Quark's crate as the Act 0 wooden crate.** Options: (a) cut it (Act 0 items in chests, the stockpile for blocks);
   (b) keep it with a small capacity (say 54 items) as the Act 0 crate and a later bigger one. Recommend (a) until the
   storage ladder's crate exists. Default applied: (a).
3. **Supplementaries' clock and wind vane** sit in its redstone section. Options: cut with the rest, or keep as decor.
   Default applied: keep as decor (they show time and wind; their redstone output is harmless until wiring).

## storage

1. **AE2 and MEGA cell tiers.** Options: keep every byte tier; or one cell per verb. Recommendation and default: one per
   verb. 1k item cell (networked items), 4k Resonium cell (also holds blocks), 1k fluid cell, MEGA bulk cell (one type,
   no limit, compression). 16k-256k and every MEGA sized cell merge; crafting CPUs grow by building more 1k blocks.
2. **Storage Drawers density tiers.** Options: keep seven multiplier tiers, cut all, or keep a few tied to Resonium
   products (Ian's #76 wording). Default: three (I Resonium salts at Act 3, II echo at Act 6, III certus at Act 7).
   Density earns its place because floor space is the cost of storing blocks.
3. **Backpack tiers and size.** Options: six vanilla tiers with Sophisticated's large slot counts; or four tiers on the
   design's inventory steps. Default: four (Act 1, 4, 7, 9) with 9/18/27/36 slots and 1/2/4/6 upgrade slots, so the
   player's 18 plus the backpack hits the design's 27/36/45/54. Stack upgrades cut as numbers only.
4. **One accessory pool.** Options: Curios' per-type slots from each mod (ring, necklace, spellbook...), or one generic
   pool of 3 growing to 6 plus the back slot. **Decided (Ian, 29 Nov 2026): the generic pool.** Every mod's accessory
   goes in the pool with no retagging (Exile Core's `exile_core:pool` validator), the per-kind slots are taken off the
   player by data (`tools/accessories/gen_slots.py`), packs and wings keep the back slot, Iron's spellbook keeps its
   own, and armour slots take armour only. See docs/accessories.md.
5. **ExtendedAE's bigger machines.** Options: cut them as stat tiers, or keep them as the Hardmode faster tier (the
   audit allows a second machine that runs the same recipe faster). Default: keep at Act 8, except the extended drive
   (density beats floor space) and the extended assembler (the Assembler Matrix is the one faster assembler).
6. **Portable stations in backpacks** (anvil, smithing, stonecutter, Chipped benches). Default: cut, so work happens at
   physical stations; only the crafting upgrade stays, sized by `CraftGrid` (#96).

## twilight

1. **Which act opens the portal, and with what.** Options: Act 3 (early side dimension); Act 4 after the Foundry Keeper;
   Act 5 beside the Overworld bosses. **Recommend and applied: Act 4.** Both gates are needed: the Keeper kill (advancement)
   and a Scorchsteel ingot in place of the diamond. TF's Naga and Lich are the Act 4 on-ramp, and its later bosses run beside Acts 5-7.
2. **Cross-locks with our bosses.** Options: TF's own chain only; plus the Warden for the Act 6 zones and the Wither for
   the Act 7 zones. **Applied: the cross-locks**, so that TF's late zones cannot outrun the main ladder.
   The cost: a group that loves TF waits on the Warden before it can go on in TF.
3. **The magic tree cores.** Options: keep them; off; off until Act 7 through a Core hook. **Applied: all four off.** Recommend
   leaving them off. If one comes back, the time core at Act 7 is the least harmful.
4. **The traveller's gear.** Options: keep it as an Act 5 accessory line; fold it into the magic accessories, draughts and perks.
   **Applied: kept as a hook**, with the XP-bottle repair removed. Recommend folding it in, since its verbs (double jump, glide,
   water walk, night vision) already belong to other pack systems.
5. **The charms of life against the totem of undying.** **Applied: the charms are cut** in favour of the totem. If the vanilla family cuts the
   totem, the charm of life is the better-themed one to keep.
6. **Hollow hill ore stalactites.** Options: remove them all, under a strict one ore table; keep them as finite structure treasure.
   **Applied: kept, without diamond and emerald.** They are TF's signature and finite.

Unverified: whether the questing ram places its reward-block table as blocks (if it does, the coin entries do nothing);
what the pocket watch and mystic crown do; and whether Every Compat's TF module covers every mod listed above. None of the files
have been loaded in a game yet.

## vanilla

1. **When trial chambers open.**
   - Options: Acts 1-2 (they're shallow and found early); Act 3 (breezes and wind charges as that act's verb); Act 5.
   - Recommended and applied: Act 3, ominous vaults Act 5.
2. **Respawn anchor.**
   - Options: keep at Act 5 as a Nether respawn point; or cut it, so only beds and cryopods set your respawn.
   - Applied: keep. Frontier already honours anchors, and Power Loader and Oritech recipes use it.
3. **Rails and minecarts.**
   - Options: keep at Act 1 as the track Create's cart contraptions run on; or cut them for one vehicle family (Exile
     carts, then Create trains at Act 5).
   - **Decided (Ian, 29 Nov 2026): keep.** A cut was made and undone the same day ("We like minecarts").
4. **Ender chest.**
   - Options: Act 8 with a shulker shell; or cut it, since dimensional storage is Act 9.
   - Applied: Act 8.
5. **Beacon.**
   - Options: keep its speed and haste buffs at Act 7; or cut them as stat buffs that break "verbs, not numbers".
   - Applied: keep. A built pyramid is an in-world verb. Revisit if the buffs read as stat padding.
6. **Vanilla cobblestone generator** (flowing lava meeting water).
   - Options: allowed; or blocked, so Create's is the one.
   - Applied: allowed. The lava source itself is finite.
7. **Stronghold loot act.**
   - Options: Act 4, when eyes of ender open; or Act 7, when the End path opens.
   - Applied: Act 4, since strongholds are found by accident early.

## vehicles

1. **Jetpack and glider against Tinkers wings.** Options: keep both with their own verbs; cut both (wings only);
   keep only the glider. Recommend and applied: keep both. The glider rides updrafts and can't climb (it is the
   Tailoring 70 perk "Glider"); the jetpack is a builder's hover pack capped at 8 blocks above ground (Act 4, steel);
   wings are true flight. The netherite jetpack is cut.
2. **Balloons before airships.** Options: hot-air balloons at Act 4 and levitite airships at Act 8; or all lift at
   Act 8 as the design's vehicle table says (and cut envelopes and the burner, since two lift systems at one act is
   one job done twice). Recommend and applied: balloons at Act 4 (fuelled, slow, polluting), levitite at Act 8
   (fuel-free, holds altitude); the steam vent is cut.
3. **Railways Untold.** It lays track from spawn (the Foundry's Wake Hall, inside the 512-block exclusion) across the
   act rings, clears 3 by 6 blocks along it and gives a free train at Act 0. Options: drop the mod; re-enable it as
   the old order's derelict lines (no train, starting outside the exclusion, stations at Commons villages, so the
   coach stops' rail links run on it, after a Lens tour); keep it off. Recommend: the derelict-lines version once
   world generation agrees. Applied: generation off.
4. **Track Map** serves a web map of the rail network on port 3876, outside the game, where maps are the Ledger's
   job. Options: drop the mod; keep it as a server-side dispatcher page. Recommend: drop. Applied: disabled.
5. **Artillery from Act 3, not Act 1.** Cast iron is an Act 1 metal, but every cannon now needs a bronze mount or
   carriage, so artillery opens with base defense and pollution raids at Act 3. Option: Act 1 log and cast-iron
   cannons for early defense. Applied: Act 3.
6. **Horseman's horn is the Herder's whistle (#337, 2026-11-29).** Options: leave the Copper Horn ungated; gate its
   recipe; gate binding a horse to it. Applied: binding needs Herder: Training (Farming 70), through Exile Core's
   generic `exile/perk_uses` table (an item use that needs a perk, refused with a puff of smoke); the recipe ships as
   it is, so anyone can carry and toot a horn but only a trained herder's horse answers.

## depths

1. **The Heart of the Deep is the Echo Heart.** Deeper and Darker adds the Heart of the Deep to the Warden's drops, and it
   lights the Otherside portal. Options: (a) it *is* rung 6's core, renamed in the style pass; (b) a separate Echo Heart
   core beside it. Recommend and applied: (a), so one item is both the core and the key.
2. **Captain Cornelia is an Act 5 Overworld boss, not a rung.** Act 5's rung is "the Overworld bosses", so she sits
   beside Frostmaw and the Dead King and is not on the Recurrence ladder. Option: give the oceans a rung of their own.
   Applied: not a rung.
3. **Aquamirae's names (licence).** The Obscuria Modding License forbids presenting the mod under another name. The
   pack's rename rule therefore applies to in-game item and mob names in our resource pack only, and the mod list and
   credits keep "Aquamirae". Applied: no rename yet; the style pass does it this way.

## food and camp: Rustic Delight, Healing Campfire, Crops Love Rain, Scholar (#605)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass (AGENTS.md, "Boot tests paused"). Defaults
applied by config; the boot check is deferred to #632.

1. **Rustic Delight keeps its bell peppers, pancakes and cheesecakes, and turns off its coffee, cotton and calamari**
   (rule 1). Create Cafe owns coffee, and HerbalBrews brews it too. Cotton only made string, paper and canvas, and
   each of those already has its own way. Squid already drop calamari through Alex's Mobs Continued Delight.
   Villager and wandering trader trades are off (rule 8), and so are its potions (no brewing stand).
   `pack/config/rusticdelight-common.toml`. Option: bring cotton back if a later system needs a farmed fibre with a
   verb of its own. The food ledger rows (calories, station, act) are still owed (#605).
2. **Healing Campfire is the camp's rest verb:** regeneration I within 6 blocks of a *lit* campfire (shipped: 16).
   It heals passive mobs as well. Exile Core's campfires burn their fuel down and go out in rain, so the fuel is
   what the healing costs. Soul campfires work the same way. `pack/config/serilum/healingcampfire.json`.
3. **Crops Love Rain is kept as shipped:** crops under open rain get extra growth ticks. It is the "wet" side of the
   planned per-crop rainfall bands (#21). Revisit when those bands land, so that rain growth and irrigation (#475)
   don't stack past the band.
4. **Scholar is kept as shipped.** It adds no items or recipes, only the book screens, book dyeing, and mobs that now
   and then carry or drop a book. Its verb is writing and reading books. The guide books are untouched (the Ledger
   replaces those).

## mods added 2026-11-29 (WATUT, Macaw's, Cull Leaves, Crafting Tweaks, Double Doors, Immersive Melodies, Ocean's Delight, Explorify, MVS)

Ian asked for each of these by name; the calls below settle how they fit the rules. Defaults are applied.

1. **Connected textures are Athena's, not Continuity's.** Continuity has no native NeoForge build (its NeoForge jar is
   the Fabric mod wrapped for Sinytra Connector). Ian chose Athena, already in for Oritech and Chipped: our blocks get
   `athena:ctm` blockstates, and OptiFine-format resource packs won't connect.
2. **One leaf culler: Cull Leaves.** More Culling stays for item frames, paintings, signs, rain and beacon beams, with
   its leaves mode at `DEFAULT` (vanilla), so the two never cull the same faces (rule 1).
3. **One way to open double doors: Double Doors.** Quark's "Double Door Opening" tweak is off (`quark-common.toml`,
   quark ledger row).
4. **Immersive Melodies plays the Bard's songs; Tinkers still builds the instruments.** Rule 6 and combat-classes.md
   ("every instrument is a Tinkers build") hold. Its trumpet and lute are `hook` rows that stand in for the Exile
   Tinkers Brass horn and Lute (#542); the other nine instruments are gated voices of the same two verbs (calls,
   held songs). Nothing is Act 0: Ian cut the Hide drum so Performance starts at Act 1. Metals by role: brass for
   calls (brass is the instrument metal), steel strings for held songs. **Ian's call, open:** what the nine extra
   voices become once the horn and lute exist (#576).
5. **Ocean's Delight is the sea's kitchen.** Kept, verb: cooking the catch. Act 1 at the kitchen like Farmer's
   Delight; fugu needs Cooking 15 (a poisonous fish prepared); guardian dishes are Act 5 (guardians live only at ocean
   monuments) and the Elder Guardian's are its Act 5 trophy feast (Warm Belly). Nutrition in
   `exile/foods/oceansdelight.json`.
6. **Kept with one verb each:** WATUT (see what other players are doing), Crafting Tweaks (rearrange a crafting grid;
   bought cells must stay locked, #571), Explorify and Moog's Voyager Structures (places to find; spacing and overlap
   with the other structure mods is #569). The ten Macaw's mods are settled in the decor ledger (#570).

## XP costs paid in Resonance (#142, Exile Tinkers `bridge/ResonanceCosts`)

1. **The body's bar pays, not a tank.** A paid screen (`#exile_tinkers:resonance_paid`: the enchanting table, anvil,
   Apotheosis reforging and augmenting, Apothic Enchanting's table) lends the levels the player's Resonance pool
   (Core's `ResonancePool`, Iron's mana bar) buys while it is open, takes each charge from that pool and zeroes the bar
   on close. Options: the body's bar; or a nearby Liquid Resonance tank. Default applied: the bar, the one spender API
   Core already has; Liquid Resonance reaches enchanting through Create: Enchantment Industry's machines (R10).
2. **1 R per level** (`XpPrice.R_PER_LEVEL`, a tuning number): the levels a screen names are its price. Raw-point
   charges (Apothic Enchanting, Apotheosis) are priced as the levels they make from zero, rounded up, so holding more
   Resonance never makes a screen cheaper. A level-30 offer needs 30 R held; its three-level charge at Apothic's table
   costs 15 R. Option: a higher rate, which would make Focus capacity a second gate on top of Eterna.
