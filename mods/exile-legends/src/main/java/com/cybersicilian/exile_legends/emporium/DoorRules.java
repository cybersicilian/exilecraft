package com.cybersicilian.exile_legends.emporium;

import java.util.Collection;
import java.util.Set;

/**
 * Where and when Rhev Boul's door may open (Ian, 2026-12-04). It never opens behind the same door twice, never within
 * four chunks of the door it last opened behind, never twice at the same time, and never twice within an in-game week.
 * Once open it stays open until everyone has left the shop ({@link EmporiumVisits}). No Minecraft types, so it is
 * tested on its own ({@code DoorRulesTest}).
 */
public final class DoorRules {
    private DoorRules() {}

    /** Days that must pass between one opening and the next. */
    public static final int WEEK = 7;
    /** A new door must be more than this many chunks (on either axis) from the last one, in the same dimension. */
    public static final int CHUNKS_APART = 4;

    /** A door, by the lower half's block, in a dimension. */
    public record Door(String dimension, int x, int y, int z) {
        public int chunkX() { return x >> 4; }

        public int chunkZ() { return z >> 4; }

        public double distanceSq(String dim, double px, double py, double pz) {
            if (!dimension.equals(dim)) return Double.MAX_VALUE;
            double dx = x + 0.5 - px, dy = y + 0.5 - py, dz = z + 0.5 - pz;
            return dx * dx + dy * dy + dz * dz;
        }
    }

    /** Why a door may or may not open now. */
    public enum Verdict { OK, OPEN_NOW, TOO_SOON, SAME_DOOR, TOO_CLOSE }

    /**
     * Whether {@code door} may open today.
     *
     * @param open    whether the shop is open behind some door right now
     * @param used    every door it has opened behind
     * @param last    the door it opened behind last, or null before the first
     * @param lastDay the day it opened there
     */
    public static Verdict check(Door door, boolean open, Set<Door> used, Door last, long lastDay, long today) {
        if (open) return Verdict.OPEN_NOW;
        if (last != null && today - lastDay < WEEK) return Verdict.TOO_SOON;
        if (used.contains(door)) return Verdict.SAME_DOOR;
        if (last != null && tooClose(door, last)) return Verdict.TOO_CLOSE;
        return Verdict.OK;
    }

    static boolean tooClose(Door a, Door b) {
        if (!a.dimension().equals(b.dimension())) return false;
        return Math.max(Math.abs(a.chunkX() - b.chunkX()), Math.abs(a.chunkZ() - b.chunkZ())) <= CHUNKS_APART;
    }

    /** The chance that opening a door that passes {@link #check} brings the shop: higher near a lawn flamingo. */
    public static double chance(double base, double flamingoFactor, boolean nearFlamingo) {
        return Math.min(1.0, nearFlamingo ? base * flamingoFactor : base);
    }

    /** Whether any flamingo stands within {@code range} blocks of the door. */
    public static boolean nearFlamingo(Door door, Collection<Door> flamingos, double range) {
        double r2 = range * range;
        for (Door f : flamingos) {
            if (f.distanceSq(door.dimension(), door.x() + 0.5, door.y() + 0.5, door.z() + 0.5) <= r2) return true;
        }
        return false;
    }

    /** Whether a player banned until {@code until} (or never, when null) is still banned today. */
    public static boolean banned(Long until, long today) {
        return until != null && today < until;
    }
}
