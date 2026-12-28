package rearth.oritech.api.laser;

/** Integer energy accounting at a converter. Percentages are bounded by the machine config. */
public final class BeamEnergy {
    private BeamEnergy() {}

    /** Round useful output down. Splitting the input keeps a long-sized store safe. */
    public static long output(long input, int percent) {
        if (input <= 0) return 0;
        return input / 100 * percent + input % 100 * percent / 100;
    }

    /** Round the price up. A disabled receiver never requests positive output. */
    public static long inputFor(long output, int percent) {
        if (output <= 0) return 0;
        long whole = output / percent;
        long tail = Math.ceilDiv(output % percent * 100, percent);
        return whole > (Long.MAX_VALUE - tail) / 100 ? Long.MAX_VALUE : whole * 100 + tail;
    }
}
