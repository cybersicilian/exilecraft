# Manifold, forked for Exilecraft

Upstream: https://github.com/StainlessStasis/Satiscraftory, the `engine` module (Manifold 0.6.2-alpha), commit
`a8ab842` (a8ab84212be185a9199c3aee3fffb3ecc63591cc, 2026-11-13; Minecraft 26.1.2, NeoForge 26.1.2.78, Java 25).
The first commit under `mods/manifold` ("Import Manifold ... upstream as-is") is upstream's files unchanged, so
`git diff <that commit> -- mods/manifold` is the whole port.

**Licence.** The engine module is **MIT** (`LICENSE`, "Copyright (c) 2026 Stasis, the Shattered"); upstream's root
`LICENSE` says so: "The internal engine (Manifold) is licensed as MIT in the 'engine' module", while Satiscraftory
(`main`) is GPLv3. `docs/simulation-engine.md` assumed GPLv3 for both; for Manifold that is stricter than needed. MIT
lets us fork, change and ship it, and keep code that links it under any licence, so long as the notice in `LICENSE`
stays with the code. `ATTRIBUTIONS.md` (upstream's, for Satiscraftory's assets) is carried over unchanged. Mod id
`manifold`, its own mod, separate from Satiscraftory.

Why a fork: Manifold is the pack's one factory simulation engine (#1139, #1140; design `docs/simulation-engine.md`,
content `docs/progression/families/factory-sim.md`). One world-wide graph, keyed by `GlobalPos`, that ticks
producers, lanes, splitters, mergers, machines, containers and power grids whether or not their chunks are loaded.

## Build

Java 21, ModDevGradle 2, NeoForge 21.1.267, Parchment 2024.11.17 (the build style of `mods/exile-compat`). Part of the
root composite (`settings.gradle`), or on its own:

    ./gradlew -p mods/manifold build                # compiles, runs the JUnit tests, writes dist/manifold.jar
    ./gradlew -p mods/manifold test                 # JUnit only (inside a bootstrapped game: MDG unitTest)
    ./gradlew -p mods/manifold runGameTestServer    # GameTests; goes through the game slot (AGENTS.md)
    ./gradlew -p mods/manifold runGameTestServer -PwithCreate   # with Create in the run, for AdapterGameTests

