# The factory simulation engine

One simulation runs every factory in the pack (Ian, 2026-11-30: "I do want all the content to move to a simulation
engine ideally"). Machines, belts, nodes, power, pollution and research are state in one engine. A block in the
world is a view of that state, not its owner, so a factory keeps working while nobody is near it.

**Moving to SpacetimeDB** (Ian, 2026-12-02 and 2026-12-04): whole lines nobody is near (Satiscraftory's miners, belts,
machines, containers and burners) run in the economy's database, `exilecraft-economy`, at their measured rates; live
lines and the measured clock stay here ([spacetime.md](spacetime.md), phase 5, [#1757](https://github.com/cybersicilian/exilecraft/issues/1757)).

- **Landed: the database side.**
  - The rules crate's `factory` (`libs/exile-sim/rules/src/factory.rs`) holds a line as **stores** (what one place
    holds of one good: a container slot, a lane's contents, the grid's energy) and **stages** (one component as
    measured, taking and giving so much a tick). It replays them by `LineReplay`'s rules: limited by inputs, whole
    goods carrying their fractions, energy exact.
  - The reducers `factory_hand(name, seq, hand)` and `factory_take(name, line, seq)` refuse a stale number, so a line
    is never run in both places.
  - The clock runs held lines with the world, and the economy page lists them live.
  - A made-up sample line, `libs/exile-sim/view/factory-sample.json`, runs in the sample world.
- **Still to do: the game side.** Lines as data with measured rates (#2214), suspending a line and writing its stores
  back (#2215), and the hand-over and take-back themselves (#2216).

The engine is **Manifold**, the engine half of Satiscraftory (StainlessStasis; the engine is MIT, Satiscraftory
GPLv3), ported from Minecraft 26.1.2 to NeoForge 1.21.1 and widened from Satiscraftory's own blocks to the whole pack.

## Ian's calls (2026-11-30, question cards)

| Call | Answer |
| --- | --- |
| How the engine is built | **Ported from Manifold's code.** The call was made as "GPLv3"; the port found Manifold's own LICENSE is **MIT** (only Satiscraftory is GPLv3). So `mods/manifold`, its adapters and their calls into Exile Core carry no GPL duty, and Exile Core's `api` needs no licence change for the engine. `mods/satiscraftory` stays GPLv3 in its own jar and calls only the engine |
| Unloaded factories | **Run at measured rates.** Nothing loads chunks. The engine advances unloaded factories itself; factory halls follow the same rule (this replaces "the room sleeps when the building does", `docs/factory-buildings.md`) |
| Belts | **Create's belts for Acts 0-6, lane belts from Act 7.** They are two roads that feel distinct (README § Principles): Create's belt is physical (you see, grab and carry items, it moves contraptions); the lane belt is simulated (two lanes, a measured rate, runs unloaded) |
| Satiscraftory | **Port and fold in**: keep its verbs, move its power, nodes and items onto the pack's |
| MineTorio | **Audit it and merge in what we lack, as systems** (`docs/progression/families/factory-sim.md`) |
| Resource Nodes | **Cut** (Ian, 2026-11-30: "Universally, I don't like the ore system in the vision of the mod I have"); Satiscraftory's miners read real ore instead (#1271) |

## What Manifold is

About 12,900 lines: one world-wide graph (`FactoryNetwork`, saved data on the Overworld, every dimension in it),
keyed by `GlobalPos`. Components: producer, consumer, machine (a recipe and progress), container, splitter, merger,
belt lane (`LaneManager`, `BeltLane`, `BeltLaneRouter`), generator, power producer, and a power grid (`PowerGrid`).
Items move as payloads through ports; a scheduler orders the tick; block entities only relink and render. It ticks
whether or not a chunk is loaded. Satiscraftory adds miners on ore-rich ground, the build gun, the resource scanner, the
biomass burner and tier unlocks (about 7,900 lines).

## What we change in it

1. **Port to 1.21.1.** Java 21 (no unnamed `_` variables), `ResourceLocation` for `Identifier`, `SavedData.Factory`
   for `SavedDataType`, the 1.21.1 render path for the 26.1 one, NeoForge 21.1.267 events and payloads.
2. **The pack's units (#35).** Power in W and energy in J, never Satisfactory's flat MW. The grid speaks FE at the
   pack rate (1 FE = 100 J) at its edges, so a Manifold grid feeds and draws from the Act 7 FE network.
   *Built 2026-11-30:* grid rates are watts, Satisfactory's MW scale at 1 MW = 10 kW (constructor 40 kW, miner
   50 kW), screens print `40.0 kW`; the FE edge is `manifold:grid_interface` (a storage node on the grid, 2,000 W per
   FE/t each way), and containers take and give items through `IItemHandler` (`mods/manifold/FORK.md`).
3. **Components from data.** A machine kind (`data/<ns>/manifold/machine_kind/*.json`) names its recipe types,
   ports, power draw and pollution per minute, so a mod joins with data, not code. Satiscraftory's hard-coded
   machine list becomes the first set of kinds. *Built 2026-11-30:* `power_w` and `pollution_per_minute`, keyed by
   the component's type (`manifold:basic_machine`, `satiscraftory:miner_mk1`, `satiscraftory:biomass`); recipe types
   and ports from data are still to do.
4. **Two clocks.** *Live*: a component in a loaded chunk ticks every tick. *Measured*: a component whose chunk is
   unloaded advances in steps of 20 ticks at the rate it last ran at, input-limited (it stops when an input lane or
   container runs dry, as live would). The same step code serves both, with tests that compare a live run against a
   measured run of the same line.
5. **Adapters for other mods' machines.** A Create, Oritech, Immersive Engineering or Crafts & Additions machine
   that touches the engine through a port (a lane, a container, a grid link) becomes an **adapted component**:
   while loaded, the mod runs it and the engine samples what moves through its item, fluid and energy capabilities;
   while unloaded, the engine runs it as a measured component at those sampled rates. A Create line therefore keeps
   producing unloaded at the rate it showed, without its contraptions moving. Create kinetics stay Create's.
   *Built 2026-11-30 (#1144; `mods/manifold/FORK.md`, "Adapters"; tests written, not yet run):* one mechanism for
   every mod, through capabilities only, no per-mod code and no Create API.
   - **Loaded, counted, never polled.** The engine counts what really crosses its own edges as it happens: items in
     and out of a container's item handler, fluid in mB in and out of its tank (#1272), FE in and out of a grid
     interface. Each flow is a moving mean over the
     last minute; a watch shorter than a minute uses what it saw.
   - **Unloaded, replayed.** When an edge's chunk stops running block entities (a border chunk counts as stopped:
     it is loaded but runs no machines), its rates freeze into a record, saved with the network. The foreign mod's
     code never runs. Edges within 8 blocks of each other (`adapterLineRadius`, chained, no clicks) serve one line;
     once the mod runs at none of them, the line is one adapted component on the measured clock that takes from the
     engine what it was measured taking and gives back what it was measured giving, input-limited (half the inputs,
     half the outputs), drawing or supplying its measured FE through the grid interface's store, which now stays on
     the grid unloaded, and its measured fluid through the container's tank, which likewise stays with the network. It stops when its inputs run dry. When the chunk runs again the mod takes over and the record
     refreshes at the next unload (a visit under 5 seconds keeps the old record).
   - **What replays.** A line must give the engine something, and matter (items or fluid) only in exchange for
     something (items, fluid or FE): a sink, a hopper emptying a chest into a container, or a pump filling a tank from
     a water source, does not replay (no duplication). An FE generator behind a grid interface does, and so does a
     fluid-fed line (water from the tank into a Create mixer, its product into a container).
   - **The fluid edge (#1272).** The container also exposes `Capabilities.FluidHandler.BLOCK`: one tank of one fluid,
     16,000 mB, 250 mB a tick each way (a burst of 20 ticks), fluids with components refused, as items with components
     are. The engine itself moves no fluid; the tank is where foreign lines and the adapters meet. A line whose water
     comes straight from a foreign pump on a source block (never crossing the tank) takes nothing from the engine, so
     it does not replay; route its water through the tank, or power the pump from the grid interface.
   - **Limits.** Grouping by distance can merge two lines (they then share one input limit) or split a long one
     (each half fails the rule above, so it stops rather than duplicates). Create
     stress, RPM and contraptions are not simulated. The foreign line's own pollution is unknown, so an adapted line
     emits none; the engine's components still emit theirs.
6. **Pollution through Exile Core.** Every component's pollution per minute goes into Exile Core's air model
   (`PollutionService.addAir`), live or measured, so a distant factory still draws raids. *Built 2026-11-30:*
   Manifold emits through its own sink (`ManifoldPollution`), counted from finished work so any clock step gives the
   same total; exile-compat's `ManifoldAir` installs `addAir`, which writes a saved per-chunk map and never loads a
   chunk.
7. **Rendering with Flywheel.** Lane belts and the items on them and miners draw through Flywheel 1.0.6 (the
   copy Create carries as jar-in-jar), as instanced visuals, not block entity renderers.

## Who runs on it

| Content | How | Act |
| --- | --- | --- |
| Satiscraftory's miners, machines, lane belts, splitters, mergers, containers, build gun, scanner | Native components | 1-7 (`families/factory-sim.md`) |
| Resource Nodes | Cut; a miner's throughput is the ore it scans under it, rich deposits far out (#1271) | - |
| Research (MineTorio's lab and technology format) | A lab is a consumer that eats kits from lanes or containers; progress is world-wide state | 1-9 |
| Pollution | Every component reports pollution per minute; Exile Core's air model is the one air | 0+ |
| Factory halls | The room's machines are components; they run unloaded like any other | 9 |
| Create, Oritech, IE, Crafts & Additions, TFMG, Create: New Age | Adapted components (sampled live, measured unloaded) | 0+ |
| AE2 | An ME network touching a port is a container; autocrafting stays AE2's | 7+ |
| Rates and the planner (#22) | Read straight from the engine: every component knows its rate | 1+ |

## Limits

- **Not a chunk loader.** Measured components never load chunks or block entities; when a chunk loads, the block
  entity reads its component's state.
- **Budget.** The measured clock gets a fixed share of each server tick (default 2 ms) and spreads its steps over
  ticks when a world has more; `/manifold stats` shows the cost. The one-game-slot rule holds for every test run.
- **Contraptions and entities stay live-only.** Moving structures, mobs and players are not simulated unloaded.

## Performance

Built 2026-11-30 (#1143). Ian's worry was cost: tech mods are not built to run unloaded.

- **Two clocks, one step code.** Every component (producer, lane, merger, machine, container, consumer) has
  `step(tick, dt)`. A component whose chunk is loaded is *live*: `dt = 1` every tick, as before. Otherwise it is
  *measured*: it steps every 20 ticks with `dt` = the ticks since it last moved. A lane steps without per-tick
  positions: the items that reach the end leave one per tick while the output takes them, the rest move `dt * speed`.
  Production and crafting stay on the scheduler, at their exact ticks, on both clocks.
- **Hand-overs carry an age.** A measured step hands a step's items over at once. Each carries how many ticks ago it
  left (`Port.acceptAged`), so a lane spreads the batch along the belt instead of jamming at its entry.
- **Buffers stretch at the border.** While a component or anything feeding it is measured, its input buffer holds one
  more step of its own throughput (consumer queue, machine slots, merger inputs). A lane is live while its head, its
  tail or anything feeding it is loaded. So items cross between clocks in step-sized batches without losing rate.
- **Who is loaded.** A component is live while any position it occupies is in a loaded chunk
  (`ServerChunkCache.hasChunk`, asked once per chunk per check). The engine checks again when a chunk loads or unloads,
  and at least once a step.
- **Lines step together.** The components of one connected line share a phase, so they step on the same tick,
  downstream first. Phases spread lines across the 20 ticks.
- **Budget.** Measured steps get 2 ms of each tick. They run round-robin; when the 2 ms run out, the rest wait for the
  next tick and their step covers the wait. Live components are never skipped.
- **Dilation.** One step covers at most 5 steps (100 ticks). Time owed beyond that is dropped: a world with too much
  unloaded factory slows the distant factories down instead of spiking the server.
- **Config** (`manifold-common.toml`): `measuredStepTicks` (20), `measuredBudgetMs` (2.0), `maxCatchUpSteps` (5).
- **`/manifold stats`** (operators): live and measured counts, engine and measured-clock ms per tick (mean and max over
  the last 100 ticks), measured steps done and deferred, dilation, and the largest backlog.
- **Adapted lines (#1144)** are components on the same clock and budget. Counting costs one map lookup per real
  crossing at an edge (items, mB or FE; never a poll); a replay step allocates nothing; whether a foreign mod runs is asked once a step per edge; grouping is pairwise
  over the edges other mods use, only when that set changes. `AdapterTest` asks 100 adapted lines to fit the 2 ms
  budget with nothing dropped (written, not yet run). `/manifold stats` counts adapted lines and how many replay.

Measured on the dev Mac (JUnit, `MeasuredClockTest`, other agents' builds running): 1,000 measured components (250
lines of producer, lane, machine, consumer) cost 0.013 ms of measured clock per tick on average (max 0.015 ms), 0.026 ms
for the whole engine, with nothing deferred. 10,000 cost 0.55 ms on average; GC pauses put off about 2% of steps,
and no time was dropped. A line run live and the same line run measured end within one step of each other.

Limits: scheduler events (a production, a craft) run on time on both clocks and are outside the budget; they cost one
event per item made, not per tick. Generators and power producers are not stepped (they run on the scheduler and
the power grid).

## Where the code goes

| Piece | Where | License |
| --- | --- | --- |
| Engine, adapters, Flywheel visuals | `mods/manifold` | MIT (upstream's) |
| Satiscraftory content | `mods/satiscraftory` | GPLv3 (assets: `ATTRIBUTIONS.md` carried over) |
| Rules with no Minecraft types (node depletion curve, measured-step arithmetic) | `mods/manifold/.../rules`, tested with JUnit | MIT |
| Pack data (machine kinds, ledger rows, technologies) | `datapacks/exile-progression/`, `docs/progression/ledger/factory-sim.csv` | the pack's |

## Phases

Each phase is an issue under the epic #1139; done means the check in the issue passes. #1146 (MineTorio into the pack), #1147 (Flywheel) and #1148 (ledger, pacing, map) run beside these.

1. **Port Manifold's engine to 1.21.1** with its tests and a GameTest: a producer feeds a machine through a lane
   that crosses an unloaded chunk, and output arrives (#1140). *Done 2026-11-30: `mods/manifold`, 9 JUnit tests and the
   GameTest pass; units are still upstream's MW, the W/FE hook is named in `mods/manifold/FORK.md`.*
2. **Port Satiscraftory's content** on top, power in W/FE, miners on real ore (#1271), items from pack tags (#1141).
   *Ported and building 2026-11-30 (`mods/satiscraftory`); the W/FE units, the node merge and pack tags are still to
   do, the scanner pulse is stubbed (#1224) and nothing client-side has been seen yet (#1225).*
3. ~~Resource Nodes fork~~: cut 2026-11-30 (#1142); rich deposits with surface tells from the Frontier out instead (#1271).
4. **Two clocks**: the measured step and the live-versus-measured test (#1143). *Built 2026-11-30, see
   "Performance".*
5. **Adapters**: Create first (the mechanical press and crafter), then Oritech, IE, Crafts & Additions (#1144).
   *Built 2026-11-30 for any mod behind the container and grid interface edges (item 5 above); the JUnit tests, the
   100-line budget test and the Create press GameTest are written and compile, not yet run.*
6. **Pollution and research** on the engine; MineTorio's kept systems (#1145). *Research engine landed (2026-12-10, uncompiled): `manifold:lab`
   (a consumer marked lab, takes only kits a queued technology costs, runs unloaded and in replays),
   `research/ManifoldTechnologies` (MineTorio's format from `data/<ns>/technology/`, MineTorio's own namespace
   skipped), `ManifoldResearch` (one world-wide queue and kit bank, saved with the overworld, `/manifold research`),
   and exile-compat's `ManifoldResearchUnlocks` (unlocks become world-wide learned patterns, `Patterns.learnWorld`).
   The pack's half landed the same day (uncompiled, not booted): the lab's item edge (`LabItemHandler`: a Create
   funnel or chute feeds it, since lanes are cut and containers are Act 6) and its Act 1 recipe; the eight kits
   (`exile_core:<brass|shardglass|gearwork|foundry|echo|star|seal|orbit>_kit`, `research/ResearchKits`), each made
   only by Create sequenced assembly; 78 technologies, one per act and ledger family
   (`data/exile/technology/act<N>/<family>.json`: the family's bench-made items of that act become patterns, a unit
   costs the act's kit and the one before); all written by `tools/progression/generators/research/gen_research.py`
   from `research.json`; and exile-compat's `ManifoldResearchGameTest` (kits through the lab's edge finish a
   technology and the world learns its pattern; `-PwithManifold`, written, not run). Still to do: the kits' and the
   lab's own art, a Ledger research page, and the act's last big-batch research (design call 1).*
7. **Flywheel visuals** for lanes, items on lanes and miners (#1147). *Compile wiring done (Flywheel from
   Create's jar-in-jar, as `exile-compat` does); no visuals yet.*
