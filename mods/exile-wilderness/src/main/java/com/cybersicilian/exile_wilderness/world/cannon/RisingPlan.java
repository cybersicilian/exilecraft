package com.cybersicilian.exile_wilderness.world.cannon;

import java.util.List;

/**
 * The Stellar Cannon below the overworld (#1576, docs/stellar-cannon.md § The Cannon down the polar axis): one bore
 * down the south-polar axis, a section in each lower layer, {@link #INSET} blocks inside that layer's rim due south.
 * Read from the bottom up: the breech in the Core, then the barrel through the Nether and the Undergarden, then the
 * muzzle in the overworld ({@link CannonPlan}). Each section's top leads up to the foot of the next. The hive is
 * passed by: it stays an Act 7 place reached by the Outlands' burrows. Plain numbers, no game types, so it is tested
 * without a game; {@code world/globe/RisingCrossing} builds and crosses by it.
 */
public final class RisingPlan {
    /** How far inside a layer's rim its mouth stands. */
    public static final int INSET = 16;
    /** The bore's inner radius in a lower layer, and its wall's thickness. */
    public static final int BORE = 4, WALL = 2;
    /** Blocks between the copper bands round the bore, and between its lanterns. */
    public static final int BAND_EVERY = 12, LANTERN_EVERY = 8;
    /** How far under the bore's top the landing for someone coming down stands. */
    public static final int LANDING_UNDER = 5;

    /** A lower section: its dimension's id and its layer's scale against the overworld. */
    public record Section(String dimension, double scale, String name) {
    }

    /** The lower sections, bottom up. */
    public static final List<Section> SECTIONS = List.of(
            new Section("exile_wilderness:core", 1.0 / 16, "breech"),
            new Section("minecraft:the_nether", 1.0 / 8, "barrel"),
            new Section("undergarden:undergarden", 1.0 / 4, "barrel"));

    private RisingPlan() {
    }

    /** The z of a section's axis (its x is 0): {@link #INSET} inside its layer's rim, with the overworld's pole {@code pole} out. */
    public static int mouthZ(double pole, Section s) {
        return (int) Math.floor(pole * s.scale()) - INSET;
    }

    /** The index in {@link #SECTIONS} of a dimension's section, or -1. */
    public static int indexOf(String dimension) {
        for (int i = 0; i < SECTIONS.size(); i++) if (SECTIONS.get(i).dimension().equals(dimension)) return i;
        return -1;
    }

    /** Whether a column {@code dx, dz} off the axis is inside the bore. */
    public static boolean inBore(int dx, int dz) {
        return dx * dx + dz * dz <= (BORE + 0.5) * (BORE + 0.5);
    }

    /** Whether it is in the bore's wall. */
    public static boolean inWall(int dx, int dz) {
        return !inBore(dx, dz) && dx * dx + dz * dz <= (BORE + WALL + 0.5) * (BORE + WALL + 0.5);
    }

    /** The hatch at the overworld's dais goes down only once someone has come up through it. */
    public static boolean hatchOpensFromAbove(boolean openedFromBelow) {
        return openedFromBelow;
    }
}
