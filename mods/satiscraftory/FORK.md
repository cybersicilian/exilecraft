# Satiscraftory, forked for Friendsgiving 2027

Upstream: https://github.com/StainlessStasis/Satiscraftory, the `main` module (Satiscraftory 0.6.2-alpha), commit
`a8ab842` (a8ab84212be185a9199c3aee3fffb3ecc63591cc, 2026-11-13; Minecraft 26.1.2, NeoForge 26.1.2.78, Java 25).
The commit "Import Satiscraftory (main module) upstream as-is" is upstream's files unchanged, so
`git diff <that commit> -- mods/satiscraftory` is the whole port.

**Licence.** GPLv3 (`LICENSE`), unlike its engine: Manifold (`mods/manifold`) is MIT. Satiscraftory links Manifold;
that is fine in this direction (MIT code can be used by GPL code). Anything we ship that is derived from this module
stays GPLv3 with its source available. `ATTRIBUTIONS.md` (Satisfactory-derived art, freesound.org sounds, several of
them CC BY 4.0, which needs the credit kept) is carried over unchanged and must ship with the mod.

Why a fork: the factory content on top of the pack's simulation engine (#1139, #1141; design
`docs/simulation-engine.md`, content `docs/progression/families/factory-sim.md`): miners on resource nodes, the
biomass burner, power poles, belts Mk1-3, the build gun (build costs, lane mode, demolition), the resource scanner,
and tier unlocks. What of it the pack keeps, merges or cuts is a design call for #1139, not part of the port.

## Build

Java 21, ModDevGradle 2, NeoForge 21.1.267, Parchment 2024.11.17, like `mods/manifold`. Depends on Manifold
(`io.github.stainlessstasis:manifold`) and Resource Nodes (`com.jamming_dino.jd_resource_nodes:jd_resource_nodes`,
`mods/resource-nodes`, Apache-2.0, which a GPLv3 mod may use), both required and resolved from included builds:
`settings.gradle` here includes `../manifold` and `../resource-nodes` (substituted by hand: its root project is named
after its folder). Neither is jar-in-jar'd: the pack installs `manifold.jar` and `jd_resource_nodes.jar` beside
`satiscraftory.jar`.

    ./gradlew -p mods/satiscraftory build     # writes dist/satiscraftory.jar
    ./gradlew :satiscraftory:compileJava      # the same from the root composite

There are no tests in this module (upstream has none); the engine's tests are Manifold's.

## What the port changed

Every non-mechanical change says `1.21.1 port` in a comment. It ports against Manifold's shims
(`io.github.stainlessstasis.manifold.port`, see `mods/manifold/FORK.md`), so most of upstream's code shape stays.

Mechanical, everywhere: the same list as Manifold's FORK.md (unnamed `_` variables named, `Identifier` ->
`ResourceLocation`, jspecify -> JetBrains annotations, `getValue` -> `get` on registries, `ChunkPos` accessors,
`SUCCESS_SERVER`, `sendOverlayMessage`, permissions), plus `ClientPacketDistributor.sendToServer` ->
`PacketDistributor.sendToServer`, `RenderTypes::x` -> `RenderType::x`, `Vec3.x()` -> `.x`, `new Vec3(BlockPos)` ->
`Vec3.atLowerCornerOf`, `ServerPlayer.level()` -> `serverLevel()` where a `ServerLevel` is needed.

Data (datagen dropped, as in Manifold; its committed output in `src/generated` is kept and converted by hand):
- 26.1 item model definitions (`assets/satiscraftory/items`) became `models/item` parents; the belts point at
  Manifold's `belt_straight_item`.
- Recipe ingredients (26.1 bare strings) became 1.21.1 `{"item": ...}` / `{"tag": ...}` objects.
- The resource node's `cluster_size` was 26.1's `minecraft:trapezoid` (1..4, plateau 2), which 1.21.1 lacks; it is a
  `minecraft:clamped_normal` (mean 2.5, deviation 1, 1..4) in the configured features and in `SCResourceNodes`, which
  keeps the bias towards 2-3 nodes per cluster. `IntProviders.NON_NEGATIVE_CODEC` -> `IntProvider.NON_NEGATIVE_CODEC`.

