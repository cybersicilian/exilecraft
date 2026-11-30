[← Friendsgiving 2027 design bible (index)](../01-design.md)

### Climate, soil and living things

Crops, wild plants and animals are driven by a climate system and by the soil, as in Eco, so where and when you farm matters.

**Climate.** Every place has a temperature and a rainfall, read from four things: its biome, its altitude, the season, and local pollution. Seasons come from [Serene Seasons](https://www.curseforge.com/minecraft/mc-mods/serene-seasons) (NeoForge 1.21.1, 10.1.0.3), which already shifts temperature, snow, foliage colour and seasonal crops. Exile Core adds a climate layer on top: rainfall by biome and season, altitude cooling, and air pollution that slowly warms and dries a region (Eco's greenhouse effect, kept local). The Ledger shows the climate where you stand, and the survey map shows it for land you've surveyed.

**Crops have climate ranges.** Each crop has a temperature and rainfall range and growing seasons, in one JSON table. Inside its range it grows at full speed; outside, it grows slowly or not at all. Greenhouses (glass rooms the room scanner recognizes, with heating from Create or Oritech) stretch the season, and the space tier's sealed greenhouses ignore climate entirely.

**Pace.** The world runs on slower clocks than vanilla (Ian, 29 Nov 2026: "a more casual pace"): crops keep a third of their growth ticks, Dynamic Trees grows at a third of its default, a sub-season lasts 14 days and seasons wait while the server is empty, and to match, calories burn at half rate and food keeps three times longer. Bone meal and the work you do yourself keep their price; only time is slowed. Factors and where they live: `docs/pacing.md`.

**Soil.** Each farmland block holds three nutrients, as in Eco: nitrogen, phosphorus and potassium. Each crop uses its own mix, so planting the same crop again drains the same nutrient, and rotating crops keeps a field healthy. Nutrients come back from:

- compost, from garbage, scraps and spoiled food (nitrogen);
- bone meal and fish meal (phosphorus);
- ash from burnt fuel and wood (potassium);
- manure from fed livestock, and fallow seasons, which restore a little of everything;
- Create-made and later Oritech-made fertilizers, which restore the most but add tailings and runoff (soil pollution) if overused.

Polluted soil grows slower, so the garbage and pollution systems feed straight into farming. Farming skill levels let you read a field's nutrients at a glance, and perks raise yields and slow depletion.

**Wild flora.** Wild plants grow where the climate suits them, spread slowly, and run out if you over-harvest an area. They come back with time and the right season. Every wild plant feeds a system (meals, flasks, dyes, Tinkers materials), as the plan says.

**Fauna.** Animals live in regional populations, as in Eco. Hunting thins a region and a population regrows over time, faster in good climate and slower near pollution. Livestock needs feed, water, space and shelter, and gives manure for the soil. Fish follow water temperature and season, so the Fishing skill reads the climate too.

**Mods.** Serene Seasons for the seasons, with the Seasonal Integration data pack (GPL-3) as a starting point for crop tags. [Real Farming](https://www.curseforge.com/minecraft/mc-mods/real-farming) (NeoForge 1.21.1, ARR) is a candidate for wild crops, compost and manure bins, and pasture; it would be a private fork wired to Exile Core's soil. Exile Core owns climate, soil nutrients and wild populations, and every crop, plant and animal gets a row in their tables.

### Bees and genetics

Bees and breeding come in (Ian, 28 Nov 2026), with one rule from him: they must not be miserable. Forestry-style genetics is deep but opaque. You can't see the odds, mutations hide behind analyzers and tables you look up outside the game, a bad roll can wipe out a line you spent hours on, and progress is a grind. We keep the depth and remove the misery.

**One genome for every living thing you breed.** Bees, crops, trees and livestock share one genetics model, so there is one system to learn. Each organism carries two alleles per gene: one shows (dominant or recessive, as in Mendel), and the other is carried. The model lives in `libs/exile-rules` and is pure, tested code. Bees use it first. Crops, trees and animals follow on the same model, not three separate breeding systems.

| Organism | Genes | What they feed |
| --- | --- | --- |
| Bees | Species, productivity, lifespan, fertility, temperature and humidity range, flower, works underground, temper | Honey, wax, propolis, royal jelly, venom, pollination |
| Crops | Yield, growth speed, hardiness (climate range), soil need (their N-P-K mix), nutrition (the meal nutrients), flavor | Meals, flask reagents, trade goods |
| Trees | Growth, wood density, fruit, sap | Tinkers handle traits (density sets the trait), fruit, resin |
| Livestock | Yield (meat, milk, wool, hide), temper, hardiness, fertility, coat | Meals, leather, wool, trade |

**What makes it not miserable:**

1. **You can see the genes.** A Breeder's Loupe (Act 1, from the sketching kit) shows an organism's showing traits on its tooltip, with no analyzer and no honey cost. At Farming 30 the loupe also shows the carried alleles, and at Farming 60 it shows whether the organism breeds true. A bee or seed whose two alleles match carries a "true-bred" mark.
2. **You see the odds before you commit.** Pick two parents and the Ledger's Breeding page shows the chances for every gene in the offspring (a Punnett square, drawn), and any mutation the pair can make. For a mutation it lists each condition and whether it's met: climate, flower, soil, Resonance. Nothing is hidden or random beyond the odds on that page.
3. **Mutations are learned, not looked up.** Once you've seen both parent species, the Breeding page shows that they can mutate and what conditions they need. It shows the result as a silhouette until you breed it. You never need a wiki.
4. **Bad luck has a floor.** Each failed mutation attempt raises the next one's chance, so a mutation shown at 10% always arrives within a bounded number of tries.
5. **Lines don't die out.** A queen never leaves zero heirs, and stock doesn't decay with each generation (there's no "ignoble" drift). Losing a line takes neglect, not a single bad roll.
6. **Sensible times.** A bee generation takes minutes, not an hour. A crop generation is one growing cycle. Apiaries and fields catch up when their chunk loads (the same hourly catch-up as Exile Commons), so you don't need to keep chunks loaded to breed.
7. **Late game replaces grind.** At Act 7 a gene lab (in the Oritech fork, as one machine line) samples an allele and writes it into another organism. Once you've earned a trait, you never breed for it twice.

**How it ties in.**

- **Climate and soil:** each species' temperature and humidity range comes from Exile Core's climate. Crops' soil need draws on the field's N-P-K. Bees pollinate crops within range, which raises yield and speeds growth.
- **Chemistry:** honey is sugar, so it ferments into mead and ethanol (a fuel and a solvent). Beeswax seals jars and casks, so sealed food doesn't spoil, which is the SEALED storage rate in the spoilage rules. Royal jelly is a restorative reagent, venom a toxic one, and propolis a resin. Products go on the Materials tab's reagent list.
- **Create:** combs are pressed and spun into honey and wax on Create, then on Oritech's centrifuge at Act 7. It's the same recipe at each tier, so there is no separate bee centrifuge.
- **Skills:** Farming covers breeding, and there is no new skill. Farming XP comes from first breeds, true-bred lines and pollinated harvests.
- **Economy:** honey, mead, wax, candles and pedigree stock are trade goods in Exile Commons. Towns pay more for true-bred animals.
- **Surfaces:** apiaries are in-world surfaces. You see the frames, the comb filling and the queen through glass, and you work them by hand, not in a menu.
- **Finite world:** bees don't make ore. No bee produces metals or gems before Act 7. After that, at most a few Resonant bees gather trace Resonium, as one of the act table's paced infinite sources.

**Where it sits on the map.**

| Act | What opens |
| --- | --- |
| 0 | Wild hives and nests, smoked and robbed for honey; seed saving |
| 1 | Skeps, the Breeder's Loupe, crossing crops by planting them side by side |
| 2 | The wooden apiary with frames, opened by the Royal Comb from the Thrummother, the queen of the Waxen Hollow (Exile Frontier); breeding pens for livestock |
| 3 | The alveary, a climate-controlled multiblock (the first multiblocks) |
| 7 | The gene lab: sample and imprint alleles |

**Mods.** [Complicated Bees](https://www.curseforge.com/minecraft/mc-mods/complicated-bees) (NeoForge 1.21.1, v3.6.2, MIT, almost fully data-driven, with real diploid genetics) is the base. We take it as a private fork, move its genome into `exile-rules`, and reshape it to these rules. Its ore-producing species, its own tools and armor, and its Patchouli guide all go: gear is Tinkers-only, and the guide becomes the Ledger. Vanilla bees become the common wild species.

Turned down:

- Productive Bees (1.21.1, All Rights Reserved): bees that make ore break the finite world, and it brings its own centrifuge.
- Forestry: Community Edition: on 1.21.1 it's still an alpha (3.0.0-alpha7, LGPL-3.0). It brings backpacks, mail, power and farms that duplicate ours, and its genetics are the miserable kind.
- Gendustry and Binnie's Mods (ports): both need Forestry, and the gene lab covers Gendustry's job.

### Chemistry and alchemy

Alchemy is applied chemistry. Every material in the pack is made of elements on one periodic table, and every process that changes a material is a reaction you can read. That covers ore, metal, flask, fertilizer and smoke. There is no separate magic substance, no second ore list and no potion system beside it.

**The table.** [ChemLib](https://www.curseforge.com/minecraft/mc-mods/chemlib) (1.21.1-2.1.4 on NeoForge; its code is LGPL-2.1) supplies the elements, compounds, metals, gases and fluids as shared items, plus a periodic table screen. The UI kit reskins that screen as the Chemist's Chart. The pack shows only the elements its world uses, about 35 real ones. The rest are hidden in EMI and cannot be obtained, so the chart never shows a dead square. Alchemistry's machines are cut. Its dissolver turns anything into elements, which breaks the finite world and duplicates Create's processing.

**Fantasy elements.** Row 8 of the chart holds six elements that the real table lacks. Each comes from one place in the story and has one job.

| Element | Symbol | Where it comes from | What it does |
| --- | --- | --- | --- |
| Resonium | Rs | Starfall shards, from Act 3 | The root of Arcana. Resonance is stored Resonium charge, so enchanting, Tinkers modifiers and spell devices spend it |
| Tensium | Tn | The Gearward Reach | Spring steel's alloying agent, and it stores kinetic energy in Create springs and flywheels |
| Pyrrhium | Py | The Kiln Reach | Kiln glass, and heat without fuel (superheating without blazes) |
| Fulgurium | Fg | The Stormwire Reach | Charged copper, and the wiring's top tier: lossless signal and power |
| Prismium | Px | The Prism Reach | Starlit crystal, which turns light into power; the Stellar Cannon's lens |
| Nullium | Nl | The Dark Realm | The last element. It unmakes other matter, and the Hollow Star is made of it |

The ore table's Reach materials (spring steel, kiln glass, charged copper, starlit crystal) become the alloys and compounds of these elements.

**Ores are minerals.** Each ore block is a mineral, and its tooltip shows the formula. Examples are hematite Fe₂O₃, chalcopyrite CuFeS₂, cassiterite SnO₂, galena PbS, sphalerite ZnS and bauxite. The ore data pack places them. Processing is chemistry done on Create: crush, wash, roast, reduce and refine. Each step frees elements and byproducts:

- Roasting sulfides gives off sulfur dioxide.
- Reducing with coke gives off carbon dioxide and leaves slag.
- Refining galena yields silver.

Better processing recovers more of each element. That is the pack's rule that tech improves outputs, put in chemical terms.

**Metals and alloys.** Tinkers' smeltery melts elements and alloys them by ratio. Bronze is Cu₃Sn, brass is Cu₂Zn, electrum is gold with silver, and steel is iron with carbon. Each material's traits follow from its elements: lead is heavy and soft, and tin resists corrosion. The trait list then reads as chemistry, not as arbitrary.

**Soil.** The N-P-K of soil is literal nitrogen, phosphorus and potassium. Fertilizers are compounds:

- Saltpeter (KNO₃).
- Bone ash (calcium phosphate).
- Potash (K₂CO₃), made from wood ash.
- Ammonia from a Haber line, at Act 7.

Farming XP rewards keeping all three in balance.

**Pollution.** Pollution is made of compounds. CO₂ and SO₂ go into the air, where they drive climate and acid rain. Slag and heavy metals (lead, mercury and arsenic) go into soil and water. Scrubbers and slag processing turn them back into useful elements, so cleaning up is part of production, not a tax.

**Alchemy and flasks.** A flask (PoE-style, owned by Exile Core, its body cast in the smeltery) is a solvent plus reagents. Each compound carries properties: restorative, stimulant, toxic, volatile, catalytic or resonant. A flask's effect, strength and side effects come from those properties. Brewing is therefore designing a formula, and the formula is written on a recipe card, like a production pattern. Vanilla brewing is removed. Explosives are chemistry too. Black powder is KNO₃ with sulfur and carbon, and later propellants use Pyrrhium and Fulgurium.

**Food.** Nutrients stay carbs, protein, fat and vitamins. Chemistry enters the kitchen in three places:

- Salt (NaCl) slows spoilage.
- Lye is used in curing and soap.
- Fermentation turns yeast and sugar into ethanol, which is also a fuel and a solvent.

**Skills.** There is no new skill:

- Smithing covers metallurgy.
- Arcana covers alchemy and the fantasy elements.
- Farming covers fertilizer.
- Engineering covers the large processing lines.

The Chemist's Chart fills in as you first isolate each element, like the bestiary. A higher Arcana level reveals more detail about each reaction.

**One sulfur.** Some mods bring their own sulfur, saltpeter, lead or silver: Create addons, Oritech and Tinkers among them. Those items are unified to ChemLib's through `c:` tags and Almost Unified, and the duplicates are hidden. Elements unlock in the order of the act table's materials column.

### Units: energy, power and fluids

As in Factorio, the pack measures energy in one set of units, and every fuel, machine, wire and engine speaks it. Energy is in joules (kJ, MJ, GJ) and power is in watts (kW, MW). Fluids are in millibuckets, where 1,000 mB is one bucket and one cubic metre. Temperature is in °C. No mod's own unit appears in front of the player.

**The conversions.** These are fixed and written down once, in Exile Core:

| What | Inside the mod | What the player sees |
| --- | --- | --- |
| Burnable fuel | vanilla burn ticks | 1 burn tick is 2.5 kJ, so a burner at full fire draws 50 kW. Coal is 4 MJ |
| Electricity | FE (Forge Energy, used by Oritech and the rest) | 1 FE is 100 J, so 1 FE per tick is 2 kW |
| Rotation | Create's stress units (su, already scaled by speed) | 1 su is 10 W, so one steam engine at 16,384 su makes about 164 kW |
| Heat | Create's heat levels, boiler and Pyrrhium heat | kW of heat into a boiler; steam carries a temperature |
| Fluid fuel | mB | MJ per bucket |
| Food | calories | kcal, shown as Cal; 1 Cal is 4.184 kJ, so food is energy in the same ledger |

**Fuel values come from one table.** The `exile/fuels` data table gives every burnable item its value in MJ. Exile Core sets furnace burn times from it, so vanilla furnaces, Create's blaze burners, Tinkers' smeltery and Oritech's generators all agree. Fuel values follow chemistry: wood, then charcoal, then coal, then coke, then refined fuels, then Pyrrhium. A fuel that is not in the table burns at its vanilla time and shows the converted value.

**Conversion costs something.** Each step between rotation, electricity and heat goes through a machine with an efficiency below one (alternators, electric motors, boilers). Better tiers convert with less loss. That is the Eco rule again, and it means no loop makes free power. The power column of the redundancy audit stays: Create's rotation comes first, electricity starts at the Oritech tier, and both are measured in watts.

**Where it shows.** Every tooltip, the factory planner, Create's goggles, the Oritech fork's screens and EMI all show the same units, through the UI kit. Machines show what they use and what they make (“Uses 90 kW”, “Makes 1.6 MW”). Fuels show their value (“Fuel value 4 MJ”). Vehicles show their engine power and their fuel per kilometre. Multiblocks show their rated power. The style guide sets the number format.

### Shaders and performance

The pack should look warm and lamplit and run well on a friend's laptop. There is one renderer, one shader pipeline and one set of optimizations, chosen to work with Create's Flywheel.

| Job | Mod | Why this one |
| --- | --- | --- |
| Renderer | Sodium (official NeoForge build) | The fastest chunk renderer on 1.21.1. It replaces Embeddium, Rubidium and OptiFine, none of which ship |
| Shaders | Iris, with Iris & Oculus Flywheel Compat | Shader packs on Sodium; the compat mod keeps Create's moving contraptions visible with shaders on |
| Culling and batching | Entity Culling, ImmediatelyFast | They skip hidden entities and block entities and batch HUD and text drawing. That matters with many machines and the parchment UI |
| Memory and startup | ModernFix, FerriteCore | Faster launch and much less memory with a large mod list |
| Server ticks | Lithium (NeoForge build) | Cheaper ticking for mobs, hoppers and chunks, without changing game rules |
| Profiling | spark | A profiler for finding the slow machine or mod. The pack tests use it too |
| Block-face culling | More Culling | Skips hidden leaf faces, item frames and paintings, the cost of a forested pack full of museum walls (#324) |
| Renderer settings | Sodium Extra, Reese's Sodium Options | More switches for weak machines, on one searchable settings screen (#324) |
| Recipe lookups | FastSuite | Cached recipe matching for crafters and Create, on the server (#324) |
| World generation | Noisium (on trial) | Faster terrain noise for Chunky pre-generation, kept only if a seed check shows the same terrain (#324) |

C2ME is left out for now, because its threaded world generation is risky with the ore data pack and the Frontier biomes. It can be tried later behind a test.

**The shader pack.** The default is Complementary Reimagined on a pack-set profile: warm lamplight, soft shadows, light bloom and no heavy motion blur. It suits the brass-and-parchment look and the look-by-act table. Each Reach and the Dark Realm get their own colour grading through the shader's per-dimension settings, so the style guide's palette for each place survives with shaders on. MakeUp UltraFast is the fallback for weak machines. Shaders ship switched on, and the settings screen turns them off in one click.

**The budget.** With shaders on, the target is 60 fps at 12 chunks on a mid-range laptop in a busy Act 6 base. With shaders off, it is 90 fps. The pack tests measure both with spark in a saved benchmark world, and a mod that blows the budget gets fixed, configured or cut. This is part of the one-mod rule.

## Multiblocks

Ian loves Oritech as a concept: big, animated multiblock machines, with upgrades as addon blocks you attach. It has a NeoForge 1.21.1 build (1.2.14, 28 Nov 2026; the 1.21.1 branch now gets bug fixes only). Its source is public under CC0 on GitHub (Modrinth lists CC-BY-4.0), and some models and textures are adapted from Techarium under CC BY-NC.

**Decision: fork Oritech privately and fit it to the pack**, rather than take it as is or write our own from scratch. It already has the hard part (animated multiblocks and addon-block upgrades), and the fork lets us change it at the source. The fork stays private, like the others.

What the fork changes:

1. **Look.** Retexture to the pack's brass, copper, iron and glass look (see the style guide). Machines stay animated: you should see the gears turn, the hammers fall and the furnace glow.
2. **Power.** Early Oritech machines run on Create rotation through a gearbox input. FE machines come later, matching the ladder: Crafts and Additions at Act 3, then Mekanism and AE2 power at Act 7.
3. **Ores and outputs.** Oritech's ores and worldgen are switched off. Its processing chains join the one ore chain, and each step it adds gives more output per ore than Create alone, so tech improves output, as the design principle says.
4. **Gear.** Its electric tools and armor are removed under the gear rule. Its tools come back as Tinkers modifiers where they fit (a drill head, a jetpack module).
5. **Augments.** Oritech's player augments become Exile Core stat sources and talent nodes, made at the Augment Station and gated by act.
6. **Pollution and garbage.** Its generators and processors feed the pollution and garbage systems, and its filters and recyclers become the cleaner tier.
7. **Infinite sources.** Its quarries, lasers and pumps respect depletion, and nothing infinite comes before Act 7.

**Native multiblocks of our own.** Exile Core adds a small multiblock framework (a structure defined in data, a controller block, and addon blocks for upgrades), and our own machines use it: the storehouse, the forging step's bloomery and power hammer, the Harmonizer, and the Stellar Cannon. They share Oritech's look and upgrade style, so the two read as one family.

**Where multiblocks sit on the map:**

| Act | Multiblocks |
| --- | --- |
| 1 | Bloomery and the first forge (ours) |
| 3 | Storehouse (ours), scrubbers; ore processing stays Create's |
| 4 | Power hammer and quench tank (ours); Immersive Engineering's multiblocks fill Acts 4 to 6 (#329) |
| 7 | Oritech opens, gated on nickel: its pulverizer, foundry, centrifuge and assembler, large reactors and generators, laser drills, the endless well |
| 8 | Oritech's particle accelerator, Hardmode processing |
| 9 | The Stellar Cannon (ours) |

This is tracked in issue #8 in the pack repo.

