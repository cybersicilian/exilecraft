package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile.rules.Stockpiles;

/** Interior measurements and ownership for the viewer. Never part of a mirrored board. */
public record StockpileDimensions(int width, int depth, int height, int cap, boolean own) {
    public static StockpileDimensions of(Stockpiles.Area area, int cap, boolean own) {
        return new StockpileDimensions(area.maxX() - area.minX() + 1, area.maxZ() - area.minZ() + 1,
                area.height(), cap, own);
    }

    public boolean lowCeiling() { return height < cap; }

    public enum Advice { ABOVE_LIMIT, RAISE, EXPAND, NONE }

    /** Re-tying uses the current size settings. Don't suggest cutting another character's or a town's ropes. */
    public Advice advice(Stockpiles.Size limit) {
        int side = limit.maxSide();
        if (width > side || depth > side || cap > limit.maxHeight()) return Advice.ABOVE_LIMIT;
        if (!own) return Advice.NONE;
        if (cap < limit.maxHeight() && !lowCeiling()) return Advice.RAISE;
        return width < side || depth < side ? Advice.EXPAND : Advice.NONE;
    }
}
