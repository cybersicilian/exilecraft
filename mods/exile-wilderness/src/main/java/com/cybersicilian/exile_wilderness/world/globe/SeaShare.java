package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.globe.SphereFields.Mover;
import com.cybersicilian.exile_wilderness.world.globe.SphereFields.Tuning;
import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunction.NoiseHolder;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps the share of sea the flat map gave a seed once its fields are read on the ball (#1614: "keep the sea share",
 * by ball area). The whole ball spans less than one wave of the continents' broadest octave, so its share of sea
 * swings from seed to seed far more than the map's did (the spike on seven seeds: 44% to 70% where the map had 57%;
 * 9 points less on the 2026-12-01 export seed). The globe tool holds its share the same way (CONTINENTS.sea in
 * tools/globe/js/terrain.js). So the continents' broadest noise is scaled until the ball's share of sea inside the
 * shore band, by ball area, is the map's by map area. Sea is a column with no ground at the water's top (sea level
 * less one) nor {@link #ABOVE} blocks over it (so a cave under high ground is not sea): the final terrain, as the world
 * map's export reads the surface. (The smooth terrain's preliminary-surface test read about 20 points wetter, counting
 * low coasts as sea, 2026-12-01: fine for matching map and ball, wrong for a target.) Tectonic makes sea where its
 * continents noise is near nought and vanilla where it is low, so the direction of the scale is found, not assumed.
 *
 * <p>With {@code boundary_sea.sea_share} (Ian, 2026-12-01: "make the world more land") the ball holds that share
 * instead, the same on every seed: the Boundary Seas' eased continentalness (SeaContinents) is lifted until it does.
 * A lift is what Tectonic's {@code ocean_offset} does (raw continents = offset + a spline of the noise), so the coasts
 * stay the noise's own; more lift is more land on vanilla's continents and Tectonic's alike, so it is found by halving.
 */
final class SeaShare {
    /**
     * The test heights over the water's top: ground at any of them is land even with a cave at the water's top. Two
     * heights (the top and 12 over it) read caves under high ground as sea, 3.8% of the ball on the 2026-12-02 export,
     * so the share came out about 5 points too dry (70% land for a 65% target, #1673); the higher probes see that ground.
     */
    private static final int[] ABOVE = {0, 12, 24, 44, 76};
    private static final int POINTS = 3000;
    /** The scale stays between half and twice the noise. */
    private static final double RANGE = 2;
    /** Close enough without scaling: half a point. */
    private static final double NEAR = 0.005;
    /** The lift stays within a whole unit of continentalness either way (Tectonic clamps raw continents to -1..2). */
    private static final double LIFT = 1;
    /** A target missed by more than this is worth a warning: the lift isn't reaching the terrain, or can't. */
    private static final double MISSED = 0.02;

    private SeaShare() {
    }

    /**
     * The tuning that gives the ball of this radius {@code target} of sea within {@code inner} of the centre (a lift,
     * when target is above 0), or else the flat map's share (a scale on the continents' broadest noise; null when the
     * continents read no 2D noise).
     */
    static @Nullable Tuning keep(NoiseRouter router, double radius, double inner, int seaLevel, double target) {
        DensityFunction terrain = router.finalDensity();
        double[][] ball = SphereField.evenOnBall(inner, radius, POINTS);
        double map = share(terrain, SphereField.evenOnMap(inner, POINTS), seaLevel);
        if (target > 0) {
            return lift(terrain, ball, radius, inner, seaLevel, map, target);
        }
        ResourceKey<NormalNoise.NoiseParameters> broadest = broadest(router.continents());
        if (broadest == null) {
            return null;
        }
        DoubleUnaryOperator onBall = log -> share(terrain.mapAll(new Mover(radius,
                Tuning.scaled(broadest, Math.exp(log)))), ball, seaLevel);
        double plain = onBall.applyAsDouble(0);
        double scale = Math.abs(plain - map) <= NEAR ? 1
                : Math.exp(SphereField.root(log -> onBall.applyAsDouble(log) - map, -Math.log(RANGE), Math.log(RANGE), 10));
        double kept = scale == 1 ? plain : onBall.applyAsDouble(Math.log(scale));
        ExileWilderness.LOGGER.info("Generated on the sphere: the flat map is {}% sea within {} of the Foundry and the "
                + "ball {}% by area; {} scaled by {} for {}%.", pct(map), Math.round(inner), pct(plain),
                broadest.location(), String.format("%.3f", scale), pct(kept));
        return Tuning.scaled(broadest, scale);
    }

