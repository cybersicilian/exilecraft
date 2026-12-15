# Terraria audit, wave 2: consumables and growing

Owners: **Core** (alchemy roster and effects, critters and the net, food and table effects, fishing rules), **Frontier**
(fish data, the Dissonance), **Wilderness** (the Welkin, rings), **Tide** (the fork), **Tinkers** (arrows, rounds),
**Commons** (Angler, Herbalist), **Legends** (vermin, raiders), **pack** (tags and data packs).

**Summary: 85 rows: 47 covered, 20 partial, 12 gap, 6 skip** (counted with a script over the tables below;
near-identical items are grouped into one row with their members listed; the ichor and nanites flasks have a row in
both the potions table and the new-brews table).

Wave 1 (30 Nov) mapped these families at category level. This wave goes down to the item. Rows wave 1 already holds are
referenced, not repeated: potions as a family, imbues, healing and potion sickness, Well Fed, buff stations and the
endless quiver are in [player-power.md](player-power.md) § "permanent upgrades, consumables, defence"; critters, cages,
gold critters, terrariums, fish bowls and the fishing rows (power, bait, regions, lava, crates, quest fish, sonar,
trophies) are in [town-and-collecting.md](town-and-collecting.md) § Collecting and § Fishing. Purification and the
spreading evil are in [world-and-events.md](world-and-events.md). Sources: Terraria 1.4.4's item lists (potions, food
and drink, herbs, ammunition, quest fish, crates, critters). As everywhere, **we take verbs and shapes, never names,
characters, art or exact designs**; Terraria's names appear only in the Source and Thing columns.

Short paths used below: **AE** is `mods/exile-core/src/main/resources/data/exile_core/exile/alchemy_effects/roster.json`
(177 effects), **AI** is `.../exile/alchemy_ingredients/roster.json` (114 ingredients with the two side files),
**lang** is Exile Core's `assets/exile_core/lang/en_us.json`.

## 1. Inventory and mapping

The headline: the alchemy roster already answers almost every Terraria potion, usually with a sharper verb, and the
seven keystone herbs are Terraria's seven herbs reborn as bloom moments. The thin parts are where consumables meet the
living world: critters aren't bait, three fishing reagents are still vanilla stand-ins, cave water opens with the sea at
Act 5, and seven chemistry reagents made from Act 0 sit in the roster with no brew that uses them.

