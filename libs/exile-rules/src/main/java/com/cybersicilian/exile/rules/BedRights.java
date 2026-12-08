package com.cybersicilian.exile.rules;

import java.util.Map;
import java.util.Set;

/**
 * Whose a house is, by the beds that stood in it (docs/houses.md, "Whose house"). A bed the world was made with keeps
 * its whole building from being a player's home for good; a bed townsfolk sleep in keeps its room, for as long as it is
 * theirs. The places are what is judged, not the beds, so breaking one and putting it back (or another, anywhere in
 * the same building or room) changes nothing.
 */
public final class BedRights {
    /** Until when a bed the world was made with is someone else's. */
    public static final long ALWAYS = Long.MAX_VALUE;
    /** How many days a bed stays a townsperson's after the night they last slept in it. */
    public static final int SLEPT_DAYS = 7;

    private static final int[][] REACH = {{0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private BedRights() {}

    /** Whether a bed the world was made with stands, or stood, in the house or where {@code bed} is. */
    public static boolean worldMade(HouseScan.House house, Pos bed, Map<Pos, Long> others) {
        Set<Pos> inside = house.interior();
        return others.entrySet().stream().anyMatch(e -> e.getValue() == ALWAYS && (near(e.getKey(), bed) || touches(inside, e.getKey())));
    }

    /**
     * Whether a townsperson has slept, lately, in the bed or its room ({@code room}'s open cells; none outdoors). A bed
     * the world was made with ({@link #ALWAYS}) is not slept in for that: an inn's or a bunkhouse's free bed stays free
     * to let (#2784); the nights slept in one are kept beside it ({@code OthersBeds.sleptIn}).
     */
    public static boolean slept(Set<Pos> room, Pos bed, Map<Pos, Long> others, long today) {
        return others.entrySet().stream().anyMatch(e -> e.getValue() != ALWAYS && e.getValue() >= today && inRoom(room, bed, e.getKey()));
    }

    /** Whether {@code p} is that bed or in its room, where a lease on either holds for both. */
    public static boolean inRoom(Set<Pos> room, Pos bed, Pos p) { return near(p, bed) || touches(room, p); }

    /** The open cells of the room the house was scanned from; none without a house. */
    public static Set<Pos> firstRoom(HouseScan.House house) {
        return house.valid() ? house.rooms().get(0).interior() : Set.of();
    }

    /** The last day of a lease of {@code days}, on top of what is left of one that runs to {@code until}. */
    public static long leaseUntil(long until, long today, int days) { return Math.max(until, today - 1) + days; }

    private static boolean near(Pos a, Pos b) {
        return Math.abs(a.x() - b.x()) + Math.abs(a.y() - b.y()) + Math.abs(a.z() - b.z()) <= 1;
    }

    /** In it, or a block put where the bed was and so part of its walls. */
    private static boolean touches(Set<Pos> inside, Pos p) {
        for (int[] d : REACH) if (inside.contains(p.offset(d[0], d[1], d[2]))) return true;
        return false;
    }
}
