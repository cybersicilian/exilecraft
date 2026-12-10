# Ticket sweep changelog, 2026-12-09

Ian: "fix and resolve all open tickets in the repository, merging them in, and marking them complete or otherwise tagging them even if you can't actually open the game to test". Agents triaged all 812 open issues, then fixed the doable ones in lanes on `main`. **Nothing here was compiled, booted or GameTested** (the no-build rule); see [the to-check list](2026-12-09-to-check.md) and tracker #3091.

## Totals

- Triage: doable 478, needs_ian 81, needs_art 77, epic 63, play_check 48, done 38, tracker 13, in_flight 10, obsolete 4
- Fix lanes: fixed 179, partial 30, needs_art 4, skipped 4, needs_ian 3, already_done 2

## Changes by subsystem

### alchemy

- #1473 Monster Expansion's five rare organs are now Alchemy ingredients, each keying a brew against its own monster: Stillear (roars don't daze you), Flareward (Flarevein clears and can't take hold), Stoneskin (blows don't stun you), Frostward (the first Frostvein remedy) and Cloaking (Monster Expansion's cloak). (1fb82bc2)
- #1585 All eighteen rare dye plants are now Alchemy ingredients, each one more road into a matching brew (for example Mirage Lily to Mirage, Ochrebloom to Prospector's, Rimebloom to Frostward); none is dye-only. (2cb8b1b1)
- #2108 Ledger brew pages now draw their map in the cauldron scheme's drawn art (parchment sheet, cloud fog, curdle blots, pins, medallion, inked route ending in a cross); the old chart paper, wash, blot and nib textures are deleted. (3c652be053)
- #2929 Throwing's Poisoner perk now works: a second, different coating on a blade goes on as a second coating, a throw carries both, and both apply on hit. (408bf67bec)
- #2930 New quick-drink key (Y) drinks a flask from the brew bandolier on your belt, or a loose flask in the hotbar or off hand, without letting go of your weapon or opening the inventory. (a239798f77)
- #2931 Each player now sees their own fog on a shared Alchemist's Cauldron, instead of the fog of whoever worked it last; the cauldron's view code moved into a new CauldronFog class. (734f40ae)
- #3030 Fourteen alchemy ingredients that used vanilla stand-ins now use the pack's real items: truffle, coffee beans, ember pepper (chili), goat milk, bramble berries (blackberry), reed, pearl, lichen, gold dust and shardglass dust, plus four vanilla fallbacks dropped. *(partial; issue left open)* (1d867997)

### automation

- #2729 IE's coke oven now has its own yard. A courier carries coal from nearby chests into the oven and brings the coke and creosote buckets back out. The oven panel gets a Yard setting and a Jobs band with a row per load. (68775837)
- #2856 Cook's Table dishes that need prep and a pot now go to the prep board first, then the pot, as two stages in one Jobs row. The total time is unchanged. (133916fd)

### boss

- #1168 The Occultor (Prism Choir citadel mid-boss) has a new verb, pin its shadow: you set a beam's path ahead of it so its shadow lands on a pin, instead of holding light on it the way the Keeper of the Meridian fight works. (699fd2ad)
- #1594 The Slag Regent's Forge now stands in the Nether straight below the Foundry, just under the roof hollow at (0, 0). You reach it through an antechamber, a tunnel and a ladder well, and the Kindled Crucible only works at its great furnace's mouth. (64562fcf)
- #1944 Kaplan's Keep now has colliers working the Bailey clamps, lava spits that bubble then jet beside the Causeway, a postern in the donjon with Einhar's tally continued on a lectern, and its name on the compass bar and in the Ledger's Places. (8aba061d)
- #2048 The Splinter Matriarch now plucks strands to rain shards down their shadow, restrings a thinned web (players can burst it), and snapped strands fall as shardglass ridges. (03084548)
- #2050 The Splinter Matriarch's first kill now drops more than repeat kills (9 Shardglass, the Fang, a gem, 12 silver), and Shardglass becomes a Tinkers binding and plating material with the Unbinding trait. *(partial; issue left open)* (577261d6)
- #2052 The Mossback Engine's rolling plate add now has its own model, skin and clips (wobble, roll, topple, crack, death). (058512f3)
- #2060 Splinterlings (and shardlings) now keep their feet planted as they walk and climb, and lie flat against a wall when they climb it. (cb6ce30c)
- #2062 Mossback Engine model: the living woodlouse now shows under the brass casing: grey chitin in the joint gaps and behind the cogs, a living back under each shell, a pale belly, chitin legs in the piston sleeves, and casing cracks that open onto bleeding shell (written, not yet baked or landed). *(partial; issue left open)*
- #2069 Vohr Ym Terat gains her Dissonant encore at 25% and her Hollow counter, and three GameTests cover her shadow, her Unpaid hang and the Great Reap. *(partial; issue left open)* (1dbdc559)
- #2076 Boss-trial loadouts, the trial backup and restore, and the fight log's loadout.items now include every Curios slot, named curios.<kind>.<n>. (ea92eef41e)
- #2082 Boss bones that a clip scales to nothing (the Orrery's resting bolts, the Matriarch's shatter/burst/reform/death parts, Vohr's flattened neck) are no longer drawn. Those collapsed bones were the model-side cause of the NaN black blocks under shaders. (fcf796e62d)
- #2165 Six new GameTests for the reworked bosses, plus a fix: the Gale Orrery's syzygy no longer hits 2 blocks past either end of the lane it draws. *(partial; issue left open)* (f57c4cc7)
- #2254 The Splinter Matriarch now pays her Splinter Core once per player present at her kill, like the other Frontier bosses. (af9f25f0)
- #2718 Every boss plan now has a Wreck and passives paragraph (how much ground it breaks, what it does at rest and in the fight), and the roster table matches the plans. (625bc46a)
- #2738 Wounded bosses no longer lean off their planted crutch arm, fall in step when you arrive mid-topple, and hobble without flickering to a kneel between pushes. (157e6c97)
- #2835 Breaking one of Kaplan's clamp hoops drops a Bellwood Billet, and breaking his axe beard drops Kaplan's Beard, both laid on the Span's deck. (f2fa9d18)
- #2836 Kaplan's thigh and shin hitboxes now follow his legs as drawn mid-stride, and his body hitboxes drop with him when he straddles a pier. (b4318b89)

### chemistry

