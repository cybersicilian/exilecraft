> **Superseded in part (Ian, 2026-11-29):** the pack now has 30 skills, ten per area. Blades, Blunt and Polearms became Warrior, Defense became Sentinel, and eleven skills were added. See [docs/progression/skills-30.md](../../progression/skills-30.md). The perk trees below are rewritten in #547. Until then, read this tab through that file. Since skills are hidden until found, the areas need not be equal and constellations need not be three branches of five; more skills are welcome, niche ones included ([DESIGN-CALLS.md § skills: asymmetry is fine](../../progression/DESIGN-CALLS.md#skills-asymmetry-is-fine-more-is-better-ian-2026-11-29)).

This tab maps every skill: what trains it, what its levels unlock, and its perk tree (Ian, 28 Nov 2026). It is the source for skill names, XP sources, level bonuses and unlocks, character level, feats, perk constellations and backgrounds. The XP curve and the meals × home multiplier stay in the Design tab's content spec, and this tab follows them. Exile Core owns all of it, in `libs/exile-rules` (rules and tests) and one skills JSON table.

**Third draft (28 Nov 2026).** Skyrim-like in scale, with one global character level fed by every skill, and each skill's raw level giving flat bonuses to its own work. Since the second draft:

- **Magic joined Fight.** Channeling (staves, wands and tomes) and Summoning (constructs and sentries) are combat skills, and Tailoring joined Make, so the areas stay equal at seven each: 21 skills. The Magic tab holds the items.
- **Verbs, not numbers.** Every perk is now something new you can do, and the root node is free. Feats join the Skyrim-style attribute picks, which stay at every level (Ian: "Skyrim did it pretty well"), and dishes carry table effects instead of skill boosts. The flat bonuses from skill level, which Ian asked for, are the one place numbers grow (the Design tab's "Verbs, not numbers" rule).

Node names are placeholders to tune in playtests.

## The map

&#91;embedded content: skill map · three areas of seven skills, character level, perks and feats\]

## Three axes, no overlap

Three systems decide what you can do. Each answers one question, and none re-gates another:

- **Research: do you know it?** The Ledger's one tech tree, filled by studying and tearing down items, unlocks recipes. It never asks for a skill level.
- **Skill level: how well and how big?** Levels set the grid rings at the skill's stations, and ranges such as Ultimine, vein sense and the survey map. They also set the base quality and the flat bonus. A skill level never unlocks a recipe by itself, with one exception: a `recipe_skills` file can hold a recipe back until a level (Tide's `tide:obsidian_from_fragments` waits for Fishing 46).
- **Perks: how do you specialise?** Each skill has a perk constellation. Perk points come from your character level, so you choose which skills to specialise in.

The act sits underneath all three: it decides which materials exist for you. A level-60 Smith still can't forge Nether alloys before Act 4.

This changes two lines elsewhere in the document:

- Cooking's recipes now come from research, as every other recipe does. Cooking's levels set the kitchen's rings and the quality of what you cook.
- Player level is no longer earned from combat alone. Every skill feeds one character level, as in Skyrim, and the separate talent tree is gone.

## How XP is earned

- **Three areas of seven.** As in Skyrim, each area has the same weight.
  - Settle: Mining, Logging, Farming, Fishing, Exploration, Trade, Agility.
  - Make: Smithing, Engineering, Arcana, Alchemy, Cooking, Construction, Tailoring.
  - Fight: Blades, Blunt, Polearms, Archery, Channeling, Summoning, Defense.
- **Every action trains one core skill, and may train distinct others too** (Ian, 2026-11-29: "actions can train multiple skills simultaneously, as long as those two skills are distinct themselves"; [niche skills](../../progression/skills-niche.md)). A fall trains Falling as well as Agility's roll; the core skills below keep one owner each. Cooking a dish trains Cooking, even at a Create mixer. Brewing a flask or draught trains Alchemy. Felling a tree trains Logging, and turning its planks into furniture trains Construction. Casting a spell trains Channeling; inscribing the page it came from trains Arcana.
- **Machines that run on their own train nothing.** The first time a machine you built runs a recipe, you get Engineering XP for it once. A factory pays you in output, not in XP. Constructs fighting for you train Summoning only while you command them.
- **Firsts pay five times, once.** That covers the first time you make an item, cook a dish, fill a bestiary stage or catch a species. Variety pays, as it does in meals.
- **Combat XP follows the level gap.** Monsters below your weapon skill's level give less and less, and monsters above it give more, so grinding easy mobs stops paying.
- **The multiplier applies to all of it:** meals (0.5 to 2.0) times home (1.0 to 3.0).

**Nothing boosts a skill level.** Food and brews give you verbs instead:

