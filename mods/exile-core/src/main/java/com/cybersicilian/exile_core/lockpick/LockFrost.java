package com.cybersicilian.exile_core.lockpick;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

/** Only physical ice in a cold, unheated lock's aperture binds the mechanism. No ownership data changes. */
public final class LockFrost {
    private static final Map<ServerLevel, Map<LockRecord, Long>> warm = new WeakHashMap<>();

    private LockFrost() {}

    static boolean frozen(ServerLevel level, BlockPos hit, LockRecord lock) {
        var pos = Locks.key(level, hit);
        var times = warm.get(level);
        if (times != null && times.getOrDefault(lock, 0L) > level.getGameTime()) return false;
        if (level.getBrightness(LightLayer.BLOCK, pos) >= 10 || !level.getBiome(pos).value().coldEnoughToSnow(pos))
            return false;
        for (var side : Direction.Plane.HORIZONTAL) {
            var plug = pos.relative(side);
            if (!level.hasChunkAt(plug)) continue;
            var state = level.getBlockState(plug);
            if (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) return true;
        }
        return false;
    }

    public static boolean thaw(ServerLevel level, BlockPos hit) {
        var lock = Locks.at(level, hit).orElse(null);
        if (lock == null || !frozen(level, hit, lock)) return false;
        var times = warm.computeIfAbsent(level, l -> new HashMap<>());
        long now = level.getGameTime();
        times.values().removeIf(until -> until <= now);
        times.put(lock, now + 2400);
        level.playSound(null, hit, net.minecraft.sounds.SoundEvents.GLASS_BREAK,
                net.minecraft.sounds.SoundSource.BLOCKS, .3f, 1.6f);
        return true;
    }
}