- #975 New CI check: every Chemist's Chart compound must have a source and uses in two systems, or an issue that owns the gap. (c1797f41)
- #987 Photography chemistry: tannin develops film, salt-fixed prints fade in sunlight, and the new Hypo item (sulfur boiled in lye, Act 3) fixes them for good. *(partial; issue left open)* (4c6b8dd5)
- #2294 The electrolysis cell now pours its gases into a tank next to it and hands back the empty buckets; in the lab ladder the cell is the tier-3 part (Act 3) and the vent moves up to tier 4. *(partial; issue left open)* (c4a2f41f)

### combat

- #1173 Charge cells, a third kind of ammunition: a rechargeable FE cell (40 shots) carried in the bullet slots or the bag, filled at any FE item charger, and fired by guns with the new Coil barrel form. *(partial; issue left open)* (54e25a03)
- #1456 Sledge hammer, broad axe, scythe, dagger and sword now swing with Celestisynth animations under Better Combat; hitboxes and damage are unchanged. (062931ca)
- #1474 One-dodge GameTests cover the Adrenaline burst roll and the Dodging XP from a roll; Dodging's Ledger text now names the roll. (d8a6a099)
- #2945 An underskilled wielder's Tinkers modifiers and Apotheosis affixes now go inert, like their enchantments already did. (103c0ebd)
- #2946 Every Tinkers head material that can still be made now asks a wield level, and a check fails if one is left out. (fe45b50f)
- #2986 New Obsidian-faced shield plating (three obsidian on any Tinkers shield): a raised shield facing a blast takes no damage and no knockback. (2dee1abf31)

### companies

- #1847 Shared asks (hunts, clears, bounties, undertakings) now credit party members near where the ask was met; a town hunt's head counts on each member's own promise. (ea3c3cb4)
- #1848 House members' plain cloaks show the house banner, nameplates show «House» in gold, and party members appear on the atlas screen with their name on hover. (657b6173)
- #3013 A party is now a vanilla scoreboard team, so Superb Warfare's IFF marks party members and ally checks (area blows, spells, Share and Divide the Spoils) spare them. (038ccf22)

### defence

- #1911 MineTorio construction robots and the town's menders now share one repair list: a mender leaves a ghost a robot was promised, and a gap a mender takes holds the robots off it, so each broken block is mended once. (84e2737b33)
- #1912 Killing grounds and lures: barbed wire and claymores on the way in make fighters less keen on that stretch, and a bell a player rings by hand, arrow or wire draws the invasion's next wave to its side. (4e61b68bb3)
- #1946 Command Post prep list: a listening drum now counts as the sappers' answer (and rings the nearest alarm bell when it hears digging), and sea wall, floor and sortie show counts instead of '?'. (c1c9baa481)
- #2980 Pitch arrows: eight arrows around one cinder pitch (dropped by every Cinder Host invader) make eight. They fly alight from a bow, a dispenser or the arrow turret and set what they hit on fire. *(partial; issue left open)* (f62dcf5f)
- #2983 Command Post: a spotter's glass fitted to the post lets you mark a spot in the tactical view, and every fire control within cannon range (48 blocks) shells it for 20 seconds. *(partial; issue left open)* (93eb0b15)

### defense

- #478 New Act 1 Musket Turret: it fires Iron's Arms bullets taken from the ammo crates next to it, with a musket's shot, out to 24 blocks, once every two seconds. (8b15e436)

### depths

- #1487 Running Create machines and working Oritech machines now hum to sculk every two seconds: a calibrated sculk sensor on frequency 14 picks them up, the Warden hears them, and wool hides them. (ed6a5d1016)

### dyeing

- #985 Alum, green vitriol or tannin used on a placed coloured block (wool, carpet, concrete, terracotta, stained glass, candles) shifts its colour within the 16 vanilla colours and trains Dyeing. (f6cc6d8b)

### dyes

- #1537 The Dyer now sells the 16 paints, the two coats and the effect dyes of rare plants that grow around its town, and buys rare dye plants for coins. (d6e113f0)
- #1567 Row dyes now colour mob heads, carved pumpkins and blocks worn as hats (head row) and the elytra worn on the back (chest row). Tinkers' slimesuit was already dyed through its armour buffer. (a96dd024)
- #1586 Wispbell, nightsedge, ashpetal, soulwick and starwort now draw their glowing parts full bright, both planted and potted, through a flickering emissive overlay layer. (b401fc6a)
- #1596 Glow Coat paint now really glows and blooms like glowstone under the Exile Lantern shader pack, and the block keeps its own material. (d01e1308)

### exile-ai

- #1662 The world turn now reads what players did in quests: a slain figure dies and their titles pass on, heirlooms move, backed claims grow stronger. A new seasonal director pass opens at most two questlines per realm each season, and only quiet ones after a loud season. (191e7834)
- #1664 Each world now gets one saga: a central conflict from its own history (an old claim, a usurper's line or a raiding beast), with beats that cite ledger events and are spread across the act bands. (f367b4be)
- #1698 The two event budgets are now one (Storyteller.day). Letters from Exile Core can carry two or three clickable replies on their last page, and clicking one gives the answer. *(partial; issue left open)* (aa50d74e)

### fauna

- #1481 Frogs now leave a froglight in the colour of their climate when they eat a small slime, which makes froglights an Act 1 light. Tree frogs drop them from magma cubes too, and brushing an armadillo trains Husbandry and Farming. (9544b2b3)
- #1498 The Drop the Meat generator now picks the cuts for Critters and Companions and Hybrid Birds animals from their Systema taxonomy alone; the hand-placed list is gone. (efba4353)

### food

- #747 The 'Exile food chart' Office sheet now matches the current food files: 2970 rows, up from 1280.
- #1381 Bell pepper crops, jungle giant-pepper patches and wild patches now give only red peppers. Jungle temples no longer hold dark or pale pepper seeds. The 51 dead coloured-pepper food rows are gone. (1419164d)
- #1402 Using spice mix on a smoking station seasons the meat or sausage inside. Once smoked, it comes out Spiced, and dishes made from it grade one step higher. (4bebf4cd)
- #2522 HarvestCraft 2 fit checked against the real 1.21.1 jars: maple syrup now uses its registered id (maplesyrupitem), the HC2 outputs and ledger rows are regenerated, and the 18 HC2 fruit blocks have proper names ("Apricot", not "Apricotitem"). *(partial; issue left open)* (eafd26bb2f, eca51fbef3)
- #2923 Food inside an open chest now shows how its room keeps it: a snowflake, cask, sunflower or flame icon with the spoil-rate figure (×0.5 and so on), and Alt shows the words. (39d5e5447c)
- #2924 Food made by Create's mixer or press is now stamped as it goes into the basin's output. The player who last loaded the basin, by hand or by throwing an item in, gets the grade and Cooking XP if they are within 32 blocks. (ba46aca98f, d5d3cd80eb)
- #3031 Kitchen intermediates are now marked by hand: 87 food rows carry "intermediate": true, and tools/progression/kitchen_intermediates.json lists the ones that are not food. check_foods.py fails any complex dish's recipe that has no intermediate, except the 245 on an exempt list. The Cook's Table rabbit stew now takes bone broth. (5c668ac996)
- #3032 Savoury and spiced ingredients now raise a dish's grade on every cooking path: furnace and smoker, crafting grid, prep table, stump, curing rack, and Create's mixer and press. Dishes made at the crafting grid are now also stamped and train Cooking. (e0882864be, ba46aca98f)

