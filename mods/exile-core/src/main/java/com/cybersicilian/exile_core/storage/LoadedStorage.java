package com.cybersicilian.exile_core.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Loaded block entities, including pending ones, in the x-fastest order of BlockPos.betweenClosed. */
public final class LoadedStorage {
    private LoadedStorage() {}

    static final Comparator<BlockPos> ORDER = Comparator.comparingInt((BlockPos p) -> p.getZ())
            .thenComparingInt(p -> p.getY()).thenComparingInt(p -> p.getX());

    public static List<BlockPos> positions(ServerLevel level, BlockPos min, BlockPos max) {
        var out = new ArrayList<BlockPos>();
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) {
            for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var p : chunk.getBlockEntitiesPos()) {
                    if (p.getX() < min.getX() || p.getX() > max.getX() || p.getY() < min.getY()
                            || p.getY() > max.getY() || p.getZ() < min.getZ() || p.getZ() > max.getZ()) continue;
                    if (chunk.getBlockEntity(p) != null) out.add(p);
                }
            }
        }
        out.sort(ORDER);
        return out;
    }
}
