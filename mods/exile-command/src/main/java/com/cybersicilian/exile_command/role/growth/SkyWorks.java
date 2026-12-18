package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;

/**
 * What flyers build on a sky settlement's isles (#3592, docs/sky-cities.md § Flyers' works): things that have no
 * stair or ladder, because their builders need none. Pure: the isle's piece, the test and the preview read the same
 * cells.
 * <ul>
 * <li><b>A landing ledge</b>: a deck three wide run {@link #LEDGE} past the rim, with no rail, and a lantern on a post
 * at each far corner. Verb: land.</li>
 * <li><b>The roost</b>: on the town's one roost isle, four lesser masts with cross-perches round a spire: a mast 12 to 20 tall, with a perch arm every four blocks,
 * turning as it climbs, and a railless platform with a lantern on top. Verb: perch.</li>
 * </ul>
 */
public final class SkyWorks {
    /** How far a ledge runs past the rim, how far it starts inside it, and half its width. */
    static final int LEDGE = 6, LEDGE_IN = 1, LEDGE_HALF = 1;
    /** A spire's least height, how much taller it may be, the blocks between perches, and a perch arm's length. */
    static final int SPIRE = 12, SPIRE_MORE = 8, PERCH_EVERY = 4, ARM = 3;
    /** The most any of these stands over an isle's floor: what the isle's piece adds to its box. */
    static final int TOP = SPIRE + SPIRE_MORE + 3;
    /** Step along each side, as Direction's 2D values: south, west, north, east. */
    static final int[][] STEPS = {{0, 1}, {-1, 0}, {0, -1}, {1, 0}};

    public enum Kind {
        PLANKS, FENCE, POST, LANTERN
    }

    public record Cell(int x, int y, int z, Kind kind) {
    }

    private SkyWorks() {
    }

    /** A landing ledge off the isle's rim on {@code side} (a Direction's 2D value). */
    static List<Cell> ledge(SkyIsle isle, int side) {
        List<Cell> out = new ArrayList<>();
        int sx = STEPS[side][0], sz = STEPS[side][1], rim = isle.rim(sx, sz), deck = isle.floor() - 1;
        for (int d = rim - LEDGE_IN; d <= rim + LEDGE; d++) {
            for (int w = -LEDGE_HALF; w <= LEDGE_HALF; w++) {
                int x = isle.cx() + sx * d - sz * w, z = isle.cz() + sz * d + sx * w;
                if (isle.on(x, z)) continue;
                out.add(new Cell(x, deck, z, Kind.PLANKS));
                if (d == rim + LEDGE && w != 0) {
                    out.add(new Cell(x, deck + 1, z, Kind.FENCE));
                    out.add(new Cell(x, deck + 2, z, Kind.LANTERN));
                }
            }
        }
        return out;
    }

    /** Where a ledge on {@code side} ends: its far middle column, {x, z}. */
    static int[] ledgeEnd(SkyIsle isle, int side) {
        int reach = isle.rim(STEPS[side][0], STEPS[side][1]) + LEDGE;
        return new int[] {isle.cx() + STEPS[side][0] * reach, isle.cz() + STEPS[side][1] * reach};
    }

    /** How tall the isle's roost spire stands over its floor, to its platform. */
    static int spire(SkyIsle isle) {
        return SPIRE + (int) Math.floorMod(isle.seed() >>> 20, (long) SPIRE_MORE + 1);
    }

    /** How far the roost's lesser masts stand from its spire. */
    static final int ROOST = 6;

    /** Where the roost isle's masts stand, {x, z} each: the spire at the middle, then four lesser masts round it. */
    static List<int[]> masts(SkyIsle isle) {
        List<int[]> out = new ArrayList<>();
        out.add(new int[] {isle.cx(), isle.cz()});
        int turn = (int) Math.floorMod(isle.seed() >>> 28, 4L);
        for (int k = 0; k < 4; k++) {
            int[] s = STEPS[(k + turn) % 4], t = STEPS[(k + turn + 1) % 4];
            out.add(new int[] {isle.cx() + s[0] * ROOST + t[0] * 2, isle.cz() + s[1] * ROOST + t[1] * 2});
        }
        return out;
    }

    /**
     * The town's roost, on its one roost isle (Ian, 2026-12-18: "one dedicated roost island per network"): the spire
     * at the middle and four lesser masts round it, 6 to 10 tall, each with a cross-perch on top and a lantern.
     */
    static List<Cell> roost(SkyIsle isle) {
        List<Cell> out = new ArrayList<>(perch(isle));
        List<int[]> masts = masts(isle);
        for (int k = 1; k < masts.size(); k++) {
            int x = masts.get(k)[0], z = masts.get(k)[1], tall = 6 + (int) Math.floorMod(isle.seed() >>> (8 + 3 * k), 5L);
            for (int y = 0; y < tall; y++) out.add(new Cell(x, isle.floor() + y, z, Kind.POST));
            int[] s = STEPS[k % 2];   // the cross-perch, north-south on two and east-west on two
            for (int d = -2; d <= 2; d++) out.add(new Cell(x + s[0] * d, isle.floor() + tall, z + s[1] * d, Kind.PLANKS));
            out.add(new Cell(x, isle.floor() + tall + 1, z, Kind.LANTERN));
        }
        return out;
    }

    /** A roost spire at the isle's middle. */
    static List<Cell> perch(SkyIsle isle) {
        List<Cell> out = new ArrayList<>();
        int x = isle.cx(), z = isle.cz(), floor = isle.floor(), tall = spire(isle);
        int turn = (int) Math.floorMod(isle.seed() >>> 28, 4L);
        for (int y = 0; y < tall; y++) {
            out.add(new Cell(x, floor + y, z, Kind.POST));
            if (y >= PERCH_EVERY && y % PERCH_EVERY == 0 && y < tall - 2) {
                int[] s = STEPS[(turn + y / PERCH_EVERY) % 4];
                for (int d = 1; d <= ARM; d++) out.add(new Cell(x + s[0] * d, floor + y, z + s[1] * d, Kind.PLANKS));
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) out.add(new Cell(x + dx, floor + tall, z + dz, Kind.PLANKS));
        }
        out.add(new Cell(x, floor + tall + 1, z, Kind.FENCE));
        out.add(new Cell(x, floor + tall + 2, z, Kind.LANTERN));
        return out;
    }
}
