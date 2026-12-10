package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Moon's own fauna (#2654, the first slice of the Act 9-10 roster in docs/progression/balance/roster.json): the
 * regolith skippers, the Moon rams, the vacuum drifters and the Mare Lurker, their attributes and where they may
 * spawn, and the Surveyor (#1164), the chase miniboss that comes up near a Starwatch observatory
 * ({@code surveyor_spawns}). Kept here so the Frontier's main
 * registry does not grow. They spawn by the biome modifier {@code exile_frontier:moon_fauna_spawns} and
 * {@code moon_lurker_spawns} (only with Cosmonautics, mod id {@code rocketnautics}, loaded), and the Airleech in the
 * End too ({@code airleech_end_spawns}), in any light: the Moon's beasts are abroad by day.
 */
public final class MoonFauna {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<SkipperEntity>> DUSTSKIPPER = ENTITIES.register("dustskipper",
            () -> EntityType.Builder.<SkipperEntity>of(SkipperEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.5F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":dustskipper"));
    public static final DeferredHolder<EntityType<?>, EntityType<SkipperEntity>> SHARDSKIPPER = ENTITIES.register("shardskipper",
            () -> EntityType.Builder.<SkipperEntity>of(SkipperEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 0.6F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":shardskipper"));
    public static final DeferredHolder<EntityType<?>, EntityType<RamEntity>> MOONRAM = ENTITIES.register("moonram",
            () -> EntityType.Builder.<RamEntity>of(RamEntity::new, MobCategory.MONSTER)
                    .sized(1.1F, 1.4F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":moonram"));
    public static final DeferredHolder<EntityType<?>, EntityType<RamEntity>> RINGHORN = ENTITIES.register("ringhorn",
            () -> EntityType.Builder.<RamEntity>of(RamEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 1.8F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":ringhorn"));
    public static final DeferredHolder<EntityType<?>, EntityType<DrifterEntity>> AIRLEECH = ENTITIES.register("airleech",
            () -> EntityType.Builder.<DrifterEntity>of(DrifterEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.5F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":airleech"));
    public static final DeferredHolder<EntityType<?>, EntityType<DrifterEntity>> TIDEWRAITH = ENTITIES.register("tidewraith",
            () -> EntityType.Builder.<DrifterEntity>of(DrifterEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 1.4F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":tidewraith"));
    public static final DeferredHolder<EntityType<?>, EntityType<LurkerEntity>> MARE_LURKER = ENTITIES.register("mare_lurker",
            () -> EntityType.Builder.<LurkerEntity>of(LurkerEntity::new, MobCategory.MONSTER)
                    .sized(1.8F, 1.2F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":mare_lurker"));
    /** The Surveyor (#1164), the Moon's chase miniboss: tracked far, since the chase runs long. */
    public static final DeferredHolder<EntityType<?>, EntityType<SurveyorEntity>> SURVEYOR = ENTITIES.register("surveyor",
            () -> EntityType.Builder.<SurveyorEntity>of(SurveyorEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 1.4F).clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":surveyor"));

    private MoonFauna() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(MoonFauna::attributes);
        modBus.addListener(MoonFauna::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(DUSTSKIPPER.get(), SkipperEntity.dustskipper().build());
        event.put(SHARDSKIPPER.get(), SkipperEntity.shardskipper().build());
        event.put(MOONRAM.get(), RamEntity.moonram().build());
        event.put(RINGHORN.get(), RamEntity.ringhorn().build());
        event.put(AIRLEECH.get(), DrifterEntity.airleech().build());
        event.put(TIDEWRAITH.get(), DrifterEntity.tidewraith().build());
        event.put(MARE_LURKER.get(), LurkerEntity.mareLurker().build());
        event.put(SURVEYOR.get(), SurveyorEntity.createAttributes().build());
    }

    private static void placements(RegisterSpawnPlacementsEvent event) {
        place(event, DUSTSKIPPER.get());
        place(event, SHARDSKIPPER.get());
        place(event, MOONRAM.get());
        place(event, RINGHORN.get());
        place(event, AIRLEECH.get());
        place(event, TIDEWRAITH.get());
        place(event, MARE_LURKER.get());
        event.register(SURVEYOR.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                SurveyorEntity::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private static <T extends Monster> void place(RegisterSpawnPlacementsEvent event, EntityType<T> type) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
}
