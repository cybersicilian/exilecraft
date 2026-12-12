package com.cybersicilian.exile_core.world.gen;

/**
 * A structure's cheap first word on a start: false where it is sure to stand down, without planning anything. Callers
 * that chart where structures will stand from their placement alone (a home's villages, a map) ask it instead of
 * running the full {@code findGenerationPoint}, which for a planned town reads hundreds of noise columns. True only
 * means "not ruled out": the full check can still refuse.
 */
public interface QuickSite {
    boolean mayStand(int blockX, int blockZ);
}
