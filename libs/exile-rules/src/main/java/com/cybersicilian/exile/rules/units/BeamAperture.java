package com.cybersicilian.exile.rules.units;

/** A square lens centred on an outward horizontal face. Distances are in blocks.
 * Use the head or the last mirror, never the controller that paid for the pulse. */
public final class BeamAperture {
    private BeamAperture() {}

    /** The near surface is eleven texels from the block centre. The clear window
     * is six texels wide. Reject its rim, corners and any back-facing hit. */
    public static boolean accepts(double x, double y, double z, int faceX, int faceZ) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        if (!((faceX == 0 && (faceZ == 1 || faceZ == -1)) ||
                (faceZ == 0 && (faceX == 1 || faceX == -1)))) return false;
        double along = x * faceX + z * faceZ;
        double across = z * faceX - x * faceZ;
        return along >= 1 && 11 * Math.max(Math.abs(across), Math.abs(y)) < 3 * along;
    }

    /** Cap one incoming pulse by the remaining per-face allowance, policy and shared storage. */
    public static int credit(long pulse, long saved, long capacity, int remaining, int reserve) {
        if (saved < 0 || capacity <= saved || reserve < 0 || remaining <= 0 || pulse <= 0) return 0;
        long space = Math.max(0, capacity - saved - reserve);
        return (int) Math.min(remaining, Math.min(space, pulse));
    }
}
