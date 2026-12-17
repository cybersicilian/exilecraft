package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** A two-dimensional terrain offset. Visitors still reach all the pack fields below it. */
record WayworksOffset(DensityFunction argument, WayworksTerrain terrain, SitePads pads) implements Bounded {
    static final MapCodec<WayworksOffset> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(WayworksOffset::argument),
            Codec.LONG.fieldOf("seed").forGetter(o -> o.terrain.seed()),
            Codec.INT.fieldOf("shore").forGetter(o -> o.terrain.shore()),
            Codec.BOOL.optionalFieldOf("living", false).forGetter(o -> o.terrain.living())
    ).apply(i, (argument, seed, shore, living) -> new WayworksOffset(argument, new WayworksTerrain(seed, shore, living), null)));
    private static final KeyDispatchDataCodec<WayworksOffset> CODEC = KeyDispatchDataCodec.of(DATA);

    @Override
    public double compute(FunctionContext ctx) {
        int x = ctx.blockX(), z = ctx.blockZ();
        double offset = terrain.offset(x, z, argument.compute(ctx));
        return pads == null ? offset : pads.grade(x, z, offset, (px, pz) -> terrain.offset((int) px, (int) pz,
                argument.compute(new SinglePointContext((int) px, 0, (int) pz))));
    }

    @Override
    public void fillArray(double[] array, ContextProvider provider) {
        provider.fillAllDirectly(array, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new WayworksOffset(argument.mapAll(visitor), terrain, pads));
    }

    @Override
    public double minValue() {
        return argument.minValue() - (terrain.living() ? 64.0 : 20.0) / 128;
    }

    @Override
    public double maxValue() {
        return argument.maxValue() + (terrain.living() ? 136.0 : 12.0) / 128;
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
    public KeyDispatchDataCodec<WayworksOffset> codec() {
        return CODEC;
    }
}
