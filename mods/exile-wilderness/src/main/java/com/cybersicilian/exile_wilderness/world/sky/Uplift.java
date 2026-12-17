package com.cybersicilian.exile_wilderness.world.sky;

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
 * A terrain offset with its high ground lifted by a {@link Lift} (docs/welkin.md, "Mountains of a certain size"). Only
 * the offset moves, not the jaggedness, so the crags keep their size. Registered as {@code exile_wilderness:uplift}.
 */
public record Uplift(DensityFunction argument, Lift shape) implements Bounded {
    /** The lift's numbers in data: {@code from}, {@code span}, {@code rise} and an optional {@code power}. */
    public static final Codec<Lift> LIFT_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("from").forGetter(Lift::from),
            Codec.DOUBLE.fieldOf("span").forGetter(Lift::span),
            Codec.DOUBLE.fieldOf("rise").forGetter(Lift::rise),
            Codec.DOUBLE.optionalFieldOf("power", Lift.DEFAULT.power()).forGetter(Lift::power)
    ).apply(i, Lift::new));

    public static final MapCodec<Uplift> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(Uplift::argument),
            LIFT_CODEC.fieldOf("shape").forGetter(Uplift::shape)
    ).apply(i, Uplift::new));
    public static final KeyDispatchDataCodec<Uplift> CODEC = KeyDispatchDataCodec.of(DATA);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("uplift", () -> DATA);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    @Override
    public double compute(FunctionContext ctx) {
        return shape.liftOffset(argument.compute(ctx));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        argument.fillArray(array, provider);
        for (int i = 0; i < array.length; i++) {
            array[i] = shape.liftOffset(array[i]);
        }
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Uplift(argument.mapAll(visitor), shape));
    }

    @Override
    public double minValue() {
        return argument.minValue();
    }

    @Override
    public double maxValue() {
        double max = argument.maxValue();
        return Math.max(max, shape.liftOffset(max));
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
