# Townsfolk roster: the Terraria treatment

Who lives in a town, what brings each of them, and the one thing each does (Ian, 2026-11-29: "give townsfolk the
Terraria treatment", with "a central core of common townsfolk ... like Minecraft's base professions ... available
without any requirements"). Mechanics: `mods/exile-commons/docs/specialists.md`. Looks, days, shops and merchants:
[townsfolk-and-merchants.md](townsfolk-and-merchants.md).

## How a town fills (built)

Each dawn at most one person moves into a town with a free bedroom, in this order:

1. **A specialist** whose arrival condition holds (a boss fallen, someone in town holding the right thing). Fed
   town or not, as in Terraria. A freed captive is the exception: they lodge until you place them (below).
2. **A founder of a core trade** whose work site stands in town and whom nobody there works yet. Nothing else is
   asked: build a lectern into a house with a spare bed and a scribe arrives. A founder keeps the trade for good.
3. **Anyone else**, only to a fed (two days of food a head) and content (mood 40+) town. They pick their job by pay.

The Census Board is the housing query: every specialist and core trade not in town, with a tick or a cross for each
thing they wait for. Likes and dislikes of neighbours and land move each kind's mood, and mood moves their prices.
Specialists keep their own shop: town goods from its stock plus their own **wares**, restocked at dawn and opened by
boss flags, so a shop grows down the ladder as Terraria's do.

## The core: Minecraft's base professions

No requirement but a bedroom and the work site. Every one sells its product and buys its inputs at the town market.

| Trade | Work site | Sells | Likes | Dislikes |
| --- | --- | --- | --- | --- |
| Farmer | Composter | grain | plains, cook | desert |
| Shepherd | Loom | wool | hills, tailor | butcher |
| Fisher | Barrel | fish | ocean or river, cook | desert |
| Butcher | Smoker | meat | cook, farmer | shepherd |
| Mason | Stonecutter | stone | mountains, toolsmith | swamp |
| Toolsmith | Smithing Table | tools (and Tinkers tool heads, handles, bindings) | mason, armorer | scribe |
| Armorer | Exile Core Blast Furnace | armour plates and maille | weaponsmith, toolsmith | cleric |
| Weaponsmith | Grindstone | blades and hilts | armorer, fletcher | scribe |
| Tailor | Exile Core Cauldron | cloth | shepherd | butcher |
| Fletcher | Fletching Table | arrow and bow parts | forest, weaponsmith | desert |
| Scribe | Lectern | paper | cartographer, cleric | toolsmith, weaponsmith |
| Cartographer | Cartography Table | deeds | scribe, beach | underground |
| Cleric | Exile Core Alchemy Bench | flasks | scribe, snowy land | weaponsmith |

The vanilla blast furnace, cauldron and brewing stand are cut, so the armorer, tailor and cleric work at the Exile
Core blocks that replaced them (Commons registers them as work sites). Commons' own trades (miner, smith,
cook, mechanic, builder) aren't core: they come as ordinary hands and take the job when it pays.

No two trades sell the same commodity (README rules 1 and 2, #701): Tinkers parts are split by kind into `tools`,
`armor_parts`, `blade_parts` and `arrow_parts`, and Commons' old herder is folded into the butcher (a saved herder
loads as a butcher).

## Trades that fill the market (2026-12-01)

Seven commodities (nine with fuel and books, #1526) had no trade to make them (only the Peddler brought them in), so a town could never grow its own.
Each has its own trade now: one product nobody else sells, a work site the pack already keeps, a skill, an outfit
and likes. Like Commons' own trades they are not core: ordinary hands take them when they pay best and the room is
free.

| Trade | Sells | Uses | Room | Work site | Skill | Likes | Dislikes |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Woodcutter | timber | tools | workshop | any crafting stump | Logging | forest, builder | desert |
| Gardener | produce | (none) | farmhouse | composter (with the farmer) | Gardening | cook, Herbalist | snowy land |
| Hunter | hides | arrow parts | farmhouse | fletching table (with the fletcher) | Hunting | forest, fletcher | shepherd |
| Salter | salt | fuel | kitchen | salt pan | Preserving | beach, fisher | swamp |
| Dyer | dyes | produce | workshop | cauldron (with the tailor) | Dyeing | tailor, gardener | butcher |
| Glassblower | glass | stone, fuel | workshop | Chipped glassblower | Pottery | cleric, desert | mason |
| Brewer | drink | grain, produce | tavern | keg or Vinery fermentation barrel | Fermentation | cook, farmer | cleric |
| Collier | fuel | timber | workshop | a kiln's hatch | Firemaking | forest, smith | swamp |
| Bookbinder | books | paper, hides | study | lectern (with the scribe) | Reading | scribe, hunter | collier |

Drink is a new commodity (village tier, 8 a unit, 0.1 a head a day): Brewin' and Chewin's fermented drinks and
Vinery's wines and ciders, beer first, so the brewer sells beer. The tavern room had no trade until now. Vinery's
winemaker villagers become brewers (they were cooks), Kaleidoscope Cookery's chefs become cooks (its stove is a cook's
work site), and Friends and Foes' beekeepers become gardeners. Gems still come only from the Peddler, waiting on the
gemstone work's Gemcutter (#1512).

