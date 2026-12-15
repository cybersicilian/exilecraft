# Terraria audit: town, economy, building, collecting, fishing, exploration loot, QoL

**Issues from this slice** (filed 2026-11-30; tracker #1183; summary in [README.md](README.md)): thin spot 1 #1177, 2 #1178, 3 #1179, 4 #1180, 5 #22, 6/7/10-12 #1181, 8-9 #1182; call 5 #1181.

**#1181 built 2026-12-11 (not compiled, not booted):** thin spot 6 the Terrarium room (Commons `room_types.json`, Core trait `kept`); 7 the festival (Legends `calendar/HarvestHome`, Commons `town/Festivals`); 10 the Blade in the Stone (Wilderness `landmark/BladeStone`); 11 the Deep Trader's camps (Legends `roads/DeepCamps`); 12 town pets (Commons `world/TownPets`, `town/Strays`); call 5 as Ian decided it, biome music discs (Core `music/BiomeDiscs`, a wax disc recorded in a biome with its own song).

Audit of one Terraria slice (1.4.4 plus the big tModLoader mods) against Exilecraft, 2026-11-30. Read-only;
every "covered" or "partial" row cites a repo file that was read for this audit. Mechanics only: no Terraria or mod
names, characters or art go into the pack.

Owners: **Commons** (townsfolk, settlements, coins, rooms' town use), **Frontier** (specialist data, bosses, biomes,
fish data), **Core** (bestiary, critters, skills, room scanner, storage, Ledger), **Legends** (reeve, merchants on the
roads, Chronicle, the dead, wanderers, invasions), **Wilderness** (rings, landmarks), **Tinkers** (prefabs), **pack**
(config and data packs). Lenses are rule 13's (`docs/progression/README.md`).

## 1. Inventory and mapping

### Town: people

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Guide (recipe lookup, first resident) | Ask what to do next; look up what an item makes | covered | Wayfinder, `exile_commons:guide`, arrives first (`docs/townsfolk-roster.md`; `mods/exile-frontier/.../townsfolk/wayfinder.json`); EMI with EMI Discovery (`pack/ROSTER.md`); wiki key W (`docs/inspiration/2026-11-29-games-and-mods.md` Part 8, #456) | none | - |
| Terraria | Merchant | Buy the staples nobody makes | covered | Peddler, arrives when someone holds a coin (`townsfolk-roster.md`, `peddler.json`) | none | - |
| Terraria | Nurse | Pay coin to be healed | covered | Mender, `exile_commons:mend`, 2 copper (`mender.json`; `townsfolk-roster.md`) | none | - |
| Terraria | Demolitionist | Buy explosives | covered | Sapper (TNT, clay grenades, powder bombs; dynamite after the Keeper), needs the Peddler in town (`sapper.json`) | none | - |
| Terraria | Arms Dealer | Buy ammunition | covered | Gunsmith (nails, gatling rounds, rockets by boss) (`gunsmith.json`) | none | - |
| Terraria | Dryad (sells seeds, reports world evil %) | Buy seeds; read how far the corruption has spread | covered | Herbalist: seeds, and `exile_commons:read_air` reads the town's pollution (`herbalist.json`, `townsfolk-roster.md`) | Let `read_air` also report the nearest Dissonance front (the Hollow Star's sour ground) so it is the Dryad's world-evil readout too; Act 1, knowledge | Commons |
| Terraria | Angler (daily quest fish) | Bring today's strange fish for a reward | partial | Angler, `exile_commons:fish_request`: any fish of `exile_core:fishing/sea` (not legendary), pays 60 copper plus bait or a crate (`angler.json`). The design doc wanted "one strange fish a day" (`04-fishing.md`, the Netmender) | Make the ask one named species per day, rotated from a `quest_fish` tag by the day's seed, with that species' water and hours on the Ledger's Fish page; Act 0-5, knowledge | Commons, Frontier data |
| Terraria | Zoologist (sells by bestiary %) | Fill the bestiary to open her shop | partial | Zoologist buys critters and sells jars and cages (`zoologist.json`); museum prestige opens her tinted jar at 5 species and the fish tank at 15 (#1178; the gilded-critter frame at 30 waits for its item) | Gate her later wares (cages, terrarium glass, gilded-critter frames) on the town's museum prestige or the buyer's bestiary count; Act 2, knowledge | Frontier data, Commons |
| Terraria | Wizard | Buy magic consumables | covered | Arcanist (Iron's inks by boss) (`arcanist.json`) | none | - |
| Terraria | Witch Doctor | Buy summoner and jungle goods | covered | Hexer (dark wand, focus bag, foci) after any Goety boss (`hexer.json`) | none | - |
| Terraria | Clothier (freed by killing the dungeon boss) | Free a captive by beating a boss | covered | Archivist, freed when the Foundry Keeper falls; `exile_commons:study` fills a bestiary page from a drop (`archivist.json`, `townsfolk-roster.md`) | none | - |
| Terraria | Mechanic (rescued in the dungeon), wire shop | Rescue her, then buy wire | covered | Mechanist, `rescued/mechanist`, sells the four wire colours (`mechanist.json`, `docs/wiring-conduits.md`) | none | - |
| Terraria | Goblin Tinkerer (reforge, combine accessories) | Reroll a modifier; merge accessories | partial | Combination accessories on the assembly bench, can't be taken apart (`docs/accessories.md`); the Salvaging Table stays (`DESIGN-CALLS.md` line 380); no resident does it | none: the bench is the in-world surface (rule 4); a resident would duplicate it | - |
| Terraria | Painter | Buy paint and paintings | partial | Paintings are Macaw's Paintings and Exposure prints (`DESIGN-CALLS.md` line 2119; `docs/progression/families/pastimes.md`); the Builder pays decor for commissions (games-and-mods Part 8, #459, #486 open) | none beyond #486 (the Builder selling its rewards) | Commons |
| Terraria | Dye Trader, strange plants | Trade rare plants for rare dyes | partial | Dyeing is a niche skill (`DESIGN-CALLS.md` line 1006); no rare-plant-for-dye trade | Fold in: the Herbalist buys a few rare wild flowers per day for a dye nobody can mix; Act 1, husbandry | Frontier data |
| Terraria | Tavernkeep, defender medals, the invasion event | Defend against waves; spend medals on defences | partial | Invasions with heralds, waves, a victory flag, war banners, and residents freed after a first win (the Wallwright, the Hollowed defector) (`docs/invasions-and-defense.md` § What invasions leave behind); TAVERN room type (`RoomType.java`) | none: defence pieces are made from invasion drops, not bought with a second currency (rule 8) | - |
| Terraria | Party Girl, parties | Throw a party; townsfolk gather | gap | Community need lists festivals (`Settlement.java` line 54) but nothing raises one; the Harvest Moon feast is proposed (games-and-mods Part 3 small mods, Enhanced Celestials) | Festival day: a town with a fed stock and a tavern holds a feast at the Harvest Moon or on a player's call at the meeting bell; everyone gathers at the square, mood +, merchants come; Act 1, people | Commons |
| Terraria | Tax Collector | Collect passive income from housed folk | gap | Treasury and wages exist; "a say in its taxes later" (`05-villages-and-the-economy.md`); chunk upkeep fees feed the treasury | Charter holder's share: a chartered town pays its charter holder a slice of its daily treasury surplus at the Town Ledger (coin moves, none is made; README "coins can't be made" holds); Act 2, people. See call 4 | Commons |
| Terraria | Stylist | Change your hair | skip | Player looks are their skin; townsfolk hair is generated (`docs/townsfolk-and-merchants.md` § Looks) | - | - |
| Terraria | Golfer, golf | Play golf | skip | No job in the progression; a minigame with its own items | - | - |
| Terraria | Truffle (mushroom biome), Pirate (after the invasion), Steampunker, Cyborg, Santa, Princess | Biome- or event-gated shops | partial | Pattern covered: specialists arrive on flags, held items and boss kills (`resident/SpecialistArrivals`, `townsfolk-roster.md`); invasion-freed residents exist (`invasions-and-defense.md`) | No new residents: add one Frontier biome resident only when a biome has a verb nobody sells (none found). Princess-style capstone skipped | - |
| Terraria | Shimmered NPC variants | Cosmetic look swap | skip | Looks are seeded from UUID (`townsfolk-and-merchants.md`) | - | - |
| Terraria | Traveling Merchant | A rare trader with odd stock visits | covered | Lasting road merchants with names, purses and memory, carrying goods between towns, replacing the wandering trader (`townsfolk-and-merchants.md` § Travelling merchants) | none | - |
| Terraria | Skeleton Merchant (underground) | Meet a trader in the caves | gap | Deep wanderers are monsters (`exile_legends/wanderers/WandererEntity.java`); no trader below ground | A stranded earlier Iteration keeps a camp in the deep mine: sells rope, light and canary cages, buys ore at a premium; Act 1-3, people | Legends |
| Thorium | Tracker (bounties on rare enemies) | Hunt a named rare creature for a reward | partial | The reeve's board posts bounties on dangerous animals (`exile_core:hunt/predators`) seen near town, paid from the treasury on a kill or the beast brought in a jar or cage (`exile_legends/reeve/Bounties.java`, #1177); Hunting's Bounty perk shows every bounty and puts the quarry's last sighting on the compass bar. An Exposure print showing the species pays half; the sketching kit does not yet provide bounty proof | See thin spot 1 | Legends, Core |
| Thorium | Cook (food buffs) | Buy meals that buff | covered | Cook trade makes meals; meals score by nutrition and variety (`05-villages-and-the-economy.md`) | none | - |
| Thorium | Cobbler (shoe upgrades) | Upgrade boots | covered | Accessory combinations (`docs/accessories.md`) | none | - |
| Thorium | Blacksmith, Weapon Master | Upgrade and train weapons | skip | Tinkers modifiers and Apotheosis own upgrades (README rule 6) | - | - |
| Thorium | Diverman, Spiritualist, Druid, Desert Acolyte, Confused Zombie | Class or biome shops | skip | Covered by Angler, Hexer, Herbalist patterns; each would be a shop with no new verb (rule 2) | - | - |
| Calamity | Bandit (refunds, steals), Archmage, Sea King, Drunk Princess (drinks), Brimstone Witch, Thief | Post-boss shops | skip | Shops-by-boss already the wares pattern (`after` flags in Frontier townsfolk data); drinks belong to brewing | - | - |
| Spirit | Adventurer (sells structure maps) | Buy a map to a structure | partial | Lore books and survey notes chart landmarks into your record (`docs/worldgen.md` § Charting); Cartographer sells deeds (`townsfolk-roster.md`) | The Cartographer sells one survey note a day that charts the nearest unfound landmark of the act (reuses `world/landmark/Charting`); Act 1, knowledge | Commons, Wilderness |
| Spirit | Gambler (mystery boxes), Rune Wizard | Gamble coin; buy glyphs | skip | Gambling is a coin sink without a verb; glyphs are Apotheosis gems (games-and-mods Part 8 "Left out") | - | - |
| Fargo's | Mutant/Deviantt summon shops | Buy boss summons | skip | Summons are crafted again; the Recurrence is the rush (games-and-mods Part 8 "Left out") | - | - |
| Calamity/Thorium | Town-NPC "Alchemist" | Buy potions | covered | Cleric core trade sells flasks (`townsfolk-roster.md`) | none | - |

### Town: housing, happiness, travel, money

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Housing validity (walls, door, light, seat, table, size) | Build a room an NPC accepts | covered | `HomeScore.problems` (enclosed, 24-750, door, light), house scan, room kinds (`docs/houses.md`); founders need a bedroom and their work site (`townsfolk-roster.md`) | none | - |
| Terraria | Housing query, "who wants to move in" | Check a room; see who is waiting | covered | Ledger Home spread with struck-through lacks (`houses.md`); Census Board lists waiting specialists with ticks (`exile_legends/folk/CensusBoardBlock.java`, games-and-mods Part 8 #455) | none | - |
| Terraria | Arrival on conditions, one per dawn | Meet a condition, a person arrives | covered | Dawn order: specialist, founder, others to a fed and content town (`townsfolk-roster.md`) | none | - |
| Terraria | Happiness: biome and neighbour likes, price modifiers | Place folk where they're happy to get cheaper prices | covered | Per-kind likes and dislikes of land and neighbours (`town/Affinities.java`); `Mood.priceFactor` 0.8-1.2 and `Relationship.priceFactor` 0.8-1.2 (`town/Mood.java`, `town/Relationship.java`) | none | - |
| Terraria | Crowding and solitude | Spread folk out | gap | Mood has no crowding term (grep of `Mood`, `MoodModifiers`, `Affinities` found none) | A `MoodModifiers` source: more than 3 other townsfolk within 25 blocks of a person's bed costs mood; Act 0, build. See call 5 alternative | Commons |
| Terraria | Pylons sold by happy NPCs, fast travel between them | Travel town to town instantly | gap | No teleport (#29: Waystones became coach stops, `docs/decisions/03-...-49-one-room.md`); coach stops not built (no code hits); links carry cargo, not players (`town/Transport.java`); Recall to your pod after the Recurrence (`exile_frontier/boss/Recurrence.java`); trains, minecarts, gliders | See thin spot 4 and call 1 | Commons, Frontier |
| Terraria | Town pets (cat, dog, bunny licence) | Adopt a pet that lives in town | gap | Not found in Commons or Frontier | A stray (cat, dog, or a Naturalist small animal) moves in when a town is fed and a home has a pet bed or basket; it is a townsfolk-less resident that lifts Community and can be petted (the niche `pet` act exists, `docs/wiring.md`); Act 0, husbandry | Commons |
| Terraria | Coins: copper, silver, gold, platinum, 100:1 | Carry and spend money | covered | Four coins, purse, merge and split (`05-villages-and-the-economy.md`; README "coins can't be made") | none | - |
| Terraria | Mobs drop coins | Earn money by fighting | covered | `world/CoinDrops.java`: every hostile mob, player kills only; worth by level, role and elite rank (`BeadDrops`, `exile/bead_drops/drops.json`, #3487), paid as the fewest beads | none | - |
| Terraria | Death drops half your coins | Lose money when you die | covered | GraveStone holds your full inventory and half your purse (`pack/ROSTER.md` GraveStone row); each death adds an Iteration (`docs/inspiration/2026-11-29-story-acts-0-10.md`) | none: the Iteration count is the story's tally, the grave is the cost | - |
| Terraria | Piggy bank, safe, defender's forge | Store money/items reachable anywhere | covered | Town Ledger accounts; a Numismatics card spends what is banked in any town (`05-villages-and-the-economy.md`); ender chest at Act 8 (`DESIGN-CALLS.md` line 745) | none | - |
| Terraria | Void bag, money trough | Overflow pickups into storage | covered | Sophisticated Backpacks in a Curios slot (`pack/ROSTER.md`) | none | - |
| Terraria | Quick stack to nearby chests | Dump loose items into matching chests | covered | `storage/nearby/NearbyStorage.java` ("stack to nearby", search lights up cells) | none | - |
| Terraria | Coin gun | Shoot money | covered | Coin Cannon, a money sink (`05-villages-and-the-economy.md`) | none | - |
| Terraria | Nurse/Tax/shop sinks keep money bounded | Spend coin | covered | Price level, fees, sinks, upkeep (`05-villages-and-the-economy.md`) | none | - |

### Building

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Walls and backgrounds | Fill a room's back | skip | 3D game: walls are blocks | - | - |
| Terraria | Furniture sets per biome | Furnish in a biome's style for happiness | partial | Handcrafted, Macaw's, Chipped groups, furniture table with room hints (`docs/wiring.md` furniture rows; `pack/ROSTER.md` Chipped) | none: room scoring already rewards variety | - |
| Terraria | Paint and coatings | Recolour or glow-coat a placed block | covered (corrected 2026-12-04) | Exile Core's paint (`exile_core/paint`, #1555): 16 colours, a Glow Coat and a Ghost Coat, brush, roller, sprayer and scraper jobs (`docs/dyes.md`); see [building-and-tools.md](building-and-tools.md) | none | - |
| Terraria | Hammer slopes, Block Swap, Rulers | Shape and swap blocks fast | partial (corrected 2026-12-04) | Slopes: FramedBlocks and Chisels & Bits; stairs, slabs, Macaw's roofs, Stoneworks; Create schematics copy. Swap and rulers wait on fitting the pinned Effortless Building ([building-and-tools.md](building-and-tools.md) thin spot 4) | see building-and-tools.md | pack, Core |
| Terraria | Wires, logic gates, timers, sensors | Wire triggers to effects | partial | Redstone runs on electricity: switches need a charged cell (`docs/progression/families/vanilla.md` § Redstone runs on electricity); CC: Tweaked programs (`docs/wiring.md`); Terraria-style signal wiring is open as #22 (`docs/wiring-conduits.md` "Signal wiring ... #22") | See thin spot 5 (reuse `WireColour` for #22) | Core |
| Terraria | Actuators (toggle a block solid or passable) | Make hidden doors and traps | gap | Not found; #22 names actuators in its plan (`docs/wiring-conduits.md`) | Part of #22's first slice: one actuated-frame block that a signal makes passable; Act 3, build | Core |
| Terraria | Teleporters on wire | Move between two pads | skip | No teleport, #29 | - | - |
| Terraria | Pressure plates, traps (darts, spikes) | Trap a corridor | partial | Plates are in `#exile_core:needs_power` (`families/vanilla.md`); invasion defences (barbed coping, claymores) (`invasions-and-defense.md`) | none | - |
| Terraria | Statues that spawn mobs on wire | Farm a mob with a timer | skip (until Act 7) | Rule 5: mob farms wait for Act 7 (README); the borrowed plan is bestiary data cores at Act 7+ (games-and-mods Part 2 "Left out", Hostile Neural Networks) | See call 3 | Core |
| Terraria | Banners (kill 50: bonus vs that enemy) | Earn a ward against a species | covered | Hunt trophies every 50 kills ward a town and show weaknesses (`games-and-mods` Part 3 design, #299; `world/TrophyWard.java`) | none | - |
| Terraria | Boss trophies and relics | Show off a boss kill | covered | Every boss drops a trophy part (`docs/bosses/BRIEF.md` line 80); music discs as boss trophies (`docs/progression/families/bosses.md` line 292) | none | - |
| Terraria | Paintings | Decorate | covered | Macaw's Paintings, Exposure prints (`DESIGN-CALLS.md` line 2119; `families/pastimes.md`) | none | - |
| Terraria | Music boxes (record the biome's music) | Collect a biome's tune by standing there | gap | Jukeboxes keep vanilla discs (`DESIGN-CALLS.md` line 2711); boss discs are trophies | Wax cylinder: an Act 2 recorder (brass, wax) held through a biome's ambient track records it; played on a phonograph it sets the room's ambience; a collection set for the Curating "Full Set"; Act 2, knowledge. See call 5 | Core |
| Terraria | Mannequins, weapon racks, item frames | Display gear | covered | Mannequins on trial (#886), gear rack (`pack/ROSTER.md`; `exile_core/storage/GearRackBlock.java`) | none | - |

### Collecting

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Bestiary (seen/kill unlocks, drops, stats) | Study a creature to learn it | covered | One page per mob, stages by studies, sketching kit, catch counts (`docs/bestiary.md`) | none | - |
| Terraria | Bestiary completion rewards | Fill the book for rewards | partial | Stage firsts pay Exploration XP (`bestiary.md`); Curating "Full Set" perk (`exile_core/exile/skills/curating.json`); no shop or item opens on completion | Thin spot 2 | Frontier data, Commons |
| Terraria | Critters, bug net, cages, jars | Catch a critter alive | covered | Supplementaries jar and cage, Bok's net and bottles, `#exile_core:critter_catchers` (`bestiary.md`; `games-and-mods` Part 7) | none | - |
| Terraria | Terrariums (critter furniture that lives) | Keep living critters as decor | partial | Jar keeps a live animated mob; Curating perks for planted terrariums (`curating.json`); a "terrarium room" lead exists (`docs/leads-plot.md` § Critters) but `RoomType` has no TERRARIUM (`room/RoomType.java`); Better Fishtanks on Try (`DESIGN-CALLS.md` line 2075) | Thin spot 6 | Commons, Core |
| Terraria | Gold critters | Find a 1-in-400 treasure animal | covered | Gilded critters 1/400, gilt brushing, Gilded finish (`games-and-mods` Part 8 #457, #488) | none | - |
| Terraria | Butterflies, dragonflies, fireflies, lunar critter nights | Catch seasonal bugs | covered | Bok's Butterflies (`pack/ROSTER.md`); Moth Night, Glow Tide, Aurora (`games-and-mods` Part 8 #458) | none | - |
| Terraria | Kill counts | See how many you've killed | covered | Hunt tally (`games-and-mods` Part 3, Core `hunt/HuntTrophies`) | none | - |
| Terraria | Rare enemies, lifeform analyzer | Notice a rare creature nearby | gap | No rare-spawn notice | Collector's Eye perk already glints undisplayed things (`curating.json`); add: a rare creature in range makes the sketching kit's needle swing (no text); Act 1, knowledge. Pairs with thin spot 1 | Core |
| Terraria | Journey research → duplication | Research 100 of a thing to copy it | skip | Rule 5: no duplication before Act 7 (README); research by teardown is #22/#37 | - | - |
| Terraria | Fish in a bowl | Keep a fish as decor | partial | Tide's fish display needs Trophy Mounts (Angler 50) and is furniture 6 (`families/fishing.md`) | Fold into thin spot 6 (the terrarium room accepts tanks) | Core |
| Rockhounding (Ian) | Specimens, fossils | Find mineral specimens by depth | partial | Specimen table proposed (`games-and-mods` Part 7, #315); fossils from Species' dig sites (`DESIGN-CALLS.md` line 907) | none here (tracked #315) | Core |
| Terraria | Dye from strange plants | See Dye Trader row | partial | `DESIGN-CALLS.md` line 1006 | see above | - |
| Fargo's | Infinite consumables at 30 stacks | Stop spending ammo/potions | skip | Rule 5 | - | - |
| Fargo's, Journey | Decrafting | Take a crafted thing apart | covered | Research teardown and the Salvaging Table (`DESIGN-CALLS.md` lines 380, 1008) | none | - |
| Magic Storage, Census, Boss Checklist, Recipe Browser, Wikithis | Storage hub; NPC checklist; boss list; recipe lookup; wiki key | QoL | covered/skip | Census in (#455), Wikithis in (#456); Magic Storage, Boss Checklist, Recipe Browser out (`games-and-mods` Part 8 "Left out") | none | - |

### Fishing

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Fishing power (rod, bait, skill) | Fish better gear for better catches | covered | Tinkers rod casts Tide's hook; `fishing.power` as luck, bite speed as lure (`families/fishing.md`) | none | - |
| Terraria | Bait power, bait from bugs | Use caught critters as bait | covered | Bait from Create mixers (Fishing 15) (`families/fishing.md`; Part 8 "Critters as bait: already in") | none | - |
| Terraria | Catch tables by biome, depth, height, time, weather, moon | Learn where and when each fish bites | covered | Eight regions plus Tide's tags, waters opened by Fishing level, Tide Reader (`families/fishing.md`) | none | - |
| Terraria | Lava fishing | Fish in lava with a special hook | covered | Lava water at Fishing 60, lavaproof hook (`families/fishing.md`; `angler.json` wares) | none | - |
| Terraria | Crates per biome | Fish a crate holding that biome's goods | partial | Tide's crate tables rewritten by act with coin pools (`families/fishing.md` § What the data pack changes); not by biome region | Thin spot 9 | Frontier data |
| Terraria | Quest fish, Angler rewards | Catch the day's quest fish | partial | See Angler row (`angler.json`) | Thin spot 8 | Commons, Frontier |
| Terraria | Sonar potion, fish finder | See what's on the line / weather / moon | partial | Tide Reader node (best hours, weather, moon) (`families/fishing.md`) | none | - |
| Terraria | Fishing accessories (tackle box, high-test line) | Fish without breaking lines | partial | Perk nodes, hooks and lines as interim (#349, #1061, #1062) (`families/fishing.md`) | none here (tracked) | Tinkers |
| Terraria | Mounted trophy fish | Show a big catch | covered | Trophy Mounts (`families/fishing.md`) | none | - |
| Terraria | Automated catch | none in Terraria; ours: trawler | covered | Create: Integrated Farming net (`families/fishing.md`) | none | - |

### Exploration loot

| Source | Thing | Its verb | Status | Where in our pack | Proposal: lean change, act, lens | Owner |
| --- | --- | --- | --- | --- | --- | --- |
| Terraria | Chest tiers per biome and depth | Explore further for better chests | covered | Loot by place: each chest rolls its ring's act (`docs/worldgen.md` § Loot by place); Lootr per player (`pack/ROSTER.md`) | none | - |
| Terraria | Pots | Smash pots for small loot | covered | Pots roll the act of where they stand (`worldgen.md` § Loot by place) | none | - |
| Terraria | Biome keys and biome chests | Earn a key from a biome's mobs to open its locked chest | gap | "Sealed vaults with archive shelves" are placed story for Acts 5-7 (`worldgen.md` storytelling table); the rumor map's knowledge doors were cut (`DESIGN-CALLS.md` lines 2100-2106) | Thin spot 3 | Wilderness, Frontier |
| Terraria | Mimics | Find that a chest bites | partial | Artifacts' mimics in Act 2+ loot (`docs/progression/ledger/accessories.csv`; `docs/accessories.md`); Legendary Monsters' Shulker Mimic at Act 8 (`ledger/bosses.csv`) | none: they exist; check #418 (act-split loot) | - |
| Terraria | Enchanted sword shrine | Find a blade in a stone | gap | Legendaries are "a prefab found with rolled materials" (README rule 6) but no shrine places one | Thin spot 10 | Wilderness, Tinkers |
| Terraria | Life crystals (max life from exploration) | Find hearts underground | covered | Spirit Orbs at Wayside Statues to Heart Containers, 10 max (`DESIGN-CALLS.md` lines 1327-1330) | none | - |
| Terraria | Extractinator (silt to ore) | Sift waste for ore | skip (checked 2026-12-04) | Create's washing gives no iron nugget from gravel (`docs/progression/families/create-core.md` line 41) | Nothing new (rule 5: sifting is an infinite ore source) | - |
| Terraria | Shimmer transmutation and decrafting | Dip items to transform them | skip | Teardown and alchemy own transformation (`DESIGN-CALLS.md` line 1008); a second transmuter adds no verb | - | - |
| Terraria | Gemcorns (plant a gem, grow a gem tree) | Farm gems | skip | Rule 5; limpet ore shells already a renewable ore at their act (`DESIGN-CALLS.md` line 224) | - | - |
| Terraria | Torch God, torch luck | Light biomes with their own torches | skip | A biome-torch matrix is many items for one number (rule 2) | - | - |
| Terraria | Luck | Raise odds of good rolls | partial | Rose gold's Tinkers trait is Luck (`DESIGN-CALLS.md` line 612) | none | - |
| Terraria | Graveyard biome (tombstones make it) | Turn ground haunted by graves | partial | Unburied dead raise shades and cost the town Safety (`exile_legends/dead/DeadRules.java`); GRAVE and TOMB rooms (`RoomType.java`); Goety graveyards in the Hardlands (`DESIGN-CALLS.md` line 1296) | none | - |
| Terraria | Kites, golf, music items | Pastimes | skip | Instruments for the Bard (Immersive Melodies, `pack/ROSTER.md`) cover music | - | - |
| Calamity | Lore items | Read the story from boss drops | covered | Pod Log entries per boss rung (`story-acts-0-10.md`); Legends lore books (`exile_legends/record/LoreBooks.java`) | none | - |
| Calamity | Draedon logs and terminals | Read logs in a lab | covered | Workshop logs stopping mid-sentence, survey posts (`worldgen.md` storytelling table) | none | - |
| Terraria | Magic mirror, recall potion | Go home | covered | Recall to your pod after the Recurrence, 10 min cooldown (`exile_frontier/boss/Recurrence.java`) | Earlier rung? See call 1 | Frontier |
| Aequus | Carpenter bounties (photograph a build) | Build to a brief | covered | Builder commissions from survey photos (#459, `pack/ROSTER.md` Exposure row) | none | - |
| Aequus | Demon Siege | Offer an item at an altar, survive, it upgrades | skip | Out in Part 8 (a second upgrade system) | - | - |
| Redemption | Alignment | Good/evil standing | skip | Commons relationships are the reputation (Part 8 "Left out") | - | - |
| Avalon | Herbology bench | Trade herbs for tokens | skip | Second currency (Part 8 "Left out") | - | - |

Counts (108 rows, near-identical entries grouped): **covered 49, partial 23, gap 13, skip 22** (the statue row "skip (until Act 7)" counts as skip), plus one mixed QoL row (covered/skip). Counted with a script over the tables above.

## 2. Thin spots, ranked

| # | Gap | Act | Terraria verb | Narrative hook (Starfall) | Lean change | Size |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | **Rare-creature bounties** | 1+ | Hunt a named rare enemy for a reward (Thorium Tracker, lifeform analyzer) | The Hollow Star's sour ground breeds Dissonant elites; a town's reeve posts a notice when one prowls near, as the order once tallied what came out of the craters | A new ask kind on the reeve's notice board (Legends `reeve/`): "bounty", naming one elite or rare species seen within the town's range, paid in coin from the treasury (coins move, none made) and standing. The Hunting perk "Bounty" (already text in `hunting.json`) makes asks name more species and shows them on the compass bar. Lenses: fight, stealth (sketch it instead for half pay), summon | S-M |
| 2 | **Bestiary completion opens shops** | 2+ | Fill the bestiary to unlock the Zoologist's stock | The Archivist was the order's record keeper; a town that shows the Star's creatures earns her trust | Give museum prestige its first reader (it has none, `DESIGN-CALLS.md` #756): Zoologist wares gated by prestige (5, 15, 30 species): terrarium glass, larger cages, a gilded-critter frame. Archivist's `study` free once per day above 20 | S |
| 3 | **Sealed vaults and their keys** | 3-6 | Earn a biome key, open that biome's locked chest | The order sealed its archives as the machines failed; each vault takes a tuning key forged from that ring's star metal and a part from the act's boss | A sealed-vault landmark per ring (Wilderness), one legendary prefab and an archive page inside; the key is a Tinkers-style part cast from the ring's material plus a boss trophy part. Test the condition (README § Principles): the door also opens to a breaker tool or a demolition charge, at the cost of the archive page burning | M |
| 4 | **Relay pylons as wake points** | 4-5 | Buy a pylon from happy townsfolk; travel between towns | The relay pylons fed the pods. Restore one in a content town and the pod can rebuild you there | A restored relay pylon (brass, copper, the Act 4 transformer) placed in a town of mood 60+ with 4+ residents becomes a wake point: you may choose it as your next wake after a death, and Recall may step you to it. No new teleport beyond Recall (call 1) | M |
| 5 | **Signal wiring and actuators (#22)** | 3 | Wire plates, timers and gates to doors, traps and actuated blocks | The tuning relays: the order wired its halls to ring on a signal | Already #22. Lean first slice: signal wire in the four `WireColour`s, plate/lever/timer as sources, one actuated frame block and one AND/OR gate. Everything else stays Create and CC | L |
| 6 | **Terrarium room type** | 0-1 | Keep critters in cages as living furniture | Earlier wakers kept a jar by the cot; the Bug Collector's Bible | Add TERRARIUM to `RoomType` and `RoomTypeRules`: 3+ occupied jars, cages or tanks and a plant. It closes the Leads `terrarium` step, feeds home score and the Curating perks, and Better Fishtanks (Try) slots in as its Act 4 size | S |
| 7 | **Festivals** | 1+ | A party: everyone gathers, mood rises, gifts are given | Friendsgiving itself: the Harvest Moon feast | One `TownEvents` event: on the Harvest Moon (Enhanced Celestials, pinned) or by ringing the meeting bell with a fed stock and a tavern, folk gather at the square for the evening; Community +, a merchant detours there, presents (Supplementaries) can be gifted. Fairy Lighting is the decor | S-M |
| 8 | **Named quest fish** | 0-5 | Catch the one fish the Angler asked for today | The Angler collects the Star's odd fish for the order's old catalogue | Angler's ask becomes one species a day from a `quest_fish` tag (regional, by act), shown on the Ledger Fish page with its hours; rewards keep the current table | S |
| 9 | **Regional crates** | 0+ | Each biome's crate holds that biome's goods | Crates are wreckage from the order's barges, each region's cargo | Tide crates roll an extra pool by the eight fishing regions (`tools/fishing/frontier_waters.json`): that region's seeds, woods, dyes, a specimen. Data only, through `tide_loot.py` | S |
| 10 | **Blade in the stone** | 1-2 | Find an enchanted sword at a shrine | An Iteration from an earlier cycle fell here with their blade | A rare wayside landmark (Wilderness) holding one legendary prefab at its act (rule 6); lifting it needs Construction or a pry bar, so it is a find, not a fight | S |
| 11 | **Underground trader** | 1-3 | Meet a merchant in the caves | A stranded Iteration from a failed cycle, still digging | One deep-mine camp kind (Legends) with a lasting trader who buys ore and sells rope, light and canary cages; reuses the merchant shop and goodwill | S |
| 12 | **Town pets** | 0 | Adopt a pet that lives in town | The Wake Hall's ship's cat | A stray moves in to a fed town with a pet bed; Community +, pettable (the niche `pet` act) | S |

## 3. Calls for Ian

1. **Fast travel between towns (Terraria's pylons) under the no-teleport rule (#29).**
   Options: (a) keep #29 as is: travel stays trains, minecarts, gliders and the Recurrence's Recall; (b) relay pylons
   as wake points only: a restored pylon in a content town is a place your pod can rebuild you after a death, with no
   voluntary teleport; (c) (b) plus Recall may target any restored pylon, so Recall becomes the pack's one fast
   travel, still earned at the Recurrence; (d) move Recall earlier (Act 5) and allow (c).
   **Recommend (c)**: it keeps #29's spirit (one teleport, earned late), ties the pylons and pods into the story,
   and gives happy towns a reason to exist far apart.
2. **Biome vaults and keys.** Options: (a) sealed vaults per ring opened by a key cast from the ring's material and
   a boss trophy part, with a forced-entry road; (b) vaults opened only by knowledge (a tuning copied from a log),
   which revives part of the cut rumor map; (c) out, chests stay as they are.
   **Recommend (a)**: one landmark kind and one key recipe per ring, using materials and trophies we already have.
3. **Mob statues and spawners at Act 7.** Options: (a) none: Act 7 infinite drops come from bestiary data cores
   only (the borrowed Hostile Neural Networks idea); (b) a wired statue per species (a bestiary page at its last
   stage plus a trophy) that spawns that mob on a signal, from Act 7; (c) both.
   **Recommend (a)**: one infinite-mob road, a machine, no farm-in-a-box; statues stay decor.
4. **The Tax Collector's verb: a charter holder's share.** Options: (a) a chartered town pays its charter holder
   10% of its daily treasury surplus at the Town Ledger (coin moves, none made); (b) no passive income: coins come
   only from trade, drops and bounties.
   **Recommend (b)** for now: rule 8 and the bounded money supply favour active play; revisit if towns feel like a
   cost with no return.
5. **Biome music cylinders (music boxes).** Options: (a) a wax-cylinder recorder at Act 2 that records a biome's
   ambient track, playable on a phonograph, a collection set for Curating; (b) out: boss discs and the Bard's
   instruments are enough music.
   **Recommend (a)** if collecting sets are wanted (it is one item, one block and one tag per biome); otherwise (b).
