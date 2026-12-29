package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;
import java.util.List;
import java.util.TreeMap;

/** Shared interior measurements and the opening character's private comparison. Never part of a mirrored board. */
public record StockpileDimensions(int width, int depth, int height, int cap, int construction, boolean own) {
    public static StockpileDimensions of(Stockpiles.Area area, int cap, int construction, boolean own) {
        return new StockpileDimensions(area.maxX() - area.minX() + 1, area.maxZ() - area.minZ() + 1,
                area.height(), cap, construction, own);
    }

    public boolean lowCeiling() { return height < cap; }

    public enum Advice { ABOVE_LIMIT, RAISE, EXPAND, NONE }

    /** Re-tying resets the cap to the closer's skill. Don't suggest cutting another character's or a town's ropes. */
    public Advice advice(Stockpiles.Size limit) {
        int side = limit.maxSide();
        if (width > side || depth > side || cap > limit.maxHeight()) return Advice.ABOVE_LIMIT;
        if (!own) return Advice.NONE;
        if (cap < limit.maxHeight() && !lowCeiling()) return Advice.RAISE;
        return width < side || depth < side ? Advice.EXPAND : Advice.NONE;
    }

    /** A reload can merge multiple packs. Like sizeFor, the last definition at each level wins. */
    public List<Stockpiles.Size> steps(List<Stockpiles.Size> table, int rows) {
        var levels = new TreeMap<Integer, Stockpiles.Size>();
        for (var size : table.isEmpty() ? Stockpiles.DEFAULT_SIZES : table) levels.put(size.minLevel(), size);
        var sorted = List.copyOf(levels.values());
        if (sorted.size() <= rows) return sorted;
        // Keep the player's tier and the next one visible even with an extended progression.
        int current = sorted.indexOf(Stockpiles.sizeFor(sorted, construction));
        int start = Math.clamp(current - 1, 0, sorted.size() - rows);
        return sorted.subList(start, start + rows);
    }
}
