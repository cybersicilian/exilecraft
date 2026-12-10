# Cavern towns

Ian, 2026-12-07: "let's also maybe have underground / cavern cities too?" Then, by card, the four calls below.

Status: designed 2026-12-07. Built, uncompiled (2026-12-07): the `cavern` site kind on the settlement builder with its chamber and mouth (`role/growth/CavernPiece`, docs/worldgen.md § Settlements on the town layouts). Built, uncompiled (2026-12-08, #2661): the site scoring, the column refusal and the paths ending at the mouth (`role/growth/CavernSite`, § The site below). Built, uncompiled (2026-12-08, #2662): the Undergarden's towns, the hub's hall, the deep peoples by site and the lamp-day's lamps (§ Undergarden towns as built below). Built, uncompiled (2026-12-08, [#2758](https://github.com/cybersicilian/exilecraft/issues/2758)): the town clock and the lamplighter (§ Living below). Built, uncompiled (2026-12-08, [#2757](https://github.com/cybersicilian/exilecraft/issues/2757)): the hub's chain lift to the seam (§ The hub's lift as built below). Built, uncompiled (2026-12-08, [#2759](https://github.com/cybersicilian/exilecraft/issues/2759)): the cavern kit (§ The kit as built). Left: the Artificer delve-ruins ([#43](https://github.com/cybersicilian/exilecraft/issues/43)); the map and Ledger marks at the mouth are built, uncompiled (2026-12-08, [#2753](https://github.com/cybersicilian/exilecraft/issues/2753), § Ties). Issues: [#2661](https://github.com/cybersicilian/exilecraft/issues/2661) (the cavern site kind and the
overworld holdouts), [#2662](https://github.com/cybersicilian/exilecraft/issues/2662) (the Undergarden's towns),
[#2663](https://github.com/cybersicilian/exilecraft/issues/2663) (the delve trade and the route-sellers).

## Ian's calls (2026-12-07, by card)

| Question | Call |
|---|---|
| Where | **Both layers.** Small holdouts in the overworld's deep caves, and proper towns and hubs in the Undergarden, so the mantle has people too |
| Who | **The deep peoples, by site.** Each town draws from the species that fit the deep, mixed by place; names from Peoples as every town's are |
| What for | **Delve.** They are the base camps for going down: an inverted market, the routes down for sale, and the rest stop on the way |
| How big | **The same three sizes.** Steadings, hamlets and hubs from the one settlement builder; the Mines of Thanok stays the one great city below |

## What it is

A cavern town is a settlement whose site is a hollow underground instead of a spot on the surface. It is not a new
system. It is a **site kind** (`surface` or `cavern`) on the one settlement builder ([#131](https://github.com/cybersicilian/exilecraft/issues/131),
`docs/worldgen.md` § Settlement pattern), whatever runtime that builder ends up on (the Millenaire adaptation,
[#2508](https://github.com/cybersicilian/exilecraft/issues/2508)). Everything a surface town has, a cavern town has
the same way: the Town Ledger, townsfolk, needs and mood, the stockpile, prices from stock, migration, ties, raids,
realm holdings. Only the site, the kit, the people and the market's lean differ.

**Its verb: *delve*.** A surface town is where you settle; a cavern town is where you stop on the way down. Nothing
on the surface does that job: Thanok is a forge you pay for, the burrows are doors, and the arrival hollows of
`docs/globe.md` are a lantern in a 3x3 hole.

## The site

The builder already scores a surface spot for water, a crossing and shelter (steadings need one, hamlets two, hubs
all three). A cavern site scores the same three, read underground:

| Need | On the surface | Underground |
|---|---|---|
| Water | River, lake, an old well | An underground lake, an aquifer, a dripping pool |
| Crossing | A ford or narrows | Where three or more cave passages meet, or a chasm narrow enough to span |
| Shelter | A ruin to build into | An Artificer delve-ruin (cut halls, a collapsed lift); a hub always sits on one |

- **The hollow.** A steading moves into a natural cave as it is. A hamlet widens one to a chamber about 40 blocks
  across. A hub carves a cavern about 120 across and 40 high with a density function in the manner of Thanok's
  (`exile_wilderness:hollow`, at a tenth of its size), so it reads as a cave that was always there, opened up.
- **Ground.** A town's ground is a 96-block column at any height (`TownGround`), so a cavern town's site is refused
  inside another town's column, and the surface above a cavern town is its own ground. That keeps the two from
  claiming one place, with no new rule.
- **As built (2026-12-08, `CavernSite`).** Five spots are tried round the placement point (its middle and 32 blocks
  each way), each on a real cave floor (two open blocks over rock, from the generator's noise: caves and aquifers, not
  carvers), and the best is taken. *Water*: any water from 6 under to 10 over the floor at the spot, 6 blocks out each
  way or on the ring. *Crossing*: a ring of 16 spokes 12 blocks out; three or more separate runs of walkable floor are
  passages meeting, and a spoke that falls 8 or more with floor again 12 beyond it is a chasm to span. *Shelter*: a
  mineshaft, ancient city, trial chamber or cave ruin placed within 4 chunks (the structure's `cavern.shelter_from`;
  the Artificer delve-ruins join it when they exist). A steading needs one, a hamlet two, a hub all three with shelter
  among them. A start within 6 chunks of another settlement set's placement (`cavern.clear_of`: surface steadings,
  hamlets, hubs, vanilla villages; a cavern steading also clears cavern hamlets) gives up, and at founding a cavern
  hall inside a standing town's column is refused and its buildings stand empty; a surface settlement whose hall is
  in a cavern town's column joins it. The score is kept on the town (`TownBuilds.Town.cavernSite`) for the peoples
  (#2662).
- **The way in.** Every overworld cavern town has a **mouth** inside its column: a stair cut down from a cave
  opening, or, for a hub, a pithead with a chain lift. The path network ends at the mouth, so roads, merchants and
  the map treat it as the town's gate (built: `TownBuilds.Town.mouth`, Commons `RoadWorks.gate`). Undergarden towns are reached the way the Undergarden is (§ Going down in
  `docs/globe.md`); a hub keeps a lift to the nearest seam (§ The hub's lift as built).

## Where they stand

| Layer | Depth | Steadings | Hamlets | Hubs | Spacing |
|---|---|---|---|---|---|
| Overworld | Deepslate, y below 0; under mountains where the stone is thick | A few per ring from the Settling out | 1 to 2 per ring from the Frontier out | none | As the surface sizes |
| Undergarden (1:4, Act 4) | Anywhere with stone above and floor below | about 20 | about 8 | 3 | A quarter of the surface spacing, as the layer's scale is |

The overworld gets holdouts only: the deep is for passing through there, and the hubs are below. The counts are a
first guess, tuned like the surface ones.

### Undergarden towns as built (2026-12-08, #2662)

- **Placement.** `settlement_undergarden_{steading,hamlet,hub}` on `exile_wilderness:globe_spread` sets for
  `undergarden:undergarden` (grids of 44, 56 and 90 chunks: about 40, 25 and 10 tries on the layer's 77,000 chunks,
  which the site's needs bring to about 20, 8 and 3). The card's counts win over "a quarter of the surface spacing",
  which would put thousands below. Each keeps clear only of the Undergarden's own settlement sets.
- **Under a roof of its own.** The `cavern` block's `ceiling` reads the floor from `max_floor` (110; the layer runs y
  -64 to 127) down, not 40 under the world's surface, which there is the layer's roof; no stair is cut, the town is
  reached as the Undergarden is. Walls and floor are depthrock and polished depthrock (`wall`, `paving`). Bedrock is
  never cut, so the roof stays whole, and generation leaves out a building whose top, with the chamber's headroom
  and roof, would reach the 8 blocks under the world's top where it lies (`CavernSite.ground`, `TownPlan.origin`,
  #2847). Its lots stand on the chamber's levelled, paved floor, so none stands over a hollow.
- **Shelter.** The Undergarden's catacombs and depleted mines (its forgotten vestiges stand every few chunks, too thick
  to mean anything). A hub carves its own ruin hall (`ruin_hall`), so it counts as sheltered until the Artificer
  delve-ruins exist (#43).
- **The hub's hall.** `HubHollow`: Thanok's `exile_wilderness:hollow` shape at a tenth of its size, a superellipsoid
  (squareness 3) with 8 blocks of straight wall, open about 120 across and 36 to 40 high over a flat floor, its walls
  broken by a crag noise; the buildings' chamber stands inside it. Its great lamps hang on chains from the roof every
  16 blocks.
- **The deep peoples.** The site's score now also marks **heat** (lava from 6 under to 2 over the floor, at the spot or
  on the ring; a draw, not a need). `DeepPeoples.weights` gives each of the six species 1, plus 4 for its draw
  (Runehands heat, Formici a crossing, Myconi water, Lithari a ruin), kobolds +2 with heat, Skritchi 2 plus 1 for a
  hamlet and 3 for a hub, Myconi none where it is hot and dry. The town's mix is drawn from those weights
  (`Folk.weighted`: a lead without a faction of 50 to 70%, one to three others), at founding, before its settlers
  come; overworld holdouts are peopled the same way.
- **The lamp-day.** Every lamp is a light block (on a post at the chamber's edge, on a chain under the hall's roof);
  `LampDay` sets it from 5 at night to 15 at noon on vanilla's daylight curve over the local surface sun (`LocalSky`;
  `sun_scale` 4 in the Undergarden, so a town at (x, z) has the sun over (4x, 4z)). A lamp a player took or built over
  is left alone.

### The hub's lift as built (2026-12-08, #2757; not compiled)

- **Where.** An Undergarden hub (a hall under a layer's own roof) keeps a lift from its hall's floor straight down to a
  landing whose floor is the row over the layer's seam band (y -57 in the Undergarden; the car stands on the top seam
  row, so the seam is the next block you dig). The Undergarden's roof stays bedrock (the hive's floor opens one way), so
  the floor is the nearest seam. `HubLift.site` stands it beside the buildings' chamber, east, west, south or north in
  that order, where its 9 by 9 footprint is open hall at the floor and 9 up and keeps 2 blocks from the chamber; none
  where nothing fits or the drop is under 8. It is the hub's `CavernPiece.Kind.LIFT`, laid after the hall
  (`HubLiftBlocks`).
- **What.** Create's own elevator, nothing of ours: a 3 by 3 shaft lined with the layer's rock down to a 7 by 7 pocket;
  the car resting at the hall (spruce deck flush with the floor, fence posts, slab roof) with a redstone contact and
  contraption controls on it and one super glue over it; a contact in the shaft's east wall at each landing (one
  column, so both become elevator contacts); the elevator pulley over the car on a timber headframe; a rail round the
  shaft with a gate on the south. The pulley is turned by a water wheel under a spring that falls past it into a drain,
  geared up twice by cogwheels (8, 16, 32 rpm: about 2.5 blocks a second, half a minute to a minute for the drop).
- **Riding it.** Use the pulley once (empty hand) and Create assembles the car; from then on the controls on board pick
  the floor, and the button on each landing's contact calls the car. The buttons are backed by a charged cell (redstone
  runs on electricity), which decays like any cell. Without Create the shaft keeps a ladder down its east wall instead.