### forms

- #1107 Werewolf unlocks now work: Keen Nose shows wounded creatures through walls in beast shape, a howl (crouch and look straight up at the night sky for two seconds) calls the change on any night at 45 and calls your tamed wolves at 70, and at 99 the full moon no longer forces the turn. (a43614d1)
- #1109 Lich unlocks now work: Grave Sight shows the undead and spirits through walls, a gem used on a block in your home becomes a Phylactery you rise on after death, Command Undead turns nearby wild undead to your side for a battle, and Archlich raises four wither skeletons that guard the phylactery. (56276cec)
- #2838 Other players now see a vampire with pale skin and red eyes: the vampire's built look is drawn on the palest skin tone of its own kind with red irises, including the vampire's own first-person hand. (d88ccd51)

### gametest

- #2090 The Regent pummel, Orrery ring, Keeper shape and health-ceiling GameTests now wait until the chunks under their bosses are ticking before they spawn them, so a run's random origin can no longer leave a boss frozen. (59b39e76)
- #2913 GameTest mock players no longer crash tests: Exile Core's synced attachments now skip any player whose connection can't take NeoForge's attachment sync. (1961dd0e)
- #2914 The radiation GameTests now pick the fuel ports' radiating source by its tag, so the waste drums and RTGs added as a second source no longer break them. (6bde8b0c)
- #2915 Exile Command's dev runs and GameTests now load the converted Millénaire blueprints, layouts and stage structures from datapacks/exile-world (dev-only source set, not shipped in the jar). (7dee376a)
- #2917 The coin turret now accepts gem bead coins (it looked for the old metal coin tags); townsfolk keep their own town's clock; the Commons GameTests are isolated from stale test towns and chests and updated for the hostile-shop change. (a2b5f5b2)
- #2918 The kiln now re-reads its wall upgrades before packing fuel, so a speed upgrade no longer leaves it short and unlit; six other exile-core GameTests fixed for test-harness quirks. *(partial; issue left open)* (eb57bc7b)
- #2920 Tinkers GameTests: prefab and gun fittings lay only beside parts, the vise's hand bench shows six inputs so part swaps work, and stale test subjects are fixed (pigs for poison, worktable-only stick check, Gummed boss slow read from GummedModifier.pin). A hushed hit now marks its victim at LivingDamageEvent.Pre. *(partial; issue left open)* (c6e0a848)
- #2921 Legends' GameTest server (and Lens's -PlensWithFoundry run) now carry Exile Ramps, which Frontier requires. (1c7eeed2)
- #2922 Core magic-run GameTests: the belt test joins its belt before reading it, the Experience Lantern is read sideless, the scribe's table check holds the glyph's Resonance price in a test purse, and the snuff test empties the joined player's inventory. *(partial; issue left open)* (a91f06b4)

### gear

- #3018 Immersive Armors' Wither, Warrior, Heavy and Wooden sets are now Tinkers prefabs: Wither withers, Warrior's Raging on armour hits harder the more you're hurt, Heavy's Immovable takes away knockback, shoves and hooks, and Wooden is Act 0 armour that catches arrows. (75577bf1)
- #3021 Chests and mobs that used to carry Immersive Armors' pieces now give graded prefab legendaries (wither, warrior, heavy, divine, wooden) with rolled materials. (7e41d76b)

### genomics

- #1012 The Ledger has a Breeding page under Nature: pick two seed lines you carry and it shows each gene's odds in their children before you plant. (e58df581)
- #3033 Crop mutations now cover every climate band: rutabaga, lentil, taro and arrowroot crosses are new. A new resonance condition lets wheat beside candleberry, with 1,000 R of Resonance stored nearby, give Ars magebloom. The Breeding page lists every cross you know about, with its conditions and chance. (4d71a002)

### holders

- #2686 Holders now work with the world: a seed packet feeds a composter, chickens and parrots, seed recipes at stations draw from packets, and a worn backpack's seeds fold into packets. (8710c639)
- #2713 Hired farmhands now replant harvested crops from a seed packet pinned by the field, keeping its line, and every seed they sow keeps its genes. (28433faa)
- #2714 The critter jar shows its critter alive in the glass in your hand, hotbar and on your belt, and becomes a small terrarium with several critters when set on a shelf. (fc724740)
- #2715 Bees kept in a bee box now count as discovered in Complicated Bees' breeding tracker, the same as loose bees you carry. (9125e0c4)

### invasions

- #1166 Two more invasion leaders now have their own move: the Gleaning's elder steals the biggest stack and blinks away at the edge of town unless it is caught, and the Eclipse's leader takes a new trick from each Starfall crater it stands in. (7799f4ac)
- #1172 Sour rain now turns weathering copper green faster under sulphurous air, and an Act 2 sour rain over the Dissonance is written; it starts once the Dissonance biome exists. *(partial; issue left open)* (caf834e9)
- #2287 Act 8 gets the Eclipse, a daytime hunt by Starborn after the Dragon led by The Starfallen, and Act 9 gets the Engine Crews, a night raid by the war engines' crews; both have optional 'repel it' advancements. (382f823d)
- #2994 The Gleaning's elder now heads for the store holding the biggest stack nearby instead of the nearest store, and can't blink while it carries it (GameTest added). (22c92c10)

### laser-grid

- #1248 The spatial IO port's beam payment now survives AE2 renumbering its transition lambda and fails loudly if AE2 moves the payment; a new GameTest runs a real spatial transfer on the beam charge. (c1a1ca824d)
- #1346 Laser Mirror has a second face: a redstone or wiring signal swings the beam to it, and the wrench turns whichever face is in use. (72a3e8f8ce)

### lore

- #1677 No new code for this issue in the sweep. Its earlier work stands: sites exist before spawn, delve interiors are built, and as of #1685 the ledger's sites reach worldgen. *(partial; issue left open)*
- #1685 In a world with a history, each faction capital is built on its people's seat from the lore ledger and named after it, using the same name the Chronicle uses. (83fec29aea)

