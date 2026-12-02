package com.cybersicilian.exile_wilderness.world.globe;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.levelgen.synth.NormalNoise.NoiseParameters;

/**
 * The surface's noises on the ball (#1614), as the router's are: SurfaceSystem's (surface depth, clay bands, badlands
 * and iceberg pillars) and every surface rule's {@code noise_threshold}, read at the sphere point of the column they
 * shape. A RandomState hands its noises out by key, so its noises are wrapped as they are made and its SurfaceSystem
 * is built again over them. The router's noises are unaffected: they were taken before, and read on the ball by the
 * sphere density functions.
 */
final class SphereSurface {
    /** How far SurfaceSystem scales a column before it reads these (vanilla 1.21.1); every other read is block-scale. */
    private static final Map<ResourceKey<NoiseParameters>, Double> SCALES = Map.of(
            Noises.BADLANDS_PILLAR, 0.2, Noises.BADLANDS_PILLAR_ROOF, 0.75,
            Noises.ICEBERG_PILLAR, 1.28, Noises.ICEBERG_PILLAR_ROOF, 1.17);

    private SphereSurface() {
    }

    /** Gives this RandomState's surface the ball of this radius; once only. */
    static void put(RandomState state, double radius, NoiseGeneratorSettings settings) {
        if (state.noiseIntances instanceof OnBall) {
            return;
        }
        OnBall noises = new OnBall(radius);
        state.noiseIntances.forEach((key, noise) -> noises.put(key, noises.wrap(key, noise)));
        state.noiseIntances = noises;
        state.surfaceSystem = new SurfaceSystem(state, settings.defaultBlock(), settings.seaLevel(), state.random);
    }

    /** A RandomState's noises by key, each read on the ball. */
    @SuppressWarnings("serial")
    private static final class OnBall extends ConcurrentHashMap<ResourceKey<NoiseParameters>, NormalNoise> {
        private final double radius;

        OnBall(double radius) {
            this.radius = radius;
        }

        NormalNoise wrap(ResourceKey<NoiseParameters> key, NormalNoise flat) {
            return flat instanceof Read ? flat : new Read(flat, SCALES.getOrDefault(key, 1.0), radius);
        }

        @Override
        public NormalNoise computeIfAbsent(ResourceKey<NoiseParameters> key,
                                           Function<? super ResourceKey<NoiseParameters>, ? extends NormalNoise> make) {
            return super.computeIfAbsent(key, k -> wrap(k, make.apply(k)));
        }
    }

    /** A noise read at the ball point of the column its caller names ({@link SphereField#read}). */
    private static final class Read extends NormalNoise {
        private final NormalNoise flat;
        private final double scale;
        private final double radius;

        Read(NormalNoise flat, double scale, double radius) {
            super(new XoroshiroRandomSource(0L), flat.parameters(), true); // octaves unused: every read goes to flat
            this.flat = flat;
            this.scale = scale;
            this.radius = radius;
        }

        @Override
        public double getValue(double x, double y, double z) {
            double[] q = SphereField.read(x, y, z, scale, radius);
            return flat.getValue(q[0], q[1], q[2]);
        }

        @Override
        public double maxValue() {
            return flat.maxValue();
        }
    }
}
