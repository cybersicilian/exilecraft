package com.cybersicilian.exile.rules;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The trait ids a {@link RoomSummary} carries ({@link RoomSummary#traits}), and the two a room's own shape gives. A
 * trait is what a system that already judges rooms found in one, so the room typer can name the room for it without
 * knowing the system: the game fills them (Exile Core's {@code RoomSummaries}), tests and the typer only read them.
 */
public final class RoomTraits {
    /** Blocks of a workroom family ({@code exile_core:workroom/<family>} tags): {@code workroom/smithy}. */
    public static final String WORKROOM = "workroom/";
    /** The room passes the grow room's LIT test: enough lit grow lamps for its floor. */
    public static final String GROW_LIT = "grow_lit";
    /** The room passes the clean room's tests. */
    public static final String CLEAN = "clean";
    /** The room keeps food as a cellar, icebox or cold room does. */
    public static final String COLD_STORE = "cold_store";
    /** Bee hives and apiaries in the room. */
    public static final String HIVE = "hive";
    /** Farm animals standing in the room. */
    public static final String ANIMAL = "animal";
    /** Jars, cages and tanks in the room holding a live creature (a critter, a bird, a fish): a terrarium's keep. */
    public static final String KEPT = "kept";
    /** Percent of its walls, floor and ceiling that are bare ground nobody worked ({@link BlockGrid#unworked}). */
    public static final String ROUGH = "rough";
    /** Percent of its floor no more than {@link #NARROW_WIDTH} across, one way or the other: a tunnel's floor. */
    public static final String NARROW = "narrow";
    /** The traits that are percents, not counts. */
    public static final Set<String> SHAPE = Set.of(ROUGH, NARROW);
    /** How wide a floor is at most and still narrow: a one- or two-wide tunnel. */
    public static final int NARROW_WIDTH = 2;

    private RoomTraits() {}

    public static String workroom(String family) { return WORKROOM + family; }

    /** The traits a room's own shape gives: how rough its walls and how narrow its floor, each in percent. */
    public static Map<String, Integer> shape(RoomScan.Room room) {
        Map<String, Integer> out = new HashMap<>();
        if (room.walls() > 0) out.put(ROUGH, Math.round(100f * room.unworked() / room.walls()));
        Set<Pos> floor = new HashSet<>();
        for (Pos p : room.interior()) if (!room.interior().contains(p.offset(0, -1, 0))) floor.add(p);
        if (floor.isEmpty()) return out;
        int narrow = 0;
        for (Pos p : floor) if (Math.min(run(floor, p, 1, 0), run(floor, p, 0, 1)) <= NARROW_WIDTH) narrow++;
        out.put(NARROW, Math.round(100f * narrow / floor.size()));
        return out;
    }

    /** How many floor cells stand in a row through {@code p} along {@code dx, dz}, itself included. */
    private static int run(Set<Pos> floor, Pos p, int dx, int dz) {
        int n = 1;
        for (Pos q = p.offset(dx, 0, dz); floor.contains(q) && n <= NARROW_WIDTH; q = q.offset(dx, 0, dz)) n++;
        for (Pos q = p.offset(-dx, 0, -dz); floor.contains(q) && n <= NARROW_WIDTH; q = q.offset(-dx, 0, -dz)) n++;
        return n;
    }
}
