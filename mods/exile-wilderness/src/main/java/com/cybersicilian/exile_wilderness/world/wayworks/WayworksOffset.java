package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.cybersicilian.exile_wilderness.world.sky.Lift;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import org.jetbrains.annotations.Nullable;

/** A two-dimensional terrain offset. Visitors still reach all the pack fields below it. */
record WayworksOffset(DensityFunction argument, WayworksTerrain terrain, SitePads pads) implements Bounded, Karst.Ground {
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
        return grade(x, z, terrain.offset(x, z, argument.compute(ctx), this));
    }

    private double grade(int x, int z, double offset) {
        return pads == null ? offset : pads.grade(x, z, offset,
                (px, pz) -> terrain.offset((int) px, (int) pz, read((int) px, (int) pz), this));
    }

    /** Whether a site's pad levels this column: nothing is cut out from under a building. */
    boolean graded(int x, int z) {
        if (pads == null) return false;
        double offset = terrain.offset(x, z, read(x & ~3, z & ~3), this);
        return grade(x, z, offset) != offset;
    }

    private double read(int x, int z) {
        return argument.compute(new SinglePointContext(x, 0, z));
    }

    /** The pack's height at the corner of the column's 4-block cell, which a chunk's flat cache and a bare read agree on. */
    private double height(int x, int z) {
        return Lift.height(read(x & ~3, z & ~3));
    }

    @Override
    public int pack(int x, int z) {
        return (int) Math.round(height(x, z));
    }

    @Override
    public int ridged(int x, int z, Highlands.Vault vault) {
        return (int) Math.round(terrain.ridged(x, z, height(x, z), vault));
    }

    /** The overworld's Wayworks relief somewhere in a density function, or null. */
    @Nullable
    static WayworksOffset in(DensityFunction function) {
        var found = new WayworksOffset[1];
        function.mapAll(f -> {
            if (f instanceof WayworksOffset offset) found[0] = offset;
            return f;
        });
        return found[0];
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
        return argument.minValue() - (terrain.living() ? 160.0 : 20.0) / 128;
    }

    @Override
    public double maxValue() {
        return argument.maxValue() + (terrain.living() ? 168.0 : 12.0) / 128;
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
