This tab is the one material table that the Design tab's content spec asks for: every ore, metal, alloy, fantasy element and raw material, with its act, where it comes from, and what smelting, smithing and alchemy do with it (Ian, 28 Nov 2026). It wins on what each material is made of, its recipe and its act. Where ore spawns (heights, vein sizes) stays in `docs/worldgen.md` and `datapacks/exile-ores`, which world generation owns. The chemistry rules it follows are under Chemistry and alchemy on the Design tab.

## How materials flow

&#91;embedded content: material flow · sources, one processing chain, the chart, three uses\]

Every material takes the same road. It is mined or dropped, processed on one chain whose machines get better by act, and lands on the Chemist's Chart as elements and compounds. From there it goes to three places: smelting and alloying (and on to smithing), alchemy, and machine parts. What the chain gives off as byproducts is pollution until a scrubber turns it back into elements.

## The rules

1. **One item per element, one item per alloy.** ChemLib supplies the element items. Each alloy has one item, from the mod that first makes it in act order. Almost Unified hides every copy (one copper, one sulfur, one steel, one electrum).
2. **One recipe per alloy and per ore step.** Machines are tiers of the same recipe: by hand, then Create, then Oritech. A later machine is faster or recovers more, but it never makes the same output from different inputs.
3. **Chemistry sets the traits.** A material's Tinkers traits follow from its elements: lead is heavy and soft, tin resists corrosion, steel takes a temper and copper doesn't.
4. **Every solid material has a Tinkers row.** Its act, its heat level, its part roles and how it behaves on the anvil. A material without a row doesn't enter the pack.
5. **Act tier is mining tier.** A tool mines its own act's materials and below, so nothing needs extra gating.
6. **Finite before Act 7.** Ores deplete, nothing respawns, and no material has an infinite source until the act table says so.

## Heat

One heat ladder runs through every fire in the pack, set by the fuel table (`exile/fuels`, in MJ). Each material needs a heat level to melt, so heat is a gate as much as a cost.

| Heat level | Fuel | Act | What it can melt | Create's name |
| --- | --- | --- | --- | --- |
| Fire | Wood, charcoal, coal | 0 | Tin, lead, zinc, copper, silver, gold, bronze, brass, cast iron | Heated |
| Hot | Coke, lava (finite before Act 7) | 1 | Iron | Heated |
| Blazing | A blaze in the burner, blaze powder; from Act 7 also Source in a Sorcerer Blaze Burner (Create Ars Nouveau: Heated on Source, Superheated with four source tubes) | 4 | Steel, cobalt, netherite, platinum, the Nether alloys | Superheated |
| Starfire | Pyrrhium, fuel-free | 10 | The Reach exotics and space metals | Superheated |

The furnace, Create's burner and Tinkers' heaters all read this ladder, so there is no separate hearth block. Forging heats a blank in whatever fire you have. One change to Create: its burner burns coal without a blaze for Heated from Act 1, so brass is possible before the Nether opens. A captured blaze makes it Superheated from Act 4, and Pyrrhium makes it Superheated with no fuel at Act 10.

## Ores and minerals

Each ore block is a mineral, and its tooltip shows the formula. Processing frees the elements in it, and the byproducts go into the pollution model.

