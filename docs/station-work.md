# Station workers

Ian, 2026-11-29: "What I refer to as diegetic tasks - I would love to be able to assign townspeople to do for me, and
have input and output inventories that could be automated with hauler folk or other systems like Create, etc."

The diegetic tasks are the stations worked by hand in the world rather than through a menu (`vanilla-rework.md`,
`feedback.md`): load the kiln through its hatch, pump the blast furnace's bellows, crank the grindstone, set parts on
the fletching table, lay a recipe out on the stump. This design lets a townsperson do that work for you, paid a wage.
**Work Crates** beside the station hold what goes in and what comes out, so haulers and Create can keep it running.

## Ian's calls (2026-11-29)

| Question | Call |
| --- | --- |
| How a townsperson is assigned | **Only from the Command Post.** Select units in the view and right-click a station. |
| What they want for it | **A daily coin wage.** |
| Where inputs and outputs live | **A Work Crate chalked "in" or "out"**, fed and emptied by haulers and Create. |
| Stations in the first pass | **All four groups:** kilns (pit and built), the blast furnace, the grindstone and fletching table, and the crafting stations. |

Defaults applied (not Ian's calls, change freely): the wage goes into the town's treasury; three unpaid days in a row
and the worker quits; work trains the worker's skill, never the employer's; a crate serves the station it touches.

## The pieces

Each piece plugs into a system that already exists, with each mod keeping its own job:

| Piece | Mod | Built on |
| --- | --- | --- |
| **Workable stations**: one contract for a station's hand verbs, used by players and workers alike | Exile Core `work/` | The stations' own `useItemOn`/`useWithoutItem` handlers, `worktop/Worktop` |
| **Work Crate**: the input and output block | Exile Core `work/` | Item handler (Create funnels and chutes), `Worktop` for the lid sample |
| **Worker role**: the autopilot that works a station | Exile Command `role/work/` | `RoleKind`, `Work`, `RoleGoal`, the post's orders and roster |
| **Employment and wages** | Exile Commons `town/` | `Duties` (leaving the job choice), `FolkDay` (the leash), `Coins`, the town treasury, profession levels |
| **Haulers stock and empty crates** | Exile Command `role/work/Hauler` | `CoreStores.put` and take |

### 1. Workable stations (Exile Core)

Every hand-worked station implements one contract (built in #687). The station's own click handlers call it with
`Worker.of(player)`, so a worker and a player run the same code and can't drift apart.

| Piece | Where | What it is |
| --- | --- | --- |
| `Workable` | `exile_core` `work/Workable.java` | `next`, `offer`, `stroke`, `take`, plus `skill()` (empty when the station trains nothing, as kilns don't) and `strokeTicks()` |
| `Workable.Station` | same file | The same verbs on a block entity. A block entity that implements it is found with no registration |
| `Workables` | `work/Workables.java` | `at(level, pos)`: the block entity's station, else a `Workable` registered by block or block tag (for stations without a block entity, such as the worktops) |
| `Step` | `work/Step.java` | What the station wants next: `Load` (a predicate, ghosts for `Cue.want`, and an `orElse`), `Stroke` (a tool predicate; empty means bare hands), `Wait`, `Take` (the stack that comes out), `Blocked` (the spots to point at) |
| `Worker` | `work/Worker.java` | Whoever works it: `Worker.of(ServerPlayer)` or `Worker.mob(body, levels, receive)`. It answers whether things are spent, where handed items go, who sees the cues, and `use(tool)` (wear by one, or spend) |
| `StationWork.step` | `work/StationWork.java` | One step from a supply inventory into an output inventory: it fetches what `Load` wants, strokes with a tool from the supply, and takes output only when the whole stack fits. It returns an `Outcome` (`LOADED`, `STRUCK`, `TOOK`, `WAITING`, `SHORT`, `FULL`, `BLOCKED`, `NOT_A_STATION`) and the step, so the caller shows the cue and keeps the pace |
| Pace | `libs/exile-rules` `rules/work/StationPace.java` | `strokeTicks(base, level)`, `levelFactor` (shared with Commons' `Profession`), `level(stationSkill, tradeSkill, tradeLevel)` |
| Kilns | `pottery/PitKilnBlockEntity`, `KilnHatchBlockEntity` | Both are `Workable.Station`s. `addPiece`, `addFuel`, `light`, `ignite` and `handUse` take a `Worker`; the `ServerPlayer` overloads wrap one |
| Tests | `pottery/KilnWorkGameTest.java`, `StationPaceTest` | A non-player worker fires a built kiln (32 sand to glass) and a pit kiln (four bowls) from a supply into an output |

`Worker` wraps a `LivingEntity` with its skill levels, so a `ServerPlayer` and a townsperson both fit. Another mod's
station joins with a compat class and no core branch. The brass automatons of Engineering's Clockmaker perk ("each
does one taught task", `automata.md`) should reuse `StationWork` later.

**Stations in the first pass:**

| Station | Load | Work | Take |
| --- | --- | --- | --- |
| Pit kiln | Four pieces, then fuel | Light it with an igniter from the in-crate, spent as a player's would be; then wait | Fired pieces |
| Built kiln (hatch) | Pieces up to the chamber's capacity, then fuel | Light, wait | Fired pieces |
| Blast furnace | Ore and coke into the shaft through the hearth's handler, as a chute would | Pump the bellows (from the in-crate) until white heat, and keep pumping while it smelts | Tap the metal |
| Grindstone | A Tinkers tool on the wheel | Crank until it comes apart | Its parts |
| Fletching table | Head, shaft and fletching | One fletch | The arrow |
| Crafting stations (stump, workbench, cook's table and others in `exile/stations`) | The recipe set by the out-crate's lid sample, laid out from the in-crates by the rack's planner (`RecipeRack` plan) | One craft per set | The result |

The kiln hatch and blast furnace already have item handlers. The grindstone and fletching table have no block entity,
so they register a `Workable` by block.

Built in #692:
- **Blast furnace** (`exile_core` `smelting/BlastFurnaceBlockEntity` is a `Workable.Station`; trains Smithing).
  - Fuel goes in first whenever the hearth is below a quarter full. Ore goes next, through the same `take` a chute uses.
  - While there is ore in, the worker pumps the bellows from its supply whenever the blast has room for another pump,
    and waits otherwise. A shaft that isn't built shows as `Blocked` on the spot above the hearth.
  - The metal is tapped one stack at a time. The player's charging click and `pump` go through the same calls.
- **Grindstone and fletching table** (`exile_tinkers` `station/Grindstone.WORK`, `FletchingTable.WORK`, registered by
  `station/Worktops`; they train Smithing and Archery).
  - The grindstone takes a piece onto the wheel, then cranks.
  - The fletching table takes each missing part, from whichever the supply holds, then one fletch.
  - What a worker makes lies on the block in `out` slots (`Bench.deliver`) until a `Take` moves it into the out
    crate, so a full crate leaves it there. A player's work still pops out of the block. A player's empty hand
    gathers anything a worker left.
- `Worker.asPlayer()` is how a station gives what only a player gets: the XP from its own door.
- Tests:
  - `SmeltingGameTest.aWorkerRunsTheHearthFromItsSupply`
  - `WorktopWorkGameTest`, which grinds a pickaxe and fletches arrows from a supply

Decided in #692, against the issue's plan: the worktops get no block capability. A Create deployer already works them
through the player path: it sets parts, cranks or fletches with an empty hand, and what they make pops out for a
funnel to catch. A capability would add a second way in with nothing new to do.

Built in #693:
- **The crafting stations** (stump, workbench, prep table and the rest in `exile/stations`). Each one's block entity
  is a `Workable.Station`, and `exile_core` `crafting/StumpWork` holds the verbs.
- **What to make:** the lid sample of the station's out crate names the result (`WorkCrates.order`). The station makes
  it only by a recipe its own assignment allows and its owned cells can hold, its own recipe first. Otherwise it is
  `Blocked`, and the worker refuses.
- **Laying out:** the worker lays the ingredients one at a time (`Step.Load`) on the cells the rack would use
  (`RecipeRack.layout`). A checked recipe keeps to the first kind laid, as the rack's planner does.
  - This differs from the plan above, which had the planner lay a whole set per stroke. One at a time, a short supply
    shows exactly which ingredients are missing.
  - Anything else on the grid (a player's things) blocks the station until it is cleared.
- **Crafting** takes one stroke per craft. A valid layout works for every worker. The recipe sets the trade it trains.
  - Remainders, such as an emptied bucket, go to the out crate.
  - A Cooking station's dish gets its batch-day stamp.
  - The result lies on the station (worktop slot `made`) until a `Take` moves it into the out crate. A player's
    side-click gathers it.
- **The player's path:** a player's craft and a worker's take ingredients off the grid through one method
  (`CraftingStumpBlockEntity.spend`).
- **Inputs nobody sampled** (the note from #691): give each ingredient its own in crate, sampled with it, and haulers
  keep each one stocked. A station has five free faces (the top is its grid), so a recipe of up to four kinds is
  covered with no new code.
- **Tests:** `crafting/StumpWorkGameTest` has a worker craft sticks from planks into the out crate, and refuse a
  pumpkin pie, which belongs to the prep table.

### 2. The Work Crate (Exile Core)

Built in #688 (`exile_core` `work/WorkCrateBlock`, `WorkCrateBlockEntity`, `WorkCrates`, `WorkRegistry`; art from
`tools/textures/working_blocks.py`, #1838).

- **The block:** one row of nine, made at the crafting stump from a rope hinge and charcoal over two planks. It is Act 1
  (ledger `automata.csv`).
- **The mark:** a board on each side marked in charcoal. *In* is an arrow pointing down onto a bar; *out* is the same
  board turned over, the arrow rising. Using the board turns it over (it swings round). A new crate is *in*.
- **Lid sample:** using the small board on the lid while holding an item sets one of it there (a `Worktop` slot); using
  it empty-handed takes it back. Using the rest of the crate opens it, and the lid lifts while it is open. On an *in* crate the sample means "keep me stocked with this". On an *out* crate
  beside a crafting station it means "make this". `WorkCrates.sample` reads it.
- **Which station:** a crate serves the station it touches. For multiblocks that is the kiln hatch or the
  blast-furnace hearth. `WorkCrates.supply(level, station)` and `output(level, station)` join all its *in* crates or
  all its *out* crates into one inventory, ready for `StationWork.step`.
- **Automation:** vanilla's sided-container rules, so Create funnels and chutes respect the lid (hoppers move nothing, #959). *In* crates
  are filled and never emptied by automation; *out* crates are emptied and never filled. A worker reaches past that
  through `WorkCrateBlockEntity.worker()`.
- **The chest rule:** a Work Crate holds blocks too (sand, logs, ore), since stations take them. So it takes anything,
  from a hand, a chute or a funnel, only while it stands against a station. Away from one it keeps what it holds and
  takes nothing more, so it is never a way round the rule that blocks belong in stockpiles. That is its one verb, and
  what sets it apart from the wooden crate.

Changed from the first draft (defaults, not Ian's calls): there are nine slots instead of 18, since storage is scarce
here and a wooden crate opens only six. The lid is only ever *in* or *out*; a plain lid would make it a chest that
holds blocks. The mark is texture, not the carved-text renderer.

### 3. The Worker role (Exile Command)

Built in #689 (`exile_command` `role/work/StationHand`, `compat/CoreWork`, `compat/CommonsRoles`; the WORK order
in `order/Orders`, the right-click in `client/TacticalInput`, the station column in `client/RosterPanel`; test
`role/StationHandGameTest`). What landed, and the defaults it took:

- Right-clicking a block that `Workables.is` calls a station (the client asks Core directly) sends `WORK` instead of
  `MOVE`. The server takes only townspeople from the selection and needs the station in sight from the post (a ray to
  just outside one of its faces). `Roles.assign` saves the station (`CommandRegistries.STATION`) and sets `WORKER`;
  `RELEASE` calls `Roles.unassign`, which drops both so the job's default role comes back. The roster's role cycle
  skips `WORKER`, and setting it there is refused.
- `StationHand` stands within 2.5 blocks of the station and steps it through `CoreWork.step`: 10 ticks after a load or
  a take, a paced stroke after a stroke, 40 ticks before looking again when the station is burning, short, full or
  blocked. A stroke trains the station's skill by 1 profession XP. A station that is gone ends the job.
- Cues: when the task turns to waiting for materials, `Cue.want` shows the missing input over the in crate; when it
  turns to output full, `Cue.no` knocks on the out crate. The "ghost of what it makes" on assigning is not built: a
  station doesn't say what it makes until it is loaded.
- With Commons, `Roles.assign` hires and `Roles.unassign` releases (#690, section 4), and `StationHand` asks for
  payday before each stretch of work.
- Layout: the faces of a built kiln's shell are wall, but its edges and corners aren't. A hatch in the middle of a face
  has only its front free, room for one crate. Set it beside an edge of the face, and the edge cell beside it takes the
  second crate.

- **Assigning, from the post only (Ian):** select units in the view and right-click a station. A new `OrderKind.WORK`
  is appended at the end, since the network form is the ordinal. The unit's role becomes `RoleKind.WORKER`, and the
  station's position is saved on it as an attachment. Release clears both and the unit goes back to its default role.
- **Who:** Commons townspeople of the post's town. Golems keep their own duties.
- **The job (`role/work/StationHand`, a `Work`):** loops `Workable.next`: fetch what the station wants from the
  *in* crates, offer it, stroke, wait, take, and put the output in an *out* crate. It works during the day plan's
  work phase, goes home in the evening, sleeps, and shelters from hostiles like every role but the guard.
- **Pace:** a stroke takes the station's base time divided by `Profession.levelFactor(level)`. The level counts when
  the station's skill is their trade's skill; otherwise they work at level 1. A smith cranks a grindstone quickly; a
  farmer is slow at it. The work trains that skill for them through Commons' profession XP.
- **The roster** gets a station column and new `Task` values (appended): `WORKING`, `WAITING_FOR_MATERIALS` (reused),
  `OUTPUT_FULL` and `UNPAID`.

### 4. Employment and wages (Exile Commons)

Commons can't depend on Command (Command links Commons), so Commons owns the bookkeeping and Command calls it:

Built in #690 (`libs/exile-rules` `rules/work/Wages`; `exile_commons` `town/Employment`, `world/Payroll`,
`Settlement.hire`/`release`/`wage`; Command's `compat/CommonsRoles.payday`). What landed, and the defaults it took:

- Payday is asked for, not scheduled: before each stretch of work the worker asks `Payroll.payday`. The first ask of
  a day takes the wage. A day counts from sunrise (`dayTime / 24000`). Coins that arrive later the same day still pay
  for it, so stocking a crate late doesn't lose the day. A failed payday counts toward quitting once a day, however
  often it is tried (`Wages.Account.settle`, unit-tested).
- A paid shift follows the worker through a new WORK order, district reassignment, release or change of employer
  until sunrise. Only the first payment moves coins and credits the awake employer. A move under the same employer
  keeps missed paydays too. A released worker's paid day survives a save and reload.
- Coins are taken smallest first. The change goes back into
  the in crates as the fewest coins. A townsperson no town has on its books works unpaid, since nobody could pay them.
- While hired they are left out of the job market, the watch and their trade's daily output, and `FolkDay`'s
  work-phase leash points at the station.
- Quitting: the worker says so aloud (`Cue.say`, `exile_commons.work.quit`). The line goes to the employer's Ledger Diary
  (`LedgerNotes.add`, #694).

- `Settlement.hire(person, station, employer)` / `release(person)`. A hired person is left out of the daily job
  choice, the way `Duties` leaves out guards, and `FolkDay`'s work-phase leash points at the station instead of a POI.
  Saved in `SettlementData`.
- **The wage (Ian: daily, in coins):** what their trade would earn in a day at their level, at the town market:
  `output × levelFactor × (product price − input cost)`, at least 1 copper. A skilled smith costs more than a new
  farmhand. The rule lives in `exile-rules`, beside `Coins`.
- **Payday:** the start of each work phase. The wage is taken from coins in the station's *in* crates, making change
  through `Coins`, and goes into the town's treasury.
- **Unpaid:** no work that day. A ghost copper coin bobs over the in-crate (`Cue.want`), and the roster shows `UNPAID`.
  After three unpaid days in a row they quit. Their role goes back to its default, and a line goes to the employer's
  Ledger Diary.
- Coins reach the crate by hand, by Create, or by haulers when a coin is the in-crate's lid sample.

### 5. Haulers stock and empty crates (Exile Command)

After loose items, a hauler has two more jobs:

1. **Empty *out* crates** into the stores near home or the town centre, as it does with drops.
2. **Stock *in* crates:** keep one stack of the lid sample in each sampled *in* crate, taken from the stores within
   `STORES` blocks. Beside a crafting station, the *out* crate's sample implies the *in* crate's needs: the recipe's
   ingredients for a stack of the result. Haulers bring those without a sample on the *in* crate.

The tuff golem's carry duty (`automata/Porter`) stays as it is in this pass.

Built in #691 (`exile_command` `role/work/Hauler`, `compat/CoreWork.crates`/`takeOut`/`fill`; Core's
`WorkCrates.near`; test `role/CrateHaulGameTest`). What landed, and the defaults it took:

- A hauler takes the first job it finds, in this order: a loose item, an *out* crate that holds anything, then an *in*
  crate short of a stack of its sample that the stores can top up. Crates count only within 64 blocks of the hauler
  and inside a town. Each crate is claimed while a hauler is on its way, so two don't go for the same one.
- **A station's wants (#2809).** Before any lid sample, a hauler stocks the first *in* crate of a station with what
  the station's next step is short of: `Step.needs()` (a load's separate inputs when the station names them as its
  `batch`, as the keg and the crafting grids do, else one of anything the load takes; a stroke's tool), less what its
  *in* crates already hold (`StationWork.shortOf`, read through `CoreWork.wants`). That is one batch at most, so
  nothing is hoarded; the next step's wants come once the worker lays these in. Test:
  `CrateHaulGameTest.aHaulerStocksAStationsInCrateWithEveryInputOfOneBatch` (mushroom stew at the prep table).
- **Counts and ghosts (#2813).** A want carries a count, and the hauler takes all of it from the stores in one trip.
  A stroke that spends its tool names how many it will spend (`Step.Stroke.uses`: a keg's pour, one tankard a
  serving still in the tank); a single-input load names its batch size with `Step.Load.batchOf` (the kiln hatch's
  and the pit kiln's free places). As the hauler sets off, players near it see a ghost of the want over the station
  (`CoreWork.showWant`, `Cue.show`).
- **Every single-input station names its batch (#2818).** Crank stations want their bed's load (rung `batch`);
  one-place hand stations (sawhorse, spalling stone, rocker box, bench vise, mason table) an armload
  (`Step.Load.ARMLOAD`, 16); the blast furnace, crucible and kilns their room or fuel deficit (`FireRules.kilnLoad`).
  The fetch ghost shows the count it brings. Tests: `KilnWorkGameTest.anEmptyPitKilnWantsEveryFreePlaceAtOnce`,
  `CrateHaulGameTest.aHaulerBringsASawmillsWholeLoadInOneTrip`.
- **One trip for a station's every want, of mixed kinds (#2824).** The hauler carries a stack a kind, up to
  `Hauler.CARRY` (9) stacks: every want of the station whose in crate it stocks, and each want of as many kinds as
  it takes when one runs short (two unfired bowls and two pots for one pit kiln). A kind that doesn't stack (a
  bucket, the ladle) comes one a trip. The greenhouse stove's tell names its whole stoke (`Greenhouse.fuelToFill`).
  Tests: `CrateHaulGameTest.aHaulerBringsAMixedKindWantInOneTrip`,
  `CrateHaulGameTest.aHaulerBringsAKegsWholePourOfTankardsInOneTrip` (skips without `-PwithBrewin`).
- **A one-kind batch stays one kind (#2827).** A station whose batch slot takes a single item (crank sawmill, stamp
  mill, stone saw bed and sand, drawing bench, crucible) names it with `Step.Load.oneKind()`. Its want is held to the
  kind its in crate already has (`StationWork.shortOf`); with none, the hauler tops the want up only with the kind it
  first took, and the rest comes on a later trip. The fetch ghost over the station shows the whole load in turn, each
  with its count (`CoreWork.showWants`, `Cue.showLoad`), and a hauler carrying several kinds turns them over in hand
  on the way. Test: `CrateHaulGameTest.aHaulerKeepsASawmillsLoadToOneWood`.
- An *out* crate is emptied a stack per trip, into the stores round home (else the town's centre). An *in* crate gets
  up to the stack it is short of, as much as the stores have, matched by item. A coin works as a sample like
  anything else, so a crate sampled with copper keeps a worker's wages stocked.
- Work Crates are not stores: only blocks tagged `exile_core:items_only` are, so a hauler never fills an *in* crate
  from another crate or stores into one.
- Not built: beside a crafting station, the *out* crate's sample naming the *in* crate's needs. That comes with the
  crafting stations (#693).

## The one worker loop (#2490 M6, 2026-12-06)

Every townsperson who works, hired or not, runs one loop, Command's `role/work/Hand` (roles `worker` and `district`
both map to it). It chooses the work in this order:

1. **Duty** first: `RoleGoal` shelters from hostiles and answers the town's alarm (#1922) before any work.
2. **The district they were hired onto** (a WORK order on district ground, #2465): `DistrictHand`.
3. **The station they were hired at** (a WORK order on a station): `StationHand`, paid from the in crates.
4. **Their own trade's district** (woodcutter, farmer, miner, shepherd, mason: `DistrictHand.TRADES`).
5. **A station of their own trade** in their town (#2467, `TradeStations`), unpaid.
6. Nothing: the trade keeps its abstract daily figure (`Settlement.REAL_WORK` is false).

The district and station work stay in `DistrictHand` and `StationHand`; `Hand` only picks between them, so a new kind
of work is a new step in this list, never a new role with its own loop. The trades still abstract with no block for
their work are in docs/plans/districts.md § 9. New worker features (carts #1859, the workshop quarter #2451) are
judged against this list.

### Work goals (#2508, #2517)

Steps 4 and 5, and leisure after them, follow Millénaire's goal engine, as data. Each file in
`mods/exile-command/src/main/resources/data/exile_command/work_goals/<id>.json` is one goal (`WorkGoal` in
`libs/exile-rules` `work/goal`, loaded by `role/work/WorkGoals`). Only `handler` is required:

| Field | Default | What it does |
| --- | --- | --- |
| `handler` | (required) | A district kind's verb (`fell`, `sow`, `dig`, `raise`, `pave`), `station`, or `visit` |
| `place` | `""` | For `station`, the skill the station trains (`cooking`, `smithing`) or `trade` for the worker's own; for `visit`, `town`, `home` or `district:<kind>` |
| `trades` | anyone | Professions that may choose it |
| `priority`, `priority_random` | 50, 10 | Order within a step: priority plus a random part up to `priority_random` |
| `day`, `night`, `from`, `to` | day only | When in the day it may run (ticks 0-23999 for `from` and `to`); a goal ends when its hours do |
| `reoccur_ticks` | 0 | Delay after a start before it may start again |
| `town_limits` | none | Item id or `#tag` to the town stock above which it is not worth doing |
| `max_per_place`, `max_in_town` | no cap | Most workers on one district or station, and on the goal in one town |
| `tool` | the district kind's tag | A tool category in `work_tools` (below) |
| `action_ticks` | the hand's pace | Base ticks between strokes at level 1 |
| `stuck_ticks`, `range` | 200, 3.0 | Ticks without getting nearer before the walker recovers (a fresh path, then a hop, then drop it); reach |
| `leisure`, `linger_ticks` | false, 100 | A leisure goal gives way as soon as work turns up; a visit lingers this long |
| `icon` | what the worker holds | The item shown with the goal's name on the worker's look-at card |

`Hand` orders the goals the worker's trade may take by step (own district, own station, leisure), then priority with
its random part, and starts the first that can start. A goal whose walk keeps failing (three times in two minutes)
rests for a minute. With no goal file loaded, a built-in set keeps the old fixed order. The shipped goals:
`fell_woodlot`, `tend_field`, `dig_pit`, `tend_pasture`, `pave_road`, `cook`, `tend_furnace`, `craft`, and the
leisure goals `visit_town`, `observe_fields` and `observe_woodlot`.

**Tools by tier.** `work_tools/<id>.json` is a tool category: `entries` (each a `tag` or `item` with a `rank`) and
`tiers`, probe blocks weakest gate first (a block id or a `#tag`, whose first block stands for it). The pack's tools
are Tinkers tools, one item for every material, so a worker scores each tool the toolbox holds and takes the best: its
tier first (one past the last probe it is the right tool for: the pickaxe probes stone, iron ore, diamond ore and
obsidian), then its entry rank, then its speed on the first probe (`ToolCategory.Score`). Axes, hoes, shovels and
shears have no block that gates their tier, so their one probe ranks them by speed, which is the head material's.
The Act 8 tier (`#exile_tinkers:needs_tier_8_tool`) is a harvest-check event on players only, so a probe can't read it
yet; enderite picks rank with the other top-tier picks by speed.

**What the worker shows.** Looking at a worker busy with a goal shows the goal on its look-at card, under the name:
the goal's `icon` and its name (`work_goal.exile_command.<id>` in Command's lang file), through Core's `LookLines`
(`compat/jade/DoingJade`). Only the looker sees it; nothing goes to chat or the action bar. On the post's roster a
worker on a leisure visit shows the task `VISITING` and counts with the idle, since work takes it off the visit.

## Working in time

Ian, 2026-12-16: "Overhaul them, make them nicer systems, easier to understand, and generally more immersive." Holding the
button down did all hand work at one rate, so there was nothing to be good at.

Now a stroke at a hand station that lands about one tempo after the last builds a **swing** (`work/Swing`, rules in
`exile-rules` `work/Cadence`). The player sees a ring close on the station's dial; a stroke as it touches is in time.

**Rhythms** (Ian, 2026-12-17: "Diegetics should feel mini-game-esque and animated, and sleek and smooth
comprehensively"). Each kind of work has its own phrase (`work/Phrase`), chosen from the stroke's verb in `Swing.phrase`.
Its beats average one tempo, so all of them pay alike:

| Phrase | Verbs | Beats, as shares of the tempo |
|---|---|---|
| Hammer | strike, tap | 1, 1, 1.35, 0.65: two taps, a wind-up, the blow |
| Crank | crank, grind | 1.3, 1.1, 0.9, 0.7: gathering speed |
| Saw | saw, file, pull, cut | 1.3, 0.7, twice: long push, short draw |
| Stir | stir, knead | 1.15, 1.15, 0.7 |
| Bellows | pump | 1.5, 0.75, 0.75 |
| Even | rock and the rest | 1, 1, 1, 1 |

Every ring closes at one speed and the next follows it in, so a long or short beat is seen before it comes. A bead on the
rim for each beat lights as it is struck, and each thump is a note higher. A phrase struck in time from end to end is a
**flourish**: the beads fly out, and that stroke is worth one more. A missed beat starts the phrase again.

The click is judged on the client the moment it is made, by the same `Cadence`, and the server settles it
(`work/client/SwingRing`). Three rushed strokes running with no swing is a held button, which shows no rings.

| Stroke | What it does to the swing |
|---|---|
| True (within a tick of the beat) | Two deeper, with a bright ring thrown outward |
| In time (3 ticks either side; up to 5 with the station's skill) | One deeper: found at 2, full at 6 |
| Rushed | Halves it |
| Late, up to four tempos | Keeps it, so there is time to load the next piece |
| Later, or at another block | Starts over |

A stroke is worth 1 with no swing, and at a 12-tick tempo 2 when it is found and 4 when it is full. Holding the button
stays worth 1 a stroke, as before; a full swing is about a third faster with a third of the clicks. Each piece still costs its calories, and under
10 calories there is no swing. Townsfolk, automatons and fake players always work at 1. A chime and gold motes mark the swing
found and full, for everyone near. After six strokes with no swing, a card explains it once (`exile_core:swing`).

Who uses it: spinning wheel, quern, sawhorse, crank sawmill, crank stamp mill, crank stone saw, drawing bench, spalling stone (ore and
plates), rocker box, mason table, bench vise, lab appliances, the blast furnace's pump and kitchen handwork. Stations that
already reward aim (knapping, carving, forge, assembly, cauldron, gunsmith's vise) don't. To add one, count strokes
with `Swing.stroke(...)` in place of 1 and send no `Beats.beat` of your own.

**Pieces settle.** A piece laid on a `Worktop` glides from the nearest hand to its place (`worktop/Settling`), and a new
thing in any `Shows` block comes down and settles (`part/client/Arrivals`). A station needs to do nothing for either.

**And go to your hand.** What a player takes off flies from where it stood to their hand in a quarter second, seen by
everyone near (`cue/Handed`). The real thing is in the inventory at once; only its picture flies. `Worktop.take(level, pos,
slot, taker)` and `CrankedBlockEntity.handOut` do it; any other `Shows` block calls `Handed.fly(taker, pos, state, shown)`,
and `Cue.made(level, pos, stack, taker)` sends a finished thing on after its popup. A piece that must move with the
station's parts is held by a `HeldPieceBlockEntity`, not a `Worktop` display.

**Waits and stores move too.** Shared pieces, so a new block needs a line or two:

- `part/Waits`: call `heard(be)` on loading what the server sent, and `share(...)` runs the count on smoothly, with no packet
  a tick. `smoke` thins a fire's smoke by how far along it is; `ready` is the gold twinkle of a thing that is done.
- `part/Stir`: a block's small answer to a hand, with or without a block entity (a crate thumps, a sack bulges, a wire
  quivers and tugs its neighbours). For hands only, never for a hopper's every move.
- `part/client/Arrivals.seats`: for a renderer that isn't `Shows`, things come down into place and lift away when taken.
- `Drive.lid`, `Drive.swing`: lids and handles with weight. `part/client/Eases`: a level or glow with no part of its own.

## What a station shows

Ian, 2026-12-16: "Let's improve all of them further, add animations, better realistic graphics, diegetic graphics, etc."

The ten hand stations are drawn as machines: each part that moves is moved by the hand that works it, and what lies in a
station is the real thing.

| Station | Moves | Shows |
|---|---|---|
| Quern | The upper stone and its handle go round with the crank | Grain in the eye, meal round the stones and in the tray |
| Crank sawmill, crank stone saw | Crank, and a sash blade to and fro that sinks through the piece | Your own log or block, the cut as deep as it is done, sawdust; the stone saw's water, grit and fence |
| Crank stamp mill | Crank, shaft and cams; three stamps lift in turn and drop | The ore under the stamps |
| Drawing bench | Crank and two rolls turning against each other | The piece going through the rolls |
| Bench vise | The screw turns and the jaw closes; tongs pull at the draw plate | The piece clamped |
| Rocker box | The cradle rocks and settles, water runs over the riffles | The ore on the screen, rocking with the cradle |
| Sawhorse | | The log, the cut deepening, sawdust heaping under it |
| Spalling stone | The piece jolts and flattens under each blow | Chips gathering |
| Spinning wheel | Wheel, bobbin and treadle, a stroke a turn | The wool thinning on the distaff, the yarn filling the bobbin |

A crank has weight (`PartState.spin`): a stroke sends it round, it coasts to rest, and strokes kept in time run into one
another. Motion is in `part/client/HandWorks`; a crank station extends `work/CrankedBlockEntity` (feed, tray, progress), a
station that holds its piece as a worktop item extends `work/HandStationBlock`. Models and faces are in
`tools/textures/works_hand.py`.

The workshops' furniture (Ian, 2026-12-16: "lets continue to make sure that everything is appropriately and properly
modeled") stands in its own art too, from `tools/textures/works_room.py`; the open fires and refuse pits are in `works_pit.py`, the lab's appliances in `works_lab.py`. Each bench of the ladder is its age's: a joiner's
planks with a wooden vise and a mallet, an engineer's steel plate on copper with a gauge, the master's brass-inlaid slab on
cast iron, the study's silver-inlaid night wood with a candle, the tailor's cloth top with spools and a measure. The slate
hangs on a board on the right flank, and the grid and shelf keep their places.

| Block | Moves | Shows |
|---|---|---|
| Rod holder | The rod, its bell and its line nod while a catch waits | The rod, when one is set |
| Scrubber | The fan turns under its grille | Its acid, rising in the sight tube |
| Pickling crock | | The brine and the batch; shut, a cloth and a board under a stone |
| Weapon rack, armour rack | | Your pieces on felted pegs, and on a stuffed form |
| Specimen case | | The insects on ruled paper under glass; every wood's case is this model with its own frame |
| Storehouse rack | | Sacks and crates on two shelves |
| Pit kiln, charcoal pit | | Straw, kindling and logs as they are laid; charred over glowing embers; ash |
| Landfill, lined landfill | The heap rises as the pit fills | The refuse, under bars you stand on |
| Nullium bin | The slab that unmakes turns in it | |
| Leaching tub | The lye drains as the charge leaches; the paddle goes round with a stroke | The charge in the lye, the products on the bottom |
| Roasting hearth | Embers glow round the dish; the rake draws over the charge | The charge, then the products, in the dish |
| Retort | The brazier glows, the charge boils down, the distillate gathers in the receiver; the cap lifts with a stroke | The charge in the bulb |
| Cupel hearth | Embers glow, the molten lead shrinks in the cupel; the poker stirs with a stroke | The products on the cupel |
| Electrolysis cell | The rods sink into the bath and their collars glow while current runs | The products on its lid |
| Larder | The cuts swing when one is hung or taken down | The cuts on their hooks |
| Alarm bell | The bell rocks on its arm as it tolls, its clapper a beat behind | |

The other processes' blocks: [#3558](https://github.com/cybersicilian/exilecraft/issues/3558).

## Watching teaches

Ian, 2026-12-03: "When you have an NPC using an artisanal process, I actually want to see them act out the steps if
I'm a player watching them. Observing them, depending on some skill (Observing, Learning?) can give me XP depending on
THEIR skill."

A worker acts out the station's real steps through the shared format above (`Workable`, `Step`, `StationWork`): load,
stroke, wait, take, one after another, paced by its level. Nothing is a separate animation, so a player and a
townsperson work alike. Townsfolk who aren't hired still make their goods from the ledger; walking them to their own
trade's station in a loaded town is [#2155](https://github.com/cybersicilian/exilecraft/issues/2155).

Each stroke a worker that isn't a player lands pays every player who is watching (`work/Watchers`, rule
`libs/exile-rules` `work/Watching`, `WatchingTest`):

- **Who is watching:** within 8 blocks, looking at the station (within about 25 degrees), able to see the worker, and
  not idle (some input in the last minute). Spectators don't count.
- **What it pays:** XP in the station's own skill (a station that trains nothing, such as a kiln, teaches nothing),
  plus 1 Observation XP. The craft XP is 1 a stroke at a ten-level gap, scaling with the gap up to 30 levels (3 a
  stroke).
- **Observation** is the watching skill (`docs/progression/skills-niche-observation.md`): it sharpens the lesson up to
  twice as much at level 99, and watching is its second source of XP past the first looks
  ([#2143](https://github.com/cybersicilian/exilecraft/issues/2143)).
- **Limits** (defaults, DESIGN-CALLS § Watching teaches):
  - Only a better artisan teaches. Nothing comes until the worker is 5 levels above you in the craft, so watching your
    equal or worse pays nothing, and watching alone never brings you closer than 5 levels to the one you watch.
  - The same artisan teaches less through the day: the 20th paying stroke pays half, and after 120 nothing more until
    tomorrow. Another artisan starts fresh.
  - Idle watchers get nothing.

### Lessons

Ian, 2026-12-03: "sufficiently skilled NPCs should also be able to teach you skills (for a price) too".

A townsperson at least 5 levels above you in their trade's skill offers **a lesson** in their talk box, with its price
in coins beside it (`world/TownLessons`, rule `libs/exile-rules` `work/Lessons`, `LessonsTest`). Paid, it gives XP in
that skill: 25 at a ten-level gap, scaling with the gap up to 30 levels (75). It costs 2 copper a level of the teacher,
times the price level, and the coin goes into the teacher's own purse (docs/economy.md § Purses). Each teacher gives
each player one lesson a day. As with watching, nobody five levels or less above you has a lesson for you, so lessons
never carry you closer than that.

## Feedback

Everything is shown in the world (`feedback.md`):

| Situation | Feedback |
| --- | --- |
| Assigned | The worker walks to the station, and `Cue.show` puts a ghost of what it makes over it |
| An input is short | `Cue.want` puts a ghost of the input over the *in* crate |
| The *out* crate is full | `Cue.no` knocks on it and the worker waits |
| Unpaid | A ghost copper coin over the *in* crate |

## Build order and issues

Tracking issue: [#695](https://github.com/cybersicilian/exilecraft/issues/695).

The riskiest step comes first: running the kiln's player path through the contract proves the contract fits.

| Issue | Piece | Done when |
| --- | --- | --- |
| [#687](https://github.com/cybersicilian/exilecraft/issues/687) | Core: `Workable` contract, registry, pace rules; kilns (pit and built) through it, the player's path included | Kiln GameTests still pass; a new GameTest has a mock worker fire a kiln |
| [#688](https://github.com/cybersicilian/exilecraft/issues/688) | Core: Work Crate (lid chalk, sample, item handlers, station binding) | A GameTest: a chute fills an *in* crate, and the crate binds to the hatch it touches |
| [#689](https://github.com/cybersicilian/exilecraft/issues/689) | Command: `OrderKind.WORK`, `RoleKind.WORKER`, `StationHand`, roster columns | A GameTest: an assigned townsperson fires a kiln from *in* to *out* |
| [#690](https://github.com/cybersicilian/exilecraft/issues/690) | Commons: hire and release, leaving the job choice, the leash, the wage, payday, quitting | A rules test for wage arithmetic; a GameTest: an unpaid worker stops, and a paid one works |
| [#691](https://github.com/cybersicilian/exilecraft/issues/691) | Command: haulers empty *out* crates and stock sampled *in* crates | A GameTest: fired pieces reach a stockpile, and clay reaches the *in* crate |
| [#692](https://github.com/cybersicilian/exilecraft/issues/692) | Core: blast furnace, grindstone and fletching table as workables (worktop block capabilities) | A GameTest for each: a worker produces the output |
| [#693](https://github.com/cybersicilian/exilecraft/issues/693) | Core: crafting stations as workables (the out-crate sample sets the recipe; the rack's planner lays it out) | A GameTest: a worker crafts a stump recipe from an *in* crate |
| [#694](https://github.com/cybersicilian/exilecraft/issues/694) | Ledger and matrix rows (Work Crate, Act 1), the Ledger page for workers, Lens tour | Rows are in; `docs/progression` checks pass |

Boot test deferred to #632 (`AGENTS.md`).