    /** The lift on the eased continents that makes {@code target} of the ball's columns sea. */
    private static Tuning lift(DensityFunction terrain, double[][] ball, double radius, double inner, int seaLevel,
                               double map, double target) {
        DoubleUnaryOperator onBall = by -> share(terrain.mapAll(new Mover(radius, Tuning.lifted(by))), ball, seaLevel);
        double plain = onBall.applyAsDouble(0);
        double lift = Math.abs(plain - target) <= NEAR ? 0
                : SphereField.root(by -> onBall.applyAsDouble(by) - target, -LIFT, LIFT, 12);
        double kept = lift == 0 ? plain : onBall.applyAsDouble(lift);
        ExileWilderness.LOGGER.info("Generated on the sphere: the flat map is {}% sea within {} of the Foundry and the "
                + "ball {}% by area; the continents lifted by {} for {}% (sea_share {}%).", pct(map), Math.round(inner),
                pct(plain), String.format("%.3f", lift), pct(kept), pct(target));
        if (Math.abs(kept - target) > MISSED) {
            ExileWilderness.LOGGER.warn("Generated on the sphere: sea_share {}% was not reached (the ball is {}% sea with "
                    + "the continents lifted by {}): does every read of the continents go through SeaContinents?",
                    pct(target), pct(kept), String.format("%.3f", lift));
        }
        return Tuning.lifted(lift);
    }

    /** The share of these columns that are sea: no ground at the water's top, nor at any {@link #ABOVE} height over it. */
    private static double share(DensityFunction terrain, double[][] columns, int seaLevel) {
        long sea = Arrays.stream(columns).parallel().filter(c -> {
            int x = (int) Math.floor(c[0]);
            int z = (int) Math.floor(c[1]);
            for (int above : ABOVE) {
                if (terrain.compute(new DensityFunction.SinglePointContext(x, seaLevel - 1 + above, z)) > 0) {
                    return false;
                }
            }
            return true;
        }).count();
        return (double) sea / columns.length;
    }

    /** The continents' broadest 2D noise: the one whose waves are longest (its scale times two to its first octave). */
    @SuppressWarnings("deprecation") // Noise.xzScale
    private static @Nullable ResourceKey<NormalNoise.NoiseParameters> broadest(DensityFunction continents) {
        Broadest best = new Broadest();
        continents.mapAll(f -> {
            if (f instanceof DensityFunctions.ShiftedNoise s && s.yScale() == 0) {
                best.consider(s.noise(), s.xzScale());
            } else if (f instanceof DensityFunctions.Noise n && n.yScale() == 0) {
                best.consider(n.noise(), n.xzScale());
            }
            return f;
        });
        return best.key;
    }

    private static String pct(double share) {
        return String.format("%.1f", share * 100);
    }

    private static final class Broadest {
        private @Nullable ResourceKey<NormalNoise.NoiseParameters> key;
        private double frequency = Double.MAX_VALUE;

        void consider(NoiseHolder noise, double xzScale) {
            if (!noise.noiseData().isBound() || noise.noiseData().unwrapKey().isEmpty()) {
                return;
            }
            double f = Math.abs(xzScale) * Math.pow(2, noise.noiseData().value().firstOctave());
            if (f > 0 && f < frequency) {
                frequency = f;
                key = noise.noiseData().unwrapKey().get();
            }
        }
    }
}
