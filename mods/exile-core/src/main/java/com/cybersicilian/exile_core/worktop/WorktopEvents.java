package com.cybersicilian.exile_core.worktop;

import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;

/**
 * What lies on a {@link Worktop} falls off when its block goes: broken by a player, taken by an explosion, or moved
 * (pushed, pulled or crushed) by a piston (#437).
 */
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
        if (event.getLevel() instanceof ServerLevel level) {
            dropAll(level, event.getAffectedBlocks());
        }
    }

    /** Last, like a break; before the blocks move, so the items fall where the block stood. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPiston(PistonEvent.Pre event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // The resolver would report a plain piston's retraction as pulling the block in front: only a sticky one does.
        if (!event.getPistonMoveType().isExtend && !event.getState().is(Blocks.STICKY_PISTON)) {
            return;
        }
        PistonStructureResolver moving = event.getStructureHelper();
        if (moving != null && moving.resolve()) {
            List<BlockPos> moved = new ArrayList<>(moving.getToPush());
            moved.addAll(moving.getToDestroy());
            dropAll(level, moved);
        }
    }

    private static void dropAll(ServerLevel level, List<BlockPos> blocks) {
        if (blocks.isEmpty()) {
            return;
        }
        // One entity lookup over the area, not one per block in it.
        AABB area = new AABB(blocks.getFirst());
        for (BlockPos pos : blocks) {
            area = area.minmax(new AABB(pos));
        }
        Set<BlockPos> hit = new HashSet<>(blocks);
        Worktop.worktopsIn(level, area).stream().filter(hit::contains).forEach(pos -> Worktop.drop(level, pos));
    }
}