The collier and the bookbinder (#1526) close fuel and books. Exile Core's charcoal pit burns down once, so it is no
lasting work site; the collier chars timber at a kiln's hatch instead, a charcoal kiln being the real thing. The
bookbinder sews the scribe's paper into hide covers at the lectern, as the study's second trade: books are placeable
now (DESIGN-CALLS § No spawn guides), and the study is the room the library work settled on. Both sell their
commodity's tag (coal and charcoal; the plain book).

## Specialists

Named townsfolk with an arrival condition, one verb no core trade has, and wares that open by act. Built ones are
data in `mods/exile-frontier/src/main/resources/data/exile_frontier/exile/townsfolk/`.

| Specialist | Terraria cousin | Arrives when | Act | Their one verb | State |
| --- | --- | --- | --- | --- | --- |
| Wayfinder | Guide | always, first | 0 | Names your next step (Exile Core's hints) | in (`exile_commons:guide`) |
| Peddler | Merchant | someone in town holds a coin | 0 | Sells the staples nobody in town makes, and Vinery wine (red, noir, clark after the Tolling Ring; cristel after the Foundry Keeper, #619) | in; goods now sold |
| Realtor | (none) | someone in town holds a painting | 0 | Comes home with you and assesses how each room looks ([houses.md](houses.md)) | in (`exile_commons:appraise`) |
| Mender | Nurse | someone in town holds a flask | 0-1 | Heals your wounds for coin (First Aid) | in (`exile_commons:mend`) |
| Archivist | Clothier | freed when the Foundry Keeper falls | 4 | Fills a bestiary page from a creature's drop | in (`exile_commons:study`) |
| Mechanist | Mechanic | freed in the Sunken Foundry | 4 | Sells the wiring kit (the four wire colours) | in (red, blue; green, yellow after the Keeper) |
| Builder | (none) | someone in town holds a camera | 1 | Builds commissions from a photograph | in |
| Gunsmith | Arms Dealer | someone in town holds a gun | 3 | Sells ammunition: nails, then steel nails and gatling rounds (Keeper), rockets (Slag Regent) | in |
| Sapper | Demolitionist | someone holds gunpowder or TNT, and the Peddler lives there | 1 | Sells TNT, clay grenades and powder bombs, then dynamite (Keeper) | in |
| Herbalist | Dryad | the Tolling Ring falls | 1 | Sells seeds and saplings; reads the town's pollution | in (`exile_commons:read_air`; seeds that grow wild here aren't sold) |
| Angler | Angler | someone in town holds a fish | 0 | Sells Tide hooks by act; asks for one fish a day | in (`exile_commons:fish_request`) |
| Arcanist | Wizard | the Splinter Matriarch has fallen (`boss/splinter_matriarch`) | 2 | Sells Iron's inks, rarer down the ladder (legendary after the Wither) | in |
| Zoologist | Zoologist | the town has a museum room and someone in town holds a jar or cage | 2 | Sells jars and cages for terrariums; buys critters | in (`exile_commons:buy_critters`), arrives on the museum |
| Hexer | Witch Doctor | any Goety boss falls (`killed/goety`) | 5 | Sells the dark wand, focus bag and first foci | in |
| Delver | (none) | found bound in the first Ancient City entered; freed once the Warden falls (`rescued/delver`, #1074) | 6 | Charts the next uncharted Ancient City for coin, once a day; sells sculk sensors, recovery compasses and echo shards | in, unbooted (`exile_frontier:chart`) |

Ian kept all seven proposed specialists (2026-11-29). Arrival order (`order`): Wayfinder 0, Angler 5, Peddler 10,
Realtor 12, Sapper 15, Mender 20, Herbalist 25, Archivist 30, Arcanist 35, Mechanist 40, Zoologist 45, Builder 50, Gunsmith 60,
Delver 65, Hexer 70. Commons now keeps its own boss flags: any `#c:bosses` creature a player kills sets `killed/<mod>` and
`killed/<mod>:<creature>` (Goety's bosses were added to the tag), so a specialist or ware can wait on any mod's boss.

## Rescued residents lodge until placed (2026-12-06, #2483)

Ian: rescued people "take residence in a residential wing off of the crypod hall until you give them a place to
live", and once unlocked their professions "seldom show up in other settlements as well". A rescued resident is
one whose file is `bound` (Archivist, Mechanist, Delver). Freed, they go to the **lodge**, a side barrow east of
the Wake Hall with five bunks (only new worlds have it; older ones keep lodgers at the world spawn). Talk to a
lodger and a board stands up beside them with every town: those with a free bedroom are lit and come first,
nearest first; a dark one says what it lacks. Pick one and they move in, taking the bedroom. They never arrive by
the daily step. From the rescue on, any other town gets one of their trade on about one ready day in 30.

## Defaults applied (DESIGN-CALLS)

- Specialists and founders need only a bedroom, not a fed town: Terraria's rule. A town that can't feed them still
  loses mood, and an unhappy specialist charges more.
- Founders never migrate, take the watch or change jobs; ordinary hands still do.
- Likes are per kind (4 mood a liked neighbour kind, two counted; 6 for liked land), kept small so Exile Legends'
  personal traits and the five needs still lead.
- Wares restock four sales a day per town by default; their coins go to the town's treasury, so no coin is made.
- Market-filling trades (2026-12-01) share work sites where the craft fits (gardener at the composter, hunter at the
  fletching table, dyer at the cauldron) rather than adding blocks; outputs sit with existing trades of like value
  (woodcutter like the mason, gardener a little under the farmer), not tuned.
