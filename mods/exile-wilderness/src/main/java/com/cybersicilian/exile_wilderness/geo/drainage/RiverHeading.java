package com.cybersicilian.exile_wilderness.geo.drainage;

/**
 * Which way a river runs at a column. The plan's grid is coarser than a river's bends, so the way the land drains
 * there (Channel.drift) says only which end is downstream; of the headings within about 70 degrees of it, the river
 * takes the one with the longest open water ahead, so it follows its own channel rather than running into a bank.
 * Pure: no Minecraft types.
 */
public final class RiverHeading {
    /** How far ahead it looks for open water, in blocks: within the neighbouring chunks from any column of a chunk. */
    public static final int REACH = 14;
    private static final double LEAST_COS = 0.34;

    /** True where a column holds water at the river's top. */
    @FunctionalInterface
    public interface Water {
        boolean at(int x, int z);
    }

    private RiverHeading() {
    }

    /** The heading (Channel.HEADINGS) a river runs at a column draining along {dx, dz}; -1 where it drains nowhere. */
    public static byte of(Water water, int x, int z, double dx, double dz) {
        double len = Math.hypot(dx, dz);
        if (len < 1e-6) {
            return -1;
        }
        byte best = Channel.heading(dx, dz);
        double bestScore = 0;
        for (int h = 0; h < Channel.HEADINGS; h++) {
            double a = h * 2 * Math.PI / Channel.HEADINGS;
            double hx = Math.cos(a);
            double hz = Math.sin(a);
            double cos = (hx * dx + hz * dz) / len;
            if (cos < LEAST_COS) {
                continue;
            }
            int run = 0;
            while (run < REACH && water.at((int) Math.floor(x + 0.5 + hx * (run + 1)),
                    (int) Math.floor(z + 0.5 + hz * (run + 1)))) {
                run++;
            }
            double score = run * (0.5 + cos);
            if (score > bestScore) {
                bestScore = score;
                best = (byte) h;
            }
        }
        return best;
    }
}