- **Dishes carry table effects** for work: Steady Hands (no wobble in the forging game), Green Thumb (replant as you harvest), Taut Line (a fishing line that never snaps), Warm Belly (no chill from weather), Sure Foot (no slipping on ice or mud), Keen Nose (smell forage and truffles nearby). A cooked dish can carry one at Cooking 60; complex dishes always do.
- **Flasks carry combat effects**, such as Fury (your attacks can't be interrupted). The Alchemy tab lists them.

Implants and augments write stats, never skill levels.

## Character level, perks, attributes and feats

**One character level, fed by every skill.** As in Skyrim, each time any skill gains a level, you gain character XP equal to the skill's new level. Going from character level L to L+1 takes 12.5 × L + 62.5 character XP, Skyrim's own rule. Raising your best skills is the fastest way up, and every skill counts, whether you mine, cook or fight. Character level runs from 1 to 999 (Ian, 1 Dec 2026). It is also the level the Craft to Exile core reads: monster bands, map tiers and drop levels stay keyed to the acts, as the content spec says.

**Discovery first (Ian, 2026-11-29).** Players never see the skill list or the perk trees. A skill is written into the Ledger the first time it gains XP (a background's head start counts), with its level, its bonuses now and the unlocks already reached; its page shows every perk of its branches, a row per branch: the ones you kept or glimpsed by their icons, the rest as silhouettes over the skill level they need, their names hidden until dealt (Ian, 2026-12-04: "Locked perks should be silhouetted and show what level"). Everything below is the hidden rulebook, not a screen.

**Each character level deals a draft** (`libs/exile-rules` `Draft`, the Ledger's Growth page, `/exile draft`): up to three perks or feats you are eligible for (always three when three are eligible; knacks fill empty slots), and you keep one. **Levels raise no stat** (Ian, 2026-12-09: "health increases, stamina increases, and mana increases not done through level ups, but through items, static improvements, etc. (like life crystals or armor bonuses)"). The three pools grow from things (`exile_core` `vitals/Vitals`): **crystals** (`vitals/PoolCrystal`, at most 20 of each taken in per character): Life Crystals (+1 health to every limb) from underground dungeon chests, Stamina Crystals (+10 stamina) from far ruin and fort chests, Mana Crystals (+10 mana and 5 Resonance capacity) from fallen stars (one in 20); each kind also grows from a shard its own way (Life fed by deaths deep below, Stamina in high wind or a carried shard charged by spending stamina, Mana under clear night skies fed fallen stars; `vitals/Crystals`), and a crystal set down as a block gives a small aura of its pool; Paraglider's Heart Containers and Stamina Vessels from Goddess Statues count the same; **modifiers**: a crystal set into Tinkers armour instead (Lifebound, Tireless, Starlit, up to 3 levels a piece); and **gear and implants** through the attributes `exile_core:limb_health`, `exile_core:max_stamina` and Iron's max mana (Apotheosis affixes Vital, Enduring, Attuned in `data/exile_tinkers/affixes/pool/`). Vessel raises tell less as they stack (`Attribute.worth`). A save from before 2026-12-09 loses its level raises and gets back as fresh perk offers the levels that gave only stats (`Progress.dropLevelRaises`). Perks, feats and knacks together must outnumber level 999 so a player can always take one (`tools/skills/check_pool.py` still asks for twice that, #2232). Perk and feat cards are drawn by weight: one nobody in the world has kept yet weighs 4×, one you were never dealt 2×, both 8×, so the draft leans toward what is still undiscovered. An offer stays on the table until chosen, and several levels' offers queue.

**Feats are dealt from level 2.** A feat is a verb that belongs to no one skill. The first feat opens at character level 2 and one more every ten levels after (10, 20, 30...); a feat can turn up in a draft while you hold fewer than that (Ian, 2026-12-04: "more level up options as well at lower levels too until players can start choosing perks").

**Knacks fill the early offers.** Before a skill reaches its first perks (level 5 since 2026-12-04, 15 before), an offer had only the three stat boosts. Knacks are small feats (`exile/feats/knacks.json`, marked `"knack": true`; levers in `exile/characters/knacks.json`, code in `character/KnackVerbs`) that fill whichever of an offer's three perk-and-feat slots too few perks and feats leave empty, so they show up at early levels and in later dry spells, and a perk or feat is never pushed out by one. They don't use the feat allowance and are never creation boons. Knacks: Ember Soles (magma and hot ground never burn your feet), Soft Tread (crouch-walk nearly as fast as you walk), Pincushion (crouch to pull out the arrows stuck in you, and keep them), Steady Gaze (Endermen don't mind your stare), Gravewarden (your blows set the undead alight), Spider Kin (spiders never attack unless you strike first), Unwithering (withering never hurts you), and since #2220: Goat Kin (a goat's ram neither hurts nor throws you), Slime Kin (slimes and magma cubes leave you be unless struck), Polar Kin (polar bears likewise), Puffer-Proof (a pufferfish never stings or poisons you), Spit-Shy (llama spit never lands), Fang Dancer (evoker fangs never bite), Clear-Sighted (the Darkness never dims your sight), Tireless (mining fatigue never takes hold) and Frostproof (powder snow's cold never hurts you): sixteen. Like feats, no knack repeats a perk.

The feats list (each also some background's boon):

| Feat | What you can do |
| --- | --- |
| Second Wind | Get up alone when downed, once a day |
| Night Eyes | See by moonlight as well as at dusk |
| Iron Stomach | Eat raw meat and turned food without sickness |
| Diver | Clear sight underwater |
| Ambidextrous | Use any tool in your off hand |
| Quick Hands | Swap hotbar rows in a fight without a pause |
| Light Sleeper | Wake when a hostile comes near your bed |
| Polyglot | Read Reach scripts and old lore stones |
| Weatherwise | Feel a storm coming a day ahead |
| Sure-Footed | No slipping on ice, mud or wet stone |
| Thick Skin | Brush through thorns, cactus and nettles |
| Unshaken | No hallucinations from Resonance sickness |
| Overreach | Sprint past empty stamina, at the cost of limb strain |
| Packrat | One more belt pouch |
| Wayfinder | Always feel the direction of your bed |
| Good Company | Townsfolk travelling with you fight beside you |
| Rally | A shout that stops your group's bleeding, once a fight |
| Resonant Body | Carry a charged Resonium crystal as a second mana pool |
| Barehanded | Unarmed blows stagger |
| Hardy Traveller | Rest in a tent as well as in a bed |

**Health, stamina and mana grow two ways.** The attribute picks raise them a little every level, so where you put them shapes your build, as in Skyrim. Gear traits (Tinkers armour and traveller's gear) and CelesTech implants raise them further. The stat boosts are one of the three places numbers grow, with the flat bonuses and act scaling (the Design tab's rule 4).

**The numbers.** With every skill at 99 you would pass level 100, so the cap is reached first. That gives about 100 drafts, two cards each, shared between stat boosts and 315 branch nodes across 21 skills, so a character holds well under a third of the perks, as in Skyrim. Every character is a real specialist, and a group of four covers each other.

**Legendary skills.** At 99, you can make a skill Legendary, as in Skyrim. It drops back to 15, gives its perks back as drafts (one per two perks, rounded up), and keeps a gold star in the Ledger. It levels again from there, so it feeds character XP again and leaves room to try another build.

**Resets.** A town Scribe resets one constellation for a fee in coin. Attributes and feats are permanent.

### Flat bonuses from skill level

Separate from perks, every skill's raw level gives a flat bonus to its own work, as Ian asked. Everyone at the same level gets the same bonus. These grow a little each level and reach the figures below at 99. They are the only numbers a skill raises:

> **Superseded, 3 Dec 2026:** the bonuses were reworked; their rules, figures by importance rank and every row are in
> [docs/progression/passives.md](../../progression/passives.md), and `tools/skills/passives.json` is the source. The
> table below is the second draft's, kept for its history.

| Skill | Bonus at 99 (grows evenly from level 1) |
| --- | --- |
| Mining | +50% digging speed; +20% ore from hand mining |
| Logging | +50% felling and bucking speed; +20% logs |
| Farming | +25% crop and animal yield; +20% breeding success |
| Fishing | +30 fishing power; 30% faster bites |
| Exploration | +50% bestiary fill speed; 50% chance a chest you open first holds one more of a find |
| Trade | 20% better prices; relationships with townsfolk rise 50% faster |
| Agility | +20% movement speed; 30% less stamina per move |
| Smithing | +2 quality grades on forged parts; +25% forge heat retention |
| Engineering | +20% speed on factory machines you build or open; 30% chance an engineering-station craft hands back a part |
| Arcana | +30% Resonance Coil output; 30% chance of one more shard from a crystal cluster |
| Alchemy | +40% brew strength and duration; nodes catch the marker from 50% farther |
| Cooking | +2 quality grades on dishes; 30% less waste |
| Construction | +20% furniture value; 30% less material per piece |
| Tailoring | 50% chance a loom pattern leaves its dye; 30% less thread and hide |
| Blades, Blunt, Polearms | +50% damage with the class; +20% attack speed |
| Archery | +50% bow damage; +30% draw speed |
| Channeling | +50% spell damage; +30% cast speed |
| Summoning | +50% construct damage; constructs hold together 30% longer |
| Defense | +30% armour efficiency; +30% block strength |

The fixed unlocks in the next section are on top of these: ranges, tools, moves, reveals and grid rings at named levels.

### How a perk constellation works

Each skill has one hidden constellation: a root (the skill itself, never dealt) and three branches of five. It decides only what a draft may deal.

- **Branch nodes** can be dealt once the node before them is kept and the skill reaches the node's level. A branch holds seven perks at skill levels 5, 10, 15, 25, 40, 65 and 90 (Ian, 2026-12-04: "reshuffle and organize perks so there are perks at 5, 10, 15, 25, 40, 75, 90", then "65, not 75"). Branches not yet given their two new perks keep five, at 5, 25, 40, 65 and 90. `tools/skills/ladder.py` sets every level by a node's place; new perks and any reordering live in `tools/skills/ladder_perks.json`, highest-importance skills first ([#2223](https://github.com/cybersicilian/exilecraft/issues/2223)). A branch's first node needs only the level. A background's or origin's head-start skills start at 5, so their first perks can be dealt from the first level-up.
- **Capstones** sit at the end of each branch at skill 90. You can hold all three if the draft deals them, but picks are scarce, so few do.
- **Icons.** Every skill, perk, boon, level unlock and passive bonus has a 16x16 icon of its own (#740), at `textures/gui/sprites/` `ledger/skill/<skill>`, `perk/<skill>/<node>`, `perk/<boon>`, `unlock/<skill>/<level>` and `bonus/<skill>/<stat>`. `tools/skills/skill_icons.py` draws them all; give a new one a line in `tools/skills/icons/tables/` and run it (`--check` fails on one missing, shared or stale).
- **What perks do.** Every perk is a new verb: something you can now do, build, see or choose. A perk is never only a bigger number. It never unlocks a recipe (research does that) or a grid ring (skill level does that).

## Every skill: what its levels unlock

Skills level from 1 to 99 on the RuneScape curve.

- **Tier levels** are 20, 45 and 70. Each opens the next grid ring (4, 5 and 6) at that skill's stations, as the crafting grid section says. In combat skills they teach a new move instead.
- **Every level** gives the flat bonus above, and character XP.
- **The fixed unlocks** below are the same for every player at that level.

### Settle

Gathering, exploring, trading and moving: life on the frontier.

| Skill | Trained by | Stations it rings | Fixed unlocks by level |
| --- | --- | --- | --- |
| Mining | Breaking ore and stone by hand, by tier; prospecting | None | 1 stone and copper, by tool tier. 10 Ultimine 3 blocks. 20 vein sense: ore glints within 4 blocks. 30 Ultimine 8. 45 the prospector's pick reads a vein's size; Ultimine 16. 60 Ultimine 24. 70 break a gem out of its matrix whole, as a raw gem; Ultimine 32. 85 Ultimine 48. 99 Ultimine 64, and ore never shatters |
| Logging | Felling, bucking and clearing stumps by hand; tapping rubber trees | None | 1 small trees. 20 clean cuts: bucked logs come out debarked, ready as beams. 45 large 2x2 trees, and you choose where a tree falls. 70 stumps clear in one pull. 99 a felled tree always drops saplings |
| Farming | Planting in a crop's climate range, harvesting, breeding crops, bees, trees and livestock, foraging | None (the gene lab, Act 7, has no grid) | 1 crops and foraging. 10 read soil nitrogen, phosphorus and potassium at a glance; grafting and orchards. 20 breeding pens and skeps. 30 the Breeder's Loupe shows carried alleles. 60 the Loupe shows true-breeding lines. 99 seed saving keeps a line's genes exactly |
| Fishing | Catches, crates, the Netmender's quest fish | None | 1 river and lake fish. 15 bait from Create mixers. 30 sea and deep-water fish. 45 read a fish's size on the line, and let small ones go to keep the stock up. 60 lava fishing in the Nether, with that act's line. 75 night and storm species. 99 each biome's legendary fish |
| Exploration | Surveying land, bestiary stages, clearing maps, dungeons and bosses | Survey desk | 1 charcoal and paper map. 15 compass and survey chain. 20 ring 4. 30 sextant: structures and dungeons. 45 ring 5; higher map device tiers. 50 Resonance theodolite: ore regions and monster levels. 70 ring 6; the star chart. 99 bestiary entries fill in one kill |
| Trade | Buying and selling with townsfolk, finishing their requests, haggling at a counter | Market counter | 1 haggle once per deal. 20 ring 4; see each townsperson's mood toward you. 30 read a shop's stock days ahead. 45 ring 5; place standing orders with a merchant. 60 open a market stall that sells for you while you're away. 70 ring 6. 99 one shop in each town gives you its best price always |
| Agility | Moving well: rolls, climbs, wall runs, and rooftop courses in towns | None | 1 rolls and ledge climbs. 20 wall runs. 30 slides. 40 chained wall jumps. 45 air dash. 60 swing from ropes and chains. 99 a roll cancels all fall damage |

### Make

Everything you craft, cook, brew, build and sew.

| Skill | Trained by | Stations it rings | Fixed unlocks by level |
| --- | --- | --- | --- |
| Smithing | The forging step (heat, shape, quench, temper) and casting at the smeltery | Forge | 1 basic profiles. 20 ring 4. 30 folding. 45 ring 5; tempering steels. 60 read a flaw in a part and work it out. 70 ring 6. 99 a chance of a masterwork |
| Engineering | Building machines and multiblocks, a machine's first run of each recipe, wiring, driving machines | Workbench, engineering bench, grand assembly table | 1 Create andesite parts. 20 ring 4. 30 wiring logic gates. 45 ring 5; assembler patterns. 60 diagnose: a wrench in hand reads a machine's speed and stress, as goggles do. 70 ring 6. 99 one more upgrade slot on every machine you build |
| Arcana | Running Resonance machines, enchanting, inscribing spell pages, tuning focus crystals | Arcana bench, inscription table | 1 first Resonance machines. 20 ring 4. 30 Resonance shielding halves Resonance sickness. 45 ring 5; Apothic enchanting's higher tiers. 60 read an item's hidden enchantment affinities. 70 ring 6. 99 Resonance machines you build need no shielding |
| Alchemy | Steering a new brew on the cauldron map (full XP), repeating a recipe card by hand (a little), finishing brews | Alchemy bench | 1 the water map, its first ring clear of fog; one finishing slot. 10 the cauldron previews a ground ingredient's path. 20 ring 4; the second ring clears. 30 feel a node's pull as the marker nears it. 45 ring 5; the third ring clears; a second finishing slot. 60 the cauldron previews side drift; draught tolerance rises to 4. 70 ring 6; the whole inner map clears (each far region clears once you've used its reagent). 85 a third finishing slot. 99 a dead-centre landing makes a masterwork brew |
| Cooking | Cooking dishes at any kitchen, by hand or on Create | Kitchen stations | 1 campfire cooking. 10 taste a dish to learn what it lacks. 20 ring 4. 45 ring 5. 60 cooked dishes can carry a table effect. 70 ring 6. 99 a chance of a perfect dish (full nutrients, no waste) |
| Construction | Building and furnishing rooms (first placement of each piece), repairing breaches in buildings, carrying a block whole 8 blocks or more | Carpentry, masonry | 1 crude furniture; lift light blocks (an empty crate, barrel or pot) and carry them whole. 20 ring 4; lift a full chest or a skill station. 30 the room scanner shows each piece's value. 40 lift a machine. 45 ring 5. 70 ring 6. 99 sign a room you built: visitors see its name, its style and its maker |
| Tailoring | Spinning, weaving, tanning and sewing: cloth and leather for traveller's gear, bags, pouches, tents, sails, tome bindings and upholstery | Loom, tanning rack, sewing table | 1 rope, twine and sacking. 20 ring 4. 30 waterproofing: oiled cloth and waxed leather. 45 ring 5; Resonium thread. 60 tailor a piece to its wearer: it keeps its fit through repairs. 70 ring 6. 99 cloth you weave can carry a rune |

### Fight

Weapons, spells, constructs and armour. Combat skills teach a new move at 20, 45 and 70. Damage and speed rise only through the flat bonus.

| Skill | Trained by | Moves by level |
| --- | --- | --- |
| Blades | Swords, daggers, axes in combat | 20 lunge. 45 guard stance. 70 combo finisher |
| Blunt | Hammers and maces, including the fall-scaled smash | 20 overhead slam. 45 spin. 70 ground pound |
| Polearms | Spears and the thrown spear | 20 haft strike. 45 long thrust. 70 spear plant: swing around a planted spear |
| Archery | Bows and crossbows | 20 crouched shot. 45 rope arrows you can climb. 70 shoot while climbing or hanging |
| Channeling | Casting with staves, wands and tomes | 20 cast while sprinting. 45 charged casts with staves. 70 cancel a cast into a roll |
| Summoning | Commanding constructs and sentries in a fight | 1 one construct. 20 point to send your constructs. 45 a second construct. 70 a sentry beside your constructs. 99 a third construct |
| Defense | Taking hits in armour and blocking | 20 guard with any weapon. 45 shield-edge parry. 70 shield slide |

A weapon or focus above your level in its class works, but swings or casts slower and loses its special effects. Brews train Alchemy; inscribing pages trains Arcana.

## Perk trees

Each row is a branch of the skill's constellation, read left to right. The column headings are the skill level each node needs. Every node gives a new verb: something you can now do, build, see or choose. None of them is only a bigger number. The free root node isn't shown.

### Mining

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Prospector | Tap Test: knock on stone to hear ore or a cave behind it | Assayer: ore tooltips show grade | Dowsing: shows fluid pockets in surveyed land | Vein Map: veins you've surveyed appear on your map with their size | Heartstone: find a vein's heart, one block that drops a crystal of that ore, cut as a gem |
| Delver | Lamp Hook: a helmet lamp slot | Cave Sense: pings caves and air pockets within 16 blocks | Gas Nose: warns of firedamp and toxic pockets | Dust Mask: work in mining dust without lung sickness | Stoneheart: see in the dark underground |
| Hewer | Tunneler: one swing cuts a 1×2 passage through soft stone | Clean Break: mined stone comes out as cut blocks, ready to build with | Vein Chaser: Ultimine follows a vein through stone | Blast Charges: break a 3×3×3 at once, for calories and wear | Survey Stakes: stake out an area and Ultimine clears it as one long job while you do other things |

### Logging

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Feller | Notch: cut a notch and the tree lands exactly on your mark | Crown Drop: drop a tree's crown first for leaves, fruit and nests | Domino: a falling tree fells the next one it hits | Stump Puller: pull a stump whole, roots and all, for root wood | Lumberlord: giant trees fall in one cut |
| Sawyer | Quarter-Sawing: choose the grain as you buck; quarter-sawn planks build a new furniture style | Bark Stripper: bark for tannin and cork | Fine Grain: hand-sawn planks count as finer furniture material | Pitch Kiln: turn resin and stumps into pitch and tar for boats and roofs | Curved Timber: saw curved beams for hulls, arches and bridges |
| Forester | Seed Pocket: gather cones and nuts to raise trees from other climates in a nursery bed | Grove Sense: shows when a felled grove regrows | Coppicing: stumps you leave regrow a trunk | Old Growth: protect a grove and it grows giant trees over the years | Living Timber: train a growing sapling into a beam, a bridge or a living wall |

### Farming

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Grower | Companion Planting: neighbouring crop pairs keep pests off each other | Cover Crops: sow clover or beans that put nitrogen back as they grow | Cold Frames: glass frames let one row grow out of season | Hot Compost: a compost heap that heats a greenhouse | Terracing: cut hillside terraces that hold water and grow paddy crops anywhere |
| Breeder | Backcross: return a hybrid to a parent line in one generation | Hand Pollination: choose which flowers pollinate each other | Mutation Sense: the Ledger shows one more mutation condition | Swarm Calling: split a hive into a new colony when you choose | Geneweaver: lock one gene so crosses can never lose it |
| Herder | Gentle Touch: lead animals without a lead | Milking Parlour: dairy animals line up for a Create milking machine | Rotational Grazing: animals graze a field and fertilise it as they go | Training: teach a dog to herd or guard, and a horse to come when whistled (Horseman's whistle, held behind this perk) | Drover: drive a herd cross-country to market or another town |

### Fishing

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Angler | Fly Casting: cast to a spot you can see and choose which fish to target | Lure Making: tie lures that need no bait | Trophy Mounts: mount a catch as furniture that counts for room value | Night Lines: set lines overnight and check them in the morning | Legend Seeker: legendary fish leave signs you can track on the map |
| Netter | Cast Net: throw a net over a school of small fish | Salvage Hook: fish up anything dropped or lost in water, your own things included | Fish Traps: passive traps, which thin the local stock before Act 7 | Clean Gut: every fish also gives fish meal and oil | (Fleetmaster dropped, #1154; level 90 open) |
| Deepwater | Sea Legs: fish from a moving boat | Tide Reader: the Ledger shows the best hours to fish | Cold Water: fish through ice | Wreck Diver: crates from shipwreck tables | Abyssal: fish the Reaches' strange fluids |

### Exploration

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Surveyor | Triangulate: sight a far landmark and pin it on the map without walking there | Contour: the map shows heights | Core Samples: drill a sample that shows the rock layers beneath you | Star Reader: the night sky shows nearby structures | Cartographer Royal: map a whole region from a high point |
| Scholar | Field Sketch: sketch a creature from a distance without it noticing | Field Notes: weaknesses show at stage 2 | Naturalist: species habitats appear on the map | Monster Lore: a studied creature's next attack is telegraphed | Calls and Lures: craft a call that brings a studied creature to you |
| Pathfinder | Blaze Trail: mark trees and stones into a trail that shows on everyone's map | Map Sense: a map's modifiers show before you run it | Echo Runner: map runs reveal hidden side rooms | Atlas Keeper: copy maps for free | Worldwalker: the map device opens one more portal for your group |

### Trade

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Haggler | Sharp Eye: see a fair price on every tooltip | Barter: trade goods for goods without coin | Hard Bargain: a second haggle per deal | Fence: sell broken and salvaged goods | Master Trader: any merchant buys any kind of goods |
| Diplomat | Warm Greeting: first meetings start a step warmer | Persuade: talk a refusal of service into a yes, once a day | Patron: townsfolk you've helped bring you their requests first | Mediator: settle disputes between townsfolk for standing | Beloved: no townsperson ever refuses you service |
| Merchant | Ledger Keeping: the Ledger tracks prices you've seen | Caravans: send a pack carrier on a route between your towns | Investor: put coin into a shop for a share of its sales | Guild Ties: one more merchant moves into each town you lead | Guild Founder: found a guild that gives one town a specialty good of its own |

### Smithing

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Bladesmith | Forge Welding: weld two metals into one part, such as a steel edge on an iron body | Edge Sense: the shaping game shows its sweet spot | Damascus: folding can add a trait | Differential Hardening: harden only the edge, and the part gains a second trait | Maker's Mark: sign your work; marked gear can be traced and called back to you |
| Armourer | Field Rivets: repair armour in the field with rivets | Articulation: armour joints that never block parkour moves | Layering: mail under plate stacks protection | Tempered Shell: tempered armour resists armour break | Bulwark: armour you make gets one more modifier slot |
| Founder | Lost-Wax Casting: cast intricate parts like gears and filigree in one pour | Alloy Lore: wider tolerance on alloy ratios | Twin Pour: cast two parts at once | Slag Glass: turn slag into glass and building blocks | Bell Founding: cast bells, cannon and parts too large for any mould |

### Engineering

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Mechanic | Hand Crank: run a small Create machine by hand when power fails | Field Repair: wrench a machine that over-speed or a gear conflict broke back onto its spot, no new part needed | Overclock: one machine you wrench off-handed runs past Create's speed limit without breaking, for twice its stress | Tolerances: mechanical crafters can make Smithing-grade parts | Clockmaker: build clockwork automatons that each do one task |
| Electrician | Hot Work: rewire live lines without shutting them down | Logic: more gates per wiring block | Substations: link distant grids through one transformer | Insulation: no shocks from live lines | Lightning Tamer: lightning rods that charge your batteries in storms |
| Architect | Plumb Line: ghost preview for multiblocks | Belt Sense: see throughput on belts and pipes | Dual Patterns: assemblers hold two recipes | Blueprints: copy a built machine room into a blueprint others can build from | Factory Mind: the Ledger plans and shows your production chains |

### Arcana

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Enchanter | Eterna Sense: see enchanting stats in the world | Bridgework: choose which modifier an enchantment becomes | Socketwright: add one gem socket to an item, once | Arcane Mending: enchanted gear repairs itself slowly | Runesmith: inscribe a rune that fuses two enchantments into a new effect |
| Scribe | Ink Charging: charge ink in a Resonance machine to write spell pages | Copyist: copy a page you own onto a blank | Scrolls: write a page as a one-use scroll anyone can read | Focus Cutting: recut a focus crystal to change its spell's shape (bolt, cone or ring) | Living Tome: a tome casts its next page by itself when you're struck |
| Attuner | Hum: Resonance machines show their output | Grounding: discharge Resonance sickness into a grounding rod | Resonant Coupling: link two Resonance machines to share a charge | Charged Strike: charge a Tinkers tool so its next blow releases stored Resonance | Resonant Soul: standing near your Resonance machines restores mana |

### Alchemy

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Steersman | Steady Paddle: stirring moves the marker in finer steps | Counter-stir: stir an ingredient's path backwards | Salt Sense: the cauldron previews where a pinch of salt will turn the marker | Curdle Ward: the first curdle patch crossed in a brew doesn't spoil it | Dead Centre: any landing in a node's inner ring counts as perfect |
| Brewer | Mother Liquor: keep a brew's dregs to start the next batch of the same brew | Compound Lore: four effects per brew instead of three | Cask Ageing: age a draught in a cask; it gains a minor side effect you choose | Essences: distil one ingredient into an essence that moves the marker without side drift | Grand Alchemist: drink two flask effects at once |
| Finisher | Infusion: finish a brew into a dish or a coating instead of a vial | Bottle Traps: rig splash brews on tripwires | Fumigation: lingering clouds drift on air currents and fill rooms | Volatile Mastery: splash and lingering forms keep full strength | Fourth Finish: one more finishing slot |

### Cooking

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Hearth | Butchery: break a carcass into cuts, each its own ingredient | Seasoning: season a dish to suit one diner's favourite foods | Signature Dish: invent a named dish of your own; you choose its table effect | Remedy Cook: dishes that splint, settle or warm a hurt limb | Master Chef: dishes carry two table effects |
| Cellar | Curing Chamber: cure hams and cheeses into aged goods that improve with time | Clamp Storage: keep roots in field clamps outdoors | Live Cultures: keep yeast, sourdough and vinegar mothers that make new ferments | Canner: can whole meals, keeping their table effects | Larder Lord: food in your storehouse never passes Good |
| Feast | Trail Rations: pack meals into rations that keep in any bag | Big Pot: one pot serves four | Tavern Keeper: run a tavern room where townsfolk eat and trade rumours (requests, prices) | Banquet: a shared meal counts as variety for everyone who eats | Feastmaker: everyone at a feast picks one table effect from the dishes served |

### Construction

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Carpenter | Joinery: furniture without nails, which can be lifted and moved whole | Mouldings: carve profiles into wood for new block shapes | Heirloom: one piece per room counts double | Fine Work: furniture keeps its value when moved | Master Builder: design your own furniture pieces from parts |
| Mason | Dry Stone: mortarless walls that drain and never crack | Arches: arches and vaults that span gaps without supports | Murder Holes: defensive features that raiders have to deal with | Breach Mender: repairs in your town are free | Bastion: walls you laid repair themselves overnight |
| Glazier | Leaded Lights: glazed windows count as windows for room light | Stained Glass: glass in a decor style of its own | Skylights: rooms lit by day need no lamps | Lamplighter: lamps on a wire timer that light themselves at dusk | Grand Hall: a hall counts toward every resident's home score |

### Tailoring

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Weaver | Patterns: patterned cloth that counts as a new decor style | Upholstery: restyle furniture without rebuilding it | Tapestry: decor counts as one more variety category | Dye Vats: dye blocks and cloth in place, in the world | Resonant Weave: cloth woven with Resonium thread holds a rune or a coating |
| Leatherworker | Tanning Pits: tan hides with bark tannin into leather grades | Tooling: stamp leather with patterns that count as decor | Quivers: a quiver that sorts arrows by type, so you switch without a menu | Saddler: the better saddles, pack harness and draught harness for mounts and pack animals (anyone crafts a plain saddle) | Hidebound: leather tooled from a studied beast's hide carries one of that beast's traits |
| Outfitter | Bedroll: sleep in the field and wake where you lay | Tents: a pitched tent counts as a small room for the home multiplier | Pouches: belt pouches that hold flasks or ammo outside the bag | Glider: a cloth glider that rides updrafts | Expedition Kit: one bundle that unfolds into tent, bedroll and campfire |

### Agility

| Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- |
| Runner | Vault: hop low walls and fences mid-sprint | Pace Setter: a steady jog that spends no stamina | Kick Off: kick off a wall or a foe to change direction in the air | Ledge Catch: grab a ledge as you fall past it | Windrunner: air dashes cost no stamina while you sprint |
| Climber | Rope Climb: climb ropes and chains | Chimney: climb between two walls | Ledge Hang: hang without stamina | Shimmy: move sideways along any edge while hanging | Mountaineer: climb any natural stone face |
| Acrobat | Combat Roll: roll through an attack | Wall Kick: kick off a wall into a foe to stagger it | Air Turn: change direction mid-dash | Flip: a dodge with a brief window of no damage | Ghost Step: dash through enemies |

### Combat skills

| Skill | Branch | 5 | 25 | 40 | 65 | 90 capstone |
| --- | --- | --- | --- | --- | --- | --- |
| Blades | Duelist | Riposte: a parry opens a free strike | Footwork: a sidestep leaves an afterimage foes swing at | Disarm: parries can disarm | Perfect Parry: a perfect parry stuns | Swordsaint: parries reflect projectiles |
| Blades | Reaver | Cleave: hits strike a second target | Bleed: cuts bleed | Chain: a kill carries you straight into the next target | Execution: finish a staggered foe with a takedown | Whirlwind: a spinning attack |
| Blades | Rogue | Throwing Edge: throw Tinkers knives and chakrams, which come back to your hand | Stealth: staying unseen or unhit fills Stealth, and you sneak quieter | Stealth Strike: a throw at full Stealth spends it, and its head material adds its own effect | Poisoner: thrown blades take two coatings | Vanish: a stealth-strike kill hides you and refills Stealth |
| Blunt | Breaker | Heavy Hand: charged swings stagger | Sunder: armour you break stays broken until it's repaired | Concuss: head hits blur vision | Shatter: shields break | Earthsplitter: the smash cracks the ground in a line |
| Blunt | Juggernaut | Momentum: charging attacks knock foes back | Unstoppable: no knockback while swinging | Iron Grip: wield a two-handed hammer in one hand | Bulldoze: a charge pushes through foes | Colossus: immune to stagger while swinging |
| Blunt | Quake | Drop Strike: smash from ledges and walls, not only falls | Shockwave: the smash knocks foes down | Aftershock: a second wave | Crater: the smash leaves slowing ground | Meteor: from a great height the smash becomes a crater that throws foes |
| Polearms | Phalanx | Brace: set a spear against a charge | Hold the Line: block with a polearm | Sweep: wide arcs | Pin: a thrust pins a target | Wall of Spears: braced spears stop bosses' charges |
| Polearms | Javelin | Ricochet: a thrown spear bounces to a second target | Impale: a thrown spear pins | Tether: your thrown spear pulls you to it | Volley Throw: throw two | Thunderspear: the throw strikes lightning, in storms or at Stormwire |
| Polearms | Lancer | Mounted: fight from a mount or vehicle | Charge: a running thrust that carries you through the line | Vault: pole-vault over obstacles | Skewer: thrusts pierce two | Dragoon: a leaping strike from above |
| Archery | Marksman | Hold Breath: hold steady while fully drawn | Weak Spot: headshots crit | Arc Shot: the arrow's path shows while you draw | Piercing: arrows pierce one | Deadeye: time slows while fully drawn |
| Archery | Volley | Quick Draw: fire while sprinting | Split Shot: loose at two marked targets at once | Rain: arrows fired upward fall as a volley | Barrage: hold to fire repeatedly | Stormfront: Rain arrows carry your coating |
| Archery | Trapper | Snare Arrows: slow on hit | Tripwire: craft tripwire traps | Smoke Arrows: a cloud that blocks sight | Net Arrows: ground flyers | Hunter's Mark: everyone in your group sees a marked target through walls |
| Channeling | Evoker | Overtone: spell hits wound a chosen limb | Echo: a bolt jumps to a second target | Bank Shot: bolts bounce off walls | Spell Fusion: cast two spells together as one | Overchannel: hold a staff's cast past full to release it as a beam |
| Channeling | Healer | Mend: a healing cast on an ally's chosen limb | Radiance: bolts that hit a foe mend allies standing near it | Aegis Ward: shield an ally's limb against its next hit | Triage: see allies' limb health through walls and mend at range | Rekindle: raise a downed ally once a fight |
| Channeling | Battlemage | Spellblade: melee hits charge the wand in your off hand | Staff Parry: block with a staff | Plated Casting: heavy armour doesn't slow your casts | Rune Strike: a melee hit releases the spell you hold ready | Storm Within: cast mid-roll |
| Summoning | Conductor | Whistle: send, hold or recall your constructs | Formation: constructs guard a point you mark | Baton Mark: a whip's tag turns every construct on one target | Swap: trade places with one of your constructs | Orchestra: your constructs fuse into one large construct for a while |
| Summoning | Artificer | Rewind: a broken construct rewinds into your hand instead of being lost | Custom Chassis: choose a construct's head (scout, brawler or carrier) | Spotter: constructs pin the foes they see on your map | Salvage: constructs gather loot after a fight | Familiar: one construct stays out between fights and learns one trick you teach it |
| Summoning | Bard | Instruments: play a Tinkers horn, drum or lute | Inspiration: notes played on the beat fill Inspiration | Songs: spend Inspiration on a song for everyone in earshot: haste, a guard stance or tireless sprint | Duet: two bards' songs join into a chorus with a third effect | Anthem: one song holds for a whole boss fight |
| Defense | Shieldwall | Shield Up: raise a shield mid-roll | Bash: a shield shove | Cover: block for an ally beside you | Bulwark Stance: a stance that blocks arrows from every side | Aegis: one block a minute negates any hit |
| Defense | Plate | Heavy Frame: heavy armour doesn't stop you sprinting | Anchor: lock your stance and take no knockback while still | Field Maintenance: tighten straps to restore broken armour once a fight | Unbroken: armour can be repaired with any metal of its tier | Iron Will: armour can't be broken below half |
| Defense | Survivor | Tourniquet: stop a limb's bleeding yourself | Splint Self: splint your own broken limb | Second Breath: you can't be killed outright from above half health | Field Surgeon: treat allies' limbs | Last Stand: at near-zero torso health, a few seconds of immunity, once a fight |

## Starting backgrounds

You pick one background when you arrive at Landfall. Each gives:

- a head start in two skills (level 5 instead of 1);
- one good trait;
- one flaw.

Both traits are recorded on your character, like Skyrim's standing stones. You can buy off the flaw later for one whole level-up offer (both its picks, the three perk points of the first draft; `Draft.FLAW_BUYOFF_DRAFTS`).

| Background | Head start | Good trait | Flaw |
| --- | --- | --- | --- |
| Smith's apprentice | Smithing, Mining | A wider quench window | Burn-scarred: 15% more fire damage |
| Field engineer | Engineering, Construction | Starts with a Create wrench | Nearsighted: the map shows less until you make spectacles |
| Hedge chemist | Alchemy, Cooking | Flasks hold one more charge | Weak lungs: lung sickness sets in twice as fast |
| Cartographer | Exploration, Agility | Starts with a charcoal map and a compass | Restless: the same bed three nights running rests you less |
| Homesteader | Farming, Cooking | Reads soil from day one | Picky eater: three disliked foods instead of one |
| Sellsword | Blades, Defense | A better first sword head | Notorious: townsfolk start one step cooler |
| Fisher | Fishing, Polearms | Reads the weather a day ahead | Landsick: 10% less stamina underground |
| Woodsman | Logging, Archery | Chooses where trees fall from level 1 | Heavy-footed: mobs and sculk hear you from farther |
| Hedge mage | Channeling, Arcana | Starts with three lightning scrolls (the Spark wand once it exists) | Thin-blooded: Resonance sickness sets in sooner |
| Drifter | Tailoring, Agility | Starts with a bedroll and a patched pack | Rootless: a home's multiplier builds up slower |

## Redundancy check

- **Skills vs research:** settled by the three axes. Research is the only thing that unlocks a recipe. Skill level is the only gate on rings and base quality.
- **Skills vs acts:** acts don't cap skills, and skills don't unlock acts. The act's materials are the only act gate.
- **Flat bonuses vs perks:** the flat bonus is the same for everyone at a level and is the only number a skill raises. Perks never repeat it; they add verbs.
- **Feats vs perks:** a feat belongs to no skill, and no feat repeats a perk. Attribute picks are only health, stamina, carry weight and mana; damage, crit and armour come from combat skills and gear, never from attributes.
- **Perks vs fixed unlocks:** a fixed unlock is the same for everyone at that level. Perks are what makes two level-60 Miners different.
- **Ultimine:** Mining sets the one range. Each block costs calories and tool wear. It never works on logs, because Logging owns trees.
- **Logging vs Construction:** Logging gathers wood and Construction builds with it. Each action trains one of them, never both.
- **Fishing vs Farming:** Fishing catches fish. Fish ponds are livestock under Farming and arrive with the infinite sources at Act 7.
- **Agility vs Exploration:** Agility is movement. Exploration is knowledge: maps and the bestiary.
- **Dishes vs flasks:** dishes carry work effects and flasks carry combat effects. Neither raises a skill level.
- **Channeling vs Arcana:** Arcana makes magic (Resonance machines, enchanting, pages and focus crystals). Channeling uses it in a fight. One action, one skill.
- **Summoning vs Engineering:** Engineering's clockwork automatons work in your base and never fight. Summoning's constructs fight and never work.
- **Tailoring vs Construction and Smithing:** the loom moved from Construction to Tailoring. Tailoring makes cloth and leather, Smithing makes metal, and Construction places furniture.
- **Implants vs skills:** implants write stats, never levels.
- **Trade vs the economy:** Exile Commons sets prices, stock and relationships. Trade only moves them for you within the ranges Commons allows.
- **Medicine:** treating a wound trains nothing. Making the treatment trains Alchemy (flasks) or Cooking (dishes). The Defense perks only speed treatment up.
