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
4. **Macaw's Paths and Pavings beside Stoneworks' pavers (#594). Ruled by Ian, 2026-11-29: Stoneworks' pavers.**
   A Macaw's paving (block, slab and stairs, every pattern) of a stone Stoneworks paves (andesite, blackstone,
   deepslate, diorite, granite, sandstone, red sandstone, stone) is hidden for that stone's paver, slab or stairs
   (`PAVING` in `gen_macaws.py`). Applied by default: pavings of stones Stoneworks lacks (brick, mud brick, cobbled
   deepslate, mossy stone, cobblestone, mossy cobblestone, dark prismarine) and every path form stay, still looks of
   the flagstone at the Chipped mason table, since nothing else does their job.
5. **Macaw's metal candle holders and chandeliers beside Supplementaries' candle holders and rope chandeliers (#594).
   Ruled by Ian, 2026-11-29: Macaw's.** Supplementaries' candle holders (every colour, soul, ender, cupric, spectacle)
   are hidden for Macaw's iron candle holder, and its rope chandeliers for Macaw's iron chandelier; their recipes are
   off and their furniture rows gone. Read as the whole line: Ian named the candle holders, and the line paired the
   chandeliers with them.
6. **Macaw's one-way glass beside FramedBlocks' one-way window, and Macaw's street lamps and ceiling lights beside the
   Light Bulb addon's (#594). Ruled by Ian, 2026-11-29: Macaw's for both.** FramedBlocks' framed one-way window is
   hidden for Macaw's one-way glass. The addon's street lamp and ceiling light panel are hidden for Macaw's classic
   street lamp and ceiling lights; the rows that pointed at them (Create New Age's lamp post and street light, Create
   Stats' lights, Oritech's industrial and hanging lights) now point at Macaw's. The addon's industrial lamp stays the
   pack's powered lamp.
7. **Macaw's Holidays: seasonal or gated (#570).** Applied: gated like the rest, at the station of its material, by its
   inputs' act (most of it Act 0); nothing is limited to a season.

## fauna

Spawn and Species (wave 3, `families/fauna.md`). Defaults are applied; each can be reversed in `fauna_wave3.py`.

1. **Limpet ore shells.** Species' limpets grow coal, lapis, emerald and diamond shells: a renewable ore source from
   Act 1. Options: off for good; off until an Act 7 hook brings them back; keep. Default: off (plain shells), the
   hook to decide.
2. **Volcano minerals.** Unstable heliostone dropped raw ores and diamonds every eruption. Options: drop itself only;
   keep a small mineral drop. Default: itself only.
3. **Worn items kept as verbs.** The dodo translator (talk to dodos) and the wicked mask (a disguise) are worn but give
   no armour, so they stay. Options: keep; cut under the gear rule. Default: keep.
4. **Spectralibur.** Cut as a sword, but the Spectralibur Chamber hands it over in code and the spectres come from it.
   Options: a Core hook that swaps the reward; leave the chamber's reward as a cut item. Default: cut, hook pending.
5. **Spawn's fish meat beside Tide's fishing.** Bluefish, herring and tuna meat, rolls and cans join the food tables.
   Options: keep both; fold Spawn's fish into Tide's catches. Default: keep both.
6. **Two octopuses.** Alex's mimic octopus and Spawn's octopus are different animals with different verbs. Default:
   keep both.
7. **Second recipe routes.** Bone meal, slime, rotten flesh, TNT, arrows, chain, leather and wool from Spawn and
   Species items are off (one route per output). Options: keep any as flavour. Default: off.
8. **Quackling trades.** Duckling's quackling, a fisherman duck in swamps, trades in emeralds, which the pack cuts. Options: a general Core hook that turns any mod merchant's emerald trades into coins; cut the quackling. Default: keep it, with the hook pending (#640).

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
9. **Trims.** Tool Trims only trims vanilla tools (cut by the gear rule). **Decided (Ian, 29 Nov 2026):** leave it out
   and give Tinkers tools trims the way Tinkers armor takes them: a vanilla trim template and a trim material at the
   Tinker Station (#628). Armor trims already work on traveler's, plate and slime armor (`TrimGameTest`); the smithing
   table does not take Tinkers armor.

## gemcutting and jewelry (Ian, 2026-11-29: "tinkers inspired and diegetic")

The agents' defaults under Ian's direction. Each is applied in `docs/gemcutting-and-jewelry.md`, and code follows in
#683-#685.

1. **Gems drop rough.** Options: (a) the same Apotheosis item, uncut until a component marks it cut; (b) a new rough
   item for every gem kind; (c) no rough stones, with cutting only upgrading rarity. Recommend (a): it adds no items,
   and the perk tree already cuts raw gems. Default applied: (a).
2. **The pattern comes from the rarity, not from a choice.** The stone shows what it can become (cabochon up to
   brilliant), so no menu or cycling is needed. The Lapidary 30 perk (Facet Choice) is the only choice. Default
   applied.
3. **A poor cut costs a rarity, not a number.** Grinding past the line drops one rarity, and grinding through the
   middle gives dust. The cut grade feeds the jewel's grade under the existing `ToolGrade` rule. Default applied.
4. **Jewels are Tinkers builds**: band, setting and chain are parts on the existing stat types, made at the anvil or in
   a clay mould and seated on the assembly bench. The settings are the sockets. Default applied.
5. **Only silver and electrum bands have a verb** (warding; Resonance for spell gems), taken from material roles. Other
   metals give plain bands until #404 gives them a worn verb. Default applied.
6. **Socketing moves to the vise.** Prying is free, but below Gemcutting 20 it cracks the gem. The Sigil of Withdrawal
   is the paid way to lift gems whole. The Vials of Extraction and Expulsion are cut (one job each). The smithing table
   refuses gems. Default applied.
7. **The Salvaging Table stays** for now. Breaking affixed gear into rarity materials is a different job; whether the
   grindstone takes it over is a separate call.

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

## bosses: Legendary Monsters

1. **The Obliterator at Act 8 or Act 9.** Its summon (the Annihilation Pursuer's Eye Crystal into the Space Station's
   Teleport Machine) is reachable as soon as the End is. Options: (a) Act 8 with the Space Station; (b) Act 9, which needs
   a hook to gate the machine. Applied: (a).
2. **Projectile immunity.** Options: keep the mod's defaults (most bosses ignore projectiles, and Cumulonimbus takes no
   projectile damage); or turn immunity off everywhere. Applied: off everywhere, so archers are not shut out.
3. **Skeletosaurus Egg and the Skeloraptor.** Options: keep the mount as a husbandry trophy; or cut it. Applied: kept.
4. **The Somber Key.** Options: keep it as the Collapsed Kingdom's key with no damage; or cut it with the gear. Applied:
   kept as a key, with its damage multiplier set to 0. That this removes the damage is still to be checked in game.
5. **Enderitium.** Options: keep it as an End Tinkers material; or cut it for platinum. Applied: cut (no verb; C9).
6. **Warped Fungussus density.** The mod spaces the nests 7 chunks apart. Applied: spacing 24 and separation 12.
7. **The Collapsed Kingdom's ring.** Options: the Hardlands; or the Outlands, filling the Harbinger's Act 7 slot. Applied:
   the Outlands (Terralith canyon and volcanic biomes).
8. **The Mossy Golem pet, Knight and Guard.** Options: keep them as tamed allies; or cut them, since summoning is Iron's
   Spells'. Applied: cut.
9. **The Ender Anchor.** Options: keep it as the End's respawn point; or cut it. Applied: cut. Beds and vanilla anchors
   stay.

## invasions and base defence

From the content-rules pass over `docs/invasions-and-defense.md` (2026-11-29). Each piece settled; defaults applied in
the doc and #556.

1. **Portcullis: merged** into Macaw's wooden portcullis (decor ledger, Act 1, #570) by rule 1. The Core portcullis is
   cut; the alarm bell's wired switch drops Macaw's shut. Option left open: a stone or iron portcullis if breachers
   make the wooden gate the whole fight (play-test call, not a default).
2. **Lure bell: cut** by rule 1. At Act 6 the Trapper's lure arrow (combat-classes) already draws listeners to a spot,
   and the alarm bell is loud enough to be a lure.
3. **Gleaner's cowl: cut.** "Unseen in the dark" is the Rogue's Stealth meter (#185) done a second way. The elder drops
   what Enderman Overhaul gives; the Gleaning's counter is the strongbox, which needs no drop.
4. **Strongbox: iron-banded, not steel** (rule 11: steel's role is gear, iron is the infrastructure metal). Verb: thieves
   pass it by. Gated Act 4 with the Gleaning.
5. **Storm lens: one verb.** Picks fliers first; the "arcs to one more" is dropped, since arcing is the Act 7 storm coil's.
6. **Wildfire crown** stays the vanity-only trophy the fauna ledger already made it (rule 6).
7. **Kept, with their verbs:** alarm bell (calls the town to arms), barbed coping (climbers fall), listening drum (reports
   digging to the Command Post; sculk sensors only signal locally and come at Act 6), pitch arrows (the arrow kind's
   fire round; the Incendiary Tip is the gun's), damper (silences machines to listeners), spotter's glass (marks a spot
   for every fire control), the weak points layer (shows where the wall fails each named role).

## skills (30-skill perk draft, #547)

1. **Perks that redo another mod's job are rewritten** (rule 1). Grapeshot (Create Big Cannons has it), Book Binding
   (the worktable and Apotheosis), fossils from stone (Species' dig sites), mushrooms on logs (Farmer's Delight
   colonies), Dyeplants and Wool Colours (dyeing is the one colour route), Queen Rearing and Royal Jelly (Complicated
   Bees) and Taxidermy (Handcrafted trophies). Each now plugs into the mod that owns the job. Applied in
   [perk-trees-30.md](perk-trees-30.md) § Design-rule pass, which lists every swap.
2. **Grand Library raises no cap** (rule 2). Options: (a) +1 enchantment level above the table's cap; (b) choose one
   offer from your Catalogue. Applied: (b).
3. **Orchardist runs on Dynamic Trees fruit.** The pack has no grafting or fruit-tree mod. Options: (a) add one; (b) five
   nodes on Dynamic Trees apples and cocoa; (c) cut the branch. Applied: (b), the lean option.
4. **The butterfly net is a level 1 Foraging tool**, not a level 15 unlock, because it's already Act 0 at level 1. Its
   skill XP moves from Farming to Foraging in #548.

## skills: discovery and the level-up draft (Ian, 2026-11-29)

Ian: players don't see the skill tree or what skills exist; skills appear as they gain XP; each character level deals
the 3 stat boosts and up to 3 eligible perks or feats, the player keeps 2; bias toward perks nobody has picked, then
toward perks this player hasn't seen; perks need icons; skill level passively affects related actions. Defaults set:

1. **The 3 stat boosts are the 3 attributes**, dealt every time (picked at random if attributes ever outnumber 3).
   Any 2 cards may be kept, two attributes included.
2. **Bias is a weight, not a tier:** never kept in this world 4×, never dealt to you 2×, multiplied (8× both).
   Constants in `Draft`.
3. **Feats share the draft with perks** and are dealt while you hold fewer than one per ten character levels, so
   the old pace (about ten a game) holds.
4. **Perk roots are gone from play:** a branch's first node needs only the skill level. Old saves drop roots.
5. **Buying off the flaw costs one waiting draft** (both its picks), standing for the old three perk points.
6. **Legendary and a Scribe reset refund one draft per two perks**, rounded up.
7. **Old saves:** spent points become drafts already resolved (two picks a draft, rounded up); what they took counts
   as seen.
8. **The Ledger shows only what you know:** found skills, the unlocks reached ("More comes with practice" when one
   is left), perks and feats kept or glimpsed (dealt and passed over), and a ✧ on a card nobody here has kept.
9. **Icons:** stand-in vanilla items now (`perk_icons/icons.json`); a drawn sprite at `gui/sprites/perk/...` wins.
10. **Passive level effects** (`skills/SkillPassives`): a fractional bonus is a chance of one more, never a
    fraction of an item. Wired: crop, log and hand-ore yield, twins, bow draw, shield wear, villager prices, the Cook's
    Table and crafting stump sparing one ingredient (never for a recipe that crafts back into it), and furniture
    value. Note for Ian: furniture value raises the home score, so it lifts the XP multiplier for every skill a
    little. The 14 still unread are #744.

## acts 5-9 kits (#533)

The Acts 5 to 9 kits (`docs/inspiration/2026-11-29-acts-5-9-in-full.md`) held to the rules on 2026-11-29. The full
call table is that doc's "Settled against the rules"; these are the ones that change a system. All are proposals not
yet built, so nothing in the ledger changes.

1. **Station steps per act are cut** (rule 11). An upgrade bought with the act's core uses a material as the act's
   gate. Acts gate by skill level and boss already. Default applied: no Cinderite anvil, star-fed Forge, platinum
   anvil or sealed Workbench.
2. **The lava exchanger is cut** (rules 1 and 5). Heated already comes from the coal-fired burner (create-core call 1),
   and fuel-free heat waits for Act 7. Hot-spring cooking is cut for the same reason.
3. **The echo relay is cut** (rule 1). Create's Redstone Link carries a signal without wire from Act 4. Echo keeps one
   verb: sensing at range (the sculk radar, the theodolite).
4. **Proposed mobs merge into what exists.** The six hangar-crew automatons become the Act 9 bosses' own adds (darning
   mites, spotter kites, lay-brothers), which also fill the hangar musters; cairn-keepers become Commons townsfolk of
   the Hollowed culture (coin trades only, rule 8); slaglings are cut (the Slag Regent has no adds on purpose).
5. **One structure per job.** Archive vaults merge into the Cast Lock vaults; cairn shrines into the Hollowed Hall;
   the two Starwatch observatories are one design; the Moon's relay masts are the relay pylon wayside kind.
6. **No second way to do a job.** Hydroponics merges into greenhouses that are sealed rooms; canning into the food
   family's space ration (a tin is `group: preserved`); the air bladder is cut (the space helmet); the meteor compass
   is cut (a fresh crater gets a map record); storm glass, its ring and cinder spurs are cut (no new verb).
7. **The two fish moves are withdrawn.** Tide's waters open by Fishing level, not by fish, so lava fish stay at the
   lava water's gate (Act 8) and void fish at the Abyssal node's (Act 10).

## towns and trade

1. **Fuzs' Trading Post: keep. Its one verb: trade with the whole square at once.** Ruled by Ian, 2026-11-29. It adds
   no prices or goods of its own. It reaches what already trades: Commons shopkeepers (`world/TownShop`) and Legends'
   road peddlers, paid in pack coins from the purse, with no XP and no emeralds (rule 8). Our own `exile_commons:trade_post`
   keeps its separate verb, selling piped-in goods to the town, and is shown as the **Export Post** (Ian) so the names
   don't collide.
2. **Shopkeepers deal in their trade's goods only.** A worker sells their trade's product and buys its inputs at the
   town market's prices. A town too small for a good doesn't trade it (finite early), and hostility or an unmet gate
   sells the shop out. Default applied. Lot sizes (about 32 copper, or ten silver for goods over a silver each) and the
   16-lot visit cap are balance numbers, not calls. Seven commodities have no item tag yet, so their trades sell nothing (#593).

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


## mods added 2026-11-29: Magnum Torch, Additional Structures, Flerovium and the EMI plugins (#588, #589)

Ian asked for Magnum Torch, Additional Structures, Flerovium, EMI Discovery and the EMI plugins that suit the pack. Defaults are applied in `ledger/fauna.csv`, `ledger/bosses.csv`, `datapacks/exile-progression/data/magnumtorch/` and `pack/config/magnumtorch-server.toml`.

1. **Magnum Torch next to the hunt trophy's ward.** Both keep spawns out: the trophy (#299) wards one hunted species
   inside a town's 96 blocks, the torch every natural monster within 64 blocks anywhere. Options: (a) keep both, the
   torch for outposts, mines and homesteads, the trophy for towns and the wild a player has hunted; (b) the torch works
   only outside a settlement (a Commons hook), so towns stay the trophy's; (c) cut the torch, the trophy is the one
   ward. **Ruled by Ian, 2026-11-29: "The Magnum Torch should be very late tier".** Both stay; the torch comes at
   Act 9 (Second wave), long after trophies have warded the towns, as the late answer for a whole base.
2. **One torch, not three.** The emerald torch (animals) is cut: no emeralds (rule 8), and stopping animal spawns works
   against Husbandry and the wild. The amethyst torch (squid and fish) is cut: nothing needs it, and aquatic mobs feed
   Tide and the bestiary. Both name the trophy ward as their replacement.
3. **The ward torch's recipe and act.** Act 9 at the Arcana bench, Arcana 65 (Ian's ruling in 1). Prometheum crowns
   it (its role is non-locality: the ward acts across the whole area), over silver (mirrors and wards) and gold (the
   sigil) round a log. Diamond leaves the recipe (its role is precise cuts). The name stays Diamond Magnum Torch until a lang override is worth it.
4. **What the torch blocks.** Natural spawns only: patrols (the Hollowed) and structure spawns (portal piglins) are
   taken off its defaults, so the Hollow Star's servants still walk, as with the trophy ward. Our invasions, boss
   summons and Frontier events don't spawn as natural, so it can't stop them (to see in the boot after the wave, #632).
5. **EMI Discovery, as it comes.** EMI shows an item once a player has held it, and recipes made only from known items.
   No pre-discovered list and no advancement unlocks: what a player holds already follows the acts, and Act 0's
   knapping and stump recipes show as soon as a stick and a flint are picked up. Blackout mode off (unknown items stay
   hidden, not silhouetted). Options for later: silhouettes as a tease of what an act holds; act advancements
   unlocking a tier's items.
6. **The EMI plugins are views.** EMI Loot, EMI Ores, EMIffect, Universal Enchantment Info, EMI Professions, Extra Mod
   Integrations, Let's Do EMI Compat, EMI: Create Schematics, EMI For Create Stock and EMI Patternizer add no content,
   so they need no ledger rows. Each shows one thing EMI didn't: drops, ore heights, effects, enchantments,
   workstations, other mods' recipes, Let's Do recipes, schematics, the Stock Keeper's requests, AE2 patterns. Left
   out: EMI Enchanting (UEI does it), JEI/REI/EMI WorldGen (EMI Ores does it), EMI++ and Reliable EMI (both rework
   EMI's screen), EMILink and EMI Trades Reborn (few users), Distraction Free Recipes.
7. **Additional Structures.** Kept as structures: it ships no loot tables of its own, so its chests roll the vanilla
   tables the progression pack already remaps. The Lens tour, spacing, adopted names and ring placement are #589.
8. **Flerovium.** Kept on trial, client only: a renderer, no content.

## mods added 2026-11-29: Vinery, Trek, Alex's Caves and the Alex's Delight bridges (#572-#575)

Ian chose each fit on a question card (lean Vinery, Trek on trial with villages off, Alex's Caves on the depths plan,
both Delight bridges). The calls below are the defaults applied; any of them can be reversed.

1. **Vinery: one verb, aging.** Brewin' and Chewin's keg stays the one fermenter. Vinery's fermentation barrel makes
   only wine, and wine ages only in storage (`ageOnlyInStorage = true`): racks and the wine box, faster underground or
   roofed. That cellar is its signature. The barrel takes iron hoops like the keg (material roles), and when a wine
   finishes it trains its brewer's Cooking (`VineryBarrelMixin`, the `kitchen/vessels` tag). Stomping in the grapevine
   pot gives no XP of its own: the wine it leads to does.
2. **Vinery: one mod per job.** Mead merges into the keg's mead and cider into Garnished's cider. The apple press, apple
   juice and apple wine are cut. Vinery's apple and dark cherry trees are off (Dynamic Trees owns trees), so the dark
   cherry wood family, its furniture, cherries and the five wines made from cherries or apple wine are hidden. Winemaker armour and
   the straw hat are cut for Tinkers, and the tooltips the hat gated show for everyone. The wandering winemaker never
   spawns, and the winemaker villager becomes a Commons cook (with no emerald trades). Kept: grapes by biome (summer
   and autumn crops in Serene Seasons), stems and lattices, the pot, the barrel, 18 wines, racks, and decor in the
   furniture catalogue. Wines are bottles, not fluids, because the age is stored on the bottle. Chorus wine is Act 7
   and Cristel Act 4, by their inputs.
3. **Vinery's wine effects stay** for now. They are drink buffs that grow with age, not flasks. If the alchemy family
   finds an effect that a flask already gives, that wine merges into the flask.
4. **Trek: villages off, loot held to the acts.** exile-world's `minecraft:villages` structure set lists only vanilla's
   villages, and as a world data pack it loads above Trek's copy, so Trek's village/* structures never place (in dev,
   where Exile Lens carries exile-world as mod resources, the order is the mod order: check it on the tour). Trek's 100
   other chest tables go through the bosses loot rules: Act 1, rare Act 2, very rare Act 3, Nether Act 4, End Act 7.
   Its edits to outposts, strongholds, end cities and monster rooms stay for the trial. Check strongholds against
   YUNG's Better Strongholds and the monster rooms against Better Dungeons on the tour (#573).
5. **Alex's Caves: act by cave.** Magnetic, Primordial and Candy are Act 2, Abyssal Chasm Act 4, Toxic Caves Act 5 and
   Forlorn Hollows Act 6. Each cave's chests and mobs drop that act's materials (59 tables). Bosses sit at their
   cave's act: Luxtructosaurus 2, Hullbreaker 4, Tremorzilla 5, Forsaken 6. Their bands are the bosses family's (#574).
6. **Alex's Caves: gear is Tinkers.** Its 24 weapons and armour pieces are cut, each with the verb a Tinkers modifier
   could carry on, and diving gear goes to Create's. The hazmat suit is a `hook`: it stays until a Tinkers hazmat
   modifier lands, because the Toxic Caves need radiation protection today (never leave a hole).
7. **Alex's Caves: no craters.** Nukes and Tremorzilla's beam break no blocks and drop nothing. Loot has no
   enchantments (Apotheosis owns enchanting), and cabin maps aren't sold (townsfolk and merchants trade). There is one
   uranium already: Alex's Caves tags its uranium `c:`, and Almost Unified folds it onto the pack's item. The
   Toxic Caves' radrock uranium ore is the cave's own place, not a second ore table.
8. **The Delight bridges are kept.** Neither uses an item the ledger cuts. Their foods get rows by kind (raw cut,
   cooked, dish, jerky, sweet, fruit, set to the vanilla reference foods), not balanced one by one.

## mods added 2026-11-29: Woodworks, Stack Refill, Perception, Effect Timer Plus (#608)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass (AGENTS.md, "Boot tests paused"). Defaults
applied; the boot check is deferred to #632.

1. **Woodworks is dropped** (Ian, 2026-11-29). Fitted under rule 1 and the looks rule (#615), almost every piece
   duplicated one the pack already settled: the sawmill (the carpentry bench shapes wood), wooden chests (as Quark's
   variant chests, #16), ladders and bookshelves (Quark's), beehives (Friends & Foes'), leaf piles (Quark's leaf
   carpets). Only boards and wooden chiseled bookshelves were left, as Chipped looks, and Ian chose to drop the mod
   rather than keep two looks.
2. **Stack Refill is kept as shipped.** Its verb is refilling the hand from the inventory when the last item of a stack
   is used. Quark's Automatic Tool Restock is already off, so it is the one refill.
3. **Perception is kept as shipped** (client only). It adds projectile and entity trails and a directional shake from
   loud sounds. It has no items. Its fps cost goes into the #36 budget, and turning the shake down is a player setting.
4. **Effect Timer Plus is kept as shipped** (client only). It adds a countdown and strength on status effect icons
   and nothing else. Its look against the UI kit is checked with the other HUD pieces (#592).

## mods added 2026-11-29: Expanded Delight, Kaleidoscope Cookery, Simple Hats, Ribbits, The Lost Castle, More Mob Variants, TrashSlot (#590-#592)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass. Generators:
`tools/progression/generators/food/fit_kitchen_mods.py` (food ledger rows and data pack) and
`tools/progression/generators/bosses/fit_structure_mods.py` (loot and placement). Boot check deferred to #632.

1. **Expanded Delight keeps its crops, cinnamon wood, juicer and casks.** The juicer is the juice verb (fruit and
   sugar pressed into a bottle; it already replaces Farmer's Delight's pot melon juice), and the casks are the cheese
   verb (milk ages into a wheel). Those fill the food family's gaps: berry juice and jam, goat milk, cheese. Its salt
   merges into ChemLib sodium chloride, so rock salt is the pack's first salt (crushed with a Tinkers pickaxe on the
   cutting board), before Garnished's Act 3 chain. Its crushing mallet is cut (rule 6), its sweet roll is Create's,
   and its salted hand dough is off (Create dough is the one dough).
2. **Kaleidoscope Cookery keeps its in-world cookware for its own dishes.** The wok (stir-fry with oil and the
   kitchen shovel), stockpot, steamer, teapot and rice bowls run on any Farmer's Delight heat source. Its stove,
   millstone and chopping board are cut for FD's stove, Create's millstone and FD's cutting board. Its 14 cuts move
   to the cutting board, and its flour and oil move to Create milling. Its rice, tomato, lettuce, chili, flour, dough,
   fried egg, cooked rice and straw bale merge into the pack's own versions, and the tags that only it filled now
   hold the pack's item. Its knives, sickle, farmer clothes and straw hats are cut (rule 6), its trash can goes for
   TrashSlot, its scarecrow for Farm & Charm's, and its kitchen shelf (it needs the cut dispenser) for Handcrafted's
   shelves. 269 station recipes are off: the ones that only repeat another
   station's job. That covers the wok cooking vanilla meat, the millstone grinding ores, gems, emeralds and dyes, and
   the drying tray turning mud into clay or dyeing concrete.
3. **One wok: Kaleidoscope's or Wok & Bowl's.** Both add a wok and a stir-fry cuisine. Options: (a) Kaleidoscope's
   in-world wok, with Wok & Bowl's dishes folded in or cut in #579; (b) Wok & Bowl's. Recommend (a): Kaleidoscope's
   wok is cooked in the world, not in a menu (rule 4), and has about 200 recipes. **Decided (Ian, 29 Nov 2026): (a),
   Kaleidoscope's wok.** Wok & Bowl's wok and stir-fry dishes are cut or folded in by its pass (#579).
4. **One cheese: Expanded Delight's casks, Meadow's wheels or Brewin' and Chewin's wheels.** Options: keep the cask
   (milk ages in a cask), keep Meadow's cheese forms, or keep Brewin' and Chewin's ripening wheels. Recommend the cask:
   it is the only one with no menu, and it already makes goat cheese. **Decided (Ian, 29 Nov 2026): the casks.** Meadow's
   and Brewin' and Chewin's cheeses merge into the cask's in their own passes (#579 for Meadow).
5. **The Lost Castle is the End's herald.** It stands only in the Outlands ring (Act 7): amethyst canyon (guaranteed
   there), cloud forest, haze mountain, mirage isles, glacial chasm and alpha islands. It spawns 160 chunks apart (the
   mod ships 300). Its chests lose vanilla gear and XP bottles, and the emerald becomes gold coins. Its throne and
   treasure chests gain Eyes of Ender and pearls. Option: give it an Act 8 key instead, if the End's opening should
   need one.
6. **Ribbits keep their swamp villages (Act 1).** Their chests are rewritten for Act 1. The Ribbit is *Ranidomus
   cantor*. Their trades are hard-coded in Java, for amethyst shards plus enchanted gear, so they need an Exile
   Commons hook to turn them into coin trades (the ledger row is `hook`, #591). Until the hook lands they trade as
   shipped.
7. **Simple Hats, More Mob Variants and TrashSlot are kept as shipped.** Hats are vanity in their own Curios slot,
   not the accessory pool. The variants are coats on vanilla mobs, with no new entities. TrashSlot does the delete
   job of the cut Trash Cans.

## goety and the 2026-11-29 adds: Goety, Eternal Nether, Weapon Master, Explosive Enhancement, Jump Over Fences (#645-#647, #669, #670)

Ruled by Ian, 2026-11-29 (question cards): calls 1, 3 and 9 below.

1. **Goety keeps its spells (Ian: "Keep its spells too").** All 127 foci stay. Goety is magic's fourth cast mode, a
   focus in the Dark Wand, beside Iron's named spells, Ars' composed spells and Neo Vitae's held sigils. Each focus
   opens at its ritual's act. The flight focus waits for Act 9. The 25 summon and command foci train Summoning, the
   rest Channeling. Still cut: staffs, robes, gear, accessories, witch brewing, enchanting and locating rituals, the
   broom (families/goety.md). Open: where Goety's spells and Iron's overlap (fireball, lightning, blizzard), the two
   are kept, one cast from a focus and one from a scroll or tome. Balance them in play.
2. **Iron's Raise Dead stays beside Goety.** It is a scroll that summons for one fight (Act 4, from the Lich), while
   Goety's servants stay. Default: keep both.
3. **The lich form is a reward (Ian: "it's a worthy reward ... food doesn't matter ... it should also remove other
   human needs too").** The Potion of Transformation stays at Act 8. A lich has no hunger, thirst, continence, sleep or
   temperature needs, and its multiplier comes from the home score alone (Exile Core hook #669).
4. **Villagers are never ritual fodder.** Goety's villager and trader conversions are cut, because villagers are
   Exile Commons townsfolk. Default applied.
5. **The Apostle comes after the Wither.** The sabbath ritual takes a Nether Star instead of a netherite ingot, so
   Goety's top boss is a rung-7 side boss. Default applied.
6. **The dark altar keeps living rituals only.** Its crafting rituals move to Ars' apparatus (#646). Default: hook.
7. **Goety's structures by ring.** The dark ones (crypts, graveyards, keeps, manors) are in the Hardlands (Acts 5-6)
   and the small ones (spider den, mangrove tower, blighted shack) in the Frontier. Natural spawns are off. Default
   applied; tuned in the #569 tour.
8. **Bygone Nether is Eternal Nether.** Bygone Nether has no 1.21.1 build, and Eternal Nether is its maintained
   continuation. Bygone's fortress (Bygone Fortress Plus) against YUNG's Better Nether Fortresses: Ian answered
   "intersect", then picked "Bygone mobs in YUNG's": Bygone Fortress Plus has no 1.21.1 build, so YUNG's keeps the
   fortress layout and Eternal Nether's Wither Skeleton Knights (weight 4) and Wex (3) join its monster pool, with
   wither skeletons thinned from 8 to 5 (`data/betterfortresses/worldgen/structure/fortress.json`).
9. **The fence hop is earned through Agility (Ian).** Jump Over Fences stays, and an Exile Core hook (#670) gates the
   hop by Agility level (default 10, `AgilityConfig.fenceHopLevel`; in, a client mixin on its `onJump`). Weapon Master and Explosive Enhancement are kept
   as shipped. Weapon Master's banner and back slots are checked at the boot (#647).
10. **Goety's crafting rituals are apparatus recipes; storm foci stay at the altar (#646, call 6 applied).** 130
    `goety:craft` rituals are enchanting apparatus recipes: the activation item is the reagent, the ingredients are
    the pedestal items, and souls become Source one for one (soul cost per second times the duration). The apparatus
    has no place rule, so for each craft type bound to a place: Nether and End rituals move, because their recipes
    already name something from there (the magma bomb focus takes a magma cream, the end walk focus a chorus fruit);
    deep rituals move, because they already name the sea; the five storm foci stay at the altar, because the
    thunderstorm is their ingredient. Sky, frost, overgrown and geoturgy accept blocks around the altar instead of a
    place, so they move as they are. The lich potion stays too (it sacrifices a mob). Goety's research no longer
    gates the 28 moved rituals that asked for it: their act and ingredients do, and the scrolls still gate the
    altar's summon and convert rituals. Defaults applied; the table is in families/goety.md.

## new mods, 2026-11-29: Abridged, Barbeque's Delight, Crabber's Delight, Dusty Decorations (#595, #596, #597, #600)

Ian asked for these four; the calls below were made against the rules and are applied in the ledger and data pack.

1. **Abridged replaces YUNG's Bridges** (Ian: "Yes, replace it"): one bridge family. Its two chests are rewritten to the
   act (pillager bridge Act 1, badlands mining bridge Act 3) by `tools/progression/rewrite_loot.py`. Tectonic placement
   is checked in the #632 boot.
2. **One grill: Barbeque's Delight's**, an Act 1 kitchen station (`exile:kitchen` = Farmer's Delight's stations, the
   Cook's Table and the grill). Verb: skewers grilled in the world. Let's Do Camping's grill folds into it (#584). Its
   six seasonings and sauces are hidden: no recipe ships, and their only job is a mob effect Core strips (#84).
3. **Crabber's crab is cut**: one animal, one mod. Its spawns are off by data and config; its crab item, legs, barrel and
   chum are cut, and its dishes take Quark's crab legs through the seafood tags. Quark against Friends & Foes for the
   crab itself is #515. The crab claw (reach) and coconut helmet are gear: cut (rule 6); reach is offered to the gear
   family as a Tinkers modifier.
4. **The crab trap keeps one job: shellfish by bait** (clawster, shrimp, clam), which Tide doesn't catch. An empty trap
   catches nothing; free copper, cans, rope and fish bones are out of its tables. Lures, fishing line, tackle box,
   worms and fishing spots are cut or off: Tide is the one fishing engine. Crabber's own fish cuts (cod, salmon,
   pufferfish) are off as Farmer's Delight's and Ocean's Delight's duplicates; squid tentacles and fugu stay Ocean's
   Delight's.
5. **Palm wood is Crabber's** (a new Act 0 wood on beaches; Every Compat gives it its sets). Let's Do Beachparty's palm,
   coconut and seashells are the duplicate (#583, #584). Crabber's notes, message bottles and conch are cut (the
   writable book; luck as text adds nothing); its fish plaque is cut for Tide's fish display. Its pearls are cut for
   Critters and Companions' (otters own pearls); its sea clam stays as food with no pearl.
6. **Dusty Decorations: one job, one recipe.** 94 pieces became Chipped looks of a base the pack already crafts
   (cushions of wool, large shelves of Handcrafted's shelf, banisters of Macaw's railing, paper lanterns of the paper
   lamp, produce barrels and baskets of the crop crate, wallpapers of the sailor wallpaper, and pairs such as rusted
   anchor of anchor). Groups are in `generators/decor/looks.json`. Its rope, books, honey jar, cutting boards, pans and
   pot are hidden for Supplementaries' and Farmer's Delight's. Its copper nugget merges into Create's.
7. **Dusty's gold coin piles are cut**: gold nuggets pressed into coin piles and back is a coin route (coins can't be
   made). Kept as its own verbs: corrugated metal that rusts, copper lamps that weather, seaglass beachcombing (the only
   glass found, not smelted), marine fossils, quoins, the cash register (a shop till) and the Nautilus Golem (a
   player-built sea guard, Act 1). Seastone has no recipe or worldgen upstream: hidden as creative-only.
8. **The Nautilus Golem joins the golem automata** (Ian: "Bring it into the functional golems pane"). Its verb is guard
   at sea: it follows boats as its mod has it, and a charged Resonance cell makes it a guard toward town Safety (the
   `automata/guard` tag), so a harbour can be guarded from the water. Its cell isn't drawn on its GeckoLib model yet (#676).
9. **Convenient Decor is left out** (Ian): Fabric only, All Rights Reserved, no port (#601).

## aether (#633-#636)

1. **Zanite's verb.** Drafted as Plunge (a falling hit), but the warhammer's Smash already is the falling hit. **Applied:
   Cling**, a piton: use a zanite tool on a block while falling and it bites in, stopping the fall. The Aether's hazard is
   falling off islands, and no other material catches you. **Ian kept Cling (2026-11-29).**
2. **Ambrosium's verb.** Drafted as Alchemy's healing salt, but salts turn the recipe map by an angle, so a healing salt
   would be a number. **Applied: the light that burns in the Aether** (its torches stay lit where every flame is snuffed)
   and the Incubator's fuel, both the Aether's own. No code.
3. **Golden amber.** Drafted as seals that stop spoilage, which is beeswax's job (Spoilage SEALED). **Applied: kept as
   the Aether's wax**, the sealed finish at the Alchemy bench beside beeswax (`alchemy_finishes/aether.json`). Its only
   other use, golden darts, is cut. **Ian kept it as the Aether's wax (2026-11-29)**, which settles C11.
4. **Icestone's verb.** Drafted as the placed cold source, which ice and packed ice already are (`room_cold`). **Applied:
   freezes the fluids beside it**, water to ice and lava to obsidian (the Aether's own, kept), and it joins `room_cold`.
5. **Boss plans** (`docs/bosses/aether-side-bosses.md`, #635). **Ian, 2026-11-29: all seven get the (b) rework**, the
   three dungeon bosses as mixins and the four Keepers as our own entities over vanilla rigs. Build order: the Valkyrie
   Queen with Core's `ParryWindow` (#731), the Slider (#732), the four Keepers (#734), the Sun Spirit last (#733). Drops:
   #739.
6. **The Keepers split** (Ian, 2026-11-29): Winds and Tides wake at Act 6, Suns and the Meridian at Act 7, each pair on
   its own Hours, instead of all four at once on one summit (a structure edit, #734).

## mods added 2026-11-29: Species and Animal Feeding Trough (#578)

1. **The one trough.** Animal Feeding Trough (Ian asked for it) met two earlier calls: Quark's trough and
   Supplementaries' fodder were cut as "a free farm", and Farm & Charm already has a feeding trough (rule 1).
   **Decided (Ian, 29 Nov 2026): keep it, gated by Husbandry.** It is the one trough: livestock feed themselves from a
   stocked trough, so a pen breeds while you work, and the feed is still finite crops. Applied: Act 1, carpentry bench,
   Farming 10 until the Husbandry skill lands (#540) and takes the gate; Farm & Charm's feeding trough recipe is off
   (its water trough stays). The Quark and Supplementaries cuts stand (one trough, not three).
2. **Species' gear and items** are settled in the fauna family's wave 3 (`tools/progression/generators/fauna/fauna_wave3.py`):
   Crankbow, Harpoon, Ricoshield and Spectralibur cut to Tinkers (their verbs carried by the quick-charge, grapple and
   reflecting modifiers), the Wicked Mask kept as a disguise, not armour. Its 20 mobs carry Systema names
   (`tools/bestiary/species.csv`).
## mods added 2026-11-29: Ube's Delight, Miner's Delight, Incubation (#598, #599)

Ian asked for all three ("Ube's Delight plz", "AND Miner's Delight", Incubation "extended to all birds"). Fitted under
the wire-in pass by `tools/progression/generators/food/fit_ube_miners_incubation.py`. Boot check deferred to #632.

1. **Ube's Delight keeps its crops, crates, dishes and the baking mat.** Verb: Filipino cooking, and rolling dough flat
   on a mat. One rolling pin, the wooden one: the iron, gold, diamond and netherite pins are stat tiers (rule 6). Its
   kalan is a second stove, cut for Farmer's Delight's (as Kaleidoscope's was). Baking-mat recipes for vanilla bread,
   cake, cookies, pies, pasta and dough repeat the crafting grid and are off. Let's Do Bakery's rolling pin still
   doubles the wooden one; settle which stays in #579.
2. **Miner's Delight keeps the cave larder.** Verb: cooking what caves give, meaning cave carrots, arthropods, bat
   wings, spider legs and silverfish eggs. Ocean's Delight owns squid (Crabber's tentacles went the same way), so
   Miner's whole squid and glow squid drops are off (7 loot modifiers). Its tentacles, stuffed squid and tentacle on a
   stick merge into Ocean's. Baked tentacles, takoyaki and the squid sandwich stay and take Ocean's tentacles through
   `c:foods/tentacles`.
3. **Miner's copper pot is cut** for Farmer's Delight's cooking pot. It was a second pot serving the same soups in
   copper cups, so the cups and the 15 cup soups merge into their bowls. Option: bring it back if a portable-meal verb
   (soup carried into the mine) is wanted.
4. **Gossypium (cotton) is off,** as Rustic Delight's was (#605). The wild cave carrot now yields carrots only. Its moss
   item only remade moss carpet and mossy blocks: cut.
5. **Incubation keeps its hay and twig nests** (verb: birds lay into them; every bird, #599), egg crates and scrambled
   eggs. Its fried egg is Farmer's Delight's. Farm & Charm's chicken nest is a second nest: settle it in #579.

## warfare

Superb Warfare, added 2026-11-29 for base defence (`docs/warfare.md`). Ruled by Ian the same day: every vehicle stays,
late (Acts 9-10); all four defence groups go in; every perk becomes a gun modifier at the vise (#609). The calls below
are the design-rule pass that followed (defaults applied in `ledger/warfare.csv` and `warfare_gen.py`).

1. **Laser tower cut for Guardian Beam.** Both are self-aiming beams that need no ammunition (rule 1). Options: (a) cut
   the laser tower; (b) cut Guardian Beam Defense's turrets. Applied: (a); Guardian Beam is Create-powered and already
   on the ladder at Acts 3 and 5.
2. **The CIWS is Act 7 and shoots down incoming fire.** Its verb is `superbwarfare:destroyable_projectile`: it
   intercepts missiles and bombs, and the pack adds ghast and blaze fireballs and wither skulls to the tag, so it answers
   the Cinder Host's fire and, once they exist, the Starfall bombards' shells (add their entity to the tag, #557).
   Fliers are the storm lens's at Act 5, so the CIWS waits for Act 7 (Oritech motor, the FE grid). Option: Act 5 as
   Storm Night's anti-air. Applied: Act 7.
3. **EDD cut for the claymore; FuMO25 radar cut for fire control.** Each repeats a kept piece (a tripwire charge; a
   fire-control system). Applied: cut.
4. **Sandbags and dragon teeth at Act 3, not 1.** Sandbags take blast resistance 20 (stone bricks 6) and dragon teeth
   500, for sand and paper or smooth stone. At Act 1 they would make the Undermining (Act 3) trivial before it comes.
   Applied: Act 3, the Undermining's act; barbed wire stays Act 1.
5. **Metals by role, not as act gates (rule 11).** The first pass added cobalt, titanium and prometheum to the
   assembling table's recipes as act gates. Now: motors are the pack's (Crafts and Additions' electric motor for the
   small one, Oritech's nickel motor for the large); battery packs are lead-acid (lead for iron); the Annihilator's
   and heavy armament's netherite is cemented carbide (tungsten: carbide armor); plastic before Act 7 is copper for
   the detonator (a switch) and brass for the monitor and drone (instruments). The acts are held by Engineering's
   level by act at the assembling table. #611 (an Act 10 metal) is moot.
6. **One battery pack.** The medium and large packs are the small pack ×9 and ×36 with bigger numbers (rule 2).
   Applied: cut, and recipes take 9 or 36 small packs.
7. **Explosions break no blocks.** `explosion_destroy` and projectile block damage off, and vehicles crush only soft
   blocks, so the pack's own mortars, mines and tanks never breach a wall. Option: keep block damage for C4 (demolition).
   Applied: off; C4's verb is a remote blast that spares the wall.
8. **The vehicle assembling table keeps its menu (rule 4).** It takes six to eight stacks of parts per build; no in-world
   bench in the pack does that. Option: build emplacements on Create's mechanical crafters. Applied: the menu stays.
9. **Vehicles beside Create Aeronautics.** Both make vehicles (rule 1). Ian kept every Superb Warfare vehicle; the split
   recorded is that Aeronautics builds transport from blocks, and Superb Warfare's are the armed, armored war machines
   of Acts 9-10.

## mods added 2026-11-29: Goety's Delight (#680)

Ian chose to add it (question card, 2026-11-29). Settled by `tools/progression/generators/food/fit_goetydelight.py`;
rows in `ledger/food.csv`, removals in the hand rule file `exile_core/exile/recipe_rules/goetydelight.json`.

1. **Keep the necromancer's kitchen** (verb: cooking Goety's larder). Its dishes cook on Farmer's Delight's pot and
   board from ectoplasm, corpse maggots, spider eggs and the ectoplasmic melon, so they open with necromancy at Act 5
   (Cooking 30). Ritual-made dishes and feasts stay at the dark altar and move with Goety's crafting rituals (#646).
   Nutrition by kind in `exile/foods/goetydelight.json`; drinks count as sweets until the beverage family takes them.
2. **Keep its five farming foci** (grass cutting, hoe, laowang, love and fertility, rich soil) as Goety spells at the
   dark altar, Channeling, like Goety's own foci.
3. **Cut, rule 6:** five knives and the Marble OP Sword (gear family); three brushes are the vanilla brush in metal.
4. **Cut, one mod per job:** the night and shade stoves (Farmer's Delight's stove), the cursed ingot pot (the cooking
   pot), the marble set, dripmarble and the marble focus (Goety owns marble), the 28 dolls (head cosmetics: Simple Hats).
5. **Cut, rules 1, 5 and 8:** smithing shortcuts to crying obsidian, dark metal and the pithos; the echo shard rituals;
   the soul affix, healing and mending enchant rituals; its potion amplifier and goety:brewing recipe go with Goety's
   brewing.
6. **Ectoplasmic melon fields** (its one structure) keep the mod's placement until the rings place it; checked with the
   other in-game checks (boot test deferred to #632).

## fauna: Mobs of Mythology (#604)

Wired through `tools/progression/generators/fauna/fauna_wave3.py` on 2026-11-29 (wire-in pass; boot check deferred to
#632). Defaults applied in the fauna ledger and data pack.

1. **Acts by danger and place.** Sporeling 0 (swamp, harmless), Chupacabra and Kobold 1, Kobold Warrior and Pegasus 2,
   Drake, Basilisk and Automaton 3. None is a boss: they are ordinary monsters of their act, so the bosses family is
   unchanged. Option: make the Automaton the guardian mini-boss of its ruin if a play-test finds it too easy.
2. **One bronze.** Its shapeless four-copper-four-iron bronze ingot is cut (rules 1 and 7). Its ingot and block stay as
   `#c:` bronze, which Almost Unified folds into the pack's bronze. Automatons, rare in mountain ruins, drop 3-5 ingots:
   a finite Act 3 find, not a second alloy route.
3. **Gear and coins.** The Kobold Spear is cut (rule 6; Tinkers spears). Kobold Warriors' emeralds become copper coins
   (rule 8). The mythical guide book is hidden (rule 4), and so is the unfinished Wendigo's spawn egg.
4. **Mounts stay.** The Pegasus can be ridden and the Drake and Basilisk can be tamed, as shipped. Check the Pegasus's
   flight against the travel acts (Aeronautics and the Gale Orrery's wings) in the boot after the wave (#632).
5. **Every mob meets the mob checklist** (`docs/bestiary.md`). Each of the eight has a Systema name, a bestiary page
   (act, level, habitat, drops where its loot table has any), lore and behaviour lines from what the mod's code does,
   and weaknesses from four new kingdom rules in `gen_fauna.py`: Fungi take fire (as Plantae do); Machinae take blunt
   and resist blades; Fae take blades (cold iron); Draconia take cold and resist fire. The rules also fill the empty
   pages of Friends&Foes' copper and tuff golems, glare and rascal, and Spawn's stranded. Hunt trophies need nothing:
   every 50th kill drops a hunt banner drawn from the mob's spawn egg (#299). The Sporeling goes in a Supplementaries
   cage through the Bug Collector's Bible. Chupacabra meat is a ledger food; the Mammalia (Chupacabra, Pegasus) keep no
   weakness, like the pack's other mammals.
6. **The Automaton Gear keeps one verb.** Offered gears, an Automaton may take you as its owner, and gears mend a tame
   one; nothing else uses them. Kept as the Automaton's drop with that verb.

## alchemy: brews in the world, the brew shelf and set-down bottles (#686)

Ian asked for placeable potions and a potion shelf that shows what it holds, with potions stackable on the shelf. The
pack's potions are Exile Core's brews (flasks, draughts and coatings, `BrewItem`), not vanilla potions.

1. **Built in Exile Core, on the armory racks.** No pack mod places our brews: Supplementaries' item shelf is cut
   (Handcrafted's shelves are the display shelf), Amendments places no bottles, Macaw's Holidays' potions are fixed
   decor, and Ars Nouveau's potion jar holds vanilla potion liquid. The shelf and the set-down group are two more kinds
   of `GearRackBlock` (`BREWS`, `SET_DOWN`), so they share the racks' storage box, client sync, renderer and the
   items-only and nearby-storage rules.
2. **Keep the brew shelf; its verb is keeping brews in sight, stacked.** Handcrafted's shelves stay the shelf for
   showing any one item. The brew shelf holds only `#exile_core:racks/brews`, and nearby storage and the recipe rack
   read it, as they read the weapon rack.
3. **A shelf holds 64 brews, as a drawer does (Ian: "like armory from drawers, where it can hold up to 64 potions").**
   Two boards of two places, 16 of one brew to a place: 16 is a draught's and a coating's own stack size, so a place is
   one stack and 4 × 16 = 64. Flasks stay one to a place because each carries its own charges (they stack to 1). The
   shelf is a 3D frame open at the front, and each place stands one to six small 3D bottles in the brew's colour,
   more as it fills (Ian: "more 3D model which shows potions on the shelf"), not one bottle per brew. Quick in and out,
   as a drawer: one use puts in the whole held stack, an empty hand takes one, a sneaking empty hand takes the place.
   Storage Drawers is in the pack and would store draughts, but its face shows a flat icon and a count, not bottles on
   boards, so it stays the bulk store and the brew shelf is the brew display.
4. **Setting down: sneak-use a brew on the top of a block,** up to four to a block, one to a corner. The group has no
   item or recipe; the bottles are its drops. It can be walked through and is knocked over when the block below goes.
   The tag is the extension point: vanilla potions stay out because there is no brewing stand.
5. **A brew's liquid is coloured by its brew, not its kind.** `BrewItem.tint` now picks one of 12 muted mid shades of
   palette ramps by the first effect. Sludge stays sludge green, and a brew with no effect is glass-coloured water. It
   was red for flasks, blue for draughts and amber for coatings, and that blue and amber sat inside the Resonance and
   ember colours the Cohesion rules keep for glow. The vessel's shape now shows the kind, both on the icon and on the
   shelf.
6. **No Chipped or per-wood variants.** Every rack is a single block in oak planks and stripped oak, and crates are the
   per-wood storage. If per-wood racks are wanted, they come for all the racks at once.
7. **Act 0**, from planks and sticks at the stump, as the weapon rack is: the clay cauldron makes draughts at Act 0.

## letsdo: the Let's Do set (#579-#584)

The 19 first-party satisfyu mods, added 2026-11-29 at Ian's request. Settled by
`tools/progression/generators/letsdo/gen_letsdo.py` (calls as data in `rules.py`); notes in `families/letsdo.md`.
Boot check deferred to #632.

Ian's calls (question cards, 2026-11-29; the wok and cheese as recorded in food items 3 and 4, 9f5b50f5):

1. **Kaleidoscope's wok is the one wok.** Wok & Bowl's wok and bamboo steamer are cut. Its 9 stir-fries become
   Kaleidoscope wok recipes, and its 6 dumplings, buns and rice dishes become Kaleidoscope steamer recipes, so its
   dishes stay.
2. **Brewery's beers and whiskeys are keg recipes.** All 16 ferment in Brewin' and Chewin's keg, each as an Exile
   Core fluid poured into the mug or a bottle. The three brewing stations (stat tiers, rule 2), brew events, the
   breathalyzer and the Beer Elemental are cut.
3. **Expanded Delight's casks are the one cheese.** Meadow's cheese form and rennet are cut. Its cheese wheels and
   slices merge into the cask's: goat cheese into goat cheese, and every other milk (cow, buffalo, sheep, grain,
   amethyst, warped) into plain cheese. Its cheese sandwich merges into Expanded Delight's. Its cheese dishes and
   cheese rack stay.
4. **Palms are Beachparty's.** Crabber's Delight's palm set merges into Beachparty's, and its palm trees are off.

Defaults (rule 10; say if any should change):

5. **One cooking pot and one board.** The pots, saucepans and roaster of Farm & Charm and Meadow are cut for Farmer's
   Delight's, and their recipes now cook in it. Plated assemblies are shapeless crafts.
6. **Farm & Charm keeps its new crops, husbandry, stove (baking), crafting bowl (mixing), mincer and silo (drying).**
   Its tomato, onion, rice, meat cuts, flour, dough, soil and compost merge into Farmer's Delight's and Create's.
   Its trough, plow, seeder, cart and fertilizer are cut for the mods that already do those jobs. The sprinkler is
   Act 3 (#475).
7. **HerbalBrews keeps steeping**: kettles and teas. Its coffee is Create Cafe's, and its cauldron and flasks are
   cut for the alchemy bench. Its stove is a hook: hide it once the kettle reads Farmer's Delight heat.
8. **WilderNature keeps only animals no other mod has.** The nine duplicates spawn at weight 0. Its bounty board,
   trophies, loot bags and banners are cut for Exile Commons' bounties and the Ledger (rules 4 and 8), and the
   blunderbuss is cut (rule 6).
9. **Gear goes, as rule 6 says.** Lucky Lures' rods, nets and dynamite, Camping's backpacks, multitool and grill,
   and Beachparty's floaties are cut. Sleeping bags and tents stay as loom crafts.
10. **Lili's Pottery keeps its wheel and kiln for glazed decor.** Whether its kiln should yield to Exile Core's kiln
    is open in #583. Smoker keeps its one block.
11. **The wandering gardener is cut.** It has no config, so a spawn hook removes it.

## bestiary: only the creatures this world can hold

Ian (29 Nov 2026): a world's biomes are known when it is generated, so the bestiary omits anything that will never
spawn in it. Format and rules: `docs/bestiary.md` § "Which creatures a world shows".

1. **The book now lists the unstudied too, as locked rows.** It used to list only studied creatures, which left
   nothing to omit. Studied creatures come first, then one `???` row for each other creature this world can hold,
   and the header reads studied of total. Only the count crosses to the client, so the rows give nothing away.
   Terraria's bestiary is the model. If the rows are too long a scroll, the header count alone can replace them.
2. **Omit only what is certain.** A page goes only when no possible biome's spawn list or structure's spawn override
   names the creature and every habitat id is one the game knows but the world lacks. Unknown ids and dimension ids
   keep the page, so mobs that come from events, conversions, summons and spawners stay, as long as their habitat
   names their dimension or structure.
3. **Studied always shows.** A creature met through a spawn egg or a command keeps its page in a world that could
   not spawn it.

## Dungeons and Taverns: acts, rings and loot (#569)

Fitted under the wire-in pass by `tools/progression/generators/bosses/fit_dungeons_and_taverns.py` (namespace
`nova_structures`; ledger rows in `bosses.csv`). It takes the jar's 96 structures and 270 loot tables. Boot test and Lens
tour deferred to #632.

1. **A structure's act is its earliest ring.** That ring comes from the structure's own biomes in
   `rings/overworld.json`. The Nether gives Act 4, the End Act 8, and the keep and the piglin donjon Act 5. Each table
   takes the lowest act of the live structures that reach it: through their templates' chests and trial spawners, or
   through another table. Most of the remnant towns, ruin towns, wild ruins, taverns and firewatch towers stand in
   the Wake, so their chests are Act 0.
2. **Ring floors where the fight belongs farther out.** A floor is a biome tag, `nova_structures:exile_ring/<name>`,
   holding the structure's own biomes from that ring outward. Options considered: (a) floor the keyed and boss
   structures; (b) floor nothing and hold only the loot. Recommend (a), applied:
   - the five combat shrines climb a tier per act: tiers 1 and 2 from the Settling ring, 3 and 4 from the Frontier, 5
     from the Hardlands;
   - the shrine tower and the Hollowed's camp, hideout and manor start in the Settling ring; so do the witch villa and
     the creeping crypt (Act 2);
   - the toxic lair and the badlands outpost start in the Frontier (Act 3);
   - the stray fort and the lone citadel start in the Hardlands (Act 5), in its guaranteed snowy plains and snowy taiga.
3. **Under water and under ground, the act is set by hand.** Oceans, rivers and caves pass every ring, so a biome floor
   cannot hold them. The bunker, deepslate camp, underground house, undead crypt and conduit ruin are Act 1. The trident
   trial monument is Act 3: a deep-ocean trial (drowned, guardians, a boss key) that needs water breathing and a way
   down. Option: a Core hook that floors ocean and cave structures by distance (#618's "hook 2" lists the monument).
4. **Duplicates cut for ours, one structure per job.**
   - D&T's birch, jungle and swamp villages are cut: villages are Commons' (#44, #131), and vanilla's stay until
     settlements generate.
   - Its six wells go for the wayside Old Well, the mangrove witch hut for the Hedge House, and the remnant bee keeper
     for the wayside Apiary.
   - Its second set of vanilla mesa mineshafts beside the badlands outpost is off; YUNG's Better Mineshafts do that job.
   - Kept, because nothing of ours does their job yet: the taverns, firewatch towers, illager manor (it shares
     vanilla's mansion set) and End castle, lighthouse and ship.
5. **Two underground spreads thinned (finite early).** The deepslate camp (15/7 chunks) and the underground house
   (20/10) put an Act 1 chest under every few hundred blocks of every ring. Both are now 40/16.
6. **Loot by the place it stands in.** `tools/progression/structure_loot.py` writes every D&T chest, pot,
   archaeology and trial spawner table (228), graded by the ring each chest stands in. So the ring floors above are
   what put a fort's chests at its act. This generator writes only the 42 tables that writer leaves alone:
   - the seven mob equipment tables are emptied (no vanilla gear, rule 6), as the vanilla family does for trial
     chambers;
   - keys, special items and mob drops are rewritten by gen_loot.py's rules. Only the three tipped-arrow tables
     changed: vanilla arrows give way to the act's materials, since Tinkers arrows replace them.
7. **D&T's `minecraft:` loot tables are new paths.** The 19 tables cover the manor, its fortress pieces, the jungle and
   swamp houses and the `archaelogy` ruins (D&T's spelling). None collides with the vanilla family's tables, and
   structure_loot.py grades them; its Nether glob takes `nether_fortress/*`. D&T's overrides of the
   `woodland_mansions` set (it adds the manor) and of `village_taiga`'s biomes are left as shipped. Its
   `eye_of_ender_located` tag gains the End castle, which only matters in the End.
8. **Still open:** the tavern and remnant villagers trade for emeralds (#619). Templates still place cut stations,
   emerald blocks and vanilla gear on display (#620). The Lens tour is deferred to #632.
