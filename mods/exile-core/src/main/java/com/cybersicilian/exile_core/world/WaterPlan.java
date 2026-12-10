package com.cybersicilian.exile_core.world;

/**
 * The overworld's planned water at a column, by the seed's drainage plan alone (#1578, #2752): a stream, a river, a
 * lake, or none. Unlike {@link RunningWater} it needs no level, so world generation can ask it while a chunk's
 * structures are placed, before the plan's water is painted into the ground (a settlement scores its site by it,
 * Exile Command's {@code role/growth/SurfaceSite}). Core holds the question; the mod that plans the water answers it
 * (Exile Wilderness's {@code world/drainage/Drainage} registers on load), so Core never compiles against the planner.
 * With no planner, or while the plan is still being worked out, the answer is {@link Kind#UNKNOWN} and the asker falls
 * back to what the terrain noise shows.
 *
 * <p>The plan is the overworld's: ask it only for overworld columns. One answer paints a few columns of the plan, so
 * ask it for a handful of columns per decision, not for every column of a chunk.
 */
public final class WaterPlan {
    public enum Kind { NONE, STREAM, RIVER, LAKE, UNKNOWN }

    /** The planner's answer for an overworld column; never null. */
    @FunctionalInterface
    public interface Plan {
        Kind at(int x, int z);
    }

    private static final Plan NONE = (x, z) -> Kind.UNKNOWN;
    private static volatile Plan plan = NONE;

    private WaterPlan() {}

    /** The planner registers its answer once, on load; a later registration replaces it. Returns the one it replaced (GameTests put it back). */
    public static Plan register(Plan answer) {
        Plan was = plan;
        plan = answer == null ? NONE : answer;
        return was;
    }

    /** The plan's water at (x, z); {@link Kind#UNKNOWN} when no plan can say. */
    public static Kind at(int x, int z) {
        Kind k = plan.at(x, z);
        return k == null ? Kind.UNKNOWN : k;
    }
}
