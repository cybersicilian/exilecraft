package com.cybersicilian.exile_core.cyber;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/**
 * Where a spatial cell's room stands in Cyberspace (#2375, #3485; Ian, 2026-12-13): AE2's Spatial IO no longer sends
 * a build to its own spatial dimension, it sets the build down at full size in its owner's Cyberspace, where a
 * jacked-in player can walk through it. Each cell's plot gets one <b>bay</b>, sized by the cell, laid out on the
 * owner's plot so that bays never meet each other or the store's floor ({@code compat/ae2/CyberFloor}, which stands
 * north of the anchor).
 *
 * <p>The layout: bays stand south of the anchor in rows. A row starts {@link #SOUTH} blocks south of the anchor and
 * {@link #WEST} blocks west of it, runs east for at most {@link #ROW_LENGTH} blocks, and is {@link #ROW_DEPTH} deep
 * (AE2's largest plot and a gap). Each bay takes the next place east in the first row with room; rows go on south up
 * to {@link #ROWS}. The Cyberspace mod gives each player a region 4096 blocks square and sets them down 128 blocks in
 * from its north-west corner, so every bay stays inside its owner's region. A bay's floor is the anchor's level: the
 * build stands on the Cyberspace floor where its owner walks.
 *
 * <p>This class is pure layout and needs none of AE2's classes; {@link CyberData} keeps the bays with the world.
 */
public final class CyberBays {
    private CyberBays() {}

    /** AE2's largest spatial plot, a side (its {@code SpatialStoragePlot.MAX_SIZE}). */
    public static final int MAX_SIDE = 128;
    /** Air between two bays, and between a bay and the row's edge. */
    public static final int GAP = 4;
    public static final int SOUTH = 8, WEST = 8;
    public static final int ROW_LENGTH = 1024, ROW_DEPTH = MAX_SIDE + GAP, ROWS = 24;
    /** The Cyberspace dimension's top (its dimension type: min_y 0, height 256). */
    public static final int TOP = 256;

    /** One cell's room in Cyberspace: whose it is, its lower north-west corner, and its size. */
    public record Bay(UUID owner, BlockPos origin, BlockPos size) {
        /** The row a bay stands in, counted south from the anchor. */
        int row(BlockPos anchor) {
            return (origin.getZ() - anchor.getZ() - SOUTH) / ROW_DEPTH;
        }

        /** The first x east of this bay where the next bay in its row may start. */
        int eastEnd() {
            return origin.getX() + size.getX() + GAP;
        }
    }

    /**
     * The place for a new bay of the given size on an owner's plot, given the bays the owner already has. Empty when
     * the size is beyond AE2's largest or the owner's rows are full.
     */
    public static Optional<BlockPos> place(BlockPos anchor, Collection<Bay> owned, BlockPos size) {
        if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1) return Optional.empty();
        if (size.getX() > MAX_SIDE || size.getY() > MAX_SIDE || size.getZ() > MAX_SIDE) return Optional.empty();
        int y = Math.max(0, Math.min(anchor.getY(), TOP - size.getY()));
        int start = anchor.getX() - WEST;
        for (int row = 0; row < ROWS; row++) {
            int x = start;
            for (Bay bay : owned) {
                if (bay.row(anchor) == row) x = Math.max(x, bay.eastEnd());
            }
            if (x + size.getX() <= start + ROW_LENGTH) {
                return Optional.of(new BlockPos(x, y, anchor.getZ() + SOUTH + row * ROW_DEPTH));
            }
        }
        return Optional.empty();
    }
}
