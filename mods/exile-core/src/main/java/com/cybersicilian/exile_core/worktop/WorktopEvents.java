package com.cybersicilian.exile_core.worktop;

import com.cybersicilian.exile_core.ExileCore;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** What lies on a {@link Worktop} falls off when its block goes: broken by a player or taken by an explosion. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class WorktopEvents {
    private WorktopEvents() {
    }

    /** Last, so a break another mod cancels leaves the items where they are. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level) {
            Worktop.drop(level, event.getPos());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        List<BlockPos> blown = event.getAffectedBlocks();
        if (blown.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // One entity lookup over the blast, not one per block in it.
        AABB area = new AABB(blown.getFirst());
        for (BlockPos pos : blown) {
            area = area.minmax(new AABB(pos));
        }
        Set<BlockPos> hit = new HashSet<>(blown);
        Worktop.worktopsIn(level, area).stream().filter(hit::contains).forEach(pos -> Worktop.drop(level, pos));
    }
}
