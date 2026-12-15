package com.cybersicilian.exile_wilderness.world.site;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * Grades the ground round a site's footprint so every edge has a walkable, supported approach (#3446). Within
 * {@code width} blocks of the footprint (d blocks out, counted square), the ground's top may stand at most
 * {@code (d + 1) / 2} blocks above or below the site's base: one block of rise every two blocks of run, so a street
 * leaving the plot meets a stair of single steps and never a wall or a drop. Higher ground is cut back to that slope
 * and the column's own top block (grass, sand, the region's rock) laid on the cut; lower ground is built up to it with
 * the fill block under the same top, and everything above the graded top is cleared, so the approach has open sky.
 *
 * <p>A column is left as it stands when it holds water or another fluid (a lake, a spring in the bank), when another
 * structure's piece covers it (so a pass never cuts another build), or when its ground reaches the scan's ceiling (a
 * mountain flank: cutting under it would leave the rest hanging). It runs only in the generation pass of the chunk it
 * writes, so saved chunks and players' edits are never touched.
 */
final class SiteApron {
    /** How far above the steepest allowed top the scan looks for ground; ground at the ceiling is left alone. */
    private static final int HEADROOM = 16;

    private SiteApron() {
    }

    /** Grades the share of the apron that lies in {@code chunkBox}. */
    static void grade(WorldGenLevel level, StructureManager structures, StructurePiece self, BoundingBox footprint, int base,
                      int width, BlockState fill, BoundingBox chunkBox, ChunkPos chunkPos) {
        if (width <= 0) {
            return;
        }
        List<BoundingBox> others = others(structures, self, chunkPos);
        int x0 = Math.max(footprint.minX() - width, chunkBox.minX());
        int x1 = Math.min(footprint.maxX() + width, chunkBox.maxX());
        int z0 = Math.max(footprint.minZ() - width, chunkBox.minZ());
        int z1 = Math.min(footprint.maxZ() + width, chunkBox.maxZ());
        int ceiling = Math.min(level.getMaxBuildHeight() - 1, base + (width + 1) / 2 + HEADROOM);
        int bottom = Math.max(level.getMinBuildHeight(), base - (width + 1) / 2 - 1);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int d = Math.max(Math.max(footprint.minX() - x, x - footprint.maxX()),
                        Math.max(footprint.minZ() - z, z - footprint.maxZ()));
                if (d <= 0 || d > width || covered(others, x, z, bottom, ceiling)) {
                    continue;
                }
                int rise = (d + 1) / 2;
                column(level, at, x, z, base + rise, base - rise, ceiling, bottom, fill);
            }
        }
    }

    /** Cuts or builds one column to lie between {@code lo} and {@code hi}. */
    private static void column(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int hi, int lo, int ceiling,
                               int bottom, BlockState fill) {
        if (!level.getBlockState(at.set(x, ceiling, z)).isAir()) {
            return; // ground above the scan: a flank too high to grade without leaving an overhang
        }
        int ground = Integer.MIN_VALUE;
        for (int y = ceiling; y >= bottom; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (!s.getFluidState().isEmpty()) {
                return; // water over the ground, or in the bank
            }
            if (ground == Integer.MIN_VALUE && solid(s)) {
                ground = y;
                if (ground <= hi) {
                    break; // nothing to cut, and below here only the build-up looks
                }
            }
            if (ground != Integer.MIN_VALUE && y <= hi) {
                break; // the cut's whole range is dry
            }
        }
        if (ground == Integer.MIN_VALUE) {
            return; // no ground within reach (a ravine or the sea's edge): nothing to stand a bank on
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState top = level.getBlockState(at.set(x, ground, z));
        BlockState cap = top.isCollisionShapeFullBlock(level, at) ? top : fill;
        if (ground > hi) {
            for (int y = ceiling; y > hi; y--) {
                if (!level.getBlockState(at.set(x, y, z)).isAir()) {
                    level.setBlock(at, air, 2);
                }
            }
            if (solid(level.getBlockState(at.set(x, hi, z)))) {
                level.setBlock(at, cap, 2);
            }
        } else if (ground < lo) {
            for (int y = ground + 1; y < lo; y++) {
                level.setBlock(at.set(x, y, z), fill, 2);
            }
            level.setBlock(at.set(x, lo, z), cap, 2);
            for (int y = lo + 1; y <= ceiling; y++) {
                if (!level.getBlockState(at.set(x, y, z)).isAir()) {
                    level.setBlock(at, air, 2); // a plant left standing in the bank
                }
            }
        }
    }

    /** Ground a walker stands on: not air, not a fluid, not something a placed block would replace (a plant, snow). */
    private static boolean solid(BlockState s) {
        return !s.isAir() && !s.canBeReplaced() && s.getFluidState().isEmpty();
    }

    /** The boxes of every other structure's pieces that reach this chunk. */
    private static List<BoundingBox> others(StructureManager structures, StructurePiece self, ChunkPos chunkPos) {
        List<BoundingBox> out = new ArrayList<>();
        for (StructureStart start : structures.startsForStructure(chunkPos, s -> true)) {
            if (start.getPieces().contains(self)) {
                continue;
            }
            for (StructurePiece piece : start.getPieces()) {
                out.add(piece.getBoundingBox());
            }
        }
        return out;
    }

    private static boolean covered(List<BoundingBox> boxes, int x, int z, int y0, int y1) {
        for (BoundingBox b : boxes) {
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ() && b.maxY() >= y0 && b.minY() <= y1) {
                return true;
            }
        }
        return false;
    }
}
