package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * A noise read on a layer's ball ({@link SphereField#sample}): what vanilla's {@code noise} and {@code shifted_noise}
 * become when SphereFields moves a router onto its sphere. The shifts are the warp, read on the ball too
 * ({@link SphereShift}). Registered as {@code exile_wilderness:sphere_noise}, so a moved router can still be written
 * out and a data pack may use it.
 *
 * <p>A flat read (no vertical scale, a warp that reads the column alone) is memoised per thread and column
 * ({@link FlatMemo}): the aquifer's surface probe and the climate sampler read one column at many heights. A value
 * class, not a record, so it can carry its memo id; equality is still its seven fields.
 */
public final class SphereNoise implements Bounded {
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

    private final NoiseHolder noise;
    private final double xzScale;
    private final double yScale;
    private final DensityFunction shiftX;
    private final DensityFunction shiftY;
    private final DensityFunction shiftZ;
    private final double radius;
    /** Reads the map column alone (see the class comment); worked out once and kept through mapAll. */
    private final boolean flat;
    /** This instance's memo id (FlatMemo.id); 0 when not flat. */
    private final long memo;

    public SphereNoise(NoiseHolder noise, double xzScale, double yScale, DensityFunction shiftX,
                       DensityFunction shiftY, DensityFunction shiftZ, double radius) {
        this(noise, xzScale, yScale, shiftX, shiftY, shiftZ, radius,
                yScale == 0 && FlatMemo.flat(shiftX) && FlatMemo.flat(shiftY) && FlatMemo.flat(shiftZ));
    }

    /**
     * A copy's warp may be wrapped in a chunk's caches, which the flat test doesn't know; they read the column alone
     * when what they wrap does, so a copy keeps the original's answer.
     */
    private SphereNoise(NoiseHolder noise, double xzScale, double yScale, DensityFunction shiftX,
                        DensityFunction shiftY, DensityFunction shiftZ, double radius, boolean flat) {
        this.noise = noise;
        this.xzScale = xzScale;
        this.yScale = yScale;
        this.shiftX = shiftX;
        this.shiftY = shiftY;
        this.shiftZ = shiftZ;
        this.radius = radius;
        this.flat = flat;
        this.memo = flat ? FlatMemo.id() : 0;
    }

    public NoiseHolder noise() {
        return noise;
    }

    public double xzScale() {
        return xzScale;
    }

    public double yScale() {
        return yScale;
    }

    public DensityFunction shiftX() {
        return shiftX;
    }

    public DensityFunction shiftY() {
        return shiftY;
    }

    public DensityFunction shiftZ() {
        return shiftZ;
    }

    public double radius() {
        return radius;
    }

    /** True when the read depends on the map column alone. */
    public boolean flat() {
        return flat;
    }

    @Override
    public double compute(FunctionContext ctx) {
        if (!flat) {
            return read(ctx);
        }
        int x = ctx.blockX();
        int z = ctx.blockZ();
        FlatMemo m = FlatMemo.local();
        int i = m.index(memo, x, z);
        return m.has(i, memo, x, z) ? m.value(i) : m.put(i, memo, x, z, read(ctx));
    }

    private double read(FunctionContext ctx) {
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
                shiftY.mapAll(visitor), shiftZ.mapAll(visitor), radius, flat));
    }

    @Override
    public double minValue() {
        return -maxValue();
    }

    @Override
    public double maxValue() {
        return noise.maxValue();
    }

    /** None to ask: {@link #flat()} has already looked at the warp. */
    @Override
    public List<DensityFunction> reads() {
        return List.of();
    }

    @Override
    public boolean heightFree() {
        return flat();
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SphereNoise s && Double.compare(xzScale, s.xzScale) == 0
                && Double.compare(yScale, s.yScale) == 0 && Double.compare(radius, s.radius) == 0
                && noise.equals(s.noise) && shiftX.equals(s.shiftX) && shiftY.equals(s.shiftY)
                && shiftZ.equals(s.shiftZ);
    }

    @Override
    public int hashCode() {
        return Objects.hash(noise, xzScale, yScale, shiftX, shiftY, shiftZ, radius);
    }

    @Override
    public String toString() {
        return "SphereNoise[noise=" + noise + ", xzScale=" + xzScale + ", yScale=" + yScale + ", radius=" + radius
                + ", flat=" + flat + "]";
    }
}
