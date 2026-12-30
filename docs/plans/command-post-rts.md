# The Command Post as the seat of the town (plan)

The Build tray, street plans, citizen crews, Works controls and Goods referrals are covered in [Three Scales of Play](three-scales.md#city-planning).

Ian, 2026-12-02: "We do need to flesh out tower defence options and management - the "RTS" side of town management.
This should intersect somewhat with Anno - I could stay in my command post building up the town, etc."

This plan extends the tower-defence lane ([tower-defence-deepening.md](tower-defence-deepening.md)). That plan makes
the siege a tower-defence game: raiders read the walls and strike the weak side. This one makes the Command Post the
place a player runs the town from, in peace and in war. From the bird's-eye view a player plans walls and buildings,
sets the town's alarm, posts guards, feeds the turrets, puts people to work and reads what the town makes and lacks.
Siblings: [npc-deepening.md](npc-deepening.md) (townsfolk as people) and
[realm-politics-deepening.md](realm-politics-deepening.md) (the CK3 lane, which owns trade between towns).

**The survival rule holds throughout.** The post gives orders. It never makes anything. Every block a plan raises
comes out of the town's stores, carried by a townsperson. Every arrow a turret fires was put in its crate by a hauler
or a player. A town with empty stores can plan, but nothing gets built.

**Built with this plan: phase 0, the plan table** (§5). From the view, a commander picks a block the stores hold and
drags a wall along the ground. The town's builders then raise it from the stores. State words are the same as in the
sibling plan: **reachable** means players meet it in a normal game; **compiled** means it is in the code but nothing in
play calls it, or nothing ships that uses it; **doc** means it is designed only. Every row was checked against the code
on 2026-12-02.

## 1. What the post does today

| Piece | Where | State | Note |
| --- | --- | --- | --- |
| The bird's-eye view: pan, turn, tilt and zoom within the post's range, with a free cursor | Command `client/TacticalScreen`, `TacticalView`, `TacticalInput`; `logic/BirdsEye` | Reachable | The sanctioned screen. A post must stand 12 blocks above the ground, in a Commons command-post room |
| Fog of war: the view shows only what the post sees | `client/FogOfWar`, `logic/SightGrid`, `order/Sight` | Reachable | #523 done, unbuilt: one draped sheet with short skirts dropped; a look passes 3 leaf blocks, so units under a crown show |
| The town's land: a column round the hall, 96 blocks for a hamlet and 32 more a tier, drawn as a gold band (T) | `logic/Territory`, `client/TerritoryLayer`; Commons `town/TownGround` | Reachable | grows with the town's tier (#2977) |
| Orders: move, hold, attack, release, attack-move, patrol, stance, work, volley, shield wall | `order/` (`OrderKind`, `Orders`, `OrderGoal`, `Combat`, `Lookout`) | Reachable | Orders are saved on the mob, so they outlast the view. Every order is checked against sight and land on the server |
| Roles: civilian, mender, hauler, guard, medic, worker, all sheltering from hostiles except the guard | `role/` (`Roles`, `RoleGoal`, `work/*`) | Reachable | One click in the roster changes a role. Starting roles come from `command_roles` data |
| The roster: a table of units in sight (name, role, task, health, distance) and the town line (idle, working, sheltering, repairs, lacks) | `client/RosterPanel`, `net/Sync`, `client/UnitBook` | Reachable | Tab opens it |
| Squads with upkeep, shield wall and volley | `squad/` (`SquadData`, `Payday`, `SquadTowns`), `client/SquadTable` | Reachable | #1049, #1048 |
| Menders: put back what mobs, blasts and fire took, from the stores near the gap | `role/DamageLedger`, `Repairs`, `work/Mender`; mixins on `Level.destroyBlock` and fire | Reachable | #898, #899 and #900 have GameTests |
| Station workers: select people and right-click a station to hire them for a daily wage; they work it with crates | `role/work/StationHand`, `compat/CoreWork`, the WORK order; Commons `town/Employment` | Reachable | #695, closed |
| Haulers: bring loose items home, empty out crates, top up in crates that have a lid sample | `role/work/Hauler`, `compat/CoreWork` | Reachable | #691. This is the ammo road (§2) |
| The town's stores: Core stockpiles and item containers | `compat/CoreStores` (wraps `ExileServices.stockpiles()`) | Reachable | Without Core there are no stores. Menders and medics then wait |
| **The plan table** (this plan, phase 0) | `client/PlanTool`, `post/Planning`, `role/PlanBook` and `GapBook`; rules `command/WallPlan` | Compiled. Reachable after the next build | JUnit passes outside Gradle. `PlanGameTest` hasn't been run |
| The building tab: the town's stockpiles and rooms in the post | #753 | Doc | Folded into phase 6 |
| **Alarm and rally** (phase 2, #1922): the town's alarm (peace, alert, battle) and rally point, the lamps and banner peg in the view, the alarm bell | rules `command/Alarm`; `post/Alarms`, `AlarmBook`, `AlarmBellBlock`; `role/RoleGoal`, `work/*`; Legends `raids/defence/CommandDefence` and `InvasionManager` hooks | Compiled. Reachable after the next build | JUnit `AlarmTest` passes outside Gradle. `AlarmGameTest` hasn't been run |
| **Prep list and weak points** (phase 5, #1908): what the raiders read, shown as arcs and icons over the town, and the ranked list of what the town lacks | rules `defence/Readiness`; `post/Defences` (the hook Legends fills), `post/Readout`, `net/DefenceView`; `client/DefenceLayer`, `PrepList`, `DefenceIcons` | Compiled. Reachable after the next build | JUnit `ReadinessTest` passes outside Gradle. Legends `PostSurveyGameTest` hasn't been run |
| **Turret cards and feeding** (phase 4, #1924): click a turret for its card (priority, hold fire, fed); haulers keep fed turrets' crates in rounds; a dry turret is no gun to the survey | rules `Turrets.Priority`; Core `defense/TurretBlockEntity.Settings`; `client/TurretCard`, `compat/CoreTurrets`, `role/work/Hauler`; Legends `WallSurvey.armed` | Compiled 2026-12-05 | `TurretsTest` passes; `TurretFeedGameTest` written, not run |
| **Battle report** (#2307): foes felled by players, units and the town's works, the town's lost, how long; live in battle, kept after | `post/Battles`, `AlarmBook`, `client/PrepList` | Compiled 2026-12-05 | `CommandingGameTest` checks it, not run |
| **Buildings as plans** (phase 7, #1925): N opens the template tray; a picked template's footprint follows the cursor (R turns it, its door side gold) and a click stamps it; the town's builders level, clear and raise it from the stores like a grown building | `role/growth/Stamps`, `net/StampNetwork`, `client/StampTray`; catalogue `data/exile_command/command_blueprints/stamp/` from `tools/command/stamp_blueprints.py` (storehouse, cottage, smithy, mill) | Written 2026-12-10, not compiled | `StampGameTest` unrun. Copies (call 1, second half, #3188): with the tray out, C then two ground corners boxes a building on the town's ground and the town keeps it as a template (`role/growth/TownTemplates`, blocks only, first in the tray); `CaptureGameTest` unrun |
| **Guard posts and the strategy bar** (#1923): posts and beats set from the view, saved with the town, stood by the town's guards, drafted by its books and raising its safety; a bar of layer toggles with the town's watch figures | `post/Posts`, rules `command/GuardPosts`, `client/WatchTool`, `client/LayerBar`; Commons `Duties`, `Settlement` | Written 2026-12-06, not compiled | GameTests `GuardPostGameTest` unrun |

## 2. What Commons offers the post

| Piece | Where | State | What the post can do with it |
| --- | --- | --- | --- |
| The settlement ledger: people, rooms, market, treasury, safety, mood. A daily step makes goods, feeds the town, draws newcomers and sets the tier | `town/Settlement` (`step` returns a `DayReport`) | Reachable | Read it in the town page (phase 6) |
| Town tiers: Hamlet, Village (6 people), Town (15 people plus a mill and a smithy), City | `economy/Tier`, `Settlement.tier` | Reachable up to Village | **Nothing in the world reports `features`.** They are only saved and loaded, so no town gets past Village. #29 covers tier buildings. The plan table's buildings are the natural place to report them (phase 7) |
| Jobs: each townsperson takes the best-paid job that has a workplace in town | `town/Profession`, `Settlement.step` | Reachable | The market sets jobs. The post doesn't assign them (§4) |
| The watch: the town drafts or stands down guards to keep `guardsWanted` on duty | `town/Duties`, `Settlement.keepWatch` | Reachable | The ledger's watch count. Command's guard role is the body that walks it. Phase 3 joins the two |
| Station hire: only from a Command Post. A hired worker leaves the market and the watch | `town/Employment`, `Settlement.hire`/`release` | Reachable | Already the post's way to put a person to work |
| Five needs and the mood they add up to | `town/Needs`, `Mood` | Reachable | Shown on the town page. Wants and needs belong to the NPC lane |
| The day plan: work, market hour, home, bed | `town/DayPlan` | Reachable | Station hands follow it. Alarm states (phase 2) cut across it |
| The market's open trade: the job nobody does whose goods the town lacks | `Settlement.openTrade` (#1525) | Reachable | One row of the chain readout (phase 6) |
| Migration, roads and transport between towns | `town/Migration`, `Transport`, `Route` | Reachable | Shown, not run, from the post. Trade belongs to the CK3 lane (§7) |
| Room types and their rules (COMMAND_POST, STOREHOUSE, MARKET_HALL, CELL and the rest) | `room/` | Reachable | Off limits to this lane. A building plan names its room type, and Commons' scanner judges the result |
| Builder commissions: a specialist posts a room brief, a player shows them a survey photo, and it pays once per town | `commission/` (`Commission`, `Commissions`, `Survey`) | Reachable | These are briefs for players, not NPC construction. Kept separate (call 2) |

## 3. Defence: options and management

Each option keeps to one verb, reuses what exists and costs real materials. Where a player can already do it by hand,
the post is one road among several: build by hand, plan it from the post, or let MineTorio's construction robots build
it from a blueprint (Ian kept blueprints, #1336).

| Option | Verb | How it works | Reuses | Phase |
| --- | --- | --- | --- | --- |
| **Walls as plans** | *plan* | Pick a block the stores hold, drag a line, and set the height (1 to 6). Builders raise it course by course, repairs first. A spot that gets filled some other way is struck off | Mender, `CoreStores`, sight and land checks | 0 (built) |
| **Defence pieces as plans** | *plan* | Doors, gates, stairs, slabs, fences, coping, turrets, the alarm bell. Each is planned with its facing, and a builder carries the item out and sets it. Block entities only from a tag (`#exile_command:plannable_pieces`) | `PlanBook`; the mender's two-part block code | 1 |
| **Alarm: peace, alert, battle** | *rally* | One click on the alarm peg (or ringing the alarm bell, #556) sets the town's state. The herald sets **alert** and the first wave sets **battle**. Victory or dawn returns to **peace**. Each role reads the state (table below) | `RoleGoal` sheltering; Legends herald and wave hooks | 2 |
| **Rally point** | *rally* | One flag per town, planted from the view. In battle, civilians shelter there if it is a roofed room, or at home if not. Squads without orders form up on it | `work/Shelter`; `Formation` | 2 |
| **Guard posts and patrol routes** | *watch* | Click spots on the wall to post a guard there. Patrol routes are drawn as a path. Both are saved with the town, not the mob, so a guard who falls is replaced by the next one drafted. The ledger's `guardsWanted` says how many stand | `Duties`, `work/Guard`, PATROL orders | 3 |
| **Turret cards** | *aim* | Click a turret in the view for a small card: its ammo icon and count, power, a target priority (raiders first, nearest, fliers first, strongest) and on/off. Fewest clicks: the card opens where you click | Core `defense/TurretBlockEntity`; rules `Turrets` | 4 |
| **Ammo and repair logistics** | *feed* | A container touching a turret is the turret's crate. The card's "keep stocked" sets its lid sample, and haulers top it up from the stores. In alert, haulers feed turrets before anything else | `Hauler` lid samples (#691); `AmmoRefill` | 4 |
| **Weak points and the prep list** | *prepare* | After a herald, the post opens a list: the side the wave will strike and why (open roles: "breachers: 3 doors on the east"), dry turrets, repairs waiting and what they lack, guards on watch against wanted, rally point set or not. Each line is an icon and a number. Click a line to look at its spot. The weak-points layer colours the eight stretches | rules `defence/` (`Front`, `WeakPoints`, `Approach`); Legends `WallSurvey` | 5 |

How roles behave in each alarm state (the default, recorded in §6, call 4):

| Role | Peace | Alert (herald heard) | Battle (a wave is in) |
| --- | --- | --- | --- |
| Civilian | Own day | Own day, staying near home | Shelters at the rally point or at home |
| Worker | At the station | At the station | Shelters |
| Mender | Repairs, then plans | Wall plans and wall repairs first | Holds until no hostile is within 12 blocks of the gap |
| Hauler | Loose items, crates | Crates first (turret crates once #1924 marks them) | Crates only, nothing loose |
| Guard | Home to centre; a posted guard walks its post's beat | Rally point to centre; a posted guard walks its beat (#1923) | Holds the bell that rang, else the rally point, and fights |
| Medic | Tends the hurt | Tends the hurt | Tends the hurt behind the walls |

## 4. The Anno side: building up the town from the post

| Piece | Verb | How it works | Reuses | Phase |
| --- | --- | --- | --- | --- |
| **Buildings as plans** | *build* | A building plan is a template: a room's blocks with their states, and the room type it should become. Stamp it in the view, turn it, place it. Builders raise it from the stores, blocks first and then the fittings. When Commons' scanner finds the room, the town counts it | `PlanBook` (states and two-part blocks from phase 1); Commons room scanner | 7 |
| **Put people to work** | *assign* | Built. The roster's role column sets what a person does when not ordered, and selecting people and right-clicking a station hires them. The town page adds who works where, so an idle station is seen | `Employment`, `StationHand`, the WORK order | built; 6 |
| **Production chains** | *read* | A table in the town page, one row per good: icon, made per day, used per day, days of stock, the people making it, and the gap (`openTrade`, #1525) | `Settlement.daysOfStock`, `target`, `DayReport.produced`, `Profession.inputs` | 6 |
| **The town page** | *read* | The town ledger as a panel in the post, as a drawn page: treasury, people, mood, safety, tier and what the next tier needs, rooms, and the stores' contents. This is #753 | `Settlement`; `CoreStores.contents`; the hall's `TownLedgerBlock` (read only) | 6 |
| **Tiers that open buildings** | *grow* | Town tiers already need people and features (mill, smithy, train station, powered workshop). A building plan whose room holds the feature's work block reports that feature, and the next tier opens its templates | `Tier`, `Settlement.features` (wiring in Commons `world/`) | 7 |
| **Resident advancement** | *advance* | Ian's call (call 3). The default keeps people as they are: a worker's trade level is their advancement, and the town's tier is the town's | `Profession` level, `Needs` | — |

The post never assigns a job against the market. Commons picks jobs by pay. Overriding that from the post would
mean two economies. To get more of a good, a player hires a station worker, builds the workplace the market lacks
(the chain readout says which), or raises the pay through trade.

## 5. Phase 0, built: the plan table

Phase 0 makes "stay in the post and build up the town" true end to end for one thing: walls.

- **In the view**, C opens a wooden tray along the bottom of the screen. It holds the blocks the stores within 64
  blocks of the post have, up to twelve, most stocked first. Each is an item icon on parchment with its count, and the
  last peg sets the wall's height. Pick a block, then drag on the ground. A blue outline shows the wall standing on
  the ground. Let go and it is planned. Shift-drag clears plans along the line. Right-click or Esc puts the block
  down. Planned spots show as gold outlines whether the tray is open or not.
- **On the server**, `Planning.wall` walks the line's columns (`WallPlan.line`, 4-connected, so a diagonal wall has
  no corner gaps; 48 columns at most). It plans each column from the ground up. Only ground the commander can see,
  inside the town's land, takes a plan. That is the same check every order passes.
- **The plan book** (`PlanBook`) is saved with the dimension and shared by every commander, so a plan outlasts the
  view. It refuses new plans when full (2048) and never drops old ones. Since phase 1 (#1921) any block a walker
  bumps into or stands on can be planned in its states (stairs, slabs, fences, panes, gates, coping). A door is planned
  by its lower half and its top comes with it from one item. A block entity is planned only when
  `#exile_command:plannable_pieces` names it (Core's turrets, the listening drum, the alarm bell).
- **Turning** (phase 1): the tray's turn peg, or R while a block is picked, turns pieces a quarter at a time. A piece
  starts across the line it is dragged along (`rules/command/Facing`), so a gate in a north-south wall opens through
  it. A door is one piece a column, whatever the height peg says.
- **The builders** (the mender role) raise plans after repairs. A builder fetches the block from the store nearest
  the plan's cell, carries it in hand and sets it. The roster shows **Building**. A plan whose block the stores lack
  waits. The builder shows **Waiting for materials**, and the town line lists the block under what the stores lack,
  next to **To build**.
- `GapBook` holds what the damage ledger and the plan book share: the gap record, the stores box, the lacking count
  and saving. `DamageLedger` keeps its name, tags and behaviour.

Known limits: the preview finds the ground with the client's heightmap, which counts leaves, so under a canopy it can sit higher
than the server's plan. The tray counts stores within 64 blocks of the post, and a builder looks within 64 blocks of
each plan's cell (32 until 2026-12-17), so a plan far out on the other side of the post can still wait, and the town line says so.

## 6. Mechanics mapped: keep, merge or cut

| Mechanic | From | Verdict | Why (the one verb) |
| --- | --- | --- | --- |
| Blueprint mode: plan before you can pay | Anno 1800 | **Keep** (built) | Plans wait for materials: *plan* |
| Building costs paid at once from a global pool | Anno | **Cut** | Builders carry each block from the stores near it (survival rule) |
| Production chains with a statistics screen | Anno | **Keep** | The chain readout: *read* |
| Population tiers that advance when needs are met | Anno | **Merge** (call 3) | Town tiers plus trade levels. No class per person |
| Needs and attractiveness | Anno | **Merge** | Commons `Needs`, mood and safety already exist |
| Island fertilities | Anno | **Merge** | `Settlement.biomes` and the regional market already do this |
| Trade routes with ships | Anno | **Seam** | The CK3 lane's `TownTrade` (§7) |
| Influence and territory | Anno | **Merge** | #524 and #29 (land grows with the town) |
| Specialist item slots | Anno | **Cut** | Commons specialists and their shops already exist |
| Expeditions | Anno | **Cut** | Exile AI's questlines |
| Villagers repair and build | Age of Empires | **Keep** (built) | Menders as builders |
| Town bell sends villagers in | Age of Empires | **Keep** | Alarm states: *rally* |
| Gates only your own people open | Age of Empires | **Merge** | Doors in plans (phase 1). Raiders already treat doors as soft |
| Garrisoning buildings | Age of Empires | **Merge** | Shelter and guard posts |
| Control groups, attack-move, patrol, stances | StarCraft, Age of Empires | **Keep** (built) | Squads and orders |
| Rally points | StarCraft | **Keep** | One flag per town |
| Build queue and worker priority | Age of Empires, RimWorld | **Keep** (built) | Repairs first, then plans. Alert puts wall plans first |
| Work priorities grid | RimWorld | **Cut** | Roles are one column. The market sets jobs |
| Tech tree | RTS games in general | **Cut** | The pack's acts and skills are the progression |
| Blacksmith upgrades for units | Age of Empires | **Cut** | Gear is Tinkers' and prefabs (rule 7) |
| Supply cap | StarCraft | **Merge** | Bedrooms and population |
| Gather orders (send villagers to the wood) | Age of Empires | **Reversed (Ian, 2026-12-06): districts** | Not orders: the player paints districts and the trade's own people work them for real ([districts.md](districts.md), #2441) |
| Minimap | RTS games in general | **Merge** | The view and the town-edge layer. Held maps exist |
| Turret targeting priorities | Tower-defence games | **Keep** | Turret cards: *aim* |
| Ammo supply lines | Factorio | **Keep** | Haulers feed turret crates: *feed* |
| A prep phase between waves | Tower-defence games | **Keep** | The herald's day and the prep list: *prepare* |

## 7. Seams with the other lanes

- **Trade (the CK3 lane).** `economy/trade/TownTrade` moves each day's surplus along links, with tolls from
  `rules/realm/trade/TradeLaw` and a credit tab. The post may later show its town's trade and set its standing
  orders: what to keep and what to send, by good. Built (#1926): the read API is `TownLinks.linksOf` and
  `TownLinks.flowsOf` (the last day's hauls) with `Settlement.keeps`, and the setter is `Settlement.setKeep`.
  `TownTrade.Stall` carries the keep level, so a town sells only what it holds above its target and its keep level.
  The database's trade (`econ::trade`) honours it too: the level rides the snapshot's market rows to `econ_market.keep`.
  The post's page is `client/TradePage` (M, or the strategy bar's barrel) over `net/TradeNetwork` and `compat/CommonsTrade`.
- **Townsfolk as people (the NPC lane).** Wants, ageing, word of mouth and relationships are theirs. The post
  shows a person's needs and mood (read only) and gives orders and roles. If call 3 picks Anno-style classes, the
  advancement rule lives in the NPC lane's `Townsperson`, and the post only shows it.
- **Tower defence (the sibling plan).** Phase 5 here is phase 3 there (one issue). The prep list reads the same
  `Front`s the muster reads. Turret cards (phase 4) also fix that plan's "the survey counts a turret with no ammo".
- **Rooms and the world (the crime session).** A building plan's room is judged by Commons' scanner. Reporting tier
  features from a finished room is a wiring step in `world/SettlementData` (§10).

## 8. Phases, riskiest first

Rules go in `libs/exile-rules` with JUnit tests. Wiring goes in Command, with a GameTest where the behaviour happens
in the world.

| # | Phase | Value to players (mostly multiplayer) | Where | Done when | Size |
| --- | --- | --- | --- | --- | --- |
| 0 | **The plan table** (built) | Plan a wall from the post and the town raises it from its stores | §5 | `WallPlanTest` passes (it does); `PlanGameTest` passes: three planned blocks are raised from a barrel, and a plan with no stock waits and shows as lacking | M |
| 1 | **Pieces with states** (built, #1921; GameTests in `role/PiecesGameTest`, not yet run) | Doors, gates, stairs, slabs, fences, panes and coping can be planned, turned to face the right way. Turrets and bells come from a tag | `PlanBook.plannable` widened; the tray gets a turn peg (R); `Mender.place` sets two-part blocks and lets connected blocks update; a pure `rules/command/Facing` | GameTests: a planned oak door is raised as both halves from one door item; stairs keep their facing; a fence joins its neighbours; a planned turret from the tag is set with its block entity | M |
| 2 | **Alarm and rally** | One click puts every role in a fight footing; the herald does it for you | `post/Alarm` (saved per town); `RoleGoal` reads it; Legends herald and wave hooks; a peg in the view; the bell block from #556 | GameTests: alert sends a guard to a post; battle sends a civilian to the rally room; victory returns them to work. JUnit for the state table | M |
| 3 | **Guard posts and patrols** | The walls are walked without the commander's attention | Posts and routes saved with the town (`role/Watch`); `Guard` walks them; `Duties.guardsWanted` drafts the bodies | GameTests: a posted guard returns to its post after a fight; a fallen guard's post is taken by the next drafted | M |
| 4 | **Turret cards and ammo** | Turrets are aimed and kept fed with no trips to them | `client/TurretCard`; Core `defense/` priority field; `Hauler` treats a turret's crate as an in crate | GameTests: a hauler stocks a turret's crate from a barrel; "fliers first" shoots a phantom before a zombie; a dry turret isn't counted by `WallSurvey` | M |
| 5 | **Prep list and weak points** | After a herald, the post tells the town what to do before night, and shows it on the map | rules `defence/Readiness` (pure: fronts and counts in, ranked lines out); `client/WeakPointsLayer`; one packet | JUnit: a town with a dry turret and an open east wall ranks those first. GameTest: the packet carries eight fronts | M |
| 6 | **The town page and the chain readout** (#753) | Everything about the town on one drawn page, from the post | Commons `town/ChainReadout` (pure); `client/TownPage`; one packet from `Sync` | JUnit: a town with bread made and none eaten shows a surplus, and a town lacking cloth shows the open trade. A GameTest checks the packet lists the town's stations and who works them | M |
| 7 | **Buildings as plans** | Stamp a house, a storehouse or a guardhouse from the post. Rooms that hold a mill or a smithy open the Town tier | Templates in `data/<ns>/command_blueprints/*.json` with a structure file; `PlanBook` takes a template; Commons reports features (wiring) | GameTest: a 5×5 storehouse template is raised from barrels and Commons types the room; a smithy room reports the feature and the town passes Village at 15 people | L |
| 8 | **Trade orders from the post** (built, #1926) | Set what the town keeps and sends without riding to the hall | `client/TradePage` over Commons' read API and `Settlement.setKeep` | JUnit `TownTradeTest`, the rules crate's `a_keep_level_holds_back_what_the_road_would_take`, and GameTest `TradeKeepGameTest`: a keep level set changes the next day's flow | S |

Order: phase 1 is the biggest unknown (block states, two-part blocks, connected shapes, block entities placed by a
mob). Phases 4 and 7 build on it. Phase 2 touches every role, so it goes before the pieces that lean on it (3 and 5).
Phase 6 only reads, so it can run beside any of them.

## 9. Calls for Ian

Only choices that are his. Each has a default.

| # | Call | Options | Default (recommended) |
| --- | --- | --- | --- |
| 1 | Where do building templates come from? | (a) a pack catalogue, drawn in vanilla style; (b) copy a building the players built, by surveying it; (c) both | **(c)**, catalogue first. Copying makes good builders' work reusable. Default kept 2026-12-10: the catalogue is built (#1925), and copies (#3188) |
| 2 | Does a room the townsfolk raised from the post pay a builder's commission? | (a) no, commissions reward the player's own building; (b) yes, the town is paid | **(a)**. Commissions stay a player's craft |
| 3 | Anno-style classes for residents (labourer, freeholder, burgher) whose met needs advance them? | (a) no, the town tier and each worker's trade level are the advancement; (b) yes, in the NPC lane's `Townsperson` | **(a)**. It is lean and already built. (b) would be a second economy of needs |
| 4 | Alarm states: does the herald set them? | (a) the herald sets alert, the first wave sets battle, victory or dawn sets peace, and a commander can override; (b) commanders only | **(a)**. Fewer clicks, and players still get the last word |
| 5 | Do plans hold their blocks in the stores so nobody else takes them? | (a) no, first come first served; (b) yes, planned blocks are set aside | **(a)**. The town line already says what is lacking |
| 6 | Formation shapes for a move order | (a) keep the square a move spreads into and the shield wall's line; (b) add a line and a column, stepped from a peg in the view | **Ian, 2026-12-05:** neither. Draw the formation freehand in the view and it snaps to a shape (line, arc, ring, wedge, column) or stays freehand, one slot per unit. [#2366](https://github.com/cybersicilian/exilecraft/issues/2366) |

Decided by sensible default and recorded here, not asked:

- Plans obey the post's sight and land, like every order. Nobody plans the far side of a hill.
- Repairs come before plans. Alert puts wall plans first.
- The tray offers what the stores hold. A block the stores lack can't be picked, but plans waiting on one stay
  planned.
- One plan book per dimension, shared by every commander and every post in it.

## 10. Issues (filed 2026-12-02)

**C0. The plan table: walls from the post, raised from the stores** [#1930](https://github.com/cybersicilian/exilecraft/issues/1930) (this round; file it closed with the commit)
- What: a C tray in the post's view; drag a wall; builders raise it from the stores; the roster shows Building.
- Done when: `PlanGameTest` passes in a GameTest run, and a wall dragged in the client is raised by a builder.

**C1. Plan pieces with states: doors, stairs, fences, and tagged block entities** [#1921](https://github.com/cybersicilian/exilecraft/issues/1921)
- What: widen `PlanBook.plannable` to states with facing, half and connections. Add a turn peg. Set two-part blocks
  from one item. Add `#exile_command:plannable_pieces` for block entities that are safe to place (turrets, the bell).
- Why: walls without gates and stairs can't be lived in. Turrets are the point of the plan table in a siege.
- Where: `role/PlanBook`, `role/work/Mender`, `client/PlanTool`, `post/Planning`; a `rules/command/Facing` with JUnit.
- Done when: the four GameTests in §8 phase 1 pass.

**C2. Alarm states and the rally point** [#1922](https://github.com/cybersicilian/exilecraft/issues/1922)
- What: a town alarm (peace, alert, battle), set from a peg in the view, by the bell, by the herald and by the first
  wave. Each role reads it (the table in §3). One rally flag per town.
- Where: `post/Alarm` (new), `role/RoleGoal`, `work/*`; a hook in Legends `raids/invasion/InvasionManager`.
- Done when: the three GameTests in §8 phase 2 pass. Call 4 is answered or its default is kept.
- Built 2026-12-03: the default of call 4 is kept. The view's head-right lamps set the alarm (battle rings the bell
  nearest the post); the banner peg plants the rally point (a roof clicked from above puts it on the room's floor).
  Dawn steps a battle down to alert while a herald's word stands, else to peace; a battle with no hostile in the town
  for a minute ends. A guard who sees an invader runs to the nearest bell. Bands don't move the alarm yet.

**C3. Guard posts and patrol routes saved with the town** [#1923](https://github.com/cybersicilian/exilecraft/issues/1923)
- What: posts and routes the commander sets from the view, stood by as many guards as `Duties` wants on watch.
- Where: `role/Watch` (new), `work/Guard`; Commons `town/Duties` (read).
- Done when: the two GameTests in §8 phase 3 pass.
- Built 2026-12-06 (written, not compiled: Ian's no-build rule of 2026-12-05). How it plays:
  - **Setting posts.** The strategy bar (bottom left) holds the layers (town edge T, weak points L, guard posts G) and
    the posts tool (the stand). With the tool up, a click on the ground or a wall top sets a post (a guard stands on
    top of the block clicked); click a post to pick it, shift-click to lengthen its beat (up to 6 spots, walked out and
    back), right-click a post to take it up, or the picked post with a beat to make it stand still. Esc puts it down.
    A prep-list row "posts with nobody on them" looks at the first and picks the tool up. Up to 12 posts per town.
  - **Who stands them.** Posts are saved with the town in the `AlarmBook`, not on the guard. Every 5 s each town with
    posts works out who stands which (exile-rules `GuardPosts.assign`): a guard keeps its post; an empty post takes the
    nearest free guard; while a wave is coming the posts facing the side it musters on fill first (the last survey's
    strike side). A guard under a direct order is left out. Left-over guards walk the town's usual beat.
  - **The guard.** A posted guard walks its post's beat in peace and under an alert, holds the post itself in battle,
    fights what comes within 20 blocks of the post and no further (it doesn't chase a foe off its wall), and goes back
    after. It shows as "On a guard post" in the roster.
  - **The town's books (city management).** Each post wants a guard: Commons' `Duties.guardsWanted(people, guardhouses,
    posts)` drafts for them at the next day's watch, never more than a third of the town, so standing posts costs hands
    at the stations. Each manned post adds 3 to the town's safety (within the guards' cap of 25 with the golems), which
    feeds every resident's safety need and mood. The bar shows guards on watch against wanted, posts manned against set,
    and the safety figure, coloured.
  - **The layer.** Each post is a helmet where a guard stands it or an empty stand where nobody does, its beat a dotted
    walk, and round a manned post the 16-block ring its guard watches, so gaps in the watch show at a glance.
  - Sensible defaults (not asked): posts cap at 12 and beats at 6 spots; a third of the town at most is drafted for
    posts; a manned post is worth 3 safety; posts are filled toward the strike side.

**C4. Turret cards: priority, ammo crates fed by haulers** [#1924](https://github.com/cybersicilian/exilecraft/issues/1924)
- What: click a turret for its card. Priority and on/off are saved on the turret. "Keep stocked" sets its crate's
  lid sample, so haulers feed it (alert: first). `WallSurvey` counts only turrets with ammo or power.
- Where: Core `defense/TurretBlockEntity`; Command `client/TurretCard`, `work/Hauler`; Legends `WallSurvey`.
- Done when: the three GameTests in §8 phase 4 pass.

- Built 2026-12-05: priorities invaders, nearest, fliers, strongest (exile-rules `Turrets.Priority`, JUnit); hold fire;
  fed (a new turret is fed). The card is drawn over the clicked turret on a thread (`client/TurretCard`). Haulers top a
  fed turret's first touching container from 32 up to 64 rounds before any work crate. `WallSurvey.armed` drops dry Core
  turrets from the raiders' gun count. GameTests: `TurretFeedGameTest` (fed and unfed), `WallSurveyGameTest` (a dry
  turret is no gun); "fliers first shoots a phantom before a zombie" is covered by `TurretsTest`, not a GameTest.

**C5. The prep list and the weak-points layer** [#1908](https://github.com/cybersicilian/exilecraft/issues/1908) (same issue as tower-defence P3)
- What: after a herald, a ranked list in the post and a layer on the map, both from the fronts the muster reads.
- Where: rules `defence/Readiness`; Command `client/WeakPointsLayer`, `client/PrepList`; one packet.
- Done when: JUnit and the GameTest in §8 phase 5 pass.
- Built 2026-12-03: the list shows before a herald too (every wall answer, ticked where met) and adds dry turrets
  (Core turrets whose touching containers hold no rounds), gaps, guards against the town's books and the rally point.
  L toggles the layer. Sea walls, floors and sorties show as "?" until something reads them.

**C6. The town page in the post, with the chain readout** [#753](https://github.com/cybersicilian/exilecraft/issues/753) (absorbs #753)
- What: a drawn town page with the treasury, people, mood, safety, tier and next tier, rooms and stores. A goods
  table (made, used, stock, makers, open trade). The town's stations and who works them, so an idle one shows.
- Where: Commons `town/ChainReadout` (pure, JUnit); Command `client/TownPage`, one packet from `Sync`.
- Done when: the JUnit and GameTest in §8 phase 6 pass. #753 is closed.

**C7. Buildings as plans, and rooms that report tier features** [#1925](https://github.com/cybersicilian/exilecraft/issues/1925)
- What: templates (a structure plus a room type) stamped from the view and raised from the stores. A finished room
  holding a feature's work block reports the feature (mill, smithy, train station, powered workshop).
- Why: today nothing reports features, so no town passes Village (#29).
- Where: Command `post/Blueprints`, `role/PlanBook`; data `command_blueprints`; Commons `world/SettlementData`
  (wiring, the crime session's file).
- Done when: the GameTests in §8 phase 7 pass. Call 1 is answered.

**C8. Trade orders from the post** [#1926](https://github.com/cybersicilian/exilecraft/issues/1926) (built)
- Done when: a keep level set in the post changes the next day's `TownTrade` flow.

## 11. Wiring left in other sessions' files

Nothing this round needs another session's file. For later phases:

- **Commons `world/SettlementData`** (crime session): report `Settlement.features` from scanned rooms (C7). No code
  reports them today.
- **Commons `economy/trade/`** (the CK3 lane): a read API for a town's links, flows and keep levels, and a setter for
  keep levels (C8): done 2026-12-09 (#1926), as above in §7.
- **Legends `raids/invasion/InvasionManager`**: done 2026-12-03 (the herald sets alert, each wave battle, the end and a
  lapsed herald peace). The nightly bands (`RaidManager`) don't move the alarm yet.

## 12. The whole loop, checked (2026-12-05)

Ian, 2026-12-05: "Round out base defense and rts components." Every promise in this plan, its sibling
[tower-defence-deepening.md](tower-defence-deepening.md), [invasions-and-defense.md](../invasions-and-defense.md),
[invasions-and-command.md](../invasions-and-command.md), [ammo-and-turrets.md](../ammo-and-turrets.md) and
[warfare.md](../warfare.md), checked against the code on 2026-12-05 and set against the loop: threats arrive, the
town builds its defences, the post commands its people, and the post shows what came of it. **Landed** means built
this round and compiled through `tools/game-slot/build.py`; the GameTests named are written, not run (Ian runs them).

| Loop step | Piece | Promised in | State | Issue |
| --- | --- | --- | --- | --- |
| Threats | Invasions: herald, waves, bar, leaders, six rosters | invasions-and-command §1, invasions-and-defense | Reachable | #557 (rosters 2-13) |
| Threats | Raider roles on any mob, shared with the bands | tower-defence P1 | Reachable (GameTests unrun) | #1906 closed; bombards in #1913 |
| Threats | The muster reads the walls; the herald names the roles | tower-defence P0 | Reachable (GameTests unrun) | #1929 |
| Threats | **Nightly bands muster on the town's least-ready side** (a biter band where the fewest guns reach) | tower-defence P6 | **Landed**: exile-rules `Approach.weakest` (JUnit in `MusterTest`), Legends `raids/defence/BandMuster` | #1911 |
| Threats | **Nightly bands move the alarm**: the horn sets battle, the band gone stands the town down | §11 here ("bands don't move the alarm yet") | **Landed**: `BandMuster.arrived`/`gone` from `RaidManager`; the band's bearing and roles reach the post's survey (`RaidData.Active.musterAngle`, `roles`) | #1946 item 1, #1911 |
| Threats | Realm sieges played on screen | tower-defence P5 | Doc; needs the CK3 lane's trigger | #1910 |
| Threats | War engines (bombards) and crews | tower-defence P8 | Doc | #1913 |
| Defences | Walls planned from the post, raised from the stores | §5 | Reachable (in-client unverified) | #1930 |
| Defences | Doors, stairs, fences and turrets in plans | C1 | Doc | #1921 |
| Defences | Coping, listening drum, bound chest, alarm bell | tower-defence P2, #556 | Reachable | #1907 |
| Defences | Pitch arrows, storm lens, damper, spotter's glass | invasions-and-defense § New pieces | Doc | #556 |
| Defences | Killing grounds (traps on a stretch) and lures (a rung bell turns the next wave) | tower-defence P7 | **Landed 2026-12-09**, unbuilt: `Front.traps` from Legends `WallSurvey`; a bell a player rings (hand, arrow, wire) lures the invasion's next wave (`Defences.Lure`) | #1912 |
| Defences | Turrets: arrow, coin, CBC fire control | ammo-and-turrets | Reachable | #477 (CBC pack run), #478 (gun turret) |
| Defences | **Turret cards**: whom it shoots first (invaders, nearest, fliers, strongest), hold fire, fed or not | C4 | **Landed**: exile-rules `Turrets.Priority` (JUnit), Core `TurretBlockEntity.Settings` (saved, travels on the item), Command `client/TurretCard`, `SetTurret` | #1924 |
| Defences | **Ammo supply**: haulers keep a fed turret's crate in rounds from the stores, before any work crate; a new turret is fed | C4, ammo-and-turrets | **Landed**: `role/work/Hauler` (FEED trip), `compat/CoreTurrets`; `TurretFeedGameTest` | #1924 |
| Defences | **A dry turret is no gun** to the raiders' survey | tower-defence §3 gap, C4 | **Landed**: Legends `WallSurvey.armed`; `WallSurveyGameTest` extended | #1924 |
| Defences | Superb Warfare towers don't read the ammo stores | warfare.md, Known limits | Known limit, kept (they run on FE or shells by hand) | #610 |
| Defences | MineTorio robots and menders share one repair list | tower-defence P6 | **Landed 2026-12-09**, unbuilt: Core `api/RepairCrews`, Compat `minetorio/RobotRepairs` (a promised ghost is the robots'), Command `compat/CoreRepairs` in `role/work/Mender` (skips a taken gap, promises the ghost of one it takes) | #1911 |
| Command | Selection, orders, attack-move, patrol, stances, volley, shield wall, squads with upkeep | invasions-and-command § RTS | Reachable | — |
| Command | Alarm (peace, alert, battle), rally point, the bell | C2 | Reachable | #1922 closed |
| Command | Guard posts and patrol routes saved with the town, drafted from the town's books, raising its safety | C3 | **Built 2026-12-06**, unbuilt and GameTests unrun: `post/Posts`, rules `GuardPosts` (JUnit), `client/WatchTool`, `client/LayerBar` | #1923 |
| Command | Formations: a square for a move, a line for the shield wall; drawn formations next | invasions-and-command | Reachable; Ian chose freehand drawing that snaps to shapes (§9, call 6) | #2366 |
| Command | Fog on rough terrain (draped sheet, leaves pass 3); the town's land growing | invasions-and-command | Fog landed unbuilt; land growth open | #523, #524 |
| Results | Kill bar, Chronicle lines, victory flag | invasions-and-command §1 | Reachable | — |
| Results | Prep list and weak-points layer | C5 | Reachable | #1908 closed |
| Results | The listening drum counts as the sappers' answer; sea walls, floors and sorties read (not "?") | #1946 items 2 and 3 | **Landed 2026-12-09**, unbuilt: `Front.heard` (EdgeWalk, `WallSurvey` asks `ListeningDrums.watched`), a drum that hears rings the nearest bell (`CommandDefence.dug`); Legends `raids/defence/OffWall` counts open landings, bare ground round the goal and outranged stand-offs into `Defences.Survey`; `ReadinessTest`, `EdgeWalkTest`, `WallSurveyGameTest` | #1946 |
| Results | **Battle report**: foes felled (by players, units, the town's works), the town's own lost, how long; live in battle, kept after | new this round | **Landed**: `post/Battles`, `PrepList` strip; `CommandingGameTest` checks it | #2307 |
| Results | Aftermath: standard-bearer, war banner, sack into relief, bigger repeats | tower-defence P4 | Doc | #1909 |
| Results | Town page and chain readout | C6 | Doc | #753 |
| Upkeep | Buildings as plans; trade orders from the post | C7, C8 | C7 written 2026-12-10 (catalogue templates stamped from the post, unbuilt); C8 built | #1925, #1926 |

**How the landed pieces play.**

- **Turret cards.** In the post's view, click a turret (no unit in front of it) and its card stands over it on a
  thread: the turret with its rounds (red when dry; click looks at it), whom it shoots first (click steps on,
  right-click steps back: invaders, nearest, fliers, strongest), its lamp (lit while it fires; click to hold fire) and
  the feed barrel (ticked while haulers keep it stocked). Esc or a click elsewhere shuts it. A turret another mod made
  shows its card greyed. The server checks the commander sees the turret from the post, like every order.
- **Feeding.** A fed turret with fewer than 32 rounds in reach has the first container touching it topped up to 64
  by the nearest hauler, with the round it already holds most of, else any round it takes from the stores. Under an
  alert or a battle haulers do this before anything else, since it is one of their crates. If the only rounds in reach
  were the crate's own (it stands among the stores), the hauler puts them back and leaves it a minute.
- **Bands.** A band's leader and raiders muster 48 blocks out on the side their roles pull hardest toward (the same
  pull an invasion's later waves use), else on the side they drew. The horn puts the town's posts at battle, and the
  band's end steps them down (to alert while a herald's word stands).
- **The battle report.** Two rows under the prep list: a sword and the foes felled, a skull and the town's lost, the
  time (a red blink while it runs); then a head, a helmet and a turret with who felled how many. It starts when the
  alarm goes to battle and is kept when it steps down; a restart mid-battle starts a fresh count at the next death.

**Decided by sensible default this round** (recorded here, not asked): a new turret is fed (fewer clicks); a card
travels with the turret's item; the raiders' survey counts other mods' turrets as guns, since it can't count their
rounds; the battle report counts any hostile or invader felled in the town, not only those of an invasion.

**Ian's cards, 2026-12-05.** Next pieces: all four, in this order: guard posts (#1923), killing grounds and lures
(#1912), the aftermath (#1909), doors and turrets in plans (#1921). Formations: drawn freehand, snapped to shapes
(#2366). Player sieges: off screen for now. MineTorio robots: blueprints back, as already built (#1336).
