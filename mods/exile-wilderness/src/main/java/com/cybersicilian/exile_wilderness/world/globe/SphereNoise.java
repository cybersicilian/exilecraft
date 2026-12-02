package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * A 2D field read on the ball (docs/globe.md § Generated on the sphere, #1614): the noise is sampled at the sphere
 * point a column stands for, {@link GlobeMap#toSphere}, not at (x, 0, z). Vanilla's noise is 3D, so this is the same
 * noise read on a sphere's surface: a hill is round on the ball and runs long along the rim on the map.
 *
 * <p>A column's value depends on its (x, z) alone, as the flat field's did, so every cache above it (flat_cache,
 * cache_2d) still keys on the real column and still hits. The shifts are evaluated at the real column too; on a
 * sphere-wired router they are {@link SphereShift}s, so the whole warp lives on the ball.
 *
 * @param shiftFirst Tectonic's "smoother scaling": the shift is added before scaling, not after
 */
public record SphereNoise(NoiseHolder noise, DensityFunction shiftX, DensityFunction shiftZ, double xzScale,
                          double multiplier, double offset, boolean shiftFirst, double radius) implements DensityFunction {
    public static final MapCodec<SphereNoise> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(SphereNoise::noise),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shift_x", SphereShift.ZERO).forGetter(SphereNoise::shiftX),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shift_z", SphereShift.ZERO).forGetter(SphereNoise::shiftZ),
            Codec.DOUBLE.fieldOf("xz_scale").forGetter(SphereNoise::xzScale),
            Codec.DOUBLE.optionalFieldOf("multiplier", 1.0).forGetter(SphereNoise::multiplier),
            Codec.DOUBLE.optionalFieldOf("offset", 0.0).forGetter(SphereNoise::offset),
            Codec.BOOL.optionalFieldOf("shift_first", false).forGetter(SphereNoise::shiftFirst),
            Codec.DOUBLE.fieldOf("radius").forGetter(SphereNoise::radius)
    ).apply(i, SphereNoise::new));
    public static final KeyDispatchDataCodec<SphereNoise> CODEC = KeyDispatchDataCodec.of(DATA);

    @Override
    public double compute(FunctionContext ctx) {
        // GlobeMap.toSphere, unrolled from its own parts so the hot path allocates nothing.
        double x = ctx.blockX();
        double z = ctx.blockZ();
        double r = Math.sqrt(x * x + z * z);
        double t = GlobeMap.areaScale(r, radius);
        double sx = x * t;
        double sy = GlobeMap.sphereY(r, radius);
        double sz = z * t;
        double dx = shiftX.compute(ctx);
        double dz = shiftZ.compute(ctx);
        double v = shiftFirst
                ? noise.getValue((sx + dx) * xzScale, sy * xzScale, (sz + dz) * xzScale)
                : noise.getValue(sx * xzScale + dx, sy * xzScale, sz * xzScale + dz);
        return v * multiplier + offset;
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SphereNoise(visitor.visitNoise(noise), shiftX.mapAll(visitor), shiftZ.mapAll(visitor),
                xzScale, multiplier, offset, shiftFirst, radius));
    }

    @Override
    public double minValue() {
        return offset - Math.abs(multiplier) * noise.maxValue();
    }

    @Override
    public double maxValue() {
        return offset + Math.abs(multiplier) * noise.maxValue();
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
