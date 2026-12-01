package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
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
 * The terrain's continentalness eased toward the Boundary Seas' (BoundarySea.continents): the same everywhere inland,
 * falling through the shore band to deep ocean at the land's circle and past it. SeaWiring puts it round the
 * overworld's continentalness function, so every spline that reads it (height, roughness, rivers, the biome climate)
 * sees the coast. Registered as a density function type, so a data pack may use it too.
 */
public record SeaContinents(DensityFunction argument, BoundarySea sea) implements DensityFunction {
    public static final MapCodec<SeaContinents> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(SeaContinents::argument),
            Codec.INT.fieldOf("radius").forGetter(s -> s.sea.radius()),
            Codec.INT.optionalFieldOf("shore", 512).forGetter(s -> s.sea.shore()),
            Codec.DOUBLE.optionalFieldOf("continentalness", -0.47).forGetter(s -> s.sea.continentalness())
    ).apply(i, (arg, radius, shore, value) -> new SeaContinents(arg, new BoundarySea(radius, 0, shore, value, 0, List.of()))));
    public static final KeyDispatchDataCodec<SeaContinents> CODEC = KeyDispatchDataCodec.of(DATA);

    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("boundary_sea", () -> DATA);
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    @Override
    public double compute(FunctionContext ctx) {
        return sea.continents(argument.compute(ctx), ctx.blockX(), ctx.blockZ());
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SeaContinents(argument.mapAll(visitor), sea));
    }

    @Override
    public double minValue() {
        return Math.min(argument.minValue(), sea.continentalness());
    }

    @Override
    public double maxValue() {
        return Math.max(argument.maxValue(), sea.continentalness());
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
