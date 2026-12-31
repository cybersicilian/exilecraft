This tab is **what goes in the pack**: the mods, our own mods and the glue between them. The **Design** tab is how it plays: the order you meet things in, the numbers every mod follows, what the pack removes, multiblocks and the style guide. Where the two disagree, Design wins on order, numbers and style, and this tab wins on contents.

## Goals and the cohesion rule

The pack has to feel like one game: every mod either feeds the progression spine or is cut. That is Ian's crucial requirement, and custom glue mods are allowed to get there.

What the group asked for (friend chat, 28 Nov 2026):

| Wish | Asked by | Hard or soft |
| --- | --- | --- |
| Adventure and quest progression, bosses and dungeons | Mr Blue Sky | Hard |
| Weapon progression, ideally Tinkers or Silent Gear | Mr Blue Sky | Hard |
| Storage QoL | Mr Blue Sky, Izorok | Hard |
| AE2 | Izorok | Hard |
| Tech progression, Create plus addons | Izorok, RogueAustralian | Hard |
| Look at Celestech | Izorok | Evaluate |
| Cohesive, expansive, everything fits together | RogueAustralian, Ian | Hard |

Cohesion tests every mod must pass:

1. It has a place on the spine: it gates something, or something gates it.
2. Its materials and power trade with the other pillars, so no pillar is a dead end.
3. It shows up in the quest book with a reason to engage.
4. It doesn't duplicate a job another pillar already owns (one storage system, one main ore set, one power currency). Its content can still come in, reworked into that pillar's system (Design tab, one-mod rule 7).

### Design principle: tech is physical, and it makes things better

This is Ian's rule, with Eco as the main inspiration (28 Nov 2026). It's the test every tech mod, addon and machine has to pass:

