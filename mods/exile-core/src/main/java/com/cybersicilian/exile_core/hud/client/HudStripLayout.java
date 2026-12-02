package com.cybersicilian.exile_core.hud.client;

/** The worn badges' places and bar arithmetic ({@link HudStrip}), free of Minecraft types so plain JUnit covers it (#678). */
final class HudStripLayout {
    static final int ICON = 10, STEP = ICON + 2, PER_COLUMN = 2;
    /** Worn gear shows once it has this little left. */
    static final float FAILING = 0.25f;

    private HudStripLayout() {}

    /** Whether a badge has anything to say: nearly spent, spent, or cooling down ({@code left} below 0 doesn't wear). */
    static boolean needed(float left, float cooldown) { return left >= 0f && left < FAILING || cooldown > 0f; }

    /** Left x of badge {@code i}, columns outward from {@code x}. */
    static int x(int x, int i) { return x + i / PER_COLUMN * STEP; }

    /** Top y of badge {@code i}, the first of a column standing on {@code bottom}. */
    static int y(int bottom, int i) { return bottom - ICON - i % PER_COLUMN * STEP; }

    /** Whether a wear bar shows: only for a piece partly worn ({@code left} in [0, 1)). */
    static boolean showsBar(float left) { return left >= 0f && left < 1f; }

    /** Filled pixels of the wear bar under an icon. */
    static int barFill(float left) { return Math.round(ICON * left); }

    /** Pixels of the icon darkened for a cooldown in [0, 1] (more is clamped), rounded up. */
    static int cooldownHeight(float cooldown) {
        return cooldown <= 0f ? 0 : (int) Math.ceil(ICON * Math.min(1f, cooldown));
    }
}
