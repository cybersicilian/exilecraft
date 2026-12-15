package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile.rules.world.LatitudeClimate;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * The climate map read with latitude in its temperature (#3372): a copy of a {@link Climate.Sampler} whose temperature
 * is the rule's blend of the map's own noise and the column's latitude ({@link LatitudeClimate}). Humidity and the
 * ground's shape are the map's, untouched, so terrain doesn't move; only which biome a column's climate picks does.
 * {@link RingBiomeSource} hands this to the climate map in place of the level's sampler when the ring data has a
 * {@code latitude_climate} block.
 */
final class LatitudeSampler {
    private LatitudeSampler() {
    }

    static Climate.Sampler wrap(Climate.Sampler s, LatitudeClimate rule, double sphereRadius) {
        return new Climate.Sampler(new Temperature(s.temperature(), rule, sphereRadius), s.humidity(), s.continentalness(),
                s.erosion(), s.depth(), s.weirdness(), s.spawnTarget());
    }

    /** The map's temperature, blended toward the latitude's at the column's distance from the north pole (0, 0). */
    private record Temperature(DensityFunction noise, LatitudeClimate rule, double sphereRadius)
            implements DensityFunction.SimpleFunction {
        @Override
        public double compute(FunctionContext at) {
            return rule.temperature(noise.compute(at), Math.hypot(at.blockX(), at.blockZ()), sphereRadius);
        }

        @Override
        public double minValue() {
            return -1;
        }

        @Override
        public double maxValue() {
            return 1;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            // Never saved: the wrapper lives only in RingBiomeSource, which saves the bare climate map.
            return KeyDispatchDataCodec.of(MapCodec.unit(this));
        }
    }
}