### magic

- #2393 Magic docs now say, mechanic by mechanic, what the pack keeps, merges or cuts from Psi and ChromatiCraft, and that Psi itself (it has a 1.21.1 release) is not added. (de3a29fd)
- #2904 The Arcana bench's observatory tier now needs open sky over the bench (glass counts), and some workings come off only at night or under the right moon: the archmage book at night, end crystals under a full or gibbous moon. (e2816753)
- #3042 Sneak-use a wand or staff on the Arcana bench to break it and learn its new words: Iron's spells go on the learned list and Ars glyphs on the known-glyph list. Its other cards come back to you. A wand with nothing new to teach stays whole. (cd226da309)

### materials

- #1371 Tungsten dust has a source: crushing wheels grind a tungsten ingot into it, and it shows in the Ledger again. The ledger now points CelesTech's gases at ChemLib's fluids, the Tinkers mod-metals list is trimmed, and radon has a materials row. (2d4bb613)
- #1387 48 food recipes now take shared item tags (#c:) for rice, onion, dough and the like instead of one mod's item. Salt uses one tag, CelesTech implants and the ME controller take tags too, and the dead osmium and quicksilver crushing recipes are gone. *(partial; issue left open)* (23ac5066)
- #1507 Osmium now has its own job: contacts and pivots that never wear. The Bedrock Extractor's drill turns on an osmium pivot, and the laser receiver's beam contacts are osmium nuggets instead of platinum ingots. (7480c918)

### multiblocks

- #2301 The grand assembly table is now a formed machine: the table between iron or steel ends, with a press and a deployer over them. Formed it works a 6x6 grid, and an empty hand on the press or arm crafts the whole batch; unformed it works as 5x5. (7528cab8)
- #2305 A formed kiln's bricks glow while it fires, and a new GameTest forms a 3x3x3 kiln, fires a load through its parts and unforms it. (956800a6, 97935bc4)
- #2306 A formed bloomery's shaft glows while it works, the ore is drawn sinking down the shaft, and a new GameTest charges, pumps, taps and unforms it. (97935bc4)
- #2345 Teleporter pads: an Act 9 formed pad (quartz pad, glass coils, iron ring). Two pads with the same item in their key sockets pair, and using one sends every body standing on it to the other, at a high laser cost to both pads. (9df83a53)

### npc

- #724 The Arcanist now moves into town once the Splinter Matriarch has fallen. Holding an Iron's scroll no longer brings him. (c8761383)
- #1901 Travelling merchants carry a town's fresh news to the next town. People there hear it as a friend's word, worth a third of the deed's regard. (7e3fa8f6)
- #1902 A townsfolk couple who have been together 30 days now get married. The whole town gathers at the square at the next market hour. A burial draws the dead person's friends and family to the grave. Players who come are remembered and liked a little more. (01247d0a)
- #1903 Townsfolk who are tied to each other now stop and talk at the market hour and in the evening: they face each other and trade a line about what they are to each other, a fight about to happen shows first as an argument, and Gossip's Eavesdrop lets you hear the news they pass. (5367a82d)
- #1904 Gossip perks now work in play: Name Drop and Spin Doctor are new talk options, Busybody (Gossip 45) shows who is tied to whom on the Census Board, and Introductions (Gossip 70) makes merchants carry word of you to the next town. (031d2e13)

### pack-config

- #859 Exposure: the camera, camera stand, lightroom and film developing are made at the workbench; the four films are now made in the Chemist's lab (tub over a fire). (c80f54ab, 8761d19f, ccbf21b3)
- #961 Twilight Forest: the six Traveller's gear pieces and their modifiers are removed. Each ability is covered by a system the pack already has: Paraglider, Cirrus Amulet, the roll, Neo Vitae's frost sigil, flasks, Stealth, and Tinkers' slime boots. (714d0cd5)
- #1391 The Synthetic Capsule now uses polymer instead of an emerald, the Villagers Feast uses bread and a baked potato instead of emeralds, and the Aquarist's Guide is hidden and has no recipe. (a73cfeb7)
- #1398 Fish of Thieves follow-ups. Its fish now need Tide's fishing waters (sea at Fishing 30, cave at 10, storm at 75) and have food rows. Wild pineapples are now Fruits Delight's. The fish-bone beach scatter is off. Cyberspace polymer counts as the pack's plastic, its graphite fibre uses the pack's graphite, and its dimensions are locked until Act 7. Create Cafe pomegranate tea is back. The pelt rug species models have ledger rows. (e623c515)
- #1414 Fixed two sets of boot errors. Exile Core's Dynamic Trees leaves no longer get Moonlight leaf piles or hedges, which were behind 174 load errors, and now shed their real tree's leaf pile. The Oritech laser mirror and receiver recipes now load only when the fork's items exist. (45cf91a2)
- #1475 Golem Magicka is pinned (1.1.2). Summoning's golems can now cast Iron's spells from their own mana. Only netherite (Act 5), pyrium (an Act 5 loot-only trophy) and sculk (Act 6) parts give mana. Gold's mana and the mithril material were dropped. (22f1a9ca)
- #1548 Oritech turbofuel now burns in Diesel Generators' engines as the richest fluid fuel (32 MJ a bucket). Steam's chiller use is recorded in the ledger. The old 'Palm wood is Crabber's' design call is marked superseded. (bbffea4f)
- #1624 The audit tools now read what the game does: a lang name alone no longer counts as an item, Mantle fluid transfers and Tinkers fluid effects are indexed, a chest that rolls a cut item fails check_holes, and the tools treat vanilla stonecutting and cooking recipes as re-pointable. Exile Core gains a GameTest that a swap lands on those recipes, and a boot-log line listing recipe types whose ingredients the swaps can't see. (28dd7fcf)
- #1650 One cooking oil works in every pan: Kaleidoscope's oil joins #c:cooking_oil and Rustic Delight's tag, Kaleidoscope's pot takes Cultural Delights' bottled oil, and the pot now gives the empty bottle back. (fe3873ba)
- #1808 Joining a world no longer shows join messages from Ars Nouveau, Effortless Building or Observable, and CSC no longer uploads flagged schematics to its author's server. (7e5802d5)
- #1833 The family manifest now lists the meat and fish family (20 animals plus 27 open variants) and the brew family (flask, draught, coating), so the pack audit can check them. (7e747cf8)
- #2367 Create: Deep Seas 3.4.8 (beta) is pinned in the pack on trial, for sealed hulls and underwater travel. *(partial; issue left open)* (016fd959)

### perf

