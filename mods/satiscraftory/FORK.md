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
(`io.github.stainlessstasis:manifold`), resolved from the included build: the root composite includes both, and
`settings.gradle` here includes `../manifold` for a build on its own. Manifold is not jar-in-jar'd: the pack installs
`manifold.jar` beside `satiscraftory.jar`.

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

## Stubbed (TODO)

- **Resource scanner pulse.** `ScanEffectRenderer` drew a full-screen pass with a 26.1 `RenderPipeline`, GPU
  buffers and `shaders/core/scan_effect.fsh`; none of that exists in 1.21.1. The ping keeps its timing and the HUD
  still lists results, but no pulse is drawn. To do: a `ShaderInstance` from `RegisterShadersEvent` (as Scannable's
  own 1.21.1 branch does) with the uniforms set directly, and the `.fsh` rewritten for 1.21.1's GLSL 150 core
  shaders. `ScanEffectPipeline` was removed.

## Known gaps (to check in a dev client)

- Nothing client-side has run yet: models, animations, HUDs, the build menu and the miner screen compile against the
  shims but are unchecked by eye. Neither has the world generation of resource nodes.

## Updating from upstream

Upstream targets 26.1. Diff upstream's `main` between `a8ab842` and the new commit and apply the logic changes by
hand on top of this port, keeping the shims; regenerate nothing (there is no datagen here), but convert any new
generated JSON the same way.
