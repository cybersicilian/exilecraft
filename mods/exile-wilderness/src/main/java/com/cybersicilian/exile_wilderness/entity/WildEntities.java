package com.cybersicilian.exile_wilderness.entity;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Exile Wilderness's creatures: the glowworm of the Foxfire Hollows. */
public final class WildEntities {
    public static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileWilderness.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Glowworm>> GLOWWORM = TYPES.register("glowworm",
            () -> EntityType.Builder.of(Glowworm::new, MobCategory.AMBIENT).sized(0.3F, 0.75F).clientTrackingRange(8)
                    .build(ExileWilderness.id("glowworm").toString()));

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(GLOWWORM.get(), Glowworm.attributes().build()));
        modBus.addListener((RegisterSpawnPlacementsEvent e) -> e.register(GLOWWORM.get(), SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Glowworm::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }

    private WildEntities() {
    }
}