| Ore | Mineral | Act | Frees | Notes |
| --- | --- | --- | --- | --- |
| Coal | Coal, mostly C with some S | 0 | Carbon; burning gives CO₂ and SO₂ | Fuel. Roasted into coke at Act 1, giving off coal tar |
| Copper | Native copper Cu; in deepslate, chalcopyrite CuFeS₂ | 0 | Cu; chalcopyrite also gives Fe and S | The first metal |
| Iron | Hematite Fe₂O₃; in deepslate, magnetite Fe₃O₄ | 1 | Fe; reducing with coke gives CO₂ and slag | Magnetite feeds the first electric coils (Act 3) |
| Zinc | Sphalerite ZnS | 1 | Zn, S | Brass |
| Tin | Cassiterite SnO₂ | 1 | Sn | Bronze, bell metal, solder. Not placed yet: proposed in river gravel and granite |
| Cinnabar | HgS | 1 | Cinnabar Dust for electronics and charged cells. Roasting frees toxic mercury. | Signal Wire |
| Gold | Native gold, Au with some Ag | 2 | Au, Ag | Contacts, electrum, rose gold |
| Lead | Galena PbS | 2 | Pb, S; refining over bone ash yields silver | Not placed yet. The only silver source besides gold, so it is the Act 2 source of silver (money is gem beads, not metal coins) |
| Amethyst | Amethyst, SiO₂ with Fe | 2 |  | Amethyst bronze, optics. From geodes |
| Lapis | Lazurite, a sodium aluminosilicate with sulfur | 3 | Na, S; the pigment ultramarine | The first multiblock lenses |
| Nether quartz | SiO₂ | 4 | Si, once Act 7 can reduce it | Glass, AE2, silicon |
| Cobalt | Cobaltite CoAsS | 5 | Co, S; arsenic (toxic) | The Nether rework places it. Tinkers' own cobalt ore is switched off |
| Ancient debris | Netherite scrap | 5 |  | Netherite |
| Diamond | C | 6 |  | Adamant, drill bits, enchanting tiers |
| Echo-bearing ore | Resonium bound in sculk (calcium phosphate) | 6 | Rs, Ca, P | Echo resonators, bone ash |
| Nickel | Pentlandite (Fe,Ni)₉S₈ | 7 | Ni, Fe, S | Adamant, energite. Moves from Oritech's ore generation into the ore data pack |
| Crude oil | Hydrocarbons, from Oritech's oil springs | 7 | Refined fuels, plastic, CO₂ | Finite wells; they never refill |
| Uranium | Uraninite UO₂ | 8 | U | Oritech's reactor. Moves into the ore data pack |
| Platinum | Sperrylite PtAs₂, in the End | 8 | Pt, As | Catalysts, duratium. Moves into the ore data pack |
| Nether gold | Native gold in netherrack | 4 | Au | Gold nuggets in the Nether |
| Titanium | Ilmenite FeTiO₃ | 8 | Ti, Fe | Rocketnautics' hulls and engines. Moves into the ore data pack |
| Spodumene | Spodumene LiAlSi₂O₆ | 8 | Li, Al, Si | CelesTech's lithium. Moves into the ore data pack |
| Emerald | Beryl, Be₃Al₂Si₆O₁₈ coloured by chromium | 2 | Be, Al, Si, O | A gem, never money: the Tinkers emerald modifier and reinforcement, the emerald block, and gemcutting. Mountains only |

Story materials from the Frontier biomes and the Starfall, each a row the ore data pack owes:

| Material | What it is | Act | Where | Notes |
| --- | --- | --- | --- | --- |
| Starglass | Silica fused by a falling star, with a trace of Resonium | 1 | Starfall craters (the crater event places it) | The first star material. Its Resonium can only be refined out from Act 3 |
| Shardglass | Silica holding soured (Dissonant) Resonium | 2 | Crystal clusters in the Dissonance | The Harmonizer purifies it |
| Verdigris | Copper carbonate Cu₂CO₃(OH)₂, the green patina, with Resonium | 3 | Veins in the Verdigris Wilds | Verdigris alloy |
| Reach exotics | One per Reach, the fantasy elements' alloys and compounds | 10 | Each Reach | Below, under Fantasy elements |
| End and asteroid ores | To be set with the CelesTech fork | 8 to 9 | The outer End, asteroid rockets | Asteroid rockets return only what maps don't drop |

AE2's meteorites become the Starfall craters: one falling-star structure gives Starglass, sky stone and the inscriber presses, and world generation places it.

## The processing chain

One chain, five steps, three tiers. Each tier runs the same steps and recovers more of each element (yields are first drafts, tuned in playtest).

| Step | What it does | By hand (Act 0) | Create (Act 1 to 6) | Oritech (Act 7 on) |
| --- | --- | --- | --- | --- |
| Crush | Breaks ore into grains | A hammer on a stone | Crushing wheels, millstone | Pulverizer |
| Wash | Separates the heavy grains | A pan in water | Fan through water | Fragment forge |
| Roast | Burns off sulfur; coal becomes coke | The furnace | Fan through fire | Its furnaces, with SO₂ captured |
| Reduce | Takes the oxygen out with carbon | The furnace with coal | Heated mixing basin | Foundry |
| Refine | Splits out the minor metals | None | Byproduct nuggets from washing | Centrifuge |
| Yield per ore |  | About 1 ingot | About 1.5, plus byproducts | About 2.5, plus all byproducts |

