# Townsfolk and travelling merchants

How the people in towns and on the roads look, live and trade (2026-11-29). Code: Exile Commons `look/`, `town/`,
`world/`; Exile Legends `roads/`, `folk/`; art from `tools/skins/`.

## Looks

Ian, 2 Dec 2026: "use this character customizer engine for townsfolk, etc. too (and NPCs, etc. wherever possible)".
Townsfolk, travellers, specialists and shades are built from the same look kit as a player's character
(docs/characters.md): its bodies, skin tones, eyes, hair, beards, markings, scars and make-up, its clothes and its boxes.
Commons' `client/FolkRenderer` draws any of them. Everything comes from the person's UUID, so the same person always
looks the same and nothing is saved for it.

- **Cast, not rolled.** `assets/<ns>/exile_looks/*.json` (merged across mods) says how often each tone, eye, hairstyle,
  hair colour, beard, scar and tattoo is met (`casting`, read into the pure `Casting`, `libs/exile-rules/.../look/`):
  34 hairstyles in natural colours, a mohawk rare, beards on men, make-up on some women. `grown` lists what
  children don't have. A slot or part the table leaves out is never met; a slot it doesn't mention is filled as a
  player's random look fills it.
- Half are women (`Looks.female(UUID)`): slim arms, their own faces, and a woman's given name. Names come from
  Exile Core's peoples, mostly Settler with some old-order families and mixed heritage (docs/naming.md, #1540).
- **Dressed by role** (`roles`): an outfit, which is a part of the kit's `outfit` slot, and things worn over it
  (`wears`): the players' own clothes in a set colour, or a trade's headgear that is no item (a toque, a lamp helmet, a
  kettle hat, goggles, a pith helmet; `exile_shapes/gear.json`). Each is boxes and a thick overlay. Common folk draw
  from caps, kerchiefs, shawls, scarves, waistcoats and the like, half going without; every trade has its own outfit
  (two for the guard) and most a hat. A trade with no outfit wears common clothes, so a summoned townsperson is
  dressed too.
- **Village accent** (`accents`, #453): a desert headscarf, a fur mantle in snow and taiga, a straw hat in savanna and
  jungle, worn where the trade leaves that place bare.
- **Of many species** (3 Dec 2026, docs/characters.md § Home settlements): each town keeps a mix of species led by its
  builders' people, and each townsperson takes the kind their town is furthest short of (`world/TownFolk`), drawn in
  that species' tones, ears, horns and tails. Specialists keep their own looks.
- **Specialists** (`people`, by resident id): each of Frontier's 13 has a look and clothes of their own, in
  `exile_frontier/exile_looks/residents.json`. `slim` on their townsfolk file says which body.
- **Shades** are the person they were, pale and see-through: the record of the dead keeps their trade and specialist.
- Outfits only townsfolk wear (the guards', the specialists') carry `"species": ["townsfolk"]`, so the creation
  sheet doesn't offer them to players.

Each look is baked into one texture (`look/client/LookBaker`), so a person is one draw for the body, then one for each
thing that stands off it. Within 16 blocks their overlays (aprons, coats, fringes) are drawn thick; further off they are
the model's own flat ones. What a person wears is worked out once and kept until their trade or town changes. (Looks were
once cutout layers over the body, and ImmediatelyFast drew the bare body over the clothes: fixed 2026-12-01.)

The art is generated: `python3 tools/skins/build.py` writes every texture and table; `--sheet <png>` draws a review
sheet as the game draws them; `--check` confirms the files on disk are current. The tables are `tools/skins/folk.py`,
outfits `folk_designs.py`, headgear `folk_gear.py`.

To draw a new person this way, implement `Wearer` (look seed, outfit role, and if they need it a species, a person id, a
body, a back item) on any `Mob` and register `FolkRenderer::of` for its type. A `species` other than human is cast in that
species' tones, ears, horns and tails.

