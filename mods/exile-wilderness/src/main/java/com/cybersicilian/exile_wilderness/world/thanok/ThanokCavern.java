package com.cybersicilian.exile_wilderness.world.thanok;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.cybersicilian.exile_wilderness.world.noise.Hollow;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape.Shape;
import com.cybersicilian.exile_wilderness.world.noise.HollowShape;
import com.cybersicilian.exile_wilderness.world.wonder.SiteSearch.Site;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Thanok's cavern in the overworld's terrain (#2267): the terrain's final density wrapped in {@link Carved}, which is
 * the Core's {@code exile_wilderness:hollow} shape ({@link Hollow}) with the mines' floor and magma channels
 * ({@link ThanokPlan#apply}), and the aquifers' floodedness wrapped in {@link Dry}, so no aquifer floods the cavern.
 * Installed on the overworld's noise router once its site is known ({@code WonderSites}), as the Wayworks' spans are:
 * the cavern is part of the land, so caves open into it, ores show in its walls and a chunk needs no second pass.
 */
public final class ThanokCavern {
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> TYPES =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, ExileWilderness.MODID);

    static {
        TYPES.register("thanok_cavern", () -> Carved.DATA);
        TYPES.register("thanok_dry", () -> Dry.DATA);
    }

    private ThanokCavern() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    /**
     * The terrain under the cavern's cut, or {@code density} itself when it is not cut. The cut is always the
     * outermost wrap ({@link #install} runs last), so whoever asks what the overworld's final density already is
     * (the Wayworks' spans) looks through it and does not wrap the terrain twice (#3460).
     */
    public static DensityFunction under(DensityFunction density) {
        return density instanceof Carved c ? c.argument() : density;
    }

    /** Cuts the cavern into the overworld's terrain; nothing if it is already cut or the generator has no noise. */
    public static void install(ServerLevel overworld, Site site) {
        if (!(overworld.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator)) {
            return;
        }
        RandomState state = overworld.getChunkSource().randomState();
        NoiseRouter r = state.router();
        if (r.finalDensity() instanceof Carved) {
            return;
        }
        Shape shape = ThanokPlan.shape(site.x(), site.z(), site.level());
        ((RandomStateAccessor) (Object) state).exile$setRouter(new NoiseRouter(
                r.barrierNoise(), new Dry(r.fluidLevelFloodednessNoise(), shape), r.fluidLevelSpreadNoise(), r.lavaNoise(),
                r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges(),
                r.initialDensityWithoutJaggedness(), new Carved(r.finalDensity(), shape), r.veinToggle(), r.veinRidged(),
                r.veinGap()));
    }

    /** The terrain with the mines cut into it. */
    public record Carved(DensityFunction argument, Shape shape) implements Bounded {
        static final MapCodec<Carved> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(Carved::argument),
                Hollow.SHAPE.forGetter(Carved::shape)
        ).apply(i, Carved::new));
        static final KeyDispatchDataCodec<Carved> CODEC = KeyDispatchDataCodec.of(DATA);

        @Override
        public double compute(FunctionContext ctx) {
            return ThanokPlan.apply(shape, ctx.blockX(), ctx.blockY(), ctx.blockZ(), argument.compute(ctx));
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            argument.fillArray(array, provider);
            for (int i = 0; i < array.length; i++) {
                FunctionContext c = provider.forIndex(i);
                array[i] = ThanokPlan.apply(shape, c.blockX(), c.blockY(), c.blockZ(), array[i]);
            }
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Carved(argument.mapAll(visitor), shape));
        }

        @Override
        public double minValue() {
            return Math.min(shape.minValue(argument.minValue()), -0.5);
        }

        @Override
        public double maxValue() {
            return Math.max(argument.maxValue(), 1.0);
        }

        @Override
        public List<DensityFunction> reads() {
            return List.of(argument);
        }

        @Override
        public boolean heightFree() {
            return false;
        }

        @Override
        public double lower(double read, int y0, int y1) {
            return Double.NEGATIVE_INFINITY;
        }

        /** It sets rock only as its floor and its plinth ({@link ThanokPlan#apply}); over them it only cuts. */
        @Override
        public double upper(double read, int y0, int y1) {
            int rock = Math.max(ThanokPlan.FLOOR, shape.plinth().map(HollowShape.Plinth::top).orElse(Integer.MIN_VALUE));
            return y0 > rock ? read : Math.max(read, 1.0);
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }

    /** An aquifer's floodedness, read as bone dry inside the cavern and a margin round it. */
    public record Dry(DensityFunction argument, Shape shape) implements DensityFunction {
        static final MapCodec<Dry> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(Dry::argument),
                Hollow.SHAPE.forGetter(Dry::shape)
        ).apply(i, Dry::new));
        static final KeyDispatchDataCodec<Dry> CODEC = KeyDispatchDataCodec.of(DATA);

        @Override
        public double compute(FunctionContext ctx) {
            return ThanokPlan.dry(shape, ctx.blockX(), ctx.blockY(), ctx.blockZ()) ? -1.0 : argument.compute(ctx);
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            argument.fillArray(array, provider);
            for (int i = 0; i < array.length; i++) {
                FunctionContext c = provider.forIndex(i);
                if (ThanokPlan.dry(shape, c.blockX(), c.blockY(), c.blockZ())) {
                    array[i] = -1.0;
                }
            }
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new Dry(argument.mapAll(visitor), shape));
        }

        @Override
        public double minValue() {
            return Math.min(argument.minValue(), -1.0);
        }

        @Override
        public double maxValue() {
            return argument.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return CODEC;
        }
    }
}
