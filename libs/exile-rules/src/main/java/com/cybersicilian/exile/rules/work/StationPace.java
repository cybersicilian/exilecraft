package com.cybersicilian.exile.rules.work;

import com.cybersicilian.exile.rules.Skill;
import java.util.Optional;

/**
 * How fast someone works a hand-worked station (docs/station-work.md): the station's base time for one stroke
 * (a load, a crank, a pump), shortened by the worker's level in the station's skill. A townsperson works at their
 * trade's level when the station trains their trade's skill, and at level 1 otherwise, so a smith cranks a
 * grindstone quickly and a farmer is slow at it. Pure rule, no Minecraft.
 */
public final class StationPace {
    /** Highest skill level (players' and townsfolk's alike). */
    public static final int MAX_LEVEL = 99;
    /** A stroke at level 1 when the station names no base time: one second. */
    public static final int DEFAULT_STROKE_TICKS = 20;

    private StationPace() {}

    /** Work multiplier for a level: +2% a level, so level 99 works about three times as fast as level 1. */
    public static double levelFactor(int level) {
        return 1.0 + 0.02 * (Math.max(1, Math.min(MAX_LEVEL, level)) - 1);
    }

    /** Ticks one stroke takes at {@code level}: the base divided by the level factor, never under one tick. */
    public static int strokeTicks(int baseTicks, int level) {
        int base = baseTicks > 0 ? baseTicks : DEFAULT_STROKE_TICKS;
        return Math.max(1, (int) Math.round(base / levelFactor(level)));
    }

    /**
     * The level someone works a station at: their trade's level when the station trains their trade's skill,
     * else 1. A station that trains nothing is worked at level 1 by everyone.
     */
    public static int level(Optional<Skill> station, Optional<Skill> trade, int tradeLevel) {
        return station.isPresent() && station.equals(trade) ? Math.max(1, Math.min(MAX_LEVEL, tradeLevel)) : 1;
    }
}
