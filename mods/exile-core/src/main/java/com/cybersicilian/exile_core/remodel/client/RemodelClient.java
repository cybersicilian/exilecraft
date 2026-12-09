package com.cybersicilian.exile_core.remodel.client;

import com.cybersicilian.exile_core.remodel.Remodel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Puts each {@link Remodel}'s renderer in place of its mod's own. Registered at the lowest priority, so it runs after
 * every mod's own registration of the same entity and wins (the renderer map keeps the last). A row whose model is not
 * in the jar yet (its draft not built) is skipped, so the mob keeps its own look. Loaded only with GeckoLib present.
 */
public final class RemodelClient {
    private RemodelClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(EventPriority.LOWEST, (EntityRenderersEvent.RegisterRenderers e) -> {
            for (Remodel remodel : Remodel.ALL) {
                if (RemodelClient.class.getResource("/assets/exile_core/geo/entity/remodel/" + remodel.model() + ".geo.json") == null) continue;
                BuiltInRegistries.ENTITY_TYPE.getOptional(remodel.entity()).ifPresent(type -> register(e, type, remodel));
            }
        });
    }

    private static <E extends Entity> void register(EntityRenderersEvent.RegisterRenderers e, EntityType<E> type,
            Remodel remodel) {
        e.registerEntityRenderer(type, ctx -> new RemodelRenderer<>(ctx, new RemodelAnimatable(type, remodel)));
    }
}