Server side:
- Saved data (`TierUnlockData`, `SpawnGuaranteeData`, `ResourceNodeData`) keeps its `TYPE` constants through
  Manifold's `port/SavedDataType`; `TYPE.get(storage)` replaces `storage.computeIfAbsent(TYPE)`, and each class
  saves through `TYPE.save`. `server.getDataStorage()` (26.1) is the overworld's storage.
- Block entities save and load through `port/ValueInput`/`ValueOutput`; the miner's menu opens through
  `port/MenuDataProvider`.
- `DeferredRegister.Blocks.registerBlock` takes the properties, not a supplier; `propagatesSkylightDown` has 1.21.1's
  three arguments.
- Events: `BreakBlockEvent` -> `BlockEvent.BreakEvent`; `TriState` is NeoForge's; reload listeners register through
  `AddReloadListenerEvent` (no id); `ChunkEvent.Load.getChunk()` is checked for a `LevelChunk`.
- The guaranteed iron node near spawn is placed around `getSharedSpawnPos()` (26.1: the server's respawn data).
- `AnimationState.copyFrom` is Manifold's `PhasedAnimationStates.copy`.

Client side:
- Models extend Manifold's `StatefulModel`/`PoweredFactoryModel`; keyframe animations bake through
  `port/client/BakedAnimation`; renderers extend Manifold's 1.21.1 `MultiblockRenderer` (`MODEL_Y_OFFSET` is
  Manifold's copy of 26.1's `EntityModel.MODEL_Y_OFFSET`).
- The demolition outline and lane route previews dispatch from `RenderLevelStageEvent` through
  `port/client/SubmitCustomGeometryEvent`; the scanner's render hook checks for `Stage.AFTER_LEVEL`.
- HUDs are `LayeredDraw.Layer`s (26.1 `GuiLayer`); screens use `GuiGraphics` (`item` -> `renderItem`),
  `renderBackground` (the blur draws first: 1.21.1 draws it immediately, 26.1 sorted it below), and
  `mouseClicked(x, y, button)`.
- Key category: a translation key string (`key.category.satiscraftory.building`, already in the lang file), not a
  registered `KeyMapping.Category`.
- The biomass burner's leaf particles use oak-leaf block particles (26.1's tinted leaves particle, coloured
  `0xFFB07A2E`, does not exist in 1.21.1).

## Pack wiring

- **Power in W (#35).** Satisfactory's MW are scaled onto the pack's watts at 1 MW = 10 kW (Manifold's
  `rules/PowerUnits`): the biomass burner gives 300 kW, the miner screen prints W (`50.0 kW`).
