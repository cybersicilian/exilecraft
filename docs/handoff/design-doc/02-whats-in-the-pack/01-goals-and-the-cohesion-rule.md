[← 02-whats-in-the-pack (index)](../02-whats-in-the-pack.md)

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
4. It doesn't duplicate a job another pillar already owns (one storage system, one main ore set, one power currency).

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

**The Nether and the world's center.** Nether portals are turned off. The first way down is the Descent at the bottom of the Sunken Foundry, a great dungeon at (0, 0) that the boss thread builds: it lands in the Undergarden under the Foundry, and the Nether is reached through the Undergarden's floor. Here we rework the Nether's terrain and ores (the cobalt and Nether alloy rung opens after the Foundry Keeper), and Tectonic and Terralith leave the center buildable for the Foundry's fixed placement.

Ore gets found with tech, not luck. Create: Ore Excavation's endless veins and the asteroid rockets mine only their own rung's metals. A test asserts that every ore item in the pack spawns in exactly one place in the table.

### Flora and fauna

The world needs far more plants and animals (Ian, 28 Nov 2026), and each one should feed a system instead of just being scenery. Every new plant is a nutrient source for meals, a crop for Farming, a reagent for flasks, or a trade good. Every new animal is food, a material, a skill target, or a threat.

| Layer | Candidates (1.21.1 builds to check) | Feeds |
| --- | --- | --- |
| Crops and cooking | Farmer's Delight and its add-ons, Croptopia, the Create food addons | Cooking, Farming, nutrient variety |
| Wild plants and trees | Regions Unexplored or Biomes O' Plenty for plant blocks (Terralith adds biomes but no new plants), the Frontier biomes' own plants | Flask reagents, dyes, furniture wood |
| Passive animals | Naturalist, Critters and Companions, Friends & Foes, Alex's Mobs (likely 1.20.1 only) | Meat, hides, eggs for meals and Tinkers leather bindings |
| Hostile and wild | Mowzie's and Cataclysm minibosses, Born in Chaos, the Frontier creatures | Exploration XP, Exile Core loot |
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
| Bosses | L\_Ender's Cataclysm, Mowzie's Mobs | Born in Chaos, Bosses'Rise | To check |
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
| Supplementaries and Amendments | In | Rope, jars, hanging signs and tactile vanilla blocks; their redstone bits are cut |
| Lootr | In | Loot chests are per player, so friends don't race each other for loot |
| Simple Voice Chat | Dropped | Ian, 2 Dec 2026 |
| Polymorph | In | Settles recipe conflicts that unification leaves |
| Chunky | In | Server pre-generation for the finite world |
| Distant Horizons | Dropped | Ian, 30 Nov 2026: far terrain is not worth its cost; render distance and fog set the view |
| Better Combat | Try first | Weapon-class swings suit the combat skills; needs a test with Tinkers tools |
| A gravestone mod | Try first | Items wait where you died. The alternative is that death costs calories and durability |
| Modonomicon | Dropped | Its books are screens. The Ledger is built instead as an Exile Core book held open in first person, as no-menus requires |
| Ponder (from Create) | In | Ian, 6 Dec 2026: "use Create's ponder mechanism to help communicate". Every diegetic process gets a scene, opened with W over the item on a screen, or by holding H at the block or its process card (docs/diegetic-tells.md) |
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
| AE2 Wireless Terminals (ae2wtlib) | 19.5.1, MIT | In | Wireless terminals are AE2's deep screens, one of the four allowed menus. The quantum card (anywhere, across dimensions) opens late, at Act 9 |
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

1. **Character level and talent tree.** XP comes from kills, bosses and map clears. Talent points unlock nodes, and some nodes are tech keystones: faster Create kinetics near the player, an extra AE2 channel per terminal, Oritech addon slots.
2. **Gear affixes and rarity, through Apotheosis.** Apotheosis rolls tiered affixes and sockets onto Tinkers gear, and Exile Core ties affix tier to map tier. A Tinkers build you make yourself can be socketed and rerolled until it's as strong as one that dropped. Rerolling and adding affixes uses currency.
3. **Currency and essences.** These are the ARPG's crafting orbs. They drop in the early game, then can be made by tech: Create mixing and pressing turns essences into currency, and AE2 can autocraft the common ones. That's the main loop that ties combat to factories.
4. **Map tiers and the map device.** The endgame is tiered instanced maps, like CtE2. Each map device tier is built from tech parts (Create components first, then AE2 processors, then Oritech alloys). Each map tier drops exotic materials that the next tech tier needs.

The bridges we write or configure:

- **Material ladder:** one shared ore and alloy ladder across Create, Tinkers, AE2 and Oritech, unified with tags and recipe edits (KubeJS or a data pack).
- **Boss keys:** each boss drops a core item that unlocks a tech tier (for example, the Cataclysm boss core goes into the AE2 controller recipe).
- **Storage, early to late:** the worn backpack (what you carry), then Sophisticated Storage, then AE2. ME storage cells come from loot-dimension materials.
- **Magic:** Iron's Spells scaling reads Exile Core stats, so there's one stat system instead of two.
- **Rebuilt mods:** where an existing mod fights the spine, we fork it or rebuild it, as Ian allowed. The Neo Tinkers' port is the first candidate to fork if it lags behind what we need.