Oritech's own clump-and-gem chain is the third tier of this chain, renamed to these steps. Its gem step needs fluix as a catalyst.

## Metals and alloys

Every row is a Tinkers material. "Made in" is the first machine that can make it. Later tiers run the same recipe.

| Material | Recipe | Act | Heat | Made in | Tinkers role and trait | On the anvil |
| --- | --- | --- | --- | --- | --- | --- |
| Copper | Cu | 0 | Fire | Furnace | Heads and plates; cheap to repair | Hand-forged from ingots; work-hardens, no temper |
| Bellbronze (bell metal) | Cu₄Sn (4 : 1) | 1 (drop), 3 (made) | Fire | The Tolling Ring's drop, then mixing | Heads whose hits ring nearby enemies | Brittle: can't be folded |
| Brass | Cu₂Zn (2 : 1) | 1 | Fire | Create mixer, heated | Fittings, handles, bindings; Create's brass tier | Casts cleanly, no temper |
| Iron | Fe | 1 | Hot | Furnace, smeltery | The first strong heads | Hot-worked; too little carbon to harden |
| Cast iron | Fe with about 4% C | 1 | Fire | Smeltery, iron with coal | Heavy, brittle heads; cheap armor | Cast only; can't be hammered. Replaces Tinkers' pig iron |
| Rose gold | Cu with Au | 2 | Fire | Create mixer | Bindings; luck on drops | Soft |
| Electrum | Au with Ag (1 : 1) | 2 | Fire | Create mixer | Contacts and Resonance parts; conductive | Soft |
| Lead | Pb | 2 | Fire | Furnace | Heavy heads with knockback; later, shielding | Soft, no temper |
| Silver | Ag | 2 | Fire | Refining galena and gold | Heads that bane undead | Folds with copper into mokume-gane |
| Bronze | Cu₃Sn (3 : 1) | 3 | Fire | Create mixer | Tough heads and armor; doesn't corrode | Work-hardens |
| Verdigris alloy | Cu with Verdigris | 3 | Fire | The Mossback Engine's drop, then mixing | Grows back durability in sunlight | Soft |
| Amethyst bronze | Cu with amethyst grit | 3 | Fire | Create mixer | Kept from Tinkers; crystal-edged heads | Work-hardens |
| Steel | Fe with about 1% C | 4 | Blazing | Smeltery foundry, superheated mixing | The backbone tool metal | Quench and temper; folds into Damascus |
| Scorchsteel | Steel with blaze powder | 4 | Blazing | The Foundry Keeper's drop, then foundry | Fire-touched heads | Quenched in lava only |
| Cobalt | Co | 5 | Blazing | Foundry | Light, fast heads | Hot-worked |
| Manyullyn | Co with netherite scrap (3 : 1) | 5 | Blazing | Foundry | Heavy hitters | Hot-worked |
| Hepatizon | Cu with Co and quartz | 5 | Blazing | Foundry | Defensive heads and armor | Hot-worked |
| Netherite | 4 scrap with 4 Au | 5 | Blazing | Foundry | Top Overworld armor | Hot-worked; no smithing-table upgrade |
| Starsteel | Steel with a Nether Star | 7 | Blazing | Foundry | The top tier before the End; it carries Resonance | Quench and temper |
| Nickel | Ni | 7 | Hot | Oritech | An alloying metal, not gear |  |
| Adamant | Ni with diamond | 7 | Blazing | Oritech foundry | Very hard heads; machine parts | Hot-worked |
| Energite | Ni with fluix | 7 | Blazing | Oritech foundry | Power parts only, not gear |  |
| Biosteel | Fe with biopolymer | 7 | Hot | Oritech foundry | Bio machine parts only |  |
| Platinum | Pt | 8 | Blazing | Oritech | Catalysts | Soft |
| Duratium | Pt with netherite | 8 | Blazing | Oritech foundry | Late machine frames; armor plates | Hot-worked |
| Prometheum | Pm, made in Oritech's atomic forge | 9 | Starfire | Atomic forge | Oritech's top material |  |
| Engine bronze, gunmetal, drill carbide | Cu with Al; Cu₈₈Sn₈Zn₄; tungsten carbide WC | 9 |  | The second-wave hangars' loot only | The war engines' materials | Hot-worked |
| Space metals | To be set with the CelesTech fork | 8 to 9 | Starfire | CelesTech |  |  |