### Potions and their stations

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Healing potions (lesser, normal, greater, super), Restoration, potion sickness | Burst heal, rationed | covered | Life flasks 1-4 (Acts 0, 2, 5, 8; sunwort and yarrow plus a reagent per tier), twin flask (heal and mana), 3 charges ration it (AE) | none (player-power row) | - |
| Terraria | Mana potions (lesser to super), mana sickness | Refill mana, rationed | covered | Mana flasks 1-4 (Acts 2, 4, 6, 8), nightlace and chime lily (AE) | none | - |
| Terraria | Ironskin, Endurance, Regeneration, Lifeforce | Take less, mend, more life | covered | Iron (+armour, Act 1), bark (Resistance, 3), mending (Regeneration, 1), vigor (+20% max health, 5) (AE) | none | - |
| Terraria | Wrath, Rage, Titan, Thorns, Inferno | Hit harder; crit; knock back; hurt attackers; burn the near | covered | Brawn (Strength, 4), keen (+10% crit, 2), heft (3), bramble (1), smolder (nearby enemies catch fire, 5); plus verbs Terraria lacks: fury, steadfast, bloodrage, second wind, recoil, ashen (AE, lang) | none | - |
| Terraria | Archery, Ammo Reservation | Better bows; save arrows | covered | Draw (bows draw twice as fast, 3), fletch (flat flight, 1), thrift (one arrow in five kept, 2) (lang) | none | - |
| Terraria | Magic Power, Mana Regeneration, Summoning | Caster and summoner buffs | covered | Arcane, flow (3), legion (one more summon, 6), focus, overflow, attune (AE, lang) | none | - |
| Terraria | Swiftness, Featherfall, Gravitation, Water Walking, Flipper, Gills | Move faster, fall soft, flip gravity, walk on water, swim, breathe water | covered | Hare's (0), thistledown (0), tensile (flip gravity, 10), strider's (2), otter's and siren (1, 2), kelp (0); extras: springheel, goatstep, moonstep, stride, pronking, clinging, sidestep (AE) | none; gravity sits at Act 10 by its fantasy element (tensium); moonstep (low gravity, 4) is the early road | - |
| Terraria | Obsidian Skin, Warmth | Survive lava; survive cold | covered | Ember hide (fire and lava, 4), hearthblood (cold, 1); extras clearbreath, earthing, stormproof, saltblood (lang) | none | - |
| Terraria | Hunter, Spelunker, Dangersense, Night Owl, Shine, Biome Sight | See creatures, ore, traps, in the dark; light; read the land | covered | Tracker's (with bestiary stage), prospector's (veins through stone), wary (traps, gas, unstable ground), owl eye, lantern, survey (biome borders and Dissonance spread); extras dowsing, weatherglass, soulsight, clearsight, bat's (lang) | none | - |
| Terraria | Mining, Builder, Heartreach | Dig fast; reach and place; pull pickups | covered | Quarry (+25% break speed, 1), mason's (+1 reach, 1), magnet (pickup range, 1) (AE) | none | - |
| Terraria | Fishing, Sonar, Crate | Fish better; see the catch; more crates | covered | Angler's (+15 power, 0), sounding (see the hook, 2), wrecker's (more crates, 3); chum draws fish to a spot (lang) | none | - |
| Terraria | Battle, Calming; water and peace candles | More or fewer spawns | covered | Lure and hush draughts (lang); Hexalia's censer burns herb pairs for an area effect (`ledger/magic.csv`) | none: a placed version would copy the censer (rule 1) | - |
| Terraria | Lesser, normal and greater Luck | Better rolls | covered | Fortune draughts 1-3, each its own reagent (silver, shardglass, prismium) (AE) | Rule 2 check: give each tier its own reach (tier 3 also rolls a loot table's rare pool) or fold tiers 1-2; Act 3, alchemy | Core |
| Terraria | Recall, Wormhole, Teleportation, Potion of Return | Go home; go to a friend; random hop; home and back | covered | Homing, tether, scatter (Act 9), round trip (10), nullium-keyed (AE); late by the no-teleport rule (#29); anchor blocks them (8) | none (town call 1 stands) | - |
| Terraria | Love, Stink, Invisibility, Genderchange | Flavour: hearts; reek; unseen; change body | covered | Fondness (animals breed), musk (creatures target you first), veil (Invisibility, 3) (lang) | Genderchange is skip: a body is the character, changed only at the Wake Hall pods (characters per character) | - |
| Terraria | Strange Brew, Bottled Honey, Red Potion | A random brew; a sweet heal; a gamble | covered | Sludge (one random effect), ruddle (three draughts past tolerance and three banes) (lang); honey is a mending reagent | Red Potion skip (a heal paid in max-life loss is a number, rule 2) | - |
| Terraria | Flasks of Fire, Cursed Flames, Poison, Venom, Party, Gold | Coat a weapon: burn, burn through water, poison, wither, confetti, money | covered | Fire oil (4), starfire flask (water can't put it out, 9), bane oil (1), black bane (6), festival oil (1), gilt oil (kills drop more beads, 3) (AE, lang) | none | - |
| Terraria | Flask of Ichor | Hits lower the foe's defence | gap | Shatter oil knocks a shield down, a different verb (lang) | Verdigris oil (new brews table) | Core |
| Terraria | Flask of Nanites | Hits confuse the foe | gap | Nothing muddles a mob; dread curse makes it flee (lang) | Muddle oil (new brews table) | Core |
| Terraria | Alchemy Table, placed bottle, the Alchemist NPC (mod) | Brew at a station; save ingredients | covered | Cauldron with the chart (`docs/alchemy-scheme.md`), mortar, apothecary room and drying rack (`design-calls-sweep-1130.md` lines 1247-1256), the Chemist's bench (`chemistry-early.md` § 1) | none | - |

### New brews: every reagent its own role, and Terraria's two missing imbues

Seven chemistry reagents that the lab makes from Act 0 (sulfur, potash, phosphorus, verdigris, green vitriol, litharge,
charcoal), the firework star and ten critter or plant reagents are in AI with no brew that names them (counted over AE).
Rule 11 asks each to have a role; Ian asked for many brews; the element rule asks that a brew named for an element uses
it. Each row is one verb on systems that exist; acts follow `chemistry-early.md` § 2.

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Flask of Ichor | Strip the foe's armour | gap | Verdigris (`chemlib:copper_carbonate_dust`) unused (AI) | **Verdigris oil** (coating, Act 1): hits corrode armour, 1 point a hit for 8 s, and bodies of metal (the `corrodes_double` tag: golems of Machinae, and Automata as they are added) take it double; key verdigris; fight | Core |
| Terraria | Flask of Nanites | Confuse the foe | gap | Litharge (PbO, cupel, Act 2) unused (AI) | **Leaden oil** (coating, Act 2): three hits muddle a beast, which wanders for 4 s and may strike its own kind; lead's real toxicity; key litharge; fight, stealth | Core |
| Terraria | Holy water, purification powder | Turn the evil back by hand | gap | Harmonizer is the only purifier, designed not built (world-and-events row; #13) | **Salt wash** (thrown, Act 2): sour ground within 3 blocks turns back, and chime lilies there hold it; sodium is the holy school's salt (`chemistry-early.md` § 2); key salt; the alchemy road for #13 | Core, Frontier |
| Terraria | Flare gun, flares | Mark a place others see | gap | Firework star unused (AI); the pack is played multiplayer | **Flare** (thrown, Act 1): a coloured burst over the spot; your company sees it on the compass bar for two minutes; key firework star; people | Core |
| Terraria | Stink potion's reek | Drive creatures off | partial | Hush lowers spawns; nothing clears a store of vermin (Legends `VerminSpawner`) | **Brimstone fumigant** (thrown, Act 0): vermin and bugs leave the room it lands in and avoid it for a day; key sulfur (roasted pyrite); husbandry, build | Core, Legends |
| Rule 11 | Potash, no brew | Fireproof a build | gap | Potash (tub, Act 0) unused (AI) | **Potash wash** (thrown, Act 0): wooden blocks within 2 won't catch fire for a week of days; the alum wash old builders used; key potash; build | Core |
| Rule 11 | Phosphorus, no brew | Mark your way back | gap | Phosphorus (retort, Act 2) unused (AI) | **Phosphor draught** (Act 2): your footsteps glow for 8 minutes, a trail out of a cave; key phosphorus; move, knowledge | Core |
| Rule 11 | Green vitriol, charcoal | Dissolve soft stone; eat what has turned | gap | Both unused (AI); the purging draught cures food poisoning (`AlchemyInstants` "purge", #80) | **Vitriol flask** (thrown, Act 1): melts a 1-block hole in soft stone, ice or web, a road past a barrier with no tool; **charcoal draught** (Act 0): for ten minutes turned food feeds you without sickness (prevents, where purging cures); tech, alchemy | Core |
| Rule 11 | Autumn crocus, crab claw, penguin feather, mint and agave | Breed for mutation; disarm; slide; bear heat | partial | All four unused (AI side files); Genomics has mutations planned (#1012) | **Crocus tonic** (splash on a breeding pair, Act 2: their young roll one more mutation; colchicine's real job); **pinch oil** (a hit may make a raider drop what it holds, Act 1); **slide draught** (belly-slide on snow and ice, Act 1); **cool draught** (heat resistance in hot climates, Act 1, before ember hide) | Core |

### Food and drink

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Well Fed, Plenty Satisfied, Exquisitely Stuffed | Eat better for a better buff | covered | Four food tiers; meals set an XP multiplier (player-power row) | none | - |
| Terraria | Small-game dishes (bunny stew, grilled squirrel, roasted bird and duck, frog leg, escargot, grub soup, fried egg, bowl of soup) | Cook what you caught | covered | Farmer's Delight pot, 46 wild-meat foods with calories (`families/fauna.md`), Duckling and Hybrid Birds meat, kitchen by hand (`docs/kitchen-by-hand.md`) | none | - |
| Terraria | Fish dishes (cooked fish, shrimp, sashimi, seafood dinner, lobster tail) | Cook the catch | covered | Tide's food and kitchen rows (`gen_fishing_data.py`, `families/fishing.md`), Ocean's Delight, Crabber's Delight (`families/food.md` wave 4) | none | - |
| Terraria | Tree fruit (apple, apricot, banana, cherry, coconut, dragon fruit, grapefruit, lemon, mango, peach, pineapple, plum, pomegranate, rambutan, starfruit, blood orange, elderberry, blackcurrant) | Pick fruit from a tree | covered | Wilderness fruit woods (pear, peach, lychee, mango, mangosteen, durian, bayberry, fig, hawthorn), `exile_core:*_fruit`, one banana and one mango (`ledger/nature.csv`, `families/fishing.md`) | none | - |
| Terraria | Ale, sake, juices, smoothies, lemonade, coffee, tea, cocktails, milkshake, cream soda; the keg and Tipsy | Brew and pour drinks | covered | Brewin' and Chewin' keg by hand, Vinery, Create Cafe; every drink a fluid; Tipsy kept (`docs/guns-and-brewing.md` § Brewing, § Beverages) | none | - |
| Terraria | Gourmet foods (burger, pizza, spaghetti, steak, ribs, fries, hotdog, nachos, noodle soups, pies, puddings, cookies, ice cream) | Top-tier meals | partial | Complex dishes from Act 2, each with a table effect (`DESIGN-CALLS.md` line 3155) | Only six table effects serve hundreds of dishes (`food/TableEffects.java`), so most dishes share a verb: see thin spot 9 | Core, food |
| Terraria | Cooking pot, keg, (Blend-O-Matic) | Cook at a station | covered | One station per job, in the world (`kitchen-by-hand.md` § One station per job) | none | - |
| Terraria | Holiday sweets (candy cane, gingerbread, sugar cookie, Christmas pudding, candy corn) | Seasonal treats | covered | Create Confectionery (Act 3), Autumnity's feast foods; festival day (#1181) | none | - |
| Terraria | Golden Delight (cook a gold critter) | Spend a rare find on the best meal | skip | Gilded critters are kept and gild things (town row) | Eating one undoes the collecting verb | - |

### Herbs, trees and planting

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Seven herbs and their bloom moments (Daybloom, Moonglow, Blinkroot, Waterleaf, Shiverthorn, Deathweed, Fireblossom) | Be there when it opens | covered | Seven keystone herbs: sunwort (noon, open sky), nightlace (night), flickerroot (its own rhythm), rainleaf (rain), frostspine (cold dawn), gravebell (full moon), cinderbloom (day, lava near) (`ledger/nature.csv`; `design-calls-sweep-1130.md` § Keystone herbs) | none | - |
| Terraria | Herb seeds, replanting, Staff of Regrowth | Harvest without losing the plant | covered | Picking leaves the plant, breaking returns it, bone meal sets one beside; RightClickHarvest for crops; the coaxing draught opens a bloom now (`ledger/nature.csv`, lang) | none | - |
| Terraria | Planter boxes, clay pots | Grow herbs anywhere, in a row | partial | Planters and flower boxes exist (Supplementaries, Lili's, Let's Do: `ledger/quark.csv`, `letsdo.csv`) but `tags/block/keystone_soil/*` hold only dirt, sand, moss and Nether stone | Add the planters to the six dirt herbs' soil tags; each moment still applies, so an indoor nightlace blooms only at night; Act 0, husbandry, build | Core data |
| Terraria | Trees per biome, acorns | Plant the forest you want | covered | Dynamic Trees on every wood (`families/nature.md` § Wood coverage) | none | - |
| Terraria | Gem trees (gemcorns) | Farm gems | skip | Town slice row (rule 5) | - | - |
| Terraria | Mushrooms (glowing mushroom biome and grass, life mushroom, evil mushrooms) | Grow a mushroom biome | covered | Dynamic mushrooms (Act 0), foxfire spreads on mycelium in the dark (`ledger/nature.csv`), Alex's Caves | none | - |
| Terraria | Pumpkins, sunflowers (Happy!, stop spread) | Grow a squash; a flower that cheers and wards | covered | Vanilla and Autumnity pumpkins; Spawn's sunflower is the seed crop (`ledger/fauna.csv`); chime lilies hold ground against the Dissonance (world-and-events) | The speed buff is skip (rule 2) | - |
| Terraria | Cactus, bamboo, vines, sea oats | Plants of a place | covered | Dynamic cacti, vanilla bamboo and vines; sea oats skip (decor only) | none | - |
| Terraria | Coral, coral reef | Grow coral | covered | Vanilla coral; the coral bloom splash revives dead coral (lang) | none | - |
| Terraria | Moss kinds, glowing mosses | Colour and light stone with moss | partial | Vanilla moss, foxfire (a living light that spreads) (`ledger/nature.csv`) | none: foxfire holds the verb (rule 1); noble gases arrive at Acts 7-8 (`DESIGN-CALLS.md` line 640), too late to matter | - |
| Terraria | Grass, jungle, mushroom, hallowed seeds | Seed a biome's ground | covered | Botania pasture seeds (Act 3, `ledger/botania.csv`) | none | - |
| Terraria | Corrupt and crimson seeds, vile powder, unholy water | Spread the evil on purpose | skip | The Dissonance spreads on its own (#13) | Spreading it by hand helps no one in the pack's story | - |
| Terraria | Clentaminator and its solutions | Convert land at range | partial | The Harmonizer (world-and-events row) | Salt wash is the hand-thrown road (new brews table) | Frontier |

### Ammunition

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Arrows (wooden, flaming, frostburn, bone, jester's, unholy, hellfire, holy, cursed, ichor, venom, chlorophyte, luminite) | Pick your arrow for the foe | covered | Tinkers arrows (heads carry their material's trait, `families/gear.md` Act 0), coatings on arrows (`spellcraft.md` line 62), Quark torch and rope arrows | none | - |
| Terraria | Bullets (musket, silver, tungsten, meteor, crystal, cursed, ichor, venom, chlorophyte, nano, exploding, golden, party, high velocity) | Pick your round for the foe | partial | Copper ball, lead, steel core (`guns-and-brewing.md`); Metal Rounds perk gives a Tinkers metal's trait (`perk-trees-30.md` line 158); coatings go on blades and arrows only | Let a coating dip a stack of rounds as it does arrows (one coating, 20 rounds); Act 1, fight, alchemy | Core, Tinkers |
| Terraria | Darts and blowpipe, blowgun (seeds as ammo) | Silent poisoned shots | partial | Aether darts and Mowzie's blowgun cut (`ledger/aether.csv`, `bosses.csv`); Tinkers shuriken and javelin take coatings | none: thrown Tinkers forms plus coatings carry the verb | - |
| Terraria | Rockets I-IV, cluster, mini nuke; wet, lava, honey and dry rockets | Blast; spread a liquid far | covered | CGS launcher and rockets (Act 5), Create Big Cannons (3), thrown charges (`guns-and-brewing.md`) | Liquid rockets skip: Create moves fluids | - |
| Terraria | Gel (flamethrower), nails, coins (coin gun) | Burn a fuel; nail; spend money as shot | covered | Blazegun (blaze heat, 4), nailgun (air tank, 3), coin turret and Coin Cannon (`ammo-and-turrets.md`) | none | - |
| Terraria | Snowballs, stakes, sand, candy corn, fallen stars as ammo | Odd shot | skip | Vanilla snowball stays; vampires are a player form answered by silver oil and the dawn draught (`forms.md`); the fallen star is a mana-flask reagent (one role, rule 11) | - | - |
| Terraria | Ammo box, endless quiver and pouch | Ammo convenience | covered | Arrow rack, ammo crate, munitions rack with refill (`ammo-and-turrets.md`); endless ammo skip (player-power row) | none | - |
| Terraria | Charge as ammo (mod-era energy weapons) | Arm from your grid | partial | Charge cells kept (#1173, README build list 15) | none here | Tinkers, Core |

### Fishing catches

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Surface quest fish by biome (Bumblebee Tuna, Bunnyfish, Catfish, Clownfish, Mudfish, Tropical Barracuda, Scarab Fish, Scorpio Fish, Pengfish, Tundra Trout, Mutant Flinxfin, Amanita Fungifin, Angelfish) | Catch today's odd fish from its water | partial | Tide's regional fish across eight regions (`tools/fishing/frontier_waters.json`); the Angler takes any sea fish (town row) | #1182 (named fish of the day), unchanged | Commons, Frontier |
| Terraria | Sky quest fish and sky crate (Cloudfish, Harpyfish, Wyverntail, Fallen Starfish) | Fish the sky lakes | gap | No sky water: Tide's media are freshwater, saltwater, underground, lava, void | A `fishing/sky` water for the Welkin's sky lakes and the Major islands' pools: 4-6 of Tide's light fish (windbass, glowfish) plus a sky crate of the Welkin's goods; Acts 2-5, move, knowledge | Frontier, Wilderness |
| Terraria | Cavern quest fish (Bonefish, Dirtfish, Jewelfish, Spiderfish, Batfish, Mirage Fish) | Fish the dark pools | partial | Tide's 20 underground fish (glowfish, cave eel, iron tetra, lapis lanternfish, gilded minnow...) share the sea's tag and open at Fishing 30, Act 5 (`families/fishing.md`) | Split cave water into its own gate at Fishing 10 (Act 1-2): caves are an early place; data plus `FishingRules.Water`; knowledge | Core, Tide |
| Terraria | Evil and hallow fish (Ebonkoi, Hemopiranha, Crimson Tigerfish, Cursedfish, Ichorfish, Infected Scabbardfish, Eater of Plankton, Hungerfish, Pixiefish, Unicorn Fish, Princess Fish, Prismite, Chaos Fish) | Fish the spreading land | partial | The Dissonance isn't built (#13) | Hook on #13: sour water bites 3-4 Dissonant fish that are the curse brews' reagents; Act 2, alchemy | Frontier |
| Terraria | Fishing-only potion ingredients (Armored Cavefish, Flarefin Koi, Obsidifish, Variegated Lardfish, Double Cod, Stinkfish) | Fish for the reagent | partial | AI names fish reagents, but three are vanilla stand-ins: blind cave fish eye (tropical fish), lava eel fire oil (magma cream), eel slime (slime ball) (#58) | Point them at Tide's real fish: cave crawler or dripstone darter, magma mackerel or ember koi, cave eel; Act 1-4, alchemy, husbandry | Core data |
| Terraria | Crates: wooden, iron, golden and their hardmode tiers; biome crates (jungle, corrupt, crimson, hallowed, dungeon, frozen, oasis, ocean, obsidian) | Fish a crate for a place's goods | partial | Tide crates by medium and depth (freshwater, saltwater, underground, deep, three lava, Nether, End) at their act (`datapacks/exile-progression/data/tide/loot_table/chests/crates/`) | #1182 (regional pools); sky crate above | Frontier data |
| Terraria | Junk (old shoe, seaweed, tin can) | A miss still brings something | covered | Tide junk tables; the Salvage Hook node (`families/fishing.md`) | none | - |
| Terraria | Fished weapons and tools (Reaver Shark, Rockfish, Sawtooth Shark, Bladetongue, Toxikarp, Crystal Serpent, Obsidian Swordfish, Fisher of Souls, Golden Fishing Rod, Hotline Hook) | Fish up gear | skip | Rule 6: Tide's gear loot becomes Tinkers casts (`families/fishing.md` § data pack) | - | - |
| Terraria | Bomb Fish, Frog Leg, Balloon Pufferfish, Zephyr Fish, Golden Carp | Catches with a use: thrown blast, jump, float, pet, sell | partial | Fish oil and fish meal (Clean Gut); fish bag; trophies (`families/fishing.md`) | none: each of these is an item copy of a verb the pack has elsewhere (explosives, accessories, pets); the alchemy row above gives catches their use | - |
| Terraria | Blood Moon fishing (fished-up monsters, a sea miniboss) | Fish up a fight | partial | The boss catch (#1165, kept); night and storm water (Act 10) | none here | Tide, Frontier |
| Terraria | Lava fishing (lava fish, obsidian crate, lavaproof bait) | Fish in lava | covered | Lava water, Fishing 60, lavaproof hook; 11 lava fish (`families/fishing.md`) | Lavaproof bait: see the critter-bait row | - |
| Terraria | Truffle Worm | A rare critter is the bait that calls a boss | partial | #1165 tests a condition (lure, water, depth, moon) | Let a netted rare critter meet the lure condition; rides on critter bait | Tide, Frontier |

### Critters

| Source | Thing (members) | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Birds (bird, blue jay, cardinal, owl, seagull, penguin, duck, mallard, grebe) | Catch and keep a bird | covered | Hybrid Birds, Naturalist songbirds, Duckling, blue jay, crow, owl, puffin, seagull and more in cages (`tools/guides/critters.json`, 143 rows) | none | - |
| Terraria | Small mammals (bunny, squirrel, mouse, rat) | Catch a small animal | covered | Rabbit, dwarf rabbit, squirrel, hamster, jerboa, Legends' rat (`critters.json`, `families/fauna.md`) | none | - |
| Terraria | Butterflies (eight kinds), dragonflies (six colours), ladybug, grasshopper, water strider, rolly poly, maggot, grubby, sluggy, buggy | Net the bugs of a place and hour | covered | Bok's 68 species by habitat and hour (`tools/guides/butterflies.json`), dragonflies, ladybug, roly poly, weevil, stick bug, cockroach, banana slug, ants; the net takes every critter (CritterNet, 2026-12-02) | none | - |
| Terraria | Fireflies, lightning bugs | Catch lights at night | covered | Naturalist firefly (gildable), moth nights (#458), the mothlight draught (lang) | none | - |
| Terraria | Worms, Enchanted Nightcrawler | Dig up bait | covered | Built (#2188): Fish of Thieves' earthworms are the pack's earthworm, dug from wet grass, dirt or farmland after rain too (`exile_core:earthworms_after_rain`), the Alchemy earthworm and a sure compost layer. Before: no worm critter; AI's earthworm is a wheat-seed stand-in | **Earthworms**: digging wet grass, dirt or farmland after rain drops one; it is bait, the alchemy earthworm and a compost starter (soil chemistry #979); Act 0, husbandry | Core |
| Terraria | Frogs, snails (glowing, magma), turtles, scorpions, seahorses, pupfish, jellyfish | Catch the small wild things | covered | Frog, rain frog, snail, tortoise, terrapin, both scorpions, seahorse, blenny (`critters.json`); Tide's luminescent jellyfish | none | - |
| Terraria | Gold critters, golden bug net | Find the 1-in-400 | covered | Gilded critters (town row; `critters.json` "gild") | none | - |
| Terraria | Lavaproof bugs (lavafly, hell butterfly, magma snail), lavaproof bug net | Catch bugs by lava | covered | Bok's Lava Moth (Nether, glows), the fireproof butterfly net; plain nets burn on fire-immune critters (`tags/item/critter_nets.json`) | none | - |
| Terraria | Fairies (pink, blue, green) | Follow a fairy to treasure | partial | Terramity's three fairies, jarred and gildable (`critters.json`); leading is not recorded | Check first: if they don't lead, a freed fairy flies toward the nearest unlooted chest within 48 blocks (Lootr); Act 1, knowledge | Core |
| Terraria | Bait power by critter | Each catch makes a different bait | covered | Built (#2188): `data/<ns>/exile/bait/` gives each netted critter (or critter item) its bite speed, luck and whether it works in lava (Core `fishing/CritterBait`, Tide FORK.md change 15); the Ledger's Fishing page lists every bait. Before: bait is a Create-mixer recipe of plants, flesh, seeds and bone meal (`ledger/fishing.csv`); the inspiration note that bait comes from bugs (`games-and-mods.md` line 328) is not true of the data | **Live bait**: a netted critter on the hook is bait, its kind setting a data map (bite speed, luck, which water): worm fast, firefly night fish, lava moth lava, cave critters cave fish, gilded luck; Act 0, husbandry | Core, Tide |
| Terraria | Prismatic Lacewing (kill a critter to call a boss) | A critter is the summons | skip | Summons are conditions (README § Problems, not keys); the bosses slice owns them | - | - |
| Terraria | Cages, jars, terrarium furniture | Keep critters alive as decor | partial | Jars and cages hold 143 kinds; the terrarium room is designed, not built (#1181, #1480; `docs/diegetics-map.md` § 3.3) | none here (tracked) | Core |
| Terraria | Town critters and licences (town cat, dog, bunny, slimes) | A pet moves in | partial | Town pets designed (#1181) | none here (tracked) | Commons |
| Terraria | Critter pages in the bestiary | Record what you caught | covered | One study per catch; critter pages (`docs/bestiary.md`) | none | - |

## 2. Thin spots, ranked

| # | What | Act | Verb | Size | Owner | What done looks like |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | **Live bait from netted critters** | 0 | Bait the hook with what you caught | S-M | Core, Tide | A data map `exile_core:bait/<critter>` (bite speed, luck, water); a netted worm, firefly or lava moth on the line changes the bite; a GameTest; the Ledger's Fish page shows a bait's effect |
| 2 | **Earthworms after rain** | 0 | Dig for worms when the ground is wet | S | Core | `exile_core:earthworm` drops from dug grass, dirt or farmland in rain; it replaces the wheat-seed stand-in in AI, is live bait (1) and starts a compost heap; ledger row |
| 3 | **Real fish as reagents** | 1-4 | Fish for the reagent | S | Core data | AI's blind cave fish eye, lava eel fire oil and eel slime list Tide's fish (cave crawler, dripstone darter; magma mackerel, ember koi; cave eel) in front of the stand-ins; `gen_alchemy.py` passes |
| 4 | **Element brews for the unused reagents** | 0-2 | One verb per reagent (fumigate, fireproof, dissolve, mark a trail, corrode, muddle) | M | Core | Sulfur, potash, green vitriol, phosphorus, verdigris, litharge and charcoal each key at least one roster brew; each has lang, a chart point and a glyph (`tools/gui/alchemy_scheme/glyphs.py`); a check fails on any unused AI reagent |
| 5 | **Cave water opens early** | 1-2 | Fish the dark pools | S | Core, Tide | `exile_core:fishing/cave` holds Tide's underground fish at Fishing 10; the sea tag keeps saltwater only; `families/fishing.md` table updated |
| 6 | **Salt wash contains the Dissonance by hand** | 2 | Throw salt to turn sour ground back | S | Core, Frontier | A thrown brew converts sour ground in 3 blocks; `problems.json`'s Dissonance entry lists it as the alchemy road beside the Harmonizer (#13) |
| 7 | **Sky lakes have a catch** | 2-5 | Fish above the clouds | S | Frontier, Wilderness | A `fishing/sky` water tag on the Welkin's lake biomes with 4-6 fish and a sky crate table via `tide_loot.py` |
| 8 | **The two missing imbues** | 1-2 | Strip armour; muddle a beast | S | Core | Verdigris oil and leaden oil in AE with on-hit code beside `OilVerbs`; glyphs drawn |
| 9 | **More table effects** | 1-2 | A dish's verb follows its cuisine | M | Core, food | Six to twelve table effects (`TableEffects.java`), each a verb not on a brew (for example a cave miner's meal that keeps a torch lit in wind, a sailor's stew that steadies a boat line); `refine_foods.py` assigns by dish |
| 10 | **Coated rounds** | 1 | Coat your shot as you coat your arrows | S | Core, Tinkers | One coating dips 20 rounds; the round keeps the coating's on-hit; `spellcraft.md` line 62 updated |
| 11 | **Herbs in planters** | 0 | Keep a herb garden by the door | S | Core data | Planters and flower boxes in six `keystone_soil` tags; a KeystoneHerbGameTest case for a potted sunwort |
| 12 | **Critter and plant reagents with no brew** | 1-2 | Breed for mutation; disarm; slide; bear heat | S each | Core | Crocus tonic, pinch oil, slide draught and cool draught in AE; the fairy check (critters row) closed either way |

## 3. Calls for Ian (ruled 2026-12-04: [README.md](README.md) § Wave 2)

1. **Are critters bait?** (a) A netted critter on the hook is live bait, each kind with its own effect by data map, so
   bug collecting feeds fishing from Act 0; (b) bait stays the Create-mixer recipe at Fishing 15.
   **Recommend (a)**: it joins two loose ends you like (critters end at the bestiary today) with one data map, and it is
   the road for the lavaproof bait and the boss lure.
2. **Cave fishing earlier.** (a) Split Tide's 20 underground fish into a cave water at Fishing 10 (Acts 1-2);
   (b) keep them with the sea at Fishing 30 (Act 5).
   **Recommend (a)**: caves are where Act 1 is spent, and a level should open a kind of water, which the cave is.
3. **How many new brews now.** (a) All of section 1's new brews (about thirteen), so every Act 0-2 reagent has a role;
   (b) only those that answer a Terraria gap (verdigris oil, leaden oil, salt wash, flare).
   **Recommend (a)**: you asked for a ton, each is one verb on an existing system, and rule 11 asks for it anyway.
4. **Table effects.** (a) Grow from six to about twelve, assigned by cuisine, so dishes differ by verb; (b) keep six
   and let the XP multiplier carry meals.
   **Recommend (a)**, kept lean: no effect that a brew already gives, so food and alchemy stay distinct roads.
