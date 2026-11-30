# Manifold, forked for Friendsgiving 2027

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

Tests: `src/test/java` (`BeltLaneTest`, `SplitterTest`, `PowerGridTest`, `FactoryClockTest`, `MeasuredClockTest`;
upstream has none for the core) and
`gametest/ManifoldGameTests` (a producer feeds a machine through a 16-block lane far outside any loaded chunk, across
a chunk border, and the machine's output reaches a consumer; no chunk gets loaded).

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

## Not changed yet (where the pack's rules hook in)

- **Power units (#35).** The grid is unit-free doubles that upstream's content treats as MW
  (`MachineBlockEntity.DEMAND_MW`, the `MW` strings in `GeneratorScreen`/`MachineScreen`). The pack's units are W
  and J, with FE at the edges at 1 FE = 100 J, so 1 FE/t = 2,000 W. The hook is `factory_power/network/PowerGrid`:
  supply and demand enter through `registerProducer(pos, rate)` and `registerConsumer(pos, rate, listener)` and are
  summed per network in `tick()`. Plan: rates in W; an FE edge component (a grid node with an `IEnergyStorage`
  capability) registers as a producer of `feIn * 2000` W or a consumer of `feOut * 2000` W each tick; the screens
  print W. Nothing converts yet.
- Machine kinds from data, adapters, pollution: phases of #1139, not started.
- Flywheel: compiled against (Flywheel 1.0.6 from Create 6.0.10's jar-in-jar, `extractCreateLibraries` in
  `build.gradle`, as `mods/exile-compat`); no visuals yet (#1147).

## Known gaps (to check in a dev client)

- The multiblock GUI preview's framing and lighting were set by reasoning, not by eye (TODO in
  `MultiblockGuiRenderer`).
- Belt, cable and preview rendering compile and follow upstream's geometry, but no client has run them yet.

## Updating from upstream

Upstream targets 26.1; a pull brings the 26.1 APIs back. Diff upstream between `a8ab842` and the new commit, then
apply the logic changes by hand on top of this port, keeping the shims.
