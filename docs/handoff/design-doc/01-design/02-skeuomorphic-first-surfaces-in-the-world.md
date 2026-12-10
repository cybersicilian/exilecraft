[← Friendsgiving 2027 design bible (index)](../01-design.md)

### Skeuomorphic first: surfaces in the world

Ian's rule, revised 28 Nov 2026: skeuomorphism wherever possible. Menus are fine when there's a reason for them (see below), but an interface that can be a surface in the world should be one: a screen, dial, board, book or tray that is part of the thing you're using, drawn on it and used by looking and clicking. The reference is the Foundry-style machine panel: a lit screen set into the machine, showing its tanks, its reaction (2H₂O → 2H₂ + O₂), its power and its buttons. When you walk away, the screen keeps running for anyone who looks.

**One framework.** Exile Core provides surfaces: a panel drawn on a block face, or on an item held in first person, with hotspots you aim at and click. The server checks every action. Every machine, station, board and book is built from the same widgets (gauges, tanks, slots, buttons, dials and text) in the UI kit's style, so the Oritech fork, our stations and the reskinned third-party blocks all look like one mod. Panels are drawn at a fixed size in the world, so GUI scale only affects the HUD and the few screens that are left.

**The panel.** Every surface sits in a brass bezel, which is the one frame that marks something as an interface in any act. What fills the bezel changes with the act: slate or parchment early, dial glass in the mechanical acts, and smoked, lit glass from the electric acts on. Inside it, a panel shows a live process diagram, quantities in SI units (see Units), and its chemistry written out. You click in place. The art thread's batch 06 draws these.

**The look follows the act:**

