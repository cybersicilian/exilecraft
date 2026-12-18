package com.cybersicilian.exile_command.role.growth;

/**
 * The lie of a sky isle's top (#3589, docs/sky-cities.md § Terrain; Ian, 2026-12-18: "of course these islands should
 * have terrain variation too"): knolls up to {@code amp} over the isle's level, hollows up to {@code dip} under it,
 * a tarn in the hollows of a {@code wet} isle, and bare rock on the crown of a high knoll. The ground stays level
 * where something stands on it: under and two blocks round each building ({@code flats}, {minX, minZ, maxX, maxZ}
 * each, end to end), three blocks round each bridge end, ledge, dock gate and spire ({@code spots}, {x, z} each), and
 * at the rim, where bridges, ledges and the jetty meet it.
 *
 * <p>The shape is Wayworks' land where there is one (Ian, 2026-12-18: "wayworks, of course, would be of great
 * assistance"): {@code land} is its height field (crags, hills, and channels that become an isle's becks and tarns),
 * read against {@code base}, the level three columns in ten of this isle lie at or under; {@link #SPAN} blocks of
 * Wayworks height over it is a full knoll. With no land the isle's own noise stands in. Pure: the isle's piece, the
 * test and the preview read the same heights.
 */
public record SkyRelief(int[] flats, int[] spots, int amp, int dip, boolean wet, long seed,
                        java.util.function.IntBinaryOperator land, int base) {
    public SkyRelief(int[] flats, int[] spots, int amp, int dip, boolean wet, long seed) {
        this(flats, spots, amp, dip, wet, seed, null, 0);
    }

    /** How many blocks of Wayworks height over an isle's base make its tallest knoll. */
    static final int SPAN = 8;

    /** This relief shaped by a land model for this isle; itself when there is no land. */
    public SkyRelief on(java.util.function.IntBinaryOperator land, SkyIsle isle) {
        if (land == null) return this;
        int[] heights = new int[25];
        for (int i = 0; i < 25; i++) {
            heights[i] = land.applyAsInt(isle.cx() + (i % 5 - 2) * isle.reachX() / 3, isle.cz() + (i / 5 - 2) * isle.reachZ() / 3);
        }
        java.util.Arrays.sort(heights);
        return new SkyRelief(flats, spots, amp, dip, wet, seed, land, heights[7]);
    }

    /** Level ground: nothing rises or falls. */
    public static final SkyRelief LEVEL = new SkyRelief(new int[0], new int[0], 0, 0, false, 0);
    /** How far past a building's ground and round a spot the land stays level, and how far it takes to reach full relief. */
    static final int PAD = 2, SPOT = 3, EASE = 4;
    /** How many blocks in from the rim the land is level (so no tarn stands at the edge), before it eases into relief. */
    static final double RIM = 1.5;
    /** The least a knoll must stand for its crown to be bare rock. */
    static final int CRAG = 5;

    /** How far the top block of this column stands over the isle's level top (under it when negative); 0 off the isle. */
    public int rise(SkyIsle isle, int x, int z) {
        if (amp == 0 && dip == 0) return 0;
        double q = isle.out(x, z);
        if (q > 1) return 0;
        double mask = ease((1 - q) * Math.min(isle.a(), isle.b()) - RIM);
        for (int i = 0; i + 3 < flats.length && mask > 0; i += 4) {
            int dx = Math.max(0, Math.max(flats[i] - x, x - flats[i + 2])), dz = Math.max(0, Math.max(flats[i + 1] - z, z - flats[i + 3]));
            mask = Math.min(mask, ease(Math.hypot(dx, dz) - PAD));
        }
        for (int i = 0; i + 1 < spots.length && mask > 0; i += 2) {
            mask = Math.min(mask, ease(Math.hypot(x - spots[i], z - spots[i + 1]) - SPOT));
        }
        if (mask <= 0) return 0;
        double v;
        if (land != null) {
            v = (land.applyAsInt(x, z) - base) / (double) SPAN;
            if (v < 0) v *= 0.8 * SPAN / 3.0;   // three blocks under the base is a full hollow
        } else {
            double n = 0.65 * SkyIsle.noise(x, z, 10, seed ^ 0x7E44A1L) + 0.35 * SkyIsle.noise(x, z, 5, seed ^ 0x51DEL);
            v = (n - 0.4) / 0.5;
        }
        return (int) Math.round((v >= 0 ? Math.min(1, v) * amp : Math.max(-1, v / 0.8) * dip) * mask);
    }

    private static double ease(double d) {
        return Math.max(0, Math.min(1, d / EASE));
    }

    /** Whether this column's top is bare rock: the crown of a knoll {@link #CRAG} high or more. */
    public boolean crag(int rise) {
        return amp >= CRAG && rise >= amp - 1;
    }

    /** Whether water stands in this column: a hollow of a wet isle, filled to the isle's level. */
    public boolean tarn(int rise) {
        return wet && rise < 0;
    }
}
