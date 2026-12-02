package com.cybersicilian.exile.rules;

/** What the room flood fill needs to know about the world, so it runs on a real level or on a test grid. */
public interface BlockGrid {
    /** Kinds of position the room scanner cares about. */
    enum Kind { OPEN, WALL, DOOR, WINDOW, LIGHT }

    Kind kind(int x, int y, int z);

    /** The furniture at this position, or null. Furniture also counts as OPEN space for the fill. */
    default FurnitureSpec furniture(int x, int y, int z) { return null; }

    /** Whether a wall here is bare ground nobody worked: dirt, sand, raw rock. Rooms dug out of it look rough. */
    default boolean unworked(int x, int y, int z) { return false; }
}