Tests: `src/test/java` (`BeltLaneTest`, `SplitterTest`, `PowerGridTest`, `FactoryClockTest`, `MeasuredClockTest`,
`PowerUnitsTest`, `MachineKindTest`, `PollutionAccumulatorTest`, `TransferBudgetTest`, and for adapters
`RateMeterTest`, `LineReplayTest`, `EdgeGroupingTest`, `AdapterTest`; upstream has none for the core) and three
GameTest classes:
`gametest/ManifoldGameTests` (a producer feeds a machine through a 16-block lane far outside any loaded chunk, across
a chunk border, and the machine's output reaches a consumer; no chunk gets loaded) and `gametest/EdgeGameTests` (FE
into the grid interface powers a machine; items put into a container through its item handler ride a lane to a
consumer) and `gametest/AdapterGameTests` (a Create press line keeps producing at its loaded rate with Create's
blocks gone; needs `-PwithCreate`, else it passes as skipped; and a fluid-fed line, a capability-only stand-in mixer
drawing water from one container's tank into clay in another, keeps its rate unloaded and stops when the water runs
out, #1272). The pollution bridge's GameTest is exile-compat's
(`ManifoldAirGameTest`, `-PwithManifold`). The adapter tests (JUnit and GameTest) were written and compiled on
2026-11-30 but not yet run (Ian paused test runs that day); so were the fluid edge's (#1272).

## What the port changed

Every non-mechanical change says `1.21.1 port` in a comment. Shims that keep upstream's code shape live in
`io.github.stainlessstasis.manifold.port`, so Satiscraftory (#1141) ports against the same names.

Mechanical, everywhere:
- Unnamed `_` lambda and catch variables (Java 22) are named (`unused`, `unusedN`, `ignored`).
- `Identifier` -> `ResourceLocation` (and `IdentifierArgument`, `read/writeIdentifier`).
- `org.jspecify.annotations` -> `org.jetbrains.annotations` (`@NonNull` -> `@NotNull`).
- `Registry.getValue(id)` -> `get(id)`; `ChunkPos.containing(pos)` -> `new ChunkPos(pos)`, `x()` -> `x`;
  `getMinY/MaxY` -> `getMin/MaxBuildHeight`; `Permissions.COMMANDS_GAMEMASTER` -> `hasPermission(2)`;
  `player.gameMode().isCreative()` -> `isCreative()`; `sendOverlayMessage` -> `displayClientMessage(.., true)`;
  `InteractionResult.SUCCESS_SERVER` -> `SUCCESS`; `Direction.getNearest(x, y, z, fallback)` -> 1.21.1's (zero
  gives NORTH, as the fallback did).
- Mixins target `levelEvent(Player, int, BlockPos, int)`; compatibility level `JAVA_21`.

Server side:
- **Saved data.** `FactoryNetwork.TYPE` (26.1 `SavedDataType`) -> `SavedData.Factory` + file name
  `manifold_factory_network`; upstream's `Persisted.Snapshot` codec is stored under one `network` key.
- **Block removal.** 26.1's `affectNeighborsAfterRemoval` hook is kept as a method; `AbstractFactoryBlock.onRemove`
  and `MultiblockFillerBlock.onRemove` call it when the block really changes.
- **Block entity NBT.** `port/ValueInput`, `port/ValueOutput`: records over `CompoundTag` + registries with the slice
  of 26.1's API upstream uses (`store`, `read`, `putX`, `getXOr`).
- **Saved data for others.** `port/SavedDataType` is 26.1's `SavedDataType` (id, constructor, codec) over
  `SavedData.Factory`, for Satiscraftory's saved data (`TYPE.get(storage)`, `TYPE.save(this, tag, registries)`).
- **Menus with extra data.** `port/MenuDataProvider` replaces `IMenuProviderExtension.writeClientSideData`; open
  with `MenuDataProvider.open(player, provider)`.
- Reload listeners register through `AddReloadListenerEvent`; `DeferredRegister.Blocks.registerBlock` takes
  properties, not a supplier; `BlockEntityType` gets a null data type.
- Access transformer (`META-INF/accesstransformer.cfg`): `AnimationState.lastTime/accumulatedTime`, for
  `PhasedAnimationStates.copy`/`copyFrom` and `timeInMillis` (26.1's `copyFrom`, `getTimeInMillis`); both are public
  so Satiscraftory needs no access transformer of its own for them. `MultiblockRenderer.MODEL_Y_OFFSET` is public
  for the same reason.

Client side (26.1's render-state/submit pipeline does not exist in 1.21.1):
- `port/client/GeometryCollector` stands in for `SubmitNodeCollector` (`submitCustomGeometry`, `submitModel`),
  writing straight into a `MultiBufferSource`.
- `BeltRenderer` and `MultiblockRenderer` are 1.21.1 `BlockEntityRenderer`s whose `render` runs upstream's
  `extractRenderState` then `submit`. Belt items draw with the `ItemRenderer` (26.1's `ItemStackRenderState`).
- `port/client/StatefulModel<S>` is 26.1's generic `Model<S>` (root part, `setupAnim(state)` resets the pose);
  `port/client/BakedAnimation` is 26.1's `KeyframeAnimation` (`AnimationDefinition.bake(root)`) over a bare root.
- `port/client/BlockEntityRenderState` keeps the fields of 26.1's base render state that Manifold reads.
- `port/client/SubmitCustomGeometryEvent` is dispatched from `RenderLevelStageEvent` (after translucent blocks),
  so `PlacementPreview` and `MultiblockDevPreview` keep their handlers; `CableRenderer` uses the stage directly.
- `BlockPreviewSubmission` draws the block's `BakedModel` quads with `putBulkData` (26.1: `BlockStateModelPart`).
- Screens: `GuiGraphicsExtractor` -> `GuiGraphics` (`text` -> `drawString`, `item` -> `renderItem`, 2D pose ->
  `PoseStack`), `extractBackground` -> `renderBg`/`renderBackground`, `MouseButtonEvent` -> `(x, y, button)`;
  container screens draw their own tooltips; sizes are set after `super()`.
- The multiblock GUI preview (26.1 picture-in-picture) draws straight into the GUI (`MultiblockGuiRenderer.render`).
- Datagen is dropped (26.1's model generators have no 1.21.1 form); its committed output in `src/generated` is kept,
  with 26.1 item model definitions (`assets/manifold/items`) turned into 1.21.1 `models/item` parents.

## The two clocks (#1143)

Upstream ticks every component every tick, loaded or not. The pack runs unloaded factories at measured rates
(`docs/simulation-engine.md`, "Performance"), so:

- `factory_component/Steppable`: `step(tick, dt)` and `setMeasuredWindow(ticks)`. Producer, BeltLane, Merger,
  Machine, Container and Consumer implement it; their `tick(t)` is `step(t, 1)` and behaves as upstream's did.
  `BeltLane.step` moves items `dt` ticks in one pass.
- `Port.acceptAged(payload, overflow, ageTicks)`: a hand-over that left `ageTicks` ago; lanes place it that far along,
  `LanePort` and the splitter pass the age on, everything else ignores it.
- Stretched buffers while measured or fed by something measured: `Consumer.canAccept`, the machine's input and output
  slots, and the merger's inputs (now a queue per input; the save keeps the queue behind the front item under
  `backlog`, so old saves load unchanged).
- `factory/FactoryClock` (no Minecraft types) runs the live pass, then the measured pass round-robin within the
  budget; `rules/ClockSettings` (step, budget, catch-up cap, phase grid) and `rules/ClockStats` (the last 100 ticks)
  are the arithmetic. `factory/LoadedChunks` caches `hasChunk` per chunk.
- `FactoryNetwork.tickAll` now calls `tickEngine(tick, loaded)` (power, scheduler, clocks) and then the belt sync.
  `computeTickOrder` builds clock entries with a phase per connected line (union-find), each entry's feeders, and a
  lane's anchors (its ends and its feeders' positions).
- **Order fix.** Producer and container outputs now resolve to the lane they feed, as machine outputs already did.
  Upstream returned the raw position, which the depth-first order could not follow into a lane, so producers ticked
  before their lanes; now the order is downstream first everywhere, as the scheduler comment intends. A produced
  item first moves on the tick after it is handed over.
- Config: `measuredStepTicks`, `measuredBudgetMs`, `maxCatchUpSteps`. Command: `/manifold stats`. Chunk load and
  unload events mark the clock to re-sort components (`ManifoldEventHandlers`).
- Tests: `FactoryClockTest` (budget, deferral, catch-up cap, re-entry), `MeasuredClockTest` (live against measured,
  a 20-tick lane step against 20 single ticks, a line straddling the loaded border conserves items, 1,000 and 10,000
  measured components against the budget).

## Wired into the pack (#35, #1141, #1144, #1145)

- **Units (#35).** Every grid rate is watts; `rules/PowerUnits` holds the pack's rates (1 FE = 100 J, 1 FE/t =
  2,000 W) and Satisfactory's scale onto them: **1 Satisfactory MW = 10 kW** (a constructor draws 40 kW, a miner
  50 kW, the biomass burner gives 300 kW; beside them Crafts & Additions' alternator gives 144 kW). Screens print W
  with an SI prefix and three significant figures (`40.0 kW`); the menus' fields and getters are W-named, and the
  power debug commands take watts. Worlds saved before this hold MW numbers in their power nodes (4 read as 4 W).
- **FE edge.** `manifold:grid_interface` (`factory_power/grid_interface`) is a power-linkable block with
  `Capabilities.EnergyStorage.BLOCK`. Its `GridEnergyBuffer` (20,000 FE, 1,000 FE/t = 2 MW each way) is a
  `PowerGrid.Storage` node: when a network's supply falls short the grid draws on its stores, and a surplus fills
  them; FE pushed in is what the grid draws, FE in the store is what neighbours pull out, both at 2,000 W per FE/t.
  Storage never adds demand, so it cannot unpower a network or make machines flicker (the plan was a producer or a
  consumer re-registered each tick, which lags a tick and does). The store belongs to the
  network (`ForeignLines.energyBuffer`, saved under `adapters`; a block entity saved before that seeds it once from
  its own `StoredFe`), so it stays on the grid while its chunk is unloaded and leaves only when the block is broken.
  No GUI. Its model and loot are its own (see Art and Drops below).
- **Item edge.** The container exposes `Capabilities.ItemHandler.BLOCK` (`container/ContainerItemHandler`): hoppers,
  Create funnels and AE2 insert into it and extract from it. Each way moves one item a tick, as the container's own
  output does, from a `rules/TransferBudget` refilled by game time (a burst of 20), so the rate holds for any caller
  cadence or step size. Stacks with components are refused: a payload keeps only the item and count.
- **Machine kinds (data part of #1144).** `data/<ns>/manifold/machine_kind/<id>.json`: `power_w` (watts reserved while
  placed and linked; default 0) and `pollution_per_minute` (air while running; default 0, negative scrubs), loaded by
  `kind/ManifoldMachineKinds`. The id is the component's type: a machine's recipe `machineType`, a generator's type,
  and otherwise the block id (`PowerConsumingFactoryBlockEntity.getMachineKind`). Built in: `manifold:basic_machine`
  (40 kW, 0.5/min). The draw is reserved, not only while crafting: a machine that dropped its demand when idle would
  flicker on a short grid. Kinds are read when a block entity loads, so a `/reload` reaches placed machines when they
  next load.
- **Pollution (#1145).** `pollution/ManifoldPollution` is a sink with a static, replaceable instance (no-op by default):
  `emit(ServerLevel, GlobalPos, amount)`. Components report finished work to a `RunMeter` (a craft with its duration,
  a mined item with its interval, a burnt-out fuel item with its burn time), so the total does not depend on how the
  clock steps. The network gives each machine, producer and generator a `PollutionMeter` that gathers its kind's rate
  (`rules/PollutionAccumulator`) and emits once a second's worth has run. A producer's kind is saved with it.
  exile-compat installs the sink into Exile Core's air (`exile-compat/.../manifold/ManifoldAir`).
- **Adapters (#1144)**, package `adapter`. Other mods' machines join through the edges above, with no per-mod code
  and no Create API (capabilities only):
  - *Counting, loaded.* `ContainerItemHandler`, `ContainerTank` and `GridEnergyBuffer` report every real
    (non-simulated) crossing to an `EdgeFlows` listener, with its `Flow.Kind` (item, fluid in mB, energy in FE; the
    kind keeps an item and a fluid sharing an id apart); `ForeignLines` keeps a `ForeignEdge` per edge a foreign
    machine has used, with a `rules/RateMeter` per flow (kind, resource, in or out): a moving mean over the last
    minute in one-second buckets. Nothing polls a foreign machine.
  - *The fluid edge (#1272).* The container also exposes `Capabilities.FluidHandler.BLOCK` through
    `container/ContainerTank`: one fluid, 16,000 mB, 250 mB a tick each way from a `TransferBudget` (a burst of 20),
    fluids with components refused. Like the FE store, the tank belongs to the network (`ForeignLines.fluidTank`), so
    it keeps its fluid while the container is unloaded and an adapted line can draw from or fill it; it is saved under
    `adapters.tanks` (only tanks holding fluid), and dropped when the container is broken. Why the container and not a
    sibling tank block: a fluid-fed line (a mixer) usually turns fluid into items, so one block is its whole edge;
    the container's own model (item slots, its lane output, `Persisted`) is untouched, since the engine moves no
    fluid itself.
  - *Freezing.* Once a step (and when chunks change) each edge asks whether block entities run at it
    (`ServerLevel.shouldTickBlocksAt`, not `hasChunk`: a border chunk is loaded but runs no machines). When they stop,
    the meters freeze into the edge's record (rates per tick); when they run again the meters start afresh, and the
    next stop replaces the record unless that watch was under 5 seconds (`ForeignEdge.MIN_OBSERVED_TICKS`). A watch
    shorter than a minute uses what it saw. Records are saved with the network (`AdapterData`, optional
    `adapters` key; older saves load without it; a rate saved before the fluid edge has no `kind` and loads as an
    item, or energy for `manifold:fe`); a save also keeps a running edge's meters if they have 5 seconds.
  - *Grouping.* Edges in one dimension within `adapterLineRadius` blocks (default 8, on every axis) of each other,
    chained, serve one line (`rules/EdgeGrouping`). Zero clicks. Failure modes: a line whose edges sit further apart
    splits into a half that only takes (a sink: not replayed) and a half whose items come from nothing (not
    replayed), so it stops while unloaded rather than duplicate; two separate foreign lines within the radius merge
    and share one input limit (one running dry slows the other), and a hopper draining an engine container into a
    chest beside a line becomes part of it (its items vanish while replayed, as they would have left loaded).
  - *Replay.* Each group is an `AdaptedLine` (a `Steppable` on the factory clock, anchored on its edges, after the
    engine's components, in its first edge's phase). While the mod runs at any of its edges it does nothing; once it
    runs at none, `rules/LineReplay` replays the records against the edges' stores through `adapter/EdgeStore`
    (implemented by `Container`, `ContainerTank` and `GridEnergyBuffer`; `ForeignLines.storeAt` picks one by kind):
    input-limited (half the inputs, half the outputs; a full output backs it up), fractions of matter (items, mB)
    carried between steps, FE exact; a step allocates nothing. A line replays only if it gives the engine something
    and, when that is matter (items or fluid, `Flow.Kind.matter`), takes something (items, fluid or FE): a hopper
    emptying a chest into a container, or a pump filling the tank from a water source, would otherwise replay
    forever. A line giving only FE (a generator behind a grid interface) replays.
  - *Not simulated.* Create kinetics, stress and contraptions; the foreign block entities themselves (never loaded,
    never called). A record never refreshed (the line broken while loaded, then the chunk left within 5 seconds)
    replays until its inputs run dry. A fluid source with no engine input (a pump on a water source feeding a mixer
    directly) does not replay, as item sources with none (drills, cobble generators) do not.
  - *Pollution.* The foreign line's own pollution is unknown, so an adapted line emits nothing extra; the engine's
    own components keep emitting theirs.
  - `/manifold stats` adds a line: adapted lines, foreign edges, how many are replaying. `ForeignLines.simulateUnload`
    marks edges stopped for GameTests and debugging.
- Flywheel: compiled against (Flywheel 1.0.6 from Create 6.0.10's jar-in-jar, `extractCreateLibraries` in
  `build.gradle`, as `mods/exile-compat`); no visuals yet (#1147).

- **Drops (#1260).** Every placed Manifold block has a self-drop loot table (`data/manifold/loot_table/blocks/`); the multiblock filler drops nothing. `MultiblockDemolition.demolishFromFiller` now calls `destroyBlock(controller, true)`, so breaking a multiblock through a filler drops the controller; build-gun demolition takes its own path (refund, no drop).
  Every Manifold block is `requiresCorrectToolForDrops`, so the drops also need `data/minecraft/tags/block/mineable/pickaxe.json`, which lists the eight kept blocks (without it no tool was correct and nothing dropped).
- **Art (#1260).** `manifold:grid_interface` has its own model (`cube_bottom_top`, no facing) and textures, drawn by `python3 tools/textures/fe_machines.py`: a transformer, two copper coils banded in plastic on a laminated nickel core on the sides, two plastic bushings round copper studs on the top (the terminal face), a riveted steel base. Original, by the pack's pixel rules (`tools/textures/README.md`).

- **Cable spans (#1351).** `PowerLinkable.getMaxCableSpan()` (default `DEFAULT_CABLE_SPAN`, 32) is how far a cable may
  run from a block; `PowerLinkable.spanBetween` takes the shorter end. Satiscraftory's `CableItem` checks it; its
  transmission tower answers 128, and Exile Compat reads it as a MineTorio circuit wire's reach from a pole.

- **Research (#1145).** `manifold:lab` is a `Consumer` marked lab (takes only kits a queued technology costs, 1 s a
  kit, feeds `research.ManifoldResearch` loaded, measured or replayed). Technologies are MineTorio's JSON format from
  `data/<ns>/technology/` (`research.ManifoldTechnologies`, MineTorio's own namespace skipped; `define` adds one until
  the next reload, for GameTests). The lab's item edge, `LabItemHandler` (`Capabilities.ItemHandler.BLOCK` on every
  `LabBlock`): one insert-only slot taking what the lab accepts, so a Create funnel or chute at the end of a kit line
  feeds it (the lab is Act 1, lanes are cut and containers are Act 6). It is not an adapter edge: a replayed foreign
  line gives only into containers. What a technology unlocks goes to an installed sink (exile-compat writes Exile
  Core patterns). The pack's kits, kit recipes and technology files are data outside this mod
  (`tools/progression/generators/research`).
- **Ports meet Create (#2369, one belt).** `factory_component.PortItemHandlers` gives every `ProducerBlock` (a miner's
  output buffer, extract only), `GeneratorBlock` (a burner's fuel, insert only, what it burns) and `MachineBlock` (each
  face as its panel assigns it: an input face takes that input, an output face gives that output) a
  `Capabilities.ItemHandler.BLOCK`, so Create's funnels, chutes, belt ends and arms work the buildings with no second
  item network. Uncompiled; the in-game check is a funnel off a miner onto a Create belt and a chute into a burner.

## Known gaps (to check in a dev client)

- The multiblock GUI preview's framing and lighting were set by reasoning, not by eye (TODO in
  `MultiblockGuiRenderer`).
- Belt, cable and preview rendering compile and follow upstream's geometry, but no client has run them yet.

## Updating from upstream

Upstream targets 26.1; a pull brings the 26.1 APIs back. Diff upstream between `a8ab842` and the new commit, then
apply the logic changes by hand on top of this port, keeping the shims.
