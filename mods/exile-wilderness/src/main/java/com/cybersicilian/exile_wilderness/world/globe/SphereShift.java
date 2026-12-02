package com.cybersicilian.exile_wilderness.world.globe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * Vanilla's field warp (shift_x, shift_z: the offset noise read at a quarter scale, times 4) read on the ball, so the
 * warp is as round on the ball as the fields it moves (#1614). Vanilla reads shift_x in the plane y = 0 at (x, z) and
 * shift_z in the plane z = 0 at (z, x); on the ball the x shift reads the sphere point (X, Y, Z) and the z shift the
 * same point turned (Z, X, Y), so the two stay apart. A pure function of the column, so its flat_cache still holds.
 *
 * @param z true for the z shift (vanilla's shift_b), false for the x shift (shift_a)
 */
public record SphereShift(NoiseHolder offsetNoise, boolean z, double radius) implements DensityFunction {
    /** No shift: a field the data gives none. */
    public static final DensityFunction ZERO = DensityFunctions.zero();

    public static final MapCodec<SphereShift> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("noise").forGetter(SphereShift::offsetNoise),
            Codec.BOOL.optionalFieldOf("z", false).forGetter(SphereShift::z),
            Codec.DOUBLE.fieldOf("radius").forGetter(SphereShift::radius)
    ).apply(i, SphereShift::new));
    public static final KeyDispatchDataCodec<SphereShift> CODEC = KeyDispatchDataCodec.of(DATA);

    @Override
    public double compute(FunctionContext ctx) {
        double x = ctx.blockX();
        double zz = ctx.blockZ();
        double r = Math.sqrt(x * x + zz * zz);
        double t = GlobeMap.areaScale(r, radius);
        double sx = x * t * 0.25;
        double sy = GlobeMap.sphereY(r, radius) * 0.25;
        double sz = zz * t * 0.25;
        return (z ? offsetNoise.getValue(sz, sx, sy) : offsetNoise.getValue(sx, sy, sz)) * 4.0;
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SphereShift(visitor.visitNoise(offsetNoise), z, radius));
    }

    @Override
    public double minValue() {
        return -maxValue();
    }

    @Override
    public double maxValue() {
        return offsetNoise.maxValue() * 4.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
