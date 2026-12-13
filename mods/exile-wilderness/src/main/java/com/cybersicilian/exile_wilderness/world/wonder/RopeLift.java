package com.cybersicilian.exile_wilderness.world.wonder;

import java.util.ArrayList;
import java.util.List;

/**
 * A rope lift on Create's elevator (the lifts of Olsyippius, #2265, and Thanok's chain lift, #2267): the arrangement
 * of Exile Command's hub lift ({@code HubLift}, #2757), which Exile Wilderness cannot compile against, so its numbers
 * are kept here and must move with it. A shaft 3 by 3 from the head's floor straight down to a landing; the car rests
 * at the head, hung from an elevator pulley; a redstone contact at each landing makes the two floors, a button on a
 * charged cell at each calls the car; the pulley's drive stands to the west of the head: a water wheel turned by a
 * spring that falls past it into a drain, geared up twice by cogwheels. Seen from above, x is east and z south of the
 * shaft's middle; you board from the south at both ends.
 *
 * <p>{@code floor} is where you stand at the head, {@code bottom} where you stand at the landing. Free of Minecraft,
 * so a test can read it; {@link RopeLiftBlocks} lays it a chunk at a time.
 */
public record RopeLift(int x, int z, int floor, int bottom) {
    /** Blocks from the shaft's middle to the edge of all it stands on (rail, drive, spring, landing walls). */
    public static final int REACH = 4;
    /** How high the headframe and spring stand over the head's floor (the spring's cap is the highest block). */
    public static final int HEAD = 9;
    /** How far south of the shaft's middle you board, outside the gate. */
    public static final int BOARD = 3;
    /** How high over the head's floor the pulley hangs, over the car's roof. */
    public static final int PULLEY_UP = 3;
    /** How high the landing's pocket is open over its floor. */
    public static final int POCKET_HIGH = 4;

    /** What stands at one of the lift's fixed spots. */
    public enum Part {
        DECK, POST, ROOF, CAR_CONTACT, CONTROLS, WALL_CONTACT, BUTTON, CELL, PEDESTAL, RAIL, GATE, PULLEY, BEAM,
        WHEEL, LARGE_COG, SMALL_COG, SPRING_ROCK, SOURCE, FALL, DRAIN, LANTERN
    }

    public record Fitting(Part part, int x, int y, int z) {
    }

    /** How far the car travels. */
    public int drop() {
        return floor - bottom;
    }

    public boolean shaft(int bx, int bz) {
        return Math.abs(bx - x) <= 1 && Math.abs(bz - z) <= 1;
    }

    /** The ring of stone round the shaft. */
    public boolean lining(int bx, int bz) {
        return Math.max(Math.abs(bx - x), Math.abs(bz - z)) == 2;
    }

    /** The open pocket at the landing (its floor is {@code bottom - 1}). */
    public boolean pocket(int bx, int by, int bz) {
        return Math.abs(bx - x) <= 3 && Math.abs(bz - z) <= 3 && by >= bottom && by < bottom + POCKET_HIGH;
    }

    /** The open room the head stands in (its floor is {@code floor - 1}). */
    public boolean headRoom(int bx, int by, int bz) {
        return Math.abs(bx - x) <= REACH && Math.abs(bz - z) <= REACH && by >= floor && by <= floor + HEAD;
    }

    /** Every fixed spot of the lift, in the order they are laid (the car before its contact, a cell before its button). */
    public List<Fitting> fittings() {
        List<Fitting> out = new ArrayList<>();
        int f = floor;
        // The car, resting at the head: deck, corner posts, roof (its middle under the pulley), contact east, controls north.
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
        // A floor at each end: a contact in the east wall's column, a cell on a pedestal, a button on the contact.
        for (int y : new int[] {f, bottom}) {
            out.add(new Fitting(Part.WALL_CONTACT, x + 2, y, z));
            out.add(new Fitting(Part.PEDESTAL, x + 3, y, z));
            out.add(new Fitting(Part.CELL, x + 3, y + 1, z));
            out.add(new Fitting(Part.BUTTON, x + 2, y + 1, z));
        }
        out.add(new Fitting(Part.LANTERN, x - 3, bottom, z - 3));
        // The rail round the shaft at the head, the gate on its south side.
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
            for (int y = f; y <= high; y++) {
                out.add(new Fitting(Part.BEAM, x + c[0], y, z + c[1]));
            }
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
        // The spring: a source in a niche of stone, falling past the wheel's south side into a drain in the floor.
        for (int dx = -1; dx <= 1; dx++) {
            for (int y = f - 1; y <= f + 8; y++) {
                out.add(new Fitting(Part.SPRING_ROCK, x - 3 + dx, y, z + 4));
            }
        }
        out.add(new Fitting(Part.SPRING_ROCK, x - 4, f + 7, z + 3));
        out.add(new Fitting(Part.SPRING_ROCK, x - 2, f + 7, z + 3));
        out.add(new Fitting(Part.SPRING_ROCK, x - 3, f + 8, z + 3));
        out.add(new Fitting(Part.SOURCE, x - 3, f + 7, z + 3));
        for (int y = f; y <= f + 6; y++) {
            out.add(new Fitting(Part.FALL, x - 3, y, z + 3));
        }
        out.add(new Fitting(Part.DRAIN, x - 3, f - 1, z + 3));
        return out;
    }
}
