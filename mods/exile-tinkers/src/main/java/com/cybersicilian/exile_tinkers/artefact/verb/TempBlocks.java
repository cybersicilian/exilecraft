package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Blocks an Artefact raises for a while (#2586: the Keeper's knives' footholds, the Sculptor's Wand's pillars). One only
 * goes into air, goes away by itself when its time is up, and a player who breaks it first gets nothing from it, so an
 * Artefact never makes blocks to mine. A block whose chunk is unloaded when its time is up stays until it is loaded.
 */
final class TempBlocks {
    private static final Map<ServerLevel, Map<BlockPos, Placed>> PLACED = new WeakHashMap<>();

    private record Placed(BlockState state, long until) {}

    private TempBlocks() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(TempBlocks::onLevelTick);
        NeoForge.EVENT_BUS.addListener(TempBlocks::onBreak);
    }

    /** Sets {@code state} at {@code at} for {@code ticks} if the spot is air (or one of these); whether it did. */
    static boolean place(ServerLevel level, BlockPos at, BlockState state, int ticks, @Nullable Player by) {
        if (!level.getBlockState(at).isAir() && !ours(level, at) || by != null && !level.mayInteract(by, at)) return false;
        level.setBlock(at, state, 3);
        PLACED.computeIfAbsent(level, k -> new HashMap<>()).put(at.immutable(), new Placed(state, level.getGameTime() + ticks));
        return true;
    }

    /** Whether the block at {@code at} is one of these. */
    static boolean ours(ServerLevel level, BlockPos at) {
        Placed p = PLACED.getOrDefault(level, Map.of()).get(at);
        return p != null && level.getBlockState(at).is(p.state().getBlock());
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % 10 != 0) return;
        Map<BlockPos, Placed> here = PLACED.get(level);
        if (here == null || here.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<BlockPos, Placed>> it = here.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Placed> p = it.next();
            if (p.getValue().until() > now || !level.isLoaded(p.getKey())) continue;
            it.remove();
            if (level.getBlockState(p.getKey()).is(p.getValue().state().getBlock())) level.removeBlock(p.getKey(), false);
        }
    }

    /** Broken early, one of these goes without a drop. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !ours(level, e.getPos())) return;
        e.setCanceled(true);
        PLACED.get(level).remove(e.getPos());
        level.removeBlock(e.getPos(), false);
    }
}