- **Better tech improves the result, not just access.** Each tier raises yield, quality and speed for work you could already do. A hand-forged blade and a pressed one both work; better heat, oil and machines raise the quality you can reach. A Create mill gets more out of an ore than hand crushing, and an electric line gets more again. The same goes for skills: a higher skill level means better efficiency and quality.
- **It skews skeuomorphic.** Favor machines you can see and touch in the world: Create contraptions, the forge, the anvil, the smeltery, belts and pipes. Avoid GUI boxes that hide the work. When we choose between two addons or tech mods, the more physical one wins. A GUI-box machine has to earn its place (AE2's terminals are the storage exception) and should look physical in the world, with visible moving parts.
- **Hands first, then machines.** You do a job by hand before you can automate it, and the machine replaces your hands, not your choices. The blacksmith and Create pair this way: you forge a pattern by hand once, then a Create press repeats it.

## The spine: a boss ladder to the finale

The pack has one ultimate goal: defeat a final cosmic boss, the way Moon Lord ends Terraria (Ian, 28 Nov 2026). It's our own design, set in the Starfall story: **the Hollow Star** (working name) is the one star that never fell, and it has been hoarding the Resonance the others gave up. Every system points toward that fight. The Ender Dragon, the Wither and the Warden are rungs on the ladder, not side content, and the scale goes as far as Calamity and Thorium.

The full ladder, rung by rung with its act, level band and tech tier, is the progression map on the **Design** tab.

Each boss drops what the next tech tier needs, and each tech tier builds what reaches the next boss. Map tiers rise with the rungs. The final summon uses the late-game tech: the Stellar Cannon aimed at the last star. The rungs between the Dragon and the finale are drafted in the Exile Frontier thread ("Add Terraria-style bosses, biomes and NPC housing"), which owns the boss roster.

## World and ore generation

The world gets a full overhaul, and ore placement follows the spine: where a metal spawns tells you which rung it belongs to (Ian, 28 Nov 2026). Custom biomes for the Terraria-style content belong to the boss thread (Exile Frontier). This section covers terrain, the vanilla-plus biome layer, and ores.

| Layer | Lead candidates (1.21.1 status to check) | Role |
| --- | --- | --- |
| Terrain shape | Tectonic, with Lithostitched for compatibility | Mountains, deep valleys and big caves; the base everything else sits on |
| Overworld biomes | Terralith with TerraBlender, plus the Frontier biomes (set in the boss thread's worldgen section) | Variety without breaking the material ladder |
| Caves | Tectonic's caves, plus YUNG's structure set | The Deep Dark, the Warden's rung, made larger and easier to find |
| Nether and End | Incendium, Amplified Nether, Nullscape | The Wither and Dragon rungs get worlds worth exploring |
| Structures | YUNG's set, When Dungeons Arise, Create: Let The Adventure Begin | All loot tables are routed through Exile Core |

**One ore distribution.** Every mod's own ore spawning is turned off, a single data pack places every ore, and AlmostUnified merges duplicate metals into one item each. The ore table, keyed to the acts, now lives in one place only: [docs/worldgen.md, "Ores: one table, keyed to the acts"](https://github.com/cybersicilian/exilecraft/blob/claude/project-thread-5lv2ty/docs/worldgen.md) and `datapacks/exile-ores` in the pack repo (redundancy audit, #49). Change ores there, not here.

The Frontier biomes add three entries to the same data pack: Verdigris ore in veins in the Verdigris Wilds, Shardglass crystal clusters in the Dissonance, and Starglass, which the crater event places rather than ordinary veins (a Tuned Core opens the Starfall craters).

**The Nether and the world's center.** Nether portals are turned off. The way down is the Descent at the bottom of the Sunken Foundry, a great dungeon at (0, 0) that the boss thread builds: it lands at a fixed spot in the Undergarden under the Foundry, and the Nether lies under the Undergarden's floor. Here we rework the Nether's terrain and ores (the cobalt and Nether alloy rung opens after the Foundry Keeper), and Tectonic and Terralith leave the center buildable for the Foundry's fixed placement.

Ore gets found with tech, not luck. Create: Ore Excavation's endless veins and the asteroid rockets mine only their own rung's metals. A test asserts that every ore item in the pack spawns in exactly one place in the table.

### Flora and fauna

The world needs far more plants and animals (Ian, 28 Nov 2026), and each one should feed a system instead of just being scenery. Every new plant is a nutrient source for meals, a crop for Farming, a reagent for flasks, or a trade good. Every new animal is food, a material, a skill target, or a threat.

| Layer | Candidates (1.21.1 builds to check) | Feeds |
| --- | --- | --- |
| Crops and cooking | Farmer's Delight and its add-ons, Croptopia, the Create food addons | Cooking, Farming, nutrient variety |
| Wild plants and trees | Regions Unexplored or Biomes O' Plenty for plant blocks (Terralith adds biomes but no new plants), the Frontier biomes' own plants | Flask reagents, dyes, furniture wood |
| Passive animals | Naturalist, Critters and Companions, Friends & Foes, Alex's Mobs (likely 1.20.1 only) | Meat, hides, eggs for meals and Tinkers leather bindings |
| Hostile and wild | Mowzie's minibosses, Born in Chaos, the Frontier creatures | Exploration XP, Exile Core loot |
| Ocean | Upgrade Aquatic-style ocean life, fishing overhauls | Fishing as a food source |

The rules: biome placement follows the Frontier biome list, so every plant and animal has a home biome. Each species gets an entry in the nutrients and value tables, so it counts for meals, rooms and trade. Anything that drops gear is changed to drop Tinkers parts or materials instead.

## Base and Modlab wiring

The pack runs on Minecraft 1.21.1 with NeoForge 21.1 (Ian's call, 28 Nov 2026). It's the newest version where Create, AE2 and most of the addon and adventure mods already exist.

| Piece | Choice | Why |
| --- | --- | --- |
| Game and loader | Minecraft 1.21.1, NeoForge 21.1.267 | The must-have mods are already on it |
| Custom mods | ModDevGradle 2.0.148, Java 21, Gradle 9.2.1 | The official 1.21.1 MDK setup ([MDK](https://github.com/NeoForgeMDKs/MDK-1.21.1-ModDevGradle)) |
| Pack source | packwiz repo `exilecraft` | Text-only manifest, diffable, exports to Modrinth and CurseForge |
| Dev instance | Prism Launcher instance on Ian's Mac | Modlab sees it as a game folder |
| Hosting | e4mc, same as mceco | No port forwarding for four players |

How Modlab fits in: Modlab didn't know Minecraft, so we're adding it to Composite. The work is a Minecraft Java engine (it spots Prism, MultiMC, CurseForge and vanilla instance folders), a NeoForge modding system, and a `neoforge-mod` template. Once that's in, Modlab lists the dev instance as a game, `new_mod` scaffolds each glue mod, and `install` links each built jar into the instance's mods folder.

## Pack diagram

&#91;embedded content: progression loop · 4 stages around the ARPG core\]

Each lap around the loop takes a tier of combat and a tier of tech up together. Exile Core sets the rules for every stage, so no pillar is a side activity.

## Candidate roster by niche

Every niche has a lead pick and alternates. Nothing is final until it passes the cohesion tests. "Checked" means I confirmed a NeoForge 1.21.1 build on its Modrinth page on 28 Nov 2026. "To check" means I'm going from memory and still need to confirm.

| Niche | Lead pick | Alternates | 1.21.1 status |
| --- | --- | --- | --- |
| ARPG core (the heart) | **Exile Core**, our own mod (working name) | Built on ideas from Craft to Exile 2 / Mine and Slash | New |
| Affixes and loot rarity | **[Apotheosis](https://modrinth.com/mod/apotheosis)**: affixes, gems and sockets on Tinkers gear, enchanting module off | Exile Core bridges it to Tinkers and to map tiers | Apotheosis checked |
| Talent trees | Exile Core, data-driven | Pufferfish's Skills | To check |
| Spells and classes | Iron's Spells 'n Spellbooks | Ars Nouveau | To check |
| Gear slots | Curios API | Accessories | To check |
| All gear: tools, weapons, armor | **[Neo Tinkers'](https://github.com/vancevoj/neotinkers)** v1.32 with Neo Mantle (MIT port of Tinkers 3.12.1) | [Modern Foundry](https://www.curseforge.com/minecraft/mc-mods/modern-foundry), or our own fork. Silent Gear is out. | Checked (release 17 Nov 2026) |
| Bosses | Mowzie's Mobs | Born in Chaos, Bosses'Rise | To check |
| Dungeons and structures | YUNG's Better Dungeons and the rest of the YUNG set, When Dungeons Arise | Integrated Dungeons and Structures, Dungeons and Taverns | To check |
| Dimensions | Twilight Forest | The Aether | To check |
| Tech, early to mid | Create 6 plus Crafts & Additions, Enchantment Industry, Deco, Steam 'n' Rails | Create: New Age | To check |
| Tech, late | Oritech (private fork, multiblocks) | Immersive Engineering | Decided: Oritech; Mekanism skipped |
| Storage network | Applied Energistics 2 | Refined Storage 2 (pick one network, not both) | To check |
| Storage QoL | Sophisticated Backpacks and Storage | Functional Storage, Tom's Simple Storage for early game | Tom's cut (#73); stockpiles and drawers early |
| Tech, endgame (space) | [CelesTech](https://www.curseforge.com/minecraft/mc-mods/celestech) 0.1.8 alpha: star power, asteroid mining rockets, implants, drones | Oritech's top tier, if CelesTech isn't ready | Checked: NeoForge 1.21.1 only, All Rights Reserved, 9 days old |
| Multiplayer and QoL | e4mc, FTB Teams and Chunks, JEI or EMI, Jade, Xaero's maps |  | To check |

Cut on purpose: [Mine and Slash](https://modrinth.com/mod/mine-and-slash). It's Forge 1.20.1 only and All Rights Reserved, so Exile Core replaces it.

### Second wave of mods (approved 2026-11-28)

Ian approved these, each checked against the one-mod rule and the no-menus rule (Design tab, "No menus: surfaces in the world").

| Mod | Verdict | Why, and how it fits |
| --- | --- | --- |
| Oritech | Fork | The multiblock and electricity tier, in `mods/oritech`, reshaped to the pack's rules, units and in-world screens (#8) |
| ChemLib | In | The periodic table under chemistry (#34) |
| Sodium, Iris, Iris & Oculus Flywheel Compat, Entity Culling, ImmediatelyFast, ModernFix, FerriteCore, Lithium, spark | In | Shaders and performance (#36) |
| Dynamic Trees | In | Trees grow and fall whole: Eco-style felling, and wood that is truly finite |
| Tectonic | In | Terrain shape only, so it leaves biomes to Frontier and ores to the ore pack |
| Supplementaries and Amendments | In | Rope, jars, hanging signs and tactile vanilla blocks. Use Signal Wire for control. |
| Lootr | In | Loot chests are per player, so friends don't race each other for loot |
| Simple Voice Chat | Dropped | Ian, 2 Dec 2026 |
| Polymorph | In | Settles recipe conflicts that unification leaves |
| Chunky | In | Server pre-generation for the finite world |
| Distant Horizons | Dropped | Ian, 30 Nov 2026: far terrain is not worth its cost; render distance and fog set the view |
| Better Combat | Try first | Weapon-class swings suit the combat skills; needs a test with Tinkers tools |
| A gravestone mod | Try first | Items wait where you died. The alternative is that death costs calories and durability |
| Modonomicon | Dropped | Its books are screens. The Ledger is built instead as an Exile Core book held open in first person, as no-menus requires |
| Ponder (from Create) | Conditional | Its scenes open full screen. Use them only if they can play in the world, on a Ledger page or a projector table; otherwise teach through ghost builds |
| Mekanism, Thermal | Skip, borrow | Redundant with Oritech; borrow Mekanism's tiered ore yields for the chemistry chain |
| Waystones | Skip, borrow | Instant travel undercuts vehicles; borrow it as coach stops that Exile Commons runs for coins |
| Sophisticated Backpacks | In, as the back-slot accessory | Ian, 28 Nov 2026, reversing skip-and-borrow: the worn backpack is how your inventory grows, in four tiers on the act ladder (Design tab, Inventory); its upgrades are kept or cut one by one |
| Xaero's Minimap | Skip, borrow | Clashes with the paper map; borrow waypoints as pins on the map |
| Tough As Nails, Cold Sweat | Skip, borrow | They overlap the climate layer; borrow clothing insulation |
| Botania | Skip, borrow | Borrow functional flora: Arcana plants that run on Resonium |

Games to borrow from: TerraFirmaCraft and Vintage Story (geology, knapping, clay forming, preservation), Valheim (comfort, structural integrity), RimWorld (room impressiveness, moods), Stardew Valley (festivals, gifts), Satisfactory (rare factory boosters).

### Friend wishlist (28 Nov 2026)

A friend asked for Tinkers, AE2, Iron's Spells, Quark, MineColonies, Advent of Ascension, Twilight Forest and a food-variety hearts mod. Tinkers, AE2 and Iron's Spells are already in. MineColonies is out by Ian's call: Exile Commons does that job. Proposed verdicts on the rest, waiting on Ian:

| Mod | 1.21.1 | Verdict | Why |
| --- | --- | --- | --- |
| Quark | 4.1 on NeoForge | In, a few modules only | Most of Quark overlaps something we already own (storage, backpacks, enchanting, inventory UI, magnets). Keep building blocks and small world touches that fit the look; switch every other module off in its config |
| Advent of Ascension | 3.7.16.1 on NeoForge, All Rights Reserved, 133 MB, development paused since Dec 2025 | Out; borrow ideas | It brings its own skills, gear and dimensions, which collide with Exile Core skills, the Tinkers-only gear rule and our own dimensions. Too big to fork and reshape |
| Twilight Forest | 4.8 on NeoForge | In, as a dimension on the ladder | Already a candidate in the roster. Its boss chain (Naga to Snow Queen) sits beside the Act 5 Overworld bosses; its metals (ironwood, steeleaf, knightmetal, fiery) become Tinkers materials and its gear is converted, per the gear rule. Takes the Aether's slot |
| Spice of Life: Onion | 1.5.5 on NeoForge, LGPL-3.0 | Out as a mod; its idea goes into Exile Core | Exile Core's meals already reward variety. Add max health for a varied diet there, so there is one food system; borrow its lunchbox (auto-picks the most varied food) and put its food book on a Ledger page |

A second friend's list added AE2 add-ons, FTB Ultimine, Trash Cans and Colorful Hearts (AE2, CelesTech and Apotheosis are already in; Mekanism is out for Oritech; Sophisticated Backpacks has since come in as the worn backpack). Proposed verdicts, waiting on Ian:

| Mod | 1.21.1 | Verdict | Why |
| --- | --- | --- | --- |
| AE2 Wireless Terminals (ae2wtlib) | 19.5.1, MIT | In | Combine crafting, pattern access and encoding in a Universal Terminal in Act 9. Wear it near a powered access point to refill empty ammo slots. A quantum card extends menu access across dimensions. |
| ExtendedAE | 2.2.x, LGPL-3.0 | In, trimmed | Bigger pattern providers, faster buses, tag filters and the Assembler Matrix (a multiblock, which fits). Cut its infinity cells (infinite water and cobblestone break the finite world) and its void cell (the garbage rule) |
| MEGA Cells | 4.11, NeoForge | In, late | AE2's high storage tier at Acts 8 to 9, with its own material line (gets rows on the Materials tab) |
| AdvancedAE | NeoForge | Out | Its multiblock crafting CPU does ExtendedAE's job a second way |
| Applied Flux | NeoForge | Out | Storing power inside AE2 duplicates Oritech's batteries |
| ME Requester | NeoForge | Out | AE2's level emitters and autocrafting already keep things in stock |
| Applied Mekanistics |  | Out | No Mekanism |
| FTB Ultimine | 2101.1.15, All Rights Reserved | In, skill-gated | Vein mining fits if it costs what mining costs: its block cap comes from your Mining level (a few blocks early, up to 64 at 99), each block burns calories and wears the tool, it needs the right tool tier, and logs are excluded because Eco-style felling owns trees |
| Trash Cans |  | Out; replaced by disposal with a cost | Deleting items for free breaks the garbage and pollution rules. Exile Core's garbage system (#16) takes the job: a refuse pit fills up and smells, an incinerator burns waste for a little heat but pollutes, and crushing on Create recycles waste back into elements |
| Colorful Hearts | 10.5.9, MIT, client only | In | One row of colored hearts shows the extra max health from food variety. It's retextured to the UI kit and has to sit with First Aid's per-limb display |

## Glue: Exile Core and the bridges

Exile Core replaces the quest book as the spine. It's a NeoForge 1.21.1 mod we write, scaffolded through Modlab's `neoforge-mod` template. It owns four systems, and each one has a deliberate hook into tech:

1. **Skills, character level and perks.** Every skill feeds one character level, as in Skyrim, with no cap (Ian, 29 Nov 2026). Each level gives a perk point for any skill's constellation and an attribute pick, and every tenth level a feat. The tech hooks are perks, such as Engineering's Hand Crank, Overclock and Factory Mind; the separate talent tree is gone. The Skills and perks tab has the detail and wins on skills.
2. **Gear affixes and rarity, through Apotheosis.** Apotheosis rolls tiered affixes and sockets onto Tinkers gear, and Exile Core ties affix tier to map tier. A Tinkers build you make yourself can be socketed and rerolled until it's as strong as one that dropped. Rerolling and adding affixes uses currency.
3. **Currency and essences.** These are the ARPG's crafting orbs. They drop in the early game, then can be made by tech: Create mixing and pressing turns essences into currency, and AE2 can autocraft the common ones. That's the main loop that ties combat to factories.
4. **Map tiers and the map device.** The endgame is tiered instanced maps, like CtE2. Each map device tier is built from tech parts (Create components first, then AE2 processors, then Oritech alloys). Each map tier drops exotic materials that the next tech tier needs.

The bridges we write or configure:

- **Material ladder:** one shared ore and alloy ladder across Create, Tinkers, AE2 and Oritech, unified with tags and recipe edits (KubeJS or a data pack).
- **Boss keys:** each boss drops a core item that unlocks a tech tier (for example, the Wither's Nether Star goes into the AE2 controller recipe).
- **Storage, early to late:** the worn backpack (what you carry), then Sophisticated Storage, then AE2. ME storage cells come from loot-dimension materials.
- **Magic:** Iron's Spells scaling reads Exile Core stats, so there's one stat system instead of two.
- **Rebuilt mods:** where an existing mod fights the spine, we fork it or rebuild it, as Ian allowed. The Neo Tinkers' port is the first candidate to fork if it lags behind what we need.

## Skills, meals and homes

How you eat and where you live set how fast you learn (Ian, 28 Nov 2026). The idea is lifted from Eco's food and housing and from RuneScape's skilling, built as our own systems in Exile Core. Ian's earlier mceco project brought Eco into Minecraft, and its designs are the first place to reuse from.

**Skills, RuneScape style.** Alongside the Fight skills, Exile Core tracks gathering and making skills, each levelled by doing it:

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
| Rechiseled | Chiseled variants of vanilla and modded blocks | 1.21.x | ARR (private fork if needed) |
| Handcrafted | Furniture: chairs, tables, beds, shelves, kitchens | 1.21–1.21.1 | Terrarium Licence |
| Macaw's Furniture | More furniture sets in every wood | 1.21–1.21.1 | ARR (private fork if needed) |
| Create decor addons | Interiors (seats), Deco, Design n' Decor, Copycats+ | see the Create census | per addon |
| Framed Blocks | Blocks that take any block's look | to check | to check |

How furniture counts:

1. Every furniture block gets a row in the room scanner's furniture table (one JSON file in Exile Core: tag, value, category). Mods we add later need a row before they ship, or their furniture counts for nothing.
2. Value has diminishing returns per category, so ten chairs score less than a chair, a table, a bed and a lamp.
3. Higher-value pieces need tech materials: brass fittings, glass from Create, Resonance lamps, so a better home follows the tech ladder.
4. Chiseled and bit blocks add a small decoration score per room, capped, so detail work counts but can't stand in for furniture.
5. Rechiseled and block variants count as plain blocks for the scanner; they are there for looks.

## Gear rule: Tinkers and Apotheosis only

There are no vanilla tools, weapons or armor anywhere in the pack (Ian, 28 Nov 2026). Every piece of gear is a Tinkers' Construct build, and Apotheosis adds the loot layer on top of it.

- **Tinkers on 1.21.1:** [Neo Tinkers'](https://github.com/vancevoj/neotinkers) v1.32 (17 Nov 2026) is an MIT port, on par with official Tinkers 3.12.1, that needs Neo Mantle. Its armor (plate, travelers, slimesuit), bows and shields replace the vanilla ones too. [Modern Foundry](https://www.curseforge.com/minecraft/mc-mods/modern-foundry) is the fallback. If neither holds up, we maintain our own fork.
- **Two layers, no overlap.** Tinkers owns construction: materials, parts, modifiers, the smeltery. Apotheosis owns rarity: affixes, gems and sockets rolled onto Tinkers gear that drops as loot. Tinkers tools can't take enchantments, so enchanting is rebuilt to write Tinkers modifiers instead (see Enchanting and alchemy).
- **What gets removed:** every vanilla tool, weapon and armor recipe, including the netherite smithing upgrade, plus any vanilla gear in loot tables, mob spawn equipment, villager trades and piglin bartering. Gear from other mods is removed or turned into Tinkers materials and modifiers: Mowzie's weapons, Iron's Spells armor, Oritech's tools and exosuit, and AE2's certus and fluix tools.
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
| Enchantment and its level (Apothic Enchanting, including its new enchantments) | A modifier and its level | Lapis on the Arcana bench, Blaze Enchanter and Blaze Forger, loot books |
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

### Grill for a meal or smoke for storage

Cut a log at the side of the mason table for two ingredients basins or four trays. To thread a beef skewer, put two pieces of beef and two cabbages in the basin and use a stick. Take the skewer off the grill before it burns.

Build the smoking station with a campfire in the middle, iron bars above it, three stone bricks along the bottom and planks in the four open spaces. Set it against a masonry wall that rises two blocks above the station. Choose wood for the batch. Spruce smokes faster than oak. Rub spice mix on the station to season the meat inside.

Smoking makes perishable food last four times as long. It keeps the age already spent and leaves raw food raw. With Jerky at Preserving 25, crouch and use smoked meat on the working station for five times the original shelf life.

### Ferment a batch

Start plain beer in the keg with one bucket of water, wheat, wheat seeds and a brown mushroom. Close the keg and keep its dial in the recipe’s range. The batch fills four tankards. For hopped wheat beer, leave the full batch inside and add hops and dried wheat. Other grain beers start with water. Use the same tankards at the tap and spout. Whiskey takes glass bottles. A wooden flower mug holds a small flower on the table.

For red wine, pour red grape juice into the top of a fermentation barrel and add sugar through the side. The empty bottle from the juice holds the first wine. Collect it with an empty hand. Wine ages on display, in a rack or in a wine box.

### Set a trap or cast a line

Bait a crab trap in open water. Salmon draws clawster, tropical fish draw shrimp, and pufferfish draw clams. Cod can draw all three. Each chum bucket targets the shellfish in its name.

With Cast Net at Fishing 15, move a fishing net through water on a contraption. With Fish Traps at Fishing 65, a net you set can fish at rest. Each common catch yields one fish slice. Moving and resting nets share eight fish per chunk with the other freshwater traps. One fish returns every quarter day. Use a rod for named catches, record lengths and crates.

### Keep a favourite piece

A look template changes the appearance of worn Tinkers armour. The slime look works on the slimesuit. For working Steampunk gear, assemble plating and maille with two brass ingots and a fluid pipe. Stand near a working Create boiler to fill the piece with steam.

Repair a worn piece at the vise with a repair kit matching its main material. Use the plating material for a Divine helmet and the blade material for Solaris. The piece keeps its grade and abilities.

### Read machines in armour

At Engineering 10, make a pair of engineer's goggles. Wear them as an accessory or fit them to a Tinkers helmet at the worktable. The fitting takes no modifier slot and leaves room for a trim.

At Smithing 10, lay the helmet, a trim template and a gold ingot on the assembly bench. Hammer in the trim. While you wear it, piglins treat you as wearing gold.

### Display a hunt

A copied banner carries the pattern. The hunt and its score belong to the original. Sneak and place a banner against the side of a fence post to fly it as a flag. Breaking the post returns the banner.

At a crafting stump, combine a bed with a banner to make a bedspread. Craft the decorated bed on its own to separate them before changing the pattern. A decorated bed counts as one bed. A mannequin or statue fills one armour stand place.

### Leave a message

Look for town requests on the notice board. For your own tallies, use the crafting stump to make two blackboards from three wooden slabs, three cobbled deepslate and a stick of chalk.

Use chalk or a loaded chalk box on the front to draw in the selected colour. Mixed shades use the closest board colour. Black chalk erases. Use an empty hand to edit adjoining boards together. On a sturdy wall, sneak and use chalk to choose a trail symbol.

Sneak and use a tool on an unattached tripwire hook to hang it. Set an item on a pedestal to display it. Hover over a carried jar to see what is inside.

### Choose a metal finish

Leave iron plates or scrap beside water or out in the rain for rust. For an even batch, surround a water bucket with eight iron plates. Corrugated metal ages in place. Wax it with honeycomb to keep the finish you like.

### Salvage wood after a fire

After the fire dies, gather burnt logs. Cut each one into four planks at a crafting stump. A broken log gives two charcoal. For a black bamboo mosaic, stack two burnt bamboo slabs vertically.

For a surface you can light again, fire a burnt log, plank, slab, stair, fence or gate in a kiln. Crouch to load a piece that also works as fuel. Rain cools the glowing surface. Mine it to take the piece home.

### Keep a butterfly alive

Swing a net to catch a butterfly. Craft the full net with a glass bottle and place the bottle. A terrarium needs three living displays and a plant. With the Terrarium perk, crouch and use a display with both hands empty to study its occupant. Another colour of the same species shares the page.

Pinning kills the insect. A specimen case with four different species qualifies for Collector. For an apiary, use a scoop on a wild bee to bring home a princess and a drone.

### Feed a pen

Feed adults their breeding food by hand. At Husbandry 10, make a feeding trough at the carpentry bench with a wooden frame, a peg, four slabs, a chute and two iron ingots. Fill it by hand or with a hopper. Keep drinking water in a separate water trough.

A meal lasts until the next day begins. An animal fed in a stable stays fed through that next day too. Check the feed before milking or shearing. A fed hen visits the coop when her egg is due. For chicks, leave eggs in a hay or twig nest and feed the bird nearby.

### Bring a shoal home

At Fishing 10, make a fish bag and tank at the workbench and an aquarist’s table at the carpentry bench. Look for stormfish during thunderstorms, devilfish in deep dripstone caves and wreckers around shipwrecks. Use a water bucket or a fish bag to bring a live fish home.

Feed the fish and take their eggs to the aquarist’s table. Common eggs give string or bone meal. Rarer eggs can give ink, shells or sea pickles. Catch a fish on the line to record its length.

### Shape metal for the job

Mix three copper ingots and one tin ingot over heat for four bronze ingots. Make fresh steel in a blast furnace or foundry. A superheated mixer can remelt steel you already have.

For a gear, arrange four plates around a rod at the workbench or pour four ingots of molten metal into a gear cast. Roll steel into machine rods. The stonecutter makes two lengths of building rebar per steel ingot. Each melts back into half an ingot.

### Choose a landing

Bunny Hoppers raise your first jump. Bottled Gust adds a second jump and two blocks of safe
falling distance. Use it early. A long fall still hurts when you jump. Combine both at the stump to
make Skyhopper Boots. For a cliff descent, wear a Lucky Horseshoe.

Wear Running Shoes for a sprint, Snowshoes for powder and Ice Skates to go faster on ice.
Steadfast Spikes help you stop on ice.

### Eat underground

Roast a cave carrot over a campfire. For insect stew, put an arthropod in the cooking pot with three
more arthropods or silverfish eggs in any mix. For the trail, put cooked insects and onion in bread.
A wrap and a sandwich count as one preparation. In the Forlorn Hollows, cook a gloom cut or vesper
strips for confit. Add fat, pure darkness and moth dust.

### Power an overhead line

Connect one end of each span to a tensioning device. Place an FE output beside the connection.
Raise the train’s pantograph to touch the lower wire. After onboard fuel runs down, the train draws
25 FE per fuel tick at its usual powered speed. Carry fuel for gaps and unpowered branches.

### Read the platform

Use a Display Link to connect a station to an Advanced Display. Wrench it and choose Departure Board.
Look for the service, destination and time. Use the Navigator for transfers and the Ledger for geography.
For a short ride across a workshop, spin a tube entrance at 16 RPM or more. Accelerators help you reach
a powered train’s curve speed. A wrench switches an accelerator to braking.

### Sleep on the trail

Lay out a sleeping bag or fit one inside a tent. It adds a layer of warmth while you sleep and leaves your
respawn point where it was. Camp at least 64 blocks from the nearest home or town to train Bushcraft.
Sleep at home for the healing benefit of a well-kept house.

### Take a sounding before a dive

At 24 blocks down in the Deep, pressure begins to build. Light reduces the dose. A tank buys breathing time.
For a longer dive, take a submarine or build a dry compartment. Set ballast after loading, check the hull
through pressure goggles and keep the oxygen diffuser supplied. A steel cable gives you a tether up to 1,000
blocks long. Watch the hull gauge as you descend. A tether can reach deeper than a hull can survive.

### Treat a stack with a fan

Use the same Encased Fan for both jobs. Put sand in the airflow to sand items or powder snow to freeze them. To make a movable catalyst, apply sand or a bucket of powder snow to an Empty Fan Catalyst. A second fan or a special sail is unnecessary.

Wash gravel for flint and sand for clay. For iron, start with ore. A Mechanical Generator supplies cobblestone and stone. To make metal-bearing stone, use a superheated Hydraulic Press with lava, the matching stone and a milkshake.

The pack takes every Create addon that has a NeoForge 1.21.1 build (Ian, 28 Nov 2026). Our census is the [Create Mod Addons wiki list](https://createmodminecraft.miraheze.org/wiki/Create_Mod_Addons), plus its [news page](https://createmodaddons.miraheze.org/wiki/Main_Page) for new releases. The packwiz repo pins each addon, and a script re-runs the census so new addons are caught. We only cut or reshape an addon where it breaks a pack rule, and the table below flags those. These addons have 1.21.1 builds as of 28 Nov 2026, grouped by what they're for:

| Role | Addons (1.21.1 NeoForge) | Cohesion note |
| --- | --- | --- |
| Power and electricity | Crafts & Additions, New Age, Power Grid, Advanced Electricity, Diesel Generators, Better Motors, Stats & Power | Four electricity systems. All stay, but they convert through FE and sit at stated tech tiers |
| Processing and industry | The Factory Must Grow, Metallurgy, Alloyed, Mechanical Extruder, Diamond & Factory, Biomass, Mad Lab, Broken Bad, Chromatic Return, Dreams & Desires, Ultimate Factory, Cobblestone | Alloys join the shared material ladder. Diamond & Factory and Extruder outputs are gated by tier |
| Ore and materials | Ore Excavation, Better Material | They undercut map-only exotics, so they're limited to base metals |
| Kinetics and logistics | Connected, Gears n' Kinetics, Overdrive, Petrol's Parts, Encased, Mixed Casing, Power Loader, Mobile Packages, Frogport Reworked, Pattern Schematics, Schematic Checker, Smart Bounds, Extended Wrenches, Misc & Things | Fine as they are. Contraption Terminals was cut: a contraption's storage counts as nearby storage (#73) |
| Enchanting and XP | Enchantment Industry | Core of the magic-from-tech bridge |
| Vehicles and flight | Aeronautics, Sable, Ballast, Aeroworks, Create Propulsion, Paragliders, Create Jetpack | A paraglider slows a descent. The builder jetpack lifts you up to eight blocks above a solid surface. For cargo, assemble a hull, trim it under load and test steering before lighting a solid thruster. |
| Space | Cosmonautics, Creating Space | They overlap CelesTech. Pick one space spine, and the others become routes into it |
| Trains | Steam 'n' Rails (unofficial 1.21.1 port), Train Parts, Bells and Whistles, Blocks & Bogies, Railways Untold, Track Map fork, Railways Navigator, Pantographs & Wires | Steam 'n' Rails is an unofficial port, so we test it first |
| Weapons and defense | Big Cannons, Guardian Beam Defense | Contraption weapons, not gear, so they're allowed |
| Gear (conflicts) | Stuff & Additions (tools), Protection Pixel (armor), Goggles (helmets) | The gear rule says no non-Tinkers gear: their tools and armor become Tinkers modifiers or parts, and the goggle function becomes a Tinkers helmet modifier |
| Building and decor | Deco, Design n' Decor, Framed, Copycats+, Bits 'n' Bobs, Interiors, Wooden Sails, Let The Adventure Begin (structures) | Fine as they are. Let The Adventure Begin's structure loot goes into the Exile Core loot tables |
| Food | Garnished, Confectionery, Cafe | Fine; they feed the flask recipes |
| Economy | Numismatics | Cut. Garnet, topaz, sapphire and diamond beads replace it as trade money, and orbs stay crafting currency |

Not on 1.21.1, so they're out unless we port them: Destroy (1.20.1), Northstar (1.20.1), Interactive (1.20.1), Steam 'n' Rails official (1.20.1), Dynamic Village (1.20.1), Blazing Hot (1.20.1). Destroy's kinetic parts are on 1.21.1 as Petrol's Parts.

This list comes from the wiki and the Create SMP 1.21.1 pack. Each addon's build is checked when it goes into packwiz.

## CelesTech evaluation

CelesTech fits as the endgame tech tier, with conditions. It's a NeoForge 1.21.1 space tech mod: you shoot stars down for energy, send mining rockets to asteroids, fit body implants, and run combat drones. Its multiblocks build themselves from holograms.

| Check | Result |
| --- | --- |
| 1.21.1 NeoForge | Yes, and only that (needs GeckoLib 4.9.3; Curios optional) |
| Maturity | 0.1.8 alpha, created about 9 days ago. The author calls the balance rough and the art placeholder |
| License | All Rights Reserved. Ian's call (28 Nov 2026): we fork it for the group's personal use only and never publish it. Since the license is ARR, we also message the author, RushOnly, to ask; the Discord is linked on the mod page |
| Cohesion risks | Unlimited asteroid ore undercuts the material ladder. Its crusher and arc furnace duplicate Oritech's ore processing. Implants add a second stat system. It says more tools and gear are coming, which the gear rule forbids |

How we'd make it fit:

- **Placement:** it's the tier after AE2. Star energy powers the late tier, and the top map device tiers need stellar matter or black hole parts.
- **Ore:** asteroid rockets only return materials that maps don't drop. Exotic materials stay map-only.
- **Processing:** pick one ore chain. Oritech keeps ore processing, and CelesTech's crusher and arc furnace are cut back with recipe edits.
- **Implants:** they read and write Exile Core stats, and some count as talent keystones. Plain stat-boost implants are removed so there's one stat system.
- **Gear:** any CelesTech tools or armor are removed, or turned into Tinkers materials and modifiers, as the gear rule says.

With a private fork, these changes go into CelesTech's own code instead of being worked around: asteroid loot tables, implants writing Exile Core stats, its gear removed, and its machines merged into the shared ore chain. Risk: the upstream alpha will keep changing, so the fork tracks it and we rebase on each release we want. Oritech stays the fallback late tier.

### One space spine: Ad Astra against CelesTech, Creating Space and Cosmonautics (#333)

Checked on Modrinth on 2026-11-29. There is one space spine, so one mod leads each job and the rest are routes into it or stay out.

| | Ad Astra | CelesTech | Creating Space | Create Cosmonautics |
| --- | --- | --- | --- | --- |
| NeoForge 1.21.1 | Yes, 1.16.26 (2026-09-13), stable; needs Resourceful Lib, Resourceful Config, Botarium | Yes, only that; 0.1.10 alpha | Yes, 1.7.23 (2026-10-21) | Yes, only that; 26.08.307 beta |
| License | Terrarium Licence: pack use only, no modified copies | All Rights Reserved; private fork, never published | MIT | GPL-3.0-or-later |
| Content | Four rocket tiers, a rover, space suits, oxygen distribution, fuel refining, its own generators, cables and machines, three metals (desh, ostrum, calorite), about 250 building blocks, five bodies (Moon, Mars, Venus, Mercury, Glacio) | Star power, uncrewed asteroid missions, implants, drones, the Stellar Cannon | Rockets built as Create contraptions, three planets | Crewed rockets on Sable physics, titanium, orbit and the Moon |
| Fit with Oritech FE | Botarium speaks FE, but its generators, cables and processing machines make Oritech's outputs a second way (rule 1) | FE; its crusher and arc furnace are already cut back to Oritech's chain | Create rotation only, no FE | Create kinetics; the weave hands CelesTech's titanium into its hull alloy |
| Acts 8-9 ladder | A whole second ladder: its metals collide with ours (rule 11), its space suits are gear outside Tinkers (rule 6) | Already placed: Act 8 star power, Act 9 space tier | Would duplicate Cosmonautics' rockets | Already placed: Act 9 rockets |
| Server cost | About ten more dimensions (each body and its orbit), each generated and ticked | No new dimension | Three planets and their orbits | Sable steps once per tick; one Moon |

**Recommendation: Ad Astra stays out.** It would be the most finished space mod in the pack, but every job it does is already someone's: Cosmonautics flies the crew to orbit and the Moon, CelesTech owns star power and the late machines, Oritech owns ore processing and power, and Tinkers owns suits. Taking it would mean cutting most of it back to its planets, and its licence forbids the fork that would need. Nothing else changes: the late-tech call (Cosmonautics for crewed flight, CelesTech for the rest, Creating Space cut) stands. If the Moon alone ever feels thin, Ad Astra's planets are the one piece worth asking its authors about.

## Frontier track: Terraria-style bosses, biomes and town folk

This track brings Terraria's kind of play into the pack: summonable progression bosses, biomes you notice the moment you walk in, and town folk who move into houses you build (Ian, 28 Nov 2026). It starts at Terraria 1.1.2 scale, a handful of early bosses, and grows toward Calamity and Thorium scale over later waves.

What we take is the genre and its mechanics, not the game. Nothing uses Terraria's names, characters, art, music or boss designs. Every boss, biome and resident is our own, told through the Starfall story, and built to the pack rules:

- Loot is Tinkers materials and parts, Apotheosis gems, Exile Core currency and flasks. No boss drops a finished non-Tinkers weapon.
- Every boss drops a core that opens a tech tier, so fighting and building climb together (see the spine).
- Summons are crafted from the current tech tier's parts. You build the thing that calls the boss.
- Residents sell and repair through the pack's own systems: Tinkers parts, Apotheosis rerolls, flask refills, Create parts.

It lives in one new mod, Exile Frontier (working name), which depends on Exile Core and shares its room scanner with the Eco-style housing that sets skill XP multipliers.

## Boss roster

This is the detailed roster behind the spine's ladder; the spine diagram stays the one picture. Our first four bosses open the ladder, before Mowzie's bosses. The vanilla Warden, Wither and Ender Dragon become real boss fights with fixed arenas, boss bars and guaranteed cores. Beating the Ender Dragon is the hardmode switch: in the story it breaks the seal on the sky and starts the Second Starfall.

| Order | Boss | Where and how it's called | Core it drops | What the core opens |
| --- | --- | --- | --- | --- |
| 1 | The Tolling Ring (ours) | Surface, at night, with a Cracked Tuning Fork | Tuned Core | Starfall craters begin; Create brass tier |
| 2 | The Splinter Matriarch (ours) | Deep in the Dissonance, after three Discord Hearts are broken | Splinter Core | The Harmonizer (purifier); Shardglass Tinkers material |
| 3 | The Mossback Engine (ours) | Verdigris Wilds shrine, by repairing its heart with Create parts | Gearwork Heart | First electricity (Crafts and Additions) |
| 4 | The Foundry Keeper (ours) | The Sunken Foundry dungeon, called by the bound Archivist | Keeper's Crucible | Tinkers foundry and alloying; opens the Descent, the way down to the Undergarden and the Nether under it |
| 5 | Mowzie's overworld bosses | Their own structures | Their cores (spine thread) | Per the spine |
| 6 | The Warden, reworked | Ancient City arena, called with a Sculk Tuning Bell | Echo Heart (Deeper and Darker's Heart of the Deep, renamed; it also lights the Otherside portal) | Echo resonators: enchanting and Ars tier; the Otherside, the Warden's realm (#328) |
| 7 | The Wither, reworked | Nether fortress altar | Nether Star | AE2 and Oritech power |
| 8 | The Ender Dragon, reworked | The End | Seal Shard | Hardmode: the Second Starfall begins |
| 9 | Second wave (later): three war engines of the old artificer order: the Sapper Leviathan, the Crane Foreman and the Iron Harrier | Woken by the Second Starfall, each called at its buried hangar | One core each: Leviathan Core, Foreman Core, Harrier Core | Late tech, the CelesTech space tier |
| 10 | The Hollow Star | In the Dark Realm, opened by the four Reach keys | None: the end of the pack | The ending |

Later waves add bosses between rows 5 and 10 until the roster reaches Calamity and Thorium size. Each new boss must take a row with a core and a gate, or it doesn't go in.

## First wave: four early bosses

The first wave is four bosses for the copper-to-brass era, each tied to one place and one tech gate. Each fight has two phases, a boss bar and an arena rule (it can't be cheesed from a hole). Each drops its core, a Tinkers material, a trophy part and Apotheosis gems.

**1. The Tolling Ring.** A floating ring of cracked bronze bells that wakes on cloudless nights, when Resonance is loudest. You call it with a Cracked Tuning Fork (copper, andesite alloy, a Resonant shard from ores). Phase one: it circles and drops shockwave rings you jump over. Phase two: the bells break off and hunt you one at a time while the ring hums. Drops: Bellbronze (a Tinkers head material whose hits ring nearby enemies), the Tolling trophy hammer head, a common Apotheosis gem, Tuned Core.

**2. The Splinter Matriarch.** A brood mother of crystal spiders who nests in the Dissonance, where Resonance went sour. Discord Hearts sit in the biome's chasms and chime as you get close. Breaking one drops loot and may spawn a meteor-like Starfall; breaking the third calls her. Phase one: she rides the chasm walls and spits shard volleys. Phase two: she shatters into a swarm and reforms. Drops: Shardglass (Tinkers binding and armor material), a Dissonant gem, Splinter Core.

**3. The Mossback Engine.** A walking artificer machine, overgrown and asleep in a Verdigris Wilds shrine. You wake it by repairing its heart: Create cogwheels, a shaft and a brass hand fitted into the shrine. Phase one: it slams and rolls, crushing vines that root you in place. Phase two: its moss burns off and it vents steam across the arena. Drops: Verdigris alloy (Tinkers material, grows back durability in sunlight), Gearwork Heart.

**4. The Foundry Keeper.** A grey cast-iron automaton with copper fittings, bound to guard the Sunken Foundry, the old order's forge. The Archivist is chained to his ledgers in the Archive above its hall. Talk to him at night and the Keeper comes for you. Phase one: it pours molten metal channels across the floor. Phase two: it casts copies of your own Tinkers tool and throws them. Drops: Keeper's Crucible, Scorchsteel (Tinkers material), a rare gem, and the lower halls open, with the Mechanist captive inside and the Descent to the Undergarden at the bottom.

Numbers like health, damage and timing get set in the first playtest, scaled for four players.

## The four Reaches and the Dark Realm

Before the Hollow Star come four pillar-style challenges (Ian, 28 Nov 2026): four whole dimensions, each the size of the Nether or the End, each ending in a boss that drops a key. The four keys together open the Dark Realm, where the Hollow Star waits. They sit on the ladder after the second wave and before the finale, and the four can be done in any order, by the whole group or split up.

In the story, Resonance answers to four forces: motion tunes it, heat refines it, current carries it, light shows it. When the stars fell, the four that carried each force most strongly fell through the world and out the other side, and each made a world of its own. These are the Reaches. The Hollow Star has drawn a little from each, and taking back all four keys is what lets you reach it.

| Reach | What it's like | Gate you build to get in | Boss and key | Tech it feeds |
| --- | --- | --- | --- | --- |
| The Gearward (motion) | Floating islands of giant stalled clockwork in a wind-torn sky; gears you ride, gusts that throw you | A Create kinetic gate driven by a huge stress load | The Escapement, a clock-giant who stops and starts time in its arena. Key of Motion | Create's top tier, Aeronautics, kinetic implants |
| The Kiln (heat) | A sea of molten glass under a black sky, with floating forges and slag reefs | A Tinkers foundry gate fed superheated alloy | The Crucible Wyrm, which swims the glass sea. Key of Heat | Top Tinkers alloys, Oritech's heat chain |
| The Stormwire (current) | Copper spires hundreds of blocks tall, lightning that arcs between them, storms that charge your gear | A power gate fed a huge FE draw through AE2 and Oritech | The Arc Tyrant, which rides the lightning between spires. Key of Current | AE2 and Oritech's top tier, energy weapons as Tinkers modifiers |
| The Prism (light) | A world of starlit crystal where light bends, shadows hide things, and mirrors open paths | A CelesTech optics gate aimed by star power | The Prism Choir, a crystal echo of the first boss. Key of Light | CelesTech's top tier, star implants |

Exotic materials, one per Reach, placed through the ore table: spring steel (the Gearward), kiln glass (the Kiln), charged copper (the Stormwire), starlit crystal (the Prism). Each Reach is built to Nether or End scale: three or four biomes, about eight to twelve mobs of its own, three or more structures (a stronghold-sized citadel among them), its own ores (through the ore table), fish, accessories, a resident who can be rescued there, and its own currency drop for Exile Core. Each also has a mid-boss guarding the citadel, so the Reach plays like a short act, not a single fight.

The Dark Realm. The four keys are set into the Stellar Cannon, and firing it tears a way into the Dark Realm: a starless void of drifting rubble lit only by the Hollow Star itself. It has no biomes to farm, only the approach and the arena, so the finale stays a single event the group does together. Beating the Hollow Star ends the Ledger.

The Reaches are big. Each one is planned as its own release after the first waves, built one at a time and playtested before the next.

## Frontier biomes

The track adds two biomes, one world event and one dungeon. They're placed with TerraBlender so they sit inside the Tectonic and Terralith world (terrain and ores are owned by "World and ore generation"). Any ore they need goes through that section's ore table, keyed to boss rungs.

| Place | What it is | Look | Why you go |
| --- | --- | --- | --- |
| The Dissonance | A spreading biome where Resonance went sour. It creeps slowly through stone and grass, faster after the Second Starfall | Ink-violet stone, chiming crystal spires, a low hum | Discord Hearts, Shardglass crystal clusters, the Splinter Matriarch |
| Verdigris Wilds | A hot, wet overgrowth on old artificer ruins, green with copper rot | Verdigris copper, cogvines, steam vents | Verdigris ore, ruin loot, the Mossback Engine shrine |
| Starfall craters (event) | After the Tolling Ring falls, a star may land at night. It leaves a hot crater for a few days | Glassed sand, starlight glow | Starglass, the first star-sourced material |
| The Sunken Foundry (dungeon) | One per world, at the world's center (0, 0). The old order's great forge, sunk deep, its lowest furnaces opening into the Nether | Scorched brick, brass pipes, cold furnaces | The Foundry Keeper, the Archivist and Mechanist, dungeon loot |

The Sunken Foundry is the pack's great dungeon and the only door to the Nether (Ian, 28 Nov 2026). Normal Nether portals are disabled: portal frames won't light. The Foundry sits at the world's center, its upper halls open from day one, and the Keeper guards the way down. Past him the lower halls hold harder rooms, loot and the Mechanist, and at the bottom the Descent drops into the Undergarden, with the reworked Nether under it. In the story, the old order sank the Foundry on purpose, cutting its furnaces down toward the Nether's heat, and the Descent is the shaft they cut (canon: `docs/lore/foundry.md`). The Nether's own terrain rework belongs to "World and ore generation"; the Foundry, the Descent and the portal lockout are built in Exile Frontier.

**The Foundry's shape (Ian, 28 Nov 2026).** The Sunken Foundry is also the pack's opening. From the top down:

- **The Wake Hall** sits on the surface and is the world spawn. Every player first wakes in a sealed cryopod there, and the glass shatters as they come to. Eleven pods line the walls, and late arrivals share them.
- **The upper halls** follow, down a spiral stair: the Archive (with the bound Archivist) and the Keeper's Hall.
- **The Keeper's Seal** plugs the stair until the Keeper falls.
- **The labyrinth** lies beneath. It is an irregular 3D maze of up to four overlapping layers, joined by level corridors, ladder shafts and long stair galleries that cross over and under other rooms. It holds dead-end vaults behind Cast Locks, and the Descent is in the room farthest from the way in.

The dungeon is built of Foundry stone, the pack's answer to Terraria's dungeon brick. It is blast- and Wither-proof, no vanilla mob spawns on it, and without a strong enough tool it takes about an hour to mine one block. Only a tool from beyond the Foundry (a Nether-side Tinkers material, to be decided) cuts it at a normal rate. Its monsters come only from the Foundry's own spawner (issues #65, #66, #67, #56).

Purifying is tech, not ritual. The Harmonizer is a Create nozzle fed tuned solution through pipes, and it turns Dissonance blocks back as it sprays. Spread is a slow block-tick conversion with a game rule to tune or stop it, so the group can control it on the server.

## Town folk and housing

Town folk are the named specialists among the pack's townspeople: they move into rooms you build, then sell, repair and help. Villagers and town folk are one townsperson system in Exile Commons, with relationships and refused service (see the villages and economy section); Frontier supplies the specialists as data, with their arrival rules. Room validity and value come from Exile Core's room scanner (see Room scanner spec under "Skills, meals and homes"), the same one that sets the home XP multiplier. Exile Frontier only adds what residents need on top of it.

What residents add on top of a valid room:

- One resident per room. A room someone claimed as their own home can't be taken by a resident.
- Some residents want their work block in the room: the Tinker-Smith wants a Tinkers part builder, the Mender a Create basin. That ties homes to the tech they serve.
- Arrivals happen at dawn. Each morning at most one new resident arrives, chosen from those whose condition is met and who have a free valid room.
- A resident who dies returns after one full day. One whose room breaks waits nearby until it's fixed or reassigned.
- Prices and happiness come from the settlement's market and mood (the villages and economy section), so town folk and villagers are one population. Until that's built, residents sell at flat prices.
- The Housing page of the Artificer's Ledger checks a room, shows why it fails, and assigns residents.

The first nine residents:

| Resident | Arrives when | Offers |
| --- | --- | --- |
| Wayfinder | The first valid room exists | Advice: shows the next Ledger step and opens its recipes in the recipe viewer |
| Peddler | A player carries any bead (garnet, topaz, sapphire or diamond) | Torches, rope, basic Create parts, Tinkers patterns |
| Mender | Any player owns a flask | Heals for coins, refills flasks, clears debuffs |
| Tinker-Smith | A Tinkers smeltery is built | Casts, patterns and repairs; buys spare materials |
| Sapper | A player holds an explosive | Mining charges and Create Big Cannons ammo |
| Verdant | The Tolling Ring is beaten | Tuned solution, saplings, and how far the Dissonance has spread |
| Gemcutter | Found bound in the Dissonance after the Matriarch falls | Rerolls Apotheosis affixes on Tinkers gear for coins and currency |
| Archivist | The Foundry Keeper is beaten | Lore pages, cosmetics, map fragments for Exile Core's echo maps |
| Mechanist | Rescued from the Sunken Foundry | Create logic parts, wrenches, contraption schematics |

Residents are data-driven: each is one JSON file with arrival condition, wanted work block, trades, liked neighbors and dialog lines. New residents in later waves are added as data.

## Accessories

Accessories get their own slots and are worth hunting, the way they are in Terraria (Ian, 28 Nov 2026). They're our own items, worn in Curios slots, and they follow the pack's rules:

- **Slots grow with progress.** Three slots at the start, a fourth from the Keeper's Crucible, a fifth after the Ender Dragon, and a sixth from a late CelesTech implant frame. Each extra slot is a physical harness you craft from that tier's parts.
- **Each boss and biome has signature accessories.** For example, the Tolling Ring drops the Clapper Charm (a second jump that rings nearby enemies). The Verdigris Wilds give the Cogvine Anklet (climb walls). The Dissonance gives the Hum Stone (see hidden ore and Discord Hearts).
- **Combining.** Two finished accessories merge into one at the Gemcutter's bench, so a combo fills one slot and keeps both effects. Combining costs currency and a part from the tier both came from.
- **Affixes.** Accessories roll Apotheosis affixes like gear (a small stat line, rerolled by the Gemcutter) and can hold one gem. Their stats are Exile Core stats, so there's still one stat system.
- **Tech makes them better, not just possible.** A machined version of an accessory, made with better tech, rolls higher affix tiers and adds a socket.

Accessories aren't weapons or armor, so the gear rule allows them. Anything that would be armor (boots that give armor points, shields) stays a Tinkers build.

## Fishing

Fishing becomes a real activity with its own catches, crates and quests (Ian, 28 Nov 2026), tied to the Fishing skill in Exile Core.

- **What bites depends on where and when:** biome, depth (surface, caves, the deep), weather, time of day and moon phase. Every Frontier biome and the Nether have their own fish, and the Nether is fished in lava with a heat-proof line.
- **Fishing power** comes from the rod (a Tinkers rod built in Exile Tinkers, its material sets power and its modifiers add traits), the bait (made in Create mixers from bugs, worms and fish scraps), and the Fishing skill level.
- **Crates.** Each biome and tier has a crate with that place's materials, accessories, bait and currency. Higher fishing power means more crates and better ones.
- **Quest fish.** A tenth resident, the Netmender, asks for one strange fish a day and pays in accessories, bait and rod parts. Any player in the group can turn it in.
- **Tech side.** Fish feed the cooking and meals system. A Create-driven trawler net catches common fish on its own; better parts mean more catch and higher quality, but quest fish and crates still need a player with a rod.

What I still need to check: whether an existing 1.21.1 fishing mod, such as Aquaculture 2, can supply catch tables without adding non-Tinkers rods. If not, fishing is built in Exile Frontier as data-driven catch tables.

## Frontier build plan

We write the track as one NeoForge 1.21.1 mod, Exile Frontier, because no existing mod gives Terraria-style arrivals without bringing its own game along. What I checked on 28 Nov 2026:

| Mod | 1.21.1 NeoForge | Verdict |
| --- | --- | --- |
| [Confluence: Otherworld](https://www.curseforge.com/minecraft/mc-mods/confluence) | Yes, LGPL-3 | Out. It's a straight Terraria port (its NPCs, bosses and names), and it brings its own weapons, guns and armor, which the gear rule forbids |
| [Easy NPC](https://modrinth.com/mod/easy-npc) | Yes, MIT, 7.17 | Not for town folk: dialogs and trades, but no housing or arrival logic. Fine later for one-off quest NPCs |
| MineColonies, [Sim-U-Kraft](https://modrinth.com/mod/70LWU0bA), [Folkways](https://github.com/IzakyL/folkways), [Kithkyn](https://github.com/Quzzar/kithkyn) | Yes | Out. Colony and city sims with workers and builders, a different game from residents who arrive and sell |
| [TerraBlender](https://modrinth.com/mod/terrablender) | Yes, LGPL-3 | In. Places our biomes inside Tectonic and Terralith |
| GeckoLib 4 | Yes (CelesTech needs it already) | In. Boss models and animations |

What's in Exile Frontier: residents (one entity type driven by JSON definitions, the dawn arrival check, trades through the vanilla merchant screen), bosses (a shared boss base with phases, arena rule and boss bar, plus summon items), and biomes (TerraBlender region, Dissonance spread, the crater event). It reads rooms from Exile Core's scanner. Until Exile Core ships, Frontier carries a small stand-in scanner behind the same interface, so we can test residents now.

First slice, in order:

1. Mod skeleton at mods/exile-frontier in the pack repo, NeoForge 21.1.267, ModDevGradle.
2. Residents: Wayfinder, Peddler and Mender, with arrival conditions, trades and lines as data, plus game tests for room checks and arrivals.
3. The Tolling Ring: summon item, two-phase fight, drops and Tuned Core (placeholder model until art).
4. Verdigris Wilds as the first biome (it doesn't spread, so it's the simplest).
5. Playtest in the dev instance, then the Dissonance and the Matriarch.

## Villages and the economy

Villages become settlements whose people eat, work, move and set prices from a shared stockpile, and players change all of it by what they bring, take and build (Ian, 28 Nov 2026). The model is Eco's market and needs plus RuneScape's skilling, built as one new mod, **Exile Commons** (working name). It reads skills, meals and the room scanner from Exile Core and shares its population with Exile Frontier's town folk, so nothing runs in parallel. Vanilla trade tables and bread-breeding go away; markets replace them.

**One population.** Villagers and town folk are one kind of NPC, the townsperson (Ian, 28 Nov 2026). Most are common folk who work, eat and stock the market. Named specialists such as the Tinker-Smith are townspeople with their own arrival rules, defined as data. Every townsperson lives in a scanner-valid room, belongs to a settlement, feels its mood and has a relationship with each player.

**Who owns what.** One townsperson entity, one settlement ledger and the relationship system live in one mod, and named specialists are data files that any of our mods can add. Exile Frontier's arrival rules and resident list carry over as that data. Agreed with the boss thread on 28 Nov 2026: Exile Commons hosts the townsperson entity, the settlement ledger, relationships, refusals and the coins (exile\_commons:copper\_coin, silver\_coin, gold\_coin, platinum\_coin). Exile Frontier keeps bosses, biomes and the specialist definitions with their arrival rules, as data Commons loads, so Frontier depends on Commons and never the reverse. Frontier's first slice ships a stand-in resident entity for playtesting, which becomes Commons' starting point and is then removed from Frontier.

**What a settlement tracks.** Each settlement keeps one ledger, saved as world data:

| Field | What it holds | Moved by |
| --- | --- | --- |
| Population | Villagers and residents, each with a profession, skill levels and mood | Growth, migration, deaths, arrivals |
| Homes | Room records from Exile Core's scanner, one per bed | Building and furnishing, by villagers or players |
| Stockpile | About 20 commodities, counted from the town's physical stockpiles and storehouses: grain, produce, meat, fish, meals, timber, stone, ore, ingots, cloth, glass, fuel, Create parts, Tinkers parts, furniture, Resonance goods | Production, consumption, trade |
| Treasury | Coins the settlement can spend | Selling to players and neighbors, wages, tax |
| Mood | Average of its people's needs (below) | Food, homes, work, safety, community |
| Tier | Hamlet, village, town, city | Population plus tech-gated buildings |
| Standing | The town's standing with each player, built from its townspeople's relationships | Trade, work orders, defense, crimes |

**Stockpiles take space, as in Eco.** Chests, barrels, shulker boxes and placed backpacks no longer take placeable blocks (Ian, 28 Nov 2026). They hold items that can't be placed, such as ingots, tools, food and coins. Blocks go in a stockpile, a marked floor area where they stack as real blocks you can see, or in a storehouse block that holds one kind per cell. A town's timber, stone and ore is what sits in its stockpiles, so a rich town looks rich and a raid can carry off what's on the ground. Player inventories, and the backpack you wear, still carry blocks. Exile Core owns stockpiles and storehouses, so they work without a village, and Commons reads them as a town's stock (see Storage rules on the Design tab).

How AE2, Create vaults and other storage hold blocks is being settled with the main plan thread. The proposal: they reach blocks only through a stockpile (an AE2 storage bus or a Create funnel on it), so blocks always take space somewhere.

**Prices follow stock.** Each commodity has a base value and a target stock of about four days of use. Price rises as stock falls below target and falls as it piles up:

```latex
\text{price} = \text{base} \times \operatorname{clamp}\left( \left(\frac{\text{target}}{\text{stock}}\right)^{0.6},\ 0.25,\ 4 \right)
```

Once a day, producers add to the stockpile and every villager eats and uses goods from it. A settlement can only buy with coins in its treasury, so dumping a chest of wheat crashes the wheat price and empties the till, while a famine makes food worth four times its base. The market screen replaces the vanilla merchant screen and shows each good's price, stock and trend.

**Needs and mood, Eco style.** Every villager has five needs, scored 0 to 100:

- Food: meals from the stockpile, scored with Exile Core's nutrition (four nutrients, variety, cooked beats raw). A settlement living on bread is fed but unhappy.
- Home: the scanner's value for the room their bed is in. A 1x1 trading cell scores zero.
- Work: a work block, plus the tools and inputs their job needs in stock.
- Safety: walls, light and guards, minus nearby Dissonance, raids, recent deaths, and Exile Core's pollution and garbage.
- Community: a market square, a meeting bell, liked neighbors, festivals.

High mood raises output, lowers prices by up to 20% and draws migrants. Low mood raises prices, slows work, and at the bottom villagers strike or leave. The Ledger's settlement page shows each need and what is dragging it down.

**Relationships, and service refused.** Each townsperson keeps a relationship with each player, from hostile to devoted. Trades, finished work orders, liked gifts and defending the town raise it; theft, harm, broken orders and a starving town lower it. A townsperson refuses service until their conditions are met:

- a relationship level with you,
- a Ledger objective (the Tinker-Smith won't repair until you've built a smeltery),
- or a town need (the Cook won't sell while the town has under two days of food).

The trade screen says what they're waiting for. On top of market price and mood, the relationship sets that person's prices for you.

**Professions follow demand.** At dawn, a villager without a job, or one paid badly, compares the jobs whose work block exists in town and takes the one with the best pay, which is the price of what it makes times their output. Shortages pull workers in, gluts push them out. Each profession levels one Exile Core skill, RuneScape style: villagers start low, level by working, and higher levels make more and better goods.

| Profession | Work block | Makes | Skill |
| --- | --- | --- | --- |
| Farmer, Herder | Composter, trough | Grain, produce, meat, wool | Farming |
| Fisher | Barrel by water | Fish | Farming |
| Cook | Smoker, Farmer's Delight stove | Meals | Cooking |
| Miner | Our mine-head block | Ore, stone | Mining |
| Smith | Tinkers smeltery or forge anvil | Ingots, Tinkers parts | Smithing |
| Mechanic | Create mechanical crafter | Create parts | Engineering |
| Builder | Our builder's bench | Furniture, repairs | Construction |
| Scribe | Lectern | Maps, Ledger pages, Resonance goods | Arcana |
| Carter | Our cart post | Moves goods to neighbors | Exploration |

**Growth and migration.** A settlement grows by one villager when it has two days of food surplus, a free valid room and mood above content. Every few days, its unhappiest villager may leave for a neighbor with better mood and pay, and is seen walking the road. Neighbors trade surpluses and swap people along links that the townspeople build themselves (Ian, 28 Nov 2026). Abandoned, unfed settlements shrink and can die out.

**Roads, rivers and rails, built by the towns.** Links form on their own between towns that trade or swap people, and get better as the towns' tech rises. Builders walk out and lay a link block by block from one town toward the other, paying for materials from its stockpile, so you can watch a road grow across the map.

| Link | Needs (both towns) | Built by | Reach | Cargo a day | Lost on the way |
| --- | --- | --- | --- | --- | --- |
| Trail | Nothing; it wears in where people walk | Nobody | 384 blocks | 8 | 15% |
| Road | Village | Builders, with stone | 768 blocks | 32 | 5% |
| River boats | Village, a dock at each end, a river between | Opens once docks exist | 1,024 blocks | 48 | 5% |
| Rail | Town, Act 3 | Builders, with ingots and timber | 1,536 blocks | 96 | 2% |
| Create train | City, Act 5, a station at each end | Builders, with ingots and Create parts | 4,096 blocks | 256 | none |

The weaker town sets the best link a pair can have. Carts, boats and trains on these links are the pack's one vehicle family, shared with the main plan's vehicles. Players can build or improve a link themselves, and the towns use it.

**Tiers pull tech forward.** A hamlet becomes a village at 6 people, a town at 15 with a mill and a smithy (Create millstone, Tinkers smeltery), and a city at 30 with a train station and a powered workshop. Each tier adds goods to demand, from bread and tools up to Create parts, flasks and Resonance goods, so growing towns become markets for player factories. Some goods are only wanted after a boss rung opens their tier.

**What players do.**

1. Trade at a market stall, at live prices. Your selling and buying moves the price for everyone.
2. Take work orders from the settlement's board: deliver goods it's short of, build or furnish a room, clear a threat. Orders pay coins, skill XP and standing, like RuneScape tasks.
3. Raise standing to unlock better orders, hiring villagers for your own town, and a say in its taxes later.
4. Feed a market from a factory: a Trade Post block, fed by Create packages or AE2, sells to the nearest settlement at market price.
5. Found a town with a Charter block from the Ledger. Villagers migrate in when it has rooms, food and jobs; town folk follow by Frontier's rules.
6. Defend it. Raids and Dissonance hit Safety, and a lost fight costs stock and people.

**Money stays bounded.** Trade money is four gem beads: garnet, topaz, sapphire and diamond, with 100 of each worth one of the next (Ian, 28 Nov and 1 Dec 2026). They replace Numismatics, ride in a purse or a chest, and merge and split on their own. Orbs stay crafting currency that villages don't buy. No bead belongs to an act (Ian, 1 Dec 2026): money is one amount, and the beads it comes in follow how much it is, so a rich hoard can hold a sapphire bead early and a late price can still be paid in topaz. Beads enter when a settlement buys from a player, as dungeon finds, as every hostile mob's drop (Ian, 14 Dec 2026; only a player's own kill pays, so farms don't mint beads) and as a boss's fixed count, and leave through purchases, wages, rent, repairs and rerolls, so the supply can't run away. Coins that build up in a treasury are what lets a town buy more, so a well-run town is a richer customer.

**Chunk loading is paid for by the economy.** Away from players, chunks stay loaded only because a settlement keeps them (Ian, 28 Nov 2026). There are no standalone chunk loaders in the pack. Settlements themselves never need loading, because their ledger simulates while unloaded; loading is for your machines and farms.

- **A town keeps its own ground.** A chartered town keeps the chunks around its town hall loaded while its upkeep is paid: none for a hamlet, 3x3 chunks for a village, 5x5 for a town and 7x7 for a city. Growing the town is how you load more of it.
- **The Outpost Deed is the item.** Place it in a remote chunk, such as a mine, a farm or a power plant, and bind it to a town where your standing is high enough. That town keeps the chunk and its neighbors loaded (1 chunk at first, up to 3x3 at higher tiers) for as long as the upkeep is paid.
- **Deeds are made and sold by townspeople.** Scribes write deeds from paper, wax and a seal, so a deed is a market good like any other: its price follows stock, and a town with no Scribe can't sell one.
- **Upkeep is coins plus a keeper.** Each loaded chunk costs a daily fee from the owner's coin purse or town treasury. An outpost also needs a townsperson keeper living there in a scanner-valid room, fed from the town's stock, so remote bases need real homes.
- **Unpaid means unloaded.** If upkeep goes unpaid for a day, or the keeper leaves because their mood bottoms out, the chunks unload after a warning in the Ledger. The keeper's relationship with you decides whether they stay through a bad patch.
- **One cap for the server.** A configurable server-wide limit (about 100 chunks for four players) keeps tick time safe. The Ledger's map shows every kept chunk, who pays for it and when upkeep is next due.

Part of each fee is a sink, which helps keep the coin supply bounded, and the rest goes to the keeping town's treasury, so a town that keeps many outposts grows richer.

**Vanilla changes.** Vanilla trade tables, cure discounts and enchanted-book trades are removed (gear trades are already gone by the gear rule). Trading halls stop working because a villager in a cell has no home, work or community. Iron golems become town guards that count toward Safety. The wandering trader becomes a caravan merchant who walks between settlements and carries what they're short of.

**Villages in the world.** Generated villages are rebuilt so they work in this system: a town hall with the Ledger block, a market square, homes that pass the scanner, and work blocks for our professions, in Starfall survivor style (brass, copper, glass, resonance lamps). Each biome gets its own set, and villages start at hamlet or village tier.

**Performance.** The simulation runs on the ledger, not on entities: one step per in-game hour, and an unloaded settlement catches up on load, capped at seven days. Villager AI shows the state (work, market, eat, sleep) but doesn't drive it. Target: under 1 ms a tick for 20 settlements.

**First slice, in order:**

1. Mod skeleton at mods/exile-commons in the pack repo, NeoForge 21.1.267, depending on Exile Core. Use Frontier's stand-in scanner until Core ships.
2. Settlement ledger, stockpiles and storehouses, the chest rule, the four coins, the daily step and the price rule, with game tests for gluts, famines and the treasury limit.
3. Market screen and stall replacing vanilla trading; vanilla trade tables removed.
4. Needs and mood, then demand-driven professions for Farmer, Cook, Miner and Smith.
5. Growth, migration and carts between two test villages.
6. Work orders and standing. Then tiers, the Trade Post, the Charter and village worldgen.

### Freeform towns, judged room by room

Towns grow like a MineColonies colony but with no schematics or hut blocks: you build whatever you like, and the town works out what each room is for (Ian, 28 Nov 2026). A room's type comes from its furniture and its make-up: blocks, materials, layout, light and work blocks. Rules decide most rooms, and Jev settles the ones the rules can't.

**Room types and what they give the town.** Each type unlocks jobs or lifts a need. A building is just the rooms it holds, so a kitchen with a street-facing counter is a bakery and a forge with living quarters upstairs is a smithy.

| Room type | Typically has | Gives the town |
| --- | --- | --- |
| Bedroom | Bed, storage, light | A home for one townsperson |
| Kitchen | Stove or smoker, counters, food storage | Cook jobs; better meals |
| Dining hall, tavern | Tables, seats, barrels | Community; festivals |
| Workshop, forge | Smeltery or anvil, Create machines, tool racks | Smith and Mechanic jobs |
| Farmhouse, barn, greenhouse | Composter, troughs, glass roof, crops | Farmer and Herder jobs |
| Storehouse | Stockpiles and storehouse blocks | Counts toward the town's stock and tier |
| Shop, market stall | Counter, display shelves | A trading spot; Trade Post |
| Study, scriptorium | Lectern, bookshelves, desk | Scribe jobs; Outpost Deeds |
| Shrine | Resonance lamp, altar, stained glass | Community; Arcana work |
| Clinic | Bed, basin, flask shelf | Mender service; fewer deaths |
| Guardhouse | Weapon racks, bunks, a view of the walls | Safety; guards |
| Town hall | Ledger block, meeting table | Required for a charter |

The furniture table in Exile Core gains a room-type hint per piece, so mods we add later only need data rows.

**How a room gets its type.**

1. The room scanner builds a compact summary of the room: size, furniture by category, the top block materials, work blocks, light, windows and doors.
2. Rules score it against each room type. A clear winner is taken at once, and that's most rooms.
3. If two types are close or nothing fits, and the room's summary is new, Commons asks Jev once, off the main thread, with the summary and the list of allowed types. Jev returns a type from that list, a second-best type and a one-line reason.
4. The answer is cached by the room's summary, so an unchanged room, or an identical room elsewhere, never asks again. A room is only re-judged after it has changed enough to give a new summary and has gone 60 seconds without edits.
5. If Jev is off, over budget, slow or returns anything outside the schema, the rules' best guess stands. The game never waits on Jev.
6. The Ledger's Housing page shows each room's type and why. A player can contest a type once per change, which asks Jev one more time.

**Keeping Jev sparing.** Calls are capped per server per day (about 50 to start), debounced and cached. Each call sends a small JSON summary, never the world. The Ledger shows how many calls were used. Jev can also name a room when it is first judged ("the Copper Kettle"), which rides on the same call.

**Where the key lives.** Jev is Ian's TypeSafe System One model (`jev-latest`), metered by a TypeSafe API key in his Google Secret Manager. Only the server calls it. The host's launch script reads the secret into the server's environment (`TYPESAFE_API_KEY`), and the key never goes into the pack, its configs or the repo. A client or a server without the key just uses the rules.

**One judge for the whole pack.** The Jev client is a small service in Exile Core, not Commons: it takes a question type, a compact summary and an answer schema, and returns a cached, validated answer or nothing. Room typing is its first user, and the planned dynamic content hook uses the same service and the same budget.

### The economy loop

&#91;embedded content: economy loop · one settlement, its players, neighbors and people\]

What players bring and take moves the stockpile, the stockpile moves prices, prices move villagers between jobs, and their mood decides whether they grow, stay or migrate.

### Existing village and economy mods

No NeoForge 1.21.1 mod runs a whole settlement economy tied to skills, meals and housing, so we write Exile Commons and borrow code only where the license allows. Checked 28 Nov 2026 on Modrinth and CurseForge:

| Mod | License | What it does | Verdict |
| --- | --- | --- | --- |
| [Villager Potential](https://modrinth.com/mod/villager-potential) | Apache-2.0 | Per-villager profession skill that grows with work; demand rises on bought offers, resets on sleep | Code donor for villager skill and demand |
| [Villager Comfort Continued](https://modrinth.com/mod/villager-comfort-continued) | MIT | Prices follow bed, workstation, light and safety | Code donor for needs to price; the scanner replaces its room check |
| [Settlements](https://modrinth.com/mod/settlements-breezesdev) (Breeze's) | GPL-3.0 | Villager schedules, trade between villagers, shared settlement economy, job skill | Closest idea. Design reference; its code only if Commons is GPL too |
| [Stock Prices - Supply and Demand](https://www.curseforge.com/minecraft/mc-mods/stock-prices-supply-and-demand) | ARR | Daily repricing from supply, scarcity, hoarding and inflation, with floor and ceiling; reads Numismatics | Design reference for the price rule |
| [MineStreetEco](https://www.curseforge.com/minecraft/mc-mods/minestreeteco) | ARR | Player market from zero stock, price history charts | Design reference for the market screen |
| AnotherScape (CurseForge) | ARR | RuneScape-style skills, banks, shops and a Grand Exchange | Out: a RuneScape recreation, and it overlaps Exile Core's skills |
| [Create: Numismatics](https://modrinth.com/mod/numismatics) | LGPL-3.0 | Coins, banking, vendors for Create | Out: replaced by the four-tier coins |
| Lightman's Currency, Numismatic Overhaul NeoForged | Apache-2.0, MIT | Coins, ATMs, trader blocks | Numismatic Overhaul is a candidate base for the four coins (MIT); otherwise we write four coin items |
| MCA Reborn | GPL-3.0 | Talk, marry, family life | Out: a different game. Reference for social needs |
| Villageria, Village Shop System | MIT | New professions; villagers shopping at shelves | Ideas for work blocks and the market square |
| Visiting Villagers | ARR | Visitors arrive at dawn once a village has 6 villagers and a golem | Reference for migration |
| Guard Villagers, Easy Villagers, Trade Cycling, Villager Trading Plus | Mixed | Guards, pickup, trade rerolls, faster trading | Out: they work around the vanilla trade screen we remove. Guards return as golem guards |
| Repurposed Structures | LGPL-3.0 | Biome variants of vanilla structures | Possible base for our village templates |
| Integrated Villages, Better Villages, ChoiceTheorem's Overhauled Village, Towns and Towers | ARR or CC NC licenses | Prettier generated villages | Out: their houses don't follow our room and work-block rules, and licenses block edits |

Mercantile (villager reputation) and Sapience (villager emotions) are good references but Fabric only.

## Open questions and decisions

Open:

- [ ] CelesTech: trial it in the dev instance. Does it sit above Oritech as planned?
- [ ] Settled: elytra, trident and mace become Tinkers gear (Exile Tinkers addon).
- [ ] Neo Tinkers' or Modern Foundry? Test both in the dev instance.
- [x] Late tech: settled on Oritech (private fork); Mekanism skipped.
- [ ] Exile Core's real name.

Decided:

Latest: on 28 Nov 2026 Ian ruled out all vanilla tools, weapons and armor. Gear is rooted in Tinkers plus Apotheosis (see the gear rule).

| Date | Decision | Why |
| --- | --- | --- |
| 28 Nov 2026 | Stay on NeoForge 1.21.1 and write our own ARPG core | Mine and Slash is Forge 1.20.1 only and All Rights Reserved |
| 28 Nov 2026 | A Craft to Exile 2-style ARPG system is the heart, not a quest book | Ian, as long as it ties smoothly into tech |
| 28 Nov 2026 | Building new versions of mods for cohesion is allowed | Ian |
| 28 Nov 2026 | Modlab gets real Minecraft support, done by Claude | Ian: wire the pack through Modlab |
| 28 Nov 2026 | Base is NeoForge 1.21.1, not 26.3 | The must-have mods exist there |

## Milestones and next steps

1. **Modlab knows Minecraft.** Done in code: [PR #2760](https://github.com/tenpointdata/composite/pull/2760) into `user/Ian`, merged 28 Nov 2026.
2. **Dev instance.** Make a Prism instance (1.21.1, NeoForge 21.1.267), add it in Modlab with add\_folder, and run Set Up.
3. **Pack repo.** Create the packwiz repo `exilecraft` with the lead picks from the roster, then check each one's 1.21.1 build.
4. **Exile Core v0.1.** Scaffold it with Modlab `new_mod`: levels, one talent tree, the Apotheosis-to-Tinkers bridge, the currency item, and the no-vanilla-gear data pack with its test.
5. **Exile Tinkers v0.1.** Scaffold it with Modlab `new_mod`: the spear (trident), the hammer (mace) and wings (elytra), as Neo Tinkers' tool definitions and modifiers.
6. **First bridge.** Create can make currency from essences, and one boss core gates the AE2 controller.
7. **Friends playtest.** Four players over e4mc, tuned against the cohesion tests.
