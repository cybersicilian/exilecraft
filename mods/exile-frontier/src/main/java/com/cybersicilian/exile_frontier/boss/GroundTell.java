package com.cybersicilian.exile_frontier.boss;

import net.minecraft.server.level.ServerLevel;

/**
 * What a wound-up blow shows on the ground while it winds up ({@link FrontierBoss#windup}): where it will land and how
 * long is left. A ring for a blow that lands on a spot ({@link GroundMark}), a lane for one that thrusts down a line
 * ({@link GroundLane}).
 */
public interface GroundTell {
    /** Draws the tell {@code progress} (0 to 1) of the way through its wind-up. */
    void draw(ServerLevel level, double progress);
}
