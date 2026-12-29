package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.ArenaIndex;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The wheel does not break while the fight runs (docs/bosses/18-arc-tyrant.md § Arena rule: the parapet is
 * unbreakable; #3453): a spire, a stand, a switch or the parapet a Tyrant laid cannot be dug out by a player in the
 * fight. Creative hands still can.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class TyrantGuard {
    private static final double NEAR = 48.0;

    private TyrantGuard() {
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getPlayer().isCreative()) return;
        BlockPos pos = event.getPos();
        for (ArcTyrantEntity tyrant : ArenaIndex.nearby(level, ArcTyrantEntity.class, new AABB(pos).inflate(NEAR))) {
            if (tyrant.wheel().holds(pos)) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
