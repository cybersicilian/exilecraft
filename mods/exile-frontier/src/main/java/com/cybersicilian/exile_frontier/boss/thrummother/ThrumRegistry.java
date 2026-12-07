package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Thrummother's own registers (#2581), so the Frontier's main registry stays as it is: her curtain of bees. */
public final class ThrumRegistry {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE,
            ExileFrontier.MOD_ID);

    /** A curtain's show: no hitbox, never saved (the queen raises hers again), seen across the chamber. */
    public static final Supplier<EntityType<ThrumCurtainEntity>> CURTAIN = ENTITIES.register("thrum_curtain",
            () -> EntityType.Builder.<ThrumCurtainEntity>of(ThrumCurtainEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().noSummon().fireImmune().clientTrackingRange(4).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":thrum_curtain"));

    private ThrumRegistry() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
    }
}
