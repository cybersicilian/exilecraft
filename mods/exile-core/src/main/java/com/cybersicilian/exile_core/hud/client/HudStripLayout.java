package com.cybersicilian.exile_core.hud.client;

import java.util.List;

/**
 * The worn strips' layout and bar arithmetic ({@link HudStrip}), free of Minecraft types so plain JUnit covers it
 * (#678). Columns count outward from the wing's edge (leftward on the left wing, rightward on the right); each group
 * of badges starts its own column, filled top down.
 */
final class HudStripLayout {
    static final int ICON = 8, ROW = ICON + 2, COLUMN = ICON + 2;

    private HudStripLayout() {}

    /** How many icons fit one column of a plate whose inside is {@code innerH} tall, at least one. */
    static int rows(int innerH, int pad) {
        return Math.max(1, (innerH - pad * 2 + 2) / ROW);
    }

    /** Columns a group of {@code size} badges takes. */
    static int columnsOf(int size, int rows) {
        return (size + rows - 1) / rows;
    }

    /** Columns all groups take, each starting its own. */
    static int columns(List<Integer> groupSizes, int rows) {
        int n = 0;
        for (int size : groupSizes) n += columnsOf(size, rows);
        return n;
    }

    /** The strip's whole width, bezel included; 0 with nothing to show. */
    static int width(int columns, int pad, int inset) {
        return columns == 0 ? 0 : columns * COLUMN - 2 + pad * 2 + inset * 2;
    }

    /** Left x of the icon in {@code column} (0 nearest the plate), inside a strip whose inside ends at {@code innerRight}. */
    static int iconX(int innerRight, int pad, int column) {
        return innerRight - pad - ICON - column * COLUMN;
    }

    /** Left x of the icon in {@code column} (0 nearest the wing), inside a right-wing strip whose inside starts at {@code innerLeft}. */
    static int iconXOutward(int innerLeft, int pad, int column) {
        return innerLeft + pad + column * COLUMN;
    }

    /** Top y of the icon in {@code row}, inside a strip whose inside starts at {@code innerTop}. */
    static int iconY(int innerTop, int pad, int row) {
        return innerTop + pad + row * ROW;
    }

    /** Whether a wear bar shows: only for a piece partly worn ({@code left} in [0, 1)). */
    static boolean showsBar(float left) {
        return left >= 0f && left < 1f;
    }

    /** Filled pixels of the wear bar under an icon. */
    static int barFill(float left) {
        return Math.round(ICON * left);
    }

    /** Pixels of the icon darkened for a cooldown in [0, 1] (more is clamped), rounded up. */
    static int cooldownHeight(float cooldown) {
        return cooldown <= 0f ? 0 : (int) Math.ceil(ICON * Math.min(1f, cooldown));
    }
}
