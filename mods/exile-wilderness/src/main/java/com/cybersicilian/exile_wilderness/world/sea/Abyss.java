package com.cybersicilian.exile_wilderness.world.sea;

/**
 * Where the sea runs on under the overworld, and how deep (docs/fathom.md, "How the sea gets there"). Pure arithmetic,
 * so the unit tests hold it without the game.
 *
 * <p>The abyss opens only under deep sea (natural floor under {@code rim}, fully by {@code span} lower) and only in
 * basins, which a broad noise picks out of it, so the rest of the deep sea keeps a floor the overworld can hold. A
 * column's {@link #share} is how open it is: 0 for the overworld's own floor, 1 for the abyss. In the overworld an
 * open column's floor falls away to {@code open}, out of sight under its last blocks; in the Fathom it falls to the
 * abyssal {@code plain}, rolled by {@code relief}, with trenches cut up to {@code trench} deeper along a ridged noise,
 * and never under {@code bottom}.
 */
public record Abyss(double rim, double span, double open, double plain, double relief, double trench, double bottom) {
    /** The pack's abyss: plains near y -300 (360 deep), rolling by 130, trenches to about 1,090 deep. */
    public static final Abyss DEFAULT = new Abyss(16, 8, -62, -300, 130, 600, -1070);

    /** How much of a basin's edge the noise gives to the slope: the wall is this wide in noise. */
    private static final double EDGE = 0.3;
    /** The basin noise's waterline: over this a deep sea column starts to open. */
    private static final double WATERLINE = -0.1;
    /** How sharply the ridge noise narrows to a trench. */
    private static final double NARROW = 6;

    /** The three broad 2D noises the abyss is drawn with, each about -1 to 1. */
    public interface Field {
        double basin(int x, int z);

        double relief(int x, int z);

        double ridge(int x, int z);
    }

    private static double smooth(double t) {
        double c = Math.clamp(t, 0.0, 1.0);
        return c * c * (3 - 2 * c);
    }

    /** How far into the deep sea a natural floor at h lies: 0 on the shelf and slope, 1 in the deep sea proper. */
    public double deepSea(double h) {
        return span <= 0 ? (h < rim ? 1 : 0) : smooth((rim - h) / span);
    }

    /** How open a column is: 0 keeps the overworld's floor, 1 is the abyss. */
    public double share(double h, double basin) {
        double deep = deepSea(h);
        return deep <= 0 ? 0 : deep * smooth((basin - WATERLINE) / EDGE);
    }

    /** The overworld's floor: the sunk floor, falling away to {@code open} as the column opens. Never raised. */
    public double overworldFloor(double sunk, double share) {
        return share <= 0 || sunk <= open ? sunk : sunk + (open - sunk) * share;
    }

    /** The Fathom's floor: the sunk floor, falling to the abyss as the column opens. Never raised, never under the bottom. */
    public double floor(double sunk, double share, double reliefNoise, double ridgeNoise) {
        if (share <= 0) {
            return sunk;
        }
        double ridge = Math.pow(1 - Math.min(1, Math.abs(ridgeNoise)), NARROW);
        double deep = Math.max(bottom, plain + relief * Math.clamp(reliefNoise, -1.0, 1.0) - trench * ridge);
        return sunk + (Math.min(deep, sunk) - sunk) * share;
    }
}