| Act | How a surface looks |
| --- | --- |
| 0 to 2 | Chalk on slate, parchment pinned to boards, carved tallies, brass pointers |
| 3 to 5 | Mechanical: dials, gauges, split-flap counters, sight glasses on tanks |
| 6 to 7 | Electric: lit amber screens like the reference, with scan lines and labelled panes |
| 8 to 9 | Space tier: CelesTech's machine monitors, a screen on the machine's front or a hologram above it running an OS with apps; camera optics; the Neural Visor's HUD; the Holotablet in hand. Oritech's Act 8 machines and ours use the same style (#705) |
| Reaches and Dark Realm | Each Reach has its own; the Dark Realm's surfaces flicker and invert |

**Every system, in the world:**

| System | Before | In the world |
| --- | --- | --- |
| Crafting grids | A grid screen | The grid is inlaid on the station's work surface. You place items on cells with a click, then strike with the station's tool. Owned cells are fitted tiles, and buying one means fitting a tile with a mallet |
| What you can make (the Terraria-style list) | A recipe menu | A rack of recipe cards beside the station. Cards you can afford light up. Look at one and its ghost fills the grid; click it to pull the items from nearby storage. The same cards drive automation |
| Machines (Oritech, Exile Core, CelesTech) | Machine screens | A screen on the machine, like the reference; from Act 8 in CelesTech's monitor style, which CelesTech's own machines already use |
| Create | Already in the world | Unchanged; goggles stay a HUD overlay |
| Smelting, the smeltery, the forge | Furnace screens | Click items in and out like a campfire; progress shows as glow, gauges and a sight glass |
| Trading and markets | The villager screen | Shop counters: goods on shelves with price tags. Take what you want and pay coins into the till. Town folk talk in speech bubbles with answers you can click |
| Town management | Menus | A notice board with pinned jobs, deeds and requests |
| Stockpiles | Already in the world | A tally board at each stockpile shows its counts |
| Chests (non-placeables) | The chest screen | The lid opens and the contents fan out on a tray above it; click to take, and sneak-click to put everything in |
| Accessories and implants | Curios slots | Worn items show on your body and are equipped by using them. A mirror block shows your slots to take things off |
| The Ledger, skill book and bestiary | Book screens | Books held open in first person: turn pages with the scroll wheel, and point at an entry to open it. A lectern shows any of them to the room |
| The map | Already an item | A paper map held in both hands, drawn more finely as Exploration rises |
| The Chemist's Chart | ChemLib's screen | A wall chart that fills in as you isolate elements; look at a square for its card |
| Factory planner | A planning screen | A drafting table with blueprint sheets |
| Enchanting and modifiers (Apotheosis, Tinkers) | Large screens | Items laid on the Arcana bench's focus, with Resonium poured in; parts assembled on the anvil and struck |
| AE2 terminals | Large screens | A big wall screen in the electric style, with a scrolling grid |

**When a menu is the right call** (Ian, 2026-11-28: "menus are ok for a reason. But I would favor skeuomorphism where possible"). A menu is fine when a surface would be slower, cramped or hard to read. Today that means the player's own inventory (drawn as the pack frame); typing (signs, names, search boxes); EMI as the out-of-character recipe reference; the deeper AE2, Tinkers and Apotheosis screens; and Chipped's workbenches, where you pick a block's decorative variant (Chipped is the basis for decorative variants). This is a judgement, not a closed list: a new menu needs a reason, and wherever an in-world surface can do the job well, the surface gets built. Every menu is restyled in the parchment-and-brass UI kit at GUI scale 3.

Game settings, the pause screen and server lists are outside the world and stay menus.

## Progression map

The pack is played in eleven acts, 0 to 10. Each act ends with a boss, and each boss drops a core that the next act's tech needs. Act 8, the Ender Dragon, starts Hardmode (the Second Starfall). Act 10, the final act, is the four Reaches, pillar-style dimensions as large as the Nether or the End, played in any order. Each Reach ends in a boss that drops a key. The Stellar Cannon fires the four keys to open the Dark Realm, still Act 10, where the Hollow Star is fought.

&#91;embedded content: progression map · 11 acts, 4 Reaches, 1 finale\]

What each act gives you. Level bands are Exile Core monster levels (and the item level of their drops). No coin belongs to an act: money is one amount, and the coins it is paid in fall out of how much it is (Ian, 2026-12-01).

| Act | Gate | Tech that opens | World that opens | Materials | Level band |
| --- | --- | --- | --- | --- | --- |
| 0 Landfall | none | Hand tools from the Tinkers part builder, Eco logging, campfire cooking, Create andesite | Overworld surface | Stone, flint, wood, copper | 1–5 |
| 1 The Tolling Ring | Cracked Tuning Fork, at night | Create brass tier, the smeltery's first casts | Starfall craters | Iron, zinc, tin, Starglass | 5–12 |
| 2 Splinter Matriarch | Three Discord Hearts broken | The Harmonizer (purifier), Shardglass parts | The Dissonance, purified | Shardglass, lead | 12–20 |
| 3 Mossback Engine | The shrine's heart repaired with Create parts | First electricity (Crafts and Additions), first multiblocks, Ars Nouveau and Botania | Verdigris Wilds shrines | Verdigris, bronze | 20–28 |
| 4 Foundry Keeper | The bound Archivist, in the Sunken Foundry | Tinkers foundry and alloying, the forging step's quench | The Descent, down to the Undergarden and through it to the Nether | Nether metals | 28–36 |
| 5 Overworld bosses | Their own structures | Mid-tier Tinkers materials from their cores, Neo Vitae | The reworked Nether | Cobalt, Nether alloys | 36–45 |
| 6 The Warden | A Sculk Tuning Bell, in an Ancient City | Echo resonators: Apotheosis enchanting tiers, the eldritch school | The deep Deep Dark, and past the Warden the Otherside (Deeper and Darker: its portal in the Ancient City opens with the Heart of the Deep, the Warden's drop) | Echo-bearing ores | 45–55 |
| 7 The Wither | The Nether fortress altar | AE2, Oritech power, the first infinite sources | Nether fortresses, wide open | Nether Star alloys | 55–65 |
| 8 The Ender Dragon | The End | Hardmode recipes, CelesTech rockets | The outer End | End and asteroid ores | 65–75 |
| 9 Second wave | Woken by the Second Starfall | The CelesTech space tier, the Stellar Cannon's frame | Orbit and the Moon | Space metals | 75–85 |
| 10 The final act: the four Reaches, then the Dark Realm | Each Reach's own tech gate (below); then the four keys, fired from the Stellar Cannon | Each key's tech: motion, heat, current, light; past the Dark Realm none, this is the end | The Gearward, the Kiln, the Stormwire, the Prism; then the Dark Realm | Tensium, Pyrrhium, Fulgurium, Prismium (one per Reach), then Nullium | 85–100 |

**The four Reaches.** Each is gated by the tech it's named for, so you need your whole factory to reach all four: the Gearward needs a Create kinetic gate, the Kiln a Tinkers foundry gate, the Stormwire an FE gate (AE2 or Mekanism power), and the Prism a CelesTech optics gate. The Terraria-track thread designs the Reaches themselves; their ores get rows in the ore data pack.

**Where infinite starts.** Nothing is infinite before Act 7. Ores deplete, fluids are finite and farms take real work. The first infinite sources arrive with the Wither's Nether Star (see "What the pack removes"), and the strongest ones (Create: Ore Excavation's endless veins, AE2 matter condensing) wait for Hardmode. This keeps the early world's limits meaningful while the late game becomes about scale.

**Skills are not capped by act.** Skills level from 1 to 99 at their own pace. Perks at a skill level also need that act's materials, so a level-60 Smith still can't forge Nether alloys before Act 4.

### Combat skills, the bestiary and the map

As in Abiotic Factor, each kind of weapon has its own skill, so how you fight is something you train, not only something you equip. These join the skills table in the plan.

| Skill | Trained by | What its levels give |
| --- | --- | --- |
| Blades | Swords, daggers, axes in combat | Attack speed, crit chance, parries |
| Blunt | Hammers and maces, including the fall-scaled smash | Stagger, armor break, smash radius |
| Polearms | Spears and the thrown spear | Reach, throw range, loyalty return speed |
| Archery | Bows and crossbows | Draw speed, accuracy, multishot |
| Defense | Taking hits in armor and blocking | Block strength, armor efficiency, knockback resistance |

Gear asks for skill: a weapon above your skill level for its class works but swings slower and misses its special effects, so a new Tinkers part is also a reason to train. Spells train Arcana, and flasks and draughts train Alchemy (Skills and perks and Alchemy tabs). Every combat skill feeds the character level like the rest.

**The bestiary.** A physical book you carry, the Artificer's Bestiary. Its pages fill as you kill and study creatures (a sketching kit from Act 1 lets you study without killing). Each entry reveals more in stages: first the name and a sketch, then habitat and level, then drops, then weaknesses and resistances, then a lore line. How fast entries fill rises with your Exploration level. Every mob from every mod, and every boss from the Terraria-track thread, gets an entry; its data lives in one JSON file per mob, so new mobs only need an entry to join.

**The map.** Also physical: a map you draw by walking, with survey tools you build. Exploration level and tools decide how much it shows:

| Exploration | Tool | The map shows |
| --- | --- | --- |
| 1 | Charcoal and paper | Coastlines, rivers, your path |
| 15 | A brass compass and survey chain (Act 1) | Terrain shading, biomes |
| 30 | A sextant (Act 3) | Structures and dungeons you've seen, with a level badge |
| 50 | A Resonance theodolite (Act 6) | Ore regions in surveyed land, area monster levels |
| 70 | A star chart (Act 8) | The Starfall craters, the Reaches' entrances once found |

Maps are items you can copy and trade. Town Scribes copy them for coin, and the Ledger's map screen shows kept chunks and upkeep due, from the villages thread's Outpost Deeds.

### Body, movement and implants

**Movement: an Agility skill.** Parkour is trained like any other skill, as RuneScape's Agility is. The lead candidate is [Parkour Movement](https://www.curseforge.com/minecraft/mc-mods/parkour-wall-jump-roll-and-more) (NeoForge 1.21.1, no dependencies): dash, wall runs, wall jumps, wall grabs, ledge climbs, rolls and slides, paced by a stamina bar and a skill tree you earn by moving well. It's All Rights Reserved, so we fork it privately and swap its own points and tree for Exile Core's Agility skill: moves unlock at Agility levels and its stamina joins Exile Core's stats. The fallback is [Simple Parkour](https://www.curseforge.com/minecraft/mc-mods/simple-parkour) (GPL-3, every move configurable). Agility starts at Act 0 with rolls and ledge climbs; wall runs come around level 20, and chained wall jumps and air dashes in the 40s. Gear and injuries change it: heavy armor costs stamina, and a hurt leg cuts it.

**The body: limbs that matter.** Health is split by body part: head, torso, two arms, two legs. The lead candidate is [First Aid New](https://www.curseforge.com/minecraft/mc-mods/first-aid-new) (NeoForge 1.21.1), which tracks damage per limb, gives limb-specific penalties, paces medicine and has a public API for our own treatments. What each part does:

| Part | When it's hurt | Treated with |
| --- | --- | --- |
| Head | Blurred vision, slower map and bestiary study | Bandages, flasks, rest |
| Torso | Less stamina, slower natural healing; fatal at zero | Bandages, flasks, a bed in a good home |
| Arms | Weaker swings, slower mining and crafting; a broken arm drops the off-hand | Splints, bandages |
| Legs | Slower movement, no parkour moves; a broken leg can't sprint | Splints, then rest |

Armor protects only the part it covers, so each Tinkers armor piece matters. Flasks become the main field medicine, and the better treatments come from Arcana and Cooking. The Mender (town folk) treats what you can't, for coin.

**Sickness.** Exile Core adds a few sicknesses, each tied to a system the pack already has: food poisoning from raw or spoiled food (meals), lung sickness from long stays in polluted air (pollution), infection from wounds left untreated (the body), and Resonance sickness from working Arcana machines without shielding. Each has a cure from a different system, so the pack's pieces keep leaning on each other.

Resonance sickness also brings hallucinations, for everyone who has it (#2421). The sicker you are, the more often they come; only you hear or see them, and they are never text. You hear footsteps walking up behind you, a mob's call, a door opening, a whisper at your ear. Once the sickness has set in, a still figure sometimes stands at the edge of sight, facing you, and is gone in a wisp of smoke when you look straight at it, walk up to it, or after a few seconds. Faint whispers start before it sets in, once exposure passes half. Warding's Soothe calms them: an ally with the perk who heals you (a healing spell, a bandage or a splint) stops them for five minutes and eases the sickness a little (`body/ResonanceVisions.java`, `skills/SoothePerks.java`).

**Implants.** CelesTech's implant system stays, in our fork, and Oritech's augments join it, so there's one implant system, not two. Implants sit in body parts: optics in the head, a core in the torso, servos in the arms and legs. Each part holds one implant at first; an implant frame at Act 9 adds a second slot per part (and opens Curios slots, as the plan says). Implants write Exile Core stats and can carry talent-like effects. A hurt limb weakens its implant until it heals, which ties implants to the body system.

**Where they sit on the map:** Agility and the body from Act 0, the sketching kit and splints at Act 1, first implants at Act 7 (Oritech's Augment Station), CelesTech implants at Act 8, and implant frames at Act 9.

### Calories and cuisine

The hunger bar goes, and an Eco-style calorie system replaces it, built from Ian's MCEco work (its nutrition, hunger and learning designs, adapted from Eco's food values).

**Calories are your work budget.** You carry a reserve of up to 3,000 calories, as in Eco. Work spends it: mining, chopping, building, sprinting and parkour, and the time a station spends on your craft (MCEco's calorie-funded crafting). Low calories slow you down. At zero you can't gain skill XP or craft, and starving hurts the torso. Eating refills the reserve.

**Your stomach decides the meals multiplier.** The stomach remembers your recent meals, weighted by calories. Each food has calories and four nutrients: carbs, protein, fat and vitamins. Three things set the meals half of the XP multiplier:

- **Density.** Nutrients per calorie. Cooked, rich dishes beat raw food.
- **Balance.** How evenly the four nutrients are spread, measured like MCEco's calorie-weighted balance, worth up to 1.5× as in Eco.
- **Variety and taste.** Distinct dishes in your recent meals add a bonus, and eating the same thing again counts for less. Each player has a few favourite and disliked foods, and an occasional craving that pays a bonus when you eat it.

Together these give the 0.5× to 2.0× meals range in the content spec.

**Cuisine climbs with the acts.** Each act brings better ingredients and kitchens, so diet quality is something you build, like a home. Food comes in four tiers (raw, campfire, cooked, complex), and the kitchen is a set of appliances you build in the world around a Cook's Table; the Flora, fauna and food tab has the detail and wins on food:

| Act | Kitchen | Typical dishes |
| --- | --- | --- |
| 0 | Campfire, drying rack | Roasted meat and fish, foraged berries, flatbread |
| 1 | Stove, oven, cutting board (Farmer's Delight) | Stews, bread, pies, simple soups |
| 3 | Create kitchen: mixers, presses, belts (Garnished, Confectionery and the other food addons) | Sauces, preserves, pastries, factory bread |
| 5 | Spice rack and smokehouse; Nether ingredients | Spiced and smoked dishes, hot peppers, fungus broths |
| 7 | Resonance cookery (Arcana and Cooking together) | Dishes with lasting buffs, flask ingredients |
| 9 | Space-tier rations and greenhouses | Compact, dense rations for the Reaches |

**Cooking is a skill.** Cooking levels unlock recipes, raise a dish's quality (more nutrients from the same ingredients), cut waste and cooking time, and grant perks like longer-lasting meals. Every dish trains Cooking, multiplied by meals × home like everything else.

**Food spoils, and still stacks.** Fresh food loses quality over days, as in Eco. A food stack carries one number, its batch day, rather than a timer on each item:

- **Batches stack.** Food made or harvested on the same day stacks as usual.
- **Merging never fails.** Stacking two batches keeps the older batch day. A merge costs a little freshness, never a slot.
- **Stages, not timers.** The tooltip shows a stage: Fresh, Good, Stale, Spoiling or Rotten. A meal gives 100%, 85%, 60% or 30% of its nutrients at the first four stages. Spoiling food can also cause food poisoning (see sickness).
- **Rotten food changes item.** It becomes rot, which compost turns back into nitrogen for the soil. Rot that is thrown away becomes garbage.

Where food is kept sets how fast it ages:

| Where | Ages at | When |
| --- | --- | --- |
| A hot room or a hot biome | 150% | Always |
| A warm room | 100% | Always |
| A root cellar (a room the scanner finds underground) | 50% | Act 0 |
| An ice box | 25% | Act 1 |
| A cold room, cooled by Create and rated in kW | 10% | Act 3 |
| A sealed can | 0% | Act 4, from tin plate |

Storage moves a stack's batch day later in whole days when the stack leaves. Stacks that went in together therefore come out together. Preserving makes food last longer: salting (NaCl) makes it last 3 times as long, smoking or drying 4 times, and pickling (vinegar from fermentation) 6 times. Canning stops spoilage until the can is opened. Grain, salt and canned goods never spoil, so they are what you carry on expeditions.

**It ties into everything else.**

- **Farming and flora:** every crop, animal, fish and wild plant gives ingredients with their own nutrients, so a varied diet needs a varied farm and the wilds.
- **Body:** some dishes heal limbs over time or cure a sickness; heavy meals slow parkour for a minute.
- **Economy:** Cook town folk and taverns sell meals, and a town with a good tavern keeps its people happier. Prices come from the villages thread.
- **Crafting:** kitchens are stations, and the larger ones are multiblocks like any other.

Exile Core owns calories, the stomach, spoilage and the multiplier; the mods supply dishes and kitchens, and one JSON table gives every food its calories, nutrients and spoil time.

## Content design spec

The numbers every mod, config and data pack follows. Exile Core reads most of them from one config file, so they are tuned in one place. These are first drafts to tune in playtests, not final balance.

**Levels.** Monsters, items and areas share one level from 1 to 100, and each act owns a band (the progression map's Level band column). A monster's level comes from where it spawns: its act's biome or dimension, its depth, and map tier. Drops take the level of what dropped them. Crafted gear takes the top of the band of its best material, so a material sets how far a weapon can go.

**Scaling.** Monster health and damage are the vanilla base times 1.045^(level − 1): about 7× at level 45, and about 78× at level 100. On-band gear scales by the same curve, so a player in the right act with gear from that act stays even with the monsters, and a player who skips ahead falls behind fast.

**Materials and mining.** Each act's materials are one Tinkers tier and one mining tier. A tool mines its own tier and below, so the act order holds without extra gating. Every Tinkers material gets a row in one table, on the Materials tab: its act, its tier, its trait, and the forging profile it takes.

**Rarity.** Apotheosis rolls rarity on gear, accessories and gems. Each rarity starts at a level: common at 1, uncommon at 5, rare at 20, epic at 36, mythic at 55 and ancient at 75. Higher rarity means more affixes, as Apotheosis already does.

**Bosses.** A boss's health is set so that four players with on-band gear win in the target time. More players means more health: ×(1 + 0.75 × (players − 1)), so a solo player can still win.

| Bosses | Target fight | Phases |
| --- | --- | --- |
| Acts 1 to 4 | 2 to 3 minutes | 1 to 2 |
| Acts 5 to 9, including the Warden, Wither and Dragon | 3 to 5 minutes | 2 |
| The four Reach bosses | 5 to 8 minutes | 3 |
| The Hollow Star | 12 to 15 minutes | 3 or more |

**Character level and perks.** Your character level (1 to 100) rises from every skill, as in Skyrim: each skill level-up gives character XP equal to the new skill level (Ian, 28 Nov 2026). Each character level gives one perk point for any skill's constellation and one attribute pick (Vitality, Stamina or Focus), as in Skyrim; every tenth level also gives a feat, a verb that belongs to no one skill. Skill levels also give flat bonuses to their own work. The Skills and perks tab has the detail and wins on skills.

**Skill XP.** Skills use the RuneScape curve: level 99 takes 13,034,431 XP, and level 92 is about halfway there. Every action's base XP is multiplied by meals × home. Meals range from 0.5 (one food, raw, over and over) to 2.0 (a varied, cooked, balanced diet), and home ranges from 1.0 (no valid room) to 3.0 (a large, varied, well-lit home with top-tier furniture). The whole multiplier runs from 0.5× to 6×. Base XP is set so a focused player at about 3× reaches level 60 in a main skill around Act 6 and level 99 near the finale.

**Coins.** Four coins, as in Terraria: 100 copper is 1 silver, 100 silver is 1 gold, 100 gold is 1 platinum. The progression map gives each act's top coin. The villages thread sets prices, sources and sinks; this spec only fixes that an act's goods are priced in its own coin, so prices rise with the ladder rather than inflating.

**Depletion.** Ore veins, fluid sources, soil fertility and wild populations are all finite before Act 7. See the next section for what replaces infinite sources and when they return.

