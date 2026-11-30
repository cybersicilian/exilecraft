package com.cybersicilian.exile.rules;

import java.util.HashMap;
import java.util.Map;

/**
 * The part of each skill's XP below one whole point, kept for the next award (#1119). Without it a 1 XP act at a 0.5x
 * multiplier (stone, by a player who hasn't eaten a dish yet) floored to nothing every time and never trained its skill;
 * with it two such acts pay one point, so every award pays exactly what the multiplier says, over time.
 */
public final class XpCarry {
    /** Float error below this is a whole point, so 0.1 x 10 pays 1, not 0. */
    private static final double EPSILON = 1e-9;
    private final Map<Skill, Double> carried = new HashMap<>();

    /** Adds {@code earned} to the fraction {@code skill} carries; returns the whole points it now makes and keeps the rest. */
    public long take(Skill skill, double earned) {
        if (earned <= 0) return 0;
        double total = earned + carried.getOrDefault(skill, 0.0);
        long whole = (long) Math.floor(total + EPSILON);
        carried.put(skill, Math.max(0, total - whole));
        return whole;
    }

    /** The fraction {@code skill} carries now, in [0, 1). */
    public double carried(Skill skill) { return carried.getOrDefault(skill, 0.0); }
}
