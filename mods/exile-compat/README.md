# Exile Compat

`exile_compat`: compatibility patches between mods in the pack. Each patch is a `CompatPatch` entry naming
our mixins and the mods they touch; it applies only when all of them are loaded (`CompatMixinPlugin`, and the same check
in the MixinSquared adjuster and canceller), so the jar is harmless in a pack without them.

MixinSquared (Bawnorton, MIT) is nested in the jar (jar-in-jar), so the pack needs no separate entry for it.

## Patches

| Patch | Mods | What it does |
|---|---|---|
| `SABLE_PARTICLE_CONTACTS` | Sable 2.0.6 | Client only. Use a smaller temporary set for particles with zero or one ship contact. Preserve FastUtil traversal order for overlapping ships. See [checks](../../docs/performance.md#sable-particle-contacts). |
| `SABLE_PORTAL_COLLISION` | Sable, Immersive Portals | Both `@Redirect` `Entity.collide` in `Entity.move`. `PortalCollisionAdjuster` lowers Immersive Portals' redirect to `require = 0` (Sable's wins), and `SableCollidePortalMixin` wraps the vanilla `collide` inside Sable's handler with Immersive Portals' collision step (`PortalCollision`, copied from 6.0.7). |
| `SABLE_PORTAL_TRACKING` | Sable, Immersive Portals | Immersive Portals overwrites `ChunkMap.TrackedEntity.updatePlayer`, so Sable's `TrackedEntityMixin` cannot apply. `CompatCanceller` cancels that one mixin and `SableTrackingPortalMixin` tracks a sub-level entity from the chunk it appears in, inside Immersive Portals' `ip_updateEntityTrackingStatus`. |
| `SABLE_PORTAL_STANDUP` | Sable, Immersive Portals | Client only. Immersive Portals overwrites `Player.canPlayerFitWithinBlocksAndEntitiesWhen` at priority 1000, and Mixin refuses Sable's same-priority `player_standup.PlayerMixin` wrap inside it (client crash at start-up). `CompatCanceller` cancels Sable's mixin and `SableStandupPortalMixin` (priority 1500) applies the same `noCollision` + sub-level check to Immersive Portals' method. |
| `SABLE_PORTAL_ENTITY_GETTER` | Sable, Immersive Portals | Sable replaces the level's entity getter with `SubLevelInclusiveLevelEntityGetter`; Immersive Portals casts the getter to its `IELevelEntityGetterAdapter` accessor in every nearby-portal lookup, so the client crashed with a `ClassCastException` as soon as a portal was in view. `SableEntityGetterPortalMixin` gives Sable's wrapper that accessor, passed through to the vanilla getter it wraps. |
| `NUMISMATICS` | Create: Numismatics, Exile Core, Exile Commons | Numismatics' machines on the pack's four coins (#507), in `numismatics/` and `mixin/numismatics/`. Its six denominations are revalued in copper (`Denominations`: 1c, 10c, 1s, 10s, 1g, 10g, named by our lang keys), so a spur is one copper. Vendor and Brass Depositor prices are paid from the Core purse (`Purse.pay`, which values forged coins at 0) and a Vendor buying pays into it; the Andesite Depositor takes its coin's worth the same way. A machine with no card banks its takings in its owner's account, and a Vendor with no card buys out of it. Every `BankAccount` reads and writes the Town Ledger (`LedgerAccounts`: one id across towns, summed; rises banked where most of it is, falls taken from the richest town first; before any town exists Numismatics keeps the balance and moves it in later). No Numismatics coin is ever made: new accounts start empty, coin slots show and give nothing, and the coins are in `#c:hidden_from_recipe_viewers`. Prices stay as owners set them (not indexed to the price level). GameTests: `./gradlew :exile-compat:runGameTestServer -PwithNumismatics`. |
| `UNDERGARDEN_DENIZEN_SPEARS` | The Undergarden | Denizens throw the Tinkers javelin they spawn with (#331). `DenizenSpearAttackGoal.canUse` also accepts `#exile_compat:denizen_spears`, and `Denizen.performRangedAttack` gives its `ThrownSpear` a copy of the held javelin (`undergarden/DenizenSpears`, `mixin/undergarden/`). Targets named by string: no Undergarden jar at compile time. Pinned against The Undergarden 0.9.6; when it updates, re-read those two methods. |
| `MORE_MOB_VARIANTS_PAYLOADS` | More Mob Variants: Renewed | The dedicated server boots with it (#631). Its `registerPayloads` hands the two client-bound payloads to method references into `MoreMobVariantsClient`, whose linking loads renderer classes a server lacks. On a dedicated server `mixin/moremobvariants/ServerPayloadsMixin` registers the same three payloads instead: the request goes to the mod's own `handleClientRequest`, and the client-bound two get empty handlers. Compiled against V1.0.0 (its only release); when it updates, re-read `registerPayloads`. |
| `NTGL_CONFIG_LISTING` | NTGL | The client froze for many minutes on Singleplayer, and every world load and `/reload` stalled (#1072). NTGL 3.2.0's `ConfigUtils.getConfigMap` calls `ResourceManager.listResources` on its config folder once per item, and its equipment loader passes every item, so each reload walked every namespace of every pack tens of thousands of times. `mixin/ntgl/ConfigListingMixin` redirects that call to `listing/ListingCache`: one walk per folder per reload (keyed weakly by the reload's `ResourceManager`), filtered per item, so each item gets the same map. Target named by string: no NTGL jar at compile time. Pinned against NTGL 1.21.1-3.2.0; when it updates, re-read `ConfigUtils.getJsonResources`. |
| `WEATHER2_LEAF_COLOURS` | Weather2, CoroUtil | Client only. Weather2 1.21.0-2.8.7's `ParticleTexLeafColor` calls `CoroUtilColor.getColors(BlockState)`, which CoroUtil 1.21.0-1.3.8 (the last CoroUtil for 1.21.1) ships without, so its scene-enhancer thread threw `NoSuchMethodError` for every windblown leaf and none appeared (#1096). `mixin/weather2/LeafColorMixin` redirects the call to `weather2/LeafPalette`: up to four mean colours of the block's particle texture (opaque pixels, 4-bit buckets), rarest first, since Weather2 picks the last entry most often and multiplies it by the block tint. Targets named by string: no Weather2 jar at compile time. When either mod updates, re-read `ParticleTexLeafColor.<init>`. |
| `CC_TABS_ON_DEMAND` | CC: Tweaked | CC: Tweaked 1.122.0's `CommonHooks.onServerStarted` rebuilt every mod's creative-tab contents on the server, only so a computer's detailed item info can list `itemGroups`. In this pack (Tinkers' tool tabs, Railways' palettes and the rest) that held the server thread for 10 to 75 s between "Done" and the started handlers on every dedicated-server start and singleplayer world load (#968, #1095), and in singleplayer it ran on the server thread while the client built its own tabs. `mixin/cctweaked/StartupTabsMixin` drops that call; `ItemGroupsMixin` builds the tabs (`cctweaked/TabsOnDemand`, once per server, on the server thread) the first time `ItemDetails.getItemGroups` is asked, so that first query pays the build instead. GameTest: `./gradlew :exile-compat:runGameTestServer -PwithCC`. Targets named by string; when CC: Tweaked updates, re-read those two methods. |
| `ELECTRICITY_LAZY_TEXTURES` | Create: Advanced Electricity | Its camera (rendered on the server) colours blocks from a texture table a client uploads. The mod's client sampled every block in the registry once after join: a render-thread freeze and every block model pinned under ModernFix's dynamic resources (#1047). `mixin/electricity/BlockTextureSamplerMixin` keeps that sampler off. Instead (#1265) `BlockTexturesMixin` notes each block `BlockTextures.of` finds no colours for (`electricity/CameraTextures.miss`, a `@Redirect`: it runs per camera ray), the server tick asks one player with our channel for up to 128 at a time (`TextureRequest`, an optional payload), the client samples just those, 16 a tick, with the mod's own `face` sampler (`electricity/CameraTextureSampler`, through `BlockTextureSamplerAccess`) and uploads them in the mod's format through its own `BlockTexturesPacket`; `receive` merges uploads (only ids asked for) instead of taking one and replacing the table. At most 4,096 blocks per server run (about 2 KB each); asks unanswered in 30 s are dropped and asked again on the next miss. Compiled against Advanced Electricity 1.0.10 (CurseMaven); when it updates, re-read `BlockTextures.of/receive` and `BlockTextureSampler.face/deflate`. |
| `UNLOAD_CUT_IDS` | none | Blocks and items the progression ledger cuts in a mod the pack keeps are never registered, so they cost no heap, models or recipes (#1106). Most mods only hide content; there is no switch that stops registration. `mixin/unload/RegisterEventUnloadMixin` cancels NeoForge's `RegisterEvent.register(key, name, supplier)` (every `DeferredRegister`; the supplier is never called) and the helper `register(key, consumer)` hands out (its lambda, pinned against NeoForge 21.1.267) for a cut id (`unload/CutIds`). Lists in `pack/config/exile_compat/unload.json`: `cut` (per namespace) and `crops` are generated by `tools/progression/unload.py --write`; `enabled`, the namespaces actually pruned, is kept by hand. A mod goes in `enabled` only once a boot shows it starts without its cut ids: code of its own that reaches a refused block or item (a block entity type, a block item, a tab) crashes at start-up. The file ships to server and client, so both build the same registries. A mod that calls `Registry.register` itself is not reached. |
| `MINETORIO_NO_HAND_CRAFTING` | MineTorio | Client only. MineTorio's hand crafting is cut (Ian, 2026-12-02). `mixin/minetorio/NoHandCraftKeyMixin` keeps its key out of `ClientSetup$ModBus.registerKeys` and unbinds it (a `KeyMapping` listens on its default key, G, even unregistered). Target named by string. Pinned against MineTorio beta.112; when it updates, re-read that method. |
| `MINETORIO_HIDDEN_TABS` | MineTorio | Client only. The tab row beside the inventory has no Hand crafting, Power suit or Research tab (Ian, 2026-12-02). `mixin/minetorio/HiddenTabsMixin` redirects `Tab.ordinal()` in `ScreenTabs.slot` and `pageOf`, so those tabs get no place and the rest close up; its `HIDDEN` set names them. The Research (Y) and Armor Grid (V) keys are not touched. Target named by string. Pinned against MineTorio beta.112; when it updates, re-read those two methods. |
| `MINETORIO_KIT_TABS` | MineTorio | Client only. The same row beside the inventory takes the UI kit's parchment and ink in place of vanilla's greys. `mixin/minetorio/KitTabsMixin` changes the light tabs' colour constants in `ScreenTabs.body` and `onRender`; the dark tabs on MineTorio's own screens stay. Target named by string. Pinned against MineTorio beta.112; a colour it no longer uses fails the mixin. |
| `MYSTICAL_CUT_CROPS` | Mystical Agriculture | Its cut crops (26: the mob and odd-resource crops) are taken out of its crop map in `onRegisterCrops`, after MA's own plugin and before it registers the crop blocks, essences and seeds (`unload/CutCropsPlugin`, `unload/CutCrops`, by reflection on `CropRegistry.crops`; #1231). Applies once `mysticalagriculture` is in `unload.json`'s `enabled`. Compiled against MA 8.0.29; when it updates, re-read `CropRegistry.onRegisterBlocks`. |

Pinned against Immersive Portals 6.0.7 and Sable 2.0.6 (`gradle.properties`, the same files as `pack/mods/`). When
either updates, re-read the two upstream mixins (`common.collision.MixinEntity`, `common.entity_sync.MixinTrackedEntity`;
`common.collision.MixinPlayer_Collision`; `entity_sublevel_collision.EntityMixin`, `entity_tracking.TrackedEntityMixin`,
`player_standup.PlayerMixin`), run `pack/tools/mixin-clash/run.sh` for new clashes, and re-run the boot test with
`BOOT_HOLD=120` (pack/BOOT-TEST.md runs 10-12).

Numismatics is pinned at 1.1.0+neoforge-mc1.21.1 with Create 6.0.10 (`gradle.properties`). When it updates, re-read
`SliderStylePriceBehaviour.deduct/pay`, `AndesiteDepositorBlock.useItemOn`, `VendorBlockEntity` and
`AbstractDepositorBlockEntity.addCoin/lazyTick`, `BankAccount.getBalance/setBalance/save`, and the coin slots, then rerun
its GameTests. Not checked in a client yet: the price screens' labels and coin icons, and that our
`assets/numismatics/lang` lines win over Numismatics' own (the `ordering="AFTER"` dependency).

## Extinguishing (the Aether and every other mod's flames)

The Aether forbids fire; Aether Addon: Enhanced Extinguishing gives vanilla's torch, wall torch and lantern
extinguished forms there. `extinguish/` does the same for every other mod's burning block (283 of them, from 14 mods'
twins plus 75 lit-state blocks and 23 jack o'lantern swaps; Ian, 2026-11-29: "extend it throughout the mod").

- **Where:** biomes in `#exile_compat:snuffs_flames` (holds `#aether:ultracold`, so it is empty without the Aether).
- **What burns:** `#exile_compat:burns`. Placed there, a burning block goes out at once (`Extinguishing.onPlace`):
  its lit-like property turns off (`lit=false`, Twilight's `lighting=none`), or it swaps to its real unlit block
  (Chipped's jack o'lanterns to their carved pumpkins, Dusty's beet o'lantern to the carved beetroot), or it becomes its
  **snuffed twin** `exile_compat:snuffed/<ns>/<path>` (`SnuffedBlock`). A block with none of these (Framed Blocks'
  torches, which keep their camouflage in a block entity) will not place there.
- **Snuffed twins** copy the source's states, shape, sounds and drops (breaking one gives the source item back), give no
  light and no flame particles, and draw with the flame charred out of the textures (Macaw's, Chipped, Dusty and Quark
  paper darkens instead). An igniter (`#exile_compat:igniters`) relights one anywhere flames can burn.
- **Igniters** (flint and steel, fire charge, Tinkers' flint and brick, the Diesel Generators lighter, Exile's bow
  drill) are banned in `#aether:ultracold` by the Aether's own item ban (`data/exile_compat/recipe/aether/`).
- **Generated:** `tools/extinguish/gen_snuffed.py` writes `data/exile_compat/extinguish/snuffed.json`, the `burns` and
  mining tags, the twins' blockstates, models and charred textures, and the `ordering="AFTER"` block in
  `neoforge.mods.toml` (so every twin's source is registered before ours). Rerun it when a lighting mod is added; its
  README says how to review the textures. At start-up the live block decides: a twin source that turns out to have a
  lit-like property or a block entity gets no twin.
- GameTests (`ExtinguishGameTest`): `./gradlew :exile-compat:runGameTestServer`.

## Vehicle parts in every pack wood and metal (#958)

Logical completion of two vehicle mods' material sets (`trains/`):

- **Tracks** (`PackTracks`): Steam 'n' Rails lays track only in vanilla's and Quark's woods. Every other wood family
  variant with planks and a slab gets `exile_compat:track_<wood>`, a Create track material registered as Steam 'n'
  Rails registers its own compat woods, and only when the wood's mod is loaded. The slab is the sleeper (sequenced
  assembly through `create:incomplete_track`); `PackTracksClient` wraps the models in Create's `TrackModel`.
- **Metal parts** (`MetalTrainParts`): Bells & Whistles' pilot, bogie steps and grab bars, its own block classes, in
  every metal family variant it lacks (`exile_compat:<metal>_pilot`, `_bogie_steps`, `_grab_rails`). Its door steps
  are cut in the ledger, so none are made.
- **Generated:** `python3.13 tools/gen_train_parts.py` (Pillow, numpy and the pack's jars in pack-run) writes the
  table `exile_compat/train_parts.json` that registration reads, from the family manifest, plus blockstates, models,
  textures (Steam 'n' Rails' oak track and B&W's copper parts recoloured to the wood's planks ramp and the metal's
  `tools/textures/palette.json` ramp), loot, tags, recipes, names and the manifest's `train_track`, `train_pilot`,
  `bogie_steps` and `grab_rails` members. `--check` exits 1 when an output is stale. Rerun it when a wood or metal joins.
- GameTests (`TrainPartsGameTest`): each loaded wood's track is registered, tagged, valid for Create's track block
  entity and has its recipe; each metal has its three parts.

## Build

`./gradlew :exile-compat:build` from the repository root; the jar lands in `mods/exile-compat/dist/exile_compat.jar`.
Sable's API (Sable Companion) is nested inside Sable's jar, so the build extracts it to compile against
(`extractSableCompanion`); Create's nested Flywheel and Ponder are extracted the same way (`extractCreateLibraries`), and
Exile Core and Exile Commons are projects in the root build: `./gradlew :exile-compat:build`.
