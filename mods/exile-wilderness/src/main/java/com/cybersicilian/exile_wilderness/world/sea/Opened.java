package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.cybersicilian.exile_wilderness.world.sky.Lift;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * The overworld's terrain offset with its deep sea sunk ({@link Sounding}) and, over the abyss, its floor let fall out
 * of sight ({@link Abyss#overworldFloor}), so the sea there runs down to the crossing into the Fathom (docs/fathom.md).
 * Made by {@link SeaDeeps} when the overworld is wired, never read from data: {@link Deepened} is the data form of the
 * sounding alone.
 */
public final class Opened implements Bounded {
    private final DensityFunction argument;
    private final Sounding shape;
    private final Abyss abyss;
    private final Abyss.Field field;
    private final KeyDispatchDataCodec<Opened> codec = KeyDispatchDataCodec.of(MapCodec.unit(this));

    public Opened(DensityFunction argument, Sounding shape, Abyss abyss, Abyss.Field field) {
        this.argument = argument;
        this.shape = shape;
        this.abyss = abyss;
        this.field = field;
    }

    private double at(double offset, int x, int z) {
        double h = Lift.height(offset);
        double sunk = shape.sink(h);
        double deep = abyss.deepSea(h);
        if (deep > 0) {
            sunk = abyss.overworldFloor(sunk, abyss.share(h, field.basin(x, z)));
        }
        return sunk / Lift.BLOCKS_PER_OFFSET - 1.0;
    }

    @Override
    public double compute(FunctionContext ctx) {
        return at(argument.compute(ctx), ctx.blockX(), ctx.blockZ());
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        argument.fillArray(array, provider);
        for (int i = 0; i < array.length; i++) {
            FunctionContext ctx = provider.forIndex(i);
            array[i] = at(array[i], ctx.blockX(), ctx.blockZ());
        }
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Opened(argument.mapAll(visitor), shape, abyss, field));
    }

    private double openOffset() {
        return abyss.open() / Lift.BLOCKS_PER_OFFSET - 1.0;
    }

    @Override
    public double minValue() {
        double min = argument.minValue();
        return Math.min(Math.min(min, shape.sinkOffset(min)), openOffset());
    }

    @Override
    public double maxValue() {
        return argument.maxValue();
    }

    /** Over the abyss the floor may be anywhere down to {@code open}; elsewhere the sounding's bound holds. */
    @Override
    public double lower(double read, int y0, int y1) {
        double sunk = shape.sinkOffset(read);
        return abyss.deepSea(Lift.height(read)) > 0 ? Math.min(sunk, openOffset()) : sunk;
    }

    @Override
    public double upper(double read, int y0, int y1) {
        return shape.sinkOffset(read);
    }

    @Override
    public List<DensityFunction> reads() {
        return List.of(argument);
    }

    @Override
    public boolean heightFree() {
        return true;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return codec;
    }
}
