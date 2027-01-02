package com.cybersicilian.exile.compat;

import com.cybersicilian.exile.compat.unload.CutAudit;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.neoforged.fml.loading.LoadingModList;

/**
 * One compatibility patch: the mixins of ours that carry it, the third-party mixin it replaces (if any) and the mods it
 * touches. A patch applies only when every one of those mods is loaded, so the compat jar is safe in a pack that drops
 * either side.
 */
public enum CompatPatch {
    // #3851. Each adapter loads only alongside the native filter engine and its own host.
    FLOWER_ITEM_RULES(Set.of("FlowerRulesMixin"),
            Set.of(), "create", "botania"),
    SALEPOINT_ITEM_RULES(Set.of("SalepointRulesMixin"),
            Set.of(), "create", Mods.NUMISMATICS),
    READOUT_ITEM_RULES(Set.of("LevelEmitterMixin", "StorageWatcherMixin", "MonitorRulesMixin", "MonitorRefreshMixin", "MonitorWatcherMixin"),
            Set.of(), "create", "ae2"),
    EXPRESSION_ITEM_RULES(Set.of("ExpressionBusMixin", "StorageRefreshMixin", "BusInteractionMixin", "ExpressionNoticeMixin"),
            Set.of(), "create", "ae2", "extendedae"),
    FILTER_TIERS(Set.of("TieredFilterMixin", "FilterTabsMixin"), Set.of(), "create"),
    ARS_ITEM_RULES(Set.of("CatalogRulesMixin", "AllayJarMixin", "WhirlisprigMixin", "RewardRulesMixin", "ArsFrameMixin", "ArsDetectorMixin", "ArsRepositoryMixin", "CreateScrollMixin", "ScrollEntriesMixin", "StarbuncleRulesMixin"),
            Set.of(), "create", Mods.ARS_NOUVEAU),
    BACKPACK_ITEM_RULES(Set.of("BackpackRulesMixin", "BackpackSamplesMixin"),
            Set.of(), "create", "sophisticatedcore"),
    REFILL_ITEM_RULES(Set.of("RefillRulesMixin", "UpgradeStorageAccessMixin"),
            Set.of(), "create", "sophisticatedcore", "sophisticatedbackpacks"),
    GOLEM_ITEM_RULES(Set.of("GolemRulesMixin"),
            Set.of(), "create", "modulargolems"),
    NETWORK_ITEM_RULES(Set.of("NetworkPartitionMixin", "ExportRulesMixin"),
            Set.of(), "create", "ae2"),
    EXTENDED_ITEM_RULES(Set.of("PreciseStorageMixin", "PreciseExportMixin", "ThresholdExportMixin"),
            Set.of(), "create", "ae2", "extendedae"),
    /** Size the per-move particle scratch space for sparse ship contacts on the client. */
    SABLE_PARTICLE_CONTACTS("ParticleContactsMixin", null, Mods.SABLE),
    /** Sable's physics step skipped in a dimension with nothing to simulate: the idle tick lag of #203. */
    SABLE_IDLE_PHYSICS("SableIdlePhysicsMixin", null, Mods.SABLE),
    /**
     * Sable's physics block properties are written into the block states once per data read instead of once per level
     * loaded, ~20 identical passes in a world of ~20 dimensions ({@code sable.BlockPropertiesOnceMixin}; fifth pass,
     * #2261 item 13).
     */
    SABLE_BLOCK_PROPERTIES_ONCE("BlockPropertiesOnceMixin", null, Mods.SABLE),
    /**
     * A sub-level's plot chunks are sent with their data attachments when a player starts tracking it: Sable sends them
     * past the vanilla sender, so NeoForge never synced them ({@code sable.SubLevelAttachmentSyncMixin}, #1597).
     */
    SABLE_SUBLEVEL_ATTACHMENTS("SubLevelAttachmentSyncMixin", null, Mods.SABLE),
    /** Exile Core's paint moves with the blocks Sable moves into and out of sub-levels ({@code sable.SablePaintMoveMixin}, #1597). */
    SABLE_PAINT("SablePaintMoveMixin", null, Mods.SABLE, Mods.EXILE_CORE),
    /** Create's builder pack uses Sable's moving decks and cannot boost a second flight system. */
    BUILDER_HOVER(Set.of("HoverContextMixin", "BuilderJetpackMixin"), Set.of(),
            "flightlib", "create_jetpack", Mods.SABLE, Mods.EXILE_CORE),
    /**
     * A block a player places aboard a Sable sub-level (a ship) fires Exile Core's {@code exile_core:placed_aboard}
     * hint ({@code sable.PlacedAboard}; The Ender Dragon's Airship, #907).
     */
    SABLE_PLACED_ABOARD(Set.of(), Set.of(), Mods.SABLE, Mods.EXILE_CORE),
    /**
     * Airships fly through the Welkin's cloud deck: a Sable sub-level that rises to y 293 moves whole into the Welkin
     * with its crew, and back below 290 ({@code sable.ShipCrossing}, Ian 2026-12-11, #1607).
     */
    SABLE_SHIP_CROSSING(Set.of(), Set.of(), Mods.SABLE, "exile_wilderness"),
    /**
     * Create: Numismatics' machines on the pack's four coins (#507): denominations in copper, payments from the Core
     * purse, bank accounts on the Town Ledger, and none of its own coins ever made ({@code numismatics.NumismaticsBridge}).
     */
    NUMISMATICS(Set.of("CoinAccessor", "CoinMixin", "SliderStylePriceBehaviourMixin", "AndesiteDepositorBlockMixin",
            "VendorBlockEntityMixin", "AbstractDepositorBlockEntityMixin", "BankAccountMixin", "GlobalBankManagerMixin",
            "CoinBagSlotMixin", "CoinDisplaySlotMixin", "ItemSalepointStateAccessor", "SalepointBlockEntityMixin"),
            Set.of(), Mods.NUMISMATICS, Mods.EXILE_CORE, Mods.EXILE_COMMONS),
    /**
     * Fuzs' Trading Post works only in an Exile Commons Market Hall and trades only with the merchants standing in it
     * (Ian, 2026-11-29; {@code tradingpost.MarketHallPost}).
     */
    TRADING_POST("TradingPostHallMixin", null, Mods.TRADING_POST, Mods.EXILE_COMMONS),
    /**
     * The Undergarden's Denizens throw the Tinkers javelin they spawn holding, not only the cut Undergarden spear
     * ({@code undergarden.DenizenSpears}, #331).
     */
    UNDERGARDEN_DENIZEN_SPEARS(Set.of("DenizenSpearGoalMixin", "DenizenThrowMixin"), Set.of(), Mods.UNDERGARDEN),
    /**
     * The Aether's Valkyrie Queen duels by turns and is parried (#731; {@code aether.QueenFight}): the shown challenge
     * order, her lunge on a tell, the Salute and the Tilt, judged by Exile Core's parry window.
     */
    AETHER_VALKYRIE_QUEEN("ValkyrieQueenMixin", null, Mods.AETHER, Mods.EXILE_CORE),
    /**
     * The Aether's Slider is mined on the move (#732; {@code aether.SliderFight}): the seam rule owns its damage check,
     * every slide is a lane drawn on a tell, and at a quarter health the Compactor closes the hall (Exile Core's
     * {@code Compactor} schedule).
     */
    AETHER_SLIDER("AetherSliderMixin", null, Mods.AETHER, Mods.EXILE_CORE),
    /**
     * The Aether's Sun Spirit is frozen by a rally (#733; {@code aether.SunSpiritFight}, {@code aether.SunRally}): its
     * ice crystal is passed player to player until ready, and only a driven one freezes it; at 15% the Last Cold.
     */
    AETHER_SUN_SPIRIT(Set.of("SunSpiritMixin", "IceCrystalMixin"), Set.of(), Mods.AETHER, Mods.EXILE_CORE),
    /**
     * More Mob Variants: Renewed registers its payloads with handlers in its client class, which can't load on a
     * dedicated server; there they're registered with server-side handlers instead (#631).
     */
    MORE_MOB_VARIANTS_PAYLOADS("ServerPayloadsMixin", null, Mods.MORE_MOB_VARIANTS),
    /**
     * NTGL lists its config folder once per item on every reload, which froze the game for minutes on world creation
     * and load; the listing is now walked once per folder per reload ({@code listing.ListingCache}, #1072).
     */
    NTGL_CONFIG_LISTING("ConfigListingMixin", null, Mods.NTGL),
    /**
     * Weather2's windblown leaves take their colours from {@code weather2.LeafPalette}: the CoroUtil method it calls is
     * missing from the last CoroUtil for 1.21.1, so no leaf particle appeared and its thread spammed the log (#1096).
     */
    WEATHER2_LEAF_COLOURS("LeafColorMixin", null, Mods.WEATHER2, Mods.COROUTIL),
    /**
     * CC: Tweaked builds every creative tab when the first computer asks for an item's groups, not at server start,
     * where it held the server thread for up to a minute and more on every start and world load
     * ({@code cctweaked.TabsOnDemand}, #968).
     */
    CC_TABS_ON_DEMAND(Set.of("StartupTabsMixin", "ItemGroupsMixin"), Set.of(), Mods.CC_TWEAKED),
    /**
     * The player has only the pack's accessory slot kinds (the pool, back, spellbook, arrows, bullets and
     * shield; Ian, 2026-11-30), whichever mod adds others ({@code accessories.PlayerSlots}); and what the cut kinds
     * held goes in the pool instead ({@code accessories.PoolKinds}).
     */
    ACCESSORIES_PLAYER_SLOTS(Set.of("PlayerSlotsMixin", "StorageStackLimitMixin"), Set.of(), Mods.ACCESSORIES, Mods.EXILE_CORE),
    /**
     * Manifold's factories pollute Exile Core's air, loaded or not ({@code manifold.ManifoldAir}, #1145). No mixin: the
     * bridge installs Manifold's pollution sink.
     */
    MANIFOLD_POLLUTION(Set.of(), Set.of(), Mods.MANIFOLD, Mods.EXILE_CORE),
    /**
     * Manifold's lines nobody is near run in the server's SpacetimeDB database and come back when a piece loads
     * ({@code manifold.ManifoldKeeper}, #2216). No mixin: the bridge installs Manifold's line keeper.
     */
    MANIFOLD_LINES(Set.of(), Set.of(), Mods.MANIFOLD, Mods.EXILE_CORE),
    /**
     * Manifold's machines run at their engineer's Engineering machine speed ({@code manifold.ManifoldPace}, #1266). No
     * mixin: the bridge installs Manifold's pace source.
     */
    MANIFOLD_PACE(Set.of(), Set.of(), Mods.MANIFOLD, Mods.EXILE_CORE),
    /**
     * Manifold's research unlocks become patterns the whole world knows ({@code manifold.ManifoldResearchUnlocks},
     * #1145). No mixin: the bridge installs Manifold's unlock sink.
     */
    MANIFOLD_RESEARCH(Set.of(), Set.of(), Mods.MANIFOLD, Mods.EXILE_CORE),
    /**
     * Satiscraftory's resource scanner reads richness from Mining 45, Act 6's prospecting, and presence only before
     * ({@code satiscraftory.ScannerReading}, #2370). No mixin: the bridge installs the scanner's reading rule.
     */
    SATISCRAFTORY_SCAN_READING(Set.of(), Set.of(), Mods.SATISCRAFTORY, Mods.EXILE_CORE),
    /**
     * One dodge (Ian, 2026-12-01; #1474): Monster Expansion's roll is the pack's dodge. A full Adrenaline meter makes a
     * roll a burst, Dodging's bonuses widen and cheapen it, and a hit it evades trains Dodging
     * ({@code monsterexpansion.OneDodge}). No mixin: it listens to the port's {@code PlayerRollEvent}.
     */
    ONE_DODGE(Set.of(), Set.of(), Mods.MONSTER_EXPANSION, Mods.EXILE_CORE),
    /**
     * Gears n' Kinetics swaps Dreams &amp; Desires' cog cranks and gear motor for its own from inside {@code getBlock},
     * {@code getItem}, {@code defaultBlockState}, {@code getDefaultInstance} and both {@code setBlock}s: a callback object
     * and a map lookup on every block and item lookup in the game, a fifth of all allocation in a singleplayer world
     * and the block lag of #1047. The pack cuts those parts (docs/progression/cuts.md, create-core wave 3) and hides
     * the gear motor, so the swap has nothing to do; its creative-tab de-duplication stays.
     */
    GNKINETICS_REMAPPING(Set.of(), Set.of("BlockMixin", "BlockStateBaseMixin", "ItemMixin", "ItemStackMixin",
            "LevelChunkSectionMixin", "LevelMixin").stream()
            .map(m -> "dev.lopyluna.gnkinetics.mixins.remappings." + m).collect(Collectors.toUnmodifiableSet()),
            Mods.GNKINETICS),
    /**
     * Iris's resource-location rule (capitals allowed in paths, {@code DUMMY} refused) as return-value modifiers instead
     * of Iris's cancellable injects, which allocated a callback per character of every path checked (#1047).
     */
    IRIS_RESOURCE_PATHS(Set.of("ResourceLocationPathMixin"), Set.of("net.irisshaders.iris.mixin.texture.MixinResourceLocation"),
            Mods.IRIS),
    /**
     * More Culling fills a block state's cull shapes on first use instead of baking every state's model at each reload
     * ({@code moreculling.LazyCullShapesMixin}, #1047).
     */
    MORE_CULLING_LAZY_SHAPES("LazyCullShapesMixin", null, Mods.MORE_CULLING),
    /** Cosy Critters skips the moth biome lookup during the existing daytime exclusion (#2870). */
    COSY_CRITTERS_DAYTIME_MOTHS("DaytimeMothGateMixin", null, Mods.COSY_CRITTERS),
    /**
     * Seamless Loading Screen skips its leave screenshot when the world has no screenshot folder instead of crashing the
     * client on leaving the world ({@code seamless.LeaveScreenshotMixin}, #1319).
     */
    SEAMLESS_LEAVE_SCREENSHOT("LeaveScreenshotMixin", null, Mods.SEAMLESS_LOADING_SCREEN),
    /**
     * Create Cosmonautics' sun texture is redrawn five times a second instead of every tick (FPS pass of 30 Nov), on a
     * background thread instead of the render thread, where it still took 15% at every graphics profile
     * ({@code cosmonautics.StarPlasma}, FPS pass of 2 Dec).
     */
    COSMONAUTICS_STAR_PLASMA("StarPlasmaMixin", null, Mods.COSMONAUTICS),
    /** Avoid building unused item keys and repeatedly constructing the animation serializer on the render thread. */
    PUNCHY_RENDER(Set.of("EmptyBlacklistMixin", "ToolTuningMixin"), Set.of(), Mods.PUNCHY),
    /**
     * CelesTech's sky sprites (stars, planets, glows) are built in reused storage instead of fresh vectors, arrays and
     * lists every frame, with the same floats drawn ({@code celestech.SkySprites}, #1362).
     */
    CELESTECH_SKY_SPRITES(Set.of("SkySpritesMixin", "SkySpritesFrameMixin", "TexturaAccess", "StarLimitMixin"), Set.of(), Mods.CELESTECH),
    /**
     * Oritech's speed, efficiency, yield and capacitor addons standing against a CelesTech machine count as the matching
     * chips on its upgrade board, at the machine's tier (Ian, 2026-12-01; {@code celestech.OritechAddonChips}, #1399).
     */
    CELESTECH_ORITECH_ADDONS(Set.of("UpgradeBoardAddonsMixin", "ControllerAddonsMixin"), Set.of(), Mods.CELESTECH),
    /** Optional panel veto at the CelesTech processing admission check (#3848). */
    CELESTECH_PANEL_VETO(Set.of("ProcessingPanelVetoMixin",
            "ProcessTickVetoMixin", "ChargePanelVetoMixin", "PlatformPanelVetoMixin", "ShipyardPanelVetoMixin"), Set.of(), Mods.CELESTECH, Mods.EXILE_CORE),
    /**
     * Create Cosmonautics draws its universe only in space: off the overworld, or above the build limit. The overworld's
     * stars are the local sky's ({@code cosmonautics.GroundUniverseMixin}, #2490 M15, #1882).
     */
    COSMONAUTICS_GROUND_UNIVERSE("GroundUniverseMixin", null, Mods.COSMONAUTICS),
    /**
     * Breathing in Cosmonautics' vacuum tests the condition, worn air ({@code SicknessSources.AIR_SUPPLIES}), not a key
     * item ({@code cosmonautics.VacuumAir}, #942): CelesTech's hermetic seal, a Tinkers air tank, the clearbreath draught.
     */
    COSMONAUTICS_VACUUM_AIR(Set.of(), Set.of(), Mods.COSMONAUTICS, Mods.EXILE_CORE),
    /**
     * Resting butterflies search for a perch once a second instead of every tick ({@code butterflies.RestSearchDelayMixin},
     * FPS pass of 30 Nov).
     */
    BUTTERFLY_REST_SEARCH(Set.of("RestSearchDelayMixin", "MoveToBlockGoalAccess"), Set.of(), Mods.BUTTERFLIES),
    /**
     * Snow Under Trees walks the ticking chunks every eighth tick instead of every tick it rains, with its odds raised to
     * match; with Serene Seasons the melt walk does the same ({@code snowundertrees.SnowBatchMixin},
     * {@code SnowMeltBatchMixin}; tick pass of 4 Dec, #1333).
     */
    SNOW_UNDER_TREES_BATCHED("SnowBatchMixin", null, Mods.SNOW_UNDER_TREES),
    SNOW_UNDER_TREES_MELT_BATCHED("SnowMeltBatchMixin", null, Mods.SNOW_UNDER_TREES, Mods.SERENE_SEASONS),
    /**
     * Enhanced Celestials' current lunar event is kept for the tick on the server instead of scanned from the year's
     * schedule on every spawn check ({@code enhancedcelestials.LunarEventMemoMixin}; tick pass of 4 Dec, #1333).
     */
    LUNAR_EVENT_MEMO("LunarEventMemoMixin", null, Mods.ENHANCED_CELESTIALS),
    /**
     * Each lunar event keeps its spawn multiplier per mob category instead of rebuilding an Optional, a map lookup and a
     * boxed Double on every spawn check ({@code enhancedcelestials.SpawnMultiplierMemoMixin}; fifth pass, #2261 item 12).
     */
    LUNAR_SPAWN_MULTIPLIER_MEMO("SpawnMultiplierMemoMixin", null, Mods.ENHANCED_CELESTIALS),
    /**
     * Wither Reincarnated's flee-the-wither goal on every pathfinding mob searches only while the level holds a wither,
     * looked for once a second ({@code witherreincarnated.AvoidWitherGateMixin}; tick pass of 4 Dec).
     */
    WITHER_AVOID_GATE(Set.of("AvoidWitherGateMixin", "AvoidEntityGoalAccess"), Set.of(), Mods.WITHER_REINCARNATED),
    /**
     * Curios builds its "is this item worn" cache key (a default stack and a string of its components) once per item
     * instead of on every call ({@code curios.ItemKeyCacheMixin}; FPS pass of 4 Dec, #1394).
     */
    CURIOS_ITEM_KEY_CACHE("ItemKeyCacheMixin", null, Mods.CURIOS),
    /**
     * On the client, Curios lookups by a stateless predicate (Goety, Botania, CelesTech) go through Curios' own per-tick
     * cache under a key per predicate class instead of walking every slot per call ({@code curios.PredicateKeyCacheMixin};
     * fifth pass, #2261 item 14).
     */
    CURIOS_PREDICATE_KEY_CACHE("PredicateKeyCacheMixin", null, Mods.CURIOS),
    /**
     * Alex's Mobs' Devils Hole pupfish is cut (Ian, 2026-12-07, #1727), so its spawn-chunk search, which samples whole
     * noise columns on the server thread, no longer runs ({@code alexsmobs.NoPupfishSearchMixin}).
     */
    ALEXSMOBS_NO_PUPFISH_SEARCH("NoPupfishSearchMixin", null, Mods.ALEXS_MOBS),
    /**
     * Critters and Companions' grappling hook is repaired with the pack's merged silk (Butterflies'), not only its own
     * cut silk ({@code critters.GrapplingHookSilkMixin}, #1640).
     */
    CRITTERS_HOOK_SILK("GrapplingHookSilkMixin", null, Mods.CRITTERS_AND_COMPANIONS, Mods.BUTTERFLIES),
    /**
     * Steam 'n' Rails' and Brewin' and Chewin' data fixers skip structure templates, which never carry their version
     * stamps and took two extra full fixer passes each on load during worldgen ({@code datafix.*TemplateFixSkipMixin},
     * FPS pass of 1 Dec, #1333).
     */
    RAILWAYS_TEMPLATE_FIX_SKIP("RailwaysTemplateFixSkipMixin", null, Mods.RAILWAYS),
    RAIL_TRACTION("TrainTractionMixin", null, Mods.RAILWAYS, "create", "pantographsandwires"),
    DIVER_WARNINGS("DiverWarningsMixin", null, "create_submarine"),
    LOCAL_TUBES(Set.of("TubeEntranceMixin", "TubeBoosterMixin"), Set.of(), "create_hypertube", "create"),
    BREWIN_TEMPLATE_FIX_SKIP("BrewinTemplateFixSkipMixin", null, Mods.BREWIN_AND_CHEWIN),
    /**
     * Steam 'n' Rails track in every pack wood it lacks (#958; {@code trains.PackTracks}): Create track materials of
     * ours, one per wood in {@code exile_compat/train_parts.json}, each registered only when its wood's mod is loaded.
     */
    PACK_WOOD_TRACKS(Set.of(), Set.of(), Mods.RAILWAYS, "create"),
    /**
     * Bells & Whistles' pilot, bogie steps and grab bars in every pack metal it lacks (#958;
     * {@code trains.MetalTrainParts}), its own block classes on our textures.
     */
    PACK_METAL_TRAIN_PARTS(Set.of(), Set.of(), Mods.BELLS_AND_WHISTLES),
    /**
     * Superb Warfare's camera trace runs every fifth tick unless one of its items or vehicles is in use, and its "is the
     * parachute open" answer is kept for the tick on the client ({@code superbwarfare.OverlayTraceRateMixin},
     * {@code superbwarfare.ParachuteOpenCacheMixin}; FPS pass of 1 Dec, #1333).
     */
    SUPERB_WARFARE_CLIENT_COSTS(Set.of("OverlayTraceRateMixin", "ParachuteOpenCacheMixin"), Set.of(),
            Mods.SUPERB_WARFARE),
    /**
     * Terra Curio's Demon Heart skips its tooltip line and its use when the Curios {@code accessory} slot is missing, as
     * it is in this pack; unguarded, typing in the creative search box crashed the game
     * ({@code terracurio.DemonHeartSlotGuardMixin}, 1 Dec 2026).
     */
    TERRA_CURIO_DEMON_HEART("DemonHeartSlotGuardMixin", null, Mods.TERRA_CURIO),
    /**
     * Terra Curio's info accessory overlay is superseded by Exile Core's HUD plate instrument rows
     * ({@code terracurio.InfoHudOverlayMixin}, #2949).
     */
    TERRA_CURIO_INFO_HUD("InfoHudOverlayMixin", null, Mods.TERRA_CURIO),
    /**
     * ParCool x Sable looks up ParCool's action methods by reflection once per class and name instead of on every action
     * tick, where each miss threw an exception: the largest allocator on the render thread, 4-8%
     * ({@code parcoolxsable.MethodLookupCacheMixin}, FPS pass of 1 Dec, #1333).
     */
    PARCOOL_X_SABLE_METHOD_CACHE("MethodLookupCacheMixin", null, Mods.PARCOOL_X_SABLE),
    SINGLE_DECK_POSE("SingleDeckPoseMixin", null, Mods.PARCOOL_X_SABLE, Mods.SABLE, "aero_player_tilt"),
    /**
     * Iron's Spells' curio checks (the invisibility ring, asked per entity per frame) are kept for the entity's tick on
     * the client ({@code ironsspellbooks.CurioEquippedCacheMixin}, FPS pass of 1 Dec, #1333).
     */
    IRONS_CURIO_EQUIPPED_CACHE("CurioEquippedCacheMixin", null, Mods.IRONS_SPELLBOOKS),
    /**
     * Create: Advanced Electricity's camera samples block textures lazily: its whole-registry sampler stays off (it baked
     * every block's model on the render thread after each join and kept them all, #1047), and the server asks a client
     * for just the blocks the camera sees, a bounded table ({@code electricity.CameraTextures}, #1265).
     */
    ELECTRICITY_LAZY_TEXTURES(Set.of("BlockTextureSamplerMixin", "BlockTextureSamplerAccess", "BlockTexturesMixin"),
            Set.of(), Mods.ADVANCED_ELECTRICITY),
    /**
     * Quark's wooden posts are never registered, and tag entries for them count as present (Ian, 1 Dec, #1360): 28
     * blocks, 122,472 block states ({@code quark.SkippedPosts}).
     */
    QUARK_POSTS_OUT(Set.of("SkipWoodenPostsMixin", "SkippedTagEntryMixin"), Set.of(), Mods.QUARK),
    /**
     * Quark's handlers of one NeoForge event share one Zeta wrapper instead of each making its own (2.3% of the client's
     * allocation; {@code zeta.SharedWrappers}, #1394).
     */
    ZETA_SHARED_WRAPPERS("SharedWrapperMixin", null, Mods.ZETA),
    /**
     * Blocks and items the ledger cuts in a kept mod are never registered, for each mod listed as enabled in
     * {@code config/exile_compat/unload.json} ({@code unload.CutIds}, #1106). Needs no other mod.
     */
    UNLOAD_CUT_IDS("RegisterEventUnloadMixin", null),
    /**
     * Audit for {@link #UNLOAD_CUT_IDS}: reports the cut ids mods' own code reaches ({@code unload.CutAudit}, #1297).
     * Only under {@code -Dexile.unload.audit=true}.
     */
    UNLOAD_AUDIT("DeferredHolderAuditMixin", null),
    /**
     * Mystical Agriculture's cut crops are taken out of its crop map before it registers their blocks, essences and
     * seeds ({@code unload.CutCropsPlugin}, #1231). No mixin: MA calls the plugin.
     */
    MYSTICAL_CUT_CROPS(Set.of(), Set.of(), Mods.MYSTICAL_AGRICULTURE),
    /**
     * Places shown as latitude, longitude and altitude on the globe (docs/globe.md § Coordinates; Exile Core's
     * {@code geo.GeoText}): BetterF3's coordinate lines ({@code betterf3.CoordsModuleMixin}) and the Gravestone
     * obituary's death location ({@code gravestone.ObituaryLocationMixin}).
     */
    BETTERF3_LAT_LONG_ALT("CoordsModuleMixin", null, Mods.BETTERF3, Mods.EXILE_CORE),
    GRAVESTONE_LAT_LONG_ALT("ObituaryLocationMixin", null, Mods.GRAVESTONE, Mods.EXILE_CORE),
    /**
     * A grave, its skull and the obituary show the character that died, by its name and as it looked
     * ({@code gravestone.DeathLikeness}; docs/characters.md § Wherever you are shown).
     */
    GRAVESTONE_LIKENESS(Set.of("DeathLikenessMixin", "ObituaryLikenessMixin", "GraveNameMixin", "GraveSkullMixin", "GraveGuardMixin", "LastBlowMixin"), Set.of(),
            Mods.GRAVESTONE, Mods.EXILE_CORE),
    /**
     * Other mods' books, letters, labels, bindings and owner lines name the character, not the account
     * ({@code names.ChosenNameMixin}); a name typed into a present, parcel address or turret list matches either
     * ({@code names.TypedNameMixin}; #1799).
     */
    CHOSEN_NAMES(Set.of("ChosenNameMixin", "ChosenNameScreensMixin", "BindableNameMixin", "BindingNameMixin",
            "TypedNameMixin", "OwnerNameMixin"), Set.of(), Mods.EXILE_CORE),
    /**
     * NeoVitae's soul network and bindings are per character, not per account (Ian, 2026-12-11, #2841): every network
     * lookup by an online account reads its character's, and an account's old network moves to the first character
     * that asks ({@code vitae.VitaeNetworkMixin}); bindings and ritual owners name the character
     * ({@code vitae.VitaeBindIdMixin}, {@code vitae.VitaeOwnerIdMixin}), and the Divination Sigil compares by it
     * ({@code vitae.VitaeDivinationMixin}).
     */
    VITAE_PER_CHARACTER(Set.of("VitaeNetworkMixin", "VitaeBindIdMixin", "VitaeOwnerIdMixin", "VitaeDivinationMixin"),
            Set.of(), Mods.NEOVITAE, Mods.EXILE_CORE),
    /**
     * MineTorio lays no starting resource patches or crude oil in a new world ({@code minetorio.NoStartingPatchesMixin});
     * its ore patches are already off (factory-sim, #1146), and the laying cost about 20 s of a new world's wait (#1703).
     */
    MINETORIO_NO_STARTING_PATCHES("NoStartingPatchesMixin", null, Mods.MINETORIO),
    /**
     * MineTorio leaves no body block where a player dies ({@code minetorio.NoBodyMixin}, #1195): Gravestone keeps a
     * dead player's things.
     */
    MINETORIO_NO_BODY("NoBodyMixin", null, Mods.MINETORIO),
    /**
     * MineTorio's keys for what the pack cut are gone ({@code minetorio.CutKeysMixin}): hand crafting (Ian,
     * 2026-12-02; its tab is hidden too, {@link #MINETORIO_HIDDEN_TABS}), the minimap ({@link #MINETORIO_NO_MINIMAP})
     * and M, the full map screen's only key (Ian, 2026-12-04).
     */
    MINETORIO_CUT_KEYS("CutKeysMixin", null, Mods.MINETORIO),
    /**
     * MineTorio's minimap is gone (Ian, 2026-12-03): the Wilderness atlas does the pack's mapping. Its HUD layer and
     * tile requests stop ({@code minetorio.NoMinimapMixin}); its full map screen lost its key ({@link #MINETORIO_CUT_KEYS}).
     */
    MINETORIO_NO_MINIMAP("NoMinimapMixin", null, Mods.MINETORIO),
    /**
     * MineTorio's tab row beside the inventory has no Hand crafting, Power suit or Research tab (Ian, 2026-12-02;
     * {@code minetorio.HiddenTabsMixin}).
     */
    MINETORIO_HIDDEN_TABS("HiddenTabsMixin", null, Mods.MINETORIO),
    /**
     * MineTorio's red and green circuit wires hop the grid's poles: a block in {@code #exile_core:circuit_relays} (the
     * Satiscraftory power pole and transmission tower) relays them, reaching as far as its power span
     * ({@code minetorio.CircuitRelaysMixin}, {@code minetorio.CircuitRelays}, #1351). No Create block ever relays. Their
     * wires hang from the pole's head beside its power cable, not its base ({@code minetorio.CircuitWireAnchorMixin},
     * client, #2891).
     */
    MINETORIO_CIRCUIT_RELAYS(Set.of("CircuitRelaysMixin", "CircuitWireAnchorMixin"), Set.of(), Mods.MINETORIO, Mods.MANIFOLD),
    /**
     * MineTorio's logistic robots use Create depots and weighted ejectors as their ends, in place of its cut logistic
     * chests (#2369, #3399): an unfiltered depot provides, a depot with a filtered funnel taking from it requests a
     * matching stack ({@code minetorio.DepotEnds}, {@code minetorio.DepotEndRoboportMixin}, {@code minetorio.DepotEndRobotMixin}).
     */
    MINETORIO_DEPOT_ENDS(Set.of("DepotEndRoboportMixin", "DepotEndRobotMixin", "RobotOrdersMixin"), Set.of(), Mods.MINETORIO, "create"),
    /** MineTorio's tabs beside the inventory take the UI kit's parchment and ink ({@code minetorio.KitTabsMixin}). */
    MINETORIO_KIT_TABS("KitTabsMixin", null, Mods.MINETORIO),
    /** Dusty Decorations' papers and lures roll only textures they have; one placement in five crashed the server. */
    DUSTY_TEXTURE_ROLLS("TextureRollMixin", null, Mods.DUSTY_DECORATIONS),
    /**
     * Ars Nouveau draws the sky, clouds and rain a second time every frame into a full-screen target that only Sky
     * Weave reads; it now does so only while a Sky Weave was drawn in the last second ({@code ars.SkyWeaveSky}, FPS
     * pass of 2 Dec, #1393).
     */
    ARS_SKY_PASS_ON_DEMAND(Set.of("SkyPassGateMixin", "SkyWeaveDrawnMixin"), Set.of(), Mods.ARS_NOUVEAU),
    /**
     * No fast travel on Via Romana: its signposts no longer warp, and the server drops warp requests (Ian, 2026-12-05);
     * travel between towns is Exile Commons' coaches ({@code viaromana.SignWarpOffMixin}, {@code ServerWarpOffMixin}).
     */
    VIA_ROMANA_NO_WARP(Set.of("SignWarpOffMixin", "ServerWarpOffMixin"), Set.of(), Mods.VIA_ROMANA),
    /** Node proximity tracks distance. The surface underfoot sets the walking speed (#3751). */
    ROAD_PACE("RoadPaceMixin", null, Mods.VIA_ROMANA, Mods.TRMT, "blockrunner"),
    /**
     * Worn ground on a road charted with Via Romana holds its wear instead of growing back (#2887;
     * {@code trmt.ChartedRoadHoldsMixin}, asking Exile Commons' road network).
     */
    TRMT_CHARTED_ROADS("ChartedRoadHoldsMixin", null, Mods.TRMT, Mods.EXILE_COMMONS, Mods.VIA_ROMANA),
    /**
     * Werewolves' night and full moon read the sun over the ticked place, not the world clock (#3057;
     * {@code werewolves.LocalNightMixin}, {@code afflictions.LocalNight}). Vampirism's sun already does: its
     * {@code Helper.isDay} reads {@code getTimeOfDay}, which Exile Core localizes. The GameTest needs Exile Core too.
     */
    WEREWOLVES_LOCAL_NIGHT("LocalNightMixin", null, Mods.WEREWOLVES, Mods.EXILE_CORE),
    /**
     * Every Compat builds its dedicated tab's default stacks only for that tab's own contents event, not for every tab's
     * ({@code everycomp.DedicatedTabOnlyMixin}; slow Creative opens, #3076, #3082).
     */
    EVERY_COMPAT_DEDICATED_TAB("DedicatedTabOnlyMixin", null, Mods.EVERY_COMPAT, Mods.MOONLIGHT),
    /**
     * One shape hammer (rule 1, #1365): Macaw's roofs, awnings, gutters and windows change shape under any item in
     * {@code #exile_core:shape_hammers}, so Handcrafted's hammer does every block's reshaping and the roofing and window
     * hammers are cut ({@code shapehammer.ShapeHammers}).
     */
    MACAW_ROOF_SHAPE_HAMMER("RoofHammerMixin", null, Mods.MACAW_ROOFS),
    MACAW_WINDOW_SHAPE_HAMMER("WindowHammerMixin", null, Mods.MACAW_WINDOWS),
    /** The Sift's ichor check on every living thing, every tick, made cheap ({@code thesift.IchorTouchBeatMixin}). */
    SIFT_ICHOR_CHECK(Set.of("IchorEmptyChestMixin", "IchorTouchBeatMixin"), Set.of(), Mods.THE_SIFT),
    /** A stove with nothing to cook plans no recipe ({@code farmandcharm.StoveRecipeCountMixin}). */
    FARM_AND_CHARM_STOVE("StoveRecipeCountMixin", null, Mods.FARM_AND_CHARM),
    /** Data Anchor's second lookup of every ticking block entity, skipped while nothing uses it ({@code dataanchor}). */
    DATA_ANCHOR_BLOCK_ENTITIES("BlockEntityDataUnusedMixin", null, Mods.DATA_ANCHOR),
    /** Animals look for what they fear about twice a second, not ten times ({@code goals.AvoidLookBeatMixin}). */
    AVOID_LOOK_BEAT("AvoidLookBeatMixin", null),
    /** Single player saves on a pause only once it has lasted eight seconds ({@code pause.PauseSaveDelayMixin}). */
    PAUSE_SAVE_DELAY("PauseSaveDelayMixin", null),
    /** Animals far from every player choose what to do four times less often ({@code goals.FarAnimalBeatMixin}). */
    FAR_ANIMAL_BEAT("FarAnimalBeatMixin", null),
    /** The level's lunar forecast looked up once a tick ({@code enhancedcelestials.ForecastLookupMixin}). */
    LUNAR_FORECAST_LOOKUP("ForecastLookupMixin", null, Mods.ENHANCED_CELESTIALS),
    /** Keep AE2's live chunk state for the current level and tick. */
    AE2_CHUNK_STATE("ChunkStateLookupMixin", null, "ae2"),
    /** Reject ordinary blocks before the per-frame port search asks for block entities. */
    ELECTRICITY_PORT_LOOKUP("PortInfoHudMixin", null, Mods.ADVANCED_ELECTRICITY),
    /** Serene Seasons' melting walks the chunks every 8th tick, with 8 times the rolls ({@code sereneseasons}). */
    SERENE_MELT_BEAT("MeltBeatMixin", null, Mods.SERENE_SEASONS),
    /** Compact Every Compat benches on disposable saves while the migration and renderer qualify (#2867). */
    COMPACT_BENCHES(Set.of("BenchBlockMixin", "BenchChunkReadMixin", "BenchChunkStateMixin", "BenchModelsMixin",
            "BenchStateMixin", "BenchStructureMixin", "EveryCompatBenchFactoryMixin"), Set.of(), Mods.EVERY_COMPAT,
            Mods.HANDCRAFTED),
    COMPACT_BENCHES_CREATE("BenchContraptionMixin", null, Mods.EVERY_COMPAT, Mods.HANDCRAFTED, "create"),
    COMPACT_BENCHES_CARRY_ON("BenchCarryOnMixin", null, Mods.EVERY_COMPAT, Mods.HANDCRAFTED, "carryon"),
    COMPACT_BENCHES_SABLE("BenchSablePlotMixin", null, Mods.EVERY_COMPAT, Mods.HANDCRAFTED, Mods.SABLE);

