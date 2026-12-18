package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A terrain offset with its deep sea floor sunk by a {@link Sounding} (docs/oceans.md, "Wave 3: the deep"): the
 * Welkin's Uplift turned over. Only the offset moves, so the floor keeps its own roughness. Registered as
 * {@code exile_wilderness:deepened}.
 */
public record Deepened(DensityFunction argument, Sounding shape) implements Bounded {
    /** The sounding's numbers in data: {@code from}, {@code span}, {@code drop}, and optional {@code power}, {@code floor}, {@code ease}. */
    public static final Codec<Sounding> SOUNDING_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("from").forGetter(Sounding::from),
            Codec.DOUBLE.fieldOf("span").forGetter(Sounding::span),
            Codec.DOUBLE.fieldOf("drop").forGetter(Sounding::drop),
            Codec.DOUBLE.optionalFieldOf("power", Sounding.DEFAULT.power()).forGetter(Sounding::power),
            Codec.DOUBLE.optionalFieldOf("floor", Sounding.DEFAULT.floor()).forGetter(Sounding::floor),
            Codec.DOUBLE.optionalFieldOf("ease", Sounding.DEFAULT.ease()).forGetter(Sounding::ease)
    ).apply(i, Sounding::new));

    public static final MapCodec<Deepened> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(Deepened::argument),
            SOUNDING_CODEC.fieldOf("shape").forGetter(Deepened::shape)
    ).apply(i, Deepened::new));
    public static final KeyDispatchDataCodec<Deepened> CODEC = KeyDispatchDataCodec.of(DATA);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("deepened", () -> DATA);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    @Override
    public double compute(FunctionContext ctx) {
        return shape.sinkOffset(argument.compute(ctx));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        argument.fillArray(array, provider);
        for (int i = 0; i < array.length; i++) {
            array[i] = shape.sinkOffset(array[i]);
        }
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Deepened(argument.mapAll(visitor), shape));
    }

    @Override
    public double minValue() {
        double min = argument.minValue();
        return Math.min(min, shape.sinkOffset(min));
    }

    @Override
    public double maxValue() {
        return argument.maxValue();
    }

    /** The sounding never falls as the ground rises, so the bounds of what it reads are its own. */
    @Override
    public double lower(double read, int y0, int y1) {
        return shape.sinkOffset(read);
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
        return CODEC;
    }
}
