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
 * shore band, by ball area, is the map's by map area. Sea is a column whose smooth terrain is open at sea level, as
 * LandSurface reads the land; both shares use that test, so its bias cancels. Tectonic makes sea where its continents
 * noise is near nought and vanilla where it is low, so the direction of the scale is found, not assumed.
 */
final class SeaShare {
    /** Where vanilla's preliminary surface counts the smooth terrain as solid. */
    private static final double SOLID = 0.390625;
    private static final int POINTS = 3000;
    /** The scale stays between half and twice the noise. */
    private static final double RANGE = 2;
    /** Close enough without scaling: half a point. */
    private static final double NEAR = 0.005;

    private SeaShare() {
    }

    /**
     * The scale on the continents' broadest noise that gives the ball of this radius the flat map's share of sea
     * within {@code inner} of the centre; null when the continents read no 2D noise.
     */
    static @Nullable Tuning keep(NoiseRouter router, double radius, double inner, int seaLevel) {
        ResourceKey<NormalNoise.NoiseParameters> broadest = broadest(router.continents());
        if (broadest == null) {
            return null;
        }
        DensityFunction initial = router.initialDensityWithoutJaggedness();
        double[][] ball = SphereField.evenOnBall(inner, radius, POINTS);
        double map = share(initial, SphereField.evenOnMap(inner, POINTS), seaLevel);
        DoubleUnaryOperator onBall = log -> share(initial.mapAll(new Mover(radius,
                new Tuning(broadest, Math.exp(log)))), ball, seaLevel);
        double plain = onBall.applyAsDouble(0);
        double scale = Math.abs(plain - map) <= NEAR ? 1
                : Math.exp(SphereField.root(log -> onBall.applyAsDouble(log) - map, -Math.log(RANGE), Math.log(RANGE), 10));
        double kept = scale == 1 ? plain : onBall.applyAsDouble(Math.log(scale));
        ExileWilderness.LOGGER.info("Generated on the sphere: the flat map is {}% sea within {} of the Foundry and the "
                + "ball {}% by area; {} scaled by {} for {}%.", pct(map), Math.round(inner), pct(plain),
                broadest.location(), String.format("%.3f", scale), pct(kept));
        return new Tuning(broadest, scale);
    }

    /** The share of these columns whose smooth terrain is open at sea level. */
    private static double share(DensityFunction initial, double[][] columns, int seaLevel) {
        long sea = Arrays.stream(columns).parallel().filter(c -> initial.compute(new DensityFunction.SinglePointContext(
                (int) Math.floor(c[0]), seaLevel, (int) Math.floor(c[1]))) <= SOLID).count();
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
