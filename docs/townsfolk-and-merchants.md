# Townsfolk and travelling merchants

How the people in towns and on the roads look, live and trade (2026-11-29). Code: Exile Commons `look/`, `town/`,
`world/`; Exile Legends `roads/`, `folk/`; art from `tools/skins/`.

## Looks

Every townsperson and traveller is drawn by Commons' `client/FolkRenderer` on a player model: a body (skin tone, eye
colour, sex), an outfit for their trade, hair in a tinted colour and their village's accent, plus anything carried on
the back. The layers come from data, `assets/<ns>/exile_looks/*.json` (merged across mods), and the choice comes from
the person's UUID, so the same person always looks the same and nothing is saved for it.

The layers are baked into one texture per look on the client (`client/LookBaker`), so each person is one draw. They
used to be cutout layers drawn over the body on the same geometry, which depended on draw order: ImmediatelyFast's
batching (in the pack) draws translucent types last, so the bare body was painted over the clothes and every
townsperson, summoned or not, showed naked (fixed 2026-12-01). A baked look is released a minute after its last
wearer was drawn.

- Half are women (`Looks.female(UUID)`): slim arms, their own faces, and a woman's given name. Names come from
  Exile Core's peoples, mostly Settler with some old-order families and mixed heritage (docs/naming.md, #1540).
- 6 skin tones × 3 eye colours × 2 sexes, 10 hairstyles (beards only on men), 8 hair colours by weight.
- Outfits for common folk (6), every trade (one each, two for the guard), and the three road roles. A trade with
  no outfit of its own wears common clothes, so a summoned townsperson (no trade) is dressed too.
- Specialists (mender, mechanist, peddler, wayfinder, archivist) keep finished skins from Frontier.

The art is generated, not hand-drawn: `python3 tools/skins/build.py` writes every texture and the two looks tables;
`--sheet <png>` draws a review sheet; `--check` confirms the files on disk are current. New outfits are functions
in `tools/skins/folk_designs.py` built from the garments in `garments.py`.

To draw a new entity this way, implement `Wearer` (look seed, outfit role, optional back item) on any `Mob` and
register `FolkRenderer` for its type.

## Villages are towns

Vanilla villagers never enter the world. `VillagerConversion` refuses each one and puts a Commons townsperson in its
place: in the town within range, or in a new town founded at the village's bell and named for where it stands (Exile
Wilderness's namer) or, without one, by `TownNames` (a Settler place name from Exile Core's name engine). The
villager's trade becomes a Commons profession (`data/exile_commons/exile/workplaces/defaults.json`, `villagers`
lists), so every vanilla trade has a job, a work site (its job block, through the POI index) and an outfit. A
village's own iron golem becomes its first guard; golems players build stay golems. Vanilla trading goes with them.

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

They are vanilla merchants, so right-clicking one opens Exile Core's shop window, and Fuzs' Trading Post lists every
shopkeeper and road peddler within 24 blocks in one window. Our own `exile_commons:trade_post`, the block that sells
piped-in goods to the town, is called the Export Post so the two aren't confused.

## Travelling merchants

Merchants are lasting people, not one-off peddlers (`roads/Merchant`, rules in `MerchantRules`, glue in
`MerchantCircuits`). A road network keeps one for every two links, up to twelve, each with a name, a look, a purse
and a memory of the last three towns.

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

## Not done

- Not yet seen in a client with the pack (#25): the day, sleeping, guards fighting, merchants at a square.
- Specialists have no personal names.
- Specialists' own verbs (#702, #724) and the core trades' product collisions (#701).
