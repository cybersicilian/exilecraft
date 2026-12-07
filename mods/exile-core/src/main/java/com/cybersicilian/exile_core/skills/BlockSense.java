package com.cybersicilian.exile_core.skills;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Finds blocks of a kind near a point, cheaply: a chunk section whose palette can't hold a match is skipped whole, so a
 * scan for a rare block (clay, budding crystal) costs little more than a palette check per section. Loaded chunks only.
 * A general mechanism for "you sense X within N blocks" perks ({@link SensePerks}).
 */
public final class BlockSense {
    private BlockSense() {}

    /** Up to {@code most} blocks matching {@code kind} within a cube of half-width {@code r} round {@code at}, nearest first. */
    public static List<BlockPos> near(ServerLevel level, BlockPos at, int r, Predicate<BlockState> kind, int most) {
        List<BlockPos> found = new ArrayList<>();
        int minY = Math.max(level.getMinBuildHeight(), at.getY() - r), maxY = Math.min(level.getMaxBuildHeight() - 1, at.getY() + r);
        for (int cx = SectionPos.blockToSectionCoord(at.getX() - r); cx <= SectionPos.blockToSectionCoord(at.getX() + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(at.getZ() - r); cz <= SectionPos.blockToSectionCoord(at.getZ() + r); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int sy = SectionPos.blockToSectionCoord(minY); sy <= SectionPos.blockToSectionCoord(maxY); sy++) {
                    int index = level.getSectionIndexFromSectionY(sy);
                    if (index < 0 || index >= chunk.getSections().length) continue;
                    LevelChunkSection section = chunk.getSections()[index];
                    if (section.hasOnlyAir() || !section.maybeHas(kind)) continue;
                    scan(section, cx, sy, cz, at, r, minY, maxY, kind, found);
                }
            }
        }
        found.sort(Comparator.comparingDouble(p -> p.distSqr(at)));
        return found.size() > most ? new ArrayList<>(found.subList(0, most)) : found;
    }

    private static void scan(LevelChunkSection section, int cx, int sy, int cz, BlockPos at, int r, int minY, int maxY,
            Predicate<BlockState> kind, List<BlockPos> found) {
        int bx = SectionPos.sectionToBlockCoord(cx), by = SectionPos.sectionToBlockCoord(sy), bz = SectionPos.sectionToBlockCoord(cz);
        for (int y = Math.max(0, minY - by); y < 16 && by + y <= maxY; y++) {
            for (int x = Math.max(0, at.getX() - r - bx); x < 16 && bx + x <= at.getX() + r; x++) {
                for (int z = Math.max(0, at.getZ() - r - bz); z < 16 && bz + z <= at.getZ() + r; z++) {
                    if (kind.test(section.getBlockState(x, y, z))) found.add(new BlockPos(bx + x, by + y, bz + z));
                }
            }
        }
    }
}
