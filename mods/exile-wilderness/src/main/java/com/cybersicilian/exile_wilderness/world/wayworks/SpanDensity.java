package com.cybersicilian.exile_wilderness.world.wayworks;

import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.noise.Bounded;
import com.cybersicilian.exile_wilderness.world.rings.RingInstaller;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseRouter;

/** Apply the same shape to terrain surveys, base columns and noise fill before structure adaptation. */
public record SpanDensity(DensityFunction argument, WorldSpans spans) implements Bounded {
    static final MapCodec<SpanDensity> DATA = RecordCodecBuilder.mapCodec(i -> i.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("argument").forGetter(SpanDensity::argument),
            Codec.LONG.fieldOf("seed").forGetter(d -> d.spans.seed),
            Codec.intRange(0,2).fieldOf("layer").forGetter(d -> d.spans.layer),
            Codec.INT.fieldOf("shore").forGetter(d -> d.spans.shore)
    ).apply(i, (arg,seed,layer,shore) -> new SpanDensity(arg,new WorldSpans(seed,layer,shore,land(layer,arg)))));
    private static final KeyDispatchDataCodec<SpanDensity> CODEC = KeyDispatchDataCodec.of(DATA);

    private static WayworksOffset land(int layer, DensityFunction terrain) {
        var offset = layer == WorldSpans.LAND ? WayworksOffset.in(terrain) : null;
        return offset != null && offset.terrain().living() ? offset : null;
    }

    public static void install(ServerLevel level) {
        int layer = level.dimension() == Level.OVERWORLD ? WorldSpans.LAND
                : level.dimension() == Level.NETHER ? WorldSpans.NETHER
                : level.dimension() == Level.END ? WorldSpans.END : -1;
        if (layer < 0 || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator)) return;
        ServerLevel home = layer == WorldSpans.LAND ? level : level.getServer().overworld();
        if (home == null || !WayworksGenerator.living(home.getChunkSource().getGenerator())) return;
        var state = level.getChunkSource().randomState();
        var r = state.router();
        // Thanok's cavern is cut over the spans (ThanokCavern, the outermost wrap): look under it, or the overworld's
        // second load listener would lay the spans a second time over the cut (#3460).
        if (com.cybersicilian.exile_wilderness.world.thanok.ThanokCavern.under(r.finalDensity()) instanceof SpanDensity) return;
        var sea = RingInstaller.sea();
        var spans = new WorldSpans(level.getSeed(),layer,sea.on() ? sea.radius()-sea.shore() : Integer.MAX_VALUE,
                land(layer,r.finalDensity()));
        var wrapped = new SpanDensity(r.finalDensity(), spans);
        ((RandomStateAccessor)(Object)state).exile$setRouter(new NoiseRouter(
                r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(),
                r.temperature(), r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges(),
                r.initialDensityWithoutJaggedness(), wrapped, r.veinToggle(), r.veinRidged(), r.veinGap()));
    }

    @Override public double compute(FunctionContext c) {
        return spans.apply(c.blockX(), c.blockY(), c.blockZ(), argument.compute(c));
    }

    @Override public void fillArray(double[] values, ContextProvider provider) {
        argument.fillArray(values,provider);
        for (int i=0; i<values.length; i++) {
            var c = provider.forIndex(i);
            values[i] = spans.apply(c.blockX(), c.blockY(), c.blockZ(), values[i]);
        }
    }

    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SpanDensity(argument.mapAll(visitor),spans));
    }
    @Override public double minValue() { return Math.min(-.16,argument.minValue()); }
    @Override public double maxValue() { return Math.max(.16,argument.maxValue()); }
    /** A span only ever opens or fills: the terrain's own value, or {@link WorldSpans#apply}'s. */
    @Override public List<DensityFunction> reads() { return List.of(argument); }
    @Override public boolean heightFree() { return false; }
    @Override public double lower(double read, int y0, int y1) { return Math.min(-.16,read); }
    @Override public double upper(double read, int y0, int y1) { return Math.max(spans.layer == WorldSpans.END ? .16 : -.16,read); }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return CODEC; }
}
