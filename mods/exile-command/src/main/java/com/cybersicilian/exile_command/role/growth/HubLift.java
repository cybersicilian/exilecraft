package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A hub's chain lift (#2757, docs/cavern-towns.md § The way in): a shaft cut from the hall's floor straight down to a
 * landing just over the seam rock at the layer's bottom, and Create's elevator on it, so the car is the thing you ride
 * (Create's own elevator pulley, cabin, contacts and controls; no block of ours). Seen from above, with {@code x} east
 * and {@code z} south of the shaft's middle:
 *
 * <ul>
 *   <li><b>The shaft</b>: 3 by 3 open ({@link #shaft}), lined with the layer's rock ({@link #lining}) from the floor down
 *       to the bottom landing, a pocket 7 by 7 and 4 high ({@link #pocket}) whose floor is a block over the seam rock.</li>
 *   <li><b>The car</b>, resting at the hall: a deck flush with the hall's floor, four fence posts, a slab roof whose
 *       middle hangs from the pulley; a redstone contact on its east side and contraption controls on its north. A
 *       contact in the shaft's east wall at each landing, one column, makes the two floors; a button on each, backed by
 *       a charged cell (redstone runs on electricity in the pack), calls the car.</li>
 *   <li><b>The headframe</b> over the shaft: posts and beams, the pulley over the car, and its drive to the west: a
 *       water wheel turned by a spring falling past it into a drain, geared up twice by cogwheels (8, 16, 32 rpm),
 *       about 2.5 blocks a second at the car.</li>
 *   <li><b>The rail</b> round the shaft at the hall, with a gate on its south side where you step onto the car.</li>
 * </ul>
 *
 * Free of Minecraft, so a test can read it; {@link HubLiftBlocks} lays it chunk by chunk as a {@link CavernPiece.Kind#LIFT}.
 */
public record HubLift(int x, int z, int floor, int bottom) {
    /**
     * Rows of a seamed floor over the layer's bottom (Exile Wilderness's {@code GlobeLayers.BAND}; {@code WaysDown}'s
     * {@code SEAM_ROWS}): the landing's floor is the row over them, so the seam is the next block you dig.
     */
    static final int SEAM_ROWS = 6;
    /** A shaft shallower than this is no lift: the seam is a short dig from the hall. */
    static final int MIN_DROP = 8;
    /** Blocks from the shaft's middle to the edge of all it stands on (rail, drive, spring, pocket walls). */
    static final int REACH = 4;
    /** Clear floor kept between the lift's footprint and the buildings' chamber. */
    static final int CLEAR = 2;
    /** How high the headframe and spring stand over the hall's floor (the spring's cap is the highest block). */
    static final int HEAD = 9;
    /** How far south of the shaft's middle you board at the hall, outside the gate ({@link #landing}). */
    static final int BOARD = 3;
    /** How high over the hall's floor the pulley hangs, over the car's roof. */
    static final int PULLEY_UP = 3;

    /** What stands at one of the lift's fixed spots. */
    enum Part {
        DECK, POST, ROOF, CAR_CONTACT, CONTROLS, WALL_CONTACT, BUTTON, CELL, PEDESTAL, RAIL, GATE, PULLEY, BEAM,
        WHEEL, LARGE_COG, SMALL_COG, SPRING_ROCK, SOURCE, FALL, DRAIN, LANTERN
    }

    record Fitting(Part part, int x, int y, int z) {
    }

    /** The bottom landing's floor over a layer whose lowest block is {@code minY}: the row over its seam band. */
    static int bottomOver(int minY) {
        return minY + SEAM_ROWS + 1;
    }

    /** How far the car drops, hall to landing. */
    int drop() {
        return floor - bottom;
    }

    /** The piece's box: x0, y0, z0, x1, y1, z1. */
    int[] box() {
        return new int[] {x - REACH, bottom - 2, z - REACH, x + REACH, floor + HEAD, z + REACH};
    }

    /** Where you stand to board at the hall: outside the gate, on the hall's floor. */
    int[] landing() {
        return new int[] {x, floor, z + BOARD};
    }

    /**
     * The pulley's block, from the boarding spot a town keeps ({@link #landing}; {@code TownBuilds.Town.lift}): what the
     * lift's how-to card stands by (#2780).
     */
    public static int[] pulleyFrom(int lx, int ly, int lz) {
        return new int[] {lx, ly + PULLEY_UP, lz - BOARD};
    }

    /**
     * Whether a block is part of the lift's top at the hall (car, rail, gate, headframe, drive, spring and the boarding
     * spot), from the boarding spot a town keeps; the shaft below the deck is left out.
     */
    public static boolean atTop(int lx, int ly, int lz, int bx, int by, int bz) {
        int cz = lz - BOARD;
        return Math.abs(bx - lx) <= REACH && Math.abs(bz - cz) <= REACH && by >= ly - 1 && by <= ly + HEAD;
    }

    boolean shaft(int bx, int bz) {
        return Math.abs(bx - x) <= 1 && Math.abs(bz - z) <= 1;
    }

    /** The ring of rock round the shaft. */
    boolean lining(int bx, int bz) {
        return Math.max(Math.abs(bx - x), Math.abs(bz - z)) == 2;
    }

    /** The open pocket at the bottom landing (its floor is {@code bottom - 1}). */
    boolean pocket(int bx, int by, int bz) {
        return Math.abs(bx - x) <= 3 && Math.abs(bz - z) <= 3 && by >= bottom && by <= bottom + 3;
    }

    /**
     * Where the lift stands in a hub's hall: beside the buildings' chamber ({@code minX..maxX}, {@code minZ..maxZ}),
     * east, west, south or north of it in that order, wherever its whole footprint is open hall at the floor and at the
     * headframe's height and keeps {@link #CLEAR} from the chamber. Empty where none fits or the drop is too short.
     */
    static Optional<HubLift> site(HubHollow hall, int minX, int maxX, int minZ, int maxZ, int bottom) {
        int floor = hall.floor();
        if (floor - bottom < MIN_DROP) return Optional.empty();
        int gap = CLEAR + REACH + 1;
        int[][] tries = {{maxX + gap, hall.z()}, {minX - gap, hall.z()}, {hall.x(), maxZ + gap}, {hall.x(), minZ - gap}};
        for (int[] t : tries) {
            if (fits(hall, t[0], t[1], minX, maxX, minZ, maxZ)) return Optional.of(new HubLift(t[0], t[1], floor, bottom));
        }
        return Optional.empty();
    }

    static boolean fits(HubHollow hall, int cx, int cz, int minX, int maxX, int minZ, int maxZ) {
        for (int bx = cx - REACH; bx <= cx + REACH; bx++) {
            for (int bz = cz - REACH; bz <= cz + REACH; bz++) {
                if (bx >= minX - CLEAR && bx <= maxX + CLEAR && bz >= minZ - CLEAR && bz <= maxZ + CLEAR) return false;
                if (!hall.open(bx, hall.floor(), bz) || !hall.open(bx, hall.floor() + HEAD, bz)) return false;
            }
        }
        return true;
    }

    /** Every fixed spot of the lift, in the order they are laid (the car before its contact, a cell before its button). */
    List<Fitting> fittings() {
        List<Fitting> out = new ArrayList<>();
        int f = floor;
        // The car, resting at the hall: deck, corner posts, roof (its middle under the pulley), contact east, controls north.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                out.add(new Fitting(Part.DECK, x + dx, f - 1, z + dz));
                out.add(new Fitting(Part.ROOF, x + dx, f + 2, z + dz));
                if (dx != 0 && dz != 0) {
                    out.add(new Fitting(Part.POST, x + dx, f, z + dz));
                    out.add(new Fitting(Part.POST, x + dx, f + 1, z + dz));
                }
            }
        }
        out.add(new Fitting(Part.CAR_CONTACT, x + 1, f, z));
        out.add(new Fitting(Part.CONTROLS, x, f, z - 1));
        // A floor at each landing: a contact in the east wall's column, a cell on a pedestal, a button on the contact.
        for (int y : new int[] {f, bottom}) {
            out.add(new Fitting(Part.WALL_CONTACT, x + 2, y, z));
            out.add(new Fitting(Part.PEDESTAL, x + 3, y, z));
            out.add(new Fitting(Part.CELL, x + 3, y + 1, z));
            out.add(new Fitting(Part.BUTTON, x + 2, y + 1, z));
        }
        out.add(new Fitting(Part.LANTERN, x - 3, bottom, z - 3));
        // The rail round the shaft at the hall, the gate on its south side.
        for (int d = -1; d <= 1; d++) {
            out.add(new Fitting(Part.RAIL, x + d, f, z - 2));
            out.add(new Fitting(Part.RAIL, x - 2, f, z + d));
            if (d != 0) {
                out.add(new Fitting(Part.RAIL, x + 2, f, z + d));
                out.add(new Fitting(Part.RAIL, x + d, f, z + 2));
            }
        }
        out.add(new Fitting(Part.GATE, x, f, z + 2));
        // The headframe: corner posts (the south-west one stops under the first large cogwheel), beams north and east,
        // and a spur out over the pulley.
        for (int[] c : new int[][] {{2, -2}, {2, 2}, {-2, -2}, {-2, 2}}) {
            int high = c[0] == -2 && c[1] == 2 ? f + 3 : f + 4;
            for (int y = f; y <= high; y++) out.add(new Fitting(Part.BEAM, x + c[0], y, z + c[1]));
        }
        for (int d = -1; d <= 1; d++) {
            out.add(new Fitting(Part.BEAM, x + d, f + 4, z - 2));
            out.add(new Fitting(Part.BEAM, x + 2, f + 4, z + d));
        }
        out.add(new Fitting(Part.BEAM, x, f + 4, z - 1));
        out.add(new Fitting(Part.BEAM, x, f + 4, z));
        out.add(new Fitting(Part.PULLEY, x, f + PULLEY_UP, z));
        // The drive, west and up: wheel, large cog on its shaft, small cog meshed, large on its shaft, small into the pulley.
        out.add(new Fitting(Part.WHEEL, x - 3, f + 5, z + 2));
        out.add(new Fitting(Part.LARGE_COG, x - 2, f + 5, z + 2));
        out.add(new Fitting(Part.SMALL_COG, x - 2, f + 4, z + 1));
        out.add(new Fitting(Part.LARGE_COG, x - 1, f + 4, z + 1));
        out.add(new Fitting(Part.SMALL_COG, x - 1, f + 3, z));
        // The spring: a source in a niche of rock, falling past the wheel's south side into a drain in the floor.
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = f - 1; y <= f + 8; y++) out.add(new Fitting(Part.SPRING_ROCK, x - 3 + dx, y, z + 4));
        }
        out.add(new Fitting(Part.SPRING_ROCK, x - 4, f + 7, z + 3));
        out.add(new Fitting(Part.SPRING_ROCK, x - 2, f + 7, z + 3));
        out.add(new Fitting(Part.SPRING_ROCK, x - 3, f + 8, z + 3));
        out.add(new Fitting(Part.SOURCE, x - 3, f + 7, z + 3));
        for (int y = f; y <= f + 6; y++) out.add(new Fitting(Part.FALL, x - 3, y, z + 3));
        out.add(new Fitting(Part.DRAIN, x - 3, f - 1, z + 3));
        return out;
    }

    /** The one fitting of a part (the first, for parts with several). */
    Optional<Fitting> find(Part part) {
        return fittings().stream().filter(t -> t.part() == part).findFirst();
    }
}