- #1362 CelesTech's night sky (stars, planets, glows) no longer allocates fresh vectors, arrays and lists every frame; it reuses storage and the look should be unchanged. (00869143)
- #1394 Quark's handlers of one game event now share one Zeta wrapper instead of each making its own (GUI layers every frame, living-entity ticks); Sable's particle allocation is recorded as kept. (1c55f7c0)
- #1492 Fixed a chunk-meshing crash (More Culling, null face shape on sculk vein): our deferred cull-shape fill can no longer be read half-built from another meshing thread. (217da606)
- #2261 Less per-tick work: combined accessories re-sync only when something changes, a wire change re-walks only its own network, and Exile Core's entity tick hooks share one server-only listener. (474dbaa35b)
- #2724 Monster Expansion sounds now carry their stated range (64 blocks, one at 128), not Minecraft's default 16. (4966f6b21e)
- #2864 Town and outpost chunk-loading tickets now match each claim exactly: a town that drops a tier stops force-loading its old outer ring, and stale saved tickets are dropped on load. (dc45cc45b8, 39c632f204)
- #2872 Caravan check reads a caravan's route position and builds a Traveler only when a player is near; reversed town roads are cached by route identity instead of copied every lookup. (81731da3)
- #2873 New tools/perf/wall_lanterns.py scans saves for Amendments wall-lantern states; none are placed in any copied save, so the light_level schema stays as is (about 30 MB at stake). *(partial; issue left open)* (41ce432f)
- #2877 Distant Horizons gets a quality cap (LOD radius 128 chunks, vertical/horizontal quality LOW); 3.4.1 key names confirmed; memory-budget and DESIGN-CALLS say DH is back and capped. (53a52d42)
- #3075 The creation sheet's figure and Look cells now prepare their skins in the background: the figure keeps its last look until the new one is ready instead of stalling a frame. (97fed2b1)
- #3076 Chisels & Bits' block reflection cache now actually hits, which should cut most of the 16-second first Creative inventory open. (a0b6dec7)
- #3081 The world list no longer reads each save's character file on the render thread: rows show a brief loading strip, then their characters. (ff79423e)
- #3082 Every Compat no longer builds its dedicated tab's default stacks on every other creative tab's contents event, which made Creative inventory opens slow. (9ade0671)
- #3083 Ledger Catalogue search now checks each entry against the filter chips once, inside its 4 ms per-frame budget, instead of re-filtering the whole result list every time it grows. (bebd891d)
- #3084 The world is no longer rendered hidden behind the sleeper register screen, which fully covers it. (a733c62c)
- #3085 Stale chunks catching up on a world update now resend each touched chunk column once per tick instead of once per replay (16 packets for a 2x2 batch, not 36). (9e4faa92)
- #3086 Viewer tables are packed only when a remote player needs them, and the packed bytes are reused until the next /reload. (08c31fb7)
- #3087 Ledger recipe pages lay out newly read slips without reflowing earlier ones, and draw and hit-test only the open page; resizing now relays the slips correctly. (982f4daa)
- #3088 Town growth no longer scans a town's stores and work claims on choices that stop before checking cost. (70204bf707)
- #3089 Machine plates out of range or hidden by F1 are skipped before any render setup, and the host plate pass no longer flushes when nothing drew. (6238aafb09)

### player-power

- #1176 A flask worn in an accessory slot now drinks a charge by itself when a limb or the mana bar runs low. Heart Containers are fitted at a cryopod instead of eaten anywhere, and the pod's panel shows the count. Glow berries keep a fairy that follows you and lights the dark where it hovers; a blue fairy also makes nearby ores glint, and a green one shows hidden creatures. (bedbc9ec70, ce43b8badb, b34315429f)

### power

- #2700 Forming any multiblock now fires a progression trigger, so Landfall's Windmill node fires when you form the tower mill instead of when you place a bearing. Speed upgrades turn the mill's sails faster. The windmill gets a GameTest and its missing panel name. *(partial; issue left open)* (d340d77732)
- #2891 MineTorio red and green circuit wires now hang from a power pole's or transmission tower's head, beside its power cable, instead of running to the base block. (d1eb344a38)

### realm

- #2311 Player houses can swear fealty: a SWEAR order swears a free player realm to a greater realm nearby, and a landless company that swears to the realm its town stands in is granted the barony under its town. *(partial; issue left open)* (1b15f9f2)
- #2312 NPC rulers who are crafty or ambitious now sometimes forge claims on a neighbour's barony nearby, with the same gap, discovery chance and grudge as a player's FABRICATE. *(partial; issue left open)* (0d67e53b)
- #2313 NPC houses now court players' characters: an ACCEPT order takes the best match offered that season, the NPC spouse joins the player house, and both houses gain marriage claims. *(partial; issue left open)* (5dc0d928)
- #2315 Player houses can now order two new schemes: ABDUCT an heir, who is raised as a ward in their house, and EXPOSE a plot against them once it has shown a warning sign. *(partial; issue left open)* (ae2fb00d72)
- #2317 A player house now has a succession law (LEADER, HEIR or ELDEST) and can name an heir; when a character is deleted, their seat retires and their titles pass by the house's law. (fdfd4266b9)
- #2318 New Realm page in the Ledger's Self chapter: your house, titles, claims with their source, pacts, grudges and the plots you know of, shown as icon rows with plain words on hover. (f48231d197)

### sim-core

- #2319 The game says which contract it speaks (speak 2) when each sim link opens, and turns that system off with the database's reason if the database refuses. (33a4976f2c)
- #2320 Each world now uses one SpacetimeDB identity for its history, economy and factory lines; an economy pushed under its old separate identity moves over once on its next link. (2ab7f62ba3)
- #2321 Off-screen sieges, beast raids, floods, sacks and coin moved by tithes, loot and tribute now hit played towns in the economy: their townsfolk die and are buried in game, and their treasuries and stores fall. (76ab631509)
- #2322 The realm's seasons now turn on the economy's database clock, so a season passes while the server is off; the game reads the seasons back and a reopened save goes on instead of rewinding. (ac2178c4)
- #2323 The world's price level is now stepped at the economy database's dawn from its own towns plus a census the game sends; the game reads it back and steps it itself only while unlinked. (24caa252)
- #2326 The economy's database now plans and builds the links between the towns it runs (trail to road to train, from town stores and builders); the game reads the progress back and paves it. *(partial; issue left open)* (9f914672)
- #2327 The sim module's check.py now also checks the published sim_contract row, what the speak reducer serves and refuses, and a realm season turned on the sample economy's towns (that land's seat holds the economy's people). (0dd9630c8d)
- #2364 A server back from being off now also moves the Serene Seasons clock and the calendar forward by the same jump as the day time, players online or not. The forward-only catch-up rule has a unit test. (9d8a934038)

