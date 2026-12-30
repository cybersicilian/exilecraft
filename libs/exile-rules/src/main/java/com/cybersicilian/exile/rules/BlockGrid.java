package com.cybersicilian.exile.rules;

/** What the room flood fill needs to know about the world, so it runs on a real level or on a test grid. */
public interface BlockGrid {
    /** Kinds of position the room scanner cares about. */
    enum Kind { OPEN, WALL, DOOR, WINDOW, LIGHT }

    Kind kind(int x, int y, int z);

    /** The furniture at this position, or null. Furniture also counts as OPEN space for the fill. */
    default FurnitureSpec furniture(int x, int y, int z) { return null; }

    /** Additional pieces fixed to already occupied cells, such as a decoration on a chair. */
    default Iterable<RoomScan.Placed> adornments() { return java.util.List.of(); }

    /** Whether a wall here is bare ground nobody worked: dirt, sand, raw rock. Rooms dug out of it look rough. */
    default boolean unworked(int x, int y, int z) { return false; }

    /** How a block carries someone up or down: stairs by the way they rise, something to climb, or a floor half a block up. */
    enum Step {
        NONE(0, 0), EAST(1, 0), WEST(-1, 0), SOUTH(0, 1), NORTH(0, -1), CLIMB(0, 0), HALF(0, 0);

        public final int dx, dz;

        Step(int dx, int dz) { this.dx = dx; this.dz = dz; }

        public boolean stairs() { return dx != 0 || dz != 0; }
    }

    default Step step(int x, int y, int z) { return Step.NONE; }
}
