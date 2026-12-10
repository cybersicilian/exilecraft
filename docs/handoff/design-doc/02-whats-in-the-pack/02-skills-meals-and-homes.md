[← 02-whats-in-the-pack (index)](../02-whats-in-the-pack.md)

## Skills, meals and homes

How you eat and where you live set how fast you learn (Ian, 28 Nov 2026). The idea is lifted from Eco's food and housing and from RuneScape's skilling, built as our own systems in Exile Core. Ian's earlier mceco project brought Eco into Minecraft, and its designs are the first place to reuse from.

**Skills, RuneScape style.** Alongside the combat level, Exile Core tracks gathering and making skills, each levelled by doing it:

| Skill | Levelled by | What its levels unlock |
| --- | --- | --- |
| Mining | Mining ore by hand or with machines | Ore tiers, vein sense |
| Smithing | The forging step: heating, shaping, quenching | Profiles, folding, higher quality caps |
| Engineering | Building and running Create and tech machines | Machine tiers, contraption perks |
| Arcana | Running the magic-from-tech machines | Higher enchanting and spell tiers |
| Cooking | Cooking meals | Recipes, better nutrients per meal |
| Farming | Growing crops and animals | Crops, yields |
| Fishing | Catches, crates and the Netmender's quest fish | Fishing power, rarer catches; fish are meal ingredients |
| Construction | Building and furnishing homes | Furniture tiers, room bonuses |
| Exploration | Clearing maps, dungeons and bosses | Map device tiers |

Each skill level gives perks (RuneScape-style unlocks), and milestone levels give points for the talent tree, so skilling and combat feed one build.

**XP multiplier = meals × home.** Every skill's XP is multiplied by two numbers you can see in the Ledger:

- **Meals (Eco-style nutrition).** Every food has four nutrients (carbs, protein, fat, vitamins) and a calorie count. A balanced, varied diet over your last several meals gives the highest multiplier. Eating the same thing again lowers it, and rich cooked meals beat raw food. Food mods supply the variety: Farmer's Delight and the Create food addons (Garnished, Confectionery, Cafe), with 1.21.1 builds to check. Factory-made food counts as cooked, which is another tech link.
- **Home.** Each room scores on its furniture's value, variety, size and light. More of the same piece counts for less, as in Eco. Your home's best rooms set the multiplier. Furniture from Create: Interiors, the decor addons and our own items counts, and higher-tier furniture needs higher tech.

**One housing system for players and town folk.** The home score is the same one the Terraria thread uses for NPC housing: a valid room (enclosed, lit, with a door and a bed or seat) is the base, and its quality score both raises your XP and decides which town folk move in and what they sell. Exile Core owns the scoring, and Exile Frontier reads it.

**Logging, Eco style.** Chopping a tree's base fells the whole tree, which falls as a physical log entity in the direction you cut. You then buck it into pieces where it lies with a Tinkers axe or saw, and the stump has to be cleared separately. Logging is its own skill: higher levels give more logs per tree, cleaner cuts and faster bucking. Tech improves the output too: a Create mechanical saw or a sawmill gets more planks from each log than a hand saw. Candidates to borrow from: tree-felling and falling-tree physics mods (1.21.1 builds to check). The falling-log entity, bucking and stumps are written in Exile Core.

**Room scanner spec (Exile Core; Exile Frontier depends on it):**

1. **Scan.** A flood fill from a door, with a size limit. A room is valid if it's enclosed, lit, and has a door plus a bed or seat.
2. **Count.** Furniture is counted by tag. Each piece has a value from one JSON table, so Create deco, Framed, Interiors, Copycats+ and our own items can all score. Repeats within a category count for less, Eco style.
3. **Record.** One room record per room: valid or not, room type (bedroom, kitchen, workshop, hall), and room value. It's re-scanned when blocks in the room change.
4. **Players read it.** The home XP multiplier comes from the best rooms of the home you've claimed.
5. **Town folk read it.** Exile Frontier decides who can move in and how happy they are from the same record. Its own NPC rules sit on top and are described in its housing section.
6. **Tech link.** Higher-value furniture needs higher-tier materials and machines, so a better home follows tech progress.

