package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Blocks placed in the Belfry while the Prism Choir sings (docs/bosses/19-prism-choir.md § Arena rule; #3199): the
 * Choir's Belfry notes each one, and it clouds over, to stop one beam or go in 100 ticks ({@link PrismBelfry#placed}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class PrismPlaced {
    private PrismPlaced() {
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        for (PrismChoirEntity choir : ArenaIndex.nearby(level, PrismChoirEntity.class,
                new AABB(pos).inflate(PrismChoirEntity.LEASH), PrismChoirEntity::isAlive)) {
            choir.belfry().placed(level, pos.immutable());
        }
    }
}