**Slime islands and their materials stay** (Ian, 28 Nov 2026). Tinkers' slime islands spawn, and two Frontier slime bosses tie into them: the Ooze Regent at Act 1 and the Gleam Consort at Act 9. World generation places the islands; Tinkers and Exile Tinkers own their materials; Frontier adds only the bosses, their summons and drops.

| Island | Where | Act | Wood | Slime and metal |
| --- | --- | --- | --- | --- |
| Earth slime | Overworld, on the sea and the surface | 0 | Greenheart | Earth slime; slime bindings |
| Sky slime | Overworld, floating | 1 | Skyroot | Sky slime; slimesteel (iron with sky slime and seared stone), the Ooze Regent's congealed slime |
| Blood slime | The Nether ceiling (placed by the Nether rework) | 4 | Bloodshroom | Ichor; queen's slime (cobalt, gold, magma cream) and cinderslime at Act 5 |
| Ender slime | The outer End | 8 | Enderbark | Ender slime; gleam gel from the Gleam Consort at Act 9 |

Tinkers' pig iron stays replaced by cast iron, and nahuatl is cut. Every other Tinkers material not listed here is cut.

## Fantasy elements

The six Starfall elements at the centre of the Chemist's Chart, from the Design tab, with the materials each one makes. Minecraft's own fantasy substances (cinnabar, glowstone, blaze, soul, slime, ender) fold into them, as the Design tab's makeup table says.

| Element | Act | Source | Materials it makes | Smithing | Alchemy |
| --- | --- | --- | --- | --- | --- |
| Resonium Rs | 3 | Refined from Starfall shards, Starglass and echo ore | Resonium salts; the charge in certus quartz (SiO₂ with Rs, Act 7); the heart of a Nether Star | Resonance spent on modifiers | Resonant reagents |
| Tensium Tn | 10 | The Gearward | Spring steel (steel with Tn) | Elastic heads and bows that store a strike |  |
| Pyrrhium Py | 10 | The Kiln | Kiln glass (glass with Py) | Starfire heat, fuel-free | Volatile reagents, propellant |
| Fulgurium Fg | 10 | The Stormwire | Charged copper (Cu with Fg) | Energy-weapon modifiers | Volatile reagents, propellant |
| Prismium Px | 10 | The Prism | Starlit crystal | The Stellar Cannon's lens |  |
| Nullium Nl | 10 | The Dark Realm | None: it unmakes matter |  |  |

## Other materials

| Material | Act | Source | Smelting | Smithing | Alchemy and other uses |
| --- | --- | --- | --- | --- | --- |
| Wood, every species | 0 | Trees, felled the Eco way | Burns to charcoal; ash becomes potash | Handles; a species' density sets its trait | Potash, tannin from bark, fermentation |
| Stone (andesite, granite, diorite, tuff, deepslate, basalt) | 0 | Everywhere | Andesite becomes andesite alloy | Rock heads (Act 0) | Building; stockpiled as blocks |
| Flint | 0 | Gravel |  | The first heads | Fire starting |
| Bone | 0 | Mobs, fish | Burns to bone ash, Ca₃(PO₄)₂ | Bone heads and handles | Phosphorus fertilizer; cupels for refining silver |
| Clay | 0 | Rivers | Fired to bricks; with sand and gravel, seared bricks for the smeltery (Act 1) |  |  |
| Sand and glass | 0 | Beaches, deserts | Fired to glass |  | Flask bodies |
| Hides and leather | 0 | Fauna | Tanned with bark tannin and lye | Bindings; light armor |  |
| Fiber and string | 0 | Plants, spiders |  | Bindings, bowstrings |  |
| Andesite alloy | 0 | Andesite with a copper or iron nugget |  |  | Create's first tier. Copper nuggets are added so Act 0 has it before iron |
| Obsidian | 4 | Lava meeting water (finite) |  | Plates | Create's sturdy sheet |
| Basalt and blackstone | 4 | The Nether | With quartz, scorched bricks for the foundry |  |  |
| Certus quartz | 7 | Grown in Resonance-charged water |  |  | AE2 processors; charged certus makes fluix |
| Fluix | 7 | Charged certus with Cinnabar Dust and quartz |  |  | AE2 and Oritech power parts; Oritech's fluxite merges into it |
| Silicon | 7 | Reduced from quartz |  |  | AE2 and Oritech processors |
| Plastic | 7 | Refined from crude oil |  |  | Oritech parts |

