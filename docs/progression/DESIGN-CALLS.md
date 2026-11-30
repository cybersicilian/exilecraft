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

## mods added 2026-11-29: Woodworks, Stack Refill, Perception, Effect Timer Plus (#608)

Added at Ian's request on 2026-11-29 and fitted under the wire-in pass (AGENTS.md, "Boot tests paused"). Defaults
applied; the boot check is deferred to #632.

1. **Woodworks is cut down to two looks** (rule 1 and the looks rule, #615). Almost every piece duplicates one the pack
   already settled, so it is off in `pack/config/woodworks-common.toml` and cut in the decor ledger: the sawmill (the
   carpentry bench shapes wood), wooden chests, trapped chests and the bamboo closet (as Quark's variant chests, #16),
   ladders (Quark's), beehives (Friends & Foes'), leaf piles (Quark's leaf carpets) and its village swaps (Commons
   owns villages). Kept: boards, a look of each wood's planks in Chipped's planks group, and wooden chiseled
   bookshelves, a look of the vanilla chiseled bookshelf; both are made at a carpenter's table, their own recipes off.
   The plain wooden bookshelves share the chiseled ones' switch, so they stay registered and are hidden as duplicates
   of Quark's bookshelf of the same wood. Option for Ian: drop the mod, since two looks are all it now brings.
   Every Compat's Woodworks copies for modded woods (`everycomp:abnww/...`) are not handled yet (#608).
2. **Stack Refill is kept as shipped.** Its verb is refilling the hand from the inventory when the last item of a stack
   is used. Quark's Automatic Tool Restock is already off, so it is the one refill.
3. **Perception is kept as shipped** (client only). It adds projectile and entity trails and a directional shake from
   loud sounds. It has no items. Its fps cost goes into the #36 budget, and turning the shake down is a player setting.
4. **Effect Timer Plus is kept as shipped** (client only). It adds a countdown and strength on status effect icons
   and nothing else. Its look against the UI kit is checked with the other HUD pieces (#592).

## mods added 2026-11-29: Magnum Torch, Additional Structures, Flerovium and the EMI plugins (#588, #589)

Ian asked for Magnum Torch, Additional Structures, Flerovium, EMI Discovery and the EMI plugins that suit the pack. Defaults are applied in `ledger/fauna.csv`, `ledger/bosses.csv`, `datapacks/exile-progression/data/magnumtorch/` and `pack/config/magnumtorch-server.toml`.

1. **Magnum Torch next to the hunt trophy's ward.** Both keep spawns out: the trophy (#299) wards one hunted species
   inside a town's 96 blocks, the torch every natural monster within 64 blocks anywhere. Options: (a) keep both, the
   torch for outposts, mines and homesteads, the trophy for towns and the wild a player has hunted; (b) the torch works
   only outside a settlement (a Commons hook), so towns stay the trophy's; (c) cut the torch, the trophy is the one
   ward. Default: (a), and the question goes to Ian, since the torch was his request.
2. **One torch, not three.** The emerald torch (animals) is cut: no emeralds (rule 8), and stopping animal spawns works
   against Husbandry and the wild. The amethyst torch (squid and fish) is cut: nothing needs it, and aquatic mobs feed
   Tide and the bestiary. Both name the trophy ward as their replacement.
3. **The ward torch's recipe and act.** Silver (its role is mirrors and wards) and gold (the sigil) round a log, lit by
   a fire charge, at the Arcana bench, Arcana 22: Act 4, the act of the fire charge. Diamond leaves the recipe (its role
   is precise cuts). The name stays Diamond Magnum Torch until a lang override is worth it.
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

1. **Woodworks is cut down to two looks** (rule 1 and the looks rule, #615). Almost every piece duplicates one the pack
   already settled, so it is off in `pack/config/woodworks-common.toml` and cut in the decor ledger: the sawmill (the
   carpentry bench shapes wood), wooden chests, trapped chests and the bamboo closet (as Quark's variant chests, #16),
   ladders (Quark's), beehives (Friends & Foes'), leaf piles (Quark's leaf carpets) and its village swaps (Commons
   owns villages). Kept: boards, a look of each wood's planks in Chipped's planks group, and wooden chiseled
   bookshelves, a look of the vanilla chiseled bookshelf; both are made at a carpenter's table, their own recipes off.
   The plain wooden bookshelves share the chiseled ones' switch, so they stay registered and are hidden as duplicates
   of Quark's bookshelf of the same wood. Option for Ian: drop the mod, since two looks are all it now brings.
   Every Compat's Woodworks copies for modded woods (`everycomp:abnww/...`) are not handled yet (#608).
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
   TrashSlot, and its scarecrow for Farm & Charm's. 268 station recipes are off: the ones that only repeat another
   station's job. That covers the wok cooking vanilla meat, the millstone grinding ores, gems, emeralds and dyes, and
   the drying tray turning mud into clay or dyeing concrete.
3. **One wok: Kaleidoscope's or Wok & Bowl's.** Both add a wok and a stir-fry cuisine. Options: (a) Kaleidoscope's
   in-world wok, with Wok & Bowl's dishes folded in or cut in #579; (b) Wok & Bowl's. Recommend (a): Kaleidoscope's
   wok is cooked in the world, not in a menu (rule 4), and has about 200 recipes. Default: Kaleidoscope's wok kept,
   with Wok & Bowl left to #579.
4. **One cheese: Expanded Delight's casks, Meadow's wheels or Brewin' and Chewin's wheels.** Options: keep the cask
   (milk ages in a cask), keep Meadow's cheese forms, or keep Brewin' and Chewin's ripening wheels. Recommend the cask:
   it is the only one with no menu, and it already makes goat cheese. Default: the casks are kept, and the other two
   are left to their own passes (#579 for Meadow).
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

## goety and the 2026-11-29 adds: Goety, Eternal Nether, Weapon Master, Explosive Enhancement, Jump Over Fences (#645-#647)

1. **Goety's scope: necromancy only.** Goety brings 127 foci, a witch-brewing system, enchanting and locating
   rituals, a broom, staffs, robes and weapons. Options: (a) keep only what binds the dead (25 summon and command
   foci, the Dark Wand, the dark altar's summon, bind and convert rituals), and cut the rest for the mods that own
   those jobs; (b) keep its spells as a fourth way to cast. Recommend (a): magic-roots says three cast modes, never two
   for one job. Default applied: (a), with 102 foci cut (families/goety.md).
2. **Iron's Raise Dead stays beside Goety.** It is a scroll that summons for one fight (Act 4, from the Lich), while
   Goety's servants stay. Options: keep both, or cut Raise Dead so undead summoning has one owner. Default: keep both,
   because a short-lived summon is a different verb.
3. **The lich form (Potion of Transformation) is cut.** A lich ignores hunger, which the meals and home multiplier
   rest on. Option: keep it at Act 7 as the necromancer's capstone, with a Core hook that keeps a lich's food rules.
   Default: cut.
4. **Villagers are never ritual fodder.** Goety's villager and trader conversions are cut, because villagers are
   Exile Commons townsfolk. Default applied.
5. **The Apostle comes after the Wither.** The sabbath ritual now takes a Nether Star instead of a netherite ingot, so
   Goety's top boss is a rung-7 side boss. Option: keep the netherite ingot (rung 5). Default: Nether Star.
6. **The dark altar keeps living rituals only.** Its crafting rituals move to Ars' apparatus (#646). Until then the
   altar still crafts. Default: hook.
7. **Goety's structures by ring.** The dark ones (crypts, graveyards, keeps, manors) are in the Hardlands (Acts 5-6)
   and the small ones (spider den, mangrove tower, blighted shack) in the Frontier. Natural spawns are off. Default
   applied; tuned in the #569 tour.
8. **Bygone Nether is Eternal Nether.** Bygone Nether has no 1.21.1 build, and Eternal Nether is its maintained
   continuation. The Bygone fortress (Bygone Fortress Plus) stays out for YUNG's. Default applied.
9. **Weapon Master, Explosive Enhancement and Jump Over Fences are kept as shipped.** Weapon Master's banner and back
   slots are checked against backpacks and the banner cloaks at the boot (#647). Jump Over Fences stays a free hop,
   not gated behind Agility: it only removes a friction, and animals, townsfolk and invaders still can't hop. Option:
   gate it behind Agility with a Core hook.

## The 2026-11-29 wave: Paragliders, Immersive Weathering, Autumnity, Cultural Delights

Ruled by Ian, 2026-11-29: **Paragliders is the one glider** from Act 0; the Create Ornithopter Glider left the pack.
**Euphonium** is ported natively to replace AmbientSounds (#612), not run through Sinytra Connector. The family notes
(`families/vehicles.md`, `weathering.md`, `nature.md`, `food.md`) hold the reasoning; defaults applied:

1. **One stamina wheel** (vehicles). Exile Core's meter is the wheel; Paraglider and ParCool spend from it at a 0.1
   scale (a full bar glides about 16 s). Once empty, gliding waits for a full bar. Stamina Vessels, elixirs and
   the Horned Statue (emerald bargains, rule 8) are cut; Paraglider no longer charges running and swimming.
2. **Heart Containers kept** at Paraglider's cap of 10 extra hearts, from Spirit Orbs at Wayside Statues (#653).
   A second heart source beside Vitality and food variety; a cap of 5 is the alternative.
3. **Updrafts**: every heat source in the pack and any upward encased fan (#654 for spinning-only); lava lifts 4 blocks so
   lava seas can't be flown. Spirit Orbs: YUNG's 25%, Dungeons and Taverns and Mowzie's 50%, the Sunken Foundry vault
   always, act and Twilight bosses 4 (one heart).
4. **Weathering reaches only one-state blocks** until #648; rates follow IW's own. IW's lava-and-water stone generators
   and lightning conversions are off (rule 5). The Exile Tinkers bark strip is the one bark (#652); mulch is Garnished's.
5. **Leaf piles**: IW's are the one fallen-leaf layer (Quark's leaf carpets off); Autumnity keeps its four coloured maple
   piles; Woodworks' piles are settled in #608.
6. **Autumnity in the Settling ring** (Act 1), maple as a full wood family, maples kept out of vanilla forests.
   Its turkey, snail and pancake are cut for Hybrid Birds, Naturalist and Supplementaries; with the Let's Do mods and
   Spawn now in, all three get one owner in #657 (Autumnity's slice-by-slice roast turkey is Ian's call there).
7. **Cultural Delights**: a crop another mod grows goes to the copy with the most pack recipes (corn and butter to
   Farm & Charm, cheese to Brewin' and Chewin'); the Brewin' and Chewin' keg is the one fermenter (CD's vat cut, its
   14 aging recipes moved to the keg); CD's oven bakes only its own dishes (its copies of Farmer's Delight, Brewin' and
   Create bakes are off, and the seven FD recipes and vanilla's stews, fermented spider eye and squid loot it overrode
   are restored); its drinks stay bottles until #659.