    private final Set<String> mixins;
    private final Set<String> replaces;
    private final Set<String> requiredMods;

    CompatPatch(String mixin, String replaces, String... requiredMods) {
        this(Set.of(mixin), replaces == null ? Set.of() : Set.of(replaces), requiredMods);
    }

    CompatPatch(Set<String> mixins, Set<String> replaces, String... requiredMods) {
        this.mixins = mixins;
        this.replaces = replaces;
        this.requiredMods = Set.of(requiredMods);
    }

    /** The third-party mixins (fully qualified) this patch cancels, doing their job instead or making it moot. */
    public Set<String> replaces() {
        return replaces;
    }

    public boolean active() {
        if (name().startsWith("COMPACT_BENCHES") && !Boolean.getBoolean("exile.compactBenches")) return false;
        if (this == UNLOAD_AUDIT && !Boolean.getBoolean(CutAudit.PROPERTY)) return false;
        LoadingModList mods = LoadingModList.get();
        if (this == SABLE_PARTICLE_CONTACTS) {
            if (mods == null || !Boolean.parseBoolean(System.getProperty("exilecraft.optimize.particleContacts", "true")))
                return false;
            var file = mods.getModFileById(Mods.SABLE);
            return file != null && file.getMods().stream().anyMatch(mod ->
                    Mods.SABLE.equals(mod.getModId()) && "2.0.6".equals(mod.getVersion().toString()));
        }
        return mods != null && requiredMods.stream().allMatch(id -> mods.getModFileById(id) != null);
    }

