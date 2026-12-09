package com.cybersicilian.exile_core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Whether a place's water runs by the world's drainage plan (#1578, #2598): a stream or river of the plan, or still
 * water (a lake, the sea, or no planned water at all). Core holds the question; the mod that plans the water answers it
 * (Exile Wilderness's {@code world/drainage/Drainage} registers on load), so Core never compiles against the planner.
 * With no planner, in a level it doesn't plan, or while the plan is still being worked out, the answer is
 * {@link Answer#UNKNOWN} and the asker falls back to its own reading (a flowing cell, a river biome).
 *
 * <p>Asked by traps that need moving water (the fish weir, {@code fishing/weir/FishWeir}); cheap enough for a check every
 * few seconds, not every tick of every block.
 */
public final class RunningWater {
    public enum Answer { RUNNING, STILL, UNKNOWN }

    /** The planner's answer for a place; never null. */
    @FunctionalInterface
    public interface Plan {
        Answer at(ServerLevel level, BlockPos pos);
    }

    private static final Plan NONE = (level, pos) -> Answer.UNKNOWN;
    private static volatile Plan plan = NONE;

    private RunningWater() {}

    /** The planner registers its answer once, on load; a later registration replaces it. Returns the one it replaced (GameTests put it back). */
    public static Plan register(Plan answer) {
        Plan was = plan;
        plan = answer == null ? NONE : answer;
        return was;
    }

    /** The plan's answer at {@code pos}; {@link Answer#UNKNOWN} when no plan can say. */
    public static Answer at(ServerLevel level, BlockPos pos) {
        Answer a = plan.at(level, pos);
        return a == null ? Answer.UNKNOWN : a;
    }
}
