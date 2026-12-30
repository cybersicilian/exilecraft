# Districts: zoning a town from the Command Post (plan)

For planning a street, drawing roads and getting a crew to the new work, see [City Planning](three-scales.md#city-planning).

Ian, 2026-12-06: "in cities and settlements I manage I'd like to be able to set up districts for npcs to auto log,
auto farm, build mines (with ramps), roads, designate as residential or commercial districts, etc".

A **district** is ground in a town that the player paints from the Command Post and gives one kind. The kind is one
verb: the town's people go there and do it in the world, with real blocks, real tools and real goods. This is the
zoning layer the post was missing. Walls and buildings already come from plans (`PlanBook`, #1930, #1925). What to
do with the land comes from districts.

Status: D0 built 2026-12-06, not compiled (#2442): the book (`rules/district/Districts`, `Cells`, `DistrictKind`, JUnit), saved with the town (Commons `town/TownDistricts`), painted from the view (Command `post/Zoning`, `net/DistrictNetwork`, `client/DistrictTray`: K, the tray, edges in each kind's tint, a table on the left whose rows fly the camera). A drag counts when one of its ends is in the post's sight; each cell must lie on the town's land and in range (sight per cell would cost thousands of rays a drag). Renaming from the table and the roster's Districts tab with workers, tool and yield come with D1 (2463). D5 (stockpile yards, `role/work/Yards`) and D6 (market hour) built; D2 woodlots built, not compiled: rules `WoodlotPlan` (JUnit), the `district` role and `role/work/DistrictHand` + `Felling` (axe from a container in the woodlot, fell top-down, replant from fallen saplings, the yard or the stores). D3 fields built, not compiled: rules `FieldPlan` (JUnit), `role/work/Farming` (till and sow in one stroke, harvest into the out crate and resow, fallow out of season by Core's `WildHarvest.inSeason`). Each kind is a `DistrictHand.Craft` (tool + planner) making `DistrictJob`s; `DistrictStock` finds the district's containers and out crate. Farmers keep hauling by default: a commander sets one to District hand. D1 open pits built, not compiled: `role/work/Mining` digs `PitPlan`'s steps over the mine's bounding rectangle from the ground at its south-east rim corner, progress read from the world (nothing saved), ramp stretches laid as Exile Ramps units from two stores stairs (else the plain bench step), a torch every 8 ramp cells, water and voids sealed with cobblestone; default depth 6 until the peg (#2463). D7 pastures built, not compiled: rules `PasturePlan` (JUnit; one head per 8 cells, pairs fed to breed, the rest fed for produce, shear, milk once a day, cull past the count), `role/work/Herding` (fence the edge and a gate on the hall's side from the stores, then tend; the gate stands open for a round and shuts once the herder has walked out). Shepherds default to District hand. D4 roads built, not compiled: a road district keeps its drawn line (`District.line()`, saved as `line`), rules `RoadGrade` (JUnit; one block per 4 cells, midway between the slope's upper and lower envelopes so cut matches fill, ramps marked), `role/work/Paving` (cut, fill with cobblestone, the town roads' surface, Exile Ramps up the climbs; charted with signposts once paved end to end); masons default to District hand. D10 unloaded yield built, not compiled: rules `DistrictYield.Tally` (JUnit), Command `role/work/DistrictYields` (saved per dimension; hands' finished jobs tallied in units and goods; at the day's turn a loaded district's ground is counted and its day becomes the rate, an unloaded one gives that rate into the town's stores, capped by its ground; woodlots and pits draw down, fields and pastures renew; goods owed while the stores are unloaded). Hired hands by the WORK order built, not compiled (#2465): with the tray out, right-click district ground; paid from a Work Crate chalked "in" on it (`DistrictHand.hiring`). The roster's Districts tab built, not compiled (#2463, `client/DistrictTable`): hands today, tool and wear, today's units, lacks; click the name to rename; T shows the layer with the tray closed; pegs built, not compiled (#2466, `role/work/DistrictPegs`): a woodlot's species (stumps replanted with it), a field's crop (only it sown), a pit's depth (4-24); each kind's tool is the item tag `exile_command:district_tools/<kind>`. Merchants' stays and caravans set down at the market district's middle (`Town.square()`, #2464). Issues in §10.

## 1. Ian's calls (2026-12-06, by card)

| Call | Answer |
| --- | --- |
| Real work against the market's abstract daily output | **Real replaces it.** Ian: "We should really minimize abstract daily output. Real should replace it, and abstract output should be as tied to actual crafting stations and material goods as possible." A worker with a district makes only what they cut, dig, harvest or raise. The wider cut, for trades with no district, is its own issue (§9, D11) |
| Tools | **Every job wears a tool.** Axes for the woodlot, hoes for fields, picks and shovels for mines and roads, shears for pastures, hammers for building. Each comes from the district's in crate and wears out as it is used |
| Mine shape | **Open pit only.** A pit steps down with a ramp spiralling round its walls |
| Kinds besides the six named | **Pasture, Stockpile, Workshop quarter** |

This reverses one cut in [command-post-rts.md](command-post-rts.md) §6: "Gather orders (send villagers to the wood):
Cut, jobs and haulers do it." Districts don't give orders to people. They give a trade a place to work, so the rule that
"the post never assigns a job against the market" still holds. Who is a woodcutter is still the market's call. Where the
woodcutter cuts is now the player's.

## 2. What it reuses

| Need | Already built | Where |
| --- | --- | --- |
| Painting ground from above, in sight, on the town's land | The plan table's drag, sight and land checks | Command `Planning`, `client/TacticalInput`, `TerritoryLayer` |
| Somebody doing a job in a place, paid, sheltering, going home at dusk | `Work`, `StationHand`, `Roles.assign`, the WORK order, `Payroll`, `Wages` | Command `role/work`, Commons `town/Employment`, `world/Payroll` |
| Carrying goods to and from the stores, stocking a sampled in crate | `Hauler`, Work Crates and their lid samples | Command `role/work/Hauler`, Core `WorkCrates` |
| A tool that needs restocking | Same as any sampled in crate: chalk the crate with an axe and the haulers keep an axe in it | §5 |
| A worker's pace and skill | `Profession.levelFactor`, profession XP | Commons `town/Profession` |
| Seasonal crops | Serene Seasons tags, kept by the pack | `datapacks/exile-progression/data/sereneseasons/tags/block/*_crops.json` |
| Felling a tree like a player does | The pack's falling-tree path, which Logging perks listen to | Core `skills/LoggingPerks`, `event/GiantTrees` |
| Ramps | Exile Ramps' `RampUnit` (straight and corner units, 4 long) from any stairs | `mods/exile-ramps` |
| Roads that the realm charts and merchants walk | Via Romana roads, road gangs | Commons `world/RoadWorks`, `TownLinks`, `town/RoutePlanner` |
| Houses, stalls and workshops raised from templates | Buildings as plans (phase 7) | #1925 |
| A building's room counted | Commons' room scanner | Commons `room/` |
| The town's own ground | The town column, 96 blocks round the hall for a hamlet, 32 more a tier | Commons `town/TownGround`, #524, #2977 |

## 3. The district

- **What it is:** a town, a kind, a name, a set of ground cells (block columns, x and z) and the kind's settings. Saved
  with the town in Commons' `SettlementData`, since the district is a fact about the town that Commons' migration, market
  and shops read. Commons can't link Command, so Commons keeps the book and Command paints and works it.
- **Cells:** a bitset per chunk, so a district of any shape costs little and a cell lookup is one bit. A cell belongs to
  one district. A road may cross another district: its cells are a line laid over the rest.
- **Where:** only town ground the post can see, like every order and plan. A district outside the ground after the town
  shrinks lies idle and the table says why.
- **Name:** made up from its kind and where it lies from the hall ("East Woodlot", "Hill Pit"). Rename from the table.
- **Pure rules** live in `libs/exile-rules` `rules/district/` with JUnit tests: the cell set, the kinds, and each
  kind's planner (what to do next, given the ground). Wiring lives in Command (work, painting) and Commons (the book,
  housing, the market).

## 4. Painting it from the post (fewest clicks)

- **K** in the view lays the district tray, the same wooden tray as the plan table: one peg per kind, as an icon.
  Pick a kind and drag a box on the ground: it is painted. Drag over one of the same kind and it grows. Shift-drag
  erases. A road is drawn as a line instead: click points, double-click to end, and a peg sets the width (3 or 5).
- **The layer:** each kind tints its ground in its own colour over the view, with its icon at the middle. It shows
  whenever the tray is open, and **T** toggles it with the town edge, like the territory band.
- **The table:** the roster (Tab) gets a Districts tab. One row per district: icon, name, kind, size, workers, the
  tool in its crate and its wear, today's yield, and what it lacks ("no axe", "dry: 12 cells", "lava at y 31"). Click a
  row to fly the camera there. Click the name to rename. The kind's settings sit in the row as pegs (crop, depth),
  so nothing opens a second screen.
- **Diegetic in the world:** players outside the post see the work itself, people felling, ploughing and digging, and
  the district's crates. No floating outlines outside the view.

## 5. Who works it, with what

**Founding Crew.** A [Charter](three-scales.md#from-a-charter-to-a-working-street) can open the local planner.
Mark a Stockpile, Woodlot and Open Pit before hiring. Active hands can use an on-site tool or borrow one from
public storage within eight blocks of the Charter. They carry actual drops and may hand them to a chalked Out
crate on the town’s working ground. No input crate is required for that first axe or pick. Check Camp for
tool availability, matching timber, remaining stone and a usable yard. A narrow first face reaches stone
under soil sooner. Keep a stepped exit clear. For lighting, include coal in the marked ground. For bench
cordage, include grass in the Woodlot. Bulk loads fill new stacks to the configured pile size. When no bay can take another 32 cobblestone, the
crew ropes another bay. Leave a one-block aisle between 6 × 6 squares. The town prefers marked ground,
then vacant ground clear of sites, homes and other districts. A directed camp can open up to five bays.
Unloaded land waits. A marked district
never pays the construction bill by itself.

- **The trade's own people.** Woodcutters work woodlots, farmers fields, miners pits, herders pastures, builders and
  masons roads, residential and commercial building. In the work phase a townsperson whose trade has a district in town
  goes to the nearest one with work, instead of their trade's abstract output (§1). Duty and the watch come first, as now.
- **Hired hands.** Select townspeople in the view and right-click district ground (the WORK order, as on a station).
  They become district hands on the daily wage, paid the way station workers are. This is how a town with no woodcutter
  still gets a woodlot worked, and how a player puts more hands on a pit.
- **Tools.** Every district has one Work Crate chalked "in" (stood anywhere in it, or the post asks for one). The
  kind names the tool (`data/<ns>/exile/districts/*.json`, a tag per kind: `#c:tools/axe` and so on, Tinkers tools
  included). A worker takes the tool from the crate, works with it in hand, and it loses durability per action as a
  player's would. When it breaks they go back for the next. With no tool the worker waits and the table says
  "no axe". Haulers keep the crate stocked from the stores when its lid sample is the tool, as they keep any in crate.
  The pack's no-vanilla-gear rule holds: the tool is whatever the stores hold, and a town that makes no tools has to
  buy or be given them.
- **Pace:** an action takes the kind's base time over `Profession.levelFactor(level)`; a tool's own speed counts as it
  does for a player. Work trains the trade's skill.
- **Output** goes into the district's out crate if one stands there, else to the nearest Stockpile district, else to the
  stores. Haulers carry it on. What reaches the stores counts as the town's `produced` for the chain readout (#753).
- **Shelter, alarm, dusk:** as every role but the guard.
- **Unloaded:** while a district's chunks are unloaded it yields at its rate from the last loaded day (logs per day,
  crops per harvest), drawn from the same ground budget (a woodlot can't give more trees than it holds). Later this
  runs on the simulation (docs/spacetime.md).

## 6. The kinds

Each kind has one verb. Each has a planner in `rules/district/` that turns the ground into the next action.

| Kind | Verb | Worker / tool | What they do | Notes |
| --- | --- | --- | --- | --- |
| **Woodlot** | *fell* | woodcutter / axe | Fells grown natural trees (non-persistent leaves, at least a set count of logs), the way a player's felling brings them down. Replants a sapling of the same species from the drop on the stump's spot. Leaves young trees and one seed tree per 8 trees. Never fells logs players placed | Giant trees and redwoods only at trade level 3 and up. A peg can keep only one species |
| **Field** | *sow* | farmer / hoe | Tills, sows, harvests ripe crops and resows from the harvest's seeds. A peg chooses the crop, or "as planted". Out of season (Serene Seasons tags) a cell lies fallow, or the peg's in-season second crop goes in | Workers don't dig irrigation: the row says "dry: N cells" (docs/irrigation-and-water.md) |
| **Mine** | *dig* | miner / pickaxe, shovel | Digs an open pit over the footprint down to the depth peg, bench by bench. A ramp spirals round the pit's walls (§7). Everything dug goes out: stone, ore, dirt | §7 |
| **Road** | *pave* | builder, mason / shovel | Paves the drawn line at its width as a Via Romana road. Slopes take ramps; steeper ground is cut and filled | Joined to `RoadWorks`, so it is charted, and merchants, coaches and caravans use it. Stone from the stores |
| **Residential** | *house* | builder / hammer | When the town lacks bedrooms, raises a house from the building catalogue on a free lot next to a road in the district. Lots fill as the town grows. Newcomers take homes here first | Needs #1925's templates. Players' own houses in it count as any house does |
| **Commercial** | *trade* | builder / hammer | The market phase gathers here instead of at the square. Shopkeepers' stalls are raised here from templates. Travelling merchants and caravans pitch here | The market move works now. Stalls need #1925 |
| **Pasture** | *raise* | herder / shears | Keeps the town's livestock in: fences the edge (from the stores) and gates it, feeds, breeds while there is room, shears and milks. Culls past a head count set by peg | Ties to husbandry and the genome (#316, #54) |
| **Stockpile** | *store* | haulers / none | Ground the haulers treat as the town's stores. District output comes here first. Haulers set down a barrel per kind of good when the stockpile has room | Barrels from the stores. No worker of its own |
| **Workshop quarter** | *make* | builder / hammer | Where the town's workshops go: templated workshops are raised here as the chain readout shows a gap. Station hands' crates are laid out by their stations | Needs #1925. This is how abstract output gives way to real stations (§9) |

**Left out:** quarrying as its own kind (a pit is a quarry), orchards (a woodlot of fruit trees, and the harvest is the
drop), fishing (a later kind if wanted, on a card).

## 7. The pit and its ramp

The pit is the riskiest piece: mobs digging, ramps placed by a mob, fluids, caves and falls. It goes first (§8).

- **Shape:** the painted footprint, dug in benches 1 block deep from the top down. Each bench is the footprint shrunk by
  one ramp lane, so the walls step in as the pit goes down, and the floor of every bench is safe to stand on.
- **The ramp:** a lane 1 wide round the pit's wall, going down 1 block per 4 cells, made of `RampUnit`s, with corner
  units where it turns. The lane is laid on the cells left standing at each bench's edge, so it is never dug out. The
  ramp's material is stairs from the stores, two per ramp, as players craft them. With none, the miners leave a plain
  stair step and the row says "no stairs".
- **The planner** (`rules/district/PitPlan`, pure): footprint and depth in, an ordered list out of cells to dig and
  ramp units to set, top down. JUnit: a 9×9 footprint 6 deep gives a closed spiral; no dug cell sits under a ramp; every
  bench can be reached from the top by the ramp.
- **Light:** a torch or lantern from the stores every 8 cells of ramp and on every fourth bench.
- **Fluids:** a miner who opens water or lava seals it with dug stone and stops that cell. The row says "lava at y 31".
- **Caves:** a cell over a void is filled with stone before anyone stands on it. A breach into a cave is sealed the
  same way. Mobs coming out are a hostile like any other: the miners shelter.
- **Depth:** down to the peg, never under the town column's floor, and never through bedrock or a protected structure.
- **The tool:** pickaxe for stone and ore, shovel for dirt, sand and gravel. A cell the crate's pick can't break
  (harvest tier) is left. The row says "needs a better pick".
- **Ore** goes to the stores with the rest. Satiscraftory's ore scanning and the pack's ore table aren't touched.

## 8. Phases, riskiest first

| # | Phase | Players get | Where | Done when | Size |
| --- | --- | --- | --- | --- | --- |
| D0 | **The district book and painting** | Paint, grow, erase and name districts from the post; see them in the view and the Districts tab | rules `district/Cells`, `DistrictKind`; Commons book in `SettlementData` with a packet; Command `client/DistrictTray`, `DistrictLayer`, the roster tab | JUnit for cells (paint, erase, one district per cell, roads crossing). GameTest: a painted district survives a save and load, and a cell off the town's land is refused | M |
| D1 | **Mine pits with ramps, and the district hand** | Paint a pit and miners dig it with a spiral ramp, taking picks from its crate | rules `PitPlan`; Command `role/work/DistrictHand` (a `Work`), the WORK order on district ground, tool use from the in crate | JUnit for `PitPlan` (§7). GameTest: a 7×7 pit 4 deep is dug with its ramp from stairs and a pick in a crate; a pit with no pick waits and says so; water met is sealed | L |
| D2 | **Woodlots** | Woodcutters fell grown trees and replant | rules `WoodlotPlan`; `DistrictHand` fell job | GameTest: two grown oaks are felled and replanted, a sapling and a player-built log wall are left | M |
| D3 | **Fields** | Farmers till, sow, harvest and resow in season | rules `FieldPlan` (season from the tags); sow job | GameTest: a 5×5 wheat field is sown, grown on and harvested to the out crate; an out-of-season crop lies fallow | M |
| D4 | **Roads from a drawn line** | Draw a road in the view and the gang paves it with ramps on slopes | `RoadWorks` takes a player-drawn route; rules `RoadGrade` (grade to ramp, cut or fill) | JUnit for grades. GameTest: a 20-block line over a 2-block rise is paved with a ramp and charted | M |
| D5 | **Stockpile** | District goods gather in one yard | `Hauler` delivery target; barrel set-down | GameTest: woodlot logs reach the stockpile's barrel before the stores | S |
| D6 | **Commercial** | The market and merchants gather in the commercial district | Commons `DayPlan` market leash; merchant and caravan pitch spot | GameTest: at market phase townsfolk stand in the district, not the square | S |
| D7 | **Pasture** | Herders keep, breed and shear livestock | rules `PasturePlan`; herd job | GameTest: a fenced pasture with four sheep is sheared and breeds to the head count | M |
| D8 | **Residential** | Houses go up as the town needs bedrooms | Commons migration reads lots; builders raise #1925 templates | Code in place, uncompiled (2026-12-08): `role/growth/ResidentialGameTest` (#2450); houses take a lot beside a drawn road, front turned to it, before the spiral (`Sites.roadside`, #2748); a generated settlement's first houses line a street from the hall's door the same way, drawn as its road at founding (`TownPlan`, #2804). GameTest: a town short a bedroom raises a house beside the road through its district and a newcomer moves in | L |
| D9 | **Workshop quarter** | Workshops go up where the chain shows a gap | Chain readout (#753) and #1925 templates | Code in place, uncompiled (2026-12-08): `role/growth/Fittings`, `WorkshopGameTest`; generated settlements' workshops get the same fittings, lids chalked at founding (#2750) | M |
| D10 | **Unloaded yield** | Districts keep producing while nobody is near | Commons day report; later the simulation | JUnit: a woodlot's unloaded yield never passes its tree count | S |

D11, the wider cut of abstract output (§9), is filed beside these.

## 9. Abstract output, minimized (Ian's call, beyond districts)

Today each townsperson's trade makes its goods as a daily figure (`DayReport.produced`), with no station or material
behind it. Ian wants that as small as it can be, and tied to real stations and goods. The direction, filed as D11:

1. A trade whose work has a district (woodcutter, farmer, miner, herder) makes nothing abstract once its town has that
   district. Without one it keeps today's figure until the town paints one, so no town starves on the day this lands
   (rule: never leave a hole).
2. A trade whose work is a station (smith, cook, mason, weaver) makes its goods by working its station through
   `StationHand`, with inputs from the stores, not as a figure. A town without the station has no such output.
3. What stays abstract is what the world has no block for, kept in the table with a reason each.
4. While unloaded, the town yields what its real work made on its last loaded days (D10), never more than its inputs.

**Every trade, real or abstract** (#2453, part 1 built, not compiled). A trade is *real* while the town works it in the
world; then `Settlement.REAL_WORK` (Command `role/work/RealWork`) drops its daily figure and its goods reach the stores
as items, which the market counts. "Worked" means a hand finished a job on the district today or yesterday, or the
district lies unloaded with a rate from its loaded days (D10 yields it). Anyone hired onto a station (the WORK order)
already makes no figure. Station trades and the database economy are part 2 (#2467), landed 2026-12-06: a station
tradesperson nobody hired works a station of their town whose skill is their trade's (`role/work/TradeStations`,
default role `worker` in `command_roles/townsperson.json`), and a real stroke there today stops the trade's figure;
each town sends its worked trades as `realWork`, and the database's seed gives their people no trade. Builder,
mechanic, scribe and butcher keep their duty roles (mender, medic, hauler), so their figures go on unless hired.

| Trade | Good | Now | Real when / why abstract |
|---|---|---|---|
| woodcutter | timber | real with a woodlot | woodlot worked (D2) |
| farmer | grain | real with a field | field worked (D3) |
| miner | ore | real with a pit | pit worked (D1) |
| shepherd | wool | real with a pasture | pasture worked (D7) |
| cook, butcher, salter, preserver | meals, meat, salt, stores | figure unless hired | kitchen stations through `StationHand` (#2467) |
| smith, toolsmith, armorer, weaponsmith, mechanic | ingots, tools, parts | figure unless hired | forge, anvil and Create stations (#2467) |
| builder, fletcher, tailor, dyer, glassblower | furniture, arrow parts, cloth, dyes, glass | figure unless hired | workshop stations (#2467) |
| scribe, cartographer, cleric, brewer | paper, deeds, flasks, drink | figure unless hired | study, shrine and tavern stations (#2467) |
| mason | stone | real with a pit | masons quarry the pit for stone when no road waits to be paved (`quarry_pit`, 2026-12-18) |
| fisher | fish | real with a fishery | fishery worked: a bank beside open water, painted from the post ([townsfolk-jobs.md](../townsfolk-jobs.md)) |
| gardener | produce | real with a garden | garden worked: the player plants it, gardeners pick what is ripe ([townsfolk-jobs.md](../townsfolk-jobs.md)) |
| hunter | hides, meat | real with a hunting ground | hunting ground worked: wild game shot past a pair of each kind ([townsfolk-jobs.md](../townsfolk-jobs.md)) |

## 10. Issues (filed 2026-12-06)

Tracking: [#2441](https://github.com/cybersicilian/exilecraft/issues/2441).

- D0 the district book and painting: [#2442](https://github.com/cybersicilian/exilecraft/issues/2442)
- D1 open pits with a spiral ramp, and the district hand: [#2443](https://github.com/cybersicilian/exilecraft/issues/2443)
- D2 woodlots: [#2444](https://github.com/cybersicilian/exilecraft/issues/2444)
- D3 fields: [#2445](https://github.com/cybersicilian/exilecraft/issues/2445)
- D4 roads from a drawn line: [#2446](https://github.com/cybersicilian/exilecraft/issues/2446)
- D5 stockpiles: [#2447](https://github.com/cybersicilian/exilecraft/issues/2447)
- D6 commercial: [#2448](https://github.com/cybersicilian/exilecraft/issues/2448)
- D7 pastures: [#2449](https://github.com/cybersicilian/exilecraft/issues/2449)
- D8 residential (blocked on #1925): [#2450](https://github.com/cybersicilian/exilecraft/issues/2450)
- D9 workshop quarter (blocked on #1925, #753): [#2451](https://github.com/cybersicilian/exilecraft/issues/2451)
- D10 unloaded yield: [#2452](https://github.com/cybersicilian/exilecraft/issues/2452)
- D11 minimize abstract daily output (§9): [#2453](https://github.com/cybersicilian/exilecraft/issues/2453)

## 11. Decided by default, not asked

- Districts obey the post's sight and land, as plans do.
- One district per cell. A road may cross other districts.
- A district's work never breaks a block a player placed, except a pit's own footprint, which the player painted.
- Repairs and wall plans come before district building work for builders. Alert stops all district work.
- Every kind's tool tag and base times are data (`data/<ns>/exile/districts/*.json`), so other mods can add kinds' tools.
