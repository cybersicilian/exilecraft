package com.cybersicilian.exile.rules.surface;

/**
 * How a surface looks, by act (design bible, "No menus: surfaces in the world"): chalk and parchment for Acts 0 to 2,
 * mechanical dials and split-flaps for Acts 3 to 5, lit amber screens for Acts 6 to 9. A Reach adds its own style by
 * constructing one; the framework only reads these fields, so a style is data, not a branch.
 */
public record Style(String id, int ground, int ink, int accent, int dim, boolean lit, Dial dial) {
    /** Gauge drawing: a chalk bar, a mechanical needle, or a lit segmented readout. */
    public enum Dial { BAR, NEEDLE, SEGMENTS }

    public static final Style CHALK = new Style("chalk", 0xFF2B2A26, 0xFFEDE6D3, 0xFFD9C27A, 0xFF8A846F, false, Dial.BAR);
    public static final Style PARCHMENT = new Style("parchment", 0xFFD8C79A, 0xFF3A2C16, 0xFF8B2E1F, 0xFF9C8B63, false, Dial.BAR);
    public static final Style MECHANICAL = new Style("mechanical", 0xFF3B3F42, 0xFFE8E4DA, 0xFFC8872B, 0xFF7C8387, false, Dial.NEEDLE);
    public static final Style AMBER = new Style("amber", 0xFF120C04, 0xFFFFB347, 0xFFFFD98A, 0xFF7A4E12, true, Dial.SEGMENTS);

    /** The house style for an act number, 0 to 9; out-of-range acts clamp. */
    public static Style forAct(int act) {
        int a = Math.max(0, Math.min(9, act));
        if (a <= 1) return CHALK;
        if (a == 2) return PARCHMENT;
        return a <= 5 ? MECHANICAL : AMBER;
    }
}
