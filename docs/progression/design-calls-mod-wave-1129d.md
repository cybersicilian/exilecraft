# Design calls: mod wave 1129d (eleven mods Ian listed, 29 Nov 2026)

Kept apart from [DESIGN-CALLS.md](DESIGN-CALLS.md), which is over the 60 KB file budget. Generator:
`tools/progression/generators/_waves/fit_wave_1129d.py --index DIR` (recipe rules, rewrites, ledger rows, matrix
entries, Seed Delight's food table). Boot test deferred to #632.

Ian answered one question card: Biomancy folds into Exile: SCP. The other cards went unanswered, so the defaults below
are the recommendations from those cards (rule 10). Each one can be reversed by the line that names it.

## Kept

1. **Bedspreads: keep.** Its verb is laying a banner's pattern over a bed. You craft a bed with a banner, and crafting
   the bed alone gives the banner back. It works at Act 0 on the stump. Handcrafted's sheets still colour Handcrafted's
   fancy bed, which is a different block, so this is not a second way to do the same job.
2. **Ascended Quark: keep, Act 5.** It adds Quark's block families in Aether materials (rule 3): skyroot posts,
   hedges, ladders, vertical planks and slabs, the hollow log, leaf carpets, icestone and quicksoil brick families,
   holystone, aerogel, angelic and hellfire vertical slabs, the ambrosium lamp, the holystone furnace (Quark's variant
   furnaces stay), the blue berry crate and swets in buckets.
   - **No duplicate set.** Every Compat's `EveryCompatCommon` lists `ascended_quark` as the mod that supplies Quark
     pieces for `aether` and `deep_aether` woods, so Every Compat skips those pieces. Upstream also warns that its
     recipes can break with Every Compat; check at #632.
   - **Cut:** the phoenix flamerang and valkyrie pickarang (rule 6), the skyroot chest and trapped chest (variant
     chests are cut as Quark's are) and quicksoil framed glass and its pane (framed glass belongs to Create and
     Create: Framed, as Quark's did). The zanite button is a wiring hook, as Quark's iron and gold buttons are.
3. **Distracting Trims: keep, Act 2.** With a gold trim inlaid on Tinkers armour at the assembly bench, piglins stay
   neutral. Gold's role in material-roles.md is its piglin job, and the pack has no gold armour (rule 6), so the trim
   is the only way that job reaches armour. The tag `distractingtrims:distracts_piglins` holds gold only. At #632,
   check that the inlaid trim is the vanilla `minecraft:trim` component the mod reads. It needs Bookshelf and Prickle.
4. **Create: Hypertubes: keep, Act 3.** Its verb is riding a powered glass tube between entrances across a base,
   with junctions, accelerators and detectors. It costs brass sheets, a smart chute and precision mechanisms, and it
   trains Engineering 15. Trains stay the long haul and packages the freight. Upstream is in active development, so pin
   it and test before you update.
5. **Delightful Creators: keep, Act 3: the Create rung of Farmer's Delight's kitchen.** The mixer makes soups and
   stews as fluids and the spout bowls them, sequenced assembly builds Farmer's Delight's dishes, and the mechanical
   cutter runs the cutting board's cuts on a belt. This follows food call 4 (Garnished's mixer cider): the machine is
   a later rung of the same dish. The pot and board stay the hand route and pay Cooking XP (kitchen by hand).
   - **Cut:** its apple cider fluid (Garnished's is the one cider) and hot cocoa fluid (Confectionery's hot chocolate).
   - **Open:** at load it also generates mixer versions of every cooking-pot recipe (`CookingPotFallbackRecipes`).
     The ledger can't see them, so check what EMI shows at #632. If they flood the mixer, the server config may turn
     them off.
6. **Seed Delight: keep its own forage and dishes, merge its duplicates.**
   - **Its own:** rosehips (cut from a rose bush), pinecones (from a spruce sapling) and cherries, all on Farmer's
     Delight's cutting board with a knife at Act 0; its crates and bags; and about 25 jams, teas, pies, breads and
     nut dishes at the Act 1 kitchen. Grid dishes move to the Prep Table through the food table's tiers.
   - **Cherries:** the jar's only cherry source is a cherry-leaf loot table at `data/minecraft/loot_tables` (the 1.20
     path), which 1.21.1 never reads. A knife takes a cherry off cherry leaves on the board half the time instead
     (`seeddelight:cutting/cherry`), like its sapling cuts.
   - **Merged:** its acorn into Critters and Companions' acorn (oak leaves), its sunflower seeds and fried seeds into
     Spawn's sunflower seeds and roasted seeds, and its pine nut kernel into Alex's Caves' pine nuts (a pinecone
     cracks into them). Its sapling-to-acorn and sunflower cuts are off, and every recipe that took them takes the
     pack's item. Its seed tags gain Spawn's seeds.
   - **Cut:** its cherry wine and pine needle wine, which were made in the cooking pot. Brewin' and Chewin's keg
     ferments and wine ages in Vinery's racks (the Vinery call).

## Left out

7. **Create: Copper & Zinc: out.** It makes copper and zinc renewable from crushed veridium and asurine. The pack
   already cut that exact route as Create Ultimate Factory's `compacting_veridium` and `compacting_asurine` ("infinite
   copper/zinc", rule 5). If Ian wants it later, it belongs at Act 7 with the other infinite sources.
8. **Copper Age Backport: out.** Friends&Foes owns the copper golem (the Press automaton, docs/automata.md). Its
   shelves repeat Handcrafted's, its copper chests repeat the storage ladder, its copper tools and armour would be
   cut (rule 6), and its 1.21.1 builds are betas.
9. **Aquaculture 2: out.** Tide is the one fishing engine (#322), and its rods and neptunium gear are rule 6 cuts.
10. **Fishermen's Trap: out.** A baited trap that catches fish passively would be a second fishing system beside
    Tide. Crabber's trap is already the bait trap, and it catches shellfish, which Tide does not.
11. **Biomancy: folded into Exile: SCP (Ian).** It has no 1.21.1 build. Its ideas (flesh machines, bio-mutation)
    become Exile: SCP specimens and containment, with original art and no Biomancy assets or names (#757).