## Fuels

Values follow the units rule on the Design tab (1 burn tick = 2.5 kJ, coal = 4 MJ). The others are first drafts that follow chemistry.

| Fuel | Value | Heat | Act | Notes |
| --- | --- | --- | --- | --- |
| Wood log | 1 MJ | Fire | 0 | Gives ash |
| Charcoal | 3 MJ | Fire | 0 | Burned from wood |
| Coal | 4 MJ | Fire | 0 | Pollutes most per MJ |
| Coke | 6 MJ | Hot | 1 | Roasted from coal; the reducer for iron |
| Lava | 50 MJ per bucket | Hot | 1 | Finite before Act 7 |
| Blaze powder | 6 MJ | Blazing | 4 | From the reworked Nether |
| Refined oil fuels | Set with Oritech's generators | Hot | 7 |  |
| Uranium | Oritech's reactor |  | 8 |  |
| Pyrrhium | Fuel-free | Starfire | 10 |  |
| Starlight | CelesTech's star power |  | 9 | Electric only |

## Smelting

1. **Act 0, the furnace.** Ores smelt at about one ingot each. Copper, tin, lead, gold and iron all work, iron once coke exists.
2. **Act 1, the smeltery.** Seared bricks, solid fuel or lava. It melts and casts blanks and parts, and casts cast iron from iron and coal. Create's heated mixer makes the first alloys: brass, then rose gold and electrum at Act 2 and bronze at Act 3.
3. **Act 4, the foundry.** The Keeper's Crucible opens the smeltery's alloy tank and Blazing heat: steel, then the Nether alloys at Act 5. Scorched bricks come from the Nether.
4. **Act 7, Oritech's foundry.** The same alloy recipes, faster, plus Oritech's own alloys.
5. **Act 10, Starfire.** Pyrrhium melts the Reach exotics without fuel.

Melts carry impurities from the ore. A melt from Create-washed ore is cleaner than one from the furnace, and impurities show up later as flaws on the anvil. That's how better processing reaches the gear.

## Smithing

The forging steps from the What's in the pack tab, with the act each one opens and the metals it suits:

| Step | Opens | What it does | Which metals |
| --- | --- | --- | --- |
| Hand forge | Act 0 | Hammer an ingot into a part on a stone anvil, without a cast. Quality tops out low | Copper |
| Cast a blank | Act 1 | The smeltery casts a rough blank; the cast sets the family | Every castable metal |
| Heat and shape | Act 1 | Draw the metal out over the part's sprite on the anvil; blows and marks set quality | Every metal but cast iron |
| Fold | Act 2 | Mokume-gane from two soft metals (copper with silver or gold) | Non-ferrous metals |
| Fold | Act 4 | Damascus from two steels | Steels |
| Quench and temper | Act 4 | Water, brine, oil or Create forge oil; the wait before quenching sets the temper color | Steels only, as in real metallurgy. Other metals work-harden instead |
| Assemble | Act 0 | The Tinker Station, as usual | Everything |
| Automate | Act 1 to 7 | Create presses blanks at a fixed quality from Act 1; Masterwork by machine opens at Act 7 | Patterns forged by hand once |

There is one anvil. The vanilla anvil becomes the forging anvil (stone at Act 0, iron at Act 1, steel at Act 4, and a steel anvil is needed to work steel). Combining moves to the Tinkers modifier worktable, as the What's in the pack tab says. Smithing XP comes from smelting, casting and forging. A melt's purity and your forging quality both feed the Apotheosis bridge's affix slots.

## Alchemy

Alchemy draws on the same chart. A flask is a solvent plus reagents, and each compound carries properties (restorative, stimulant, toxic, volatile, catalytic or resonant) that set its effect, strength and side effects.

