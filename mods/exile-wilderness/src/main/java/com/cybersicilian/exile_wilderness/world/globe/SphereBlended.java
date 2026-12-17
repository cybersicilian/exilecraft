package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;

/**
 * Vanilla's {@code old_blended_noise} (the base 3D terrain noise) read on a layer's ball: the same octaves, limits and
 * blend as BlendedNoise.compute, each read on the block's shell. Vanilla's vertical smear is left out: it quantizes
 * the noise lattice's own y axis, which is the ball's radius only at the Foundry. Registered as
 * {@code exile_wilderness:sphere_blended_noise}.
 *
 * @param noise the seeded BlendedNoise of the wired router
 */
public record SphereBlended(BlendedNoise noise, double radius) implements DensityFunction.SimpleFunction, Bounded {
    public static final MapCodec<SphereBlended> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            BlendedNoise.CODEC.codec().codec().fieldOf("noise").forGetter(SphereBlended::noise),
            Codec.DOUBLE.fieldOf("sphere_radius").forGetter(SphereBlended::radius)
    ).apply(i, SphereBlended::new));
    public static final KeyDispatchDataCodec<SphereBlended> CODEC = KeyDispatchDataCodec.of(DATA);

    @Override
    public double compute(FunctionContext ctx) {
        double[] p = SphereField.point(ctx.blockX(), ctx.blockZ(), radius);
        double y = ctx.blockY();
        double[] m = SphereField.lift(p, radius, noise.xzMultiplier / noise.xzFactor, y * noise.yMultiplier / noise.yFactor);
        double main = 0;
        double o = 1;
        for (int i = 0; i < 8; i++) {
            ImprovedNoise octave = noise.mainNoise.getOctaveNoise(i);
            if (octave != null) {
                main += octave.noise(PerlinNoise.wrap(m[0] * o), PerlinNoise.wrap(m[1] * o), PerlinNoise.wrap(m[2] * o)) / o;
            }
            o /= 2;
        }
        double t = (main / 10 + 1) / 2;
        double[] l = SphereField.lift(p, radius, noise.xzMultiplier, y * noise.yMultiplier);
        double low = 0;
        double high = 0;
        o = 1;
        for (int j = 0; j < 16; j++) {
            double a = PerlinNoise.wrap(l[0] * o);
            double b = PerlinNoise.wrap(l[1] * o);
            double c = PerlinNoise.wrap(l[2] * o);
            ImprovedNoise min = t < 1 ? noise.minLimitNoise.getOctaveNoise(j) : null;
            ImprovedNoise max = t > 0 ? noise.maxLimitNoise.getOctaveNoise(j) : null;
            low += min != null ? min.noise(a, b, c) / o : 0;
            high += max != null ? max.noise(a, b, c) / o : 0;
            o /= 2;
        }
        return Mth.clampedLerp(low / 512, high / 512, t) / 128;
    }

    @Override
    public double minValue() {
        return noise.minValue();
    }

    @Override
    public double maxValue() {
        return noise.maxValue();
    }

    /** A constant stands in for the noise, whose own limits are no use here ({@link #MOST}). */
    @Override
    public List<DensityFunction> reads() {
        return List.of(DensityFunctions.zero());
    }

    @Override
    public boolean heightFree() {
        return false;
    }

    /**
     * An octave of gradient noise never passes 1.0363 (every corner's best gradient at once, in the middle of a cell).
     * Sixteen of them, each half the last, over 512 and then 128, come to just under that. Vanilla's own limits
     * allow for its smear and are some eighty times wider.
     */
    private static final double MOST = 1.04;

    @Override
    public double lower(double read, int y0, int y1) {
        return -MOST;
    }

    @Override
    public double upper(double read, int y0, int y1) {
        return MOST;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