- **Machine kinds from data.** The miner's draw and pollution come from `data/satiscraftory/manifold/machine_kind/
  miner_mk1.json` (50 kW, 1 air/min while mining), its block id; `DEMAND_MW` is gone. The constructor is Manifold's
  `manifold:basic_machine` (40 kW, Manifold's data). `satiscraftory/biomass.json` gives the burner 2 air/min while it
  burns (a lit furnace's rate). New Satiscraftory machines add a file, not code.
- The creative tab lists Manifold's grid interface (the FE edge).

- **One node system (#1141).** Satiscraftory's own nodes are off: its biome modifiers are `neoforge:none`,
  `generateResourceNodes` defaults to false and the guaranteed iron node near spawn follows it. Its node blocks
  (`satiscraftory:iron_resource_node`, `copper_resource_node`) stay registered for old worlds; they have no items.
  The miner mines Resource Nodes' nodes instead: placed within 5 blocks of a `jd_resource_nodes` node no other
  miner mines, it links to the nearest (`MinerNodeLinks`, one server-wide saved file: the node, its item and purity,
  and the miner's strain account). Its producer gets a node meter (`NodeHarvestMeter`, a Manifold `RunMeter` that
  also passes pollution on): each item is `1 / yield` of a harvest of strain, the next item takes `refill / yield`
  ticks at the strain the node now carries, and a spent node stops the miner. So the miner mines exactly as fast as
  the node refills (purity yield, strain stretch), keeps running unloaded on the engine, and every second while both
  are loaded it settles the strain it owes (`NodeStrainAccess.addStrain`) and takes back the node's real strain, so a
  pressurizer's relief or a player's hand harvest counts. The Mk1 miner's own 20-tick interval no longer applies.
  Drill particles come from the node's ore.
- **Items onto the pack's tags (#1141).** `iron_plate`, `iron_rod`, `copper_sheet` and `wire` are in `c:plates/iron`,
  `c:rods/iron`, `c:plates/copper` and `c:wires/copper` (`src/main/resources/data/c/tags/item/`), so Almost Unified
  folds them into the pack's items and hides them; their crafting recipes are gone. The constructor's machine recipes
  name the pack's items (the engine matches item ids, so they use Almost Unified's preferred item of each tag).
  `screws` stay (no live screw in the pack: `tfmg:screw` is cut) and the `cable` stays (the grid's power link); both
  craft from tags. The scanner, build gun and cable cutter recipes take tags.
- **Tier unlocks cut (#1141).** `TierUnlocks.isTierReachedOnServer` is always true and the build gun offers every
  building; research (#1145), recipes and building costs set progression. Manifold's consumer (a void sink) is out of
  the build gun's catalogue and has no building cost.
- **Building costs take tags.** A `building_costs` input is `{"itemId", "amount"}` (upstream's form) or
  `{"tag", "amount"}` (`building/CostInput`): any item of the tag pays it, a refund gives the tag's first item. The
  costs pay in each act's materials: miner, container, biomass burner, power pole at Act 6; belt Mk1, splitter,
  merger, constructor at 7; belt Mk2 at 8; belt Mk3 at 9 (the files are the numbers).
- **Loot tables (#1260).** The miner, belts, power pole and biomass burner drop themselves (and Manifold's blocks).

## Stubbed (TODO)

- **Resource scanner pulse.** `ScanEffectRenderer` drew a full-screen pass with a 26.1 `RenderPipeline`, GPU
  buffers and `shaders/core/scan_effect.fsh`; none of that exists in 1.21.1. The ping keeps its timing and the HUD
  still lists results, but no pulse is drawn. To do: a `ShaderInstance` from `RegisterShadersEvent` (as Scannable's
  own 1.21.1 branch does) with the uniforms set directly, and the `.fsh` rewritten for 1.21.1's GLSL 150 core
  shaders. `ScanEffectPipeline` was removed.

## Known gaps (to check in a dev client)

- Nothing has run yet (no game runs, 2026-11-30): models, animations, HUDs, the build menu and the miner screen
  compile against the shims but are unchecked by eye; the miner on a Resource Nodes node, its strain settling, the
  tag costs and the loot tables are compiled only.
- The resource scanner and `/findnode` read Resource Nodes' nodes (#1271, built 2026-11-30, unrun): the scanner's
  radial lists Resource Nodes' kinds (`api/NodeFinder.kinds()`, one per yield: iron, tin, ...), the target travels as
  the kind's yield id, and a scan lists the 24 nearest known nodes of the kind within `resourceScannerRange` with their
  purity; `/findnode <kind>` the five nearest at any distance. "Known" is Resource Nodes' node index: nodes whose
  chunk has loaded at least once (no chunk is loaded or scanned), as Satiscraftory's own cache was nodes already
  generated. Satiscraftory's own index is no longer read by either.
- A miner's strain account is per miner; if its node is broken for good while the miner is unloaded, the miner learns
  it at its next settle (when loaded) and goes idle.

## Updating from upstream

Upstream targets 26.1. Diff upstream's `main` between `a8ab842` and the new commit and apply the logic changes by
hand on top of this port, keeping the shims; regenerate nothing (there is no datagen here), but convert any new
generated JSON the same way.
