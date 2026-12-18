package com.cybersicilian.exile_wilderness.world.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.mixin.RandomStateAccessor;
import com.cybersicilian.exile_wilderness.world.sky.Lift;
import com.cybersicilian.exile_wilderness.world.sky.SkyWiring;
import com.mojang.serialization.MapCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Gives the Fathom its terrain (docs/fathom.md, "The seam") when it loads. From {@link Fathom#BAND_BLEND} up it is
 * the overworld's own final density, so the two worlds agree block for block where you cross; from
 * {@link Fathom#BAND_OWN} down it is the Fathom's own sea floor ({@link SeaDeeps#fathomFloor}); between, the two
 * blend. The overworld's terrain is only read inside the band, so a Fathom chunk pays for 80 blocks of it, not 1,100.
 */
public final class FathomWiring {
    /** Blocks over which the floor's density runs from open water to solid rock. */
    private static final double SOFT = 16;
    private static final int FAR = 4096;

    private FathomWiring() {
    }

    public static void install(ServerLevel fathom) {
        ServerLevel overworld = fathom.getServer().overworld();
        SkyWiring.installOverworld(overworld); // no-op when the Boundary Seas' pass wired it already
        NoiseRouter from = overworld.getChunkSource().randomState().router();
        RandomState state = fathom.getChunkSource().randomState();
        DensityFunction y = DensityFunctions.yClampedGradient(-FAR, FAR, -FAR, FAR);
        // The overworld's terrain is interpolated from cell corners all the way down a column: read it in the band only.
        DensityFunction upper = from.finalDensity().mapAll(f -> {
            if (f instanceof DensityFunctions.MarkerOrMarked m) {
                switch (m.type()) {
                    case Interpolated:
                        return DensityFunctions.interpolated(DensityFunctions.rangeChoice(y, Fathom.BAND_OWN - 16, FAR,
                                m.wrapped(), DensityFunctions.zero()));
                    default:
                        return f;
                }
            }
            return f;
        });
        // (floor - y) / SOFT, clamped: rock under the floor, water over it, read at cell corners like any terrain.
        DensityFunction own = DensityFunctions.interpolated(DensityFunctions.mul(DensityFunctions.constant(1 / SOFT),
                DensityFunctions.add(DensityFunctions.flatCache(new Floor()),
                        DensityFunctions.yClampedGradient(-FAR, FAR, FAR, -FAR))).clamp(-1, 1));
        DensityFunction alpha = DensityFunctions.yClampedGradient(Fathom.BAND_OWN, Fathom.BAND_BLEND, 0, 1);
        DensityFunction terrain = DensityFunctions.rangeChoice(y, Fathom.BAND_OWN, FAR,
                DensityFunctions.lerp(alpha, own, upper), own);
        NoiseRouter router = new NoiseRouter(from.barrierNoise(), from.fluidLevelFloodednessNoise(),
                from.fluidLevelSpreadNoise(), from.lavaNoise(), from.temperature(), from.vegetation(), from.continents(),
                from.erosion(), from.depth(), from.ridges(), from.initialDensityWithoutJaggedness(), terrain,
                from.veinToggle(), from.veinRidged(), from.veinGap());
        ((RandomStateAccessor) (Object) state).exile$setRouter(router);
        ((RandomStateAccessor) (Object) state).exile$setSampler(overworld.getChunkSource().randomState().sampler());
        ExileWilderness.LOGGER.info("The Fathom: terrain adopted from the overworld down to {}, its own sea floor from {}"
                + " ({}).", Fathom.BAND_BLEND, Fathom.BAND_OWN,
                SeaDeeps.fathomOpen() ? "the abyss is open" : "the abyss is closed: solid rock, see sea/deeps.json");
    }

    /** The Fathom's sea floor as a height, flat down a column. Made in code, never read from data. */
    private static final class Floor implements DensityFunction.SimpleFunction {
        private final KeyDispatchDataCodec<Floor> codec = KeyDispatchDataCodec.of(MapCodec.unit(this));

        @Override
        public double compute(FunctionContext ctx) {
            double floor = SeaDeeps.fathomFloor(ctx.blockX(), ctx.blockZ());
            return Double.isNaN(floor) ? Lift.height(0) : floor;
        }

        @Override
        public double minValue() {
            return Fathom.FLOOR;
        }

        @Override
        public double maxValue() {
            return FAR;
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return codec;
        }
    }
}