### skills

- #1823 A town's Scribe now offers to rewrite one skill for coin: its perks clear, you get one pick back for every two perks, and the fee goes into the Scribe's purse. (de93f67f)
- #3014 Getting Lost now trains while you travel off every map you carry: past a map's edge, or on a part of it not yet drawn. (c66eb081)
- #3015 Bushcraft now trains when you sleep a night on a sleeping bag 64+ blocks from any home or town. (d3f9e43a)
- #3016 When a townsperson moves into a bed a player placed, that player gains Property XP, once a day per tenant. (995f80fee7)
- #3017 Gossip now trains from overhearing two townsfolk, Tidying from the sort stud, Cybernetics from each CelesTech implant use, and Watchkeeping from seeing a raid muster while on watch. (ad42ab128d)

### soil

- #978 Rain under sulphur dioxide now sours farmland: its pH drops until crops that dislike acid slow, quicklime or slaked lime brings it back, and Jade marks the soil 'soured'. (bb95840d)
- #979 Soil now has a pH beside its N-P-K. Crops that dislike acid slow on sour soil, lime raises the pH, and bone ash, potash, saltpeter and Haber ammonia each restore their own nutrient. Jade shows the pH line. (7d2f29c5)

### spacetime

- #2433 The story's ties and renown (Bonds, Renown, Epithet) now run in the Rust rules crate as story::ties, checked against a golden file the Java writes. (fb449ace5e)
- #2437 The SpacetimeDB module can now plan questlines over a world's own history and keep each character's ties, renown and memory and each place's pace tension, through new reducers and views. (9789b69fc2)

### spellcraft

- #1518 Lay a wand or staff on an Arcana bench cell and use cards on it to add them to its deck, in order. Sneak with an empty hand to take the last card back. A card the wand won't take stays in your hand. The bench shows the cards along the wand. (f7667eb7)

### tests

- #1995 Legends GameTests: faction tests skip (logged) without their mods, each invasion-leader test runs in its own batch, and the terrain, snare, thief and toll tests no longer trip over the one-block template's barrier roof and walls. (426e0fcbae, 97343eb671)
- #2850 New SealedGateLockGameTest: an End frame outside every gate takes no eye until the Wither falls, and a guarded gate opens only on its own guardian's flag. (8a2c5e796f)
- #3038 Clean-room pass cases: in a clean room the implant table no longer answers sala_sucia and the AE2 inscriber takes its logic-processor task; the shared gametest/TestRooms helper builds both the stone room and the clean room. (205dfcb783)

### tools

- #1545 The purpose audit now reads loot that structures' processor lists add, stops listing recipe types the ledger has already cut and mobs whose spawns are removed, and the content index stores what is inside each structure piece. (19a33adb5d)
- #3012 tools/skins/folk.py now has all seven residents added by hand (piglin prisoner included), and hair is optional, so rerunning it rebuilds residents.json exactly. (6f1217a3f2)

### town

- #1177 Town notice boards now post bounties on dangerous animals seen near a village. Killing the animal near town, or bringing it in alive in a jar or cage, pays from the town treasury and raises the townsfolk's regard. Hunting's Bounty perk shows every bounty on the board and puts the animal's last sighting on the compass bar. (36985ed5cdb53a6b9c6e6ee284ec7b48ee5be63e)
- #1178 Museum prestige now unlocks the Zoologist's later wares: a tinted jar at 5 species and a fish tank at 15. Above 20 species, your first Archivist study each day lets you keep the drop. *(partial; issue left open)* (18db8bae8ab8a8bdeccada7567dda95dddad980b)
- #2229 Townsfolk now greet Rogue and Oddball characters and every origin background, with 14 new trade-specific conversation options for the new backgrounds and origins. (76d302aec6ec900f9a40143d5d03c8a77fc272a9)

### towns

- #1686 Rooms in the Settler and Starwatch capitals are now typed by what they were built as (the throne hall counts as a town hall, the market floor as a market hall, the taproom as a tavern), and /exile scanroom shows a room's type. *(partial; issue left open)* (00e1fb51)
- #1860 Drawing a town's yard cart or barrow off the town's ground, or breaking one, is now a witnessed theft from the town; your own carts never count. (fce16bfa)
- #2781 Surface towns now open shop, work and sleep by the sun over their own place on the globe, not the world clock. (096b52ee)
- #2936 Towns now get a dock from a rope knot (Supplementaries or Farm & Charm) or a Dusty Decorations anchor at the water, so river towns can open RIVER links. (84ec5b43)
- #2937 Town safety moves back toward 50 by 1 point a day, so a lost or won raid wears off in about two weeks, and a resident's death on town ground takes 3 off safety. (03fe5a28)
- #2938 New MigrationGameTest: two linked towns ship grain between them, and an unhappy townsperson moves to a happier town that has a free bedroom. (39c632f2)

### townsfolk

- #1526 Towns get two new trades: the Collier chars timber into fuel at a kiln's hatch, and the Bookbinder binds paper and hides into books at the lectern. (e3d542aa)

### ui

- #707 The Holotablet no longer has Wiki, Blueprints or Stuck? apps, and its hold-to-view keys are gone. The Ledger has a new "Space-age machines" process for building CelesTech machines with the Structure Loader and Structure Assembler. (f0dbb43dac)
- #1404 Alum is now made in the Chemist's lab from clay, sulfur and potash, and shows KAl(SO4)2·12H2O. Bottled, scrolled and netted butterflies, Fish of Thieves variant buckets and Supplementaries jars and cages holding a mob now show their creature's Latin name. (dfbfecf59c)
- #1759 The HUD's limb figure now has your species' shape (a Coilkin's coil, a Mantlefolk's arms, a Myrmid's antennae), drawn from the same body plates as the Ledger's Body page. (37a431c5)
- #1771 While the Catalogue holds a search, an open container dims the slots that don't match; Backspace clears the search and the dimming. (f40edf39)
- #1969 Character cards in the world and server lists now show the vanity clothes each character last wore. (8d39af0f)
- #2146 The Census Board is now a world board everyone nearby can see: a face card for every resident (point at one to read their work and what's on their mind), then letters left behind, the dead, and who's waiting to move in. (f7b69db1)
- #2842 Bestiary Habits hovers are shorter: 33 behaviour lines (plus Frontier's sand swimmer) cut to 150 characters or fewer. (d1859c7f)
- #3008 Removed the unused rules/surface core (Panel, Widget, Style); docs/surfaces.md updated. (b4e983ae)

### vehicles