    /** The patch carried by a mixin of ours, by its simple class name. */
    public static Optional<CompatPatch> forMixin(String mixinClassName) {
        String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        return Arrays.stream(values()).filter(p -> p.mixins.contains(simple)).findFirst();
    }

    /** Mod ids, as each mod's neoforge.mods.toml declares them. */
    public static final class Mods {
        public static final String SABLE = "sable";
        public static final String NUMISMATICS = "numismatics";
        public static final String EXILE_CORE = "exile_core";
        public static final String EXILE_COMMONS = "exile_commons";
        public static final String TRADING_POST = "tradingpost";
        public static final String UNDERGARDEN = "undergarden";
        public static final String AETHER = "aether";
        public static final String MORE_MOB_VARIANTS = "moremobvariants";
        public static final String NTGL = "ntgl";
        public static final String WEATHER2 = "weather2";
        public static final String COROUTIL = "coroutil";
        public static final String CC_TWEAKED = "computercraft";
        public static final String ACCESSORIES = "accessories";
        public static final String MANIFOLD = "manifold";
        public static final String SATISCRAFTORY = "satiscraftory";
        public static final String MONSTER_EXPANSION = "monsterexpansion";
        public static final String GNKINETICS = "gnkinetics";
        public static final String IRIS = "iris";
        public static final String ADVANCED_ELECTRICITY = "light_bulb_addon_create_crafts_and__addions";
        public static final String MYSTICAL_AGRICULTURE = "mysticalagriculture";
        public static final String QUARK = "quark";
        public static final String ZETA = "zeta";
        public static final String MORE_CULLING = "moreculling";
        public static final String COSY_CRITTERS = "cosycritters";
        public static final String SEAMLESS_LOADING_SCREEN = "seamless_loading_screen";
        public static final String COSMONAUTICS = "rocketnautics";
        public static final String CELESTECH = "celestech";
        public static final String PUNCHY = "punchy";
        public static final String ARS_NOUVEAU = "ars_nouveau";
        public static final String BUTTERFLIES = "butterflies";
        public static final String SNOW_UNDER_TREES = "snowundertrees";
        public static final String VIA_ROMANA = "via_romana";
        public static final String TRMT = "trmt";
        public static final String SERENE_SEASONS = "sereneseasons";
        public static final String ENHANCED_CELESTIALS = "enhancedcelestials2core";
        public static final String WITHER_REINCARNATED = "witherreincarnated";
        public static final String CURIOS = "curios";
        public static final String ALEXS_MOBS = "alexsmobs";
        public static final String CRITTERS_AND_COMPANIONS = "crittersandcompanions";
        public static final String SUPERB_WARFARE = "superbwarfare";
        public static final String RAILWAYS = "railways";
        public static final String BELLS_AND_WHISTLES = "bellsandwhistles";
        public static final String BREWIN_AND_CHEWIN = "brewinandchewin";
        public static final String TERRA_CURIO = "terra_curio";
        public static final String PARCOOL_X_SABLE = "parcoolxsable";
        public static final String IRONS_SPELLBOOKS = "irons_spellbooks";
        public static final String BETTERF3 = "betterf3";
        public static final String GRAVESTONE = "gravestone";
        public static final String NEOVITAE = "neovitae";
        public static final String MINETORIO = "minetorio";
        public static final String DUSTY_DECORATIONS = "dustydecorations";
        public static final String WEREWOLVES = "werewolves";
        public static final String THE_SIFT = "the_sift";
        public static final String FARM_AND_CHARM = "farm_and_charm";
        public static final String DATA_ANCHOR = "dataanchor";
        public static final String MACAW_ROOFS = "mcwroofs";
        public static final String MACAW_WINDOWS = "mcwwindows";

        public static final String EVERY_COMPAT = "everycomp";
        public static final String MOONLIGHT = "moonlight";
        public static final String HANDCRAFTED = "handcrafted";

        private Mods() {
        }
    }
}