- **Marked.** The town keeps the lift (`TownBuilds.Town.lift`, the spot outside its gate, and `liftDrop`). The Town
  Ledger desk adds "Lift to the seam: N blocks down" with where to board (Commons `TownLedgerBlock.LINES`, through
  `compat/HubLifts`), and the delve guides know it as a way down (`WaysDown.register`, kind `hub_lift`). A guide in the
  hub sells the lift over the bare seam under the hall: ways are ranked by cost, the walk plus 4 blocks for each block
  left to dig by hand, and a made way digs nothing
  ([#2779](https://github.com/cybersicilian/exilecraft/issues/2779), § Delve as built).
- **Its card (#2780; not compiled).** The first time a player looks at any part of the lift's top at the hall (car,
  rail, gate, headframe, drive, the boarding spot), a how-to card stands by the pulley, once, seen by everyone within
  24 blocks; H stands it again. "Lift to the seam. 1. Use the pulley once with an empty hand to hang the car. 2. Step
  on through the gate; the controls on board pick the floor. 3. A landing's button calls the car." Only at hub lifts
  whose pulley stands (Create loaded), not at every elevator pulley: Core's hints gained places (`hints/HintPlaces`, a
  match `place:<name>` answered by the mod that builds the place), and `compat/HubLifts` names the lift's top
  `exile_command:hub_lift` (hint `exile_command:hub_lift` in `exile/hints/processes.json`).
- **Tests.** `HubLiftGameTest`: the site and its fittings, the laid shaft, pocket, car, contacts, drive and glue (a ladder
  without Create), and with Create loaded the ride down to the pocket and back.

## The deep peoples

Each town's people are weighted by what stands round its site, then named by Peoples as any town's are
(`docs/naming.md`, [[names-many-generators]]). Species already on the creation sheet, no new ones:

| People | Species id | Drawn to |
|---|---|---|
| Brokkar (Runehands) | `runehand` | Ore, heat, magma; free Runehands of Thanok's rising settle here |
| Formici | `myrmid` | Long tunnel systems, packed earth, dripstone |
| Myconi | `sporeling` | Fungal and damp caves, underground water (they dry out) |
| Kobolds | `kobold` | Ore and shiny things; their faction's standing applies |
| Skritchi | `gnawling` | Anywhere crowded; they fill the gaps |
| Lithari | `graven` | Old cut stone, the Artificer delve-ruins |

A Runehand, Formici or Myconi character is at home in them: no stranger's suspicion (the prejudice of #1681 runs the
other way, toward surface folk who come down unled).