- #912 Astikor's seed drill holds its seed over spent soil and shows a brass EMPTY mark, and pulling a loaded cart costs calories by load and distance. (95b2aac0)

### worldgen

- #1312 Birt dwellings, each with two birts, now stand at the foot of some wild Dynamic Trees birches in birch and flower forests, so birts have wild homes again. (ae330d78)
- #1455 Celestisynth's lunar craters, wintereis spikes and zephyr deposits now generate only from the Hardlands ring outward (Acts 5-6). (c1e6c2a4)
- #1489 Town road gates now get a lit signal campfire on a hay bale beside their signpost. Its tall smoke marks the road's end from far off, and the town relights it after it burns down or rain puts it out. (fa10dd8c)
- #1557 The ziggurat's seven floor themes now raise the pack's own monsters alongside the vanilla ones (fallen knights, ghosts, dread thralls, scarabs, Twilight spiders, ferrouslimes, Goety and Iron's illagers, desert creepers and endermen, the flameborn, gale-riders), and the rosters get harder as the climb passes each act. (36e42c59)
- #1569 World update files can now carry rename_blocks, so blocks from a cut mod in old land load as their replacements instead of turning into air. (a446aefa)
- #1577 With Exile Portals installed, a ziggurat's lit Egress Stone now holds a window showing the dunes at the ziggurat's foot; stepping through it leaves the ziggurat just like using the stone. *(partial; issue left open)* (47cb5696)
- #1580 Kettle ponds, crater lakes, warm springs and spring heads are now placed from the drainage plan, at small lakes and stream sources, instead of by chance. (eb6342e9)
- #1582 Every named stream now has a spring head at its source, standing a few blocks uphill so the stream runs from its foot. (c2bc9a61)
- #1592 The mantle seam and core seam now have their own textures in place of borrowed vanilla ones: banded dark olive rock, and hot near-black rock with faintly glowing ember seams. (ebeb5a77)
- #1627 World-map export now includes the drainage plan's water: a per-sample grid of sea, lake, stream and buried stream, plus the plan's own cells with drainage links. The globe draws streams and lakes and reveals them running inland from the sea. (2d31b785)
- #1628 Moogs, YUNG, Goety, Supplementaries and Better Jungle Temples structure sets, and 8 sets whose overrides other generators write, are now thinned to stand evenly on the sphere instead of piling up toward the rim. (d94575a2)
- #1638 docs/globe.md now lists, with reasons, what sphere generation still lays out on the flat map on purpose: aquifer grid, carvers, ore-vein per-block draw, blended-noise smear, shells, other mods' density types and the End. (312ab01b)
- #1668 Mountains now have altitude bands: Krummholz at the treeline, then Alpine Tundra, then Summit Scree. The treeline is lower in cold country (y 130) and higher in mild country (y 170). *(partial; issue left open)* (c8e6acf096)
- #1735 Structure pieces that were mostly a static tree no longer generate, so every tree in the world is a Dynamic Tree. (000f575646)
- #1806 Peat can go in a smoking station's wood slot: it is the slowest smoke but gives the most nourishing food. Digging Blackmoss Fen peat with a shovel can now turn up a Rough Jet specimen. (7b49c47bed)
- #2833 The Foundry's deep vents and the Descent chamber are now lit by a new lit Resonance crystal block instead of sea lanterns. (913404e3)
- #2847 Generated cavern settlements now leave out any building that would cut what the chamber can't (the Undergarden's bedrock roof, or the ground above), and every building stands on the chamber's paved floor. (5c4dcbbd)
- #2973 At the survey desk, two maps of the same square can be put in the cartography slots to get one map that keeps the finer pixel of each. (1561b08e)
- #3026 wild_loot.py now has an act for every Exile Wilderness chest and runs clean. The summit register, sky glasshouse and sky boathouse gained their act's coin pools. (2012b8ed)
- #3066 Seamless Ores variants now read as their base ore: silk touch drops the base block, mining XP and makeup use the base, and the name drops the host stone. (cc75da27)

## Closed without new code

Already on `main` (closed with evidence) or verify-only:

- #848 [obsolete] Gate the Butchery mod's carcass cutting behind the Cooking perk, and add carcasses for the other game animals
- #896 [play_check] Async on trial: measure parallel entity ticking (MSPT, errors), then keep it or drop it
- #925 [done] Fold Farmer's Delight cutting-board salvage into teardown
- #1122 [done] Flame test, element firsts, Chart fill-in, fog by element, Starglass glimpse of Resonium
- #1149 [play_check] Tinkers sculk GameTest anUnhushedKillIsHeard flaky; must pass five runs
- #1224 [done] Port Satiscraftory's resource-scanner pulse shader to a 1.21.1 ShaderInstance
- #1297 [play_check] Cut-id pruning breaks pack load; needs a keep list so pruning can be on for all mods
- #1317 [play_check] World generation serialized on one worker; fast flight and teleports outrun it
- #1332 [play_check] Measure the FPS passes before/after and cap Ultra on Retina from numbers
- #1345 [done] Beam processing: items in a laser beam's path are cut, engraved or blasted (Act 7)
- #1351 [done] Steel power towers for 128-block spans and MineTorio circuits on the poles (Act 6)
- #1358 [play_check] Cut a played save's live heap under 5 GB at the 8 GB cap
- #1361 [play_check] Try ModernFix clear_mixin_classinfo and dynamic_entity_renderers
- #1395 [play_check] Profile ChunkMap.processUnloads deep future chains during flight
- #1396 [play_check] Try AsyncParticles, BadOptimizations, AllTheLeaks and C2ME in perf tours
- #1409 [done] Trade tabs as full ladders (~130 nodes)
- #1450 [play_check] A/B the G1 GC flags for the 8 GB heap before shipping them
- #1458 [play_check] Fruit woods: a whole wood family for each fruit tree's rootstock
- #1469 [play_check] Monster Expansion port: boot, GameTests and regen
- #1476 [obsolete] Mielon's The Sift as the Ancient City's first door at Act 5
- #1486 [done] Gravity, scale and leaping brews; Oozing, Weaving, Infested and Wind Charged as brew outcomes
- #1495 [play_check] In-world checks for Drop the Meat and its pack-wide butchery (wave 1201-c)
- #1496 [play_check] In-world checks for Hexalia herbcraft and its 11 Alchemy brews (wave 1201-c)
- #1559 [play_check] Scintillant Sands: biome icon and an art pass on the ziggurat blocks after first boot
- #1572 [done] Exile Portals mod: windows, far-side sync, render, crossing
- #1581 [done] Drainage currents push boats a player rides
- #1609 [play_check] Welkin: cross the cloud deck without the loading screen
- #1653 [play_check] Slot sharing by ecoregion: boot, export, audit and tune
- #1659 [play_check] Build the ten drafted ring biomes
- #1692 [play_check] Recount stream and river per_km2 for discovery XP at stream_area 8 on seed 2027
- #1711 [done] Petrified wood stone family plus standing and fallen trunks in the Stonewood Barrens
- #1783 [done] Rock landforms: travertine terraces, basalt causeway, flowstone caves
- #1881 [play_check] Find and stop the code throwing about 370 exceptions a second on the client
- #1890 [done] Make, pick and cut the eight Foundry suite Suno tracks
- #2000 [play_check] Ian tries fights and judges the softer-fight strengths (First Aid suppression 0.24, Perception 0.5, bravery 0.7)
- #2079 [done] Model the new Act 9 trio on GeckoLib and retire the old trio's assets
- #2174 [done] Conlang lane 2: English <-> language translation both ways
- #2227 [done] Creation-sheet icons for the new classes, boons, backgrounds and species
- #2285 [obsolete] Pacing: content is front-loaded (Acts 0-3) and Act 6 is a trough
- #2290 [done] Build the Selenarch, Act 9's Moon boss (model, animation, AI, arena, loot)
- #2297 [done] Mossback Engine fight, Act 3 boss: AI, arena, clips, loot
- #2299 [done] Formed multiblock: trip-hammer forge (smithy tier 4), the first one
- #2335 [play_check] Stone ladder: chisel on the mason table and the crank stone saw
- #2365 [done] Factory rung both by act: Create on a belt at Acts 1-2, a formed factory adding a new step from Act 4
- #2425 [play_check] Selenarch slice 2: Shelf, Terminator, Perigee, slice-1 TODOs
- #2441 [done] Districts tracking issue: zone a town from the Command Post (phases D0-D11)
- #2486 [done] Artefact catalogue: 3+ per archetype an act, about 130
- #2691 [play_check] Build and measure the chunk generation pass (FlatMemo, BaseHeights cache, LZ4)
- #2692 [play_check] Check whether Manifold sees the Exile wire network's energy store so driven belts hand over
- #2697 [play_check] Build and boot-check Millénaire-layout settlements
- #2712 [play_check] Holders in-game check: compile, GameTests and the client checklist
- #2722 [done] Natural mob movement: gait, smooth paths, herds, rest, flight, plus stealth-sense noticing
- #2726 [done] Radiant Skyrim-style errands with 1-5 stars, leading to generated questlines
- #2756 [play_check] Surface site scoring: count hubs per ring on a test world; shared SiteScore
- #2772 [done] Register Thanok's lift and the Rising's hatch as ways down for delve guides
- #2844 [obsolete] Add a required advancement node for the third Discord Heart before the Splinter Matriarch
- #2859 [play_check] Look-check tour of the adopted structures; retire the YUNG witch-hut and desert-temple jars
- #2863 [play_check] Look at the S6 art batch (alchemy stations, storage blocks, redwood, foundry) placed in a 1.21.1 client
- #2868 [done] Bound the carved Tinkers marked-model cache across a long session
- #2869 [done] Bespoke NeoForge early loading window with animated logo and bars
- #2870 [done] Skip Cosy Critters moth biome lookups in daytime
- #2871 [play_check] Profile Immersive Weathering in play and reduce repeated surface checks
- #2874 [done] Fix parallel worldgen config name resolution and the 2 s config rewrite loop
- #2875 [play_check] No monster spawners in structures: compile, boot, check new world, regenerate ledger docs
- #2876 [play_check] Re-run the Foundry region-feature time-budget test on a calm host
- #2883 [done] Punchy lane 1: Moves adapter and first-person hand clips; NEA verdict
- #2884 [done] Punchy lane 2: work and crafting animations for every station, folk too
- #2885 [done] Punchy lane 3: combat and magic animations (guns, bows, spells, transforms)
- #2886 [done] Punchy lane 4: moving and living animations, emotes, species faces, camera
- #2887 [done] TRMT worn paths interact with Via Romana: charted roads hold wear, traders wear routes, town roads start worn
- #2899 [done] Dive in long-fall dive split from Punchy splash_in
- #2900 [play_check] Check in game: Tide fish in planned water and ported compat fish
- #2901 [play_check] Stockpile: reuse sampled cells for height and tally
- #2902 [play_check] Share Manifold belt interpolation per lane
- #2905 [play_check] Cache Farmer's Delight cutting-tool ingredient expansion during JEI registration
- #2992 [play_check] Exile Portals: first compile, PortalsGameTest, client look at the Descent and a realm portal, frame cost
- #3011 [play_check] Play check of 9 Dec fixes: join refusal fixed, JEI tag pages off, creation sheet pauses singleplayer
- #3027 [play_check] Compile and see the Satiscraftory scanner pulse in a dev client
- #3046 [done] Chronicle shown in the Ledger UI, with map pins
- #3047 [done] Display case scores by state; blank memorial not counted as a carving
- #3048 [done] Draw memorial text on the stone face (block-entity renderer)
- #3050 [done] Chronicle place names from worldgen landmarks
- #3051 [play_check] Legends boot checks: ender dragon death, Chronicle screen, display-case renderer, item models
- #3052 [play_check] New character not woken in a cryopod; the creation sheet froze on first join
- #3053 [play_check] Compile and play-check the new room types, room card, outline and Rooms table
- #3067 [play_check] Check Punchy! Moves doesn't override ParCool and Paragliders body poses; add yield conditions if it does
- #3073 [play_check] Slice Make now recipe candidate preparation across frames
- #3077 [play_check] Clear Creative search results in one pass instead of per-stack shifting
- #3080 [play_check] A/B test zipped vs folder pack datapacks for Create World screen blocking (40 s frame).
- #3090 [play_check] Reprofile Superb Warfare's getBoundingBox hook in current play before optimizing it.

- #2839 [already_done] check_holes should use copies_ingredients so Tinkers melting counts as unswappable: 28dd7fcf (#1624) already set NO_SWAP = ingredient_rewrite.copies_ingredients and tests swaps = set() if NO_SWAP(j) else SWAPPED. That commit re-read the hole list and found 7 Tinkers melting recipes o
- #2865 [already_done] Fix Manifold LineHandOffTest failures (resume-as-it-stood, measured-clock pace): Manifold's last test run (mods/manifold/build/test-results/test, 2026-12-09 06:56, the build that landed d005ccf8) passed all 79 tests, LineHandOffTest 6/6, including both tests the issue named. Since
