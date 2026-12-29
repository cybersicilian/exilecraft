package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** One proposed tie, evaluated before spending cordage on both sides of the connection. */
public record RopeSpan(Measure measure, int cost, @Nullable Why refusal,
                       @Nullable List<BlockPos> loop, @Nullable Ropes.Corners floor) {
    public static RopeSpan between(Level level, StickPostBlockEntity from, StickPostBlockEntity to, int limit) {
        BlockPos a = from.getBlockPos(), b = to.getBlockPos();
        int dx = Math.abs(a.getX() - b.getX()), dz = Math.abs(a.getZ() - b.getZ());
        int cost = StockpileSizeTable.INSTANCE.cordageFor(Math.hypot(dx, dz));
        Why reason = null;
        if (a.getY() != b.getY()) reason = Why.PLACE;
        else if (from.ropeTo(b) != null) reason = Why.DONE;
        else if (from.ropes().size() >= StickPostBlockEntity.MAX_ROPES
                || to.ropes().size() >= StickPostBlockEntity.MAX_ROPES) reason = Why.FULL;

        // The other three sides may have been tied by a more experienced player.
        List<BlockPos> loop = reason == null ? Ropes.loop(level, a, b) : null;
        Ropes.Corners floor = loop == null ? null : Ropes.rectangle(loop);
        Measure measure = floor == null ? Measure.between(a, b, limit) : new Measure(floor.width(), floor.depth(), limit);
        if (!measure.fits()) reason = Why.UNSKILLED;
        return new RopeSpan(measure, cost, reason, loop, floor);
    }

    /** Count only interior cells, whether scouting a spot, tying a side or completing a rectangle. */
    public record Measure(int width, int depth, int limit) {
        public static Measure between(BlockPos a, BlockPos b, int limit) {
            return new Measure(Math.max(0, Math.abs(a.getX() - b.getX()) - 1),
                    Math.max(0, Math.abs(a.getZ() - b.getZ()) - 1), limit);
        }

        public boolean fits() { return width <= limit && depth <= limit; }

        public Component label() {
            var label = Component.empty();
            if (width > 0) label.append(axis("X", width));
            if (width > 0 && depth > 0) label.append("   ");
            if (depth > 0) label.append(axis("Z", depth));
            return label;
        }

        private Component axis(String axis, int blocks) {
            if (blocks > limit) return Component.translatableWithFallback("exile_core.stockpile.rope.excess",
                    "! %s %s/%s (%s over)", axis, blocks, limit, blocks - limit).withColor(0xFF8876);
            return Component.literal(axis + " " + blocks + "/" + limit);
        }
    }
}