Zombie villagers are zombie townsfolk (#1815): `ZombieFolkRenderer` draws `minecraft:zombie_villager` as the townsperson it
was, in its trade's clothes and village's accent, with the skin and arms of the dead. It keeps its id, and a cure gives
a townsperson.

A townsperson any zombie kills rises as one (Ian, 2 Dec 2026: "Yes, they rise"; `world/Risen`), with their own face and
clothes, on any difficulty. Specialists don't: they return to their town by themselves. The town mourns at the death, but
the coffin drops where the zombie falls, and until then no shade walks; the days of grace count from the fall. Cured, they
go back on their town's ledger with their trade and name, though Legends draws their ties and memories anew.

Zombies, husks, drowned and zombie townsfolk hunt townsfolk (Ian, 2 Dec 2026: "Yes, they hunt"), as vanilla's hunt
villagers: `#exile_commons:hunts_townsfolk`, which a mod's own zombies join by tag. Townsfolk run, the watch fights.

## Villages are towns

Vanilla villagers never enter the world. `VillagerConversion` refuses each one and puts a Commons townsperson in its
place: in the town within range, or in a new town founded at the village's bell and named for where it stands (Exile
Wilderness's namer) or, without one, by `TownNames` (a Settler place name from Exile Core's name engine). The
villager's trade becomes a Commons profession (`data/exile_commons/exile/workplaces/defaults.json`, `villagers`
lists), so every vanilla trade has a job, a work site (its job block, through the POI index) and an outfit. A
village's own iron golem becomes its first guard; golems players build stay golems. Vanilla trading goes with them.