| Reagent | Formula | Act | Source | Properties | Also used for |
| --- | --- | --- | --- | --- | --- |
| Water | H₂O | 0 | Anywhere | Solvent | Quenching |
| Plant extracts | By species | 0 | Every crop and wild plant | Restorative, stimulant or toxic, by species | Meals |
| Salt | NaCl | 0 | Evaporating seawater | Restorative, a little | Slows spoilage; brine quench |
| Bone ash | Ca₃(PO₄)₂ | 0 | Burned bone |  | Fertilizer; silver refining |
| Potash and lye | K₂CO₃, KOH | 1 | Wood ash |  | Soap, curing, tanning |
| Saltpeter | KNO₃ | 1 | Cave crusts, manure heaps | Volatile | Black powder; fertilizer |
| Sulfur | S | 1 | Roasting sulfide ores | Volatile | Black powder; sulfuric acid |
| Ethanol | C₂H₅OH | 2 | Fermenting sugar with yeast | Solvent, stimulant | Fuel, stronger flasks |
| Mercury | Hg | 2 | Roasting cinnabar | Toxic | Poisons; a pollutant |
| Sulfuric acid | H₂SO₄ | 3 | SO₂ from roasting, caught by scrubbers | Volatile, catalytic | Refining, batteries |
| Resonium salts | Rs | 3 | Refining Starfall materials | Resonant | Resonance flasks; Arcana |
| Arsenic | As | 5 | Roasting cobaltite and sperrylite | Toxic | Poisons; a pollutant |
| Ammonia | NH₃ | 7 | A Haber line, with an iron catalyst |  | Fertilizer |
| Platinum | Pt | 8 | Sperrylite | Catalytic | The strongest flasks |
| Pyrrhium and Fulgurium salts | Py, Fg | 10 | The Kiln and the Stormwire | Volatile | Late propellants |

Flasks belong to Exile Core: the item, its charges, its affixes and the table that turns reagent properties into effects. Reagents are mixed in Create basins, and the flask body is cast in the smeltery from glass, so its material sets charges and duration: glass (Act 1), Starglass (Act 1), Shardglass (Act 2) and kiln glass (Act 10). Arcana XP comes from brewing and from isolating each element for the first time.

## Industrial chemistry: the best of Mekanism

Mekanism stays out, but its best ideas come in as native recipes on Create, Oritech and Exile Core (Ian, 28 Nov 2026). Each one extends a chain we already have, so nothing gets a second processing path.

| Mekanism idea | How it lands here | Act |
| --- | --- | --- |
| Ore multiplication tiers (2x to 5x) | Two more tiers on the Refine step of the one processing chain: acid leaching (sulfuric or hydrochloric acid, about 3.5 ingots per ore) at Act 8, and dissolve and crystallize (about 5) at Act 9. Same steps, better yield | 8 to 9 |
| Gases as their own resource | Gases are fluids in sealed vessels (Create and Oritech tanks and pipes), in mB. No separate gas system. An open basin vents its gas, and that is pollution | 3 |
| Electrolytic separator | Electrolysis: water into hydrogen and oxygen, and brine into chlorine, hydrogen and sodium hydroxide. A small cell at Act 3 (first electricity), and a PEM electrolyzer in the Oritech fork at Act 7, as a faster tier of the same recipe. Ian's Foundry screenshot is the look | 3, 7 |
| Thermal evaporation plant | The evaporation tower, a multiblock that concentrates seawater into brine, salt and lithium with sun or heat. Salt pans at Act 0 are its hand tier | 0, 3 |
| HDPE plastics chain | Crude oil goes to a cracking column (Oritech fork), giving ethylene and fuels. Ethylene polymerizes over a catalyst into polyethylene pellets, then sheet, rod and film. Oritech's plastic sheet is that sheet. No second plastic and no bio-plastic route | 7 |
| Fission reactor | Oritech's reactor, reshaped: uranium is enriched as UF6 gas in the centrifuge, made into fuel rods, and its heat drives a coolant loop. Spent fuel yields plutonium (reused as MOX at Act 9) and radioactive waste, which must go into lead casks or it counts as pollution. It can melt down if the coolant fails | 8 |
| Fusion | Not a separate reactor: CelesTech's star power is the pack's fusion. It burns deuterium (from heavy water, by electrolysis) with tritium (bred from lithium in the fission blanket) | 9 |
| Bio-fuel and substrate | Oritech's biomass is the one bio-fuel; Mekanism's substrate is not used | 7 |
| Hydrogen as fuel | Hydrogen burns in Oritech's generators and in vehicle fuel cells (Create Aeronautics, #30) | 7 |

## Industrial materials