## Delve: what a cavern town is for

Three things, each built from what towns already have:

1. **The inverted market.** Prices already come from stock. A cavern town grows mushrooms and cave crops, mines and
   fishes, and has no timber, grain or daylight, so with the right production and needs in its site data its market
   pays well for food, wood, cloth and light and sells ore, crystal and deep goods cheap. No pricing code; only the
   town's data. That makes it a natural trade partner for the surface (realms R3: ore down the tunnel, grain up).
2. **The way down, for sale.** Each hub and hamlet has a **guide** (a townsfolk profession) who sells a route slip to
   the nearest way down they know: a seam to dig, a burrow, Thanok's lift, the Nether's roof. The slip marks the spot
   on the map and fades when used. Hire the guide and they walk you there, as a hired hand does.
3. **The rest stop.** A cavern town keeps a bunkhouse whose beds a visitor claims for a fee (the bed claim of
   `docs/characters.md`, held for so many days), so a delver can set their spawn below. Its
   stockpile buys what you hauled up at the inverted prices, so a trip down pays for the next.

### Delve as built (2026-12-08, #2663; not compiled)

- **The site in Commons.** At founding a cavern town's settlement gets the feature `site:cavern` (`Settlement.CAVERN`)
  and one `cavern:` feature per thing its site scored (`cavern:any`, `water`, `crossing`, `shelter`, `heat`;
  `CommonsTowns.cavern`). Any `site:` feature is a trait of the town's folk (`TownWants.traits`).
