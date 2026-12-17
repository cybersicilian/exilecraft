package com.cybersicilian.exile_wilderness.world.globe;

import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * One component of vanilla's warp read on a layer's ball ({@link SphereField#shift}): what {@code shift_a},
 * {@code shift_b} and the 3D {@code shift} become, with a third component turned from the first for the ball's third
 * axis. Registered as {@code exile_wilderness:sphere_shift}.
 *
 * <p>Not lifted, it reads the map column alone, so it is memoised per thread and column ({@link FlatMemo}): every 2D
 * field's warp reads it, and outside a chunk's caches each field read it again. A value class, not a record, so it
 * can carry its memo id; equality is still its four fields.
 */
public final class SphereShift implements Bounded {
    public static final MapCodec<SphereShift> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            NoiseHolder.CODEC.fieldOf("argument").forGetter(SphereShift::offset),
            Codec.intRange(0, 2).fieldOf("turn").forGetter(SphereShift::turn),
            Codec.BOOL.optionalFieldOf("lifted", false).forGetter(SphereShift::lifted),
            Codec.DOUBLE.fieldOf("sphere_radius").forGetter(SphereShift::radius)
    ).apply(i, SphereShift::new));
    public static final KeyDispatchDataCodec<SphereShift> CODEC = KeyDispatchDataCodec.of(DATA);

    private final NoiseHolder offset;
    private final int turn;
    private final boolean lifted;
    private final double radius;
    /** This instance's memo id (FlatMemo.id); 0 when lifted. */
    private final long memo;

    /**
     * @param turn   which component: SphereField.SHIFT_X, SHIFT_Y or SHIFT_Z
     * @param lifted read at the block's height along the radius, as the 3D {@code shift} reads its y; else on the ball
     */
    public SphereShift(NoiseHolder offset, int turn, boolean lifted, double radius) {
        this.offset = offset;
        this.turn = turn;
        this.lifted = lifted;
        this.radius = radius;
        this.memo = lifted ? 0 : FlatMemo.id();
    }

    public NoiseHolder offset() {
        return offset;
    }

    public int turn() {
        return turn;
    }

    public boolean lifted() {
        return lifted;
    }

    public double radius() {
        return radius;
    }

    /** True when the read depends on the map column alone. */
    public boolean flat() {
        return !lifted;
    }

    /** The same warp's next component (SHIFT_X to SHIFT_Y, as vanilla's shift_b is shift_a turned). */
    public SphereShift turned() {
        return new SphereShift(offset, (turn + 1) % 3, lifted, radius);
    }

    @Override
    public double compute(FunctionContext ctx) {
        if (lifted) {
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
        return SphereField.shift(offset::getValue, lifted ? SphereField.lift(p, radius, 1, ctx.blockY()) : p, turn);
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SphereShift(visitor.visitNoise(offset), turn, lifted, radius));
    }

    @Override
    public double minValue() {
        return -maxValue();
    }

    @Override
    public double maxValue() {
        return offset.maxValue() * 4.0;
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
        return o instanceof SphereShift s && turn == s.turn && lifted == s.lifted
                && Double.compare(radius, s.radius) == 0 && offset.equals(s.offset);
    }

    @Override
    public int hashCode() {
        return Objects.hash(offset, turn, lifted, radius);
    }

    @Override
    public String toString() {
        return "SphereShift[offset=" + offset + ", turn=" + turn + ", lifted=" + lifted + ", radius=" + radius + "]";
    }
}
