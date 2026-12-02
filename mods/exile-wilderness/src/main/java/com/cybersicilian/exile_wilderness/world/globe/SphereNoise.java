package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * A noise read on a layer's ball ({@link SphereField#sample}): what vanilla's {@code noise} and {@code shifted_noise}
 * become when SphereFields moves a router onto its sphere. The shifts are the warp, read on the ball too
 * ({@link SphereShift}). Registered as {@code exile_wilderness:sphere_noise}, so a moved router can still be written
 * out and a data pack may use it.
 */
public record SphereNoise(NoiseHolder noise, double xzScale, double yScale, DensityFunction shiftX,
                          DensityFunction shiftY, DensityFunction shiftZ, double radius) implements DensityFunction {
    public static final MapCodec<SphereNoise> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(SphereNoise::noise),
            Codec.DOUBLE.fieldOf("xz_scale").forGetter(SphereNoise::xzScale),
            Codec.DOUBLE.optionalFieldOf("y_scale", 0.0).forGetter(SphereNoise::yScale),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shift_x", DensityFunctions.zero()).forGetter(SphereNoise::shiftX),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shift_y", DensityFunctions.zero()).forGetter(SphereNoise::shiftY),
            DensityFunction.HOLDER_HELPER_CODEC.optionalFieldOf("shift_z", DensityFunctions.zero()).forGetter(SphereNoise::shiftZ),
            Codec.DOUBLE.fieldOf("sphere_radius").forGetter(SphereNoise::radius)
    ).apply(i, SphereNoise::new));
    public static final KeyDispatchDataCodec<SphereNoise> CODEC = KeyDispatchDataCodec.of(DATA);

    @Override
    public double compute(FunctionContext ctx) {
        double[] p = SphereField.point(ctx.blockX(), ctx.blockZ(), radius);
        return SphereField.sample(noise::getValue, p, radius, xzScale, ctx.blockY() * yScale,
                shiftX.compute(ctx), shiftY.compute(ctx), shiftZ.compute(ctx));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SphereNoise(visitor.visitNoise(noise), xzScale, yScale, shiftX.mapAll(visitor),
                shiftY.mapAll(visitor), shiftZ.mapAll(visitor), radius));
    }

    @Override
    public double minValue() {
        return -maxValue();
    }

    @Override
    public double maxValue() {
        return noise.maxValue();
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
