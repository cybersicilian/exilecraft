package com.cybersicilian.exile_wilderness.world.sea;

/**
 * The Fathom's depth zones (docs/fathom.md, "What is down there"), read from a column's sea floor: open midnight water
 * over everything, the abyssal plain along the floor of a basin, and the hadal trench where the floor is cut far below
 * the plain. Pure, so it is tested without the game.
 */
public final class Zones {
    /** How open a column must be to the Fathom before it counts as abyss: under this it is basin wall or rock. */
    public static final double OPEN = 0.5;
    /** How far above the floor the floor's own zone reaches; over that the water is the midnight water. */
    public static final int FLOOR_REACH = 64;
    /** A floor under this is a trench: below the plain's deepest roll ({@link Abyss#plain} less its relief). */
    public static final int HADAL = -470;

    /** A zone of the Fathom, with the id of the biome that carries it. */
    public enum Zone {
        MIDNIGHT("fathom"), PLAIN("abyssal_plain"), TRENCH("hadal_trench");

        public final String biome;

        Zone(String biome) {
            this.biome = biome;
        }
    }

    private Zones() {
    }

    /** The zone at height y of a column: its {@code share} of the abyss and its sea floor (NaN: not known yet). */
    public static Zone at(double share, double floor, int y) {
        if (Double.isNaN(floor) || share < OPEN || y > floor + FLOOR_REACH) {
            return Zone.MIDNIGHT;
        }
        return floor < HADAL ? Zone.TRENCH : Zone.PLAIN;
    }
}