Scanner API for Exile Frontier: room id and bounds, a claimed-by-player flag, the room's biome, a tag query over the blocks inside (for residents' work blocks), nearby rooms within a radius, and an event when a room becomes invalid.

### Cosmetics and furniture

Building should look good and pay off. Block variety and bits make homes worth building, and every piece of furniture feeds the room scanner, so a well-furnished home raises the housing score that multiplies skill XP.

| Mod | What it adds | 1.21.1 build | Licence |
| --- | --- | --- | --- |
| Chisels & Bits | Carving blocks into bits, sculpted detail | NeoForge 21.1.40 (Nov 2026), Create 6 compat | LGPL-3 |
| Chipped | Decorative variants of vanilla and modded blocks, picked at its workbenches (Ian: "that menu is ok"); the basis for decor in every family | 1.21.x | ARR (private fork if needed) |
| Handcrafted | Furniture: chairs, tables, beds, shelves, kitchens | 1.21–1.21.1 | Terrarium Licence |
| Macaw's Furniture | More furniture sets in every wood | 1.21–1.21.1 | ARR (private fork if needed) |
| Create decor addons | Interiors (seats), Deco, Design n' Decor, Copycats+ | see the Create census | per addon |
| Framed Blocks | Blocks that take any block's look | to check | to check |

How furniture counts:

1. Every furniture block gets a row in the room scanner's furniture table (one JSON file in Exile Core: tag, value, category). Mods we add later need a row before they ship, or their furniture counts for nothing.
2. Value has diminishing returns per category, so ten chairs score less than a chair, a table, a bed and a lamp.
3. Higher-value pieces need tech materials: brass fittings, glass from Create, Resonance lamps, so a better home follows the tech ladder.
4. Chiseled and bit blocks add a small decoration score per room, capped, so detail work counts but can't stand in for furniture.
5. Chipped variants count as plain blocks for the scanner; they are there for looks.

## Gear rule: Tinkers and Apotheosis only

There are no vanilla tools, weapons or armor anywhere in the pack (Ian, 28 Nov 2026). Every piece of gear is a Tinkers' Construct build, and Apotheosis adds the loot layer on top of it.

