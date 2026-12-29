# Realms: the living world above the town

Ian, 2026-12-01: "Let's start planning out the Dwarf Fortress side of the modpack: simulations, economy, stories,
kingdoms, settlements, etc." This is that plan. It doesn't redo the Living world tab (#153, Exile Legends) or the
villages-and-economy design (Exile Commons). It adds the layer neither has yet: **what happens between towns, and
what keeps happening when no player is watching.**

Status: **planned**, with Ian's calls in (§ Calls for Ian, 2026-12-01). Everything else uses sensible defaults
(README rule 10). Epic [#1418](https://github.com/cybersicilian/exilecraft/issues/1418); phase issues under § Phases.

## What we already have

| Layer | Built (code on main) | Where |
| --- | --- | --- |
| People | Townsfolk needs and mood, professions by pay, traits, likes, memories, ties, black moods, family (marriage, births, family tree), talk parchment, graves and shades | Commons `town/`; Legends `folk/`, `family/`, `talk/`, `dead/` |
| Places | Settlements with tiers, freeform rooms, stockpiles, market and prices from stock, the four coins and the price level, chunk keeping, links that towns build themselves (trail to train), migration | Commons `town/`, `economy/`, `keeping/` |
| Between towns | **Town ties**: one standing number per pair of towns, raised by aid and lowered by neglect, read by migration (#511); relief when a town is sacked; travelling merchants on circuits; refugees and pilgrims | Legends `relief/`, `roads/` |
| Memory | Chronicle, memorials, storied items, the Founding Record (60 years, a few dozen figures, bound to real sites), the Calling | Legends `chronicle/`, `storied/`, `record/`, `calling/` |
| Threat | Named raid leaders who come back, Terraria-style invasions, eight factions as data (biters, Cinder Host, Deep Ones, Gleaning, Hollowed, Hush, kobolds, Umvuthana) with standing per town, envoys, recruits, kobold delvers, Command Post squads with upkeep | Legends `raids/`, `factions/`; Exile Command |
| Settlements in the world | Steadings, hamlets and hubs sited by ring (#131, open); hubs grow through their builder (#469, open); town ground is a fixed 96-block column (#29) | Commons `world/`, `docs/worldgen.md` |
| Asks | The reeve's notice board | Legends `reeve/` |

## The gap

Everything stops at the town line. Each town is its own island with its own ledger: it trades through players and
merchants, has ties to its neighbours, and dies or grows on its own. Nobody rules more than one town. No town wants
anything from another except aid. The world's history ends at the Wake: after that, the Chronicle only records what
players do. A sacked town gets relief, but a rival never takes it. Stories pile up as a log, but nothing in the log
sends a player anywhere.

Dwarf Fortress feels alive because **the world goes on without you, and you hear about it.** Civilizations hold
sites, trade, feud and go to war off-screen. The results show up as caravans that don't come, refugees, a new lord,
a ruin where a town used to be, and rumours in a tavern. This plan adds that, in the lean way the pack builds
(README § Rules): a few pieces, each with one verb, plugged into the ledgers and the daily step we already run.

## Rules this layer follows

1. **Ledger, not entities.** Realms, wars and trade are rows in the simulation's ledger ([spacetime.md](spacetime.md)). Entities show up only near players
   (as roads/ already does). Nothing loads a chunk.
2. **Two clocks.** Towns keep Commons' daily step. Realms get a **world turn**, once a season (42 in-game days: three
   14-day months of the calendar, [calendar.md](calendar.md)), which settles growth, feuds, wars and founding. The rules are pure code in `libs/exile-rules`
   (`realm` package, no Minecraft types, JUnit-tested; moving to Rust, [spacetime.md](spacetime.md)). That makes them reusable as a general polity simulation
   and fast enough to run off the main thread.
3. **Broken, never gone, for player work.** NPC towns can burn, fall and become ruins. A town players built or
   chartered can be sacked (stock, people, standing) but is never deleted. This rule holds from the Living world tab.
4. **You hear it before you see it.** Every off-screen outcome reaches players three ways: a Chronicle entry, a
   rumour a townsperson will tell, and a change in the world when the chunk loads (a ruin, a new banner, a new hamlet).
5. **Original.** Our cultures (Settler, Starwatch, Artificer, Hollowed) and our factions, in the Starfall's voice.
   There are no dwarves, no "fortress" and nothing that reads as Dwarf Fortress.

## The pieces

Sizes: S is days, M about a week, L several weeks. Each piece names its one verb.

### R1. Holdings on the land: baronies, duchies, kingdoms (M): *swear*

Ian, 2026-12-01: "world regions: kingdoms, duchies, baronies, etc., with relationships, politics, economics, all
born around emergent systems. I want the world to feel *alive*."

The land is already cut into named regions. Exile Wilderness's geography (`geo/Regions`, #485) makes clumps of ring
cells round sites about 960 blocks apart, each with a name, a voice and a peak. Holdings sit on those regions, so
every border is real ground a player has already walked and named.

**Regions are irregular** (Ian, 2026-12-01). A barony is whatever shape its land is: a sliver of valley between two
ridges, a broad plain, a coast, an island, a marsh. Borders follow rivers, ridgelines, coasts and ring edges. Sizes
vary widely, so a small rich barony can outweigh a big poor one. If `Regions` comes out too even (similar sizes,
round clumps), it gains terrain-weighted growth: cells join across easy ground and stop at water and steep rises,
with site spacing drawn from a range instead of a fixed 960. Duchies and kingdoms are clumps of adjoining baronies,
so they are irregular too, and they change shape as holdings change hands.

| Rank | Land | Seat | Holder | Typical size |
| --- | --- | --- | --- | --- |
| **Barony** | One region | Its biggest town (steadings and hamlets in the region count as its villages) | A baron or baroness: a named townsperson | about 1 km across |
| **Duchy** | 3 to 6 adjoining baronies, usually split by rivers, ridges and ring edges | The richest barony's seat | A duke or duchess | a few km |
| **Kingdom** | 2 to 5 duchies | The richest duchy's seat | A king or queen | a culture's heartland |
| Free town, march | A barony or player city that answers to nobody, or a border barony facing another people | Its own | Its reeve or a marcher lord | one region |

- **Holders are people.** Every holder is a named townsperson from Legends' folk and family, with traits and ties,
  who ages, marries and dies. Titles pass through the family tree. A noble house is a family that holds titles.
  Marriage between houses (Legends' Betrothal Ring rules, used by NPCs on the world turn) is how realms merge
  without war.
- **Liege and vassal.** A barony owes its duke a share of its towns' treasuries (the tithe, R2) and levies in war.
  The duke owes the same to the crown. Each vassal has an **opinion** of its liege, built the way town ties already
  are: a fair tithe, help in a famine, a won war, and a liked ruler raise it; a heavy tithe, a lost war, an unmet
  famine, a rival house and a ruler they dislike lower it.
- **A holding is only as strong as its towns.** A barony's wealth, levies and food are the sum of its settlements'
  Commons ledgers. There are no separate "realm stats", so everything that grows a town (players included) moves the
  politics above it.
- Data: `Holdings` saved data in Commons (`realm/`), a tree of region ids to titles, holders and opinions. The pure
  rules (opinion, succession, inheritance, splitting) live in `libs/exile-rules` `realm`.
- Worldgen: the Founding Record (R7) plants the starting tree. Unclaimed regions stay wild until someone settles them.
- Seen: a holding's banner on its seat's hall and on boundary stones on the roads, borders inked on the atlas (the
  map already inks regions), the holder in the seat's hall (talk), a Holdings page in the Ledger and on the Census
  Board.

### R1b. Politics from the people (M): *scheme*

Nothing is scripted. Every political event is a rule acting on people and ledgers, run on the world turn (R4):

| Event | Arises when | What happens |
| --- | --- | --- |
| Succession | A holder dies (old age, a raid, a war, a player) | The heir takes the title. With more than one claimant (siblings, a spouse's house), the title may split or go to a contest |
| Claim | A marriage, a split inheritance, or a holding once lost | A house remembers its claims. A claim is a reason for war (R5) |
| Revolt | A vassal's opinion stays low and its strength rivals its liege's | It breaks away as a free town, or swears to a rival liege |
| Faction at court | Vassals who share a grudge (all taxed hard, all lost men in one war) | Together they press demands: a lower tithe, a new heir, independence |
| Alliance | Marriage, a shared enemy, high ties | They join each other's wars; their trade tolls fall |
| Famine, plague, prosperity | Commons stock and mood across a barony | Opinion moves, migrants flow, a rich barony rises in rank |
| Elevation | A barony outgrows its duke, or a duchy outgrows the crown | A new duchy or kingdom is made, with banners redrawn |
| Grant | A duke holds more than three baronies himself, or a king more than five (the demesne limit; Ian, 2026-12-14, [#1562](https://github.com/cybersicilian/exilecraft/issues/1562)) | Each spring he grants the one farthest from his seat to a reeve's family, raised there as a new house and sworn to him. Never the barony his seat stands in, and never a player's: a player grants their own |
| Plot | A ruler who leans to it (crafty, cruel, ambitious; rarely the just) has a motive: a hot grudge, a claim on another's title (murder for it takes cruelty or craft as well; a claim alone makes a usurper, #1702), an heirloom their forebear made in another's hall | Over one to three years it ripens and strikes (a murder, a theft) unless found first. Found, the wronged house swears a grudge. Struck unseen, it stays a secret while the plotter lives and may still come out. On a player's house it signs at least a season first, and play stages the strike ([#1697](https://github.com/cybersicilian/exilecraft/issues/1697), step `PLOTS`, schema 6) |

A ruler's traits bias each choice: greedy rulers tithe hard, ambitious ones press claims, pious ones honour old
treaties. The outcome is still the rules' outcome on the ledgers, so the same seed and the same play give the same
history. Players push it by what they do: filling a famine, killing an heir's assassin, carrying a marriage offer,
backing a revolt.

### R2. Laws and mandates (S): *petition*

The charter has four kinds of law, each a number or a list the ruler sets on the world turn from the realm's state:

| Law | What it does | Reads / writes |
| --- | --- | --- |
| Tithe | Share of each town's treasury paid up the chain each season (town to barony, barony to duchy, duchy to crown), set at each level | Commons treasury; vassal opinion |
| Toll | Coins per cargo on the realm's links (players pay at toll posts, where Numismatics depositors already work) | Transport links |
| Ban | A good the realm won't export, or a good it outlaws (smuggling is a road) | Market, merchants |
| Mandate | A demand the ruler posts: "the seat needs 200 iron by midwinter". It goes on every reeve board in the realm and pays in standing and titles | Reeve board |

Players change a law by **petition**: a written plea (Scribe-made, a market good) delivered to the ruler, granted by
standing and the realm's need. Failing a mandate costs the realm's standing with your towns, never your buildings.

### R3. Trade between towns, and trade commodities (M): *haul*

Towns trade with each other on the daily step, along their links. Each day a town sells its surplus above target
to linked towns short of it, at Commons' prices, up to the link's cargo a day, and pays the realm's toll.
Travelling merchants already show this trade near players. Three additions give it a reason to exist:

- **Trade commodities** (Ian, 2026-12-01). Commons' commodity list (about 20 bulk goods: grain, timber, ore, ingots,
  cloth and so on) grows by four kinds:

  | Kind | What | Examples (names are placeholders for the style guide) | Where from |
  | --- | --- | --- | --- |
  | Staples | Bulk goods every town eats or uses | grain, salt, timber, cloth, fuel | Everywhere, at different costs |
  | Regional goods | Things a region's land makes best | a marsh's peat and reed, a coast's salt fish and pearls, a mountain's ore and slate, a steppe's wool and horses | The region's terrain, biome and real ore under it |
  | Crafted wares | Goods a town's trades and skill make | glassware, dyed cloth, wine, spirits, brews, books, clockwork, Create parts | Its workshops and professions (Commons) |
  | Peoples' goods | What only another people trades | Deep One coral and drowned silver, kobold-cut gems, Umvuthana hides and masks, Hollowed relic-iron (contraband in Settler realms) | Faction regions, by standing |

  A commodity is a **tag group of real items** (`exile_commons:commodity/<id>`), so items from any mod join by tag
  (rule 7). New items only where a people's good has no item yet, each with one verb (rule 11). A **bale, crate or
  cask** of a commodity is the bulk trade unit: a placeable block (it takes space, per the stockpile rule), packed
  and unpacked at a market. Caravans and boats carry those.
- **Regional prices.** Each town has 2 to 3 staples it makes cheaply and a few goods it can't make at all, so
  prices differ along every road. That gap is what players, merchants and towns fill. A realm's laws (bans, tolls)
  and wars (a blockaded road) move the gaps. A famine three baronies away shows up as a high grain price at your
  market and a rumour (R6).
- **Caravans you can join.** A caravan forming at a market hires an escort, and its contract goes on the reeve
  board. You can escort it, rob it (standing drops in both realms; banditry is a road), or run your own cargo on
  the same link from a Trade Post.

Inflation, the coin rules and "coins can't be made" stay as they are. Tithes and tolls are the new sinks and
transfers.

**Built (2026-12-02, compiled, not yet seen in a world): the realms' law on the roads.** `libs/exile-rules`
`realm/trade/TradeLaw` reads, from the records, how goods cross between two realms: free within a realm, between
allies and across land no realm holds; shut by a war, or by an embargo once the two houses' standing falls to -60;
otherwise the realm goods enter takes a toll of 2‰ of the price for each point of standing below 60, at most 25%
(about 7-14% between most neighbours in the test histories). Commons' `TownTrade` takes its terms each way along a
link from a `Law`, with a toll as a share of the price kept by the town the goods enter, counted in thousandths of a
copper so a cheap staple's toll isn't rounded away. Legends `realm/RealmTrade` sets the law from the records
while a world with a history is open, and `/legends realm` lists the law into each neighbouring realm. Commons'
daily trade (`world/TownLinks`) trades under it. The deepening plan is
[plans/realm-politics-deepening.md](plans/realm-politics-deepening.md).

**Built (2026-12-03, compiled, not yet seen in a world): toll posts and the law on the merchants** (#1914). Where a
town road (a Commons link's route) crosses from one realm into another, the realm raises a **toll post** at the
crossing (Legends `realm/toll/RealmTollPosts`): a post beside the road with a red-and-white boom across it, five
blocks long. Its board shows, on each face, the arms of the realm you enter going that way, a coin and the toll's
share ("12%"); the arms are drawn from the house's banner seed by `libs/exile-rules` `realm/calc/Arms`. Walk up to
the boom carrying goods and the toll is taken from your purse: the share, of what your commodities sell for at the
market of the nearest town in the realm ahead, which keeps it. Goods count wherever you have them (#1940): loose in
your pack, one level into a backpack, box or bundle you carry, and in what you ride, lead or draw (a chested mount, a
chest boat or minecart, a cart, the stores of a contraption you ride), all at the same share of the same price
(Exile Core `storage/Carried`). The boom lifts; using the post pays from beside it.
With no goods you pass free, and a paid pass lasts 30 seconds. Short of coin, the post asks for a coin and the boom
stays down. You may go round (smuggling is a road); being caught is the crime work's (#1939). A road shut by war or
embargo shows as a chained boom with crossed planks, and the board's coin struck through; it never lifts, and
townsfolk path round it. Walkers and townsfolk lift an open boom; beasts don't. The posts are the realm's: not
crafted, no drop, raised again a day after one is broken. Merchants obey the same law (`roads/MerchantRules`,
`MerchantCircuits`): they never take a shut road, weigh a toll against the gain, and pay it to the buyer town's
market when they sell. The rules are `libs/exile-rules` `realm/trade/TollPost` (the share of a load, where a route
crosses, which side of the boom you are on). The how-to is a process card that stands by the post.

**Built (2026-12-03, compiled, not yet seen in a world): realm roads** ([#1948](https://github.com/cybersicilian/exilecraft/issues/1948)).
Ian, 2026-12-03: "Settlements in the same realm should be generally connected to each other, feeding in to the capital
of the parent." Each realm is a tree of groups: a barony's towns under its capital, the baronies' capitals under their
duchy's, the duchies' under the crown's. In each group every town feeds one nearer the group's capital, the cheapest to
reach counting half of how far that one still is from the capital (`libs/exile-rules` `world/FeederTree`), so
neighbours join each other and their road runs on toward the capital, and a town out on its own goes straight there.
Commons opens a **realm road** along every feed (`world/TownLinks`, `Transport.Link.trunk`): it opens whatever its
length, the town nearer the capital builds it as it builds any road (a village can also build outward from the other end),
and once it is a road it carries trade and travellers the whole way. Legends `realm/RealmRoads` reads the groups from the
records, so the roads follow each season's lieges. Each settled land sends only its chief to the next tier.
A founded faction capital heads its region, otherwise the largest population wins, breaking ties by town ID.
The chief on the recorded seat's land, or the vassal holding it, heads the holding. With no settled seat, the
same capital and population rule applies among its chiefs. Towns on unheld land share local roads within
each known region, even before a generated hub appears. Roads between realms still open by reach,
and toll posts stand where those cross (Ian's card,
2026-12-05: "By reach only", over a network joining every realm's capital). A town with no builder lays its roads with
a gang of one hand per 8 townsfolk (Ian's card, 2026-12-05), so realm roads get paved in fresh villages too. The history lays the
same roads as sites (step 14, `Places`, Java and Rust, [#1949](https://github.com/cybersicilian/exilecraft/issues/1949)):
a barony's settled lands feed its seat and the seats their liege's, a road or bridge at every land crossing on the way.
No road is paved over open sea ([#1950](https://github.com/cybersicilian/exilecraft/issues/1950)): a route that
crosses more than 48 blocks of water at a stretch is a sea lane, which boats carry once both towns could lay a road
(no dock needed), so an island town stays joined to its realm; a road a player charts across counts as a road.
A traveller shown on such a lane crosses in a boat ([#1968](https://github.com/cybersicilian/exilecraft/issues/1968),
Legends `roads/Ferry`): a walker in water with water 8 blocks on along its route puts a spruce boat in, rows the route,
and steps ashore where land is 3 blocks ahead, and the boat goes with it, so nobody is seen swimming open water.

### R4. The world turn (L): *(the stage)*

Once a season, every realm and faction takes a turn in a fixed order, resolved by pure rules from its ledger:

1. **Grow or wither.** It uses its towns' populations, stock, mood and treasuries, which Commons already steps.
2. **Found.** A realm with surplus people sends settlers to a free **site** (a flat, watered spot near its links
   that worldgen marked). The new hamlet appears as a placed camp the next time the chunk loads, grows by Commons'
   rules, and its builders lay the road.
3. **Relate.** Ties between realms move with trade, aid, insults (a broken mandate, a robbed caravan, a raid traced
   back) and the ruler's traits. Above or below a threshold, ties turn into a treaty, a feud or a war.
4. **War** (R5), then **succession and unrest**: rulers age and die (the family tree), heirs contest the seat, and a
   town with low mood and ties may break away.

The turn writes Chronicle entries and rumours (R6) and changes the world through the same hooks relief and raids
use. Budget: under 50 ms a season for about 12 realms plus factions, run off-thread, and results applied on the
server thread. `/legends realm turn` forces a turn for tests.

**Where the simulation runs.** In SpacetimeDB (Ian, 2026-12-02: "the lore and simulation server shouldn't be a
separate server, it should be Spacetime!"; by card: divided with the sandbox engine, ported to Rust, on Maincloud). It
replaces the optional Java process this section first planned (`exile-realm-sim`, Ian's 2026-12-01 idea of a simulation
server, never built). The division, the link, the cost and the phases are in [spacetime.md](spacetime.md), epic
[#1442](https://github.com/cybersicilian/exilecraft/issues/1442).

What this section fixed still holds. The world turn and the deep history are one pure function, **snapshot in, events
out**: a snapshot holds the holdings tree, houses and people, town ledgers in aggregate, ties, claims, wars and the seed;
events are typed changes plus the Chronicle entries; both are versioned records. Determinism (same snapshot and seed,
same events) is a test, and now also the port's: the Rust must give the Java's events. What changes is the authority:
the simulation owns the off-screen ledger, the game owns the loaded world and reports deeds. The game still never waits
on it.

### R5. War and peace (M): *take a side*

A war between realms (or a realm and a faction) is a list of **sieges**, one town at a time. Off-screen, a siege
settles by the rules: strength from population, guards and squads, walls (the room scanner's guardhouses), stock
and allies. The loser's town is sacked (stock, people, relief) or changes realm. Near players, a siege runs as an
**invasion** through the framework that already exists (heralded the night before, waves, breachers, a boss bar),
so the war is something you fight in.

Players can **take a side**: defend a town, ride with an attack in person, cut a supply road, or carry a peace
offer between rulers (an envoy item, delivered in person). Ian's Recruits calls (2026-11-30, `invasions-and-command.md`)
hold: squads take orders only from the post, on their own town's land. There is no warband in the field and no
siege won by holding ground. A town's levies add to its siege strength off-screen, and on-screen they defend at home. Hollowed raids and faction invasions
stay as they are. Peoples hold land (R1), so the Hollowed dominion's and the factions' raids become part of the same war table.

### R6. Rumours and the Archive (M): *follow*

The Chronicle becomes the pack's quest system, without quest books (README rule 4):

- **Rumours.** Each townsperson knows a few recent Chronicle entries from nearby, weighted by distance and by their
  ties. On talk they tell one in their own voice: "They say the Hollowed burned Wellford. Old Mara's kin fled to
  Saltmarsh." A rumour pins a place on the atlas once heard. Every off-screen event the world turn writes, and every
  record site, can be a rumour. That makes the world turn a source of places to go.
- **The Archive.** A new room type (study plus shelves of Chronicle volumes) in a town of tier town or higher. In
  it, a lectern opens the Chronicle as a legends browser by **figure, site, realm, artifact and war**, which the
  Chronicle doesn't have yet. Skeuomorphic: you read bound volumes, never a menu tree.
- **Questlines.** Exile AI ([exile-ai.md](exile-ai.md), #1649) builds questlines, figure arcs and each season's
  narrative events on the Chronicle, rumours and the site ledger, and players' deeds in them feed the next world turn.

### R7. Deep history: a few centuries (L): *(at worldgen)*

Ian, 2026-12-01: a few centuries. At world creation, the world turn's own rules (R4) run for about 300 years from a
handful of founding houses per people. They run on regions only: no blocks, a seeded and pure core, off-thread,
with a budget of a few seconds. What comes out is today's holdings tree, the living houses with their family trees,
claims and grudges, the kingdoms that rose and fell, wars and their battlefields, and the artifacts made and lost
(R9). The existing 60-year Founding Record becomes the last chapter of that history (years 1 to 60 of the Fall; the
deep history is years 240 to 1 before it, dated in the calendar's Reckoning, [lore/history.md](lore/history.md)). The
Chronicle opens with that history, so the Archive (R6) can be read from the first day.

**Places and history are made together** (Ian, 2026-12-01: "locations should emerge from the lore and lore from the
locations. It should be proper dwarf fortress lore generation"). The history runs on lands that carry their real
features (rivers and fords, passes, peaks, coasts, ore, caves, craters), so seats, wars and lairs follow the land.
Every event with a place writes a site to one ledger, and the ruins, battlefields, tombs, mines and lairs generate
from that ledger where the history put them, instead of being bound afterwards to structures placed on their own.
Lore text renders only facts the ledger holds. The contract is `docs/lore-generation.md` (#1632, #1633, #1634).

### R8. Titles (M): *hold*

A player's standing within a realm becomes a **title** granted by its ruler, and each title is a power:

| Title | Comes from | Power |
| --- | --- | --- |
| Friend of the realm | Standing in its towns | Tolls waived; the ruler will see you |
| Warden of a road | Escorts, cleared raiders on a link | Collect that link's toll; post its caravan contracts |
| Champion of a house | Fought its war, saved an heir, recovered its artifact | The house backs your petitions; its heirs ask you to their weddings and councils |
| Envoy | Starwatch standing; a treaty carried | Carry offers between rulers (peace, marriage, alliance) and be heard |
| Reeve of a town | Mandates filled; the town's ties | Set that town's work orders and ask its tithe lowered; its Outpost Deeds cost less |

**Players may rule, as high as they choose** (Ian, 2026-12-01: first "adventurers only", then "players should be
able to rule cities, start and found cities", then "the player to be able to manage their realms at the highest
level if they choose"). Both ways stay open all game, and players pick:

- **As adventurers** they push NPC houses' politics from outside: back a claimant, broker a marriage, fill a famine,
  kill an heir's rival, carry a treaty, recover a house's artifact. The titles above are theirs.
- **As rulers** they start with a city and can climb the same pyramid NPC houses climb, by the same rules.

**Player cities.** Players found towns (the Charter) and rule them as they grow from hamlet to city. A player town is
a **chartered free town** on a barony's land. In politics it counts as a peer of a barony: it has an opinion of its
neighbours, makes alliances, can be besieged, and can be offered fealty. Its players choose:

- **Free**: no tithe, no protection. The surrounding house may press a claim on it, which is a war (R5).
- **Sworn** to the barony's house: it pays the tithe, its levies answer the house's wars (defending at home, per the
  Recruits call), and the house defends it and opens its markets and roads toll-free.

Its rulers set its own laws (R2 and R10: tithe on its own residents, tolls on its links, bans, what counts as a crime
and what it costs), post its own mandates on its reeve board, and grant its townsfolk offices (reeve, guard captain,
warden of its roads).

**The player house.** The group is one **house**, the same record an NPC house is, with a name, a banner and a seat.
It rises by the routes NPC houses use, so nothing is a special unlock (rule 12: a cost, not a wall):

| Rank | How a player house gets it |
| --- | --- |
| Barony | Its city becomes the region's strongest seat, then the region's towns swear to it (their ties and opinion), or it takes the barony by war on a claim, or a liege grants it to a sworn city |
| Duchy | It holds the most of a duchy's baronies, or a marriage into a ducal house inherits it, or its vassals elevate it (R1b) |
| Kingdom | The same, a rank up; or it founds a new kingdom by elevation when its duchies outgrow their crown |

**Managing a realm, if they choose.** A ruled realm runs on the same world turn as an NPC one. Players act on it
in person, at the seat (README rule 4), never through a strategy menu:

- **The council.** Townsfolk the players appoint: a steward (tithes, trade, bans), a marshal (levies, walls, war),
  a chancellor (treaties, marriages, claims), a spymaster (crime, rumours, the law; R10) and a chaplain or Starwatch
  envoy. Each is a named townsperson with traits and skill, and runs their office on autopilot by default. So a
  group that only wants to adventure still has a realm that works, and every decision is one players can take back.
- **The map table** in the seat's hall shows the realm on the atlas (holdings, borders, armies, caravans, rumours)
  and takes orders: set a law, press a claim, declare war or peace, send an envoy, call levies, grant a holding to a
  vassal.
- **Court days.** On a court day (once a season, before the world turn) petitioners, envoys and vassals come to the
  hall in person with their asks. Players answer them face to face, and the answers feed the turn.
- **Vassals are people.** Player-granted baronies go to NPC vassals (named townsfolk who become a house), whose
  opinion and ambition follow R1b. A player realm can face revolts, factions at court and succession contests like
  any other. Only players can't die out of it: the group's house passes between its members.

The server is co-op, so there are no claims, wars or diplomacy between players (the Recruits call). The group
shares one house and one standing per NPC house.

Titles live in the realm ledger, show on the Census Board and in talk, and are lost by betrayal (robbing the realm,
siding against it) or by the realm falling.

### R10. Crime and law (M): *get away with it*

Ian, 2026-12-01: "there should be crime systems", with stealth, pickpocketing and lockpicking each built in its own
session. Every holding (and every player city) has laws. The law is one system in Commons. The crimes come from
whichever mod lets a player commit them, and everyone shares one idea of who saw what.

**The shared contract** (on main, 2026-12-01; every crime mod codes against it):

| Piece | Where | Who installs it | What it answers |
| --- | --- | --- | --- |
| `CrimeKind`, `Crime` | `libs/exile-rules` `crime/` (pure) | - | Trespass, theft, pickpocket, lockpick, break-in, smuggling, vandalism, assault, murder; the offender, the victim or owner, the value in copper |
| `Sight` | Exile Core `api/` | **Stealth** (default `Sight.PLAIN`: line of sight within 32 blocks) | `noticed(observer, target)` from 0 to 1, `sees`, `witnesses(level, target, radius)` |
| `CrimeAccess` | Exile Core `api/` | **The law**, Exile Commons (default `NONE`: nothing owned, reports go nowhere) | `report(level, pos, crime, witnesses)`, `ownerOf(level, pos)` |

Reached through `ExileServices.sight()` / `crimes()` and installed with `installSight` / `installCrimes`, like the
judge and pollution services.

**The law** (Commons `law/`, this plan's piece):

- **Ownership.** A townsperson owns their bedroom and its containers, a shop owns its stall, a settlement owns its
  stockpiles, storehouses and hall, and a house owns its seat. Commons already knows rooms and residents, so
  `ownerOf` reads those.
- **Witnesses carry it.** A crime nobody saw is only a missing item: the owner gets a grudge against "a thief" and
  the town's Safety need dips. A seen crime becomes a **mark** against the offender in that holding: a grudge with
  each witness and their ties (Legends' memories), standing lost with the town, and a **bounty** in coins on the
  town's board, scaled by the holding's law and the crime's severity. A witness who is bribed, befriended, scared off
  or killed (a worse crime) before reaching a guard or the hall doesn't report.
- **Guards** (Commons' watch duty, guardhouses) know your mark. They ask you to pay the fine, hand back the goods or
  come along. If you refuse, they fight you, and the town's other guards join in. Jail is a cell room type: serve
  the time (a short in-game wait, a real cost) or break out (lockpicking, which is another crime).
- **Laws differ by holding.** Each holding's charter weighs each `CrimeKind` (a strict duke hangs thieves; a free
  port shrugs at smuggling; the Hollowed dominion has no law for outsiders, only prey). A mark is local: it stays
  in the holding where you earned it and fades with time, gifts or a pardon (a petition, R2). Starwatch chapterhouses
  are sanctuary.
- **Fences and the underworld.** Stolen goods carry their owner's mark (the Pickpocketing skill's *Clean Hands*
  perk removes it). Honest shops won't buy marked goods. A **fence** will: a specialist who arrives in a town of
  tier town or higher with enough crime, and who buys at a cut. Smuggling past a holding's ban pays because prices
  differ (R3).
- **Players are never victims of the law's system** (co-op): pickpocketing works on townsfolk and hostiles, never
  players (the wave-3 skill call), and lockpicking never opens another player's lock unless they share a team.

**The three crime verbs, each its own session (Ian, 2026-12-01):**

| Piece | Owner | Builds | Already there |
| --- | --- | --- | --- |
| **Stealth** ([#1429](https://github.com/cybersicilian/exilecraft/issues/1429)) | Exile Core | The real `Sight`: light level, sneaking, armour noise (Tinkers materials' weight), cover and foliage, facing, distance, darkness of the moon; the Rogue's Stealth meter (#185's design) as its player-facing gauge; a diegetic tell when someone notices you (no HUD meter if a cue will do); while crouched, the stealth eye over the crosshair, shut (Hidden), half open (Caution) or wide and red (Detected) (`StealthEye`, #3330) | Rogue branch design (Blades: Stealth fill, Stealth Strike, Vanish) |
| **Pickpocketing** ([#1430](https://github.com/cybersicilian/exilecraft/issues/1430)) | Exile Core (`pickpocketing` skill) | Sneak-use from behind with an empty hand on a townsperson or hostile: a small pocket view of what they carry (perk-gated), a timed lift whose chance reads `Sight` and the skill. It reports `PICKPOCKET` with witnesses. The skill's perks (Light Touch, Plant, Shadow, Bump, Clean Hands, Master Thief) | Skill data and perks (`skills/pickpocketing.json`, #903); no mechanic |
| **Lockpicking** ([#1431](https://github.com/cybersicilian/exilecraft/issues/1431)) | Exile Core, with locks that Commons' owned rooms place | Locks on doors, chests and gates (an owned room's doors and containers lock at night or when the owner says), lockpicks as a made tool, a skeuomorphic pick minigame scaled by lock quality and skill, broken picks. It reports `LOCKPICK` (and `TRESPASS` inside). A Lockpicking skill if none fits | Nothing |

### R9. Artifacts (M): *recover*

Ian, 2026-12-01: "artifacts, randomly generated (maybe use the AI hook to help generate art)", with "reasonably
sensible stats and flavor". An **artifact** is a one-of-a-kind object the history made. A named crafter of a house
made it (the Calling, as an NPC event on the world turn), at a time and place, from real materials. After that it
has a life: held as a house's treasure, given in a marriage, carried into a war, taken as plunder, lost in a ruin,
stolen. Its whereabouts are in the ledger, so a rumour can say where it is.

- **Generated from a seed.** Form (blade, axe, helm, crown, ring, amulet, chalice, idol, banner, book, instrument),
  materials from the pack's material table, maker, house, era and the events of its life. A name comes from its
  deeds and material by the style guide's naming rules. Its history text comes from Chronicle templates in the
  Starfall voice.
- **Sensible stats, by what it is.** Rolled inside the band of the act its era and ring put it in, never above:
  - Weapons, tools, armour: a **legendary** under the prefab contract (rule 6, DESIGN-CALLS § gear call 10). That
    means a real Tinkers item with rolled materials, its parts' traits, fewer modifier slots and one artifact trait.
  - Rings, amulets, trinkets: an accessory with Exile Core affixes rolled from its materials and form.
  - Regalia and relics (crowns, chalices, idols, banners, books): one verb, as the Calling's relic has (a chalice
    that purifies a brew, a banner that steadies a town's levies, a crown that a house's vassals answer to), plus a
    small passive.
  - Its material's signature role (rule 11) shows in its trait, worded for the form's family (arms, armour,
    accessory, regalia): silver strikes the restless harder on a blade, and none rises where a silver crown is kept.
    Where a role has no wording for that family (leather's light armour on a book), the trait is the form's own verb
    instead, so no book carries an armour trait and no crown a weapon's (#1425). Unasked forms roll by weight, so no
    one relic crowds the ledger.
- **Art: AI-drawn parts, assembled** (Ian, 2026-12-01). At build time, PixelLab draws a library of original parts
  in vanilla style for each form: bodies, heads and blades, grips, gems, engravings and wear. Each part is drawn per
  material, not recoloured (the block-art rule). At runtime an artifact assembles its sprite from its seed. Nothing
  calls an image model in game, so it needs no key, works offline and is deterministic. Jev may polish a name or
  epithet on the same capped, cached judge budget as room naming, with the template name as fallback.
  Built (#1425, 2026-12-11): the ids and the list the library needs (`ArtLibrary`, `tools/artifacts/library.txt`,
  357 parts), the assembler (`ArtSprite`: stack bottom first, engravings and wear clipped to the ink beneath, no
  recolour for a missing part), per-form layouts and the fitter (`tools/artifacts/`). A found heirloom carries its
  card (`ArtifactCard`: trait and history as lore, art ids in custom data). Left: drawing the parts, by inpainting
  each part on a base per form, since a whole-object generator won't draw a part alone
  ([#3285](https://github.com/cybersicilian/exilecraft/issues/3285)); the item that renders the sprite
  ([#3286](https://github.com/cybersicilian/exilecraft/issues/3286)); the stats adapter
  ([#3287](https://github.com/cybersicilian/exilecraft/issues/3287)); the pack's material table
  ([#3288](https://github.com/cybersicilian/exilecraft/issues/3288)); Jev polish
  ([#3289](https://github.com/cybersicilian/exilecraft/issues/3289)).
- **What players do.** Hear of it, find it (in a ruin, a lair, a rival's hall), and **recover** it: return it to its
  house (standing, the Champion title), keep it, sell it (a house will pay or go to war to get it back), or display
  it (storied-item display cases; a town's community need). Its life goes on in the Chronicle with the players in it.
- **How many.** A few dozen survive history at world creation, spread by ring so later acts hold stronger ones.
  New ones are made at a few a year on the world turn.

## By act

| Act | What a player meets |
| --- | --- |
| 0 Landfall | Nothing above the town. Rumours start (R6, from Record sites) |
| 1 Tolling Ring | The first realm's banner on the nearest settlement; town trade along trails (R3) |
| 2 Shards and Steam | The realm's seat and ruler; tithes and tolls; first mandates; caravans to escort |
| 3 First Spark | Regional goods worth hauling by rail; first titles (Warden, Reeve); the Archive |
| 4-5 | Feuds become wars; sieges as invasions; take a side; the Drowned Muster and Hollowed under the same war table |
| 5-7 | Champion and Envoy titles; artifacts of fallen houses in deep ruins; a realm's demand for factory goods (Create parts, flasks) feeds player factories |
| 7+ | Kingdom-scale politics: crowns contested, peoples' wars, the Hollowed dominion pressing the inner rings; a player house may hold a duchy or a crown by then, if it chose to rule |

## Reuse

- `libs/exile-rules` `realm`: polity ledger, the world turn's rules (growth, relate, siege resolution,
  succession), and trade between linked markets. These are pure, typed and seeded, so they serve any world or
  colony sim (the extraction path the engineering rules ask for).
- Commons owns the realm ledger and town trade. Legends owns the world turn's story side (rulers, succession,
  rumours, Archive, Record). Exile Command owns levies. This follows the existing split: Commons is the economy,
  Legends tells it as story.

## What we still don't take

- Battles of hundreds of entities. A siege on-screen is an invasion-sized fight; anything bigger settles off-screen.
- Simulating every townsperson in every realm. Off-screen towns are aggregates on their ledgers (as now).
- Wrecking player builds. Broken, never gone.
- A diplomacy menu. Diplomacy happens with items and people: petitions, envoys, gifts, mandates.

## Phases

Riskiest first: the pure rules decide whether centuries of history come out interesting, so they are proven in
JUnit before anything touches the world.

1. **The rules core** (`libs/exile-rules` `realm`): holdings tree, opinion, succession, claims, revolt, alliance,
   siege resolution, the world turn, as snapshot-in, events-out records (R4). Done when a seeded 300-year run over a
   fixture map gives varied, readable histories (a test prints one) inside the budget, and the same seed gives the
   same events. [#1419](https://github.com/cybersicilian/exilecraft/issues/1419)
2. **Irregular regions and the holdings tree** in the world (R1): `Regions` variance, Holdings saved data, banners,
   boundary stones, atlas borders, the Ledger page. [#1420](https://github.com/cybersicilian/exilecraft/issues/1420)
   Built: irregular regions (8a8f658a), the Ledger's Realm page (#2318), the realms' arms on toll posts (#1914), and
   (2026-12-10, written, not compiled) the realms on the open atlas: Legends `realm/RealmMap` answers the atlas's ask
   with which realm holds each cell in view, and `realm/client/RealmMapLayer` washes each realm's land in its arms'
   colour, inks its border a chunk wide and marks its seat with a banner named for the realm and its house. The
   Census Board (2026-12-13, written, not compiled) stands the town's holdings up before its residents: its barony
   and holder, each title it is sworn to, and the baronies sworn to it (Legends `realm/RealmHoldings`). Left:
   banners on seat halls, boundary stones on the roads.
3. **Deep history at worldgen** (R7) and the peoples (R1 table). [#1421](https://github.com/cybersicilian/exilecraft/issues/1421) Built:
   the four peoples are data (`legends/realm/peoples/`), `/legends realm` shows who holds the land you stand on.
4. **Trade commodities and town trade** (R3), then laws and mandates (R2). [#1422](https://github.com/cybersicilian/exilecraft/issues/1422)
5. **The live world turn** (R4) and politics (R1b), Chronicle and rumours (R6). [#1423](https://github.com/cybersicilian/exilecraft/issues/1423) Built
   (2026-12-02, compiled, not yet seen in a world): Legends `realm/RealmSeasons` reports each season the calendar passes
   (`Prehistory.Ages.turnOn`: the history ends on the Wake's spring) and tells what comes back into the Chronicle at
   salience 30 and up, from the records it opened on (`Annals` resumes from any records). `RealmHamlets` raises each hamlet
   the turn founded as a Commons town of three settlers round a campfire once its chunk and the eight round it are loaded.
   `RealmRumours`: on *news*, a townsperson tells the nearest of the last two seasons' off-screen events within 3 km that
   the player hasn't heard, and it pins the place in the player's places (Ledger, maps, atlas). `/legends realm turn`
   forces a season. Heirloom titles are saved with the world (`RealmData` titles) so a resumed teller names them as
   the history did. The turn runs on the rules' own towns until Commons reports its own
   ([#1845](https://github.com/cybersicilian/exilecraft/issues/1845)). Left: see it in a world against
   `libs/exile-sim/module/local.sh` (a few `/legends realm turn`s, then talk *news* in a town).
6. **War** (R5) through the invasion framework, and titles (R8). [#1424](https://github.com/cybersicilian/exilecraft/issues/1424)
7. **Artifacts** (R9): the generator, stats by form, the PixelLab parts library and the assembler. [#1425](https://github.com/cybersicilian/exilecraft/issues/1425)
8. **Player cities** (R8), free or sworn, with their laws and offices. [#1426](https://github.com/cybersicilian/exilecraft/issues/1426)
9. **Crime and law** (R10): the law in Commons, once stealth's `Sight` and the first crime verb land. [#1427](https://github.com/cybersicilian/exilecraft/issues/1427)
   The crime verbs run beside it now: stealth [#1429](https://github.com/cybersicilian/exilecraft/issues/1429), pickpocketing [#1430](https://github.com/cybersicilian/exilecraft/issues/1430), lockpicking
   [#1431](https://github.com/cybersicilian/exilecraft/issues/1431).
10. **The Archive** (R6). [#1428](https://github.com/cybersicilian/exilecraft/issues/1428) Built
    (2026-12-13, not compiled): Commons' Archive room (a lectern among six shelves) in a town; the bare lectern opens
    five volumes (houses and figures, sites, realms, heirlooms, wars) as vanilla books whose names are
    cross-references, and a site, seat or war line is marked on the atlas from its page (Legends `realm/Archive`).
11. **The player house** (R8): rising to barony, duchy and crown; the council, the map table and court days. [#1441](https://github.com/cybersicilian/exilecraft/issues/1441)
12. **The simulation on SpacetimeDB** (R4, [spacetime.md](spacetime.md)), before 3 and 5, which build on it. [#1442](https://github.com/cybersicilian/exilecraft/issues/1442)

## Calls for Ian

All settled 2026-12-01. This table is the record of them.

| Call | Ian's answer |
| --- | --- |
| Shape | Kingdoms, duchies and baronies on world regions; regions irregular; politics, relationships and economics emergent |
| Players' role | **Either, by choice.** Adventurers among NPC houses, or a player house that rules a city and can climb to king by the same rules, managing its realm through a council, a map table and court days (R8) |
| Wars | **Off-screen, sieges on-screen** through the invasion framework |
| Who holds land | **All four**: Settler houses, the Hollowed dominion, friendly factions' regions, and Starwatch as a landless order |
| History | **A few centuries** run at worldgen by the world turn's own rules |
| Trade | Trade commodities (R3) |
| Artifacts | Randomly generated, **AI-drawn parts assembled** at runtime, with sensible stats and flavour (R9) |
| Player cities | Players found and rule cities, free or sworn (R8) |
| Where the sim runs | SpacetimeDB on Maincloud, divided with the sandbox engine, rules in Rust (2026-12-02; before it, in the game server with a separate simulation server if the budget needed it) (R4, [spacetime.md](spacetime.md)) |
| Crime | Crime systems; stealth, pickpocketing and lockpicking each in its own session against one shared contract (R10) |
