package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.globe.SphereFields.Mover;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseRouter;

/**
 * Turns the overworld's ball so each ring keeps the share of sea the flat map gave its seed (#1673). Read on the ball,
 * the Foundry's cap reads a part of every noise the map never did (y = R * xzScale), so the Wake gets a fresh draw of
 * terrain: on BC2027 and on 7345393490440590965 it came out 98% and 89% sea where the map had 46% and 47%, while the
 * Outlands, a small cap round the south pole, swung the other way. SeaShare holds only the total. Turning the ball
 * (Ball) chooses which part of the noise each ring reads without bending any field, so the globe stays uniform.
 *
 * <p>The candidates are {@link #CANDIDATES} pole directions spread evenly over the sphere, the unturned ball first; a
 * spin about the pole moves things within each ring but no ring's share, so it isn't searched. Each is scored by the
 * squared differences of its rings' shares of sea (ball area) from the flat map's (map area), inside the shore band,
 * on the smooth terrain SeaShare reads. The best wins; ties keep the earlier, so an unturned ball stays unturned.
 * Pure arithmetic on the seed's own noise: the same seed turns the same way on every start.
 */
final class BallOrientation {
    /** Pole directions tried: about 25 degrees apart, a little more than the Wake's cap (1,200 / 3,189 rad). */
    static final int CANDIDATES = 64;
    /** Columns sampled in each ring, for the flat map and for each candidate. */
    static final int PER_RING = 240;

    private BallOrientation() {
    }

    /** The ball turned so its rings' shares of sea best match the flat map's; unturned when nothing beats it. */
    static Ball choose(NoiseRouter router, Ball ball, int[] outers, double inner, int seaLevel) {
        long t0 = System.nanoTime();
        double[] bands = bands(outers, inner);
        if (bands.length < 2) {
            return ball;
        }
        DensityFunction initial = router.initialDensityWithoutJaggedness();
        double[] flat = new double[bands.length - 1];
        for (int k = 0; k < flat.length; k++) {
            flat[k] = SeaShare.share(initial, SphereField.evenOnMap(bands[k], bands[k + 1], PER_RING), seaLevel);
        }
        double[][] dirs = SphereField.evenDirections(CANDIDATES);
        Ball best = ball;
        double[] bestShares = null;
        double[] unturned = null;
        double bestScore = Double.MAX_VALUE;
        for (double[] d : dirs) {
            Ball b = ball.pointing(d[0], d[1], d[2]);
            double[] shares = shares(initial.mapAll(new Mover(b, null)), b, bands, seaLevel);
            double score = score(shares, flat);
            if (unturned == null) {
                unturned = shares;
            }
            if (score < bestScore) {
                bestScore = score;
                best = b;
                bestShares = shares;
            }
        }
        ExileWilderness.LOGGER.info("Generated on the sphere: the ball turned so the Foundry's pole reads ({}), the best "
                + "of {} by each ring's share of sea; rings flat {}%, ball {}% (unturned {}%), in {} ms.",
                String.format(Locale.ROOT, "%.3f, %.3f, %.3f", best.px(), best.py(), best.pz()), dirs.length,
                pct(flat), pct(bestShares), pct(unturned), (System.nanoTime() - t0) / 1_000_000);
        return best;
    }

    /** The rings' bounds out from the Foundry, cut at {@code inner} (the shore band's start): {0, outer1, ...}. */
    static double[] bands(int[] outers, double inner) {
        double[] out = new double[outers.length + 1];
        int n = 1;
        for (int outer : outers) {
            double edge = Math.min(outer, inner);
            if (edge > out[n - 1]) {
                out[n++] = edge;
            }
            if (edge >= inner) {
                break;
            }
        }
        return Arrays.copyOf(out, n);
    }

    /** Each ring's share of sea on this ball, by ball area. */
    private static double[] shares(DensityFunction initial, Ball ball, double[] bands, int seaLevel) {
        double[] out = new double[bands.length - 1];
        for (int k = 0; k < out.length; k++) {
            out[k] = SeaShare.share(initial, SphereField.evenOnBall(bands[k], bands[k + 1], ball.radius(), PER_RING),
                    seaLevel);
        }
        return out;
    }

    /** The sum of squared differences between two rings' shares. */
    static double score(double[] shares, double[] target) {
        double s = 0;
        for (int k = 0; k < shares.length; k++) {
            double d = shares[k] - target[k];
            s += d * d;
        }
        return s;
    }

    private static String pct(double[] shares) {
        return Arrays.stream(shares).mapToObj(v -> Long.toString(Math.round(v * 100))).collect(Collectors.joining(", "));
    }
}
