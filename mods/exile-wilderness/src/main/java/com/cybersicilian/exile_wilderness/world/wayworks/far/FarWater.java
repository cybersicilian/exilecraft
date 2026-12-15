package com.cybersicilian.exile_wilderness.world.wayworks.far;

import com.cybersicilian.exile_wilderness.geo.drainage.Channel;
import com.cybersicilian.exile_wilderness.geo.drainage.DrainagePlan;
import com.cybersicilian.exile_wilderness.geo.drainage.Reach;
import com.cybersicilian.exile_wilderness.world.drainage.Drainage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * The drainage plan's streams, lakes and valley sides over one far section (#3451), so far rivers run where the real
 * ones will and far valleys are cut as the carve cuts them. The rules are the carve's own (Carve.column): a stream
 * stands at its planned top where the ground reaches within {@link #FILL} of it, its bed {@code depth} below; a stream
 * under more than the config's cover (and too small to be a river) runs underground and leaves the surface alone; a
 * lake fills the ground under its top; beside a stream the ground is cut down to its bank.
 *
 * <p>A fine section (columns {@link #PAINT_STEP} blocks or narrower) paints the plan over its whole box once, as the
 * carve does a chunk. A coarser one reads lakes alone, column by column: a stream narrower than one far column would
 * not show from there, and painting a box a few kilometres wide costs more than drawing it saves.
 */
final class FarWater {
    /** The coarsest column, in blocks, whose section still paints streams and banks. */
    static final int PAINT_STEP = 4;
    /** How far under a stream's planned top the ground may stand and still hold it there (Carve.FILL). */
    private static final int FILL = 2;
    /** No planned water: another dimension, drainage off, or the plan isn't read. */
    static final FarWater NONE = new FarWater(null, null);

    /** A column as the plan leaves it: its top block's y and its water's top block's y ({@link #DRY} for none). */
    record Cut(int top, int water) {
    }

    static final int DRY = Integer.MIN_VALUE;

    private final Drainage.Planned planned;
    private final Channel.Columns cols;

    private FarWater(Drainage.Planned planned, Channel.Columns cols) {
        this.planned = planned;
        this.cols = cols;
    }

    /**
     * The plan over the box of {@code side} blocks from (x0, z0), read in columns {@code step} blocks wide. Waits for
     * the overworld's plan on a world's first start (the caller is off the server thread); other levels have none.
     */
    static FarWater of(ServerLevel level, int x0, int z0, int side, int step) {
        if (level.dimension() != Level.OVERWORLD) {
            return NONE;
        }
        Drainage.await(level);
        Drainage.Planned p = Drainage.now();
        if (p == null) {
            return NONE;
        }
        // The box reaches a bank's width past the section, so streams just outside it still cut their banks in it.
        int pad = Reach.BANK;
        Channel.Columns c = step <= PAINT_STEP ? p.channel().paint(x0 - pad, z0 - pad, side + 2 * pad, side + 2 * pad) : null;
        return new FarWater(p, c);
    }

    /**
     * Column (x, z), whose top block stands at {@code top} ({@code wet} when the sea or an aquifer already stands on
     * it), as the plan cuts and fills it.
     */
    Cut cut(int x, int z, int top, boolean wet) {
        if (planned == null) {
            return new Cut(top, DRY);
        }
        int k = cols == null ? -1 : cols.index(x, z);
        int lake = k >= 0 ? cols.lake[k] : planned.channel().lakeAt(x, z);
        if (k < 0) {
            return lake != DrainagePlan.DRY && top < lake ? new Cut(top, lake) : new Cut(top, DRY);
        }
        if (cols.bank[k] != DrainagePlan.DRY) {
            top = Math.min(top, cols.bank[k]);
        }
        int water = lake != DrainagePlan.DRY && top < lake ? lake : DRY;
        int lvl = cols.level[k];
        if (lvl == DrainagePlan.DRY) {
            return new Cut(top, water);
        }
        int streamTop = top >= lvl - FILL ? lvl : top;
        float catchment = cols.owner[k] < 0 ? 0 : planned.plan().catchment(cols.owner[k]);
        boolean buried = !wet && water == DRY && planned.config().tunnels(catchment, top - streamTop);
        if (buried) {
            return new Cut(top, water);
        }
        int bed = Math.min(top + 1, streamTop - Math.max(1, cols.depth[k]) + 1);
        return new Cut(bed - 1, Math.max(water, streamTop));
    }
}
