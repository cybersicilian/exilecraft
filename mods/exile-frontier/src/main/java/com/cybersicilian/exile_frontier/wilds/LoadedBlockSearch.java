package com.cybersicilian.exile_frontier.wilds;

import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Short-range AI queries. Keep vanilla distance and tie order, skip absent chunks and unrelated palettes. */
final class LoadedBlockSearch {
    private LoadedBlockSearch() {}

    static Optional<BlockPos> closest(Level level, BlockPos from, int range, int height, Predicate<BlockState> match) {
        return closest(level, from, range, height, match, pos -> true);
    }

    /** The palette predicate must depend only on state. Position checks run only on actual matches. */
    static Optional<BlockPos> closest(Level level, BlockPos from, int range, int height,
                                      Predicate<BlockState> match, Predicate<BlockPos> accept) {
        int x0 = (from.getX() - range) >> 4, x1 = (from.getX() + range) >> 4;
        int z0 = (from.getZ() - range) >> 4, z1 = (from.getZ() + range) >> 4;
        int y0 = (from.getY() - height) >> 4, y1 = (from.getY() + height) >> 4;
        int width = x1 - x0 + 1, depth = y1 - y0 + 1;
        LevelChunkSection[] sections = new LevelChunkSection[width * (z1 - z0 + 1) * depth];
        boolean found = false;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                var chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (int y = Math.max(y0, level.getMinSection()); y <= y1 && y < level.getMaxSection(); y++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(y));
                    if (section.maybeHas(match)) {
                        sections[((z - z0) * width + x - x0) * depth + y - y0] = section;
                        found = true;
                    }
                }
            }
        }
        if (!found) return Optional.empty();
        return BlockPos.findClosestMatch(from, range, height, pos -> {
            int x = (pos.getX() >> 4) - x0, z = (pos.getZ() >> 4) - z0, y = (pos.getY() >> 4) - y0;
            var section = sections[(z * width + x) * depth + y];
            return section != null && match.test(section.getBlockState(pos.getX() & 15,
                    pos.getY() & 15, pos.getZ() & 15)) && accept.test(pos);
        });
    }
}
