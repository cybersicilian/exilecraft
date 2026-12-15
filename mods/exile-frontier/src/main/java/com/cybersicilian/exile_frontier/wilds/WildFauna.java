package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The wild fauna (#2487): the five families of docs/progression/balance/roster.json that fill Acts 0 to 8 with mobs
 * of our own, built in the Moon fauna's pattern ({@code moon/MoonFauna}): wall skinks, rootlings, thornbacks,
 * stonewasps and ash kites, 14 forms, each a {@link WildBeast} with one verb. Their types, attributes and where they
 * may spawn are kept here so the Frontier's main registry does not grow.
 *
 * <p>They spawn by the biome modifiers {@code exile_frontier:wall_skink_spawns}, {@code canyon_leaper_spawns},
 * {@code gloom_skink_spawns}, {@code rootling_spawns}, {@code thornback_spawns}, {@code stonewasp_spawns} and
 * {@code ash_kite_spawns}, in the dark as vanilla's monsters do; the stonewasps only below y 0, the ash kites of the
 * Nether in any light. The Stonewasp Grub has no spawn rule: it comes only out of a split cell, and the rootlings
 * come up as a band when timber falls ({@link WildWakes}).
 */
public final class WildFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<SkinkEntity>> WALL_SKINK =
            skink("wall_skink", 0.9F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<SkinkEntity>> CANYON_LEAPER =
            skink("canyon_leaper", 1.0F, 0.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<SkinkEntity>> GLOOM_SKINK =
            skink("gloom_skink", 1.4F, 0.8F);

    public static final DeferredHolder<EntityType<?>, EntityType<RootlingEntity>> ROOTLING =
            rootling("rootling", 0.6F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<RootlingEntity>> ROOTLING_MENDER =
            rootling("rootling_mender", 0.6F, 0.7F);
    public static final DeferredHolder<EntityType<?>, EntityType<RootlingEntity>> STUMP_BRUTE =
            rootling("stump_brute", 1.2F, 1.4F);

    public static final DeferredHolder<EntityType<?>, EntityType<ThornbackEntity>> THORNBACK =
            thornback("thornback", 0.9F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<ThornbackEntity>> QUILLCASTER =
            thornback("quillcaster", 1.0F, 1.0F);

    public static final DeferredHolder<EntityType<?>, EntityType<StonewaspEntity>> STONEWASP_GRUB =
            wasp("stonewasp_grub", 0.5F, 0.4F);
    public static final DeferredHolder<EntityType<?>, EntityType<StonewaspEntity>> STONEWASP_WARDER =
            wasp("stonewasp_warder", 1.4F, 1.0F);
    public static final DeferredHolder<EntityType<?>, EntityType<StonewaspEntity>> STONEWASP_SPITTER =
            wasp("stonewasp_spitter", 1.0F, 0.8F);

    public static final DeferredHolder<EntityType<?>, EntityType<KiteEntity>> ASHPICKER =
            kite("ashpicker", 0.5F, 0.5F);
    public static final DeferredHolder<EntityType<?>, EntityType<KiteEntity>> PYRE_KITE =
            kite("pyre_kite", 1.0F, 0.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<KiteEntity>> BONEBREAKER =
            kite("bonebreaker", 1.4F, 1.2F);

    private WildFauna() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<SkinkEntity>> skink(String id, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<SkinkEntity>of(SkinkEntity::new, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    private static DeferredHolder<EntityType<?>, EntityType<RootlingEntity>> rootling(String id, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<RootlingEntity>of(RootlingEntity::new, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    private static DeferredHolder<EntityType<?>, EntityType<ThornbackEntity>> thornback(String id, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<ThornbackEntity>of(ThornbackEntity::new, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    private static DeferredHolder<EntityType<?>, EntityType<StonewaspEntity>> wasp(String id, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<StonewaspEntity>of(StonewaspEntity::new, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    /** The ash kites live over burning ground: fire does not harm them. */
    private static DeferredHolder<EntityType<?>, EntityType<KiteEntity>> kite(String id, float width, float height) {
        return ENTITIES.register(id, () -> EntityType.Builder.<KiteEntity>of(KiteEntity::new, MobCategory.MONSTER)
                .fireImmune().sized(width, height).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":" + id));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(WildFauna::attributes);
        modBus.addListener(WildFauna::placements);
        WildWakes.listen();
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(WALL_SKINK.get(), SkinkEntity.wallSkink().build());
        event.put(CANYON_LEAPER.get(), SkinkEntity.canyonLeaper().build());
        event.put(GLOOM_SKINK.get(), SkinkEntity.gloomSkink().build());
        event.put(ROOTLING.get(), RootlingEntity.rootling().build());
        event.put(ROOTLING_MENDER.get(), RootlingEntity.mender().build());
        event.put(STUMP_BRUTE.get(), RootlingEntity.stumpBrute().build());
        event.put(THORNBACK.get(), ThornbackEntity.thornback().build());
        event.put(QUILLCASTER.get(), ThornbackEntity.quillcaster().build());
        event.put(STONEWASP_GRUB.get(), StonewaspEntity.grub().build());
        event.put(STONEWASP_WARDER.get(), StonewaspEntity.warder().build());
        event.put(STONEWASP_SPITTER.get(), StonewaspEntity.spitter().build());
        event.put(ASHPICKER.get(), KiteEntity.ashpicker().build());
        event.put(PYRE_KITE.get(), KiteEntity.pyreKite().build());
        event.put(BONEBREAKER.get(), KiteEntity.bonebreaker().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, WALL_SKINK.get(), Monster::checkMonsterSpawnRules);
        place(event, CANYON_LEAPER.get(), Monster::checkMonsterSpawnRules);
        place(event, GLOOM_SKINK.get(), Monster::checkMonsterSpawnRules);
        place(event, ROOTLING.get(), Monster::checkMonsterSpawnRules);
        place(event, ROOTLING_MENDER.get(), Monster::checkMonsterSpawnRules);
        place(event, STUMP_BRUTE.get(), Monster::checkMonsterSpawnRules);
        place(event, THORNBACK.get(), Monster::checkMonsterSpawnRules);
        place(event, QUILLCASTER.get(), Monster::checkMonsterSpawnRules);
        place(event, STONEWASP_GRUB.get(), WildFauna::deep);
        place(event, STONEWASP_WARDER.get(), WildFauna::deep);
        place(event, STONEWASP_SPITTER.get(), WildFauna::deep);
        place(event, ASHPICKER.get(), Monster::checkAnyLightMonsterSpawnRules);
        place(event, PYRE_KITE.get(), Monster::checkAnyLightMonsterSpawnRules);
        place(event, BONEBREAKER.get(), Monster::checkAnyLightMonsterSpawnRules);
    }

    /** The hive lies in deep stone: in the dark, below y {@link WildWakes#DEEP}. */
    static boolean deep(EntityType<? extends Monster> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
            RandomSource random) {
        return pos.getY() < WildWakes.DEEP && Monster.checkMonsterSpawnRules(type, level, why, pos, random);
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type,
            SpawnPlacements.SpawnPredicate<T> rule) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rule,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