- **The inverted market.** Demand: the `site:cavern` basket in `appetites.json` (grain 0.2, meat 0.1, timber 0.2, cloth
  0.03 and fuel for the lamps 0.2 a head a day, all needs) lifts those goods' targets, so the same stock costs more
  below (timber about a third more). Supply: each day the cave gives its staples as `RegionalStaples` says land does
  (1.5 days of the town's use of each; `compat/CavernStaples`): produce (mushrooms, cave crops) and ore from any
  cavern, fish with water, gems (crystal) with heat or a ruin, stone at a crossing, best three. Their stock sits over
  target and their price falls. No pricing code. A town the economy's database runs is left to it.
- **The guide.** The Delve Guide (`data/exile_command/exile/townsfolk/delve_guide.json`) comes to cavern hamlets and
  hubs (arrival kind `cavern_town`, `compat/DelveGuides`). Their button, *Route down* with the fee in coins (40 copper
  before the price level and their mood; to the town), gives a route slip to the nearest way down they know
  (`delve/WaysDown`), reckoned from the town's mouth. Known today: a seamed floor straight under the town (the
  Undergarden's onto the Nether's roof, the hive's onto the Undergarden, the Nether's onto the Core); other ways join
  by `WaysDown.register`. "Nearest" is by cost (#2779): blocks walked across the ground plus 4 for each block the way
  leaves you to dig down by hand (`Way.dig`: the whole drop for a bare floor seam, 0 for a made way such as a hub's
  lift, a burrow or the Descent), so a lift 20 blocks off beats a 120-block dig under the hall, and the seam wins over
  a lift more than about 480 blocks off. The slip (paper carrying the way, `delve/RouteSlip`) marks the spot on the map while carried
  (`RouteSlipLayer` over Core's map layers) and crumbles once you stand within 8 blocks of it.
- **The guide's walk and the overworld's ways (2026-12-08, #2764; not compiled).** *Walk me down* in the guide's talk
  box, with the fee in coins (80 copper, twice the slip, before the price level and their mood; slip included; to the
  town), sends them ahead of you to the way (`compat/GuideWalk`, Commons `world/Escorts`, rule `exile-rules`
  `work/Escort`). They lead at a walk, wait when you are 12 blocks behind and go on when you are within 6, stop at the
  way (within 4, you within 8) and say so, then walk home after 10 seconds. Twenty seconds without a block of headway
  and they stop where they are ("No way through here"); a minute with you more than 64 blocks off or gone, and they go
  home. Each state is one plain line with the blocks to go; while they walk you the box asks *How far?* or *Stop here*.
  Only for a way more than 16 blocks off: a seam under the town needs only the slip. The ways other mods place reach
  `WaysDown` through Exile Core's `world/structure/Descents`: the Outlands' burrows (Exile Wilderness `BurrowIndex`,
  written down as each is dug or first dropped through, offered within 3,000 blocks at the rim beside the hole) and the
  Descent under the Foundry (Exile Frontier `foundry/DescentWay`, "shut until its Keeper falls" before then). The south
  pole's hatch registers when the Rising's crossing is built (#1576); Thanok's lift when the Mines are (#2267): neither
  exists yet. The guide's look: the miner's outfit under a lamp helmet with a madder scarf, deep tone, amber eyes,
  black hair tied back, a short beard (`exile_command/exile_looks/residents.json`, from `tools/skins/folk.py`
  `OTHERS`).
- **The bunkhouse.** In a cavern town any building of the town's with a free bed lets it without a tavern: *Rent a
  bunk, 3 days* for 12 copper (before the usual factors), through the inns' `Lettings` and Core's `Leases`. Sleep in it
  and it is your home and your spawn, as an inn room is. *Loose ends (2026-12-08, #2765, uncompiled):* towns founded
  before this get their `site:cavern` features at the next server start (`CavernStaples.backfill`: every town whose
  book has a site score, a mouth or lamps; adds only what is missing). When a lease runs out, a spawn at that bed is
  cleared and you are told (Core `Leases.lapse`, at login and every ten seconds online; renting another bed clears it
  too), so you wake at the world's spawn until you sleep in a bed of your own. Beds work in the Undergarden: its
  dimension type has `bed_works` true, `natural` true and a fixed midnight (`fixed_time` 18000), so a bunk there sets
  your spawn and you can always sleep; no respawn-anchor rule is needed.
- **Thanok's migrants.** `Resettle.freed(level, from, "runehand", count, Resettle.CAVERN_TOWNS)` settles freed folk one
  by one into cavern towns with a free bedroom: Migration's pick in reach, else the nearest. The uprising (#2267)
  calls it when it is won.

## Living below

- **The lamp-day.** There is no sun underground, so the town's day is the surface sun at its place on the globe
  (`docs/sky.md`). The lamplighter turns the great lamps up at local sunrise and down at sunset; schedules, shops and
  the raid clock follow that. Seen in the world: the cavern brightens and dims.
  *As built (#2758):* Commons' `TownClock` gives any town a clock of its own (a surface town keeps the local sun over
  it, #2781); Exile Command's `CavernClock` sets a
  town with lamps on its lamp-day, which FolkDay's day plan, shop hours, work-goal hours, the alarm's first light and
  the raid and invasion night all read. The lamplighter is a duty (`Duties.LAMPLIGHTER`, one per 24 lamps from four
  people up), with the `lamps` work goal (`LampRound`): lantern in hand they walk the lamps and turn each full up at
  local sunrise and down at sunset, called out of bed while a round is due. Without one the lamps turn on their own
  (`LampDay`). Calls in `docs/progression/DESIGN-CALLS.md` § Lamplighter and the town clock.
- **The kit.** Rooms cut into the walls, stairs and ledges in tiers, rope and plank bridges over the chasm, a chain
  lift, shelf farms of mushrooms and cave crops under glow lamps, cisterns. Block art follows the vanilla rules
  ([[block-art-from-vanilla]]); each people varies it through Chipped groups, never with a new block family.

### The kit as built (2026-12-08, #2759; not compiled)

- **Who it is cut for.** At generation the town's lead people is drawn from its site's weights (`DeepPeoples.lead`,
  never kobolds, who are kin to a faction), and the kit is dressed for them. The founding gives the town that lead
  (`CommonsTowns.people` with a lead, exile-rules `Folk.weighted(seed, weights, lead)`), so the folk match the stone.
- **The parts** (`role/growth/CavernKitPlan`, laid by `CavernKitPiece` after the hollow, before the buildings, in the
  layer's own rock, water and lava at their edges sealed, bedrock never cut):
  - *Wall rooms with a ledge.* A room cut behind a framed door at the floor (5 by 5, a bed, a store, a hung lamp);
    where the cave is 8 high, a railed ledge 5 up cut into the face over it, lamps under its lip, a stair cut along
    the face to it, and a second room behind the ledge.
  - *Shelf farms.* An open alcove 9 wide with a framed front, a cistern trough of water along its front and three
    terraces of soil and cave crop stepping up to the back, glowing plants hung from its roof (glow berries; the
    Undergarden's droopvine). Overworld holdouts grow Farmer's Delight mushroom colonies on rich soil (podzol and
    mushrooms without it); Undergarden towns grow underbeans, blisterberries and its mushrooms.
  - *Bridges.* From a wall's middle, where generation's rock has a chasm (a fall of 8 or more, 3 to 20 across) within
    28 blocks past at most 8 of rock: a plank deck 5 wide with rope sides (Farmer's Delight's rope fence) and lamps
    on every sixth post, tunnelled through the rock between.
- **How many.** A steading one room bay and one farm, a hamlet four and two, a hub eight and four; at most one, two
  or three bridges, only over a real chasm. A hamlet's or steading's parts stand on its chamber's walls, clear of the
  mouth and of the edge lamps; a hub's on its hall's walls where a ray from the middle meets rock, a porch opened in
  front of each, clear of the buildings' chamber and the lift. A part that finds no room is left out.
- **Each people's look** (`data/exile_command/command_cavern_kits/<people>.json`, `default.json` for any other): one
  block per role (trim, floor, planks, lamp, rail, rope, steps, bed, store), each Chipped pick a variant of an existing
  Chipped group named beside it, the group's base block laid without Chipped; farms by dimension.

| People | Trim | Floor | Planks | Lamp |
|---|---|---|---|---|
| Brokkar (runehand) | runic carved deepslate | tiled deepslate | pegged dark oak | burning coal lantern |
| Formici (myrmid) | layed dripstone bricks | hard packed mud | wickered spruce | wooden cage lantern |
| Myconi (sporeling) | old mushroom stem | mossy cobblestone mini tiles | natural mangrove | green paper lantern |
| Skritchi (gnawling) | cracked disordered cobblestone bricks | flat cobblestone tiles | crated spruce | iron bowl lantern |
| Lithari (graven) | inscribed tuff | tiled bordered tuff | polished dark oak | wrought iron lantern |
| others (default) | edged deepslate bricks | checkered deepslate tiles | hewn spruce | checkered iron lantern |

- **Tests.** `CavernKitGameTest`: a hamlet's rooms, ledge and farm on its walls clear of the mouth and lamps (no ledge
  in a low chamber); a hub's kit on its hall's walls; a chasm bridged and no other way; the lead never a kobold; two
  peoples' trims differ and every Chipped pick is in its group; a farm laid in rock, its back's water sealed; a floor
  room per bay a home and each ledge room a bunk; a cut room a closed room with a bed, derelict once its bed is gone;
  a hub's next room bay on a free hall face in its lead's trim, laid cut first and bed head last; a hub generates some
  derelict rooms (seeded, never the first), no one's home, laid bedless with rubble in the doorway, saved with that
  mark, and reopened by growth first (#2790).
- **Rooms as buildings** (2026-12-08, [#2784](https://github.com/cybersicilian/exilecraft/issues/2784); not compiled).
  Each room hangs a door in the kit's dressing (`door`, a vanilla door matching its planks), so a cut room is a room
  to the room scan. The founding keeps the kit's cuts on the town (`TownBuilds.Town.kit`, with the walls they were
  planned on, `role/growth/CavernRooms.Walls`) and settles one townsperson at the bed of each bay's floor room, besides
  the buildings' settlers (the size's cap still holds for those); each ledge room is left a bunk. In a cavern town
  the bunkhouse lets the room you stand in: ask anyone of the town from inside it (Commons `Lettings`). While the town
  is short of bedrooms and cuts nothing, every 10 seconds its growth reopens a derelict cut room (its bed gone, or its
  door's foot blocked) or digs a new room bay at the next free face of its walls (a hub's hall tried every 8 blocks
  along each face, a chamber's walls block by block), dressed for its lead people, up to twice its size's room bays.
  The town's builders lay it as any stage (`BuildWork.advance`): the rock taken down into the stores first, then the
  floor and frame, the fittings, a bed's head and the door's top last. A face with water or lava in its box is passed
  over. Derelict rooms come from what happens to them, and from generation:
  *Derelict at generation* (2026-12-08, [#2790](https://github.com/cybersicilian/exilecraft/issues/2790); not
  compiled): one room bay in four of a kit with three or more is laid half-collapsed, at least one, drawn from the
  start's seed and never the first room bay (`CavernRooms.ruins`, `CavernKitPiece.derelict`): its beds left out and its
  doorways choked with rubble, the chamber's paving. The founding settles no one in it (`CavernRooms.homes` skips it),
  and growth reopens it before it digs (`CavernRooms.reopening`); the builders take the rubble down and lay the room
  whole, and the town's record of it is marked whole (`Cut.whole`).
  A room growth dug or reopened is the town's from the first pass of its digging, as a generated one is ([#2789](https://github.com/cybersicilian/exilecraft/issues/2789),
  [#2794](https://github.com/cybersicilian/exilecraft/issues/2794); not compiled): its bed places are marked as the town's (`CavernRooms.townsBeds`, Core `OthersBeds.townMade`), so the
  bunkhouse lets them and no player makes a home of them. The bunkhouse lets the room you stand in only when it is the
  town's (`Leases.townsOwn`: a bed the world or the town laid, or a lived-in building); standing in a bedded room that
  is a player's, anyone's, nothing is let. A room a tenant or a sleeping townsperson holds is not free, as before.
  *Paid from the stores* (2026-12-08, [#2791](https://github.com/cybersicilian/exilecraft/issues/2791); not
  compiled): the room growth chooses is planned at once, and its dressing is one of the town's claims
  (`CavernRooms.owing`, inside `TownGrowth.claims`): every step not yet handed on whose block does not already stand
  there, so a new bay owes its whole dressing (planks, frame, door, bed, lamp), a reopened one only the bed or door it lost, and
  the rock it cuts nothing. So the dressing the stores don't hold shows in `TownGrowth.wanted` (the Asks hook), and a
  layout stage's fall-back purse counts it as reserved. The builders begin the room (its work `grounded`) only once the
  stores within reach of the hall hold the dressing after what the layout's works owe (`CavernRooms.afford`, checked
  every 10 seconds), as a layout stage is chosen only when affordable; until then nothing is dug.
- **Threats.** The deep's creatures raid by the existing raid and invasion rules; kobold bands where kobold
  standing is low. Nothing new.
- **Growth.** Hubs grow as surface hubs do: derelict cut rooms the builder reopens, then new rooms dug from marked
  walls instead of open plots.

## Ties

- **Thanok.** After the rising, freed Runehands migrate to the nearest cavern towns with free bunks (`Migration`
  already moves people to happier towns), so the uprising visibly fills the deep.
- **Realms.** A cavern town is a holding like any other; a hub can be a barony seat.
- **The map and the Ledger.** Cavern towns show on the map at their mouth, marked as below ground with their depth.
  *As built (2026-12-08, #2753, uncompiled):* Exile Command answers Core's `world/structure/WayIn` from a start's
  mouth piece (`role/growth/CavernWayIn`: the gate by the top of the stair, and the floor's depth under it), so
  Wilderness's discovery records a found cavern town at its mouth with `below` (blocks down). The map letters it with
  a cave-mouth icon (`textures/map/decorations/cavern.png`, label `CAVERN`) and its depth after its name
  ("Hollowmere ↓54"); the atlas's Landmarks list it under Villages, "Town below ground" on hover. The Ledger's Places
  draw a cave mouth for it, lead its line with the depth figure and say "54 blocks below the ground" on hover; its
  beam stands at the mouth. The Town Ledger desk adds "Below ground: 54 blocks down. Way in at x, z" (Commons
  `SettlementData.Town.gate()` and `below()`, through `RoadWorks.gate`). Undergarden towns have no mouth: they are
  marked at their hall with no depth figure (the whole layer is below ground). *As built (2026-12-08, #2760,
  uncompiled):* the Undergarden settlements are in `#minecraft:village`, and discovery, the map's lettering, the
  compass marks and the Ledger's Places work per dimension: a record out of the overworld carries `dim` (absent means
  the overworld) and its own x and z, a village's key there is `village@<dim>@<chunk>`. Where the level has no
  geography a town takes the name its town took and is marked at its hall, through Core's `world/Towns` (answered by
  Commons' `SettlementData.townAt`), once it is founded. An Undergarden map letters only the Undergarden's finds; the
  Ledger lists it "in the Undergarden", with its way and beam only while you are there, and its sketch map draws the
  dimension you stand in. *Loose ends (2026-12-08, #2766, uncompiled):* the Undergarden's dimension type has a ceiling,
  so vanilla drew its maps as dirt-and-stone noise; a held map under any ceiling now draws the floor of the highest
  open space in the floor's colour with the usual relief, solid rock left blank (Wilderness `CaveFloor`, through
  `MapInking`), as the world map reads it. Adopted structures found out of the overworld before #2760 (a Nether
  fortress, a bastion) get their dimension once per player (`RecordDims`: the one dimension whose generator can place
  the structure); villages, our own landmarks and charted spots were overworld finds and stay. Charting skips places
  of other dimensions. A dimension inside a line is lowered ("in the Undergarden", Core `GeoText.dimensionInLine`).

## Phases

1. **Site kind and holdouts** ([#2661](https://github.com/cybersicilian/exilecraft/issues/2661)): the `cavern` site kind on the
   settlement builder, the underground scoring, the hollow, the mouth, overworld steadings and hamlets. Done when a
   fresh world's map shows cavern steadings and hamlets with a walkable way in, each registered as a town.
   Depends on #131.
2. **Undergarden towns** ([#2662](https://github.com/cybersicilian/exilecraft/issues/2662)): placement in the
   Undergarden, the three hubs and their lifts, the peoples by site, the lamp-day. Done when the Undergarden has its
   hubs, hamlets and steadings, peopled and lit by local time.
3. **Delve** ([#2663](https://github.com/cybersicilian/exilecraft/issues/2663)): the inverted market from site data, the guide
   and route slips, bunks, Thanok's migrants. Done when a cavern town's prices lean the other way, a guide's slip
   leads to a real way down, and a rented bunk sets the spawn.

## Not taken

- A great cavern city besides Thanok (Ian's card: the same three sizes).
- A new species or culture for the deep (Ian's card: the existing deep peoples).
- Cavern towns in the hive, the Nether or the Core.