- **Tinkers on 1.21.1:** [Neo Tinkers'](https://github.com/vancevoj/neotinkers) v1.32 (17 Nov 2026) is an MIT port, on par with official Tinkers 3.12.1, that needs Neo Mantle. Its armor (plate, travelers, slimesuit), bows and shields replace the vanilla ones too. [Modern Foundry](https://www.curseforge.com/minecraft/mc-mods/modern-foundry) is the fallback. If neither holds up, we maintain our own fork.
- **Two layers, no overlap.** Tinkers owns construction: materials, parts, modifiers, the smeltery. Apotheosis owns rarity: affixes, gems and sockets rolled onto Tinkers gear that drops as loot. Tinkers tools can't take enchantments, so enchanting is rebuilt to write Tinkers modifiers instead (see Enchanting and alchemy).
- **What gets removed:** every vanilla tool, weapon and armor recipe, including the netherite smithing upgrade, plus any vanilla gear in loot tables, mob spawn equipment, villager trades and piglin bartering. Gear from other mods is removed or turned into Tinkers materials and modifiers: Cataclysm and Mowzie's weapons, Iron's Spells armor, Oritech's tools and exosuit, and AE2's certus and fluix tools.
- **What replaces it:** mobs spawn with random Tinkers gear, and loot chests roll affixed Tinkers gear with a tier that rises with map tier. The early game starts at Tinkers' part builder with flint and stone.
- **Glue we write:** an Apotheosis-to-Tinkers bridge in Exile Core that maps Tinkers tool types to Apotheosis loot categories and rolls loot as Tinkers builds with random materials, plus a removal data pack checked by a test that asserts no vanilla gear recipe or loot entry is left.

Elytra, trident and mace become Tinkers gear too (Ian, 28 Nov 2026). We write them as a Tinkers addon, **Exile Tinkers** (working name). It's a separate mod from Exile Core, so it stays reusable and can track Neo Tinkers' API.

| Vanilla item | Tinkers version | Modifiers that carry the vanilla behavior |
| --- | --- | --- |
| Trident | A thrown spear: head, shaft, binding | Loyalty, Riptide and Channeling as modifiers; Impaling as a material trait |
| Mace | A heavy hammer whose smash damage scales with fall distance | Density, Breach and Wind Burst as modifiers; heavy-metal heads (from the smeltery) hit hardest |
| Elytra | Wings on Tinkers chest armor, building on Neo Tinkers' elytra copying | Glide efficiency from the membrane material; repair and reinforcement like any Tinkers armor |
| Fishing rod | A rod tool type: rod, line, hook | Luck of the Sea and Lure as modifiers; line material sets fishing power, which the Fishing skill adds to |

The vanilla trident, mace and elytra are removed along with the other gear. Drowned drop spear parts instead of tridents, the trial chamber vault gives mace parts, and End ships hold wing membranes.

### Forging that feels like blacksmithing

Tinkers already smelts and casts. Ian wants a third, hands-on step, shaping, and every step should change both how the weapon performs and how it looks (28 Nov 2026). Exile Tinkers adds that step between the cast and the Tinker Station:

1. **Smelt.** The smeltery melts and alloys. The alloy and how pure the melt is set the material, and impurities show up later as flaws.
2. **Cast.** Casting gives a rough blank, not a finished part. The cast you use sets the family (blade, axe head, plate), and a two-metal pour gives a pattern-welded blank.
3. **Heat and shape.** Heat the metal at a hearth (better heat buys more working time), lay it on an anvil and choose the part. The part's own 16x16 sprite is chalked across the anvil's face, with the lump of metal at its root, and you draw the metal out over it with a hammer. Each blow lands on the sprite pixel you hit:
   - **Drawing out:** a blow inside the chalk line where there is no metal yet pushes metal from the lump onto the edge nearest the blow, so the part grows toward where you strike. It is done when no pixel is left to reach or the lump is spent; every pixel never reached is a hole in the part.
   - **Marks:** a blow on a full pixel thins it, and a second one tears it through; a blow just over the line throws a burr, which costs metal; below working heat a blow cracks the pixel, unless the metal can be cold-worked (copper, bronze), when it work-hardens instead. Thinning and holes stay on the part and on the finished tool, pixel for pixel.
   - **Quality:** five grades, Rough to Masterwork, from the fewest blows the part needed over the blows you struck, capped by the marks (thinning or a burr at most Fine, one hole Plain, more Rough) and by the anvil (a stone block caps at Plain). Quality is a stat multiplier, and through the Apotheosis bridge it raises the number of affix and socket slots.
   - **Folding** two metals gives a visible Damascus pattern on the texture and a small trait.
4. **Quench and temper.** Quench in water, oil or a Create-made quench fluid. How long you wait before quenching leaves temper colors on the steel (straw, bronze, blue) and trades hardness against toughness.
5. **Assemble** at the Tinker Station as usual. The finished tool shows every choice: material color, the marks of its forging, fold pattern, temper tint and a maker's mark.

The tech link: Create can press blanks into shape at a fixed quality. Heat and Create-made forge oil raise that quality, but Masterwork stays hand-made unless a late-tier machine unlocks it. As in TFC Forge, you have to forge a pattern by hand once before you can automate it.

Existing 1.21.1 mods to learn from or borrow code from:

| Mod | What it does | Use |
| --- | --- | --- |
| [TFC Forge](https://modrinth.com/mod/tfc-forge) | TFC's anvil game for Epic Knights weapons, quality grades, a Create press line (NeoForge 1.21.1, MIT; some art EUPL) | Closest fit; borrow its anvil and Create-line logic for Tinkers parts |
| [Overgeared](https://modrinth.com/project/SQL3X2Ky) | Forging quality, blueprints, polishing (NeoForge 1.21.1 beta, MIT) | Ideas for quality and polishing |
| [Temper & Tang](https://www.curseforge.com/minecraft/mc-mods/temper-tang) | Heat, timed strikes, quench, finishing (1.21.1, custom license, 0.7.2 playtest) | Reference for the quench and finish feel |

None of them work with Tinkers, so we build the shaping step into Exile Tinkers and reuse MIT code where it fits. Vanilla, TFC Forge and Overgeared gear never enter the pack, per the gear rule.

Silent Gear is out: Tinkers fills its role.

## Enchanting and alchemy

Both get overhauled, and both feed the gear and tech loops instead of sitting beside them.

**Enchanting writes Tinkers modifiers.** Vanilla enchantments can't go on Tinkers gear, so the table's output changes: it makes modifier crystals and extra modifier slots, not enchanted items.

- [Apothic Enchanting](https://modrinth.com/mod/apothic-enchanting) (1.21.1 NeoForge, MIT; the enchanting module split out of Apotheosis) supplies the table overhaul: bookshelf stats (Eterna, Quanta, Arcana), level 100, and the library. Our glue in Exile Tinkers maps its results to Tinkers modifiers, so higher Eterna gives a higher modifier tier and Quanta gives a chance of a bonus slot or a curse.
- [Create: Enchantment Industry](https://modrinth.com/mod/create-enchantment-industry) (1.21.1, LGPL) automates it: liquid experience, and the blaze enchanter writing modifier crystals on a belt. That's the enchanting-to-tech bridge.
- Enchanted books, anvils and the grindstone are reworked to match: books become modifier crystals, and anvil combining is replaced by the Tinkers modifier worktable.

**One connection between Apotheosis and Tinkers.** Apotheosis already covers most of the enchanting design space, so we don't build a second system. We join the two with one data-driven bridge in Exile Tinkers, a mapping table that every path goes through:

| Apotheosis side | Tinkers side | Where it comes from |
| --- | --- | --- |
| Enchantment and its level (Apothic Enchanting, including its new enchantments) | A modifier and its level | Enchanting table, Create blaze enchanter, loot books |
| Affix (Apotheosis adventure loot) | A modifier with a rarity color, outside the normal slot budget | Gear that drops as loot |
| Gem in a socket | A socket modifier holding the gem | Gems from bosses and maps |
| Enchanting stats (Eterna, Quanta, Arcana) | Modifier tier, bonus slot chance, rarity of the rolled modifier | Bookshelves |

Where Tinkers already has a modifier that means the same thing (Sharpness, Fortune, Protection), the bridge reuses it. Where it doesn't, Exile Tinkers adds a modifier that wraps the Apotheosis effect. The result is one list of everything a piece of gear can have, readable in one tooltip, with one set of slots, whichever path it came from.

**Accessories use the same bridge.** Frontier's accessories sit in Curios slots and their effects are Exile Core stats. The bridge gets an `accessory` loot category, so Apotheosis rolls affixes and rarity on them just as it does on Tinkers gear. Slots grow from 3 to 6 along the ladder: the Keeper's Crucible, the Ender Dragon and a CelesTech implant frame each open more.

**Alchemy becomes ARPG flasks.** Path of Exile's flasks fit the core better than vanilla potions do. Flasks are refillable, carry affixes, and recharge on kills.

- Exile Core adds flasks: life, mana, utility and unique, with affixes rolled the same way as gear. Tier rises with map tier.
- Brewing moves into tech: potion fluids are mixed in Create basins, and flasks are cast in the Tinkers smeltery (the flask's material sets charges and duration). The vanilla brewing stand is removed.
- Candidates to reuse rather than write: Iron's Spells' alchemist cauldron, Ars Nouveau's potion jars and melder, and Apothic Attributes' potion effects. Each needs its 1.21.1 build checked.

Roster additions: Apothic Enchanting (checked), Create: Enchantment Industry (checked), [Ars Nouveau](https://modrinth.com/mod/ars-nouveau) (checked on 1.21.1; All Rights Reserved; same rule as CelesTech, a private fork for personal use only if we need one).

## Magic is rooted in tech

Every magic system grows out of the tech tier the player has reached (Ian, 28 Nov 2026). The rule: each magic tier is unlocked by a tech tier's parts and powered by a tech output, and magic never gives a shortcut around a tech tier.

| Magic system | Gated by (crafting) | Fed by (power and reagents) |
| --- | --- | --- |
| Apothic Enchanting | Bookshelf tiers need Create brass, then AE2 processors, then CelesTech stellar parts | Create: Enchantment Industry's liquid experience; the blaze enchanter runs it on belts |
| Ars Nouveau | Apparatus, imbuement chamber and glyph press need the current tech tier's components | Source made from a tech fuel (Create-milled source gems, later star power) instead of only from mobs and plants |
| Iron's Spells 'n Spellbooks | Inscription table, scroll tiers and spellbooks need tech parts | Mana capacity and regen come from Exile Core stats, which tech gear and CelesTech implants raise |
| Flasks (Exile Core alchemy) | Flask casts come from the Tinkers smeltery | Potion fluids are mixed in Create basins and can be piped and automated |
| Tinkers modifiers via the bridge | Modifier crystal tiers follow enchanting tiers | Everything above |

What we write: recipe and data edits (KubeJS) for the gates, plus small bridges in Exile Core for the power side: source from a fuel, mana from stats. One test will check that no magic block can be crafted before the tech tier it's assigned to.

### The flavor: why magic runs on machines

The gates need an in-world reason, not just recipes (Ian, 28 Nov 2026). This is a first pass for the group to react to:

- **Premise: the Starfall.** Long ago the stars came down. Their light soaked into stone and metal as **Resonance**, the one substance behind every kind of magic in the pack. The players are exiles of a broken order of artificers, people who learned to work Resonance with gears instead of rituals.
- **Why tech comes first.** Raw Resonance is inert, like ore. Only motion and heat bring it out: spinning brass tunes it, smelting refines it, electricity carries it. A spellbook is a dead letter until a machine has charged its ink.
- **How each system fits the story:**
  - Create's kinetics are the tuning stage.
  - Apothic bookshelves are resonators made of brass and glass.
  - Liquid experience is Resonance in fluid form.
  - Ars source is condensed Resonance from a Create mill.
  - Iron's Spells mana is how much Resonance your body can hold, which implants and talents raise.
  - Flasks are pocket alchemy engines.
  - CelesTech closes the loop: shooting down a star is harvesting Resonance at the source.
- **Map device and bosses.** Maps are echoes of the worlds the stars fell from. Bosses grew strong by hoarding Resonance, and their cores are what powers the next machine.
- **One look and one vocabulary.** Brass, copper, glass and starlight everywhere the bridges show. Shared item names (Resonant ink, Tuned brass, Starglass, Echo map) and one texture palette across Exile Core, Exile Tinkers and the recipe edits. The core's progress screen is the **Artificer's Ledger**, written as the exile's journal, not as a quest list.
- **What we make for it:** lore text in the Ledger and in item tooltips, a resource pack that retextures the bridge items and key magic blocks in the brass and starlight palette, and Ponder-style scenes that show each magic machine being driven by a Create contraption.

## Create and every addon

The pack takes every Create addon that has a NeoForge 1.21.1 build (Ian, 28 Nov 2026). Our census is the [Create Mod Addons wiki list](https://createmodminecraft.miraheze.org/wiki/Create_Mod_Addons), plus its [news page](https://createmodaddons.miraheze.org/wiki/Main_Page) for new releases. The packwiz repo pins each addon, and a script re-runs the census so new addons are caught. We only cut or reshape an addon where it breaks a pack rule, and the table below flags those. These addons have 1.21.1 builds as of 28 Nov 2026, grouped by what they're for:

| Role | Addons (1.21.1 NeoForge) | Cohesion note |
| --- | --- | --- |
| Power and electricity | Crafts & Additions, New Age, Power Grid, Advanced Electricity, Diesel Generators, Better Motors, Stats & Power | Four electricity systems. All stay, but they convert through FE and sit at stated tech tiers |
| Processing and industry | The Factory Must Grow, Metallurgy, Alloyed, Mechanical Extruder, Diamond & Factory, Biomass, Mad Lab, Broken Bad, Chromatic Return, Dreams & Desires, Ultimate Factory, Cobblestone | Alloys join the shared material ladder. Diamond & Factory and Extruder outputs are gated by tier |
| Ore and materials | Ore Excavation, Better Material | They undercut map-only exotics, so they're limited to base metals |
| Kinetics and logistics | Connected, Gears n' Kinetics, Overdrive, Petrol's Parts, Encased, Mixed Casing, Power Loader, Mobile Packages, Frogport Reworked, Pattern Schematics, Schematic Checker, Smart Bounds, Extended Wrenches, Misc & Things | Fine as they are. Contraption Terminals was cut: a contraption's storage counts as nearby storage (#73) |
| Enchanting and XP | Enchantment Industry | Core of the magic-from-tech bridge |
| Vehicles and flight | Aeronautics (+ Sable), Ballast, Paragliders (replaced the Ornithopter Glider, 2026-11-29), Jetpack | Gliders and the jetpack fly, which overlaps elytra-as-Tinkers-wings. They stay as vehicles, not gear |
| Space | Cosmonautics, Creating Space | They overlap CelesTech. Pick one space spine, and the others become routes into it |
| Trains | Steam 'n' Rails (unofficial 1.21.1 port), Train Parts, Bells and Whistles, Blocks & Bogies, Railways Untold, Track Map fork, Railways Navigator, Pantographs & Wires | Steam 'n' Rails is an unofficial port, so we test it first |
| Weapons and defense | Big Cannons, Guardian Beam Defense | Contraption weapons, not gear, so they're allowed |
| Gear (conflicts) | Stuff & Additions (tools), Protection Pixel (armor), Goggles (helmets) | The gear rule says no non-Tinkers gear: their tools and armor become Tinkers modifiers or parts, and the goggle function becomes a Tinkers helmet modifier |
| Building and decor | Deco, Design n' Decor, Framed, Copycats+, Bits 'n' Bobs, Interiors, Wooden Sails, Let The Adventure Begin (structures) | Fine as they are. Let The Adventure Begin's structure loot goes into the Exile Core loot tables |
| Food | Garnished, Confectionery, Cafe | Fine; they feed the flask recipes |
| Economy | Numismatics | Its coins cut: copper, silver and gold coins and diamond chips are trade money, and orbs stay crafting currency. Its machines (vendors, depositors, bank cards) are back on the four coins (#507) |

Not on 1.21.1, so they're out unless we port them: Destroy (1.20.1), Northstar (1.20.1), Interactive (1.20.1), Steam 'n' Rails official (1.20.1), Dynamic Village (1.20.1), Blazing Hot (1.20.1). Destroy's kinetic parts are on 1.21.1 as Petrol's Parts.

This list comes from the wiki and the Create SMP 1.21.1 pack. Each addon's build is checked when it goes into packwiz.

