[← 02-whats-in-the-pack (index)](../02-whats-in-the-pack.md)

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

**Stockpiles take space, as in Eco.** Chests, barrels, shulker boxes and backpacks no longer take placeable blocks (Ian, 28 Nov 2026). They hold items that can't be placed, such as ingots, tools, food and coins. Blocks go in a stockpile, a marked floor area where they stack as real blocks you can see, or in a storehouse block that holds one kind per cell. A town's timber, stone and ore is what sits in its stockpiles, so a rich town looks rich and a raid can carry off what's on the ground. Player inventories still carry blocks. Exile Core owns stockpiles and storehouses, so they work without a village, and Commons reads them as a town's stock (see Storage rules on the Design tab).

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

**Money stays bounded.** Trade money is four coins: copper, silver and gold coins and the diamond chip, with 100 of each worth one of the next (Ian, 28 Nov 2026). They replace Numismatics, ride in a coin purse or a chest, and merge and split on their own. Orbs stay crafting currency that villages don't buy. Each act has a top coin: copper in Acts 0 to 1, silver in 2 to 4, gold in 5 to 7, platinum from Act 8. Coins enter when a settlement buys from a player and as mob, boss and dungeon drops (mobs killed with no player nearby drop none, so farms don't mint coins), and leave through purchases, wages, rent, repairs and rerolls, so the supply can't run away. Coins that build up in a treasury are what lets a town buy more, so a well-run town is a richer customer.

**Numismatics' machines run on the four coins (the top one is now the diamond chip)** (Ian, 29 Nov 2026; [#507](https://github.com/cybersicilian/friendsgiving-mc-27/issues/507)). Create: Numismatics is back for its machines only: the Vendor (a player's shop selling or buying one item), the Andesite and Brass Depositors (paid redstone: train tolls and paid gates), the Bank Terminal, cards and the Blaze Banker. Exile Compat bridges it: a spur is worth one copper, so its six price rows read 1 copper, 10 copper, 1 silver, 10 silver, 1 gold and 10 gold; buyers pay from the coin purse (forged coins never count) and sellers are paid into it; a machine's takings go to its owner's account; and every Numismatics account is a Town Ledger account, so a card spends what you have banked in any town. Its six coins never exist: no recipe makes them, accounts start empty, its coin slots give nothing, and they are hidden from recipe viewers. Vendors keep the prices their owners set and are not indexed to the server price level, so inflation shows up as vendors that need repricing.

**Prices inflate with the money supply** (Ian, 29 Nov 2026). The server has one price level that multiplies every town price, the merchant's traveller cut and every chunk-upkeep fee. Each day it moves a tenth of the way toward (money / demand)^0.5, held between 0.8 and 4. Money is the coin in circulation: town treasuries, Ledger accounts, and the purses of players seen in the last 30 days. Coin lying in chests doesn't count, since hoarded coin isn't spent. Demand is what the economy can hold: each townsperson's daily spending at base prices for their town's tier, times 30 days, plus a reserve per player of 5 silver x character level squared, so progression alone doesn't inflate prices. Mob drops are not indexed, so inflation erodes them, and fees keep pace, so the sinks grow with it. `/commons economy` shows the level, its target, the week's change and the census. Every number is in `data/exile_commons/exile/economy/money.json`.

**Counterfeiting** (Ian, 29 Nov 2026). A Coin Die (iron) strikes base-metal ingots held in the off hand into forged coins on an anvil, one ingot a strike (sneak for the stack), for Smithing XP: tin makes silver from Smithing 30, brass makes gold from 50, and silver makes platinum from 70. Quality runs from 50% at the gate to 100% at Smithing 99. Forged coins look real but carry their quality, and the purse won't take them. They don't merge into the next coin or make coin piles, so they can't be laundered. The only way to spend them is to deposit them at a Town Ledger. Each deposit risks being caught: per coin, the flaw left by quality, cut by up to half by Trade, never below 3%, compounded over the square root of the handful. Passed coin becomes real account money, which you withdraw by sneak-using the Ledger with an empty hand, and it adds to the money supply, so heavy forgery inflates prices for everyone. Caught coin is destroyed and drops every townsperson's feeling toward you by 20. The server totals what was passed and what was caught.

**The Coin Cannon** (Ian, 29 Nov 2026, after Terraria's coin gun) shoots money: one coin a shot, from the off hand (forged coins too) or else the purse's smallest. Copper hits for 3, silver 6, gold 10 and platinum 16. Every fired coin is destroyed, so the cannon is a money sink that pulls the price level down. A turret version waits on the base-defence turrets in Exile Core.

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
| [Create: Numismatics](https://modrinth.com/mod/numismatics) | LGPL-3.0 | Coins, banking, vendors for Create | In for its machines (1.1.0, #507); its coins are hidden and its money is the four coins, the purse and the Town Ledger |
| Lightman's Currency, Numismatic Overhaul NeoForged | Apache-2.0, MIT | Coins, ATMs, trader blocks | Numismatic Overhaul is a candidate base for the four coins (MIT); otherwise we write four coin items |
| MCA Reborn | GPL-3.0 | Talk, marry, family life | Not in the pack (it replaces villagers). It is the design reference for Legends' talk menu, marriage, children and family tree (#674) |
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
3. **Pack repo.** Create the packwiz repo `friendsgiving-mc-27` with the lead picks from the roster, then check each one's 1.21.1 build.
4. **Exile Core v0.1.** Scaffold it with Modlab `new_mod`: levels, one talent tree, the Apotheosis-to-Tinkers bridge, the currency item, and the no-vanilla-gear data pack with its test.
5. **Exile Tinkers v0.1.** Scaffold it with Modlab `new_mod`: the spear (trident), the hammer (mace) and wings (elytra), as Neo Tinkers' tool definitions and modifiers.
6. **First bridge.** Create can make currency from essences, and one boss core gates the AE2 controller.
7. **Friends playtest.** Four players over e4mc, tuned against the cohesion tests.