**A faction capital is one town** (2026-12-05, #1686). The Settler and Starwatch capitals spawn villagers through
their buildings, which become townsfolk like any village's; a town founded inside a structure tagged
`#exile_commons:one_town` stands at the structure's middle (`VillagerConversion.oneTown`), so every villager inside the
wall joins that one town, however the city's chunks load. The Hollowed citadel is left out: its people are hostile.

## Who moves in

Terraria style (Ian, 2026-11-29): each dawn a town with a free bedroom takes one newcomer. A specialist whose condition
holds comes first, then a founder of a core trade (Minecraft's base professions) whose work site stands in town, with
nothing else asked; anyone else comes only to a fed, content town. Kinds like or dislike neighbours and land, which
moves mood and so prices, and specialists keep shops that grow down the boss ladder. The roster, with each one's
verb and arrival, is [townsfolk-roster.md](townsfolk-roster.md).

## A townsperson's day

`DayPlan` sets the phases (wake, work, market, evening, sleep), each person a little early or late. `FolkDay` moves
each person's leash, not their path: to their work site by day, the square at market, home in the evening, a bed
(taken through the POI index) at night, where they lie down. Higher-priority orders (Exile Command) still win.

## The watch

Guarding is a duty, not a trade: a town wants one guard per eight people from four up, plus two for each guardhouse.
`Settlement.keepWatch` drafts the jobless first, then the least practised, and stands extras down. Guards carry a
sword, patrol the town (wider at night), and fight monsters that come near home; other folk run from them.

## Shopkeepers

A working townsperson keeps shop for their trade (Ian, 2026-11-29; `world/TownShop`, numbers in `economy/ShopLots`).
They sell their trade's product out of the town's stock and buy the inputs it uses with the town's treasury, at the
town market's price in coins. A herder, for example, sells meat and buys grain. Trades come in lots worth about 32
copper (about ten silver for goods over a silver each), up to 16 lots a visit at the price the visit opened with, and
every lot moves the market by exactly what changed hands. Goods above the town's tier aren't offered, a commodity is
sold as the first item of its tag (any other item of it sells at the shop counter), and anyone the person refuses
service (hostile, or a service gate unmet) sees every offer sold out. Guards and the jobless keep no shop.

They are vanilla merchants, so right-clicking one opens Exile Core's shop window, and Fuzs' Trading Post, which works only
in a Market Hall, lists the shopkeepers and road peddlers standing inside it in one window. Our own `exile_commons:trade_post`, the block that sells
piped-in goods to the town, is called the Export Post so the two aren't confused.

**The market hour is spent in the Market Hall** (#677, #1005, #1006). A town remembers its hall when a Trading Post
is placed or opened in one (`world/MarketHalls`, `SettlementData.Town.marketHall`) and forgets it on the daily step
once the room is no hall, so nothing scans for it. In the market phase (`DayPlan.Phase.MARKET`) `FolkDay` leashes a
shopkeeper within two blocks of the post and walks them in; after it they go back to work. A town with no hall
changes nothing. Tested in `MarketHourGameTest` (Commons: the leash) and `TradingPostGameTest` (Compat: the walk in
and the post listing them).

## Every trader's own shop

Ian, 2026-12-17: "anyone who is selling things should have a shop block (these can get more ornate and sophisticated with
more wealth; bigger shop blocks have more goods and are attached to a more profitable trader - from trading in the basement
of their house to having a dedicated market building". Type-checked, not built or seen in play.

| Shop | Blocks | Trays | Extra kinds of goods | Opens at (turnover) | Where |
|---|---|---|---|---|---|
| Cellar Counter | 1 | 3 | 0 | from the start | the lowest room of the trader's own house, found by walking down from their bed |
| Market Stall | 1 | 6 | 1 | 50 | by the market building, else round the square |
| Shop Counter | 2 side by side | 12 | 4 | 300 | the same |
| Emporium Counter | 3 side by side | 18 | 8 | 1,000 | only in a Market Hall or a market building the town has raised |

- **Turnover** (`Townsperson.turnover`, rules in `economy/ShopRank`, `ShopRankTest`) is what a trader's day of work is
  worth plus what they sell to players, in copper at a price level of 1, keeping nine tenths a day: about the last ten
  days' trade. Keepers of the town's named shops and specialists get 20 a day on top. A shop steps down only once
  turnover falls under 60% of what opened it.
- **Placing** (`world/ShopFronts`, once a minute in a loaded town, two searches a pass, best earners first): only where a
  person can walk all round it, never on a building's lot, a field, a pit or a road. No room for the size earned keeps
  the shop they have. Builders keep off shops too (`Sites`, `CommonsTowns.shops`).
- **Keeping:** it belongs to one trader. At the market hour they stand behind it; away from it the blind is down. A shop
  the town put up drops nothing when broken and is put up again; one whose trader has gone is taken down.
- **Goods** run on from block to block. A tray of the town's goods trades by hand as the stall always did; a tray with a
  specialist's own ware on it opens their shop window.
- Players can craft all four; blocks of one size side by side, facing one way, act as one shop.

## Travelling merchants

Merchants are lasting people, not one-off peddlers (`roads/Merchant`, rules in `MerchantRules`, glue in
`MerchantCircuits`). A road network keeps one for every two links, up to 64 on a server (twelve until 2026-12-05,
too few once every realm's towns were joined by realm roads), each with a name, a look, a purse and a memory of the
last three towns. Merchants don't count against the 48 refugees and pilgrims the roads carry at once.

1. At a town's square for half a day, they buy what players bring that the town is short of (at 80% of its price)
   and sell what is left in the pack.
2. Leaving, they sell to the town what players sold them, then buy a load at the town's prices and walk to the linked
   town where that load makes the most per day of walking, favouring towns they have not seen lately. With nothing
   worth carrying they still move on, to the town they saw longest ago.
3. Arriving, they sell what the town takes into their purse and stand at its square.

A player who walks with them is remembered: escorts and trades build goodwill, which takes up to 15% off their prices.
A merchant who is killed is gone for good; the Chronicle names them and their killer, both towns hold it against
the killer, and a new merchant starts somewhere on the network. They replace vanilla's wandering trader and its
llamas (`MerchantCircuits.replaceWanderingTraders`).

On the road and at the square a merchant is a `Traveler` leg (a stay is a leg that starts and ends at the square),
so the existing walker machinery shows them when a player is near, and nothing ticks for them otherwise.

## Word gets around

Built 2026-12-02 (compiled and unit-tested, not booted). What a character does to a townsperson, or to their whole town,
is known, said and passed on, the way Skyrim's folk mention your deeds and Dwarf Fortress's pass on news. Plan for the
rest of the townsfolk work: [plans/npc-deepening.md](plans/npc-deepening.md).

- **Every deed is witnessed.** `Townsperson.feel` (a gift, a courting walk, a work order done, a town defended or fed,
  a job left undone, a theft, a parting, a killing on the road) tells Commons' `Relationship.witness`. Legends keeps
  each deed that moved regard by 3 or more as a word on the one who felt it: who did it (the character, never the
  account), what, to whom, in which town, on which day. A sale is not news.
- **Kin and friends hear it the next day**, wherever they live: a couple, parents, children, brothers and sisters
  (the family tree), friends, mentors and apprentices. They tell theirs the day after, and it goes no further. Rivals
  tell each other nothing. A deed is passed on for a week and known for four weeks; each person holds 16.
- **Hearing moves regard.** Kin carry half of what the deed did to the one it was done to, friends a third, word of
  word half again. Hearsay alone never takes regard more than 25 from the first impression, and never pulls back
  what deeds earned. A whole town's deed is not told to those who were there.
- **They say it to you.** Talking to someone (a plain use, or Chat) brings the word they hold about your character
  that they haven't said yet, the weightiest first, once each: first-hand ("You stood by us when it counted.") or
  heard ("Word is you were good to Mara Reed."). Then what is on their mind, as before.

Code: `libs/exile-rules` `folk/Grapevine` and `Word` (`GrapevineTest`); Legends `folk/WordHooks` (`WordHooksTest`),
words saved on each folk record; lines `exile_legends.word.<deed>.done|heard`.

Not yet: crimes the law lane records (`law/Witnesses`, `pickpocket/PickpocketGrudge`) set regard directly, so they
don't become word until those call `Relationship.witness.felt(person, character, Relationship.Event.THEFT)` after
their own change.

- **Word travels by road** (#1901, not compiled or booted). A merchant setting out takes the town's fresh words with
  them (each deed once, the weightiest 8, none already word of word) and tells them at the next town's square: each
  person there who doesn't know a deed hears it as a friend's word, a third of what it did, and can pass it one step
  further in their own town. `Grapevine.carried` and `handOver` (`GrapevineTest`); Legends `WordHooks.gather` and
  `handOver`, called from `MerchantCircuits.legEnded`; the words ride on the `Merchant` record. Not yet: pilgrims and
  refugees carry nothing, and the Gossip skill's Introductions (sending word ahead for a character) is #1904's.

## Weddings and funerals

Built 2026-12-09 (#1902, not compiled or booted). A townsfolk couple whose couple tie is 30 days old weds on the
town's day: married in the family tree, remembered by both, in the Chronicle, and the whole town (but the watch and
those keeping a post) gathers at its square at the next market hour, the couple side by side at its middle. A burial
draws the dead's mourners (those who grieve them, and their kin who live in the town) to the grave for an hour. A
character who stands with a gathering (within 8 blocks of its spot) is seen by those who came near them: each
remembers it (`attended`, +3) and warms to them as for a courting walk, once a gathering. Code: Commons
`world/Gatherings` (`FolkDay` leashes those who come; `GatheringsGameTest`); Legends `FamilyRules.weddings` and
`mourners` (`FamilyRulesTest`), `folk/Occasions` (`OccasionsGameTest`). Gatherings live in memory only.

## Roads between towns

Towns are joined by Commons' links (`town/Transport`, `world/TownLinks`, docs/realms.md § realm roads): every town of a
region feeds its local capital or largest town, and those chiefs join the road to their realm’s seat at any distance.
Mapped regions without a liege also have local roads. Between realms the usual reach limits apply. Via Romana roads
(`world/RoadWorks`) are
paved in loaded chunks along a route that follows the terrain, then charted with a signpost at each town for fast
travel. Merchants, refugees and pilgrims walk the route.

- **Road quality** ([#3806](https://github.com/cybersicilian/exilecraft/issues/3806)). A cart track has gravel
  between packed-earth verges. Better roads have cobblestones or cut flagstones. Town treasuries and surplus goods
  fund better surfaces, especially on the way to a capital. Steep ground, snowy passes, recent named highway
  robberies and danger at either end reduce the standard. Guards help. The builders keep the same material
  from the first stretch to the last, even after a reload. Old paving and player-charted roads stay in place.
- **Road gangs** (Ian's card, 2026-12-05: "Gang scales with size"). A town lays its road with its builders, or with
  one hand per 8 townsfolk when that is more (`TownLinks.builders`), so a fresh village with no builder still paves its
  roads. Stone comes from its market (masons, a core trade, make it).
- **The settlements' tree** (#2699, docs/worldgen.md § Paths). Towns founded from generated settlements and in no
  realm join by a tree as realm roads do, whatever the distance: each hamlet and steading feeds toward the hub nearest
  it, each hub toward the next hub in to the Foundry (`TownLinks.hubs`, Exile Command `compat/SettlementHubs`). A
  village can pave a feeder to a hamlet. Two hamlets share a worn footpath until one grows.
- **Charted end by end** (2026-12-05). Each end's signpost goes up when that town is loaded, and each point's height is
  kept from paving, so a finished road is charted without both towns being loaded at once (they never were: they are a
  road's length apart). Charting draws the road on Via Romana's map; it no longer warps anyone.

## Coaches

Ian, 2026-12-05: "roads for Via Romana shouldn't allow fast travel with the sign; it should allow the skyrim-esque cart
mechanic". Via Romana's sign warp is off (exile_compat `viaromana.SignWarpOffMixin`, and the server drops any warp
request, `ServerWarpOffMixin`). Instead each town road's signpost is a **coach stop** (`world/Coaches`,
`client/CoachBoard`):

1. Use the signpost: a board stands up beside it with a card for every town the built roads reach from here, nearest
   first, each with its fare (one copper per 16 blocks of road, at least 8). Those the purse can pay are lit; the board
   is searchable like every board.
2. Pick one: the fare is paid from the purse into the town's treasury, the view goes dark to the sound of hooves, and
   two seconds later you step down at the other town's end of its road.

The world's time runs on (it is played multiplayer), so a ride costs coin, not hours. Coaches run on roads and town
railways (`Kind.ROAD`, `TRAIN`), never on trails or sea lanes. A road a player charted between two towns carries
coaches too: our signpost goes up at each town end of it the next time that end is loaded.

**The carter and the cart** (#2330, `world/CoachYard`). Beside each stop's signpost stands a carter, a townsperson in
a herder's kerchief of the town's own kind (the one character engine, `Wearer` + `FolkRenderer`; he is on no town's
ledger), and AstikorCarts' supply cart hitched to a horse, out from town where the ground allows. Using the carter
stands the same board up as the signpost. They are the town's service, like its watch: they take no harm, and nobody
uses, leads, rides, loots or breaks them (every use and blow on them is cancelled; the horse stands with no AI). Each
carries its stop's signpost in its persistent data (`exile_commons:coach_stop`, `exile_commons:coach_role`), so a
reload finds its own and a stop never gets two; one whose stop is gone is dropped as it loads. Every ten seconds up to
eight stops with their entities loaded are seen to: a missing carter or rig stands up out of any player's sight (16
blocks), extras go, a carter who wandered is walked back, and a rig broken up or drawn off is stood again. With no
vehicle mod loaded only the carter stands.

- **Shut roads and tolls** (#2330, 2026-12-05). The board goes by the realms' law on the roads, the same
  `TownTrade.law()` goods and merchants obey (`economy/trade/CoachFares`, pure rules): a road shut by war or an embargo
  drops out, and the coach goes the long way round if another road is open. Each tolled crossing on the way adds its
  toll to the fare, reckoned on the fare at the realm's share (rounded up), and goes where the goods' toll goes (the
  town entered); the board shows the one price. Tolls don't steer the coach: it takes the shortest open road.
- **Player-charted roads are stops too** (#2330). A road a player charts between two towns now gets our signpost at
  each town end the next time that end is loaded (`RoadWorks.signposts`, the same end-by-end placing), so it is a
  coach stop. Coaches run on any charted road on the ground (`CoachFares.runs`), whatever kind the link is reckoned
  as, so a charted road keeps its coaches if the towns later run boats along it.

## Caravans

The economy's database sends caravans along the town roads every dawn (docs/economy.md § What runs where): rows in
`econ_caravan`, a good, its units, the towns it goes between, when it left and when it arrives (#2212). Each round of
the economy link (half a minute) Commons reads the ones on the move into `world/Caravans`, their times put on the
game's clock (a world that ran on while the game was off is ahead of it). Legends' `roads/CaravanRoads` puts one on
the road when its place on the town road, by its progress, is near a player (at most 8 at once): a carter from its
town, drawing an AstikorCarts supply cart (a hand cart if a person may not draw that one; none without the mod), walked
by the same machinery as peddlers and merchants.

- **Trade.** A carter sells off the cart like a peddler, at its home town's price. Each piece sold is lost to the
  town it was bound for, which paid for it when it left, so that town takes the price.
- **Escort.** Walk with it a minute and both towns remember it when it comes in, as for a peddler. The database
  delivers the cargo, not the game.
- **Rob or kill.** The load spills on the road and both towns remember the thief.
- **Losses go back.** Each loss (a sale, a robbery) is sent with the next round to the module's `econ_lose(name,
  caravan, cargo)`, which takes it off the load (`econ::life::lose`, never below nothing); the caravan arrives with
  what is left. Carters are never saved: the rows bring them back.

## Not done

- Not yet seen in a client with the pack (#25, #1464): the day, sleeping, guards fighting, merchants at a square, roads
  paved and charted between towns.
- Commons' own town-to-town haul (`economy/trade/TownTrade`, while the economy link is down) has no caravans on the
  road; the economy database's do (§ Caravans).
- Coaches not yet ridden in a client: the board, the carter and cart, the dark, the far end (#2330).
- Specialists have no personal names.
- Specialists' own verbs (#702, #724) and the core trades' product collisions (#701).