| Material | Made of | Act | How it's made | Used for |
| --- | --- | --- | --- | --- |
| Latex | Natural polyisoprene in water | 0 | Tapped from rubber trees (a jungle species, bred like any tree, #54) with a tap and cup | Raw rubber |
| Raw rubber | Coagulated latex | 0 | Latex dried and smoked over a fire | Create belts (instead of dried kelp), gaskets |
| Vulcanized rubber | Rubber cross-linked with sulfur | 1 | Raw rubber with sulfur, heated | Tires, hoses, seals, wire insulation, boots. There's no synthetic rubber: latex is the one source |
| Resin and pitch | Tree resins | 0 | The same tap on conifers | Glue, waterproofing, torches, propolis's cousin |
| Quicklime | CaO, from calcite or limestone | 1 | Roasted, giving off CO2 | Mortar, concrete, the flux that carries slag out of iron and steel, soil liming, tanning |
| Mortar and concrete | Lime with sand and water | 1 | Mixed in a Create basin | Building (Construction skill); vanilla concrete powder becomes this |
| Fired ceramics | Clay | 0 | Fired | Crucibles, molds, pipes, high-voltage insulators (Act 3) |
| Refractory brick | Clay with grog or quartz | 1 | Fired hot | Smeltery and foundry linings, kilns |
| Solder | Sn with Pb | 2 | Create mixer | Circuits and pipe joints |
| Lead-acid battery | Lead plates in sulfuric acid | 3 | Assembled on Create | The first stored electricity |
| Lithium | Li, from brine | 3 | The evaporation tower | Lithium batteries (Act 7), tritium breeding (Act 8) |
| Hydrogen, oxygen, chlorine | H2, O2, Cl2 | 3 | Electrolysis | Fuel; oxygen for space (CelesTech) and torches; chlorine for hydrochloric acid |
| Hydrochloric acid | HCl | 7 | Hydrogen burned in chlorine | Ore leaching |
| Sodium hydroxide | NaOH | 3 | Brine electrolysis | Soap, the alumina-free refining steps, scrubbers |
| Ethylene and fuels | C2H4; naphtha, diesel | 7 | Cracking crude oil | Plastics; vehicle and generator fuel |
| Polyethylene (plastic) | (C2H4)n | 7 | Ethylene over a catalyst | Oritech parts, AE2 cable sheathing, film |
| Carbon fiber | Carbonized polymer fiber | 8 | Plastic fiber baked in a sealed kiln | Oritech's carbon fibre strands; vehicle frames |
| Paper | Wood pulp | 0 | Pressed on Create from Act 1 | Recipe cards, the Ledger, maps |
| Cloth | Wool, flax, cotton, spider silk | 0 | Spun and woven | Bindings, sails (Aeronautics), bandages (First Aid) |
| Glue | Hide or bone glue | 1 | Boiled | Laminated handles, books |
| Dyes | Plant dyes; ultramarine from lapis | 0, 3 | Crushed and mixed | Color, ink |

## Settled by this map

Each of these is a case where two mods did one thing two ways. The audit rule decides each one.

| What | Before | Now |
| --- | --- | --- |
| Electrum | Oritech’s gold and cinnabar recipe | Au with Ag everywhere; the Oritech fork and Crafts and Additions use it |
| Steel | Oritech makes it from iron and coal dust at its first tier | One recipe, Fe with C, at Act 4; Oritech's foundry runs it faster from Act 7 |
| Fluxite and fluix | Two charged crystals, Oritech's and AE2's | One: AE2's fluix |
| Ore processing | Create's chain and Oritech's clump-and-gem chain | One chain of five steps; Oritech is its third tier |
| Heat | Furnace, Create burner, Tinkers heaters, a new forging hearth | One heat ladder; no hearth block |
| Anvils | The vanilla anvil and a forging anvil | One anvil; combining moves to the Tinkers worktable |
| Pig iron | A Tinkers alloy with no chemistry behind it | Cast iron, iron with carbon |
| Ore generation | Tinkers' cobalt, Oritech's nickel, platinum and uranium, Create's zinc | All moved into the one ore data pack |
| Meteorites | AE2's meteorites and the Starfall craters | One crater structure |
| Flasks | The Design tab says Exile Tinkers makes them; the pack tab says Exile Core | Exile Core owns flasks; the body is a smeltery casting |

## Open questions

- [ ] Tin and galena placement: river gravel and granite for tin, and which biomes for galena (world generation).
- [ ] Settled: slime islands stay, with the Ooze Regent and the Gleam Consort (Ian, 28 Nov 2026).
- [ ] The CelesTech fork's own metals, once its code is in the repo.
- [ ] Yields and fuel values, to tune in the first playtest.
